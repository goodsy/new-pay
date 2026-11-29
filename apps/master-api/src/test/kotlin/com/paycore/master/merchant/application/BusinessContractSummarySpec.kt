package com.paycore.master.merchant.application

import com.paycore.master.merchant.application.provided.BusinessContractSummary
import com.paycore.master.merchant.domain.BusinessContractFixtures
import com.paycore.master.merchant.domain.ContractIntakeStatus
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.shouldBe

/**
 * ADMIN-BIZ-UI-FB-001 B2(사업자 목록 '계약 상태' 칸 — 표시용): 최신 사업자 계약이 있으면 그 계약의 상태를 **판정 시각에 Domain [com.paycore.master.merchant.domain.BusinessContract.statusAt]이**
 * 계산한 값(SQL이 상태를 만들지 않는다), 계약이 없으면 최신 접수 건 상태, 둘 다 없으면 NONE. 계약은 공식 Domain 경로로 만든 Named Fixture만 쓴다(Test Fixture Policy).
 */
class BusinessContractSummarySpec : BehaviorSpec({
    val f = BusinessContractFixtures

    Given("a latest business contract (kind CONTRACT — status computed by the domain at the given time)") {
        Then("effective / not yet effective / suspended / terminated / expired come from statusAt, whatever the latest intake is") {
            BusinessContractSummary.of(f.anEffectiveBusinessContract(), ContractIntakeStatus.CONSULTING, f.t0) shouldBe
                BusinessContractSummary(BusinessContractSummary.Kind.CONTRACT, "ACTIVE")
            BusinessContractSummary.of(f.aNotYetEffectiveContract(), null, f.t0).status shouldBe "NOT_YET_EFFECTIVE"
            BusinessContractSummary.of(f.aSuspendedContract(), null, f.t0.plusSeconds(120)).status shouldBe "SUSPENDED"
            BusinessContractSummary.of(f.aTerminatedContract(), ContractIntakeStatus.DOCUMENT_RECEIVED, f.t0.plusSeconds(120)).status shouldBe "TERMINATED"
            BusinessContractSummary.of(f.anExpiredContract(), null, f.expiredJudgedAt()).status shouldBe "EXPIRED"
        }
        Then("the judging time matters (no stored status): the same not-yet-effective contract is ACTIVE once its start passes") {
            val later = f.aNotYetEffectiveContract()
            BusinessContractSummary.of(later, null, f.t0).status shouldBe "NOT_YET_EFFECTIVE"
            BusinessContractSummary.of(later, null, f.midnight(f.today.plusDays(7))).status shouldBe "ACTIVE"
        }
    }

    Given("no business contract") {
        Then("the latest intake status is shown as kind INTAKE (상담 중·계약서 접수·계약 완료·계약 불가 — never '승인')") {
            ContractIntakeStatus.entries.forEach { s ->
                BusinessContractSummary.of(null, s, f.t0) shouldBe BusinessContractSummary(BusinessContractSummary.Kind.INTAKE, s.name)
            }
        }
        Then("neither contract nor intake → NONE with a null status") {
            BusinessContractSummary.of(null, null, f.t0) shouldBe BusinessContractSummary.NONE
            BusinessContractSummary.NONE.status shouldBe null
        }
        Then("the value type rejects a status on NONE and a missing status on CONTRACT / INTAKE") {
            shouldThrow<IllegalArgumentException> { BusinessContractSummary(BusinessContractSummary.Kind.NONE, "ACTIVE") }
            shouldThrow<IllegalArgumentException> { BusinessContractSummary(BusinessContractSummary.Kind.CONTRACT, null) }
            shouldThrow<IllegalArgumentException> { BusinessContractSummary(BusinessContractSummary.Kind.INTAKE, null) }
        }
    }
})
