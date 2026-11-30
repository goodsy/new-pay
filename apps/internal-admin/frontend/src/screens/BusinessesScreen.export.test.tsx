import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { fireEvent, render, screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { BusinessesScreen, RESELECT_SALES_MANAGER } from './BusinessesScreen'
import type { AdminApi, BusinessSearchInput, BusinessSearchPage } from '../api/adminApi'
import { ApiError } from '../api/client'
import { createScreenMemory, type ScreenMemory } from '../lib/screenMemory'
import { fakeApi, storageIsEmpty } from '../test/fakeApi'
import { individualRegisteredDetail, listItemOf, lookupItemOf } from '../test/businessFixtures'

/**
 * BIZ-GUIDE-ALIGN-001 S4-4 **T4-18**(명세 §6.7 — 제안 BR-BIZ-468·465, D-GOV-031, 명시 Demo fixture):
 * - '엑셀 내려받기'는 [canExport](OPERATOR·APPROVER)에게만, 목록을 읽기 전·번호 조회 결과·번호 입력 중·검색 중에는 비활성.
 * - 대화상자: 안내('내려받는 시점의 데이터'·감사), 사유 필수(화면 검사 — 빈 값·공백만·줄바꿈·200자 초과는 API 미호출), 보낸 조건 = **마지막으로 검색한 목록 조건**(입력 중 조건 아님).
 * - 성공: Blob → 임시 a[download](서버 파일명) → 다음 tick에 revoke, 사유 지움. 오류: 422 maxRows·429 window별 perMinute(응답 숫자 — 화면 상수 없음)·503 두 가지·400 사유 칸·400 영업 담당자 참조.
 * - 진행 중 중복 클릭 1회, 사유는 URL·브라우저 저장소·App 메모리·콘솔에 없다.
 */
const user = userEvent.setup({ delay: null })
const REASON = '월말 정산 대조 canary-7Q'
const FILE = { blob: new Blob([new Uint8Array([0x50, 0x4b])], { type: 'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet' }), filename: 'businesses-20261130-101112.xlsx' }
const PAGE: BusinessSearchPage = { items: [listItemOf(individualRegisteredDetail(1, '가 사업자'))], next: null }

function renderScreen(overrides: Partial<AdminApi> = {}, { canExport = true, canEdit = true, memory = createScreenMemory() }: { canExport?: boolean; canEdit?: boolean; memory?: ScreenMemory } = {}) {
  const api = fakeApi({
    searchBusinesses: vi.fn(async (_input: BusinessSearchInput) => PAGE),
    exportBusinesses: vi.fn(async () => FILE),
    ...overrides,
  })
  const view = render(<BusinessesScreen api={api} memory={memory} canEdit={canEdit} canExport={canExport} onContinue={vi.fn()} handoffState={() => 'empty'} />)
  return { api, view, memory, exportBusinesses: vi.mocked(api.exportBusinesses) }
}
const exportButton = () => screen.getByRole('button', { name: '엑셀 내려받기' })
const dialog = () => screen.getByRole('dialog', { name: '엑셀 내려받기' })
const reasonInput = () => within(dialog()).getByRole('textbox', { name: '내려받는 사유' })
const submit = () => within(dialog()).getByRole('button', { name: '내려받기' })
async function openWithReason(reason = REASON) {
  await user.click(exportButton())
  fireEvent.change(reasonInput(), { target: { value: reason } })
}

let created: Blob[]
let downloads: { href: string; download: string; revokedBefore: number; attached: boolean; revokedSameTick?: number }[]
let revoke: ReturnType<typeof vi.fn>
const saved: Partial<Record<'createObjectURL' | 'revokeObjectURL', PropertyDescriptor>> = {}
beforeEach(() => {
  created = []
  downloads = []
  revoke = vi.fn()
  for (const k of ['createObjectURL', 'revokeObjectURL'] as const) saved[k] = Object.getOwnPropertyDescriptor(URL, k)
  Object.defineProperty(URL, 'createObjectURL', { configurable: true, writable: true, value: vi.fn((b: Blob) => { created.push(b); return 'blob:test/1' }) })
  Object.defineProperty(URL, 'revokeObjectURL', { configurable: true, writable: true, value: revoke })
  vi.spyOn(HTMLAnchorElement.prototype, 'click').mockImplementation(function (this: HTMLAnchorElement) {
    const entry: (typeof downloads)[number] = { href: this.getAttribute('href') ?? '', download: this.download, revokedBefore: revoke.mock.calls.length, attached: document.body.contains(this) }
    downloads.push(entry)
    // 같은 tick(동기 코드 끝 — microtask 전)에 해제했는지 본다.
    queueMicrotask(() => { entry.revokedSameTick = revoke.mock.calls.length })
  })
})
afterEach(() => {
  vi.restoreAllMocks()
  for (const k of ['createObjectURL', 'revokeObjectURL'] as const) {
    const d = saved[k]
    if (d) Object.defineProperty(URL, k, d)
    else delete (URL as unknown as Record<string, unknown>)[k]
  }
})

describe('S4-4 T4-18 — 버튼 노출·비활성', () => {
  it('hidden without canExport (VIEWER·SECURITY_ADMIN never reach the call)', async () => {
    renderScreen({}, { canExport: false })
    await screen.findByRole('button', { name: '가 사업자 상세' })
    expect(screen.queryByRole('button', { name: '엑셀 내려받기' })).toBeNull()
  })

  it('APPROVER (canEdit false, canExport true) sees it; disabled before the first list arrives, enabled after', async () => {
    let release: (p: BusinessSearchPage) => void = () => {}
    renderScreen({ searchBusinesses: vi.fn(() => new Promise<BusinessSearchPage>((r) => { release = r })) }, { canEdit: false })
    expect(exportButton()).toBeDisabled()
    release(PAGE)
    await screen.findByRole('button', { name: '가 사업자 상세' })
    expect(exportButton()).toBeEnabled()
  })

  it('disabled while a registration number is typed and for a number lookup result (lookup is not a list — C-6)', async () => {
    const detail = individualRegisteredDetail(1, '가 사업자')
    renderScreen({ lookupBusinessByRegistrationNumber: vi.fn(async () => ({ items: [lookupItemOf(detail)] })) })
    await screen.findByRole('button', { name: '가 사업자 상세' })
    await user.type(screen.getByLabelText('사업자등록번호'), detail.business.registrationNumber)
    expect(exportButton()).toBeDisabled()
    await user.click(screen.getByRole('button', { name: '검색' }))
    await vi.waitFor(() => expect(screen.getAllByRole('columnheader')).toHaveLength(4))
    expect(exportButton()).toBeDisabled()
  })

  it('a ? tip explains the cap and masking without a screen-side row number', async () => {
    renderScreen()
    await screen.findByRole('button', { name: '가 사업자 상세' })
    const tip = screen.getByRole('button', { name: '엑셀 내려받기 설명' })
    const bubble = document.getElementById(tip.getAttribute('aria-describedby')!)!
    expect(bubble.textContent).toContain('앞 5자리')
    expect(bubble.textContent).toContain('대표자')
    expect(bubble.textContent).toContain('최대 행 수')
    expect(bubble.textContent).not.toMatch(/1,?000/)
  })
})

describe('S4-4 T4-18 — 사유 화면 검사(API 미호출)', () => {
  it('empty / whitespace-only → 입력 안내; newline·tab → 형식 안내; 201자 → 길이 안내; no call', async () => {
    const { exportBusinesses } = renderScreen()
    await screen.findByRole('button', { name: '가 사업자 상세' })
    await user.click(exportButton())
    expect(dialog().textContent).toContain('내려받는 시점의 데이터')
    expect(dialog().textContent).toContain('감사 기록')
    expect(reasonInput()).toHaveFocus()
    await user.click(submit())
    expect(within(dialog()).getByText('내려받는 사유를 입력하세요.')).toBeInTheDocument()
    expect(reasonInput()).toHaveAttribute('aria-invalid', 'true')
    fireEvent.change(reasonInput(), { target: { value: ' \u00A0\u3000\uFEFF ' } })
    await user.click(submit())
    expect(within(dialog()).getByText('내려받는 사유를 입력하세요.')).toBeInTheDocument()
    fireEvent.change(reasonInput(), { target: { value: '정산\t확인' } })
    await user.click(submit())
    expect(within(dialog()).getByText('내려받는 사유에 줄바꿈·탭 같은 제어문자는 쓸 수 없습니다.')).toBeInTheDocument()
    fireEvent.change(reasonInput(), { target: { value: '가'.repeat(201) } })
    expect(within(dialog()).getByText('201/200자')).toBeInTheDocument()
    await user.click(submit())
    expect(within(dialog()).getByText('내려받는 사유는 200자까지 입력할 수 있습니다.')).toBeInTheDocument()
    expect(exportBusinesses).not.toHaveBeenCalled()
  })
})

describe('S4-4 T4-18 — 보낸 조건·성공', () => {
  it('sends the last searched criteria (not the edited inputs) + reason; downloads with the server name; revokes on the next tick; clears the reason', async () => {
    const { exportBusinesses, memory } = renderScreen()
    await screen.findByRole('button', { name: '가 사업자 상세' })
    await user.selectOptions(screen.getByRole('combobox', { name: '계약 상태' }), '유효')
    await user.selectOptions(screen.getByRole('combobox', { name: '영업 담당자' }), '내 담당')
    await user.click(screen.getByRole('button', { name: '검색' }))
    await vi.waitFor(() => expect(exportButton()).toBeEnabled())
    await user.selectOptions(screen.getByRole('combobox', { name: '정렬' }), '상호 오름차순')
    await vi.waitFor(() => expect(exportButton()).toBeEnabled())
    // 검색하지 않은 입력(상호)은 보내지 않는다.
    await user.type(screen.getByRole('textbox', { name: '상호' }), '입력중')
    await openWithReason()
    await user.click(submit())
    await vi.waitFor(() => expect(downloads).toHaveLength(1))
    expect(exportBusinesses).toHaveBeenCalledTimes(1)
    expect(exportBusinesses.mock.calls[0]).toEqual([{ contractStatus: 'CONTRACT_ACTIVE', salesManager: 'MINE', sort: 'DISPLAY_NAME', direction: 'ASC' }, REASON])
    expect(created).toEqual([FILE.blob])
    // NIT-B8: 누를 때 아직 해제하지 않았고(같은 tick 해제 없음) 다음 tick에 해제·요소 제거.
    expect(downloads[0]).toEqual({ href: 'blob:test/1', download: FILE.filename, revokedBefore: 0, attached: true, revokedSameTick: 0 })
    await new Promise((r) => setTimeout(r, 0))
    expect(revoke).toHaveBeenCalledWith('blob:test/1')
    expect(document.querySelector('a[download]')).toBeNull()
    expect(screen.queryByRole('dialog', { name: '엑셀 내려받기' })).toBeNull()
    expect(screen.getAllByRole('status').map((n) => n.textContent).join(' ')).toContain('파일을 내려받았습니다. 파일 내용은 내려받는 시점의 데이터입니다.')
    await user.click(exportButton())
    expect(reasonInput()).toHaveValue('')
    // 사유는 URL·브라우저 저장소·App 메모리에 없다.
    expect(storageIsEmpty()).toBe(true)
    expect(window.location.href).not.toContain('canary')
    expect(JSON.stringify(memory.keys().map((k) => memory.read(k)))).not.toContain('canary')
  })

  it('in-flight: a second click sends nothing more; both buttons are disabled while sending', async () => {
    let finish: (f: typeof FILE) => void = () => {}
    const { exportBusinesses } = renderScreen({ exportBusinesses: vi.fn(() => new Promise<typeof FILE>((r) => { finish = r })) })
    await screen.findByRole('button', { name: '가 사업자 상세' })
    await openWithReason()
    const button = submit()
    fireEvent.click(button)
    fireEvent.click(button)
    expect(exportBusinesses).toHaveBeenCalledTimes(1)
    await vi.waitFor(() => expect(submit()).toBeDisabled())
    expect(exportButton()).toBeDisabled()
    finish(FILE)
    await vi.waitFor(() => expect(downloads).toHaveLength(1))
    expect(exportBusinesses).toHaveBeenCalledTimes(1)
  })

  it('opening a detail closes the dialog; back on the list it does not reopen by itself (the reason is gone)', async () => {
    renderScreen({ businessDetail: vi.fn(async () => individualRegisteredDetail(1, '가 사업자')) }, { canEdit: false })
    await screen.findByRole('button', { name: '가 사업자 상세' })
    await openWithReason()
    await user.click(screen.getByRole('button', { name: '가 사업자 상세' }))
    await user.click(await screen.findByRole('button', { name: '목록으로' }))
    await screen.findByRole('button', { name: '가 사업자 상세' })
    expect(screen.queryByRole('dialog', { name: '엑셀 내려받기' })).toBeNull()
    await user.click(exportButton())
    expect(reasonInput()).toHaveValue('')
  })

  it('cancel closes and forgets the reason; focus goes back to the button', async () => {
    renderScreen()
    await screen.findByRole('button', { name: '가 사업자 상세' })
    await openWithReason()
    await user.click(within(dialog()).getByRole('button', { name: '취소' }))
    expect(screen.queryByRole('dialog', { name: '엑셀 내려받기' })).toBeNull()
    expect(exportButton()).toHaveFocus()
    await user.click(exportButton())
    expect(reasonInput()).toHaveValue('')
  })
})

describe('S4-4 T4-18 — 오류 문구(숫자는 응답 값)', () => {
  const failing = (error: ApiError) => ({ exportBusinesses: vi.fn(async () => { throw error }) })
  async function messageFor(error: ApiError) {
    renderScreen(failing(error))
    await screen.findByRole('button', { name: '가 사업자 상세' })
    await openWithReason()
    await user.click(submit())
    return (await within(dialog()).findByRole('alert')).textContent
  }

  it('422 → 조건을 좁혀 주세요 + maxRows from the response', async () => {
    expect(await messageFor(new ApiError(422, 'EXPORT_TOO_LARGE', undefined, undefined, { maxRows: 1234 }))).toBe('조건을 좁혀 주세요. 한 번에 최대 1,234행(Demo 값)까지 내려받을 수 있습니다.')
    expect(downloads).toHaveLength(0)
  })

  it('429 EXPORT → 내려받기 분당 n회; 429 BUSINESS_READ → 사업자 조회 분당 n회', async () => {
    expect(await messageFor(new ApiError(429, 'RATE_LIMITED', undefined, undefined, { window: 'EXPORT', perMinute: 7 }))).toBe('내려받기는 분당 7회(Demo 값)까지입니다. 잠시 후 다시 시도하세요.')
  })

  it('429 BUSINESS_READ uses the shared business read wording with the response number', async () => {
    expect(await messageFor(new ApiError(429, 'RATE_LIMITED', undefined, undefined, { window: 'BUSINESS_READ', perMinute: 41 }))).toBe(
      '사업자 조회가 너무 잦습니다. 잠시 후 다시 시도하세요(사업자 조회 분당 41회 — 목록·상세·이력·번호 조회·내려받기 합산, Demo 값·운영값 아님).',
    )
  })

  it('503 UNAVAILABLE and AUDIT_UNAVAILABLE say no file was made', async () => {
    expect(await messageFor(new ApiError(503, 'UNAVAILABLE'))).toBe('사업자 정보를 읽지 못했거나 파일을 만들지 못해 내려받지 않았습니다. 잠시 후 다시 시도하세요.')
  })

  it('503 AUDIT_UNAVAILABLE', async () => {
    expect(await messageFor(new ApiError(503, 'AUDIT_UNAVAILABLE'))).toBe('감사 기록을 남길 수 없어 파일을 내려주지 않았습니다. 잠시 후 다시 시도하세요.')
  })

  it('400 with a reason field error shows on the reason field (not as a general alert)', async () => {
    renderScreen(failing(new ApiError(400, 'INVALID_INPUT', undefined, [{ path: 'reason', code: 'FORMAT' }])))
    await screen.findByRole('button', { name: '가 사업자 상세' })
    await openWithReason()
    await user.click(submit())
    expect(await within(dialog()).findByText('내려받는 사유에 줄바꿈·탭 같은 제어문자는 쓸 수 없습니다.')).toBeInTheDocument()
    expect(reasonInput()).toHaveAttribute('aria-invalid', 'true')
  })

  // 기대값 변경(S4-4 리뷰 MAJOR-1 — Coordinator 결정): 사유 밖 400은 대화상자 안 오류가 아니라 대화상자를 닫고 목록 안내 + 다시 검색 전 내려받기 불가.
  const REF_X = 'smg_XXXXXXXXXXXXXXXXXXXXXX'
  const REF_Y = 'smg_YYYYYYYYYYYYYYYYYYYYYY'
  async function searchWithManager(name: string) {
    const manager = screen.getByRole('combobox', { name: '영업 담당자' })
    fireEvent.focus(manager)
    await vi.waitFor(() => expect(within(manager).getAllByRole('option').map((o) => o.textContent)).toContain(name))
    await user.selectOptions(manager, name)
    await user.click(screen.getByRole('button', { name: '검색' }))
    await vi.waitFor(() => expect(exportButton()).toBeEnabled())
  }

  it('400 with a chosen sales manager ref X, fresh candidates without X → dialog closes, 다시 검색 + 다시 골라 안내, button blocked: no second request, never sent without X', async () => {
    const listSalesManagers = vi.fn()
      .mockResolvedValueOnce({ items: [{ ref: REF_X, displayName: '영업 김', self: false }], truncated: false })
      .mockResolvedValue({ items: [{ ref: REF_Y, displayName: '영업 이', self: false }], truncated: false })
    const { exportBusinesses } = renderScreen({ listSalesManagers, ...failing(new ApiError(400, 'INVALID_INPUT')) })
    await screen.findByRole('button', { name: '가 사업자 상세' })
    await searchWithManager('영업 김')
    await openWithReason()
    await user.click(submit())
    await vi.waitFor(() => expect(listSalesManagers).toHaveBeenCalledTimes(2))
    expect(screen.queryByRole('dialog', { name: '엑셀 내려받기' })).toBeNull()
    await vi.waitFor(() => expect(screen.getAllByRole('status').map((n) => n.textContent).join(' ')).toContain(RESELECT_SALES_MANAGER))
    expect(screen.getAllByRole('status').map((n) => n.textContent).join(' ')).toContain('목록을 다시 검색한 뒤 내려받으세요.')
    expect(exportButton()).toBeDisabled()
    fireEvent.click(exportButton())
    expect(screen.queryByRole('dialog', { name: '엑셀 내려받기' })).toBeNull()
    expect(exportBusinesses).toHaveBeenCalledTimes(1)
    for (const [criteria] of exportBusinesses.mock.calls) expect(criteria).toMatchObject({ salesManager: REF_X })
  })

  it('400 without a ref → dialog closes, 다시 검색 안내, blocked until the next successful search', async () => {
    const { exportBusinesses } = renderScreen(failing(new ApiError(400, 'INVALID_INPUT')))
    await screen.findByRole('button', { name: '가 사업자 상세' })
    await openWithReason()
    await user.click(submit())
    await vi.waitFor(() => expect(screen.queryByRole('dialog', { name: '엑셀 내려받기' })).toBeNull())
    expect(screen.getByText('목록을 다시 검색한 뒤 내려받으세요.')).toBeInTheDocument()
    expect(exportButton()).toBeDisabled()
    await user.click(screen.getByRole('button', { name: '검색' }))
    await vi.waitFor(() => expect(exportButton()).toBeEnabled())
    expect(exportBusinesses).toHaveBeenCalledTimes(1)
  })

  it('403 → 권한 없음', async () => {
    expect(await messageFor(new ApiError(403, 'FORBIDDEN'))).toBe('이 작업을 할 권한이 없습니다.')
  })

  it('nothing about the reason reaches the console on failures', async () => {
    const spies = (['log', 'info', 'warn', 'error', 'debug'] as const).map((m) => vi.spyOn(console, m))
    await messageFor(new ApiError(503, 'UNAVAILABLE'))
    for (const s of spies) expect(JSON.stringify(s.mock.calls)).not.toContain('canary')
    expect(document.querySelectorAll('[style]')).toHaveLength(0)
  })
})

describe('S4-4 리뷰 반영 — 검색 밖 조건 변경·화면 수준 잠금·조건', () => {
  it('MAJOR-1: candidates re-fetched after a remount move the list ref (outside a search) → blocked until a new search; then sends the new ref', async () => {
    const memory = createScreenMemory()
    const first = vi.fn(async () => ({ items: [{ ref: 'smg_XXXXXXXXXXXXXXXXXXXXXX', displayName: '영업 김', self: false }], truncated: false }))
    const one = renderScreen({ listSalesManagers: first }, { memory })
    await screen.findByRole('button', { name: '가 사업자 상세' })
    const manager = screen.getByRole('combobox', { name: '영업 담당자' })
    fireEvent.focus(manager)
    await vi.waitFor(() => expect(within(manager).getAllByRole('option')).toHaveLength(3))
    await user.selectOptions(manager, '영업 김')
    await user.click(screen.getByRole('button', { name: '검색' }))
    await vi.waitFor(() => expect(exportButton()).toBeEnabled())
    one.view.unmount()
    // 다시 그린 화면: 후보를 새로 받으면 서버 대응표가 바뀌어 참조가 새 값으로 옮겨진다(검색 없이 목록 조건이 바뀜).
    const second = vi.fn(async () => ({ items: [{ ref: 'smg_ZZZZZZZZZZZZZZZZZZZZZZ', displayName: '영업 김', self: false }], truncated: false }))
    const { exportBusinesses } = renderScreen({ listSalesManagers: second }, { memory })
    await screen.findByRole('button', { name: '가 사업자 상세' })
    expect(exportButton()).toBeEnabled()
    fireEvent.focus(screen.getByRole('combobox', { name: '영업 담당자' }))
    await vi.waitFor(() => expect(second).toHaveBeenCalledTimes(1))
    await vi.waitFor(() => expect(exportButton()).toBeDisabled())
    await user.click(screen.getByRole('button', { name: '검색' }))
    await vi.waitFor(() => expect(exportButton()).toBeEnabled())
    await openWithReason()
    await user.click(submit())
    await vi.waitFor(() => expect(downloads).toHaveLength(1))
    expect(exportBusinesses.mock.calls[0]![0]).toEqual({ salesManager: 'smg_ZZZZZZZZZZZZZZZZZZZZZZ' })
  })

  it('MINOR-2: leaving to a detail while sending → no file saved after the answer; the button stays blocked until the first request ends (no second request)', async () => {
    let finish: (f: typeof FILE) => void = () => {}
    const { exportBusinesses } = renderScreen({
      exportBusinesses: vi.fn(() => new Promise<typeof FILE>((r) => { finish = r })),
      businessDetail: vi.fn(async () => individualRegisteredDetail(1, '가 사업자')),
    }, { canEdit: false })
    await screen.findByRole('button', { name: '가 사업자 상세' })
    await openWithReason()
    await user.click(submit())
    await user.click(screen.getByRole('button', { name: '가 사업자 상세' }))
    await user.click(await screen.findByRole('button', { name: '목록으로' }))
    await screen.findByRole('button', { name: '가 사업자 상세' })
    expect(exportButton()).toBeDisabled()
    fireEvent.click(exportButton())
    expect(exportBusinesses).toHaveBeenCalledTimes(1)
    finish(FILE)
    await vi.waitFor(() => expect(exportButton()).toBeEnabled())
    expect(created).toHaveLength(0)
    expect(downloads).toHaveLength(0)
    expect(exportBusinesses).toHaveBeenCalledTimes(1)
  })

  it('NIT-2: date basis 수정일 sends only updatedFrom/To', async () => {
    const { exportBusinesses } = renderScreen()
    await screen.findByRole('button', { name: '가 사업자 상세' })
    await user.type(screen.getByLabelText('최초 저장일 시작'), '2026-10-01')
    await user.click(within(screen.getByRole('group', { name: '기간 기준' })).getByRole('button', { name: '수정일' }))
    await user.type(screen.getByLabelText('수정일 끝'), '2026-11-30')
    await user.click(screen.getByRole('button', { name: '검색' }))
    await vi.waitFor(() => expect(exportButton()).toBeEnabled())
    await openWithReason()
    await user.click(submit())
    await vi.waitFor(() => expect(downloads).toHaveLength(1))
    expect(exportBusinesses.mock.calls[0]![0]).toEqual({ updatedFrom: '2026-10-01', updatedTo: '2026-11-30' })
  })

  it('NIT-2: changing the sort while the dialog is open runs a new search, and the export sends that search\'s criteria', async () => {
    const { exportBusinesses } = renderScreen()
    await screen.findByRole('button', { name: '가 사업자 상세' })
    await openWithReason()
    await user.selectOptions(screen.getByRole('combobox', { name: '정렬' }), '수정일 오래된순')
    await vi.waitFor(() => expect(submit()).toBeEnabled())
    await user.click(submit())
    await vi.waitFor(() => expect(downloads).toHaveLength(1))
    expect(exportBusinesses.mock.calls[0]![0]).toEqual({ sort: 'UPDATED_AT', direction: 'ASC' })
  })

  it('NIT-3: a 0-row result keeps the button enabled (a header-only file is legitimate)', async () => {
    renderScreen({ searchBusinesses: vi.fn(async () => ({ items: [], next: null })) })
    await screen.findByText('조건에 맞는 사업자가 없습니다.')
    expect(exportButton()).toBeEnabled()
  })

  it('NIT-4·MINOR-1: aria-controls points at the open dialog; the notice says 앞 5자리·가린 대표자·상호 원문', async () => {
    renderScreen()
    await screen.findByRole('button', { name: '가 사업자 상세' })
    expect(exportButton()).not.toHaveAttribute('aria-controls')
    await user.click(exportButton())
    expect(exportButton().getAttribute('aria-controls')).toBe(dialog().id)
    expect(dialog().textContent).toContain('사업자등록번호 앞 5자리·가린 대표자 이름이 들어가고 상호는 원문입니다.')
  })
})
