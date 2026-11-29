package com.paycore.master.merchant.application

import com.paycore.master.merchant.application.provided.AdminOperation
import com.paycore.master.merchant.application.provided.UpdateBusinessCommand
import com.paycore.master.merchant.domain.BusinessChangeReason
import com.paycore.master.merchant.domain.BusinessFixtures
import com.paycore.master.merchant.domain.BusinessId
import com.paycore.master.merchant.domain.BusinessType
import com.paycore.master.merchant.domain.DisplayName
import com.paycore.master.merchant.domain.EvidenceRef
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

/**
 * BIZ-CRIT-APPROVAL-001 S2 리뷰 MINOR-4: 근거 없는 사업자 수정의 요청 지문 입력(필드 목록·정규 바이트)을 리터럴로 고정한다 — S2 전 저장된 `admin_request` 행과 같은 바이트(재생 호환).
 * 근거가 있으면 필드가 **정확히 하나** 끝에 붙는다(같은 키·다른 근거 = 다른 지문 = 409). 기대값은 리터럴(구현과 독립 — 바꾸면 기존 행 재생이 깨진다).
 */
class BusinessCommandFingerprintGoldenSpec : FunSpec({

    fun command(evidence: String? = null) = UpdateBusinessCommand(
        OnboardingFixture.request(), BusinessId("biz_01JC0000000000000000000001"), 3, BusinessChangeReason("사유"), BusinessType.INDIVIDUAL, DisplayName("상호"),
        BusinessFixtures.individualProfile(), evidence?.let(::EvidenceRef),
    )

    test("without evidence: the field list and canonical bytes are exactly the pre-S2 ones") {
        val fields = BusinessCommandFingerprintFields.of(command())
        fields shouldBe listOf(
            "biz_01JC0000000000000000000001", "3", "사유", "INDIVIDUAL", "상호", null, "2026-01-01", "KR", null, "0212345678", "office@example.test",
            "1", "홍길동", "SOLE", "2", "BUSINESS_TYPE", "서비스업", "BUSINESS_ITEM", "전자상거래", "1", "REGISTERED", "06236", "서울특별시 강남구 테헤란로 1", "101호",
            "1", "김담당", "contact@example.test", "01012345678", "true",
        )
        String(AdminCommandExecutor.canonicalOf(AdminOperation.UPDATE_BUSINESS, fields), Charsets.UTF_8) shouldBe
            "14:UpdateBusiness|30:biz_01JC0000000000000000000001|1:3|6:사유|10:INDIVIDUAL|6:상호|~|10:2026-01-01|2:KR|~|10:0212345678|19:office@example.test|1:1|" +
            "9:홍길동|4:SOLE|1:2|13:BUSINESS_TYPE|12:서비스업|13:BUSINESS_ITEM|15:전자상거래|1:1|10:REGISTERED|5:06236|40:서울특별시 강남구 테헤란로 1|6:101호|1:1|9:김담당|" +
            "20:contact@example.test|11:01012345678|4:true|"
    }

    test("with evidence: exactly one more field (the evidence reference) at the end, the prefix unchanged") {
        val without = BusinessCommandFingerprintFields.of(command())
        val with = BusinessCommandFingerprintFields.of(command("DOC-1"))
        listOf(with.size - without.size, with.dropLast(1) == without, with.last()) shouldBe listOf(1, true, "DOC-1")
    }

    // ---- ADMIN-BIZ-UI-FB-001 B4 T4-19(§4.6 MINOR-B·MINOR-E): 영업 담당자 선택 필드의 지문 호환 ----
    val profileBytes = "6:상호|~|10:2026-01-01|2:KR|~|10:0212345678|19:office@example.test|1:1|" +
        "9:홍길동|4:SOLE|1:2|13:BUSINESS_TYPE|12:서비스업|13:BUSINESS_ITEM|15:전자상거래|1:1|10:REGISTERED|5:06236|40:서울특별시 강남구 테헤란로 1|6:101호|1:1|9:김담당|" +
        "20:contact@example.test|11:01012345678|4:true|"
    val manager = com.paycore.master.merchant.domain.BusinessSalesManagerFixtures.DEMO_OPERATOR_REF
    fun canonical(operation: AdminOperation, fields: List<String?>) = String(AdminCommandExecutor.canonicalOf(operation, fields), Charsets.UTF_8)
    // BIZ-GUIDE-ALIGN-001 §2.6 ①: 의도된 Invalid Fixture — `1234567890`(검증번호 불일치)은 배포 전 저장된 요청 지문 바이트라 교체하지 않는다(명령 객체만 만들고 생성 factory는 부르지 않는다).
    fun create(salesManager: com.paycore.master.merchant.domain.SalesManagerRef?) = com.paycore.master.merchant.application.provided.CreateBusinessCommand(
        OnboardingFixture.request(), com.paycore.master.merchant.domain.BusinessRegistrationStatus.REGISTERED, BusinessType.INDIVIDUAL,
        com.paycore.master.merchant.domain.BusinessRegistrationNumber("1234567890"), DisplayName("상호"), BusinessFixtures.individualProfile(), salesManager,
    )
    fun complete(evidence: String?, salesManager: com.paycore.master.merchant.domain.SalesManagerRef?) =
        com.paycore.master.merchant.application.provided.CompleteBusinessRegistrationCommand(
            OnboardingFixture.request(), BusinessId("biz_01JC0000000000000000000001"), 3, BusinessChangeReason("사유"), BusinessType.INDIVIDUAL, DisplayName("상호"),
            BusinessFixtures.individualProfile(), evidence?.let(::EvidenceRef), salesManager,
        )

    test("T4-19 create without a sales manager: canonical bytes are exactly the pre-B4 ones (literal); with one: exactly one more field at the end") {
        canonical(AdminOperation.CREATE_BUSINESS, BusinessCommandFingerprintFields.of(create(null))) shouldBe
            "14:CreateBusiness|10:REGISTERED|10:INDIVIDUAL|10:1234567890|" + profileBytes
        val with = BusinessCommandFingerprintFields.of(create(manager))
        listOf(with.dropLast(1) == BusinessCommandFingerprintFields.of(create(null)), with.last()) shouldBe listOf(true, manager.value)
    }

    test("T4-19 complete without a sales manager: canonical bytes are exactly the pre-B4 ones (with and without evidence — literal)") {
        val head = "28:CompleteBusinessRegistration|30:biz_01JC0000000000000000000001|1:3|6:사유|10:INDIVIDUAL|"
        canonical(AdminOperation.COMPLETE_BUSINESS_REGISTRATION, BusinessCommandFingerprintFields.of(complete(null, null))) shouldBe head + profileBytes
        canonical(AdminOperation.COMPLETE_BUSINESS_REGISTRATION, BusinessCommandFingerprintFields.of(complete("DOC-1", null))) shouldBe head + profileBytes + "5:DOC-1|"
    }

    test("T4-19 MINOR-E collision vector: (evidence X, no manager) and (no evidence, manager at the same string position) never share canonical bytes") {
        val x = manager.value
        // 같은 문자열을 근거 자리에 넣을 수 있다고 가정해도(근거 문자 집합 [A-Za-z0-9._:#/-] — admin:adm_… 통과) 담당자가 있으면 근거 자리(`~`)가 먼저 나온다.
        val evidenceOnly = canonical(AdminOperation.COMPLETE_BUSINESS_REGISTRATION, BusinessCommandFingerprintFields.of(complete(x, null)))
        val managerOnly = canonical(AdminOperation.COMPLETE_BUSINESS_REGISTRATION, BusinessCommandFingerprintFields.of(complete(null, manager)))
        val both = canonical(AdminOperation.COMPLETE_BUSINESS_REGISTRATION, BusinessCommandFingerprintFields.of(complete(x, manager)))
        listOf(evidenceOnly == managerOnly, evidenceOnly == both, managerOnly == both) shouldBe listOf(false, false, false)
        managerOnly.endsWith(profileBytes + "~|${x.length}:$x|") shouldBe true
        both.endsWith(profileBytes + "${x.length}:$x|${x.length}:$x|") shouldBe true
    }
})
