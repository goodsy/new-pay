/**
 * 사업자등록번호 검증번호 판정 복제 벡터(BIZ-GUIDE-ALIGN-001 §3.2·T1-09 — MASTER·ADMIN `RegistrationNumberChecksumVectors`와 **같은 순서·같은 내용**의 복제 목록).
 * 직렬화(`valid|<번호>`/`invalid|<번호>`, 목록 순서, `\n` 이음, 끝 줄바꿈 없음, UTF-8) → SHA-256 소문자 16진 = [SERIALIZED_SHA256](세 시험이 같은 상수 — 한쪽만 바꾸면 RED).
 * 시험 전용 데이터(src/test — 리뷰 NIT-3, 무효 벡터는 의도된 Invalid Fixture — 체크섬 거절 벡터). 화면 코드에서 가져다 쓰지 않는다.
 */
export const SERIALIZED_SHA256 = '2193eb32eb2d617f737aa3c1b174819e46e37eca63d5d2b25fa758ea95c8484f'

export const VECTORS: ReadonlyArray<readonly [boolean, string]> = [
  [true, '0000000000'], [true, '1234567891'], [true, '7781234566'], [true, '7781234571'], [true, '9120000004'], [true, '7319024863'],
  [true, '0000000091'], [true, '2208111191'], [true, '9999999982'],
  [false, '1234567890'], [false, '7781234560'], [false, '7781234567'], [false, '0000000001'], [false, '0000000090'], [false, '2208111190'],
  [false, '9999999999'],
]

export const serialized = () => VECTORS.map(([valid, number]) => `${valid ? 'valid' : 'invalid'}|${number}`).join('\n')
