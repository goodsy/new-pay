package com.paycore.admin.merchantops

import com.paycore.admin.merchantops.adapter.integration.HttpMasterBusinessGateway
import com.paycore.admin.merchantops.adapter.integration.MasterCallSigner
import com.paycore.admin.merchantops.adapter.integration.MasterOpsSettings
import com.paycore.admin.merchantops.application.provided.BusinessListSalesManagerFilter
import com.paycore.admin.merchantops.application.provided.BusinessSearchCriteria
import com.paycore.admin.merchantops.application.required.MasterCallResult
import com.paycore.admin.support.StubMasterOpsServer
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.ints.shouldBeGreaterThan
import io.kotest.matchers.ints.shouldBeLessThan
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import org.springframework.transaction.support.TransactionSynchronizationManager
import tools.jackson.databind.JsonNode
import tools.jackson.databind.json.JsonMapper
import tools.jackson.databind.node.ObjectNode
import java.time.Duration
import java.time.Instant

/**
 * BIZ-GUIDE-ALIGN-001 T4-08 gateway 부분(실제 HTTP 대역 [StubMasterOpsServer], 서명은 대역이 독립 검증):
 * 본문 = 목록 조건 + `limit`(null 없음), 전용 read timeout, 응답 상한 1 MiB(최악 크기 통과·상한 + 1바이트 해석 불가), `items` > limit·`more`인데 항목 있음 → 해석 불가.
 */
class MasterBusinessExportGatewaySpec : BehaviorSpec({

    StubMasterOpsServer.start()
    val json = JsonMapper.builder().build()
    val golden: JsonNode = json.readTree(requireNotNull(javaClass.getResourceAsStream("/contracts/business-export-response-shape-v1.golden.json")).readAllBytes())
    val path = "/internal/v1/admin/businesses/exports"
    fun settings(read: Duration = Duration.ofMillis(500)) = MasterOpsSettings(
        "http://127.0.0.1:${StubMasterOpsServer.PORT}", StubMasterOpsServer.KEY_ID, StubMasterOpsServer.KEY_BASE64, Duration.ofSeconds(1), read, 2, 30, 10, 2, 20, 2,
        minOf(read, Duration.ofMillis(500)), 60,
    )
    fun gateway(exportRead: Duration = Duration.ofSeconds(3)) = settings().let { s ->
        HttpMasterBusinessGateway(s, MasterCallSigner(s.keyId, s.signingKey()), exportRead) { Instant.now() }
    }
    fun reply(body: String, delay: Long = 0) = StubMasterOpsServer.reply(path, StubMasterOpsServer.Reply(200, body, delay))
    fun exportDoc(): ObjectNode = golden.get("export").deepCopy() as ObjectNode

    Given("the export call") {
        Then("signed POST /exports with the list conditions in order + limit; absent fields omitted (no null); MINE never reaches MASTER") {
            reply(json.writeValueAsString(golden.get("export")))
            val before = StubMasterOpsServer.requestsForPath(path).size
            gateway().export(BusinessSearchCriteria(), 1000).shouldBeInstanceOf<MasterCallResult.Found>()
            gateway().export(
                BusinessSearchCriteria(
                    displayNamePrefix = "상", registrationStatus = "REGISTERED", sort = "UPDATED_AT", direction = "DESC", contractStatus = "CONTRACT_ACTIVE",
                    salesManager = BusinessListSalesManagerFilter.Account("adm_01JC00000000000000000000S1"),
                ),
                3,
            ).shouldBeInstanceOf<MasterCallResult.Found>()
            val sent = StubMasterOpsServer.requestsForPath(path).drop(before)
            sent.map { String(it.body, Charsets.UTF_8) } shouldBe listOf(
                """{"limit":1000}""",
                """{"displayNamePrefix":"상","registrationStatus":"REGISTERED","sort":"UPDATED_AT","direction":"DESC","contractStatus":"CONTRACT_ACTIVE",""" +
                    """"salesManager":"admin:adm_01JC00000000000000000000S1","limit":3}""",
            )
            sent.forEach { listOf(it.method, it.query, it.signatureValid) shouldBe listOf("POST", null, true) }
            runCatching { gateway().export(BusinessSearchCriteria(salesManager = BusinessListSalesManagerFilter.Mine), 10) }.isFailure shouldBe true
            runCatching { gateway().export(BusinessSearchCriteria(after = "x"), 10) }.isFailure shouldBe true
            runCatching { gateway().export(BusinessSearchCriteria(), 1001) }.isFailure shouldBe true
            StubMasterOpsServer.requestsForPath(path).size shouldBe before + 2
        }

        Then("more items than the limit, or more=true with items, is unreadable; the over-limit document is found") {
            reply(json.writeValueAsString(golden.get("export")))
            gateway().export(BusinessSearchCriteria(), 2) shouldBe MasterCallResult.Unavailable("RESPONSE_UNREADABLE")
            gateway().export(BusinessSearchCriteria(), 3).shouldBeInstanceOf<MasterCallResult.Found>()
            reply(json.writeValueAsString(exportDoc().put("more", true)))
            gateway().export(BusinessSearchCriteria(), 10) shouldBe MasterCallResult.Unavailable("RESPONSE_UNREADABLE")
            reply(json.writeValueAsString(golden.get("exportOverLimit")))
            (gateway().export(BusinessSearchCriteria(), 10) as MasterCallResult.Found).document["more"] shouldBe true
            reply(json.writeValueAsString(exportDoc().also { (it.get("items").get(0) as ObjectNode).put("businessId", "biz_01JC0000000000000000000001") }))
            gateway().export(BusinessSearchCriteria(), 10) shouldBe MasterCallResult.Unavailable("RESPONSE_UNREADABLE")
        }

        Then("MINOR-B3: the worst-case 1,000-row response passes; exactly 1 MiB passes; 1 MiB + 1 byte is unreadable") {
            val worst = exportDoc().also { doc ->
                val template = (doc.get("items").get(0) as ObjectNode).deepCopy().also {
                    it.put("businessName", "😀".repeat(100))
                    it.put("representativeNameMasked", "😀" + "*".repeat(49))
                    it.put("merchantCount", Long.MAX_VALUE)
                }
                val items = doc.putArray("items")
                repeat(1000) { items.add(template.deepCopy()) }
            }
            val worstText = json.writeValueAsString(worst)
            worstText.toByteArray(Charsets.UTF_8).size shouldBeLessThan HttpMasterBusinessGateway.EXPORT_RESPONSE_MAX_BYTES
            worstText.toByteArray(Charsets.UTF_8).size shouldBeGreaterThan 700_000
            reply(worstText)
            (gateway().export(BusinessSearchCriteria(), 1000) as MasterCallResult.Found).document["items"].let { (it as List<*>).size } shouldBe 1000
            fun padded(total: Int) = """{"items":[],"more":true,"evaluatedAt":"2026-11-17T02:00:00.123Z"}""".let { it + " ".repeat(total - it.length) }
            reply(padded(HttpMasterBusinessGateway.EXPORT_RESPONSE_MAX_BYTES))
            gateway().export(BusinessSearchCriteria(), 10).shouldBeInstanceOf<MasterCallResult.Found>()
            reply(padded(HttpMasterBusinessGateway.EXPORT_RESPONSE_MAX_BYTES + 1))
            gateway().export(BusinessSearchCriteria(), 10) shouldBe MasterCallResult.Unavailable("RESPONSE_UNREADABLE")
        }

        Then("the export read timeout is its own: a reply slower than the query timeout still arrives; a reply slower than the export timeout is TIMEOUT") {
            reply(json.writeValueAsString(golden.get("exportOverLimit")), delay = 900)
            gateway(exportRead = Duration.ofSeconds(3)).export(BusinessSearchCriteria(), 10).shouldBeInstanceOf<MasterCallResult.Found>()
            gateway(exportRead = Duration.ofMillis(300)).export(BusinessSearchCriteria(), 10) shouldBe MasterCallResult.Unavailable("TIMEOUT")
        }

        Then("never inside a DB transaction") {
            val before = StubMasterOpsServer.received.size
            TransactionSynchronizationManager.setActualTransactionActive(true)
            try {
                shouldThrow<IllegalStateException> { gateway().export(BusinessSearchCriteria(), 10) }
            } finally {
                TransactionSynchronizationManager.setActualTransactionActive(false)
            }
            StubMasterOpsServer.received.size shouldBe before
        }
    }
})
