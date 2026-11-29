package com.paycore.master.merchant.adapter.web.admin

import com.paycore.master.merchant.application.provided.BusinessContractSummary
import com.paycore.master.merchant.application.provided.BusinessExportItem
import com.paycore.master.merchant.application.provided.BusinessExportPage
import com.paycore.master.merchant.domain.BusinessContractStatus
import com.paycore.master.merchant.domain.BusinessPiiMask
import com.paycore.master.merchant.domain.BusinessRegistrationStatus
import com.paycore.master.merchant.domain.BusinessType
import com.paycore.master.merchant.domain.ContractIntakeStatus
import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.ints.shouldBeLessThanOrEqual
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldNotContain
import tools.jackson.databind.json.JsonMapper
import java.time.Instant

/**
 * BIZ-GUIDE-ALIGN-001 S4-2 **T4-07 — Q-GUIDE-18 답 전 잠정 모양**(명세 rev 0.3b §6.2·§6.4 MINOR-R1): 골든 `business-export-response-shape-v1`은 **아직 고정하지 않는다**(답이 ⓑ·ⓒ면
 * `businessId` 또는 `keysDigest`가 더해진다). 이 시험은 지금의 9키·`more` 모양과 원문 0건, **최악 직렬화 크기**(MINOR-B3 — MASTER 실제 직렬화 경로: [BusinessProfileJson.export] +
 * 관리 채널과 같은 기본 `JsonMapper`)만 고정한다. 목록 골든 v4 파일은 건드리지 않는다(BusinessProfileShapeGoldenSpec가 그대로 본다). 값은 시험 값이다(운영값 아님).
 */
class BusinessExportShapeSpec : BehaviorSpec({

    val mapper = JsonMapper.builder().build()
    val at = Instant.parse("2026-11-30T01:02:03.456Z")

    Given("T4-07 (provisional — pending Q-GUIDE-18) the export response shape") {
        Then("items carry exactly the 9 export keys in order, contractSummary {kind,status}, then more; no internal key or raw value key") {
            val item = BusinessExportItem("DEMO 상호", "123-45-*****", "홍**", "INDIVIDUAL", "REGISTERED", BusinessContractSummary.NONE, 1, at, at)
            val tree = mapper.readTree(mapper.writeValueAsString(BusinessProfileJson.export(BusinessExportPage(listOf(item), false))))
            tree.propertyNames().toList() shouldBe listOf("items", "more")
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
            mapper.writeValueAsString(BusinessProfileJson.export(BusinessExportPage(emptyList(), true))) shouldBe """{"items":[],"more":true}"""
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
            val bytes = mapper.writeValueAsBytes(BusinessProfileJson.export(BusinessExportPage(List(1_000) { item }, false))).size
            val chunk = 64 * 1024
            val derivedCap = ((bytes * 1.25 + chunk - 1) / chunk).toInt() * chunk // ⌈실측 × 1.25 / 64 KiB⌉ × 64 KiB
            println("T4-07 worst-case export response bytes=$bytes derivedAdminReadCap=$derivedCap candidate=${1024 * 1024}")
            // 1 MiB 후보는 실측이 후보 × 0.8 이하일 때만 유지된다(넘으면 규칙대로 올린다 — 이 단언이 RED로 알린다).
            bytes shouldBeLessThanOrEqual (1024 * 1024 * 0.8).toInt()
            derivedCap shouldBeLessThanOrEqual 1024 * 1024
        }
        Then("no raw number shape: a raw 10-digit number cannot be built into the item; an over-limit page cannot carry items") {
            runCatching { BusinessExportItem("상호", "1234567891", null, null, "DRAFT", BusinessContractSummary.NONE, 0, at, at) }.isFailure shouldBe true
            runCatching { BusinessExportPage(listOf(BusinessExportItem("상호", "123-45-*****", null, null, "DRAFT", BusinessContractSummary.NONE, 0, at, at)), true) }.isFailure shouldBe true
            mapper.writeValueAsString(
                BusinessProfileJson.export(BusinessExportPage(listOf(BusinessExportItem("상호", "123-45-*****", "홍**", null, "DRAFT", BusinessContractSummary.NONE, 0, at, at)), false)),
            ) shouldNotContain "1234567891"
        }
    }
})
