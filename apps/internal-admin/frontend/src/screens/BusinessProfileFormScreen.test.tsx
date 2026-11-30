import { describe, expect, it, vi } from 'vitest'
import { render, screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { BusinessProfileFormScreen } from './BusinessProfileFormScreen'
import { ApiError } from '../api/client'
import type { BusinessDetail } from '../api/adminApi'
import { createScreenMemory } from '../lib/screenMemory'
import { domOccurrences } from '../test/domScan'
import { apiError, callsContaining, DEMO_SALES_MANAGER_REF, fakeApi, leakedCalls, storageIsEmpty } from '../test/fakeApi'
import {
  bizId, commandRejected, commandSucceeded, draftMinimalDetail, individualRegisteredDetail, jointRegisteredDetail, legacyDraftDetail, lookupItemOf,
} from '../test/businessFixtures'

/**
 * BUSINESS-PROFILE-001 §14 BIZ-4-2 — 사업자 등록·수정 폼(§8.3, 기존 BusinessRegistrationScreen 교체 — C-27).
 * 결정 고정: D-BIZ-005(등록 모드 "저장 후 변경할 수 없습니다" 안내·수정 모드 번호 읽기 전용), D-BIZ-003(중복 → 기존 상호·마스킹 번호·상세 보기),
 * §4.5 중요정보 변경 감지(r-6), BIZ-3 리뷰 2(모든 key·선택 null·countryCode KR·version·번호/상태 없음)·3(503 문구 구분), D-ADMIN-UI-004 ③(biz_ 화면 미표시).
 * 시험 값은 명시 Demo fixture(운영값 아님).
 */

// 부하 대응: 등록 완료 시험은 필수 칸을 모두 채운다 — 전체 게이트 부하에서 기본 5초를 넘지 않게 시간 상한만 20초(단언 불변).
const user = userEvent.setup({ delay: null })
const BRN = '7781234566'
const BIZ = bizId(1)
const region = (name: string) => screen.getByRole('region', { name })
const field = (label: string) => screen.getByLabelText(label)
const paste = async (label: string, value: string) => {
  const input = field(label)
  if ((input as HTMLInputElement).type === 'date') return user.type(input, value)
  await user.click(input)
  await user.paste(value)
}
const replace = async (label: string, value: string) => {
  await user.clear(field(label))
  if (value !== '') await paste(label, value)
}
const press = async (name: string) => user.click(screen.getByRole('button', { name }))
function ids() {
  let n = 0
  return () => (++n).toString(16).padStart(32, '0')
}
const sid = (n: number) => n.toString(16).padStart(32, '0')

type Overrides = Parameters<typeof fakeApi>[0]
// 기대값 변경(MERCHANT-IA-001 B5b — 사용자 결정 D-ADMIN-UI-011 ① "사업자 등록 = 사업자등록번호 먼저 확인"): 등록은 1단계(번호 조회 — 기본 대역 "없음") 뒤 2단계 입력 폼이다.
function renderCreate(overrides: Overrides = {}) {
  const api = fakeApi({ lookupBusinessByRegistrationNumber: vi.fn(async () => ({ items: [] })), ...overrides })
  const onSaved = vi.fn()
  const onOpenBusiness = vi.fn()
  const memory = createScreenMemory()
  const view = render(<BusinessProfileFormScreen api={api} mode={{ kind: 'create' }} memory={memory} newSubmissionId={ids()} onSaved={onSaved} onOpenBusiness={onOpenBusiness} />)
  return { api, onSaved, onOpenBusiness, view, memory }
}
function renderEdit(detail: BusinessDetail, overrides: Overrides = {}) {
  const api = fakeApi(overrides)
  const onSaved = vi.fn()
  const onReload = vi.fn()
  const view = render(
    <BusinessProfileFormScreen api={api} mode={{ kind: 'edit', detail }} memory={createScreenMemory()} newSubmissionId={ids()} onSaved={onSaved} onOpenBusiness={vi.fn()} onReload={onReload} onCancel={vi.fn()} />,
  )
  return { api, onSaved, onReload, view }
}

/** 기대값 변경(MERCHANT-IA-001 B5b — 사용자 결정 D-ADMIN-UI-011 ① "사업자 등록 = 사업자등록번호 먼저 확인"): 1단계 — 번호 입력 → '확인'(번호 조회 "없음") → 2단계 입력 폼(번호는 읽기 전용으로 고정). */
async function confirmNumber(number = BRN) {
  await paste('사업자등록번호', number)
  await press('등록 여부 확인')
  await screen.findByRole('region', { name: '사업자 정보' }) // 기대값 변경(D-GOV-038): 카드 이름 '회사' → '사업자 정보'
}

/** REGISTERED 필수값 전부(개인) — 번호는 1단계에서 확인한 값([confirmNumber]). */
async function fillRegisteredIndividual() {
  await user.click(screen.getByRole('radio', { name: '개인' }))
  await paste('상호', '데모 사업자')
  await paste('개업일', '2026-01-01')
  await paste('업태', '도소매')
  await paste('종목', '전자상거래')
  await paste('사업장 우편번호', '04524')
  await paste('사업장 기본주소', '서울특별시 중구 세종대로 110')
  await paste('대표자 1 이름', '홍길동')
  await paste('사업체 전화(선택)', '0212345678')
  await paste('업무 담당자 이름', '김담당')
  await paste('업무 담당자 이메일', 'contact.demo@example.test')
  await paste('업무 담당자 전화', '01012345678')
  // ADMIN-BIZ-UI-FB-001 B4(D-GOV-029 ②): 새 등록 완료는 영업 담당자 필수 — 시험 대역 목록의 Demo 후보를 고른다(불투명 참조만 보낸다).
  await user.selectOptions(await screen.findByRole('combobox', { name: '영업 담당자' }), DEMO_SALES_MANAGER_REF)
}

const REGISTERED_BODY = {
  registrationStatus: 'REGISTERED',
  registrationNumber: BRN,
  businessType: 'INDIVIDUAL',
  displayName: '데모 사업자',
  registration: { corporateRegistrationNumber: null, openingDate: '2026-01-01', countryCode: 'KR', englishName: null, phoneNumber: '0212345678', email: null },
  representatives: [{ name: '홍길동', representativeType: 'SOLE' }],
  categories: [{ categoryType: 'BUSINESS_TYPE', name: '도소매' }, { categoryType: 'BUSINESS_ITEM', name: '전자상거래' }],
  addresses: [{ addressType: 'REGISTERED', postalCode: '04524', baseAddress: '서울특별시 중구 세종대로 110', detailAddress: null }],
  // 기대값 변경(BIZ-KYC-CONTACT-001 S2 — D-GOV-040 ⑥, §6.2): 새 화면은 담당자 역할을 늘 보낸다(첫 행 기본 = 주 담당자).
  contacts: [{ name: '김담당', email: 'contact.demo@example.test', phoneNumber: '01012345678', primary: true, roles: ['PRIMARY'] }],
  // 기대값 변경(ADMIN-BIZ-UI-FB-001 B4 §4.6 — 추가형): 새 등록 완료 본문에 영업 담당자 불투명 참조(계정 키 아님).
  salesManagerRef: DEMO_SALES_MANAGER_REF,
}

describe('BusinessProfileFormScreen — 등록(생성) 모드 (BIZ-4-2, §8.3)', { timeout: 20_000 }, () => {
  it('renders sections 1~6 and the buttons (임시저장·등록 완료·취소) after the number step; no 증빙 section; 국가 is KR read-only; D-BIZ-005 notice under the number and near the buttons', async () => {
    const { view } = renderCreate()
    expect(screen.getByRole('heading', { name: '사업자 등록' })).toBeInTheDocument()
    // 기대값 변경(MERCHANT-IA-001 B5b — 사용자 결정 D-ADMIN-UI-011 ① "사업자 등록 = 사업자등록번호 먼저 확인"): 처음에는 번호 한 칸만(D-BIZ-005 안내는 그 칸의 설명) — 섹션은 확인 뒤.
    expect(field('사업자등록번호')).toHaveAccessibleDescription('사업자등록번호는 저장 후 변경할 수 없습니다. 저장 전에 번호를 확인하세요.')
    expect(screen.queryAllByRole('region')).toEqual([])
    await confirmNumber()
    // 기대값 변경(ADMIN-BIZ-UI-FB-001 B4 — D-GOV-028 ②·D-GOV-029 ②, 완화 아님): 6번 섹션 이름 '업무 담당자'(옛 '등록 담당자'), 새 등록 완료의 '영업 담당자' 섹션(등록 완료 시 필수).
    // 기대값 변경(사용자 요청 2026-11-30 "등록 UI = 수정·상세 UI", 완화 아님 — 칸·검사·본문 그대로): 섹션 6개+영업 담당자 → 상세 편집 폼과 같은 회사(2열)·대표자·업무 담당자·영업 담당자.
    // 칸 순서·열·폭의 같음은 BusinessProfileFormScreen.sameLayout.test.tsx가 본다.
    expect(screen.getAllByRole('region').map((r) => r.getAttribute('aria-label'))).toEqual(['사업자 정보', '대표자', '업무 담당자', '영업 담당자']) // 기대값 변경(D-GOV-038): 카드 이름 '회사' → '사업자 정보'
    expect(screen.queryByText(/증빙/)).toBeNull()
    expect(within(screen.getByRole('group', { name: '저장' })).getAllByRole('button').map((b) => b.textContent)).toEqual(['임시저장', '등록 완료', '취소'])
    // 기대값 변경(같은 요청 — 상세 편집 폼처럼 국가 줄 없음, Q-IA-2 늘 KR): 본문 countryCode "KR"은 아래 임시저장·등록 완료 시험이 그대로 본다.
    expect(screen.queryByLabelText('국가')).toBeNull()
    // D-BIZ-005: 번호 줄 아래 고정 문구 + 저장 버튼 근처 같은 뜻 한 줄(확인 대화상자 없음). 기대값 변경(MERCHANT-IA-001 B5b — 사용자 결정 D-ADMIN-UI-011 ① "사업자 등록 = 사업자등록번호 먼저 확인"): 2단계 번호는 읽기 전용 줄(원문 하이픈).
    expect(screen.getByRole('group', { name: '사업자등록번호' })).toHaveTextContent('778-12-34566')
    expect(screen.getByRole('group', { name: '사업자등록번호' })).toHaveTextContent('사업자등록번호는 저장 후 변경할 수 없습니다. 저장 전에 번호를 확인하세요.')
    expect(within(screen.getByRole('group', { name: '저장' }).parentElement!).getByText('사업자등록번호는 저장 후 변경할 수 없습니다.')).toBeInTheDocument()
    expect(screen.queryByRole('dialog')).toBeNull()
    expect(view.container.querySelectorAll('[style]')).toHaveLength(0)
  })

  it('법인등록번호 is shown only for 법인 (hidden again for 개인); number/phone/corporate number show hyphens while the body carries digits only', async () => {
    const { api } = renderCreate({ createBusiness: vi.fn(async () => commandSucceeded(BIZ)) })
    // 기대값 변경(MERCHANT-IA-001 B5b — 사용자 결정 D-ADMIN-UI-011 ① "사업자 등록 = 사업자등록번호 먼저 확인"): 번호 하이픈 표시는 1단계 입력에서 본다.
    await paste('사업자등록번호', BRN)
    expect(field('사업자등록번호')).toHaveValue('778-12-34566')
    await press('등록 여부 확인')
    await screen.findByRole('region', { name: '사업자 정보' }) // 기대값 변경(D-GOV-038): 카드 이름 '회사' → '사업자 정보'
    expect(screen.queryByLabelText('법인등록번호')).toBeNull()
    await user.click(screen.getByRole('radio', { name: '법인' }))
    await paste('법인등록번호', '1101111234567')
    expect(field('법인등록번호')).toHaveValue('110111-1234567')
    // 리뷰 NIT-5: 제목이 말하는 "개인이면 칸 없음"을 단언한다 — 개인으로 바꾸면 칸이 사라진다(보내는 값은 contentOf가 null — lib 시험).
    // B5b: 저장 성공 뒤 폼은 1단계로 돌아가므로 이 확인을 저장 전에 한다(단언 그대로, 순서만).
    await user.click(screen.getByRole('radio', { name: '개인' }))
    expect(screen.queryByLabelText('법인등록번호')).toBeNull()
    await user.click(screen.getByRole('radio', { name: '법인' }))
    // 기대값 변경(BIZ-GUIDE-ALIGN-001 §5.2 — D-GOV-030 ⑬, BR-BIZ-435·제안 453): 법인 → 개인 전환은 법인등록번호를 지운다 — 다시 법인으로 바꿔도 옛 값이 되살아나지 않는다.
    expect(field('법인등록번호')).toHaveValue('')
    await paste('법인등록번호', '1101111234567')
    await paste('사업체 전화(선택)', '0212345678')
    expect(field('사업체 전화(선택)')).toHaveValue('02-1234-5678')
    await paste('상호', '데모 법인')
    await press('임시저장')
    expect(api.createBusiness).toHaveBeenCalledTimes(1)
    const body = vi.mocked(api.createBusiness).mock.calls[0]![0]
    expect(body.registration.corporateRegistrationNumber).toBe('1101111234567')
    expect(body.registration.phoneNumber).toBe('0212345678')
    expect(body.registrationNumber).toBe(BRN)
  })

  it('임시저장 with 구분·번호·상호 sends a DRAFT create with every key (optional values null, countryCode KR, empty lists), clears the number and hands the reference to onSaved (re-read)', async () => {
    const { api, onSaved, view } = renderCreate({ createBusiness: vi.fn(async () => commandSucceeded(BIZ)) })
    await confirmNumber()
    await user.click(screen.getByRole('radio', { name: '개인' }))
    await paste('상호', '임시 사업자')
    await press('임시저장')
    expect(api.createBusiness).toHaveBeenCalledWith({
      submissionId: sid(1), registrationStatus: 'DRAFT', registrationNumber: BRN, businessType: 'INDIVIDUAL', displayName: '임시 사업자',
      registration: { corporateRegistrationNumber: null, openingDate: null, countryCode: 'KR', englishName: null, phoneNumber: null, email: null },
      representatives: [], categories: [], addresses: [], contacts: [],
    })
    await vi.waitFor(() => expect(onSaved).toHaveBeenCalledWith(BIZ, false)) // 기대값 변경(BIZ-GUIDE-ALIGN-001 §5.4 — 추가형): onSaved 둘째 인자 = REGISTERED 전이 여부(다음 업무 안내)
    expect(field('사업자등록번호')).toHaveValue('')
    expect(view.container.innerHTML).not.toContain(BRN)
    // 리뷰 MINOR-3: 원문 번호는 번호 조회·생성 요청 본문에만(모든 대역 호출 인수 전수). 기대값 변경(MERCHANT-IA-001 B5b — 사용자 결정 D-ADMIN-UI-011 ① "사업자 등록 = 사업자등록번호 먼저 확인"): 1단계 번호 조회 1회가 더해졌다(확인 → 등록 사이 다시 조회 없음).
    expect(callsContaining(api, BRN)).toEqual(['createBusiness', 'lookupBusinessByRegistrationNumber'])
    expect(api.lookupBusinessByRegistrationNumber).toHaveBeenCalledTimes(1)
    expect(leakedCalls(api, BRN)).toEqual([])
    expect(domOccurrences(view.container, 'biz_')).toEqual([])
    expect(storageIsEmpty()).toBe(true)
  })

  it('등록 완료 sends a REGISTERED create with the full content; the client rules block an incomplete REGISTERED form (no call, field errors)', async () => {
    const { api, onSaved } = renderCreate({ createBusiness: vi.fn(async () => commandSucceeded(BIZ)) })
    await confirmNumber()
    await user.click(screen.getByRole('radio', { name: '개인' }))
    await paste('상호', '데모 사업자')
    await press('등록 완료')
    expect(api.createBusiness).not.toHaveBeenCalled()
    expect(field('개업일')).toHaveAccessibleDescription('필수 입력입니다.')
    // 기대값 변경(BIZ-KYC-CONTACT-001 S2 — D-GOV-040 ①): 사업체 전화는 선택 — 비어 있어도 필수 오류 없음.
    expect(field('사업체 전화(선택)')).not.toHaveAccessibleDescription('필수 입력입니다.')
    expect(screen.getByRole('alert')).toHaveTextContent('입력을 확인하세요')

    await user.clear(field('상호'))
    await fillRegisteredIndividual()
    await press('등록 완료')
    expect(api.createBusiness).toHaveBeenCalledWith({ submissionId: sid(1), ...REGISTERED_BODY })
    await vi.waitFor(() => expect(onSaved).toHaveBeenCalledWith(BIZ, true)) // 기대값 변경(BIZ-GUIDE-ALIGN-001 §5.4 — 추가형): onSaved 둘째 인자 = REGISTERED 전이 여부(다음 업무 안내)
  })

  it('DRAFT minimum (D-BIZ-002): 구분 missing → field error and nothing sent', async () => {
    const { api } = renderCreate({ createBusiness: vi.fn(async () => commandSucceeded(BIZ)) })
    await confirmNumber()
    await paste('상호', '임시 사업자')
    await press('임시저장')
    expect(api.createBusiness).not.toHaveBeenCalled()
    expect(screen.getByRole('radiogroup', { name: '사업체 구분' })).toHaveAccessibleDescription('필수 입력입니다.')
  })

  // 기대값 변경(MERCHANT-IA-001 B5b — 사용자 결정 D-ADMIN-UI-011 ① "사업자 등록 = 사업자등록번호 먼저 확인"): 인라인 '중복 확인' 대신 1단계 '확인' — 이미 있으면 "이미 등록한 사업자입니다" + 상호·번호·등록 상태 + '정보 보기', 없으면 2단계(결과 상자 없음).
  it('번호 확인 (D-BIZ-003): uses the number lookup (digits only); an existing business shows "이미 등록한 사업자입니다" + name · number (status) + 정보 보기 (no biz_); the result is void as soon as the number changes; none → step 2', async () => {
    const existing = individualRegisteredDetail(1, '이미 있는 사업자')
    const lookup = vi.fn().mockResolvedValueOnce({ items: [lookupItemOf(existing)] }).mockResolvedValueOnce({ items: [] })
    const { api, onOpenBusiness, view } = renderCreate({ lookupBusinessByRegistrationNumber: lookup })
    await paste('사업자등록번호', BRN)
    await press('등록 여부 확인')
    expect(lookup).toHaveBeenCalledWith(BRN)
    const result = await screen.findByRole('status', { name: '등록 여부 확인 결과' })
    expect(result).toHaveTextContent('이미 등록한 사업자입니다.')
    expect(result).toHaveTextContent('이미 있는 사업자 · 778-12-34571 (등록 완료)')
    expect(domOccurrences(view.container, 'biz_')).toEqual([])
    expect(screen.queryByRole('region', { name: '사업자 정보' })).toBeNull() // 기대값 변경(D-GOV-038): 카드 이름 '회사' → '사업자 정보'
    await user.click(within(result).getByRole('button', { name: '정보 보기' }))
    expect(onOpenBusiness).toHaveBeenCalledWith(BIZ)
    // 기대값 변경(MERCHANT-IA-001 B5b 리뷰 MINOR-2 — 다른 번호 조회 화면과 같은 "보낸 즉시 입력란 비움"(D-BIZLOOKUP-001)): 확인 뒤 입력란은 비어 있고, 다시 확인하려면 번호를 다시 입력한다.
    expect(field('사업자등록번호')).toHaveValue('')
    // 번호가 바뀌면 결과 즉시 무효(지침서 §3).
    await user.type(field('사업자등록번호'), '7')
    expect(screen.queryByRole('status', { name: '등록 여부 확인 결과' })).toBeNull()
    await user.type(field('사업자등록번호'), '781234566')
    await press('등록 여부 확인')
    expect(await screen.findByRole('region', { name: '사업자 정보' })).toBeInTheDocument() // 기대값 변경(D-GOV-038): 카드 이름 '회사' → '사업자 정보'
    expect(screen.getByRole('group', { name: '사업자등록번호' })).toHaveTextContent('778-12-34566')
    // 리뷰 MINOR-3: 정보 보기·그 밖 호출 인수에 원문 번호 없음(번호 조회만).
    expect(leakedCalls(api, BRN)).toEqual([])
    expect(leakedCalls(api, '778123456')).toEqual([])
  })

  it('번호 확인 429 shows the shared BRN budget wording (Demo values); a malformed number is not looked up', async () => {
    const lookup = vi.fn(async () => { throw apiError(429, 'RATE_LIMITED') })
    renderCreate({ lookupBusinessByRegistrationNumber: lookup })
    await paste('사업자등록번호', '77812')
    // 기대값 변경(MERCHANT-IA-001 B5b — 사용자 결정 D-ADMIN-UI-011 ① "사업자 등록 = 사업자등록번호 먼저 확인"): 버튼 이름 '중복 확인' → '확인'(1단계).
    await press('등록 여부 확인')
    expect(lookup).not.toHaveBeenCalled()
    expect(field('사업자등록번호')).toHaveAccessibleDescription('사업자등록번호는 숫자 10자리입니다.')
    await paste('사업자등록번호', '34566')
    await press('등록 여부 확인')
    expect(await screen.findByText(/사업자등록번호 10회\/분/)).toHaveTextContent('Demo 값')
  })

  // BIZ-GUIDE-ALIGN-001 T1-14(§3.4 — D-GOV-030 ⑩ P-3, D-GOV-031 ① 등록 1단계 = 화면 사전 검사, 제안 BR-BIZ-441): 새 입력 칸은 형식 + 검증번호. 문구는 10자리 여부로 나눈다(진위 확인 아님 — '유효'·'확인됨' 없음).
  it('T1-14 step 1: a 10-digit number with a wrong check digit shows the check-digit wording and is not looked up; 9 digits keep the format wording', async () => {
    const lookup = vi.fn(async () => ({ items: [] }))
    const { view } = renderCreate({ lookupBusinessByRegistrationNumber: lookup })
    await paste('사업자등록번호', '7781234560')
    await press('등록 여부 확인')
    expect(lookup).not.toHaveBeenCalled()
    expect(field('사업자등록번호')).toHaveAccessibleDescription('사업자등록번호의 검증번호가 맞지 않습니다. 번호를 다시 확인하세요.')
    for (const word of ['유효', '확인됨']) expect(view.container.textContent).not.toContain(word)
    await user.clear(field('사업자등록번호'))
    await paste('사업자등록번호', '778123456')
    await press('등록 여부 확인')
    expect(lookup).not.toHaveBeenCalled()
    expect(field('사업자등록번호')).toHaveAccessibleDescription('사업자등록번호는 숫자 10자리입니다.')
    await user.clear(field('사업자등록번호'))
    await paste('사업자등록번호', BRN)
    await press('등록 여부 확인')
    await screen.findByRole('region', { name: '사업자 정보' }) // 기대값 변경(D-GOV-038): 카드 이름 '회사' → '사업자 정보'
    expect(lookup).toHaveBeenCalledWith(BRN)
  })

  it('T1-14 save: a server 400 registrationNumber FORMAT on the confirmed 10-digit number shows the check-digit wording on the number line', async () => {
    const error = new ApiError(400, 'INVALID_INPUT', undefined, [{ path: 'registrationNumber', code: 'FORMAT' }])
    renderCreate({ createBusiness: vi.fn(async () => { throw error }) })
    await confirmNumber()
    await fillRegisteredIndividual()
    await press('등록 완료')
    expect(await screen.findByRole('alert')).toHaveTextContent('입력을 확인하세요')
    expect(screen.getByRole('group', { name: '사업자등록번호' })).toHaveTextContent('사업자등록번호의 검증번호가 맞지 않습니다. 번호를 다시 확인하세요.')
  })

  // 리뷰 NIT-1: 제목 "masked" → 원문 하이픈 번호(D-BIZ-007·D-PII-001 ① — 기대값은 이미 원문 하이픈 '778-12-34571').
  it('a duplicate on save (D-BIZ-003) shows the existing business name · number (원문 하이픈) with 상세 보기; DOM has no biz_', async () => {
    const existing = individualRegisteredDetail(9, '먼저 있던 사업자')
    const { onOpenBusiness, onSaved, view } = renderCreate({
      createBusiness: vi.fn(async () => ({ ...commandRejected('BUSINESS_REGISTRATION_NUMBER_DUPLICATE'), existing: lookupItemOf(existing) })),
    })
    // 확인한 뒤 다른 운영자가 먼저 등록한 경합 — 서버 등록 시 중복 판정이 최종(B5b에도 그대로).
    await confirmNumber()
    await user.click(screen.getByRole('radio', { name: '개인' }))
    await paste('상호', '임시 사업자')
    await press('임시저장')
    const alert = await screen.findByRole('alert')
    expect(alert).toHaveTextContent('이미 등록된 사업자등록번호입니다')
    expect(alert).toHaveTextContent('먼저 있던 사업자 · 778-12-34571')
    await user.click(within(alert).getByRole('button', { name: '기존 사업자 상세 보기' }))
    expect(onOpenBusiness).toHaveBeenCalledWith(bizId(9))
    expect(onSaved).not.toHaveBeenCalled()
    expect(domOccurrences(view.container, 'biz_')).toEqual([])
  })

  it('server fieldErrors map to their fields (incl. representatives[i].type and categories TOO_MANY); unknown paths are ignored by the client parser', async () => {
    const error = new ApiError(400, 'INVALID_INPUT', undefined, [
      { path: 'contacts[0].email', code: 'FORMAT' },
      { path: 'categories[1].name', code: 'DUPLICATE' },
      { path: 'representatives[0].type', code: 'REQUIRED' },
      { path: 'categories', code: 'TOO_MANY' },
      { path: 'addresses[0].postalCode', code: 'FORMAT' },
    ])
    renderCreate({ createBusiness: vi.fn(async () => { throw error }) })
    await confirmNumber()
    await fillRegisteredIndividual()
    await press('등록 완료')
    expect(await screen.findByRole('alert')).toHaveTextContent('입력을 확인하세요')
    expect(field('업무 담당자 이메일')).toHaveAccessibleDescription('이메일 형식(예: name@example.com)이 아닙니다.')
    expect(field('종목')).toHaveAccessibleDescription('같은 이름이 이미 있습니다.')
    // 기대값 변경(사용자 요청 2026-11-30 — 설명은 '?' 말풍선): 대표자 1 유형은 말풍선 설명도 참조한다(오류 문구가 먼저).
    expect(field('대표자 1 유형')).toHaveAccessibleDescription('필수 입력입니다. 단독 대표는 1명일 때만, 2명 이상이면 공동·각자를 고르세요.')
    expect(field('사업장 우편번호')).toHaveAccessibleDescription('우편번호는 숫자 5자리입니다.')
    // 기대값 변경(사용자 요청 2026-11-30 — 등록 = 상세 편집 배치): 업태·종목 목록 오류는 '회사' 섹션에(상세 편집 폼과 같은 자리).
    expect(region('사업자 정보')).toHaveTextContent('개수 상한을 넘었습니다') // 기대값 변경(D-GOV-038): 카드 이름 '회사' → '사업자 정보'
    // 입력을 고쳐 다시 보낼 수 있다(400은 효과 없음 확정 — 잠금 없음, 새 submissionId).
    expect(screen.getByRole('button', { name: '등록 완료' })).toBeEnabled()
  })

  it('a MASTER_OUTCOME_UNKNOWN locks the form; "같은 내용 다시 보내기" resends the same submissionId and body; the guidance mentions asking for help if it repeats', async () => {
    const send = vi.fn()
      .mockRejectedValueOnce(apiError(503, 'MASTER_OUTCOME_UNKNOWN'))
      .mockResolvedValueOnce(commandSucceeded(BIZ, true))
    const { onSaved } = renderCreate({ createBusiness: send })
    await confirmNumber()
    await fillRegisteredIndividual()
    await press('등록 완료')
    const group = await screen.findByRole('group', { name: '결과 확인 필요' })
    expect(group).toHaveTextContent('처리되었는지 알 수 없습니다')
    expect(group).toHaveTextContent('반복되면 운영 담당에게 문의')
    expect(field('상호')).toBeDisabled()
    expect(screen.getByRole('button', { name: '등록 완료' })).toBeDisabled()
    await user.click(within(group).getByRole('button', { name: '같은 내용 다시 보내기' }))
    await vi.waitFor(() => expect(onSaved).toHaveBeenCalledWith(BIZ, true)) // 기대값 변경(BIZ-GUIDE-ALIGN-001 §5.4 — 추가형): onSaved 둘째 인자 = REGISTERED 전이 여부(다음 업무 안내)
    expect(send).toHaveBeenCalledTimes(2)
    expect(send.mock.calls[1]![0]).toEqual(send.mock.calls[0]![0])
    expect(send.mock.calls[0]![0].submissionId).toBe(sid(1))
  })

  it('BIZ-3 리뷰 3: distinct 503 wording — RETRY_SAME_KEY and AUDIT_UNAVAILABLE lock (resend), MASTER_BUSY does not lock; 409 IDEMPOTENCY_KEY_REUSED ends the attempt', async () => {
    const send = vi.fn()
      .mockRejectedValueOnce(apiError(503, 'MASTER_RETRY_SAME_KEY'))
      .mockRejectedValueOnce(apiError(503, 'AUDIT_UNAVAILABLE'))
      .mockRejectedValueOnce(apiError(409, 'IDEMPOTENCY_KEY_REUSED'))
      .mockRejectedValueOnce(apiError(503, 'MASTER_BUSY'))
      .mockRejectedValueOnce(apiError(429, 'RATE_LIMITED'))
    renderCreate({ createBusiness: send })
    await confirmNumber()
    await user.click(screen.getByRole('radio', { name: '개인' }))
    await paste('상호', '임시 사업자')
    await press('임시저장')
    expect(await screen.findByRole('group', { name: '결과 확인 필요' })).toHaveTextContent('처리 결과를 아직 확정하지 못했습니다')
    await press('같은 내용 다시 보내기')
    await vi.waitFor(() => expect(screen.getByRole('group', { name: '결과 확인 필요' })).toHaveTextContent('감사 기록을 남기지 못해'))
    await press('같은 내용 다시 보내기')
    expect(await screen.findByText(/같은 제출 번호로 다른 내용/)).toBeInTheDocument()
    expect(screen.queryByRole('group', { name: '결과 확인 필요' })).toBeNull()
    expect(send.mock.calls.slice(0, 3).map((c) => c[0].submissionId)).toEqual([sid(1), sid(1), sid(1)])
    // 확정 실패 뒤 새 제출 = 새 submissionId. 기대값 변경(MERCHANT-IA-001 B5b — 사용자 결정 D-ADMIN-UI-011 ① "사업자 등록 = 사업자등록번호 먼저 확인"): 번호는 1단계에서 확인해 2단계에 고정돼 있어 다시 입력하지 않는다.
    await press('임시저장')
    expect(await screen.findByText(/바빠 처리하지 않았습니다/)).toBeInTheDocument()
    expect(screen.queryByRole('group', { name: '결과 확인 필요' })).toBeNull()
    expect(send.mock.calls[3]![0].submissionId).toBe(sid(2))
    await press('임시저장')
    expect(await screen.findByText(/저장 요청이 너무 잦습니다/)).toHaveTextContent('Demo 값')
  })
})

describe('BusinessProfileFormScreen — 수정·등록 완료 모드 (BIZ-4-2, §4.5·§8.3)', { timeout: 20_000 }, () => {
  // 리뷰 NIT-1: 제목 "masked" → 원문 하이픈(기대값 '778-12-34571'은 그대로).
  it('the number is read-only (원문 하이픈) with the TBD-04 notice and no 중복 확인; REGISTERED has 저장·취소; the update body has every key, version from the detail, reason null, no registrationNumber/registrationStatus', async () => {
    const detail = individualRegisteredDetail()
    const { api, onSaved, view } = renderEdit(detail, { updateBusiness: vi.fn(async () => commandSucceeded(BIZ)) })
    expect(screen.getByRole('heading', { name: '사업자 수정' })).toBeInTheDocument()
    expect(screen.queryByRole('textbox', { name: '사업자등록번호' })).toBeNull()
    expect(screen.getByRole('group', { name: '사업자등록번호' })).toHaveTextContent('778-12-34571')
    expect(screen.getByText('사업자등록번호 변경은 정책 미정으로 지원하지 않습니다.')).toBeInTheDocument()
    expect(screen.queryByRole('button', { name: '중복 확인' })).toBeNull()
    expect(within(screen.getByRole('group', { name: '저장' })).getAllByRole('button').map((b) => b.textContent)).toEqual(['저장', '취소'])
    expect(field('대표자 1 이름')).toHaveValue('홍길동')
    expect(field('사업체 전화(선택)')).toHaveValue('02-1234-5678')
    await replace('사업체 이메일(선택)', 'biz.demo@example.test')
    expect(screen.queryByLabelText('사유 및 비고')).toBeNull()
    await press('저장')
    expect(api.updateBusiness).toHaveBeenCalledTimes(1)
    const [businessId, body] = vi.mocked(api.updateBusiness).mock.calls[0]!
    expect(businessId).toBe(BIZ)
    expect(Object.keys(body).sort()).toEqual(['addresses', 'businessType', 'categories', 'contacts', 'displayName', 'reason', 'registration', 'representatives', 'submissionId', 'version'])
    expect(body).toMatchObject({ submissionId: sid(1), version: 3, reason: null, registration: { email: 'biz.demo@example.test', countryCode: 'KR' } })
    expect(body.addresses).toEqual([{ addressType: 'REGISTERED', postalCode: '04524', baseAddress: '서울특별시 중구 세종대로 110', detailAddress: '데모동 101호' }])
    await vi.waitFor(() => expect(onSaved).toHaveBeenCalledWith(BIZ, false)) // 기대값 변경(BIZ-GUIDE-ALIGN-001 §5.4 — 추가형): onSaved 둘째 인자 = REGISTERED 전이 여부(다음 업무 안내)
    expect(domOccurrences(view.container, 'biz_')).toEqual([])
  })

  // 기대값 변경(BIZ-CRIT-APPROVAL-001 §7.1 표 BusinessProfileFormScreen.test.tsx:355-362 행 — D-GOV-016 ③): 등록 완료 사업자의 상호 변경은 2인 승인 — 버튼 '승인 요청'·근거 칸 필수,
  // 승인 요청 API로 보내고 1인 수정(update)은 부르지 않는다. 사유 필수 단언은 그대로.
  it('r-6 중요 변경 감지: 상호 change → 변경 사유 (required) appears; without a reason nothing is sent; with a reason (+ 근거 참조) it goes to the approval request, not update', async () => {
    const { api } = renderEdit(individualRegisteredDetail(), {
      updateBusiness: vi.fn(async () => commandSucceeded(BIZ)), requestBusinessCriticalChange: vi.fn(async () => ({ approvalId: 'apr_01JC0000000000000000000001' })),
    })
    await replace('상호', '데모 사업자 2')
    expect(field('사유 및 비고')).toHaveAccessibleDescription(/개인정보를 적지 마세요/)
    expect(screen.queryByRole('button', { name: '저장' })).toBeNull()
    await press('승인 요청')
    expect(api.requestBusinessCriticalChange).not.toHaveBeenCalled()
    expect(field('사유 및 비고')).toHaveAccessibleDescription('필수 입력입니다.')
    expect(field('근거 참조')).toHaveAccessibleDescription('필수 입력입니다.')
    await paste('사유 및 비고', '상호 정정')
    await paste('근거 참조', 'BIZ-DOC/2026-0001#p1')
    await press('승인 요청')
    expect(api.updateBusiness).not.toHaveBeenCalled()
    expect(vi.mocked(api.requestBusinessCriticalChange).mock.calls[0]![1]).toMatchObject({ displayName: '데모 사업자 2', reason: '상호 정정', evidenceRef: 'BIZ-DOC/2026-0001#p1', version: 3 })
  })

  it('r-6: REGISTERED — adding a representative only, or swapping their order, needs a reason (M-2·M-4)', async () => {
    const first = renderEdit(individualRegisteredDetail())
    await user.selectOptions(field('대표자 1 유형'), 'JOINT')
    expect(screen.queryByLabelText('사유 및 비고')).not.toBeNull()
    await user.selectOptions(field('대표자 1 유형'), 'SOLE')
    expect(screen.queryByLabelText('사유 및 비고')).toBeNull()
    await press('대표자 추가')
    await paste('대표자 2 이름', '이몽룡')
    expect(field('사유 및 비고')).toBeInTheDocument()
    first.view.unmount()

    renderEdit(jointRegisteredDetail())
    expect(screen.queryByLabelText('사유 및 비고')).toBeNull()
    await replace('대표자 1 이름', '이몽룡')
    await replace('대표자 2 이름', '홍길동')
    expect(field('사유 및 비고')).toBeInTheDocument()
  })

  // 기대값 변경(ADMIN-BIZ-UI-FB-001 ③ — 사용자 Demo 검토 2026-11-29 "업태·종목 한 칸"): 화면에서 업태 순서를 바꿀 수 없다(첫 값만 칸) — 업태 첫 값 변경(일반 변경)이 사유 없이 되는지로 본다.
  // 업태·종목이 일반정보인 규칙(importantChange)은 그대로 — 순수 시험(lib/businessProfile.test.ts '업태 이름 변경(일반)')과 이 화면 단언.
  it('r-6: DRAFT 0 → 1 first representative and a 업태 change need no reason', async () => {
    const first = renderEdit(draftMinimalDetail())
    await paste('대표자 1 이름', '홍길동')
    expect(screen.queryByLabelText('사유 및 비고')).toBeNull()
    first.view.unmount()

    const detail = individualRegisteredDetail()
    renderEdit({ ...detail, categories: [{ categoryType: 'BUSINESS_TYPE', name: '도소매' }, { categoryType: 'BUSINESS_TYPE', name: '서비스' }, { categoryType: 'BUSINESS_ITEM', name: '전자상거래' }] })
    await replace('업태', '제조')
    expect(screen.queryByLabelText('사유 및 비고')).toBeNull()
  })

  // Fixture 변경(BIZ-CRIT-APPROVAL-001 §7.1 표 :398-403 행 — 의미 유지): 1인 + 사유 경로는 이력 없는 임시저장 사업자라 fixture를 임시저장으로(버튼 '임시저장'). 단언 불변.
  it('a server BUSINESS_CHANGE_REASON_REQUIRED (server is the authority) shows the reason field with the rejection', async () => {
    renderEdit(draftMinimalDetail(), { updateBusiness: vi.fn(async () => commandRejected('BUSINESS_CHANGE_REASON_REQUIRED')) })
    await replace('사업체 이메일(선택)', 'biz.demo@example.test')
    await press('임시저장')
    expect(await screen.findByRole('alert')).toHaveTextContent("중요정보를 바꾸려면 '사유 및 비고'에 사유를 적어야 합니다")
    expect(field('사유 및 비고')).toBeInTheDocument()
  })

  it('a version conflict says so and offers 다시 불러오기 (re-read the detail); BUSINESS_PROFILE_UNCHANGED says nothing changed', async () => {
    const send = vi.fn().mockResolvedValueOnce(commandRejected('BUSINESS_VERSION_CONFLICT')).mockResolvedValueOnce(commandRejected('BUSINESS_PROFILE_UNCHANGED'))
    const { onReload } = renderEdit(individualRegisteredDetail(), { updateBusiness: send })
    await replace('사업체 이메일(선택)', 'biz.demo@example.test')
    await press('저장')
    expect(await screen.findByRole('alert')).toHaveTextContent('다른 사용자가 먼저 수정했습니다')
    await press('다시 불러오기')
    expect(onReload).toHaveBeenCalledTimes(1)
    await press('저장')
    expect(await screen.findByText(/바뀐 내용이 없습니다/)).toBeInTheDocument()
  })

  it('DRAFT: 임시저장 updates, 등록 완료 completes the registration with the same body shape; the legacy DRAFT (구분 NULL — L-7) must pick a 구분 first', async () => {
    const detail = legacyDraftDetail()
    const { api, onSaved } = renderEdit(detail, {
      completeBusinessRegistration: vi.fn(async () => commandSucceeded(bizId(3))),
      updateBusiness: vi.fn(async () => commandSucceeded(bizId(3))),
    })
    expect(screen.getByRole('heading', { name: '사업자 이어서 입력' })).toBeInTheDocument()
    expect(within(screen.getByRole('group', { name: '저장' })).getAllByRole('button').map((b) => b.textContent)).toEqual(['임시저장', '등록 완료', '취소'])
    await press('임시저장')
    expect(api.updateBusiness).not.toHaveBeenCalled()
    expect(screen.getByRole('radiogroup', { name: '사업체 구분' })).toHaveAccessibleDescription('필수 입력입니다.')

    await user.click(screen.getByRole('radio', { name: '개인' }))
    await paste('개업일', '2026-01-01')
    await paste('업태', '도소매')
    await paste('종목', '전자상거래')
    await paste('사업장 우편번호', '04524')
    await paste('사업장 기본주소', '서울특별시 중구 세종대로 110')
    await paste('대표자 1 이름', '홍길동')
    await paste('사업체 전화(선택)', '0212345678')
    await paste('업무 담당자 이름', '김담당')
    await paste('업무 담당자 이메일', 'contact.demo@example.test')
    await paste('업무 담당자 전화', '01012345678')
    // ADMIN-BIZ-UI-FB-001 B4(D-GOV-029 ②): 배정 없는 임시저장의 등록 완료는 영업 담당자를 먼저 고른다(없으면 칸 오류·미전송).
    await press('등록 완료')
    expect(api.completeBusinessRegistration).not.toHaveBeenCalled()
    expect(screen.getByRole('combobox', { name: '영업 담당자' })).toHaveAccessibleDescription(/영업 담당자를 고르세요/)
    await user.selectOptions(screen.getByRole('combobox', { name: '영업 담당자' }), DEMO_SALES_MANAGER_REF)
    await press('등록 완료')
    expect(api.completeBusinessRegistration).toHaveBeenCalledTimes(1)
    const [businessId, body] = vi.mocked(api.completeBusinessRegistration).mock.calls[0]!
    expect(businessId).toBe(bizId(3))
    const content: Partial<typeof REGISTERED_BODY> = { ...REGISTERED_BODY }
    delete content.registrationNumber
    delete content.registrationStatus
    expect(body).toEqual({ submissionId: sid(1), version: 0, reason: null, ...content, displayName: 'DEMO 옛 사업자' })
    await vi.waitFor(() => expect(onSaved).toHaveBeenCalledWith(bizId(3), true)) // 기대값 변경(BIZ-GUIDE-ALIGN-001 §5.4 — 추가형): onSaved 둘째 인자 = REGISTERED 전이 여부(다음 업무 안내)
  })

  it('review NIT-2 (§4.5 "일반정보만이면 사유 선택"): a general change shows an optional reason; empty → null, typed → sent', async () => {
    const { api } = renderEdit(individualRegisteredDetail(), { updateBusiness: vi.fn(async () => commandSucceeded(BIZ)) })
    expect(screen.queryByLabelText('사유 및 비고(선택)')).toBeNull()
    await replace('사업체 이메일(선택)', 'biz.demo@example.test')
    expect(screen.queryByLabelText('사유 및 비고')).toBeNull()
    await paste('사유 및 비고(선택)', '연락처 갱신')
    await press('저장')
    expect(vi.mocked(api.updateBusiness).mock.calls[0]![1]).toMatchObject({ reason: '연락처 갱신', registration: { email: 'biz.demo@example.test' } })
  })

  it('review NIT-1: field errors without a field — contacts[i].primary goes to the 담당자 group, version gives a general message, reason force-shows the reason field', async () => {
    const send = vi.fn()
      .mockRejectedValueOnce(new ApiError(400, 'INVALID_INPUT', undefined, [{ path: 'contacts[0].primary', code: 'PRIMARY_MULTIPLE' }, { path: 'version', code: 'FORMAT' }]))
      .mockRejectedValueOnce(new ApiError(400, 'INVALID_INPUT', undefined, [{ path: 'reason', code: 'TOO_LONG' }]))
    renderEdit(individualRegisteredDetail(), { updateBusiness: send })
    await press('저장')
    expect(await screen.findByRole('alert')).toHaveTextContent('화면 칸에 표시할 수 없는 오류')
    // 기대값 변경(BIZ-KYC-CONTACT-001 S2 — D-GOV-040 ⑤⑧): 섹션 '업무 담당자', 옛 B4 code(PRIMARY_MULTIPLE)는 서버가 더 내지 않아 '다시 불러오기' 안내 문구.
    expect(screen.getByRole('region', { name: '업무 담당자' })).toHaveTextContent('업무 담당자 정보가 저장 규칙과 맞지 않습니다')
    await press('저장')
    expect(await screen.findByLabelText('사유 및 비고')).toHaveAccessibleDescription('200자 이하로 입력하세요.')
  })
})

