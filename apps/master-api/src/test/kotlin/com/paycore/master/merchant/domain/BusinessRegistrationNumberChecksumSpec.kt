package com.paycore.master.merchant.domain

import com.paycore.master.merchant.domain.BusinessCriticalChangeFixtures.NO_HISTORY
import com.paycore.master.merchant.domain.BusinessFixtures.operator
import com.paycore.master.merchant.domain.BusinessFixtures.t0
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.assertions.withClue
import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.shouldBe
import java.security.MessageDigest
import java.util.HexFormat

/**
 * BIZ-GUIDE-ALIGN-001 S1-2(§3.2 — D-GOV-030 ⑩, 제안 BR-BIZ-440·455): 검증번호(체크섬)는 **새 번호를 받아들이는 곳**(생성 parser·생성 factory)에서만 판정한다.
 * 값 객체 생성자·`errorOf`(복원·조회 parser)는 형식만 본다 — 저장된 체크섬 불일치 번호 행(Invalid Fixture — 복원 경유)도 읽고 수정·등록 완료·중요정보 제안·승인 실행할 수 있다(P-4).
 * T1-01·T1-02·T1-09(MASTER 복제 목록).
 */
class BusinessRegistrationNumberChecksumSpec : BehaviorSpec({

    fun sha256(text: String) = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(text.toByteArray(Charsets.UTF_8)))

    Given("T1-01·T1-09 the check-digit judgement (pure function on the value object) and its replicated vector list") {
        Then("every vector judges as listed (valid / mismatch, including d9 = 9 and the all-zero Demo seed number)") {
            RegistrationNumberChecksumVectors.VECTORS.forEach { (valid, number) ->
                withClue(number) {
                    BusinessRegistrationNumber(number).hasValidCheckDigit() shouldBe valid
                    BusinessRegistrationNumber.newInputErrorOf(number) shouldBe if (valid) null else BusinessFieldErrorCode.FORMAT
                    TestRegistrationNumbers.isChecksumValid(number) shouldBe valid // 시험 측 독립 계산과 같다
                }
            }
        }

        Then("the serialized list hashes to the shared constant (the ADMIN and screen copies assert the same constant)") {
            RegistrationNumberChecksumVectors.serialized().endsWith("\n") shouldBe false
            sha256(RegistrationNumberChecksumVectors.serialized()) shouldBe RegistrationNumberChecksumVectors.SERIALIZED_SHA256
        }

        Then("the new-input judgement checks the format first (empty REQUIRED, other shapes FORMAT) — no value in the error") {
            BusinessRegistrationNumber.newInputErrorOf("") shouldBe BusinessFieldErrorCode.REQUIRED
            listOf("123-45-67891", "123456789", "12345678911", "１２３４５６７８９１", " 1234567891").forEach {
                withClue(it) { BusinessRegistrationNumber.newInputErrorOf(it) shouldBe BusinessFieldErrorCode.FORMAT }
            }
        }

        Then("BR-BIZ-455: the constructor and errorOf stay format-only — a stored checksum-mismatch number is still a value") {
            BusinessRegistrationNumber(TestRegistrationNumbers.LEGACY_CHECKSUM_INVALID).value shouldBe TestRegistrationNumbers.LEGACY_CHECKSUM_INVALID
            BusinessRegistrationNumber.errorOf(TestRegistrationNumbers.LEGACY_CHECKSUM_INVALID) shouldBe null
        }

        Then("the Demo seed number 0000000000 is checksum-valid (weighted sum 0 → check digit 0)") {
            BusinessRegistrationNumber(TestRegistrationNumbers.DEMO_SEED).hasValidCheckDigit() shouldBe true
        }
    }

    Given("T1-02 the create factories re-check the checksum (C-16 — a violation is a defect, not a stored rejection)") {
        val invalid = BusinessRegistrationNumber(TestRegistrationNumbers.LEGACY_CHECKSUM_INVALID)
        Then("createDraft and createRegistered with a mismatching number throw BusinessProfileRuleViolation(registrationNumber FORMAT)") {
            shouldThrow<BusinessProfileRuleViolation> { BusinessFixtures.draftMinimal(number = invalid) }.errors shouldBe
                listOf(BusinessFieldError("registrationNumber", BusinessFieldErrorCode.FORMAT))
            shouldThrow<BusinessProfileRuleViolation> { BusinessFixtures.individualRegistered(number = invalid) }.errors shouldBe
                listOf(BusinessFieldError("registrationNumber", BusinessFieldErrorCode.FORMAT))
        }

        Then("a valid number creates as before") {
            BusinessFixtures.individualRegistered(number = BusinessRegistrationNumber(TestRegistrationNumbers.VALID_INDIVIDUAL)).business.registrationNumber.value shouldBe
                TestRegistrationNumbers.VALID_INDIVIDUAL
        }
    }

    Given("P-4 a stored row whose number fails the checksum (Invalid Fixture — restored on purpose, bypassing the create factory)") {
        val legacyNumber = BusinessRegistrationNumber(TestRegistrationNumbers.LEGACY_CHECKSUM_INVALID)

        Then("a migration DRAFT row restores, updates and completes registration; the number is unchanged") {
            val legacy = BusinessFixtures.legacyDraft(legacyNumber)
            val updated = legacy.updateProfile(BusinessProfile.EMPTY, BusinessType.INDIVIDUAL, legacy.displayName, BusinessFixtures.individualProfile(), null, 0, NO_HISTORY, t0, operator)
            val done = updated.business.completeRegistration(
                updated.profile, BusinessType.INDIVIDUAL, legacy.displayName, BusinessFixtures.individualProfile(), null, 1, NO_HISTORY,
                BusinessSalesManagerFixtures.DEMO_OPERATOR_REF, BusinessSalesManagerState.none(legacy.id), t0, operator,
            )
            listOf(done.business.registrationStatus, done.business.registrationNumber) shouldBe listOf(BusinessRegistrationStatus.REGISTERED, legacyNumber)
        }

        Then("a stored REGISTERED row proposes and executes an approved critical change; the number is unchanged") {
            val valid = BusinessCriticalChangeFixtures.aRegisteredBusinessWithoutHistory()
            val b = valid.business
            val restored = Business.reconstitute(
                b.id, legacyNumber, b.displayName, b.businessType, b.registrationStatus, b.verificationStatus, b.lifecycle, b.createdAt, b.createdBy, b.updatedAt, b.updatedBy,
                b.version, b.salesManagerRequired,
            )
            val stored = BusinessCriticalChangeFixtures.StoredBusiness(valid.edit.copy(business = restored), NO_HISTORY)
            val proposal = BusinessCriticalChangeFixtures.aCriticalChangeProposal(stored)
            val digest = BusinessCriticalChangeFixtures.testDigest(proposal.digestInput())
            val applied = restored.applyApprovedChange(stored.profile, proposal, BusinessCriticalChangeFixtures.approvedFor(proposal), digest, NO_HISTORY, t0.plusSeconds(20))
            listOf(applied.business.displayName, applied.business.registrationNumber) shouldBe listOf(DisplayName("새 법인 상호"), legacyNumber)
        }
    }
})
