package com.paycore.master.merchant.adapter.web.admin

import com.paycore.master.MasterDbTest
import com.paycore.master.merchant.adapter.web.admin.MerchantOperationsBodies.Submission
import com.paycore.master.merchant.application.OnboardingFixture
import com.paycore.master.merchant.domain.BusinessFixtures
import com.paycore.master.merchant.domain.BusinessSalesManagerFixtures.OTHER_OPERATOR_REF
import com.paycore.master.scalar
import io.kotest.assertions.withClue
import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.shouldBe
import org.springframework.http.MediaType
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.MvcResult
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders
import org.springframework.test.web.servlet.setup.DefaultMockMvcBuilder
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import org.springframework.web.context.WebApplicationContext
import org.testcontainers.mysql.MySQLContainer
import tools.jackson.databind.JsonNode
import tools.jackson.databind.json.JsonMapper

/**
 * ADMIN-BIZ-UI-FB-001 B4 관리 채널 HTTP 시험(명세 rev 0.3a §4.5·§4.6·§4.11 — 서명 v1 채널, 실제 MySQL):
 * - `POST …/commands/assign-sales-manager`: 200 SUCCEEDED·재생·REJECTED(코드만 — reference 없음), 400 fieldErrors(`system:demo-seed` FORMAT — T4-20, 저장 없음)·REQUEST_MALFORMED, 409 키 재사용.
 * - REGISTERED 생성·등록 완료: `salesManager` 없음 → 200 REJECTED `BUSINESS_SALES_MANAGER_REQUIRED`(T4-17), `system:demo-seed` → 400 FORMAT(T4-20), 있으면 상세에 담당자.
 */
@MasterDbTest
class BusinessSalesManagerApiSpec(context: WebApplicationContext, private val container: MySQLContainer) : BehaviorSpec({

    val mvc: MockMvc = MockMvcBuilders.webAppContextSetup(context).apply<DefaultMockMvcBuilder>(SecurityMockMvcConfigurers.springSecurity()).build()
    val json = JsonMapper.builder().build()
    fun post(path: String, body: String): MvcResult = mvc.perform(
        MockMvcRequestBuilders.post(path).contentType(MediaType.APPLICATION_JSON).content(body.toByteArray(Charsets.UTF_8))
            .header(AdminCallSignature.HEADER, MasterAdminChannelFixture.springHeader("POST", path, body.toByteArray(Charsets.UTF_8))),
    ).andReturn()
    fun get(path: String): MvcResult = mvc.perform(
        MockMvcRequestBuilders.get(path).header(AdminCallSignature.HEADER, MasterAdminChannelFixture.springHeader("GET", path)),
    ).andReturn()
    fun MvcResult.body(): String = response.getContentAsString(Charsets.UTF_8)
    fun MvcResult.tree(): JsonNode = json.readTree(body())
    fun count(sql: String, vararg args: Any?): Long = OnboardingFixture.runtime(container).use { it.scalar(sql, *args).toString().toLong() }

    fun created(salesManager: String? = BusinessBodies.DEMO_SALES_MANAGER): MvcResult =
        post(BusinessBodies.CREATE, BusinessBodies.create(number = BusinessFixtures.registrationNumber().value, salesManager = salesManager))
    fun assignBody(s: Submission, id: String, manager: String?, expected: Any?, reason: String? = null) = BusinessBodies.json(
        linkedMapOf(
            "idempotencyKey" to s.idempotencyKey, "actor" to s.actor, "correlationId" to s.correlationId, "businessId" to id, "manager" to manager,
            "expectedCurrent" to expected, "reason" to reason,
        ),
    )

    Given("REGISTERED creation and completion over the channel (T4-17·T4-20)") {
        Then("no salesManager → 200 REJECTED BUSINESS_SALES_MANAGER_REQUIRED; system:demo-seed → 400 FORMAT without an admin_request row; an ADMIN reference → detail shows it") {
            created(salesManager = null).body() shouldBe """{"outcome":"REJECTED","rejection":"BUSINESS_SALES_MANAGER_REQUIRED","replayed":false}"""
            val s = Submission()
            val seed = post(BusinessBodies.CREATE, BusinessBodies.create(s, number = BusinessFixtures.registrationNumber().value, salesManager = "system:demo-seed"))
            seed.response.status shouldBe 400
            seed.body() shouldBe """{"error":"BUSINESS_VALIDATION_FAILED","fieldErrors":[{"path":"salesManager","code":"FORMAT"}]}"""
            count("SELECT COUNT(*) FROM admin_request WHERE idempotency_key = ?", s.idempotencyKey) shouldBe 0L
            val id = created().tree().get("reference").asString()
            get(BusinessBodies.detail(id)).tree().get("salesManager").get("managerRef").asString() shouldBe BusinessBodies.DEMO_SALES_MANAGER
        }
        Then("DRAFT completion: without salesManager → REJECTED REQUIRED; with one → SUCCEEDED and required = true") {
            // 같은 내용의 DRAFT(등록 완료가 내용 변경 없이 상태만 바꾼다 — 사유 칸 판정과 무관하게 담당자 규칙만 본다).
            val id = post(BusinessBodies.CREATE, BusinessBodies.create(status = "DRAFT", number = BusinessFixtures.registrationNumber().value, content = BusinessBodies.individual()))
                .tree().get("reference").asString()
            post(BusinessBodies.COMPLETE, BusinessBodies.complete(businessId = id, version = 0, salesManager = null)).tree().get("rejection").asString() shouldBe
                "BUSINESS_SALES_MANAGER_REQUIRED"
            post(BusinessBodies.COMPLETE, BusinessBodies.complete(businessId = id, version = 0)).tree().get("outcome").asString() shouldBe "SUCCEEDED"
            get(BusinessBodies.detail(id)).tree().get("salesManagerRequired").asBoolean() shouldBe true
        }
    }

    Given("POST /internal/v1/admin/businesses/commands/assign-sales-manager (§4.5)") {
        Then("change → 200 SUCCEEDED, the same body replays, another body with the same key → 409, release of a required business → REJECTED REQUIRED (code only)") {
            val id = created().tree().get("reference").asString()
            val s = Submission()
            val body = assignBody(s, id, OTHER_OPERATOR_REF.value, 1, "담당 교체")
            post(BusinessBodies.ASSIGN_SALES_MANAGER, body).body() shouldBe """{"outcome":"SUCCEEDED","reference":"$id","replayed":false}"""
            post(BusinessBodies.ASSIGN_SALES_MANAGER, body).body() shouldBe """{"outcome":"SUCCEEDED","reference":"$id","replayed":true}"""
            post(BusinessBodies.ASSIGN_SALES_MANAGER, assignBody(s, id, OTHER_OPERATOR_REF.value, 1, "다른 사유")).let {
                it.response.status shouldBe 409
                it.body() shouldBe """{"error":"IDEMPOTENCY_KEY_REUSED"}"""
            }
            get(BusinessBodies.detail(id)).tree().let { d ->
                listOf(d.get("salesManager").get("managerRef").asString(), d.get("latestAssignmentSeq").asInt(), d.get("business").get("version").asLong()) shouldBe
                    listOf(OTHER_OPERATOR_REF.value, 2, 0L)
            }
            post(BusinessBodies.ASSIGN_SALES_MANAGER, assignBody(Submission(), id, null, 2)).body() shouldBe
                """{"outcome":"REJECTED","rejection":"BUSINESS_SALES_MANAGER_REQUIRED","replayed":false}"""
            val h = get(BusinessBodies.history(id)).tree().get("items")
            val last = h.get(h.size() - 1)
            listOf(last.get("changeType").asString(), last.get("reason").asString(), last.get("changes").toString()) shouldBe listOf(
                "BusinessSalesManagerAssigned", "담당 교체",
                """[{"field":"salesManager","before":"${BusinessBodies.DEMO_SALES_MANAGER}","after":"${OTHER_OPERATOR_REF.value}"}]""",
            )
        }
        Then("T4-20 system:demo-seed → 400 fieldErrors manager FORMAT (no admin_request); structure violations → 400 REQUEST_MALFORMED") {
            val id = created().tree().get("reference").asString()
            val s = Submission()
            post(BusinessBodies.ASSIGN_SALES_MANAGER, assignBody(s, id, "system:demo-seed", 1)).let {
                it.response.status shouldBe 400
                it.body() shouldBe """{"error":"BUSINESS_VALIDATION_FAILED","fieldErrors":[{"path":"manager","code":"FORMAT"}]}"""
            }
            count("SELECT COUNT(*) FROM admin_request WHERE idempotency_key = ?", s.idempotencyKey) shouldBe 0L
            listOf(assignBody(Submission(), id, OTHER_OPERATOR_REF.value, -1), assignBody(Submission(), id, OTHER_OPERATOR_REF.value, "1"), """{"businessId":"$id"}""").forEach { b ->
                withClue(b) {
                    post(BusinessBodies.ASSIGN_SALES_MANAGER, b).let { r -> listOf(r.response.status, r.body()) shouldBe listOf(400, """{"error":"REQUEST_MALFORMED"}""") }
                }
            }
        }
    }
})
