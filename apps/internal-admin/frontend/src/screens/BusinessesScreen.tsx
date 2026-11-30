import { useEffect, useId, useRef, useState, type FormEvent, type ReactNode } from 'react'
import type {
  AdminApi, BusinessDetail, BusinessHistoryEntry, BusinessListContractStatus, BusinessListItem, BusinessListSort, BusinessListSortDirection, BusinessLookupItem, BusinessSearchInput,
  MerchantListItem, SalesManagerCandidate,
} from '../api/adminApi'
import { EmptyRow, KstTime, Spinner } from '../components/DataBits'
// 상세 카드·줄은 components/DetailCard.tsx로 그대로 옮김(출력 동일 — 등록 폼 FormRow와 나란히 쓰는 공용 구성요소).
import { DetailRow as Row, InfoCard } from '../components/DetailCard'
import { DetailTabs } from '../components/DetailTabs'
import { ErrorNotice, StatusNotice, WarningNote } from '../components/Notice'
import { PageHeader } from '../components/PageHeader'
import { RegistrationNumberInput } from '../components/RegistrationNumberInput'
import { FilterField, FilterPanel } from '../components/FilterPanel'
import { listCountText } from '../lib/listCount'
import { Badge } from '../components/ui/badge'
import { Button } from '../components/ui/button'
import { Table, TableBody, TableCell, TableHead, TableHeader, TableRow } from '../components/ui/table'
import { SESSION_ENDING, type ConsoleErrorCode } from '../errors/errorCodes'
import { codeOf, ERROR_MESSAGES } from '../errors/messages'
import {
  ADDRESS_TYPE_LABELS, BRN_RATE_LIMITED, BUSINESS_READ_RATE_LIMITED, BUSINESS_TYPE_LABELS, changeText, CHANGE_TYPE_LABELS, contactRolesText, formatCorporateNumber, formatPhone,
  labelIn, REGISTRATION_STATUS_LABELS, REPRESENTATIVE_TYPE_LABELS, representativeSummary, compactForm, contentOf, contentOfDetail, type BusinessForm,
} from '../lib/businessProfile'
import { defaultSubmissionId, kstDate, type BusinessRef, type HandoffState } from '../lib/registration'
import { QUICK_DATE_RANGES, quickDateRange } from '../lib/quickDateRange'
import { CalendarDaysIcon } from '../components/icons'
import { displayRegistrationNumber, isRegistrationNumber } from '../lib/registrationNumber'
import { useRemembered, type ScreenMemory } from '../lib/screenMemory'
import { BusinessProfileFormScreen } from './BusinessProfileFormScreen'
import { BusinessContractProgressSection, BUSINESS_CONTRACT_STATUS_TONE } from './BusinessContractProgressSection'
import { BusinessSalesManagerSection } from './BusinessSalesManagerSection'
import { BUSINESS_CONTRACT_STATUS_LABELS, contractSummaryLabel, intakeProgressLabel, latestIntake } from '../lib/contractProgress'
import { HelpTip } from '../components/HelpTip'
import { EXPORT_DONE, EXPORT_HELP, EXPORT_SEARCH_AGAIN } from '../lib/businessExport'
import { BusinessExportDialog } from './BusinessExportDialog'

/**
 * 사업자 조회 탭(BUSINESS-PROFILE-001 §8.2 — BIZ-4): 목록·검색(keyset "더 보기") → 상세(섹션 1~6 원문 — D-BIZ-006 ②, 열람마다 서버 감사) → 이력·수정·등록 완료.
 * - 조회 역할 OPERATOR·APPROVER(D-BIZ-006 ① — 표시만, 판정은 서버). 명령 버튼(수정·이어서 입력·이 사업자로 가맹점 등록)은 [canEdit](OPERATOR)일 때만.
 * - 번호 검색은 번호 조회 API만(C-6 — 목록 본문에 번호 없음, 입력 시 다른 조건 비활성, 보낸 즉시 비움). 목록 본문은 빈 조건의 키를 생략한다(null 없음 — BIZ-3 리뷰 1).
 * - 선택한 사업자 키(biz_)는 App 메모리에만([openBusinessIn]) — URL·location·브라우저 저장소·DOM에 없다(X-4·D-ADMIN-UI-004 ③). Business ID 열 없음.
 * - 사업자등록번호는 원문을 하이픈 표시(BRN-UNMASK-001 — D-BIZ-007·D-PII-001 ①: 목록·번호 조회 결과·상세, [displayRegistrationNumber]). URL·저장소에는 없다. 진위확인(늘 "미검증" — TC-21)·국가(늘 KR)는 화면에 그리지 않는다(MERCHANT-IA-001 B2, D-ADMIN-UI-010 ② — 값·API 그대로). 429는 공유 조회 창·번호 버킷 문구(Demo 값 — L-14).
 * - 저장 성공 뒤 상세를 다시 읽는다(C-18). DRAFT 상세는 "새 가맹점 등록 불가" 안내(L-7·D-BIZ-001).
 */
interface Props {
  api: AdminApi
  /** 화면 상태(App 메모리 — 탭 전환에도 유지, 세션 경계마다 새로). 선택한 사업자 키도 여기에만. */
  memory: ScreenMemory
  /** OPERATOR(등록·수정·등록 완료 — D-BIZ-006 ①). 표시만 — 판정은 서버. */
  canEdit: boolean
  /** "이 사업자로 가맹점 등록"(REGISTERED만 — D-BIZ-001). [handoffState]가 locked가 아닐 때만 부른다. */
  onContinue: (business: BusinessRef) => void
  /** 목록 머리 '＋ 사업자 등록'(D-ADMIN-UI-006 — 같은 탭 안 등록 화면). 호출자가 이 역할에게 등록 화면이 보일 때만(OPERATOR — pagesFor) 준다. 없으면 버튼 없음. */
  onRegister?: () => void
  handoffState?: () => HandoffState
  /** MERCHANT-IA-001 B5(Q-IA-8 '연결 가맹점' 탭): 가맹점 '상세' → 가맹점 조회 탭의 그 가맹점 상세(App이 화면을 바꾼다 — MERCHANT-DETAIL-VIEW-001 규칙). 없으면 '상세' 버튼 없음. */
  onOpenMerchant?: (merchantId: string) => void
  onSessionEnded?: (code: ConsoleErrorCode) => void
  newSubmissionId?: () => string
  /** MERCHANT-FLOW-001 FLOW-2b: 로그인한 운영자(계약 담당자 = 본인 — 계정 키는 명령 본문에만, 화면에 그리지 않는다). 없으면 접수 명령 버튼 없음. */
  actorId?: string
  actorName?: string
  /**
   * BIZ-CRIT-APPROVAL-001 §3.5(S4): 변경 이력의 1인 근거 원문 [근거 보기]를 모든 '근거 있음' 행에 보인다(APPROVER — 표시만, 판정·감사는 서버).
   * 아니면 그 저장의 요청자(이력 행위자 = 로그인한 [actorId])의 행에만.
   */
  canViewEvidence?: boolean
  /** '조회 기간' 빠른 선택의 오늘(KST `yyyy-MM-dd` — 사용자 요청 2026-11-30). 시험은 고정 날짜를 준다. */
  todayKst?: () => string
  /** BIZ-GUIDE-ALIGN-001 §6.7(제안 BR-BIZ-468): '엑셀 내려받기'(OPERATOR·APPROVER — 표시만, 판정은 서버). 없으면 버튼 없음. */
  canExport?: boolean
}

type View = { kind: 'list' } | { kind: 'detail'; businessId: string } | { kind: 'edit'; businessId: string }
/**
 * 검색 조건 입력(App 메모리 — URL·저장소 없음). BIZ-GUIDE-ALIGN-001 S2(D-GOV-030 ⑫): 수정일 기간·계약 상태·영업 담당자(''=전체 / 'MINE'=내 담당 / 후보의 불투명 참조 — [salesManagerName]은
 * 고른 후보의 표시명, 참조가 만료돼 후보를 다시 받을 때 같은 사람을 찾는 데만 쓴다)·정렬(`기준:방향`, 기본 최초 저장일 최신순 = 본문 생략). 옛 메모리 값에는 새 칸이 없다([filtersOf]).
 */
interface Filters {
  displayNamePrefix: string
  businessType: string
  registrationStatus: string
  createdFrom: string
  createdTo: string
  updatedFrom?: string
  updatedTo?: string
  contractStatus?: string
  salesManager?: string
  salesManagerName?: string
  sort?: string
  /** '조회 기간' 기준(사용자 요청 2026-11-30): 'CREATED' = 최초 저장일(createdFrom/To), 'UPDATED' = 수정일(updatedFrom/To). 한 번에 한 기준만 보낸다. 옛 메모리 값에는 없다(= CREATED). */
  dateBasis?: DateBasis
}
type DateBasis = 'CREATED' | 'UPDATED'
/** 기준 토글 이름(D-GOV-008 ② '최초 저장일' — '등록일' 아님, 목록 열·정렬 이름과 같은 '수정일'). */
const DATE_BASES: readonly { value: DateBasis; label: string }[] = [{ value: 'CREATED', label: '최초 저장일' }, { value: 'UPDATED', label: '수정일' }]
/** 목록 결과(검색 = keyset 쪽 이어붙임, 번호 조회 = 0/1건 — 같은 표 모양). */
/** 목록 결과 — 일반 검색(BusinessListItem)과 번호 조회(BusinessLookupItem, 짧은 결과 모양 — MERCHANT-IA-001 B2)는 행 모양이 달라 출처로 나눈다. */
type ListState =
  | {
    source: 'search'; criteria: BusinessSearchInput; items: BusinessListItem[]; next: string | null; /** 읽은 쪽 수(첫 쪽 + '더 보기' — 리뷰 m-1 다시 읽기 상한). 옛 메모리 값에는 없다. */ pages?: number
    /** BIZ-GUIDE-ALIGN-001 §4.2(리뷰 2): 이 목록 조건의 영업 담당자 참조를 고를 때의 표시명 — 참조가 만료되면 이 이름으로 다시 고른다(조건 입력칸의 지금 값이 아니라). */
    managerName?: string
    /**
     * BIZ-GUIDE-ALIGN-001 §6.7(S4-4 리뷰 MAJOR-1): false = 이 목록 조건이 **검색 밖에서 바뀌었다**(후보 다시 받기로 영업 담당자 참조가 옮겨지거나 풀림) 또는 내려받기가 조건 400을 받았다 —
     * 화면에 보이는 목록과 조건이 어긋날 수 있어 **다음 첫 쪽 검색이 성공할 때까지** 내려받기를 막는다. 없음 = 내려받기 가능(첫 쪽 검색 성공이 만든 목록).
     */
    exportable?: false
  }
  | { source: 'lookup'; criteria: BusinessSearchInput; items: BusinessLookupItem[]; next: null }
interface HistoryState { businessId: string; items: BusinessHistoryEntry[]; nextAfter: number | null }

const LIST: View = Object.freeze({ kind: 'list' })
/** 사업자 상세 탭(MERCHANT-IA-001 B5 — 기본정보 / 연결 가맹점 (n) / 변경 이력). */
type DetailTabKey = 'info' | 'linked' | 'history'
/** 연결 가맹점(기존 가맹점 검색의 사업자 조건 businessId — keyset '다음'). */
interface LinkedState { businessId: string; items: MerchantListItem[]; next: string | null }
type Leave = { kind: 'list' } | { kind: 'tab'; tab: DetailTabKey } | { kind: 'merchant'; merchantId: string }
/** 일반 검색 결과 열(MERCHANT-IA-001 B2 — 진위확인 열은 늘 '미검증'이라 뺐다, D-ADMIN-UI-010 ②). */
// B6(명세 §4.1): 마지막 열 이름 '보기' → '상세'(가맹점 목록·번호 조회 결과와 같은 이름).
// ADMIN-BIZ-UI-FB-001 B2(사용자 Demo 검토 2026-11-29): '계약 상태'(MASTER 계산 contractSummary)·'최초 저장일'(D-GOV-008 ② — createdAt KST) 열 추가.
const SEARCH_COLUMNS = ['사업자등록번호', '상호', '대표자', '사업체 구분', '등록 상태', '계약 상태', '가맹점 수', '최초 저장일', '수정일', '상세'] as const
/** 사업자등록번호 조회 결과 열(D-ADMIN-UI-010 ⑦ 짧은 결과 모양 — 번호 조회 응답에 있는 값만). */
const LOOKUP_COLUMNS = ['사업자등록번호', '상호', '등록 상태', '상세'] as const
const NO_FILTERS: Filters = Object.freeze({
  displayNamePrefix: '', businessType: '', registrationStatus: '', createdFrom: '', createdTo: '', updatedFrom: '', updatedTo: '', contractStatus: '', salesManager: '',
  salesManagerName: '', sort: '', dateBasis: 'CREATED',
})
/** 옛 메모리 값(새 칸 없음)도 빈 칸으로 채운다. */
const filtersOf = (f: Filters): Required<Filters> => ({ ...(NO_FILTERS as Required<Filters>), ...f })
/** BIZ-GUIDE-ALIGN-001 §4.1 정렬 선택 6가지(값 = `기준:방향`, '' = 기본 최초 저장일 최신순 — 본문 생략). 상호는 문자 코드 순이라 '가나다순'이라 부르지 않는다(제안 BR-BIZ-444). */
export const BUSINESS_SORT_OPTIONS: readonly { value: string; label: string }[] = [
  { value: '', label: '최초 저장일 최신순' },
  { value: 'CREATED_AT:ASC', label: '최초 저장일 오래된순' },
  { value: 'UPDATED_AT:DESC', label: '수정일 최신순' },
  { value: 'UPDATED_AT:ASC', label: '수정일 오래된순' },
  { value: 'DISPLAY_NAME:ASC', label: '상호 오름차순' },
  { value: 'DISPLAY_NAME:DESC', label: '상호 내림차순' },
]
/** BIZ-GUIDE-ALIGN-001 §4.7 '계약 상태' 조건 = 목록 '계약 상태' 칸과 같은 이름(접수 상태는 상태 이름만 — 사업자 계약 상태 이름과 겹치지 않는다). */
export const CONTRACT_STATUS_FILTER_OPTIONS: readonly { value: BusinessListContractStatus; label: string }[] = [
  { value: 'NONE', label: '없음' },
  { value: 'INTAKE_CONSULTING', label: intakeProgressLabel('CONSULTING') },
  { value: 'INTAKE_DOCUMENT_RECEIVED', label: intakeProgressLabel('DOCUMENT_RECEIVED') },
  { value: 'INTAKE_COMPLETED', label: intakeProgressLabel('COMPLETED') },
  { value: 'INTAKE_REJECTED', label: intakeProgressLabel('REJECTED') },
  ...(['NOT_YET_EFFECTIVE', 'ACTIVE', 'SUSPENDED', 'TERMINATED', 'EXPIRED'] as const).map((v) => ({
    value: `CONTRACT_${v}` as BusinessListContractStatus, label: BUSINESS_CONTRACT_STATUS_LABELS[v] ?? v,
  })),
]
export const LIST_RESTARTED = '목록 기준이 바뀌어 처음부터 다시 불러왔습니다.'
export const RESELECT_SALES_MANAGER = '선택한 영업 담당자를 다시 골라 주세요.'
const MINE = 'MINE'
const EDIT_KEY = 'edit'
/** B5 리뷰 MINOR-3: 저장하지 않은 입력이 새로 읽은 정보로 버려진 사업자(안내 한 줄 — 닫거나 다른 화면으로 가면 지운다). */
const DISCARDED_KEY = 'detail.discarded'
/** 편집 기준 상세(리뷰 MINOR-1): 수정을 연 시점의 문서 — 폼의 이전 값·보내는 version은 항상 이것(지금 상세 version이 아님 — 낙관적 잠금 우회 방지). */
const EDIT_BASE = 'edit.base'

/** 결과 확인이 필요한 편집(보내는 중·결과 불명)이 있으면 그 사업자 키. 세션 안에서 버리지 않는다(같은 submissionId 재전송·hasUnresolvedRequest 유지). */
export function unresolvedEditOf(memory: ScreenMemory): string | null {
  const status = memory.read(`${EDIT_KEY}.cmd.status`) as { kind?: string } | undefined
  const base = memory.read(EDIT_BASE) as BusinessDetail | undefined
  return (status?.kind === 'busy' || status?.kind === 'unknown') && base ? base.business.businessId : null
}

const clearEdit = (memory: ScreenMemory) => {
  for (const k of memory.keys()) if (k.startsWith(`${EDIT_KEY}.`)) memory.remove(k)
}

/** 다른 화면의 상세 링크(중복 안내 — D-BIZ-003, 가맹점 등록 ① DRAFT — D-BIZ-006 ③): 메모리에 선택만 두고 상세를 다시 읽게 한다(URL 없음). */
export function openBusinessIn(memory: ScreenMemory, businessId: string, { keepListScroll = false }: { keepListScroll?: boolean } = {}) {
  memory.write('view', { kind: 'detail', businessId })
  memory.write('detail.tab', 'info')
  memory.remove('detail.doc')
  memory.remove('history')
  // B5 리뷰 MINOR-1: 같은 사업자를 다시 열어도 연결 가맹점은 다시 읽는다(이력과 같은 규칙).
  memory.remove('linked')
  // BIZ-GUIDE-ALIGN-001 §5.4: 다른 사업자를 열면 다음 업무 안내는 사라진다(같은 사업자를 다시 열면 — 저장 뒤 다시 읽기 — 그대로).
  if (memory.read(NEXT_STEPS_KEY) !== businessId) memory.remove(NEXT_STEPS_KEY)
  // ADMIN-BIZ-UI-FB-001 ⑤: 목록 밖(다른 화면 링크·상세 안 다른 사업자 링크)에서 연 상세는 되돌릴 목록 스크롤이 없다(목록 '상세'는 연 뒤 다시 적는다).
  // 리뷰 M-1: 상세 안에서 같은 사업자를 다시 열 때(저장 성공·다시 불러오기·결과 불명 포기 뒤 다시 읽기)는 목록 스크롤을 그대로 둔다([keepListScroll]).
  if (!keepListScroll) memory.remove('list.scrollY')
}

/** BIZ-GUIDE-ALIGN-001 §5.4(제안 BR-BIZ-454): 다음 업무 안내를 보일 사업자(App 메모리 — URL·저장소 없음). 상세를 떠나거나 다른 사업자를 열면 지운다. */
const NEXT_STEPS_KEY = 'detail.nextSteps'
export const NEXT_STEPS_NOTICE =
  "등록을 완료했습니다. 다음 업무: ① 계약 접수 등록(아래 '계약 진행') → ② 계약 완료(계약서 수령) → ③ 가맹점 등록(유효한 사업자 계약이 있어야 합니다)."

/**
 * BIZ-GUIDE-ALIGN-001 §5.4: 이 화면 세션에서 REGISTERED 전이(REGISTERED 생성·등록 완료 — 재생 결과 포함)가 성공했다 — 그 사업자 상세를 열 때 상단에 다음 업무 안내를 한 번 보인다.
 * [openBusinessIn] **뒤에** 부른다(열기가 다른 사업자의 안내를 지운다). 별도 완료 화면은 없다(P-9).
 */
export function markBusinessNextSteps(memory: ScreenMemory, businessId: string) {
  memory.write(NEXT_STEPS_KEY, businessId)
}

/** 리뷰 NIT-4: App이 사업자 화면을 떠날 때(다른 탭) 다음 업무 안내를 지운다. */
export function clearBusinessNextSteps(memory: ScreenMemory) {
  memory.remove(NEXT_STEPS_KEY)
}

/**
 * ADMIN-BIZ-UI-FB-001 리뷰 m-3(Coordinator 결정 — 등록도 포함): 사업자 등록 탭에서 등록이 성공하면 사업자 목록을 낡은 것으로 표시한다 — 목록으로 돌아오면 같은 조건으로 다시 읽어 새 사업자가 보인다.
 */
export function markBusinessListStale(memory: ScreenMemory) {
  memory.write('list.stale', true)
}

/**
 * 사업자 조회 탭을 목록으로(LAYOUT-ROLLOUT B1 reviewFix1 MINOR-1 — 등록 화면 '목록으로'·등록 화면에서 부모 탭 클릭). 기억한 화면('view')만 바꾼다 —
 * 결과 확인용 편집 메모리(edit.*·edit.base)·목록·조건은 그대로(목록의 "결과 확인이 필요한 사업자 열기"로 다시 갈 수 있다).
 */
export function showBusinessListIn(memory: ScreenMemory) {
  memory.write('view', LIST)
}

const messageOf = (code: ConsoleErrorCode, lookup = false) =>
  code === 'RATE_LIMITED' ? (lookup ? BRN_RATE_LIMITED : BUSINESS_READ_RATE_LIMITED) : ERROR_MESSAGES[code]

export function BusinessesScreen({
  api, memory, canEdit, onContinue, onRegister, handoffState = () => 'empty', onSessionEnded, newSubmissionId = defaultSubmissionId, onOpenMerchant, actorId, actorName,
  canViewEvidence = false, todayKst = () => kstDate(new Date()), canExport = false,
}: Props) {
  const [view, setView] = useRemembered<View>(memory, 'view', LIST)
  const [filters, setFilters] = useRemembered<Filters>(memory, 'filters', NO_FILTERS)
  const [list, setList] = useRemembered<ListState | null>(memory, 'list', null)
  /** BIZ-GUIDE-ALIGN-001 §4.3: 영업 담당자 후보(목록 조건 전용 참조 — 처음 열 때 한 번, OPERATOR·APPROVER — S3-3 D-GOV-032). 화면 상태(메모리 아님 — 참조는 세션 대응표와 함께 만료된다). */
  const [managers, setManagers] = useState<SalesManagerCandidate[] | null>(null)
  /** '더 보기' 400 → 첫 쪽 다시 읽기 안내(§4.2 — 화면 상태만). */
  const [listNotices, setListNotices] = useState<string[]>([])
  const [doc, setDoc] = useRemembered<BusinessDetail | null>(memory, 'detail.doc', null)
  const [tab, setTab] = useRemembered<DetailTabKey>(memory, 'detail.tab', 'info')
  const [linked, setLinked] = useRemembered<LinkedState | null>(memory, 'linked', null)
  const [linkedBusy, setLinkedBusy] = useState(false)
  const [linkedError, setLinkedError] = useState<string | null>(null)
  /** B5 이탈 확인(화면 안 — 브라우저 confirm 아님): 저장하지 않은 편집이 있을 때 목록으로·탭 이동·가맹점 상세로 가려 하면 먼저 묻는다. */
  const [leave, setLeave] = useState<Leave | null>(null)
  const [editForm] = useRemembered<BusinessForm | null>(memory, `${EDIT_KEY}.form`, null)
  const [discarded, setDiscarded] = useRemembered<string | null>(memory, DISCARDED_KEY, null)
  const [history, setHistory] = useRemembered<HistoryState | null>(memory, 'history', null)
  // 평문 번호는 화면 자체 상태 — 보낸 즉시 비운다(메모리·저장소·URL 없음).
  const [number, setNumber] = useState('')
  const [numberError, setNumberError] = useState(false)
  const [busy, setBusy] = useState(false)
  // 리뷰 NIT-6: 목록 오류는 메모리에 둔다 — 첫 목록 읽기가 실패한 뒤 탭에 다시 들어와도 자동으로 다시 읽지 않는다("다시 시도" 버튼만).
  const [error, setError] = useRemembered<string | null>(memory, 'list.error', null)
  /** B6 '초기화' 뒤(목록을 비운 상태): 처음 들어올 때의 자동 첫 쪽 읽기를 하지 않는다 — 초기화는 서버 호출이 없는 화면 동작. 다음 '검색'에서 풀린다. */
  const [cleared, setCleared] = useRemembered<boolean>(memory, 'list.cleared', false)
  const numberNoteId = useId()
  const [detailError, setDetailError] = useState<string | null>(null)
  const [handoff, setHandoff] = useState<'locked' | 'confirm' | null>(null)
  const [editBase] = useRemembered<BusinessDetail | null>(memory, EDIT_BASE, null)
  const [editStatus] = useRemembered<{ kind?: string } | null>(memory, `${EDIT_KEY}.cmd.status`, null)
  /**
   * ADMIN-BIZ-UI-FB-001 ⑤: 상세에서 저장이 성공했다 — 목록으로 돌아오면 같은 조건으로 다시 읽는다(읽은 쪽 수 유지). 목록 스크롤 위치는 목록에서 상세를 열 때 App 메모리에만
   * (`list.scrollY` — 숫자 하나, URL·history·저장소 없음 — D-ADMIN-UI-004 ③).
   */
  const [stale, setStale] = useRemembered<boolean>(memory, 'list.stale', false)
  const [nextSteps, setNextSteps] = useRemembered<string | null>(memory, NEXT_STEPS_KEY, null)
  /** §6.7: 내려받기 대화상자 열림·결과 안내(화면 상태만 — 사유는 대화상자 안에만, App 메모리에 두지 않는다). */
  const [exporting, setExporting] = useState(false)
  const [exportDone, setExportDone] = useState(false)
  /** 리뷰 MINOR-2: 진행 중 잠금은 화면 수준 — 대화상자를 닫았다 다시 열어도 두 번째 요청을 보내지 않는다. */
  const exportInFlight = useRef(false)
  const [exportSending, setExportSending] = useState(false)
  const exportDialogId = useId()
  const exportButtonRef = useRef<HTMLButtonElement>(null)
  const focusExportButton = useRef(false)
  useEffect(() => {
    if (!exporting && focusExportButton.current) {
      focusExportButton.current = false
      exportButtonRef.current?.focus()
    }
  }, [exporting])
  // 목록을 떠나거나(상세) 목록이 번호 조회 결과로 바뀌거나 비면 대화상자를 닫는다 — 돌아왔을 때 저절로 다시 열리지 않는다(사유는 대화상자와 함께 사라진다).
  useEffect(() => {
    if (view.kind !== 'list' || list?.source !== 'search') setExporting(false)
  }, [view.kind, list?.source])
  const restoreScroll = useRef<number | null>(null)
  const reloading = useRef(false)
  const reloadFailed = useRef(false)

  const fail = (e: unknown, lookup = false, target: (m: string) => void = setError) => {
    const code = codeOf(e)
    if (SESSION_ENDING.includes(code)) onSessionEnded?.(code)
    else target(messageOf(code, lookup))
  }

  /** 후보를 (다시) 받는다 — 목록 조건 전용 참조(LIST_FILTER). 실패하면 null(조건은 '전체'·'내 담당'만). */
  /**
   * BIZ-GUIDE-ALIGN-001 §4.2·§4.3(r2 ⑤): 후보를 새로 받으면 서버 대응표가 바뀌어 옛 참조는 풀리지 않는다 — 고른 사람의 **표시명과 정확히 같은 후보가 꼭 1명일 때만** 새 참조로 옮기고,
   * 0명·2명 이상(동명이인 — 표시명만으로는 같은 사람인지 알 수 없다)이면 '전체'로 되돌린다([lost]). 참조가 아니면(전체·내 담당) 그대로.
   */
  const migrateRef = (ref: string | undefined, name: string | undefined, fresh: SalesManagerCandidate[]): { ref: string | undefined; lost: boolean } => {
    if (ref === undefined || ref === '' || ref === MINE || fresh.some((m) => m.ref === ref)) return { ref, lost: false }
    const same = fresh.filter((m) => m.displayName === name)
    const only = same.length === 1 ? same[0] : undefined
    return only ? { ref: only.ref, lost: false } : { ref: undefined, lost: true }
  }
  const withManager = (criteria: BusinessSearchInput, ref: string | undefined): BusinessSearchInput => {
    const { salesManager: _dropped, ...rest } = criteria
    return ref === undefined || ref === '' ? rest : { ...rest, salesManager: ref }
  }

  /**
   * 후보를 (다시) 받는다 — 목록 조건 전용 참조(LIST_FILTER). 받으면 **조건 입력칸과 지금 목록 조건이 들고 있는 참조를 같은 규칙으로 옮긴다**(리뷰 2 — 화면을 다시 그린 뒤·탭을 옮겨 온 뒤에도
   * 옛 참조로 400이 나지 않게). 잃은 참조가 있으면 [RESELECT_SALES_MANAGER] 안내. 실패하면 null(조건은 '전체'·'내 담당'만 — 참조는 그대로 둔다).
   */
  const loadManagers = async (): Promise<SalesManagerCandidate[] | null> => {
    let fresh: SalesManagerCandidate[]
    try {
      fresh = (await api.listSalesManagers('LIST_FILTER')).items
    } catch {
      setManagers([])
      // 리뷰 MINOR-5(fail-safe): 후보를 받지 못하면 입력칸의 참조는 보이지 않는 채 보내지면 안 된다 — '전체'로 되돌리고 재선택 안내(지금 목록 조건은 다음 검색까지 그대로).
      const f = filtersOf((memory.read('filters') as Filters | undefined) ?? NO_FILTERS)
      if (f.salesManager !== '' && f.salesManager !== MINE) {
        setFilters({ ...f, salesManager: '', salesManagerName: '' })
        setListNotices([RESELECT_SALES_MANAGER])
      }
      return null
    }
    setManagers(fresh)
    let lost = false
    const f = filtersOf((memory.read('filters') as Filters | undefined) ?? NO_FILTERS)
    const movedFilter = migrateRef(f.salesManager, f.salesManagerName, fresh)
    if ((movedFilter.ref ?? '') !== f.salesManager) {
      lost ||= movedFilter.lost
      setFilters({ ...f, salesManager: movedFilter.ref ?? '', salesManagerName: movedFilter.ref ? f.salesManagerName : '' })
    }
    const current = memory.read('list') as ListState | null | undefined
    if (current?.source === 'search') {
      const movedList = migrateRef(current.criteria.salesManager, current.managerName, fresh)
      if (movedList.ref !== current.criteria.salesManager) {
        lost ||= movedList.lost
        setList({ ...current, criteria: withManager(current.criteria, movedList.ref), managerName: movedList.ref ? current.managerName : undefined, exportable: false })
      }
    }
    if (lost) setListNotices([RESELECT_SALES_MANAGER])
    return fresh
  }
  const managersRequested = useRef(false)
  const openManagers = () => {
    // S3-3(D-GOV-032): 목록 조건 후보는 이 화면에 들어오는 조회 역할(OPERATOR·APPROVER) 모두가 받는다 — 후보 범위·권한은 서버가 조회 권한 범위로 판정(편집 권한 canEdit과 분리).
    if (managers !== null || managersRequested.current) return
    managersRequested.current = true
    void loadManagers()
  }

  /** 지금 조건 입력칸의 영업 담당자 표시명(참조를 골랐을 때만). */
  const managerNameOf = (input: Filters): string | undefined => {
    const f = filtersOf(input)
    return f.salesManager !== '' && f.salesManager !== MINE ? f.salesManagerName : undefined
  }

  /**
   * 400 뒤 참조 다시 고르기: 후보를 다시 받아([loadManagers] — 입력칸·목록 조건도 옮긴다) [criteria]의 참조를 [name]으로 옮긴다. 참조를 고르지 않았으면 후보를 다시 받지 않는다.
   */
  const reselectManager = async (criteria: BusinessSearchInput, name: string | undefined): Promise<{ criteria: BusinessSearchInput; name: string | undefined; notice: string | null }> => {
    if (criteria.salesManager === undefined || criteria.salesManager === MINE) return { criteria, name, notice: null }
    const fresh = (await loadManagers()) ?? []
    const moved = migrateRef(criteria.salesManager, name, fresh)
    return { criteria: withManager(criteria, moved.ref), name: moved.ref ? name : undefined, notice: moved.lost ? RESELECT_SALES_MANAGER : null }
  }

  const runSearch = async (criteria: BusinessSearchInput, append: boolean, managerName?: string) => {
    setBusy(true)
    setError(null)
    setListNotices([])
    const prev = append && list?.source === 'search' ? list : null
    const name = prev ? prev.managerName : managerName
    try {
      const page = await api.searchBusinesses(append && list?.next ? { ...criteria, after: list.next } : criteria)
      setList({
        source: 'search', criteria, items: prev ? [...prev.items, ...page.items] : page.items, next: page.next, pages: prev ? (prev.pages ?? 1) + 1 : 1, managerName: name,
        // '더 보기'는 지금 목록에 이어 붙일 뿐이라 내려받기 불가 표시를 그대로 둔다(풀리는 것은 첫 쪽 검색 성공뿐 — MAJOR-1).
        ...(prev?.exportable === false ? { exportable: false as const } : {}),
      })
      // B1 재리뷰 NIT-a: 첫 쪽부터 새로 읽은 검색이 지금 목록이다 — 저장 뒤 다시 읽기 실패로 남은 낡은 표시를 지운다(다음 실패에 엉뚱한 '다시 읽기'·다음 방문의 불필요한 다시 읽기 없음).
      // '더 보기'(append)는 낡은 목록에 이어 붙이므로 표시를 그대로 둔다.
      if (!append) setStale(false)
    } catch (e) {
      if (codeOf(e) === 'INVALID_INPUT' && append) {
        // BIZ-GUIDE-ALIGN-001 §4.2(r1 MINOR-4 — Coordinator 결정): 옛·변조·만료 커서나 만료된 영업 담당자 참조 → 같은 조건·정렬로 첫 쪽을 **한 번** 다시 읽는다(감사 1행 더).
        await restartFirstPage(criteria, name)
        return
      }
      if (codeOf(e) === 'INVALID_INPUT' && !append && criteria.salesManager !== undefined && criteria.salesManager !== MINE) {
        // 첫 검색 400 + 고른 영업 담당자: 후보를 다시 받게 한다(같은 안내 — §4.3). 자동으로 다시 검색하지 않는다.
        fail(e)
        await reselectManager(criteria, name)
        setListNotices([RESELECT_SALES_MANAGER])
        return
      }
      fail(e)
    } finally {
      setBusy(false)
    }
  }

  /** '더 보기'·저장 뒤 다시 읽기의 400 뒤 첫 쪽 다시 읽기(1회 — 이것도 400이면 기존 오류 문구, 되풀이 없음). */
  const restartFirstPage = async (criteria: BusinessSearchInput, managerName: string | undefined) => {
    const { criteria: next, name, notice } = await reselectManager(criteria, managerName)
    try {
      const page = await api.searchBusinesses(next)
      setList({ source: 'search', criteria: next, items: page.items, next: page.next, pages: 1, managerName: name })
      setStale(false)
      setListNotices(notice ? [LIST_RESTARTED, notice] : [LIST_RESTARTED])
    } catch (e) {
      fail(e)
    }
  }

  // 목록 첫 쪽(조건 없음 — 본문 `{}`): 목록 화면에 처음 들어올 때 한 번.
  useEffect(() => {
    if (view.kind === 'list' && list === null && !cleared && !busy && error === null) void runSearch({}, false)
  }, [view.kind, list])

  /**
   * ⑤ 저장·등록 뒤 목록 다시 읽기: 같은 조건으로 첫 쪽부터, 전에 읽은 쪽 수까지만(리뷰 m-1 — 더 읽지 않는다). 빈 쪽이 오거나 다음 쪽이 없으면 멈춘다.
   * 번호 조회 결과는 번호를 다시 보내지 않는다(그대로). 실패하면 낡은 목록을 그대로 두고 list.stale을 남긴다(리뷰 m-2 — 오류 줄 '다시 읽기', 다음에 목록으로 돌아올 때 다시).
   * 감사 단위(ADMIN-BIZ-UI-FB-001 B3 — D-GOV-028 ① 목록 조회 감사, 명세 §3.6): 쪽마다 API 1회 = 목록 조회 감사 1행(다시 읽기 N쪽 = N행, 화면이 보내는 표시는 서버가 믿지 않으므로 보내지 않는다).
   * 상세에서 돌아와 메모리 목록을 다시 그리는 것은 서버 호출이 없어 감사도 없다.
   */
  const reloadList = async (criteria: BusinessSearchInput, pages: number, managerName?: string) => {
    reloading.current = true
    setBusy(true)
    setError(null)
    try {
      let items: BusinessListItem[] = []
      let next: string | null = null
      let read = 0
      do {
        const page = await api.searchBusinesses(next === null ? criteria : { ...criteria, after: next })
        read += 1
        items = [...items, ...page.items]
        next = page.next
        if (page.items.length === 0) break
      } while (next !== null && read < pages)
      reloading.current = false
      setStale(false)
      setList({ source: 'search', criteria, items, next, pages: read, managerName })
    } catch (e) {
      reloading.current = false
      if (codeOf(e) === 'INVALID_INPUT') {
        // BIZ-GUIDE-ALIGN-001 §4.2(리뷰 1): 다시 읽기의 400도 '더 보기'와 같다 — 참조 다시 고르기 → 첫 쪽 1회 + 안내(이것도 실패하면 오류 문구·낡은 목록 표시 그대로).
        reloadFailed.current = true
        await restartFirstPage(criteria, managerName)
        return
      }
      reloadFailed.current = true
      fail(e)
    } finally {
      reloading.current = false
      setBusy(false)
    }
  }
  const reloadCurrent = () => {
    if (list?.source === 'search') void reloadList(list.criteria, list.pages ?? 1, list.managerName)
  }
  // 리뷰 N-4: busy가 풀린 뒤에도 다시 본다(deps에 busy). 실패한 방문에서는 자동으로 되풀이하지 않는다(reloadFailed — 목록을 떠나면 풀린다).
  useEffect(() => {
    if (view.kind !== 'list') {
      reloadFailed.current = false
      return
    }
    if (!stale || busy || reloadFailed.current) return
    if (list?.source === 'search') reloadCurrent()
    else setStale(false)
  }, [view.kind, stale, busy])

  // 상세: 선택한 사업자 문서가 없으면 읽는다(열람마다 서버 감사 BUSINESS_VIEWED).
  useEffect(() => {
    if ((view.kind !== 'detail' && view.kind !== 'edit') || (doc && doc.business.businessId === view.businessId)) return
    let alive = true
    setDetailError(null)
    api.businessDetail(view.businessId)
      .then((d) => alive && setDoc(d))
      .catch((e) => alive && fail(e, false, setDetailError))
    return () => {
      alive = false
    }
  }, [view, doc])

  const criteriaOf = (input: Filters): BusinessSearchInput => {
    const f = filtersOf(input)
    const criteria: BusinessSearchInput = {}
    if (f.displayNamePrefix !== '') criteria.displayNamePrefix = f.displayNamePrefix
    if (f.businessType !== '') criteria.businessType = f.businessType as BusinessSearchInput['businessType']
    if (f.registrationStatus !== '') criteria.registrationStatus = f.registrationStatus as BusinessSearchInput['registrationStatus']
    // BIZ-GUIDE-ALIGN-001 S2: 빈 조건은 키 생략(BIZ-3 리뷰 1), 기본 정렬은 생략. '조회 기간'은 고른 기준의 짝만 보낸다(사용자 요청 2026-11-30 — 화면에 보이지 않는 옛 기준 값은 보내지 않는다).
    if (f.dateBasis === 'UPDATED') {
      if (f.updatedFrom !== '') criteria.updatedFrom = f.updatedFrom
      if (f.updatedTo !== '') criteria.updatedTo = f.updatedTo
    } else {
      if (f.createdFrom !== '') criteria.createdFrom = f.createdFrom
      if (f.createdTo !== '') criteria.createdTo = f.createdTo
    }
    if (f.contractStatus !== '') criteria.contractStatus = f.contractStatus as BusinessListContractStatus
    if (f.salesManager !== '') criteria.salesManager = f.salesManager
    if (f.sort !== '') {
      const [sort, direction] = f.sort.split(':')
      criteria.sort = sort as BusinessListSort
      criteria.direction = direction as BusinessListSortDirection
    }
    return criteria
  }

  const search = async (event: FormEvent) => {
    event.preventDefault()
    if (busy) return
    setCleared(false)
    if (number === '') {
      await runSearch(criteriaOf(filters), false, managerNameOf(filters))
      return
    }
    if (!isRegistrationNumber(number)) {
      setNumberError(true)
      return
    }
    setNumberError(false)
    const registrationNumber = number
    setNumber('')
    setBusy(true)
    setError(null)
    try {
      const result = await api.lookupBusinessByRegistrationNumber(registrationNumber)
      setList({ source: 'lookup', criteria: {}, items: result.items, next: null })
    } catch (e) {
      fail(e, true)
    } finally {
      setBusy(false)
    }
  }

  // MERCHANT-DETAIL-VIEW-001 리뷰 MINOR-2: 화면 안 버튼 전환(목록 '상세' → 상세, '목록으로' → 목록) 뒤 새 화면 제목(h2, tabIndex -1)으로 초점 — App 버튼 전환과 같은 관례.
  // 상세 제목(상호)은 문서를 읽은 뒤 그려지므로 요청을 남겨 두고 제목이 생긴 렌더에서 옮긴다. 처음 열기·탭 전환·다른 화면 링크는 옮기지 않는다.
  const titleRef = useRef<HTMLHeadingElement>(null)
  const focusTitle = useRef(false)
  useEffect(() => {
    if (focusTitle.current && titleRef.current) {
      focusTitle.current = false
      // ⑤: 스크롤을 되돌릴 목록이면 초점 이동이 화면을 맨 위로 끌어올리지 않게 한다.
      titleRef.current.focus(restoreScroll.current !== null ? { preventScroll: true } : undefined)
    }
  })
  // ⑤ 목록 스크롤 복원(제목 초점 다음 — 초점은 preventScroll): 목록으로 돌아온 뒤(다시 읽는 중이면 다 읽은 뒤) 상세를 열 때의 위치로. 0이면 부르지 않는다(맨 위 그대로).
  useEffect(() => {
    if (view.kind !== 'list' || restoreScroll.current === null || reloading.current) return
    const y = restoreScroll.current
    restoreScroll.current = null
    if (y > 0) window.scrollTo(0, y)
  })

  const openDetail = (businessId: string, keepListScroll = false) => {
    setHandoff(null)
    setLeave(null)
    // B5 리뷰 NIT-1: 사업자를 바꾸면 연결 가맹점 읽기 상태(진행·오류)도 새로.
    setLinkedBusy(false)
    setLinkedError(null)
    openBusinessIn(memory, businessId, { keepListScroll })
  }

  /**
   * B5 리뷰 MINOR-2: 이탈 확인의 초점 — 열리면 '계속 편집'으로, '계속 편집'·Esc면 확인을 부른 버튼·탭으로 돌아가고, '탭 옮기기'면 새로 고른 탭으로.
   * (목록·가맹점으로 가면 그 화면의 제목 초점 규칙을 따른다.) 확인 안에서는 Tab이 두 버튼 사이만 돈다.
   */
  const leaveMessageId = useId()
  const leaveTrigger = useRef<HTMLElement | null>(null)
  const keepEditingRef = useRef<HTMLButtonElement>(null)
  const focusAfter = useRef<(() => HTMLElement | null) | null>(null)
  useEffect(() => {
    if (leave) keepEditingRef.current?.focus()
  }, [leave])
  useEffect(() => {
    if (!focusAfter.current) return
    const target = focusAfter.current()
    focusAfter.current = null
    target?.focus()
  })
  const keepEditing = () => {
    const trigger = leaveTrigger.current
    focusAfter.current = () => trigger
    setLeave(null)
  }

  /** FLOW-2b: 계약 진행 명령 뒤 상세 다시 읽기(열람 감사 1행 — 서버). 그 사이 다른 사업자를 열었으면 버린다. 실패는 상세 오류 줄. */
  const refreshDetail = (businessId: string) => {
    api.businessDetail(businessId)
      .then((d) => {
        const v = memory.read('view') as View | undefined
        if (v !== undefined && v.kind !== 'list' && v.businessId === businessId) setDoc(d)
      })
      .catch((e) => fail(e, false, setDetailError))
  }

  const loadHistory = async (businessId: string, more: boolean) => {
    setDetailError(null)
    try {
      const page = await api.businessHistory(businessId, more ? history?.nextAfter ?? undefined : undefined)
      setHistory({ businessId, items: more && history ? [...history.items, ...page.items] : page.items, nextAfter: page.nextAfter })
    } catch (e) {
      fail(e, false, setDetailError)
    }
  }

  /** 연결 가맹점 읽기(기존 가맹점 검색 — 사업자 조건 businessId, keyset '다음'). 감사 없음·가맹점 조회 속도 제한(서버) — 명세 §7.5. */
  const loadLinked = async (businessId: string, more: boolean) => {
    setLinkedBusy(true)
    setLinkedError(null)
    // B5 리뷰 NIT-1: 응답이 오기 전에 다른 사업자를 열었으면 그 응답·오류는 버린다(지금 보는 사업자 것만 쓴다).
    const stillShowing = () => {
      const v = memory.read('view') as View | undefined
      return v !== undefined && v.kind !== 'list' && v.businessId === businessId
    }
    try {
      const after = more && linked?.businessId === businessId ? linked.next ?? undefined : undefined
      const page = await api.merchantSearch(after === undefined ? { businessId } : { businessId, after })
      if (!stillShowing()) return
      const prev = memory.read('linked') as LinkedState | null | undefined
      setLinked({ businessId, items: more && prev?.businessId === businessId ? [...prev.items, ...page.items] : page.items, next: page.nextCursor })
    } catch (e) {
      if (stillShowing()) fail(e, false, setLinkedError)
    } finally {
      if (stillShowing()) setLinkedBusy(false)
    }
  }

  /**
   * B5 편집 기준 고정(리뷰 MINOR-1 규칙 그대로 — 보내는 version은 이 기준): OPERATOR가 상세를 열면 그 문서를 편집 기준(edit.base)으로 고정한다.
   * 결과 확인이 필요한 편집(보내는 중·결과 불명)이 있으면 바꾸지 않는다 — 같은 사업자면 그 기준 그대로, 다른 사업자면 이 사업자는 읽기 표시.
   */
  useEffect(() => {
    if (!canEdit || (view.kind !== 'detail' && view.kind !== 'edit') || !doc || doc.business.businessId !== view.businessId) return
    if (unresolvedEditOf(memory) !== null) return
    const pinned = memory.read(EDIT_BASE) as BusinessDetail | undefined
    if (pinned && pinned.business.businessId === doc.business.businessId && pinned.business.version === doc.business.version) return
    // B5 리뷰 MINOR-3: 다른 화면의 링크·새 version 다시 읽기로 저장하지 않은 입력이 버려지면 한 줄로 알린다(이탈 확인은 더하지 않는다 — 새 정보 기준이 안전한 쪽).
    const unsaved = memory.read(`${EDIT_KEY}.form`) as BusinessForm | undefined
    if (pinned && unsaved && formChanged(pinned, unsaved)) memory.write(DISCARDED_KEY, doc.business.businessId)
    clearEdit(memory)
    memory.write(EDIT_BASE, doc)
  }, [canEdit, view, doc])

  const continueWith = (business: BusinessRef) => {
    const state = handoffState()
    if (state === 'locked') setHandoff('locked')
    else if (state === 'inProgress') setHandoff('confirm')
    else {
      setHandoff(null)
      onContinue(business)
    }
  }

  // ── 상세(MERCHANT-IA-001 B5 — D-ADMIN-UI-011 ②: OPERATOR는 기본정보 탭이 항상 편집 폼, 조회 역할은 같은 배치의 읽기 표시) ──
  // 옛 'edit' 화면(별도 수정 화면)은 이 상세로 흡수했다 — 메모리에 남은 'edit' 화면은 상세로 본다.
  if (view.kind === 'detail' || view.kind === 'edit') {
    const current = doc && doc.business.businessId === view.businessId ? doc : null
    const pendingId = unresolvedEditOf(memory)
    // 편집 기준(edit.base — 리뷰 MINOR-1 규칙 그대로): 결과 확인이 필요한 편집이 이 사업자 것이면 그 기준, 아니면 지금 상세에서 고정한 기준(effect).
    const base = current && editBase && editBase.business.businessId === current.business.businessId ? editBase : null
    const blockedByOther = pendingId !== null && current !== null && pendingId !== current.business.businessId
    // BIZ-NORM-002 M-3(BR-BIZ-311): 사용중지 사업자는 편집 폼을 열지 않는다(읽기 표시 + 안내 — 서버도 BUSINESS_INACTIVE로 거절). 단 이 사업자에 결과 확인이 필요한
    // 편집이 있으면 폼을 유지한다(같은 submissionId 재전송으로 결과를 확인해야 한다 — 결과 불명 잠금 규칙 그대로).
    const inactive = current !== null && current.business.registrationStatus === 'INACTIVE'
    const editable = canEdit && current !== null && base !== null && !blockedByOther && (!inactive || pendingId === current.business.businessId)
    const dirty = editable && editForm !== null && formChanged(base!, editForm) && !(editStatus?.kind === 'busy' || editStatus?.kind === 'unknown')
    const proceed = (to: Leave) => {
      setLeave(null)
      if (to.kind === 'tab') {
        selectTab(to.tab)
        focusAfter.current = () => document.querySelector<HTMLElement>('[role="tablist"][aria-label="사업자 상세 보기"] [role="tab"][aria-selected="true"]')
        return
      }
      setDiscarded(null)
      setNextSteps(null)
      // 이동하면 저장하지 않은 편집은 버린다(결과 확인이 필요한 편집은 버리지 않는다 — 같은 submissionId 재전송 유지).
      if (unresolvedEditOf(memory) === null) clearEdit(memory)
      if (to.kind === 'list') {
        setHandoff(null)
        const y = memory.read('list.scrollY')
        restoreScroll.current = typeof y === 'number' ? y : null
        setView(LIST)
        focusTitle.current = true
      } else onOpenMerchant?.(to.merchantId)
    }
    const request = (to: Leave) => {
      if (!dirty) {
        proceed(to)
        return
      }
      leaveTrigger.current = document.activeElement instanceof HTMLElement ? document.activeElement : null
      setLeave(to)
    }
    const selectTab = (t: DetailTabKey) => {
      if (!current) return
      setTab(t)
      if (t === 'history' && history?.businessId !== current.business.businessId) void loadHistory(current.business.businessId, false)
      if (t === 'linked' && linked?.businessId !== current.business.businessId) void loadLinked(current.business.businessId, false)
    }
    return (
      <section aria-label="사업자 상세" className="flex flex-col gap-4">
        {/* ADMIN-BIZ-UI-FB-001 ⑤(사용자 Demo 검토 2026-11-29): 위쪽 '목록으로'는 늘(OPERATOR 편집 폼 포함 — 하단 저장 줄의 '목록으로'도 그대로). 저장하지 않은 변경 확인 그대로. */}
        <div>
          <Button type="button" variant="outline" size="sm" onClick={() => request({ kind: 'list' })}>목록으로</Button>
        </div>
        {detailError && <ErrorNotice>{detailError}</ErrorNotice>}
        {!current && !detailError && <p className="text-sm text-muted-foreground"><Spinner active /> 불러오는 중…</p>}
        {current && (
          <>
            <div className="flex flex-wrap items-center gap-2">
              {/* 리뷰 MINOR-2: 상세 화면 제목 — 버튼 전환 초점 자리(h2 tabIndex -1, 같은 초점 링). 목록 제목(h2)과 같은 단계(목록이 숨겨진 화면 — 모양 class 그대로). */}
              <h2 ref={titleRef} tabIndex={-1} className="text-base font-bold text-heading">{current.business.businessName}</h2>
              {/* ADMIN-BIZ-UI-FB-001 ④: 등록 상태 + 지금 사업자 계약 상태(같은 상세 응답의 계약 진행 — 다시 부르지 않는다). 계약 진행을 읽지 못하면 계약 배지 없음. */}
              <span role="group" aria-label="사업자 상태" className="flex flex-wrap items-center gap-2">
                <Badge variant={current.business.registrationStatus === 'REGISTERED' ? 'success' : 'warning'}>{labelIn(REGISTRATION_STATUS_LABELS, current.business.registrationStatus)}</Badge>
                {/* ADMIN-BIZ-UI-FB-001 B2: 계약이 없고 접수 건이 있으면 '계약 없음' 대신 최신 접수 건 상태("상담 중" 등 — 목록 '계약 상태' 칸과 같은 이름). */}
                {current.contractProgress?.available && (() => {
                  const progress = current.contractProgress
                  if (progress.businessContract) {
                    return <Badge variant={BUSINESS_CONTRACT_STATUS_TONE[progress.businessContract.status] ?? 'secondary'}>{`계약 ${labelIn(BUSINESS_CONTRACT_STATUS_LABELS, progress.businessContract.status)}`}</Badge>
                  }
                  const intake = latestIntake(progress)
                  return <Badge variant="secondary">{intake ? intakeProgressLabel(intake.status) : '계약 없음'}</Badge>
                })()}
              </span>
              {/* BIZ-CRIT-APPROVAL-001 §5.3: 미해결 중요정보 변경 승인 — 상태·요청 시각만(내용·요청자 없음). 요청 철회는 승인함 '내 요청'. */}
              {current.pendingCriticalChange && (
                <span role="status" aria-label="중요정보 변경 승인 대기" className="flex flex-wrap items-center gap-1 text-xs">
                  <Badge variant="warning">중요정보 변경 승인 대기 중</Badge>
                  <span className="text-muted-foreground">요청 <KstTime iso={current.pendingCriticalChange.requestedAt} /> · 철회는 승인함 &apos;내 요청&apos;에서</span>
                </span>
              )}
              {/* MERCHANT-IA-001 B2(D-ADMIN-UI-010 ②): "진위확인 미검증" 배지는 늘 같은 값이라 뺐다. 오해(등록 완료 = 검증됨)는 바로 아래 안내 문구가 막는다 — 그 문구는 지우지 않는다. */}
            </div>
            {nextSteps === current.business.businessId && (
              // BIZ-GUIDE-ALIGN-001 §5.4(제안 BR-BIZ-454): 등록 완료 직후 한 번 — 머리 바로 아래, '닫기'로 닫는다(App 메모리만). 등록 완료가 진위확인·계약 승인이 아니라는 문구는 바로 아래 그대로.
              <div role="status" aria-label="다음 업무 안내" className="flex flex-col gap-2 rounded-md border px-3 py-2 text-sm">
                <span>{NEXT_STEPS_NOTICE}</span>
                <span className="flex flex-wrap gap-2">
                  <Button type="button" variant="outline" size="sm"
                    onClick={() => document.querySelector<HTMLElement>('section[aria-label="계약 진행"]')?.scrollIntoView?.({ block: 'start' })}>
                    계약 진행으로 이동
                  </Button>
                  <Button type="button" variant="ghost" size="sm" onClick={() => setNextSteps(null)}>닫기</Button>
                </span>
                {canEdit && <span className="text-xs text-muted-foreground">가맹점 등록은 유효한 사업자 계약이 생긴 뒤 위의 &apos;이 사업자로 가맹점 등록&apos;으로 시작합니다(자격은 가맹점 등록에서 확인합니다).</span>}
              </div>
            )}
            <p className="text-xs text-muted-foreground">등록 완료는 내부 기본정보 등록 완료를 뜻하며 진위확인·AML/KYB·계약 승인이 아닙니다.</p>
            {/* B5(명세 §4.2): 등록일·수정일은 머리 아래 메타 한 줄. */}
            <p className="flex flex-wrap items-center gap-1 text-xs text-muted-foreground">
              <span>최초 저장일</span><KstTime iso={current.business.createdAt} /><span>· 수정</span><KstTime iso={current.business.updatedAt} />
            </p>
            {current.business.registrationStatus === 'DRAFT' && (
              <WarningNote>
                임시저장 사업자에는 새 가맹점을 등록할 수 없습니다. 필수 정보를 입력해 등록 완료하세요(이미 등록된 가맹점·계약·MID는 그대로 동작합니다).
                {current.business.businessType === null ? ' 사업체 구분이 비어 있는 기존 사업자입니다 — 아래 폼에서 구분을 고르세요.' : ''}
              </WarningNote>
            )}
            {canEdit && current.business.registrationStatus === 'REGISTERED' && (
              <div className="flex flex-wrap gap-2">
                <Button type="button" onClick={() => continueWith({ businessId: current.business.businessId, name: current.business.businessName, registrationNumber: current.business.registrationNumber })}>
                  이 사업자로 가맹점 등록
                </Button>
              </div>
            )}
            {canEdit && inactive && (
              <WarningNote>{editable ? '사용중지된 사업자는 수정할 수 없습니다. 결과 확인 뒤 읽기 표시로 바뀝니다.' : '사용중지된 사업자는 수정할 수 없습니다.'}</WarningNote>
            )}
            {canEdit && pendingId === current.business.businessId && (
              <WarningNote>이 사업자에 결과 확인이 필요한 저장이 있습니다 — 아래 폼의 "같은 내용 다시 보내기"로 먼저 확인하세요.</WarningNote>
            )}
            {canEdit && blockedByOther && (
              <div className="flex flex-col gap-2">
                <WarningNote>다른 사업자에 결과 확인이 필요한 저장이 있어 이 사업자는 편집 폼을 열지 않았습니다 — 그 사업자 상세에서 먼저 확인하세요.</WarningNote>
                <div><Button type="button" variant="outline" size="sm" onClick={() => openDetail(pendingId!)}>결과 확인이 필요한 사업자 열기</Button></div>
              </div>
            )}
            {handoff === 'locked' && <WarningNote>가맹점 등록에 결과 확인이 필요한 단계가 있습니다 — 가맹점 등록에서 '같은 내용 다시 보내기'로 먼저 확인하세요.</WarningNote>}
            {handoff === 'confirm' && (
              <div role="group" aria-label="가맹점 등록 새로 시작 확인" className="flex flex-col gap-2">
                <WarningNote>진행 중인 가맹점 등록이 있습니다. 그 내용을 지우고 이 사업자로 새로 시작할까요? (이미 저장된 가맹점·계약은 지워지지 않습니다)</WarningNote>
                <div className="flex justify-end gap-2">
                  <Button type="button" variant="outline" onClick={() => setHandoff(null)}>취소</Button>
                  <Button
                    type="button"
                    onClick={() => {
                      setHandoff(null)
                      if (handoffState() === 'locked') setHandoff('locked')
                      else onContinue({ businessId: current.business.businessId, name: current.business.businessName, registrationNumber: current.business.registrationNumber })
                    }}
                  >
                    새로 시작
                  </Button>
                </div>
              </div>
            )}
            {discarded === current.business.businessId && (
              <div role="status" aria-label="버려진 입력" className="flex flex-wrap items-center gap-2">
                <WarningNote>저장하지 않은 입력은 새로 읽은 사업자 정보로 다시 불러와 버려졌습니다. 필요하면 다시 입력하세요.</WarningNote>
                <Button type="button" variant="ghost" size="sm" onClick={() => setDiscarded(null)}>닫기</Button>
              </div>
            )}
            {leave && (
              <div
                role="alertdialog"
                aria-label="저장하지 않은 변경"
                aria-describedby={leaveMessageId}
                className="flex flex-col gap-2 rounded-md border border-warning/40 bg-warning/10 p-3 text-sm"
                onKeyDown={(event) => {
                  if (event.key === 'Escape') {
                    event.preventDefault()
                    keepEditing()
                    return
                  }
                  if (event.key !== 'Tab') return
                  // 확인 안에서만 초점이 돈다(두 버튼).
                  const buttons = Array.from(event.currentTarget.querySelectorAll<HTMLButtonElement>('button'))
                  const at = buttons.indexOf(document.activeElement as HTMLButtonElement)
                  event.preventDefault()
                  buttons[(at + (event.shiftKey ? buttons.length - 1 : 1)) % buttons.length]?.focus()
                }}
              >
                <p id={leaveMessageId} className="m-0 font-medium">
                  {leave.kind === 'tab' ? '저장하지 않은 변경이 있습니다. 탭을 옮겨도 입력은 기본정보 탭에 남습니다.' : '저장하지 않은 변경이 있습니다. 이동하면 입력한 내용이 사라집니다.'}
                </p>
                <div className="flex flex-wrap gap-2">
                  <Button ref={keepEditingRef} type="button" variant="outline" size="sm" onClick={keepEditing}>계속 편집</Button>
                  <Button type="button" variant={leave.kind === 'tab' ? 'outline' : 'destructive'} size="sm" onClick={() => proceed(leave)}>{leave.kind === 'tab' ? '탭 옮기기' : '변경 버리고 이동'}</Button>
                </div>
              </div>
            )}
            {/* MERCHANT-IA-001 B4·B5: 공용 DetailTabs — 기본정보 / 연결 가맹점 (n) / 변경 이력. 이력·연결 가맹점은 그 탭을 처음 고를 때 읽는다. 패널은 hidden(언마운트 없음 — 입력 유지). */}
            <DetailTabs<DetailTabKey>
              label="사업자 상세 보기"
              selected={tab === 'linked' || tab === 'history' ? tab : 'info'}
              onSelect={(t) => (tab === 'info' && t !== 'info' ? request({ kind: 'tab', tab: t }) : selectTab(t))}
              tabs={[
                {
                  key: 'info',
                  label: '기본정보',
                  panel: (
                    <div className="flex flex-col gap-4">
                    {editable ? (
                    <BusinessProfileFormScreen
                      key={`${base!.business.businessId}:${base!.business.version}`}
                      api={api}
                      mode={{ kind: 'edit', detail: base! }}
                      layout="detail"
                      memory={memory}
                      memoryKey={EDIT_KEY}
                      newSubmissionId={newSubmissionId}
                      onSessionEnded={onSessionEnded}
                      onSaved={(businessId, registered) => {
                        clearEdit(memory)
                        setStale(true)
                        openDetail(businessId, businessId === current.business.businessId)
                        // BIZ-GUIDE-ALIGN-001 §5.4: 임시저장 사업자의 등록 완료가 성공하면 다음 업무 안내(일반 수정·임시저장·승인 요청은 없음).
                        if (registered) setNextSteps(businessId)
                      }}
                      onOpenBusiness={openDetail}
                      onReload={() => {
                        clearEdit(memory)
                        openDetail(current.business.businessId, true)
                      }}
                      onAbandon={() => {
                        // 결과 불명 포기: 편집 메모리를 비우고 상세를 다시 읽는다(다음 편집은 최신 상세가 기준).
                        clearEdit(memory)
                        openDetail(current.business.businessId, true)
                      }}
                      onBack={() => request({ kind: 'list' })}
                      // BIZ-CRIT-APPROVAL-001 §5.3: 대기 여부는 최신 상세 값(편집 기준은 version이 같으면 다시 고정하지 않는다), 승인 요청 뒤 상세를 다시 읽어 배지를 보인다.
                      pendingChange={current.pendingCriticalChange ?? null}
                      onRequested={(businessId) => refreshDetail(businessId)}
                    />
                  ) : <DetailInfo detail={current} />}
                    {/* ADMIN-BIZ-UI-FB-001 B4(§4.3·§4.7): 등록·영업 담당자 — 편집 폼의 저장과 묶이지 않는 별도 묶음(영업 담당자 지정은 사업자 version을 바꾸지 않는다). */}
                    <BusinessSalesManagerSection
                      detail={current}
                      api={api}
                      memory={memory}
                      canEdit={canEdit}
                      newSubmissionId={newSubmissionId}
                      onSessionEnded={onSessionEnded}
                      onChanged={() => refreshDetail(current.business.businessId)}
                    />
                    </div>
                  ),
                },
                {
                  key: 'linked',
                  label: `연결 가맹점 (${current.business.merchantCount})`,
                  panel: (
                    <LinkedMerchants
                      state={linked?.businessId === current.business.businessId ? linked : null}
                      busy={linkedBusy}
                      error={linkedError}
                      onMore={() => loadLinked(current.business.businessId, true)}
                      onOpen={onOpenMerchant ? (merchantId) => request({ kind: 'merchant', merchantId }) : undefined}
                    />
                  ),
                },
                {
                  key: 'history',
                  label: '변경 이력',
                  panel: (
                    <HistoryTable
                      history={history?.businessId === current.business.businessId ? history : null}
                      onMore={() => loadHistory(current.business.businessId, true)}
                      mayViewEvidence={(entry) => canViewEvidence || (actorId !== undefined && entry.actorRef === `admin:${actorId}`)}
                      onEvidence={(entry) => api.businessChangeEvidence(current.business.businessId, entry.seq)}
                      onSessionEnded={onSessionEnded}
                    />
                  ),
                },
              ]}
            />
            {/* MERCHANT-FLOW-001 '계약 진행' 섹션 — 탭 패널 밖(하단 저장 편집 폼에 묶이지 않는 별도 섹션, D-FLOW-007 ② 섹션 원칙), 상세 문서와 같은 응답.
                FLOW-2b: 접수 건 생성·전이·계약 완료(OPERATOR) — 성공·거절 뒤 상세를 다시 읽는다(사업자 version은 바뀌지 않는다 — 편집 기준 그대로). */}
            <BusinessContractProgressSection
              progress={current.contractProgress}
              businessId={current.business.businessId}
              api={api}
              memory={memory}
              canEdit={canEdit}
              actorId={actorId}
              actorName={actorName}
              newSubmissionId={newSubmissionId}
              onSessionEnded={onSessionEnded}
              onChanged={() => refreshDetail(current.business.businessId)}
            />
          </>
        )}
      </section>
    )
  }

  // ── 목록 ──
  /** 목록 '상세': 지금 목록 스크롤 위치를 App 메모리에 두고(⑤ 돌아올 때 복원) 상세를 연다 — 제목으로 초점. */
  const openFromList = (businessId: string) => {
    const y = window.scrollY
    openDetail(businessId)
    memory.write('list.scrollY', y)
    focusTitle.current = true
  }
  const set = (patch: Partial<Filters>) => setFilters({ ...filtersOf(filters), ...patch })
  const current = filtersOf(filters)
  /** 정렬을 바꾸면 새 검색(첫 쪽 — §4.1). 번호 조회 입력 중에는 막혀 있다. */
  const changeSort = (sort: string) => {
    const next = { ...current, sort }
    setFilters(next)
    setCleared(false)
    void runSearch(criteriaOf(next), false, managerNameOf(next))
  }
  const chooseManager = (value: string) => {
    const name = value === '' || value === MINE ? '' : (managers ?? []).find((m) => m.ref === value)?.displayName ?? ''
    set({ salesManager: value, salesManagerName: name })
  }
  /** B6 '초기화': 입력·오류·결과를 비우는 화면 동작만(서버 호출 없음 — 자동 첫 쪽 읽기도 막는다). 검색 중에는 버튼이 막혀 있다. */
  const resetSearch = () => {
    setFilters(NO_FILTERS)
    setNumber('')
    setNumberError(false)
    setError(null)
    setListNotices([])
    setCleared(true)
    setList(null)
  }
  const byNumber = number !== ''
  /** §6.7: 내려받기 기준 = 지금 목록의 '적용된 조건'(마지막 검색 — 입력 중 조건 아님). 번호 조회 결과·목록 전·번호 입력 중·검색 중에는 없음/막힘(C-6). */
  const exportCriteria = list?.source === 'search' ? list.criteria : null
  // MAJOR-1: 검색 밖에서 조건이 바뀐 목록(exportable false)은 다음 첫 쪽 검색 성공 전까지 내려받지 않는다. 결과 0행 목록은 내려받을 수 있다(머리글만 있는 파일 — NIT-3).
  const exportBlocked = exportCriteria === null || (list?.source === 'search' && list.exportable === false) || byNumber || busy
  // 목록이 번호 조회 결과로 바뀌거나 초기화되면 대화상자는 사라진다(사유도 함께).
  const exportOpen = exporting && exportCriteria !== null
  const closeExport = (done: boolean) => {
    focusExportButton.current = true
    setExportDone(done)
    setExporting(false)
  }
  /**
   * 사유 밖 400(리뷰 MAJOR-1 — Coordinator 결정): 대화상자를 닫고 목록을 '다시 검색 전 내려받기 불가'로 표시한 뒤 '목록을 다시 검색한 뒤 내려받으세요.' 안내.
   * 고른 영업 담당자 참조가 있으면 후보도 다시 받고(목록 '다시 읽기'와 같은 규칙 — 입력칸·목록 조건의 참조를 옮긴다) 재선택 안내를 더한다. 자동으로 다시 보내지 않는다.
   */
  const exportCriteriaRejected = () => {
    const current = memory.read('list') as ListState | null | undefined
    const ref = current?.source === 'search' ? current.criteria.salesManager : undefined
    if (current?.source === 'search') setList({ ...current, exportable: false })
    closeExport(false)
    setListNotices([EXPORT_SEARCH_AGAIN])
    if (ref === undefined || ref === MINE) return
    void loadManagers().then(() => setListNotices([EXPORT_SEARCH_AGAIN, RESELECT_SALES_MANAGER]))
  }
  // ── 조회 기간(사용자 요청 2026-11-30): 기준 토글 하나 + 시작~끝 한 줄 + 빠른 선택. 기준을 바꾸면 넣은 기간을 새 기준으로 옮기고 옛 기준은 비운다. ──
  const basis: DateBasis = current.dateBasis === 'UPDATED' ? 'UPDATED' : 'CREATED'
  const basisLabel = DATE_BASES.find((b) => b.value === basis)!.label
  const range = basis === 'UPDATED' ? { from: current.updatedFrom, to: current.updatedTo } : { from: current.createdFrom, to: current.createdTo }
  const setRange = (from: string, to: string) =>
    set(basis === 'UPDATED' ? { updatedFrom: from, updatedTo: to } : { createdFrom: from, createdTo: to })
  const changeBasis = (next: DateBasis) => {
    if (next === basis) return
    const moved = next === 'UPDATED'
      ? { updatedFrom: range.from, updatedTo: range.to, createdFrom: '', createdTo: '' }
      : { createdFrom: range.from, createdTo: range.to, updatedFrom: '', updatedTo: '' }
    set({ dateBasis: next, ...moved })
  }
  const periodField = (
    <FilterField label="조회 기간" group wide>
      {() => (
        <div className="periodfilter">
          <div role="group" aria-label="기간 기준" className="segtoggle">
            {DATE_BASES.map((b) => (
              <button key={b.value} type="button" aria-pressed={basis === b.value} className={basis === b.value ? 'on' : undefined} disabled={byNumber} onClick={() => changeBasis(b.value)}>{b.label}</button>
            ))}
          </div>
          <div className="daterange">
            <span className="datefield">
              <CalendarDaysIcon aria-hidden="true" />
              <input type="date" aria-label={`${basisLabel} 시작`} value={range.from} disabled={byNumber} onChange={(e) => setRange(e.target.value, range.to)} />
            </span>
            <span className="rangesep" aria-hidden="true">~</span>
            <span className="datefield">
              <CalendarDaysIcon aria-hidden="true" />
              <input type="date" aria-label={`${basisLabel} 끝`} value={range.to} disabled={byNumber} onChange={(e) => setRange(range.from, e.target.value)} />
            </span>
            <div role="group" aria-label="빠른 기간" className="rangechips">
              {QUICK_DATE_RANGES.map((q) => (
                <button key={q.kind} type="button" disabled={byNumber} onClick={() => { const r = quickDateRange(q.kind, todayKst()); setRange(r.from, r.to) }}>{q.label}</button>
              ))}
            </div>
          </div>
        </div>
      )}
    </FilterField>
  )
  return (
    <section className="flex flex-col gap-4">
      <PageHeader
        titleRef={titleRef}
        title="사업자 조회"
        description="등록된 사업자(가맹점이 없는 사업자 포함)를 찾고 상세·변경 이력을 확인합니다. 상세 열람은 감사 기록에 남습니다."
        action={onRegister && <button type="button" className="btn primary" onClick={onRegister}>＋ 사업자 등록</button>}
        focusable
      />
      {/* MERCHANT-IA-001 B6(사용자 결정 D-ADMIN-UI-011 ① — pg-lab 목록 패턴, 명세 §4.1): 검색 조건을 한 카드 안 '항목명 | 입력' 칸으로 묶고 아래 오른쪽 '초기화'·'검색'('조회' → '검색' 용어 통일).
          번호를 넣으면 다른 조건은 비활성·번호는 보낸 즉시 비움·검색 조건과 호출 인자는 그대로. 감사 안내는 묶음 아래 한 줄. */}
      <FilterPanel label="사업자 검색" onSubmit={search} onReset={resetSearch} busy={busy} trailing={periodField}>
        <FilterField label="사업자등록번호" width="sm" error={numberError ? '사업자등록번호는 숫자 10자리입니다.' : null} describedBy={numberNoteId}>
          {(id, describedBy) => <RegistrationNumberInput plain id={id} placeholder="000-00-00000" value={number} onValueChange={(v) => { setNumber(v); setNumberError(false) }} aria-describedby={describedBy} aria-invalid={numberError || undefined} />}
        </FilterField>
        <FilterField label="상호" width="md">
          {(id) => <input id={id} value={filters.displayNamePrefix} disabled={byNumber} autoComplete="off" placeholder="앞부분 일치" onChange={(e) => set({ displayNamePrefix: e.target.value })} />}
        </FilterField>
        <FilterField label="사업체 구분" width="xs">
          {(id) => (
            <select id={id} value={filters.businessType} disabled={byNumber} onChange={(e) => set({ businessType: e.target.value })}>
              <option value="">전체</option>
              <option value="INDIVIDUAL">개인</option>
              <option value="CORPORATION">법인</option>
            </select>
          )}
        </FilterField>
        <FilterField label="등록 상태" width="sm">
          {(id) => (
            <select id={id} value={filters.registrationStatus} disabled={byNumber} onChange={(e) => set({ registrationStatus: e.target.value })}>
              <option value="">전체</option>
              <option value="DRAFT">임시저장</option>
              <option value="REGISTERED">등록 완료</option>
            </select>
          )}
        </FilterField>
        {/* D-GOV-008 ②('최초 저장일')·BIZ-GUIDE-ALIGN-001 §4.7(수정일 기간)은 아래 한 줄 '조회 기간'(trailing — 기준 토글)으로 옮겼다(사용자 요청 2026-11-30). 대표자명 조건은 없다(P-8). */}
        <FilterField label="계약 상태" width="sm">
          {(id) => (
            <select id={id} value={current.contractStatus} disabled={byNumber} onChange={(e) => set({ contractStatus: e.target.value })}>
              <option value="">전체</option>
              {CONTRACT_STATUS_FILTER_OPTIONS.map((o) => <option key={o.value} value={o.value}>{o.label}</option>)}
            </select>
          )}
        </FilterField>
        <FilterField label="영업 담당자" width="sm">
          {(id) => (
            <select id={id} value={current.salesManager} disabled={byNumber} onFocus={openManagers} onMouseDown={openManagers} onChange={(e) => chooseManager(e.target.value)}>
              <option value="">전체</option>
              <option value={MINE}>내 담당</option>
              {/* 후보를 받기 전(화면을 다시 그린 뒤 등)에만 고른 이름을 보인다 — 받으면 참조를 옮기므로 같은 이름이 두 번 나오지 않는다. 계정 키는 화면에 없다. */}
              {managers === null && current.salesManager !== '' && current.salesManager !== MINE && (
                <option value={current.salesManager}>{current.salesManagerName || '선택한 담당자'}</option>
              )}
              {(managers ?? []).map((m) => <option key={m.ref} value={m.ref}>{m.displayName}</option>)}
            </select>
          )}
        </FilterField>
        <FilterField label="정렬" width="sm">
          {(id) => (
            <select id={id} value={current.sort} disabled={byNumber || busy} onChange={(e) => changeSort(e.target.value)}>
              {BUSINESS_SORT_OPTIONS.map((o) => <option key={o.value} value={o.value}>{o.label}</option>)}
            </select>
          )}
        </FilterField>
      </FilterPanel>
      <p id={numberNoteId} className="text-xs text-muted-foreground">사업자등록번호 조회는 매번 감사 기록에 남습니다. 번호로 찾으면 다른 조건은 쓰지 않습니다.</p>
      {cleared && list === null && !error && <p className="text-sm text-muted-foreground">검색 조건을 넣고 '검색'을 누르세요.</p>}
      {listNotices.length > 0 && <StatusNotice>{listNotices.join(' ')}</StatusNotice>}
      {error && (
        <div className="flex flex-col gap-2">
          <ErrorNotice>{error}</ErrorNotice>
          {list === null && (
            <div><Button type="button" variant="outline" size="sm" disabled={busy} onClick={() => runSearch(criteriaOf(filters), false, managerNameOf(filters))}>다시 시도</Button></div>
          )}
          {/* 리뷰 m-2: 저장·등록 뒤 다시 읽기가 실패하면 낡은 목록이 그대로 보인다 — 같은 조건·쪽 수로 다시 읽는다. */}
          {list !== null && stale && list.source === 'search' && (
            <div><Button type="button" variant="outline" size="sm" disabled={busy} onClick={reloadCurrent}>다시 읽기</Button></div>
          )}
        </div>
      )}
      {canExport && (
        <div className="flex flex-col gap-2">
          <div className="flex flex-wrap items-center justify-end gap-2">
            <Button ref={exportButtonRef} type="button" variant="outline" size="sm" disabled={exportBlocked || exportOpen || exportSending} aria-expanded={exportOpen}
              aria-controls={exportOpen ? exportDialogId : undefined}
              onClick={() => { setExportDone(false); setExporting(true) }}>
              엑셀 내려받기
            </Button>
            <HelpTip label="엑셀 내려받기">{EXPORT_HELP}</HelpTip>
          </div>
          {exportOpen && (
            <BusinessExportDialog
              id={exportDialogId}
              api={api}
              inFlight={exportInFlight}
              sending={exportSending}
              onSendingChange={setExportSending}
              criteria={exportCriteria}
              blocked={exportBlocked}
              onClose={() => closeExport(false)}
              onDone={() => closeExport(true)}
              onCriteriaRejected={exportCriteriaRejected}
              onSessionEnded={onSessionEnded}
            />
          )}
          {exportDone && <StatusNotice tone="success">{EXPORT_DONE}</StatusNotice>}
        </div>
      )}
      {list && (
        <>
          <Table aria-label="사업자 목록">
            <TableHeader>
              <TableRow>
                {(list.source === 'lookup' ? LOOKUP_COLUMNS : SEARCH_COLUMNS).map((h) => <TableHead key={h}>{h}</TableHead>)}
              </TableRow>
            </TableHeader>
            <TableBody>
              {list.items.length === 0 ? (
                <EmptyRow columns={(list.source === 'lookup' ? LOOKUP_COLUMNS : SEARCH_COLUMNS).length} message={list.source === 'lookup' ? '이 번호로 등록된 사업자가 없습니다.' : '조건에 맞는 사업자가 없습니다.'} />
              ) : (
                // MERCHANT-IA-001 B2(D-ADMIN-UI-010 ⑦): 번호 조회 결과는 짧은 결과 모양 — 응답(BusinessLookupItem)에 있는 값만, '—' 칸을 그리지 않는다.
                list.source === 'lookup' ? list.items.map((item) => (
                    <TableRow key={item.businessId}>
                      <TableCell className="font-mono whitespace-nowrap tabular-nums">{displayRegistrationNumber(item.registrationNumber)}</TableCell>
                      <TableCell className="font-medium">{item.businessName}</TableCell>
                      <TableCell className="whitespace-nowrap">{labelIn(REGISTRATION_STATUS_LABELS, item.registrationStatus)}</TableCell>
                      <TableCell>
                        <Button type="button" variant="outline" size="sm" aria-label={`${item.businessName} 상세`} onClick={() => openFromList(item.businessId)}>상세</Button>
                      </TableCell>
                    </TableRow>
                )) : list.items.map((item) => (
                    <TableRow key={item.businessId}>
                      <TableCell className="font-mono whitespace-nowrap tabular-nums">{displayRegistrationNumber(item.registrationNumber)}</TableCell>
                      <TableCell className="font-medium">{item.businessName}</TableCell>
                      <TableCell className="whitespace-nowrap">
                        <span data-name-view={item.representativeNameView} title={item.representativeNameView === 'MASKED' ? '권한에 따라 가린 이름' : undefined}>
                          {representativeSummary(item.representativeName, item.representativeCount)}
                        </span>
                      </TableCell>
                      <TableCell className="whitespace-nowrap">{labelIn(BUSINESS_TYPE_LABELS, item.businessType)}</TableCell>
                      <TableCell className="whitespace-nowrap">{labelIn(REGISTRATION_STATUS_LABELS, item.registrationStatus)}</TableCell>
                      <TableCell className="whitespace-nowrap">{contractSummaryLabel(item.contractSummary)}</TableCell>
                      <TableCell>{item.merchantCount}</TableCell>
                      <TableCell><KstTime iso={item.createdAt} /></TableCell>
                      <TableCell><KstTime iso={item.updatedAt} /></TableCell>
                      <TableCell>
                        <Button type="button" variant="outline" size="sm" aria-label={`${item.businessName} 상세`} onClick={() => openFromList(item.businessId)}>상세</Button>
                      </TableCell>
                    </TableRow>
                ))
              )}
            </TableBody>
          </Table>
          {/* B6: 표 아래 건수(pg-lab '총 n건' — keyset이라 다음 쪽이 있으면 "n건 표시 · 더 있음")와 '더 보기'. */}
          <div className="flex items-center justify-between gap-3 text-xs text-muted-foreground">
            <span>{listCountText(list.items.length, list.next !== null)}</span>
            {list.next && <Button type="button" variant="outline" disabled={busy} onClick={() => runSearch(list.criteria, true)}>더 보기</Button>}
          </div>
        </>
      )}
    </section>
  )
}

/** 편집 폼이 기준 상세와 달라졌는가(BusinessProfileFormScreen의 `changed`와 같은 계산 — 이탈 확인용). */
function formChanged(base: BusinessDetail, form: BusinessForm): boolean {
  return JSON.stringify(contentOfDetail(base)) !== JSON.stringify(contentOf(compactForm(form)))
}

/**
 * 연결 가맹점 탭(MERCHANT-IA-001 B5 — D-ADMIN-UI-010 ⑧): 가맹점(이름·코드) | MID 수 | 등록일 | 상세. 내부 키(mer_)는 그리지 않는다(행 이름은 가맹점 코드).
 * '상세'는 가맹점 조회 탭의 그 가맹점 상세로(App — 상세 조회 감사는 그 화면이 연다).
 */
function LinkedMerchants({ state, busy, error, onMore, onOpen }: {
  state: LinkedState | null
  busy: boolean
  error: string | null
  onMore: () => void
  onOpen?: (merchantId: string) => void
}) {
  return (
    <div className="flex flex-col gap-3">
      {error && <ErrorNotice>{error}</ErrorNotice>}
      {busy && state === null && <p className="text-sm text-muted-foreground"><Spinner active /> 불러오는 중…</p>}
      {state && (
        <Table aria-label="연결 가맹점 목록">
          <TableHeader>
            <TableRow>
              <TableHead>가맹점</TableHead><TableHead>MID 수</TableHead><TableHead>등록일</TableHead>{onOpen && <TableHead>상세</TableHead> /* B6: 작업 열 이름 '상세'(목록들과 같은 이름 — 보이는 머리) */}
            </TableRow>
          </TableHeader>
          <TableBody>
            {state.items.length === 0 && <EmptyRow columns={onOpen ? 4 : 3} message="연결된 가맹점이 없습니다." />}
            {state.items.map((m) => (
              <TableRow key={m.merchantId} aria-label={m.merchantCode}>
                <TableCell><span className="flex flex-col"><span className="font-medium">{m.merchantName}</span><span className="font-mono text-xs">{m.merchantCode}</span></span></TableCell>
                <TableCell>{m.midCount}</TableCell>
                <TableCell><KstTime iso={m.createdAt} /></TableCell>
                {onOpen && <TableCell><Button type="button" variant="outline" size="sm" aria-label={`${m.merchantName} 가맹점 상세`} onClick={() => onOpen(m.merchantId)}>상세</Button></TableCell>}
              </TableRow>
            ))}
          </TableBody>
        </Table>
      )}
      {state?.next && (
        <div className="flex justify-center">
          <Button type="button" variant="outline" disabled={busy} onClick={onMore}>더 보기</Button>
        </div>
      )}
    </div>
  )
}

/**
 * 사업자 상세 읽기 표시(MERCHANT-IA-001 B5 — D-ADMIN-UI-011 ②: OPERATOR의 편집 폼과 같은 배치 — 섹션 회사(2열) / 대표자 / 담당자). 조회 역할(APPROVER 등)과,
 * 결과 확인이 필요한 다른 사업자 편집이 있어 이 사업자 폼을 열 수 없을 때 쓴다. 값은 원문(D-BIZ-006 ②), 사업자등록번호는 원문 하이픈(D-BIZ-007).
 */
function DetailInfo({ detail }: { detail: BusinessDetail }) {
  const { business, registration } = detail
  const names = (type: string) => detail.categories.filter((c) => c.categoryType === type).map((c) => c.name)
  const none = <span className="text-muted-foreground">미입력</span>
  const or = (value: string | null | undefined, show: (v: string) => ReactNode = (v) => v) => (value ? show(value) : none)
  return (
    <div className="flex flex-col gap-4">
      <section aria-label="회사" className="flex flex-col gap-1 rounded-xl border bg-card px-4 py-3">
        <h3 className="text-sm font-semibold">회사</h3>
        <div className="grid gap-x-8 lg:grid-cols-2">
          <dl>
            <Row term="사업체 구분">{labelIn(BUSINESS_TYPE_LABELS, business.businessType)}</Row>
            <Row term="사업자등록번호"><span className="font-mono">{displayRegistrationNumber(business.registrationNumber)}</span></Row>
            <Row term="상호">{business.businessName}</Row>
            {/* MERCHANT-IA-001 B2(D-ADMIN-UI-010 ②, 명세 §3.10): '등록 상태'는 머리 배지와 중복, '진위확인'(늘 미검증)·'국가'(늘 KR)는 늘 같은 값이라 뺐다(값·API 그대로). */}
            {business.businessType === 'CORPORATION' && <Row term="법인등록번호">{or(registration.corporateRegistrationNumber, (v) => <span className="font-mono">{formatCorporateNumber(v)}</span>)}</Row>}
            <Row term="개업일">{or(registration.openingDate)}</Row>
            <Row term="영문 상호">{or(registration.englishName)}</Row>
          </dl>
          <dl>
            <Row term="업태">{names('BUSINESS_TYPE').length > 0 ? names('BUSINESS_TYPE').join(', ') : none}</Row>
            <Row term="종목">{names('BUSINESS_ITEM').length > 0 ? names('BUSINESS_ITEM').join(', ') : none}</Row>
            <Row term="사업체 전화">{or(registration.phoneNumber, (v) => <span className="font-mono">{formatPhone(v)}</span>)}</Row>
            <Row term="사업체 이메일">{or(registration.email)}</Row>
            <Row term="가맹점 수">{business.merchantCount}</Row>
          </dl>
        </div>
        <dl>
          {detail.addresses.length === 0 ? <Row term="주소">{none}</Row> : detail.addresses.map((a) => (
            <Row key={a.addressType} term={labelIn(ADDRESS_TYPE_LABELS, a.addressType)}>{`(${a.postalCode}) ${a.baseAddress}${a.detailAddress ? ` ${a.detailAddress}` : ''}`}</Row>
          ))}
        </dl>
      </section>
      <InfoCard title="대표자">
        {detail.representatives.length === 0 ? <Row term="대표자">{none}</Row> : detail.representatives.map((r, i) => (
          <Row key={i} term={`대표자 ${i + 1}`}>{`${r.name} (${labelIn(REPRESENTATIVE_TYPE_LABELS, r.representativeType)})`}</Row>
        ))}
      </InfoCard>
      <InfoCard title="업무 담당자">
        {/* BIZ-KYC-CONTACT-001 S2(§10.5 — D-GOV-040 ⑤⑥, 옛 B4 '사업자 담당자 1명' 대체): 업무 담당자 여러 명 — 이름·이메일·전화·역할(정규 순서). 내부 등록·영업 담당자는 아래 별도 묶음. */}
        {detail.contacts.length === 0 ? <Row term="업무 담당자">{none}</Row> : detail.contacts.map((c, i) => (
          <Row key={i} term={detail.contacts.length > 1 ? `업무 담당자 ${i + 1}` : '업무 담당자'}>
            <span>{c.name}</span>
            <span>{c.email}</span>
            <span className="font-mono">{formatPhone(c.phoneNumber)}</span>
            <span>{contactRolesText(c.roles ?? (c.primary ? ['PRIMARY'] : []))}</span>
          </Row>
        ))}
      </InfoCard>
    </div>
  )
}

type EvidenceView = { seq: number; text: string }

/** 근거 원문 조회 오류 문구(§3.5 — 403 = APPROVER·저장 요청자만, 404 = 따로 보관된 근거 원문 없음(예: 승인으로 반영된 변경 — 근거는 승인 기록)). */
function evidenceErrorText(code: ConsoleErrorCode): string {
  if (code === 'FORBIDDEN') return '근거를 볼 권한이 없습니다(승인자 또는 그 변경을 저장한 운영자만).'
  if (code === 'NOT_FOUND') return '이 변경에는 따로 보관된 근거 원문이 없습니다. 승인으로 반영된 변경이면 근거는 승인함의 해당 승인 기록에서 볼 수 있습니다.'
  return ERROR_MESSAGES[code]
}

function HistoryTable({ history, onMore, mayViewEvidence = () => false, onEvidence, onSessionEnded }: {
  history: HistoryState | null
  onMore: () => void
  mayViewEvidence?: (entry: BusinessHistoryEntry) => boolean
  onEvidence?: (entry: BusinessHistoryEntry) => Promise<{ evidenceRef: string }>
  onSessionEnded?: (code: ConsoleErrorCode) => void
}) {
  // BIZ-CRIT-APPROVAL-001 §3.5: 근거 원문은 [근거 보기]로 연 행 하나만 화면 상태에(메모리·저장소 없음 — 다시 열면 다시 조회·감사).
  const [evidence, setEvidence] = useState<EvidenceView | null>(null)
  const showEvidence = async (entry: BusinessHistoryEntry) => {
    if (!onEvidence) return
    setEvidence(null)
    try {
      const found = await onEvidence(entry)
      setEvidence({ seq: entry.seq, text: `근거 참조: ${found.evidenceRef} (열람은 감사 기록에 남습니다)` })
    } catch (e) {
      const code = codeOf(e)
      if (SESSION_ENDING.includes(code) && onSessionEnded) onSessionEnded(code)
      else setEvidence({ seq: entry.seq, text: evidenceErrorText(code) })
    }
  }
  return (
    <div className="flex flex-col gap-3">
      <Table aria-label="변경 이력">
        <TableHeader>
          <TableRow>
            {['시각', '행위자', '종류', '사유', '바뀐 항목'].map((h) => <TableHead key={h}>{h}</TableHead>)}
          </TableRow>
        </TableHeader>
        <TableBody>
          {!history || history.items.length === 0 ? (
            <EmptyRow columns={5} message={history ? '변경 이력이 없습니다.' : '불러오는 중…'} />
          ) : (
            history.items.map((entry) => (
              <TableRow key={entry.seq}>
                <TableCell><KstTime iso={entry.occurredAt} /></TableCell>
                <TableCell><span className="font-mono text-xs break-all">{entry.actorRef}</span></TableCell>
                <TableCell>{CHANGE_TYPE_LABELS[entry.changeType] ?? entry.changeType}</TableCell>
                <TableCell>
                  <span className="flex flex-col items-start gap-1">
                    <span>{entry.reason ?? <span className="text-muted-foreground">없음</span>}</span>
                    {entry.evidence === 'PRESENT' && (
                      <span className="flex flex-wrap items-center gap-2 text-xs">
                        <Badge variant="outline">근거 있음</Badge>
                        {onEvidence && mayViewEvidence(entry) && <Button type="button" variant="outline" size="sm" onClick={() => void showEvidence(entry)}>근거 보기</Button>}
                      </span>
                    )}
                  </span>
                </TableCell>
                <TableCell>
                  <ul className="flex flex-col gap-0.5 text-xs">
                    {entry.changes.map((c, i) => <li key={i}>{changeText(c)}</li>)}
                  </ul>
                </TableCell>
              </TableRow>
            ))
          )}
        </TableBody>
      </Table>
      {evidence && <div role="status" aria-label="근거 참조" className="text-sm">{evidence.text}</div>}
      {history?.nextAfter !== null && history?.nextAfter !== undefined && (
        <div className="flex justify-center">
          <Button type="button" variant="outline" onClick={onMore}>더 보기</Button>
        </div>
      )}
    </div>
  )
}
