package com.paycore.payment.entitlement.domain

import com.paycore.payment.entitlement.domain.PriorCodeState.BlockEvidence
import com.paycore.payment.entitlement.domain.PriorCodeState.CodeEvidence
import com.paycore.payment.entitlement.domain.SnapshotFixture.entitledWithCode
import com.paycore.payment.entitlement.domain.SnapshotFixture.headOf
import com.paycore.payment.entitlement.domain.SnapshotFixture.leaseAt
import com.paycore.payment.entitlement.domain.SnapshotFixture.mapAccount
import com.paycore.payment.entitlement.domain.SnapshotFixture.t0
import java.util.UUID

/**
 * 코드 Hold 판정용 Named Fixture(MCODE-SNAPSHOT-GUARD-001 §4.1 — Test Fixture Policy, src/test 전용). head와 판정 근거([PriorCodeState])를 **업무 상태 이름**으로 만든다:
 * 정상, 적용형 Hold(G-3 뒤 / G-6 뒤), 막힘형 Hold(G-4·G-7a 뒤), 미지원 버전 막힘, 근거 행 없음. 코드 A = [CODE_A](head가 지키는 기존 코드), B = [CODE_B].
 * 값은 Demo — 운영 가맹점 코드 아님. 연관 값(코드·businessId·hash)은 독립 random으로 만들지 않고 같은 내용에서 이름 있는 변경으로만 만든다.
 */
object CodeHoldFixture {
    const val CODE_A = SnapshotFixture.MERCHANT_CODE
    const val CODE_B = "othershop01"
    const val CODE_C = "thirdshop01"

    /** head와 그 head를 판정할 때 Application이 넘기는 근거. */
    data class State(val head: EntitlementHead, val prior: PriorCodeState) {
        fun decide(incoming: IncomingSnapshot) = SnapshotApplicationRule.decide(head, incoming, prior)
    }

    data class Case(val ids: SnapshotFixture.Ids, val terms: SnapshotFixture.TermsIds) {
        fun v4(revision: Long, code: String = CODE_A) = entitledWithCode(ids, terms, revision = revision, code = code)

        fun v3(revision: Long) = SnapshotFixture.entitledWithChannels(ids, terms, revision = revision)

        /** 같은 가맹점(merchantId)인데 businessId가 다른 내용 — 소속이 흔들린 Snapshot(I-4 위반). */
        fun otherBusiness(revision: Long, code: String = CODE_A) = v4(revision, code).copy(businessId = "biz_" + SnapshotFixture.ulid())

        /** 코드 외 권리 필드도 다른 내용(MID 카드 결제수단 정지). */
        fun otherRights(content: EntitlementContent) = content.mapAccount { it.copy(activations = listOf(ActivationEntry("CARD", ActivationStatus.SUSPENDED))) }

        /** 정상: head 코드 A, 마지막 수락 이벤트 코드 A, 저장 내용 코드 A. */
        fun normal(revision: Long = 3): State {
            val content = v4(revision)
            return State(headOf(content), PriorCodeState(CodeEvidence.Known(CODE_A), content, null))
        }

        /** 적용형 Hold(G-3 뒤): head 코드 A 유지, 저장 내용·마지막 수락 이벤트는 [received]의 코드(B 또는 v3 = 코드 없음). */
        fun appliedHeld(received: EntitlementContent): State {
            val head = EntitlementHead(received.merchantId, received.revision, received.contentHash, received.schemaVersion, leaseAt(), UUID.randomUUID().toString(), null, null, CODE_A)
            return State(head, PriorCodeState(CodeEvidence.Known(received.merchantCode), received, null))
        }

        /** 적용형 Hold(G-6 뒤): 저장 내용은 코드 A 그대로, 마지막 수락 이벤트(같은 revision 코드 단독 drift)는 코드 [drift]. */
        fun driftHeld(revision: Long = 3, drift: String = CODE_B): State {
            val normal = normal(revision)
            return State(normal.head.copy(sourceEventId = UUID.randomUUID().toString()), normal.prior.copy(acceptedCode = CodeEvidence.Known(drift)))
        }

        /** 막힘형 Hold(G-4 뒤): 정상 head(rev [revision])가 [blockedRevision]의 코드·소속 막힘 이벤트로 INTEGRITY_CONFLICT. */
        fun blockedHeld(revision: Long = 3, blockedRevision: Long = 4, blockCode: String? = CODE_A, otherBusinessId: Boolean = true): State {
            val normal = normal(revision)
            val businessId = if (otherBusinessId) "biz_" + SnapshotFixture.ulid() else normal.prior.appliedContent.businessId
            return State(
                normal.head.copy(blocked = HeadBlock.INTEGRITY_CONFLICT, blockedRevision = blockedRevision),
                normal.prior.copy(block = BlockEvidence(blockCode, businessId)),
            )
        }

        /** [state]의 head에 더 새 미지원 버전([revision])이 와서 VERSION_UNSUPPORTED로 막힌 상태(근거는 그대로). */
        fun versionBlocked(state: State, revision: Long): State = state.copy(head = state.head.copy(blocked = HeadBlock.VERSION_UNSUPPORTED, blockedRevision = revision))

        /** 근거 이벤트 행을 찾지 못한 head(sourceEventId NULL 또는 행 없음 — Domain에는 둘 다 [CodeEvidence.Missing]). */
        fun evidenceMissing(state: State): State = state.copy(prior = state.prior.copy(acceptedCode = CodeEvidence.Missing))
    }

    fun case() = Case(SnapshotFixture.ids(), SnapshotFixture.termsIds())

    /** 더 긴 lease(MASTER lease 갱신 — leaseSeq + 1). */
    fun longer(seq: Long = 1) = leaseAt(t0.plusSeconds(30L * seq), seq = seq)
}
