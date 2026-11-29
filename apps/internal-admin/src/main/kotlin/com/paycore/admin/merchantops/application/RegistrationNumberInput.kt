package com.paycore.admin.merchantops.application

/**
 * 사업자등록번호 입력 정규화·검증번호 판정(BIZ-GUIDE-ALIGN-001 §3.1·§3.2 — D-GOV-030 ⑨⑩, 제안 BR-BIZ-439·440). 순수 함수 — ADMIN에는 사업자 Domain이 없어 application에 둔다.
 *
 * - [normalize]: ADMIN 입구(생성·번호 조회·가맹점 번호 검색 Use Case 진입 직후 — 감사 detail·역할 검사 전)에서 하이픈(U+002D)·ASCII 공백(U+0020)·탭(U+0009)만 위치·개수와 무관하게
 *   지운다. 그 밖 문자(전각 숫자·다른 대시·NBSP 등)는 바꾸지 않는다(BR-BIZ-002 fail-closed 취지). 결과가 10 ASCII 숫자가 아니거나 정규화 전 [MAX_RAW_LENGTH]자를 넘으면 null —
 *   호출자는 원 값을 그대로 두어 기존 형식 오류 경로(FORMAT·`brn=INVALID`)를 탄다. 원 입력은 어디에도 남기지 않는다(BR-BIZ-032·037).
 * - [hasValidCheckDigit]: MASTER `BusinessRegistrationNumber.hasValidCheckDigit`의 복제(같은 판정은 복제 벡터 `RegistrationNumberChecksumVectors` + SHA-256 상수 대조 시험이 고정).
 *   **새 입력 사전 검사에서만** 쓴다(BR-BIZ-455 — 응답 모양 `REGISTRATION_NUMBER` 등 저장된 번호를 읽는 곳은 형식만). 진위 확인이 아니다.
 */
object RegistrationNumberInput {
    const val MAX_RAW_LENGTH = 20
    private const val LENGTH = 10
    private const val DECIMAL = 10
    private const val LAST_WEIGHT = 5
    private val WEIGHTS = intArrayOf(1, 3, 7, 1, 3, 7, 1, 3, LAST_WEIGHT)
    private val REMOVED = setOf('-', ' ', '\t')

    /** 정규화된 10 ASCII 숫자, 또는 null(형식 오류 — 원 값을 그대로 둔다). */
    fun normalize(raw: String): String? {
        if (raw.length > MAX_RAW_LENGTH) return null
        val digits = raw.filterNot { it in REMOVED }
        return digits.takeIf { isTenDigits(it) }
    }

    /** 정규화 결과 또는 (실패면) 원 값 — 정규화로 값이 바뀌었는지는 호출자가 비교한다(지표). */
    fun normalizedOrRaw(raw: String): String = normalize(raw) ?: raw

    /** 10 ASCII 숫자이고 검증번호가 맞는가(국세청 검증식 — d1..d9 × `1,3,7,1,3,7,1,3,5` 합 + ⌊d9×5/10⌋ = S, d10 = (10 − S mod 10) mod 10). */
    fun hasValidCheckDigit(number: String): Boolean {
        if (!isTenDigits(number)) return false
        var sum = 0
        for (i in 0 until LENGTH - 1) sum += (number[i] - '0') * WEIGHTS[i]
        sum += (number[LENGTH - 2] - '0') * LAST_WEIGHT / DECIMAL
        return (DECIMAL - sum % DECIMAL) % DECIMAL == number[LENGTH - 1] - '0'
    }

    private fun isTenDigits(value: String) = value.length == LENGTH && value.all { it in '0'..'9' }
}
