import type { BusinessDetail, BusinessHistoryChange, BusinessProfileContent, BusinessRegistrationStatus, InternalManagerView } from '../api/adminApi'
import type { FieldError } from '../errors/fieldErrors'
import { isNewRegistrationNumber } from './registrationNumber'

/**
 * 사업자 기본정보 화면 공용 규칙(BUSINESS-PROFILE-001 §4.2·§4.3·§4.5·§8 — BIZ-4).
 * - 형식·필수 검사는 MASTER `BusinessProfileRules`·값 객체 규칙의 **복제**다(즉시 안내용 — 권위는 서버, ADMIN `BusinessProfileInputRules`와 같은 위치).
 *   오류는 서버와 같은 path 문법(§4.6)으로 만들어 서버 `fieldErrors`와 같은 경로로 칸에 붙인다.
 * - 중요정보 변경 감지([importantChange])는 §4.5 표와 같은 규칙(r-6) — 이 파일 한 곳. 서버 판정(`BUSINESS_CHANGE_REASON_REQUIRED`)이 권위.
 * - 내용은 "모든 key 필수·선택 값 null", `countryCode` "KR"(BIZ-3 리뷰 2). 빈 행은 보내지 않는다(§4.3 — 보내기 전에 폼에서 지운다).
 */

export const BUSINESS_TYPE_LABELS: Readonly<Record<string, string>> = { INDIVIDUAL: '개인', CORPORATION: '법인' }
/** INACTIVE(사용중지 — D-GOV-008 ①)는 DB 값만 있고 이번 범위에 전이 경로가 없다(TBD-08). 사용중지 사업자 수정은 업무 거절(BR-BIZ-311 — 화면은 편집 폼을 열지 않는다). */
export const REGISTRATION_STATUS_LABELS: Readonly<Record<string, string>> = { DRAFT: '임시저장', REGISTERED: '등록 완료', INACTIVE: '사용중지' }
export const REPRESENTATIVE_TYPE_LABELS: Readonly<Record<string, string>> = { SOLE: '단독', JOINT: '공동', EACH: '각자' }
export const CATEGORY_TYPE_LABELS: Readonly<Record<string, string>> = { BUSINESS_TYPE: '업태', BUSINESS_ITEM: '종목' }
export const ADDRESS_TYPE_LABELS: Readonly<Record<string, string>> = { REGISTERED: '사업장', ACTUAL: '실사업장' }
export const CHANGE_TYPE_LABELS: Readonly<Record<string, string>> = {
  // D-GOV-008 ②: '생성' → '사업자 등록(저장)'(changeType code 그대로).
  BusinessCreated: '사업자 등록(저장)',
  BusinessProfileUpdated: '수정',
  BusinessRegistrationCompleted: '등록 완료',
  // 옛 사업자 등록 경로(BIZ-4 전환에서 제거 — C-27)가 남긴 이력 행.
  BusinessRegistered: '등록(이전 경로)',
  // ADMIN-BIZ-UI-FB-001 B4(§4.8): 영업 담당자 배정(배정 명령·등록 완료와 함께 지정)·V28 사업자 담당자 1명 정리.
  BusinessSalesManagerAssigned: '영업 담당자 지정',
  // BIZ-KYC-CONTACT-001 S2(D-GOV-040 — BR-BIZ-403 대체): '사업자 담당자' → '업무 담당자'.
  BusinessContactsConsolidated: '업무 담당자 정리(이관)',
}
/** 이력 `changes[].field` → 항목 이름(MASTER `BusinessProfileChange` field 이름). */
export const HISTORY_FIELD_LABELS: Readonly<Record<string, string>> = {
  registrationStatus: '등록 상태',
  displayName: '상호',
  businessType: '사업체 구분',
  'registration.corporateRegistrationNumber': '법인등록번호',
  'registration.openingDate': '개업일',
  'registration.englishName': '영문 상호',
  'registration.phoneNumber': '사업체 전화',
  'registration.email': '사업체 이메일',
  representatives: '대표자',
  categories: '업태·종목',
  addresses: '주소',
  // BIZ-KYC-CONTACT-001 S2(D-GOV-040 ⑤ — BR-BIZ-470, 옛 B4 '사업자 담당자' 대체): 사업자 측 연락 담당자 = '업무 담당자'(여러 명·역할), 내부 영업 담당자 배정 = '영업 담당자'.
  contacts: '업무 담당자',
  salesManager: '영업 담당자',
}

/** 최대 업무 담당자 수(BIZ-KYC-CONTACT-001 S2 — D-GOV-040 ⑤: 기술 상한 5명, 서버 규칙 복제 — 옛 B4 1명 대체). */
export const MAX_CONTACTS = 5

/** 업무 담당자 역할(서버 `ContactRole` 선언 순서 — 화면·본문 모두 이 순서, D-GOV-040 ⑥⑦). */
export const CONTACT_ROLES = ['PRIMARY', 'CONTRACT', 'SETTLEMENT', 'TECHNICAL', 'SECURITY'] as const
export const CONTACT_ROLE_LABELS: Readonly<Record<string, string>> = {
  PRIMARY: '주 담당자', CONTRACT: '계약', SETTLEMENT: '정산', TECHNICAL: '기술', SECURITY: '보안',
}

/** 역할 목록 → 정규 순서 표시('주 담당자·정산'). 모르는 이름은 원 코드 그대로(서버 모양 검사를 통과한 값만 온다). */
export function contactRolesText(roles: readonly string[]): string {
  const order = (r: string) => { const i = (CONTACT_ROLES as readonly string[]).indexOf(r); return i < 0 ? CONTACT_ROLES.length : i }
  return [...roles].sort((a, b) => order(a) - order(b)).map((r) => CONTACT_ROLE_LABELS[r] ?? r).join('·')
}

/** 새 업무 담당자 입력 행: 첫 행은 주 담당자, 추가 행은 역할 없음(직접 고른다 — 비우면 ROLE_REQUIRED). */
const newContact = (roles: string[]): ContactForm => ({ name: '', email: '', phoneNumber: '', primary: roles.includes('PRIMARY'), roles })
export const NEW_CONTACT_ROW = (): ContactForm => newContact([])

/**
 * 내부 담당자 표시(ADMIN 투영 — 계정 키 없음, §4.3·§4.7): 운영자 표시명 / 'Demo seed' / '시스템(이관)' / '확인 불가'. 운영자가 비활성·OPERATOR 역할 없음이면 그 상태를 덧붙인다
 * (영업 담당자는 재지정 필요 — BR-BIZ-421: 자동 해제하지 않고 표시만).
 */
export function internalManagerText(view: InternalManagerView | null | undefined, role: 'registrant' | 'salesManager'): string {
  if (!view) return '미지정'
  if (view.kind === 'DEMO_SEED') return 'Demo seed'
  if (view.kind === 'SYSTEM') return '시스템(이관)'
  if (view.kind === 'UNKNOWN' || view.name === null) return '확인 불가'
  if (view.active === false) return `${view.name} (비활성${role === 'salesManager' ? ' — 재지정 필요' : ''})`
  if (role === 'salesManager' && view.operator === false) return `${view.name} (운영자 역할 없음 — 재지정 필요)`
  return view.name
}

/** 진위확인(TC-21): 이번 범위는 `NOT_CHECKED`만 — 항상 "미검증". 다른 값이 오면 꾸미지 않고 원래 code(성공 위조 없음). */
export const verificationLabel = (code: string) => (code === 'NOT_CHECKED' ? '미검증' : code)
export const labelIn = (labels: Readonly<Record<string, string>>, code: string | null | undefined, empty = '미입력') => (code ? labels[code] ?? code : empty)

/** 429 문구(BIZ-3 리뷰 4 — L-14): 한도 숫자는 Demo 설정 값(운영값 아님). */
export const BUSINESS_READ_RATE_LIMITED = '사업자 조회가 너무 잦습니다. 잠시 후 다시 시도하세요(사업자 조회 30회/분 — 목록·상세·이력·번호 조회 합산, Demo 값·운영값 아님).'
export const BRN_RATE_LIMITED =
  '번호 조회가 너무 잦습니다. 잠시 후 다시 시도하세요(사업자등록번호 10회/분 — 번호 조회·가맹점 번호 조회·사업자 등록 합산, 번호 조회는 사업자 조회 30회/분에도 포함 · Demo 값·운영값 아님).'
export const COMMAND_RATE_LIMITED =
  '저장 요청이 너무 잦습니다. 잠시 후 다시 시도하세요(사업자 저장 20회/분, 사업자 등록은 사업자등록번호 10회/분도 함께 — Demo 값·운영값 아님).'

// ── 입력 폼 ─────────────────────────────────────────────────────────────

export interface AddressForm { postalCode: string; baseAddress: string; detailAddress: string }
export interface RepresentativeForm { name: string; type: string }
/** 업무 담당자 입력(BIZ-KYC-CONTACT-001 S2): [roles] = 고른 역할(정규 순서), [primary] = 파생(roles ∋ PRIMARY — 본문 호환 key). */
export interface ContactForm { name: string; email: string; phoneNumber: string; primary: boolean; roles: string[] }

/** 화면 입력 상태(문자열 — 빈 문자열 = 미입력). 번호(사업자등록번호)는 여기 두지 않는다(평문은 화면 자체 상태 — §8.3). 전화·법인번호는 숫자만(하이픈은 표시만). */
export interface BusinessForm {
  businessType: string
  displayName: string
  corporateRegistrationNumber: string
  openingDate: string
  englishName: string
  phoneNumber: string
  email: string
  businessTypes: string[]
  businessItems: string[]
  registeredAddress: AddressForm
  actualDifferent: boolean
  actualAddress: AddressForm
  representatives: RepresentativeForm[]
  contacts: ContactForm[]
}

const NO_ADDRESS: AddressForm = Object.freeze({ postalCode: '', baseAddress: '', detailAddress: '' }) as AddressForm

export const EMPTY_FORM: BusinessForm = Object.freeze({
  businessType: '',
  displayName: '',
  corporateRegistrationNumber: '',
  openingDate: '',
  englishName: '',
  phoneNumber: '',
  email: '',
  businessTypes: [''],
  businessItems: [''],
  registeredAddress: NO_ADDRESS,
  actualDifferent: false,
  actualAddress: NO_ADDRESS,
  representatives: [{ name: '', type: 'SOLE' }],
  contacts: [{ name: '', email: '', phoneNumber: '', primary: true, roles: ['PRIMARY'] }],
}) as BusinessForm

/** 상세 → 수정 폼(현재 값 그대로). */
export function formOf(detail: BusinessDetail): BusinessForm {
  const reg = detail.registration
  const address = (type: string): AddressForm | undefined => {
    const found = detail.addresses.find((a) => a.addressType === type)
    return found && { postalCode: found.postalCode, baseAddress: found.baseAddress, detailAddress: found.detailAddress ?? '' }
  }
  const actual = address('ACTUAL')
  const names = (type: string) => detail.categories.filter((c) => c.categoryType === type).map((c) => c.name)
  return {
    businessType: detail.business.businessType ?? '',
    displayName: detail.business.businessName,
    corporateRegistrationNumber: reg.corporateRegistrationNumber ?? '',
    openingDate: reg.openingDate ?? '',
    englishName: reg.englishName ?? '',
    phoneNumber: reg.phoneNumber ?? '',
    email: reg.email ?? '',
    businessTypes: withBlank(names('BUSINESS_TYPE')),
    businessItems: withBlank(names('BUSINESS_ITEM')),
    registeredAddress: address('REGISTERED') ?? NO_ADDRESS,
    actualDifferent: actual !== undefined,
    actualAddress: actual ?? NO_ADDRESS,
    representatives: detail.representatives.length > 0 ? detail.representatives.map((r) => ({ name: r.name, type: r.representativeType })) : [{ name: '', type: 'SOLE' }],
    contacts: detail.contacts.length > 0
      ? detail.contacts.map((c) => ({ name: c.name, email: c.email, phoneNumber: c.phoneNumber, primary: c.primary, roles: [...(c.roles ?? (c.primary ? ['PRIMARY'] : []))] }))
      : [{ name: '', email: '', phoneNumber: '', primary: true, roles: ['PRIMARY'] }],
  }
}

const withBlank = (values: string[]) => (values.length > 0 ? values : [''])
const blankAddress = (a: AddressForm) => a.postalCode === '' && a.baseAddress === '' && a.detailAddress === ''

/** 빈 행 지우기(보내기 전 — 서버로 가는 목록 색인과 화면 행 색인을 같게 둔다, 필드 오류 path 매핑). 대표자 행은 이름이 비면 빈 행(유형은 기본값이 있다). */
export function compactForm(form: BusinessForm): BusinessForm {
  return {
    ...form,
    businessTypes: form.businessTypes.filter((n) => n !== ''),
    businessItems: form.businessItems.filter((n) => n !== ''),
    representatives: form.representatives.filter((r) => r.name !== ''),
    contacts: form.contacts.filter((c) => c.name !== '' || c.email !== '' || c.phoneNumber !== ''),
  }
}

/**
 * 보낸 뒤 화면에 둘 폼: [compactForm] 결과에서 비어 버린 목록에만 빈 입력 행 하나를 **끝에** 다시 둔다(입력 칸이 사라지지 않게 — 보낸 행의 색인은 그대로라 필드 오류 path 매핑 불변).
 */
export function withInputRows(form: BusinessForm): BusinessForm {
  return {
    ...form,
    businessTypes: form.businessTypes.length > 0 ? form.businessTypes : [''],
    businessItems: form.businessItems.length > 0 ? form.businessItems : [''],
    representatives: form.representatives.length > 0 ? form.representatives : [{ name: '', type: 'SOLE' }],
    contacts: form.contacts.length > 0 ? form.contacts : [{ name: '', email: '', phoneNumber: '', primary: true, roles: ['PRIMARY'] }],
  }
}

/** 폼 → 명령 내용(모든 key·선택 null·countryCode "KR"). [form]은 [compactForm] 결과. 법인등록번호는 법인일 때만(개인이면 null — 칸도 숨긴다). */
export function contentOf(form: BusinessForm): BusinessProfileContent {
  const orNull = (value: string) => (value === '' ? null : value)
  const addresses: BusinessProfileContent['addresses'] = []
  if (!blankAddress(form.registeredAddress)) addresses.push({ addressType: 'REGISTERED', ...addressContent(form.registeredAddress) })
  if (form.actualDifferent && !blankAddress(form.actualAddress)) addresses.push({ addressType: 'ACTUAL', ...addressContent(form.actualAddress) })
  return {
    businessType: form.businessType,
    displayName: form.displayName,
    registration: {
      corporateRegistrationNumber: form.businessType === 'CORPORATION' ? orNull(form.corporateRegistrationNumber) : null,
      openingDate: orNull(form.openingDate),
      countryCode: 'KR',
      englishName: orNull(form.englishName),
      phoneNumber: orNull(form.phoneNumber),
      email: orNull(form.email),
    },
    representatives: form.representatives.map((r) => ({ name: r.name, representativeType: r.type })),
    // E-4: 업태 → 종목 순서(유형 안 순서만 저장된다).
    categories: [
      ...form.businessTypes.map((name) => ({ categoryType: 'BUSINESS_TYPE', name })),
      ...form.businessItems.map((name) => ({ categoryType: 'BUSINESS_ITEM', name })),
    ],
    addresses,
    // BIZ-KYC-CONTACT-001 S2(§6.2): 새 화면은 역할을 늘 보낸다(정규 순서) — primary는 roles ∋ PRIMARY와 같게(서버 구조 규칙).
    contacts: form.contacts.map((c) => {
      const roles = CONTACT_ROLES.filter((r) => c.roles.includes(r))
      return { name: c.name, email: c.email, phoneNumber: c.phoneNumber, primary: roles.includes('PRIMARY'), roles }
    }),
  }
}

const addressContent = (a: AddressForm) => ({ postalCode: a.postalCode, baseAddress: a.baseAddress, detailAddress: a.detailAddress === '' ? null : a.detailAddress })

/** 상세 → 저장된 내용(변경 감지의 "이전" 값). */
export function contentOfDetail(detail: BusinessDetail): BusinessProfileContent {
  return {
    businessType: detail.business.businessType ?? '',
    displayName: detail.business.businessName,
    registration: { ...detail.registration, countryCode: 'KR' },
    representatives: detail.representatives.map((r) => ({ ...r })),
    categories: detail.categories.map((c) => ({ ...c })),
    addresses: detail.addresses.map((a) => ({ ...a })),
    contacts: detail.contacts.map((c) => ({ name: c.name, email: c.email, phoneNumber: c.phoneNumber, primary: c.primary, roles: CONTACT_ROLES.filter((r) => (c.roles ?? (c.primary ? ['PRIMARY'] : [])).includes(r)) })),
  }
}

// ── 형식·필수 규칙(복제 — §4.2·§4.3) ───────────────────────────────────

/** 짝 없는 서로게이트(UTF-16 code unit 단위 — ES2022 lib에는 isWellFormed가 없다). */
const LONE_SURROGATE = /[\uD800-\uDBFF](?![\uDC00-\uDFFF])|(?<![\uD800-\uDBFF])[\uDC00-\uDFFF]/

/** 공통 문자 규칙(§4.2): 앞뒤 공백·제어문자·짝 없는 서로게이트 거절, code point 길이 상한. */
function textError(value: string, max: number): string | null {
  if (value === '') return 'REQUIRED'
  if (/^\s|\s$/u.test(value) || /\p{Cc}/u.test(value) || LONE_SURROGATE.test(value)) return 'FORMAT'
  return [...value].length > max ? 'TOO_LONG' : null
}

/**
 * 카드번호 패턴(SEC-BIZ-001 M-1 — BR-BIZ-305, D-FLOW-007 ①): 서버 정본 `OperatorCancelInputRules.containsCardNumber`와 같은 규칙(십진 숫자 13~19자리, 숫자 사이 공백·하이픈
 * 1개 허용, Luhn 없음 — `ReacquisitionRequest`와 같은 식). 화면은 즉시 안내만 하고 판정 권위는 서버(ADMIN 400·MASTER Domain)다.
 */
const CARD_NUMBER = /(?<!\p{Nd})(?:\p{Nd}[ -]?){12,18}\p{Nd}(?!\p{Nd})/u

/** '사유 및 비고'(§4.2 `BusinessChangeReason` — 1~200 code point, 같은 문자 규칙·줄바꿈 불가, 문자 규칙 뒤 카드번호 패턴 거부 — BR-BIZ-305). */
export const reasonError = (value: string) => textError(value, 200) ?? (CARD_NUMBER.test(value) ? 'CARD_NUMBER_PATTERN' : null)

/** 근거 참조 문법(BIZ-CRIT-APPROVAL-001 §3.5 — 서버 BR-BIZ-232와 같은 식: ASCII 영문·숫자·`. _ : # / -` 1~128자). */
const EVIDENCE_REF = /^[A-Za-z0-9._:#/-]{1,128}$/

/**
 * '근거 참조'(§3.5 — 2인 경로 필수, 이력 없는 임시저장 1인 경로 선택): 비었으면 [required]일 때만 REQUIRED, 카드번호 모양(BR-BIZ-305 — 문법 검사보다 먼저, 서버와 같은 code),
 * 문법 위반 FORMAT. 화면 안내일 뿐 — 서버(ADMIN 400·MASTER)가 다시 검사한다.
 */
export function evidenceError(value: string, required: boolean): string | null {
  if (value === '') return required ? 'REQUIRED' : null
  if (CARD_NUMBER.test(value)) return 'CARD_NUMBER_PATTERN'
  return EVIDENCE_REF.test(value) ? null : 'FORMAT'
}

const DIGITS = (n: string) => new RegExp(`^[0-9]{${n}}$`)
const CORPORATE_NUMBER = DIGITS('13')
const POSTAL_CODE = DIGITS('5')
const PHONE = /^[01][0-9]{7,11}$/
const EMAIL = /^[A-Za-z0-9._%+-]{1,64}@([A-Za-z0-9-]{1,63}\.)+[A-Za-z0-9-]{2,63}$/
const ENGLISH = /^[\x20-\x7E]+$/
const ISO_DATE = /^([0-9]{4})-([0-9]{2})-([0-9]{2})$/

/** 실재 달력 날짜(§4.2 C-21 — 범위 규칙 없음). */
export function isCalendarDate(value: string): boolean {
  const m = ISO_DATE.exec(value)
  if (!m) return false
  const [y, mo, d] = [Number(m[1]), Number(m[2]), Number(m[3])]
  const date = new Date(Date.UTC(y, mo - 1, d))
  return date.getUTCFullYear() === y && date.getUTCMonth() === mo - 1 && date.getUTCDate() === d
}

const formatOrNull = (ok: boolean) => (ok ? null : 'FORMAT')
const emailError = (value: string) => (value.length < 3 || value.length > 254 ? 'FORMAT' : formatOrNull(EMAIL.test(value)))
const englishError = (value: string) => (value.length > 100 ? 'TOO_LONG' : formatOrNull(ENGLISH.test(value) && value === value.trim()))

/**
 * 즉시 안내용 검사(§4.2·§4.3 복제 — 서버가 권위): [form]은 [compactForm] 결과, [registrationNumber]는 생성일 때만(수정·등록 완료는 null — 번호 칸 없음).
 * [target] DRAFT = 공통 규칙 + 최소(구분·번호·상호, D-BIZ-002), REGISTERED = 필수 전부. 형식 위반이 있으면 형식 오류만(E-10 ① — 서버와 같은 순서).
 */
export function validateForm(form: BusinessForm, registrationNumber: string | null, target: 'DRAFT' | 'REGISTERED'): FieldError[] {
  const errors: FieldError[] = []
  const add = (path: string, code: string | null) => {
    if (code) errors.push({ path, code })
  }
  const optional = (path: string, value: string, check: (v: string) => string | null) => {
    if (value !== '') add(path, check(value))
  }
  if (form.businessType === '') add('businessType', 'REQUIRED')
  // BIZ-GUIDE-ALIGN-001 §3.2(D-GOV-030 ⑩ P-3): 생성 번호는 새 입력 — 형식 + 검증번호(불일치도 FORMAT, 문구는 화면이 고른다 — BR-BIZ-441).
  if (registrationNumber !== null) add('registrationNumber', registrationNumber === '' ? 'REQUIRED' : formatOrNull(isNewRegistrationNumber(registrationNumber)))
  add('displayName', textError(form.displayName, 100))
  if (form.businessType === 'CORPORATION') optional('registration.corporateRegistrationNumber', form.corporateRegistrationNumber, (v) => formatOrNull(CORPORATE_NUMBER.test(v)))
  optional('registration.openingDate', form.openingDate, (v) => formatOrNull(isCalendarDate(v)))
  optional('registration.englishName', form.englishName, englishError)
  optional('registration.phoneNumber', form.phoneNumber, (v) => formatOrNull(PHONE.test(v)))
  optional('registration.email', form.email, emailError)
  form.representatives.forEach((r, i) => {
    add(`representatives[${i}].name`, textError(r.name, 50))
    if (!REPRESENTATIVE_TYPE_LABELS[r.type]) add(`representatives[${i}].type`, 'REQUIRED')
  })
  const categories = [...form.businessTypes, ...form.businessItems]
  categories.forEach((name, i) => add(`categories[${i}].name`, textError(name, 50)))
  const addresses = contentOf(form).addresses
  addresses.forEach((a, i) => {
    add(`addresses[${i}].postalCode`, a.postalCode === '' ? 'REQUIRED' : formatOrNull(POSTAL_CODE.test(a.postalCode)))
    add(`addresses[${i}].baseAddress`, textError(a.baseAddress, 200))
    if (a.detailAddress !== null) add(`addresses[${i}].detailAddress`, textError(a.detailAddress, 200))
  })
  form.contacts.forEach((c, i) => {
    add(`contacts[${i}].name`, textError(c.name, 50))
    add(`contacts[${i}].email`, c.email === '' ? 'REQUIRED' : emailError(c.email))
    add(`contacts[${i}].phoneNumber`, c.phoneNumber === '' ? 'REQUIRED' : formatOrNull(PHONE.test(c.phoneNumber)))
  })
  if (errors.some((e) => e.code !== 'REQUIRED' || e.path.includes('['))) return sorted(errors)

  // Aggregate 규칙(§4.3) — 상한(C-19)은 화면 행 추가 버튼이 막는다.
  if (form.representatives.length > 1 && form.representatives.some((r) => r.type === 'SOLE')) add('representatives', 'SOLE_WITH_OTHERS')
  const seen = new Set<string>()
  categories.forEach((name, i) => {
    const key = `${i < form.businessTypes.length ? 'T' : 'I'}:${name}`
    if (seen.has(key)) add(`categories[${i}].name`, 'DUPLICATE')
    seen.add(key)
  })
  const [registered, actual] = [addresses.find((a) => a.addressType === 'REGISTERED'), addresses.find((a) => a.addressType === 'ACTUAL')]
  if (registered && actual && registered.postalCode === actual.postalCode && registered.baseAddress === actual.baseAddress && registered.detailAddress === actual.detailAddress) {
    add('addresses', 'ACTUAL_SAME_AS_REGISTERED')
  }
  // BIZ-KYC-CONTACT-001 S2(§4.2 — 서버 복제, BR-BIZ-490): 업무 담당자 5명까지, 담당자마다 역할 1개 이상, 같은 사람(이름·이메일·전화) 두 행 중복. 주 담당자 여러 명 허용.
  if (form.contacts.length > MAX_CONTACTS) add('contacts', 'TOO_MANY')
  form.contacts.forEach((c, i) => {
    if (c.roles.length === 0) add(`contacts[${i}].roles`, 'ROLE_REQUIRED')
    if (form.contacts.slice(0, i).some((o) => o.name === c.name && o.email === c.email && o.phoneNumber === c.phoneNumber)) add(`contacts[${i}].name`, 'DUPLICATE')
  })
  if (target === 'REGISTERED') {
    // 사업체 전화는 선택(D-GOV-040 ① — 옛 REQUIRED 삭제).
    if (form.openingDate === '') add('registration.openingDate', 'REQUIRED')
    if (form.businessType === 'CORPORATION' && form.corporateRegistrationNumber === '') add('registration.corporateRegistrationNumber', 'REQUIRED')
    if (!registered) add('addresses', 'REQUIRED')
    if (form.representatives.length === 0) add('representatives', 'REQUIRED')
    if (form.businessTypes.length === 0 || form.businessItems.length === 0) add('categories', 'BUSINESS_TYPE_ITEM_REQUIRED')
    // BR-BIZ-472(D-GOV-040 ⑧): 주 담당자 1명 이상.
    if (!form.contacts.some((c) => c.roles.includes('PRIMARY'))) add('contacts', 'PRIMARY_CONTACT_REQUIRED')
  }
  return sorted(errors)
}

const sorted = (errors: FieldError[]) => [...errors].sort((a, b) => (a.path === b.path ? a.code.localeCompare(b.code) : a.path < b.path ? -1 : 1))

// ── 필드 오류 → 화면 칸 ─────────────────────────────────────────────────

/**
 * 서버·화면 path(§4.6) → 화면 칸 key. 목록 색인은 보낸 목록 기준이라 화면 행으로 옮긴다:
 * `categories[i]` → 업태 행 i 또는 종목 행 i − 업태 수, `addresses[i]` → 보낸 주소 순서(사업장 → 실사업장). [form]은 보낸 폼([compactForm] 결과).
 * 칸 key 예: `displayName`·`registration.phoneNumber`·`representatives[1].name`·`businessItems[0]`·`registeredAddress.postalCode`·`categories`(목록 전체).
 */
export function fieldKeyOf(path: string, form: BusinessForm): string {
  const category = /^categories\[([0-9]+)\]\.(type|name)$/.exec(path)
  if (category) {
    const i = Number(category[1])
    return i < form.businessTypes.length ? `businessTypes[${i}]` : `businessItems[${i - form.businessTypes.length}]`
  }
  const address = /^addresses\[([0-9]+)\]\.(type|postalCode|baseAddress|detailAddress)$/.exec(path)
  if (address) {
    const sent = contentOf(form).addresses[Number(address[1])]
    const prefix = sent?.addressType === 'ACTUAL' ? 'actualAddress' : 'registeredAddress'
    return address[2] === 'type' ? 'addresses' : `${prefix}.${address[2]}`
  }
  return path
}

export function fieldErrorMap(errors: readonly FieldError[], form: BusinessForm): Readonly<Record<string, string>> {
  const map: Record<string, string> = {}
  for (const e of errors) {
    const key = fieldKeyOf(e.path, form)
    if (!(key in map)) map[key] = e.code
  }
  return map
}

const FIELD_ERROR_MESSAGES: Readonly<Record<string, string>> = {
  REQUIRED: '필수 입력입니다.',
  FORMAT: '형식이 올바르지 않습니다.',
  TOO_LONG: '허용 길이를 넘었습니다.',
  TOO_MANY: '개수 상한을 넘었습니다(대표자 5·업태 10·종목 10·주소 유형별 1·업무 담당자 5).',
  DUPLICATE: '같은 이름이 이미 있습니다.',
  NOT_ALLOWED: '이 사업체 구분에서는 입력할 수 없습니다.',
  SOLE_WITH_OTHERS: '단독 대표는 대표자가 1명일 때만 고를 수 있습니다(2명 이상이면 공동·각자).',
  // BIZ-KYC-CONTACT-001 S2: 옛 B4 code(PRIMARY_REQUIRED·PRIMARY_MULTIPLE)는 서버가 더 내지 않는다 — 옛 응답이 오면 다시 불러오기 안내.
  PRIMARY_REQUIRED: '업무 담당자 정보가 저장 규칙과 맞지 않습니다. 화면을 다시 불러온 뒤 다시 저장하세요.',
  PRIMARY_MULTIPLE: '업무 담당자 정보가 저장 규칙과 맞지 않습니다. 화면을 다시 불러온 뒤 다시 저장하세요.',
  PRIMARY_CONTACT_REQUIRED: '등록 완료에는 주 담당자 1명 이상이 필요합니다. 담당자의 역할에서 \'주 담당자\'를 고르세요.',
  ROLE_REQUIRED: '역할을 1개 이상 고르세요.',
  ACTUAL_SAME_AS_REGISTERED: '실사업장 주소가 사업장 주소와 같습니다(다를 때만 입력하세요).',
  BUSINESS_TYPE_ITEM_REQUIRED: '업태와 종목을 각각 1개 이상 입력하세요.',
  CARD_NUMBER_PATTERN: '카드 번호처럼 보이는 13~19자리 숫자가 있어 저장할 수 없습니다. 카드 번호는 적지 말고, 다른 번호라면 숫자 묶음 사이에 구분 기호를 더 넣어 주세요.',
}

/** 칸별 형식 안내(FORMAT일 때 무엇이 맞는 형식인지). */
const FORMAT_HINTS: Readonly<Record<string, string>> = {
  evidenceRef: '근거 참조는 영문·숫자와 . _ : # / - 기호만, 128자 이하로 입력하세요(예: BIZ-DOC/2026-0001#p1).',
  registrationNumber: '사업자등록번호는 숫자 10자리입니다.',
  'registration.corporateRegistrationNumber': '법인등록번호는 숫자 13자리입니다.',
  'registration.openingDate': '실제 날짜(YYYY-MM-DD)를 입력하세요.',
  'registration.englishName': '영문·숫자·기호(ASCII)만, 앞뒤 공백 없이 입력하세요.',
  'registration.phoneNumber': '전화번호는 숫자 8~12자리(0 또는 1로 시작)입니다.',
  'registration.email': '이메일 형식(예: name@example.com)이 아닙니다.',
  postalCode: '우편번호는 숫자 5자리입니다.',
  phoneNumber: '전화번호는 숫자 8~12자리(0 또는 1로 시작)입니다.',
  email: '이메일 형식(예: name@example.com)이 아닙니다.',
}

export function fieldErrorMessage(key: string, code: string): string {
  // BIZ-KYC-CONTACT-001 S2(BR-BIZ-490): 업무 담당자 중복 = 같은 이름·이메일·전화.
  if (code === 'DUPLICATE' && /^contacts\[[0-9]+\]\.name$/.test(key)) return '같은 담당자(이름·이메일·전화)가 이미 있습니다.'
  // ADMIN-BIZ-UI-FB-001 B4(§4.5·§4.6): 영업 담당자 칸 — 필수(새 등록 완료), 고른 사람 지정 불가(목록 만료·비활성·운영자 역할 없음).
  if (key === 'salesManager' && code === 'REQUIRED') return '영업 담당자를 고르세요(새 등록 완료 시 필수).'
  if (key === 'salesManager' && code === 'NOT_ALLOWED') return '고른 영업 담당자를 지정할 수 없습니다(목록이 만료됐거나 비활성·운영자 역할 없음). 목록을 다시 불러와 고르세요.'
  if (code === 'FORMAT') {
    const hint = FORMAT_HINTS[key] ?? FORMAT_HINTS[key.slice(key.lastIndexOf('.') + 1)]
    if (hint) return hint
    return '형식이 올바르지 않습니다(앞뒤 공백·제어 문자 불가).'
  }
  if (code === 'TOO_LONG') {
    if (key === 'reason') return '200자 이하로 입력하세요.'
    if (key === 'displayName' || key === 'registration.englishName') return '100자 이하로 입력하세요.'
    if (key.endsWith('Address') || key.includes('Address.')) return '200자 이하로 입력하세요.'
    return '50자 이하로 입력하세요.'
  }
  return FIELD_ERROR_MESSAGES[code] ?? '입력을 확인하세요.'
}

// ── 중요정보 변경 감지(§4.5 — r-6) ─────────────────────────────────────

/**
 * 이 변경이 중요정보 변경인지(사유 필수 — POL-004, §4.5 표 그대로). 서버 `BusinessProfileChange`와 같은 규칙:
 * 상호 변경, 사업체 구분 변경(migration 행의 NULL → 첫 값 제외), 개업일·법인등록번호의 기존 값 변경·삭제(첫 입력 제외),
 * 대표자 — REGISTERED는 현재 대표자 목록의 모든 변경(추가·종료·유형·순서, M-2), DRAFT는 기존 행 종료가 있을 때만(0명 → 첫 입력·유지 + 추가는 일반).
 * 하위 행 동일성 = 내용 + 순서(M-4). 업태·종목·주소·연락처·담당자·영문 상호는 일반.
 */
export function importantChange(beforeStatus: BusinessRegistrationStatus, beforeType: string | null, before: BusinessProfileContent, after: BusinessProfileContent): boolean {
  if (before.displayName !== after.displayName) return true
  if (beforeType !== null && beforeType !== after.businessType) return true
  const changedOrRemoved = (b: string | null, a: string | null) => b !== null && b !== a
  if (changedOrRemoved(before.registration.openingDate, after.registration.openingDate)) return true
  if (changedOrRemoved(before.registration.corporateRegistrationNumber, after.registration.corporateRegistrationNumber)) return true
  const b = before.representatives
  const a = after.representatives
  const kept = (i: number) => a[i] !== undefined && a[i]!.name === b[i]!.name && a[i]!.representativeType === b[i]!.representativeType
  if (beforeStatus === 'REGISTERED') return b.length !== a.length || b.some((_, i) => !kept(i))
  return b.some((_, i) => !kept(i))
}

/**
 * BIZ-CRIT-APPROVAL-001 §3.6(정정 대상 — 서버 `subjectCorrection` 파생값과 같은 규칙): 기존 값이 있는 사업체 구분의 변경, 기존 법인등록번호의 변경·삭제. 첫 입력은 정정이 아니다.
 */
export function subjectCorrectionChange(beforeType: string | null, before: BusinessProfileContent, after: BusinessProfileContent): boolean {
  if (beforeType !== null && beforeType !== after.businessType) return true
  const corp = before.registration.corporateRegistrationNumber
  return corp !== null && corp !== after.registration.corporateRegistrationNumber
}

/**
 * 중요정보 변경 인원(§1.1·§5.3 화면 판정 — 비권위): 상세 advisory `criticalChangeMode`가 있으면 그 값, 없으면(섹션을 못 읽음·옛 문서) 등록 완료 = APPROVAL, 그 밖 = SINGLE
 * (이력 있는 임시저장의 2인 칸은 서버가 `BUSINESS_CRITICAL_CHANGE_APPROVAL_REQUIRED`로 알려 준다 — 화면은 승인 요청 전환을 안내).
 */
export function changeModeOf(detail: BusinessDetail): 'SINGLE' | 'APPROVAL' {
  return detail.criticalChangeMode ?? (detail.business.registrationStatus === 'REGISTERED' ? 'APPROVAL' : 'SINGLE')
}

// ── 표시 ────────────────────────────────────────────────────────────────

/** 전화 표시용 하이픈(보내는 값은 숫자만 — §8.3): 02 지역번호, 8자리 대표번호(15xx·16xx·18xx), 그 밖 3-3/4-4. */
export function formatPhone(digits: string): string {
  if (digits.startsWith('02')) {
    if (digits.length <= 2) return digits
    if (digits.length <= 5) return `02-${digits.slice(2)}`
    const middle = digits.length >= 10 ? 4 : 3
    return `02-${digits.slice(2, 2 + middle)}-${digits.slice(2 + middle)}`
  }
  if (digits.length === 8 && digits.startsWith('1')) return `${digits.slice(0, 4)}-${digits.slice(4)}`
  if (digits.length <= 3) return digits
  if (digits.length <= 6) return `${digits.slice(0, 3)}-${digits.slice(3)}`
  const middle = digits.length >= 11 ? 4 : 3
  return `${digits.slice(0, 3)}-${digits.slice(3, 3 + middle)}-${digits.slice(3 + middle)}`
}

/** 법인등록번호 표시 `000000-0000000`(보내는 값은 숫자만). */
export const formatCorporateNumber = (digits: string) => (digits.length <= 6 ? digits : `${digits.slice(0, 6)}-${digits.slice(6)}`)

/** 목록 대표자 표시: ADMIN 투영 이름(원문 또는 가린 값 — ADMIN-BIZ-UI-FB-001 B3) + "외 N명"(§8.2). */
export function representativeSummary(name: string | null, count: number): string {
  if (name === null || count === 0) return '미입력'
  return count > 1 ? `${name} 외 ${count - 1}명` : name
}

// ── 변경 항목 표시(이력·승인 상세 공용) ─────────────────────────────────

/** 이력 행 하나의 표시(저장 시점 마스킹 값 그대로 — §9). */
function rowText(field: string, row: Record<string, unknown>): string {
  const text = (k: string) => (typeof row[k] === 'string' || typeof row[k] === 'number' ? String(row[k]) : '')
  if (field === 'representatives') return `${text('name')}(${labelIn(REPRESENTATIVE_TYPE_LABELS, text('type'))})`
  if (field === 'categories') return `${labelIn(CATEGORY_TYPE_LABELS, text('type'))} ${text('name')}`
  if (field === 'addresses') return `${labelIn(ADDRESS_TYPE_LABELS, text('type'))} ${text('postalCode')} ${text('baseAddress')}${text('detailAddress') ? ` ${text('detailAddress')}` : ''}`
  // BIZ-KYC-CONTACT-001 S2(§6.8): 역할 문자열(`PRIMARY,SETTLEMENT` — 기본값 {PRIMARY}이면 키 없음, 옛 이력은 primary만).
  if (field === 'contacts') {
    const roles = typeof row.roles === 'string' ? row.roles.split(',') : row.primary === true ? ['PRIMARY'] : []
    return `${text('name')} ${text('email')} ${text('phoneNumber')}${roles.length > 0 ? ` (${contactRolesText(roles)})` : ''}`
  }
  return Object.values(row).map(String).join(' ')
}

function valueText(field: string, value: unknown): string {
  if (value === null || value === undefined) return '없음'
  // ADMIN-BIZ-UI-FB-001 B4(§4.8): 영업 담당자 이력 값 = ADMIN 투영 `{kind, name, active}`(계정 키 없음).
  if (field === 'salesManager') {
    // 리뷰 MINOR-1: 투영되지 않은 값(문자열 — 계정 참조일 수 있다)은 그리지 않는다('확인 불가').
    if (typeof value !== 'object') return '확인 불가'
    const v = value as Partial<InternalManagerView>
    return internalManagerText({ kind: v.kind ?? 'UNKNOWN', name: v.name ?? null, active: v.active ?? null, operator: null }, 'registrant')
  }
  const s = String(value)
  if (field === 'registrationStatus') return labelIn(REGISTRATION_STATUS_LABELS, s)
  if (field === 'businessType') return labelIn(BUSINESS_TYPE_LABELS, s)
  return s
}

/** 이력·승인 상세의 바뀐 항목 한 줄(S4 재리뷰 R-3 — 사업자 상세 변경 이력과 승인함 상세가 같이 쓴다, 저장 마스킹 값 그대로). */
export function changeText(change: BusinessHistoryChange): string {
  const label = HISTORY_FIELD_LABELS[change.field] ?? change.field
  if (change.ended !== undefined || change.added !== undefined) {
    const parts: string[] = []
    if (change.ended && change.ended.length > 0) parts.push(`종료 ${change.ended.map((r) => rowText(change.field, r)).join(', ')}`)
    if (change.added && change.added.length > 0) parts.push(`추가 ${change.added.map((r) => rowText(change.field, r)).join(', ')}`)
    return `${label}: ${parts.join(' / ')}`
  }
  if (!('before' in change)) return `${label}: ${valueText(change.field, change.after)}`
  return `${label}: ${valueText(change.field, change.before)} → ${valueText(change.field, change.after)}`
}

/** 변경 표 한 행(ADMIN-BIZ-UI-FB-001 ⑨ — 승인 상세 '항목 | 변경 전 | 변경 후'). 값은 저장 마스킹 값 그대로(BR-BIZ-043), 이전 값이 없는 첫 입력은 '—'. */
export interface ChangeCells { field: string; label: string; before: string; after: string }

/**
 * [changeText]와 같은 값으로 전·후 칸을 나눈다: 목록 항목(대표자·업태·종목·주소·담당자)은 종료 행을 변경 전, 추가 행을 변경 후에(없으면 '—'),
 * 단일 값은 before → after(before key가 없으면 '—').
 */
export function changeCells(change: BusinessHistoryChange): ChangeCells {
  const label = HISTORY_FIELD_LABELS[change.field] ?? change.field
  const NONE = '—'
  if (change.ended !== undefined || change.added !== undefined) {
    const rows = (list: Record<string, unknown>[] | undefined) => (list && list.length > 0 ? list.map((r) => rowText(change.field, r)).join(', ') : NONE)
    return { field: change.field, label, before: rows(change.ended), after: rows(change.added) }
  }
  return { field: change.field, label, before: 'before' in change ? valueText(change.field, change.before) : NONE, after: valueText(change.field, change.after) }
}

// ── 고친 칸의 오류 지우기(ADMIN-BIZ-UI-FB-001 ⑥) ───────────────────────

const SCALAR_ERROR_KEYS: readonly (readonly [keyof BusinessForm, string])[] = [
  ['businessType', 'businessType'], ['displayName', 'displayName'], ['corporateRegistrationNumber', 'registration.corporateRegistrationNumber'],
  ['openingDate', 'registration.openingDate'], ['englishName', 'registration.englishName'], ['phoneNumber', 'registration.phoneNumber'], ['email', 'registration.email'],
]
const ADDRESS_FIELDS = ['postalCode', 'baseAddress', 'detailAddress'] as const

/**
 * 폼 [before] → [after]로 바뀐 칸의 오류 key(화면 칸 key — [fieldKeyOf])를 뺀 오류(⑥ — 사용자 Demo 검토 2026-11-29, 가역 화면 세부). 목록 행이 바뀌면 그 목록 전체 오류
 * (`categories`·`addresses`·`representatives`·`contacts`)도 뺀다. 바뀌지 않은 칸의 오류는 그대로(다음 저장 때 화면 검사가 다시 정한다 — 판정 권위는 서버).
 */
export function errorsAfterEdit(errors: Readonly<Record<string, string>>, before: BusinessForm, after: BusinessForm): Readonly<Record<string, string>> {
  const stale = new Set<string>()
  for (const [field, key] of SCALAR_ERROR_KEYS) if (before[field] !== after[field]) stale.add(key)
  for (const list of ['businessTypes', 'businessItems'] as const) {
    for (let i = 0; i < Math.max(before[list].length, after[list].length); i += 1) {
      if (before[list][i] !== after[list][i]) {
        stale.add(`${list}[${i}]`)
        stale.add('categories')
      }
    }
  }
  for (const prefix of ['registeredAddress', 'actualAddress'] as const) {
    for (const f of ADDRESS_FIELDS) {
      if (before[prefix][f] !== after[prefix][f] || (prefix === 'actualAddress' && before.actualDifferent !== after.actualDifferent)) {
        stale.add(`${prefix}.${f}`)
        stale.add('addresses')
      }
    }
  }
  if (before.actualDifferent !== after.actualDifferent) stale.add('addresses')
  const rows = <T extends object>(list: 'representatives' | 'contacts', b: readonly T[], a: readonly T[], keyOf: (field: string) => string | null) => {
    for (let i = 0; i < Math.max(b.length, a.length); i += 1) {
      const x = (b[i] ?? {}) as Record<string, unknown>
      const y = (a[i] ?? {}) as Record<string, unknown>
      for (const field of new Set([...Object.keys(x), ...Object.keys(y)])) {
        if (x[field] === y[field]) continue
        const key = keyOf(field)
        if (key) stale.add(`${list}[${i}].${key}`)
        stale.add(list)
      }
    }
  }
  rows('representatives', before.representatives, after.representatives, (f) => f)
  rows('contacts', before.contacts, after.contacts, (f) => (f === 'primary' ? null : f)) // roles → contacts[i].roles
  if (stale.size === 0) return errors
  return Object.fromEntries(Object.entries(errors).filter(([key]) => !stale.has(key)))
}
