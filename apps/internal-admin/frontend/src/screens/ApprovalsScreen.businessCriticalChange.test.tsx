import { describe, expect, it, vi } from 'vitest'
import { cleanup, render, screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { ApprovalsScreen } from './ApprovalsScreen'
import { ApiError } from '../api/client'
import type { ApprovalView, BusinessApprovalChange, BusinessProposalOriginal } from '../api/adminApi'
import { domOccurrences } from '../test/domScan'
import { fakeApi } from '../test/fakeApi'
import { bizId, individualRegisteredDetail } from '../test/businessFixtures'
import { createScreenMemory, hasUnresolvedRequest } from '../lib/screenMemory'

/**
 * BIZ-CRIT-APPROVAL-001 §5.3·§3.5 (S4) — 승인함의 사업자 중요정보 변경(BUSINESS_CRITICAL_CHANGE): 종류 이름(정정 건 구분), 상세 = 대상(상호 · 번호 — MASTER 상세 읽기), 변경 항목 이름(중요/일반 —
 * 값은 원문 보기로 대조), [변경 후 원문 보기](APPROVER·요청자, 미해결 상태만, 열람 감사 안내), 승인 대화상자 = **대조 확인 체크 필수** + 인증 코드, 연 때의 요청 상태·기준 version 고정
 * (다르면 닫는다 — FLOW-2c MAJOR-1 원칙), 결과 불명 잠금(같은 승인을 다시 보내지 않고 상태 다시 확인). DOM에 사업자 키·제안 ID·요청자 계정 키 없음. 값은 명시 Demo fixture.
 */
const user = userEvent.setup({ delay: null })
const BIZ = bizId(1)
const APR = 'apr_01JC00000000000000000000B1'
const REQUESTER = 'adm_01JC00000000000000000000R1'
const APPROVER = { actorId: 'adm_01JC00000000000000000000A1', roles: ['APPROVER'] }
const CHECK = '증빙과 변경 후 대표자·상호·사업자등록번호를 대조했습니다'
const snapshot = (patch: Record<string, unknown> = {}) => JSON.stringify({
  proposalId: 'bcp_01JC0000000000000000000001', baseVersion: 3, changedFields: ['displayName', 'registration.phoneNumber'], representativeChanged: false, subjectCorrection: false, ...patch,
})
const item = (status = 'PENDING', patch: Partial<ApprovalView> = {}, snap = snapshot()): ApprovalView => ({
  approvalId: APR, kind: 'BUSINESS_CRITICAL_CHANGE', targetKind: 'BUSINESS', targetActorId: null, targetRef: BIZ, targetMerchantId: null, targetSnapshot: snap, grantedRole: null,
  causeApprovalId: null, requestedBy: REQUESTER, requestedByDisplayName: '운영자', requestedAt: '2026-11-28T01:00:00.000Z', expiresAt: '2026-11-29T01:00:00.000Z', status,
  decidedBy: null, decidedByDisplayName: null, decidedAt: null, resultCode: null, ...patch,
})
// 기대값 정정(S4 리뷰 반영 — 계약 대조): MASTER 원문 하위 행 키는 정규 내용 이름 `type`(ADMIN MasterResponseShape.BUSINESS_PROPOSAL_ORIGINAL)이다. 처음 시험이 수정 본문 키(representativeType)를 잘못 썼다.
const ORIGINAL: BusinessProposalOriginal = {
  approvalId: APR,
  content: {
    businessType: 'INDIVIDUAL', displayName: '데모 사업자 새 상호',
    registration: { corporateRegistrationNumber: null, openingDate: '2026-01-01', countryCode: 'KR', englishName: null, phoneNumber: '0212345679', email: null },
    representatives: [{ name: '홍길동', type: 'SOLE' }], categories: [{ type: 'BUSINESS_TYPE', name: '도소매' }, { type: 'BUSINESS_ITEM', name: '전자상거래' }],
    addresses: [{ type: 'REGISTERED', postalCode: '04524', baseAddress: '서울특별시 중구 세종대로 110', detailAddress: null }],
    contacts: [{ name: '김담당', email: 'contact.demo@example.test', phoneNumber: '01012345678', primary: true }],
  },
}
const SUMMARY: BusinessApprovalChange = {
  approvalId: APR, importantFields: ['displayName'],
  changes: [
    { field: 'displayName', before: '데모 사업자', after: '데모 사업자 새 상호' },
    { field: 'registration.phoneNumber', before: '****5678', after: '****5679' },
    { field: 'representatives', added: [{ name: '이**', type: 'JOINT', order: 2 }] },
  ],
}
const EVIDENCE = 'BIZ-DOC/2026-0001#p1'

function renderScreen(overrides: Parameters<typeof fakeApi>[0] = {}, viewer = APPROVER, view: 'pending' | 'mine' = 'pending', current = item(), memory = createScreenMemory()) {
  const api = fakeApi({
    approvals: vi.fn(async () => ({ approvals: [current] })), approvalDetail: vi.fn(async () => current), businessDetail: vi.fn(async () => individualRegisteredDetail()),
    businessApprovalChange: vi.fn(async () => SUMMARY), ...overrides,
  })
  render(<ApprovalsScreen api={api} view={view} canDecide={view === 'pending'} viewer={viewer} memory={memory} />)
  return api
}
const row = () => screen.findByRole('row', { name: /사업자 중요정보 변경/ })
async function openPanel() {
  await user.click(within(await row()).getByRole('button', { name: '상세' }))
  return screen.findByRole('region', { name: '사업자 중요정보 변경 승인 상세' })
}
async function openDialog() {
  await user.click(within(await row()).getByRole('button', { name: '승인…' }))
  return screen.findByRole('dialog', { name: '사업자 중요정보 변경 승인' })
}
async function fillDialog(dialog: HTMLElement, code = '123456') {
  await user.type(within(dialog).getByLabelText('인증 코드(6자리)'), code)
  await user.click(within(dialog).getByRole('checkbox', { name: CHECK }))
}

describe('ApprovalsScreen — 사업자 중요정보 변경(BIZ-CRIT-APPROVAL-001 §5.3)', () => {
  it('list: kind name in Korean, target "사업자" (no key); detail: target 상호 · 번호, masked before → after with the server classification (DRAFT 대표자 추가 = 일반); no biz_/bcp_/requester key in the DOM', async () => {
    const api = renderScreen()
    const r = await row()
    expect(within(r).getByText('사업자 중요정보 변경')).toBeInTheDocument()
    const panel = await openPanel()
    expect(await within(panel).findByText('대상: 데모 사업자 · 778-12-34567')).toBeInTheDocument()
    // 기대값 변경(ADMIN-BIZ-UI-FB-001 ⑨ — 사용자 Demo 검토 2026-11-29 "항목·변경 전·변경 후 표, 중요 강조"): 목록 줄 '(중요)/(일반)' → 표 행(중요 = '중요' 배지 + 먼저, 일반 = 배지 없음).
    // 값(서버 마스킹 값)·서버 분류(DRAFT 대표자 추가 = 일반)는 그대로.
    const table = await within(panel).findByRole('table', { name: '변경 항목' })
    expect(api.businessApprovalChange).toHaveBeenCalledWith(APR)
    expect(within(table).getAllByRole('row').slice(1).map((r) => within(r).getAllByRole('cell').map((c) => c.textContent))).toEqual([
      ['상호 중요', '데모 사업자', '데모 사업자 새 상호'], ['사업체 전화', '****5678', '****5679'], ['대표자', '—', expect.stringMatching(/^이\*\*/)],
    ])
    for (const key of ['biz_', 'bcp_', REQUESTER]) expect(domOccurrences(document.body, key)).toEqual([])
  })

  it('the change summary is unavailable → the field names from the request snapshot without a classification, with a note', async () => {
    renderScreen({ businessApprovalChange: vi.fn(async () => { throw new ApiError(503, 'MASTER_UNAVAILABLE') }) })
    const panel = await openPanel()
    const list = await within(panel).findByRole('list', { name: '변경 항목' })
    await vi.waitFor(() => expect(within(list).getAllByRole('listitem').map((li) => li.textContent)).toEqual(['상호', '사업체 전화']))
    expect(panel).toHaveTextContent('변경 전후 값을 불러오지 못했습니다')
  })

  it('R-1: a VIEWER / SECURITY_ADMIN (no business view role — D-BIZ-006 ①) gets the field names only — neither the change summary nor the business detail is called', async () => {
    for (const roles of [['VIEWER'], ['SECURITY_ADMIN']]) {
      const api = renderScreen({}, { actorId: 'adm_01JC00000000000000000000W1', roles }, 'pending')
      const panel = await openPanel()
      const list = await within(panel).findByRole('list', { name: '변경 항목' })
      expect(within(list).getAllByRole('listitem').map((li) => li.textContent)).toEqual(['상호', '사업체 전화'])
      expect(panel).toHaveTextContent('대상: 사업자')
      expect(api.businessApprovalChange).not.toHaveBeenCalled()
      expect(api.businessDetail).not.toHaveBeenCalled()
      cleanup()
    }
  })

  it('R-1: a 403 on the change summary falls back to the field names (no classification)', async () => {
    renderScreen({ businessApprovalChange: vi.fn(async () => { throw new ApiError(403, 'FORBIDDEN') }) })
    const panel = await openPanel()
    await vi.waitFor(() => expect(within(within(panel).getByRole('list', { name: '변경 항목' })).getAllByRole('listitem').map((li) => li.textContent)).toEqual(['상호', '사업체 전화']))
  })

  it('a subject correction reads "사업자 중요정보 변경 — 구분·법인번호 정정" with the §3.6 warning; rep=Y shows 대표자 변경(중요)', async () => {
    renderScreen({}, APPROVER, 'pending', item('PENDING', {}, snapshot({ changedFields: ['businessType', 'representatives'], representativeChanged: true, subjectCorrection: true })))
    const panel = await openPanel()
    expect(within(panel).getByText('사업자 중요정보 변경 — 구분·법인번호 정정')).toBeInTheDocument()
    expect(within(panel).getByRole('note', { name: '정정 경고' })).toHaveTextContent('사업체 구분·법인등록번호 정정입니다. 이 사업자에 사업자 계약·가맹점 이력이 생기면 실행되지 않습니다.')
    expect(panel).toHaveTextContent('대표자 변경(중요)')
  })

  it('M-1 근거 보기 (APPROVER·requester): the reference appears only after the click with the audit notice; 403 reads in Korean; hidden for another OPERATOR', async () => {
    const businessApprovalEvidence = vi.fn().mockResolvedValueOnce({ approvalId: APR, evidenceRef: EVIDENCE }).mockRejectedValueOnce(new ApiError(403, 'FORBIDDEN'))
    renderScreen({ businessApprovalEvidence })
    const panel = await openPanel()
    expect(domOccurrences(document.body, EVIDENCE)).toEqual([])
    await user.click(within(panel).getByRole('button', { name: '근거 보기' }))
    expect(businessApprovalEvidence).toHaveBeenCalledWith(APR)
    expect(await within(panel).findByRole('status', { name: '근거 참조' })).toHaveTextContent(`근거 참조: ${EVIDENCE} (열람은 감사 기록에 남습니다)`)
    await user.click(within(panel).getByRole('button', { name: '근거 보기' }))
    await vi.waitFor(() => expect(within(panel).getByRole('status', { name: '근거 참조' })).toHaveTextContent('근거를 볼 권한이 없습니다'))
  })

  it('근거 보기 and 변경 후 원문 보기 are hidden for another OPERATOR', async () => {
    renderScreen({}, { actorId: 'adm_01JC00000000000000000000O2', roles: ['OPERATOR'] }, 'mine')
    const panel = await openPanel()
    expect(within(panel).queryByRole('button', { name: '근거 보기' })).toBeNull()
    expect(within(panel).queryByRole('button', { name: '변경 후 원문 보기' })).toBeNull()
  })

  it('변경 후 원문 보기 (APPROVER, unresolved only): the content appears after the click with the audit notice; 409 APPROVAL_NOT_OPEN reads in Korean', async () => {
    const businessProposalOriginal = vi.fn().mockResolvedValueOnce(ORIGINAL).mockRejectedValueOnce(new ApiError(409, 'APPROVAL_NOT_OPEN'))
    renderScreen({ businessProposalOriginal })
    const panel = await openPanel()
    expect(panel).toHaveTextContent('열람할 때마다 감사 기록에 남습니다')
    expect(domOccurrences(document.body, '김담당')).toEqual([])
    await user.click(within(panel).getByRole('button', { name: '변경 후 원문 보기' }))
    expect(businessProposalOriginal).toHaveBeenCalledWith(APR)
    const original = await within(panel).findByRole('region', { name: '변경 후 원문' })
    expect(original).toHaveTextContent('상호: 데모 사업자 새 상호')
    expect(original).toHaveTextContent('대표자: 홍길동(단독)')
    expect(original).toHaveTextContent('업태: 도소매')
    expect(original).toHaveTextContent('주소: 04524 서울특별시 중구 세종대로 110')
    expect(original).toHaveTextContent('사업체 전화: 02-1234-5679')
    // ADMIN-BIZ-UI-FB-001 B4(T4-13 — D-GOV-028 ② 용어 변경): 제안 원문의 사업자 측 담당자 줄 이름 '사업자 담당자'(옛 '등록 담당자' 없음).
    expect(original).toHaveTextContent('사업자 담당자: ')
    expect(original.textContent).not.toContain('등록 담당자')
    await user.click(within(panel).getByRole('button', { name: '변경 후 원문 보기' }))
    expect(await within(panel).findByRole('alert')).toHaveTextContent('끝난 요청이라 변경 후 원문을 볼 수 없습니다')
  })

  it('m-2: an original read while pending is cleared once the re-read request is no longer unresolved (approved in the dialog)', async () => {
    let status = 'PENDING'
    const approvalDetail = vi.fn(async () => item(status))
    const approve = vi.fn(async () => { status = 'EXECUTED'; return { approvalId: APR, status: 'EXECUTED' } })
    renderScreen({ approvalDetail, approve, businessProposalOriginal: vi.fn(async () => ORIGINAL) })
    const panel = await openPanel()
    await user.click(within(panel).getByRole('button', { name: '변경 후 원문 보기' }))
    await within(panel).findByRole('region', { name: '변경 후 원문' })
    await fillDialog(await openDialog())
    await user.click(within(screen.getByRole('dialog', { name: '사업자 중요정보 변경 승인' })).getByRole('button', { name: '승인' }))
    await vi.waitFor(() => expect(screen.queryByRole('region', { name: '변경 후 원문' })).toBeNull())
    expect(domOccurrences(document.body, '김담당')).toEqual([])
  })

  it('변경 후 원문 보기 is offered to the requester (내 요청)', async () => {
    renderScreen({}, { actorId: REQUESTER, roles: ['OPERATOR'] }, 'mine')
    expect(within(await openPanel()).getByRole('button', { name: '변경 후 원문 보기' })).toBeInTheDocument()
  })

  it('변경 후 원문 보기 hidden on a closed (EXECUTED) request, with the closed-state note', async () => {
    renderScreen({}, APPROVER, 'mine', item('EXECUTED'))
    const panel = await openPanel()
    expect(within(panel).queryByRole('button', { name: '변경 후 원문 보기' })).toBeNull()
    expect(panel).toHaveTextContent('끝난 요청은 변경 후 원문을 볼 수 없습니다(실행된 변경은 사업자 상세에서 확인)')
  })

  it('approve dialog: 승인 disabled until the 대조 check AND a 6-digit code (approval code hint); sends revalidated=true once', async () => {
    const approve = vi.fn(async () => ({ approvalId: APR, status: 'EXECUTED' }))
    renderScreen({ approve })
    const dialog = await openDialog()
    expect(within(dialog).getByLabelText('인증 코드(6자리)')).toHaveAccessibleDescription(/승인용 인증 코드/)
    const confirm = within(dialog).getByRole('button', { name: '승인' })
    expect(confirm).toBeDisabled()
    await user.type(within(dialog).getByLabelText('인증 코드(6자리)'), '123456')
    expect(confirm).toBeDisabled()
    await user.click(within(dialog).getByRole('checkbox', { name: CHECK }))
    expect(confirm).toBeEnabled()
    await user.click(confirm)
    expect(approve).toHaveBeenCalledTimes(1)
    expect(approve).toHaveBeenCalledWith(APR, '123456', { revalidated: true })
  })

  it('m-7 reject needs no 대조 check: the row code (labelled for 거절) and 거절 send (id, code) only', async () => {
    const reject = vi.fn(async () => ({ status: 'REJECTED' }))
    renderScreen({ reject })
    const r = await row()
    expect(within(r).getByLabelText('인증 코드(6자리)')).toHaveAccessibleDescription(/거절할 때/)
    await user.type(within(r).getByLabelText('인증 코드(6자리)'), '654321')
    await user.click(within(r).getByRole('button', { name: '거절' }))
    expect(reject).toHaveBeenCalledWith(APR, '654321')
  })

  it('m-4: the dialog pins the request status it was opened for — re-read WITHDRAWN closes it without sending', async () => {
    const approve = vi.fn(async () => ({ approvalId: APR, status: 'EXECUTED' }))
    renderScreen({ approve, approvalDetail: vi.fn(async () => item('WITHDRAWN')) })
    const dialog = await openDialog()
    await fillDialog(dialog)
    await user.click(within(dialog).getByRole('button', { name: '승인' }))
    expect(approve).not.toHaveBeenCalled()
    expect(screen.queryByRole('dialog', { name: '사업자 중요정보 변경 승인' })).toBeNull()
    expect(await screen.findByRole('alert')).toHaveTextContent('요청 상태가 바뀌어 승인 대화상자를 닫았습니다')
  })

  it('N-1: a second click while the status re-read is in flight sends nothing more (busy before the re-read)', async () => {
    const approve = vi.fn(async () => ({ approvalId: APR, status: 'EXECUTED' }))
    let release: () => void = () => undefined
    const approvalDetail = vi.fn(() => new Promise<ApprovalView>((resolve) => { release = () => resolve(item()) }))
    renderScreen({ approve, approvalDetail })
    const dialog = await openDialog()
    await fillDialog(dialog)
    const confirm = within(dialog).getByRole('button', { name: '승인' })
    await user.click(confirm)
    expect(confirm).toBeDisabled()
    await user.click(confirm)
    release()
    await vi.waitFor(() => expect(approve).toHaveBeenCalledTimes(1))
    expect(approvalDetail).toHaveBeenCalledTimes(1)
  })

  it('outcome unknown: the dialog locks (session-boundary memory); 상태 다시 확인 = EXECUTED closes; no second approve', async () => {
    const approve = vi.fn(async () => { throw new ApiError(503, 'MASTER_OUTCOME_UNKNOWN') })
    let status = 'PENDING'
    const memory = createScreenMemory()
    renderScreen({ approve, approvalDetail: vi.fn(async () => item(status)) }, APPROVER, 'pending', item(), memory)
    const dialog = await openDialog()
    await fillDialog(dialog)
    await user.click(within(dialog).getByRole('button', { name: '승인' }))
    const locked = await within(dialog).findByRole('group', { name: '결과 확인 필요' })
    expect(locked).toHaveTextContent('처리되었는지 알 수 없습니다')
    expect(within(dialog).getByRole('button', { name: '승인' })).toBeDisabled()
    expect(hasUnresolvedRequest(memory)).toBe(true)
    status = 'EXECUTED'
    await user.click(within(locked).getByRole('button', { name: '상태 다시 확인' }))
    await vi.waitFor(() => expect(screen.queryByRole('dialog', { name: '사업자 중요정보 변경 승인' })).toBeNull())
    expect(approve).toHaveBeenCalledTimes(1)
    expect(hasUnresolvedRequest(memory)).toBe(false)
  })

  it('m-7: 상태 다시 확인 = still PENDING unlocks with an empty code field; a new code approves exactly once more', async () => {
    const approve = vi.fn()
      .mockRejectedValueOnce(new ApiError(503, 'MASTER_OUTCOME_UNKNOWN'))
      .mockResolvedValueOnce({ approvalId: APR, status: 'EXECUTED' })
    renderScreen({ approve })
    const dialog = await openDialog()
    await fillDialog(dialog)
    await user.click(within(dialog).getByRole('button', { name: '승인' }))
    const locked = await within(dialog).findByRole('group', { name: '결과 확인 필요' })
    await user.click(within(locked).getByRole('button', { name: '상태 다시 확인' }))
    await vi.waitFor(() => expect(within(dialog).queryByRole('group', { name: '결과 확인 필요' })).toBeNull())
    expect(within(dialog).getByLabelText('인증 코드(6자리)')).toHaveValue('')
    expect(within(dialog).getByRole('button', { name: '승인' })).toBeDisabled()
    await user.type(within(dialog).getByLabelText('인증 코드(6자리)'), '222222')
    await user.click(within(dialog).getByRole('button', { name: '승인' }))
    await vi.waitFor(() => expect(approve).toHaveBeenCalledTimes(2))
    expect(approve).toHaveBeenLastCalledWith(APR, '222222', { revalidated: true })
  })

  it('other kinds keep the inline approve with (id, code) only', async () => {
    const other: ApprovalView = { ...item(), kind: 'ROLE_GRANT', targetKind: 'ADMIN_ACCOUNT', targetActorId: 'adm_T', targetRef: null, grantedRole: 'APPROVER', targetSnapshot: '{}' }
    const approve = vi.fn(async () => ({ approvalId: APR, status: 'EXECUTED' }))
    const api = fakeApi({ approvals: vi.fn(async () => ({ approvals: [other] })), approve })
    render(<ApprovalsScreen api={api} view="pending" canDecide viewer={APPROVER} />)
    const r = await screen.findByRole('row', { name: /역할 부여/ })
    await user.type(within(r).getByLabelText('인증 코드(6자리)'), '123456')
    await user.click(within(r).getByRole('button', { name: '승인' }))
    expect(approve).toHaveBeenCalledWith(APR, '123456')
  })
})
