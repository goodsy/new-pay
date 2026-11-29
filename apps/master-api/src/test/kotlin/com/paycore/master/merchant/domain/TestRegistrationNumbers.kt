package com.paycore.master.merchant.domain

import java.security.SecureRandom

/**
 * BIZ-GUIDE-ALIGN-001 §3.6·§8.5 사업자등록번호 Named Test Fixture(src/test 전용). 시험 번호는 검증번호(체크섬)가 맞는 값만 쓴다(D-GOV-030 ⑩ · BR-BIZ-431 — 진위 확인 아님).
 * 검증번호 계산은 production 구현과 **독립된** 시험 측 계산이다(국세청 검증식: d1..d9 × `1,3,7,1,3,7,1,3,5` 합 + ⌊d9×5/10⌋ = S, d10 = (10 − S mod 10) mod 10).
 *
 * S1-1 교체표(앞 9자리 유지·검증번호만 수정, 같은 묶음에서 충돌하면 9번째 자리를 바꿔 다시 계산 — 서로 다른 번호는 서로 다른 유효 번호로):
 * `1234567890→1234567891`, `7781234560→7781234566`, `7781234567→7781234571`(7781234566과 충돌 회피), `9120000001→9120000004`, `9120000002→9120000019`(충돌 회피),
 * `7780000001→7780000006`, `7319024865→7319024863`(캔어리), `9988776655→9988776659`(캔어리), `9081726354→9081726357`, `9999999999→9999999997`(저장 행 시험),
 * `0000000001→0000000015`(Demo seed `0000000000`과 충돌 회피).
 *
 * 교체하지 않은 의도된 무효 번호(Invalid Fixture — §2.6): 배포 전 저장된 요청 지문 벡터(`BusinessCommandFingerprintGoldenSpec`·`AdminRequestFingerprintSpec`의 `1234567890`),
 * 응답 모양 골든 파일(v2·v3 — 바이트 불변)에 고정된 저장 번호(`9999999999`·`7780000001`). 무효 번호를 새로 쓸 때는 아래 `LEGACY_CHECKSUM_INVALID_*` 상수만 쓴다.
 */
object TestRegistrationNumbers {
    private val random = SecureRandom()
    private val WEIGHTS = intArrayOf(1, 3, 7, 1, 3, 7, 1, 3, 5)

    /** 개인 사업자 기본 시험 번호(교체표 `1234567890` 대체). */
    const val VALID_INDIVIDUAL = "1234567891"

    /** 다른 사업자용 유효 번호(교체표 `7781234560` 대체). */
    const val VALID_OTHER = "7781234566"

    /** Demo seed 번호 — 가중합 0 → 검증번호 0(유효). */
    const val DEMO_SEED = "0000000000"

    /** 의도된 Invalid Fixture: 이미 저장된 기존 행(체크섬 불일치 — P-4 '저장된 번호 인정') 또는 체크섬 거절 벡터. 새 생성 경로 Fixture에 쓰지 않는다. */
    const val LEGACY_CHECKSUM_INVALID = "1234567890"

    /** 의도된 Invalid Fixture: 다른 기존 저장 행(체크섬 불일치). */
    const val LEGACY_CHECKSUM_INVALID_OTHER = "7781234560"

    /** 시험 측 검증번호 계산(앞 9자리 → 10번째 자리). */
    fun checkDigitOf(first9: String): Char {
        require(first9.length == 9 && first9.all { it in '0'..'9' }) { "need 9 ASCII digits" }
        val d = first9.map { it - '0' }
        val sum = d.indices.sumOf { d[it] * WEIGHTS[it] } + d[8] * 5 / 10
        return '0' + (10 - sum % 10) % 10
    }

    /** 검증번호가 맞는지(시험 측 계산). */
    fun isChecksumValid(number: String): Boolean =
        number.length == 10 && number.all { it in '0'..'9' } && checkDigitOf(number.take(9)) == number[9]

    /** 앞 9자리에 검증번호를 붙인 유효 번호. */
    fun valid(first9: String): String = first9 + checkDigitOf(first9)

    /** 공유 DB에서 겹치지 않게 쓰는 무작위 유효 번호([prefix] + 무작위 숫자 + 검증번호 — 독립 random은 앞 9자리뿐, 검증번호는 그 값에서 계산). */
    fun random(prefix: String = ""): String {
        require(prefix.length < 9 && prefix.all { it in '0'..'9' }) { "prefix must be < 9 ASCII digits" }
        return valid(prefix + (1..9 - prefix.length).joinToString("") { random.nextInt(10).toString() })
    }

    /**
     * 의도된 Invalid Fixture: 공유 DB에서 겹치지 않는 **검증번호 불일치** 번호(체크섬 규칙 전에 저장된 기존 행 흉내 — SQL로만 넣는다, 생성 경로에 쓰지 않는다).
     * 유효 번호의 마지막 자리를 하나 바꾼다(검증번호는 하나뿐이라 다른 값은 모두 불일치).
     */
    fun randomChecksumInvalid(prefix: String = ""): String = random(prefix).let { it.dropLast(1) + ('0' + (it.last() - '0' + 1) % 10) }
}
