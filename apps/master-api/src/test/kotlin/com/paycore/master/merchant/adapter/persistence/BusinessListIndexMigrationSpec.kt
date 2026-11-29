package com.paycore.master.merchant.adapter.persistence

import com.paycore.master.MasterDbAccounts
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import org.flywaydb.core.Flyway
import java.io.File
import java.sql.Connection

/**
 * BIZ-GUIDE-ALIGN-001 S2-1 **T2-14**(명세 rev 0.2a §4.5 — r1 MINOR-9, 별도 컨테이너·운영 초기화 스크립트 계정·운영 migration 위치 그대로 — BusinessContactMigrationSpec 형식):
 * V31(온라인 색인 2개 — `business (updated_at, business_id)`, `business_sales_manager (manager_ref, current_key)`)이 색인을 만들고(inspect가 열 목록까지 대조 — 같은 이름의 다른 정의는 MISMATCH) **데이터를 바꾸지 않는다**(표 CHECKSUM 불변).
 * 두 ALTER는 원자적이지 않으므로 부분 실패(색인 하나만) 두 상태를 직접 만들어 inspect가 PARTIAL을 보이고, revert가 **두 상태 모두·완료 상태·이미 되돌린 상태에서 재실행 안전**함을 본다.
 * flyway 실패 행(success = 0)은 inspect의 `flyway_v31` = FAILED로 보인다(되돌림 스크립트는 이력 표를 고치지 않는다 — `flyway repair`는 운영 절차). 시험 행은 Invalid Fixture가 아니라
 * V30 상태의 정상 행(SQL 직접 — 색인 앞뒤 데이터 대조용)이다.
 */
class BusinessListIndexMigrationSpec : FunSpec({

    val container = MasterDbAccounts.newContainer().also { it.start() }
    afterSpec { container.stop() }

    fun resource(path: String): File = File(requireNotNull(BusinessListIndexMigrationSpec::class.java.getResource(path)) { "missing $path" }.toURI())

    fun statements(sql: String): List<String> =
        sql.lines().filterNot { it.trim().startsWith("--") }.joinToString("\n").split(Regex(";[ \\t]*(\\r?\\n|$)")).map { it.trim() }.filter { it.isNotEmpty() }

    fun flyway(target: String? = null): Flyway = Flyway.configure()
        .dataSource(
            MasterDbAccounts.urlFor(container, MasterDbAccounts.MASTER_DATABASE), MasterDbAccounts.MASTER_MIGRATION_USER,
            MasterDbAccounts.passwords.getValue(MasterDbAccounts.MASTER_MIGRATION_USER),
        )
        .locations(MasterDbAccounts.MAIN_MIGRATIONS, MasterDbAccounts.RUNTIME_PRIVILEGES)
        .initSql("SET time_zone = '+00:00'")
        .also { c -> target?.let { c.target(it) } }
        .load()

    fun <T> root(block: (Connection) -> T): T = MasterDbAccounts.root(container).use { c ->
        c.createStatement().use { it.execute("SET time_zone = '+00:00'") }
        c.createStatement().use { it.execute("USE paycore_master") }
        block(c)
    }

    fun exec(sql: String) = root { c -> c.createStatement().use { it.execute(sql) } }

    fun runScript(c: Connection, name: String): Map<String, String?> {
        var last: Map<String, String?> = emptyMap()
        statements(resource("/db/recovery/master/$name").readText()).forEach { sql ->
            c.createStatement().use { st ->
                if (st.execute(sql)) {
                    st.resultSet.use { rs ->
                        val meta = rs.metaData
                        if (rs.next()) last = (1..meta.columnCount).associate { meta.getColumnLabel(it) to rs.getString(it) }
                    }
                }
            }
        }
        return last
    }

    fun inspect(): Map<String, String?> = root { c -> runScript(c, "business-list-v31-inspect.sql") }
    fun revert() = root { c -> runScript(c, "business-list-v31-revert.sql") }
    fun state(updated: Int, manager: Int, v31: String, flywayV31: String) = mapOf(
        "updated_index" to "$updated", "manager_index" to "$manager",
        "updated_columns" to (if (updated == 1) "updated_at,business_id" else null), "manager_columns" to (if (manager == 1) "manager_ref,current_key" else null),
        "v31_state" to v31, "flyway_v31" to flywayV31,
    )

    fun checksums(): List<String> = root { c ->
        listOf("business", "business_sales_manager").map { t -> c.createStatement().use { st -> st.executeQuery("CHECKSUM TABLE $t").use { rs -> rs.next(); rs.getString(2) } } }
    }

    fun indexColumns(table: String, index: String): List<String> = root { c ->
        c.createStatement().use { st ->
            st.executeQuery(
                "SELECT COLUMN_NAME FROM information_schema.STATISTICS WHERE TABLE_SCHEMA = 'paycore_master' AND TABLE_NAME = '$table' AND INDEX_NAME = '$index' ORDER BY SEQ_IN_INDEX",
            ).use { rs -> buildList { while (rs.next()) add(rs.getString(1)) } }
        }
    }

    val v31 = statements(resource("/db/migration/master/V31__business_list_sort_filter.sql").readText())

    test("T2-14 V31 adds the two indexes without changing data; inspect reports COMPLETE / PARTIAL / ABSENT; revert is re-run safe in every state") {
        flyway(target = "30").migrate()
        val id = "biz_01M8V31CASE000000000000001"
        val at = "2026-11-01 00:00:00.000"
        val actor = "admin:adm_01JCBZ0000000000000000AP01"
        exec(
            "INSERT INTO business (business_id, registration_number, display_name, lifecycle, created_at, created_by, version, business_type, registration_status, " +
                "verification_status, updated_at, updated_by) VALUES ('$id', '0000000000', '색인 시험', 'ACTIVE', '$at', '$actor', 0, 'INDIVIDUAL', 'REGISTERED', 'NOT_CHECKED', '$at', '$actor')",
        )
        exec("INSERT INTO business_sales_manager (business_id, assignment_seq, manager_ref, effective_from, assigned_by) VALUES ('$id', 1, '$actor', '$at', '$actor')")
        inspect() shouldBe state(0, 0, "ABSENT", "NONE")
        val before = checksums()

        flyway().migrate()
        inspect() shouldBe state(1, 1, "COMPLETE", "SUCCESS")
        checksums() shouldBe before
        indexColumns("business", "ix_business_updated_id") shouldBe listOf("updated_at", "business_id")
        indexColumns("business_sales_manager", "ix_bsm_manager_current") shouldBe listOf("manager_ref", "current_key")

        // 되돌림: 완료 상태 → ABSENT, 다시 실행해도 안전(DO 0). 이력 행은 그대로(flyway repair는 운영 절차).
        revert()
        inspect() shouldBe state(0, 0, "ABSENT", "SUCCESS")
        revert()
        inspect() shouldBe state(0, 0, "ABSENT", "SUCCESS")
        checksums() shouldBe before

        // 부분 실패 ① 문장 1만 적용(색인 하나 — updated) / ② 문장 2만 남은 상태. flyway 실패 행 = FAILED.
        exec("UPDATE flyway_schema_history SET success = 0 WHERE version = '31'")
        exec(v31[0])
        inspect() shouldBe state(1, 0, "PARTIAL", "FAILED")
        revert()
        inspect() shouldBe state(0, 0, "ABSENT", "FAILED")
        exec(v31[1])
        inspect() shouldBe state(0, 1, "PARTIAL", "FAILED")
        revert()
        revert()
        inspect() shouldBe state(0, 0, "ABSENT", "FAILED")

        // 리뷰 MINOR(검사 강화): 이름만 같은 다른 정의(열 순서가 다름)는 COMPLETE가 아니라 MISMATCH — 열 목록을 함께 보인다.
        exec("ALTER TABLE business ADD INDEX ix_business_updated_id (business_id, updated_at), ALGORITHM = INPLACE, LOCK = NONE")
        exec(v31[1])
        inspect().let {
            it["v31_state"] shouldBe "MISMATCH"
            it["updated_columns"] shouldBe "business_id,updated_at"
            it["manager_columns"] shouldBe "manager_ref,current_key"
        }
        revert()
        inspect() shouldBe state(0, 0, "ABSENT", "FAILED")

        // 다시 적용(migrate 재실행과 같은 문장) → COMPLETE, 데이터 불변.
        v31.forEach(::exec)
        exec("UPDATE flyway_schema_history SET success = 1 WHERE version = '31'")
        inspect() shouldBe state(1, 1, "COMPLETE", "SUCCESS")
        checksums() shouldBe before
        v31.size shouldBe 2
    }
})
