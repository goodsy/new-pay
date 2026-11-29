import type { BusinessCommandOutcome, BusinessDetail, BusinessHistoryEntry, BusinessListItem, BusinessLookupItem, InternalManagerView } from '../api/adminApi'

/**
 * 사업자 화면 시험용 Named Fixture(BUSINESS-PROFILE-001 §14 Test Fixture Policy — `src/test`에만, 명시 Demo 값·운영값 아님).
 * 정상 Fixture는 §4.3 불변식을 만족한다(REGISTERED = 필수값 전부, 대표자 1명 SOLE, 기본 담당자 1명). 식별자는 업무 의미 없는 고정값(화면 시험 — 공유 DB 없음).
 */
export const bizId = (n: number) => `biz_${String(n).padStart(26, '0')}`

/** 개인 REGISTERED 사업자(필수값 충족 — 개업일·사업장 주소·사업체 전화·대표 1명 SOLE·업태·종목·기본 담당자 1명). */
export function individualRegisteredDetail(n = 1, name = '데모 사업자'): BusinessDetail {
  return {
    business: {
      businessId: bizId(n), businessName: name, registrationNumber: '7781234567', businessType: 'INDIVIDUAL', registrationStatus: 'REGISTERED',
      verificationStatus: 'NOT_CHECKED', lifecycle: 'ACTIVE', version: 3, createdAt: '2026-11-17T01:00:00.000Z', updatedAt: '2026-11-17T02:00:00.000Z', merchantCount: 1,
    },
    registration: { corporateRegistrationNumber: null, openingDate: '2026-01-01', countryCode: 'KR', englishName: null, phoneNumber: '0212345678', email: null },
    representatives: [{ name: '홍길동', representativeType: 'SOLE' }],
    categories: [{ categoryType: 'BUSINESS_TYPE', name: '도소매' }, { categoryType: 'BUSINESS_ITEM', name: '전자상거래' }],
    addresses: [{ addressType: 'REGISTERED', postalCode: '04524', baseAddress: '서울특별시 중구 세종대로 110', detailAddress: '데모동 101호' }],
    contacts: [{ name: '김담당', email: 'contact.demo@example.test', phoneNumber: '01012345678', primary: true }],
  }
}

/** 공동대표 2명인 REGISTERED 사업자(대표자 순서 변경 시험용). */
export function jointRegisteredDetail(n = 1): BusinessDetail {
  const detail = individualRegisteredDetail(n)
  return { ...detail, representatives: [{ name: '홍길동', representativeType: 'JOINT' }, { name: '이몽룡', representativeType: 'JOINT' }] }
}

/** DRAFT 최소(구분·번호·상호만 — D-BIZ-002). 하위 행 0개. */
export function draftMinimalDetail(n = 2, name = '임시 사업자'): BusinessDetail {
  return {
    business: {
      businessId: bizId(n), businessName: name, registrationNumber: '1234567890', businessType: 'INDIVIDUAL', registrationStatus: 'DRAFT',
      verificationStatus: 'NOT_CHECKED', lifecycle: 'ACTIVE', version: 0, createdAt: '2026-11-17T01:00:00.000Z', updatedAt: '2026-11-17T01:00:00.000Z', merchantCount: 0,
    },
    registration: { corporateRegistrationNumber: null, openingDate: null, countryCode: 'KR', englishName: null, phoneNumber: null, email: null },
    representatives: [],
    categories: [],
    addresses: [],
    contacts: [],
  }
}

/** migration 행·옛 경로 DRAFT(구분 NULL — X-1·L-7). 가맹점이 이미 있다. */
export function legacyDraftDetail(n = 3): BusinessDetail {
  const detail = draftMinimalDetail(n, 'DEMO 옛 사업자')
  return { ...detail, business: { ...detail.business, businessType: null, registrationNumber: '9990000009', merchantCount: 1 } }
}

/**
 * 목록 항목(ADMIN 응답 모양). ADMIN-BIZ-UI-FB-001 B3(D-GOV-028 ①): 대표자 `representativeName` + `representativeNameView` — 기본은 원문 역할(OPERATOR·APPROVER) 응답 `RAW`,
 * `MASKED`는 ADMIN이 가린 값(첫 글자 + 나머지 `*` — `BusinessPiiMask.name` 규칙)을 준다.
 */
export function listItemOf(detail: BusinessDetail): BusinessListItem {
  return listItemWithView(detail, 'RAW')
}

/** 같은 항목의 `MASKED` 투영(원문 역할 밖 조회자 — ADMIN이 가린 값). `.map(listItemOf)`에 색인이 view로 들어가지 않게 별도 함수로 둔다. */
export function maskedListItemOf(detail: BusinessDetail): BusinessListItem {
  return listItemWithView(detail, 'MASKED')
}

function listItemWithView(detail: BusinessDetail, view: 'RAW' | 'MASKED'): BusinessListItem {
  const first = detail.representatives[0]
  return {
    businessId: detail.business.businessId,
    businessName: detail.business.businessName,
    registrationNumber: detail.business.registrationNumber,
    businessType: detail.business.businessType,
    registrationStatus: detail.business.registrationStatus,
    verificationStatus: detail.business.verificationStatus,
    representativeName: first ? (view === 'RAW' ? first.name : `${[...first.name][0]}${'*'.repeat(Math.max(1, [...first.name].length - 1))}`) : null,
    representativeNameView: view,
    representativeCount: detail.representatives.length,
    merchantCount: detail.business.merchantCount,
    // ADMIN-BIZ-UI-FB-001 B2: '계약 상태'(기본 — 계약·접수 건 없음)·'최초 저장일'(상세 createdAt과 같은 값).
    contractSummary: { kind: 'NONE', status: null },
    createdAt: detail.business.createdAt,
    updatedAt: detail.business.updatedAt,
  }
}

export function lookupItemOf(detail: BusinessDetail): BusinessLookupItem {
  return {
    businessId: detail.business.businessId,
    businessName: detail.business.businessName,
    registrationNumber: detail.business.registrationNumber,
    registrationStatus: detail.business.registrationStatus,
  }
}

export const commandSucceeded = (reference: string, replayed = false): BusinessCommandOutcome => ({ outcome: 'SUCCEEDED', reference, replayed })
export const commandRejected = (rejection: string, replayed = false): BusinessCommandOutcome => ({ outcome: 'REJECTED', rejection, replayed })

/** 이력 2건(생성 → 상호 정정 — 마스킹 값·사유 원문, MASTER 골든과 같은 모양). */
export const HISTORY: BusinessHistoryEntry[] = [
  {
    seq: 41, changeType: 'BusinessCreated', actorRef: 'admin:adm_01JC00000000000000000000V1', occurredAt: '2026-11-17T01:00:00.000Z', reason: null,
    changes: [{ field: 'displayName', after: '데모 사업자' }, { field: 'representatives', added: [{ name: '홍**', type: 'SOLE', order: 1 }] }],
  },
  {
    seq: 42, changeType: 'BusinessProfileUpdated', actorRef: 'admin:adm_01JC00000000000000000000V1', occurredAt: '2026-11-17T02:00:00.000Z', reason: '상호 정정',
    changes: [
      { field: 'displayName', before: '데모 사업자 (구)', after: '데모 사업자' },
      { field: 'contacts', ended: [{ name: '김**', email: 'c***@e***.test', phoneNumber: '****5678', primary: true, order: 1 }], added: [] },
    ],
  },
]

/**
 * BIZ-CRIT-APPROVAL-001 S4: 상세 advisory를 명시한 Named Fixture(§3.6·§5.2 — 서버 판정 복제 값, 운영값 아님).
 * - [mode] `criticalChangeMode`: SINGLE(이력 없는 임시저장) | APPROVAL(그 밖 — 중요정보는 2인).
 * - [subject] `subjectCorrection`: ALLOWED_SINGLE(이력 없는 임시저장) | ALLOWED_WITH_APPROVAL(이력 없는 등록 완료) | BLOCKED(계약·가맹점 이력 있음).
 * - [pending] 미해결 중요정보 변경 승인(상태·요청 시각만 — 내용·요청자 없음).
 */
export function withAdvisory(
  detail: BusinessDetail,
  mode: 'SINGLE' | 'APPROVAL' | null,
  subject: 'ALLOWED_SINGLE' | 'ALLOWED_WITH_APPROVAL' | 'BLOCKED' | null,
  pending: { status: string; requestedAt: string } | null = null,
): BusinessDetail {
  return { ...detail, criticalChangeMode: mode, subjectCorrection: subject, pendingCriticalChange: pending }
}

/** 이력 없는 등록 완료 법인(가맹점 0 — 2인 정정 칸). 법인등록번호 있음. */
export function corporationRegisteredWithoutHistory(n = 5): BusinessDetail {
  const detail = individualRegisteredDetail(n, '데모 법인')
  return withAdvisory(
    { ...detail, business: { ...detail.business, businessType: 'CORPORATION', merchantCount: 0 }, registration: { ...detail.registration, corporateRegistrationNumber: '1101110000001' } },
    'APPROVAL', 'ALLOWED_WITH_APPROVAL',
  )
}

/** 대기 중 요청 시각(Demo 값). */
export const PENDING_AT = '2026-11-28T01:00:00.000Z'

/**
 * ADMIN-BIZ-UI-FB-001 B4(§4.3·§4.7): ADMIN이 투영한 내부 담당자(계정 키 없음)를 명시한 Named Fixture(명시 Demo 값 — 운영값 아님).
 * [salesManager] 없음 = 미지정(null), [latest] = 종료 포함 최신 배정 순번(배정 명령의 기대값), [required] = 새 등록 완료 사업자(해제 불가).
 */
export const adminManager = (name: string, active = true, operator = true): InternalManagerView => ({ kind: 'ADMIN', name, active, operator })
export const DEMO_SEED_MANAGER: InternalManagerView = { kind: 'DEMO_SEED', name: null, active: null, operator: null }
export const UNKNOWN_MANAGER: InternalManagerView = { kind: 'UNKNOWN', name: null, active: null, operator: null }
export const ASSIGNED_AT = '2026-11-29T01:00:00.000Z'
export function withInternalManagers(
  detail: BusinessDetail,
  { registrant = adminManager('등록 이'), salesManager = null, latest = salesManager ? 1 : 0, required = false }:
    { registrant?: InternalManagerView; salesManager?: InternalManagerView | null; latest?: number; required?: boolean } = {},
): BusinessDetail {
  return { ...detail, registrant, salesManager: salesManager && { ...salesManager, since: ASSIGNED_AT }, latestAssignmentSeq: latest, salesManagerRequired: required }
}
