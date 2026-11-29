package com.paycore.payment.entitlement.application

import com.paycore.payment.entitlement.application.provided.InboundSnapshotEnvelope
import com.paycore.payment.entitlement.application.provided.ReceiveEntitlementSnapshotUseCase
import com.paycore.payment.entitlement.application.provided.ReceiveFailure
import com.paycore.payment.entitlement.application.provided.ReceiveResult
import com.paycore.payment.entitlement.application.required.EntitlementClock
import com.paycore.payment.entitlement.application.required.EntitlementMetrics
import com.paycore.payment.entitlement.application.required.EntitlementPersistenceFailure
import com.paycore.payment.entitlement.application.required.EntitlementProjectionStore
import com.paycore.payment.entitlement.application.required.InboxRecord
import com.paycore.payment.entitlement.domain.CodeHold
import com.paycore.payment.entitlement.domain.CodeHoldTransition
import com.paycore.payment.entitlement.domain.EntitlementHead
import com.paycore.payment.entitlement.domain.InboxOutcome
import com.paycore.payment.entitlement.domain.PriorCodeState
import com.paycore.payment.entitlement.domain.SnapshotApplicationRule
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service
import org.springframework.transaction.CannotCreateTransactionException
import org.springframework.transaction.PlatformTransactionManager
import org.springframework.transaction.UnexpectedRollbackException
import java.time.temporal.ChronoUnit

/**
 * Inbox 수신(MASTER-SNAPSHOT-001 명세 §5.1, A03). PAYMENT 로컬 TX(READ COMMITTED) 하나에서:
 * ```
 * head IODKU(없으면 revision 0) → head FOR UPDATE → inbox (consumer, eventId) 조회
 *   있으면: 같은 원문이면 DUPLICATE(저장 outcome 대신 현재 head revision 응답), 다른 원문이면 EventIdConflict(계약 오류)
 *   없으면: (head에 코드가 있으면) 판정 근거 읽기 → 적용 규칙 → inbox INSERT → (APPLIED) revision별 내용 + 새 MID 소속 → head UPDATE
 * COMMIT → 결과(ACK)
 * ```
 * 같은 Merchant의 이벤트는 head 잠금으로 직렬화되므로 조회 뒤 INSERT가 경쟁하지 않는다(다른 Merchant가 같은 eventId를 쓰는 비정상 경합은
 * UNIQUE(consumer, event_id) 충돌 → 새 TX에서 재판정으로 수렴). 교착·충돌은 새 TX로 같은 의도를 다시 실행한다.
 *
 * 가맹점 코드 방어(MCODE-SNAPSHOT-GUARD-001 §3.2 — D-GOV-019 ③): head에 코드가 있으면 중복 eventId 확인 **뒤**(NIT-D) 같은 잠금 아래에서 판정 근거([PriorCodeState])를 읽는다 —
 * head.revision 저장 내용(없으면 [EntitlementStoredContentMissing] — 수신 거부, 재시도 없음), 마지막 수락 이벤트의 원문 코드(없으면 확인 불가), 막힌 head면 막힘형 증거.
 * 코드 Hold 경보(카운터 + ERROR)는 커밋된 OPENED에서만, 종류 변경·해소는 INFO. 로그·지표에 코드 값을 넣지 않는다.
 */
@Service
class EntitlementInboxService(
    transactionManager: PlatformTransactionManager,
    private val store: EntitlementProjectionStore,
    private val clock: EntitlementClock,
    private val metrics: EntitlementMetrics,
) : ReceiveEntitlementSnapshotUseCase {

    private val transactions = EntitlementLocalTransactions(transactionManager, MAX_ATTEMPTS)
    private val log = LoggerFactory.getLogger(EntitlementInboxService::class.java)

    override fun receive(envelope: InboundSnapshotEnvelope): ReceiveResult {
        val s = envelope.snapshot
        val committed = try {
            transactions.execute(::isRetryable) { once(envelope) }
        } catch (e: EntitlementCommitOutcomeUnknownException) {
            throw ReceiveFailure("commit outcome unknown", e)
        } catch (e: EntitlementPersistenceFailure) {
            throw ReceiveFailure("temporarily unavailable", e)
        } catch (e: CannotCreateTransactionException) {
            throw ReceiveFailure("temporarily unavailable", e)
        } catch (e: UnexpectedRollbackException) {
            throw ReceiveFailure("temporarily unavailable", e)
        } catch (e: EntitlementStoredContentMissing) {
            // MINOR-B·NIT-D: 재전송마다 +1·ERROR 1건(회복될 때까지 재시도 주기만큼 쌓인다 — 경보는 카운터 증가율로 묶는다). merchantId만 남기고 코드·원문은 넣지 않는다.
            metrics.inboxRejected("STORED_CONTENT_MISSING")
            log.error(
                "entitlement snapshot refused: stored content missing for a head with a merchant code eventId={} merchantId={} revision={} (no automatic recovery — check PAYMENT data)",
                EntitlementLogValues.safe(s.eventId), EntitlementLogValues.safe(s.merchantId), s.revision,
            )
            throw ReceiveFailure("stored content missing", e)
        }
        val result = committed.result
        when (result) {
            is ReceiveResult.Stored -> {
                metrics.inboxOutcome(result.outcome)
                when (result.outcome) {
                    InboxOutcome.INTEGRITY_CONFLICT -> log.error(
                        "entitlement snapshot integrity conflict eventId={} merchantId={} revision={} (same revision, different content — head blocked)",
                        EntitlementLogValues.safe(s.eventId), EntitlementLogValues.safe(s.merchantId), s.revision,
                    )
                    InboxOutcome.UNSUPPORTED -> log.warn(
                        "entitlement snapshot schema unsupported eventId={} merchantId={} revision={} schemaVersion={} appliedRevision={}",
                        EntitlementLogValues.safe(s.eventId), EntitlementLogValues.safe(s.merchantId), s.revision, s.schemaVersion, result.appliedRevision,
                    )
                    else -> log.info(
                        "entitlement snapshot received eventId={} merchantId={} revision={} outcome={} appliedRevision={}",
                        EntitlementLogValues.safe(s.eventId), EntitlementLogValues.safe(s.merchantId), s.revision, result.outcome, result.appliedRevision,
                    )
                }
            }
            ReceiveResult.EventIdConflict -> {
                metrics.inboxRejected("EVENT_ID_CONFLICT")
                log.error("entitlement snapshot eventId reused with a different body eventId={} merchantId={}", EntitlementLogValues.safe(s.eventId), EntitlementLogValues.safe(s.merchantId))
            }
        }
        val hold = committed.holdAfter
        when (committed.transition) {
            // MCODE-SNAPSHOT-GUARD-001 §3.9: 커밋된 OPENED에서만 센다(재시도·rollback·DUPLICATE는 세지 않는다 — 보조 신호, 경보 기준은 Hold gauge).
            CodeHoldTransition.OPENED -> {
                metrics.merchantCodeChangedWithMid()
                log.error(
                    "merchant code hold opened type={} kind={} eventId={} merchantId={} revision={} (PAYMENT keeps the existing code — check MASTER)",
                    hold?.type, hold?.kind, EntitlementLogValues.safe(s.eventId), EntitlementLogValues.safe(s.merchantId), s.revision,
                )
            }
            CodeHoldTransition.KIND_CHANGED -> log.info(
                "merchant code hold kind changed type={} kind={} eventId={} merchantId={} revision={}",
                hold?.type, hold?.kind, EntitlementLogValues.safe(s.eventId), EntitlementLogValues.safe(s.merchantId), s.revision,
            )
            CodeHoldTransition.RESOLVED -> log.info(
                "merchant code hold resolved eventId={} merchantId={} revision={} (same code received and verified — D-GOV-027 ①)",
                EntitlementLogValues.safe(s.eventId), EntitlementLogValues.safe(s.merchantId), s.revision,
            )
            CodeHoldTransition.CONTINUED, CodeHoldTransition.NONE -> Unit
        }
        return result
    }

    /** 한 TX의 결과와 그 TX의 코드 Hold 전이(경보·로그는 커밋 뒤에만 — [receive]). */
    private data class Committed(val result: ReceiveResult, val transition: CodeHoldTransition = CodeHoldTransition.NONE, val holdAfter: CodeHold? = null)

    private fun once(envelope: InboundSnapshotEnvelope): Committed {
        val s = envelope.snapshot
        val now = clock.now().truncatedTo(ChronoUnit.MILLIS)
        val head = store.lockHeadForUpdate(s.merchantId)
        store.findInbox(CONSUMER, s.eventId)?.let { stored ->
            return if (stored.payloadSha256 == envelope.rawSha256) {
                Committed(ReceiveResult.Stored(CONSUMER, InboxOutcome.DUPLICATE, head.revision, stored.outcome))
            } else {
                Committed(ReceiveResult.EventIdConflict)
            }
        }
        val prior = head.merchantCode?.let { code -> priorCodeState(head, code) }
        val decision = SnapshotApplicationRule.decide(head, s, prior)
        val after = decision.newHead ?: head
        store.insertInbox(
            InboxRecord(
                consumer = CONSUMER, eventId = s.eventId, eventType = envelope.eventType, schemaVersion = s.schemaVersion, aggregateId = s.merchantId,
                aggregateVersion = s.revision, outcome = decision.outcome, headRevisionAfter = after.revision, payload = envelope.rawBody,
                payloadSha256 = envelope.rawSha256, receivedAt = now,
            ),
        )
        decision.appliedContent?.let { content ->
            store.insertSnapshot(content, s.schemaVersion)
            store.recordMidOwners(s.merchantId, content.accounts.map { it.mid }, now)
        }
        decision.newHead?.let { store.updateHead(it, now) }
        return Committed(ReceiveResult.Stored(CONSUMER, decision.outcome, after.revision), decision.codeHold, decision.holdAfter)
    }

    /** §3.2 판정 근거(head X 잠금 아래 비잠금 읽기). sourceEventId가 NULL이거나 그 행이 없으면 ⓐ 확인 불가(fail-safe — Hold로 판정). */
    private fun priorCodeState(head: EntitlementHead, code: String): PriorCodeState {
        val stored = store.findSnapshot(head.merchantId, head.revision) ?: throw EntitlementStoredContentMissing()
        val source = head.sourceEventId?.let { store.findInboxCode(CONSUMER, it) }
        val accepted = source?.let { PriorCodeState.CodeEvidence.Known(it.merchantCode) } ?: PriorCodeState.CodeEvidence.Missing
        val block = if (head.blocked != null && source != null) {
            store.findFirstCodeBlock(head.merchantId, source.inboxId, head.revision, code, stored.businessId)
        } else {
            null
        }
        return PriorCodeState(accepted, stored, block)
    }

    private fun isRetryable(e: RuntimeException): Boolean =
        e is EntitlementPersistenceFailure.Deadlock || e is EntitlementPersistenceFailure.OptimisticConflict ||
            e is EntitlementPersistenceFailure.UniqueConflict

    companion object {
        /** 이 수신자의 이름(Inbox consumer, ACK consumer). */
        const val CONSUMER = "payment-api"
        private const val MAX_ATTEMPTS = 3
    }
}
