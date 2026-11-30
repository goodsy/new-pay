import { describe, expect, it, vi } from 'vitest'
import { render, screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { BusinessesScreen, BUSINESS_SORT_OPTIONS, CONTRACT_STATUS_FILTER_OPTIONS, LIST_RESTARTED, RESELECT_SALES_MANAGER } from './BusinessesScreen'
import type { BusinessSearchInput, BusinessSearchPage } from '../api/adminApi'
import { createScreenMemory } from '../lib/screenMemory'
import { domOccurrences } from '../test/domScan'
import { apiError, fakeApi, storageIsEmpty } from '../test/fakeApi'
import { individualRegisteredDetail, listItemOf } from '../test/businessFixtures'

/**
 * BIZ-GUIDE-ALIGN-001 S2-3 **T2-12·T2-13**(명세 rev 0.2a §4.1·§4.2·§4.3·§4.7 — D-GOV-030 ⑫, 명시 Demo fixture):
 * - 정렬 선택 6가지(기본 = 최초 저장일 최신순 — 본문 생략, 제안 BR-BIZ-445), 바꾸면 첫 쪽 새 검색, '더 보기'는 같은 정렬·조건 + MASTER 값 커서.
 * - 새 조건 3종(수정일 기간·계약 상태·영업 담당자 — 내 담당 'MINE' / 후보 불투명 참조), 빈 조건은 키 생략, 번호 조회 입력 중 비활성, URL·저장소에 커서·조건 없음.
 * - '더 보기' 400 → 같은 조건·정렬로 첫 쪽 다시 읽기 1회 + 안내. 영업 담당자를 골랐으면 후보를 다시 받아 **표시명이 정확히 같은 후보가 1명일 때만** 다시 고르고, 0명·동명이인이면 '전체' + 재선택 안내.
 *   다시 읽기도 400이면 기존 오류 문구(되풀이 없음).
 */
const user = userEvent.setup({ delay: null })
const cursor = (n: number) => `biz_${String(n).padStart(26, '0')}.1.C.D.MTc5MTUxMTIwMDAwMA`

function renderList(overrides: Parameters<typeof fakeApi>[0] = {}, canEdit = true) {
  const pages: BusinessSearchPage[] = [
    { items: [listItemOf(individualRegisteredDetail(1, '가 사업자'))], next: cursor(1) },
    { items: [listItemOf(individualRegisteredDetail(2, '나 사업자'))], next: null },
  ]
  const searchBusinesses = vi.fn(async (input: BusinessSearchInput) => (input.after ? pages[1]! : pages[0]!))
  const api = fakeApi({ searchBusinesses, ...overrides })
  const view = render(<BusinessesScreen api={api} memory={createScreenMemory()} canEdit={canEdit} onContinue={vi.fn()} handoffState={() => 'empty'} />)
  return { api, view, searchBusinesses: api.searchBusinesses as typeof searchBusinesses }
}
const sent = (api: { searchBusinesses: unknown }) => vi.mocked(api.searchBusinesses as (i: BusinessSearchInput) => Promise<BusinessSearchPage>).mock.calls.map((c) => c[0])

describe('BIZ-GUIDE-ALIGN-001 S2-3 — 정렬(§4.1)', () => {
  it('six sort choices; the default sends no sort keys; changing it runs a new first-page search; 더 보기 keeps sort + filters and sends the MASTER cursor', async () => {
    const { api } = renderList()
    await screen.findByRole('button', { name: '가 사업자 상세' })
    const select = screen.getByRole('combobox', { name: '정렬' })
    expect(within(select).getAllByRole('option').map((o) => o.textContent)).toEqual([
      '최초 저장일 최신순', '최초 저장일 오래된순', '수정일 최신순', '수정일 오래된순', '상호 오름차순', '상호 내림차순',
    ])
    expect(BUSINESS_SORT_OPTIONS).toHaveLength(6)
    expect(sent(api)).toEqual([{}])
    await user.selectOptions(select, '상호 내림차순')
    await vi.waitFor(() => expect(sent(api)).toHaveLength(2))
    expect(sent(api)[1]).toEqual({ sort: 'DISPLAY_NAME', direction: 'DESC' })
    await user.click(await screen.findByRole('button', { name: '더 보기' }))
    await screen.findByRole('button', { name: '나 사업자 상세' })
    expect(sent(api)[2]).toEqual({ sort: 'DISPLAY_NAME', direction: 'DESC', after: cursor(1) })
    // 기본으로 되돌리면 정렬 키를 생략한다.
    await user.selectOptions(select, '최초 저장일 최신순')
    await vi.waitFor(() => expect(sent(api)).toHaveLength(4))
    expect(sent(api)[3]).toEqual({})
    expect(storageIsEmpty()).toBe(true)
    expect(window.location.href).not.toContain('MTc5')
  })
})

describe('BIZ-GUIDE-ALIGN-001 S2-3 — 새 검색 조건(§4.3·§4.7)', () => {
  it('수정일·계약 상태·영업 담당자: values go into the body (empty ones omitted); 내 담당 = MINE; a candidate = its opaque ref (no account key); candidates load once on first open (OPERATOR)', async () => {
    const listSalesManagers = vi.fn(async () => ({ items: [{ ref: 'smg_AAAAAAAAAAAAAAAAAAAAAA', displayName: '영업 김', self: false }], truncated: false }))
    const { api, view } = renderList({ listSalesManagers })
    await screen.findByRole('button', { name: '가 사업자 상세' })
    const contract = screen.getByRole('combobox', { name: '계약 상태' })
    expect(within(contract).getAllByRole('option').map((o) => o.textContent)).toEqual([
      '전체', '없음', '상담 중', '계약서 접수', '계약 완료', '계약 불가', '효력 전', '유효', '정지', '해지', '만료',
    ])
    expect(CONTRACT_STATUS_FILTER_OPTIONS.map((o) => o.value)).toEqual([
      'NONE', 'INTAKE_CONSULTING', 'INTAKE_DOCUMENT_RECEIVED', 'INTAKE_COMPLETED', 'INTAKE_REJECTED', 'CONTRACT_NOT_YET_EFFECTIVE', 'CONTRACT_ACTIVE', 'CONTRACT_SUSPENDED',
      'CONTRACT_TERMINATED', 'CONTRACT_EXPIRED',
    ])
    await user.selectOptions(contract, '유효')
    // 기대값 변경(사용자 요청 2026-11-30 — '조회 기간' 기준 토글): 수정일 기간은 기준을 '수정일'로 고른 뒤 넣는다(보내는 본문 기대값은 그대로).
    await user.click(within(screen.getByRole('group', { name: '기간 기준' })).getByRole('button', { name: '수정일' }))
    const from = screen.getByLabelText('수정일 시작')
    await user.type(from, '2026-11-01')
    const manager = screen.getByRole('combobox', { name: '영업 담당자' })
    expect(listSalesManagers).not.toHaveBeenCalled()
    await user.selectOptions(manager, '내 담당')
    await user.click(screen.getByRole('button', { name: '검색' }))
    await vi.waitFor(() => expect(sent(api)).toHaveLength(2))
    expect(sent(api)[1]).toEqual({ updatedFrom: '2026-11-01', contractStatus: 'CONTRACT_ACTIVE', salesManager: 'MINE' })
    expect(listSalesManagers).toHaveBeenCalledTimes(1)
    expect(listSalesManagers).toHaveBeenCalledWith('LIST_FILTER')
    await user.selectOptions(manager, '영업 김')
    await user.click(screen.getByRole('button', { name: '검색' }))
    await vi.waitFor(() => expect(sent(api)).toHaveLength(3))
    expect(sent(api)[2]).toEqual({ updatedFrom: '2026-11-01', contractStatus: 'CONTRACT_ACTIVE', salesManager: 'smg_AAAAAAAAAAAAAAAAAAAAAA' })
    expect(listSalesManagers).toHaveBeenCalledTimes(1)
    expect(domOccurrences(view.container, 'adm_')).toEqual([])
    expect(storageIsEmpty()).toBe(true)
  })

  it('a registration number in the search box disables the new conditions and the sort (existing rule)', async () => {
    renderList({}, false)
    await screen.findByRole('button', { name: '가 사업자 상세' })
    await user.type(screen.getByLabelText('사업자등록번호'), '1')
    for (const name of ['계약 상태', '영업 담당자', '정렬']) expect(screen.getByRole('combobox', { name })).toBeDisabled()
    // 기대값 변경(사용자 요청 2026-11-30 — '조회 기간' 기준 토글): 수정일 기간 칸은 기준 '수정일'일 때만 그려지므로 기준을 먼저 고르고 번호를 넣는다. 토글도 막힌다.
    expect(screen.getByLabelText('최초 저장일 시작')).toBeDisabled()
    expect(within(screen.getByRole('group', { name: '기간 기준' })).getByRole('button', { name: '수정일' })).toBeDisabled()
    await user.clear(screen.getByLabelText('사업자등록번호'))
    await user.click(within(screen.getByRole('group', { name: '기간 기준' })).getByRole('button', { name: '수정일' }))
    await user.type(screen.getByLabelText('사업자등록번호'), '1')
    expect(screen.getByLabelText('수정일 시작')).toBeDisabled()
    expect(screen.getByLabelText('수정일 끝')).toBeDisabled()
  })

  it('S3-3 (D-GOV-032) APPROVER loads the LIST_FILTER candidates once on first open: 전체·내 담당·specific managers; a chosen manager is sent as its opaque ref; no account key in the DOM', async () => {
    const listSalesManagers = vi.fn(async () => ({
      items: [{ ref: 'smg_AAAAAAAAAAAAAAAAAAAAAA', displayName: '영업 김', self: false }, { ref: 'smg_BBBBBBBBBBBBBBBBBBBBBB', displayName: '영업 박', self: false }],
      truncated: false,
    }))
    const { api, view } = renderList({ listSalesManagers }, false)
    await screen.findByRole('button', { name: '가 사업자 상세' })
    const manager = screen.getByRole('combobox', { name: '영업 담당자' })
    expect(listSalesManagers).not.toHaveBeenCalled()
    await user.click(manager)
    await vi.waitFor(() => expect(within(manager).getAllByRole('option').map((o) => o.textContent)).toEqual(['전체', '내 담당', '영업 김', '영업 박']))
    expect(listSalesManagers).toHaveBeenCalledTimes(1)
    expect(listSalesManagers).toHaveBeenCalledWith('LIST_FILTER')
    await user.selectOptions(manager, '영업 박')
    await user.click(screen.getByRole('button', { name: '검색' }))
    await vi.waitFor(() => expect(sent(api)).toHaveLength(2))
    expect(sent(api)[1]).toEqual({ salesManager: 'smg_BBBBBBBBBBBBBBBBBBBBBB' })
    expect(listSalesManagers).toHaveBeenCalledTimes(1)
    expect(vi.mocked(api.listSalesManagers).mock.calls.map((c) => c[0])).toEqual(['LIST_FILTER'])
    expect(domOccurrences(view.container, 'adm_')).toEqual([])
    expect(storageIsEmpty()).toBe(true)
  })

  it('S3-3 APPROVER: a failed candidate load leaves 전체·내 담당 only and resets a chosen manager to 전체 with the reselect notice (fail-safe)', async () => {
    const memory = createScreenMemory()
    memory.write('filters', { displayNamePrefix: '', businessType: '', registrationStatus: '', createdFrom: '', createdTo: '', salesManager: 'smg_OLDOLDOLDOLDOLDOLDOLD', salesManagerName: '영업 김' })
    const listSalesManagers = vi.fn(async () => { throw apiError(403, 'FORBIDDEN') })
    const searchBusinesses = vi.fn(async (): Promise<BusinessSearchPage> => ({ items: [listItemOf(individualRegisteredDetail(1, '가 사업자'))], next: null }))
    const api = fakeApi({ listSalesManagers, searchBusinesses })
    render(<BusinessesScreen api={api} memory={memory} canEdit={false} onContinue={vi.fn()} handoffState={() => 'empty'} />)
    await screen.findByRole('button', { name: '가 사업자 상세' })
    const manager = screen.getByRole('combobox', { name: '영업 담당자' })
    await user.click(manager)
    await vi.waitFor(() => expect(listSalesManagers).toHaveBeenCalledTimes(1))
    await vi.waitFor(() => expect(within(manager).getAllByRole('option').map((o) => o.textContent)).toEqual(['전체', '내 담당']))
    expect((manager as HTMLSelectElement).value).toBe('')
    expect(await screen.findByText(RESELECT_SALES_MANAGER)).toBeInTheDocument()
  })
})

describe("BIZ-GUIDE-ALIGN-001 S2-3 — '더 보기' 400(§4.2 r1 MINOR-4·r2 ⑤)", () => {
  async function chooseAndMore(candidatesAfter: { ref: string; displayName: string; self: boolean }[], secondRead: 'ok' | 'fail' = 'ok') {
    const first = [{ ref: 'smg_OLDOLDOLDOLDOLDOLDOLD', displayName: '영업 김', self: false }]
    const listSalesManagers = vi.fn().mockResolvedValueOnce({ items: first, truncated: false }).mockResolvedValue({ items: candidatesAfter, truncated: false })
    let call = 0
    const searchBusinesses = vi.fn(async (input: BusinessSearchInput): Promise<BusinessSearchPage> => {
      call += 1
      if (input.after) throw apiError(400, 'INVALID_INPUT')
      if (call > 3 && secondRead === 'fail') throw apiError(400, 'INVALID_INPUT')
      return { items: [listItemOf(individualRegisteredDetail(1, '가 사업자'))], next: cursor(1) }
    })
    const { api } = renderList({ listSalesManagers, searchBusinesses })
    await screen.findByRole('button', { name: '가 사업자 상세' })
    const manager = screen.getByRole('combobox', { name: '영업 담당자' })
    manager.focus()
    await vi.waitFor(() => expect(within(manager).getAllByRole('option')).toHaveLength(3))
    await user.selectOptions(manager, '영업 김')
    await user.selectOptions(screen.getByRole('combobox', { name: '정렬' }), '수정일 오래된순')
    await vi.waitFor(() => expect(sent(api)).toHaveLength(2))
    await user.click(await screen.findByRole('button', { name: '더 보기' }))
    return { api, listSalesManagers }
  }

  it('exactly one candidate with the same display name → re-selected with its new ref; first page re-read once with the same sort + notice', async () => {
    const { api, listSalesManagers } = await chooseAndMore([{ ref: 'smg_NEWNEWNEWNEWNEWNEWNEW', displayName: '영업 김', self: false }, { ref: 'smg_OTHEROTHEROTHEROTHER', displayName: '영업 박', self: false }])
    expect(await screen.findByText(LIST_RESTARTED)).toBeInTheDocument()
    expect(screen.queryByText(RESELECT_SALES_MANAGER)).toBeNull()
    expect(sent(api).slice(1)).toEqual([
      { salesManager: 'smg_OLDOLDOLDOLDOLDOLDOLD', sort: 'UPDATED_AT', direction: 'ASC' },
      { salesManager: 'smg_OLDOLDOLDOLDOLDOLDOLD', sort: 'UPDATED_AT', direction: 'ASC', after: cursor(1) },
      { salesManager: 'smg_NEWNEWNEWNEWNEWNEWNEW', sort: 'UPDATED_AT', direction: 'ASC' },
    ])
    expect(listSalesManagers).toHaveBeenCalledTimes(2)
    expect((screen.getByRole('combobox', { name: '영업 담당자' }) as HTMLSelectElement).value).toBe('smg_NEWNEWNEWNEWNEWNEWNEW')
    expect(screen.queryByRole('alert')).toBeNull()
  })

  it('two candidates with the same name (동명이인) or none → 전체 + reselect notice; the re-read drops the sales manager key', async () => {
    for (const after of [
      [{ ref: 'smg_NEWNEWNEWNEWNEWNEWNEW', displayName: '영업 김', self: false }, { ref: 'smg_TWINTWINTWINTWINTWIN', displayName: '영업 김', self: false }],
      [],
    ]) {
      const { api } = await chooseAndMore(after)
      expect(await screen.findByText(`${LIST_RESTARTED} ${RESELECT_SALES_MANAGER}`)).toBeInTheDocument()
      expect(sent(api)[3]).toEqual({ sort: 'UPDATED_AT', direction: 'ASC' })
      expect((screen.getByRole('combobox', { name: '영업 담당자' }) as HTMLSelectElement).value).toBe('')
      document.body.innerHTML = ''
    }
  })

  it('no sales manager chosen → no candidate re-fetch; the re-read also 400 → the existing error message, no further retry', async () => {
    const searchBusinesses = vi.fn(async (input: BusinessSearchInput): Promise<BusinessSearchPage> => {
      if (input.after || vi.mocked(searchBusinesses).mock.calls.length > 1) throw apiError(400, 'INVALID_INPUT')
      return { items: [listItemOf(individualRegisteredDetail(1, '가 사업자'))], next: cursor(1) }
    })
    const listSalesManagers = vi.fn(async () => ({ items: [], truncated: false }))
    const { api } = renderList({ searchBusinesses, listSalesManagers })
    await user.click(await screen.findByRole('button', { name: '더 보기' }))
    expect(await screen.findByRole('alert')).toBeInTheDocument()
    expect(sent(api)).toEqual([{}, { after: cursor(1) }, {}])
    expect(screen.queryByText(LIST_RESTARTED)).toBeNull()
    expect(listSalesManagers).not.toHaveBeenCalled()
  })

  it('a 429 on 더 보기 keeps the existing handling (no restart)', async () => {
    const searchBusinesses = vi.fn(async (input: BusinessSearchInput): Promise<BusinessSearchPage> => {
      if (input.after) throw apiError(429, 'RATE_LIMITED')
      return { items: [listItemOf(individualRegisteredDetail(1, '가 사업자'))], next: cursor(1) }
    })
    const { api } = renderList({ searchBusinesses })
    await user.click(await screen.findByRole('button', { name: '더 보기' }))
    expect(await screen.findByRole('alert')).toBeInTheDocument()
    expect(sent(api)).toHaveLength(2)
    expect(screen.queryByText(LIST_RESTARTED)).toBeNull()
  })
})

describe('BIZ-GUIDE-ALIGN-001 S2-3 리뷰 반영 — 참조 표시명은 목록 조건이 들고, 후보를 받으면 입력칸·목록 조건을 함께 옮긴다', () => {
  const KIM_OLD = 'smg_OLDOLDOLDOLDOLDOLDOLD'
  const KIM_NEW = 'smg_NEWNEWNEWNEWNEWNEWNEW'
  const PARK_OLD = 'smg_PARKPARKPARKPARKPARK'
  const PARK_NEW = 'smg_PNEWPNEWPNEWPNEWPNEW'
  const page1 = (): BusinessSearchPage => ({ items: [listItemOf(individualRegisteredDetail(1, '가 사업자'))], next: cursor(1) })
  /** 화면을 다시 그린 상황(탭 전환·리마운트): 메모리에 고른 참조·목록 조건이 남아 있고 후보 목록은 아직 없다. */
  function seeded(stale: boolean) {
    const memory = createScreenMemory()
    memory.write('filters', { displayNamePrefix: '', businessType: '', registrationStatus: '', createdFrom: '', createdTo: '', salesManager: KIM_OLD, salesManagerName: '영업 김' })
    memory.write('list', { source: 'search', criteria: { salesManager: KIM_OLD }, items: page1().items, next: cursor(1), pages: 1, managerName: '영업 김' })
    if (stale) memory.write('list.stale', true)
    return memory
  }

  it('T2-12 stale reload 400 + 영업 담당자 → candidates re-fetched, same-name re-selected, first page re-read once + notice', async () => {
    const memory = seeded(true)
    const listSalesManagers = vi.fn(async () => ({ items: [{ ref: KIM_NEW, displayName: '영업 김', self: false }], truncated: false }))
    const searchBusinesses = vi.fn(async (input: BusinessSearchInput): Promise<BusinessSearchPage> => {
      if (input.salesManager === KIM_OLD) throw apiError(400, 'INVALID_INPUT')
      return page1()
    })
    const api = fakeApi({ listSalesManagers, searchBusinesses })
    render(<BusinessesScreen api={api} memory={memory} canEdit onContinue={vi.fn()} handoffState={() => 'empty'} />)
    expect(await screen.findByText(LIST_RESTARTED)).toBeInTheDocument()
    expect(sent(api)).toEqual([{ salesManager: KIM_OLD }, { salesManager: KIM_NEW }])
    expect(listSalesManagers).toHaveBeenCalledTimes(1)
    expect(screen.queryByRole('alert')).toBeNull()
    expect((memory.read('list') as { criteria: BusinessSearchInput }).criteria).toEqual({ salesManager: KIM_NEW })
  })

  it('remount: before candidates load the chosen name shows once; opening the list migrates both the input and the list criteria → 더 보기 sends the new ref (no 400, no duplicate option)', async () => {
    const memory = seeded(false)
    const listSalesManagers = vi.fn(async () => ({ items: [{ ref: KIM_NEW, displayName: '영업 김', self: false }], truncated: false }))
    const searchBusinesses = vi.fn(async (input: BusinessSearchInput): Promise<BusinessSearchPage> => {
      if (input.salesManager === KIM_OLD) throw apiError(400, 'INVALID_INPUT')
      return { items: [listItemOf(individualRegisteredDetail(2, '나 사업자'))], next: null }
    })
    const api = fakeApi({ listSalesManagers, searchBusinesses })
    render(<BusinessesScreen api={api} memory={memory} canEdit onContinue={vi.fn()} handoffState={() => 'empty'} />)
    const manager = await screen.findByRole('combobox', { name: '영업 담당자' })
    expect(within(manager).getAllByRole('option').map((o) => o.textContent)).toEqual(['전체', '내 담당', '영업 김'])
    manager.focus()
    await vi.waitFor(() => expect((manager as HTMLSelectElement).value).toBe(KIM_NEW))
    expect(within(manager).getAllByRole('option').map((o) => o.textContent)).toEqual(['전체', '내 담당', '영업 김'])
    await user.click(screen.getByRole('button', { name: '더 보기' }))
    await screen.findByRole('button', { name: '나 사업자 상세' })
    expect(sent(api)).toEqual([{ salesManager: KIM_NEW, after: cursor(1) }])
    expect(screen.queryByText(LIST_RESTARTED)).toBeNull()
  })

  it("dropdown changed but not searched, then 더 보기 400 → the list re-selects by the name it was searched with (영업 김), not the dropdown's (영업 박)", async () => {
    const listSalesManagers = vi.fn()
      .mockResolvedValueOnce({ items: [{ ref: KIM_OLD, displayName: '영업 김', self: false }, { ref: PARK_OLD, displayName: '영업 박', self: false }], truncated: false })
      .mockResolvedValue({ items: [{ ref: KIM_NEW, displayName: '영업 김', self: false }, { ref: PARK_NEW, displayName: '영업 박', self: false }], truncated: false })
    const searchBusinesses = vi.fn(async (input: BusinessSearchInput): Promise<BusinessSearchPage> => {
      if (input.after) throw apiError(400, 'INVALID_INPUT')
      return page1()
    })
    const { api } = renderList({ listSalesManagers, searchBusinesses })
    await screen.findByRole('button', { name: '가 사업자 상세' })
    const manager = screen.getByRole('combobox', { name: '영업 담당자' })
    manager.focus()
    await vi.waitFor(() => expect(within(manager).getAllByRole('option')).toHaveLength(4))
    await user.selectOptions(manager, '영업 김')
    await user.click(screen.getByRole('button', { name: '검색' }))
    await vi.waitFor(() => expect(sent(api)).toHaveLength(2))
    await user.selectOptions(manager, '영업 박')
    await user.click(screen.getByRole('button', { name: '더 보기' }))
    expect(await screen.findByText(LIST_RESTARTED)).toBeInTheDocument()
    expect(sent(api).slice(1)).toEqual([{ salesManager: KIM_OLD }, { salesManager: KIM_OLD, after: cursor(1) }, { salesManager: KIM_NEW }])
    // 입력칸(영업 박)도 같은 규칙으로 새 참조로 옮겨졌다.
    expect((manager as HTMLSelectElement).value).toBe(PARK_NEW)
  })

  it('first search 400 with a chosen manager → error + reselect notice, candidates re-fetched (no automatic re-search)', async () => {
    const listSalesManagers = vi.fn()
      .mockResolvedValueOnce({ items: [{ ref: KIM_OLD, displayName: '영업 김', self: false }], truncated: false })
      .mockResolvedValue({ items: [], truncated: false })
    const searchBusinesses = vi.fn(async (input: BusinessSearchInput): Promise<BusinessSearchPage> => {
      if (input.salesManager) throw apiError(400, 'INVALID_INPUT')
      return page1()
    })
    const { api } = renderList({ listSalesManagers, searchBusinesses })
    await screen.findByRole('button', { name: '가 사업자 상세' })
    const manager = screen.getByRole('combobox', { name: '영업 담당자' })
    manager.focus()
    await vi.waitFor(() => expect(within(manager).getAllByRole('option')).toHaveLength(3))
    await user.selectOptions(manager, '영업 김')
    await user.click(screen.getByRole('button', { name: '검색' }))
    expect(await screen.findByRole('alert')).toBeInTheDocument()
    expect(await screen.findByText(RESELECT_SALES_MANAGER)).toBeInTheDocument()
    expect(listSalesManagers).toHaveBeenCalledTimes(2)
    expect(sent(api)).toEqual([{}, { salesManager: KIM_OLD }])
    expect((manager as HTMLSelectElement).value).toBe('')
  })

  it('리뷰 MINOR-5: candidates fail to load after remount → the select falls back to 전체 (value and visible option agree) + reselect notice; the next search sends no salesManager', async () => {
    const memory = seeded(false)
    const listSalesManagers = vi.fn(async () => { throw apiError(503, 'SERVER_ERROR') })
    const searchBusinesses = vi.fn(async (): Promise<BusinessSearchPage> => page1())
    const api = fakeApi({ listSalesManagers, searchBusinesses })
    render(<BusinessesScreen api={api} memory={memory} canEdit onContinue={vi.fn()} handoffState={() => 'empty'} />)
    const manager = await screen.findByRole('combobox', { name: '영업 담당자' }) as HTMLSelectElement
    manager.focus()
    await vi.waitFor(() => expect(manager.value).toBe(''))
    expect(manager.selectedOptions[0]?.textContent).toBe('전체')
    expect(within(manager).getAllByRole('option').map((o) => o.textContent)).toEqual(['전체', '내 담당'])
    expect(await screen.findByText(RESELECT_SALES_MANAGER)).toBeInTheDocument()
    await user.click(screen.getByRole('button', { name: '검색' }))
    await vi.waitFor(() => expect(sent(api)).toHaveLength(1))
    expect(sent(api)[0]).toEqual({})
  })
})
