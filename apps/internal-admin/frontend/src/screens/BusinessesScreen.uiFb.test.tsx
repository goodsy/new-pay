import { afterEach, describe, expect, it, vi } from 'vitest'
import { render, screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { BusinessesScreen } from './BusinessesScreen'
import type { BusinessContractView, BusinessDetail, BusinessListItem, BusinessSearchInput, ContractIntakeView } from '../api/adminApi'
import { createScreenMemory } from '../lib/screenMemory'
import { domOccurrences } from '../test/domScan'
import { apiError, fakeApi, storageIsEmpty } from '../test/fakeApi'
import { bizId, commandSucceeded, individualRegisteredDetail, listItemOf } from '../test/businessFixtures'

/**
 * ADMIN-BIZ-UI-FB-001 B1(사용자 Demo 검토 2026-11-29 — Coordinator 결정 가역 화면 세부, 명시 Demo fixture·운영값 아님):
 * ① 검색 조건 칸 폭 = 내용 길이 단계(.fw-*) — 칸 폭을 다 채우지 않는다.
 * ④ 상세 머리 = 등록 상태 배지 + 지금 계약 상태 배지(같은 상세 응답의 계약 진행 — 다시 부르지 않는다).
 * ⑤ 상세 위 '목록으로' 늘(OPERATOR 편집 폼 포함), 저장하지 않은 변경 확인 그대로, 돌아오면 목록 스크롤 복원, 저장 뒤 목록 다시 읽기(조건·읽은 쪽 수 유지).
 *    선택한 사업자 키는 URL·history·저장소에 없다(D-ADMIN-UI-004 ③).
 */
const user = userEvent.setup({ delay: null })

const contract = (status: BusinessContractView['status']): BusinessContractView => ({
  contractSeq: 1, migrated: false, status, applyingVersionNo: 1, scheduledVersionNo: null, linkedMerchantCount: 1, createdAt: '2026-11-21T03:00:00.000Z',
  versions: [{
    versionNo: 1, migrated: false, startsAt: '2026-11-21T03:00:00.000Z', startDate: '2026-11-21', endDate: null, services: ['CARD_PG_PAYMENT'], documentRef: 'DEMO-DOC-0001',
    closedAt: null, createdAt: '2026-11-21T03:00:00.000Z', actorKind: 'ADMIN', actorName: '영업 담당',
  }],
  events: [],
})
const withContract = (detail: BusinessDetail, businessContract: BusinessContractView | null): BusinessDetail =>
  ({ ...detail, contractProgress: { available: true, today: '2026-11-29', businessContract, intakes: [] } })

function renderScreen(overrides: Parameters<typeof fakeApi>[0] = {}, canEdit = true, memory = createScreenMemory()) {
  const REG = individualRegisteredDetail(1)
  const api = fakeApi({ searchBusinesses: vi.fn(async () => ({ items: [listItemOf(REG)], next: null })), businessDetail: vi.fn(async () => REG), ...overrides })
  let n = 0
  const view = render(<BusinessesScreen api={api} memory={memory} canEdit={canEdit} onContinue={vi.fn()} handoffState={() => 'empty'}
    newSubmissionId={() => (++n).toString(16).padStart(32, '0')} />)
  return { api, view, memory }
}
const openDetail = async (name = '데모 사업자') => {
  await user.click(await screen.findByRole('button', { name: `${name} 상세` }))
  return screen.findByRole('region', { name: '사업자 상세' })
}
const controlWidth = (el: Element) => Array.from(el.closest('.filtercontrol')!.classList).find((c) => c.startsWith('fw-')) ?? 'full'

const scrollY = Object.getOwnPropertyDescriptor(window, 'scrollY')
const scrollTo = window.scrollTo
afterEach(() => {
  if (scrollY) Object.defineProperty(window, 'scrollY', scrollY)
  window.scrollTo = scrollTo
})

describe('ADMIN-BIZ-UI-FB-001 ① 사업자 목록 검색 조건 폭', () => {
  it('칸마다 내용 길이 단계: 사업자등록번호 sm · 상호 md · 사업체 구분 xs · 등록 상태 sm · 최초 저장일(두 날짜) sm', async () => {
    renderScreen()
    await screen.findByRole('table', { name: '사업자 목록' })
    expect(controlWidth(screen.getByLabelText('사업자등록번호'))).toBe('fw-sm')
    expect(controlWidth(screen.getByLabelText('상호'))).toBe('fw-md')
    expect(controlWidth(screen.getByLabelText('사업체 구분'))).toBe('fw-xs')
    expect(controlWidth(screen.getByLabelText('등록 상태'))).toBe('fw-sm')
    // 기대값 변경(사용자 Demo 검토 2026-11-30 — fw-sm이 '조회 기간' 묶음 전체(.periodfilter)를 20ch로 눌러 토글·날짜·빠른 선택이 세로로 깨짐): 묶음은 한 줄 전체(full), 날짜 칸 폭은 .datefield(20ch)가 정한다.
    expect(controlWidth(screen.getByLabelText('최초 저장일 시작'))).toBe('full')
    expect(screen.getByRole('group', { name: '조회 기간' })).not.toHaveClass('fw-sm')
    expect(screen.getByLabelText('최초 저장일 시작').closest('.datefield')).not.toBeNull()
    expect(screen.getByLabelText('최초 저장일 시작').closest('.datefield')).not.toBeNull()
  })
})

describe('ADMIN-BIZ-UI-FB-001 ④ 상세 머리 — 등록 상태 + 계약 상태', () => {
  it('등록 완료 + 계약 유효(같은 상세 응답의 계약 진행 — 계약 칸 배지와 같은 이름표)', async () => {
    const detail = withContract(individualRegisteredDetail(1), contract('ACTIVE'))
    const { api } = renderScreen({ businessDetail: vi.fn(async () => detail) })
    await openDetail()
    const header = await screen.findByRole('group', { name: '사업자 상태' })
    expect(within(header).getByText('등록 완료')).toBeInTheDocument()
    expect(within(header).getByText('계약 유효')).toBeInTheDocument()
    expect(api.businessDetail).toHaveBeenCalledTimes(1)
  })

  it('계약이 없으면 "계약 없음", 계약 진행을 읽지 못하면(available=false) 계약 배지 없음', async () => {
    const none = withContract(individualRegisteredDetail(1), null)
    renderScreen({ businessDetail: vi.fn(async () => none) })
    await openDetail()
    expect(within(await screen.findByRole('group', { name: '사업자 상태' })).getByText('계약 없음')).toBeInTheDocument()
  })

  it('계약 진행 섹션을 읽지 못한 상세: 등록 상태만', async () => {
    const unavailable: BusinessDetail = { ...individualRegisteredDetail(1), contractProgress: { available: false, intakes: [] } }
    renderScreen({ businessDetail: vi.fn(async () => unavailable) }, false)
    await openDetail()
    const header = await screen.findByRole('group', { name: '사업자 상태' })
    expect(within(header).getByText('등록 완료')).toBeInTheDocument()
    expect(within(header).queryByText(/^계약/)).toBeNull()
  })
})

describe('ADMIN-BIZ-UI-FB-001 ⑤ 상세 → 목록', () => {
  it('OPERATOR 편집 폼에도 위쪽 "목록으로"(탭 위) — 변경이 없으면 바로 목록, 사업자 키는 URL·history·저장소에 없다', async () => {
    const before = window.location.href
    const historyLength = window.history.length
    renderScreen()
    const section = await openDetail()
    await screen.findByRole('region', { name: '사업자 정보 편집' })
    const back = within(section).getAllByRole('button', { name: '목록으로' })[0]!
    // 위쪽 버튼은 상세 탭 목록보다 앞에 있다.
    const tablist = within(section).getByRole('tablist', { name: '사업자 상세 보기' })
    expect(back.compareDocumentPosition(tablist) & Node.DOCUMENT_POSITION_FOLLOWING).toBeTruthy()
    await user.click(back)
    expect(await screen.findByRole('table', { name: '사업자 목록' })).toBeInTheDocument()
    expect(window.location.href).toBe(before)
    expect(window.history.length).toBe(historyLength)
    expect(storageIsEmpty()).toBe(true)
    expect(domOccurrences(document.body, 'biz_')).toEqual([])
  })

  it('저장하지 않은 변경이 있으면 위쪽 "목록으로"도 화면 안에서 먼저 묻는다', async () => {
    renderScreen()
    const section = await openDetail()
    const email = await screen.findByLabelText('사업체 이메일(선택)')
    await user.click(email)
    await user.paste('biz.demo@example.test')
    await user.click(within(section).getAllByRole('button', { name: '목록으로' })[0]!)
    expect(screen.getByRole('alertdialog', { name: '저장하지 않은 변경' })).toBeInTheDocument()
    expect(screen.queryByRole('table', { name: '사업자 목록' })).toBeNull()
  })

  it('목록으로 돌아오면 상세를 열 때의 목록 스크롤 위치로 되돌린다', async () => {
    const scrolls = vi.fn()
    window.scrollTo = scrolls as unknown as typeof window.scrollTo
    Object.defineProperty(window, 'scrollY', { configurable: true, value: 420 })
    renderScreen({}, false)
    await openDetail()
    Object.defineProperty(window, 'scrollY', { configurable: true, value: 0 })
    await user.click(screen.getByRole('button', { name: '목록으로' }))
    await screen.findByRole('table', { name: '사업자 목록' })
    expect(scrolls).toHaveBeenLastCalledWith(0, 420)
  })

  it('저장 성공 뒤 목록으로: 같은 조건으로 다시 읽고 읽은 쪽 수(더 보기 2쪽)를 유지한다, 조건 입력 그대로', async () => {
    const REG = individualRegisteredDetail(1)
    const SECOND = individualRegisteredDetail(2, '둘째 사업자')
    let saved = false
    const renamed = { ...listItemOf(REG), businessName: '데모 사업자' }
    const searchBusinesses = vi.fn(async (input: BusinessSearchInput) => {
      if (input.after === 'c1') return { items: [listItemOf(SECOND)], next: null }
      return { items: [saved ? { ...renamed, updatedAt: '2026-11-29T01:00:00.000Z' } : listItemOf(REG)], next: 'c1' }
    })
    const updateBusiness = vi.fn(async () => {
      saved = true
      return commandSucceeded(bizId(1))
    })
    renderScreen({ searchBusinesses, updateBusiness, businessDetail: vi.fn(async () => REG) })
    await screen.findByRole('table', { name: '사업자 목록' })
    await user.click(screen.getByLabelText('상호'))
    await user.paste('데모')
    await user.click(screen.getByRole('button', { name: '검색' }))
    await user.click(await screen.findByRole('button', { name: '더 보기' }))
    await screen.findByRole('button', { name: '둘째 사업자 상세' })
    const callsBefore = searchBusinesses.mock.calls.length
    await openDetail()
    const email = await screen.findByLabelText('사업체 이메일(선택)')
    await user.click(email)
    await user.paste('biz.demo@example.test')
    await user.click(screen.getByRole('button', { name: '저장' }))
    expect(updateBusiness).toHaveBeenCalledTimes(1)
    await screen.findByText('바뀐 칸이 없습니다.')
    await user.click(screen.getAllByRole('button', { name: '목록으로' })[0]!)
    await screen.findByRole('button', { name: '둘째 사업자 상세' })
    const reloads = searchBusinesses.mock.calls.slice(callsBefore).map(([input]) => input)
    expect(reloads).toEqual([{ displayNamePrefix: '데모' }, { displayNamePrefix: '데모', after: 'c1' }])
    expect(screen.getByLabelText('상호')).toHaveValue('데모')
    expect(within(screen.getByRole('table', { name: '사업자 목록' })).getAllByRole('button', { name: /상세$/ })).toHaveLength(2)
  })

  it('저장 없이 목록으로: 다시 읽지 않는다(목록 그대로)', async () => {
    const { api } = renderScreen()
    await screen.findByRole('table', { name: '사업자 목록' })
    const callsBefore = vi.mocked(api.searchBusinesses).mock.calls.length
    await openDetail()
    await screen.findByRole('region', { name: '사업자 정보 편집' })
    await user.click(screen.getAllByRole('button', { name: '목록으로' })[0]!)
    await screen.findByRole('table', { name: '사업자 목록' })
    expect(vi.mocked(api.searchBusinesses).mock.calls.length).toBe(callsBefore)
  })

  // 리뷰 M-1: 저장 성공 뒤(같은 사업자 상세를 다시 연다) 목록으로 돌아와도 스크롤 위치를 되돌린다.
  it('M-1: 목록 스크롤 → 상세 → 고쳐 저장 → 목록으로: 다시 읽은 뒤 window.scrollTo(0, y)', async () => {
    const scrolls = vi.fn()
    window.scrollTo = scrolls as unknown as typeof window.scrollTo
    const REG = individualRegisteredDetail(1)
    renderScreen({ updateBusiness: vi.fn(async () => commandSucceeded(bizId(1))), businessDetail: vi.fn(async () => REG) })
    await screen.findByRole('table', { name: '사업자 목록' })
    Object.defineProperty(window, 'scrollY', { configurable: true, value: 640 })
    await openDetail()
    Object.defineProperty(window, 'scrollY', { configurable: true, value: 0 })
    await user.click(await screen.findByLabelText('사업체 이메일(선택)'))
    await user.paste('biz.demo@example.test')
    await user.click(screen.getByRole('button', { name: '저장' }))
    await screen.findByText('바뀐 칸이 없습니다.')
    await user.click(screen.getAllByRole('button', { name: '목록으로' })[0]!)
    await screen.findByRole('table', { name: '사업자 목록' })
    await vi.waitFor(() => expect(scrolls).toHaveBeenLastCalledWith(0, 640))
  })

  // 리뷰 m-1: 다시 읽기는 전에 읽은 쪽 수를 넘지 않고, 빈 쪽이 오면 멈춘다.
  it('m-1: 다시 읽기 — 빈 쪽이 오면 (전에 2쪽을 읽었어도) 멈춘다', async () => {
    const REG = individualRegisteredDetail(1)
    let saved = false
    const SECOND = individualRegisteredDetail(2, '둘째 사업자')
    const searchBusinesses = vi.fn(async (input: BusinessSearchInput) => {
      if (!saved) return input.after ? { items: [listItemOf(SECOND)], next: null } : { items: [listItemOf(REG)], next: 'c1' }
      // 저장 뒤에는 첫 쪽이 비고 다음 쪽 커서를 준다(빈 쪽에서 멈춰야 한다 — 전에 2쪽을 읽었어도).
      return input.after ? { items: [listItemOf(SECOND)], next: null } : { items: [], next: 'c1' }
    })
    renderScreen({ searchBusinesses, updateBusiness: vi.fn(async () => { saved = true; return commandSucceeded(bizId(1)) }), businessDetail: vi.fn(async () => REG) })
    await user.click(await screen.findByRole('button', { name: '더 보기' }))
    await screen.findByRole('button', { name: '둘째 사업자 상세' })
    const before = searchBusinesses.mock.calls.length
    await openDetail()
    await user.click(await screen.findByLabelText('사업체 이메일(선택)'))
    await user.paste('biz.demo@example.test')
    await user.click(screen.getByRole('button', { name: '저장' }))
    await screen.findByText('바뀐 칸이 없습니다.')
    await user.click(screen.getAllByRole('button', { name: '목록으로' })[0]!)
    await screen.findByText('조건에 맞는 사업자가 없습니다.')
    expect(searchBusinesses.mock.calls.slice(before).map(([i]) => i)).toEqual([{}])
  })

  it('m-1: 다시 읽기는 전에 읽은 쪽 수(2쪽)까지만 — 3쪽째는 읽지 않는다', async () => {
    const REG = individualRegisteredDetail(1)
    const searchBusinesses = vi.fn(async (input: BusinessSearchInput) =>
      ({ items: [listItemOf(individualRegisteredDetail(input.after === undefined ? 1 : input.after === 'c1' ? 2 : 3, input.after === undefined ? '데모 사업자' : `사업자 ${input.after}`))], next: input.after === undefined ? 'c1' : input.after === 'c1' ? 'c2' : 'c3' }))
    renderScreen({ searchBusinesses, updateBusiness: vi.fn(async () => commandSucceeded(bizId(1))), businessDetail: vi.fn(async () => REG) })
    await user.click(await screen.findByRole('button', { name: '더 보기' }))
    await screen.findByRole('button', { name: '사업자 c1 상세' })
    const before = searchBusinesses.mock.calls.length
    await openDetail()
    await user.click(await screen.findByLabelText('사업체 이메일(선택)'))
    await user.paste('biz.demo@example.test')
    await user.click(screen.getByRole('button', { name: '저장' }))
    await screen.findByText('바뀐 칸이 없습니다.')
    await user.click(screen.getAllByRole('button', { name: '목록으로' })[0]!)
    await screen.findByRole('button', { name: '사업자 c1 상세' })
    expect(searchBusinesses.mock.calls.slice(before).map(([i]) => i)).toEqual([{}, { after: 'c1' }])
  })

  // 리뷰 m-2: 다시 읽기가 실패하면 낡은 목록을 그대로 두고 오류 줄에 '다시 읽기' — 누르면 다시 읽는다(자동 반복 없음).
  it('m-2: 다시 읽기 실패 → 오류 + "다시 읽기"(목록이 있어도), 누르면 다시 읽어 오류가 사라진다', async () => {
    const REG = individualRegisteredDetail(1)
    let mode: 'ok' | 'fail' = 'ok'
    const searchBusinesses = vi.fn(async () => {
      if (mode === 'fail') throw apiError(503, 'MASTER_UNAVAILABLE')
      return { items: [listItemOf(REG)], next: null }
    })
    renderScreen({ searchBusinesses, updateBusiness: vi.fn(async () => { mode = 'fail'; return commandSucceeded(bizId(1)) }), businessDetail: vi.fn(async () => REG) })
    await screen.findByRole('table', { name: '사업자 목록' })
    await openDetail()
    await user.click(await screen.findByLabelText('사업체 이메일(선택)'))
    await user.paste('biz.demo@example.test')
    await user.click(screen.getByRole('button', { name: '저장' }))
    await screen.findByText('바뀐 칸이 없습니다.')
    const before = searchBusinesses.mock.calls.length
    await user.click(screen.getAllByRole('button', { name: '목록으로' })[0]!)
    await screen.findByRole('alert')
    expect(screen.getByRole('table', { name: '사업자 목록' })).toBeInTheDocument()
    expect(searchBusinesses.mock.calls.length).toBe(before + 1)
    mode = 'ok'
    await user.click(screen.getByRole('button', { name: '다시 읽기' }))
    await vi.waitFor(() => expect(screen.queryByRole('alert')).toBeNull())
    expect(searchBusinesses.mock.calls.length).toBe(before + 2)
  })
})

/**
 * ADMIN-BIZ-UI-FB-001 B2(사용자 Demo 검토 2026-11-29 — 명시 Demo fixture·운영값 아님): 목록 '계약 상태'(MASTER가 계산한 contractSummary — 화면은 이름표만 고른다)·'최초 저장일'(D-GOV-008 ②),
 * 상세 머리 — 계약이 없고 접수 건이 있으면 '계약 없음' 대신 최신 접수 건 상태. 이름표에 '승인'을 쓰지 않는다(D-GOV-008 ⑥).
 */
const intake = (intakeSeq: number, status: ContractIntakeView['status']): ContractIntakeView => ({
  intakeSeq, status, kind: 'NEW', targetContractSeq: null, migrated: false, receivedOn: '2026-11-28', intakeChannel: 'PHONE', contractManagerName: '영업 담당',
  desiredServices: ['CARD_AUTH'], version: 0, createdAt: '2026-11-28T01:00:00.000Z', updatedAt: '2026-11-28T01:00:00.000Z', transitions: [],
})

describe('ADMIN-BIZ-UI-FB-001 B2 목록 — 계약 상태 · 최초 저장일', () => {
  const item = (n: number, name: string, contractSummary: BusinessListItem['contractSummary'], createdAt: string): BusinessListItem =>
    ({ ...listItemOf(individualRegisteredDetail(n, name)), contractSummary, createdAt })

  it('열: … 등록 상태 · 계약 상태 · 가맹점 수 · 최초 저장일 · 수정일 · 상세 — 계약은 상태 이름, 계약 전이면 접수 상태 이름만(2026-11-30 사용자 요청 — 계약 진행 접두 없음), 둘 다 없으면 "없음"; 최초 저장일은 KST', async () => {
    const items = [
      item(1, '계약 유효 사업자', { kind: 'CONTRACT', status: 'ACTIVE' }, '2026-11-17T15:30:00.000Z'),
      item(2, '효력 전 사업자', { kind: 'CONTRACT', status: 'NOT_YET_EFFECTIVE' }, '2026-11-16T01:00:00.000Z'),
      item(3, '해지 사업자', { kind: 'CONTRACT', status: 'TERMINATED' }, '2026-11-15T01:00:00.000Z'),
      item(4, '상담 사업자', { kind: 'INTAKE', status: 'CONSULTING' }, '2026-11-14T01:00:00.000Z'),
      item(5, '접수 사업자', { kind: 'INTAKE', status: 'DOCUMENT_RECEIVED' }, '2026-11-13T01:00:00.000Z'),
      item(6, '불가 사업자', { kind: 'INTAKE', status: 'REJECTED' }, '2026-11-12T01:00:00.000Z'),
      item(7, '없음 사업자', { kind: 'NONE', status: null }, '2026-11-11T01:00:00.000Z'),
    ]
    renderScreen({ searchBusinesses: vi.fn(async () => ({ items, next: null })) })
    const table = await screen.findByRole('table', { name: '사업자 목록' })
    expect(within(table).getAllByRole('columnheader').map((h) => h.textContent)).toEqual(
      ['사업자등록번호', '상호', '대표자', '사업체 구분', '등록 상태', '계약 상태', '가맹점 수', '최초 저장일', '수정일', '상세'],
    )
    const cells = (name: string) => within(within(table).getByRole('cell', { name }).closest('tr')!).getAllByRole('cell')
    const contractCell = (name: string) => cells(name)[5]!.textContent
    expect(contractCell('계약 유효 사업자')).toBe('유효')
    expect(contractCell('효력 전 사업자')).toBe('효력 전')
    expect(contractCell('해지 사업자')).toBe('해지')
    expect(contractCell('상담 사업자')).toBe('상담 중')
    expect(contractCell('접수 사업자')).toBe('계약서 접수')
    expect(contractCell('불가 사업자')).toBe('계약 불가')
    expect(contractCell('없음 사업자')).toBe('없음')
    // 최초 저장일 = createdAt을 KST로(상세와 같은 표시 — 원문 ISO는 dateTime). 2026-11-17T15:30Z = KST 2026-11-18 00:30.
    const created = cells('계약 유효 사업자')[7]!.querySelector('time')!
    expect(created.getAttribute('dateTime')).toBe('2026-11-17T15:30:00.000Z')
    expect(created.textContent).toContain('2026-11-18')
    expect(cells('계약 유효 사업자')[8]!.querySelector('time')!.getAttribute('dateTime')).toBe(items[0]!.updatedAt)
    expect(table.textContent).not.toContain('승인')
    expect(table.textContent).not.toMatch(/CONTRACT|INTAKE|NONE|CONSULTING|ACTIVE/)
  })
})

describe('ADMIN-BIZ-UI-FB-001 B2 상세 머리 — 계약 전이면 접수 상태', () => {
  const progress = (businessContract: BusinessContractView | null, intakes: ContractIntakeView[]): BusinessDetail =>
    ({ ...individualRegisteredDetail(1), contractProgress: { available: true, today: '2026-11-29', businessContract, intakes } })

  it('계약 없음 + 접수 건 → 최신(접수 순번 최대) 접수 건 상태 "계약서 접수" ("계약 없음" 아님)', async () => {
    renderScreen({ businessDetail: vi.fn(async () => progress(null, [intake(1, 'REJECTED'), intake(2, 'DOCUMENT_RECEIVED')])) })
    await openDetail()
    const header = await screen.findByRole('group', { name: '사업자 상태' })
    expect(within(header).getByText('계약서 접수')).toBeInTheDocument()
    expect(within(header).queryByText('계약 없음')).toBeNull()
  })

  it('접수 건 순서와 무관하게 접수 순번 최대 — 계약 불가(끝난 건)도 그대로 보인다', async () => {
    renderScreen({ businessDetail: vi.fn(async () => progress(null, [intake(3, 'REJECTED'), intake(1, 'CONSULTING')])) })
    await openDetail()
    expect(within(await screen.findByRole('group', { name: '사업자 상태' })).getByText('계약 불가')).toBeInTheDocument()
  })

  it('계약이 있으면 열린 변경 접수가 있어도 계약 상태("계약 유효")', async () => {
    renderScreen({ businessDetail: vi.fn(async () => progress(contract('ACTIVE'), [{ ...intake(2, 'CONSULTING'), kind: 'CHANGE', targetContractSeq: 1 }])) })
    await openDetail()
    const header = await screen.findByRole('group', { name: '사업자 상태' })
    expect(within(header).getByText('계약 유효')).toBeInTheDocument()
    expect(within(header).queryByText(/계약 진행/)).toBeNull()
  })
})

describe('ADMIN-BIZ-UI-FB-001 B1 재리뷰 NIT-a — 검색 성공은 낡은 목록 표시를 지운다', () => {
  it('다시 읽기 실패 뒤 직접 검색이 성공하면 list.stale이 풀린다 — 다음 검색 실패에 "다시 읽기"가 없다', async () => {
    const REG = individualRegisteredDetail(1)
    let mode: 'ok' | 'fail' = 'ok'
    const searchBusinesses = vi.fn(async () => {
      if (mode === 'fail') throw apiError(503, 'MASTER_UNAVAILABLE')
      return { items: [listItemOf(REG)], next: null }
    })
    const { memory } = renderScreen({ searchBusinesses, updateBusiness: vi.fn(async () => { mode = 'fail'; return commandSucceeded(bizId(1)) }), businessDetail: vi.fn(async () => REG) })
    await screen.findByRole('table', { name: '사업자 목록' })
    await openDetail()
    await user.click(await screen.findByLabelText('사업체 이메일(선택)'))
    await user.paste('biz.demo@example.test')
    await user.click(screen.getByRole('button', { name: '저장' }))
    await screen.findByText('바뀐 칸이 없습니다.')
    await user.click(screen.getAllByRole('button', { name: '목록으로' })[0]!)
    await screen.findByRole('alert')
    expect(screen.getByRole('button', { name: '다시 읽기' })).toBeInTheDocument()
    mode = 'ok'
    await user.click(screen.getByRole('button', { name: '검색' }))
    await vi.waitFor(() => expect(screen.queryByRole('alert')).toBeNull())
    expect(memory.read('list.stale')).toBe(false)
    mode = 'fail'
    await user.click(screen.getByRole('button', { name: '검색' }))
    await screen.findByRole('alert')
    expect(screen.queryByRole('button', { name: '다시 읽기' })).toBeNull()
  })
})
