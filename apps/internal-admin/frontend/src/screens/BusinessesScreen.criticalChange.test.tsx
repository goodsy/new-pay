import { describe, expect, it, vi } from 'vitest'
import { render, screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { BusinessesScreen } from './BusinessesScreen'
import type { BusinessDetail, BusinessHistoryEntry } from '../api/adminApi'
import { createScreenMemory } from '../lib/screenMemory'
import { domOccurrences } from '../test/domScan'
import { apiError, fakeApi } from '../test/fakeApi'
import { bizId, HISTORY, individualRegisteredDetail, listItemOf, PENDING_AT, withAdvisory } from '../test/businessFixtures'

/**
 * BIZ-CRIT-APPROVAL-001 §5.3·§3.5·§3.7 (S4) — 사업자 상세: 중요정보 변경 승인 대기 배지(상태·요청 시각만 — 내용·요청자 없음), 변경 이력의 1인 근거 '근거 있음' + [근거 보기]
 * (APPROVER 또는 그 저장의 요청자 — 표시만, 판정·감사는 서버). 근거 원문은 [근거 보기] 전에는 DOM에 없다. 값은 명시 Demo fixture.
 */
const user = userEvent.setup({ delay: null })
const ME = 'adm_01JC00000000000000000000V1'
const OTHER = 'adm_01JC00000000000000000000V9'
const EVIDENCE = 'REG-DOC/2026-77'
const entry = (seq: number, actor: string, evidence?: 'PRESENT' | 'ABSENT'): BusinessHistoryEntry => ({
  seq, changeType: 'BusinessProfileUpdated', actorRef: `admin:${actor}`, occurredAt: '2026-11-20T02:00:00.000Z', reason: '등록 정보 수정',
  changes: [{ field: 'displayName', before: '데모 사업자 (구)', after: '데모 사업자' }], ...(evidence ? { evidence } : {}),
})

function renderScreen(detail: BusinessDetail, overrides: Parameters<typeof fakeApi>[0] = {}, opts: { canEdit?: boolean; canViewEvidence?: boolean } = {}) {
  const api = fakeApi({ searchBusinesses: vi.fn(async () => ({ items: [listItemOf(detail)], next: null })), businessDetail: vi.fn(async () => detail), ...overrides })
  const view = render(
    <BusinessesScreen api={api} memory={createScreenMemory()} canEdit={opts.canEdit ?? true} canViewEvidence={opts.canViewEvidence ?? false} actorId={ME} onContinue={vi.fn()}
      handoffState={() => 'empty'} />,
  )
  return { api, view }
}
const openDetail = async () => {
  await user.click(await screen.findByRole('button', { name: '데모 사업자 상세' }))
  return screen.findByRole('region', { name: '사업자 상세' })
}

describe('BusinessesScreen — 중요정보 변경 승인 대기·변경 이력 근거(BIZ-CRIT-APPROVAL-001 §5.3)', () => {
  it('pending: 배지 "중요정보 변경 승인 대기 중" + 요청 시각(KST) and the form buttons are disabled; no content or requester is shown', async () => {
    const detail = withAdvisory(individualRegisteredDetail(), 'APPROVAL', 'BLOCKED', { status: 'PENDING', requestedAt: PENDING_AT })
    const { view } = renderScreen(detail)
    const section = await openDetail()
    const badge = await within(section).findByRole('status', { name: '중요정보 변경 승인 대기' })
    expect(badge).toHaveTextContent('중요정보 변경 승인 대기 중')
    expect(badge).toHaveTextContent('요청 2026-11-28 10:00')
    expect(badge).toHaveTextContent("철회는 승인함 '내 요청'에서")
    await screen.findByRole('region', { name: '사업자 정보 편집' })
    expect(screen.getByRole('button', { name: '저장' })).toBeDisabled()
    expect(domOccurrences(view.container, 'biz_')).toEqual([])
    expect(domOccurrences(view.container, 'apr_')).toEqual([])
  })

  it('history: 근거 있음 on PRESENT rows only; [근거 보기] for the recorder (and an APPROVER); the reference appears only after the click, with the audit notice', async () => {
    const businessChangeEvidence = vi.fn(async () => ({ historyId: 51, evidenceRef: EVIDENCE, recordedBy: `admin:${ME}`, recordedAt: '2026-11-20T02:00:00.000Z' }))
    const { view } = renderScreen(withAdvisory(individualRegisteredDetail(), 'APPROVAL', 'BLOCKED'), {
      businessHistory: vi.fn(async () => ({ items: [...HISTORY, entry(51, ME, 'PRESENT'), entry(52, OTHER, 'PRESENT'), entry(53, ME, 'ABSENT')], nextAfter: null })),
      businessChangeEvidence,
    })
    await openDetail()
    await user.click(screen.getByRole('tab', { name: '변경 이력' }))
    const table = await screen.findByRole('table', { name: '변경 이력' })
    const rows = within(table).getAllByRole('row').slice(1)
    await vi.waitFor(() => expect(rows.length).toBe(5))
    expect(rows.map((r) => within(r).queryByText('근거 있음') !== null)).toEqual([false, false, true, true, false])
    expect(rows.map((r) => within(r).queryByRole('button', { name: '근거 보기' }) !== null)).toEqual([false, false, true, false, false])
    expect(domOccurrences(view.container, EVIDENCE)).toEqual([])
    await user.click(within(rows[2]!).getByRole('button', { name: '근거 보기' }))
    expect(businessChangeEvidence).toHaveBeenCalledWith(bizId(1), 51)
    const shown = await screen.findByRole('status', { name: '근거 참조' })
    expect(shown).toHaveTextContent(`근거 참조: ${EVIDENCE}`)
    expect(shown).toHaveTextContent('열람은 감사 기록에 남습니다')
  })

  it('history: an APPROVER sees [근거 보기] on every PRESENT row; 403 and 404 read in Korean', async () => {
    const businessChangeEvidence = vi.fn().mockRejectedValueOnce(apiError(403, 'FORBIDDEN')).mockRejectedValueOnce(apiError(404, 'NOT_FOUND'))
    renderScreen(withAdvisory(individualRegisteredDetail(), 'APPROVAL', 'BLOCKED'), {
      businessHistory: vi.fn(async () => ({ items: [entry(51, ME, 'PRESENT'), entry(52, OTHER, 'PRESENT')], nextAfter: null })),
      businessChangeEvidence,
    }, { canEdit: false, canViewEvidence: true })
    await openDetail()
    await user.click(screen.getByRole('tab', { name: '변경 이력' }))
    const table = await screen.findByRole('table', { name: '변경 이력' })
    await vi.waitFor(() => expect(within(table).getAllByRole('button', { name: '근거 보기' })).toHaveLength(2))
    await user.click(within(table).getAllByRole('button', { name: '근거 보기' })[0]!)
    expect(await screen.findByRole('status', { name: '근거 참조' })).toHaveTextContent('근거를 볼 권한이 없습니다')
    await user.click(within(table).getAllByRole('button', { name: '근거 보기' })[1]!)
    await vi.waitFor(() => expect(screen.getByRole('status', { name: '근거 참조' })).toHaveTextContent('근거는 승인함의 해당 승인 기록에서 볼 수 있습니다'))
  })
})
