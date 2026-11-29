package com.paycore.payment.entitlement.domain

import com.paycore.payment.entitlement.domain.PriorCodeState.BlockEvidence
import com.paycore.payment.entitlement.domain.PriorCodeState.CodeEvidence

/**
 * 수신 판정: 기록할 outcome과 바뀐 head(바뀌지 않으면 null). [appliedContent]는 APPLIED(·APPLIED_CODE_HELD)일 때 revision별로 저장할 내용.
 * [codeHold]·[holdAfter]: 가맹점 코드 Hold 전이와 적용 뒤 Hold(MCODE-SNAPSHOT-GUARD-001 §3.3). 경보(`merchant_code_changed_with_mid`)는 [CodeHoldTransition.OPENED]에서만 낸다
 * (이전 `merchantCodeChanged` 신호를 대신한다 — D-GOV-019 ③: 코드는 바꾸지 않고 Hold로 남긴다).
 */
data class ApplicationDecision(
    val outcome: InboxOutcome,
    val newHead: EntitlementHead?,
    val appliedContent: EntitlementContent?,
    val codeHold: CodeHoldTransition = CodeHoldTransition.NONE,
    val holdAfter: CodeHold? = null,
)

/**
 * Snapshot 적용 규칙(MASTER-SNAPSHOT-001 명세 §3.5, 허용 §4.2 R2·R4 + MCODE-SNAPSHOT-GUARD-001 §3.3 가맹점 코드 불변 방어). head 잠금 아래 한 PAYMENT 로컬 TX에서 판정한다.
 * 전체 상태 Snapshot이라 중간 revision 누락은 판정에 영향이 없다. **더 작은 revision(늦게 도착한 과거 허용)은 head를 바꾸지 않는다** — 차단을 되돌릴 수 없다.
 *
 * | 수신 | 결과 |
 * |---|---|
 * | 지원 버전, N = revision > 지금까지 본 최대 또는 막은 미지원 revision의 재처리 | APPLIED(내용 교체·lease 설정·막힘 해제). H ≠ null이면 코드는 H 유지 — 받은 코드가 다르면 APPLIED_CODE_HELD(G-3), 소속(businessId)이 다르면 INTEGRITY_CONFLICT 막힘(G-4, D-GOV-027 ③①) |
 * | 지원 버전, revision == head.revision(막힘 없음)·같은 hash | lease가 더 길면 LEASE_EXTENDED(적용 뒤 Hold면 LEASE_EXTENDED_CODE_HELD), 아니면 STALE |
 * | 지원 버전, revision == head.revision(막힘 없음)·다른 hash, H ≠ null·저장 내용과 **코드만** 다름 | lease가 더 길면 lease만 연장 + 코드 Hold(LEASE_EXTENDED_CODE_HELD — G-6, D-GOV-027 ③②), 아니면 STALE(G-6′) |
 * | 지원 버전, revision == head.revision(막힘 없음)·다른 hash, 그 밖 | INTEGRITY_CONFLICT(head를 막는다 — revision 증가 누락 결함). 수신 코드 ≠ H 또는 소속 다름이면 막힘형 코드 Hold(G-7a) |
 * | 지원 버전, 그 밖(더 작은 revision 등) | STALE |
 * | 미지원 버전, revision > 지금까지 본 최대 | UNSUPPORTED + head를 VERSION_UNSUPPORTED로 막는다(더 새 권리를 못 읽으면서 옛 권리를 쓰지 않는다) |
 * | 미지원 버전, 그 밖 | UNSUPPORTED(기록만) |
 *
 * 코드 Hold는 파생 값이다([holdOf]): H ≠ null이고 ⓐ 마지막 수락 이벤트 코드 ≠ H(또는 확인 불가) 또는 ⓑ head.revision 저장 코드 ≠ H — 막힘과 무관 —, 또는 막힘형(막혀 있고
 * 마지막 수락 뒤 코드·소속 막힘 증거가 있음). 직전·적용 뒤를 각각 계산해 [CodeHoldTransition.between]으로 전이를 정한다. 수락 결과(APPLIED·LEASE_EXTENDED)인데 적용 뒤가 Hold면 `_CODE_HELD`.
 */
object SnapshotApplicationRule {
    fun decide(head: EntitlementHead, incoming: IncomingSnapshot, prior: PriorCodeState? = null): ApplicationDecision {
        require(head.merchantId == incoming.merchantId) { "head and snapshot must be of the same merchant" }
        val code = head.merchantCode
        if (code != null) {
            requireNotNull(prior) { "a head with a merchant code is decided with its prior code state" }
            require(prior.appliedContent.revision == head.revision && prior.appliedContent.contentHash == head.contentHash) {
                "the prior code state carries the head revision's stored content"
            }
            require(head.blocked != null || prior.block == null) { "block evidence exists only for a blocked head" }
        }
        val raw = decideRaw(head, incoming, prior)
        if (code == null || prior == null) return raw
        val before = holdOf(code, head, prior.acceptedCode, prior.appliedContent, prior.block)
        val after = afterHold(code, head, incoming, prior, raw)
        val outcome = when {
            after == null -> raw.outcome
            raw.outcome == InboxOutcome.APPLIED -> InboxOutcome.APPLIED_CODE_HELD
            raw.outcome == InboxOutcome.LEASE_EXTENDED -> InboxOutcome.LEASE_EXTENDED_CODE_HELD
            else -> raw.outcome
        }
        return raw.copy(outcome = outcome, codeHold = CodeHoldTransition.between(before, after), holdAfter = after)
    }

    /** 현행 판정 + 코드 방어(G-3 코드 유지, G-4 소속 막힘, G-6 코드 단독 lease 연장). 전이·접미사는 [decide]가 붙인다. */
    private fun decideRaw(head: EntitlementHead, incoming: IncomingSnapshot, prior: PriorCodeState?): ApplicationDecision {
        if (!incoming.isSupported) {
            if (incoming.revision > head.highestSeen) {
                return ApplicationDecision(
                    InboxOutcome.UNSUPPORTED, head.copy(blocked = HeadBlock.VERSION_UNSUPPORTED, blockedRevision = incoming.revision), null,
                )
            }
            return ApplicationDecision(InboxOutcome.UNSUPPORTED, null, null)
        }
        val content = checkNotNull(incoming.content)
        val lease = checkNotNull(incoming.lease)
        val code = head.merchantCode
        val reprocessesBlockedVersion = head.blocked == HeadBlock.VERSION_UNSUPPORTED && incoming.revision == head.blockedRevision
        return when {
            incoming.revision > head.highestSeen || reprocessesBlockedVersion -> when {
                // G-4(D-GOV-027 ③①): 소속이 흔들린 Snapshot은 반영하지 않고 기존 head를 막는다(내용·코드·lease·sourceEventId 불변).
                code != null && content.businessId != checkNotNull(prior).appliedContent.businessId -> ApplicationDecision(
                    InboxOutcome.INTEGRITY_CONFLICT, head.copy(blocked = HeadBlock.INTEGRITY_CONFLICT, blockedRevision = incoming.revision), null,
                )
                // G-1·G-2·G-3: 권리는 적용하고, 이미 코드가 있으면 그 코드를 유지한다(D-GOV-019 ③ — PAYMENT는 head 코드를 바꾸지 않는다).
                else -> ApplicationDecision(
                    InboxOutcome.APPLIED,
                    EntitlementHead(
                        head.merchantId, incoming.revision, content.contentHash, incoming.schemaVersion, lease, incoming.eventId, null, null, code ?: content.merchantCode,
                    ),
                    content,
                )
            }
            incoming.revision == head.revision && head.blocked == null -> when {
                content.contentHash == head.contentHash || (code != null && isCodeOnlyChange(content, checkNotNull(prior).appliedContent)) -> when {
                    // G-5·G-6: lease·sourceEventId만 바꾼다. G-6은 검증된 저장 내용·기존 코드 그대로(D-GOV-027 ③②).
                    lease.leaseUntil.isAfter(checkNotNull(head.lease).leaseUntil) ->
                        ApplicationDecision(InboxOutcome.LEASE_EXTENDED, head.copy(lease = lease, sourceEventId = incoming.eventId), null)
                    else -> ApplicationDecision(InboxOutcome.STALE, null, null)
                }
                else -> ApplicationDecision(
                    InboxOutcome.INTEGRITY_CONFLICT, head.copy(blocked = HeadBlock.INTEGRITY_CONFLICT, blockedRevision = incoming.revision), null,
                )
            }
            else -> ApplicationDecision(InboxOutcome.STALE, null, null)
        }
    }

    /**
     * G-6 '저장 내용과 코드만 다름'(§3.5 판정 순서 — 단락 평가): 같은 schemaVersion → 저장 코드를 넣은 copy → 그 hash = 저장 hash.
     * copy가 Domain 계약을 어기면([SnapshotContractViolation]) G-6이 아니다 — 기존 무결성 막힘으로 보낸다(그 밖의 예외는 잡지 않는다).
     */
    private fun isCodeOnlyChange(received: EntitlementContent, stored: EntitlementContent): Boolean {
        if (received.schemaVersion != stored.schemaVersion) return false
        return try {
            received.copy(merchantCode = stored.merchantCode).contentHash == stored.contentHash
        } catch (e: SnapshotContractViolation) {
            false
        }
    }

    /** 이 판정이 바꾼 근거(sourceEventId·저장 내용·막힘 증거)로 적용 뒤 Hold를 계산한다. */
    private fun afterHold(code: String, head: EntitlementHead, incoming: IncomingSnapshot, prior: PriorCodeState, decision: ApplicationDecision): CodeHold? {
        val newHead = decision.newHead ?: head
        val content = incoming.content
        return when {
            // 수락: 새 이벤트가 근거가 된다. APPLIED는 저장 내용도 바뀌고 막힘이 풀린다.
            decision.outcome == InboxOutcome.APPLIED ->
                holdOf(code, newHead, CodeEvidence.Known(checkNotNull(content).merchantCode), checkNotNull(decision.appliedContent), null)
            decision.outcome == InboxOutcome.LEASE_EXTENDED ->
                holdOf(code, newHead, CodeEvidence.Known(checkNotNull(content).merchantCode), prior.appliedContent, null)
            // 새 무결성 막힘: 수신 코드 ≠ H 또는 소속 다름이면 막힘형 증거(G-4·G-7a). 이미 증거가 있으면 첫 증거를 유지한다.
            decision.outcome == InboxOutcome.INTEGRITY_CONFLICT && decision.newHead != null -> {
                val received = checkNotNull(content)
                val evidence = prior.block ?: BlockEvidence(received.merchantCode, received.businessId)
                    .takeIf { it.code != code || it.businessId != prior.appliedContent.businessId }
                holdOf(code, newHead, prior.acceptedCode, prior.appliedContent, evidence)
            }
            // 미지원 버전 막힘·STALE·기록만: 근거가 바뀌지 않는다(미지원 막힘이 사유를 덮어도 막힘 증거는 남는다 — §3.3 '사유 무관').
            else -> holdOf(code, newHead, prior.acceptedCode, prior.appliedContent, prior.block)
        }
    }

    /**
     * 코드 Hold 파생(§3.3 정의, 종류·kind 우선순위 [구현 관례 — MINOR-6]): 막힘형 → BLOCKED(소속 다름 IDENTITY, 아니면 막은 코드 기준).
     * 아니면 적용형 — ⓐ 확인 불가 EVIDENCE_MISSING, ⓐ 코드 ≠ H면 ⓐ 기준, 아니면 ⓑ 저장 코드 ≠ H면 ⓑ 기준. 모두 아니면 Hold 아님.
     */
    fun holdOf(code: String, head: EntitlementHead, accepted: CodeEvidence, stored: EntitlementContent, block: BlockEvidence?): CodeHold? {
        if (head.blocked != null && block != null) {
            return CodeHold(CodeHold.Type.BLOCKED, if (block.businessId != stored.businessId) CodeHold.Kind.IDENTITY else CodeHold.kindOf(block.code))
        }
        return when {
            accepted is CodeEvidence.Missing -> CodeHold(CodeHold.Type.APPLIED, CodeHold.Kind.EVIDENCE_MISSING)
            (accepted as CodeEvidence.Known).code != code -> CodeHold(CodeHold.Type.APPLIED, CodeHold.kindOf(accepted.code))
            stored.merchantCode != code -> CodeHold(CodeHold.Type.APPLIED, CodeHold.kindOf(stored.merchantCode))
            else -> null
        }
    }
}
