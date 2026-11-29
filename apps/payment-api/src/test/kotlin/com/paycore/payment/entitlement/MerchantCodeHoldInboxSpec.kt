package com.paycore.payment.entitlement

import com.paycore.payment.entitlement.EntitlementEnvelopes.T0
import com.paycore.payment.entitlement.EntitlementEnvelopes.body
import com.paycore.payment.entitlement.EntitlementEnvelopes.send
import com.paycore.payment.entitlement.adapter.integration.MicrometerEntitlementMetrics
import com.paycore.payment.entitlement.application.provided.EligibilityDecision
import com.paycore.payment.entitlement.application.provided.EligibilityRefusalReason
import com.paycore.payment.entitlement.application.provided.EligibilityRequest
import com.paycore.payment.entitlement.application.provided.EligibilityUnavailableCause
import com.paycore.payment.entitlement.application.provided.EntitlementEvaluationQuery
import com.paycore.payment.entitlement.application.provided.EntitlementFreshnessQuery
import com.paycore.payment.entitlement.application.provided.MerchantCodeHoldRow
import com.paycore.payment.entitlement.domain.CodeHold
import com.paycore.payment.entitlement.domain.EntitlementContent
import com.paycore.payment.entitlement.domain.Lease
import com.paycore.payment.entitlement.domain.SnapshotFixture
import com.paycore.payment.entitlement.domain.SnapshotFixture.mapAccount
import com.paycore.payment.payment.adapter.persistence.DbAccess
import com.paycore.payment.payment.adapter.web.CapturedLogs
import com.paycore.payment.payment.application.required.MerchantCodePort
import com.paycore.payment.payment.domain.MerchantAccountId
import io.kotest.assertions.withClue
import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import io.micrometer.core.instrument.MeterRegistry
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import org.springframework.transaction.PlatformTransactionManager
import org.springframework.transaction.support.TransactionSynchronization
import org.springframework.transaction.support.TransactionSynchronizationManager
import org.springframework.transaction.support.TransactionTemplate
import org.springframework.web.context.WebApplicationContext
import java.util.UUID

/**
 * MCODE-SNAPSHOT-GUARD-001 §4.2(실제 MySQL·서명 봉투·실제 web adapter) — D-GOV-019 ③(PAYMENT는 기존 코드 유지 + Hold, 코드 불일치만으로 결제를 막지 않음),
 * D-GOV-027 ①(같은 코드의 정상 수신으로 자동 해소)·③①(소속 변경 = 기존 head 막힘)·③②(같은 revision 코드 단독 변경 = lease만 연장 + Hold).
 * 코드 A = 기존 코드, B = MASTER가 잘못 보낸 코드(Demo 값 — 운영 가맹점 코드 아님). 경보 카운터는 같은 컨텍스트의 다른 시험과 공유하므로 **증가분**으로 단언한다.
 */
@EntitlementDbTest
class MerchantCodeHoldInboxSpec(
    private val context: WebApplicationContext,
    private val db: DbAccess,
    private val registry: MeterRegistry,
    private val codes: MerchantCodePort,
    private val eligibility: EntitlementEvaluationQuery,
    private val transactionManager: PlatformTransactionManager,
    private val faults: ProjectionFaultInjector,
    private val freshness: EntitlementFreshnessQuery,
) : BehaviorSpec({

    afterEach { faults.reset() }

    val mvc: MockMvc = MockMvcBuilders.webAppContextSetup(context).build()
    val tx = TransactionTemplate(transactionManager)
    val codeA = SnapshotFixture.MERCHANT_CODE
    val codeB = "othershop01"

    class Merchant {
        val ids = SnapshotFixture.ids()
        val terms = SnapshotFixture.termsIds()

        fun v4(revision: Long, code: String = SnapshotFixture.MERCHANT_CODE) = SnapshotFixture.entitledWithCode(ids, terms, revision = revision, code = code)

        fun v3(revision: Long) = SnapshotFixture.entitledWithChannels(ids, terms, revision = revision)

        fun otherBusiness(revision: Long) = v4(revision).copy(businessId = "biz_" + SnapshotFixture.ulid())
    }

    /** lease 갱신 [seq]번째(leaseSeq + 1마다 lease가 30초씩 길어진다 — MASTER 주기 재발행). */
    fun lease(seq: Long = 0): Lease = SnapshotFixture.leaseAt(T0.plusSeconds(30 * seq), seq = seq)

    fun deliver(content: EntitlementContent, seq: Long = 0, eventId: String = UUID.randomUUID().toString()) = send(mvc, body(content, lease(seq), eventId))

    fun alerts(): Double = registry.find(MicrometerEntitlementMetrics.MERCHANT_CODE_CHANGED_WITH_MID).counter()?.count() ?: 0.0

    /** §3.9 gauge(경보 기준) — 같은 DB의 다른 시험 head도 세므로 **증가분**으로 단언한다. */
    fun holds(): Double = checkNotNull(registry.find(MicrometerEntitlementMetrics.MERCHANT_CODE_HOLDS).gauge()).value()

    /** §3.9 Hold 목록에서 이 가맹점 행(없으면 null). */
    fun holdRow(merchantId: String): MerchantCodeHoldRow? = freshness.merchantCodeHolds().singleOrNull { it.merchantId == merchantId }

    fun rejected(kind: String): Double = registry.find(MicrometerEntitlementMetrics.INBOX_REJECTED).tags("kind", kind).counter()?.count() ?: 0.0

    fun outcomes(merchantId: String): List<String> = db.withApp { c ->
        with(db) { c.rows("SELECT outcome FROM inbox_event WHERE aggregate_id = ? ORDER BY id", merchantId).map { it["outcome"] as String } }
    }

    fun headOf(merchantId: String): Map<String, Any?> = db.withApp { c ->
        with(db) {
            c.rows(
                "SELECT revision, content_hash, merchant_code, blocked_reason, lease_seq, source_event_id FROM entitlement_head WHERE merchant_id = ?", merchantId,
            ).single()
        }
    }

    fun storedCode(merchantId: String, revision: Long): Any? = db.withApp { c ->
        with(db) { c.scalar("SELECT JSON_UNQUOTE(JSON_EXTRACT(payload, '$.merchantCode')) FROM entitlement_snapshot WHERE merchant_id = ? AND revision = ?", merchantId, revision) }
    }

    fun eligible(m: Merchant): EligibilityDecision =
        checkNotNull(tx.execute { eligibility.evaluate(EligibilityRequest(m.ids.mid, m.ids.siteId, "CARD", "KRW"), T0.plusSeconds(5)) })

    fun EntitlementEnvelopes.Response.ack(): Map<String, Any?> {
        status shouldBe 200
        return json!!.properties().associate { (k, v) -> k to (if (v.isBoolean) v.booleanValue() else if (v.isNumber) v.longValue() else v.stringValue()) }
    }

    Given("T-11·T-12·T-13·T-14·T-26: rev 1 (code A) then rev 2 with code B") {
        Then("rights applied, code A kept, the ACK says APPLIED + merchantCodeHeld; renewals, the duplicate and an older revision never add a hold or an alert") {
            val m = Merchant()
            deliver(m.v4(1)).ack()["outcome"] shouldBe "APPLIED"
            val before = alerts()
            val gauge = holds()
            val event = UUID.randomUUID().toString()
            val applied = deliver(m.v4(2, codeB), eventId = event).ack()
            // T-26: Hold 결과의 ACK 키 = 기본 4개 + merchantCodeHeld(outcome은 MASTER가 아는 기본 값).
            applied shouldBe mapOf("consumer" to "payment-api", "eventId" to event, "outcome" to "APPLIED", "appliedRevision" to 2L, "merchantCodeHeld" to true)
            headOf(m.ids.merchantId).let { it["revision"] to it["merchant_code"] } shouldBe (2L to codeA)
            storedCode(m.ids.merchantId, 2) shouldBe codeB // 저장 내용은 받은 그대로(MASTER가 보낸 코드의 증거)
            outcomes(m.ids.merchantId) shouldBe listOf("APPLIED", "APPLIED_CODE_HELD") // P-8: Hold 중 수락은 정상 APPLIED로 기록하지 않는다
            codes.merchantCodeOf(MerchantAccountId(m.ids.mid)) shouldBe codeA
            alerts() shouldBe before + 1
            holds() shouldBe gauge + 1
            // T-12: 같은 rev 2 lease 갱신 5회 — 모두 LEASE_EXTENDED + merchantCodeHeld, inbox LEASE_EXTENDED_CODE_HELD, 경보 없음.
            (1L..5L).map { deliver(m.v4(2, codeB), seq = it).ack().let { a -> a["outcome"] to a["merchantCodeHeld"] } } shouldBe List(5) { "LEASE_EXTENDED" to true }
            outcomes(m.ids.merchantId).takeLast(5) shouldBe List(5) { "LEASE_EXTENDED_CODE_HELD" }
            alerts() shouldBe before + 1
            holds() shouldBe gauge + 1
            // T-13: 같은 eventId 재전송 — DUPLICATE, originalOutcome은 기본 값 + merchantCodeHeld.
            val dup = send(mvc, body(m.v4(2, codeB), lease(0), event)).ack()
            dup shouldBe mapOf("consumer" to "payment-api", "eventId" to event, "outcome" to "DUPLICATE", "appliedRevision" to 2L, "originalOutcome" to "APPLIED", "merchantCodeHeld" to true)
            // T-14: 역순(rev 1) — STALE, head 불변.
            deliver(m.v4(1), seq = 9).ack()["outcome"] shouldBe "STALE"
            headOf(m.ids.merchantId)["merchant_code"] shouldBe codeA
            alerts() shouldBe before + 1
        }

        Then("T-26: the ACK of a normal result has exactly the four base keys; a normal DUPLICATE adds only originalOutcome") {
            val m = Merchant()
            val event = UUID.randomUUID().toString()
            deliver(m.v4(1), eventId = event).ack().keys shouldBe setOf("consumer", "eventId", "outcome", "appliedRevision")
            send(mvc, body(m.v4(1), lease(0), event)).ack().keys shouldBe setOf("consumer", "eventId", "outcome", "appliedRevision", "originalOutcome")
        }
    }

    Given("T-15·T-16: an applied hold across revisions, its resolution and a new hold") {
        Then("rev 3·4 still code B add no alert; rev 5 code A resolves (one INFO log, no code value); rev 6 code B opens a new hold (alert +1)") {
            val m = Merchant()
            deliver(m.v4(1)).ack()
            val before = alerts()
            listOf(2L, 3L, 4L).map { deliver(m.v4(it, codeB)).ack()["merchantCodeHeld"] } shouldBe listOf(true, true, true)
            outcomes(m.ids.merchantId).drop(1) shouldBe List(3) { "APPLIED_CODE_HELD" }
            alerts() shouldBe before + 1
            CapturedLogs().use { logs ->
                deliver(m.v4(5)).ack().let { it["outcome"] to it.containsKey("merchantCodeHeld") } shouldBe ("APPLIED" to false)
                logs.lines().count { it.contains("merchant code hold resolved") } shouldBe 1
                logs.lines().none { it.contains(codeA) || it.contains(codeB) } shouldBe true // T-25
            }
            alerts() shouldBe before + 1
            holdRow(m.ids.merchantId) shouldBe null
            val reopened = UUID.randomUUID().toString()
            deliver(m.v4(6, codeB), eventId = reopened).ack()["merchantCodeHeld"] shouldBe true
            alerts() shouldBe before + 2
            // BR-PAY-137: 해소 뒤 다시 온 불일치는 새 Hold — 목록 시작은 rev 6(해소한 rev 5 정상 수락 뒤 첫 Hold 행).
            holdRow(m.ids.merchantId) shouldBe MerchantCodeHoldRow(m.ids.merchantId, CodeHold.Type.APPLIED, CodeHold.Kind.REPLACED, 6, reopened)
        }
    }

    Given("T-17·T-18: payments during a hold") {
        Then("the code read by create·replay·GET·webhook is code A and creation is Allowed on the rev 2 rights; a suspended MID in the same snapshot is refused (rights applied)") {
            val m = Merchant()
            deliver(m.v4(1)).ack()
            deliver(m.v4(2, codeB)).ack()["merchantCodeHeld"] shouldBe true
            codes.merchantCodeOf(MerchantAccountId(m.ids.mid)) shouldBe codeA
            eligible(m).shouldBeInstanceOf<EligibilityDecision.Allowed>().snapshotVersion shouldBe "es1:${m.ids.merchantId}:2"
            deliver(m.v4(3, codeB).mapAccount { it.copy(blocked = true) }).ack()["merchantCodeHeld"] shouldBe true
            eligible(m) shouldBe EligibilityDecision.Refused(EligibilityRefusalReason.MERCHANT_SUSPENDED)
            codes.merchantCodeOf(MerchantAccountId(m.ids.mid)) shouldBe codeA
        }
    }

    Given("T-19: concurrent deliveries of rev 2 and rev 3 both with code B (separate connections)") {
        Then("the head lock serialises them: one alert, head rev 3 with code A") {
            val m = Merchant()
            deliver(m.v4(1)).ack()
            val before = alerts()
            val gauge = holds()
            concurrently(2) { i -> deliver(m.v4(2L + i, codeB)).status }.map { it.getOrThrow() } shouldBe listOf(200, 200)
            alerts() shouldBe before + 1
            holds() shouldBe gauge + 1
            headOf(m.ids.merchantId).let { it["revision"] to it["merchant_code"] } shouldBe (3L to codeA)
        }
    }

    Given("T-19b: a same-revision drift renewal (G-6) racing a higher revision") {
        Then("drift vs rev 2 code B: exactly one OPENED in any order; drift vs rev 2 code A: at most one OPENED and one RESOLVED, ending normal") {
            repeat(3) { round ->
                withClue("round $round code B") {
                    val m = Merchant()
                    deliver(m.v4(1)).ack()
                    val before = alerts()
                    val gauge = holds()
                    concurrently(2) { i -> if (i == 0) deliver(m.v4(1, codeB), seq = 1).status else deliver(m.v4(2, codeB)).status }.map { it.getOrThrow() } shouldBe listOf(200, 200)
                    alerts() shouldBe before + 1
                    holds() shouldBe gauge + 1
                    headOf(m.ids.merchantId).let { it["revision"] to it["merchant_code"] } shouldBe (2L to codeA)
                }
                withClue("round $round code A") {
                    val m = Merchant()
                    deliver(m.v4(1)).ack()
                    val before = alerts()
                    val gauge = holds()
                    CapturedLogs().use { logs ->
                        concurrently(2) { i -> if (i == 0) deliver(m.v4(1, codeB), seq = 1).status else deliver(m.v4(2)).status }.map { it.getOrThrow() } shouldBe listOf(200, 200)
                        val opened = alerts() - before
                        val resolved = logs.lines().count { it.contains("merchant code hold resolved") && it.contains(m.ids.merchantId) }
                        (opened to resolved) shouldBe (if (opened == 1.0) 1.0 to 1 else 0.0 to 0)
                    }
                    headOf(m.ids.merchantId).let { it["revision"] to it["merchant_code"] } shouldBe (2L to codeA)
                    holds() shouldBe gauge // 어느 순서든 끝은 정상(ⓧ 먼저면 OPENED 뒤 RESOLVED, ⓨ 먼저면 ⓧ STALE)
                    deliver(m.v4(2), seq = 7).ack().containsKey("merchantCodeHeld") shouldBe false
                }
            }
        }
    }

    Given("T-21 (G-4, D-GOV-027 ③①): rev 2 with another businessId") {
        Then("the head is blocked (new payments unavailable), the code stays A, renewals of rev 2 are STALE without alert, a normal rev 3 unblocks") {
            val m = Merchant()
            deliver(m.v4(1)).ack()
            val before = alerts()
            val gauge = holds()
            deliver(m.otherBusiness(2)).ack().let { it["outcome"] to it.containsKey("merchantCodeHeld") } shouldBe ("INTEGRITY_CONFLICT" to false)
            headOf(m.ids.merchantId).let { listOf(it["revision"], it["blocked_reason"], it["merchant_code"]) } shouldBe listOf(1L, "INTEGRITY_CONFLICT", codeA)
            eligible(m) shouldBe EligibilityDecision.Unavailable(EligibilityUnavailableCause.VERSION_UNSUPPORTED)
            codes.merchantCodeOf(MerchantAccountId(m.ids.mid)) shouldBe codeA
            alerts() shouldBe before + 1
            holds() shouldBe gauge + 1
            holdRow(m.ids.merchantId)?.let { it.type to it.kind } shouldBe (CodeHold.Type.BLOCKED to CodeHold.Kind.IDENTITY)
            deliver(m.otherBusiness(2), seq = 1).ack()["outcome"] shouldBe "STALE"
            alerts() shouldBe before + 1
            holds() shouldBe gauge + 1
            deliver(m.v4(3)).ack().let { listOf(it["outcome"], it["appliedRevision"], it.containsKey("merchantCodeHeld")) } shouldBe listOf("APPLIED", 3L, false)
            headOf(m.ids.merchantId).let { it["blocked_reason"] to it["merchant_code"] } shouldBe (null to codeA)
            eligible(m).shouldBeInstanceOf<EligibilityDecision.Allowed>()
            holds() shouldBe gauge
        }
    }

    Given("T-21b (m-2, D-GOV-027 ③②): rev 1 (A) then the same rev 1 with code B renewed five times") {
        Then("five LEASE_EXTENDED + merchantCodeHeld ACKs, five LEASE_EXTENDED_CODE_HELD rows, one alert; content·code kept, lease extended, payments allowed; the original hash resolves") {
            val m = Merchant()
            deliver(m.v4(1)).ack()
            val hash = headOf(m.ids.merchantId)["content_hash"]
            val before = alerts()
            val gauge = holds()
            (1L..5L).map { deliver(m.v4(1, codeB), seq = it).ack().let { a -> a["outcome"] to a["merchantCodeHeld"] } } shouldBe List(5) { "LEASE_EXTENDED" to true }
            outcomes(m.ids.merchantId).drop(1) shouldBe List(5) { "LEASE_EXTENDED_CODE_HELD" }
            alerts() shouldBe before + 1
            headOf(m.ids.merchantId).let { listOf(it["revision"], it["content_hash"], it["merchant_code"], it["blocked_reason"], it["lease_seq"]) } shouldBe listOf(1L, hash, codeA, null, 5L)
            storedCode(m.ids.merchantId, 1) shouldBe codeA
            eligible(m).shouldBeInstanceOf<EligibilityDecision.Allowed>()
            codes.merchantCodeOf(MerchantAccountId(m.ids.mid)) shouldBe codeA
            holds() shouldBe gauge + 1
            CapturedLogs().use { logs ->
                deliver(m.v4(1), seq = 6).ack().let { it["outcome"] to it.containsKey("merchantCodeHeld") } shouldBe ("LEASE_EXTENDED" to false)
                logs.lines().count { it.contains("merchant code hold resolved") } shouldBe 1
            }
            holds() shouldBe gauge
        }
    }

    Given("T-21c: after a G-3 hold (stored code B) the same revision comes back with code A") {
        Then("it is still held (LEASE_EXTENDED_CODE_HELD, no resolution log); a higher revision with code A resolves") {
            val m = Merchant()
            deliver(m.v4(1)).ack()
            val gauge = holds()
            deliver(m.v4(2, codeB)).ack()["merchantCodeHeld"] shouldBe true
            CapturedLogs().use { logs ->
                deliver(m.v4(2), seq = 1).ack().let { it["outcome"] to it["merchantCodeHeld"] } shouldBe ("LEASE_EXTENDED" to true)
                logs.lines().none { it.contains("merchant code hold resolved") } shouldBe true
            }
            outcomes(m.ids.merchantId).last() shouldBe "LEASE_EXTENDED_CODE_HELD"
            holds() shouldBe gauge + 1
            deliver(m.v4(3)).ack().containsKey("merchantCodeHeld") shouldBe false
            holds() shouldBe gauge
        }
    }

    Given("T-20: a failure injected after each storage point while opening a hold") {
        listOf(ProjectionFaultPoint.INBOX_INSERT, ProjectionFaultPoint.SNAPSHOT_INSERT, ProjectionFaultPoint.HEAD_UPDATE).forEach { point ->
            Then("a failure after $point rolls back (5xx, no alert); the resend opens the hold exactly once") {
                val m = Merchant()
                deliver(m.v4(1)).ack()
                val before = alerts()
                val gauge = holds()
                val b = body(m.v4(2, codeB), lease(0))
                faults.after(point) { throw IllegalStateException("injected after $point") }
                runCatching { send(mvc, b) }.getOrNull()?.status?.let { (it >= 500) shouldBe true }
                faults.reset()
                outcomes(m.ids.merchantId) shouldBe listOf("APPLIED")
                alerts() shouldBe before
                holds() shouldBe gauge // rollback — Hold가 남지 않는다
                send(mvc, b).ack()["merchantCodeHeld"] shouldBe true
                alerts() shouldBe before + 1
                holds() shouldBe gauge + 1
            }
        }
    }

    Given("T-13b: the duplicate of a G-6 result") {
        Then("DUPLICATE with originalOutcome LEASE_EXTENDED + merchantCodeHeld; head and alerts unchanged") {
            val m = Merchant()
            deliver(m.v4(1)).ack()
            val event = UUID.randomUUID().toString()
            deliver(m.v4(1, codeB), seq = 1, eventId = event).ack()["merchantCodeHeld"] shouldBe true
            val before = Triple(alerts(), headOf(m.ids.merchantId), holds())
            send(mvc, body(m.v4(1, codeB), lease(1), event)).ack().let { listOf(it["outcome"], it["originalOutcome"], it["merchantCodeHeld"]) } shouldBe
                listOf("DUPLICATE", "LEASE_EXTENDED", true)
            Triple(alerts(), headOf(m.ids.merchantId), holds()) shouldBe before
        }
    }

    Given("T-10 (NIT-E): a code head whose source event cannot be found (source_event_id NULL / pointing at no inbox row)") {
        Then("a same-hash renewal with stored code A is a plain LEASE_EXTENDED (the new source event resolves the evidence-missing hold)") {
            listOf<String?>(null, UUID.randomUUID().toString()).forEach { source ->
                withClue(source ?: "NULL") {
                    val m = Merchant()
                    deliver(m.v4(1)).ack()
                    // Invalid 상태 의도: 정상 경로(Inbox 적용)에서는 생기지 않는 '근거 이벤트 행 없음'을 root로 만든다(NULL = ⓘ, 없는 eventId = ⓙ — MINOR-5 fail-safe 확인용).
                    db.withRoot { c -> with(db) { c.update("UPDATE ${db.databaseName}.entitlement_head SET source_event_id = ? WHERE merchant_id = ?", source, m.ids.merchantId) } }
                    holdRow(m.ids.merchantId)?.kind shouldBe CodeHold.Kind.EVIDENCE_MISSING
                    deliver(m.v4(1), seq = 1).ack().let { it["outcome"] to it.containsKey("merchantCodeHeld") } shouldBe ("LEASE_EXTENDED" to false)
                    holdRow(m.ids.merchantId) shouldBe null
                }
            }
        }

        Then("② a normal higher revision with code A is APPLIED and resolves (the new source event is the evidence)") {
            listOf<String?>(null, UUID.randomUUID().toString()).forEach { source ->
                withClue(source ?: "NULL") {
                    val m = Merchant()
                    deliver(m.v4(1)).ack()
                    // Invalid 상태 의도: 정상 경로(Inbox 적용)에서는 생기지 않는 '근거 이벤트 행 없음'을 root로 만든다(NULL = ⓘ, 없는 eventId = ⓙ — MINOR-5 fail-safe 확인용).
                    db.withRoot { c -> with(db) { c.update("UPDATE ${db.databaseName}.entitlement_head SET source_event_id = ? WHERE merchant_id = ?", source, m.ids.merchantId) } }
                    CapturedLogs().use { logs ->
                        deliver(m.v4(2)).ack().let { it["outcome"] to it.containsKey("merchantCodeHeld") } shouldBe ("APPLIED" to false)
                        logs.lines().count { it.contains("merchant code hold resolved") && it.contains(m.ids.merchantId) } shouldBe 1
                    }
                    holdRow(m.ids.merchantId) shouldBe null
                }
            }
        }

        Then("T-10′ (contrast): with stored code B (after G-3) the same-hash renewal stays held — LEASE_EXTENDED_CODE_HELD, KIND_CHANGED (INFO), no alert") {
            listOf<String?>(null, UUID.randomUUID().toString()).forEach { source ->
                withClue(source ?: "NULL") {
                    val m = Merchant()
                    deliver(m.v4(1)).ack()
                    deliver(m.v4(2, codeB)).ack()["merchantCodeHeld"] shouldBe true
                    // Invalid 상태 의도: 정상 경로(Inbox 적용)에서는 생기지 않는 '근거 이벤트 행 없음'을 root로 만든다(NULL = ⓘ, 없는 eventId = ⓙ — MINOR-5 fail-safe 확인용).
                    db.withRoot { c -> with(db) { c.update("UPDATE ${db.databaseName}.entitlement_head SET source_event_id = ? WHERE merchant_id = ?", source, m.ids.merchantId) } }
                    val before = alerts()
                    CapturedLogs().use { logs ->
                        deliver(m.v4(2, codeB), seq = 1).ack().let { it["outcome"] to it["merchantCodeHeld"] } shouldBe ("LEASE_EXTENDED" to true)
                        logs.lines().count { it.contains("merchant code hold kind changed") && it.contains(m.ids.merchantId) } shouldBe 1
                    }
                    alerts() shouldBe before
                    outcomes(m.ids.merchantId).last() shouldBe "LEASE_EXTENDED_CODE_HELD"
                    holdRow(m.ids.merchantId)?.let { it.type to it.kind } shouldBe (CodeHold.Type.APPLIED to CodeHold.Kind.REPLACED)
                }
            }
        }
    }

    Given("T-10b (MINOR-B·NIT-D·NIT-E): a code head without its stored content") {
        Then("each delivery is refused as a receive failure (503, rollback), STORED_CONTENT_MISSING +1 per delivery, no retry; the stored duplicate is still answered first") {
            listOf<String?>(null, UUID.randomUUID().toString()).forEach { source ->
                withClue(source ?: "NULL") {
                    val m = Merchant()
                    // Invalid 상태 의도: 저장 내용(entitlement_snapshot) 없는 코드 head를 root로 직접 넣는다 — 정상 경로에서는 head와 저장 내용이 같은 TX로 쓰여 생기지 않는다(MINOR-B·T-10b).
                    db.withRoot { c ->
                        with(db) {
                            c.update(
                                "INSERT INTO ${db.databaseName}.entitlement_head (merchant_id, revision, content_hash, schema_version, issued_at, lease_seq, lease_until, applied_at, version, merchant_code, source_event_id) " +
                                    "VALUES (?, 1, ?, 4, ?, 0, ?, ?, 0, ?, ?)",
                                m.ids.merchantId, m.v4(1).contentHash, java.sql.Timestamp.from(T0), java.sql.Timestamp.from(T0.plusSeconds(60)), java.sql.Timestamp.from(T0), codeA, source,
                            )
                        }
                    }
                    val before = rejected("STORED_CONTENT_MISSING")
                    val b = body(m.v4(2), lease(0))
                    CapturedLogs().use { logs ->
                        send(mvc, b).status shouldBe 503
                        send(mvc, b).status shouldBe 503
                        logs.lines().count { it.contains("stored content missing") && it.contains(m.ids.merchantId) } shouldBe 2
                    }
                    rejected("STORED_CONTENT_MISSING") shouldBe before + 2
                    outcomes(m.ids.merchantId) shouldBe emptyList()
                    headOf(m.ids.merchantId)["revision"] shouldBe 1L
                    // MINOR-C: 이 head는 gauge·목록에 EVIDENCE_MISSING으로 보인다(수신으로는 풀리지 않으므로).
                    holdRow(m.ids.merchantId) shouldBe MerchantCodeHoldRow(m.ids.merchantId, CodeHold.Type.APPLIED, CodeHold.Kind.EVIDENCE_MISSING, null, null)
                }
            }
        }

        Then("NIT-D: a stored eventId is answered DUPLICATE before the stored content is read; a new eventId is then refused") {
            val m = Merchant()
            val event = UUID.randomUUID().toString()
            val b = body(m.v4(1), lease(0), event)
            send(mvc, b).ack()["outcome"] shouldBe "APPLIED"
            // Invalid 상태 의도: 정상 적용 뒤 저장 내용 행만 root로 지운다(append-only 표 — 정상 경로에서는 불가) — 같은 eventId는 저장 내용을 읽기 전에 DUPLICATE로 답하는지 본다(NIT-D).
            db.withRoot { c -> with(db) { c.update("DELETE FROM ${db.databaseName}.entitlement_snapshot WHERE merchant_id = ? AND revision = 1", m.ids.merchantId) } }
            val before = rejected("STORED_CONTENT_MISSING")
            send(mvc, b).ack().let { it["outcome"] to it["originalOutcome"] } shouldBe ("DUPLICATE" to "APPLIED")
            rejected("STORED_CONTENT_MISSING") shouldBe before
            deliver(m.v4(1), seq = 1).status shouldBe 503
            rejected("STORED_CONTENT_MISSING") shouldBe before + 1
            outcomes(m.ids.merchantId) shouldBe listOf("APPLIED")
        }
    }

    Given("T-20b (MAJOR-3): the response of the hold-opening rev 2 is lost after the commit (commit outcome unknown)") {
        Then("the DB applied it once; the resend is DUPLICATE + merchantCodeHeld; the gauge and the list show the hold even though the alert counter missed it") {
            val m = Merchant()
            deliver(m.v4(1)).ack()
            val before = alerts()
            val gauge = holds()
            val event = UUID.randomUUID().toString()
            val b = body(m.v4(2, codeB), lease(0), event)
            faults.after(ProjectionFaultPoint.HEAD_UPDATE) {
                TransactionSynchronizationManager.registerSynchronization(
                    object : TransactionSynchronization {
                        override fun afterCommit() = throw IllegalStateException("injected response loss after commit")
                    },
                )
            }
            send(mvc, b).status shouldBe 503
            faults.reset()
            outcomes(m.ids.merchantId) shouldBe listOf("APPLIED", "APPLIED_CODE_HELD")
            send(mvc, b).ack().let { listOf(it["outcome"], it["originalOutcome"], it["merchantCodeHeld"]) } shouldBe listOf("DUPLICATE", "APPLIED", true)
            outcomes(m.ids.merchantId) shouldBe listOf("APPLIED", "APPLIED_CODE_HELD")
            // 카운터는 커밋 뒤 단계가 유실돼 오르지 않았다(보조 신호) — 경보 기준은 gauge(BR-PAY-141).
            alerts() shouldBe before
            holds() shouldBe gauge + 1
            holdRow(m.ids.merchantId) shouldBe MerchantCodeHoldRow(m.ids.merchantId, CodeHold.Type.APPLIED, CodeHold.Kind.REPLACED, 2, event)
        }
    }

    Given("T-25: the hold logs and metrics never carry a code value") {
        Then("opened (ERROR), kind changed (INFO) and resolved (INFO) log the type·kind·ids only; no meter tag carries a code") {
            val m = Merchant()
            deliver(m.v4(1)).ack()
            CapturedLogs().use { logs ->
                deliver(m.v4(2, codeB)).ack()["merchantCodeHeld"] shouldBe true
                deliver(m.v3(3)).ack()["merchantCodeHeld"] shouldBe true
                deliver(m.v4(4)).ack().containsKey("merchantCodeHeld") shouldBe false
                val mine = logs.lines().filter { it.contains(m.ids.merchantId) }
                listOf("merchant code hold opened", "merchant code hold kind changed", "merchant code hold resolved").map { k -> mine.count { it.contains(k) } } shouldBe listOf(1, 1, 1)
                mine.none { it.contains(codeA) || it.contains(codeB) } shouldBe true
            }
            registry.meters.filter { it.id.name.startsWith("paycore.payment.entitlement") }
                .flatMap { it.id.tags }.none { it.value.contains(codeA) || it.value.contains(codeB) } shouldBe true
        }
    }
})
