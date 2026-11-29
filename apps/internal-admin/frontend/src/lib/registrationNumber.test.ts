// @vitest-environment node
import { describe, expect, it } from 'vitest'
import {
  caretAfterDigits, digitsOf, displayRegistrationNumber, formatRegistrationNumber, hasValidCheckDigit, isNewRegistrationNumber, isRegistrationNumber,
  newRegistrationNumberMessage, REGISTRATION_NUMBER_CHECK_DIGIT_MESSAGE, REGISTRATION_NUMBER_FORMAT_MESSAGE,
} from './registrationNumber'
import { SERIALIZED_SHA256, serialized, VECTORS } from '../test/registrationNumber.vectors'

/** ADMIN-UI-MERCHANT-002(D-ADMIN-UI-004): 하이픈은 화면 표시에만 — 상태·서버 값은 숫자 10자리 그대로. */
describe('registrationNumber (display-only hyphens 000-00-00000)', () => {
  it('formats progressively: the hyphen appears only when the next group starts', () => {
    expect(formatRegistrationNumber('')).toBe('')
    expect(formatRegistrationNumber('778')).toBe('778')
    expect(formatRegistrationNumber('7781')).toBe('778-1')
    expect(formatRegistrationNumber('77812')).toBe('778-12')
    expect(formatRegistrationNumber('778123')).toBe('778-12-3')
    expect(formatRegistrationNumber('7781234566')).toBe('778-12-34566')
  })

  it('keeps ASCII digits only and never truncates an over-long input down to a valid 10 digits', () => {
    expect(digitsOf('778-12-34566')).toBe('7781234566')
    expect(digitsOf(' 778 12 34566 ')).toBe('7781234566')
    // 전각 숫자·문자는 숫자로 바꾸지 않는다(버린다).
    expect(digitsOf('７78ab1')).toBe('781')
    // 11자리 이상은 11자리로 남겨 형식 오류가 되게 한다 — 붙여넣은 잘못된 번호가 10자리로 잘려 맞는 번호처럼 보내지지 않게.
    expect(digitsOf('778123456012345')).toBe('77812345601')
    expect(isRegistrationNumber(digitsOf('778123456012345'))).toBe(false)
    expect(formatRegistrationNumber('77812345601')).toBe('778-12-345601')
  })

  it('validates exactly 10 ASCII digits (the server format, unchanged)', () => {
    expect(isRegistrationNumber('7781234566')).toBe(true)
    expect(isRegistrationNumber('778-12-34566')).toBe(false)
    expect(isRegistrationNumber('778123456')).toBe(false)
  })

  it('caretAfterDigits places the caret right after the n-th digit of the formatted text', () => {
    expect(caretAfterDigits('778-12-34566', 0)).toBe(0)
    expect(caretAfterDigits('778-12-34566', 3)).toBe(3)
    expect(caretAfterDigits('778-12-34566', 4)).toBe(5)
    expect(caretAfterDigits('778-12-34566', 5)).toBe(6)
    expect(caretAfterDigits('778-12-34566', 6)).toBe(8)
    expect(caretAfterDigits('778-12-34566', 10)).toBe(12)
  })
})

/** BRN-UNMASK-001 T-F1(D-BIZ-007·D-PII-001 ①): 조회 응답 원문 10자리 → 하이픈 표시(3-2-5). 명시 Demo 값(실제 번호 아님). */
describe('displayRegistrationNumber', () => {
  it('shows the 10 raw digits of a response as 3-2-5 with hyphens', () => {
    expect(displayRegistrationNumber('1234567891')).toBe('123-45-67891')
    expect(displayRegistrationNumber('7780000006')).toBe('778-00-00006')
  })

  it('leaves anything that is not exactly 10 ASCII digits as it is (display only — ADMIN validates the response shape)', () => {
    for (const value of ['123*******', '123-45-67891', '123456789', '12345678901', '', '１２３４５６７８９０']) {
      expect(displayRegistrationNumber(value)).toBe(value)
    }
  })
})

/** BIZ-GUIDE-ALIGN-001 T1-09·T1-14·T1-17 화면분(§3.2·§3.4 — D-GOV-030 ⑩, 제안 BR-BIZ-441·455). */
describe('check digit (new input only)', () => {
  async function sha256(text: string): Promise<string> {
    const digest = await globalThis.crypto.subtle.digest('SHA-256', new TextEncoder().encode(text))
    return [...new Uint8Array(digest)].map((b) => b.toString(16).padStart(2, '0')).join('')
  }

  it('T1-09: every replicated vector judges as listed and the list hashes to the constant shared with MASTER and ADMIN', async () => {
    for (const [valid, number] of VECTORS) {
      expect(hasValidCheckDigit(number), number).toBe(valid)
      expect(isNewRegistrationNumber(number), number).toBe(valid)
    }
    expect(serialized().endsWith('\n')).toBe(false)
    expect(await sha256(serialized())).toBe(SERIALIZED_SHA256)
  })

  it('a non-10-digit value is never a new number', () => {
    for (const value of ['', '123456789', '12345678911', '123-45-67891', '１２３４５６７８９１']) expect(isNewRegistrationNumber(value)).toBe(false)
  })

  it('BR-BIZ-455: format checks and display stay format-only — a stored checksum-mismatch number is still shown with hyphens', () => {
    expect(isRegistrationNumber('1234567890')).toBe(true)
    expect(displayRegistrationNumber('1234567890')).toBe('123-45-67890')
    expect(displayRegistrationNumber('9999999999')).toBe('999-99-99999')
  })

  it('message: not 10 digits → the format message; 10 digits → the check-digit message (no "valid"/"confirmed" wording)', () => {
    expect(newRegistrationNumberMessage('123456789')).toBe(REGISTRATION_NUMBER_FORMAT_MESSAGE)
    expect(newRegistrationNumberMessage('1234567890')).toBe(REGISTRATION_NUMBER_CHECK_DIGIT_MESSAGE)
    expect(REGISTRATION_NUMBER_FORMAT_MESSAGE).toBe('사업자등록번호는 숫자 10자리입니다.')
    expect(REGISTRATION_NUMBER_CHECK_DIGIT_MESSAGE).toBe('사업자등록번호의 검증번호가 맞지 않습니다. 번호를 다시 확인하세요.')
    for (const word of ['유효', '확인됨', '확인되었']) expect(REGISTRATION_NUMBER_CHECK_DIGIT_MESSAGE).not.toContain(word)
  })
})
