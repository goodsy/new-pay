package com.paycore.master.merchant.domain

import io.kotest.assertions.withClue
import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldMatch

/**
 * BIZ-GUIDE-ALIGN-001 S4-2 **T4-02**(명세 rev 0.3b §6.2 — D-GOV-031 ③, 제안 BR-BIZ-460): 내보내기 전용 번호 마스크 `123-45-*****`(앞 5자리). 저장된 검증번호 불일치 번호도 같은 마스크
 * (BR-BIZ-455 — 형식만). 감사·이력 마스크 [BusinessRegistrationNumber.masked](앞 3자리 — BR-BIZ-032)는 그대로다. 내보내기 항목의 대표자 마스크 = [BusinessPiiMask.name](기존 벡터).
 * 기대값은 명세 리터럴(구현 상수와 독립).
 */
class BusinessRegistrationNumberExportMaskSpec : BehaviorSpec({

    Given("T4-02 the export-only registration number mask") {
        Then("a valid number shows the first 5 digits as 123-45-*****") {
            BusinessRegistrationNumber(TestRegistrationNumbers.VALID_INDIVIDUAL).exportMasked() shouldBe "123-45-*****"
            BusinessRegistrationNumber(TestRegistrationNumbers.VALID_OTHER).exportMasked() shouldBe "778-12-*****"
            BusinessRegistrationNumber(TestRegistrationNumbers.DEMO_SEED).exportMasked() shouldBe "000-00-*****"
        }
        Then("a stored checksum-invalid number (Invalid Fixture — row saved before the checksum rule) gets the same mask (BR-BIZ-455)") {
            BusinessRegistrationNumber(TestRegistrationNumbers.LEGACY_CHECKSUM_INVALID).exportMasked() shouldBe "123-45-*****"
            BusinessRegistrationNumber(TestRegistrationNumbers.LEGACY_CHECKSUM_INVALID_OTHER).exportMasked() shouldBe "778-12-*****"
        }
        Then("the mask never carries digits 6..10 and matches the ADMIN shape ^[0-9]{3}-[0-9]{2}-\\*{5}$") {
            repeat(50) {
                val n = BusinessFixtures.registrationNumber()
                withClue(n.masked()) {
                    val m = n.exportMasked()
                    m shouldMatch Regex("^[0-9]{3}-[0-9]{2}-\\*{5}$")
                    m.filter { it.isDigit() } shouldBe n.value.take(5)
                }
            }
        }
        Then("BR-BIZ-032 regression: the audit/history mask and toString stay at the first 3 digits") {
            val n = BusinessRegistrationNumber(TestRegistrationNumbers.VALID_INDIVIDUAL)
            n.masked() shouldBe "123*******"
            n.toString() shouldBe "BusinessRegistrationNumber(123*******)"
        }
        Then("the export representative mask is BusinessPiiMask.name (first code point + '*'), including a leading '*' name (NIT-R2 boundary)") {
            BusinessPiiMask.name("홍길동") shouldBe "홍**"
            BusinessPiiMask.name("김") shouldBe "김*"
            BusinessPiiMask.name("😀가") shouldBe "😀*"
            // PersonName은 빈 값만 금지하고 첫 글자 '*'는 허용한다(BusinessTextRule) — 이름 '*'·'*가나다라'의 마스크는 '*'만으로 된 2·5 code point다.
            PersonName("*")
            BusinessPiiMask.name("*") shouldBe "**"
            BusinessPiiMask.name("*가나다라") shouldBe "*****"
        }
    }
})
