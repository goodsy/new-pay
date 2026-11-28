import { describe, expect, it, vi } from 'vitest'
import { render, screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { BusinessProfileFormScreen } from './BusinessProfileFormScreen'
import { ApiError } from '../api/client'
import type { BusinessDetail } from '../api/adminApi'
import { createScreenMemory } from '../lib/screenMemory'
import { domOccurrences } from '../test/domScan'
import { fakeApi } from '../test/fakeApi'
import {
  bizId, commandSucceeded, corporationRegisteredWithoutHistory, draftMinimalDetail, individualRegisteredDetail, PENDING_AT, withAdvisory,
} from '../test/businessFixtures'

/**
 * BIZ-CRIT-APPROVAL-001 §5.3·§3.5·§3.6 (S4) — 사업자 기본정보 수정 폼의 2인 승인 경로. 서버 advisory(`criticalChangeMode`·`subjectCorrection`)와 화면 판정(중요정보·정정)으로
 * 버튼이 '저장'(1인) / '승인 요청'(2인)으로 바뀐다. 2인 경로는 '근거 참조' 필수, 이력 없는 임시저장(1인)은 '근거 참조(선택)'. 정정 경고·차단 잠금·1인 409 code별 안내·대기 중 비활성.
 * 값은 명시 Demo fixture(운영값 아님). 판정 권위는 서버(MASTER — 사업자 행 잠금 뒤).
 */
const user = userEvent.setup({ delay: null })
const field = (label: string) => screen.getByLabelText(label)
const press = async (name: string) => user.click(screen.getByRole('button', { name }))
const paste = async (label: string, value: string) => {
  await user.click(field(label))
  await user.paste(value)
}
const replace = async (label: string, value: string) => {
  await user.clear(field(label))
  if (value !== '') await paste(label, value)
}
function ids() {
  let n = 0
  return () => (++n).toString(16).padStart(32, '0')
}
const APPROVAL_ID = 'apr_01JC0000000000000000000001'
const EVIDENCE = 'BIZ-DOC/2026-0001#p1'
const BLOCKED_TEXT = '이 사업자에는 사업자 계약 또는 가맹점 이력이 있어 사업체 구분·법인등록번호를 바꿀 수 없습니다. 사업자가 실제로 바뀌었다면 새 사업자로 등록하고 계약 절차를 진행하세요. 저장된 정보가 잘못 입력된 경우는 별도 데이터 정정 절차로 처리합니다.'

type Overrides = Parameters<typeof fakeApi>[0]
function renderEdit(detail: BusinessDetail, overrides: Overrides = {}, extra: { onRequested?: (id: string) => void } = {}) {
  const api = fakeApi(overrides)
  const onSaved = vi.fn()
  const onReload = vi.fn()
  const memory = createScreenMemory()
  const view = render(
    <BusinessProfileFormScreen api={api} mode={{ kind: 'edit', detail }} memory={memory} newSubmissionId={ids()} onSaved={onSaved} onOpenBusiness={vi.fn()} onReload={onReload}
      onCancel={vi.fn()} onRequested={extra.onRequested} />,
  )
  return { api, onSaved, onReload, view, memory }
}
const saveButtons = () => within(screen.getByRole('group', { name: '저장' })).getAllByRole('button').map((b) => b.textContent)

describe('BusinessProfileFormScreen — 사업자 중요정보 변경 2인 승인(BIZ-CRIT-APPROVAL-001 §5.3)', () => {
  it('APPROVAL mode + 중요정보: 저장 → 승인 요청, the notice, 근거 참조 required; success = "승인 요청을 보냈습니다", form back to the stored values, onRequested; no biz_ in the DOM', async () => {
    const onRequested = vi.fn()
    const { api, view } = renderEdit(withAdvisory(individualRegisteredDetail(), 'APPROVAL', 'BLOCKED'), {
      requestBusinessCriticalChange: vi.fn(async () => ({ approvalId: APPROVAL_ID })), updateBusiness: vi.fn(async () => commandSucceeded(bizId(1))),
    }, { onRequested })
    expect(saveButtons()).toEqual(['저장', '취소'])
    await replace('상호', '데모 사업자 새 상호')
    expect(saveButtons()).toEqual(['승인 요청', '취소'])
    expect(screen.getByRole('note', { name: '승인 필요 안내' })).toHaveTextContent('상호·대표자 등 중요정보는 다른 승인자가 승인해야 반영됩니다. 승인 전까지 지금 정보가 유지됩니다.')
    await paste('사유 및 비고', '상호 변경 신고')
    await press('승인 요청')
    expect(api.requestBusinessCriticalChange).not.toHaveBeenCalled()
    expect(field('근거 참조')).toHaveAccessibleDescription('필수 입력입니다.')
    await paste('근거 참조', EVIDENCE)
    await press('승인 요청')
    expect(api.updateBusiness).not.toHaveBeenCalled()
    const [businessId, body] = vi.mocked(api.requestBusinessCriticalChange).mock.calls[0]!
    expect(businessId).toBe(bizId(1))
    expect(Object.keys(body).sort()).toEqual(['addresses', 'businessType', 'categories', 'contacts', 'displayName', 'evidenceRef', 'reason', 'registration', 'representatives', 'submissionId', 'version'])
    expect(body).toMatchObject({ submissionId: '1'.padStart(32, '0'), version: 3, reason: '상호 변경 신고', evidenceRef: EVIDENCE, displayName: '데모 사업자 새 상호' })
    expect(await screen.findByRole('status', { name: '승인 요청 결과' })).toHaveTextContent('승인 요청을 보냈습니다')
    expect(field('상호')).toHaveValue('데모 사업자')
    expect(onRequested).toHaveBeenCalledWith(bizId(1))
    expect(domOccurrences(view.container, 'biz_')).toEqual([])
    expect(domOccurrences(view.container, 'apr_')).toEqual([])
  })

  it('a general change only stays on 저장 (1-person) even in APPROVAL mode, without 근거 참조', async () => {
    const { api } = renderEdit(withAdvisory(individualRegisteredDetail(), 'APPROVAL', 'BLOCKED'), { updateBusiness: vi.fn(async () => commandSucceeded(bizId(1))) })
    await replace('사업체 이메일(선택)', 'biz.demo@example.test')
    expect(saveButtons()).toEqual(['저장', '취소'])
    expect(screen.queryByLabelText('근거 참조')).toBeNull()
    expect(screen.queryByLabelText('근거 참조(선택)')).toBeNull()
    await press('저장')
    expect(Object.keys(vi.mocked(api.updateBusiness).mock.calls[0]![1])).not.toContain('evidenceRef')
  })

  it('근거 참조 rules before sending: card-number shaped or a bad format is refused on screen; the server fieldError for evidenceRef lands on the field', async () => {
    const send = vi.fn().mockRejectedValueOnce(new ApiError(400, 'INVALID_INPUT', undefined, [{ path: 'evidenceRef', code: 'CARD_NUMBER_PATTERN' }]))
    const { api } = renderEdit(withAdvisory(individualRegisteredDetail(), 'APPROVAL', 'BLOCKED'), { requestBusinessCriticalChange: send })
    await replace('상호', '데모 사업자 2')
    await paste('사유 및 비고', '상호 변경 신고')
    await paste('근거 참조', '4111 1111 1111 1111')
    await press('승인 요청')
    expect(field('근거 참조')).toHaveAccessibleDescription(/카드 번호처럼 보이는/)
    await replace('근거 참조', '근거 문서 1번')
    await press('승인 요청')
    expect(field('근거 참조')).toHaveAccessibleDescription(/영문·숫자/)
    expect(api.requestBusinessCriticalChange).not.toHaveBeenCalled()
    await replace('근거 참조', 'DOC-7')
    await press('승인 요청')
    expect(await screen.findByLabelText('근거 참조')).toHaveAccessibleDescription(/카드 번호처럼 보이는/)
  })

  it('approval-request 409s read in Korean: DUPLICATE_UNRESOLVED, APPROVAL_NOT_REQUIRED, SUBJECT_CHANGE_NOT_ALLOWED; 503 outcome unknown locks the form and resends the same submissionId', async () => {
    const send = vi.fn()
      .mockRejectedValueOnce(new ApiError(409, 'DUPLICATE_UNRESOLVED'))
      .mockRejectedValueOnce(new ApiError(409, 'BUSINESS_CHANGE_APPROVAL_NOT_REQUIRED'))
      .mockRejectedValueOnce(new ApiError(409, 'BUSINESS_SUBJECT_CHANGE_NOT_ALLOWED'))
      .mockRejectedValueOnce(new ApiError(503, 'MASTER_OUTCOME_UNKNOWN'))
      .mockResolvedValueOnce({ approvalId: APPROVAL_ID })
    renderEdit(withAdvisory(individualRegisteredDetail(), 'APPROVAL', 'BLOCKED'), { requestBusinessCriticalChange: send })
    await replace('상호', '데모 사업자 2')
    await paste('사유 및 비고', '상호 변경 신고')
    await paste('근거 참조', EVIDENCE)
    await press('승인 요청')
    expect(await screen.findByRole('alert')).toHaveTextContent('이 사업자에 이미 처리 중인 중요정보 변경 승인 요청이 있습니다')
    await press('승인 요청')
    await vi.waitFor(() => expect(screen.getByRole('alert')).toHaveTextContent('이 변경은 승인 없이 저장할 수 있습니다'))
    await press('승인 요청')
    await vi.waitFor(() => expect(screen.getByRole('alert')).toHaveTextContent('사업체 구분·법인등록번호를 바꿀 수 없습니다'))
    await press('승인 요청')
    expect(await screen.findByRole('group', { name: '결과 확인 필요' })).toBeInTheDocument()
    expect(field('상호')).toBeDisabled()
    const sentIds = () => send.mock.calls.map((c) => (c[1] as { submissionId: string }).submissionId)
    await press('같은 내용 다시 보내기')
    expect(await screen.findByRole('status', { name: '승인 요청 결과' })).toHaveTextContent('승인 요청을 보냈습니다')
    expect(sentIds().slice(3)).toEqual([sentIds()[3], sentIds()[3]])
  })

  it('m-5: a resend after an unknown outcome answered 409 DUPLICATE_UNRESOLVED / PROPOSAL_ALREADY_USED says the first request may have been received and re-reads the detail', async () => {
    for (const code of ['DUPLICATE_UNRESOLVED', 'PROPOSAL_ALREADY_USED'] as const) {
      const onRequested = vi.fn()
      const send = vi.fn().mockRejectedValueOnce(new ApiError(503, 'MASTER_OUTCOME_UNKNOWN')).mockRejectedValueOnce(new ApiError(409, code))
      const { view } = renderEdit(withAdvisory(individualRegisteredDetail(), 'APPROVAL', 'BLOCKED'), { requestBusinessCriticalChange: send }, { onRequested })
      await replace('상호', '데모 사업자 2')
      await paste('사유 및 비고', '상호 변경 신고')
      await paste('근거 참조', EVIDENCE)
      await press('승인 요청')
      await screen.findByRole('group', { name: '결과 확인 필요' })
      await press('같은 내용 다시 보내기')
      expect(await screen.findByRole('alert')).toHaveTextContent("앞 요청이 접수됐을 수 있습니다 — 승인함 '내 요청'에서 확인하세요.")
      expect(onRequested).toHaveBeenCalledWith(bizId(1))
      view.unmount()
    }
  })

  it('SINGLE mode (이력 없는 임시저장): 1-person 임시저장 with an optional 근거 참조(선택) — sent only when typed, never required', async () => {
    const detail = withAdvisory(draftMinimalDetail(), 'SINGLE', 'ALLOWED_SINGLE')
    const { api } = renderEdit(detail, { updateBusiness: vi.fn(async () => commandSucceeded(bizId(2))) })
    expect(screen.queryByLabelText('근거 참조(선택)')).toBeNull()
    await replace('상호', '임시 사업자 정정')
    expect(saveButtons()).toEqual(['임시저장', '등록 완료', '취소'])
    expect(screen.queryByLabelText('근거 참조')).toBeNull()
    expect(field('근거 참조(선택)')).toBeInTheDocument()
    await paste('사유 및 비고', '등록 정보 수정')
    await press('임시저장')
    expect(Object.keys(vi.mocked(api.updateBusiness).mock.calls[0]![1])).not.toContain('evidenceRef')
    await replace('상호', '임시 사업자 정정 2')
    await paste('사유 및 비고', '등록 정보 수정')
    await paste('근거 참조(선택)', 'REG-DOC/9')
    await press('임시저장')
    expect(vi.mocked(api.updateBusiness).mock.calls.at(-1)![1]).toMatchObject({ evidenceRef: 'REG-DOC/9' })
  })

  it('subjectCorrection ALLOWED_WITH_APPROVAL: changing 사업체 구분 shows the correction warning and goes to 승인 요청', async () => {
    renderEdit(corporationRegisteredWithoutHistory())
    expect(screen.queryByRole('note', { name: '정정 안내' })).toBeNull()
    await user.click(screen.getByRole('radio', { name: '개인' }))
    expect(screen.getByRole('note', { name: '정정 안내' })).toHaveTextContent('사업체 구분·법인등록번호 정정입니다. 승인 요청으로만 반영되며, 승인 전에 이 사업자에 사업자 계약·가맹점 이력이 생기면 실행되지 않습니다.')
    expect(saveButtons()).toEqual(['승인 요청', '취소'])
  })

  it('subjectCorrection BLOCKED: 구분 radios and the stored 법인등록번호 are locked with the §3.6 guidance; a first 법인등록번호 entry stays open', async () => {
    const blocked = withAdvisory({ ...corporationRegisteredWithoutHistory(), business: { ...corporationRegisteredWithoutHistory().business, merchantCount: 1 } }, 'APPROVAL', 'BLOCKED')
    const first = renderEdit(blocked)
    expect(screen.getByRole('radio', { name: '개인' })).toBeDisabled()
    expect(screen.getByRole('radio', { name: '법인' })).toBeDisabled()
    expect(field('법인등록번호')).toHaveAttribute('readonly')
    expect(screen.getByRole('note', { name: '사업체 구분·법인등록번호 변경 불가' })).toHaveTextContent(BLOCKED_TEXT)
    first.view.unmount()

    const noCorp = withAdvisory({ ...blocked, registration: { ...blocked.registration, corporateRegistrationNumber: null } }, 'APPROVAL', 'BLOCKED')
    renderEdit(noCorp)
    expect(field('법인등록번호')).not.toHaveAttribute('readonly')
    expect(screen.getByRole('radio', { name: '개인' })).toBeDisabled()
  })

  it('1-person 409s read in Korean: APPROVAL_REQUIRED (with 다시 불러오기), SUBJECT_CHANGE_NOT_ALLOWED, BUSINESS_CHANGE_PENDING', async () => {
    const send = vi.fn()
      .mockRejectedValueOnce(new ApiError(409, 'BUSINESS_CRITICAL_CHANGE_APPROVAL_REQUIRED'))
      .mockRejectedValueOnce(new ApiError(409, 'BUSINESS_SUBJECT_CHANGE_NOT_ALLOWED'))
      .mockRejectedValueOnce(new ApiError(409, 'BUSINESS_CHANGE_PENDING'))
    const { onReload } = renderEdit(withAdvisory(draftMinimalDetail(), 'SINGLE', 'ALLOWED_SINGLE'), { updateBusiness: send })
    await replace('상호', '임시 사업자 정정')
    await paste('사유 및 비고', '등록 정보 수정')
    await press('임시저장')
    expect(await screen.findByRole('alert')).toHaveTextContent("이 변경은 다른 승인자의 승인이 필요합니다. 다시 불러온 뒤 '승인 요청'으로 보내세요.")
    await press('다시 불러오기')
    expect(onReload).toHaveBeenCalledTimes(1)
    await press('임시저장')
    await vi.waitFor(() => expect(screen.getByRole('alert')).toHaveTextContent('사업체 구분·법인등록번호를 바꿀 수 없습니다'))
    await press('임시저장')
    await vi.waitFor(() => expect(screen.getByRole('alert')).toHaveTextContent('중요정보 변경 승인 대기 중인 요청이 있어 저장할 수 없습니다'))
  })

  it('a pending critical change disables 저장·임시저장·등록 완료·승인 요청 with a notice (status and requested time only)', async () => {
    const pending = { status: 'PENDING', requestedAt: PENDING_AT }
    const first = renderEdit(withAdvisory(individualRegisteredDetail(), 'APPROVAL', 'BLOCKED', pending))
    await replace('사업체 이메일(선택)', 'biz.demo@example.test')
    expect(screen.getByRole('button', { name: '저장' })).toBeDisabled()
    expect(screen.getByRole('note', { name: '승인 대기 안내' })).toHaveTextContent(
      "중요정보 변경 승인 대기 중입니다. 승인·거절·철회될 때까지 수정·등록 완료를 할 수 없습니다. 요청 철회는 승인함 '내 요청'에서 할 수 있습니다.",
    )
    // S4 리뷰 m-7: 중요정보를 바꿔 '승인 요청'이 되어도 막혀 있다.
    await replace('상호', '데모 사업자 2')
    expect(screen.getByRole('button', { name: '승인 요청' })).toBeDisabled()
    first.view.unmount()

    renderEdit(withAdvisory(draftMinimalDetail(), 'SINGLE', 'ALLOWED_SINGLE', pending))
    await replace('상호', '임시 사업자 정정')
    expect(screen.getByRole('button', { name: '임시저장' })).toBeDisabled()
    expect(screen.getByRole('button', { name: '등록 완료' })).toBeDisabled()
  })

  it('no advisory in the document (section unavailable): REGISTERED falls back to the 2-person path for 중요정보 (server stays the authority)', async () => {
    renderEdit(withAdvisory(individualRegisteredDetail(), null, null))
    await replace('상호', '데모 사업자 2')
    expect(saveButtons()).toEqual(['승인 요청', '취소'])
  })
})
