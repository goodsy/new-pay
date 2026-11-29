package com.paycore.master.merchant.adapter.web.admin

import com.paycore.master.MasterDbTest
import com.paycore.master.merchant.application.BusinessCriticalChangeCommandFixture
import com.paycore.master.merchant.application.OnboardingFixture
import com.paycore.master.merchant.application.provided.AdminCommandResult
import com.paycore.master.merchant.application.provided.BusinessCriticalChangeUseCase
import com.paycore.master.merchant.domain.BusinessFixtures
import com.paycore.master.merchant.domain.BusinessId
import com.paycore.master.merchant.domain.PhoneNumber
import com.paycore.master.merchant.domain.TestRegistrationNumbers
import com.paycore.master.scalar
import com.paycore.master.update
import io.kotest.assertions.withClue
import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldNotContain
import io.kotest.matchers.types.shouldBeInstanceOf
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
 * BIZ-GUIDE-ALIGN-001 S1-2 MASTER 통합(실제 보안 필터 체인 + MVC + MySQL 8.4 — §3.2 불변식 BR-BIZ-455, D-GOV-030 ⑩ P-3·P-4):
 * - T1-03: 생성 본문의 검증번호 불일치 → 400 `BUSINESS_VALIDATION_FAILED` `registrationNumber FORMAT`(값 없음), `admin_request` 0행. 하이픈 본문도 FORMAT(MASTER 계약 불변 — P-1).
 * - T1-04·T1-17: **이미 저장된 체크섬 불일치 번호 행**(의도된 Invalid Fixture — 공식 경로로 만든 뒤 SQL로 번호만 바꿔 체크섬 규칙 전 저장 행을 흉내 낸다)은 등록 완료·상세·목록·
 *   번호 조회·가맹점 번호 검색(찾기 경로 = 형식만 — D-GOV-031 ①, T1-08b)·가맹점 등록·중요정보 변경 제안/승인 실행이 모두 된다. 번호는 바뀌지 않는다.
 * 공유 DB라 시험마다 새 번호·키.
 */
@MasterDbTest
class StoredChecksumInvalidBusinessApiSpec(
    context: WebApplicationContext,
    private val container: MySQLContainer,
    private val changes: BusinessCriticalChangeUseCase,
) : BehaviorSpec({

    val mvc: MockMvc = MockMvcBuilders.webAppContextSetup(context).apply<DefaultMockMvcBuilder>(SecurityMockMvcConfigurers.springSecurity()).build()
    val json = JsonMapper.builder().build()

    fun post(path: String, body: String): MvcResult = mvc.perform(
        MockMvcRequestBuilders.post(path).contentType(MediaType.APPLICATION_JSON).content(body.toByteArray(Charsets.UTF_8))
            .header(AdminCallSignature.HEADER, MasterAdminChannelFixture.springHeader("POST", path, body.toByteArray(Charsets.UTF_8))),
    ).andReturn()
    fun get(path: String): MvcResult =
        mvc.perform(MockMvcRequestBuilders.get(path).header(AdminCallSignature.HEADER, MasterAdminChannelFixture.springHeader("GET", path))).andReturn()
    fun MvcResult.body(): String = response.getContentAsString(Charsets.UTF_8)
    fun MvcResult.tree(): JsonNode = json.readTree(body())
    fun count(sql: String, vararg args: Any?): Long = OnboardingFixture.runtime(container).use { it.scalar(sql, *args).toString().toLong() }
    fun text(sql: String, vararg args: Any?): String? = OnboardingFixture.runtime(container).use { it.scalar(sql, *args)?.toString() }

    fun created(status: String, content: Map<String, Any?>, name: String? = null): String {
        val body = BusinessBodies.createMap(status = status, number = TestRegistrationNumbers.random(), content = content)
            .let { if (name == null) it else BusinessBodies.with(it, "displayName", name) }
        val r = post(BusinessBodies.CREATE, BusinessBodies.json(body))
        withClue(r.body()) { r.tree().get("outcome").asString() shouldBe "SUCCEEDED" }
        return r.tree().get("reference").asString()
    }

    /** Invalid Fixture: 저장 행의 번호를 체크섬 불일치 값으로 바꾼다(체크섬 규칙 전 저장 행 — P-4). 번호는 생성 경로로 만들 수 없다(§3.2). */
    fun storedWithInvalidNumber(businessId: String): String = TestRegistrationNumbers.randomChecksumInvalid().also { invalid ->
        TestRegistrationNumbers.isChecksumValid(invalid) shouldBe false
        OnboardingFixture.runtime(container).use { it.update("UPDATE business SET registration_number = ? WHERE business_id = ?", invalid, businessId) }
    }

    Given("T1-03 a create body with a checksum-mismatching registration number") {
        Then("400 BUSINESS_VALIDATION_FAILED with exactly registrationNumber FORMAT (no value), and no admin_request row; a hyphenated number is FORMAT too") {
            listOf(TestRegistrationNumbers.randomChecksumInvalid() to "REGISTERED", TestRegistrationNumbers.randomChecksumInvalid() to "DRAFT", "123-45-67891" to "REGISTERED")
                .forEach { (number, status) ->
                    withClue("$status $number") {
                        val s = MerchantOperationsBodies.Submission()
                        val content = if (status == "DRAFT") BusinessBodies.draftMinimal() else BusinessBodies.individual()
                        val r = post(BusinessBodies.CREATE, BusinessBodies.create(s, status = status, number = number, content = content))
                        r.response.status shouldBe 400
                        r.body() shouldBe """{"error":"BUSINESS_VALIDATION_FAILED","fieldErrors":[{"path":"registrationNumber","code":"FORMAT"}]}"""
                        r.body() shouldNotContain number
                        count("SELECT COUNT(*) FROM admin_request WHERE idempotency_key = ?", s.idempotencyKey) shouldBe 0L
                        count("SELECT COUNT(*) FROM business WHERE registration_number = ?", number) shouldBe 0L
                    }
                }
        }
    }

    Given("T1-04 a stored DRAFT row whose number fails the checksum (P-4 — the stored number is accepted)") {
        Then("complete registration succeeds, history is written, and the number is unchanged") {
            val id = created("DRAFT", BusinessBodies.individual())
            val invalid = storedWithInvalidNumber(id)
            val historyBefore = count("SELECT COUNT(*) FROM master_change_history WHERE aggregate_id = ?", id)
            val r = post(BusinessBodies.COMPLETE, BusinessBodies.complete(businessId = id, version = 0))
            withClue(r.body()) { r.tree().get("outcome").asString() shouldBe "SUCCEEDED" }
            listOf(text("SELECT registration_status FROM business WHERE business_id = ?", id), text("SELECT registration_number FROM business WHERE business_id = ?", id)) shouldBe
                listOf("REGISTERED", invalid)
            // 등록 완료 이력 + (B4) 첫 영업 담당자 배정 이력 — 정상 등록 완료와 같은 2행.
            count("SELECT COUNT(*) FROM master_change_history WHERE aggregate_id = ?", id) shouldBe historyBefore + 2
        }
    }

    Given("T1-17 a stored REGISTERED row whose number fails the checksum") {
        val name = "체크섬기존 " + MasterSchemaRowsName.next()
        val id = created("REGISTERED", BusinessBodies.individual(), name)
        val invalid = storedWithInvalidNumber(id)

        Then("detail, the business list and the number lookup (find path = format only, D-GOV-031 ①) return the raw stored number") {
            get(BusinessBodies.detail(id)).tree().get("business").get("registrationNumber").asString() shouldBe invalid
            val list = post(BusinessBodies.SEARCHES, """{"displayNamePrefix":"$name"}""").tree().get("items")
            list.size() shouldBe 1
            list.get(0).get("registrationNumber").asString() shouldBe invalid
            val lookup = post(BusinessBodies.LOOKUPS, """{"registrationNumber":"$invalid"}""").tree().get("items")
            listOf(lookup.size(), lookup.get(0).get("businessId").asString()) shouldBe listOf(1, id)
        }

        Then("a merchant registers under it (eligible: REGISTERED + valid business contract), and the merchant list / number search show it") {
            OnboardingFixture.contracted(BusinessId(id))
            val ok = post(MerchantOperationsBodies.MERCHANTS, MerchantOperationsBodies.registerMerchant(id))
            withClue(ok.body()) { ok.tree().get("outcome").asString() shouldBe "SUCCEEDED" }
            val merchantId = ok.tree().get("reference").asString()
            val byBusiness = post("/internal/v1/admin/merchant-searches", """{"businessId":"$id"}""").tree().get("items")
            listOf(byBusiness.size(), byBusiness.get(0).get("merchantId").asString(), byBusiness.get(0).get("registrationNumber").asString()) shouldBe
                listOf(1, merchantId, invalid)
            val byNumber = post("/internal/v1/admin/merchant-searches", """{"registrationNumber":"$invalid"}""").tree().get("items")
            listOf(byNumber.size(), byNumber.get(0).get("merchantId").asString()) shouldBe listOf(1, merchantId)
        }

        Then("a critical change proposal on it is recorded and the approved change executes; the number stays the stored one") {
            val version = count("SELECT version FROM business WHERE business_id = ?", id)
            val profile = BusinessFixtures.individualProfile().let { p -> p.copy(registration = p.registration.copy(phoneNumber = PhoneNumber("0299990000"))) }
            val proposed = changes.propose(
                BusinessCriticalChangeCommandFixture.propose(id, version, "체크섬기존 새 상호", profile, type = com.paycore.master.merchant.domain.BusinessType.INDIVIDUAL),
            )
            val pid = proposed.shouldBeInstanceOf<AdminCommandResult.Succeeded>().reference
            val digest = text("SELECT content_digest FROM business_change_proposal WHERE proposal_id = ?", pid)!!
            changes.applyWithEvidence(BusinessCriticalChangeCommandFixture.apply(id, version, pid, digest)) shouldBe AdminCommandResult.Succeeded(id, replayed = false)
            listOf(text("SELECT display_name FROM business WHERE business_id = ?", id), text("SELECT registration_number FROM business WHERE business_id = ?", id)) shouldBe
                listOf("체크섬기존 새 상호", invalid)
        }
    }
})

/** 시험마다 다른 상호 접두(공유 DB — 목록 상호 검색이 이 시험의 행 하나만 찾게). */
private object MasterSchemaRowsName {
    fun next(): String = com.paycore.master.merchant.adapter.persistence.MasterSchemaRows.id("n").substring(2, 14)
}
