import { describe, expect, it, vi } from 'vitest'
import { render, screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { readFileSync } from 'node:fs'
import { BusinessesScreen } from './BusinessesScreen'
import type { BusinessDetail } from '../api/adminApi'
import { createScreenMemory } from '../lib/screenMemory'
import { fakeApi, storageIsEmpty } from '../test/fakeApi'
import { bizId, individualRegisteredDetail, jointRegisteredDetail, listItemOf, maskedListItemOf } from '../test/businessFixtures'

/**
 * ADMIN-BIZ-UI-FB-001 B3 T3-12(명세 §3.3·§3.6 — D-GOV-028 ①, 명시 Demo fixture·운영값 아님): 사업자 목록 대표자 칸은 ADMIN이 투영한 `representativeName`을 그대로 그리고
 * (원문 역할 = 원문, 그 밖 = 가린 값), 문구는 그대로("홍길동 외 N명"). `representativeNameView`로 표시 종류를 칸에 남긴다(가린 값은 안내 title). 원문은 App 메모리 목록에만 —
 * URL·localStorage·sessionStorage에 없다. 다시 읽기 감사 단위 주석(:201)은 B3 결정으로 바뀌었다.
 */
const user = userEvent.setup({ delay: null })
const rows = () => within(screen.getByRole('table', { name: '사업자 목록' })).getAllByRole('row').slice(1)
const representativeCell = (row: HTMLElement) => within(row).getAllByRole('cell')[2]!

function renderScreen(details: BusinessDetail[], view: 'RAW' | 'MASKED', next: string | null = null) {
  const item = view === 'RAW' ? listItemOf : maskedListItemOf
  const searchBusinesses = vi.fn()
    .mockResolvedValueOnce({ items: details.map((d) => item(d)), next })
    .mockResolvedValue({ items: [item(individualRegisteredDetail(9))], next: null })
  const api = fakeApi({ searchBusinesses })
  render(<BusinessesScreen api={api} memory={createScreenMemory()} canEdit onContinue={vi.fn()} handoffState={() => 'empty'} newSubmissionId={() => '0'.repeat(32)} />)
  return { searchBusinesses }
}
const JOINT = { ...jointRegisteredDetail(4), business: { ...jointRegisteredDetail(4).business, businessName: '공동 사업자' } }

describe('ADMIN-BIZ-UI-FB-001 B3 목록 대표자 원문 (T3-12)', () => {
  it('RAW: 원문 + "외 N명", 칸에 view RAW, 안내 title 없음; "더 보기" 뒤에도 원문은 URL·저장소에 없다', async () => {
    renderScreen([individualRegisteredDetail(1), JOINT], 'RAW', bizId(4))
    await vi.waitFor(() => expect(rows()).toHaveLength(2))
    expect(representativeCell(rows()[0]!)).toHaveTextContent(/^홍길동$/)
    expect(representativeCell(rows()[1]!)).toHaveTextContent(/^홍길동 외 1명$/)
    const marked = representativeCell(rows()[0]!).querySelector('[data-name-view]')!
    expect(marked.getAttribute('data-name-view')).toBe('RAW')
    expect(marked.getAttribute('title')).toBeNull()
    await user.click(screen.getByRole('button', { name: '더 보기' }))
    await vi.waitFor(() => expect(rows()).toHaveLength(3))
    expect(decodeURIComponent(window.location.href)).not.toContain('홍길동')
    expect(storageIsEmpty()).toBe(true)
    for (const store of [localStorage, sessionStorage]) {
      for (let i = 0; i < store.length; i += 1) expect(store.getItem(store.key(i)!) ?? '').not.toContain('홍길동')
    }
  })

  it('MASKED: ADMIN이 가린 값을 그대로("홍** 외 1명" — 화면이 다시 가리거나 풀지 않는다), view MASKED + 안내 title', async () => {
    renderScreen([individualRegisteredDetail(1), JOINT], 'MASKED')
    await vi.waitFor(() => expect(rows()).toHaveLength(2))
    expect(representativeCell(rows()[0]!)).toHaveTextContent(/^홍\*\*$/)
    expect(representativeCell(rows()[1]!)).toHaveTextContent(/^홍\*\* 외 1명$/)
    const marked = representativeCell(rows()[1]!).querySelector('[data-name-view]')!
    expect(marked.getAttribute('data-name-view')).toBe('MASKED')
    expect(marked.getAttribute('title')).toBe('권한에 따라 가린 이름')
    expect(screen.queryByText(/홍길동/)).toBeNull()
  })

  it('대표자 없음(null) → "미입력"', async () => {
    const draft = { ...individualRegisteredDetail(2), representatives: [] }
    renderScreen([draft], 'RAW')
    await vi.waitFor(() => expect(rows()).toHaveLength(1))
    expect(representativeCell(rows()[0]!)).toHaveTextContent(/^미입력$/)
  })

  it(':201 주석 — 다시 읽기 감사 단위는 B3 결정(쪽마다 API 1회 = 감사 1행)', () => {
    const source = readFileSync('src/screens/BusinessesScreen.tsx', 'utf8') // Vitest 작업 디렉터리 = frontend/
    expect(source).not.toContain('감사 단위(쪽마다/한 번)는 B3')
    expect(source).toContain('ADMIN-BIZ-UI-FB-001 B3')
    expect(source).toContain('쪽마다 API 1회 = 목록 조회 감사 1행')
  })
})
