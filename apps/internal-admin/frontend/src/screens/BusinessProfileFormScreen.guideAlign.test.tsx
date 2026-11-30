import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { render, screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { BusinessProfileFormScreen } from './BusinessProfileFormScreen'
import { BusinessesScreen, markBusinessNextSteps, NEXT_STEPS_NOTICE, openBusinessIn } from './BusinessesScreen'
import { ApiError } from '../api/client'
import type { BusinessCreateInput, BusinessDetail, BusinessLookupItem } from '../api/adminApi'
import type { HandoffState } from '../lib/registration'
import { createScreenMemory } from '../lib/screenMemory'
import { domOccurrences } from '../test/domScan'
import { DEMO_SALES_MANAGER_REF, fakeApi, storageIsEmpty } from '../test/fakeApi'
import {
  bizId, commandSucceeded, corporationRegisteredWithoutHistory, draftMinimalDetail, individualRegisteredDetail, listItemOf, lookupItemOf,
} from '../test/businessFixtures'

/**
 * BIZ-GUIDE-ALIGN-001 S3-2(명세 rev 0.2a §5.1~§5.4 — D-GOV-030 ⑬, 명시 Demo fixture):
 * - **T3-01** 누락 칸 자동 이동: 화면 검사 실패 → DOM 첫 오류 칸 초점 + scrollIntoView 1회, 서버 400(path 사전순 ≠ 화면 순서) → 화면 순서 첫 칸, 숨은 오류만 → 요약으로 초점, 칸을 고칠 때는 이동 없음.
 * - **T3-02** 법인 → 개인: 법인등록번호 값 지움 + 안내, 다시 법인 → 빈 칸, 수정 모드 저장된 법인번호 → 삭제 안내 + 중요정보 판정(승인 경로) 유지.
 * - **T3-06** 중복 안내(1단계·저장 중복): '가맹점 n개', REGISTERED + 이관 경로(OPERATOR)만 '이 사업자로 가맹점 등록', DRAFT 안내 줄, 이관 = 같은 경로(내부 키 DOM 0건), 진행 중 확인·잠김 안내.
 * - **T3-07** 등록 완료 직후 상세 상단 다음 업무 안내 1회·닫기·다른 사업자에서 없음, 임시저장·수정 뒤 없음, 저장소·URL 0건.
 */
const user = userEvent.setup({ delay: null })
const BRN = '7781234566'
const field = (label: string) => screen.getByLabelText(label)
const paste = async (label: string, value: string) => {
  const input = field(label)
  if ((input as HTMLInputElement).type === 'date') return user.type(input, value)
  await user.click(input)
  await user.paste(value)
}
const press = async (name: string) => user.click(screen.getByRole('button', { name }))
const ids = () => {
  let n = 0
  return () => (++n).toString(16).padStart(32, '0')
}

const scrolls = vi.fn()
beforeEach(() => {
  scrolls.mockClear()
  Element.prototype.scrollIntoView = scrolls
})
afterEach(() => {
  // jsdom에는 scrollIntoView가 없다 — 시험마다 다시 심는다.
  delete (Element.prototype as { scrollIntoView?: unknown }).scrollIntoView
})

type Overrides = Parameters<typeof fakeApi>[0]
function renderCreate(overrides: Overrides = {}, extra: { onContinue?: (b: unknown) => void; handoffState?: () => HandoffState } = {}) {
  const api = fakeApi({ lookupBusinessByRegistrationNumber: vi.fn(async () => ({ items: [] })), ...overrides })
  const onSaved = vi.fn()
  const view = render(
    <BusinessProfileFormScreen api={api} mode={{ kind: 'create' }} memory={createScreenMemory()} newSubmissionId={ids()} onSaved={onSaved} onOpenBusiness={vi.fn()} {...extra} />,
  )
  return { api, onSaved, view }
}
async function confirmNumber() {
  await paste('사업자등록번호', BRN)
  await press('등록 여부 확인')
  await screen.findByRole('region', { name: '사업자 정보' }) // 기대값 변경(D-GOV-038): 카드 이름 '회사' → '사업자 정보'
}

describe('BIZ-GUIDE-ALIGN-001 S3-2 — 누락 칸 자동 이동(§5.1 T3-01)', () => {
  it('client check failure → focus + scroll to the first invalid field in DOM order (once); editing a field afterwards does not move focus', async () => {
    renderCreate()
    await confirmNumber()
    await user.click(screen.getByRole('radio', { name: '개인' }))
    await paste('상호', '데모 사업자')
    await press('등록 완료')
    const first = document.querySelector<HTMLElement>('form [aria-invalid="true"]')!
    expect(first).not.toBeNull()
    expect(document.activeElement).toBe(first)
    expect(first).not.toBe(field('상호'))
    expect(scrolls).toHaveBeenCalledTimes(1)
    expect(scrolls).toHaveBeenCalledWith({ block: 'center' })
    // 칸을 고칠 때는 이동하지 않는다(세대 번호는 제출마다만).
    await paste('사업장 우편번호', '04524')
    expect(document.activeElement).toBe(field('사업장 우편번호'))
    expect(scrolls).toHaveBeenCalledTimes(1)
  })

  it('server 400 fieldErrors (path order addresses… < displayName) → the first field in screen order (상호); hidden-only errors → the summary', async () => {
    const createBusiness = vi.fn()
      .mockRejectedValueOnce(new ApiError(400, 'INVALID_INPUT', undefined, [{ path: 'addresses[0].postalCode', code: 'FORMAT' }, { path: 'displayName', code: 'FORMAT' }]))
      .mockRejectedValueOnce(new ApiError(400, 'INVALID_INPUT', undefined, [{ path: 'registration.countryCode', code: 'FORMAT' }]))
    renderCreate({ createBusiness })
    await confirmNumber()
    await user.click(screen.getByRole('radio', { name: '개인' }))
    await paste('상호', '데모 사업자')
    await press('임시저장')
    await vi.waitFor(() => expect(document.activeElement).toBe(field('상호')))
    expect(scrolls).toHaveBeenCalledTimes(1)
    await paste('상호', '2')
    await press('임시저장')
    // 칸에 붙일 수 없는 오류(국가)뿐 → 요약 오류(tabIndex -1)로.
    await vi.waitFor(() => expect(document.activeElement).toContainElement(screen.getByRole('alert')))
    expect((document.activeElement as HTMLElement).tabIndex).toBe(-1)
    expect(scrolls).toHaveBeenCalledTimes(2)
  })
})

describe('BIZ-GUIDE-ALIGN-001 S3-2 — 법인 → 개인(§5.2 T3-02)', () => {
  it('create: the corporate number is cleared with a notice and not revived when switching back; the body carries null', async () => {
    const createBusiness = vi.fn(async (_input: BusinessCreateInput) => commandSucceeded(bizId(1)))
    renderCreate({ createBusiness })
    await confirmNumber()
    await user.click(screen.getByRole('radio', { name: '법인' }))
    await paste('법인등록번호', '1101111234567')
    await user.click(screen.getByRole('radio', { name: '개인' }))
    expect(screen.getByText('개인사업자로 바꾸어 입력한 법인등록번호를 지웠습니다.')).toBeInTheDocument()
    await user.click(screen.getByRole('radio', { name: '법인' }))
    expect(screen.queryByText('개인사업자로 바꾸어 입력한 법인등록번호를 지웠습니다.')).toBeNull()
    expect(field('법인등록번호')).toHaveValue('')
    await user.click(screen.getByRole('radio', { name: '개인' }))
    await paste('상호', '데모 사업자')
    await press('임시저장')
    expect(vi.mocked(createBusiness).mock.calls[0]![0].registration.corporateRegistrationNumber).toBeNull()
  })

  it('리뷰 NIT-3: switching 법인 → 개인 with an empty corporate number shows no cleared notice', async () => {
    renderCreate()
    await confirmNumber()
    await user.click(screen.getByRole('radio', { name: '법인' }))
    await user.click(screen.getByRole('radio', { name: '개인' }))
    expect(screen.queryByText('개인사업자로 바꾸어 입력한 법인등록번호를 지웠습니다.')).toBeNull()
  })

  it('edit: a stored corporate number → deletion notice; the change stays a critical change (approval path — 승인 요청)', async () => {
    const detail = corporationRegisteredWithoutHistory()
    render(<BusinessProfileFormScreen api={fakeApi()} mode={{ kind: 'edit', detail }} memory={createScreenMemory()} newSubmissionId={ids()} onSaved={vi.fn()} onOpenBusiness={vi.fn()} />)
    await user.click(screen.getByRole('radio', { name: '개인' }))
    expect(screen.getByText('저장하면 기존 법인등록번호가 삭제됩니다. 사업체 구분 변경은 중요정보 변경입니다.')).toBeInTheDocument()
    expect(screen.getByRole('button', { name: '승인 요청' })).toBeInTheDocument()
    await user.click(screen.getByRole('radio', { name: '법인' }))
    expect(field('법인등록번호')).toHaveValue('')
  })
})

describe('BIZ-GUIDE-ALIGN-001 S3-2 — 중복 안내(§5.3 T3-06)', () => {
  const registered: BusinessLookupItem = { ...lookupItemOf(individualRegisteredDetail(7, '기존 사업자')), merchantCount: 3 }
  const draft: BusinessLookupItem = { ...lookupItemOf(draftMinimalDetail(8, '기존 임시')), merchantCount: 0 }

  it('number step: 가맹점 n개 + 이 사업자로 가맹점 등록 (REGISTERED, OPERATOR) hands the business over by the same path; the internal key stays out of the DOM', async () => {
    const onContinue = vi.fn()
    const { view } = renderCreate({ lookupBusinessByRegistrationNumber: vi.fn(async () => ({ items: [registered] })) }, { onContinue })
    await paste('사업자등록번호', BRN)
    await press('등록 여부 확인')
    const box = await screen.findByRole('status', { name: '등록 여부 확인 결과' })
    expect(box).toHaveTextContent('가맹점 3개')
    await user.click(within(box).getByRole('button', { name: '이 사업자로 가맹점 등록' }))
    expect(onContinue).toHaveBeenCalledWith({ businessId: registered.businessId, name: '기존 사업자', registrationNumber: registered.registrationNumber })
    expect(domOccurrences(view.container, 'biz_')).toEqual([])
    expect(storageIsEmpty()).toBe(true)
  })

  it('DRAFT existing → the one-line notice instead of the button; without the handover path (not OPERATOR) no button', async () => {
    renderCreate({ lookupBusinessByRegistrationNumber: vi.fn(async () => ({ items: [draft] })) }, { onContinue: vi.fn() })
    await paste('사업자등록번호', BRN)
    await press('등록 여부 확인')
    const box = await screen.findByRole('status', { name: '등록 여부 확인 결과' })
    expect(box).toHaveTextContent('가맹점 0개')
    expect(box).toHaveTextContent('임시저장 사업자에는 새 가맹점을 등록할 수 없습니다')
    expect(within(box).queryByRole('button', { name: '이 사업자로 가맹점 등록' })).toBeNull()
    document.body.innerHTML = ''
    renderCreate({ lookupBusinessByRegistrationNumber: vi.fn(async () => ({ items: [registered] })) })
    await paste('사업자등록번호', BRN)
    await press('등록 여부 확인')
    expect(within(await screen.findByRole('status', { name: '등록 여부 확인 결과' })).queryByRole('button', { name: '이 사업자로 가맹점 등록' })).toBeNull()
  })

  it('a merchant registration in progress asks first (새로 시작 → handover); a locked one only warns', async () => {
    const onContinue = vi.fn()
    let state: HandoffState = 'inProgress'
    renderCreate({ lookupBusinessByRegistrationNumber: vi.fn(async () => ({ items: [registered] })) }, { onContinue, handoffState: () => state })
    await paste('사업자등록번호', BRN)
    await press('등록 여부 확인')
    const box = await screen.findByRole('status', { name: '등록 여부 확인 결과' })
    await user.click(within(box).getByRole('button', { name: '이 사업자로 가맹점 등록' }))
    expect(onContinue).not.toHaveBeenCalled()
    await user.click(within(screen.getByRole('group', { name: '가맹점 등록 새로 시작 확인' })).getByRole('button', { name: '새로 시작' }))
    expect(onContinue).toHaveBeenCalledTimes(1)
    state = 'locked'
    await user.click(within(box).getByRole('button', { name: '이 사업자로 가맹점 등록' }))
    expect(box).toHaveTextContent("가맹점 등록에 결과 확인이 필요한 단계가 있습니다")
    expect(onContinue).toHaveBeenCalledTimes(1)
  })

  it('save-time duplicate rejection: existing shows 가맹점 n개 and the same handover button', async () => {
    const onContinue = vi.fn()
    renderCreate({ createBusiness: vi.fn(async () => ({ outcome: 'REJECTED' as const, rejection: 'BUSINESS_REGISTRATION_NUMBER_DUPLICATE', replayed: false, existing: registered })) }, { onContinue })
    await confirmNumber()
    await user.click(screen.getByRole('radio', { name: '개인' }))
    await paste('상호', '데모 사업자')
    await press('임시저장')
    const alert = await screen.findByRole('alert')
    expect(alert).toHaveTextContent('기존 사업자 · ')
    expect(alert).toHaveTextContent('가맹점 3개')
    await user.click(within(alert).getByRole('button', { name: '이 사업자로 가맹점 등록' }))
    expect(onContinue).toHaveBeenCalledWith({ businessId: registered.businessId, name: '기존 사업자', registrationNumber: registered.registrationNumber })
  })
})

describe('BIZ-GUIDE-ALIGN-001 S3-2 — 등록 완료 뒤 다음 업무 안내(§5.4 T3-07)', () => {
  function renderDetail(detail: BusinessDetail, other: BusinessDetail, mark: boolean) {
    const memory = createScreenMemory()
    openBusinessIn(memory, detail.business.businessId)
    if (mark) markBusinessNextSteps(memory, detail.business.businessId)
    const api = fakeApi({
      searchBusinesses: vi.fn(async () => ({ items: [listItemOf(detail), listItemOf(other)], next: null })),
      businessDetail: vi.fn(async (id: string) => (id === detail.business.businessId ? detail : other)),
    })
    const view = render(<BusinessesScreen api={api} memory={memory} canEdit onContinue={vi.fn()} handoffState={() => 'empty'} newSubmissionId={ids()} />)
    return { api, view, memory }
  }

  it('after a REGISTERED transition the detail shows the notice once (status, 닫기); another business or leaving clears it; nothing in storage or the URL', async () => {
    const before = window.location.href
    const detail = individualRegisteredDetail(1, '새 사업자')
    const { memory, view } = renderDetail(detail, individualRegisteredDetail(2, '다른 사업자'), true)
    const notice = await screen.findByRole('status', { name: '다음 업무 안내' })
    expect(notice).toHaveTextContent(NEXT_STEPS_NOTICE)
    expect(within(notice).getByRole('button', { name: '계약 진행으로 이동' })).toBeInTheDocument()
    // 등록 완료가 진위확인·계약 승인이 아니라는 기존 문구는 그대로.
    expect(screen.getByText('등록 완료는 내부 기본정보 등록 완료를 뜻하며 진위확인·AML/KYB·계약 승인이 아닙니다.')).toBeInTheDocument()
    await user.click(within(notice).getByRole('button', { name: '닫기' }))
    expect(screen.queryByRole('status', { name: '다음 업무 안내' })).toBeNull()
    expect(memory.read('detail.nextSteps')).toBeNull()
    // 다시 표시하고 다른 사업자를 열면 사라진다.
    markBusinessNextSteps(memory, detail.business.businessId)
    openBusinessIn(memory, bizId(2))
    expect(memory.read('detail.nextSteps')).toBeUndefined()
    expect(storageIsEmpty()).toBe(true)
    expect(window.location.href).toBe(before)
    expect(domOccurrences(view.container, 'biz_')).toEqual([])
  })

  it('DRAFT completion from the detail form (REGISTERED transition) → the re-read detail shows the notice (임시저장·수정의 onSaved registered = false는 폼 시험이 고정)', async () => {
    const registeredNow = individualRegisteredDetail(2, '임시 사업자')
    const draftFull: BusinessDetail = { ...registeredNow, business: { ...registeredNow.business, registrationStatus: 'DRAFT' } }
    let current: BusinessDetail = draftFull
    const memory = createScreenMemory()
    openBusinessIn(memory, draftFull.business.businessId)
    const api = fakeApi({
      searchBusinesses: vi.fn(async () => ({ items: [listItemOf(draftFull)], next: null })),
      businessDetail: vi.fn(async () => current),
      updateBusiness: vi.fn(async () => commandSucceeded(draftFull.business.businessId)),
      completeBusinessRegistration: vi.fn(async () => {
        current = registeredNow
        return commandSucceeded(draftFull.business.businessId)
      }),
    })
    render(<BusinessesScreen api={api} memory={memory} canEdit onContinue={vi.fn()} handoffState={() => 'empty'} newSubmissionId={ids()} />)
    await screen.findByRole('region', { name: '사업자 정보 편집' })
    expect(screen.queryByRole('status', { name: '다음 업무 안내' })).toBeNull()
    // 새 등록 완료는 영업 담당자 필수(B4) — 시험 대역 후보(불투명 참조)를 고른다.
    await user.selectOptions(await screen.findByRole('combobox', { name: '영업 담당자' }), DEMO_SALES_MANAGER_REF)
    await press('등록 완료')
    await vi.waitFor(() => expect(api.completeBusinessRegistration).toHaveBeenCalledTimes(1))
    expect(await screen.findByRole('status', { name: '다음 업무 안내' })).toHaveTextContent(NEXT_STEPS_NOTICE)
    expect(storageIsEmpty()).toBe(true)
  })
})
