package com.paycore.admin.merchantops

import com.paycore.admin.account.AdminAccountStorage
import com.paycore.admin.account.LoginReadyAccounts
import com.paycore.admin.account.domain.AdminRole
import com.paycore.admin.approval.ApprovalPath
import com.paycore.admin.support.AdminDbAccounts
import com.paycore.admin.support.AdminDbTest
import com.paycore.admin.support.AdminHttpClient
import com.paycore.admin.support.StubMasterOpsServer
import com.paycore.admin.support.column
import com.paycore.admin.support.update
import io.kotest.assertions.withClue
import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.string.shouldMatch
import io.kotest.matchers.string.shouldNotContain
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.context.annotation.Import
import org.springframework.http.MediaType
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.MockMvc
import org.testcontainers.mysql.MySQLContainer
import tools.jackson.databind.JsonNode
import tools.jackson.databind.json.JsonMapper
import tools.jackson.databind.node.ObjectNode

/**
 * ADMIN-BIZ-UI-FB-001 B4 영업 담당자 HTTP(명세 rev 0.3a §4.3·§4.5·§4.6·§4.7 — 실제 2단계 로그인 세션·실제 MySQL 감사 행·계정, MASTER는 실제 HTTP 대역 [StubMasterOpsServer]):
 * - T4-11: 후보 `GET /api/sales-managers` = 표시명·불투명 참조 `smg_…`만(계정 키 0건), APPROVER 403, 참조 풀기 실패(모르는 참조·옛 목록·계약 담당자 참조) → 400 `salesManager NOT_ALLOWED`
 *   (MASTER 미호출), **계약 담당자 후보를 다시 열어도 영업 참조는 유효**(다른 세션 속성).
 * - T4-12: 배정할 운영자가 정지되면 같은 참조로도 NOT_ALLOWED(명령 직전 재검사), 후보에서 빠진다.
 * - §4.6: REGISTERED 생성·등록 완료 본문의 `salesManagerRef` → MASTER 본문 `salesManager: admin:adm_…`(없으면 key 없음 — 지문 불변), DRAFT 생성의 참조 = 구조 위반 400,
 *   MASTER 저장 거절 `BUSINESS_SALES_MANAGER_REQUIRED`는 200 REJECTED로 그대로.
 * - T4-07: 상세 응답의 `registrant`·`salesManager`는 ADMIN 계정 표시명(실제 계정 행) — 계정 키 없음.
 */
@SpringBootTest
@AutoConfigureMockMvc
@AdminDbTest
@Import(AdminAccountStorage::class, LoginReadyAccounts::class, ApprovalPath::class)
class BusinessSalesManagerHttpSpec(
    private val mockMvc: MockMvc,
    private val ready: LoginReadyAccounts,
    private val path: ApprovalPath,
    private val container: MySQLContainer,
) : BehaviorSpec({

    StubMasterOpsServer.start()
    val json = JsonMapper.builder().build()
    // 기대값 변경(BIZ-KYC-CONTACT-001 S2 — D-GOV-040 ⑤⑥): MASTER 현재 응답 = 골든 v5(상세 업무 담당자 roles).
    val golden: JsonNode = json.readTree(requireNotNull(BusinessSalesManagerHttpSpec::class.java.getResourceAsStream("/contracts/business-profile-response-shapes-v5.golden.json")).readAllBytes())
    var subSeq = System.nanoTime() % 1_000_000L
    fun sub() = "%032x".format(++subSeq)
    var idSeq = System.nanoTime() % 1_000_000L
    fun businessId() = "biz_01JF" + (++idSeq).toString().padStart(22, '0')
    fun loggedIn(account: LoginReadyAccounts.LoginReady) = AdminHttpClient(mockMvc).also { it.login(account.loginName, account.password, account.secret).status shouldBe 200 }
    fun withRole(role: AdminRole) = ready.withoutRoles().also { path.grant(it.account.id, role) }
    fun send(client: AdminHttpClient, builder: MockHttpServletRequestBuilder, body: String? = null) =
        client.perform(if (body == null) builder else builder.contentType(MediaType.APPLICATION_JSON).content(body))
    val masterBase = "/internal/v1/admin/businesses"
    val assignPath = "$masterBase/commands/assign-sales-manager"
    fun replyMaster(p: String, status: Int, body: String) = StubMasterOpsServer.reply(p, StubMasterOpsServer.Reply(status, body))
    fun succeeded(id: String) = """{"outcome":"SUCCEEDED","reference":"$id","replayed":false}"""
    fun displayName(account: LoginReadyAccounts.LoginReady) = "Admin ${account.account.id.value.takeLast(4)}"
    fun refFrom(res: org.springframework.mock.web.MockHttpServletResponse, account: LoginReadyAccounts.LoginReady): String {
        res.status shouldBe 200
        val items = json.readTree(res.contentAsString).get("items")
        return (0 until items.size()).map { items.get(it) }.first { it.get("displayName").asString() == displayName(account) }.get("ref").asString()
    }
    fun salesRef(client: AdminHttpClient, account: LoginReadyAccounts.LoginReady, purpose: String = "ASSIGN") = refFrom(client.perform(get("/api/sales-managers?purpose=$purpose"), false), account)
    fun contractRef(client: AdminHttpClient, account: LoginReadyAccounts.LoginReady) = refFrom(client.perform(get("/api/contract-managers"), false), account)
    fun assignJson(s: String, ref: String?, expected: Int = 0, reason: String? = null) =
        """{"submissionId":"$s","managerRef":${ref?.let { "\"$it\"" } ?: "null"},"expectedCurrent":$expected,"reason":${reason?.let { "\"$it\"" } ?: "null"}}"""
    fun audits(actorId: String) = AdminDbAccounts.root(container).use {
        it.column(
            "SELECT CONCAT(action, '|', result_code, '|', COALESCE(detail, '-'), '|', COALESCE(target_ref, '-')) FROM admin_audit_event " +
                "WHERE actor_id = ? AND action = 'BUSINESS_SALES_MANAGER_ASSIGN' ORDER BY event_id",
            actorId,
        )
    }

    Given("T4-11 candidates and opaque references") {
        Then("an OPERATOR gets display names and smg_ references only (no account key); a new list invalidates the old sales refs; APPROVER → 403") {
            val operator = withRole(AdminRole.OPERATOR)
            val manager = withRole(AdminRole.OPERATOR)
            val client = loggedIn(operator)
            val res = client.perform(get("/api/sales-managers?purpose=ASSIGN"), false)
            res.status shouldBe 200
            res.getHeader("Cache-Control")!! shouldContain "no-store"
            res.contentAsString shouldNotContain "adm_"
            val items = json.readTree(res.contentAsString).get("items")
            (0 until items.size()).map { items.get(it) }.forEach { item ->
                item.propertyNames().toList() shouldBe listOf("ref", "displayName", "self")
                item.get("ref").asString() shouldMatch Regex("^smg_[A-Za-z0-9_-]{22}$")
            }
            val first = refFrom(res, manager)
            salesRef(client, manager) shouldNotBe first
            val id = businessId()
            val before = StubMasterOpsServer.requestsForPath(assignPath).size
            send(client, post("/api/businesses/$id/sales-manager"), assignJson(sub(), first)).let {
                it.status shouldBe 400
                it.contentAsString shouldBe """{"error":"INVALID_INPUT","fieldErrors":[{"path":"salesManager","code":"NOT_ALLOWED"}]}"""
            }
            StubMasterOpsServer.requestsForPath(assignPath).size shouldBe before
            val approver = loggedIn(withRole(AdminRole.APPROVER))
            approver.perform(get("/api/sales-managers?purpose=ASSIGN"), false).status shouldBe 403
            send(approver, post("/api/businesses/$id/sales-manager"), assignJson(sub(), null)).status shouldBe 403
        }
        Then("reopening the contract-manager list keeps the sales ref valid (separate session table); a contract-manager ref is not a sales ref") {
            val operator = withRole(AdminRole.OPERATOR)
            val manager = withRole(AdminRole.OPERATOR)
            val client = loggedIn(operator)
            val id = businessId()
            replyMaster(assignPath, 200, succeeded(id))
            val sales = salesRef(client, manager)
            val contract = contractRef(client, manager)
            contractRef(client, manager)
            val s = sub()
            send(client, post("/api/businesses/$id/sales-manager"), assignJson(s, sales, expected = 2, reason = "CANARY-SM-HTTP")).let {
                it.status shouldBe 200
                it.contentAsString shouldBe succeeded(id)
            }
            json.readTree(StubMasterOpsServer.requestsForPath(assignPath).last().body).let { b ->
                b.get("manager").asString() shouldBe "admin:${manager.account.id.value}"
                b.get("expectedCurrent").asInt() shouldBe 2
                b.get("idempotencyKey").asString() shouldBe "mo1.${operator.account.id.value.removePrefix("adm_")}.$s"
            }
            send(client, post("/api/businesses/$id/sales-manager"), assignJson(sub(), contract)).let {
                it.status shouldBe 400
                it.contentAsString shouldContain "NOT_ALLOWED"
            }
            // 해제(null)는 참조가 없다.
            send(client, post("/api/businesses/$id/sales-manager"), assignJson(sub(), null, expected = 3)).status shouldBe 200
            json.readTree(StubMasterOpsServer.requestsForPath(assignPath).last().body).get("manager").isNull shouldBe true
            audits(operator.account.id.value).map { it.split('|').take(2).joinToString("|") } shouldBe listOf(
                "BUSINESS_SALES_MANAGER_ASSIGN|REQUESTED", "BUSINESS_SALES_MANAGER_ASSIGN|OK", "BUSINESS_SALES_MANAGER_ASSIGN|REQUESTED", "BUSINESS_SALES_MANAGER_ASSIGN|OK",
            )
            AdminDbAccounts.root(container).use { c ->
                c.column(
                    "SELECT CONCAT_WS('|', action, result_code, COALESCE(detail, ''), COALESCE(reason, ''), COALESCE(target_ref, '')) FROM admin_audit_event WHERE actor_id = ?",
                    operator.account.id.value,
                ).forEach { row -> listOf("CANARY", manager.account.id.value, displayName(manager)).forEach { needle -> withClue(row) { row shouldNotContain needle } } }
            }
        }
        Then("strict body: unknown key, missing key, negative expectedCurrent, string expectedCurrent → 400 INVALID_INPUT (no MASTER call)") {
            val client = loggedIn(withRole(AdminRole.OPERATOR))
            val id = businessId()
            val before = StubMasterOpsServer.requestsForPath(assignPath).size
            listOf(
                """{"submissionId":"${sub()}","managerRef":null,"expectedCurrent":0,"reason":null,"x":1}""",
                """{"submissionId":"${sub()}","managerRef":null,"expectedCurrent":0}""",
                """{"submissionId":"${sub()}","managerRef":null,"expectedCurrent":-1,"reason":null}""",
                """{"submissionId":"${sub()}","managerRef":null,"expectedCurrent":"0","reason":null}""",
                """{"submissionId":"${sub()}","manager":"admin:adm_01JC00000000000000000000S1","expectedCurrent":0,"reason":null}""",
            ).forEach { body -> withClue(body) { send(client, post("/api/businesses/$id/sales-manager"), body).let { r -> listOf(r.status, r.contentAsString) shouldBe listOf(400, """{"error":"INVALID_INPUT"}""") } } }
            StubMasterOpsServer.requestsForPath(assignPath).size shouldBe before
        }
    }

    Given("T4-12 the chosen operator is suspended after the list was issued") {
        Then("the same reference is NOT_ALLOWED at command time (re-checked) and the operator leaves the candidate list") {
            val operator = withRole(AdminRole.OPERATOR)
            val manager = withRole(AdminRole.OPERATOR)
            val client = loggedIn(operator)
            val ref = salesRef(client, manager)
            AdminDbAccounts.root(container).use {
                it.update("UPDATE admin_account SET status = 'SUSPENDED', status_before_suspend = 'ACTIVE' WHERE actor_id = ?", manager.account.id.value) shouldBe 1
            }
            val before = StubMasterOpsServer.requestsForPath(assignPath).size
            send(client, post("/api/businesses/${businessId()}/sales-manager"), assignJson(sub(), ref)).let {
                it.status shouldBe 400
                it.contentAsString shouldContain "NOT_ALLOWED"
            }
            StubMasterOpsServer.requestsForPath(assignPath).size shouldBe before
            json.readTree(client.perform(get("/api/sales-managers?purpose=ASSIGN"), false).contentAsString).get("items").let { items ->
                (0 until items.size()).map { items.get(it).get("displayName").asString() }.contains(displayName(manager)) shouldBe false
            }
        }
    }

    Given("§4.6 REGISTERED creation and registration completion carry the sales manager") {
        Then("create REGISTERED with salesManagerRef → MASTER body salesManager admin:adm_…; without it the key is absent; DRAFT with a ref → 400; stored REQUIRED → 200 REJECTED") {
            val operator = withRole(AdminRole.OPERATOR)
            val manager = withRole(AdminRole.OPERATOR)
            val client = loggedIn(operator)
            val id = businessId()
            replyMaster("$masterBase/commands/create", 200, succeeded(id))
            val ref = salesRef(client, manager, "REGISTRATION")
            send(client, post("/api/businesses"), BusinessInputFixture.createJson(sub(), BusinessInputFixture.randomNumber(), extra = ""","salesManagerRef":"$ref"""")).status shouldBe 200
            json.readTree(StubMasterOpsServer.requestsForPath("$masterBase/commands/create").last().body).get("salesManager").asString() shouldBe "admin:${manager.account.id.value}"
            replyMaster("$masterBase/commands/create", 200, """{"outcome":"REJECTED","rejection":"BUSINESS_SALES_MANAGER_REQUIRED","replayed":false}""")
            send(client, post("/api/businesses"), BusinessInputFixture.createJson(sub(), BusinessInputFixture.randomNumber())).let {
                it.status shouldBe 200
                it.contentAsString shouldBe """{"outcome":"REJECTED","rejection":"BUSINESS_SALES_MANAGER_REQUIRED","replayed":false}"""
            }
            json.readTree(StubMasterOpsServer.requestsForPath("$masterBase/commands/create").last().body).has("salesManager") shouldBe false
            val before = StubMasterOpsServer.requestsForPath("$masterBase/commands/create").size
            send(
                client, post("/api/businesses"),
                BusinessInputFixture.createJson(sub(), BusinessInputFixture.randomNumber(), status = "DRAFT", content = BusinessInputFixture.draftMinimal(), extra = ""","salesManagerRef":"$ref""""),
            ).status shouldBe 400
            send(client, post("/api/businesses"), BusinessInputFixture.createJson(sub(), BusinessInputFixture.randomNumber(), extra = ""","salesManagerRef":"smg_AAAAAAAAAAAAAAAAAAAAAA"""")).let {
                it.status shouldBe 400
                it.contentAsString shouldBe """{"error":"INVALID_INPUT","fieldErrors":[{"path":"salesManager","code":"NOT_ALLOWED"}]}"""
            }
            StubMasterOpsServer.requestsForPath("$masterBase/commands/create").size shouldBe before
        }
        Then("registration completion with salesManagerRef → MASTER body salesManager; update with the key → 400 (structure); stored CHANGED → 200 REJECTED") {
            val operator = withRole(AdminRole.OPERATOR)
            val manager = withRole(AdminRole.OPERATOR)
            val client = loggedIn(operator)
            val id = businessId()
            replyMaster("$masterBase/commands/complete-registration", 200, succeeded(id))
            val ref = salesRef(client, manager, "REGISTRATION")
            send(client, post("/api/businesses/$id/registration"), BusinessInputFixture.changeJson(sub(), extra = ""","salesManagerRef":"$ref"""")).status shouldBe 200
            json.readTree(StubMasterOpsServer.requestsForPath("$masterBase/commands/complete-registration").last().body).get("salesManager").asString() shouldBe
                "admin:${manager.account.id.value}"
            replyMaster("$masterBase/commands/complete-registration", 200, """{"outcome":"REJECTED","rejection":"BUSINESS_SALES_MANAGER_CHANGED","replayed":false}""")
            send(client, post("/api/businesses/$id/registration"), BusinessInputFixture.changeJson(sub(), extra = ""","salesManagerRef":"$ref"""")).contentAsString shouldBe
                """{"outcome":"REJECTED","rejection":"BUSINESS_SALES_MANAGER_CHANGED","replayed":false}"""
            send(client, org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put("/api/businesses/$id"), BusinessInputFixture.changeJson(sub(), extra = ""","salesManagerRef":"$ref"""")).status shouldBe 400
        }
    }

    Given("B4 리뷰 MINOR-2 purpose-scoped tables (Coordinator 결정 — 등록용·배정용 대응표가 따로)") {
        Then("form list (REGISTRATION) → section list (ASSIGN) → the form submit and its same-key resend still resolve; refs never cross purposes; purpose is required") {
            val operator = withRole(AdminRole.OPERATOR)
            val manager = withRole(AdminRole.OPERATOR)
            val client = loggedIn(operator)
            val id = businessId()
            val completePath = "$masterBase/commands/complete-registration"
            val registrationRef = salesRef(client, manager, "REGISTRATION")
            val assignRef = salesRef(client, manager, "ASSIGN")
            val s = sub()
            val body = BusinessInputFixture.changeJson(s, extra = ""","salesManagerRef":"$registrationRef"""")
            // 첫 전송: 응답 유실(대역 503 OUTCOME_UNKNOWN) → 결과 불명. 그 사이 배정용 목록을 다시 받아도 등록용 참조는 그대로 풀린다.
            replyMaster(completePath, 503, """{"error":"OUTCOME_UNKNOWN"}""")
            send(client, post("/api/businesses/$id/registration"), body).status shouldBe 503
            salesRef(client, manager, "ASSIGN")
            replyMaster(completePath, 200, """{"outcome":"SUCCEEDED","reference":"$id","replayed":true}""")
            send(client, post("/api/businesses/$id/registration"), body).let {
                it.status shouldBe 200
                it.contentAsString shouldBe """{"outcome":"SUCCEEDED","reference":"$id","replayed":true}"""
            }
            val sent = StubMasterOpsServer.requestsForPath(completePath).takeLast(2).map { json.readTree(it.body) }
            sent.map { it.get("salesManager").asString() } shouldBe listOf("admin:${manager.account.id.value}", "admin:${manager.account.id.value}")
            sent.map { it.get("idempotencyKey").asString() }.distinct().size shouldBe 1
            // 쓰임새를 건너 풀리지 않는다: 등록용 참조로 배정, 배정용 참조로 등록 완료 → 400 NOT_ALLOWED(MASTER 미호출).
            val before = StubMasterOpsServer.received.size
            send(client, post("/api/businesses/$id/sales-manager"), assignJson(sub(), registrationRef)).contentAsString shouldContain "NOT_ALLOWED"
            send(client, post("/api/businesses/$id/registration"), BusinessInputFixture.changeJson(sub(), extra = ""","salesManagerRef":"$assignRef"""")).contentAsString shouldContain "NOT_ALLOWED"
            StubMasterOpsServer.received.size shouldBe before
            listOf("/api/sales-managers", "/api/sales-managers?purpose=OTHER").forEach { path ->
                client.perform(get(path), false).let { r -> listOf(r.status, r.contentAsString) shouldBe listOf(400, """{"error":"INVALID_INPUT"}""") }
            }
        }
    }

    Given("BIZ-GUIDE-ALIGN-001 S2-2 T2-09 list filter references over HTTP (리뷰 MINOR-4 — LIST_FILTER 대응표 배선)") {
        Then("a LIST_FILTER ref → 200 with MASTER body salesManager admin:adm_…; a REGISTRATION ref or another session's LIST_FILTER ref → 400, MASTER not called, no list audit row") {
            val operator = withRole(AdminRole.OPERATOR)
            val other = withRole(AdminRole.OPERATOR)
            val manager = withRole(AdminRole.OPERATOR)
            val client = loggedIn(operator)
            val otherClient = loggedIn(other)
            val searches = "$masterBase/searches"
            replyMaster(searches, 200, json.writeValueAsString(golden.get("list")))
            fun listAudits() = AdminDbAccounts.root(container).use {
                it.column("SELECT CONCAT(result_code, '|', COALESCE(detail, '-')) FROM admin_audit_event WHERE actor_id = ? AND action = 'BUSINESS_LIST_VIEWED' ORDER BY event_id", operator.account.id.value)
            }
            val listRef = salesRef(client, manager, "LIST_FILTER")
            val before = StubMasterOpsServer.requestsForPath(searches).size
            send(client, post("/api/businesses/searches"), """{"salesManager":"$listRef"}""").status shouldBe 200
            StubMasterOpsServer.requestsForPath(searches).drop(before).single().let { json.readTree(it.body).get("salesManager").asString() shouldBe "admin:${manager.account.id.value}" }
            listAudits().single() shouldContain "sm=${manager.account.id.value}"
            // 등록용(REGISTRATION) 참조·다른 세션의 목록 조건 참조는 이 세션 LIST_FILTER 대응표로 풀리지 않는다 → 400(형식 오류 — 감사·MASTER 없음). 앞의 LIST_FILTER 참조는 그대로 유효.
            val registrationRef = salesRef(client, manager, "REGISTRATION")
            val foreignRef = salesRef(otherClient, manager, "LIST_FILTER")
            listOf(registrationRef, foreignRef).forEach { ref ->
                withClue(ref.take(6)) {
                    send(client, post("/api/businesses/searches"), """{"salesManager":"$ref"}""").let { r -> listOf(r.status, r.contentAsString) shouldBe listOf(400, """{"error":"INVALID_INPUT"}""") }
                }
            }
            StubMasterOpsServer.requestsForPath(searches).size shouldBe before + 1
            listAudits().size shouldBe 1
            send(client, post("/api/businesses/searches"), """{"salesManager":"$listRef"}""").status shouldBe 200
            send(client, post("/api/businesses/searches"), """{"salesManager":"MINE"}""").status shouldBe 200
            json.readTree(StubMasterOpsServer.requestsForPath(searches).last().body).get("salesManager").asString() shouldBe "admin:${operator.account.id.value}"
        }
    }

    Given("BIZ-GUIDE-ALIGN-001 S3-3 APPROVER list filter by a specific sales manager (D-GOV-032 — 조회 범위 안 후보만, 등록·배정 권한 분리, 서버 검증)") {
        val searches = "$masterBase/searches"
        fun listAudits(actorId: String) = AdminDbAccounts.root(container).use {
            it.column("SELECT CONCAT(result_code, '|', COALESCE(detail, '-')) FROM admin_audit_event WHERE actor_id = ? AND action = 'BUSINESS_LIST_VIEWED' ORDER BY event_id", actorId)
        }
        Then("APPROVER: LIST_FILTER candidates 200 (display names + smg_ refs, no account key); REGISTRATION/ASSIGN 403; roles outside list VIEW get 403 for LIST_FILTER") {
            val approver = withRole(AdminRole.APPROVER)
            val manager = withRole(AdminRole.OPERATOR)
            val client = loggedIn(approver)
            val res = client.perform(get("/api/sales-managers?purpose=LIST_FILTER"), false)
            res.status shouldBe 200
            res.getHeader("Cache-Control")!! shouldContain "no-store"
            res.contentAsString shouldNotContain "adm_"
            res.contentAsString shouldNotContain "admin:"
            val items = json.readTree(res.contentAsString).get("items")
            (0 until items.size()).map { items.get(it) }.forEach { item ->
                item.propertyNames().toList() shouldBe listOf("ref", "displayName", "self")
                item.get("ref").asString() shouldMatch Regex("^smg_[A-Za-z0-9_-]{22}$")
            }
            // 후보 = 활성 OPERATOR(전체 목록 조회 범위) — APPROVER 자신은 배정 대상이 아니므로 후보에 없다.
            (0 until items.size()).map { items.get(it).get("displayName").asString() }.let { names ->
                names.contains(displayName(manager)) shouldBe true
                names.contains(displayName(approver)) shouldBe false
            }
            listOf("REGISTRATION", "ASSIGN").forEach { purpose ->
                withClue(purpose) { client.perform(get("/api/sales-managers?purpose=$purpose"), false).let { r -> listOf(r.status, r.contentAsString) shouldBe listOf(403, """{"error":"FORBIDDEN"}""") } }
            }
            listOf(AdminRole.VIEWER, AdminRole.SECURITY_ADMIN).forEach { role ->
                withClue(role) {
                    val other = loggedIn(withRole(role))
                    listOf("LIST_FILTER", "REGISTRATION", "ASSIGN").forEach { purpose -> other.perform(get("/api/sales-managers?purpose=$purpose"), false).status shouldBe 403 }
                }
            }
        }
        Then("APPROVER search with a LIST_FILTER ref → MASTER body admin:<id>, audit sm=<id>; a forged ref, another session's ref → 400 without MASTER call or audit; MINE stays the session account") {
            val approver = withRole(AdminRole.APPROVER)
            val manager = withRole(AdminRole.OPERATOR)
            val operator = withRole(AdminRole.OPERATOR)
            val client = loggedIn(approver)
            val operatorClient = loggedIn(operator)
            replyMaster(searches, 200, json.writeValueAsString(golden.get("list")))
            val listRef = salesRef(client, manager, "LIST_FILTER")
            val before = StubMasterOpsServer.requestsForPath(searches).size
            send(client, post("/api/businesses/searches"), """{"contractStatus":"CONTRACT_ACTIVE","salesManager":"$listRef"}""").status shouldBe 200
            StubMasterOpsServer.requestsForPath(searches).drop(before).single().let { r ->
                val body = json.readTree(r.body)
                body.get("salesManager").asString() shouldBe "admin:${manager.account.id.value}"
                body.get("contractStatus").asString() shouldBe "CONTRACT_ACTIVE"
            }
            listAudits(approver.account.id.value).single().let { row ->
                row shouldContain "OK|"
                row shouldContain "sm=${manager.account.id.value}"
            }
            // 화면이 만들 수 있는 다른 값: 위조 참조·다른 세션(OPERATOR)의 LIST_FILTER·REGISTRATION·ASSIGN 참조·계정 키·`admin:` 값 그대로 → 400(MASTER 미호출, 감사 없음).
            val forged = listOf(
                "smg_AAAAAAAAAAAAAAAAAAAAAA",
                salesRef(operatorClient, manager, "LIST_FILTER"),
                salesRef(operatorClient, manager, "REGISTRATION"),
                salesRef(operatorClient, manager, "ASSIGN"),
                manager.account.id.value,
                "admin:${manager.account.id.value}",
            )
            forged.forEach { value ->
                withClue(value.take(6)) {
                    send(client, post("/api/businesses/searches"), """{"salesManager":"$value"}""").let { r -> listOf(r.status, r.contentAsString) shouldBe listOf(400, """{"error":"INVALID_INPUT"}""") }
                }
            }
            StubMasterOpsServer.requestsForPath(searches).size shouldBe before + 1
            listAudits(approver.account.id.value).size shouldBe 1
            // 앞의 참조는 그대로 유효, '내 담당'은 세션 계정.
            send(client, post("/api/businesses/searches"), """{"salesManager":"$listRef"}""").status shouldBe 200
            send(client, post("/api/businesses/searches"), """{"salesManager":"MINE"}""").status shouldBe 200
            json.readTree(StubMasterOpsServer.requestsForPath(searches).last().body).get("salesManager").asString() shouldBe "admin:${approver.account.id.value}"
        }
        Then("list VIEW first: a VIEWER posting any salesManager value gets 403 + FORBIDDEN list audit, MASTER not called") {
            val viewer = withRole(AdminRole.VIEWER)
            val client = loggedIn(viewer)
            val before = StubMasterOpsServer.requestsForPath(searches).size
            send(client, post("/api/businesses/searches"), """{"salesManager":"smg_AAAAAAAAAAAAAAAAAAAAAA"}""").status shouldBe 403
            StubMasterOpsServer.requestsForPath(searches).size shouldBe before
            listAudits(viewer.account.id.value).single() shouldContain "FORBIDDEN|"
        }
    }

    Given("T4-07 detail projection with real ADMIN accounts") {
        Then("registrant and sales manager show the ADMIN display names (active, operator); the response carries no adm_ key; registeredBy is gone") {
            val viewer = withRole(AdminRole.OPERATOR)
            val registrant = withRole(AdminRole.OPERATOR)
            val manager = withRole(AdminRole.OPERATOR)
            val client = loggedIn(viewer)
            val id = businessId()
            val detail = (golden.get("detail").deepCopy() as ObjectNode).also { d ->
                (d.get("business") as ObjectNode).put("businessId", id).put("registeredBy", "admin:${registrant.account.id.value}")
                (d.get("salesManager") as ObjectNode).put("managerRef", "admin:${manager.account.id.value}")
            }
            replyMaster("$masterBase/$id", 200, json.writeValueAsString(detail))
            val res = send(client, get("/api/businesses/$id"))
            res.status shouldBe 200
            res.contentAsString shouldNotContain "adm_"
            res.contentAsString shouldNotContain "admin:"
            val body = json.readTree(res.contentAsString)
            body.get("registrant").toString() shouldBe """{"kind":"ADMIN","name":"${displayName(registrant)}","active":true,"operator":true}"""
            body.get("salesManager").toString() shouldBe """{"kind":"ADMIN","name":"${displayName(manager)}","active":true,"operator":true,"since":"2026-11-17T01:00:00.000Z"}"""
            body.get("business").has("registeredBy") shouldBe false
            listOf(body.get("latestAssignmentSeq").asInt(), body.get("salesManagerRequired").asBoolean()) shouldBe listOf(1, true)
        }
    }
})

