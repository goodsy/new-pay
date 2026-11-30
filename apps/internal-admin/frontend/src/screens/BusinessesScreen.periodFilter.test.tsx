import { describe, expect, it, vi } from 'vitest'
import { render, screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { BusinessesScreen } from './BusinessesScreen'
import type { BusinessSearchInput, BusinessSearchPage } from '../api/adminApi'
import { createScreenMemory } from '../lib/screenMemory'
import { fakeApi, storageIsEmpty } from '../test/fakeApi'
import { individualRegisteredDetail, listItemOf } from '../test/businessFixtures'

/**
 * 사업자 조회 '조회 기간'(사용자 요청 2026-11-30 — 화면 캡처, 명시 Demo fixture):
 * - 기준 토글(최초 저장일 | 수정일 — D-GOV-008 ② 용어) 하나 + 시작~끝 한 줄 + 빠른 선택(오늘·7일·1개월·3개월·전체). 오늘 = KST `yyyy-MM-dd`.
 * - 한 번에 한 기준만 보낸다(createdFrom/createdTo 또는 updatedFrom/updatedTo). 기준을 바꾸면 넣은 기간이 새 기준으로 옮겨지고 옛 기준은 비운다.
 * - 번호 조회 입력 중에는 토글·날짜·빠른 선택 모두 비활성(기존 규칙). 초기화는 기준도 최초 저장일로 되돌린다.
 */
const user = userEvent.setup({ delay: null })
const TODAY = '2026-11-30'

function renderList() {
  const page: BusinessSearchPage = { items: [listItemOf(individualRegisteredDetail(1, '가 사업자'))], next: null }
  const api = fakeApi({ searchBusinesses: vi.fn(async () => page) })
  const view = render(
    <BusinessesScreen api={api} memory={createScreenMemory()} canEdit onContinue={vi.fn()} handoffState={() => 'empty'} todayKst={() => TODAY} />,
  )
  return { api, view }
}
const sent = (api: { searchBusinesses: unknown }) => vi.mocked(api.searchBusinesses as (i: BusinessSearchInput) => Promise<BusinessSearchPage>).mock.calls.map((c) => c[0])
const search = async () => user.click(screen.getByRole('button', { name: '검색' }))
const basis = () => within(screen.getByRole('group', { name: '기간 기준' }))
const quick = () => within(screen.getByRole('group', { name: '빠른 기간' }))

describe('사업자 조회 — 조회 기간(기준 토글 · 시작~끝 · 빠른 선택)', () => {
  it('one 조회 기간 field holds the basis toggle (최초 저장일 pressed by default), one start~end pair and the quick chips; no inline style', async () => {
    const { view } = renderList()
    await screen.findByRole('button', { name: '가 사업자 상세' })
    const period = screen.getByRole('group', { name: '조회 기간' })
    expect(period).toContainElement(screen.getByRole('group', { name: '기간 기준' }))
    expect(basis().getAllByRole('button').map((b) => b.textContent)).toEqual(['최초 저장일', '수정일'])
    expect(basis().getByRole('button', { name: '최초 저장일' })).toHaveAttribute('aria-pressed', 'true')
    expect(basis().getByRole('button', { name: '수정일' })).toHaveAttribute('aria-pressed', 'false')
    expect(period).toContainElement(screen.getByLabelText('최초 저장일 시작'))
    expect(period).toContainElement(screen.getByLabelText('최초 저장일 끝'))
    expect(screen.queryByLabelText('수정일 시작')).toBeNull()
    expect(screen.queryByLabelText('수정일 끝')).toBeNull()
    expect(quick().getAllByRole('button').map((b) => b.textContent)).toEqual(['오늘', '7일', '1개월', '3개월', '전체'])
    expect(view.container.querySelectorAll('[style]')).toHaveLength(0)
  })

  it('switching the basis moves the entered range to the other pair and clears the old one — only one pair is ever sent', async () => {
    const { api } = renderList()
    await screen.findByRole('button', { name: '가 사업자 상세' })
    await user.type(screen.getByLabelText('최초 저장일 시작'), '2026-11-01')
    await user.type(screen.getByLabelText('최초 저장일 끝'), '2026-11-20')
    await search()
    await vi.waitFor(() => expect(sent(api)).toHaveLength(2))
    expect(sent(api)[1]).toEqual({ createdFrom: '2026-11-01', createdTo: '2026-11-20' })

    await user.click(basis().getByRole('button', { name: '수정일' }))
    expect(basis().getByRole('button', { name: '수정일' })).toHaveAttribute('aria-pressed', 'true')
    expect(screen.getByLabelText('수정일 시작')).toHaveValue('2026-11-01')
    expect(screen.getByLabelText('수정일 끝')).toHaveValue('2026-11-20')
    expect(screen.queryByLabelText('최초 저장일 시작')).toBeNull()
    await search()
    await vi.waitFor(() => expect(sent(api)).toHaveLength(3))
    expect(sent(api)[2]).toEqual({ updatedFrom: '2026-11-01', updatedTo: '2026-11-20' })

    await user.click(basis().getByRole('button', { name: '최초 저장일' }))
    expect(screen.getByLabelText('최초 저장일 시작')).toHaveValue('2026-11-01')
    await search()
    await vi.waitFor(() => expect(sent(api)).toHaveLength(4))
    expect(sent(api)[3]).toEqual({ createdFrom: '2026-11-01', createdTo: '2026-11-20' })
    expect(storageIsEmpty()).toBe(true)
  })

  it('quick chips fill the active basis with a range ending today (KST); 전체 clears the range', async () => {
    const { api } = renderList()
    await screen.findByRole('button', { name: '가 사업자 상세' })
    await user.click(quick().getByRole('button', { name: '7일' }))
    expect(screen.getByLabelText('최초 저장일 시작')).toHaveValue('2026-11-24')
    expect(screen.getByLabelText('최초 저장일 끝')).toHaveValue(TODAY)
    await search()
    await vi.waitFor(() => expect(sent(api)).toHaveLength(2))
    expect(sent(api)[1]).toEqual({ createdFrom: '2026-11-24', createdTo: TODAY })

    await user.click(basis().getByRole('button', { name: '수정일' }))
    await user.click(quick().getByRole('button', { name: '오늘' }))
    await search()
    await vi.waitFor(() => expect(sent(api)).toHaveLength(3))
    expect(sent(api)[2]).toEqual({ updatedFrom: TODAY, updatedTo: TODAY })

    await user.click(quick().getByRole('button', { name: '1개월' }))
    expect(screen.getByLabelText('수정일 시작')).toHaveValue('2026-10-31')
    await user.click(quick().getByRole('button', { name: '3개월' }))
    expect(screen.getByLabelText('수정일 시작')).toHaveValue('2026-08-31')

    await user.click(quick().getByRole('button', { name: '전체' }))
    expect(screen.getByLabelText('수정일 시작')).toHaveValue('')
    expect(screen.getByLabelText('수정일 끝')).toHaveValue('')
    await search()
    await vi.waitFor(() => expect(sent(api)).toHaveLength(4))
    expect(sent(api)[3]).toEqual({})
  })

  it('a registration number in the search box disables the basis toggle, both dates and every quick chip (existing rule)', async () => {
    renderList()
    await screen.findByRole('button', { name: '가 사업자 상세' })
    await user.type(screen.getByLabelText('사업자등록번호'), '1')
    for (const b of basis().getAllByRole('button')) expect(b).toBeDisabled()
    for (const b of quick().getAllByRole('button')) expect(b).toBeDisabled()
    expect(screen.getByLabelText('최초 저장일 시작')).toBeDisabled()
    expect(screen.getByLabelText('최초 저장일 끝')).toBeDisabled()
  })

  it('초기화 empties the range and returns the basis to 최초 저장일 (no server call)', async () => {
    const { api } = renderList()
    await screen.findByRole('button', { name: '가 사업자 상세' })
    await user.click(basis().getByRole('button', { name: '수정일' }))
    await user.type(screen.getByLabelText('수정일 시작'), '2026-11-01')
    const before = sent(api).length
    await user.click(screen.getByRole('button', { name: '초기화' }))
    expect(basis().getByRole('button', { name: '최초 저장일' })).toHaveAttribute('aria-pressed', 'true')
    expect(screen.getByLabelText('최초 저장일 시작')).toHaveValue('')
    expect(sent(api)).toHaveLength(before)
  })

  it('footer buttons keep their names (초기화 · 검색) and carry decorative icons only', async () => {
    renderList()
    await screen.findByRole('button', { name: '가 사업자 상세' })
    const form = screen.getByRole('form', { name: '사업자 검색' })
    for (const name of ['초기화', '검색']) {
      const button = within(form).getByRole('button', { name })
      const icon = button.querySelector('svg')
      expect(icon).not.toBeNull()
      expect(icon).toHaveAttribute('aria-hidden', 'true')
    }
  })
})

/** 사용자 요청 2026-11-30(같은 화면 추가): 결과 표 사업자등록번호(000-00-00000)가 칸이 좁아 줄바꿈되지 않게 — 줄바꿈 금지·고정폭 숫자. */
describe('사업자 조회 — 결과 표 사업자등록번호 칸', () => {
  it('the formatted registration number cell never wraps (whitespace-nowrap, tabular figures)', async () => {
    renderList()
    const row = (await screen.findByRole('button', { name: '가 사업자 상세' })).closest('tr')!
    const cell = row.querySelector('td')!
    expect(cell.textContent).toMatch(/^\d{3}-\d{2}-\d{5}$/)
    expect(cell).toHaveClass('whitespace-nowrap')
    expect(cell).toHaveClass('tabular-nums')
  })
})
