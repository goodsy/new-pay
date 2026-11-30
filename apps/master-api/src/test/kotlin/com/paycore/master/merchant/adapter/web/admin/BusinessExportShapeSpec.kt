package com.paycore.master.merchant.adapter.web.admin

import com.paycore.master.merchant.application.provided.BusinessContractSummary
import com.paycore.master.merchant.application.provided.BusinessExportItem
import com.paycore.master.merchant.application.provided.BusinessExportPage
import com.paycore.master.merchant.domain.BusinessContractStatus
import com.paycore.master.merchant.domain.BusinessPiiMask
import com.paycore.master.merchant.domain.BusinessRegistrationStatus
import com.paycore.master.merchant.domain.BusinessType
import com.paycore.master.merchant.domain.ContractIntakeStatus
import io.kotest.assertions.withClue
import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.ints.shouldBeLessThanOrEqual
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldNotContain
import tools.jackson.databind.JsonNode
import tools.jackson.databind.json.JsonMapper
import java.time.Instant

/**
 * BIZ-GUIDE-ALIGN-001 T4-07: 내보내기 응답을 골든 `business-export-response-shape-v1`로 고정한다(D-GOV-035 — 항목 9키 + `more`·`evaluatedAt`, 행별 키·digest 없음).
 * 고정 Demo 값을 [BusinessProfileJson.export]와 관리 채널 기본 `JsonMapper`로 직렬화한 문자열이 골든과 같아야 한다. ADMIN은 바이트 동일 사본을 읽는다.
 * 최악 직렬화 크기는 ADMIN 읽기 상한(1 MiB) 도출 규칙의 근거다. 목록 골든 v4는 건드리지 않는다. 값은 Demo 값이다(운영값 아님).
 */
class BusinessExportShapeSpec : BehaviorSpec({

    val mapper = JsonMapper.builder().build()
    val at = Instant.parse("2026-11-30T01:02:03.456Z")

    val golden: JsonNode = mapper.readTree(BusinessExportShapeSpec::class.java.getResource("/contracts/business-export-response-shape-v1.golden.json")!!.readText(Charsets.UTF_8))
    fun same(produced: Map<String, Any?>, key: String) = mapper.writeValueAsString(produced) shouldBe mapper.writeValueAsString(golden.get(key))
    fun t(text: String) = Instant.parse(text)

    Given("T4-07 the export response shape (golden v1 — D-GOV-035)") {
        Then("the golden holds exactly export and exportOverLimit, both produced by the MASTER generator") {
            golden.propertyNames().toList() shouldBe listOf("export", "exportOverLimit")
            same(
                BusinessProfileJson.export(
                    BusinessExportPage(
                        listOf(
                            BusinessExportItem(
                                "DEMO 사업자 (운영값 아님)", "000-00-*****", BusinessPiiMask.name("DEMO 대표"), "INDIVIDUAL", "REGISTERED",
                                BusinessContractSummary(BusinessContractSummary.Kind.CONTRACT, "ACTIVE"), 1, t("2026-11-17T00:30:00Z"), t("2026-11-17T01:00:00Z"),
                            ),
                            BusinessExportItem(
                                "DEMO 법인 (운영값 아님)", "000-00-*****", BusinessPiiMask.name("DEMO이사"), "CORPORATION", "REGISTERED",
                                BusinessContractSummary(BusinessContractSummary.Kind.INTAKE, "CONSULTING"), 0, t("2026-11-16T00:30:00Z"), t("2026-11-16T00:30:00Z"),
                            ),
                            BusinessExportItem(
                                "DEMO 옛 사업자", "999-99-*****", null, null, "DRAFT", BusinessContractSummary.NONE, 0, t("2026-10-09T02:00:00Z"), t("2026-10-09T02:00:00Z"),
                            ),
                        ),
                        false,
                        t("2026-11-17T02:00:00.123Z"),
                    ),
                ),
                "export",
            )
            same(BusinessProfileJson.export(BusinessExportPage(emptyList(), true, t("2026-11-17T02:00:00.123Z"))), "exportOverLimit")
        }
        Then("D-GOV-035: no business key, digest or raw value key anywhere in the golden") {
            val text = mapper.writeValueAsString(golden)
            listOf("businessId", "keysDigest", "\"registrationNumber\"", "\"representativeName\"", "verificationStatus", "representativeCount", "salesManager", "biz_").forEach {
                withClue(it) { text shouldNotContain it }
            }
        }
        Then("items carry exactly the 9 export keys in order, contractSummary {kind,status}, then more; no internal key or raw value key") {
            val item = BusinessExportItem("DEMO 상호", "123-45-*****", "홍**", "INDIVIDUAL", "REGISTERED", BusinessContractSummary.NONE, 1, at, at)
            val tree = mapper.readTree(mapper.writeValueAsString(BusinessProfileJson.export(BusinessExportPage(listOf(item), false, at))))
            tree.propertyNames().toList() shouldBe listOf("items", "more", "evaluatedAt")
            tree.get("evaluatedAt").asString() shouldBe "2026-11-30T01:02:03.456Z"
            tree.get("more").asBoolean() shouldBe false
            val keys = tree.get("items").get(0).propertyNames().toList()
            keys shouldBe listOf(
                "businessName", "registrationNumberMasked", "representativeNameMasked", "businessType", "registrationStatus", "contractSummary", "merchantCount",
                "createdAt", "updatedAt",
            )
            tree.get("items").get(0).get("contractSummary").propertyNames().toList() shouldBe listOf("kind", "status")
            listOf("businessId", "registrationNumber", "representativeName", "verificationStatus", "representativeCount", "salesManager").forEach { keys.contains(it) shouldBe false }
            tree.get("items").get(0).get("createdAt").asString() shouldBe "2026-11-30T01:02:03.456Z"
        }
        Then("over the limit → {\"items\":[],\"more\":true}") {
            mapper.writeValueAsString(BusinessProfileJson.export(BusinessExportPage(emptyList(), true, at))) shouldBe """{"items":[],"more":true,"evaluatedAt":"2026-11-30T01:02:03.456Z"}"""
        }
        Then("MINOR-B3 worst-case size: 1,000 rows × every field at its maximum (4-byte name 100 cp, longest representative mask, longest enums) fits the 1 MiB candidate rule") {
            val longestType = BusinessType.entries.maxBy { it.name.length }.name
            val longestRegistration = BusinessRegistrationStatus.entries.maxBy { it.name.length }.name
            val longestSummary = (
                BusinessContractStatus.entries.map { BusinessContractSummary(BusinessContractSummary.Kind.CONTRACT, it.name) } +
                    ContractIntakeStatus.entries.map { BusinessContractSummary(BusinessContractSummary.Kind.INTAKE, it.name) }
                ).maxBy { it.kind.name.length + it.status!!.length }
            val name = "😀".repeat(100) // 상호 최대 100 code point(DisplayName), 모두 4바이트
            val representative = BusinessPiiMask.name("😀".repeat(50)) // 대표자 최대 50 code point(PersonName) → 첫 4바이트 + '*' 49
            val item = BusinessExportItem(name, "999-99-*****", representative, longestType, longestRegistration, longestSummary, Long.MAX_VALUE, at, at)
            val bytes = mapper.writeValueAsBytes(BusinessProfileJson.export(BusinessExportPage(List(1_000) { item }, false, at))).size
            val chunk = 64 * 1024
            val derivedCap = ((bytes * 1.25 + chunk - 1) / chunk).toInt() * chunk // ⌈실측 × 1.25 / 64 KiB⌉ × 64 KiB
            println("T4-07 worst-case export response bytes=$bytes derivedAdminReadCap=$derivedCap candidate=${1024 * 1024}")
            // 1 MiB 후보는 실측이 후보 × 0.8 이하일 때만 유지된다(넘으면 규칙대로 올린다 — 이 단언이 RED로 알린다).
            bytes shouldBeLessThanOrEqual (1024 * 1024 * 0.8).toInt()
            derivedCap shouldBeLessThanOrEqual 1024 * 1024
        }
        Then("no raw number shape: a raw 10-digit number cannot be built into the item; an over-limit page cannot carry items") {
            runCatching { BusinessExportItem("상호", "1234567891", null, null, "DRAFT", BusinessContractSummary.NONE, 0, at, at) }.isFailure shouldBe true
            runCatching { BusinessExportPage(listOf(BusinessExportItem("상호", "123-45-*****", null, null, "DRAFT", BusinessContractSummary.NONE, 0, at, at)), true, at) }.isFailure shouldBe true
            mapper.writeValueAsString(
                BusinessProfileJson.export(BusinessExportPage(listOf(BusinessExportItem("상호", "123-45-*****", "홍**", null, "DRAFT", BusinessContractSummary.NONE, 0, at, at)), false, at)),
            ) shouldNotContain "1234567891"
        }
    }
})
