package com.paycore.master.merchant.adapter.integration

import com.paycore.master.merchant.application.required.DispatchOutcome
import com.paycore.master.merchant.application.required.RelayEnvelope
import com.sun.net.httpserver.HttpServer
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import java.net.InetSocketAddress
import java.net.URI
import java.nio.charset.StandardCharsets
import java.time.Duration
import java.time.Instant
import java.util.concurrent.atomic.AtomicReference

/**
 * MCODE-SNAPSHOT-GUARD-001 T-27(MASTER 호환 — 시험만, MASTER main 변경 없음, Coordinator 결정 2026-11-29): PAYMENT가 코드 Hold 결과에 싣는 하위 호환 추가 필드
 * `merchantCodeHeld`(§3.6)가 있어도 실제 [HttpEntitlementDispatcher] parser는 모르는 키를 무시하고 기본 outcome으로 Acknowledged를 만든다(ACK_UNREADABLE 재시도 아님).
 * 대조: 기본 6종 밖의 outcome 값을 그대로 보내면 ACK_UNREADABLE(§2.8 — 그래서 PAYMENT는 기본 값만 보낸다). 로컬 루프백 HTTP 서버(시험 전용 Demo 키) — 외부 송신 없음.
 */
class HttpEntitlementDispatcherAckSpec : FunSpec({

    val reply = AtomicReference("")
    val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0).apply {
        createContext("/internal/v1/entitlement-snapshots") { exchange ->
            exchange.requestBody.use { it.readAllBytes() }
            val bytes = reply.get().toByteArray(StandardCharsets.UTF_8)
            exchange.responseHeaders.add("Content-Type", "application/json")
            exchange.sendResponseHeaders(200, bytes.size.toLong())
            exchange.responseBody.use { it.write(bytes) }
        }
        start()
    }
    afterSpec { server.stop(0) }

    val dispatcher = HttpEntitlementDispatcher(
        EntitlementSettings(
            leaseDuration = Duration.ofSeconds(60),
            renewBefore = Duration.ofSeconds(30),
            relay = EntitlementSettings.Relay(50, Duration.ofSeconds(30), Duration.ofSeconds(1), Duration.ofSeconds(30), 0.2),
            dispatch = EntitlementSettings.Dispatch(
                URI.create("http://127.0.0.1:${server.address.port}/internal/v1/entitlement-snapshots"), Duration.ofSeconds(1), Duration.ofSeconds(3),
                "test-k1", "dGVzdC1vbmx5LWVudGl0bGVtZW50LXNpZ25pbmcta2V5LTEh",
            ),
        ),
    )
    val envelope = RelayEnvelope(
        eventId = "8f0c0b7e-1d2a-4c3b-9e4f-5a6b7c8d9e0f", eventType = "EntitlementSnapshot", schemaVersion = 4, producer = "master-api",
        aggregateId = "mer_T27ACKCOMPAT0000000000000000", aggregateVersion = 2, occurredAt = Instant.parse("2026-11-29T00:00:00Z"), attemptCount = 0,
        payloadJson = """{"merchantId":"mer_T27ACKCOMPAT0000000000000000"}""",
    )

    fun ack(body: String): DispatchOutcome {
        reply.set(body)
        return dispatcher.dispatch(envelope)
    }

    test("T-27: an ACK with merchantCodeHeld is read as Acknowledged with the base outcome (APPLIED / LEASE_EXTENDED / DUPLICATE + originalOutcome)") {
        val id = envelope.eventId
        ack("""{"consumer":"payment-api","eventId":"$id","outcome":"APPLIED","appliedRevision":2,"merchantCodeHeld":true}""") shouldBe
            DispatchOutcome.Acknowledged("payment-api", "APPLIED", 2, null)
        ack("""{"consumer":"payment-api","eventId":"$id","outcome":"LEASE_EXTENDED","appliedRevision":2,"merchantCodeHeld":true}""") shouldBe
            DispatchOutcome.Acknowledged("payment-api", "LEASE_EXTENDED", 2, null)
        ack("""{"consumer":"payment-api","eventId":"$id","outcome":"DUPLICATE","appliedRevision":2,"originalOutcome":"APPLIED","merchantCodeHeld":true}""") shouldBe
            DispatchOutcome.Acknowledged("payment-api", "DUPLICATE", 2, "APPLIED")
    }

    test("T-27 control: the same ACK without the field is read the same way; a raw _CODE_HELD outcome would be ACK_UNREADABLE (why PAYMENT sends the base value)") {
        ack("""{"consumer":"payment-api","eventId":"${envelope.eventId}","outcome":"APPLIED","appliedRevision":2}""") shouldBe
            DispatchOutcome.Acknowledged("payment-api", "APPLIED", 2, null)
        ack("""{"consumer":"payment-api","eventId":"${envelope.eventId}","outcome":"APPLIED_CODE_HELD","appliedRevision":2}""") shouldBe
            DispatchOutcome.Retryable("ACK_UNREADABLE")
    }
})
