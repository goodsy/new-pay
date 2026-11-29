package com.paycore.master.merchant.domain

import com.paycore.master.merchant.domain.BusinessCriticalChangeFixtures.NO_HISTORY
import com.paycore.master.merchant.domain.BusinessCriticalChangeFixtures.approvedFor
import com.paycore.master.merchant.domain.BusinessCriticalChangeFixtures.testDigest
import com.paycore.master.merchant.domain.BusinessFixtures.individualProfile
import com.paycore.master.merchant.domain.BusinessFixtures.operator
import com.paycore.master.merchant.domain.BusinessFixtures.t0
import com.paycore.master.merchant.domain.BusinessSalesManagerFixtures.DEMO_OPERATOR_REF
import com.paycore.master.merchant.domain.BusinessSalesManagerFixtures.OTHER_OPERATOR_REF
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import java.time.Instant

/**
 * ADMIN-BIZ-UI-FB-001 B4 Domain 시험(명세 rev 0.3a §4.5·§4.6·§4.11 — 순수 Kotlin, DB 없음):
 * - **T4-08**(Domain): 지정·변경·해제 결과, 거절 표 2~6의 순서(앞 조건이 이긴다), 사업자 version·Root 불변(배정은 Aggregate 밖).
 * - **T4-17**(Domain): 등록 완료 ①~④(없음 거절·같은 TX 배정·같은 사람 수용·다른 사람 `BUSINESS_SALES_MANAGER_CHANGED` — MINOR-A), REGISTERED 생성 필수, DRAFT 생성·필수 표시 불변식,
 *   필수 사업자 해제 거절·경과 규정(필수 표시 false) 해제 허용.
 * - T4-20(참조 종류·Demo seed 이중 방어)은 application 관문이라 BusinessSalesManagerRefsSpec(domain은 행위자 이름을 모른다 — B3-1F-1).
 * - **T4-05b**(Domain 순서): 새 규칙을 어기는 옛 대기 제안(담당자 2명 — 저장 행 복원 Invalid Fixture)도 version이 오른 사업자에서는 규칙 재검사 전에 `BUSINESS_VERSION_CONFLICT`(업무 거절).
 * - **T4-02**: 사업자 담당자 교체는 일반정보(사유·2인 없이 1인 수정 성공, 중요 항목 없음).
 */
class BusinessSalesManagerSpec : BehaviorSpec({

    val later: Instant = t0.plusSeconds(60)
    fun registered() = BusinessFixtures.individualRegistered()
    fun state(edit: BusinessProfileEdit) = BusinessSalesManagerState(edit.business.id, edit.salesManager!!.added, edit.salesManager.added!!.assignmentSeq)
    fun rejection(block: () -> Unit): MasterRejection = shouldThrow<MasterRuleViolation>(block).rejection

    /** 경과 규정 사업자(새 규칙 전 REGISTERED — 필수 표시 false, 배정 없음): 저장 행 복원. */
    fun legacyRegistered(): Business = registered().business.let {
        Business.reconstitute(
            it.id, it.registrationNumber, it.displayName, it.businessType, it.registrationStatus, it.verificationStatus, it.lifecycle, it.createdAt, it.createdBy,
            it.updatedAt, it.updatedBy, it.version, salesManagerRequired = false,
        )
    }

    Given("T4-17 REGISTERED creation (§4.6 — creation is a REGISTERED transition, BR-BIZ-422)") {
        Then("without a sales manager → BUSINESS_SALES_MANAGER_REQUIRED; with one → assignment seq 1 (same instant and actor) and the requirement flag") {
            rejection {
                Business.createRegistered(MasterFixture.businessId(), BusinessType.INDIVIDUAL, BusinessFixtures.registrationNumber(), DisplayName("상호"), individualProfile(), t0, operator, null)
            } shouldBe MasterRejection.BUSINESS_SALES_MANAGER_REQUIRED
            val edit = registered()
            edit.business.salesManagerRequired shouldBe true
            val added = edit.salesManager!!.added!!
            listOf(added.assignmentSeq, added.manager, added.since, added.assignedBy) shouldBe listOf(1, DEMO_OPERATOR_REF, t0, operator)
            edit.salesManager.ended shouldBe null
        }
        Then("a DRAFT creation carries no requirement; a DRAFT can never be marked required (invariant)") {
            BusinessFixtures.draftMinimal().let { it.business.salesManagerRequired shouldBe false; it.salesManager shouldBe null }
            val draft = BusinessFixtures.draftMinimal().business
            shouldThrow<IllegalArgumentException> {
                Business.reconstitute(
                    draft.id, draft.registrationNumber, draft.displayName, draft.businessType, BusinessRegistrationStatus.DRAFT, draft.verificationStatus, draft.lifecycle,
                    draft.createdAt, draft.createdBy, draft.updatedAt, draft.updatedBy, draft.version, salesManagerRequired = true,
                )
            }
        }
    }

    Given("T4-17 completing registration (§4.6 ①~④, MINOR-A)") {
        val draft = BusinessFixtures.draftMinimal()
        fun complete(requested: SalesManagerRef?, current: BusinessSalesManagerState = BusinessSalesManagerState.none(draft.business.id)) =
            draft.business.completeRegistration(
                draft.profile, BusinessType.INDIVIDUAL, draft.business.displayName, individualProfile(), null, 0, NO_HISTORY, requested, current, later, operator,
            )
        fun assignedTo(manager: SalesManagerRef, latest: Int = 1) = BusinessSalesManagerState(
            draft.business.id, BusinessSalesManagerAssignment(draft.business.id, latest, manager, t0, operator), latest,
        )

        Then("① none requested and none assigned → BUSINESS_SALES_MANAGER_REQUIRED (the business stays DRAFT — nothing is returned)") {
            rejection { complete(null) } shouldBe MasterRejection.BUSINESS_SALES_MANAGER_REQUIRED
        }
        Then("② requested and none assigned → REGISTERED + required + a new assignment after the latest (ended) sequence") {
            val done = complete(DEMO_OPERATOR_REF, BusinessSalesManagerState(draft.business.id, null, 2))
            listOf(done.business.registrationStatus, done.business.salesManagerRequired, done.business.version) shouldBe
                listOf(BusinessRegistrationStatus.REGISTERED, true, 1L)
            done.salesManager!!.added!!.let { listOf(it.assignmentSeq, it.manager, it.since) } shouldBe listOf(3, DEMO_OPERATOR_REF, later)
        }
        Then("③ requested = the current manager → accepted without a new row; another manager → BUSINESS_SALES_MANAGER_CHANGED (no silent overwrite)") {
            complete(DEMO_OPERATOR_REF, assignedTo(DEMO_OPERATOR_REF)).let { it.salesManager shouldBe null; it.business.salesManagerRequired shouldBe true }
            rejection { complete(OTHER_OPERATOR_REF, assignedTo(DEMO_OPERATOR_REF)) } shouldBe MasterRejection.BUSINESS_SALES_MANAGER_CHANGED
        }
        Then("④ none requested but already assigned → success, the assignment is kept") {
            complete(null, assignedTo(OTHER_OPERATOR_REF)).let { it.salesManager shouldBe null; it.business.salesManagerRequired shouldBe true }
        }
        Then("earlier rejections still win (version conflict before the sales manager rule)") {
            rejection {
                draft.business.completeRegistration(
                    draft.profile, BusinessType.INDIVIDUAL, draft.business.displayName, individualProfile(), null, 7, NO_HISTORY, null,
                    BusinessSalesManagerState.none(draft.business.id), later, operator,
                )
            } shouldBe MasterRejection.BUSINESS_VERSION_CONFLICT
        }
    }

    Given("T4-08 assign / change / release (§4.5 rejection table order 2~6)") {
        Then("assign on a business without an assignment, change to another manager (ended + added), release on a transitional business") {
            val legacy = legacyRegistered()
            val first = legacy.assignSalesManager(BusinessSalesManagerState.none(legacy.id), 0, DEMO_OPERATOR_REF, later, operator)
            listOf(first.ended, first.added!!.assignmentSeq, first.before, first.after) shouldBe listOf(null, 1, null, DEMO_OPERATOR_REF)
            val assigned = BusinessSalesManagerState(legacy.id, first.added, 1)
            val changed = legacy.assignSalesManager(assigned, 1, OTHER_OPERATOR_REF, later.plusSeconds(1), operator)
            listOf(changed.ended!!.assignmentSeq, changed.added!!.assignmentSeq, changed.before, changed.after) shouldBe listOf(1, 2, DEMO_OPERATOR_REF, OTHER_OPERATOR_REF)
            val released = legacy.assignSalesManager(assigned, 1, null, later.plusSeconds(2), operator)
            listOf(released.ended!!.assignmentSeq, released.added, released.after) shouldBe listOf(1, null, null)
            // 배정은 Aggregate 밖: 사업자 Root·version은 그대로다(반환값은 배정 변경뿐).
            legacy.version shouldBe 0L
        }
        Then("a clock behind the current start never makes the period go backwards (start = max(now, current since))") {
            val legacy = legacyRegistered()
            val current = BusinessSalesManagerState(legacy.id, BusinessSalesManagerAssignment(legacy.id, 1, DEMO_OPERATOR_REF, later, operator), 1)
            legacy.assignSalesManager(current, 1, OTHER_OPERATOR_REF, t0, operator).let { listOf(it.at, it.added!!.since) } shouldBe listOf(later, later)
        }
        Then("rejections in table order: TERMINATED → NOT_ACTIVE, INACTIVE, stale expectedCurrent → CHANGED, same / nothing to release → UNCHANGED, required release → REQUIRED") {
            val legacy = legacyRegistered()
            val none = BusinessSalesManagerState.none(legacy.id)
            val terminated = BusinessCriticalChangeFixtures.asStored(legacy, lifecycle = Lifecycle.TERMINATED)
            rejection { terminated.assignSalesManager(none, 5, DEMO_OPERATOR_REF, later, operator) } shouldBe MasterRejection.BUSINESS_NOT_ACTIVE
            val inactive = BusinessFixtures.inactiveRow()
            rejection { inactive.assignSalesManager(BusinessSalesManagerState.none(inactive.id), 5, DEMO_OPERATOR_REF, later, operator) } shouldBe MasterRejection.BUSINESS_INACTIVE
            rejection { legacy.assignSalesManager(none, 1, DEMO_OPERATOR_REF, later, operator) } shouldBe MasterRejection.BUSINESS_SALES_MANAGER_CHANGED
            // 종료 뒤 재지정: expectedCurrent = 종료 포함 최신 순번(MINOR-3).
            val releasedBefore = BusinessSalesManagerState(legacy.id, null, 4)
            rejection { legacy.assignSalesManager(releasedBefore, 0, DEMO_OPERATOR_REF, later, operator) } shouldBe MasterRejection.BUSINESS_SALES_MANAGER_CHANGED
            legacy.assignSalesManager(releasedBefore, 4, DEMO_OPERATOR_REF, later, operator).added!!.assignmentSeq shouldBe 5
            val assigned = BusinessSalesManagerState(legacy.id, BusinessSalesManagerAssignment(legacy.id, 1, DEMO_OPERATOR_REF, t0, operator), 1)
            rejection { legacy.assignSalesManager(assigned, 1, DEMO_OPERATOR_REF, later, operator) } shouldBe MasterRejection.BUSINESS_SALES_MANAGER_UNCHANGED
            rejection { legacy.assignSalesManager(none, 0, null, later, operator) } shouldBe MasterRejection.BUSINESS_SALES_MANAGER_UNCHANGED
            val required = registered()
            rejection { required.business.assignSalesManager(state(required), 1, null, later, operator) } shouldBe MasterRejection.BUSINESS_SALES_MANAGER_REQUIRED
            // 필수 사업자도 교체는 허용(BR-BIZ-423), 경과 규정 사업자는 해제 허용.
            required.business.assignSalesManager(state(required), 1, OTHER_OPERATOR_REF, later, operator).after shouldBe OTHER_OPERATOR_REF
            legacy.assignSalesManager(assigned, 1, null, later, operator).after shouldBe null
        }
        Then("a DRAFT business can be assigned (completion then uses it — MINOR-A)") {
            val draft = BusinessFixtures.draftMinimal().business
            draft.assignSalesManager(BusinessSalesManagerState.none(draft.id), 0, DEMO_OPERATOR_REF, later, operator).added!!.assignmentSeq shouldBe 1
        }
    }

    Given("T4-05b an old pending proposal that breaks the one-contact rule (stored-row Invalid Fixture)") {
        val stored = BusinessCriticalChangeFixtures.aRegisteredBusinessWithoutHistory()
        val valid = BusinessCriticalChangeFixtures.aCriticalChangeProposal(stored)
        // 새 규칙 전 저장된 제안: 원문 담당자 2명(앱 경로로는 만들 수 없다 — 저장 행 복원).
        val twoContacts = valid.content.profile.copy(contacts = listOf(BusinessFixtures.contact(), BusinessFixtures.contact("최보조", primary = false, email = "sub@example.test")))
        val oldProposal = BusinessChangeProposal.reconstitute(
            valid.id, valid.businessId, valid.baseVersion, valid.content.copy(profile = twoContacts), valid.changes, valid.importantFields, valid.representativeChanged,
            valid.subjectCorrection, valid.reason, valid.evidenceRef, valid.requestedBy, valid.requestedAt,
        )
        Then("after V28 raised the version the execution is a business rejection (BUSINESS_VERSION_CONFLICT) before the rule re-check") {
            val bumped = stored.business.let {
                Business.reconstitute(
                    it.id, it.registrationNumber, it.displayName, it.businessType, it.registrationStatus, it.verificationStatus, it.lifecycle, it.createdAt, it.createdBy,
                    it.updatedAt, ActorRef("system:migration"), it.version + 1, it.salesManagerRequired,
                )
            }
            rejection {
                bumped.applyApprovedChange(stored.profile, oldProposal, approvedFor(oldProposal), testDigest(oldProposal.digestInput()), NO_HISTORY, later)
            } shouldBe MasterRejection.BUSINESS_VERSION_CONFLICT
        }
        Then("control (why V28 bumps it): without the bump the same execution is an integrity defect, not a business rejection") {
            val outcome = runCatching {
                stored.business.applyApprovedChange(stored.profile, oldProposal, approvedFor(oldProposal), testDigest(oldProposal.digestInput()), NO_HISTORY, later)
            }.exceptionOrNull()
            (outcome is IllegalStateException || outcome is IllegalArgumentException) shouldBe true
        }
    }

    Given("T4-02 replacing the business contact is a general-information change") {
        Then("a REGISTERED business with contract and merchant history replaces its contact in one person, without a reason, and no important field") {
            val stored = BusinessFixtures.individualRegistered()
            val replaced = stored.profile.copy(contacts = listOf(BusinessFixtures.contact("박새담당", email = "new@example.test", phone = "01099998888")))
            val edit = stored.business.updateProfile(
                stored.profile, BusinessType.INDIVIDUAL, stored.business.displayName, replaced, null, 0, BusinessCriticalChangeFixtures.CONTRACT_AND_MERCHANT, later, operator,
            )
            edit.change.important shouldBe false
            edit.change.entries.map { it.field } shouldBe listOf("contacts")
            edit.change.entries.single().shouldBeInstanceOf<BusinessChangeEntry.Rows>()
            edit.business.version shouldBe 1L
            edit.business.salesManagerRequired shouldBe true
        }
    }
})
