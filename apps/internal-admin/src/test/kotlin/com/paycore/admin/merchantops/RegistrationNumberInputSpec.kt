package com.paycore.admin.merchantops

import com.paycore.admin.merchantops.application.BusinessAudit
import com.paycore.admin.merchantops.application.RegistrationNumberInput
import io.kotest.assertions.withClue
import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.shouldBe
import java.security.MessageDigest
import java.util.HexFormat

/**
 * BIZ-GUIDE-ALIGN-001 S1-3a 순수 함수(§3.1·§3.2·§3.4 — D-GOV-030 ⑨⑩, 제안 BR-BIZ-439·440·442): T1-05 정규화(지우는 문자 = 하이픈·공백·탭만, 그 밖 표기는 형식 오류),
 * T1-09 검증번호 판정 복제 벡터(MASTER·화면과 같은 SHA-256 상수), 감사 마스킹의 체크섬 적용 여부.
 */
class RegistrationNumberInputSpec : BehaviorSpec({

    Given("T1-05 normalization at the ADMIN entrance") {
        Then("hyphens, ASCII spaces and tabs are removed anywhere and any number of times") {
            listOf("123-45-67891", " 1234567891 ", "123 45 67891", "123\t45\t67891", "1-2-3-4-5-6-7-8-9-1", "--1234567891--", "123 -45- 67891").forEach {
                withClue(it) { RegistrationNumberInput.normalize(it) shouldBe "1234567891" }
            }
            RegistrationNumberInput.normalize("1234567891") shouldBe "1234567891"
        }
        Then("other notations are not converted (full-width digits, U+2010..2015, U+FF0D, NBSP) and over-long raw input (> 20) is a format error — null") {
            listOf(
                "１２３４５６７８９１", "123‐45‐67891", "123‑45‑67891", "123‒45‒67891", "123–45–67891", "123—45—67891",
                "123―45―67891", "123－45－67891", "123 45 67891", "123-45-6789", "123-45-678911", "abc1234567", "123\n4567891",
                " ".repeat(11) + "1234567891", // 21자 — 제거하면 10자리지만 상한 초과
            ).forEach { withClue(it) { RegistrationNumberInput.normalize(it) shouldBe null } }
            RegistrationNumberInput.normalize(" ".repeat(10) + "1234567891") shouldBe "1234567891" // 20자 — 상한 안
        }
        Then("an empty value stays empty (REQUIRED path) — normalizedOrRaw keeps the raw input on failure") {
            RegistrationNumberInput.normalize("") shouldBe null
            RegistrationNumberInput.normalizedOrRaw("") shouldBe ""
            RegistrationNumberInput.normalizedOrRaw("123-45-6789") shouldBe "123-45-6789"
            RegistrationNumberInput.normalizedOrRaw("123-45-67891") shouldBe "1234567891"
        }
    }

    Given("T1-09 the check-digit replica (same vectors and SHA-256 constant as MASTER and the screen)") {
        Then("every vector judges as listed, matching the independent test-side calculation") {
            RegistrationNumberChecksumVectors.VECTORS.forEach { (valid, number) ->
                withClue(number) {
                    RegistrationNumberInput.hasValidCheckDigit(number) shouldBe valid
                    TestRegistrationNumbers.isChecksumValid(number) shouldBe valid
                }
            }
            listOf("123456789", "12345678911", "123-45-67891", "").forEach { RegistrationNumberInput.hasValidCheckDigit(it) shouldBe false }
        }
        Then("the serialized list hashes to the shared constant") {
            HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(RegistrationNumberChecksumVectors.serialized().toByteArray(Charsets.UTF_8))) shouldBe
                RegistrationNumberChecksumVectors.SERIALIZED_SHA256
        }
    }

    Given("BR-BIZ-442 audit masking — the path says whether the checksum applies") {
        Then("checksum = true (create): a mismatching 10-digit number is brn=INVALID; checksum = false (find paths — D-GOV-031 ① format only): it is masked") {
            BusinessAudit.maskedNumber(TestRegistrationNumbers.LEGACY_CHECKSUM_INVALID, checksum = true) shouldBe "brn=INVALID"
            BusinessAudit.maskedNumber(TestRegistrationNumbers.LEGACY_CHECKSUM_INVALID, checksum = false) shouldBe "brn=123*******"
            BusinessAudit.maskedNumber(TestRegistrationNumbers.VALID_INDIVIDUAL, checksum = true) shouldBe "brn=123*******"
            BusinessAudit.maskedNumber("123-45-67891", checksum = false) shouldBe "brn=INVALID" // 정규화 전 값은 형식 오류(호출자가 먼저 정규화한다)
            BusinessAudit.maskedNumber(null, checksum = false) shouldBe "brn=INVALID"
        }
    }
})
