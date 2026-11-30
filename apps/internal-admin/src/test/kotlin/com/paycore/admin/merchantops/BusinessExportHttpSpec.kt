package com.paycore.admin.merchantops

import ch.qos.logback.classic.Logger
import ch.qos.logback.classic.spi.ILoggingEvent
import ch.qos.logback.core.read.ListAppender
import com.paycore.admin.account.AdminAccountStorage
import com.paycore.admin.account.LoginReadyAccounts
import com.paycore.admin.account.domain.AdminRole
import com.paycore.admin.approval.ApprovalPath
import com.paycore.admin.merchantops.adapter.integration.MicrometerMerchantOpsMetrics
import com.paycore.admin.merchantops.application.BusinessExportRows
import com.paycore.admin.support.AdminDbAccounts
import com.paycore.admin.support.AdminDbTest
import com.paycore.admin.support.AdminHttpClient
import com.paycore.admin.support.StubMasterOpsServer
import com.paycore.admin.support.SwitchableAuditStore
import com.paycore.admin.support.SwitchableAuditStoreConfig
import com.paycore.admin.support.column
import com.paycore.admin.support.update
import io.kotest.assertions.withClue
import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.string.shouldMatch
import io.kotest.matchers.string.shouldNotContain
import io.micrometer.core.instrument.MeterRegistry
import org.apache.poi.xssf.usermodel.XSSFWorkbook
import org.slf4j.LoggerFactory
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.context.annotation.Import
import org.springframework.http.MediaType
import org.springframework.mock.web.MockHttpServletResponse
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.testcontainers.mysql.MySQLContainer
import tools.jackson.databind.JsonNode
import tools.jackson.databind.json.JsonMapper
import tools.jackson.databind.node.ObjectNode
import java.io.ByteArrayInputStream
import java.util.zip.ZipInputStream

/**
 * BIZ-GUIDE-ALIGN-001 T4-09·T4-12·T4-13·T4-15·T4-18(서버 부분) 내려받기 HTTP(실제 2단계 로그인 세션·실제 MySQL, MASTER = 실제 HTTP 대역 — 응답은 MASTER 생성기로 만든 골든 v1):
 * 응답 헤더·파일, 오류 JSON(422 `maxRows`·429 `window`·`perMinute`·400 `fieldErrors`), 감사 쓰기 실패 → 파일 없음, 영업 담당자 참조는 이 세션 LIST_FILTER 대응표만,
 * 사유·원문 canary 0건(로그·감사 전 열·지표·오류 본문·파일), POI 임시 파일 0건. 값은 시험 값이다(운영값 아님).
 */
@SpringBootTest
@AutoConfigureMockMvc
@AdminDbTest
@Import(AdminAccountStorage::class, LoginReadyAccounts::class, ApprovalPath::class, SwitchableAuditStoreConfig::class)
class BusinessExportHttpSpec(
    private val mockMvc: MockMvc,
    private val ready: LoginReadyAccounts,
    private val path: ApprovalPath,
    private val container: MySQLContainer,
    private val registry: MeterRegistry,
    private val auditStore: SwitchableAuditStore,
) : BehaviorSpec({

    StubMasterOpsServer.start()
    afterEach { auditStore.failOn(null) }
    val json = JsonMapper.builder().build()
    val golden: JsonNode = json.readTree(requireNotNull(BusinessExportHttpSpec::class.java.getResourceAsStream("/contracts/business-export-response-shape-v1.golden.json")).readAllBytes())
    val exports = "/internal/v1/admin/businesses/exports"
    val reasonCanary = "엑셀사유캔어리문구"
    fun withRole(role: AdminRole) = ready.withoutRoles().also { path.grant(it.account.id, role) }
    fun loggedIn(account: LoginReadyAccounts.LoginReady) = AdminHttpClient(mockMvc).also { it.login(account.loginName, account.password, account.secret).status shouldBe 200 }
    fun export(client: AdminHttpClient, body: String): MockHttpServletResponse =
        client.perform(post("/api/businesses/exports").contentType(MediaType.APPLICATION_JSON).accept(MediaType.ALL).content(body), true)
    fun replyMaster(body: String, status: Int = 200) = StubMasterOpsServer.reply(exports, StubMasterOpsServer.Reply(status, body))
    fun replyGolden(name: String = "export") = replyMaster(json.writeValueAsString(golden.get(name)))
    fun rows(actorId: String) = AdminDbAccounts.root(container).use {
        it.column(
            "SELECT CONCAT(result_code, '|', COALESCE(detail, '-'), '|', COALESCE(target_ref, '-'), '|', COALESCE(reason, '-')) FROM admin_audit_event " +
                "WHERE actor_id = ? AND action = 'BUSINESS_LIST_EXPORTED' ORDER BY event_id",
            actorId,
        )
    }
    fun keyRows(actorId: String) = AdminDbAccounts.root(container).use {
        it.column("SELECT COUNT(*) FROM admin_audit_business_list_item i JOIN admin_audit_event e ON e.event_id = i.event_id WHERE e.actor_id = ?", actorId).single().toLong()
    }
    fun entries(file: ByteArray): Map<String, String> = buildMap {
        ZipInputStream(ByteArrayInputStream(file)).use { zip -> generateSequence { zip.nextEntry }.forEach { put(it.name, String(zip.readAllBytes(), Charsets.UTF_8)) } }
    }
    fun counter(result: String): Double = registry.find(MicrometerMerchantOpsMetrics.BUSINESS_LIST_EXPORT).tag("result", result).counter()?.count() ?: 0.0
    val defaults = "name=N;type=-;status=-;from=-;to=-;ufrom=-;uto=-;contract=-;sm=-;sort=CREATED_AT;dir=DESC"
    val validBody = """{"reason":"$reasonCanary"}"""

    Given("T4-13 a successful export") {
        Then("200 xlsx: content type, attachment file name with the KST time only, no-store, no-cache, nosniff, Content-Length; one OK audit row with rows, no key rows") {
            val operator = withRole(AdminRole.OPERATOR)
            val client = loggedIn(operator)
            replyGolden()
            val before = StubMasterOpsServer.requestsForPath(exports).size
            val okBefore = counter("OK")
            val r = export(client, """{"registrationStatus":"REGISTERED","sort":"UPDATED_AT","direction":"DESC","reason":"$reasonCanary"}""")
            withClue(r.contentAsString) { r.status shouldBe 200 }
            r.contentType shouldBe "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
            r.getHeader("Content-Disposition")!! shouldMatch Regex("^attachment; filename=\"businesses-[0-9]{8}-[0-9]{6}\\.xlsx\"$")
            r.getHeader("Content-Disposition")!! shouldNotContain "REGISTERED"
            r.getHeaders("Cache-Control").joinToString(",") shouldContain "no-store"
            r.getHeader("Pragma") shouldBe "no-cache"
            r.getHeaders("X-Content-Type-Options") shouldBe listOf("nosniff")
            r.getHeader("Content-Length") shouldBe r.contentAsByteArray.size.toString()
            XSSFWorkbook(ByteArrayInputStream(r.contentAsByteArray)).use { wb ->
                wb.numberOfSheets shouldBe 1
                val sheet = wb.getSheetAt(0)
                sheet.lastRowNum shouldBe 3
                (0 until 9).map { sheet.getRow(0).getCell(it).stringCellValue } shouldBe BusinessExportRows.HEADER
                sheet.getRow(1).getCell(0).stringCellValue shouldBe "000-00-*****"
                sheet.getRow(1).getCell(2).stringCellValue shouldBe "D******"
                sheet.getRow(2).getCell(5).stringCellValue shouldBe "상담 중"
                sheet.getRow(3).getCell(2).stringCellValue shouldBe ""
            }
            String(StubMasterOpsServer.requestsForPath(exports).drop(before).single().body, Charsets.UTF_8) shouldBe
                """{"registrationStatus":"REGISTERED","sort":"UPDATED_AT","direction":"DESC","limit":1000}"""
            rows(operator.account.id.value) shouldBe listOf(
                "OK|name=N;type=-;status=REGISTERED;from=-;to=-;ufrom=-;uto=-;contract=-;sm=-;sort=UPDATED_AT;dir=DESC;reason=Y;max=1000;at=2026-11-17T02:00:00.123Z;rows=3;file=OK|-|-",
            )
            keyRows(operator.account.id.value) shouldBe 0L
            (counter("OK") - okBefore) shouldBe 1.0
        }
    }

    Given("T4-09 error responses over HTTP (JSON, no condition, reason or row value)") {
        Then("more → 422 EXPORT_TOO_LARGE with maxRows; MASTER 503 → 503 UNAVAILABLE; a raw number from MASTER → 503 (no file)") {
            val approver = withRole(AdminRole.APPROVER)
            val client = loggedIn(approver)
            replyGolden("exportOverLimit")
            export(client, validBody).let {
                (it.status to it.contentAsString) shouldBe (422 to """{"error":"EXPORT_TOO_LARGE","maxRows":1000}""")
                it.contentType!! shouldContain "application/json"
            }
            replyMaster("""{"error":"TEMPORARILY_UNAVAILABLE"}""", 503)
            export(client, validBody).let { (it.status to it.contentAsString) shouldBe (503 to """{"error":"UNAVAILABLE"}""") }
            val leaky = (golden.get("export").deepCopy() as ObjectNode).also { (it.get("items").get(0) as ObjectNode).put("registrationNumberMasked", "1234567891") }
            replyMaster(json.writeValueAsString(leaky))
            export(client, validBody).let { (it.status to it.contentAsString) shouldBe (503 to """{"error":"UNAVAILABLE"}""") }
            rows(approver.account.id.value) shouldBe listOf(
                "LIMIT_EXCEEDED|$defaults;reason=Y;max=1000;at=2026-11-17T02:00:00.123Z;rows=-;file=TOO_LARGE|-|-",
                "UNAVAILABLE|$defaults;reason=Y;max=1000;at=-;rows=-;file=-|-|-",
                "UNAVAILABLE|$defaults;reason=Y;max=1000;at=-;rows=-;file=-|-|-",
            )
        }
        Then("the 4th export in a minute → 429 RATE_LIMITED window=EXPORT perMinute=3 (MASTER not called)") {
            awaitFreshExportMinute()
            val operator = withRole(AdminRole.OPERATOR)
            val client = loggedIn(operator)
            replyGolden("exportOverLimit")
            repeat(3) { export(client, validBody).status shouldBe 422 }
            val before = StubMasterOpsServer.requestsForPath(exports).size
            export(client, validBody).let { (it.status to it.contentAsString) shouldBe (429 to """{"error":"RATE_LIMITED","window":"EXPORT","perMinute":3}""") }
            StubMasterOpsServer.requestsForPath(exports).size shouldBe before
            rows(operator.account.id.value).last() shouldBe "RATE_LIMITED|$defaults;reason=Y;max=1000;at=-;rows=-;file=-|-|-"
        }
        Then("reason errors → 400 with fieldErrors (no value); after/limit/registrationNumber fields → 400 INVALID_INPUT for OPERATOR; no audit, MASTER not called") {
            val operator = withRole(AdminRole.OPERATOR)
            val client = loggedIn(operator)
            val before = StubMasterOpsServer.requestsForPath(exports).size
            mapOf(
                "{}" to "REQUIRED", """{"reason":null}""" to "REQUIRED", """{"reason":"   "}""" to "REQUIRED", """{"reason":"${"가".repeat(201)}"}""" to "TOO_LONG",
                """{"reason":"a\nb"}""" to "FORMAT", """{"reason":12}""" to "FORMAT",
            ).forEach { (body, code) ->
                withClue(body.take(20)) {
                    export(client, body).let { (it.status to it.contentAsString) shouldBe (400 to """{"error":"INVALID_INPUT","fieldErrors":[{"path":"reason","code":"$code"}]}""") }
                }
            }
            listOf(
                """{"reason":"r","after":"x"}""", """{"reason":"r","limit":10}""", """{"reason":"r","registrationNumber":"1234567891"}""", "[]", """{"reason":"r","reason":"s"}""",
                """{"reason":"r","businessType":1}""",
            ).forEach { body ->
                withClue(body) { export(client, body).let { (it.status to it.contentAsString) shouldBe (400 to """{"error":"INVALID_INPUT"}""") } }
            }
            export(client, """{"businessType":"X","reason":"r"}""").let { (it.status to it.contentAsString) shouldBe (400 to """{"error":"INVALID_INPUT"}""") }
            rows(operator.account.id.value).shouldBeEmpty()
            StubMasterOpsServer.requestsForPath(exports).size shouldBe before
        }
        Then("VIEWER → 403 FORBIDDEN audited with the reason class; a malformed body from VIEWER → 403 body=MALFORMED;reason=-") {
            val viewer = withRole(AdminRole.VIEWER)
            val client = loggedIn(viewer)
            export(client, "{}").let { (it.status to it.contentAsString) shouldBe (403 to """{"error":"FORBIDDEN"}""") }
            // NIT-1: Accept가 xlsx뿐이어도 오류는 JSON(406 아님).
            client.perform(
                post("/api/businesses/exports").contentType(MediaType.APPLICATION_JSON)
                    .accept(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")).content(validBody),
                true,
            ).let {
                (it.status to it.contentAsString) shouldBe (403 to """{"error":"FORBIDDEN"}""")
                it.contentType!! shouldContain "application/json"
            }
            export(client, validBody).status shouldBe 403
            export(client, """{"reason":"r","after":"x"}""").status shouldBe 403
            rows(viewer.account.id.value) shouldBe listOf(
                "FORBIDDEN|$defaults;reason=N;max=1000;at=-;rows=-;file=-|-|-",
                "FORBIDDEN|$defaults;reason=Y;max=1000;at=-;rows=-;file=-|-|-",
                "FORBIDDEN|$defaults;reason=Y;max=1000;at=-;rows=-;file=-|-|-",
                "FORBIDDEN|body=MALFORMED;reason=-|-|-",
            )
        }
    }

    Given("T4-12 audit write failure") {
        Then("the audit store fails → 503 AUDIT_UNAVAILABLE, no xlsx bytes; INSERT on admin_audit_event revoked on the real DB (1142) → the same") {
            val operator = withRole(AdminRole.OPERATOR)
            val client = loggedIn(operator)
            replyGolden()
            auditStore.failOn { it.action == "BUSINESS_LIST_EXPORTED" }
            export(client, validBody).let {
                (it.status to it.contentAsString) shouldBe (503 to """{"error":"AUDIT_UNAVAILABLE"}""")
                it.contentType!! shouldContain "application/json"
            }
            auditStore.failOn(null)
            val table = "`${AdminDbAccounts.ADMIN_DATABASE}`.`admin_audit_event`"
            AdminDbAccounts.root(container).use { it.update("REVOKE INSERT ON $table FROM `${AdminDbAccounts.ADMIN_RUNTIME_ROLE}`") }
            try {
                export(client, validBody).let {
                    (it.status to it.contentAsString) shouldBe (503 to """{"error":"AUDIT_UNAVAILABLE"}""")
                    it.contentAsByteArray.take(2) shouldBe """{"""".toByteArray().take(2)
                }
            } finally {
                AdminDbAccounts.root(container).use { it.update("GRANT INSERT ON $table TO `${AdminDbAccounts.ADMIN_RUNTIME_ROLE}`") }
            }
            rows(operator.account.id.value).shouldBeEmpty()
            export(client, validBody).status shouldBe 200
            rows(operator.account.id.value).size shouldBe 1
        }
    }

    Given("T4-18 server part — sales manager reference from this session's LIST_FILTER table only (S3-3 NIT-5)") {
        Then("a LIST_FILTER ref → MASTER salesManager admin:<account>; a REGISTRATION ref, another session's ref or a forged ref → 400, MASTER not called, no audit") {
            val operator = withRole(AdminRole.OPERATOR)
            val other = withRole(AdminRole.OPERATOR)
            val manager = withRole(AdminRole.OPERATOR)
            val client = loggedIn(operator)
            val otherClient = loggedIn(other)
            fun ref(c: AdminHttpClient, purpose: String): String {
                val res = c.perform(get("/api/sales-managers?purpose=$purpose"), false)
                res.status shouldBe 200
                val items = json.readTree(res.contentAsString).get("items")
                return (0 until items.size()).map { items.get(it) }.first { it.get("displayName").asString() == "Admin ${manager.account.id.value.takeLast(4)}" }.get("ref").asString()
            }
            replyGolden()
            val listRef = ref(client, "LIST_FILTER")
            val before = StubMasterOpsServer.requestsForPath(exports).size
            export(client, """{"salesManager":"$listRef","reason":"r"}""").status shouldBe 200
            json.readTree(StubMasterOpsServer.requestsForPath(exports).drop(before).single().body).get("salesManager").asString() shouldBe "admin:${manager.account.id.value}"
            listOf(ref(client, "REGISTRATION"), ref(otherClient, "LIST_FILTER"), "smg_AAAAAAAAAAAAAAAAAAAAAA", manager.account.id.value).forEach { bad ->
                withClue(bad.take(6)) { export(client, """{"salesManager":"$bad","reason":"r"}""").let { (it.status to it.contentAsString) shouldBe (400 to """{"error":"INVALID_INPUT"}""") } }
            }
            StubMasterOpsServer.requestsForPath(exports).size shouldBe before + 1
            rows(operator.account.id.value).single() shouldContain ";sm=${manager.account.id.value};"
        }
    }

    Given("T4-15 canaries over HTTP") {
        Then("the reason text is in no log line, audit column, meter, error body or file; a raw representative or number from MASTER never reaches a file; POI creates no temp file") {
            val operator = withRole(AdminRole.OPERATOR)
            val client = loggedIn(operator)
            val rawRepresentative = "원문대표캔어리"
            val rawNumber = "1234567891"
            val poiTmp = java.nio.file.Files.createTempDirectory("paycore-export-http-tmp").toFile()
            org.apache.poi.util.TempFile.setTempFileCreationStrategy(org.apache.poi.util.DefaultTempFileCreationStrategy(poiTmp))
            val root = LoggerFactory.getLogger(org.slf4j.Logger.ROOT_LOGGER_NAME) as Logger
            val appender = ListAppender<ILoggingEvent>().apply { start() }
            root.addAppender(appender)
            val bodies = mutableListOf<String>()
            val file: ByteArray
            try {
                replyGolden()
                file = export(client, validBody).also { it.status shouldBe 200 }.contentAsByteArray
                listOf(
                    (golden.get("export").deepCopy() as ObjectNode).also { (it.get("items").get(0) as ObjectNode).put("representativeNameMasked", rawRepresentative) },
                    (golden.get("export").deepCopy() as ObjectNode).also { (it.get("items").get(0) as ObjectNode).put("registrationNumberMasked", rawNumber) },
                ).forEach { leaky ->
                    replyMaster(json.writeValueAsString(leaky))
                    bodies += export(client, validBody).also { it.status shouldBe 503 }.contentAsString
                }
                bodies += export(client, """{"reason":"$reasonCanary${"가".repeat(200)}"}""").also { it.status shouldBe 400 }.contentAsString
            } finally {
                root.detachAppender(appender)
                org.apache.poi.util.TempFile.setTempFileCreationStrategy(org.apache.poi.util.DefaultTempFileCreationStrategy())
            }
            poiTmp.walkTopDown().filter { it.isFile }.toList().shouldBeEmpty()
            val xml = entries(file).values.joinToString("\n")
            listOf(reasonCanary, rawRepresentative, rawNumber, rawNumber.take(6)).forEach { c -> withClue(c) { xml shouldNotContain c } }
            val canaries = listOf(reasonCanary, rawRepresentative, rawNumber)
            bodies.forEach { b -> canaries.forEach { c -> b shouldNotContain c } }
            appender.list.map { it.formattedMessage + " " + (it.throwableProxy?.message ?: "") }.forEach { line -> canaries.forEach { c -> withClue(line) { line shouldNotContain c } } }
            registry.meters.flatMap { m -> m.id.tags.map { it.value } + m.id.name }.forEach { v -> canaries.forEach { c -> withClue(v) { v shouldNotContain c } } }
            AdminDbAccounts.root(container).use { c ->
                val columns = c.column(
                    "SELECT column_name FROM information_schema.columns WHERE table_schema = ? AND table_name = 'admin_audit_event' " +
                        "AND data_type IN ('char', 'varchar', 'text', 'binary', 'varbinary') ORDER BY ordinal_position",
                    AdminDbAccounts.ADMIN_DATABASE,
                )
                columns.forEach { column ->
                    canaries.forEach { canary ->
                        withClue("$column ~ $canary") { c.column("SELECT COUNT(*) FROM admin_audit_event WHERE CAST(`$column` AS CHAR) LIKE ?", "%$canary%") shouldBe listOf("0") }
                    }
                }
            }
            rows(operator.account.id.value).map { it.substringBefore('|') } shouldBe listOf("OK", "UNAVAILABLE", "UNAVAILABLE")
            appender.list.map { it.formattedMessage }.filter { it.startsWith("operation=business-export ") } shouldBe listOf(
                "operation=business-export result=OK rows=3", "operation=business-export result=UNAVAILABLE rows=-", "operation=business-export result=UNAVAILABLE rows=-",
                "operation=business-export result=INVALID_INPUT rows=-",
            )
        }
    }
})

/** 현재 분이 20초 안에 끝나면 다음 분까지 기다린다(분 고정 창 경계 회피). */
private fun awaitFreshExportMinute() {
    val left = 60_000L - System.currentTimeMillis() % 60_000L
    if (left < 20_000L) Thread.sleep(left + 200)
}
