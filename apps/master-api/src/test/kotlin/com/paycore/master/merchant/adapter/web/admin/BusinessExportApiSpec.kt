package com.paycore.master.merchant.adapter.web.admin

import com.paycore.master.MasterDbTest
import com.paycore.master.merchant.application.BusinessCommandFixture
import com.paycore.master.merchant.application.JooqStatementRecorder
import com.paycore.master.merchant.application.provided.BusinessProfileCommandUseCase
import com.paycore.master.merchant.domain.BusinessFixtures
import io.kotest.assertions.withClue
import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.collections.shouldNotBeEmpty
import io.kotest.matchers.ints.shouldBeInRange
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldNotContain
import org.springframework.http.MediaType
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.MvcResult
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders
import org.springframework.test.web.servlet.setup.DefaultMockMvcBuilder
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import org.springframework.web.context.WebApplicationContext
import tools.jackson.databind.json.JsonMapper
import java.sql.Connection
import java.util.UUID

/**
 * BIZ-GUIDE-ALIGN-001 S4-2 **T4-06 채널 보호(NIT-B10)·T4-07 원문 0건**(명세 rev 0.3b §6.2 — 실제 보안 필터 체인 + MVC + MySQL 8.4):
 * `POST /internal/v1/admin/businesses/exports`는 기존 관리 채널 아래다 — 서명 없음·위조 서명(다른 키)·만료 서명 401(Reader 문장 0개), 16 KiB 초과 413, 본문 위반 400 `REQUEST_MALFORMED`.
 * 정상 호출은 한 읽기 전용 REPEATABLE READ TX에서 읽고, 응답에는 MASTER 마스크만(원문 번호·대표자 원문·내부 키 0건). 모양 고정은 골든 v1(`BusinessExportShapeSpec` — D-GOV-035).
 */
@MasterDbTest
class BusinessExportApiSpec(
    context: WebApplicationContext,
    private val businesses: BusinessProfileCommandUseCase,
    private val recorder: JooqStatementRecorder,
) : BehaviorSpec({

    afterAny { recorder.recording = false }

    val mvc: MockMvc = MockMvcBuilders.webAppContextSetup(context).apply<DefaultMockMvcBuilder>(SecurityMockMvcConfigurers.springSecurity()).build()
    val json = JsonMapper.builder().build()
    val path = BusinessBodies.EXPORTS

    fun post(body: String, header: String? = MasterAdminChannelFixture.springHeader("POST", path, body.toByteArray(Charsets.UTF_8))): MvcResult {
        val b = MockMvcRequestBuilders.post(path).contentType(MediaType.APPLICATION_JSON).content(body.toByteArray(Charsets.UTF_8))
        return mvc.perform(if (header == null) b else b.header(AdminCallSignature.HEADER, header)).andReturn()
    }
    fun MvcResult.body(): String = response.getContentAsString(Charsets.UTF_8)
    var recordedTimeouts: List<Int> = emptyList()
    fun recorded(block: () -> MvcResult): Pair<MvcResult, List<JooqStatementRecorder.Observation>> {
        recorder.statements.clear()
        recorder.observations.clear()
        recorder.queryTimeouts.clear()
        recorder.recording = true
        val r = block()
        recorder.recording = false
        recordedTimeouts = recorder.queryTimeouts.toList()
        return r to recorder.observations.toList()
    }

    Given("T4-06 the export endpoint behind the signed admin channel (NIT-B10)") {
        val body = """{"limit":10}"""
        Then("unsigned, foreign-key and stale signatures are 401 UNAUTHENTICATED and the reader runs no statement") {
            listOf(
                null,
                MasterAdminChannelFixture.header("POST", path, body.toByteArray(Charsets.UTF_8)), // 위조(설정에 없는 키)
                MasterAdminChannelFixture.springHeader("POST", path, body.toByteArray(Charsets.UTF_8), t = java.time.Instant.now().epochSecond - 400),
                MasterAdminChannelFixture.springHeader("POST", path, """{"limit":11}""".toByteArray(Charsets.UTF_8)), // 다른 본문의 서명
            ).forEachIndexed { i, header ->
                withClue(i) {
                    val (r, observed) = recorded { post(body, header) }
                    r.response.status shouldBe 401
                    r.body() shouldBe """{"error":"UNAUTHENTICATED"}"""
                    observed shouldBe emptyList()
                }
            }
        }
        Then("a body over 16 KiB is 413 REQUEST_TOO_LARGE; malformed bodies are 400 REQUEST_MALFORMED without echoing values") {
            val big = """{"limit":10,"displayNamePrefix":"""" + "a".repeat(16 * 1024) + "\"}"
            post(big).let {
                it.response.status shouldBe 413
                it.body() shouldBe """{"error":"REQUEST_TOO_LARGE"}"""
            }
            listOf("{}", """{"limit":1001}""", """{"limit":10,"after":"x"}""", """{"limit":10,"registrationNumber":"1234567891"}""", "[]").forEach { b ->
                withClue(b) {
                    val r = post(b)
                    r.response.status shouldBe 400
                    r.body() shouldBe """{"error":"REQUEST_MALFORMED"}"""
                }
            }
        }
    }

    Given("T4-07 a signed export call") {
        Then("200 with the export shape, read in one read-only REPEATABLE READ transaction; masks only — no raw number, raw representative or internal key") {
            val p = "E" + UUID.randomUUID().toString().take(8) + "-"
            val created = BusinessCommandFixture.withoutMerchants(businesses, name = "${p}상호") // REGISTERED + 대표자(개인 profile)
            val (r, observed) = recorded { post("""{"limit":1000,"displayNamePrefix":"$p"}""") }
            withClue(r.body()) { r.response.status shouldBe 200 }
            val tree = json.readTree(r.body())
            tree.get("more").asBoolean() shouldBe false
            tree.get("evaluatedAt").asString().matches(Regex("^[0-9]{4}-[0-9]{2}-[0-9]{2}T[0-9]{2}:[0-9]{2}:[0-9]{2}\\.[0-9]{3}Z$")) shouldBe true
            val item = tree.get("items").single()
            item.get("businessName").asString() shouldBe "${p}상호"
            item.get("registrationNumberMasked").asString() shouldBe created.number.exportMasked()
            val representative = BusinessFixtures.individualProfile().representatives.first().name.value
            item.get("representativeNameMasked").asString() shouldBe com.paycore.master.merchant.domain.BusinessPiiMask.name(representative)
            r.body() shouldNotContain created.number.value
            r.body() shouldNotContain created.number.value.take(6)
            r.body() shouldNotContain representative
            r.body() shouldNotContain created.businessId.value
            observed.shouldNotBeEmpty()
            // 리뷰 MINOR-2: 내보내기 문장마다 남은 예산의 queryTimeout(1..12초 — READ_BUDGET_MILLIS)이 걸린다.
            recordedTimeouts.size shouldBe observed.size
            recordedTimeouts.forEach { it shouldBeInRange 1..12 }
            observed.forEach {
                it.inTransaction shouldBe true
                it.readOnly shouldBe true
                it.isolation shouldBe Connection.TRANSACTION_REPEATABLE_READ
            }
            // 목록 경로는 그대로 상한 없음(queryTimeout 0).
            val search = """{"displayNamePrefix":"$p"}"""
            recorded {
                val b = MockMvcRequestBuilders.post(BusinessBodies.SEARCHES).contentType(MediaType.APPLICATION_JSON).content(search.toByteArray(Charsets.UTF_8))
                    .header(AdminCallSignature.HEADER, MasterAdminChannelFixture.springHeader("POST", BusinessBodies.SEARCHES, search.toByteArray(Charsets.UTF_8)))
                mvc.perform(b).andReturn().also { it.response.status shouldBe 200 }
            }
            recordedTimeouts.shouldNotBeEmpty()
            recordedTimeouts.forEach { it shouldBe 0 }
            BusinessCommandFixture.withoutMerchants(businesses, name = "${p}둘째")
            post("""{"limit":1,"displayNamePrefix":"$p"}""").let {
                it.response.status shouldBe 200
                val over = json.readTree(it.body())
                over.propertyNames().toList() shouldBe listOf("items", "more", "evaluatedAt")
                json.writeValueAsString(over.get("items")) shouldBe "[]"
                over.get("more").asBoolean() shouldBe true
                java.time.Instant.parse(over.get("evaluatedAt").asString()) // ISO-8601 UTC
            }
        }
    }
})
