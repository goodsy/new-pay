package com.paycore.admin.merchantops

import ch.qos.logback.classic.Logger
import ch.qos.logback.classic.spi.ILoggingEvent
import ch.qos.logback.core.read.ListAppender
import com.paycore.admin.merchantops.adapter.integration.HttpMasterBusinessGateway
import com.paycore.admin.merchantops.adapter.integration.MasterCallSigner
import com.paycore.admin.merchantops.adapter.integration.MasterOpsSettings
import com.paycore.admin.merchantops.application.provided.BusinessFieldError
import com.paycore.admin.merchantops.application.required.MasterBusinessCommandResult
import com.paycore.admin.merchantops.application.required.MasterSalesManagerCommand
import com.paycore.admin.support.StubMasterOpsServer
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.assertions.withClue
import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldNotContain
import org.slf4j.LoggerFactory
import org.springframework.transaction.support.TransactionSynchronizationManager
import tools.jackson.databind.json.JsonMapper
import java.time.Duration
import java.time.Instant

/**
 * ADMIN-BIZ-UI-FB-001 B4 ADMIN → MASTER 영업 담당자 배정 호출(명세 rev 0.3a §4.5 — 실제 HTTP 대역 [StubMasterOpsServer], 서명은 대역이 독립 검증):
 * 경로·메서드·서명·본문 key 순서(MASTER parser 7키, 선택 값 JSON null), 200 성공(`biz_`)·배정 거절 code 집합만(그 밖 code·reference 붙은 거절 = 해석 불가 Unknown),
 * 400 path `manager`→`salesManager`·`reason`만 Invalid, 409·503 매핑, **T4-15 응답 유실(read timeout) → Unknown(TIMEOUT) — 같은 키 재전송은 같은 본문으로 가고 재생 응답(replayed=true)을 읽는다**,
 * DB TX 안 호출 거부, 로그에 담당자 참조·사유 원문 없음.
 */
class MasterSalesManagerGatewaySpec : BehaviorSpec({

    StubMasterOpsServer.start()
    val json = JsonMapper.builder().build()
    fun settings(read: Duration = Duration.ofSeconds(2)) = MasterOpsSettings(
        "http://127.0.0.1:${StubMasterOpsServer.PORT}", StubMasterOpsServer.KEY_ID, StubMasterOpsServer.KEY_BASE64, Duration.ofSeconds(1), read, 2, 30, 10, 2, 20, 2,
        minOf(read, Duration.ofMillis(500)), 60,
    )
    fun gateway(s: MasterOpsSettings = settings()) = HttpMasterBusinessGateway(s, MasterCallSigner(s.keyId, s.signingKey())) { Instant.now() }
    val path = "/internal/v1/admin/businesses/commands/assign-sales-manager"
    val biz = "biz_01JC0000000000000000000001"
    var seq = System.nanoTime() % 1_000_000L
    fun command(manager: String? = "admin:adm_01JC00000000000000000000S1", reason: String? = null, key: String = "mo1.01JC00000000000000000000V1." + "%032x".format(++seq)) =
        MasterSalesManagerCommand(key, "admin:adm_01JC00000000000000000000V1", "mos.x", biz, manager, 2, reason)
    fun reply(status: Int, body: String, delay: Long = 0) = StubMasterOpsServer.reply(path, StubMasterOpsServer.Reply(status, body, delay))

    Given("the assign command call") {
        Then("signed POST to …/commands/assign-sales-manager with exactly the 7 MASTER keys (manager / reason JSON null when absent); 200 success → Decided") {
            reply(200, """{"outcome":"SUCCEEDED","reference":"$biz","replayed":false}""")
            gateway().assignSalesManager(command()) shouldBe MasterBusinessCommandResult.Decided(true, biz, null, false, null)
            gateway().assignSalesManager(command(manager = null, reason = "해제 사유")) shouldBe MasterBusinessCommandResult.Decided(true, biz, null, false, null)
            val sent = StubMasterOpsServer.requestsForPath(path).takeLast(2)
            sent.forEach { listOf(it.method, it.signatureValid) shouldBe listOf("POST", true) }
            json.readTree(sent[0].body).let { b ->
                b.propertyNames().toList() shouldBe listOf("idempotencyKey", "actor", "correlationId", "businessId", "manager", "expectedCurrent", "reason")
                listOf(b.get("manager").asString(), b.get("expectedCurrent").asInt(), b.get("reason").isNull) shouldBe listOf("admin:adm_01JC00000000000000000000S1", 2, true)
            }
            json.readTree(sent[1].body).get("manager").isNull shouldBe true
        }
        Then("stored rejections of this command parse (closed set); another code, an existing or a reference on a rejection → Unknown(RESPONSE_UNREADABLE)") {
            listOf("BUSINESS_NOT_FOUND", "BUSINESS_NOT_ACTIVE", "BUSINESS_INACTIVE", "BUSINESS_SALES_MANAGER_CHANGED", "BUSINESS_SALES_MANAGER_UNCHANGED", "BUSINESS_SALES_MANAGER_REQUIRED")
                .forEach { code ->
                    reply(200, """{"outcome":"REJECTED","rejection":"$code","replayed":true}""")
                    withClue(code) { gateway().assignSalesManager(command()) shouldBe MasterBusinessCommandResult.Decided(false, null, code, true, null) }
                }
            listOf(
                """{"outcome":"REJECTED","rejection":"BUSINESS_VERSION_CONFLICT","replayed":false}""",
                """{"outcome":"REJECTED","rejection":"BUSINESS_SALES_MANAGER_CHANGED","replayed":false,"reference":"$biz"}""",
                """{"outcome":"SUCCEEDED","reference":"mer_01JC0000000000000000000001","replayed":false}""",
                """{"outcome":"SUCCEEDED","reference":"$biz","replayed":false,"assignmentSeq":3}""",
            ).forEach { body ->
                reply(200, body)
                withClue(body) { gateway().assignSalesManager(command()) shouldBe MasterBusinessCommandResult.Unknown("RESPONSE_UNREADABLE") }
            }
        }
        Then("400 BUSINESS_VALIDATION_FAILED with manager/reason → Invalid (path manager → salesManager — no effect confirmed); another path or REQUEST_MALFORMED → Unknown") {
            reply(400, """{"error":"BUSINESS_VALIDATION_FAILED","fieldErrors":[{"path":"manager","code":"FORMAT"},{"path":"reason","code":"CARD_NUMBER_PATTERN"}]}""")
            gateway().assignSalesManager(command()) shouldBe MasterBusinessCommandResult.Invalid(listOf(BusinessFieldError("salesManager", "FORMAT"), BusinessFieldError("reason", "CARD_NUMBER_PATTERN")))
            reply(400, """{"error":"BUSINESS_VALIDATION_FAILED","fieldErrors":[{"path":"displayName","code":"FORMAT"}]}""")
            gateway().assignSalesManager(command()) shouldBe MasterBusinessCommandResult.Unknown("RESPONSE_UNREADABLE")
            reply(400, """{"error":"REQUEST_MALFORMED"}""")
            gateway().assignSalesManager(command()) shouldBe MasterBusinessCommandResult.Unknown("HTTP_400")
        }
        Then("409 → KeyReused; 503 codes → RetrySameKey / Busy; other 5xx → Unknown") {
            reply(409, """{"error":"IDEMPOTENCY_KEY_REUSED"}""")
            gateway().assignSalesManager(command()) shouldBe MasterBusinessCommandResult.KeyReused
            listOf("TEMPORARILY_UNAVAILABLE", "REQUEST_IN_PROGRESS", "OUTCOME_UNKNOWN").forEach { code ->
                reply(503, """{"error":"$code"}""")
                gateway().assignSalesManager(command()) shouldBe MasterBusinessCommandResult.RetrySameKey(code)
            }
            reply(503, """{"error":"ADMIN_WRITE_BUSY"}""")
            gateway().assignSalesManager(command()) shouldBe MasterBusinessCommandResult.Busy("ADMIN_WRITE_BUSY")
            reply(500, """{"error":"X"}""")
            gateway().assignSalesManager(command()) shouldBe MasterBusinessCommandResult.Unknown("HTTP_500")
        }
        Then("T4-15 the response is lost (read timeout after MASTER committed) → Unknown(TIMEOUT); resending the same key sends the same body and reads the replayed result") {
            val key = "mo1.01JC00000000000000000000V1." + "%032x".format(++seq)
            reply(200, """{"outcome":"SUCCEEDED","reference":"$biz","replayed":false}""", delay = 1_500)
            gateway(settings(read = Duration.ofMillis(300))).assignSalesManager(command(key = key)) shouldBe MasterBusinessCommandResult.Unknown("TIMEOUT")
            reply(200, """{"outcome":"SUCCEEDED","reference":"$biz","replayed":true}""")
            gateway().assignSalesManager(command(key = key)) shouldBe MasterBusinessCommandResult.Decided(true, biz, null, true, null)
            val sent = StubMasterOpsServer.requestsForPath(path).filter { json.readTree(it.body).get("idempotencyKey").asString() == key }
            sent.size shouldBe 2
            sent.map { json.readTree(it.body) }.distinct().size shouldBe 1
        }
        Then("a call inside a DB transaction is refused; logs carry the result class only (no manager reference, no reason text)") {
            TransactionSynchronizationManager.setActualTransactionActive(true)
            try {
                shouldThrow<IllegalStateException> { gateway().assignSalesManager(command()) }
            } finally {
                TransactionSynchronizationManager.setActualTransactionActive(false)
            }
            val root = LoggerFactory.getLogger(org.slf4j.Logger.ROOT_LOGGER_NAME) as Logger
            val appender = ListAppender<ILoggingEvent>().apply { start() }
            root.addAppender(appender)
            try {
                reply(200, """{"outcome":"REJECTED","rejection":"BUSINESS_SALES_MANAGER_UNCHANGED","replayed":false}""")
                gateway().assignSalesManager(command(reason = "CANARY-SM-REASON"))
            } finally {
                root.detachAppender(appender)
            }
            val messages = appender.list.map { it.formattedMessage }
            messages.forEach { m -> listOf("CANARY-SM-REASON", "adm_01JC00000000000000000000S1").forEach { m shouldNotContain it } }
            messages.any { it.contains("operation=master-ops-business-sales-manager-assign result=REJECTED:BUSINESS_SALES_MANAGER_UNCHANGED") } shouldBe true
            command(reason = "CANARY-SM-REASON").toString().let { t -> listOf("CANARY-SM-REASON", "adm_01JC00000000000000000000S1").forEach { t shouldNotContain it } }
        }
    }
})
