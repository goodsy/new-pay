package com.paycore.master.merchant.domain

/**
 * 국내 사업자등록번호(D-MD-008: Business는 이 번호로 하나). 표기는 10자리 숫자만 받는다 — 하이픈 등 다른 표기를 암묵 정규화하지 않고
 * 거절해 같은 번호가 다른 문자열로 중복 등록되는 일을 막는다(fail-closed, 관례). 노출 통제(D-MD-008): [toString]·[masked]는 앞 3자리만
 * 보여 주고 나머지는 가린다. 로그·이벤트·이력·예외 메시지에 평문을 넣지 않는다.
 *
 * 검증번호(체크섬 — BIZ-GUIDE-ALIGN-001 §3.2, D-GOV-030 ⑩ · 제안 BR-BIZ-440·455): 생성자·[errorOf]는 **형식만** 본다 — 저장 행 복원(`MasterPersistenceMapper`)·조회·감사가
 * 같은 생성자를 쓰므로 이미 저장된 체크섬 불일치 번호도 읽을 수 있어야 한다(P-4 '저장된 번호 인정'). 체크섬은 **새 번호를 받아들이는 곳**(생성 parser [newInputErrorOf]·
 * 생성 factory `Business.create*` 재검사)에서만 [hasValidCheckDigit]로 판정한다. 체크섬은 진위 확인이 아니다(P-6 — `verification_status` 불변).
 */
@JvmInline
value class BusinessRegistrationNumber(val value: String) {
    init {
        require(value.length == LENGTH && value.all { it in '0'..'9' }) { "business registration number must be $LENGTH ASCII digits" }
    }

    /** 국세청 검증식: d1..d9 × `1,3,7,1,3,7,1,3,5`의 합 + ⌊d9×5/10⌋ = S, d10 = (10 − S mod 10) mod 10. 순수 판정(값·예외 없음). */
    fun hasValidCheckDigit(): Boolean {
        var sum = 0
        for (i in 0 until LENGTH - 1) sum += (value[i] - '0') * WEIGHTS[i]
        sum += (value[LENGTH - 2] - '0') * LAST_WEIGHT / DECIMAL
        return (DECIMAL - sum % DECIMAL) % DECIMAL == value[LENGTH - 1] - '0'
    }

    /** 변경 이력·로그·[toString]용 가린 값(앞 3자리 + `*`). 관리자 화면·조회 응답은 원문을 쓴다(D-BIZ-007·D-PII-001 ① — 이 값이 아니다). */
    fun masked(): String = value.take(VISIBLE) + "*".repeat(LENGTH - VISIBLE)

    /**
     * 사업자 목록 **내보내기 전용** 표시(BIZ-GUIDE-ALIGN-001 §6.2 — D-GOV-031 ③, 제안 BR-BIZ-460): 앞 5자리 `123-45-*****`. 형식(10자리)만 보므로 저장된 검증번호 불일치 번호도
     * 같은 마스크다(BR-BIZ-455). 감사·이력·로그·[toString]은 계속 [masked](앞 3자리 — BR-BIZ-032)를 쓴다 — 이 값은 내보내기 항목 모양에서만 쓴다.
     */
    fun exportMasked(): String = value.substring(0, EXPORT_HEAD) + "-" + value.substring(EXPORT_HEAD, EXPORT_VISIBLE) + "-" + "*".repeat(LENGTH - EXPORT_VISIBLE)

    override fun toString(): String = "BusinessRegistrationNumber(${masked()})"

    companion object {
        private const val LENGTH = 10
        private const val VISIBLE = 3
        private const val EXPORT_HEAD = 3
        private const val EXPORT_VISIBLE = 5
        private const val DECIMAL = 10
        private const val LAST_WEIGHT = 5
        private val WEIGHTS = intArrayOf(1, 3, 7, 1, 3, 7, 1, 3, LAST_WEIGHT)

        /**
         * 입력 해석기(BUSINESS-PROFILE-001 BIZ-2 parser — 필드 오류 `registrationNumber`)용 판정: 생성자와 같은 집합(빈 값 REQUIRED, 그 밖 10 ASCII 숫자 아님 FORMAT).
         * null = 통과. 값은 오류에 담지 않는다.
         */
        fun errorOf(raw: String): BusinessFieldErrorCode? = BusinessTextRule.digitsErrorOf(raw, LENGTH)

        /**
         * **새 번호** 입력 판정(BIZ-GUIDE-ALIGN-001 §3.2 — 생성 parser 전용): [errorOf] 뒤 검증번호 불일치면 `FORMAT`(새 code 없음 — 제안 BR-BIZ-441). null = 통과. 값은 오류에 담지 않는다.
         * 저장된 번호를 읽는 곳(복원·조회 parser)은 [errorOf]만 쓴다(BR-BIZ-455).
         */
        fun newInputErrorOf(raw: String): BusinessFieldErrorCode? =
            errorOf(raw) ?: BusinessFieldErrorCode.FORMAT.takeUnless { BusinessRegistrationNumber(raw).hasValidCheckDigit() }
    }
}
