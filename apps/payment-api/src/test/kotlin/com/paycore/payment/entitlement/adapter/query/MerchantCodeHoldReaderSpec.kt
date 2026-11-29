package com.paycore.payment.entitlement.adapter.query

import com.paycore.payment.entitlement.EntitlementDbTest
import com.paycore.payment.entitlement.EntitlementEnvelopes.T0
import com.paycore.payment.entitlement.EntitlementEnvelopes.body
import com.paycore.payment.entitlement.EntitlementEnvelopes.envelope
import com.paycore.payment.entitlement.EntitlementEnvelopes.send
import com.paycore.payment.entitlement.adapter.integration.MicrometerEntitlementMetrics
import com.paycore.payment.entitlement.adapter.persistence.InboxCodeEvidenceSql
import com.paycore.payment.entitlement.application.provided.EntitlementFreshnessQuery
import com.paycore.payment.entitlement.application.provided.MerchantCodeHoldRow
import com.paycore.payment.entitlement.domain.CodeHold.Kind
import com.paycore.payment.entitlement.domain.CodeHold.Type
import com.paycore.payment.entitlement.domain.CodeHoldFixture
import com.paycore.payment.entitlement.domain.CodeHoldFixture.CODE_A
import com.paycore.payment.entitlement.domain.CodeHoldFixture.CODE_B
import com.paycore.payment.entitlement.domain.EntitlementContent
import com.paycore.payment.entitlement.domain.SnapshotFixture
import com.paycore.payment.payment.adapter.persistence.DbAccess
import io.kotest.assertions.withClue
import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe
import io.micrometer.core.instrument.MeterRegistry
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import org.springframework.web.context.WebApplicationContext
import java.util.UUID

/**
 * MCODE-SNAPSHOT-GUARD-001 T-28(§3.9 gauge·Hold 목록 Reader — MAJOR-2·MINOR-5·MINOR-A·MINOR-C). 열 가맹점을 **실제 서명 Inbox**로 만들고(⑦·⑩만 root로 근거 행을 없앤다 —
 * 정상 경로에서는 생기지 않는 Invalid 상태를 일부러 만드는 것), 목록은 이 시험이 만든 merchantId로 거르고 gauge는 시험 전 값 대비 **증가분**으로 단언한다
 * (같은 DB의 다른 시험·Demo 데이터와 독립). 기대 종류·kind는 §3.3 정의·우선순위(Domain `SnapshotApplicationRule.holdOf`)와 같다. 코드 값은 Demo.
 */
@EntitlementDbTest
class MerchantCodeHoldReaderSpec(
    private val context: WebApplicationContext,
    private val db: DbAccess,
    private val registry: MeterRegistry,
    private val query: EntitlementFreshnessQuery,
) : BehaviorSpec({

    val mvc = MockMvcBuilders.webAppContextSetup(context).build()

    fun lease(seq: Long = 0) = SnapshotFixture.leaseAt(T0.plusSeconds(30 * seq), seq = seq)

    /** 서명 봉투로 보내고 200을 확인한다. 보낸 eventId를 돌려준다. */
    fun deliver(content: EntitlementContent, seq: Long = 0): String {
        val event = UUID.randomUUID().toString()
        send(mvc, body(content, lease(seq), event)).status shouldBe 200
        return event
    }

    fun unsupported(merchantId: String, revision: Long) {
        val b = envelope(UUID.randomUUID().toString(), SnapshotFixture.UNSUPPORTED_SCHEMA_VERSION, merchantId, revision, """{"futureField":true}""")
        send(mvc, b).status shouldBe 200
    }

    fun gauge(): Double = checkNotNull(registry.find(MicrometerEntitlementMetrics.MERCHANT_CODE_HOLDS).gauge()) { "the hold gauge is registered" }.value()

    fun alerts(): Double = registry.find(MicrometerEntitlementMetrics.MERCHANT_CODE_CHANGED_WITH_MID).counter()?.count() ?: 0.0

    /** 미지원 버전 수신 전후로 경보 카운터가 그대로인지(T-03c·T-05e — CONTINUED는 기록·경보 없음). */
    fun unsupportedWithoutAlert(merchantId: String, revision: Long) {
        val before = alerts()
        unsupported(merchantId, revision)
        alerts() shouldBe before
    }

    fun root(sql: String, vararg args: Any?) = db.withRoot { c -> with(db) { c.update(sql.replace("{db}", db.databaseName), *args) } }

    Given("T-28: ten merchants ①..⑩ built through the signed inbox") {
        val before = gauge()
        val ids = mutableMapOf<String, String>()
        val starts = mutableMapOf<String, String>()
        fun case(name: String): CodeHoldFixture.Case = CodeHoldFixture.case().also { ids[name] = it.ids.merchantId }

        // ① 적용형(G-3): rev 1 A → rev 2 B.
        case("①").let { c -> deliver(c.v4(1)); starts["①"] = deliver(c.v4(2, CODE_B)) }
        // ② 적용형 + VERSION_UNSUPPORTED 막힘(T-03c).
        case("②").let { c -> deliver(c.v4(1)); starts["②"] = deliver(c.v4(2, CODE_B)); unsupportedWithoutAlert(c.ids.merchantId, 3) }
        // ③ 막힘형(G-4 — 다른 businessId).
        case("③").let { c -> deliver(c.v4(1)); starts["③"] = deliver(c.otherBusiness(2)) }
        // ④ 막힘형 뒤 미지원 버전으로 막힘 사유가 덮임(T-05e).
        case("④").let { c -> deliver(c.v4(1)); starts["④"] = deliver(c.otherBusiness(2)); unsupportedWithoutAlert(c.ids.merchantId, 3) }
        // ⑤ 일반 무결성 막힘(같은 revision·코드 A·같은 소속, 다른 권리 필드 — G-7b, Hold 아님).
        case("⑤").let { c -> deliver(c.v4(1)); deliver(c.otherRights(c.v4(1))) }
        // ⑥ G-3 Hold 중 G-7b 막힘(T-09e).
        case("⑥").let { c -> deliver(c.v4(1)); starts["⑥"] = deliver(c.v4(2, CODE_B)); deliver(c.otherRights(c.v4(2))) }
        // ⑦ ⓐ 행 없음(head.source_event_id가 inbox에 없는 값 — EVIDENCE_MISSING, MINOR-5).
        case("⑦").let { c -> deliver(c.v4(1)); root("UPDATE {db}.entitlement_head SET source_event_id = ? WHERE merchant_id = ?", UUID.randomUUID().toString(), c.ids.merchantId) }
        // ⑧ 정상.
        case("⑧").let { c -> deliver(c.v4(1)) }
        // ⑨ G-6′만 받은 정상(같은 revision 코드 단독 변경인데 lease가 길지 않음 → STALE, Hold 근거 아님).
        case("⑨").let { c -> deliver(c.v4(1)); deliver(c.v4(1, CODE_B)) }
        // ⑩ H ≠ null인데 head.revision 저장 내용 없음(MINOR-C — source 행은 있다).
        case("⑩").let { c -> deliver(c.v4(1)); root("DELETE FROM {db}.entitlement_snapshot WHERE merchant_id = ? AND revision = 1", c.ids.merchantId) }

        val byMerchant = ids.entries.associate { (k, v) -> v to k }

        Then("the list holds exactly ①②③④⑥⑦⑩ with the §3.3 type·kind and start (revision, eventId); ⑦·⑩ are EVIDENCE_MISSING without a start; no code value") {
            val rows = query.merchantCodeHolds().filter { it.merchantId in byMerchant }
            rows.associateBy { byMerchant.getValue(it.merchantId) } shouldBe mapOf(
                "①" to MerchantCodeHoldRow(ids.getValue("①"), Type.APPLIED, Kind.REPLACED, 2, starts["①"]),
                "②" to MerchantCodeHoldRow(ids.getValue("②"), Type.APPLIED, Kind.REPLACED, 2, starts["②"]),
                "③" to MerchantCodeHoldRow(ids.getValue("③"), Type.BLOCKED, Kind.IDENTITY, 2, starts["③"]),
                "④" to MerchantCodeHoldRow(ids.getValue("④"), Type.BLOCKED, Kind.IDENTITY, 2, starts["④"]),
                "⑥" to MerchantCodeHoldRow(ids.getValue("⑥"), Type.APPLIED, Kind.REPLACED, 2, starts["⑥"]),
                "⑦" to MerchantCodeHoldRow(ids.getValue("⑦"), Type.APPLIED, Kind.EVIDENCE_MISSING, null, null),
                "⑩" to MerchantCodeHoldRow(ids.getValue("⑩"), Type.APPLIED, Kind.EVIDENCE_MISSING, null, null),
            )
            rows.map { it.merchantId } shouldBe rows.map { it.merchantId }.sorted()
            rows.none { it.toString().contains(CODE_A) || it.toString().contains(CODE_B) } shouldBe true
        }

        Then("the gauge is the same definition: +7 against the value before this test (no collation mix error)") {
            (gauge() - before) shouldBe 7.0
            query.merchantCodeHoldCount() shouldBe gauge().toLong()
        }

        Then("MINOR-A: every inbox_event evidence lookup (Application first block row, gauge EXISTS, list first block row and start row) uses ix_inbox_event_aggregate, never a PRIMARY scan") {
            val m = ids.getValue("③")
            fun explain(sql: String, vararg args: Any?): List<Map<String, Any?>> = db.withApp { c -> with(db) { c.rows("EXPLAIN $sql", *args) } }
            val plans = mapOf(
                "application first block" to explain(InboxCodeEvidenceSql.FIRST_CODE_BLOCK.replace(Regex("\\?\\d"), "?"), m, 1L, 0L, CODE_A, "biz_x"),
                "gauge" to explain(MerchantCodeHoldSql.COUNT),
                "list heads" to explain(MerchantCodeHoldSql.HELD_HEADS),
                "list start" to explain(MerchantCodeHoldSql.START, m, m),
            )
            plans.forEach { (name, rows) ->
                withClue("$name\n$rows") {
                    // 증거 기록(보고서 system-out): 문장별 EXPLAIN 행.
                    println("T-28 EXPLAIN $name: $rows")
                    val evidence = rows.filter { it["table"] in setOf("inbox_event", "e", "n") }
                    (evidence.isNotEmpty()) shouldBe true
                    evidence.forEach { it["key"] shouldBe "ix_inbox_event_aggregate" }
                    evidence.filter { it["type"] == "ALL" || (it["type"] == "index" && it["key"] == "PRIMARY") }.shouldBeEmpty()
                }
            }
        }
    }
})
