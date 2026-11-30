/**
 * 목록 조회 기간 빠른 선택(사용자 요청 2026-11-30 — 사업자 조회 '조회 기간'). 날짜는 KST 달력일 `yyyy-MM-dd`(오늘은 호출자가 [kstDate]로 준다).
 * 끝 = 오늘, 시작 = 끝을 포함해 그 기간만큼(오늘 − 기간 + 1일 — 거래 조회 기본 7일(오늘 − 6일)과 같은 규칙). 달 단위는 같은 날짜가 없으면 그 달 말일에 맞춘 뒤 +1일.
 * '전체'는 기간 없음(빈 칸 — 검색 본문에서 키 생략). 조회 조건 편의 기능일 뿐 업무 판정 없음.
 */
export type QuickDateRangeKind = 'TODAY' | 'DAYS_7' | 'MONTHS_1' | 'MONTHS_3' | 'ALL'

export const QUICK_DATE_RANGES: readonly { kind: QuickDateRangeKind; label: string }[] = [
  { kind: 'TODAY', label: '오늘' },
  { kind: 'DAYS_7', label: '7일' },
  { kind: 'MONTHS_1', label: '1개월' },
  { kind: 'MONTHS_3', label: '3개월' },
  { kind: 'ALL', label: '전체' },
]

const DAY_MS = 24 * 60 * 60 * 1000
const utc = (date: string) => Date.parse(`${date}T00:00:00.000Z`)
const iso = (ms: number) => new Date(ms).toISOString().slice(0, 10)

/** [today]에서 [months]달 전 같은 날(없으면 그 달 말일). */
function monthsBefore(today: string, months: number): string {
  const [y, m, d] = today.split('-').map(Number) as [number, number, number]
  const first = new Date(Date.UTC(y, m - 1 - months, 1))
  const lastDay = new Date(Date.UTC(first.getUTCFullYear(), first.getUTCMonth() + 1, 0)).getUTCDate()
  return iso(Date.UTC(first.getUTCFullYear(), first.getUTCMonth(), Math.min(d, lastDay)))
}

export function quickDateRange(kind: QuickDateRangeKind, today: string): { from: string; to: string } {
  switch (kind) {
    case 'ALL': return { from: '', to: '' }
    case 'TODAY': return { from: today, to: today }
    case 'DAYS_7': return { from: iso(utc(today) - 6 * DAY_MS), to: today }
    case 'MONTHS_1': return { from: iso(utc(monthsBefore(today, 1)) + DAY_MS), to: today }
    case 'MONTHS_3': return { from: iso(utc(monthsBefore(today, 3)) + DAY_MS), to: today }
  }
}
