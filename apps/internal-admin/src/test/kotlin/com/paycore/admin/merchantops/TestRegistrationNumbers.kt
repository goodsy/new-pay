package com.paycore.admin.merchantops

import java.security.SecureRandom

/**
 * BIZ-GUIDE-ALIGN-001 §3.6·§8.5 사업자등록번호 Named Test Fixture(src/test 전용 — MASTER `TestRegistrationNumbers`와 같은 교체표). 시험 번호는 검증번호(체크섬)가 맞는 값만 쓴다
 * (D-GOV-030 ⑩ · BR-BIZ-431 — 진위 확인 아님). 검증번호 계산은 production 구현과 **독립된** 시험 측 계산이다.
 *
 * S1-1 교체표: `1234567890→1234567891`, `7781234560→7781234566`, `7781234567→7781234571`, `9120000001→9120000004`, `9120000002→9120000019`, `7780000001→7780000006`,
 * `7319024865→7319024863`(캔어리), `9081726354→9081726357`, `0000000001→0000000015`. 응답 모양 골든 파일(v2·v3 — 바이트 불변)에 고정된 저장 번호(`9999999999`·`7780000001`)는 교체하지 않는다.
 */
object TestRegistrationNumbers {
    private val random = SecureRandom()
    private val WEIGHTS = intArrayOf(1, 3, 7, 1, 3, 7, 1, 3, 5)

    const val VALID_INDIVIDUAL = "1234567891"
    const val VALID_OTHER = "7781234566"

    /** 의도된 Invalid Fixture: 이미 저장된 기존 행(체크섬 불일치 — P-4) 또는 체크섬 거절 벡터. 새 생성 경로 Fixture에 쓰지 않는다. */
    const val LEGACY_CHECKSUM_INVALID = "1234567890"

    fun checkDigitOf(first9: String): Char {
        require(first9.length == 9 && first9.all { it in '0'..'9' }) { "need 9 ASCII digits" }
        val d = first9.map { it - '0' }
        val sum = d.indices.sumOf { d[it] * WEIGHTS[it] } + d[8] * 5 / 10
        return '0' + (10 - sum % 10) % 10
    }

    fun isChecksumValid(number: String): Boolean =
        number.length == 10 && number.all { it in '0'..'9' } && checkDigitOf(number.take(9)) == number[9]

    fun valid(first9: String): String = first9 + checkDigitOf(first9)

    /** [prefix] + 무작위 숫자 + 검증번호(독립 random은 앞 9자리뿐). */
    fun random(prefix: String = ""): String {
        require(prefix.length < 9 && prefix.all { it in '0'..'9' }) { "prefix must be < 9 ASCII digits" }
        return valid(prefix + (1..9 - prefix.length).joinToString("") { random.nextInt(10).toString() })
    }
}
