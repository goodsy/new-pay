import { useEffect, useId, useRef, useState, type ReactNode } from 'react'
import type {
  AdminApi, BusinessChangeInput, BusinessCommandOutcome, BusinessCreateInput, BusinessCriticalChangeInput, BusinessDetail, BusinessLookupItem, PendingCriticalChange,
} from '../api/adminApi'
import { ApiError } from '../api/client'
import { DigitsInput } from '../components/DigitsInput'
import { Spinner } from '../components/DataBits'
import { ErrorNotice, WarningNote } from '../components/Notice'
import { PageHeader } from '../components/PageHeader'
import { BackToListButton, MapNote } from '../components/MapNote'
import { RegistrationNumberInput } from '../components/RegistrationNumberInput'
import { REJECTION_MESSAGES } from '../components/RegistrationStep'
import { ActionButton } from '../components/ActionButton'
import { cn } from '../lib/utils'
import { HelpTip } from '../components/HelpTip'
import { FormRow, RequiredLegend, type FieldWidth, type RequiredMark } from '../components/FormRow'
import { SalesManagerPicker } from '../components/SalesManagerPicker'
import { Input } from '../components/ui/input'
import { NativeSelect } from '../components/ui/native-select'
import { Textarea } from '../components/ui/textarea'
import { SESSION_ENDING, type ConsoleErrorCode } from '../errors/errorCodes'
import { codeOf, ERROR_MESSAGES } from '../errors/messages'
import {
  BRN_RATE_LIMITED, changeModeOf, COMMAND_RATE_LIMITED, compactForm, contentOf, contentOfDetail, EMPTY_FORM, errorsAfterEdit, evidenceError, fieldErrorMap, fieldErrorMessage, formatCorporateNumber,
  CONTACT_ROLE_LABELS, CONTACT_ROLES, formatPhone, formOf, importantChange, internalManagerText, MAX_CONTACTS, NEW_CONTACT_ROW, REGISTRATION_STATUS_LABELS, REPRESENTATIVE_TYPE_LABELS, reasonError, subjectCorrectionChange, validateForm, withInputRows, type AddressForm,
  type BusinessForm, type ContactForm,
} from '../lib/businessProfile'
import { defaultSubmissionId, type BusinessRef, type HandoffState } from '../lib/registration'
import { displayRegistrationNumber, isNewRegistrationNumber, newRegistrationNumberMessage } from '../lib/registrationNumber'
import { createScreenMemory, useRemembered, type ScreenMemory } from '../lib/screenMemory'
import { sendUnknownLocked } from '../lib/useUnknownLockedSubmission'

/**
 * 사업자 등록·수정 폼(BUSINESS-PROFILE-001 §8.3 — BIZ-4, 기존 BusinessRegistrationScreen 교체 C-27). 섹션 1 사업자 기본 · 2 사업 내용 · 3 주소 · 4 대표자 · 5 사업체 연락 ·
 * 6 업무 담당자(BIZ-KYC-CONTACT-001 S2 — 여러 명·역할, 옛 '사업자 담당자 1명') · 영업 담당자(새 등록 완료만 — 등록 완료 시 필수) · 8 버튼(7 증빙은 P1 — 표시하지 않음). 판정·감사·속도 제한은 서버(ADMIN → MASTER), 화면 검사는 같은 규칙의 복제(`lib/businessProfile.ts`).
 * - 생성: 임시저장(DRAFT — 구분·번호·상호, D-BIZ-002) / 등록 완료(REGISTERED). 수정: DRAFT = 임시저장(update)·등록 완료(complete-registration), REGISTERED = 저장(update).
 * - 본문 = 모든 key·선택 값 null·countryCode "KR"(BIZ-3 리뷰 2). 수정·등록 완료에는 번호·상태가 없고 version은 상세 `business.version`(낙관적 잠금).
 * - D-BIZ-005: 생성 모드 번호 칸 아래·저장 버튼 근처에 "저장 후 변경할 수 없습니다"(확인 대화상자 없음). 수정 모드 번호는 읽기 전용(원문 하이픈 표시 — TBD-04, D-BIZ-007).
 * - D-BIZ-003 + MERCHANT-IA-001 B5b(D-ADMIN-UI-011 ①): 생성은 1단계 "사업자등록번호 확인"(번호 조회 API — 확인마다 감사·번호 공유 버킷 1회, 안내일 뿐, 권위는 저장 시 DB)부터.
 *   이미 있으면 "이미 등록한 사업자입니다" + 기존 상호·번호(원문 하이픈 — D-BIZ-007·D-PII-001 ①)·등록 상태·'정보 보기', 없으면 2단계 입력 폼(번호 읽기 전용 고정, '번호 다시 입력').
 *   번호가 바뀌면 결과 즉시 무효. 저장 시 중복(경합)이면 같은 안내(기존 사업자 상세 보기).
 * - 평문 번호는 화면 자체 상태(1단계 입력은 확인 즉시 비우고, 확인한 번호는 2단계 동안만 — 화면 전환에도 남지 않음). 재전송할 payload만 [memory]에(기존 리뷰 MINOR-2 규칙).
 * - 결과 불명(공용 `UNKNOWN_CODES` — lib/useUnknownLockedSubmission)은 폼 잠금 + 같은 submissionId·같은 본문 재전송(공용 [sendUnknownLocked] 규칙 — 재전송 중에는 409만 확정).
 *   문구는 code별로 다르다(BIZ-3 리뷰 3). MASTER_BUSY(첫 전송)는 처리 안 됨 — 잠그지 않는다.
 * - 성공하면 [onSaved](reference) — 호출자가 상세를 다시 읽는다(C-18: 성공 응답에 상태·version이 없다). 사업자 ID(biz_)는 그리지 않는다(D-ADMIN-UI-004 ③).
 * - ADMIN-UI-WORKSPACE-001(WS8 — "모양만", [workspace]): 사업자 등록 탭(MenuCard flush)에서는 참고 시안 구성 — .mapnote(h2 + 설명) → .cardnote(필수 안내) →
 *   form(섹션마다 section > .cardtop h3 + .cardbody · 저장 줄 .cardbody) → (있으면) 결과 안내 .cardnote. 버튼은 .btn/.btn.primary, 스피너 대신 보이는 진행 글자.
 *   [workspace]가 없으면(사업자 조회 상세 안의 수정 폼) 껍데기는 PageHeader·기존 버튼 모양(스피너) 그대로. 동작·조건·문구·호출은 두 모양 모두 같다.
 * - LAYOUT-ROLLOUT B5(사용자 결정 2026-11-19 — 모든 입력 화면 폼 줄): 폼 안쪽(번호 섹션 카드 · 폼 줄 FormRow · 줄 끝 짧은 '삭제' · 입력 열 '추가' · 읽기 전용 번호 줄)은
 *   [workspace]와 상관없이 같다 — [workspace]는 껍데기(.mapnote/.cardnote/.cardbody·'← 목록으로'·.btn·보이는 진행 글자)만 정한다.
 * - BIZ-CRIT-APPROVAL-001 §5.3(S4 — 수정 모드): 상세 advisory `criticalChangeMode`([changeModeOf])가 APPROVAL이고 중요정보가 바뀌면 저장 버튼이 **'승인 요청'** 하나가 되고
 *   (안내 + '근거 참조' 필수 + '사유 및 비고' 필수), 승인 요청 API로 보낸다(같은 결과 불명 잠금 — 같은 submissionId 재전송). 성공하면 "승인 요청을 보냈습니다" + 폼은 저장된 정보로,
 *   [onRequested](호출자가 상세를 다시 읽어 대기 배지를 보인다). SINGLE(이력 없는 임시저장)은 지금과 같고 '근거 참조(선택)'만 더한다(넣을 때만 보낸다).
 *   `subjectCorrection`: ALLOWED_WITH_APPROVAL이면 구분·법인번호 정정 경고, BLOCKED면 기존 값이 있는 구분 선택·법인등록번호를 잠그고 §3.6 안내(첫 입력은 열림).
 *   미해결 승인([pendingChange])이 있으면 저장·등록 완료·승인 요청을 막는다(안내). 1인 경로 409(`…APPROVAL_REQUIRED`·`…SUBJECT_CHANGE_NOT_ALLOWED`·`BUSINESS_CHANGE_PENDING`)는 code별 문구.
 *   화면 판정은 안내일 뿐 — 권위는 MASTER(사업자 행 잠금 뒤 판정).
 */
export type BusinessFormMode = { kind: 'create' } | { kind: 'edit'; detail: BusinessDetail }

interface Props {
  api: AdminApi
  mode: BusinessFormMode
  /**
   * 성공 → 그 사업자 상세 열기(다시 읽기 — C-18). BIZ-GUIDE-ALIGN-001 §5.4: [registered] = 이번 성공이 **REGISTERED 전이**(REGISTERED 생성·등록 완료 — 재생 결과 포함)였는가
   * (호출자가 상세 상단 다음 업무 안내를 한 번 보인다). 임시저장·일반 수정은 false.
   */
  onSaved: (businessId: string, registered?: boolean) => void
  /** 중복 안내의 "기존 사업자 상세 보기"(D-BIZ-003 — 메모리 라우팅, URL 없음). */
  onOpenBusiness: (businessId: string) => void
  /**
   * BIZ-GUIDE-ALIGN-001 §5.3(제안 BR-BIZ-451): 중복 안내의 '이 사업자로 가맹점 등록' — 상세의 같은 버튼과 같은 이관 경로(App `continueToMerchantRegistration` — 내부 키는 가맹점 등록 메모리로만).
   * 호출자가 이 역할(OPERATOR)에게 줄 때만 버튼이 보인다(기존 사업자가 REGISTERED일 때만 — DRAFT는 안내 한 줄). 자격(BR-BIZ-320)은 화면이 판정하지 않는다.
   */
  onContinue?: (business: BusinessRef) => void
  /** 위 이관 전 가맹점 등록 상태(진행 중이면 확인, 결과 불명 잠금이면 안내만 — 상세와 같은 규칙). */
  handoffState?: () => HandoffState
  /** 수정 모드 취소(상세로). */
  onCancel?: () => void
  /** version 충돌 뒤 "다시 불러오기"(상세 재조회). */
  onReload?: () => void
  /**
   * 수정 모드 "그래도 새로 입력"(결과 불명 포기 — 리뷰 MINOR-1): 호출자가 편집 메모리를 비우고 상세를 다시 읽는다(옛 내용 + 새 version 조합으로 덮어쓰지 않게).
   * 생성 모드에는 version이 없어 잠금만 푼다.
   */
  onAbandon?: () => void
  onSessionEnded?: (code: ConsoleErrorCode) => void
  newSubmissionId?: () => string
  /** 화면 상태를 둘 App 메모리(탭 전환에도 유지 — 브라우저 저장소 아님). */
  memory?: ScreenMemory
  /** 메모리 키 접두사(`<prefix>.form`·`<prefix>.cmd.status`…). */
  memoryKey?: string
  /** 참고 시안 껍데기(사업자 등록 탭 — MenuCard flush 안). 없으면 PageHeader 껍데기(사업자 조회 상세 안 수정 폼). 폼 줄·섹션 카드는 둘 다 같다(B5). */
  workspace?: boolean
  /** [workspace] 제목 줄 '← 목록으로'(D-ADMIN-UI-006 — 사업자 탭 목록으로). 화면 메모리(결과 불명 잠금·입력)는 App에 그대로 남는다. 없으면 버튼 없음. [layout] 'detail'에서는 하단 '목록으로'. */
  onBack?: () => void
  /**
   * 칸 배치(ADMIN-DS-001 §6.3 열거형 variant — §5 "사업자 폼 배치"):
   * - 'sections'(기본): 등록 탭·[workspace] 껍데기(제목 줄·필수 안내·저장 줄 임시저장/등록 완료/취소). 사용자 요청(2026-11-30 "등록 UI = 수정·상세 UI")부터 섹션·칸 배치는
   *   'detail'과 같은 [fieldSections](사업자 정보 2열 — BIZ-KYC-CONTACT-001 S1 옛 '회사' / 대표자 / 업무 담당자(+ 사업체 연락처) / 영업 담당자, 국가 줄 없음 — 본문은 그대로 KR). 옛 6섹션(사업자 기본·사업 내용·주소·대표자·사업체 연락·사업자 담당자)은 없다.
   * - 'detail': MERCHANT-IA-001 B5(D-ADMIN-UI-011 ② pg-lab식 — 사업자 상세 = 항상 편집 폼): 섹션 사업자 정보 / 대표자 / 담당자, 사업자 정보는 2열, 국가 줄 없음(늘 KR — Q-IA-2, 본문은 그대로 KR),
   *   제목 줄 없음(상세 머리가 있다), 하단 '저장'(DRAFT는 '임시저장'·'등록 완료') + '목록으로'. 바뀐 칸이 없으면 '저장'·'임시저장'은 누를 수 없다('등록 완료'는 그대로).
   * 칸·이름·검사·저장 규칙(사유·version·결과 불명 잠금)은 두 배치가 같다.
   */
  layout?: 'sections' | 'detail'
  /** BIZ-CRIT-APPROVAL-001 §5.3: 승인 요청을 보낸 뒤(201) — 호출자가 상세를 다시 읽는다(대기 배지). */
  onRequested?: (businessId: string) => void
  /**
   * 미해결 중요정보 변경 승인(상태·요청 시각만). 호출자가 최신 상세 값을 준다(편집 기준 문서는 version이 같으면 다시 고정하지 않아 대기 여부가 낡을 수 있다).
   * 없으면(undefined) 편집 기준 문서의 값.
   */
  pendingChange?: PendingCriticalChange | null
}

type CommandKind = 'createDraft' | 'createRegistered' | 'update' | 'complete' | 'request'
type CommandPayload = BusinessCreateInput | BusinessChangeInput | BusinessCriticalChangeInput
interface Pending { submissionId: string; kind: CommandKind; payload: CommandPayload; sentForm: BusinessForm }
type CommandStatus =
  | { kind: 'idle' }
  | { kind: 'busy' }
  | { kind: 'invalid' }
  | { kind: 'decided'; outcome: BusinessCommandOutcome }
  | { kind: 'failed'; code: ConsoleErrorCode }
  | { kind: 'unknown'; code: ConsoleErrorCode }

type DupCheck = { kind: 'free' } | { kind: 'taken'; item: BusinessLookupItem } | { kind: 'error'; message: string }

const IDLE: CommandStatus = Object.freeze({ kind: 'idle' })
const NO_ERRORS: Readonly<Record<string, string>> = Object.freeze({})
const RESEND = '"같은 내용 다시 보내기"'
/** 결과 불명 문구(BIZ-3 리뷰 3 — code별 구분). */
const UNKNOWN_MESSAGES: Partial<Record<ConsoleErrorCode, string>> = {
  MASTER_RETRY_SAME_KEY: `처리 결과를 아직 확정하지 못했습니다. ${RESEND}로 같은 제출 번호를 다시 보내 확인하세요.`,
  MASTER_OUTCOME_UNKNOWN:
    `처리되었는지 알 수 없습니다. ${RESEND}로 같은 제출 번호를 다시 보내 확인하세요. 같은 결과가 반복되면 운영 담당에게 문의하세요(사업자 조회에서 저장 여부를 확인할 수 있습니다).`,
  AUDIT_UNAVAILABLE: `감사 기록을 남기지 못해 결과가 확정되지 않았습니다. ${RESEND}로 확인하세요.`,
  MASTER_BUSY: `사업자 정보 서비스가 바빠 이번 재전송을 처리하지 않았습니다. 앞 요청 결과는 아직 모릅니다 — 잠시 후 ${RESEND}로 확인하세요.`,
  RATE_LIMITED: `재전송이 너무 잦습니다. 앞 요청 결과는 아직 모릅니다 — 잠시 후 ${RESEND}로 확인하세요(Demo 한도 — 운영값 아님).`,
}
/** 확정 실패 문구(MASTER 미호출 또는 효과 없음). */
const FAILED_MESSAGES: Partial<Record<ConsoleErrorCode, string>> = {
  MASTER_BUSY: '사업자 정보 서비스가 바빠 처리하지 않았습니다. 잠시 후 다시 시도하세요.',
  RATE_LIMITED: COMMAND_RATE_LIMITED,
  FORBIDDEN: '이 작업을 할 권한이 없습니다(사업자 등록·수정·등록 완료는 운영자만).',
  INVALID_INPUT: '입력 형식이 올바르지 않습니다. 입력을 확인하세요.',
  // BIZ-CRIT-APPROVAL-001 §5.2: 승인 요청 409(사업자 문맥 문구 — 공용 DUPLICATE_UNRESOLVED 문구는 결제 보정 취소용).
  DUPLICATE_UNRESOLVED: "이 사업자에 이미 처리 중인 중요정보 변경 승인 요청이 있습니다. 승인함 '내 요청'에서 확인하세요.",
}

const APPROVAL_NOTICE = '상호·대표자 등 중요정보는 다른 승인자가 승인해야 반영됩니다. 승인 전까지 지금 정보가 유지됩니다.'
const CORRECTION_NOTICE = '사업체 구분·법인등록번호 정정입니다. 승인 요청으로만 반영되며, 승인 전에 이 사업자에 사업자 계약·가맹점 이력이 생기면 실행되지 않습니다.'
/** §3.6 차단 안내(D-GOV-026 ④⑥ — 문구 그대로). */
const BLOCKED_NOTICE =
  '이 사업자에는 사업자 계약 또는 가맹점 이력이 있어 사업체 구분·법인등록번호를 바꿀 수 없습니다. 사업자가 실제로 바뀌었다면 새 사업자로 등록하고 계약 절차를 진행하세요. ' +
  '저장된 정보가 잘못 입력된 경우는 별도 데이터 정정 절차로 처리합니다.'
const WAITING_NOTICE = "중요정보 변경 승인 대기 중입니다. 승인·거절·철회될 때까지 수정·등록 완료를 할 수 없습니다. 요청 철회는 승인함 '내 요청'에서 할 수 있습니다."
/** S4 리뷰 m-5: 결과 불명 뒤 같은 키 재전송이 409(미해결 있음·이미 쓴 제안)이면 앞 요청이 접수됐을 수 있다. */
const RETRY_CONFLICT_NOTICE = "앞 요청이 접수됐을 수 있습니다 — 승인함 '내 요청'에서 확인하세요."
const RETRY_CONFLICT_CODES: readonly ConsoleErrorCode[] = ['DUPLICATE_UNRESOLVED', 'PROPOSAL_ALREADY_USED']
const REQUESTED_NOTICE = '승인 요청을 보냈습니다. 다른 승인자가 승인하면 반영됩니다(승인 전까지 지금 정보가 유지됩니다).'
const EVIDENCE_HINT = '증빙을 찾을 수 있는 참조(예: BIZ-DOC/2026-0001#p1). 원문은 승인자·요청자만 볼 수 있고 열람은 감사 기록에 남습니다. 개인정보·카드번호를 적지 마세요.'

const MAX_REPRESENTATIVES = 5

const CORPORATE_NUMBER_CLEARED = '개인사업자로 바꾸어 입력한 법인등록번호를 지웠습니다.'
const STORED_CORPORATE_NUMBER_NOTICE = '저장하면 기존 법인등록번호가 삭제됩니다. 사업체 구분 변경은 중요정보 변경입니다.'

/** 사용자 요청(2026-11-30 — 설명이 필요한 칸만 '?' 말풍선): 옛 입력 열 아래 안내 글자를 말풍선으로 옮긴 문구(글자 그대로). */
const NUMBER_FIXED_HELP = '사업자등록번호 변경은 정책 미정으로 지원하지 않습니다.'
const REPRESENTATIVE_TYPE_HELP = '단독 대표는 1명일 때만, 2명 이상이면 공동·각자를 고르세요.'
// BIZ-KYC-CONTACT-001 S2(§10.4 — 문구 원문).
const CONTACT_HELP = '사업자 측에서 PayCore와 실제로 연락하는 담당자입니다. 등록 완료에는 주 담당자 1명 이상이 필요합니다(PayCore 내부 등록·영업 담당자와 다릅니다).'
const SALES_MANAGER_HELP = '활성 운영자 중에서 고릅니다(임시저장에는 보내지 않습니다).'

const DRAFT_HINT = '사업자등록번호는 저장 후 변경할 수 없습니다. 저장 전에 번호를 확인하세요.'

export function BusinessProfileFormScreen({
  api, mode, onSaved, onOpenBusiness, onCancel, onReload, onAbandon, onSessionEnded, newSubmissionId = defaultSubmissionId, memory: injected, memoryKey = 'form', workspace = false, onBack,
  layout = 'sections', onRequested, pendingChange: pendingOverride, onContinue, handoffState = () => 'empty',
}: Props) {
  const [own] = useState(createScreenMemory)
  const memory = injected ?? own
  const detail = mode.kind === 'edit' ? mode.detail : null
  const [initial] = useState<BusinessForm>(() => (detail ? formOf(detail) : EMPTY_FORM))
  const key = (name: string) => `${memoryKey}.${name}`
  const [form, setForm] = useRemembered<BusinessForm>(memory, key('form'), initial)
  const [reason, setReason] = useRemembered(memory, key('reason'), '')
  const [reasonForced, setReasonForced] = useRemembered(memory, key('reasonForced'), false)
  // BIZ-CRIT-APPROVAL-001: 근거 참조(2인 필수·1인 선택)와 승인 요청 성공 안내(같은 App 메모리 — 탭 전환에도 유지).
  const [evidence, setEvidence] = useRemembered(memory, key('evidence'), '')
  const [requested, setRequested] = useRemembered(memory, key('requested'), false)
  const [retryConflict, setRetryConflict] = useRemembered(memory, key('retryConflict'), false)
  const [errors, setErrors] = useRemembered<Readonly<Record<string, string>>>(memory, key('errors'), NO_ERRORS)
  // ADMIN-BIZ-UI-FB-001 B4(§4.6): 새 등록 완료(REGISTERED로 생성·임시저장의 등록 완료)의 영업 담당자 = 이 세션 불투명 참조(App 메모리 — 브라우저 저장소 없음).
  const [salesManagerRef, setSalesManagerRef] = useRemembered(memory, key('salesManagerRef'), '')
  /** 서버가 참조를 거절하면(NOT_ALLOWED — 목록 만료·비활성) 목록을 다시 받는다(고르기 칸을 새로 그린다). */
  const [pickerGeneration, setPickerGeneration] = useState(0)
  const [status, setStatus] = useRemembered<CommandStatus>(memory, key('cmd.status'), IDLE)
  const [pending, setPending] = useRemembered<Pending | null>(memory, key('cmd.pending'), null)
  // 평문 번호·중복 확인 결과는 화면 자체 상태(메모리·저장소 없음 — 화면을 바꾸면 비워진다).
  const [number, setNumber] = useState('')
  const [dupCheck, setDupCheck] = useState<DupCheck | null>(null)
  /**
   * MERCHANT-IA-001 B5b(D-ADMIN-UI-011 ① — 사업자등록번호 먼저 확인): 1단계에서 번호 조회로 "없음"을 확인한 번호. 화면 자체 상태에만(메모리·저장소·URL 없음) —
   * 화면이 바뀌면 사라지고 1단계부터 다시 확인한다. 등록 요청까지 같은 번호로 다시 조회하지 않는다(서버 등록 시 중복 판정이 최종).
   */
  const [confirmed, setConfirmed] = useState<string | null>(null)
  const [dupBusy, setDupBusy] = useState(false)
  /** B5b 리뷰 MINOR-1: 번호 확인 요청 세대 — 응답 전에 번호를 바꾸거나 단계를 바꾸면 늦게 온 옛 결과를 버린다. */
  const dupGeneration = useRef(0)
  const [numberFormatError, setNumberFormatError] = useState(false)
  const [confirmAbandon, setConfirmAbandon] = useState(false)
  /** BIZ-GUIDE-ALIGN-001 §5.2: 법인 → 개인 전환 안내(다음 구분 변경·저장 성공·폼 초기화 때 사라진다 — 화면 상태만). */
  const [typeNotice, setTypeNotice] = useState<string | null>(null)
  /** §5.3: 중복 안내에서 이관하려는데 진행 중 가맹점 등록이 있으면 확인, 결과 불명 잠금이면 안내(상세와 같은 규칙). */
  const [handoff, setHandoff] = useState<{ state: 'locked' | 'confirm'; business: BusinessRef } | null>(null)
  /**
   * §5.1(제안 BR-BIZ-452): 오류 세대 — 제출(화면 검사 실패·서버 400 fieldErrors)마다만 증가한다. 칸을 고쳐 오류가 지워질 때는 바뀌지 않아 이동하지 않는다.
   */
  const [errorGeneration, setErrorGeneration] = useState(0)
  const formRef = useRef<HTMLFormElement>(null)
  const summaryRef = useRef<HTMLDivElement>(null)
  const primaryGroup = useId()
  const typeErrorId = useId()
  const numberHelpId = useId()
  const businessContactId = useId()

  const locked = status.kind === 'busy' || status.kind === 'unknown'
  // B5b: 2단계 번호 = 확인한 번호, 또는(화면을 다시 그린 뒤) 결과 확인이 필요한 등록 요청의 번호(재전송 payload — 기존 메모리 규칙).
  const pendingNumber = !detail && pending && (pending.kind === 'createDraft' || pending.kind === 'createRegistered') ? (pending.payload as BusinessCreateInput).registrationNumber : null
  const createNumber = confirmed ?? pendingNumber
  const numberStep = !detail && createNumber === null
  const before = detail ? contentOfDetail(detail) : null
  const important = detail !== null && before !== null &&
    importantChange(detail.business.registrationStatus, detail.business.businessType, before, contentOf(compactForm(form)))
  const showReason = detail !== null && (important || reasonForced)
  // 리뷰 NIT-2(§4.5 "일반정보만이면 사유 선택"): 일반 변경만 있으면 선택 사유 칸을 보인다(비우면 null).
  const changed = detail !== null && before !== null && JSON.stringify(before) !== JSON.stringify(contentOf(compactForm(form)))
  const showOptionalReason = detail !== null && !showReason && changed
  // BIZ-CRIT-APPROVAL-001 §5.3 화면 판정(비권위): 2인 칸 = 중요정보 변경 + advisory APPROVAL(없으면 등록 완료 = APPROVAL).
  const changeMode = detail ? changeModeOf(detail) : 'SINGLE'
  const subjectMode = detail?.subjectCorrection ?? null
  const approvalPath = detail !== null && important && changeMode === 'APPROVAL'
  const correction = detail !== null && before !== null && subjectCorrectionChange(detail.business.businessType, before, contentOf(compactForm(form)))
  const typeLocked = subjectMode === 'BLOCKED' && detail?.business.businessType != null
  const corpLocked = subjectMode === 'BLOCKED' && before?.registration.corporateRegistrationNumber != null
  const showEvidence = approvalPath
  const showOptionalEvidence = detail !== null && !approvalPath && changeMode === 'SINGLE' && changed
  const pendingChange = pendingOverride !== undefined ? pendingOverride : detail?.pendingCriticalChange ?? null
  const waiting = detail !== null && pendingChange !== null
  /** 칸에 붙일 수 없는 오류(리뷰 NIT-1 — 국가·버전, 숨은 번호·법인번호 칸): 일반 문구로 알린다. */
  const unshownErrors = Object.keys(errors).filter((k) =>
    k === 'registration.countryCode' || k === 'version' || (k === 'registrationNumber' && detail !== null) ||
    (k === 'registration.corporateRegistrationNumber' && form.businessType !== 'CORPORATION') || (k === 'reason' && !showReason && !showOptionalReason) ||
    (k === 'evidenceRef' && !showEvidence && !showOptionalEvidence))
  const err = (fieldKey: string) => (errors[fieldKey] ? fieldErrorMessage(fieldKey, errors[fieldKey]!) : undefined)
  /**
   * ADMIN-BIZ-UI-FB-001 ⑥(사용자 Demo 검토 2026-11-29): 칸을 고치면 그 칸 오류(목록 행이면 그 목록 오류도)를 바로 지우고, 칸 오류가 하나도 남지 않으면 요약 오류도 지운다
   * (입력 검사 결과 'invalid' 또는 서버 400 INVALID_INPUT 요약만 — 거절·결과 불명 안내는 그대로). 다음 저장 때 화면 검사가 다시 정한다.
   */
  const dropErrors = (kept: Readonly<Record<string, string>>) => {
    if (Object.keys(kept).length === Object.keys(errors).length) return
    setErrors(kept)
    if (Object.keys(kept).length === 0 && (status.kind === 'invalid' || (status.kind === 'failed' && status.code === 'INVALID_INPUT'))) setStatus(IDLE)
  }
  const dropError = (key: string) => {
    if (!(key in errors)) return
    const { [key]: _dropped, ...kept } = errors
    dropErrors(kept)
  }
  const update = (patch: Partial<BusinessForm>) => {
    const next = { ...form, ...patch }
    setForm(next)
    if (Object.keys(errors).length > 0) dropErrors(errorsAfterEdit(errors, form, next))
  }

  /**
   * BIZ-GUIDE-ALIGN-001 §5.1(D-GOV-030 ⑬ — 제안 BR-BIZ-452): 오류 map을 반영한 **다음 렌더 뒤** 폼 안에서 화면 순서상 첫 `[aria-invalid="true"]` 입력(목록 묶음 오류는 그 묶음의 첫 입력)으로
   * `scrollIntoView({ block: 'center' })` + 초점. 서버 path 사전순이 아니라 DOM 순서다. 칸이 없거나 숨은 오류뿐이면 요약 오류로 초점(제출 1회당 1번).
   */
  useEffect(() => {
    if (errorGeneration === 0) return
    const first = formRef.current?.querySelector<HTMLElement>('[aria-invalid="true"], [data-invalid-group="true"]')
    const field = first && (first.matches('input, select, textarea, button') ? first : first.querySelector<HTMLElement>('input:not([disabled]), select:not([disabled]), textarea:not([disabled])'))
    const target = field ?? summaryRef.current
    if (!target) return
    target.scrollIntoView?.({ block: 'center' })
    target.focus()
  }, [errorGeneration])

  /**
   * §5.2(제안 BR-BIZ-453): 법인 → 개인이면 법인등록번호 칸을 비우고(칸 오류도 지움) 안내한다 — 다시 법인으로 바꿔도 되살리지 않는다. 수정 모드에서 저장된 법인번호가 있었으면 삭제 안내
   * (사업체 구분 변경은 중요정보 변경 — 승인 경로 판정은 기존 규칙 그대로). 본문은 개인이면 이미 null로 보낸다(서버 규칙 불변).
   */
  const changeType = (type: BusinessForm['businessType']) => {
    if (form.businessType === 'CORPORATION' && type === 'INDIVIDUAL') {
      const { 'registration.corporateRegistrationNumber': _dropped, ...kept } = errors
      if (Object.keys(kept).length !== Object.keys(errors).length) dropErrors(kept)
      setForm({ ...form, businessType: type, corporateRegistrationNumber: '' })
      // 리뷰 NIT-3: 지운 값이 없으면(빈 칸) '지웠습니다' 안내는 없다 — 저장된 법인번호 삭제 안내는 칸 값과 관계없이 보인다.
      setTypeNotice(before?.registration.corporateRegistrationNumber != null ? STORED_CORPORATE_NUMBER_NOTICE : form.corporateRegistrationNumber !== '' ? CORPORATE_NUMBER_CLEARED : null)
      return
    }
    setTypeNotice(null)
    update({ businessType: type })
  }

  /** §5.3: 중복 안내의 이관(상세 '이 사업자로 가맹점 등록'과 같은 순서 — 결과 불명 잠금 → 안내만, 진행 중 → 확인, 아니면 바로). */
  const continueWith = (business: BusinessRef) => {
    const state = handoffState()
    if (state === 'locked') setHandoff({ state: 'locked', business })
    else if (state === 'inProgress') setHandoff({ state: 'confirm', business })
    else {
      setHandoff(null)
      onContinue?.(business)
    }
  }

  const clearAll = () => {
    for (const name of ['form', 'reason', 'reasonForced', 'evidence', 'requested', 'retryConflict', 'errors', 'salesManagerRef', 'cmd.status', 'cmd.pending']) memory.remove(key(name))
    setNumber('')
    setDupCheck(null)
    setNumberFormatError(false)
    setConfirmAbandon(false)
    setConfirmed(null)
    dupGeneration.current += 1
    setDupBusy(false)
    setTypeNotice(null)
    setHandoff(null)
  }

  const call = (kind: CommandKind, payload: CommandPayload): Promise<BusinessCommandOutcome | { approvalId: string }> => {
    if (kind === 'createDraft' || kind === 'createRegistered') return api.createBusiness(payload as BusinessCreateInput)
    const businessId = detail!.business.businessId
    if (kind === 'request') return api.requestBusinessCriticalChange(businessId, payload as BusinessCriticalChangeInput)
    return kind === 'update' ? api.updateBusiness(businessId, payload as BusinessChangeInput) : api.completeBusinessRegistration(businessId, payload as BusinessChangeInput)
  }

  const send = async (next: Pending, retrying: boolean) => {
    setConfirmAbandon(false)
    // 공용 결과 불명 잠금(LOCK-UNIFY-001 — `cmd.status`·`cmd.pending`): 재전송 중에는 409만 확정.
    const result = await sendUnknownLocked(memory, key('cmd'), next, retrying, (p) => call(p.kind, p.payload), onSessionEnded)
    if (result.kind === 'decided') {
      if (next.kind === 'request') {
        // 승인 요청 201: 폼은 저장된 정보로(승인 전까지 지금 정보 유지), 안내 1줄, 호출자가 상세를 다시 읽는다(대기 배지).
        clearAll()
        setRequested(true)
        onRequested?.(detail!.business.businessId)
        return
      }
      const outcome = result.outcome as BusinessCommandOutcome
      if (outcome.outcome === 'SUCCEEDED' && outcome.reference) {
        clearAll()
        // BIZ-GUIDE-ALIGN-001 §5.4: REGISTERED 전이(REGISTERED 생성·등록 완료 — 재생 결과 포함)만 다음 업무 안내 대상.
        onSaved(outcome.reference, next.kind === 'createRegistered' || next.kind === 'complete')
        return
      }
      if (outcome.rejection === 'BUSINESS_CHANGE_REASON_REQUIRED') {
        setReasonForced(true)
        setErrors({ reason: 'REQUIRED' })
      }
    } else if (result.kind === 'failed') {
      const { code, error: e } = result
      if (retrying && next.kind === 'request' && RETRY_CONFLICT_CODES.includes(code)) {
        // 같은 키 재전송이 미해결 있음·이미 쓴 제안으로 거절됨 = 앞 시도가 승인 요청으로 접수됐을 수 있다 → 안내 + 상세 다시 읽기(대기 배지).
        setRetryConflict(true)
        onRequested?.(detail!.business.businessId)
      }
      if (code === 'INVALID_INPUT' && e instanceof ApiError && e.fieldErrors) {
        // 리뷰 NIT-1: 칸이 없는 path — 담당자 기본 지정은 담당자 묶음 오류로, 사유는 사유 칸을 강제로 보인다(그 밖은 일반 문구 — [unshownErrors]).
        const map: Record<string, string> = { ...fieldErrorMap(e.fieldErrors, next.sentForm) }
        for (const k of Object.keys(map)) {
          if (/^contacts\[[0-9]+\]\.primary$/.test(k)) {
            map.contacts ??= map[k]!
            delete map[k]
          }
        }
        if (map.reason) setReasonForced(true)
        if (map.salesManager === 'NOT_ALLOWED') {
          setSalesManagerRef('')
          setPickerGeneration((g) => g + 1)
        }
        setErrors(map)
        setErrorGeneration((g) => g + 1)
      }
    }
  }

  const submit = async (kind: CommandKind) => {
    if (locked || waiting) return
    setRequested(false)
    setRetryConflict(false)
    const sentForm = compactForm(form)
    setForm(withInputRows(sentForm))
    const creating = kind === 'createDraft' || kind === 'createRegistered'
    const target = kind === 'createRegistered' || kind === 'complete' || ((kind === 'update' || kind === 'request') && detail?.business.registrationStatus === 'REGISTERED') ? 'REGISTERED' : 'DRAFT'
    const found = validateForm(sentForm, creating ? createNumber : null, target)
    const map: Record<string, string> = { ...fieldErrorMap(found, sentForm) }
    if (showReason || showOptionalReason) {
      const problem = reason === '' ? (showReason ? 'REQUIRED' : null) : reasonError(reason)
      if (problem) map.reason = problem
    }
    if (showEvidence || showOptionalEvidence) {
      const problem = evidenceError(evidence, showEvidence)
      if (problem) map.evidenceRef = problem
    }
    // ADMIN-BIZ-UI-FB-001 B4(§4.6 — D-GOV-029 ②): 새 등록 완료는 영업 담당자 필수(이미 지정된 임시저장 사업자는 비워 두면 그대로 — 판정 권위는 서버).
    const registering = kind === 'createRegistered' || kind === 'complete'
    if (registering && salesManagerRef === '' && !detail?.salesManager) map.salesManager = 'REQUIRED'
    setErrors(map)
    if (Object.keys(map).length > 0) {
      setStatus({ kind: 'invalid' })
      setErrorGeneration((g) => g + 1)
      return
    }
    const content = contentOf(sentForm)
    const submissionId = newSubmissionId()
    const change: BusinessChangeInput = { submissionId, version: detail?.business.version ?? 0, reason: (showReason || showOptionalReason) && reason !== '' ? reason : null, ...content }
    // BIZ-CRIT-APPROVAL-001: 승인 요청은 근거 참조 필수, 1인 수정·등록 완료는 선택 근거를 넣었을 때만 키를 보낸다(근거 없는 본문은 이전과 같다).
    const withEvidence: BusinessChangeInput = showOptionalEvidence && evidence !== '' ? { ...change, evidenceRef: evidence } : change
    // 영업 담당자 참조는 새 등록 완료(REGISTERED 생성·등록 완료)이고 골랐을 때만 키를 보낸다(임시저장·수정 본문은 그대로 — MASTER 지문 불변, MINOR-B).
    const manager = registering && salesManagerRef !== '' ? { salesManagerRef } : {}
    const payload: CommandPayload = creating
      ? { submissionId, registrationStatus: kind === 'createDraft' ? 'DRAFT' : 'REGISTERED', registrationNumber: createNumber ?? '', ...content, ...manager }
      : kind === 'request' ? { ...change, evidenceRef: evidence }
        : kind === 'complete' ? { ...withEvidence, ...manager } : withEvidence
    // B5b: 번호는 1단계에서 이미 입력란을 비웠다(확인한 번호만 화면 상태 — 재전송 payload만 메모리, 기존 규칙).
    await send({ submissionId, kind, payload, sentForm }, false)
  }

  const resend = async () => {
    if (pending) await send(pending, true)
  }

  const abandon = () => {
    if (detail && onAbandon) {
      onAbandon()
      return
    }
    setPending(null)
    setStatus(IDLE)
    setConfirmAbandon(false)
  }

  const checkDuplicate = async () => {
    if (dupBusy) return
    // BIZ-GUIDE-ALIGN-001 §3.4(D-GOV-030 ⑩ P-3, D-GOV-031 ①): 새 입력 칸 — 형식 + 검증번호가 맞을 때만 번호 조회를 부른다(감사·버킷 소모 없음).
    // 검증번호는 이 화면 사전 검사뿐이다 — 같은 번호 조회 API는 찾기 경로와 공용이라 서버는 형식만 본다(BR-BIZ-430).
    if (!isNewRegistrationNumber(number)) {
      setNumberFormatError(true)
      return
    }
    setNumberFormatError(false)
    // B5b 리뷰 MINOR-2: 다른 번호 조회 화면(BusinessesScreen·MerchantRegistrationScreen)과 같게 보낸 즉시 입력란을 비운다(D-BIZLOOKUP-001) —
    // 오류·이미 있음 뒤 다시 확인하려면 번호를 다시 입력한다.
    const registrationNumber = number
    setNumber('')
    setDupCheck(null)
    const generation = ++dupGeneration.current
    setDupBusy(true)
    try {
      const result = await api.lookupBusinessByRegistrationNumber(registrationNumber)
      if (generation !== dupGeneration.current) return
      const item = result.items[0]
      if (item) setDupCheck({ kind: 'taken', item })
      else {
        // B5b: 없음 → 2단계(입력 폼). 확인한 번호는 화면 상태에만(조회 요청에서만 1회 전송 — D-BIZLOOKUP-001).
        // 리뷰 NIT-2(resetIfUnlocked 규칙): 잠기지 않은 지난 등록 결과(거절·실패 안내)는 새 2단계로 이어받지 않는다. 결과 불명 잠금은 그대로.
        if (!locked) {
          setPending(null)
          setStatus(IDLE)
        }
        setConfirmed(registrationNumber)
      }
    } catch (e) {
      const code = codeOf(e)
      // 세션 종료는 옛 확인이라도 알린다(로그인으로). 그 밖의 늦은 오류는 버린다.
      if (SESSION_ENDING.includes(code)) onSessionEnded?.(code)
      else if (generation === dupGeneration.current) setDupCheck({ kind: 'error', message: code === 'RATE_LIMITED' ? BRN_RATE_LIMITED : ERROR_MESSAGES[code] })
    } finally {
      if (generation === dupGeneration.current) setDupBusy(false)
    }
  }

  const changeNumber = (digits: string) => {
    // 리뷰 MINOR-1: 확인 중에는 입력란이 잠기지만, 그래도 번호가 바뀌면 진행 중 확인의 결과는 버린다.
    if (dupBusy) {
      dupGeneration.current += 1
      setDupBusy(false)
    }
    setNumber(digits)
    // 지침서 §3: 번호가 바뀌면 중복 확인 결과는 즉시 무효.
    setDupCheck(null)
    setNumberFormatError(false)
  }

  const existingText = (item: BusinessLookupItem) => `${item.businessName} · ${displayRegistrationNumber(item.registrationNumber)}`
  const title = !detail ? '사업자 등록' : detail.business.registrationStatus === 'DRAFT' ? '사업자 이어서 입력' : '사업자 수정'
  // BIZ-GUIDE-ALIGN-001 §3.4(제안 BR-BIZ-441): 10자리가 아니면 형식 문구, 10자리인데 검증번호 불일치면 검증번호 문구(화면이 입력을 안다 — 서버 400 FORMAT도 같은 규칙).
  const numberError = numberFormatError ? newRegistrationNumberMessage(number) : err('registrationNumber')
  const createNumberError = errors.registrationNumber === 'FORMAT' && createNumber !== null ? newRegistrationNumberMessage(createNumber) : err('registrationNumber')

  // ── 목록 행 갱신 ──
  const setRow = <K extends 'businessTypes' | 'businessItems'>(list: K, index: number, value: string) =>
    update({ [list]: form[list].length === 0 ? [value] : form[list].map((v, i) => (i === index ? value : v)) } as Partial<BusinessForm>)
  const addressFields = (prefix: 'registeredAddress' | 'actualAddress', label: string) => {
    const address = form[prefix]
    const set = (patch: Partial<AddressForm>) => update({ [prefix]: { ...address, ...patch } } as Partial<BusinessForm>)
    return (
      <>
        <Row width="xs" label={`${label} 우편번호`} required={prefix === 'registeredAddress' ? 'registration' : undefined} error={err(`${prefix}.postalCode`)}>
          {(describedBy, id) => <Input id={id} value={address.postalCode} inputMode="numeric" autoComplete="off" onChange={(e) => set({ postalCode: e.target.value })} aria-describedby={describedBy} aria-invalid={!!err(`${prefix}.postalCode`) || undefined} />}
        </Row>
        <Row width="full" label={`${label} 기본주소`} required={prefix === 'registeredAddress' ? 'registration' : undefined} error={err(`${prefix}.baseAddress`)}>
          {(describedBy, id) => <Input id={id} value={address.baseAddress} autoComplete="off" onChange={(e) => set({ baseAddress: e.target.value })} aria-describedby={describedBy} aria-invalid={!!err(`${prefix}.baseAddress`) || undefined} />}
        </Row>
        <Row width="full" label={`${label} 상세주소(선택)`} error={err(`${prefix}.detailAddress`)}>
          {(describedBy, id) => <Input id={id} value={address.detailAddress} autoComplete="off" onChange={(e) => set({ detailAddress: e.target.value })} aria-describedby={describedBy} aria-invalid={!!err(`${prefix}.detailAddress`) || undefined} />}
        </Row>
      </>
    )
  }

  // LAYOUT-ROLLOUT B5(사용자 결정 2026-11-19 — 모든 입력 화면 폼 줄): 대표자·담당자 줄 끝 짧은 '삭제'(접근 가능한 이름 '대표자 n 삭제' 그대로), '추가'는 입력 열 보조 버튼(h-8).
  // 버튼 모양만 [workspace]를 따른다(.btn ↔ 기존 shadcn Button). 최대 개수·비활성 조건 그대로.
  const removeButton = (name: string, onClick: () => void) => (
    <ActionButton workspace={workspace} type="button" variant="outline" aria-label={name} className="h-9 py-0" onClick={onClick}>삭제</ActionButton>
  )
  const addButton = (label: string, disabled: boolean, onClick: () => void) => (
    <ActionButton workspace={workspace} type="button" variant="outline" size="sm" className="h-8 py-0" disabled={disabled} onClick={onClick}>{label}</ActionButton>
  )
  /**
   * ADMIN-BIZ-UI-FB-001 ③(사용자 Demo 검토 2026-11-29): 업태·종목은 입력 한 칸씩(이름 '업태'·'종목' — 번호 없음, 행 추가·삭제 없음). 저장 구조·API는 목록 그대로 —
   * 칸은 목록의 첫 값만 고치고, 기존 사업자의 나머지 값은 읽기 안내로 보이고 저장 때 그대로 보낸다(조용히 지우지 않는다). 나머지 값의 오류는 안내 줄에.
   */
  // BIZ-KYC-CONTACT-001 S1(D-GOV-038 ③): 업태·종목은 사업자 정보 2열 grid의 한 행(왼쪽 업태 · 오른쪽 종목). 칸(grid 칸)이 줄 사이 선을 가진다 — 안내 줄이 있는 쪽이 길어져도
  // 두 칸이 같은 높이(grid stretch)라 선이 나란하다. 칸 안 폼 줄은 선 없음(겹선 방지 — 감싸개의 자식 선택 규칙, 폼 줄 class는 그대로).
  const categoryRow = (list: 'businessTypes' | 'businessItems', label: string, className?: string) => {
    const [first = '', ...rest] = form[list]
    const restError = rest.map((_, j) => err(`${list}[${j + 1}]`)).find((e) => e !== undefined)
    return (
      <div className={cn('flex min-w-0 flex-col border-b [&>.fieldrow]:border-b-0', className)}>
        <FormRow label={label} width="md" required="registration" error={err(`${list}[0]`)}>
          {(describedBy, id) => <Input id={id} value={first} autoComplete="off" onChange={(e) => setRow(list, 0, e.target.value)} aria-describedby={describedBy} aria-invalid={!!err(`${list}[0]`) || undefined} />}
        </FormRow>
        {rest.length > 0 && (
          <p role="note" aria-label={`기존 ${label}`} className="fieldoffset m-0 text-xs text-muted-foreground">
            {`기존 ${label} ${rest.length}개 더 있음: ${rest.join(', ')} (그대로 저장됩니다)`}
            {restError && <span className="block text-destructive">{restError}</span>}
          </p>
        )}
      </div>
    )
  }

  /** §5.3(제안 BR-BIZ-450): 기존 사업자의 가맹점 수(종료 포함 — 목록과 같은 기준). 응답에 없으면 그리지 않는다. */
  const merchantCountText = (item: BusinessLookupItem) => (item.merchantCount === undefined ? '' : ` · 가맹점 ${item.merchantCount}개`)
  /**
   * §5.3(제안 BR-BIZ-451): '이 사업자로 가맹점 등록' — REGISTERED + 이관 경로가 있을 때(OPERATOR)만. DRAFT면 버튼 대신 안내 한 줄. 이 폼에 결과 불명 잠금이 있으면 막는다
   * (다른 화면으로 넘어가 잠금 안내를 놓치지 않게). 내부 키는 가맹점 등록 메모리로만 간다(DOM에 없음).
   */
  const existingHandoff = (item: BusinessLookupItem) => {
    if (!onContinue) return null
    if (item.registrationStatus === 'DRAFT') return <span className="text-xs text-muted-foreground">임시저장 사업자에는 새 가맹점을 등록할 수 없습니다</span>
    if (item.registrationStatus !== 'REGISTERED') return null
    return (
      <ActionButton workspace={workspace} type="button" size="sm" disabled={locked}
        onClick={() => continueWith({ businessId: item.businessId, name: item.businessName, registrationNumber: item.registrationNumber })}>
        이 사업자로 가맹점 등록
      </ActionButton>
    )
  }
  const handoffNotes = handoff && (
    handoff.state === 'locked'
      ? <WarningNote>가맹점 등록에 결과 확인이 필요한 단계가 있습니다 — 가맹점 등록에서 '같은 내용 다시 보내기'로 먼저 확인하세요.</WarningNote>
      : (
        <div role="group" aria-label="가맹점 등록 새로 시작 확인" className="flex flex-col gap-2">
          <WarningNote>진행 중인 가맹점 등록이 있습니다. 그 내용을 지우고 이 사업자로 새로 시작할까요? (이미 저장된 가맹점·계약은 지워지지 않습니다)</WarningNote>
          <span className="flex justify-end gap-2">
            <ActionButton workspace={workspace} type="button" variant="outline" size="sm" onClick={() => setHandoff(null)}>취소</ActionButton>
            <ActionButton workspace={workspace} type="button" size="sm"
              onClick={() => {
                const business = handoff.business
                setHandoff(null)
                if (handoffState() === 'locked') setHandoff({ state: 'locked', business })
                else onContinue?.(business)
              }}>
              새로 시작
            </ActionButton>
          </span>
        </div>
      )
  )

  // B5b 번호 확인 결과(두 모양 공통): 이미 있으면 "이미 등록한 사업자입니다" + 상호·번호(원문 하이픈 — D-BIZ-003·D-PII-001)·등록 상태 + '정보 보기'(내부 키는 그리지 않는다).
  // 없으면 결과 상자 없이 바로 2단계(입력 폼)로 간다. 조회 오류는 기존 문구(429 = 번호 공유 버킷 문구).
  const dupResult = (
    <>
      {dupCheck?.kind === 'taken' && (
        <div role="status" aria-label="등록 여부 확인 결과" className="flex flex-col gap-2 rounded-md border border-destructive/40 px-3 py-2 text-sm">
          <span className="font-medium">이미 등록한 사업자입니다.</span>
          <span>{`${existingText(dupCheck.item)} (${REGISTRATION_STATUS_LABELS[dupCheck.item.registrationStatus] ?? dupCheck.item.registrationStatus})${merchantCountText(dupCheck.item)}`}</span>
          <span className="flex flex-wrap items-center gap-2">
            <ActionButton workspace={workspace} type="button" variant="outline" size="sm" onClick={() => onOpenBusiness(dupCheck.item.businessId)}>정보 보기</ActionButton>
            {existingHandoff(dupCheck.item)}
          </span>
          {handoffNotes}
        </div>
      )}
      {dupCheck?.kind === 'error' && <WarningNote>{dupCheck.message}</WarningNote>}
    </>
  )

  const description = detail ? `${detail.business.businessName} · ${displayRegistrationNumber(detail.business.registrationNumber)} (${REGISTRATION_STATUS_LABELS[detail.business.registrationStatus] ?? detail.business.registrationStatus})` : '사업자 기본정보를 입력합니다. 임시저장 뒤 이어서 입력할 수 있습니다.'
  const requirements = (
    <p className={workspace ? 'subtle' : 'text-xs text-muted-foreground'}>
      임시저장은 사업체 구분·사업자등록번호·상호만 있으면 됩니다. 등록 완료에는 개업일·사업장 주소·대표자·업태·종목·업무 담당자(주 담당자 1명 이상)·영업 담당자가 필요하고, 법인은 법인등록번호도 필요합니다.
      등록 완료는 내부 기본정보 등록 완료를 뜻하며 진위확인·AML/KYB·계약 승인이 아닙니다.
    </p>
  )
  const reasonFields = (
    <>
      {showReason && (
        // 리뷰 N-2: 중요정보 변경으로 사유가 필요할 때만 보이는 칸 — 보이는 동안 늘 필수(*).
        <Row width="full" label="사유 및 비고" required="always" error={err('reason')} hint="중요정보(상호·사업체 구분·대표자·개업일·법인등록번호)를 바꾸려면 사유가 필요합니다. 개인정보를 적지 마세요.">
          {(describedBy, id) => <Textarea id={id} value={reason} rows={2} onChange={(e) => { setReason(e.target.value); dropError('reason') }} aria-describedby={describedBy} aria-invalid={!!err('reason') || undefined} />}
        </Row>
      )}
      {showOptionalReason && (
        <Row width="full" label="사유 및 비고(선택)" error={err('reason')} hint="일반정보만 바뀌어 사유는 선택입니다(남기면 변경 이력에 기록). 개인정보를 적지 마세요.">
          {(describedBy, id) => <Textarea id={id} value={reason} rows={2} onChange={(e) => { setReason(e.target.value); dropError('reason') }} aria-describedby={describedBy} aria-invalid={!!err('reason') || undefined} />}
        </Row>
      )}
      {showEvidence && (
        // 리뷰 N-2: 2인 경로(승인 요청)일 때만 보이는 필수 칸.
        <Row width="lg" label="근거 참조" required="always" error={err('evidenceRef')} hint={EVIDENCE_HINT}>
          {(describedBy, id) => <Input id={id} value={evidence} autoComplete="off" onChange={(e) => { setEvidence(e.target.value); dropError('evidenceRef') }} aria-describedby={describedBy} aria-invalid={!!err('evidenceRef') || undefined} />}
        </Row>
      )}
      {showOptionalEvidence && (
        <Row width="lg" label="근거 참조(선택)" error={err('evidenceRef')} hint="등록 정보 수정의 근거가 있으면 적습니다(변경 이력에는 '근거 있음'만 남습니다). 개인정보·카드번호를 적지 마세요.">
          {(describedBy, id) => <Input id={id} value={evidence} autoComplete="off" onChange={(e) => { setEvidence(e.target.value); dropError('evidenceRef') }} aria-describedby={describedBy} aria-invalid={!!err('evidenceRef') || undefined} />}
        </Row>
      )}
    </>
  )
  const hasNotice = requested || status.kind === 'invalid' || status.kind === 'failed' || status.kind === 'unknown' || (status.kind === 'decided' && status.outcome.outcome === 'REJECTED')

  // MERCHANT-IA-001 B5(D-ADMIN-UI-011 ②): 입력 칸 묶음을 한 번만 정의하고 두 배치(등록 탭 / 사업자 상세 — 사업자 정보·대표자·담당자)가 같이 쓴다 — 칸·이름·검사·aria 그대로.
  const typeRow = (
            <div role="radiogroup" aria-label="사업체 구분" aria-required="true" aria-invalid={!!err('businessType') || undefined} aria-describedby={err('businessType') ? typeErrorId : undefined} className="fieldrow border-b py-2 text-sm last:border-b-0">
              <span aria-hidden="true" data-required="always" className="fieldlabel text-muted-foreground">사업체 구분</span>
              <span className="flex flex-wrap gap-4">
                {(['INDIVIDUAL', 'CORPORATION'] as const).map((type) => (
                  <label key={type} className="flex items-center gap-1.5">
                    <input type="radio" name={`${primaryGroup}-type`} value={type} checked={form.businessType === type} disabled={typeLocked} onChange={() => changeType(type)} />
                    {type === 'INDIVIDUAL' ? '개인' : '법인'}
                  </label>
                ))}
              </span>
              {err('businessType') && <p id={typeErrorId} className="fieldnote text-xs text-destructive">{err('businessType')}</p>}
              {typeNotice && <p role="status" className="fieldnote text-xs text-muted-foreground">{typeNotice}</p>}
            </div>
  )
  // BIZ-CRIT-APPROVAL-001 §3.6: 이력 있는 사업자(BLOCKED)는 기존 구분·법인등록번호를 바꿀 수 없다 — 잠금 + 안내(첫 입력은 열림).
  const blockedNote = (typeLocked || corpLocked) && (
    <div role="note" aria-label="사업체 구분·법인등록번호 변경 불가"><WarningNote>{BLOCKED_NOTICE}</WarningNote></div>
  )
  const correctionNote = correction && subjectMode === 'ALLOWED_WITH_APPROVAL' && (
    <div role="note" aria-label="정정 안내"><WarningNote>{CORRECTION_NOTICE}</WarningNote></div>
  )
  // §5.3 저장 줄 위 안내: 승인 대기 중(버튼 막힘) / 2인 경로 / 정정 / 차단.
  const pathNotes = (
    <>
      {waiting && <div role="note" aria-label="승인 대기 안내"><WarningNote>{WAITING_NOTICE}</WarningNote></div>}
      {approvalPath && <div role="note" aria-label="승인 필요 안내"><WarningNote>{APPROVAL_NOTICE}</WarningNote></div>}
      {correctionNote}
      {blockedNote}
    </>
  )
  const showReasonBlock = showReason || showOptionalReason || showEvidence || showOptionalEvidence
  const hasPathNotes = waiting || approvalPath || !!correctionNote || !!blockedNote
  const numberRow = <>
            {detail ? (
              // LAYOUT-ROLLOUT B5: 수정 모드 번호는 읽기 전용 줄(B2 ReadOnlyGroup과 같은 방식 — group 이름 = aria-label, 이름 span aria-hidden 왼쪽, 점선 값 상자 sm(번호 10자리 열),
              // 변경 미지원 문구는 이름 뒤 '?' 말풍선). 문구 그대로, 번호는 원문 하이픈 표시(D-BIZ-007). workspace + 수정 모드도 같은 줄(리뷰 NIT — 번호 줄 정리).
              <div role="group" aria-label="사업자등록번호" aria-describedby={numberHelpId} className="fieldrow border-b py-2 text-sm last:border-b-0">
                {/* 사용자 요청(2026-11-30 — 설명은 '?' 말풍선): 변경 미지원 문구는 이름 뒤 말풍선으로(옛 입력 열 아래 .fieldnote). 줄(group)도 말풍선을 설명으로 참조한다. */}
                <span className="fieldlabelgroup">
                  <span aria-hidden="true" data-required="always" className="fieldlabel text-muted-foreground">사업자등록번호</span>
                  <HelpTip label="사업자등록번호" id={numberHelpId}>{NUMBER_FIXED_HELP}</HelpTip>
                </span>
                <div className="fieldcontrol fw-sm">
                  <span className="flex min-h-9 items-center rounded-md border border-dashed px-3 font-mono">{displayRegistrationNumber(detail.business.registrationNumber)}</span>
                </div>
              </div>
            ) : (
              // B5b(D-ADMIN-UI-011 ①): 2단계 번호는 1단계에서 확인한 번호를 읽기 전용 줄로 고정한다(원문 하이픈 — D-PII-001). '번호 다시 입력'은 1단계로(보내는 중·결과 불명이면 막는다).
              <div role="group" aria-label="사업자등록번호" className="fieldrow border-b py-2 text-sm last:border-b-0">
                <span aria-hidden="true" data-required="always" className="fieldlabel text-muted-foreground">사업자등록번호</span>
                {/* D-BIZ-005: '저장 후 변경할 수 없습니다'는 결과 경고라 말풍선이 아니라 입력 열 아래에 늘 보인다(아래 .fieldnote). */}
                <div className="fieldcontrol fw-sm flex items-center gap-2">
                  <span className="flex min-h-9 items-center rounded-md border border-dashed px-3 font-mono">{createNumber === null ? '' : displayRegistrationNumber(createNumber)}</span>
                  <ActionButton workspace={workspace} type="button" variant="outline" className="h-9 py-0" disabled={locked} onClick={() => { dupGeneration.current += 1; setConfirmed(null); setDupCheck(null) }}>번호 다시 입력</ActionButton>
                </div>
                {/* BIZ-GUIDE-ALIGN-001 §3.4: 저장 시 서버가 번호를 거절하면(400 FORMAT — 화면 검사와 어긋난 경우) 이 줄에 문구를 보인다. */}
                {createNumberError && <p className="fieldnote text-xs text-destructive">{createNumberError}</p>}
                <p className="fieldnote text-xs text-muted-foreground">{DRAFT_HINT}</p>
              </div>
            )}
</>
  const nameRow = <>
            <Row width="lg" label="상호" required="always" error={err('displayName')}>
              {(describedBy, id) => <Input id={id} value={form.displayName} autoComplete="off" onChange={(e) => update({ displayName: e.target.value })} aria-describedby={describedBy} aria-invalid={!!err('displayName') || undefined} />}
            </Row>
</>
  const corpRow = <>
            {form.businessType === 'CORPORATION' && (
              <Row width="sm" label="법인등록번호" required="registration" error={err('registration.corporateRegistrationNumber')}>
                {(describedBy, id) => (
                  <DigitsInput id={id} value={form.corporateRegistrationNumber} onValueChange={(v) => update({ corporateRegistrationNumber: v })} format={formatCorporateNumber} maxDigits={13} placeholder="000000-0000000"
                    readOnly={corpLocked} aria-describedby={describedBy} aria-invalid={!!err('registration.corporateRegistrationNumber') || undefined} />
                )}
              </Row>
            )}
</>
  const openingRow = <>
            <Row width="sm" label="개업일" required="registration" error={err('registration.openingDate')}>
              {(describedBy, id) => <Input id={id} type="date" value={form.openingDate} onChange={(e) => update({ openingDate: e.target.value })} aria-describedby={describedBy} aria-invalid={!!err('registration.openingDate') || undefined} />}
            </Row>
</>
  const englishRow = <>
            <Row width="lg" label="영문 상호(선택)" error={err('registration.englishName')}>
              {(describedBy, id) => <Input id={id} value={form.englishName} autoComplete="off" onChange={(e) => update({ englishName: e.target.value })} aria-describedby={describedBy} aria-invalid={!!err('registration.englishName') || undefined} />}
            </Row>
</>
  const addressBlock = <>
            {addressFields('registeredAddress', '사업장')}
            <label className="fieldoffset flex items-center gap-2 text-sm">
              <input type="checkbox" checked={form.actualDifferent} onChange={(e) => update({ actualDifferent: e.target.checked })} />
              실사업장이 사업장과 다름
            </label>
            {form.actualDifferent && addressFields('actualAddress', '실사업장')}
</>
  const representativesBlock = <>
            <div className="flex flex-col">
              {form.representatives.map((r, i) => (
                <div key={i} className="flex flex-col">
                  <FormRow label={`대표자 ${i + 1} 이름`} width="md" required={i === 0 ? 'registration' : undefined} error={err(`representatives[${i}].name`)}
                    trailing={removeButton(`대표자 ${i + 1} 삭제`, () => update({ representatives: form.representatives.filter((_, j) => j !== i) }))}>
                    {(describedBy, id) => (
                      <Input id={id} value={r.name} autoComplete="off" onChange={(e) => update({ representatives: form.representatives.map((x, j) => (j === i ? { ...x, name: e.target.value } : x)) })}
                        aria-describedby={describedBy} aria-invalid={!!err(`representatives[${i}].name`) || undefined} />
                    )}
                  </FormRow>
                  <FormRow label={`대표자 ${i + 1} 유형`} width="sm" error={err(`representatives[${i}].type`)} help={i === 0 ? REPRESENTATIVE_TYPE_HELP : undefined}>
                    {(describedBy, id) => (
                      <NativeSelect id={id} aria-label={`대표자 ${i + 1} 유형`} value={r.type} onChange={(e) => update({ representatives: form.representatives.map((x, j) => (j === i ? { ...x, type: e.target.value } : x)) })}
                        aria-describedby={describedBy} aria-invalid={!!err(`representatives[${i}].type`) || undefined}>
                        {Object.entries(REPRESENTATIVE_TYPE_LABELS).map(([code, label]) => <option key={code} value={code}>{label}</option>)}
                      </NativeSelect>
                    )}
                  </FormRow>
                </div>
              ))}
              <div className="fieldoffset">
                {addButton('대표자 추가', form.representatives.length >= MAX_REPRESENTATIVES, () => update({ representatives: [...form.representatives, { name: '', type: 'JOINT' }] }))}
              </div>
            </div>
</>
  const phoneRow = <>
            {/* BIZ-KYC-CONTACT-001 S1: 넓은 화면은 이메일과 한 행(마지막 행 — 선 없음), 좁으면 쌓여 선이 둘을 나눈다.
                S2(§10.1 — D-GOV-040 ①): 사업체 전화는 선택 — † 제거·'(선택)'. */}
            <FormRow width="sm" label="사업체 전화(선택)" error={err('registration.phoneNumber')} className="lg:border-b-0">
              {(describedBy, id) => (
                <DigitsInput id={id} value={form.phoneNumber} onValueChange={(v) => update({ phoneNumber: v })} format={formatPhone} maxDigits={12} aria-describedby={describedBy} aria-invalid={!!err('registration.phoneNumber') || undefined} />
              )}
            </FormRow>
</>
  const emailRow = <>
            <Row width="full" label="사업체 이메일(선택)" error={err('registration.email')}>
              {(describedBy, id) => <Input id={id} value={form.email} autoComplete="off" onChange={(e) => update({ email: e.target.value })} aria-describedby={describedBy} aria-invalid={!!err('registration.email') || undefined} />}
            </Row>
</>
  const contactsBlock = <>
            {/*
              BIZ-KYC-CONTACT-001 S2(§10.4 — D-GOV-040 ⑤⑥⑦, 옛 B4 '사업자 담당자 1명' 대체): 업무 담당자 여러 명(최대 5) — 담당자마다 이름(md)·이메일(full)·전화(sm)·역할 체크
              (주 담당자·계약·정산·기술·보안, 서버 선언 순서). '담당자 추가'·줄 끝 '삭제'(2명 이상일 때). 본문 primary는 역할에서 파생(roles ∋ PRIMARY).
              † = 등록 완료 시 필요한 칸(첫 담당자 이름·이메일·전화와 역할 — 등록 완료에는 주 담당자 1명 이상).
            */}
            <div className="flex flex-col">
              {form.contacts.map((c, i) => {
                const setContact = (patch: Partial<ContactForm>) => update({ contacts: form.contacts.map((x, j) => (j === i ? { ...x, ...patch } : x)) })
                const toggleRole = (role: string, on: boolean) => {
                  const roles = CONTACT_ROLES.filter((r) => (r === role ? on : c.roles.includes(r)))
                  setContact({ roles, primary: roles.includes('PRIMARY') })
                }
                const name = form.contacts.length > 1 ? `업무 담당자 ${i + 1}` : '업무 담당자'
                return (
                  <div key={i} className="flex flex-col">
                    <FormRow label={`${name} 이름`} width="md" required={i === 0 ? 'registration' : undefined} error={err(`contacts[${i}].name`)} help={i === 0 ? CONTACT_HELP : undefined}
                      trailing={form.contacts.length > 1 ? removeButton(`${name} 삭제`, () => update({ contacts: form.contacts.filter((_, j) => j !== i) })) : undefined}>
                      {(describedBy, id) => <Input id={id} value={c.name} autoComplete="off" onChange={(e) => setContact({ name: e.target.value })} aria-describedby={describedBy} aria-invalid={!!err(`contacts[${i}].name`) || undefined} />}
                    </FormRow>
                    <FormRow label={`${name} 이메일`} width="full" required={i === 0 ? 'registration' : undefined} error={err(`contacts[${i}].email`)}>
                      {(describedBy, id) => <Input id={id} value={c.email} autoComplete="off" onChange={(e) => setContact({ email: e.target.value })} aria-describedby={describedBy} aria-invalid={!!err(`contacts[${i}].email`) || undefined} />}
                    </FormRow>
                    <FormRow label={`${name} 전화`} width="sm" required={i === 0 ? 'registration' : undefined} error={err(`contacts[${i}].phoneNumber`)}>
                      {(describedBy, id) => (
                        <DigitsInput id={id} value={c.phoneNumber} onValueChange={(v) => setContact({ phoneNumber: v })} format={formatPhone} maxDigits={12} aria-describedby={describedBy} aria-invalid={!!err(`contacts[${i}].phoneNumber`) || undefined} />
                      )}
                    </FormRow>
                    <FormRow label={`${name} 역할`} width="full" required={i === 0 ? 'registration' : undefined} error={err(`contacts[${i}].roles`)}>
                      {(describedBy, id) => (
                        <div id={id} role="group" aria-label={`${name} 역할`} aria-describedby={describedBy} aria-invalid={!!err(`contacts[${i}].roles`) || undefined}
                          className="flex min-h-9 flex-wrap items-center gap-x-4 gap-y-1">
                          {CONTACT_ROLES.map((role) => (
                            <label key={role} className="flex items-center gap-1.5 text-sm">
                              <input type="checkbox" checked={c.roles.includes(role)} onChange={(e) => toggleRole(role, e.target.checked)} />
                              {CONTACT_ROLE_LABELS[role]}
                            </label>
                          ))}
                        </div>
                      )}
                    </FormRow>
                  </div>
                )
              })}
              <div className="fieldoffset">
                {addButton('담당자 추가', form.contacts.length >= MAX_CONTACTS, () => update({ contacts: [...form.contacts, NEW_CONTACT_ROW()] }))}
              </div>
            </div>
</>
  /**
   * BIZ-KYC-CONTACT-001 S1(§10.1 — D-GOV-038 ④): 사업체 전화·사업체 이메일은 사업자 정보 카드에서 빠져 담당자 영역 아래 '사업체 연락처(선택)' 한 줄(넓은 화면 2칸)로.
   * 칸 이름·값·검사·본문은 그대로(위치만). 묶음 이름은 보이는 글자(aria-labelledby).
   */
  const businessContactLine = (
            <div role="group" aria-labelledby={businessContactId} className="flex flex-col border-t">
              <p id={businessContactId} className="m-0 pt-2 text-xs font-semibold text-muted-foreground">사업체 연락처(선택)</p>
              <div className="grid gap-x-8 lg:grid-cols-2">
                {phoneRow}
                {emailRow}
              </div>
            </div>
  )
  // ADMIN-BIZ-UI-FB-001 B4(§4.6 — D-GOV-029 ②): 새 등록 완료(사업자 등록·임시저장 사업자의 등록 완료)에만 영업 담당자 고르기(등록 완료 시 필수 †). 등록 완료 사업자 수정에는 없다
  // (지정·변경은 상세 '등록·영업 담당자'). 이미 지정된 임시저장 사업자는 비워 두면 그대로 둔다(다른 사람을 고르면 서버가 거절 — 바꾸기는 상세에서).
  const newRegistration = !detail || detail.business.registrationStatus === 'DRAFT'
  const currentManager = detail?.salesManager ?? null
  const salesManagerBlock = newRegistration && (
            // 사용자 요청(2026-11-30): 고르는 법(고정 설명)은 '?' 말풍선, 현재 지정된 담당자(상태)는 입력 열 아래 그대로.
            <Row width="md" label="영업 담당자" required="registration" error={err('salesManager')} help={SALES_MANAGER_HELP}
              hint={currentManager ? `현재 ${internalManagerText(currentManager, 'salesManager')} — 그대로 두려면 비워 두세요(바꾸기는 상세의 '등록·영업 담당자'에서).` : undefined}>
              {(describedBy, id) => (
                <SalesManagerPicker key={pickerGeneration} api={api} purpose="REGISTRATION" id={id} value={salesManagerRef} enabled={!locked} describedBy={describedBy} invalid={!!err('salesManager')} onSessionEnded={onSessionEnded}
                  onChange={(ref) => { setSalesManagerRef(ref); dropError('salesManager') }} />
              )}
            </Row>
  )

  /**
   * 칸 배치(MERCHANT-IA-001 B5 — D-ADMIN-UI-011 ② pg-lab식, 사용자 요청 2026-11-30 "등록 = 수정·상세와 같은 UI"): 등록 탭·상세 편집 폼·수정 폼이 이 한 묶음을 같이 쓴다.
   * BIZ-KYC-CONTACT-001 S1(§10.1 — D-GOV-038 ①③④⑤): 섹션 '사업자 정보'(옛 '회사') = 2열 grid 한 판(`.bizinfo` — lg(1024px) 이상 2칸, 그 아래는 1칸으로 쌓임)의 줄 짝
   * 구분|번호 · 상호|영문 상호 · 법인등록번호(법인만)|개업일 · 업태|종목, 그 아래 2칸 전체 폭 사업장 주소. 개인은 3행이 개업일 + 빈 칸(선만 잇는 장식 — 칸 이름 없음, aria-hidden).
   * 칸은 grid의 직접 자식이라 한 행 두 칸이 같은 높이로 늘어나 줄 사이 선이 나란하다. 폭 규칙(.fw-*)은 입력 칸에만(감싸개에 폭 규칙 없음).
   * 사업체 전화·이메일은 담당자 섹션 아래 '사업체 연락처(선택)' 한 줄. 그다음 대표자 / 업무 담당자 / (새 등록 완료면) 영업 담당자. 국가 줄은 없다(늘 KR — Q-IA-2, 본문은 그대로 KR).
   * 칸 이름·검사·aria·본문은 그대로(위치만 — 같은 입력 → 같은 요청 본문).
   */
  const fieldSections = (
    <>
      {/* B5 리뷰 NIT-2: 사업자 정보 섹션에는 사업 내용·주소 두 목록 오류가 함께 올 수 있다 — 둘 다 보인다.
          BIZ-GUIDE-ALIGN-001 §5.1: 누락 칸 이동 표시는 섹션 전체가 아니라 그 목록 묶음(업태·종목 / 사업장 주소)에 — 섹션 첫 입력(사업체 구분)으로 가지 않고 화면 순서를 지킨다.
          업태·종목 묶음은 grid 칸을 깨지 않게 display: contents(DOM 묶음만 — 이동 대상 찾기용). */}
      <Section label="사업자 정보" groupMarked={false} error={[err('categories'), err('addresses')].filter(Boolean).join(' ') || undefined}>
        <div className="bizinfo grid gap-x-8 lg:grid-cols-2">
          {typeRow}
          {numberRow}
          {nameRow}
          {englishRow}
          {corpRow}
          {openingRow}
          {form.businessType !== 'CORPORATION' && <div aria-hidden="true" className="hidden border-b lg:block" />}
          <div className="contents" data-category-row="" data-invalid-group={err('categories') ? 'true' : undefined}>
            {categoryRow('businessTypes', '업태', 'lg:col-start-1')}
            {categoryRow('businessItems', '종목')}
          </div>
          <div className="flex min-w-0 flex-col lg:col-span-2" data-invalid-group={err('addresses') ? 'true' : undefined}>{addressBlock}</div>
        </div>
      </Section>
      <Section label="대표자" error={err('representatives')}>{representativesBlock}</Section>
      <Section label="업무 담당자" error={err('contacts')}>
        {contactsBlock}
        {businessContactLine}
      </Section>
      {salesManagerBlock && <Section label="영업 담당자">{salesManagerBlock}</Section>}
    </>
  )

  const formNode = (
      <form ref={formRef} noValidate onSubmit={(e) => e.preventDefault()} className={workspace ? undefined : 'flex flex-col gap-4'}>
        {/* WS8: 시안 구성에서는 섹션(section > .cardtop + .cardbody)이 위아래 여백을 가지므로 fieldset 간격을 두지 않는다. */}
        <fieldset disabled={locked} className={workspace ? 'm-0 min-w-0 border-0 p-0' : 'm-0 flex min-w-0 flex-col gap-4 border-0 p-0'}>
          {/* 사용자 요청(2026-11-30 — 등록 화면 = 수정·상세 화면): 등록 탭도 상세 편집 폼과 같은 섹션·칸 배치([fieldSections]). workspace면 카드 좌우 23px(.cardbody). */}
          {workspace ? <div className="cardbody"><div className="flex flex-col gap-4">{fieldSections}</div></div> : fieldSections}

          {workspace ? showReasonBlock && <div className="cardbody">{reasonFields}</div> : reasonFields}
        </fieldset>
        {workspace ? hasPathNotes && <div className="cardbody">{pathNotes}</div> : pathNotes}

        {/* WS8: 저장 줄은 .cardbody(카드 좌우 23px) 안 오른쪽 — 안내 p.subtle · 저장 group · 보이는 진행 글자. */}
        <div className={workspace ? 'cardbody items-end' : 'flex flex-col items-end gap-2'}>
          {!detail && <p className={workspace ? 'subtle' : 'text-xs text-muted-foreground'}>사업자등록번호는 저장 후 변경할 수 없습니다.</p>}
          <div role="group" aria-label="저장" className="flex flex-wrap justify-end gap-2">
            {approvalPath ? (
              <ActionButton workspace={workspace} type="button" disabled={locked || waiting} aria-busy={status.kind === 'busy'} onClick={() => submit('request')}>
                {!workspace && <Spinner active={status.kind === 'busy'} />}
                승인 요청
              </ActionButton>
            ) : (!detail || detail.business.registrationStatus === 'DRAFT') ? (
              <>
                <ActionButton workspace={workspace} type="button" variant="outline" disabled={locked || waiting} aria-busy={status.kind === 'busy'} onClick={() => submit(detail ? 'update' : 'createDraft')}>임시저장</ActionButton>
                <ActionButton workspace={workspace} type="button" disabled={locked || waiting} onClick={() => submit(detail ? 'complete' : 'createRegistered')}>
                  {!workspace && <Spinner active={status.kind === 'busy'} />}
                  등록 완료
                </ActionButton>
              </>
            ) : (
              <ActionButton workspace={workspace} type="button" disabled={locked || waiting} aria-busy={status.kind === 'busy'} onClick={() => submit('update')}>
                {!workspace && <Spinner active={status.kind === 'busy'} />}
                저장
              </ActionButton>
            )}
            <ActionButton workspace={workspace} type="button" variant="ghost" disabled={locked} onClick={() => (detail ? onCancel?.() : clearAll())}>취소</ActionButton>
          </div>
          {workspace && <span className="subtle" aria-live="polite">{status.kind === 'busy' ? '저장 중…' : ''}</span>}
        </div>
      </form>
  )

  // B5 'detail' 배치: 사업자 정보(2열) / 대표자 / 담당자 + 하단 저장 줄. 바뀐 칸이 없으면 저장·임시저장 비활성(등록 완료는 그대로 — 바뀐 칸 없이도 등록을 끝낼 수 있다).
  const detailFormNode = detail && (
    <form ref={formRef} noValidate onSubmit={(e) => e.preventDefault()} className="flex flex-col gap-4">
      <fieldset disabled={locked} className="m-0 flex min-w-0 flex-col gap-4 border-0 p-0">
        {fieldSections}
        {reasonFields}
      </fieldset>
      {pathNotes}
      <div className="flex flex-col items-end gap-2">
        <div role="group" aria-label="저장" className="flex flex-wrap justify-end gap-2">
          {approvalPath ? (
            <ActionButton workspace={false} type="button" disabled={locked || waiting} aria-busy={status.kind === 'busy'} onClick={() => submit('request')}>
              <Spinner active={status.kind === 'busy'} />
              승인 요청
            </ActionButton>
          ) : detail.business.registrationStatus === 'DRAFT' ? (
            <>
              <ActionButton workspace={false} type="button" variant="outline" disabled={locked || waiting || !changed} aria-busy={status.kind === 'busy'} onClick={() => submit('update')}>임시저장</ActionButton>
              <ActionButton workspace={false} type="button" disabled={locked || waiting} onClick={() => submit('complete')}>
                <Spinner active={status.kind === 'busy'} />
                등록 완료
              </ActionButton>
            </>
          ) : (
            <ActionButton workspace={false} type="button" disabled={locked || waiting || !changed} aria-busy={status.kind === 'busy'} onClick={() => submit('update')}>
              <Spinner active={status.kind === 'busy'} />
              저장
            </ActionButton>
          )}
          {onBack && <ActionButton workspace={false} type="button" variant="outline" onClick={onBack}>목록으로</ActionButton>}
        </div>
        {!changed && !locked && <p className="text-xs text-muted-foreground">바뀐 칸이 없습니다.</p>}
      </div>
    </form>
  )

  const notices = (
    <>
      {requested && <div role="status" aria-label="승인 요청 결과"><WarningNote>{REQUESTED_NOTICE}</WarningNote></div>}
      {/* §5.1: 칸이 없거나 숨은 오류뿐이면 이 요약으로 초점(tabIndex -1). */}
      <div ref={summaryRef} tabIndex={-1} className="flex flex-col gap-2 outline-none empty:hidden">
      {status.kind === 'invalid' && <ErrorNotice>입력을 확인하세요 — 표시한 칸을 고친 뒤 다시 저장하세요.</ErrorNotice>}
      {status.kind === 'failed' && (
        <ErrorNotice>
          <span className="flex flex-col gap-2">
            <span>
              {status.code === 'INVALID_INPUT' && Object.keys(errors).length > 0
                ? unshownErrors.length > 0
                  ? '입력을 확인하세요 — 화면 칸에 표시할 수 없는 오류(국가·버전 등)가 있습니다. 화면을 다시 불러온 뒤 다시 저장하세요.'
                  : '입력을 확인하세요 — 서버가 표시한 칸을 고친 뒤 다시 저장하세요.'
                : retryConflict ? RETRY_CONFLICT_NOTICE : FAILED_MESSAGES[status.code] ?? ERROR_MESSAGES[status.code]}
            </span>
            {/* BIZ-CRIT-APPROVAL-001 §5.2: 1인 경로가 2인 칸으로 거절되면 다시 불러와(최신 advisory) 승인 요청으로 보낸다. */}
            {status.code === 'BUSINESS_CRITICAL_CHANGE_APPROVAL_REQUIRED' && onReload && (
              <span><ActionButton workspace={workspace} type="button" variant="outline" size="sm" onClick={onReload}>다시 불러오기</ActionButton></span>
            )}
          </span>
        </ErrorNotice>
      )}
      </div>
      {status.kind === 'decided' && status.outcome.outcome === 'REJECTED' && (
        <ErrorNotice>
          <span className="flex flex-col gap-2">
            <span>
              {REJECTION_MESSAGES[status.outcome.rejection ?? ''] ?? '저장이 거절되었습니다.'}
              {status.outcome.replayed ? ' (이전에 처리된 결과입니다)' : ''}
            </span>
            {status.outcome.existing && (
              <span className="flex flex-wrap items-center gap-2">
                {/* D-BIZ-003: 기존 사업자 상호·번호(원문 하이픈 — D-BIZ-007)·상세 링크(내부 키는 그리지 않는다). */}
                <span>{`${existingText(status.outcome.existing)}${merchantCountText(status.outcome.existing)}`}</span>
                <ActionButton workspace={workspace} type="button" variant="outline" size="sm" onClick={() => onOpenBusiness(status.outcome.existing!.businessId)}>기존 사업자 상세 보기</ActionButton>
                {existingHandoff(status.outcome.existing)}
              </span>
            )}
            {status.outcome.existing && handoffNotes}
            {status.outcome.rejection === 'BUSINESS_VERSION_CONFLICT' && onReload && (
              <span><ActionButton workspace={workspace} type="button" variant="outline" size="sm" onClick={onReload}>다시 불러오기</ActionButton></span>
            )}
          </span>
        </ErrorNotice>
      )}
      {status.kind === 'unknown' && (
        <div role="group" aria-label="결과 확인 필요" className="flex flex-col gap-3">
          <ErrorNotice>{`결과 확인 필요 — ${UNKNOWN_MESSAGES[status.code] ?? ERROR_MESSAGES[status.code]} 입력은 잠겨 있습니다.`}</ErrorNotice>
          <div className="flex flex-wrap justify-end gap-2">
            <ActionButton workspace={workspace} type="button" onClick={resend}>같은 내용 다시 보내기</ActionButton>
            <ActionButton workspace={workspace} type="button" variant="outline" onClick={() => setConfirmAbandon(true)}>취소하고 새로 입력</ActionButton>
          </div>
          {confirmAbandon && (
            <div className="flex flex-col gap-2">
              <WarningNote>앞 요청이 이미 처리됐을 수 있습니다 — 사업자 조회로 먼저 확인하세요(같은 번호로 다시 만들면 중복 안내가 나옵니다).</WarningNote>
              <div className="flex justify-end">
                <ActionButton workspace={workspace} type="button" variant="destructive" onClick={abandon}>그래도 새로 입력</ActionButton>
              </div>
            </div>
          )}
        </div>
      )}
    </>
  )

  // B5b 1단계(D-ADMIN-UI-011 ① — pg-lab 사업자 등록 첫 단계): 사업자등록번호 한 칸(하이픈 자동) + '확인'. 형식이 맞을 때만 번호 조회를 부른다(D-MOPS-006 ④ —
  // 매 확인 감사·번호 공유 버킷은 서버). 이미 있으면 안내·'정보 보기', 없으면 2단계(입력 폼).
  const numberStepNode = (
    <form noValidate aria-label="등록 여부 확인" onSubmit={(e) => { e.preventDefault(); void checkDuplicate() }} className={workspace ? 'cardbody' : 'flex flex-col gap-2'}>
      <FormRow
        label="사업자등록번호"
        width="sm"
        required="always"
        error={numberError}
        hint={DRAFT_HINT}
        trailing={
          <>
            <ActionButton workspace={workspace} type="submit" className="h-9 py-0" aria-busy={dupBusy}>
              {!workspace && <Spinner active={dupBusy} />}
              등록 여부 확인
            </ActionButton>
            {workspace && <span className="subtle" aria-live="polite">{dupBusy ? '확인 중…' : ''}</span>}
          </>
        }
      >
        {(describedBy, id) => <RegistrationNumberInput id={id} value={number} onValueChange={changeNumber} disabled={dupBusy} aria-describedby={describedBy} aria-invalid={!!numberError || undefined} />}
      </FormRow>
      {dupCheck && <div className="fieldoffset">{dupResult}</div>}
    </form>
  )
  // D-GOV-008 ③: 등록 1단계 이름 = '등록 여부 확인'(외부 진위확인이 아니다 — BIZ.md §0).
  const numberStepGuide = '먼저 등록 여부 확인으로 이 사업자등록번호가 PayCore에 이미 있는지 봅니다. 등록 여부 확인은 감사 기록에 남습니다. 없으면 나머지 정보를 입력합니다.'
  if (numberStep && workspace) {
    return (
      <>
        <MapNote title="사업자 등록" action={onBack && <BackToListButton onClick={onBack} />}>
          <span>{numberStepGuide}</span>
        </MapNote>
        {numberStepNode}
      </>
    )
  }
  if (numberStep) {
    return (
      <section className="flex flex-col gap-6">
        <PageHeader title="사업자 등록" description={numberStepGuide} />
        {numberStepNode}
      </section>
    )
  }

  if (workspace) {
    // WS8: Fragment라 탭 패널 바로 아래 자식 — .mapnote → .cardnote(필수 안내) → form → (있으면) 결과 안내 .cardnote.
    return (
      <>
        <MapNote title={title} action={onBack && <BackToListButton onClick={onBack} />}>
          <span>{description}</span>
        </MapNote>
        <div className="cardnote">{requirements}<RequiredLegend /></div>
        {formNode}
        {hasNotice && <div className="cardnote">{notices}</div>}
      </>
    )
  }
  if (layout === 'detail' && detailFormNode) {
    return (
      <section aria-label="사업자 정보 편집" className="flex flex-col gap-4">
        {detail?.business.registrationStatus === 'DRAFT' && requirements}
        {/* ADMIN-BIZ-UI-FB-001 ②: 필수 표기 범례(폼마다 한 번). */}
        <RequiredLegend />
        {detailFormNode}
        {notices}
      </section>
    )
  }
  return (
    <section className="flex flex-col gap-6">
      <PageHeader title={title} description={description} />
      {requirements}
      <RequiredLegend />
      {formNode}
      {notices}
    </section>
  )
}

/**
 * 칸 하나 = [FormRow](사용자 결정 2026-11-19 폼 줄 — 이름 왼쪽 · 입력 오른쪽 · 입력 폭 [width] — DB 열 길이 단계). 사업자 등록 탭이 처음 적용했고,
 * LAYOUT-ROLLOUT B5부터 사업자 조회 상세 안 수정 폼도 같은 줄이다(껍데기만 [workspace]로 다르다).
 */
function Row({ width, label, required, hint, help, error, children }: {
  width: FieldWidth
  label: string
  required?: RequiredMark
  hint?: ReactNode
  help?: ReactNode
  error?: ReactNode
  children: (describedBy: string | undefined, id: string) => ReactNode
}) {
  return <FormRow label={label} required={required} hint={hint} help={help} error={error} width={width}>{children}</FormRow>
}

/**
 * 섹션 카드(번호 + 이름 — 접근 이름은 이름만). [error]는 목록 전체 오류(예: categories TOO_MANY).
 * 사업자 조회 상세 [InfoCard](DetailCard.tsx)와 같은 번호 섹션 카드(같은 class·h3 `n. 이름` text-sm font-semibold) + 폼 줄 — 상세와 같은 문서를 편집 모드로(사용자 지시 2026-11-19).
 * region 이름(section aria-label) 그대로. LAYOUT-ROLLOUT B5부터 등록 탭·수정 폼 공통.
 */
function Section({ label, error, groupMarked = true, children }: { label: string; error?: string; /** false = 목록 묶음 표시를 섹션 안 묶음이 따로 단다(사업자 정보). */ groupMarked?: boolean; children: ReactNode }) {
  return (
    // BIZ-GUIDE-ALIGN-001 §5.1: 목록 묶음 오류(categories·contacts 등)는 섹션 표시 — 누락 칸 이동이 그 묶음의 첫 입력으로 간다.
    <section aria-label={label} data-invalid-group={error && groupMarked ? 'true' : undefined} className="flex flex-col gap-1 rounded-xl border bg-card px-4 py-3">
      {/* B5·사용자 요청 2026-11-30: 섹션(사업자 정보·대표자·업무 담당자·영업 담당자)은 번호 없이 이름만 — 등록·수정·상세 같은 배치. */}
      <h3 className="text-sm font-semibold">{label}</h3>
      <div className="flex flex-col">
        {children}
        {error && <p className="py-2 text-xs text-destructive">{error}</p>}
      </div>
    </section>
  )
}
