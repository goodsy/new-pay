// @vitest-environment node
import { describe, expect, it } from 'vitest'
import { EXPORT_REASON_MAX, exportReasonError, exportReasonLength } from './businessExport'

/**
 * BIZ-GUIDE-ALIGN-001 S4-4 T4-18(사유 화면 검사 — 제안 BR-BIZ-465): ADMIN `BusinessExportReasonRule`과 같은 판정 순서·벡터(서버 `BusinessExportServiceSpec` T4-10 벡터 복제).
 * 앞뒤 U+0020만 제거 → 비었거나 공백 문자만(U+00A0·U+2000..U+200A·U+2028/2029·U+202F·U+205F·U+3000·U+1680, U+200B·U+FEFF) REQUIRED → 제어문자(U+0000..U+001F·U+007F)·짝 없는 서로게이트 FORMAT
 * → 200 code point 초과 TOO_LONG. 화면 검사는 안내일 뿐이고 판정은 서버가 다시 한다.
 */
describe('exportReasonError (BR-BIZ-465 화면 복제)', () => {
  it('REQUIRED: empty, U+0020 only, and whitespace-only values (NBSP, U+2000..U+200B, U+3000, U+FEFF, mixed)', () => {
    for (const v of ['', ' ', '   ', '\u00A0', '\u2000', '\u2005', '\u200A', '\u200B', '\u3000', '\uFEFF', ' \u00A0\u3000 \uFEFF', '\u2028', '\u202F', '\u1680']) {
      expect(exportReasonError(v), JSON.stringify(v)).toBe('REQUIRED')
    }
  })

  it('FORMAT: newline / tab / other control chars (even alone or with spaces), DEL, unpaired surrogates', () => {
    for (const v of ['\n', ' \n ', '정산 확인\n', '정산\t확인', '\r', '\u0000', '\u001F', '확인\u007F', '\uD800', '확인\uDC00', '\uDBFF가']) {
      expect(exportReasonError(v), JSON.stringify(v)).toBe('FORMAT')
    }
  })

  it('TOO_LONG: more than 200 code points after trimming U+0020 (FORMAT is checked first); 200 code points incl. 4-byte chars pass', () => {
    expect(EXPORT_REASON_MAX).toBe(200)
    expect(exportReasonError('가'.repeat(200))).toBeNull()
    expect(exportReasonError(`  ${'가'.repeat(200)}  `)).toBeNull()
    expect(exportReasonError('가'.repeat(201))).toBe('TOO_LONG')
    expect(exportReasonError('😀'.repeat(200))).toBeNull()
    expect(exportReasonError('😀'.repeat(201))).toBe('TOO_LONG')
    expect(exportReasonError(`${'가'.repeat(201)}\n`)).toBe('FORMAT')
  })

  it('valid: ordinary text, inner spaces, NBSP inside text, U+0085 (not a server control char)', () => {
    for (const v of ['월말 정산 확인', ' 감사 대응 ', 'A\u00A0B', '\u0085']) expect(exportReasonError(v), JSON.stringify(v)).toBeNull()
  })

  it('length counter = code points after trimming U+0020 only', () => {
    expect(exportReasonLength('  가나  ')).toBe(2)
    expect(exportReasonLength('😀😀')).toBe(2)
    expect(exportReasonLength('\u00A0가')).toBe(2)
  })
})
