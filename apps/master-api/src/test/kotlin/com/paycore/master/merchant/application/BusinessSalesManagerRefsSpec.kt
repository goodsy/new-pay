package com.paycore.master.merchant.application

import com.paycore.master.merchant.domain.ActorRef
import com.paycore.master.merchant.domain.BusinessSalesManagerFixtures.DEMO_OPERATOR_REF
import com.paycore.master.merchant.domain.SalesManagerRef
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.assertions.withClue
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

/**
 * ADMIN-BIZ-UI-FB-001 B4 **T4-20**(application 관문 — 명세 rev 0.3a §4.11, BR-BIZ-426, 순수): 받는 참조는 ADMIN 정규형과 Demo seed 표시뿐(다른 `system:*`·옛 형식 결함),
 * Demo seed 표시는 Demo seed 행위자만 쓸 수 있다(관리 행위자 → 결함). 관리 채널 형식([BusinessSalesManagerRefs.ADMIN_ACCOUNT])은 Demo seed 표시를 받지 않는다.
 */
class BusinessSalesManagerRefsSpec : FunSpec({
    val admin = ActorRef("admin:adm_01JCBZ0000000000000000SM09")
    val seed = ActorRef(BusinessSalesManagerRefs.DEMO_SEED_VALUE)

    test("ADMIN references are writable by any actor; no manager (release) is always writable") {
        BusinessSalesManagerRefs.requireWritable(DEMO_OPERATOR_REF, admin)
        BusinessSalesManagerRefs.requireWritable(DEMO_OPERATOR_REF, seed)
        BusinessSalesManagerRefs.requireWritable(null, admin)
    }

    test("the Demo seed marker: written by the Demo seed actor only; the admin channel format refuses it") {
        BusinessSalesManagerRefs.requireWritable(BusinessSalesManagerRefs.DEMO_SEED, seed)
        shouldThrow<IllegalArgumentException> { BusinessSalesManagerRefs.requireWritable(BusinessSalesManagerRefs.DEMO_SEED, admin) }
        BusinessSalesManagerRefs.ADMIN_ACCOUNT.matches(BusinessSalesManagerRefs.DEMO_SEED_VALUE) shouldBe false
    }

    test("other system:* and old forms are refused (fail-closed)") {
        listOf("system:migration", "system:other", "admin:adm_short", "adm_01JCBZ0000000000000000SM01", "admin:adm_01JCBZ0000000000000000OP01").forEach { raw ->
            withClue(raw) { shouldThrow<IllegalArgumentException> { BusinessSalesManagerRefs.requireWritable(SalesManagerRef(raw), seed) } }
        }
    }
})
