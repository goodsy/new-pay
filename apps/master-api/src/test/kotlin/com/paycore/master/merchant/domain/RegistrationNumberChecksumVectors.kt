package com.paycore.master.merchant.domain

/**
 * 사업자등록번호 검증번호(체크섬) 판정 복제 벡터(BIZ-GUIDE-ALIGN-001 §3.2·T1-09 — 선례 [CardNumberVectors]처럼 앱별 복제 목록). ADMIN
 * `RegistrationNumberChecksumVectors`·화면 `src/test/registrationNumber.vectors.ts`가 **같은 순서·같은 내용**으로 복제한다(모듈 경계를 넘는 시험 코드·리소스 공유 없음).
 * 직렬화(`valid|<번호>`/`invalid|<번호>`를 목록 순서대로 `\n`으로 이음, 끝 줄바꿈 없음, UTF-8) → SHA-256 소문자 16진이 세 시험 모두 [SERIALIZED_SHA256]과 같아야 한다 — 한쪽만 바꾸면 RED.
 * 무효 벡터는 의도된 Invalid Fixture(체크섬 거절 벡터)다.
 */
object RegistrationNumberChecksumVectors {
    const val SERIALIZED_SHA256 = "2193eb32eb2d617f737aa3c1b174819e46e37eca63d5d2b25fa758ea95c8484f"

    /** (유효 여부, 번호) — 고정 순서. 경계: d9 = 9(`0000000091`·`2208111191`·`1234567891`), 가중합 0(`0000000000` — Demo seed). */
    val VECTORS: List<Pair<Boolean, String>> = listOf(
        true to "0000000000", true to "1234567891", true to "7781234566", true to "7781234571", true to "9120000004", true to "7319024863",
        true to "0000000091", true to "2208111191", true to "9999999982",
        false to "1234567890", false to "7781234560", false to "7781234567", false to "0000000001", false to "0000000090", false to "2208111190",
        false to "9999999999",
    )

    fun serialized(): String = VECTORS.joinToString("\n") { (valid, number) -> (if (valid) "valid|" else "invalid|") + number }
}
