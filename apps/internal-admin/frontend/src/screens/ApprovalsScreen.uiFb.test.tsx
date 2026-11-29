import { describe, expect, it, vi } from 'vitest'
import { render, screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { ApprovalsScreen } from './ApprovalsScreen'
import type { ApprovalView, BusinessApprovalChange } from '../api/adminApi'
import { createScreenMemory } from '../lib/screenMemory'
import { approvalStatusLabel, labelOf } from '../lib/labels'
import { domOccurrences } from '../test/domScan'
import { fakeApi } from '../test/fakeApi'
import { bizId, individualRegisteredDetail } from '../test/businessFixtures'

/**
 * ADMIN-BIZ-UI-FB-001 B1(사용자 Demo 검토 2026-11-29 — Coordinator 결정 가역 화면 세부, 명시 Demo fixture·운영값 아님):
 * ⑦ 승인 목록 종류 칸 = 이름만(원래 code 줄 없음 — 행 이름도 이름표).
 * ⑧ 승인 화면의 EXECUTED = '승인 완료'(감사 화면은 공용 이름 '실행됨' 그대로 — 승인 전용 이름표).
 * ⑨ 사업자 중요정보 변경 상세 = 표(항목 | 변경 전 | 변경 후), 서버 중요 분류는 '중요' 배지 + 먼저. 값은 서버 마스킹 값 그대로, 목록 항목은 종료·추가를 전·후 칸에.
 * ⑩ 승인자 본인이 요청했거나 본인이 대상인 행은 승인·거절 대신 "본인 요청 — 다른 승인자가 처리합니다"(서버 SELF_APPROVAL 판정은 그대로 — 표시만).
 */
const user = userEvent.setup({ delay: null })
const ME = 'adm_01JC00000000000000000000A1'
const OTHER = 'adm_01JC00000000000000000000R1'
const APPROVER = { actorId: ME, roles: ['APPROVER'] }

const approval = (patch: Partial<ApprovalView> = {}): ApprovalView => ({
  approvalId: 'apr_1', kind: 'PASSWORD_RESET', targetActorId: 'adm_01JC00000000000000000000T1', targetSnapshot: '{}', grantedRole: null, causeApprovalId: null,
  requestedBy: OTHER, requestedByDisplayName: '요청자', requestedAt: '2026-11-28T00:00:00Z', expiresAt: '2026-11-29T00:00:00Z', status: 'PENDING',
  decidedBy: null, decidedByDisplayName: null, decidedAt: null, resultCode: null, ...patch,
})
const renderInbox = (items: ApprovalView[], view: 'pending' | 'mine' = 'pending', overrides: Parameters<typeof fakeApi>[0] = {}) => {
  const api = fakeApi({ approvals: vi.fn(async () => ({ approvals: items })), approvalDetail: vi.fn(async (id: string) => items.find((i) => i.approvalId === id)!), ...overrides })
  render(<ApprovalsScreen api={api} view={view} canDecide={view === 'pending'} viewer={APPROVER} memory={createScreenMemory()} />)
  return api
}

describe('ADMIN-BIZ-UI-FB-001 ⑦ 승인 목록 종류 칸', () => {
  it('종류는 이름만 — 원래 code 글자 없음, 행 이름도 이름표(종류·상태)', async () => {
    renderInbox([approval()])
    const row = await screen.findByRole('row', { name: /비밀번호 재설정/ })
    expect(row.querySelector('td small')).toBeNull()
    expect(domOccurrences(row, 'PASSWORD_RESET')).toEqual([])
    expect(row.getAttribute('aria-label')).not.toMatch(/PASSWORD_RESET|PENDING/)
    expect(row).toHaveAccessibleName(/비밀번호 재설정 .* 대기$/)
  })
})

describe('ADMIN-BIZ-UI-FB-001 ⑧ EXECUTED 이름표', () => {
  it('승인 이름표는 EXECUTED = 승인 완료, 나머지는 공용 이름; 공용 이름(감사)은 실행됨 그대로', () => {
    expect(approvalStatusLabel('EXECUTED')).toBe('승인 완료')
    expect(approvalStatusLabel('PENDING')).toBe(labelOf('PENDING'))
    expect(approvalStatusLabel('REJECTED')).toBe(labelOf('REJECTED'))
    expect(labelOf('EXECUTED')).toBe('실행됨')
  })

  // 리뷰 N-5: 상세의 결과 머리 글자도 배지와 같은 '승인 완료 — …'.
  it('N-5: 소유 서비스 상세 결과 머리 = "승인 완료 — 취소 참조 …"(실행됨 아님)', async () => {
    const executed = approval({ approvalId: 'apr_O', kind: 'OPERATOR_CORRECTION_CANCEL', targetKind: 'PAYMENT', targetActorId: null, targetRef: 'pay_1', status: 'EXECUTED',
      decidedBy: OTHER, decidedByDisplayName: '승인자', decidedAt: '2026-11-28T01:00:00Z',
      owner: {
        amountMinor: 7000, currency: 'KRW', purposeKind: 'INCIDENT_OR_RECON_CORRECTION', pinnedTarget: { paymentId: 'pay_1' }, approvedAt: '2026-11-28T01:00:00Z', executeBefore: null,
        attemptCount: 1, nextAttemptAt: null, lastResponseAt: null, lastFailure: null, integrityFlag: null, resendHaltedReason: null, ownerResultCode: null, ownerReference: 'pcn_1',
      } })
    renderInbox([executed], 'mine')
    await user.click(within(await screen.findByRole('row', { name: /승인 완료/ })).getByRole('button', { name: '상세' }))
    const panel = await screen.findByRole('region', { name: '소유 서비스 실행 상세' })
    expect(panel).toHaveTextContent('승인 완료 — 취소 참조 pcn_1')
    expect(panel).not.toHaveTextContent('실행됨')
  })

  it('내 요청 목록의 실행된 요청은 "승인 완료"', async () => {
    renderInbox([approval({ status: 'EXECUTED', decidedBy: OTHER, decidedByDisplayName: '승인자', decidedAt: '2026-11-28T01:00:00Z' })], 'mine')
    const row = await screen.findByRole('row', { name: /승인 완료/ })
    expect(within(row).getByText('승인 완료')).toBeInTheDocument()
    expect(within(row).queryByText('실행됨')).toBeNull()
  })
})

describe('ADMIN-BIZ-UI-FB-001 ⑨ 사업자 중요정보 변경 상세 표', () => {
  const SUMMARY: BusinessApprovalChange = {
    approvalId: 'apr_B', importantFields: ['representatives'],
    changes: [
      { field: 'registration.phoneNumber', before: '****5678', after: '****5679' },
      { field: 'representatives', ended: [{ name: '홍**', type: 'SOLE', order: 1 }], added: [{ name: '이**', type: 'JOINT', order: 1 }] },
      { field: 'registration.englishName', after: 'DEMO' },
    ],
  }
  const business = approval({
    approvalId: 'apr_B', kind: 'BUSINESS_CRITICAL_CHANGE', targetKind: 'BUSINESS', targetActorId: null, targetRef: bizId(1),
    targetSnapshot: JSON.stringify({ changedFields: ['registration.phoneNumber', 'representatives', 'registration.englishName'], representativeChanged: true, subjectCorrection: false }),
  })

  it('표 항목 | 변경 전 | 변경 후 — 중요 행 먼저 + "중요" 배지, 값은 서버 마스킹 값 그대로, 목록 항목은 종료/추가를 전·후 칸에, 이전 값이 없으면 "—"', async () => {
    renderInbox([business], 'pending', { businessDetail: vi.fn(async () => individualRegisteredDetail(1)), businessApprovalChange: vi.fn(async () => SUMMARY) })
    await user.click(within(await screen.findByRole('row', { name: /사업자 중요정보 변경/ })).getByRole('button', { name: '상세' }))
    const panel = await screen.findByRole('region', { name: '사업자 중요정보 변경 승인 상세' })
    const table = await within(panel).findByRole('table', { name: '변경 항목' })
    expect(within(table).getAllByRole('columnheader').map((h) => h.textContent)).toEqual(['항목', '변경 전', '변경 후'])
    const rows = within(table).getAllByRole('row').slice(1).map((r) => within(r).getAllByRole('cell').map((c) => c.textContent))
    expect(rows).toEqual([
      ['대표자 중요', '홍**(단독)', '이**(공동)'],
      ['사업체 전화', '****5678', '****5679'],
      ['영문 상호', '—', 'DEMO'],
    ])
    expect(within(within(table).getAllByRole('row')[1]!).getByText('중요')).toBeInTheDocument()
    expect(domOccurrences(document.body, 'biz_')).toEqual([])
  })
})

describe('ADMIN-BIZ-UI-FB-001 ⑩ 본인 요청·본인 대상 승인 버튼 숨김', () => {
  it('내가 요청한 행: 승인·거절·인증 코드 칸 없이 안내; 다른 사람 요청은 그대로', async () => {
    renderInbox([approval({ approvalId: 'apr_mine', requestedBy: ME }), approval({ approvalId: 'apr_other', kind: 'ACCOUNT_UNLOCK' })])
    const mine = await screen.findByRole('row', { name: /비밀번호 재설정/ })
    expect(within(mine).queryByRole('button', { name: '승인' })).toBeNull()
    expect(within(mine).queryByRole('button', { name: '거절' })).toBeNull()
    expect(within(mine).queryByLabelText('인증 코드(6자리)')).toBeNull()
    expect(within(mine).getByText('본인 요청 — 다른 승인자가 처리합니다')).toBeInTheDocument()
    const other = screen.getByRole('row', { name: /잠금 해제/ })
    expect(within(other).getByRole('button', { name: '승인' })).toBeInTheDocument()
    expect(within(other).getByRole('button', { name: '거절' })).toBeInTheDocument()
  })

  it('내가 대상인 역할 부여: 승인·거절 없이 안내', async () => {
    renderInbox([approval({ kind: 'ROLE_GRANT', targetKind: 'ADMIN_ACCOUNT', targetActorId: ME, grantedRole: 'SECURITY_ADMIN' })])
    const row = await screen.findByRole('row', { name: /역할 부여/ })
    expect(within(row).queryByRole('button', { name: '승인' })).toBeNull()
    expect(within(row).queryByRole('button', { name: '거절' })).toBeNull()
    expect(within(row).getByText('본인 대상 요청 — 다른 승인자가 처리합니다')).toBeInTheDocument()
  })

  it('사업자 중요정보 변경을 내가 요청했으면 "승인…" 대화상자 버튼도 없다', async () => {
    const business = approval({ kind: 'BUSINESS_CRITICAL_CHANGE', targetKind: 'BUSINESS', targetActorId: null, targetRef: bizId(1), requestedBy: ME,
      targetSnapshot: JSON.stringify({ changedFields: ['displayName'], representativeChanged: false, subjectCorrection: false }) })
    renderInbox([business])
    const row = await screen.findByRole('row', { name: /사업자 중요정보 변경/ })
    expect(within(row).queryByRole('button', { name: '승인…' })).toBeNull()
    expect(within(row).getByRole('button', { name: '상세' })).toBeInTheDocument()
  })
})
