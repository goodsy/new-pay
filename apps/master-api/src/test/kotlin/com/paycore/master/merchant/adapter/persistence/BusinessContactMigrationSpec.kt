package com.paycore.master.merchant.adapter.persistence

import com.paycore.master.MasterDbAccounts
import com.paycore.master.merchant.domain.BusinessPiiMask
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.assertions.withClue
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import org.flywaydb.core.Flyway
import org.flywaydb.core.api.FlywayException
import tools.jackson.databind.JsonNode
import tools.jackson.databind.json.JsonMapper
import java.io.File
import java.nio.file.Files
import java.sql.Connection
import java.sql.SQLException

/**
 * ADMIN-BIZ-UI-FB-001 B4-S1(명세 rev 0.3a §4.4·§4.10 — 별도 컨테이너, 운영 초기화 스크립트 계정·운영 migration 위치 그대로 — BusinessContractMigrationSpec 형식):
 * - **T4-03** V28 전 경우(§4.4 표 + MINOR-D ⓐⓑ): 0명·정상 1명 불변(version 불변), 5명 기본 3번째 → 모두 종료 + 새 행, 기본이 이미 순서 1인 2명 → 순서 1 행 유지·나머지만 종료(NIT-2 — 새 INSERT 없음),
 *   DRAFT 기본 없음 → 순서 1 사람으로 새 행, 미래 시각 행(effective_from > @now) → 종료 + 새 행 1개(현재 0명으로 끝나지 않음), version + 1 대상 = 이력 행 사업자(정확히 같은 집합),
 *   이력 1행(`migration:V28:<id>`·MigrateBusinessContacts·BusinessContactsConsolidated·system:migration), 마스킹 값 = [BusinessPiiMask], effective_to ≥ effective_from,
 *   updated_at 감소 없음, Outbox 0행 증가.
 * - **T4-05·T4-05b(DB 부분)**: 담당자 3명 + 같은 3명 원문의 대기 제안 → 담당자 정리 + version + 1(이력 1행), 현재 담당자 정상 1명 + 대기 제안 원문 2명 / primary = false → version + 1·
 *   `changes: []`, 대조: 규칙에 맞는 대기 제안·실행된(base < version) 위반 제안은 version 불변. 실행 거절(BUSINESS_VERSION_CONFLICT)은 Domain 순서 시험(BusinessContactRuleSpec)과
 *   Use Case 시험(BusinessCriticalChangeServiceSpec T4-05b)이 고정한다.
 * - **T4-04** V28 도중 실패 주입(문장 k까지 + 실패) → 전부 rollback(DML 한 TX — 행 지문 불변·이력 0), V29 부분 실패(DDL k문장) → inspect 판정·revert 전제·revert → V28 완료 상태로 복원,
 *   revert 거부(migration 밖 행·완료 DB), 마지막에 V29·V30 전체 적용 → 두 번째 현재 담당자 INSERT 1062, `manager_ref` 다른 `system:*` 3819, DRAFT 필수 표시 3819.
 * 다건 담당자·위반 제안은 이 시험 전용 **Invalid Fixture**(새 규칙 전 데이터 — 앱 경로로는 만들 수 없다)라 SQL로 직접 만든다.
 */
class BusinessContactMigrationSpec : FunSpec({

    val container = MasterDbAccounts.newContainer().also { it.start() }
    val workDir = Files.createTempDirectory("bcon-v28-v29").toFile()
    afterSpec {
        container.stop()
        workDir.deleteRecursively()
    }
    val json = JsonMapper.builder().build()

    fun resource(path: String): File = File(requireNotNull(BusinessContactMigrationSpec::class.java.getResource(path)) { "missing $path" }.toURI())

    fun statements(sql: String): List<String> =
        sql.lines().filterNot { it.trim().startsWith("--") }.joinToString("\n").split(Regex(";[ \\t]*(\\r?\\n|$)")).map { it.trim() }.filter { it.isNotEmpty() }

    fun flyway(vararg locations: String, target: String? = null): Flyway = Flyway.configure()
        .dataSource(
            MasterDbAccounts.urlFor(container, MasterDbAccounts.MASTER_DATABASE), MasterDbAccounts.MASTER_MIGRATION_USER,
            MasterDbAccounts.passwords.getValue(MasterDbAccounts.MASTER_MIGRATION_USER),
        )
        .locations(*locations)
        .initSql("SET time_zone = '+00:00'")
        .also { c -> target?.let { c.target(it) } }
        .load()

    fun real(target: String? = null) = flyway(MasterDbAccounts.MAIN_MIGRATIONS, MasterDbAccounts.RUNTIME_PRIVILEGES, target = target)

    fun <T> root(block: (Connection) -> T): T = MasterDbAccounts.root(container).use { c ->
        c.createStatement().use { it.execute("SET time_zone = '+00:00'") }
        c.createStatement().use { it.execute("USE paycore_master") }
        block(c)
    }

    fun exec(sql: String) = root { c -> c.createStatement().use { it.executeUpdate(sql) } }

    fun rows(sql: String): List<String> = root { c -> c.createStatement().use { st -> st.executeQuery(sql).use { rs -> buildList { while (rs.next()) add(rs.getString(1)) } } } }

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

    fun inspect(): Map<String, String?> = root { c -> runScript(c, "business-contacts-v28-v29-inspect.sql") }
    fun precheck(): Map<String, String?> = root { c -> runScript(c, "business-contacts-v28-v29-precheck.sql") }
    fun revert() = root { c -> runScript(c, "business-contacts-v28-v29-revert.sql") }

    fun causeCode(e: Throwable): Int? = generateSequence(e) { it.cause?.takeIf { c -> c !== it } }.filterIsInstance<SQLException>().firstOrNull()?.errorCode

    // ---- Invalid Fixture(새 규칙 전 데이터 — 이 시험 전용) ----
    fun bid(n: Int) = "biz_01M8V28CASE" + n.toString().padStart(15, '0')
    val past = "2026-11-01 00:00:00.000"
    val future = "2099-01-01 00:00:00.000"
    val actor = "admin:adm_01JCBZ0000000000000000AP01"

    data class Person(val name: String, val email: String, val phone: String)

    fun person(i: Int) = Person("담당자$i", "person$i@example$i.test", "010" + i.toString().padStart(8, '0'))

    fun business(n: Int, status: String = "REGISTERED", version: Int = 0, updatedAt: String = past) = exec(
        "INSERT INTO business (business_id, registration_number, display_name, lifecycle, created_at, created_by, version, business_type, registration_status, " +
            "verification_status, updated_at, updated_by) VALUES ('${bid(n)}', '${(1000000000L + n)}', '사업자$n', 'ACTIVE', '$past', '$actor', $version, " +
            "'INDIVIDUAL', '$status', 'NOT_CHECKED', '$updatedAt', '$actor')",
    )

    fun contact(n: Int, p: Person, primary: Boolean, order: Int, from: String = past) = exec(
        "INSERT INTO business_contact (business_id, contact_role, name, email, phone_number, is_primary, display_order, effective_from, effective_to, created_by, ended_by) " +
            "VALUES ('${bid(n)}', 'REGISTRATION', '${p.name}', '${p.email}', '${p.phone}', ${if (primary) 1 else 0}, $order, '$from', NULL, '$actor', NULL)",
    )

    fun proposalContacts(vararg c: Pair<Person, Boolean>): String =
        c.joinToString(",", "[", "]") { (p, primary) -> """{"name":"${p.name}","email":"${p.email}","phoneNumber":"${p.phone}","primary":$primary}""" }

    var proposalSeq = 0
    fun proposal(n: Int, baseVersion: Int, contacts: String) {
        proposalSeq++
        val content = """{"addresses":[],"businessType":"INDIVIDUAL","categories":[],"contacts":$contacts,"displayName":"사업자$n",""" +
            """"registration":{"corporateRegistrationNumber":null,"countryCode":"KR","email":null,"englishName":null,"openingDate":null,"phoneNumber":null},"representatives":[]}"""
        exec(
            "INSERT INTO business_change_proposal (proposal_id, business_id, base_version, content, content_digest, changes, important_fields, representative_changed, " +
                "subject_correction, reason, evidence_ref, requested_by, requested_at, request_record_id) VALUES ('bcp_01M8V28PRP" + proposalSeq.toString().padStart(16, '0') +
                "', '${bid(n)}', $baseVersion, '$content', 'h1:${"0".repeat(64)}', '[]', '[\"displayName\"]', 0, 0, '시험 사유', 'doc-1', '$actor', '$past', " +
                "'v28-proposal-$proposalSeq')",
        )
    }

    // 사례(번호 = bid). 담당자는 사례마다 다른 사람(마스킹 대조가 행마다 다르게).
    val zero = 1
    val normal = 2
    val five = 3
    val retained = 4
    val draftNoPrimary = 5
    val futureRows = 6
    val proposalTwo = 7
    val proposalNotPrimary = 8
    val proposalOk = 9
    val proposalStale = 10
    val threeWithProposal = 11

    fun seed() {
        business(zero)
        business(normal); contact(normal, person(20), primary = true, order = 1)
        business(five, version = 2, updatedAt = "2026-11-02 00:00:00.000")
        (1..5).forEach { contact(five, person(30 + it), primary = it == 3, order = it) }
        business(retained); contact(retained, person(41), primary = true, order = 1); contact(retained, person(42), primary = false, order = 2)
        business(draftNoPrimary, status = "DRAFT"); contact(draftNoPrimary, person(51), primary = false, order = 1); contact(draftNoPrimary, person(52), primary = false, order = 2)
        // MINOR-D ⓑ: 미래 시각으로 기록된 현재 행(effective_from > @now) — 기본이 순서 2라 정리 대상.
        business(futureRows, updatedAt = future); contact(futureRows, person(61), primary = false, order = 1, from = future); contact(futureRows, person(62), primary = true, order = 2, from = future)
        business(proposalTwo, version = 1); contact(proposalTwo, person(70), primary = true, order = 1)
        proposal(proposalTwo, 1, proposalContacts(person(70) to true, person(71) to false))
        business(proposalNotPrimary, version = 1); contact(proposalNotPrimary, person(80), primary = true, order = 1)
        proposal(proposalNotPrimary, 1, proposalContacts(person(80) to false))
        business(proposalOk, version = 1); contact(proposalOk, person(90), primary = true, order = 1)
        proposal(proposalOk, 1, proposalContacts(person(91) to true))
        business(proposalStale, version = 3); contact(proposalStale, person(100), primary = true, order = 1)
        proposal(proposalStale, 2, proposalContacts(person(100) to true, person(101) to false))
        business(threeWithProposal, version = 1)
        (1..3).forEach { contact(threeWithProposal, person(110 + it), primary = it == 1, order = it) }
        proposal(threeWithProposal, 1, proposalContacts(person(111) to true, person(112) to false, person(113) to false))
    }

    fun businessRows(): List<String> = rows(
        "SELECT CONCAT_WS('|', business_id, registration_status, version, DATE_FORMAT(updated_at, '%Y-%m-%d %H:%i:%s.%f'), updated_by) FROM business ORDER BY business_id",
    )

    fun contactRows(): List<String> = rows(
        "SELECT CONCAT_WS('|', contact_id, business_id, name, is_primary, display_order, DATE_FORMAT(effective_from, '%Y-%m-%d %H:%i:%s.%f'), " +
            "IFNULL(DATE_FORMAT(effective_to, '%Y-%m-%d %H:%i:%s.%f'), '-'), created_by, IFNULL(ended_by, '-')) FROM business_contact ORDER BY contact_id",
    )

    fun untouched(): List<String> = businessRows() + contactRows() +
        rows("SELECT CONCAT('history=', COUNT(*)) FROM master_change_history") + rows("SELECT CONCAT('outbox=', COUNT(*)) FROM outbox_event") +
        rows("SELECT CONCAT('proposal=', COUNT(*)) FROM business_change_proposal")

    fun version(n: Int): Int = rows("SELECT version FROM business WHERE business_id = '${bid(n)}'").single().toInt()

    data class Row(val name: String, val primary: Boolean, val order: Int, val from: String, val to: String?, val createdBy: String, val endedBy: String?)

    fun contactsOf(n: Int): List<Row> = root { c ->
        c.createStatement().use { st ->
            st.executeQuery(
                "SELECT name, is_primary, display_order, DATE_FORMAT(effective_from, '%Y-%m-%d %H:%i:%s.%f'), DATE_FORMAT(effective_to, '%Y-%m-%d %H:%i:%s.%f'), created_by, ended_by " +
                    "FROM business_contact WHERE business_id = '${bid(n)}' ORDER BY contact_id",
            ).use { rs -> buildList { while (rs.next()) add(Row(rs.getString(1), rs.getInt(2) == 1, rs.getInt(3), rs.getString(4), rs.getString(5), rs.getString(6), rs.getString(7))) } }
        }
    }

    fun current(n: Int) = contactsOf(n).filter { it.to == null }

    fun historyOf(n: Int): List<JsonNode> = rows(
        "SELECT CONCAT_WS('|', request_record_id, operation, aggregate_type, change_type, actor_ref) FROM master_change_history WHERE aggregate_id = '${bid(n)}' ORDER BY id",
    ).let { meta ->
        val details = rows("SELECT detail FROM master_change_history WHERE aggregate_id = '${bid(n)}' ORDER BY id")
        meta.forEach { it shouldBe "migration:V28:${bid(n)}|MigrateBusinessContacts|Business|BusinessContactsConsolidated|system:migration" }
        details.map { json.readTree(it) }
    }

    fun masked(p: Person, primary: Boolean, order: Int): Map<String, Any?> = mapOf(
        "name" to BusinessPiiMask.name(p.name), "email" to BusinessPiiMask.email(p.email), "phoneNumber" to BusinessPiiMask.phone(p.phone), "primary" to primary, "order" to order,
    )

    fun rowsOf(node: JsonNode): List<Map<String, Any?>> = (0 until node.size()).map { i ->
        val r = node.get(i)
        mapOf(
            "name" to r.get("name").asString(), "email" to r.get("email").asString(), "phoneNumber" to r.get("phoneNumber").asString(),
            "primary" to r.get("primary").also { it.isBoolean shouldBe true }.asBoolean(), "order" to r.get("order").asInt(),
        )
    }

    val v28 = statements(resource("/db/migration/master/V28__business_contact_consolidation.sql").readText())
    val v29 = statements(resource("/db/migration/master/V29__business_sales_manager.sql").readText())

    /** [name] migration의 앞 [k] 문장 + 실패 문장으로 바꾼 위치(나머지 파일은 그대로)에서 [target]까지 실패시킨다. */
    fun failAfter(name: String, statementsOf: List<String>, k: Int, failure: String, target: String) {
        val dir = workDir.resolve("$target-k$k").also { it.mkdirs() }
        resource("/db/migration/master").listFiles()!!.filter { it.name.endsWith(".sql") && !it.name.startsWith("V${target}__") }
            .forEach { it.copyTo(dir.resolve(it.name), overwrite = true) }
        dir.resolve(name).writeText((statementsOf.take(k) + failure).joinToString(";\n", postfix = ";\n"))
        shouldThrow<FlywayException> { flyway("filesystem:${dir.absolutePath}", MasterDbAccounts.RUNTIME_PRIVILEGES, target = target).migrate() }
    }

    test("V28 is DML only in statement order (§4.4 0~5) and V29 has ALGORITHM = COPY, LOCK = SHARED on every ALTER") {
        v28.map { it.lineSequence().first().trim() } shouldBe listOf(
            "SET @now = UTC_TIMESTAMP(3)", "SET SESSION group_concat_max_len = 65536",
            "INSERT INTO master_change_history (request_record_id, operation, aggregate_type, aggregate_id, change_type, actor_ref, occurred_at, detail)",
            "WITH cur AS (",
            "INSERT INTO business_contact (business_id, contact_role, name, email, phone_number, is_primary, display_order, effective_from, effective_to, created_by, ended_by)",
            "UPDATE business b",
        )
        v28.none { Regex("\\b(ALTER|CREATE|DROP|TRUNCATE|RENAME)\\b").containsMatchIn(it) } shouldBe true
        v28.none { it.contains("outbox", ignoreCase = true) } shouldBe true
        v29.map { it.lineSequence().first().trim() } shouldBe listOf("ALTER TABLE business_contact", "ALTER TABLE business", "CREATE TABLE business_sales_manager (")
        v29.filter { it.startsWith("ALTER") }.forEach { it.trimEnd().endsWith("ALGORITHM = COPY, LOCK = SHARED") shouldBe true }
    }

    test("T4-04 V28 failing after any statement rolls back as one transaction (rows unchanged, no history)") {
        real(target = "27").migrate()
        seed()
        val before = untouched()
        listOf(3, 4, 5, v28.size).forEach { k ->
            withClue("fail after V28 statement $k") {
                failAfter("V28__business_contact_consolidation.sql", v28, k, "SELECT 1 FROM v28_simulated_failure", "28")
                untouched() shouldBe before
                real().repair()
            }
        }
    }

    test("T4-03·T4-05·T4-05b V28 consolidates contacts and bumps exactly the businesses it records (masked history, monotonic time, no outbox)") {
        val outboxBefore = rows("SELECT COUNT(*) FROM outbox_event").single()
        val updatedBefore = rows("SELECT CONCAT(business_id, '|', DATE_FORMAT(updated_at, '%Y-%m-%d %H:%i:%s.%f')) FROM business ORDER BY business_id")
        val versions = (1..11).associateWith { version(it) }
        val contactsBefore = (1..11).associateWith { contactsOf(it) }
        real(target = "28").migrate()

        // 불변: 0명, 정상 1명, 규칙에 맞는 대기 제안, 실행된(base < version) 위반 제안.
        listOf(zero, normal, proposalOk, proposalStale).forEach { n ->
            withClue("unchanged ${bid(n)}") {
                version(n) shouldBe versions.getValue(n)
                contactsOf(n) shouldBe contactsBefore.getValue(n)
                rows("SELECT COUNT(*) FROM master_change_history WHERE aggregate_id = '${bid(n)}'") shouldBe listOf("0")
            }
        }

        // 5명·기본 3번째: 모두 종료 + 새 행(3번째 사람, 기본·순서 1, system:migration).
        current(five).map { Triple(it.name, it.primary, it.order) } shouldContainExactly listOf(Triple(person(33).name, true, 1))
        current(five).single().createdBy shouldBe "system:migration"
        contactsOf(five).filter { it.to != null }.map { it.endedBy }.distinct() shouldBe listOf("system:migration")
        contactsOf(five).count { it.to != null } shouldBe 5
        historyOf(five).single().let { h ->
            h.get("version").asInt() shouldBe 3
            h.get("businessId").asString() shouldBe bid(five)
            h.get("registrationStatus").asString() shouldBe "REGISTERED"
            h.get("reason").isNull shouldBe true
            val change = h.get("changes").single()
            change.get("field").asString() shouldBe "contacts"
            rowsOf(change.get("ended")) shouldBe (1..5).map { masked(person(30 + it), it == 3, it) }
            rowsOf(change.get("added")) shouldBe listOf(masked(person(33), true, 1))
        }

        // NIT-2·MINOR-D ⓐ: 기본이 이미 순서 1 → 그 행 유지, 순서 2만 종료, 새 INSERT 없음(행 수 2 그대로).
        contactsOf(retained).size shouldBe 2
        current(retained).map { it.name to it.createdBy } shouldBe listOf(person(41).name to actor)
        historyOf(retained).single().get("changes").single().let { change ->
            rowsOf(change.get("ended")) shouldBe listOf(masked(person(42), false, 2))
            change.get("added").size() shouldBe 0
        }

        // DRAFT 기본 없음 → 순서 1 사람으로 새 행.
        current(draftNoPrimary).map { Triple(it.name, it.primary, it.order) } shouldBe listOf(Triple(person(51).name, true, 1))
        historyOf(draftNoPrimary).single().get("registrationStatus").asString() shouldBe "DRAFT"

        // MINOR-D ⓑ: 미래 시각 행 → 종료(종료 시각 = effective_from) + 새 행 1개, 시작 = 종료 시각(기간 겹침 없음).
        current(futureRows).map { Triple(it.name, it.primary, it.order) } shouldBe listOf(Triple(person(62).name, true, 1))
        contactsOf(futureRows).filter { it.to != null }.forEach { it.to shouldBe it.from }
        current(futureRows).single().from shouldBe "2099-01-01 00:00:00.000000"

        // T4-05b: 정상 1명 + 위반 대기 제안(2명 / primary = false) → version + 1, 이력 changes: [], 담당자 불변.
        listOf(proposalTwo, proposalNotPrimary).forEach { n ->
            withClue("proposal violation ${bid(n)}") {
                contactsOf(n) shouldBe contactsBefore.getValue(n)
                historyOf(n).single().get("changes").size() shouldBe 0
            }
        }
        // T4-05: 담당자 3명 + 같은 3명 원문 대기 제안 → 정리 + version + 1(이력 1행 — 두 이유가 한 행).
        current(threeWithProposal).map { it.name } shouldBe listOf(person(111).name)
        historyOf(threeWithProposal).size shouldBe 1

        // version + 1 대상 = 이력 행 사업자(정확히 같은 집합), 그 밖 version 불변.
        val bumped = (1..11).filter { version(it) != versions.getValue(it) }
        bumped.forEach { version(it) shouldBe versions.getValue(it) + 1 }
        rows("SELECT aggregate_id FROM master_change_history WHERE request_record_id LIKE 'migration:V28:%' ORDER BY aggregate_id") shouldBe bumped.map(::bid)
        bumped shouldBe listOf(five, retained, draftNoPrimary, futureRows, proposalTwo, proposalNotPrimary, threeWithProposal)
        rows("SELECT DISTINCT updated_by FROM business WHERE business_id IN (${bumped.joinToString { "'${bid(it)}'" }})") shouldBe listOf("system:migration")

        // 시각: 기간 CHECK 성립, updated_at 감소 없음(미래 시각 사업자는 그대로), Outbox 0행 증가, 현재 담당자 2명 이상 0.
        rows("SELECT COUNT(*) FROM business_contact WHERE effective_to IS NOT NULL AND effective_to < effective_from") shouldBe listOf("0")
        val updatedAfter = rows("SELECT CONCAT(business_id, '|', DATE_FORMAT(updated_at, '%Y-%m-%d %H:%i:%s.%f')) FROM business ORDER BY business_id")
        updatedBefore.zip(updatedAfter).forEach { (b, a) -> (a.substringAfter('|') >= b.substringAfter('|')) shouldBe true }
        updatedAfter.single { it.startsWith(bid(futureRows)) }.substringAfter('|') shouldBe "2099-01-01 00:00:00.000000"
        rows("SELECT COUNT(*) FROM outbox_event") shouldBe listOf(outboxBefore)
        rows("SELECT COUNT(*) FROM (SELECT business_id FROM business_contact WHERE effective_to IS NULL GROUP BY business_id HAVING COUNT(*) > 1) x") shouldBe listOf("0")

        // 점검 SQL: V28 완료(V29 전) 상태, V29 전제 통과.
        inspect().values.toList() shouldBe listOf("7", "12", "3", "0", "0", "0", "0", "0", "0")
        precheck().let { it["multi_current_contacts"] shouldBe "0"; it["v29_ok"] shouldBe "1" }
    }

    test("T4-04 V29 partial failure: inspect locates the step, revert restores the V28-complete state, refusals hold") {
        val v28Complete = inspect()
        val before = untouched()
        (1..v29.size).forEach { k ->
            withClue("fail after V29 statement $k") {
                failAfter("V29__business_sales_manager.sql", v29, k, "DROP TABLE v29_simulated_failure", "29")
                rows("SELECT success FROM flyway_schema_history WHERE version = '29'") shouldBe listOf("0")
                val applied = inspect()
                applied["current_business_key"] shouldBe "1"
                applied["sales_manager_required"] shouldBe if (k >= 2) "1" else "0"
                applied["sales_manager_table"] shouldBe if (k >= 3) "1" else "0"
                if (k == 3) {
                    // migration 밖 행(배정 행)이 있으면 되돌림이 첫 변경 전에 거부한다.
                    exec("INSERT INTO business_sales_manager (business_id, assignment_seq, manager_ref, effective_from, assigned_by) VALUES ('${bid(normal)}', 1, '$actor', '$past', '$actor')")
                    precheck()["revert_ok"] shouldBe "0"
                    causeCode(shouldThrow<SQLException> { revert() }) shouldBe 1146
                    inspect()["sales_manager_table"] shouldBe "1"
                    exec("DELETE FROM business_sales_manager")
                }
                precheck().let { it["revert_ok"] shouldBe "1"; it["flyway_state_mismatch"] shouldBe "0"; it["foreign_rows"] shouldBe "0" }
                revert()
                inspect() shouldBe v28Complete
                untouched() shouldBe before
                real().repair()
            }
        }
    }

    test("T4-04·T4-20 V29·V30 complete: one current contact per business, sales manager CHECKs, revert refused on the completed DB") {
        // BIZ-KYC-CONTACT-001 S2: V32가 V29의 현재 1명 UNIQUE를 지우므로(D-GOV-040 ⑤) V29·V30 완료 상태는 V31까지로 본다(V32 이후는 BusinessContactRoleMigrationSpec).
        real(target = "31").migrate()
        inspect().values.toList() shouldBe listOf("7", "12", "3", "0", "1", "1", "1", "1", "1")
        precheck()["flyway_state_mismatch"] shouldBe "1"
        causeCode(shouldThrow<SQLException> { revert() }) shouldBe 1146

        // 두 번째 현재 담당자 → UNIQUE 1062(Domain·parser 다음 DB 이중 방어).
        val second = person(200)
        causeCode(shouldThrow<SQLException> { contact(normal, second, primary = false, order = 2) }) shouldBe 1062

        // manager_ref: ADMIN 정규형·Demo seed만(다른 system:* 거부 — fail-closed, §4.11).
        exec("INSERT INTO business_sales_manager (business_id, assignment_seq, manager_ref, effective_from, assigned_by) VALUES ('${bid(normal)}', 1, 'system:demo-seed', '$past', 'system:demo-seed')")
        listOf("system:migration", "system:other", "admin:not-an-account", "adm_01JCBZ0000000000000000OP01").forEachIndexed { i, ref ->
            withClue(ref) {
                causeCode(
                    shouldThrow<SQLException> {
                        exec("INSERT INTO business_sales_manager (business_id, assignment_seq, manager_ref, effective_from, assigned_by) VALUES ('${bid(zero)}', ${i + 1}, '$ref', '$past', '$actor')")
                    },
                ) shouldBe 3819
            }
        }
        // 현재 행 하나(uk_bsm_current): 종료 없이 두 번째 현재 행 → 1062.
        causeCode(
            shouldThrow<SQLException> {
                exec("INSERT INTO business_sales_manager (business_id, assignment_seq, manager_ref, effective_from, assigned_by) VALUES ('${bid(normal)}', 2, '$actor', '$past', '$actor')")
            },
        ) shouldBe 1062
        // DRAFT는 필수 표시 1 불가, 기존 행 기본 0(경과 규정).
        causeCode(shouldThrow<SQLException> { exec("UPDATE business SET sales_manager_required = 1 WHERE business_id = '${bid(draftNoPrimary)}'") }) shouldBe 3819
        rows("SELECT DISTINCT sales_manager_required FROM business") shouldBe listOf("0")
    }
})
