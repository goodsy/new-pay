package com.paycore.admin.audit

import com.paycore.admin.audit.domain.AdminAuditEvent
import com.paycore.admin.audit.domain.AuditActorKind
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.assertions.withClue
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import java.time.Instant

/**
 * ADMIN-BIZ-UI-FB-001 B3 §3.5a(D-GOV-029 ③ — T3-08 Domain 부분): 사업자 목록 감사 행의 반환 사업자 키 목록. 최대 50개, 각 `biz_<ULID>`, 사업자 목록 감사 action(`BUSINESS_LIST_VIEWED`)
 * 전용 — 위반이면 행을 만들지 않는다(fail-closed: 감사 실패 → 호출자는 목록을 돌려주지 않는다).
 */
class AdminAuditEventBusinessListTargetsSpec : FunSpec({

    fun key(i: Int) = "biz_01JC" + i.toString().padStart(22, '0')
    fun event(action: String = "BUSINESS_LIST_VIEWED", targets: List<String>, result: String = "OK") = AdminAuditEvent(
        occurredAt = Instant.parse("2026-11-29T00:00:00Z"), actorKind = AuditActorKind.ADMIN, actorId = "adm_01JC00000000000000000000V1", actorDisplayName = "Viewer",
        executorActorId = null, action = action, targetActorId = null, resultCode = result, approvalId = null, correlationId = "corr-list",
        remoteIp = null, loginNameHmac = null, detail = null, businessListTargets = targets,
    )

    test("0, 1 and 50 keys in response order are accepted (order kept)") {
        event(targets = emptyList()).businessListTargets shouldBe emptyList()
        event(targets = listOf(key(1))).businessListTargets shouldBe listOf(key(1))
        val fifty = (1..50).map(::key)
        event(targets = fifty).businessListTargets shouldBe fifty
    }

    test("the 51st key, a malformed key and keys on another action are refused (no row)") {
        shouldThrow<IllegalArgumentException> { event(targets = (1..51).map(::key)) }
        listOf("mer_01JC0000000000000000000001", "biz_01jc0000000000000000000001", "biz_01JC000000000000000000000U", "biz_01JC000000000000000000001", " biz_01JC0000000000000000000001", "")
            .forEach { bad -> withClue(bad) { shouldThrow<IllegalArgumentException> { event(targets = listOf(key(1), bad)) } } }
        listOf("BUSINESS_VIEWED", "MERCHANT_VIEWED", "AUDIT_VIEWED").forEach { action ->
            withClue(action) { shouldThrow<IllegalArgumentException> { event(action = action, targets = listOf(key(1))) } }
            event(action = action, targets = emptyList())
        }
    }

    test("NIT-5 defense in depth: keys only on an OK row (FORBIDDEN·RATE_LIMITED·UNAVAILABLE rows return nothing — no keys)") {
        listOf("FORBIDDEN", "RATE_LIMITED", "UNAVAILABLE").forEach { result ->
            withClue(result) { shouldThrow<IllegalArgumentException> { event(targets = listOf(key(1)), result = result) } }
            event(targets = emptyList(), result = result)
        }
    }

    test("equality includes the keys (same row content = same keys in the same order)") {
        event(targets = listOf(key(1))) shouldNotBe event(targets = listOf(key(2)))
        event(targets = listOf(key(1), key(2))) shouldNotBe event(targets = listOf(key(2), key(1)))
        event(targets = listOf(key(1))) shouldBe event(targets = listOf(key(1)))
    }
})
