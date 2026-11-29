import { useState } from 'react'
import type { AdminApi, BusinessDetail, RegistrationOutcome } from '../api/adminApi'
import { KstTime } from '../components/DataBits'
import { DetailRow as Row } from '../components/DetailCard'
import { FormRow } from '../components/FormRow'
import { ErrorNotice, StatusNotice, WarningNote } from '../components/Notice'
import { REJECTION_MESSAGES } from '../components/RegistrationStep'
import { SalesManagerPicker } from '../components/SalesManagerPicker'
import { Button } from '../components/ui/button'
import { Textarea } from '../components/ui/textarea'
import type { ConsoleErrorCode } from '../errors/errorCodes'
import { ERROR_MESSAGES } from '../errors/messages'
import { COMMAND_RATE_LIMITED, fieldErrorMessage, internalManagerText, reasonError } from '../lib/businessProfile'
import { useRemembered, type ScreenMemory } from '../lib/screenMemory'
import { useUnknownLockedSubmission } from '../lib/useUnknownLockedSubmission'
import { ApiError } from '../api/client'

/**
 * 사업자 상세 '등록·영업 담당자'(ADMIN-BIZ-UI-FB-001 B4 — 명세 rev 0.3a §4.3·§4.5·§4.7, D-GOV-028 ②·D-GOV-029 ②):
 * - 등록 담당자 = 사업자를 처음 저장한 운영자(자동 — 바뀌지 않음), 영업 담당자 = 지정한 활성 운영자. 값은 ADMIN 투영(표시명 · 'Demo seed' · '시스템(이관)' · '확인 불가') — 계정 키 없음.
 *   영업 담당자가 비활성·운영자 역할 없음이면 '재지정 필요'를 보인다(자동 해제 없음 — BR-BIZ-421). 이 사업자의 계약 접수 '계약 담당자'와 별개다(BR-BIZ-405).
 * - [canEdit](OPERATOR — 표시만, 판정은 서버): 지정·변경(활성 운영자 목록 — 불투명 참조), 해제는 경과 규정 사업자만(새 등록 완료 사업자는 해제 불가 — BR-BIZ-423). 사용중지·종료 사업자는 버튼 없음.
 *   기대 순번 = 상세 `latestAssignmentSeq`(그 사이 바뀌면 서버 거절 '그 사이 바뀌었습니다'). 결과 불명은 입력 잠금 + 같은 submissionId 재전송(App 메모리 — 브라우저 저장소 아님).
 *   성공·거절 뒤 상세를 다시 읽는다([onChanged]). 사업자 정보(version)는 바뀌지 않아 열린 수정 폼은 그대로다.
 */
interface Props {
  detail: BusinessDetail
  api: AdminApi
  memory: ScreenMemory
  canEdit: boolean
  newSubmissionId: () => string
  onSessionEnded?: (code: ConsoleErrorCode) => void
  onChanged: () => void
}

type Editor = { mode: 'assign' | 'release'; managerRef: string; reason: string }

export function BusinessSalesManagerSection({ detail, api, memory, canEdit, newSubmissionId, onSessionEnded, onChanged }: Props) {
  const businessId = detail.business.businessId
  const key = `salesManager.${businessId}`
  const [editor, setEditor] = useRemembered<Editor | null>(memory, `${key}.editor`, null)
  const [errors, setErrors] = useState<Readonly<Record<string, string>>>({})
  /** 서버가 참조를 거절하면(NOT_ALLOWED — 목록 만료·정지·운영자 아님) 고른 값을 비우고 목록을 다시 받는다. */
  const [pickerGeneration, setPickerGeneration] = useState(0)
  const submission = useUnknownLockedSubmission<{ managerRef: string | null; expectedCurrent: number; reason: string | null }, RegistrationOutcome>(
    memory, `${key}.cmd`, newSubmissionId, onSessionEnded, true,
  )
  const manager = detail.salesManager ?? null
  const required = detail.salesManagerRequired === true
  const changeable = canEdit && detail.business.lifecycle === 'ACTIVE' && detail.business.registrationStatus !== 'INACTIVE' && detail.latestAssignmentSeq !== undefined
  const status = submission.status
  const busy = status.kind === 'busy'

  const open = (mode: Editor['mode']) => {
    submission.resetIfUnlocked()
    setErrors({})
    setEditor({ mode, managerRef: '', reason: '' })
  }
  const submit = async () => {
    if (!editor) return
    const found: Record<string, string> = {}
    if (!submission.locked) {
      if (editor.mode === 'assign' && editor.managerRef === '') found.salesManager = 'REQUIRED'
      const problem = editor.reason === '' ? null : reasonError(editor.reason)
      if (problem) found.reason = problem
    }
    setErrors(found)
    if (Object.keys(found).length > 0) return
    // 리뷰 MINOR-3: 400의 실제 필드 오류(path·code)를 그대로 칸에 붙인다(늘 NOT_ALLOWED로 바꾸지 않는다).
    let rejectedFields: readonly { path: string; code: string }[] | undefined
    const resending = submission.locked
    await submission.run(
      { managerRef: editor.mode === 'assign' ? editor.managerRef : null, expectedCurrent: detail.latestAssignmentSeq ?? 0, reason: editor.reason === '' ? null : editor.reason },
      async (submissionId, p) => {
        try {
          return await api.assignSalesManager(businessId, { submissionId, ...p })
        } catch (e) {
          if (e instanceof ApiError && e.code === 'INVALID_INPUT') rejectedFields = e.fieldErrors
          throw e
        }
      },
      (outcome) => {
        if (outcome.outcome === 'SUCCEEDED') setEditor(null)
        onChanged()
      },
    )
    const after = memory.read(`${key}.cmd.status`) as { kind: string; code?: ConsoleErrorCode } | undefined
    if (after?.kind === 'failed' && after.code === 'INVALID_INPUT') {
      const mapped: Record<string, string> = {}
      for (const e of rejectedFields ?? []) if ((e.path === 'salesManager' || e.path === 'reason') && !(e.path in mapped)) mapped[e.path] = e.code
      setErrors(mapped)
      if (mapped.salesManager) {
        // 담당자 자격 거절(목록 만료·정지·운영자 아님) — 고른 값을 비우고 그 쓰임새 목록을 다시 받는다.
        setEditor({ ...editor, managerRef: '' })
        setPickerGeneration((g) => g + 1)
      }
      // 재전송이 400(ADMIN 1차 검사 — 이번엔 MASTER 미호출)이면 잠금은 풀렸다(releaseOnInvalidInput). 앞 시도가 처리됐을 수 있으므로 상세를 다시 읽어 실제 상태를 보인다
      // (계약 진행 섹션 선례 — 중복 배정은 서버의 기대 순번이 막는다).
      if (resending) onChanged()
    }
  }
  const fieldError = (name: string) => (errors[name] ? fieldErrorMessage(name, errors[name]!) : undefined)

  return (
    // 상세 카드와 같은 모양(InfoCard class) — 이름 있는 region(지정 입력이 정의 목록 밖에 있다).
    <section aria-label="등록·영업 담당자" className="flex flex-col gap-1 rounded-xl border bg-card px-4 py-3">
      <h3 className="text-sm font-semibold">등록·영업 담당자</h3>
      <dl>
        <Row term="등록 담당자">{internalManagerText(detail.registrant, 'registrant')}</Row>
        <Row term="영업 담당자">
          <span>{internalManagerText(manager, 'salesManager')}</span>
          {manager?.since && <span className="text-xs text-muted-foreground">지정 <KstTime iso={manager.since} /></span>}
          {required && <span className="text-xs text-muted-foreground">새 등록 완료 사업자 — 해제할 수 없고 바꾸기만 할 수 있습니다</span>}
        </Row>
      </dl>
      <p className="m-0 text-xs text-muted-foreground">등록 담당자·영업 담당자는 PayCore 운영자이며, 사업자 측 연락 담당자(사업자 담당자)·계약 접수의 계약 담당자와 다릅니다.</p>
      {changeable && !editor && (
        <div className="flex flex-wrap gap-2">
          <Button type="button" variant="outline" size="sm" onClick={() => open('assign')}>{manager ? '영업 담당자 변경' : '영업 담당자 지정'}</Button>
          {manager && !required && <Button type="button" variant="outline" size="sm" onClick={() => open('release')}>영업 담당자 해제</Button>}
        </div>
      )}
      {changeable && editor && (
        <div role="group" aria-label={editor.mode === 'assign' ? '영업 담당자 지정' : '영업 담당자 해제'} className="flex flex-col gap-2">
          <fieldset disabled={submission.locked} className="m-0 flex min-w-0 flex-col border-0 p-0">
            {editor.mode === 'assign' && (
              <FormRow label="영업 담당자" width="md" required="always" error={fieldError('salesManager')}>
                {(describedBy, id) => (
                  <SalesManagerPicker key={pickerGeneration} api={api} purpose="ASSIGN" id={id} value={editor.managerRef} enabled={!submission.locked} describedBy={describedBy} invalid={!!errors.salesManager}
                    onSessionEnded={onSessionEnded} onChange={(ref) => { setEditor({ ...editor, managerRef: ref }); setErrors({}) }} />
                )}
              </FormRow>
            )}
            {editor.mode === 'release' && <WarningNote>영업 담당자를 해제합니다(경과 규정 사업자 — 새 등록 완료 사업자는 해제할 수 없습니다).</WarningNote>}
            <FormRow label="사유 및 비고(선택)" width="full" error={fieldError('reason')} hint="변경 이력에 남습니다. 개인정보·카드번호를 적지 마세요.">
              {(describedBy, id) => <Textarea id={id} value={editor.reason} rows={2} onChange={(e) => setEditor({ ...editor, reason: e.target.value })} aria-describedby={describedBy} aria-invalid={!!errors.reason || undefined} />}
            </FormRow>
          </fieldset>
          <div className="flex flex-wrap justify-end gap-2">
            <Button type="button" size="sm" disabled={busy} onClick={() => void submit()}>{submission.locked && !busy ? '같은 내용 다시 보내기' : editor.mode === 'assign' ? '지정' : '해제'}</Button>
            <Button type="button" variant="ghost" size="sm" disabled={submission.locked} onClick={() => { setEditor(null); setErrors({}) }}>취소</Button>
          </div>
        </div>
      )}
      {status.kind === 'unknown' && (
        <div role="alert" aria-label="영업 담당자 결과 확인 필요"><WarningNote>처리되었는지 알 수 없습니다. &quot;같은 내용 다시 보내기&quot;로 같은 제출 번호를 다시 보내 확인하세요.</WarningNote></div>
      )}
      {status.kind === 'decided' && status.outcome.outcome === 'REJECTED' && (
        <ErrorNotice>{REJECTION_MESSAGES[status.outcome.rejection ?? ''] ?? '영업 담당자 변경이 거절되었습니다.'}{status.outcome.replayed ? ' (이전에 처리된 결과입니다)' : ''}</ErrorNotice>
      )}
      {status.kind === 'decided' && status.outcome.outcome === 'SUCCEEDED' && <StatusNotice tone="success">영업 담당자를 저장했습니다.</StatusNotice>}
      {status.kind === 'failed' && status.code === 'INVALID_INPUT' && Object.keys(errors).length === 0 && <ErrorNotice>입력을 확인하세요 — 화면을 다시 불러온 뒤 다시 시도하세요.</ErrorNotice>}
      {status.kind === 'failed' && status.code !== 'INVALID_INPUT' && (
        <ErrorNotice>{status.code === 'RATE_LIMITED' ? COMMAND_RATE_LIMITED : status.code === 'FORBIDDEN' ? '영업 담당자는 운영자만 지정할 수 있습니다.' : ERROR_MESSAGES[status.code]}</ErrorNotice>
      )}
    </section>
  )
}
