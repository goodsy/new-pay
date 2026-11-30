package com.paycore.admin.merchantops

import com.paycore.admin.merchantops.adapter.integration.MasterResponseShape
import io.kotest.assertions.withClue
import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.shouldBe
import tools.jackson.databind.JsonNode
import tools.jackson.databind.json.JsonMapper
import tools.jackson.databind.node.ArrayNode
import tools.jackson.databind.node.ObjectNode
import java.io.File

/**
 * BIZ-GUIDE-ALIGN-001 T4-08: MASTER가 고정한 골든 `business-export-response-shape-v1`의 바이트 동일 사본을 `BUSINESS_EXPORT`로 읽는다(D-GOV-035 — 항목 정확히 9키, 최상위 `items`·`more`·`evaluatedAt`).
 * 내부 키·원문 키·모르는 키, 마스크 모양 위반, 항목 수 초과는 해석 불가(503)다. 골든 값은 Demo 값이다(운영값 아님).
 */
class BusinessExportShapeGoldenSpec : BehaviorSpec({

    val mapper = JsonMapper.builder().build()
    val resource = BusinessExportShapeGoldenSpec::class.java.getResource("/contracts/business-export-response-shape-v1.golden.json")!!
    val golden: JsonNode = mapper.readTree(resource.readText(Charsets.UTF_8))
    val shape = MasterResponseShape.BUSINESS_EXPORT
    fun copy(): ObjectNode = golden.get("export").deepCopy() as ObjectNode
    fun item(node: ObjectNode, i: Int = 0): ObjectNode = (node.get("items") as ArrayNode).get(i) as ObjectNode
    fun parses(node: JsonNode): Boolean = runCatching { shape.read(node) }.isSuccess

    Given("the export golden produced by MASTER") {
        Then("the ADMIN copy is byte-identical to the MASTER golden") {
            val master = File(System.getProperty("user.dir")).resolve("../master-api/src/test/resources/contracts/business-export-response-shape-v1.golden.json")
            master.isFile shouldBe true
            resource.readBytes().toList() shouldBe master.readBytes().toList()
        }

        Then("both documents parse and re-emit the same JSON (key set and order exact)") {
            listOf("export", "exportOverLimit").forEach { name ->
                withClue(name) { mapper.writeValueAsString(shape.read(golden.get(name))) shouldBe mapper.writeValueAsString(golden.get(name)) }
            }
            item(copy()).propertyNames().toList() shouldBe listOf(
                "businessName", "registrationNumberMasked", "representativeNameMasked", "businessType", "registrationStatus", "contractSummary", "merchantCount",
                "createdAt", "updatedAt",
            )
        }

        Then("an added internal, raw-value or unknown key fails, and so does a missing key or a missing more") {
            listOf("businessId", "registrationNumber", "representativeName", "salesManager", "salesManagerRef", "verificationStatus", "representativeCount", "keysDigest").forEach { key ->
                withClue(key) { parses(copy().also { item(it).put(key, "x") }) shouldBe false }
            }
            parses(copy().also { it.put("keysDigest", "0".repeat(64)) }) shouldBe false
            parses(copy().also { item(it).remove("merchantCount") }) shouldBe false
            parses(copy().also { it.remove("more") }) shouldBe false
            parses(copy().also { it.put("more", "false") }) shouldBe false
            // MINOR-1: 최상위 판정 시각 `evaluatedAt`은 필수이고 시각 모양이어야 한다(항목 안에는 없다).
            copy().propertyNames().toList() shouldBe listOf("items", "more", "evaluatedAt")
            parses(copy().also { it.remove("evaluatedAt") }) shouldBe false
            parses(copy().also { it.put("evaluatedAt", "2026-11-17T02:00:00Z") }) shouldBe false
            parses(copy().also { it.putNull("evaluatedAt") }) shouldBe false
            parses(copy().also { item(it).put("evaluatedAt", "2026-11-17T02:00:00.123Z") }) shouldBe false
        }

        Then("the number mask is 123-45-*****; a raw 10-digit number or another mask fails") {
            listOf("1234567891", "123*******", "123-45-6789*", "123-45-****", "１２３-45-*****").forEach { v ->
                withClue(v) { parses(copy().also { item(it).put("registrationNumberMasked", v) }) shouldBe false }
            }
            parses(copy().also { item(it).put("registrationNumberMasked", "123-45-*****") }) shouldBe true
        }

        Then("NIT-R2 representative mask boundaries: ** · ***** · 4-byte first + * pass; *, *김, 김*김, 홍길동 and 51 code points fail; null passes") {
            listOf("**", "*****", "😀*", "홍**", "D" + "*".repeat(49)).forEach { v ->
                withClue(v) { parses(copy().also { item(it).put("representativeNameMasked", v) }) shouldBe true }
            }
            listOf("*", "*김", "김*김", "홍길동", "D" + "*".repeat(50), "\u0000*", "\uD83D*").forEach { v ->
                withClue(v) { parses(copy().also { item(it).put("representativeNameMasked", v) }) shouldBe false }
            }
            parses(copy().also { item(it).putNull("representativeNameMasked") }) shouldBe true
        }

        Then("items are at most 1,000; the worst-case 1,000-row document passes") {
            fun withItems(n: Int, worst: Boolean) = copy().also { doc ->
                val template = item(doc).deepCopy().also {
                    if (worst) {
                        it.put("businessName", "😀".repeat(100))
                        it.put("representativeNameMasked", "😀" + "*".repeat(49))
                        it.put("merchantCount", Long.MAX_VALUE)
                    }
                }
                val items = doc.putArray("items")
                repeat(n) { items.add(template.deepCopy()) }
            }
            parses(withItems(MasterResponseShape.EXPORT_MAX_ITEMS, worst = true)) shouldBe true
            parses(withItems(MasterResponseShape.EXPORT_MAX_ITEMS + 1, worst = false)) shouldBe false
            parses(copy().also { item(it).put("businessName", "😀".repeat(101)) }) shouldBe false
        }
    }
})
