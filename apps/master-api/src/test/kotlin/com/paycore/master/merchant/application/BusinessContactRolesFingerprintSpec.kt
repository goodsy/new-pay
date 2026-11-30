package com.paycore.master.merchant.application

import com.paycore.master.merchant.application.provided.AdminOperation
import com.paycore.master.merchant.application.provided.CompleteBusinessRegistrationCommand
import com.paycore.master.merchant.application.provided.CreateBusinessCommand
import com.paycore.master.merchant.application.provided.ProposeBusinessCriticalChangeCommand
import com.paycore.master.merchant.application.provided.UpdateBusinessCommand
import com.paycore.master.merchant.domain.BusinessChangeReason
import com.paycore.master.merchant.domain.BusinessFixtures
import com.paycore.master.merchant.domain.BusinessId
import com.paycore.master.merchant.domain.BusinessProfile
import com.paycore.master.merchant.domain.BusinessRegistrationNumber
import com.paycore.master.merchant.domain.BusinessRegistrationStatus
import com.paycore.master.merchant.domain.BusinessSalesManagerFixtures
import com.paycore.master.merchant.domain.BusinessType
import com.paycore.master.merchant.domain.ContactRole
import com.paycore.master.merchant.domain.DisplayName
import com.paycore.master.merchant.domain.EvidenceRef
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

/**
 * BIZ-KYC-CONTACT-001 S2 **T2-04**(명세 rev 0.3a §6.9 — 리뷰 MAJOR-2·MINOR-2): 업무 담당자 `roles` 확장 지문(`fp2`) 벡터. 기대값은 리터럴·구조 단언(구현 상수와 독립).
 *  - 옛 본문(새 key 없음) = 옛 목록 그대로(BusinessCommandFingerprintGoldenSpec 리터럴이 바이트를 고정 — 여기서는 확장 여부만).
 *  - 확장 형식: 본체 → 꼬리 고정 자리(update = 근거, create = 영업 담당자, complete = 근거·영업 담당자, 제안 = 없음) → `fp2` → 업종 `A ~ ~ ~` → 대표자 수 + 행마다 `A` + `~` 8개
 *    → 담당자 수 + 행마다 `P n 역할…` / `A ~`. 확장 구역의 대표자 수·담당자 수 = 본체 수(S3·S4 경계 벡터 — 새 key 없는 자리는 지금부터 고정).
 *  - 역할 순서 무관(집합), 모호성 반례(대표자 1 + 담당자 2 vs 대표자 2 + 담당자 1, 옛 근거 `"fp2"` vs 새 본문 근거 없음) 서로 다른 canonical 바이트.
 */
class BusinessContactRolesFingerprintSpec : FunSpec({

    val id = BusinessId("biz_01JC0000000000000000000001")
    val reason = BusinessChangeReason("사유")
    val roles = BusinessFixtures.aContactWithRoles(ContactRole.SETTLEMENT, ContactRole.PRIMARY)
    val second = BusinessFixtures.aContactWithRoles(ContactRole.TECHNICAL, name = "이기술", email = "t@example.test")
    fun profile(vararg contacts: com.paycore.master.merchant.domain.BusinessContact) = BusinessFixtures.individualProfile().copy(contacts = contacts.toList())
    fun update(p: BusinessProfile, given: List<Boolean>, evidence: String? = null) =
        UpdateBusinessCommand(OnboardingFixture.request(), id, 3, reason, BusinessType.INDIVIDUAL, DisplayName("상호"), p, evidence?.let(::EvidenceRef), given)
    fun canonical(operation: AdminOperation, fields: List<String?>) = String(AdminCommandExecutor.canonicalOf(operation, fields), Charsets.UTF_8)
    /** 본체 길이 = 옛 형식(roles 없음, 근거 없음)의 필드 수 — 본체는 스스로 끝이 정해진다(목록 개수 접두). */
    fun bodySize(p: BusinessProfile) = BusinessCommandFingerprintFields.of(update(p, emptyList())).size

    test("old body (no roles key anywhere) keeps the old field list — no marker; a body with roles switches to fp2") {
        val old = BusinessCommandFingerprintFields.of(update(profile(BusinessFixtures.contact()), emptyList()))
        old.contains(BusinessCommandFingerprintFields.EXTENSION_MARKER) shouldBe false
        BusinessCommandFingerprintFields.of(update(profile(BusinessFixtures.contact()), listOf(false))) shouldBe old
        val extended = BusinessCommandFingerprintFields.of(update(profile(roles), listOf(true)))
        extended.contains(BusinessCommandFingerprintFields.EXTENSION_MARKER) shouldBe true
    }

    test("update fp2 layout: body → evidence slot (~) → fp2 → industry A ~ ~ ~ → representatives count + A + 8×~ each → contacts count + P n roles / A ~ (S3/S4 boundary vector)") {
        val p = profile(roles, second.copy(roles = setOf(ContactRole.TECHNICAL)))
        val fields = BusinessCommandFingerprintFields.of(update(p, listOf(true, false)))
        val body = bodySize(p)
        fields.drop(body) shouldBe listOf(
            null, // 꼬리 고정 자리: 근거 없음 `~`
            "fp2",
            "A", null, null, null, // 업종(S3 전 — key 없음)
            "1", "A", null, null, null, null, null, null, null, null, // 대표자 1행(S4 전 — key 없음): 9자리
            "2", "P", "2", "PRIMARY", "SETTLEMENT", "A", null, // 담당자 2행: roles 있음(정규 순서) / 없음
        )
        // 확장 구역의 대표자 수·담당자 수 = 본체 수.
        fields[body + 6] shouldBe p.representatives.size.toString()
        fields[body + 6 + 1 + 9 * p.representatives.size] shouldBe p.contacts.size.toString()
        String(AdminCommandExecutor.canonicalOf(AdminOperation.UPDATE_BUSINESS, fields), Charsets.UTF_8).endsWith(
            "~|3:fp2|1:A|~|~|~|1:1|1:A|~|~|~|~|~|~|~|~|1:2|1:P|1:2|7:PRIMARY|10:SETTLEMENT|1:A|~|",
        ) shouldBe true
        // 근거가 있으면 꼬리 자리에 값.
        BusinessCommandFingerprintFields.of(update(p, listOf(true, false), evidence = "DOC-1"))[body] shouldBe "DOC-1"
    }

    test("create / complete / proposal tails: create = salesManager slot, complete = evidence + salesManager slots, proposal = none (evidence is body position 4)") {
        val p = profile(roles)
        val manager = BusinessSalesManagerFixtures.DEMO_OPERATOR_REF
        val create = CreateBusinessCommand(
            OnboardingFixture.request(), BusinessRegistrationStatus.REGISTERED, BusinessType.INDIVIDUAL, BusinessRegistrationNumber("1234567891"), DisplayName("상호"), p, manager,
            listOf(true),
        )
        val createOld = BusinessCommandFingerprintFields.of(create.copy(salesManager = null, contactRolesGiven = emptyList()))
        BusinessCommandFingerprintFields.of(create).drop(createOld.size).take(2) shouldBe listOf(manager.value, "fp2")
        BusinessCommandFingerprintFields.of(create.copy(salesManager = null)).drop(createOld.size).take(2) shouldBe listOf(null, "fp2")

        val complete = CompleteBusinessRegistrationCommand(OnboardingFixture.request(), id, 3, reason, BusinessType.INDIVIDUAL, DisplayName("상호"), p, null, null, listOf(true))
        val completeOld = BusinessCommandFingerprintFields.of(complete.copy(contactRolesGiven = emptyList()))
        BusinessCommandFingerprintFields.of(complete).drop(completeOld.size).take(3) shouldBe listOf(null, null, "fp2")
        BusinessCommandFingerprintFields.of(complete.copy(evidenceRef = EvidenceRef("DOC-1"), salesManager = manager)).drop(completeOld.size).take(3) shouldBe
            listOf("DOC-1", manager.value, "fp2")

        val proposal = ProposeBusinessCriticalChangeCommand(
            OnboardingFixture.request(), id, 3, reason, EvidenceRef("DOC-1"), BusinessType.INDIVIDUAL, DisplayName("상호"), p, listOf(true),
        )
        val proposalOld = BusinessCommandFingerprintFields.of(proposal.copy(contactRolesGiven = emptyList()))
        proposalOld[3] shouldBe "DOC-1"
        BusinessCommandFingerprintFields.of(proposal).drop(proposalOld.size).first() shouldBe "fp2"
    }

    test("roles are a set: input order does not change the fingerprint; different role sets do") {
        val a = BusinessCommandFingerprintFields.of(update(profile(BusinessFixtures.aContactWithRoles(ContactRole.SETTLEMENT, ContactRole.PRIMARY)), listOf(true)))
        val b = BusinessCommandFingerprintFields.of(update(profile(BusinessFixtures.aContactWithRoles(ContactRole.PRIMARY, ContactRole.SETTLEMENT)), listOf(true)))
        val c = BusinessCommandFingerprintFields.of(update(profile(BusinessFixtures.aContactWithRoles(ContactRole.PRIMARY)), listOf(true)))
        listOf(a == b, a == c) shouldBe listOf(true, false)
        // 같은 역할 {PRIMARY}라도 roles key 있음(P) vs 없음(옛 본문) = 다른 지문(같은 키 재전송이 다른 본문이면 409).
        val absent = BusinessCommandFingerprintFields.of(update(profile(BusinessFixtures.contact()), emptyList()))
        (c == absent) shouldBe false
    }

    test("ambiguity counter-examples never share canonical bytes") {
        val oneRepTwoContacts = BusinessFixtures.individualProfile().copy(contacts = listOf(roles, second))
        val twoRepsOneContact = BusinessFixtures.individualProfile().copy(
            representatives = listOf(BusinessFixtures.joint("이공동"), BusinessFixtures.joint("박공동")), contacts = listOf(roles),
        )
        (
            canonical(AdminOperation.UPDATE_BUSINESS, BusinessCommandFingerprintFields.of(update(oneRepTwoContacts, listOf(true, true)))) ==
                canonical(AdminOperation.UPDATE_BUSINESS, BusinessCommandFingerprintFields.of(update(twoRepsOneContact, listOf(true))))
            ) shouldBe false
        // 옛 본문의 근거 값이 우연히 "fp2" vs 새 본문 근거 없음: 남은 자리 수(1 vs ≥ 9)가 달라 겹치지 않는다.
        val p = profile(BusinessFixtures.contact())
        val oldWithFp2Evidence = BusinessCommandFingerprintFields.of(update(p, emptyList(), evidence = "fp2"))
        val newNoEvidence = BusinessCommandFingerprintFields.of(update(p, listOf(true)))
        (oldWithFp2Evidence.size - bodySize(p)) shouldBe 1
        ((newNoEvidence.size - bodySize(p)) >= 9) shouldBe true
        (canonical(AdminOperation.UPDATE_BUSINESS, oldWithFp2Evidence) == canonical(AdminOperation.UPDATE_BUSINESS, newNoEvidence)) shouldBe false
    }
})
