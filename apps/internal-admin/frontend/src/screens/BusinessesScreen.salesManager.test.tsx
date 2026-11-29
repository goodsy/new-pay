import { describe, expect, it, vi } from 'vitest'
import { render, screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { BusinessesScreen } from './BusinessesScreen'
import { ApiError } from '../api/client'
import type { BusinessDetail, BusinessHistoryEntry } from '../api/adminApi'
import { CHANGE_TYPE_LABELS, changeText } from '../lib/businessProfile'
import { changeTypeLabel, MERCHANT_CHANGE_TYPE_LABELS } from '../lib/merchantChangeTypes'
import { createScreenMemory } from '../lib/screenMemory'
import { domOccurrences } from '../test/domScan'
import { apiError, DEMO_SALES_MANAGER_REF, fakeApi } from '../test/fakeApi'
import {
  adminManager, bizId, commandRejected, commandSucceeded, DEMO_SEED_MANAGER, draftMinimalDetail, individualRegisteredDetail, listItemOf, UNKNOWN_MANAGER, withInternalManagers,
} from '../test/businessFixtures'

/**
 * ADMIN-BIZ-UI-FB-001 B4 화면(명세 rev 0.3a §4.1·§4.3·§4.5~§4.8 — T4-13·T4-07 DOM·T4-12 표시, 명시 Demo fixture):
 * - 상세 '등록·영업 담당자': 등록 담당자·영업 담당자 = ADMIN 투영 표시명·'Demo seed'·'시스템(이관)'·'확인 불가', 비활성·역할 상실은 '재지정 필요'. DOM에 계정 키(`adm_`·`admin:`) 0건.
 * - OPERATOR: 지정·변경(영업 담당자 목록 — 불투명 참조, 기대 순번 = latestAssignmentSeq), 경과 규정 사업자만 해제(새 등록 완료 사업자 = 해제 버튼 없음), 결과 불명 → 같은 submissionId 재전송,
 *   저장된 거절은 한국어 안내. 조회 역할(APPROVER)은 보기만. 사업자 담당자(사업자 측)·계약 담당자와 구별되는 문구.
 * - 이력: 영업 담당자 지정 항목('영업 담당자: 없음 → 이름')·사업자 담당자 정리(이관) 라벨, 가맹점 이력 라벨(MINOR-C — 원 코드 미노출).
 */
const user = userEvent.setup({ delay: null })

function renderScreen(detail: BusinessDetail, overrides: Parameters<typeof fakeApi>[0] = {}, canEdit = true) {
  const api = fakeApi({ searchBusinesses: vi.fn(async () => ({ items: [listItemOf(detail)], next: null })), businessDetail: vi.fn(async () => detail), ...overrides })
  let n = 0
  const view = render(
    <BusinessesScreen api={api} memory={createScreenMemory()} canEdit={canEdit} onContinue={vi.fn()} handoffState={() => 'empty'} newSubmissionId={() => (++n).toString(16).padStart(32, '0')} />,
  )
  return { api, view }
}
const openDetail = async (name = '데모 사업자') => {
  await user.click(await screen.findByRole('button', { name: `${name} 상세` }))
  await screen.findByRole('region', { name: '사업자 상세' })
  return screen.findByRole('region', { name: '등록·영업 담당자' })
}
const sid = (n: number) => n.toString(16).padStart(32, '0')

describe('ADMIN-BIZ-UI-FB-001 B4 — 상세 등록·영업 담당자 표시(§4.3·§4.7)', () => {
  it('registrant and sales manager show ADMIN display names; the sales manager has its 지정 time; no account key in the DOM (T4-07)', async () => {
    const detail = withInternalManagers(individualRegisteredDetail(), { salesManager: adminManager('영업 김'), required: true })
    const { view } = renderScreen(detail, {}, false)
    const card = await openDetail()
    expect(within(card).getByText('등록 이')).toBeInTheDocument()
    expect(within(card).getByText('영업 김')).toBeInTheDocument()
    expect(card).toHaveTextContent('지정 2026-11-29 10:00')
    expect(card).toHaveTextContent('새 등록 완료 사업자 — 해제할 수 없고 바꾸기만 할 수 있습니다')
    expect(card).toHaveTextContent('사업자 측 연락 담당자(사업자 담당자)·계약 접수의 계약 담당자와 다릅니다')
    expect(domOccurrences(view.container, 'adm_')).toEqual([])
    expect(domOccurrences(view.container, 'admin:')).toEqual([])
    expect(view.container.textContent).not.toMatch(/adm_|admin:/)
    // 조회 역할(APPROVER)은 보기만.
    expect(within(card).queryByRole('button')).toBeNull()
  })

  it('kinds: Demo seed · 시스템(이관) · 확인 불가 · 미지정; T4-12 an inactive or role-less sales manager reads 재지정 필요 (assignment kept)', async () => {
    const cases: [BusinessDetail, string[]][] = [
      [withInternalManagers(individualRegisteredDetail(), { registrant: DEMO_SEED_MANAGER, salesManager: DEMO_SEED_MANAGER }), ['Demo seed', 'Demo seed']],
      [withInternalManagers(individualRegisteredDetail(), { registrant: { kind: 'SYSTEM', name: null, active: null, operator: null }, salesManager: UNKNOWN_MANAGER }), ['시스템(이관)', '확인 불가']],
      [withInternalManagers(individualRegisteredDetail(), { registrant: UNKNOWN_MANAGER }), ['확인 불가', '미지정']],
      [withInternalManagers(individualRegisteredDetail(), { registrant: adminManager('등록 이', false), salesManager: adminManager('영업 김', false) }), ['등록 이 (비활성)', '영업 김 (비활성 — 재지정 필요)']],
      [withInternalManagers(individualRegisteredDetail(), { salesManager: adminManager('영업 김', true, false) }), ['등록 이', '영업 김 (운영자 역할 없음 — 재지정 필요)']],
    ]
    for (const [detail, [registrant, manager]] of cases) {
      const { view } = renderScreen(detail, {}, false)
      const card = await openDetail()
      const rows = Array.from(card.querySelectorAll('dd, [data-slot="detail-value"]'))
      const text = card.textContent ?? ''
      expect(text, registrant).toContain(`등록 담당자${registrant}`)
      expect(text, manager).toContain(`영업 담당자${manager}`)
      expect(rows).toBeDefined()
      view.unmount()
    }
  })
})

describe('ADMIN-BIZ-UI-FB-001 B4 — 영업 담당자 지정·변경·해제(§4.5, OPERATOR)', () => {
  it('지정: the candidate list holds display names and opaque refs only; 지정 sends {submissionId, managerRef, expectedCurrent = latestAssignmentSeq, reason} and re-reads the detail', async () => {
    const detail = withInternalManagers(individualRegisteredDetail(), { latest: 2 })
    const assigned = withInternalManagers(individualRegisteredDetail(), { salesManager: adminManager('Demo 영업 담당'), latest: 3 })
    const businessDetail = vi.fn().mockResolvedValueOnce(detail).mockResolvedValue(assigned)
    const assignSalesManager = vi.fn(async () => commandSucceeded(bizId(1)))
    const { api, view } = renderScreen(detail, { businessDetail, assignSalesManager })
    const card = await openDetail()
    expect(within(card).queryByRole('button', { name: '영업 담당자 해제' })).toBeNull()
    await user.click(within(card).getByRole('button', { name: '영업 담당자 지정' }))
    const picker = await within(card).findByRole('combobox', { name: '영업 담당자' })
    await vi.waitFor(() => expect(within(picker).getByRole('option', { name: 'Demo 영업 담당 (본인)' })).toBeInTheDocument())
    // 고르지 않으면 보내지 않는다.
    await user.click(within(card).getByRole('button', { name: '지정' }))
    expect(assignSalesManager).not.toHaveBeenCalled()
    expect(picker).toHaveAccessibleDescription(/영업 담당자를 고르세요/)
    await user.selectOptions(picker, DEMO_SALES_MANAGER_REF)
    await user.type(within(card).getByLabelText('사유 및 비고(선택)'), '담당 지역 변경')
    await user.click(within(card).getByRole('button', { name: '지정' }))
    expect(assignSalesManager).toHaveBeenCalledWith(bizId(1), { submissionId: sid(1), managerRef: DEMO_SALES_MANAGER_REF, expectedCurrent: 2, reason: '담당 지역 변경' })
    await vi.waitFor(() => expect(api.businessDetail).toHaveBeenCalledTimes(2))
    expect(await within(await screen.findByRole('region', { name: '등록·영업 담당자' })).findByText('Demo 영업 담당')).toBeInTheDocument()
    expect(view.container.textContent).not.toMatch(/adm_|admin:/)
  })

  it('해제: only a transitional business (required = false) offers 해제 → managerRef null; a required business has 변경 only (BR-BIZ-423)', async () => {
    const transitional = withInternalManagers(individualRegisteredDetail(), { salesManager: adminManager('영업 김'), latest: 4 })
    const assignSalesManager = vi.fn(async () => commandSucceeded(bizId(1)))
    const first = renderScreen(transitional, { assignSalesManager })
    let card = await openDetail()
    await user.click(within(card).getByRole('button', { name: '영업 담당자 해제' }))
    await user.click(within(card).getByRole('button', { name: '해제' }))
    expect(assignSalesManager).toHaveBeenCalledWith(bizId(1), { submissionId: sid(1), managerRef: null, expectedCurrent: 4, reason: null })
    first.view.unmount()
    renderScreen(withInternalManagers(individualRegisteredDetail(), { salesManager: adminManager('영업 김'), required: true }))
    card = await openDetail()
    expect(within(card).getByRole('button', { name: '영업 담당자 변경' })).toBeInTheDocument()
    expect(within(card).queryByRole('button', { name: '영업 담당자 해제' })).toBeNull()
  })

  it('T4-15 화면: an unknown outcome locks the editor; "같은 내용 다시 보내기" resends the same submissionId and body; stored rejections read in Korean', async () => {
    const detail = withInternalManagers(individualRegisteredDetail(), { latest: 1 })
    const assignSalesManager = vi.fn()
      .mockRejectedValueOnce(apiError(503, 'MASTER_OUTCOME_UNKNOWN'))
      .mockResolvedValueOnce(commandRejected('BUSINESS_SALES_MANAGER_CHANGED', true))
    renderScreen(detail, { assignSalesManager })
    const card = await openDetail()
    await user.click(within(card).getByRole('button', { name: '영업 담당자 지정' }))
    const picker = await within(card).findByRole('combobox', { name: '영업 담당자' })
    await vi.waitFor(() => expect(within(picker).getAllByRole('option')).toHaveLength(2))
    await user.selectOptions(picker, DEMO_SALES_MANAGER_REF)
    await user.click(within(card).getByRole('button', { name: '지정' }))
    expect(await within(card).findByRole('alert', { name: '영업 담당자 결과 확인 필요' })).toHaveTextContent('같은 내용 다시 보내기')
    expect(picker).toBeDisabled()
    await user.click(within(card).getByRole('button', { name: '같은 내용 다시 보내기' }))
    expect(assignSalesManager).toHaveBeenCalledTimes(2)
    expect(assignSalesManager.mock.calls[1]).toEqual(assignSalesManager.mock.calls[0])
    expect(await within(card).findByText(/그 사이 영업 담당자가 바뀌었습니다/)).toHaveTextContent('(이전에 처리된 결과입니다)')
  })

  it('a server NOT_ALLOWED (expired list / suspended operator) reads as a field message; a suspended / ended business offers no button; UNCHANGED and REQUIRED read in Korean', async () => {
    const assignSalesManager = vi.fn()
      .mockRejectedValueOnce(new ApiError(400, 'INVALID_INPUT', undefined, [{ path: 'salesManager', code: 'NOT_ALLOWED' }]))
      .mockResolvedValueOnce(commandRejected('BUSINESS_SALES_MANAGER_UNCHANGED'))
    const detail = withInternalManagers(individualRegisteredDetail(), { latest: 0 })
    const { view } = renderScreen(detail, { assignSalesManager })
    let card = await openDetail()
    await user.click(within(card).getByRole('button', { name: '영업 담당자 지정' }))
    const picker = await within(card).findByRole('combobox', { name: '영업 담당자' })
    await vi.waitFor(() => expect(within(picker).getAllByRole('option')).toHaveLength(2))
    await user.selectOptions(picker, DEMO_SALES_MANAGER_REF)
    await user.click(within(card).getByRole('button', { name: '지정' }))
    // 고른 값은 비우고 목록을 다시 받는다(옛 참조는 쓰지 않는다).
    await vi.waitFor(() => expect(within(card).getByRole('combobox', { name: '영업 담당자' })).toHaveAccessibleDescription(/지정할 수 없습니다/))
    const fresh = within(card).getByRole('combobox', { name: '영업 담당자' })
    expect(fresh).toHaveValue('')
    await vi.waitFor(() => expect(within(fresh).getAllByRole('option')).toHaveLength(2))
    await user.selectOptions(fresh, DEMO_SALES_MANAGER_REF)
    await user.click(within(card).getByRole('button', { name: '지정' }))
    expect(await within(card).findByText(/이미 그 영업 담당자로 지정되어 있습니다/)).toBeInTheDocument()
    view.unmount()
    const inactive = withInternalManagers(individualRegisteredDetail(), {})
    renderScreen({ ...inactive, business: { ...inactive.business, registrationStatus: 'INACTIVE' } })
    card = await openDetail()
    expect(within(card).queryByRole('button')).toBeNull()
  })
})

describe('ADMIN-BIZ-UI-FB-001 B4 리뷰 MINOR-2·MINOR-3 — 쓰임새별 목록·재전송 400', () => {
  it('the section list asks for purpose ASSIGN (the DRAFT form asks REGISTRATION — separate server tables)', async () => {
    const draft = withInternalManagers(draftMinimalDetail(1, '데모 사업자'), { latest: 0 })
    const { api } = renderScreen(draft)
    const card = await openDetail()
    // 임시저장 상세 = 편집 폼(등록 완료용 고르기 칸 — REGISTRATION)과 지정 묶음(ASSIGN)이 한 화면.
    await vi.waitFor(() => expect(api.listSalesManagers).toHaveBeenCalledWith('REGISTRATION'))
    await user.click(within(card).getByRole('button', { name: '영업 담당자 지정' }))
    await within(card).findByRole('combobox', { name: '영업 담당자' })
    await vi.waitFor(() => expect(api.listSalesManagers).toHaveBeenCalledWith('ASSIGN'))
    expect(vi.mocked(api.listSalesManagers).mock.calls.map((c) => c[0])).toEqual(['REGISTRATION', 'ASSIGN'])
  })

  it('resend answered 400: unlocks, re-reads the detail, and shows the actual field error (reason), not NOT_ALLOWED', async () => {
    const detail = withInternalManagers(individualRegisteredDetail(), { latest: 1 })
    const businessDetail = vi.fn(async () => detail)
    const assignSalesManager = vi.fn()
      .mockRejectedValueOnce(apiError(503, 'MASTER_OUTCOME_UNKNOWN'))
      .mockRejectedValueOnce(new ApiError(400, 'INVALID_INPUT', undefined, [{ path: 'reason', code: 'CARD_NUMBER_PATTERN' }]))
    renderScreen(detail, { businessDetail, assignSalesManager })
    const card = await openDetail()
    await user.click(within(card).getByRole('button', { name: '영업 담당자 지정' }))
    const picker = await within(card).findByRole('combobox', { name: '영업 담당자' })
    await vi.waitFor(() => expect(within(picker).getAllByRole('option')).toHaveLength(2))
    await user.selectOptions(picker, DEMO_SALES_MANAGER_REF)
    await user.click(within(card).getByRole('button', { name: '지정' }))
    await within(card).findByRole('alert', { name: '영업 담당자 결과 확인 필요' })
    const reads = businessDetail.mock.calls.length
    await user.click(within(card).getByRole('button', { name: '같은 내용 다시 보내기' }))
    await vi.waitFor(() => expect(businessDetail.mock.calls.length).toBe(reads + 1))
    const after = await screen.findByRole('region', { name: '등록·영업 담당자' })
    expect(within(after).queryByRole('alert', { name: '영업 담당자 결과 확인 필요' })).toBeNull()
    expect(within(after).getByLabelText('사유 및 비고(선택)')).toHaveAccessibleDescription(/카드 번호처럼 보이는/)
    expect(within(after).getByRole('combobox', { name: '영업 담당자' })).not.toHaveAccessibleDescription(/지정할 수 없습니다/)
    expect(within(after).getByRole('button', { name: '지정' })).toBeEnabled()
  })
})

describe('ADMIN-BIZ-UI-FB-001 B4 — 이력 라벨(§4.8·MINOR-C)', () => {
  const history: BusinessHistoryEntry[] = [
    {
      seq: 44, changeType: 'BusinessSalesManagerAssigned', actorRef: 'admin:adm_01JC00000000000000000000V1', occurredAt: '2026-11-29T01:00:00.000Z', reason: 'DEMO 영업 담당 지정',
      changes: [{ field: 'salesManager', before: null, after: { kind: 'ADMIN', name: '영업 김', active: true } }],
    },
    {
      seq: 45, changeType: 'BusinessContactsConsolidated', actorRef: 'system:migration', occurredAt: '2026-11-29T02:00:00.000Z', reason: null,
      changes: [{ field: 'contacts', ended: [{ name: 'D******', email: 'd***@p***.test', phoneNumber: '****0000', primary: false, order: 1 }], added: [] }],
    },
    {
      seq: 46, changeType: 'BusinessSalesManagerAssigned', actorRef: 'admin:adm_01JC00000000000000000000V1', occurredAt: '2026-11-29T03:00:00.000Z', reason: null,
      changes: [{ field: 'salesManager', before: { kind: 'UNKNOWN', name: null, active: null }, after: { kind: 'DEMO_SEED', name: null, active: null } }],
    },
  ]

  it('business history: 영업 담당자 지정 · 사업자 담당자 정리(이관) labels; salesManager values are display names (확인 불가 · Demo seed); no code shown', async () => {
    renderScreen(withInternalManagers(draftMinimalDetail(1, '데모 사업자')), { businessHistory: vi.fn(async () => ({ items: history, nextAfter: null })) }, false)
    await openDetail()
    await user.click(screen.getByRole('tab', { name: '변경 이력' }))
    const table = await screen.findByRole('table', { name: '변경 이력' })
    await vi.waitFor(() => expect(table).toHaveTextContent('영업 담당자 지정'))
    expect(table).toHaveTextContent('영업 담당자: 없음 → 영업 김')
    expect(table).toHaveTextContent('사업자 담당자 정리(이관)')
    expect(table).toHaveTextContent('사업자 담당자: 종료 D******')
    expect(table).toHaveTextContent('영업 담당자: 확인 불가 → Demo seed')
    expect(table.textContent).not.toMatch(/BusinessSalesManagerAssigned|BusinessContactsConsolidated|salesManager/)
    expect(CHANGE_TYPE_LABELS.BusinessSalesManagerAssigned).toBe('영업 담당자 지정')
  })

  it('리뷰 MINOR-1: an unprojected salesManager value (a raw string) is never drawn — 확인 불가', () => {
    expect(changeText({ field: 'salesManager', before: 'admin:adm_01JC00000000000000000000S1', after: 'system:demo-seed' })).toBe('영업 담당자: 확인 불가 → 확인 불가')
    expect(changeText({ field: 'salesManager', before: null, after: { kind: 'ADMIN', name: '영업 김', active: true } })).toBe('영업 담당자: 없음 → 영업 김')
  })

  it('merchant history labels (MINOR-C): the four business codes have Korean labels, never the raw code', () => {
    for (const code of ['AssignBusinessSalesManager', 'BusinessSalesManagerAssigned', 'MigrateBusinessContacts', 'BusinessContactsConsolidated']) {
      const label = MERCHANT_CHANGE_TYPE_LABELS[code]
      expect(label, code).toBeDefined()
      expect(label, code).not.toMatch(/[A-Za-z]/)
      expect(changeTypeLabel(code)).toBe(label)
    }
  })
})
