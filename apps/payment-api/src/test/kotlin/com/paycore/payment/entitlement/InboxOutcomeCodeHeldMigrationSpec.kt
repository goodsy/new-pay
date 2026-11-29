package com.paycore.payment.entitlement

import io.kotest.assertions.withClue
import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.shouldBe
import java.util.UUID
import javax.sql.DataSource

/**
 * T-22(MCODE-SNAPSHOT-GUARD-001 §5.1 — D-GOV-019 ③·D-GOV-027 ③②): V37이 `inbox_event.outcome` CHECK를 한 ALTER 안에서 7종으로 교체한다.
 * runtime 계정으로 새 두 값(24자 `LEASE_EXTENDED_CODE_HELD` 포함 — 열은 VARCHAR(24))과 기존 5종을 저장할 수 있고, 모르는 값은 3819로 거절된다.
 * 문장 원문·`ALGORITHM=COPY`를 고정한다(CHECK 추가는 기존 행 검증 때문에 COPY만 가능 — MySQL이 다른 방식으로 바꾸지 못하게, V11·V36 선례).
 */
@EntitlementDbTest
class InboxOutcomeCodeHeldMigrationSpec(private val dataSource: DataSource) : BehaviorSpec({

    fun insert(outcome: String): Int? = dataSource.connection.use { c ->
        try {
            c.prepareStatement(
                "INSERT INTO inbox_event (consumer, event_id, event_type, schema_version, aggregate_id, aggregate_version, outcome, head_revision_after, payload, payload_sha256, received_at) " +
                    "VALUES ('payment.entitlement', ?, 'merchant.entitlement.snapshot', 4, ?, 1, ?, 1, '{}', ?, ?)",
            ).use { ps ->
                ps.setString(1, UUID.randomUUID().toString())
                ps.setString(2, "mer_V37" + UUID.randomUUID().toString().replace("-", "").substring(0, 22).uppercase())
                ps.setString(3, outcome)
                ps.setString(4, "0".repeat(64))
                ps.setTimestamp(5, java.sql.Timestamp.valueOf("2026-11-29 00:00:00"))
                ps.executeUpdate()
            }
            null
        } catch (e: java.sql.SQLException) {
            withClue(outcome) { e.message!!.contains("ck_inbox_event_outcome") shouldBe true }
            e.errorCode
        }
    }

    Given("V37 database proof (runtime account) and SQL text") {
        Then("the runtime account stores the two new code-held outcomes and the five existing ones; an unknown outcome is refused (3819 ck_inbox_event_outcome_v2)") {
            dataSource.connection.use { c -> c.createStatement().use { st -> st.executeQuery("SELECT CURRENT_USER()").use { rs -> rs.next(); rs.getString(1) } } } shouldBe
                "${com.paycore.payment.PaymentDbAccounts.PAYMENT_RUNTIME_USER}@%"
            val accepted = listOf("APPLIED", "LEASE_EXTENDED", "STALE", "INTEGRITY_CONFLICT", "UNSUPPORTED", "APPLIED_CODE_HELD", "LEASE_EXTENDED_CODE_HELD")
            accepted.associateWith { insert(it) } shouldBe accepted.associateWith { null }
            mapOf("DUPLICATE" to insert("DUPLICATE"), "lower case" to insert("applied_code_held"), "unknown" to insert("CODE_HELD")) shouldBe
                mapOf("DUPLICATE" to 3819, "lower case" to 3819, "unknown" to 3819)
        }
        Then("V37 SQL text: one ALTER that drops the old CHECK and adds the seven-value CHECK with ALGORITHM=COPY") {
            val text = checkNotNull(javaClass.classLoader.getResource("db/migration/payment/V37__inbox_outcome_code_held.sql")) { "V37 on the classpath" }.readText()
            val statements = text.lines().filterNot { it.trimStart().startsWith("--") }.joinToString("\n").split(';').map { it.trim().replace(Regex("\\s+"), " ") }.filter { it.isNotEmpty() }
            statements shouldBe listOf(
                "ALTER TABLE inbox_event DROP CHECK ck_inbox_event_outcome, ADD CONSTRAINT ck_inbox_event_outcome_v2 CHECK (outcome IN " +
                    "('APPLIED', 'LEASE_EXTENDED', 'STALE', 'INTEGRITY_CONFLICT', 'UNSUPPORTED', 'APPLIED_CODE_HELD', 'LEASE_EXTENDED_CODE_HELD')), ALGORITHM=COPY",
            )
        }
    }
})
