import { useEffect, useRef, useState, type FormEvent } from 'react'
import type { AdminApi, BusinessSearchInput } from '../api/adminApi'
import { ApiError, type DownloadedFile } from '../api/client'
import { FormRow } from '../components/FormRow'
import { ErrorNotice } from '../components/Notice'
import { Button } from '../components/ui/button'
import { Input } from '../components/ui/input'
import { SESSION_ENDING, type ConsoleErrorCode } from '../errors/errorCodes'
import { codeOf, ERROR_MESSAGES } from '../errors/messages'
import {
  EXPORT_AUDIT_UNAVAILABLE, EXPORT_NOTICE, EXPORT_REASON_MAX, EXPORT_REASON_MESSAGES, EXPORT_UNAVAILABLE, exportRateLimitedMessage, exportReasonError, exportReasonLength,
  exportTooLargeMessage, type ExportReasonError,
} from '../lib/businessExport'

/**
 * 사업자 목록 엑셀 내려받기 대화상자(BIZ-GUIDE-ALIGN-001 §6.7 — 제안 BR-BIZ-468·465, D-GOV-031 ②~④).
 * - [criteria] = 목록 화면이 **마지막으로 검색한** 조건·정렬(입력 중 조건 아님 — 호출자가 준다). 사유는 **이 대화상자 상태에만** 둔다(App 메모리·URL·브라우저 저장소·콘솔 없음 —
 *   닫히면 컴포넌트와 함께 사라진다). 화면 검사(빈 값·공백만·제어문자·200자 초과)는 안내이고 판정은 서버가 다시 한다.
 * - 진행 중 잠금은 **화면 수준**([inFlight] ref + [sending] — 목록 화면이 가진다, 리뷰 MINOR-2): 같은 tick의 두 번째 누름도, 대화상자를 닫았다 다시 열어도 두 번째 요청을 보내지 않는다(감사 행 중복 방지 겸).
 * - 보내는 중에 대화상자가 사라지면(상세로 이동 등) 응답 파일은 **저장하지 않고 버린다**(감사는 서버에 이미 남음 — Coordinator 결정, 리뷰 MINOR-2). 오류도 보이지 않는다.
 * - 사유 밖 400(조건·영업 담당자 참조): 호출자가 대화상자를 닫고 목록을 '다시 검색 전 내려받기 불가'로 표시한다([onCriteriaRejected] — 리뷰 MAJOR-1).
 * - 성공: Blob → 임시 `<a download>`(서버 파일명) → 다음 tick에 `revokeObjectURL`·요소 제거(NIT-B8) → [onDone]. 오류 숫자는 응답 값(화면 상수 없음 — NIT-B7).
 * - CSP(style-src 'self'): overlay·portal 없이 목록 안에 그리는 비모달 대화상자(aria-modal false — 승인 대화상자 선례).
 */
export function BusinessExportDialog({ id, api, criteria, blocked, inFlight, sending, onSendingChange, onClose, onDone, onCriteriaRejected, onSessionEnded }: {
  /** 여는 버튼의 aria-controls 대상. */
  id: string
  api: AdminApi
  criteria: BusinessSearchInput
  /** 목록이 다시 읽히는 중·번호 입력 중 등 — '내려받기'를 막는다. */
  blocked: boolean
  /** 화면 수준 진행 중 잠금(대화상자보다 오래 산다). */
  inFlight: { current: boolean }
  sending: boolean
  onSendingChange: (sending: boolean) => void
  onClose: () => void
  onDone: () => void
  /** 사유 밖 400(조건 — 만료된 영업 담당자 참조 등): 호출자가 대화상자를 닫고 다시 검색을 요구한다. 자동으로 다시 보내지 않는다. */
  onCriteriaRejected: () => void
  onSessionEnded?: (code: ConsoleErrorCode) => void
}) {
  const [reason, setReason] = useState('')
  const [reasonError, setReasonError] = useState<ExportReasonError | null>(null)
  const [failure, setFailure] = useState<string | null>(null)
  const inputRef = useRef<HTMLInputElement>(null)
  const alive = useRef(true)
  useEffect(() => {
    alive.current = true
    inputRef.current?.focus()
    return () => {
      alive.current = false
    }
  }, [])

  const save = (file: DownloadedFile) => {
    const url = URL.createObjectURL(file.blob)
    const link = document.createElement('a')
    link.href = url
    link.download = file.filename
    link.rel = 'noopener'
    link.hidden = true
    document.body.appendChild(link)
    link.click()
    // NIT-B8: 같은 tick에 해제하면 일부 브라우저에서 다운로드가 시작되기 전에 끊긴다.
    setTimeout(() => {
      URL.revokeObjectURL(url)
      link.remove()
    }, 0)
  }

  const messageFor = (e: unknown, code: ConsoleErrorCode): string | null => {
    const limit = e instanceof ApiError ? e.limit : undefined
    switch (code) {
      case 'INVALID_INPUT': {
        const field = e instanceof ApiError ? e.fieldErrors?.find((f) => f.path === 'reason') : undefined
        if (field && field.code in EXPORT_REASON_MESSAGES) {
          setReasonError(field.code as ExportReasonError)
          inputRef.current?.focus()
          return null
        }
        onCriteriaRejected()
        return null
      }
      case 'EXPORT_TOO_LARGE': return exportTooLargeMessage(limit?.maxRows)
      case 'RATE_LIMITED': return exportRateLimitedMessage(limit?.window, limit?.perMinute) ?? ERROR_MESSAGES.RATE_LIMITED
      case 'UNAVAILABLE': return EXPORT_UNAVAILABLE
      case 'AUDIT_UNAVAILABLE': return EXPORT_AUDIT_UNAVAILABLE
      default: return ERROR_MESSAGES[code]
    }
  }

  const submit = async (event: FormEvent) => {
    event.preventDefault()
    if (inFlight.current || blocked) return
    const invalid = exportReasonError(reason)
    setFailure(null)
    setReasonError(invalid)
    if (invalid) {
      inputRef.current?.focus()
      return
    }
    inFlight.current = true
    onSendingChange(true)
    try {
      const file = await api.exportBusinesses(criteria, reason)
      // 리뷰 MINOR-2(Coordinator 결정): 대화상자가 사라졌으면 파일을 저장하지 않는다(사용자가 떠난 화면에서 내려받기가 시작되지 않게).
      if (!alive.current) return
      save(file)
      setReason('')
      onDone()
    } catch (e) {
      const code = codeOf(e)
      if (SESSION_ENDING.includes(code)) {
        onSessionEnded?.(code)
        return
      }
      if (alive.current) setFailure(messageFor(e, code))
    } finally {
      inFlight.current = false
      onSendingChange(false)
    }
  }

  return (
    <form
      id={id}
      role="dialog"
      aria-modal="false"
      aria-label="엑셀 내려받기"
      className="flex flex-col gap-3 rounded-md border p-3 text-sm"
      noValidate
      onSubmit={(e) => void submit(e)}
      onKeyDown={(e) => {
        if (e.key === 'Escape' && !sending) {
          e.preventDefault()
          onClose()
        }
      }}
    >
      <p className="m-0 font-medium">사업자 목록 엑셀 내려받기</p>
      <p className="m-0 text-xs text-muted-foreground">{EXPORT_NOTICE}</p>
      <FormRow
        label="내려받는 사유"
        required="always"
        width="lg"
        error={reasonError ? EXPORT_REASON_MESSAGES[reasonError] : null}
        hint={`${exportReasonLength(reason)}/${EXPORT_REASON_MAX}자`}
      >
        {(describedBy, id) => (
          <Input
            ref={inputRef}
            id={id}
            value={reason}
            autoComplete="off"
            disabled={sending}
            aria-describedby={describedBy}
            aria-invalid={reasonError ? true : undefined}
            onChange={(e) => {
              setReason(e.target.value)
              setReasonError(null)
            }}
          />
        )}
      </FormRow>
      {failure && <ErrorNotice>{failure}</ErrorNotice>}
      <div className="flex flex-wrap justify-end gap-2">
        <Button type="button" variant="outline" disabled={sending} onClick={onClose}>취소</Button>
        <Button type="submit" disabled={sending || blocked} aria-busy={sending || undefined}>내려받기</Button>
      </div>
    </form>
  )
}
