package com.paycore.master.merchant.adapter.persistence

import com.paycore.master.MasterDbAccounts
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import org.flywaydb.core.Flyway
import org.flywaydb.core.api.FlywayException
import java.io.File
import java.sql.Connection
import java.sql.SQLException

/**
 * BIZ-KYC-CONTACT-001 S2 **T2-05·T2-12·T2-07(DB 부분)**(명세 rev 0.3a §5.1·§5.3 — 별도 컨테이너, 운영 초기화 스크립트 계정·운영 migration 위치 그대로 — BusinessContactMigrationSpec 형식):
 *  - T2-12 V32 첫 문장 precheck: ① 현재 비기본 담당자 행 → migration 실패(3819 `ck_bcon_primary`)·V32 DDL 미적용(역할 표 없음·두 UNIQUE 그대로)·데이터 불변,
 *    ② 살아 있는(base = version) 제안 content에 primary:false → 실패(3819 `ck_bcp_base_version`) — 실행된(base < version) 같은 content 제안만 있으면 통과,
 *    복구 절차(데이터 수정 → `flyway repair` → migrate) 재현.
 *  - T2-05 V32~V34 완료: PRIMARY 백필 수 = 현재 기본 행 수, 종료 행 역할 0, 역할 없는 현재 행 0(inspect), 색인 삭제 뒤 현재 2명(기본·비기본) INSERT 성공, 역할 CHECK·PK·FK,
 *    runtime UPDATE·DELETE 1142(V34 INSERT 전용), revert: 완료 DB·migration 밖 데이터 거부(1146), 중간 실패 상태(V34 실패 기록)에서 V31 상태로 복원·재실행 안전·다시 migrate 완료.
 * 시험 행은 V31 상태의 정상 행(SQL 직접 — 이관 대조용)과 이 시험 전용 **Invalid Fixture**(현재 비기본 행·primary:false 대기 제안 — 새 규칙 전 데이터)다.
 */
class BusinessContactRoleMigrationSpec : FunSpec({

    val container = MasterDbAccounts.newContainer().also { it.start() }
    afterSpec { container.stop() }

    fun resource(path: String): File = File(requireNotNull(BusinessContactRoleMigrationSpec::class.java.getResource(path)) { "missing $path" }.toURI())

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

    fun exec(sql: String) = root { c -> c.createStatement().use { it.executeUpdate(sql) } }
    fun rows(sql: String): List<String?> = root { c -> c.createStatement().use { st -> st.executeQuery(sql).use { rs -> buildList { while (rs.next()) add(rs.getString(1)) } } } }
    fun one(sql: String): String? = rows(sql).single()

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

    fun inspect(): Map<String, String?> = root { c -> runScript(c, "business-contact-roles-v32-v34-inspect.sql") }
    fun precheck(): Map<String, String?> = root { c -> runScript(c, "business-contact-roles-v32-v34-precheck.sql") }
    fun revert() = root { c -> runScript(c, "business-contact-roles-v32-v34-revert.sql") }
    fun causeCode(e: Throwable): Int? = generateSequence(e) { it.cause?.takeIf { c -> c !== it } }.filterIsInstance<SQLException>().firstOrNull()?.errorCode
    fun runtimeCode(sql: String): Int? = MasterDbAccounts.connect(container, MasterDbAccounts.MASTER_DATABASE, "paycore_master").use { c ->
        runCatching { c.createStatement().use { it.executeUpdate(sql) } }.exceptionOrNull()?.let(::causeCode)
    }
    fun indexes(): List<String?> = rows(
        "SELECT DISTINCT INDEX_NAME FROM information_schema.STATISTICS WHERE TABLE_SCHEMA = 'paycore_master' AND TABLE_NAME = 'business_contact' " +
            "AND INDEX_NAME IN ('uk_bcon_current_business', 'uk_bcon_current_primary') ORDER BY INDEX_NAME",
    )
    fun roleTable(): String? = one("SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA = 'paycore_master' AND TABLE_NAME = 'business_contact_role'")
    fun state(): List<String?> = rows("SELECT CONCAT(contact_id, ':', is_primary, ':', IFNULL(effective_to, '-')) FROM business_contact ORDER BY contact_id") +
        rows("SELECT CONCAT(proposal_id, ':', base_version) FROM business_change_proposal ORDER BY proposal_id")

    // ---- 시험 행(V31 상태) ----
    fun bid(n: Int) = "biz_01M8V32CASE" + n.toString().padStart(15, '0')
    val past = "2026-11-01 00:00:00.000"
    val ended = "2026-11-02 00:00:00.000"
    val actor = "admin:adm_01JCBZ0000000000000000AP01"
    fun business(n: Int, version: Int = 0) = exec(
        "INSERT INTO business (business_id, registration_number, display_name, lifecycle, created_at, created_by, version, business_type, registration_status, " +
            "verification_status, updated_at, updated_by) VALUES ('${bid(n)}', '${2000000000L + n}', '사업자$n', 'ACTIVE', '$past', '$actor', $version, 'INDIVIDUAL', 'REGISTERED', " +
            "'NOT_CHECKED', '$past', '$actor')",
    )
    fun contact(n: Int, primary: Boolean, order: Int, endedAt: String? = null, tag: Int = order) = exec(
        "INSERT INTO business_contact (business_id, contact_role, name, email, phone_number, is_primary, display_order, effective_from, effective_to, created_by, ended_by) " +
            "VALUES ('${bid(n)}', 'REGISTRATION', '담당$n$tag', 'p$n$tag@example.test', '010${(n * 100 + tag).toString().padStart(8, '0')}', ${if (primary) 1 else 0}, $order, '$past', " +
            "${endedAt?.let { "'$it'" } ?: "NULL"}, '$actor', ${endedAt?.let { "'$actor'" } ?: "NULL"})",
    )
    var proposalSeq = 0
    fun proposal(n: Int, baseVersion: Int, primary: Boolean): String {
        proposalSeq++
        val id = "bcp_01M8V32PRP" + proposalSeq.toString().padStart(16, '0')
        val content = """{"addresses":[],"businessType":"INDIVIDUAL","categories":[],"contacts":[{"name":"담당","email":"a@example.test","phoneNumber":"01000000000","primary":$primary}],""" +
            """"displayName":"사업자$n","registration":{"corporateRegistrationNumber":null,"countryCode":"KR","email":null,"englishName":null,"openingDate":null,"phoneNumber":null},"representatives":[]}"""
        exec(
            "INSERT INTO business_change_proposal (proposal_id, business_id, base_version, content, content_digest, changes, important_fields, representative_changed, " +
                "subject_correction, reason, evidence_ref, requested_by, requested_at, request_record_id) VALUES ('$id', '${bid(n)}', $baseVersion, '$content', 'h1:${"0".repeat(64)}', " +
                "'[]', '[\"displayName\"]', 0, 0, '시험 사유', 'doc-1', '$actor', '$past', 'v32-proposal-$proposalSeq')",
        )
        return id
    }

    test("T2-12 precheck in the first V32 statements: violating data stops the migration before any DDL; the recovery path is fix data → repair → migrate; T2-05 V32~V34 complete") {
        flyway(target = "31").migrate()
        // 정상 V31 행: 1 = 현재 기본 1명 + 종료 행 2개(종료 행은 비기본 포함), 2 = 담당자 없음, 3 = 현재 기본 1명. 실행된 제안(base 0 < version 1) primary:false는 대상 아님.
        business(1); contact(1, primary = true, order = 1); contact(1, primary = false, order = 2, endedAt = ended); contact(1, primary = true, order = 3, endedAt = ended)
        business(2)
        business(3, version = 1); contact(3, primary = true, order = 1)
        proposal(3, baseVersion = 0, primary = false)

        // ① 현재 비기본 행(사업자 4 — V28 뒤에는 없어야 하는 Invalid Fixture) → V32 첫 문장이 ck_bcon_primary를 일부러 어겨 실패.
        business(4); contact(4, primary = false, order = 1)
        precheck().let { listOf(it["non_primary_current_contacts"], it["live_proposals_non_primary"], it["v32_ok"]) } shouldBe listOf("1", "0", "0")
        val before = state()
        val first = shouldThrow<FlywayException> { flyway().migrate() }
        causeCode(first) shouldBe 3819
        (first.message ?: "") shouldContain "ck_bcon_primary"
        roleTable() shouldBe "0"
        indexes() shouldBe listOf("uk_bcon_current_business", "uk_bcon_current_primary")
        state() shouldBe before
        // 복구: 데이터 수정(사람 판단 — 여기서는 그 사람을 기본으로) → repair → (다음 위반으로 다시 실패).
        exec("UPDATE business_contact SET is_primary = 1 WHERE business_id = '${bid(4)}'")
        flyway().repair()

        // ② 살아 있는 제안(base 0 = version 0) content에 primary:false → V32 둘째 문장이 ck_bcp_base_version을 일부러 어겨 실패.
        val live = proposal(2, baseVersion = 0, primary = false)
        precheck().let { listOf(it["non_primary_current_contacts"], it["live_proposals_non_primary"], it["v32_ok"]) } shouldBe listOf("0", "1", "0")
        val before2 = state()
        val second = shouldThrow<FlywayException> { flyway().migrate() }
        causeCode(second) shouldBe 3819
        (second.message ?: "") shouldContain "ck_bcp_base_version"
        roleTable() shouldBe "0"
        state() shouldBe before2
        // 복구: 그 제안을 닫는다(사람 판단 — V28 관례처럼 사업자 version + 1이면 base < version = 실행 불가 제안) → repair → migrate 성공.
        exec("UPDATE business SET version = version + 1 WHERE business_id = '${bid(2)}'")
        one("SELECT base_version FROM business_change_proposal WHERE proposal_id = '$live'") shouldBe "0"
        precheck()["v32_ok"] shouldBe "1"
        flyway().repair()
        flyway().migrate()

        // T2-05 완료: 역할 표·두 UNIQUE 삭제, PRIMARY 백필 = 현재 기본 행(1·3·4 = 3), 종료 행 역할 0, 역할 없는 현재 행 0, runtime 권한 SELECT·INSERT.
        inspect() shouldBe mapOf(
            "role_table" to "1", "uk_current_business" to "0", "uk_current_primary" to "0", "current_without_role" to "0", "primary_role_rows" to "3",
            "current_primary_rows" to "3", "ended_role_rows" to "0", "runtime_role_privilege" to "INSERT,SELECT",
        )
        rows("SELECT CONCAT(c.business_id, ':', r.role) FROM business_contact_role r JOIN business_contact c ON c.contact_id = r.contact_id ORDER BY c.business_id") shouldBe
            listOf("${bid(1)}:PRIMARY", "${bid(3)}:PRIMARY", "${bid(4)}:PRIMARY")

        // 색인 삭제 뒤: 현재 두 번째 담당자(기본·비기본) INSERT 성공, 같은 현재 순서는 1062 유지.
        contact(1, primary = true, order = 2, tag = 22)
        contact(1, primary = false, order = 4, tag = 24)
        causeCode(shouldThrow<SQLException> { contact(1, primary = false, order = 1, tag = 21) }) shouldBe 1062
        // 역할 CHECK·PK·FK.
        val contactId = one("SELECT contact_id FROM business_contact WHERE business_id = '${bid(1)}' AND display_order = 2 AND effective_to IS NULL")
        exec("INSERT INTO business_contact_role (contact_id, role) VALUES ($contactId, 'SETTLEMENT')")
        causeCode(shouldThrow<SQLException> { exec("INSERT INTO business_contact_role (contact_id, role) VALUES ($contactId, 'OWNER')") }) shouldBe 3819
        causeCode(shouldThrow<SQLException> { exec("INSERT INTO business_contact_role (contact_id, role) VALUES ($contactId, 'SETTLEMENT')") }) shouldBe 1062
        causeCode(shouldThrow<SQLException> { exec("INSERT INTO business_contact_role (contact_id, role) VALUES (999999999, 'PRIMARY')") }) shouldBe 1452
        // T2-07 DB 부분: runtime UPDATE·DELETE 1142, INSERT 허용.
        listOf(
            runtimeCode("UPDATE business_contact_role SET role = 'TECHNICAL' WHERE contact_id = $contactId"),
            runtimeCode("DELETE FROM business_contact_role WHERE contact_id = $contactId"),
            runtimeCode("INSERT INTO business_contact_role (contact_id, role) VALUES ($contactId, 'TECHNICAL')"),
        ) shouldBe listOf(1142, 1142, null)

        // revert 거부: 완료 DB(V34 성공 — flyway 상태) + migration 밖 데이터(복수 담당자·PRIMARY 아닌 역할) → 첫 변경 전 1146.
        precheck().let { listOf(it["flyway_state_mismatch"], it["revert_ok"]) } shouldBe listOf("1", "0")
        causeCode(shouldThrow<SQLException> { revert() }) shouldBe 1146
        roleTable() shouldBe "1"
    }

    test("T2-05 revert from a mid-migration failure (V34 recorded failed, no foreign data) restores the V31 state, is re-run safe, and migrate completes again") {
        // 앞 시험의 migration 밖 데이터를 치운다(시험 준비 — 사람이 앞으로 수정할 데이터). 역할 행 먼저(FK).
        exec("DELETE r FROM business_contact_role r JOIN business_contact c ON c.contact_id = r.contact_id WHERE c.business_id = '${bid(1)}' AND c.display_order IN (2, 4)")
        exec("DELETE FROM business_contact WHERE business_id = '${bid(1)}' AND display_order IN (2, 4)")
        exec("UPDATE flyway_schema_history SET success = 0 WHERE version = '34'")
        precheck().let { listOf(it["runtime_connections"], it["flyway_state_mismatch"], it["foreign_rows"], it["revert_ok"]) } shouldBe listOf("0", "0", "0", "1")
        revert()
        roleTable() shouldBe "0"
        indexes() shouldBe listOf("uk_bcon_current_business", "uk_bcon_current_primary")
        inspect().let { listOf(it["role_table"], it["uk_current_business"], it["uk_current_primary"], it["current_without_role"], it["current_primary_rows"]) } shouldBe
            listOf("0", "1", "1", "3", "3")
        revert() // 재실행 안전
        roleTable() shouldBe "0"
        // 이력 정리(운영 절차 `flyway repair`와 같은 뜻 — 실패 행 제거 뒤 V32부터 다시) → migrate 완료.
        exec("DELETE FROM flyway_schema_history WHERE version IN ('32', '33', '34')")
        flyway().migrate()
        inspect().let { listOf(it["role_table"], it["current_without_role"], it["primary_role_rows"], it["current_primary_rows"], it["runtime_role_privilege"]) } shouldBe
            listOf("1", "0", "3", "3", "INSERT,SELECT")
    }
})
