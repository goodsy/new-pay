import { describe, expect, it, vi } from 'vitest'
import { render, screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { BusinessProfileFormScreen } from './BusinessProfileFormScreen'
import { ApiError } from '../api/client'
import type { BusinessDetail } from '../api/adminApi'
import { createScreenMemory } from '../lib/screenMemory'
import { apiError, DEMO_SALES_MANAGER_REF, fakeApi, storageIsEmpty } from '../test/fakeApi'
import { adminManager, bizId, commandRejected, commandSucceeded, draftMinimalDetail, individualRegisteredDetail, withInternalManagers } from '../test/businessFixtures'

/**
 * ADMIN-BIZ-UI-FB-001 B4 사업자 폼의 영업 담당자·업무 담당자(명세 rev 0.3a §4.2·§4.6 — T4-13, 명시 Demo fixture):
 * - '영업 담당자' 고르기는 **새 등록 완료**(사업자 등록 · 임시저장 사업자 이어서 입력)에만, 필수 표기 † = 등록 완료 시 필수(B1 FormRow required="registration"). 등록 완료 사업자 수정에는 없다.
 * - 등록 완료(REGISTERED 생성·등록 완료) 본문에만 `salesManagerRef`(불투명 참조 — 계정 키 아님), 임시저장·수정 본문에는 키 없음(MASTER 지문 불변).
 * - 이미 지정된 임시저장 사업자는 비워 두고 등록 완료할 수 있다(현재 담당자 안내). 서버 NOT_ALLOWED는 칸 오류 + 목록 다시 받기. 저장 거절 REQUIRED·CHANGED는 한국어.
 * - 업무 담당자 1명: 2명 입력은 화면 검사 TOO_MANY와 같은 규칙(서버 복제), 1명은 늘 기본 담당자(본문 primary true).
 */
const user = userEvent.setup({ delay: null })
const BRN = '7781234566'
const press = async (name: string) => user.click(screen.getByRole('button', { name }))
const paste = async (label: string, value: string) => {
  const input = screen.getByLabelText(label)
  if ((input as HTMLInputElement).type === 'date') return user.type(input, value)
  await user.click(input)
  await user.paste(value)
}
const picker = () => screen.findByRole('combobox', { name: '영업 담당자' })
const labelOf = (el: HTMLElement) => document.querySelector(`label[for="${el.id}"]`)
function ids() {
  let n = 0
  return () => (++n).toString(16).padStart(32, '0')
}

async function createStep2(overrides: Parameters<typeof fakeApi>[0] = {}) {
  const api = fakeApi({ lookupBusinessByRegistrationNumber: vi.fn(async () => ({ items: [] })), ...overrides })
  render(<BusinessProfileFormScreen api={api} mode={{ kind: 'create' }} memory={createScreenMemory()} newSubmissionId={ids()} onSaved={vi.fn()} onOpenBusiness={vi.fn()} />)
  await paste('사업자등록번호', BRN)
  await press('등록 여부 확인')
  await screen.findByRole('region', { name: '사업자 정보' }) // 기대값 변경(D-GOV-038): 카드 이름 '회사' → '사업자 정보'
  return api
}
async function fillRequired(withName = true) {
  if (withName) {
    await user.click(screen.getByRole('radio', { name: '개인' }))
    await paste('상호', '데모 사업자')
  }
  for (const [label, value] of [
    ['개업일', '2026-01-01'], ['업태', '도소매'], ['종목', '전자상거래'], ['사업장 우편번호', '04524'], ['사업장 기본주소', '서울특별시 중구 세종대로 110'],
    ['대표자 1 이름', '홍길동'], ['사업체 전화(선택)', '0212345678'], ['업무 담당자 이름', '김담당'], ['업무 담당자 이메일', 'contact.demo@example.test'], ['업무 담당자 전화', '01012345678'],
  ] as const) await paste(label, value)
}
function renderEdit(detail: BusinessDetail, overrides: Parameters<typeof fakeApi>[0] = {}) {
  const api = fakeApi(overrides)
  render(<BusinessProfileFormScreen api={api} mode={{ kind: 'edit', detail }} memory={createScreenMemory()} newSubmissionId={ids()} onSaved={vi.fn()} onOpenBusiness={vi.fn()} />)
  return api
}

describe('ADMIN-BIZ-UI-FB-001 B4 — 사업자 등록의 영업 담당자(§4.6)', { timeout: 20_000 }, () => {
  it('create: the 영업 담당자 row is marked 등록 완료 시 필수 (†); 등록 완료 without a pick is blocked; with a pick the body carries salesManagerRef; 임시저장 never sends it', async () => {
    const createBusiness = vi.fn(async (..._args: unknown[]) => commandSucceeded(bizId(1)))
    const api = await createStep2({ createBusiness })
    const select = await picker()
    expect(labelOf(select)).toHaveAttribute('data-required', 'registration')
    expect(select).toHaveAccessibleDescription('활성 운영자 중에서 고릅니다(임시저장에는 보내지 않습니다).')
    await vi.waitFor(() => expect(within(select).getByRole('option', { name: 'Demo 영업 담당 (본인)' })).toBeInTheDocument())
    expect(api.listSalesManagers).toHaveBeenCalledTimes(1)
    await fillRequired()
    await press('등록 완료')
    expect(createBusiness).not.toHaveBeenCalled()
    expect(select).toHaveAccessibleDescription(/영업 담당자를 고르세요\(새 등록 완료 시 필수\)/)
    await user.selectOptions(select, DEMO_SALES_MANAGER_REF)
    await press('등록 완료')
    expect(createBusiness).toHaveBeenCalledTimes(1)
    expect(createBusiness.mock.calls[0]![0]).toMatchObject({ registrationStatus: 'REGISTERED', salesManagerRef: DEMO_SALES_MANAGER_REF })
    expect(JSON.stringify(createBusiness.mock.calls)).not.toMatch(/adm_|admin:/)
    expect(storageIsEmpty()).toBe(true)
  })

  it('create 임시저장 (DRAFT) sends no salesManagerRef even when one is picked (MASTER DRAFT body has no such key)', async () => {
    const createBusiness = vi.fn(async (..._args: unknown[]) => commandSucceeded(bizId(1)))
    await createStep2({ createBusiness })
    await user.click(screen.getByRole('radio', { name: '개인' }))
    await paste('상호', '임시 사업자')
    const select = await picker()
    await vi.waitFor(() => expect(within(select).getAllByRole('option')).toHaveLength(2))
    await user.selectOptions(select, DEMO_SALES_MANAGER_REF)
    await press('임시저장')
    expect(createBusiness).toHaveBeenCalledTimes(1)
    expect(createBusiness.mock.calls[0]![0]).not.toHaveProperty('salesManagerRef')
  })

  it('stored rejections REQUIRED / CHANGED read in Korean; a server NOT_ALLOWED marks the field, clears the pick and reloads the list', async () => {
    const createBusiness = vi.fn()
      .mockRejectedValueOnce(new ApiError(400, 'INVALID_INPUT', undefined, [{ path: 'salesManager', code: 'NOT_ALLOWED' }]))
      .mockResolvedValueOnce(commandRejected('BUSINESS_SALES_MANAGER_REQUIRED'))
    const api = await createStep2({ createBusiness })
    await fillRequired()
    let select = await picker()
    await vi.waitFor(() => expect(within(select).getAllByRole('option')).toHaveLength(2))
    await user.selectOptions(select, DEMO_SALES_MANAGER_REF)
    await press('등록 완료')
    await vi.waitFor(() => expect(api.listSalesManagers).toHaveBeenCalledTimes(2))
    select = await picker()
    expect(select).toHaveValue('')
    expect(select).toHaveAccessibleDescription(/고른 영업 담당자를 지정할 수 없습니다/)
    await vi.waitFor(() => expect(within(select).getAllByRole('option')).toHaveLength(2))
    await user.selectOptions(select, DEMO_SALES_MANAGER_REF)
    await press('등록 완료')
    expect(await screen.findByText(/새로 등록 완료하는 사업자는 영업 담당자를 지정해야 합니다/)).toBeInTheDocument()
  })

  it('the candidate list failing shows a retry, not a crash (403 → 운영자만)', async () => {
    await createStep2({ listSalesManagers: vi.fn().mockRejectedValueOnce(apiError(403, 'FORBIDDEN')).mockResolvedValue({ items: [], truncated: false }) })
    expect(await screen.findByRole('alert')).toHaveTextContent('영업 담당자는 운영자만 지정할 수 있습니다.')
    await press('다시 불러오기')
    await vi.waitFor(() => expect(screen.queryByRole('alert')).toBeNull())
  })
})

describe('ADMIN-BIZ-UI-FB-001 B4 — 이어서 입력(임시저장)·수정(§4.6)', { timeout: 20_000 }, () => {
  it('DRAFT with a current sales manager: hint shows it; 등록 완료 with the row left empty is allowed (no key sent)', async () => {
    const draft = withInternalManagers(draftMinimalDetail(2, '임시 사업자'), { salesManager: adminManager('영업 김'), latest: 1 })
    const completeBusinessRegistration = vi.fn(async (..._args: unknown[]) => commandSucceeded(bizId(2)))
    renderEdit(draft, { completeBusinessRegistration })
    const select = await picker()
    expect(labelOf(select)).toHaveAttribute('data-required', 'registration')
    expect(select).toHaveAccessibleDescription(/현재 영업 김 — 그대로 두려면 비워 두세요/)
    // 구분·상호는 그대로(중요정보 변경 없음 — 사유 칸 없음).
    await fillRequired(false)
    await press('등록 완료')
    expect(completeBusinessRegistration).toHaveBeenCalledTimes(1)
    expect(completeBusinessRegistration.mock.calls[0]![1]).not.toHaveProperty('salesManagerRef')
  })

  it('REGISTERED edit: no 영업 담당자 row (지정·변경은 상세 묶음); the update body has no salesManagerRef; one 업무 담당자 always primary', async () => {
    const updateBusiness = vi.fn(async (..._args: unknown[]) => commandSucceeded(bizId(1)))
    renderEdit(withInternalManagers(individualRegisteredDetail(), { salesManager: adminManager('영업 김'), required: true }), { updateBusiness })
    expect(screen.queryByRole('combobox', { name: '영업 담당자' })).toBeNull()
    expect(screen.queryByRole('region', { name: '영업 담당자' })).toBeNull()
    await user.clear(screen.getByLabelText('업무 담당자 이름'))
    await paste('업무 담당자 이름', '새담당')
    await press('저장')
    expect(updateBusiness).toHaveBeenCalledTimes(1)
    const body = updateBusiness.mock.calls[0]![1] as Record<string, unknown>
    expect(body).not.toHaveProperty('salesManagerRef')
    // 기대값 변경(BIZ-KYC-CONTACT-001 S2 — D-GOV-040 ⑥, §7.1): 본문 담당자 행에 roles(주 담당자 — 상세 역할 그대로).
    expect(body.contacts).toEqual([{ name: '새담당', email: 'contact.demo@example.test', phoneNumber: '01012345678', primary: true, roles: ['PRIMARY'] }])
  })
})
