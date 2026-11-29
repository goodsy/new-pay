package com.paycore.admin.merchantops

import com.paycore.admin.support.AdminDbAccounts
import com.paycore.admin.support.AdminDbTest
import com.paycore.admin.support.update
import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.shouldBe
import org.springframework.boot.test.context.SpringBootTest
import org.testcontainers.mysql.MySQLContainer
import java.sql.Connection

/**
 * BIZ-GUIDE-ALIGN-001 T1-18(§3.7 — r1 MAJOR-2·r2 ⑥⑦): 배포 전 점검 SQL ① ADMIN `db/recovery/admin/business-create-unresolved-inspect.sql`(읽기 전용)을 고정 데이터로 단언한다.
 * 대상 = `BUSINESS_CREATE`·`mos.%` correlation별 **마지막 행**(occurred_at → event_id)이 `OUTCOME_UNKNOWN`·`BUSY`·`REQUESTED`(최종 감사 실패)인 건, 최근 7일.
 * 제외 = 정상 OK·REJECTED, 재전송으로 닫힌 건, 같은 시각 동률(event_id로 마지막 판정), 기간 밖, 다른 action, 요청 correlation 행.
 * 공유 DB라 결과는 이 시험이 넣은 correlation만 본다(다른 시험 행 무시).
 */
@SpringBootTest
@AdminDbTest
class BusinessCreateUnresolvedInspectSpec(private val container: MySQLContainer) : BehaviorSpec({

    val actor = "adm_01JC00000000000000000INSP1"
    var seq = 0
    fun sub(): String = "%032x".format(System.nanoTime() + ++seq)

    /** 기준 시각(DB UTC_TIMESTAMP — 한 번만 읽어 같은 분 값은 정확히 같은 occurred_at이 된다). */
    var base: String? = null
    fun Connection.audit(correlation: String, result: String, minutesAgo: Long, action: String = "BUSINESS_CREATE") = update(
        "INSERT INTO admin_audit_event (occurred_at, actor_kind, actor_id, action, result_code, correlation_id, detail) " +
            "VALUES (CAST(? AS DATETIME(3)) - INTERVAL ? MINUTE, 'ADMIN', ?, ?, ?, ?, 'brn=123*******')",
        base ?: error("base time"), minutesAgo, actor, action, result, correlation,
    )

    /** 스크립트 실행(주석 줄 제거 → `;` 분리) — 마지막 결과 집합의 행(열 이름 → 값). */
    fun inspect(c: Connection): List<Map<String, String?>> {
        val text = javaClass.getResource("/db/recovery/admin/business-create-unresolved-inspect.sql")!!.readText()
        val statements = text.lines().filterNot { it.trimStart().startsWith("--") }.joinToString("\n").split(';').map { it.trim() }.filter { it.isNotEmpty() }
        var rows: List<Map<String, String?>> = emptyList()
        statements.forEach { sql ->
            c.createStatement().use { st ->
                if (st.execute(sql)) {
                    st.resultSet.use { rs ->
                        val meta = rs.metaData
                        rows = buildList { while (rs.next()) add((1..meta.columnCount).associate { meta.getColumnLabel(it) to rs.getString(it) }) }
                    }
                }
            }
        }
        return rows
    }

    Given("T1-18 fixed audit rows for business creations") {
        Then("only correlations whose last row is OUTCOME_UNKNOWN, BUSY or a lone REQUESTED are listed, with the MASTER idempotency key; closed, out-of-window and other rows are not") {
            AdminDbAccounts.root(container).use { c ->
                base = c.createStatement().use { st -> st.executeQuery("SELECT DATE_FORMAT(UTC_TIMESTAMP(3), '%Y-%m-%d %H:%i:%s.%f')").use { rs -> rs.next(); rs.getString(1) } }
                val unknown = "mos." + sub()
                val busy = "mos." + sub()
                val requestedOnly = "mos." + sub()
                val ok = "mos." + sub()
                val rejected = "mos." + sub()
                val resentClosed = "mos." + sub()
                val tie = "mos." + sub()
                val old = "mos." + sub()
                val update = "mos." + sub()
                c.audit(unknown, "REQUESTED", 30); c.audit(unknown, "OUTCOME_UNKNOWN", 29)
                c.audit(busy, "REQUESTED", 28); c.audit(busy, "BUSY", 27)
                c.audit(requestedOnly, "REQUESTED", 26) // 최종 감사 쓰기 실패(AUDIT_UNAVAILABLE) — REQUESTED만 남는다
                c.audit(ok, "REQUESTED", 25); c.audit(ok, "OK", 24)
                c.audit(rejected, "REQUESTED", 23); c.audit(rejected, "REJECTED", 22)
                c.audit(resentClosed, "REQUESTED", 21); c.audit(resentClosed, "OUTCOME_UNKNOWN", 20); c.audit(resentClosed, "REQUESTED", 19); c.audit(resentClosed, "OK", 18)
                c.audit(tie, "REQUESTED", 17); c.audit(tie, "OK", 17) // 같은 occurred_at — 마지막 = 큰 event_id(OK)
                c.audit(old, "REQUESTED", 8 * 24 * 60); c.audit(old, "OUTCOME_UNKNOWN", 8 * 24 * 60 - 1) // 기본 7일 밖
                c.audit(update, "REQUESTED", 16, action = "BUSINESS_UPDATE"); c.audit(update, "OUTCOME_UNKNOWN", 15, action = "BUSINESS_UPDATE")
                c.audit("req-not-a-submission", "OUTCOME_UNKNOWN", 14) // 요청 correlation(역할 거절·한도 초과 행 모양) — 대상 아님
                val mine = setOf(unknown, busy, requestedOnly, ok, rejected, resentClosed, tie, old, update, "req-not-a-submission")

                val rows = inspect(c).filter { it["correlation_id"] in mine }
                rows.map { listOf(it["correlation_id"], it["last_result_code"], it["actor_id"], it["master_idempotency_key"]) } shouldBe listOf(
                    listOf(unknown, "OUTCOME_UNKNOWN", actor, "mo1.01JC00000000000000000INSP1.${unknown.removePrefix("mos.")}"),
                    listOf(busy, "BUSY", actor, "mo1.01JC00000000000000000INSP1.${busy.removePrefix("mos.")}"),
                    listOf(requestedOnly, "REQUESTED", actor, "mo1.01JC00000000000000000INSP1.${requestedOnly.removePrefix("mos.")}"),
                )
            }
        }
    }
})
