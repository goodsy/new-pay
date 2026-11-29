package com.paycore.admin.merchantops

import ch.qos.logback.classic.Logger
import ch.qos.logback.classic.spi.ILoggingEvent
import ch.qos.logback.core.read.ListAppender
import com.paycore.admin.account.AdminAccountStorage
import com.paycore.admin.account.LoginReadyAccounts
import com.paycore.admin.account.domain.AdminRole
import com.paycore.admin.approval.ApprovalPath
import com.paycore.admin.audit.application.provided.AdminAuditRecorder
import com.paycore.admin.audit.application.provided.AuditRecord
import com.paycore.admin.merchantops.adapter.integration.MicrometerMerchantOpsMetrics
import com.paycore.admin.support.AdminDbAccounts
import com.paycore.admin.support.AdminDbTest
import com.paycore.admin.support.AdminHttpClient
import com.paycore.admin.support.StubMasterOpsServer
import com.paycore.admin.support.SwitchableAuditStore
import com.paycore.admin.support.SwitchableAuditStoreConfig
import com.paycore.admin.support.column
import com.paycore.admin.support.update
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.assertions.withClue
import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.string.shouldNotContain
import io.micrometer.core.instrument.MeterRegistry
import org.slf4j.LoggerFactory
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.context.annotation.Import
import org.springframework.http.MediaType
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.transaction.PlatformTransactionManager
import org.springframework.transaction.support.TransactionTemplate
import org.testcontainers.mysql.MySQLContainer
import tools.jackson.databind.JsonNode
import tools.jackson.databind.json.JsonMapper
import java.time.Instant
import java.time.temporal.ChronoUnit

/**
 * ADMIN-BIZ-UI-FB-001 B3(명세 rev 0.3a §3.4~§3.8 — D-GOV-028 ①·D-GOV-029 ①③) 사업자 목록 조회 감사 HTTP(실제 2단계 로그인 세션·실제 MySQL, MASTER = 실제 HTTP 대역):
 * - T3-08 감사 행 쓰기 실패(저장 Port 주입) / **키 행 쓰기 실패(자식 표 INSERT 권한 회수 — 실제 DB 1142)** → 503 `AUDIT_UNAVAILABLE`, 감사 행·키 행 모두 0(같은 ADMIN 로컬 TX rollback),
 *   응답에 대표자 없음. 51번째 키·형식 위반 키는 감사 모듈이 쓰기 전에 거절(같은 TX 안 — 0행).
 * - T3-09 canary 대표자·상호 접두: 목록 응답에만 있고 로그·`admin_audit_event` 전 열·자식 표·오류 본문 0건, detail `name=Y;nameLen=n`.
 * - T3-10 '더 보기' 2쪽 → 2행(두 번째 `after`), 다시 읽기 3쪽 → 3행, 각 행 키 = 그 쪽 키(응답 순서).
 * - T3-14 원문 반환 카운터(label 없음) = 반환한 비null 대표자 수.
 * 공유 DB 격리: 시험마다 새 계정(actor_id로 감사 행을 고른다). canary는 이 시험 고유 값(Demo 시험 값, 운영값 아님).
 */
@SpringBootTest
@AutoConfigureMockMvc
@AdminDbTest
@Import(AdminAccountStorage::class, LoginReadyAccounts::class, ApprovalPath::class, SwitchableAuditStoreConfig::class)
class BusinessListAuditHttpSpec(
    private val mockMvc: MockMvc,
    private val ready: LoginReadyAccounts,
    private val path: ApprovalPath,
    private val container: MySQLContainer,
    private val registry: MeterRegistry,
    private val auditStore: SwitchableAuditStore,
    private val recorder: AdminAuditRecorder,
    private val transactionManager: PlatformTransactionManager,
) : BehaviorSpec({

    StubMasterOpsServer.start()
    afterEach { auditStore.failOn(null) }
    val json = JsonMapper.builder().build()
    val searches = "/internal/v1/admin/businesses/searches"
    val canaryRepresentative = "목록캔어리대표"
    val canaryPrefix = "목록캔어리상"
    var keySeq = System.nanoTime() % 1_000_000L
    fun key() = "biz_01JE" + (++keySeq).toString().padStart(22, '0')
    fun withRole(role: AdminRole) = ready.withoutRoles().also { path.grant(it.account.id, role) }
    fun loggedIn(account: LoginReadyAccounts.LoginReady) = AdminHttpClient(mockMvc).also { it.login(account.loginName, account.password, account.secret).status shouldBe 200 }
    fun search(client: AdminHttpClient, body: String) = client.perform(post("/api/businesses/searches").contentType(MediaType.APPLICATION_JSON).content(body), true)
    fun item(id: String, name: String?, count: Int = if (name == null) 0 else 1) =
        """{"businessId":"$id","businessName":"${canaryPrefix}호","registrationNumber":"9120000004","businessType":"INDIVIDUAL","registrationStatus":"REGISTERED",""" +
            """"verificationStatus":"NOT_CHECKED","representativeName":${if (name == null) "null" else "\"$name\""},"representativeCount":$count,"merchantCount":0,""" +
            """"contractSummary":{"kind":"NONE","status":null},"createdAt":"2026-11-17T00:30:00.000Z","updatedAt":"2026-11-17T01:00:00.000Z"}"""
    fun page(ids: List<String>, next: String?, name: (String) -> String? = { canaryRepresentative }) =
        """{"items":[${ids.joinToString(",") { item(it, name(it)) }}],"next":${if (next == null) "null" else "\"$next\""}}"""
    fun rows(actorId: String) = AdminDbAccounts.root(container).use {
        it.column(
            "SELECT CONCAT(e.result_code, '|', COALESCE(e.detail, '-'), '|', COALESCE(e.target_ref, '-'), '|', " +
                "COALESCE((SELECT GROUP_CONCAT(i.business_id ORDER BY i.ordinal SEPARATOR ',') FROM admin_audit_business_list_item i WHERE i.event_id = e.event_id), '-')) " +
                "FROM admin_audit_event e WHERE e.actor_id = ? AND e.action = 'BUSINESS_LIST_VIEWED' ORDER BY e.event_id",
            actorId,
        )
    }
    fun keyRows(actorId: String) = AdminDbAccounts.root(container).use {
        it.column(
            "SELECT COUNT(*) FROM admin_audit_business_list_item i JOIN admin_audit_event e ON e.event_id = i.event_id WHERE e.actor_id = ?", actorId,
        ).single().toLong()
    }
    fun rawCounter(): Double = registry.find(MicrometerMerchantOpsMetrics.BUSINESS_LIST_RAW_NAMES).counter()?.count() ?: 0.0

    Given("T3-10 audit unit = one row per ADMIN list API call (명세 §3.6)") {
        Then("first page + 'more' → 2 rows (the second with after), a reload of 3 pages → 3 more rows; each row's keys = that page's keys in response order") {
            val operator = withRole(AdminRole.OPERATOR)
            val client = loggedIn(operator)
            val p1 = listOf(key(), key())
            val p2 = listOf(key(), key())
            val p3 = listOf(key())
            // 기대값 변경(BIZ-GUIDE-ALIGN-001 §4.2 — 값 커서): MASTER next·화면 after = `<사업자 키>.1.C.D.<base64url>`(ADMIN은 그대로 넘기고 감사에는 앞 사업자 키만).
            fun cursor(id: String) = "$id.1.C.D.MTc5MTUxMTIwMDAwMA"
            StubMasterOpsServer.replyWith(searches) { body ->
                val after = json.readTree(body).get("after")?.asString()
                StubMasterOpsServer.Reply(
                    200,
                    when (after) {
                        null -> page(p1, cursor(p1.last()))
                        cursor(p1.last()) -> page(p2, cursor(p2.last()))
                        else -> page(p3, null)
                    },
                )
            }
            try {
                search(client, """{"limit":2}""").status shouldBe 200
                search(client, """{"limit":2,"after":"${cursor(p1.last())}"}""").status shouldBe 200
                // 다시 읽기(화면 reloadList — 첫 쪽부터 쪽마다 API 1회, 화면이 보내는 표시는 없다).
                search(client, """{"limit":2}""").status shouldBe 200
                search(client, """{"limit":2,"after":"${cursor(p1.last())}"}""").status shouldBe 200
                search(client, """{"limit":2,"after":"${cursor(p2.last())}"}""").status shouldBe 200
            } finally {
                StubMasterOpsServer.clearDynamic(searches)
            }
            fun d(after: String, count: Int, more: String) = "name=N;type=-;status=-;from=-;to=-;ufrom=-;uto=-;contract=-;sm=-;sort=CREATED_AT;dir=DESC;after=$after;limit=2;count=$count;more=$more"
            rows(operator.account.id.value) shouldBe listOf(
                "OK|${d("-", 2, "Y")}|-|${p1.joinToString(",")}",
                "OK|${d(p1.last(), 2, "Y")}|-|${p2.joinToString(",")}",
                "OK|${d("-", 2, "Y")}|-|${p1.joinToString(",")}",
                "OK|${d(p1.last(), 2, "Y")}|-|${p2.joinToString(",")}",
                "OK|${d(p2.last(), 1, "N")}|-|${p3.joinToString(",")}",
            )
        }
    }

    Given("T3-09·T3-14 canary representative and name prefix") {
        Then("the raw name is only in the list response (view RAW); logs, every admin_audit_event column, the key table and error bodies have 0 hits; detail name=Y;nameLen=n; the raw counter adds the non-null names") {
            val approver = withRole(AdminRole.APPROVER)
            val client = loggedIn(approver)
            val ids = listOf(key(), key(), key())
            StubMasterOpsServer.reply(searches, StubMasterOpsServer.Reply(200, page(ids, null) { if (it == ids[1]) null else canaryRepresentative }))
            val root = LoggerFactory.getLogger(org.slf4j.Logger.ROOT_LOGGER_NAME) as Logger
            val appender = ListAppender<ILoggingEvent>().apply { start() }
            root.addAppender(appender)
            val before = rawCounter()
            val errorBodies = mutableListOf<String>()
            val listBody: String
            try {
                listBody = search(client, """{"displayNamePrefix":"$canaryPrefix","limit":3}""").let {
                    it.status shouldBe 200
                    it.contentAsString
                }
                // 오류 본문: MASTER 503 → 503 MASTER_UNAVAILABLE(같은 조건) / 형식 위반 400.
                StubMasterOpsServer.reply(searches, StubMasterOpsServer.Reply(503, """{"error":"TEMPORARILY_UNAVAILABLE"}"""))
                errorBodies += search(client, """{"displayNamePrefix":"$canaryPrefix"}""").also { it.status shouldBe 503 }.contentAsString
                errorBodies += search(client, """{"displayNamePrefix":"$canaryPrefix","limit":51}""").also { it.status shouldBe 400 }.contentAsString
            } finally {
                root.detachAppender(appender)
            }
            val doc: JsonNode = json.readTree(listBody)
            (0 until 3).map { doc.get("items").get(it).let { n -> "${n.get("representativeName")}|${n.get("representativeNameView").asString()}" } } shouldBe
                listOf("\"$canaryRepresentative\"|RAW", "null|RAW", "\"$canaryRepresentative\"|RAW")
            (rawCounter() - before) shouldBe 2.0
            registry.find(MicrometerMerchantOpsMetrics.BUSINESS_LIST_RAW_NAMES).counter()!!.id.tags.shouldBeEmpty()
            val canaries = listOf(canaryRepresentative, canaryPrefix)
            errorBodies shouldBe listOf("""{"error":"MASTER_UNAVAILABLE"}""", """{"error":"INVALID_INPUT"}""")
            appender.list.map { it.formattedMessage + " " + (it.throwableProxy?.message ?: "") }.forEach { line -> canaries.forEach { c -> withClue(line) { line shouldNotContain c } } }
            AdminDbAccounts.root(container).use { c ->
                val columns = c.column(
                    "SELECT column_name FROM information_schema.columns WHERE table_schema = ? AND table_name = 'admin_audit_event' " +
                        "AND data_type IN ('char', 'varchar', 'text', 'binary', 'varbinary') ORDER BY ordinal_position",
                    AdminDbAccounts.ADMIN_DATABASE,
                )
                (columns.size >= 10) shouldBe true
                columns.forEach { column ->
                    canaries.forEach { canary ->
                        withClue("$column ~ $canary") {
                            c.column("SELECT COUNT(*) FROM admin_audit_event WHERE CAST(`$column` AS CHAR) LIKE ?", "%$canary%") shouldBe listOf("0")
                        }
                    }
                }
                canaries.forEach { canary ->
                    c.column("SELECT COUNT(*) FROM admin_audit_business_list_item WHERE business_id LIKE ?", "%$canary%") shouldBe listOf("0")
                }
            }
            val nameLen = canaryPrefix.codePointCount(0, canaryPrefix.length)
            rows(approver.account.id.value) shouldBe listOf(
                "OK|name=Y;nameLen=$nameLen;type=-;status=-;from=-;to=-;ufrom=-;uto=-;contract=-;sm=-;sort=CREATED_AT;dir=DESC;after=-;limit=3;count=3;more=N|-|${ids.joinToString(",")}",
                "UNAVAILABLE|name=Y;nameLen=$nameLen;type=-;status=-;from=-;to=-;ufrom=-;uto=-;contract=-;sm=-;sort=CREATED_AT;dir=DESC;after=-;limit=20;count=0;more=N|-|-",
            )
        }
    }

    Given("BIZ-GUIDE-ALIGN-001 T2-10 cursor canary (리뷰 MINOR-4 — HTTP·MySQL)") {
        Then("an after cursor whose base64url tail encodes a raw 상호 reaches MASTER as is, but neither the tail nor the 상호 appear in any admin_audit_event column or log line; detail after = the business key") {
            val operator = withRole(AdminRole.OPERATOR)
            val client = loggedIn(operator)
            val canaryName = "커서캔어리상호"
            val tail = java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(canaryName.toByteArray(Charsets.UTF_8))
            val id = key()
            val cursor = "$id.1.N.A.$tail"
            StubMasterOpsServer.reply(searches, StubMasterOpsServer.Reply(200, page(listOf(key()), null)))
            val root = LoggerFactory.getLogger(org.slf4j.Logger.ROOT_LOGGER_NAME) as Logger
            val appender = ListAppender<ILoggingEvent>().apply { start() }
            root.addAppender(appender)
            try {
                search(client, """{"sort":"DISPLAY_NAME","direction":"ASC","after":"$cursor"}""").status shouldBe 200
            } finally {
                root.detachAppender(appender)
            }
            json.readTree(StubMasterOpsServer.requestsForPath(searches).last().body).get("after").asString() shouldBe cursor
            val canaries = listOf(canaryName, tail)
            appender.list.map { it.formattedMessage + " " + (it.throwableProxy?.message ?: "") }.forEach { line -> canaries.forEach { c -> withClue(line) { line shouldNotContain c } } }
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
            rows(operator.account.id.value).single() shouldContain ";sort=DISPLAY_NAME;dir=ASC;after=$id;"
        }
    }

    Given("T3-08 audit write failure (명세 §3.4 표 — 같은 ADMIN 로컬 TX, fail-closed)") {
        Then("the audit row write fails → 503 AUDIT_UNAVAILABLE, no audit row and no key rows; the body carries no representative and the raw counter does not move") {
            val operator = withRole(AdminRole.OPERATOR)
            val client = loggedIn(operator)
            StubMasterOpsServer.reply(searches, StubMasterOpsServer.Reply(200, page(listOf(key(), key()), null)))
            auditStore.failOn { it.action == "BUSINESS_LIST_VIEWED" }
            val before = rawCounter()
            search(client, "{}").let {
                (it.status to it.contentAsString) shouldBe (503 to """{"error":"AUDIT_UNAVAILABLE"}""")
                it.contentAsString shouldNotContain canaryRepresentative
            }
            rows(operator.account.id.value).shouldBeEmpty()
            keyRows(operator.account.id.value) shouldBe 0L
            rawCounter() shouldBe before
        }
        Then("the key rows write fails on the real DB (INSERT on the key table revoked from the runtime role → 1142) → 503, the audit row of the same TX is rolled back too") {
            val operator = withRole(AdminRole.OPERATOR)
            val client = loggedIn(operator)
            StubMasterOpsServer.reply(searches, StubMasterOpsServer.Reply(200, page(listOf(key(), key()), null)))
            val table = "`${AdminDbAccounts.ADMIN_DATABASE}`.`admin_audit_business_list_item`"
            AdminDbAccounts.root(container).use { it.update("REVOKE INSERT ON $table FROM `${AdminDbAccounts.ADMIN_RUNTIME_ROLE}`") }
            try {
                search(client, "{}").let {
                    (it.status to it.contentAsString) shouldBe (503 to """{"error":"AUDIT_UNAVAILABLE"}""")
                    it.contentAsString shouldNotContain canaryRepresentative
                }
                // 대조: 키가 없는 쪽(0건)은 키 행 INSERT가 없어 같은 회수 상태에서도 감사 행이 남는다(실패 원인이 키 행 INSERT임을 보인다).
                StubMasterOpsServer.reply(searches, StubMasterOpsServer.Reply(200, """{"items":[],"next":null}"""))
                search(client, "{}").status shouldBe 200
            } finally {
                AdminDbAccounts.root(container).use { it.update("GRANT INSERT ON $table TO `${AdminDbAccounts.ADMIN_RUNTIME_ROLE}`") }
            }
            rows(operator.account.id.value) shouldBe listOf("OK|name=N;type=-;status=-;from=-;to=-;ufrom=-;uto=-;contract=-;sm=-;sort=CREATED_AT;dir=DESC;after=-;limit=20;count=0;more=N|-|-")
            keyRows(operator.account.id.value) shouldBe 0L
            // 권한 복구 뒤 같은 요청은 감사 행 + 키 행.
            StubMasterOpsServer.reply(searches, StubMasterOpsServer.Reply(200, page(listOf(key()), null)))
            search(client, "{}").status shouldBe 200
            keyRows(operator.account.id.value) shouldBe 1L
        }
        Then("a 51st key or a malformed key is refused by the audit module inside the TX — neither the audit row nor any key row is written") {
            val tx = TransactionTemplate(transactionManager)
            val actor = "adm_01JE" + System.nanoTime().toString().takeLast(22).padStart(22, '0')
            fun record(targets: List<String>) = AuditRecord(
                occurredAt = Instant.now().truncatedTo(ChronoUnit.MILLIS), actorKind = "ADMIN", actorId = actor, actorDisplayName = "T3-08", action = "BUSINESS_LIST_VIEWED",
                resultCode = "OK", correlationId = "t3-08-$actor", detail = "count=${targets.size}", businessListTargets = targets,
            )
            shouldThrow<IllegalArgumentException> { tx.executeWithoutResult { recorder.record(record((1..51).map { key() })) } }
            shouldThrow<IllegalArgumentException> { tx.executeWithoutResult { recorder.record(record(listOf(key(), "biz_bad"))) } }
            rows(actor).shouldBeEmpty()
            keyRows(actor) shouldBe 0L
            // 대조: 50개는 기록된다(감사 행 1 + 키 행 50, 같은 TX).
            tx.executeWithoutResult { recorder.record(record((1..50).map { key() })) }
            keyRows(actor) shouldBe 50L
            rows(actor).single() shouldContain "OK|count=50|-|"
        }
    }
})
