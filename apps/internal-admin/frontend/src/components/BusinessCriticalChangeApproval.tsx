import { useEffect, useId, useState } from 'react'
import type { AdminApi, ApprovalView, BusinessApprovalChange, BusinessProposalOriginal } from '../api/adminApi'
import { SESSION_ENDING, type ConsoleErrorCode } from '../errors/errorCodes'
import { codeOf, ERROR_MESSAGES } from '../errors/messages'
import { changeCells, contactRolesText, formatCorporateNumber, formatPhone, REPRESENTATIVE_TYPE_LABELS } from '../lib/businessProfile'
import { displayRegistrationNumber } from '../lib/registrationNumber'
import type { ScreenMemory } from '../lib/screenMemory'
import { toneTagClass } from '../lib/statusTone'
import { sendUnknownLocked, submissionStatusOf } from '../lib/useUnknownLockedSubmission'
import { Field } from './DataBits'
import { ErrorNotice, WarningNote } from './Notice'
import { Input } from './ui/input'

/**
 * BIZ-CRIT-APPROVAL-001 §5.3·§3.5 (S4) — 승인함의 사업자 중요정보 변경(BUSINESS_CRITICAL_CHANGE) 상세와 승인 대화상자.
 * - 승인 행 표시 스냅샷(요청 시점 MASTER 제안 요약 — 항목 이름·대표자 중요 변경·정정 여부, 값 없음 — M-5)과 S4 리뷰 m-1 변경 전 → 후(MASTER 저장 마스킹 값 — 이력과 같은 모양)·
 *   서버 중요 분류(`importantFields` — 첫 입력·임시저장 대표자 추가는 일반, BR-BIZ-310)를 그린다. 제안 ID·사업자 키·요청자 계정 키는 그리지 않는다. 전후 값을 못 읽으면 항목 이름만.
 * - 대상 = 사업자 상세 읽기(상호 · 사업자등록번호 원문 하이픈 — D-BIZ-007. 열람은 서버가 감사).
 * - [근거 보기](S4 리뷰 M-1)·[변경 후 원문 보기]: APPROVER 또는 그 요청의 요청자에게만 버튼(표시만 — 서버가 다시 판정, 조회·열람마다 감사). 원문 보기는 미해결 상태에서만이고,
 *   요청이 미해결이 아니게 되면 받아 둔 원문을 비운다(m-2). 원문·근거는 화면 상태에만(메모리·저장소 없음).
 * - 승인 대화상자: 대조 확인 체크 + 인증 코드가 있어야 '승인'. 연 때의 **요청 상태**를 고정하고 보내기 직전 다시 읽어 다르면(예: 철회·만료) 보내지 않고 닫는다(FLOW-2c MAJOR-1 원칙 —
 *   S4 리뷰 m-4: 기준 version은 승인 행에 고정된 값이라 다시 읽어도 바뀌지 않는다. 대상 version 비교는 서버 TX1이 MASTER 재조회 값으로 한다). 재조회 중에는 막는다(N-1).
 *   결과 불명(공용 UNKNOWN_CODES)이면 잠근다(승인함 화면 메모리 → App 세션 경계 검사 — m-3). 같은 인증 코드를 다시 보내지 않고 '상태 다시 확인'으로 요청 상태를 읽는다
 *   (아직 대기 중 = TX1 미반영 → 잠금을 풀어 새 코드로 다시, 아니면 닫는다).
 */
export const BUSINESS_UNRESOLVED = ['PENDING', 'EXECUTING', 'EXECUTION_UNKNOWN']
export const REVALIDATION_CHECK = '증빙과 변경 후 대표자·상호·사업자등록번호를 대조했습니다'

export interface BusinessChangeSnapshot {
  changedFields: string[]
  representativeChanged: boolean
  subjectCorrection: boolean
}

/** 승인 행 스냅샷 해석(모양이 다르면 null — 그리지 않는다). 제안 ID는 읽지 않는다. */
export function businessSnapshotOf(text: string): BusinessChangeSnapshot | null {
  try {
    const v = JSON.parse(text) as Record<string, unknown>
    if (!Array.isArray(v.changedFields) || !v.changedFields.every((f) => typeof f === 'string')) return null
    if (typeof v.representativeChanged !== 'boolean' || typeof v.subjectCorrection !== 'boolean') return null
    return { changedFields: v.changedFields as string[], representativeChanged: v.representativeChanged, subjectCorrection: v.subjectCorrection }
  } catch {
    return null
  }
}

/** 변경 항목 이름(BIZ.md §0 용어) — 전후 값을 못 읽을 때만 쓴다(분류 표시 없음). */
const FIELD_LABELS: Readonly<Record<string, string>> = {
  displayName: '상호', businessType: '사업체 구분', 'registration.corporateRegistrationNumber': '법인등록번호', 'registration.openingDate': '개업일',
  'registration.englishName': '영문 상호', 'registration.phoneNumber': '사업체 전화', 'registration.email': '사업체 이메일', representatives: '대표자',
  categories: '업태·종목', addresses: '주소', contacts: '업무 담당자', // BIZ-KYC-CONTACT-001 S2(D-GOV-040 — 옛 B4 '사업자 담당자')
}

export const businessKindLabel = (snapshot: BusinessChangeSnapshot | null) =>
  snapshot?.subjectCorrection ? '사업자 중요정보 변경 — 구분·법인번호 정정' : '사업자 중요정보 변경'

function OriginalContent({ content }: { content: BusinessProposalOriginal['content'] }) {
  const r = content.registration
  const rows: [string, string][] = [
    ['상호', content.displayName],
    ['사업체 구분', content.businessType === 'CORPORATION' ? '법인' : content.businessType === 'INDIVIDUAL' ? '개인' : '없음'],
    ['법인등록번호', r.corporateRegistrationNumber ? formatCorporateNumber(r.corporateRegistrationNumber) : '없음'],
    ['개업일', r.openingDate ?? '없음'],
    ['영문 상호', r.englishName ?? '없음'],
    ['대표자', content.representatives.map((p) => `${p.name}(${REPRESENTATIVE_TYPE_LABELS[p.type] ?? p.type})`).join(', ') || '없음'],
    ['업태', content.categories.filter((c) => c.type === 'BUSINESS_TYPE').map((c) => c.name).join(', ') || '없음'],
    ['종목', content.categories.filter((c) => c.type === 'BUSINESS_ITEM').map((c) => c.name).join(', ') || '없음'],
    ['주소', content.addresses.map((a) => `${a.postalCode} ${a.baseAddress}${a.detailAddress ? ` ${a.detailAddress}` : ''}`).join(' / ') || '없음'],
    ['사업체 전화', r.phoneNumber ? formatPhone(r.phoneNumber) : '없음'],
    ['사업체 이메일', r.email ?? '없음'],
    // BIZ-KYC-CONTACT-001 S2(§10.5): 업무 담당자 여러 명·역할(원문 roles는 기본값 {PRIMARY}이면 없음 — primary에서).
    ['업무 담당자', content.contacts.map((c) => `${c.name}(${contactRolesText(c.roles ?? (c.primary ? ['PRIMARY'] : []))})`).join(', ') || '없음'],
  ]
  return (
    <section aria-label="변경 후 원문" className="flex flex-col gap-1 rounded-md border px-3 py-2 text-sm">
      {rows.map(([label, value]) => <p key={label} className="m-0">{`${label}: ${value}`}</p>)}
    </section>
  )
}

interface DetailProps {
  api: AdminApi
  item: ApprovalView
  viewer?: { actorId: string; roles: string[] }
  onSessionEnded?: (code: ConsoleErrorCode) => void
}

export function BusinessCriticalChangeApprovalDetail({ api, item, viewer, onSessionEnded }: DetailProps) {
  const snapshot = businessSnapshotOf(item.targetSnapshot)
  const [target, setTarget] = useState<string | null>(null)
  const [summary, setSummary] = useState<BusinessApprovalChange | null>(null)
  const [summaryFailed, setSummaryFailed] = useState(false)
  const [original, setOriginal] = useState<BusinessProposalOriginal['content'] | null>(null)
  const [evidence, setEvidence] = useState<string | null>(null)
  const [error, setError] = useState<string | null>(null)
  const businessId = item.targetRef ?? ''
  const open = BUSINESS_UNRESOLVED.includes(item.status)
  // S4 재리뷰 R-1(D-BIZ-006 ①): 사업자 정보(대상 상호·번호, 전→후 값)는 사업자 조회 역할(OPERATOR·APPROVER)만 — 그 밖 역할은 부르지 않고 항목 이름만(표시만, 판정은 서버 403).
  const mayViewBusiness = viewer !== undefined && viewer.roles.some((r) => r === 'OPERATOR' || r === 'APPROVER')

  const failed = (e: unknown, show: (message: string) => void) => {
    const code = codeOf(e)
    if (SESSION_ENDING.includes(code) && onSessionEnded) onSessionEnded(code)
    else show(code === 'RATE_LIMITED' ? '조회가 너무 잦습니다. 잠시 후 다시 시도하세요(Demo 한도 — 운영값 아님).' : ERROR_MESSAGES[code])
  }

  useEffect(() => {
    let alive = true
    if (!businessId) return
    if (!mayViewBusiness) {
      setTarget('사업자')
      setSummaryFailed(true)
      return
    }
    api.businessDetail(businessId)
      .then((d) => alive && setTarget(`${d.business.businessName} · ${displayRegistrationNumber(d.business.registrationNumber)}`))
      .catch((e) => alive && failed(e, () => setTarget('사업자 정보를 불러오지 못했습니다')))
    api.businessApprovalChange(item.approvalId)
      .then((s) => alive && setSummary(s))
      .catch((e) => alive && failed(e, () => setSummaryFailed(true)))
    return () => {
      alive = false
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps -- 승인 ID·사업자 키가 바뀔 때만 다시 읽는다(상세 key = 승인 ID).
  }, [api, businessId, item.approvalId, mayViewBusiness])

  // m-2: 요청이 미해결이 아니게 되면(실행·거절·철회 등) 받아 둔 변경 후 원문을 비운다 — 끝난 요청의 원문을 화면에 남기지 않는다.
  useEffect(() => {
    if (!open) setOriginal(null)
  }, [open])

  const mayView = viewer !== undefined && (viewer.roles.includes('APPROVER') || viewer.actorId === item.requestedBy)
  const viewOriginal = async () => {
    setError(null)
    setOriginal(null)
    try {
      setOriginal((await api.businessProposalOriginal(item.approvalId)).content)
    } catch (e) {
      failed(e, setError)
    }
  }
  const viewEvidence = async () => {
    setEvidence(null)
    try {
      setEvidence(`근거 참조: ${(await api.businessApprovalEvidence(item.approvalId)).evidenceRef} (열람은 감사 기록에 남습니다)`)
    } catch (e) {
      const code = codeOf(e)
      if (SESSION_ENDING.includes(code) && onSessionEnded) onSessionEnded(code)
      else setEvidence(code === 'FORBIDDEN' ? '근거를 볼 권한이 없습니다(승인자 또는 그 요청의 요청자만).' : ERROR_MESSAGES[code])
    }
  }
  const important = new Set(summary?.importantFields ?? [])

  return (
    <section aria-label="사업자 중요정보 변경 승인 상세" className="flex flex-col gap-3 text-sm">
      <p className="m-0 font-medium">{businessKindLabel(snapshot)}</p>
      <p className="m-0">{target === null ? '대상: 불러오는 중…' : `대상: ${target}`}</p>
      {snapshot?.subjectCorrection && (
        <div role="note" aria-label="정정 경고"><WarningNote>사업체 구분·법인등록번호 정정입니다. 이 사업자에 사업자 계약·가맹점 이력이 생기면 실행되지 않습니다.</WarningNote></div>
      )}
      {summary ? (
        // ADMIN-BIZ-UI-FB-001 ⑨(사용자 Demo 검토 2026-11-29): 표 '항목 | 변경 전 | 변경 후' — 서버 중요 분류(importantFields)는 '중요' 배지 + 먼저(같은 분류 안 순서는 서버 순서).
        // 값은 서버 마스킹 값 그대로(BR-BIZ-043), 목록 항목은 종료 행 = 변경 전·추가 행 = 변경 후.
        <div className="tablewrap">
          <table aria-label="변경 항목">
            <thead>
              <tr><th>항목</th><th>변경 전</th><th>변경 후</th></tr>
            </thead>
            <tbody>
              {[...summary.changes.filter((c) => important.has(c.field)), ...summary.changes.filter((c) => !important.has(c.field))].map((c, i) => {
                const cells = changeCells(c)
                const isImportant = important.has(c.field)
                return (
                  <tr key={i}>
                    <td className="whitespace-normal">
                      {isImportant ? <strong>{cells.label}</strong> : cells.label}
                      {isImportant && <> <span className={toneTagClass('destructive')}>중요</span></>}
                    </td>
                    <td className="whitespace-normal break-all">{cells.before}</td>
                    <td className="whitespace-normal break-all">{cells.after}</td>
                  </tr>
                )
              })}
            </tbody>
          </table>
        </div>
      ) : summaryFailed && snapshot ? (
        <>
          <ul aria-label="변경 항목" className="m-0 flex flex-col gap-0.5 pl-4">
            {snapshot.changedFields.map((f) => <li key={f}>{FIELD_LABELS[f] ?? f}</li>)}
          </ul>
          <p className="m-0 text-xs text-muted-foreground">
            {mayViewBusiness ? '변경 전후 값을 불러오지 못했습니다 — 항목 이름만 보입니다. ' : '변경 전후 값은 사업자 조회 권한(운영자·승인자)이 있어야 볼 수 있습니다 — 항목 이름만 보입니다. '}
            &apos;변경 후 원문 보기&apos;와 사업자 상세에서 대조하세요.
          </p>
        </>
      ) : (
        <p className="m-0 text-muted-foreground">{summaryFailed ? '변경 항목을 읽을 수 없습니다.' : '변경 항목 불러오는 중…'}</p>
      )}
      {snapshot?.representativeChanged && <p className="m-0">대표자 변경(중요)이 포함되어 있습니다.</p>}
      {mayView && (
        <div className="flex flex-col items-start gap-2">
          <div className="flex flex-wrap gap-2">
            <button type="button" className="btn" onClick={() => void viewEvidence()}>근거 보기</button>
            {open && <button type="button" className="btn" onClick={() => void viewOriginal()}>변경 후 원문 보기</button>}
          </div>
          <p className="m-0 text-xs text-muted-foreground">근거와 변경 후 원문은 승인자와 요청자만 볼 수 있고, 열람할 때마다 감사 기록에 남습니다.</p>
        </div>
      )}
      {!open && <p className="m-0 text-xs text-muted-foreground">끝난 요청은 변경 후 원문을 볼 수 없습니다(실행된 변경은 사업자 상세에서 확인).</p>}
      {evidence && <div role="status" aria-label="근거 참조">{evidence}</div>}
      {error && <ErrorNotice>{error}</ErrorNotice>}
      {original && open && <OriginalContent content={original} />}
    </section>
  )
}

interface DialogProps {
  api: AdminApi
  item: ApprovalView
  /** 데모 간편 로그인 세션 — 인증 코드 입력 대신 안내(빈 코드 — 생략 판정은 서버). */
  stepUpWaived?: boolean
  onClose: (message?: string) => void
  /** 승인 결과가 정해진 뒤(성공·확정 실패) — 호출자가 목록·상세를 다시 읽는다. */
  onSettled: () => Promise<void>
  onSessionEnded?: (code: ConsoleErrorCode) => void
  /** 결과 불명 잠금 상태(App 승인함 메모리 — 대화상자를 닫았다 열어도, 세션 경계 검사에도 남는다 — m-3). */
  memory: ScreenMemory
}

const TOTP = /^[0-9]{6}$/
const STALE = '요청 상태가 바뀌어 승인 대화상자를 닫았습니다. 목록을 다시 확인하세요.'

export function BusinessCriticalChangeApprovalDialog({ api, item, stepUpWaived = false, onClose, onSettled, onSessionEnded, memory }: DialogProps) {
  // 연 때의 요청 상태를 고정(FLOW-2c MAJOR-1 원칙 — m-4) — 보내기 직전 다시 읽은 상태와 비교한다.
  const [pinnedStatus] = useState(item.status)
  const [checked, setChecked] = useState(false)
  const [totp, setTotp] = useState('')
  const [failure, setFailure] = useState<string | null>(null)
  const [checking, setChecking] = useState(false)
  const [, setTick] = useState(0)
  const checkId = useId()
  const key = `approve.${item.approvalId}`
  const status = submissionStatusOf(memory, key)
  const locked = status.kind === 'busy' || status.kind === 'unknown'
  const ready = checked && (stepUpWaived || TOTP.test(totp)) && !locked && !checking

  const confirm = async () => {
    if (!ready) return
    setChecking(true)
    setFailure(null)
    const code = stepUpWaived ? '' : totp
    setTotp('')
    try {
      const now = await api.approvalDetail(item.approvalId)
      if (now.status !== pinnedStatus) {
        onClose(STALE)
        return
      }
    } catch (e) {
      const c = codeOf(e)
      if (SESSION_ENDING.includes(c) && onSessionEnded) onSessionEnded(c)
      else setFailure(ERROR_MESSAGES[c])
      setChecking(false)
      return
    }
    // 메모리에는 승인 ID만(인증 코드 없음 — 결과 불명이면 같은 코드를 다시 보내지 않는다).
    const result = await sendUnknownLocked(memory, key, { submissionId: item.approvalId }, false, () => api.approve(item.approvalId, code, { revalidated: true }), onSessionEnded)
    setChecking(false)
    setTick((n) => n + 1)
    if (result.kind === 'decided') {
      await onSettled()
      onClose()
    } else if (result.kind === 'failed') {
      setFailure(result.code === 'INVALID_INPUT' ? '대조 확인 체크가 필요합니다.' : ERROR_MESSAGES[result.code])
      await onSettled()
    }
  }

  const recheck = async () => {
    try {
      const now = await api.approvalDetail(item.approvalId)
      memory.remove(`${key}.status`)
      memory.remove(`${key}.pending`)
      setTotp('')
      setTick((n) => n + 1)
      await onSettled()
      // 아직 대기 중이면 TX1이 반영되지 않았다 — 새 인증 코드로 다시 승인할 수 있다. 아니면 결과가 정해졌다.
      if (now.status !== 'PENDING') onClose()
    } catch (e) {
      const c = codeOf(e)
      if (SESSION_ENDING.includes(c) && onSessionEnded) onSessionEnded(c)
      else setFailure(ERROR_MESSAGES[c])
    }
  }

  return (
    <div role="dialog" aria-modal="false" aria-label="사업자 중요정보 변경 승인" className="flex flex-col gap-3 rounded-md border p-3 text-sm">
      <p className="m-0 font-medium">{businessKindLabel(businessSnapshotOf(item.targetSnapshot))}</p>
      <label htmlFor={checkId} className="flex items-start gap-2">
        <input id={checkId} type="checkbox" checked={checked} disabled={locked} onChange={(e) => setChecked(e.target.checked)} />
        <span>{REVALIDATION_CHECK}</span>
      </label>
      {stepUpWaived ? (
        <span className="subtle text-xs" role="note" aria-label="재인증 생략">데모: 재인증 생략</span>
      ) : (
        <Field label="인증 코드(6자리)" hint="승인용 인증 코드입니다(거절은 목록 행의 인증 코드 칸에서)." className="w-60 text-xs">
          {(describedBy) => (
            <Input inputMode="numeric" maxLength={6} value={totp} disabled={locked} onChange={(e) => setTotp(e.target.value)} autoComplete="one-time-code" aria-describedby={describedBy}
              className="h-8 w-36 font-mono tracking-widest" />
          )}
        </Field>
      )}
      {failure && <ErrorNotice>{failure}</ErrorNotice>}
      {status.kind === 'unknown' && (
        <div role="group" aria-label="결과 확인 필요" className="flex flex-col gap-2">
          <ErrorNotice>처리되었는지 알 수 없습니다. 같은 승인을 다시 보내지 말고 &apos;상태 다시 확인&apos;으로 요청 상태를 확인하세요.</ErrorNotice>
          <div><button type="button" className="btn" onClick={() => void recheck()}>상태 다시 확인</button></div>
        </div>
      )}
      <div className="flex flex-wrap gap-2">
        <button type="button" className="btn primary" disabled={!ready} aria-busy={checking || status.kind === 'busy'} onClick={() => void confirm()}>승인</button>
        <button type="button" className="btn" disabled={status.kind === 'busy' || checking} onClick={() => onClose()}>닫기</button>
      </div>
    </div>
  )
}
