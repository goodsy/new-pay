package com.paycore.master.merchant.adapter.persistence

import com.paycore.master.merchant.domain.ActorRef
import com.paycore.master.merchant.domain.BusinessChangeEntry
import com.paycore.master.merchant.domain.BusinessChangeProposal
import com.paycore.master.merchant.domain.BusinessChangeProposalId
import com.paycore.master.merchant.domain.BusinessChangeReason
import com.paycore.master.merchant.domain.BusinessContent
import com.paycore.master.merchant.domain.BusinessFixtures
import com.paycore.master.merchant.domain.BusinessId
import com.paycore.master.merchant.domain.BusinessProfileChange
import com.paycore.master.merchant.domain.BusinessRegistrationStatus
import com.paycore.master.merchant.domain.BusinessType
import com.paycore.master.merchant.domain.ContactRole
import com.paycore.master.merchant.domain.DisplayName
import com.paycore.master.merchant.domain.EvidenceRef
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.string.shouldNotContain
import java.time.Instant

/**
 * BIZ-KYC-CONTACT-001 S2 **T2-03·T2-10**(명세 rev 0.3a §5.7·§6.8 — MINOR-1 (b), DB 없음): 2인 제안의 담당자 역할 표현.
 *  - content(`contentMap`): 역할이 기본값({PRIMARY})이면 `roles` 키 없음(옛 content와 같은 정규 JSON — 리터럴), 아니면 enum 순서 배열 → 다른 digest 입력.
 *  - changes: 역할 행 map의 `roles`는 enum 순서 문자열 → [BusinessChangeProposalMapper.changesJson] → [BusinessChangeProposalMapper.changesOf] 왕복 = 같은 항목(스칼라 규칙).
 */
class BusinessContactRolesProposalMapperSpec : FunSpec({

    val id = BusinessId("biz_01JC0000000000000000000001")
    fun proposal(vararg roles: ContactRole): BusinessChangeProposal {
        val before = BusinessFixtures.individualProfile()
        val after = before.copy(contacts = listOf(BusinessFixtures.aContactWithRoles(*roles)))
        val change = BusinessProfileChange.of(
            BusinessRegistrationStatus.REGISTERED, BusinessContent(BusinessType.INDIVIDUAL, DisplayName("상호"), before),
            BusinessContent(BusinessType.INDIVIDUAL, DisplayName("새 상호"), after),
        )
        return BusinessChangeProposal.reconstitute(
            BusinessChangeProposalId("bcp_01JC0000000000000000000001"), id, 0, BusinessContent(BusinessType.INDIVIDUAL, DisplayName("새 상호"), after.canonical()),
            change.entries, change.importantFields, change.representativeChanged, change.subjectCorrection, BusinessChangeReason("상호 변경"), EvidenceRef("DOC-1"),
            ActorRef("admin:adm_01JC00000000000000000000R1"), Instant.EPOCH,
        )
    }

    test("T2-09/T2-10 content: default {PRIMARY} omits roles (the pre-S2 contacts JSON, byte-equal); {PRIMARY, SETTLEMENT} adds the enum-order array and changes the digest input") {
        val default = proposal(ContactRole.PRIMARY)
        default.contentJson() shouldContain "\"contacts\":[{\"email\":\"contact@example.test\",\"name\":\"김담당\",\"phoneNumber\":\"01012345678\",\"primary\":true}]"
        default.contentJson() shouldNotContain "roles"
        val roles = proposal(ContactRole.SETTLEMENT, ContactRole.PRIMARY)
        roles.contentJson() shouldContain "\"primary\":true,\"roles\":[\"PRIMARY\",\"SETTLEMENT\"]}"
        (roles.digestInput() == default.digestInput()) shouldBe false
        // 생략 규칙의 대칭(§5.7 (c)): 같은 Domain 값 → 같은 JSON.
        proposal(ContactRole.PRIMARY, ContactRole.SETTLEMENT).digestInput() shouldBe roles.digestInput()
    }

    test("T2-03 changes round trip: a contacts row with roles text survives changesJson → changesOf unchanged (scalar rule); the default row has no roles key") {
        val entries = proposal(ContactRole.SETTLEMENT, ContactRole.PRIMARY).changes
        val restored = BusinessChangeProposalMapper.changesOf(BusinessChangeProposalMapper.changesJson(entries))
        restored shouldBe entries
        val contacts = restored.single { it.field == "contacts" } as BusinessChangeEntry.Rows
        contacts.added.single()["roles"] shouldBe "PRIMARY,SETTLEMENT"
        contacts.ended.single().containsKey("roles") shouldBe false
    }
})
