import { describe, expect, it } from 'vitest'
import { QUICK_DATE_RANGES, quickDateRange } from './quickDateRange'

/**
 * 목록 조회 기간 빠른 선택(사용자 요청 2026-11-30 — 사업자 조회 '조회 기간'): 끝 = 오늘(KST `yyyy-MM-dd`), 시작 = 끝을 포함해 그 기간만큼(오늘 − 기간 + 1일).
 * 달 단위는 같은 날짜가 없는 달이면 그 달 말일로 맞춘 뒤 +1일. '전체'는 기간 없음(빈 칸).
 */
describe('quickDateRange', () => {
  it('chip order and labels: 오늘 / 7일 / 1개월 / 3개월 / 전체', () => {
    expect(QUICK_DATE_RANGES.map((r) => r.label)).toEqual(['오늘', '7일', '1개월', '3개월', '전체'])
  })

  it('ranges end today and include today', () => {
    const today = '2026-11-30'
    expect(quickDateRange('TODAY', today)).toEqual({ from: '2026-11-30', to: '2026-11-30' })
    expect(quickDateRange('DAYS_7', today)).toEqual({ from: '2026-11-24', to: '2026-11-30' })
    expect(quickDateRange('MONTHS_1', today)).toEqual({ from: '2026-10-31', to: '2026-11-30' })
    expect(quickDateRange('MONTHS_3', today)).toEqual({ from: '2026-08-31', to: '2026-11-30' })
    expect(quickDateRange('ALL', today)).toEqual({ from: '', to: '' })
  })

  it('month arithmetic clamps to month end and crosses years', () => {
    expect(quickDateRange('MONTHS_1', '2026-03-31')).toEqual({ from: '2026-03-01', to: '2026-03-31' })
    expect(quickDateRange('MONTHS_1', '2028-03-30')).toEqual({ from: '2028-03-01', to: '2028-03-30' })
    expect(quickDateRange('MONTHS_3', '2026-01-15')).toEqual({ from: '2025-10-16', to: '2026-01-15' })
    expect(quickDateRange('DAYS_7', '2026-01-03')).toEqual({ from: '2025-12-28', to: '2026-01-03' })
  })
})
