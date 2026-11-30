import { describe, expect, it, vi } from 'vitest'
import { render, screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { BusinessProfileFormScreen } from './BusinessProfileFormScreen'
import type { BusinessChangeInput, BusinessCreateInput, BusinessDetail } from '../api/adminApi'
import { changeText, compactForm, contactRolesText, EMPTY_FORM, formOf, MAX_CONTACTS, validateForm } from '../lib/businessProfile'
import { createScreenMemory } from '../lib/screenMemory'
import { fakeApi } from '../test/fakeApi'
import { bizId, commandSucceeded, individualRegisteredDetail } from '../test/businessFixtures'

/**
 * BIZ-KYC-CONTACT-001 S2 **T2-08**(화면 — §4.2·§10.4·§10.5, D-GOV-040 ⑤⑥⑦⑧): 업무 담당자 여러 명·역할 체크(주 담당자·계약·정산·기술·보안).
 * - 본문: 담당자마다 roles(서버 선언 순서)·primary = roles ∋ PRIMARY.
 * - 화면 규칙(서버 복제): 역할 없음 ROLE_REQUIRED, 같은 사람 DUPLICATE, 등록 완료 주 담당자 없음 PRIMARY_CONTACT_REQUIRED, 최대 5명('담당자 추가' 비활성).
 * - 상세 → 폼: 저장된 역할 그대로, 이력 행 표시: 역할 문자열(`PRIMARY,SETTLEMENT`)·옛 primary.
 * 명시 Demo Fixture: 시험 입력 전용 사업자등록번호(실제 번호 아님)·individualRegisteredDetail(명시 Demo 값). 이름·연락처는 합성 값.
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
const role = (contact: string, name: string) => within(screen.getByRole('group', { name: `${contact} 역할` })).getByRole('checkbox', { name })
function ids() {
  let n = 0
  return () => (++n).toString(16).padStart(32, '0')
}

function renderCreate() {
  const createBusiness = vi.fn(async (_input: BusinessCreateInput) => commandSucceeded(bizId(1)))
  const api = fakeApi({ lookupBusinessByRegistrationNumber: vi.fn(async () => ({ items: [] })), createBusiness })
  render(<BusinessProfileFormScreen api={api} mode={{ kind: 'create' }} memory={createScreenMemory()} workspace newSubmissionId={ids()} onSaved={vi.fn()} onOpenBusiness={vi.fn()} />)
  return { createBusiness }
}
async function confirmNumber() {
  await paste('사업자등록번호', BRN)
  await press('등록 여부 확인')
  return screen.findByRole('region', { name: '사업자 정보' })
}
function renderEdit(detail: BusinessDetail) {
  const updateBusiness = vi.fn(async (_id: string, _input: BusinessChangeInput) => commandSucceeded(detail.business.businessId))
  render(<BusinessProfileFormScreen api={fakeApi({ updateBusiness })} mode={{ kind: 'edit', detail }} layout="detail" memory={createScreenMemory()} newSubmissionId={ids()} onSaved={vi.fn()} onOpenBusiness={vi.fn()} />)
  return { updateBusiness }
}

describe('BIZ-KYC-CONTACT-001 S2 — 업무 담당자 여러 명·역할(T2-08)', { timeout: 20_000 }, () => {
  it('임시저장: 두 번째 담당자(계약·정산) 추가 → 본문 roles는 선언 순서, primary는 roles ∋ PRIMARY', async () => {
    const { createBusiness } = renderCreate()
    await confirmNumber()
    await user.click(screen.getByRole('radio', { name: '개인' }))
    await paste('상호', '데모 사업자')
    await paste('업무 담당자 이름', '김담당')
    await paste('업무 담당자 이메일', 'contact.demo@example.test')
    await paste('업무 담당자 전화', '01012345678')
    expect(role('업무 담당자', '주 담당자')).toBeChecked()
    await press('담당자 추가')
    await paste('업무 담당자 2 이름', '이정산')
    await paste('업무 담당자 2 이메일', 'settle.demo@example.test')
    await paste('업무 담당자 2 전화', '0212340000')
    await user.click(role('업무 담당자 2', '정산'))
    await user.click(role('업무 담당자 2', '계약'))
    await press('임시저장')
    expect(createBusiness).toHaveBeenCalledTimes(1)
    expect(createBusiness.mock.calls[0]![0].contacts).toEqual([
      { name: '김담당', email: 'contact.demo@example.test', phoneNumber: '01012345678', primary: true, roles: ['PRIMARY'] },
      { name: '이정산', email: 'settle.demo@example.test', phoneNumber: '0212340000', primary: false, roles: ['CONTRACT', 'SETTLEMENT'] },
    ])
  })

  it('규칙: 역할 없음 → "역할을 1개 이상 고르세요.", 등록 완료에 주 담당자 없음 → 섹션 안내(미전송); 최대 5명이면 담당자 추가 비활성', async () => {
    const { createBusiness } = renderCreate()
    await confirmNumber()
    await paste('업무 담당자 이름', '김담당')
    await paste('업무 담당자 이메일', 'contact.demo@example.test')
    await paste('업무 담당자 전화', '01012345678')
    await press('담당자 추가')
    await paste('업무 담당자 2 이름', '이기술')
    await paste('업무 담당자 2 이메일', 'tech.demo@example.test')
    await paste('업무 담당자 2 전화', '0212340001')
    await user.click(screen.getByRole('radio', { name: '개인' }))
    await paste('상호', '데모 사업자')
    await press('임시저장')
    expect(createBusiness).not.toHaveBeenCalled()
    expect(screen.getByRole('group', { name: '업무 담당자 2 역할' })).toHaveAccessibleDescription('역할을 1개 이상 고르세요.')
    expect(screen.getByRole('group', { name: '업무 담당자 2 역할' })).toHaveAttribute('aria-invalid', 'true')
    // 역할을 고르면 그 칸 오류가 지워진다(고친 칸 — errorsAfterEdit).
    await user.click(role('업무 담당자 2', '기술'))
    expect(screen.getByRole('group', { name: '업무 담당자 2 역할' })).not.toHaveAttribute('aria-invalid')
    for (let i = 2; i < MAX_CONTACTS; i += 1) await press('담당자 추가')
    expect(screen.getByRole('button', { name: '담당자 추가' })).toBeDisabled()
    expect(screen.getAllByRole('group', { name: /^업무 담당자 [0-9] 역할$/ })).toHaveLength(MAX_CONTACTS)
  })

  it('수정: 저장된 역할을 체크로 보이고, 주 담당자를 해제해 저장하면 등록 완료 사업자는 PRIMARY_CONTACT_REQUIRED 안내(미전송) — 해제한 역할만 다시 고르면 저장', async () => {
    const detail: BusinessDetail = { ...individualRegisteredDetail(1), contacts: [{ name: '김담당', email: 'contact.demo@example.test', phoneNumber: '01012345678', primary: true, roles: ['PRIMARY', 'SETTLEMENT'] }] }
    const { updateBusiness } = renderEdit(detail)
    expect(role('업무 담당자', '주 담당자')).toBeChecked()
    expect(role('업무 담당자', '정산')).toBeChecked()
    expect(role('업무 담당자', '보안')).not.toBeChecked()
    await user.click(role('업무 담당자', '주 담당자'))
    await press('저장')
    expect(updateBusiness).not.toHaveBeenCalled()
    expect(screen.getByRole('region', { name: '업무 담당자' })).toHaveTextContent('등록 완료에는 주 담당자 1명 이상이 필요합니다')
    await user.click(role('업무 담당자', '주 담당자'))
    await user.click(role('업무 담당자', '보안'))
    await press('저장')
    expect(updateBusiness).toHaveBeenCalledTimes(1)
    expect(updateBusiness.mock.calls[0]![1].contacts).toEqual([
      { name: '김담당', email: 'contact.demo@example.test', phoneNumber: '01012345678', primary: true, roles: ['PRIMARY', 'SETTLEMENT', 'SECURITY'] },
    ])
  })
})

describe('BIZ-KYC-CONTACT-001 S2 — 화면 규칙·표시 복제(lib)', () => {
  const contact = (name: string, roles: string[], email = `c${name.length}x${roles.length}@example.test`) => ({ name, email, phoneNumber: '01012345678', primary: roles.includes('PRIMARY'), roles })
  it('validateForm: 같은 사람 DUPLICATE·역할 없음 ROLE_REQUIRED(모든 상태)·주 담당자 여러 명 허용·사업체 전화 선택; 6명 TOO_MANY', () => {
    const base = { ...EMPTY_FORM, businessType: 'INDIVIDUAL', displayName: '상호' }
    const errors = (contacts: ReturnType<typeof contact>[], target: 'DRAFT' | 'REGISTERED' = 'DRAFT') =>
      validateForm(compactForm({ ...base, contacts }), BRN, target).map((e) => `${e.path}:${e.code}`).filter((e) => e.startsWith('contacts'))
    expect(errors([contact('김', ['PRIMARY'], 'same@example.test'), contact('김', ['TECHNICAL'], 'same@example.test')])).toEqual(['contacts[1].name:DUPLICATE'])
    expect(errors([contact('김', [])])).toEqual(['contacts[0].roles:ROLE_REQUIRED'])
    expect(errors([contact('김', ['PRIMARY'], 'k@example.test'), contact('이', ['PRIMARY'], 'l@example.test')], 'REGISTERED')).toEqual([])
    expect(errors([contact('이', ['SETTLEMENT'])], 'REGISTERED')).toEqual(['contacts:PRIMARY_CONTACT_REQUIRED'])
    expect(errors([1, 2, 3, 4, 5, 6].map((i) => contact(`담당${i}`, ['PRIMARY'], `c${i}@example.test`)))).toEqual(['contacts:TOO_MANY'])
    expect(validateForm(compactForm({ ...base, contacts: [contact('김', ['PRIMARY'])] }), BRN, 'REGISTERED').map((e) => e.path)).not.toContain('registration.phoneNumber')
  })
  it('상세 → 폼: 역할 그대로(정규 순서), roles 없는 옛 문서는 primary에서; 표시 문구와 이력 행(역할 문자열)', () => {
    const detail: BusinessDetail = { ...individualRegisteredDetail(1), contacts: [{ name: '김', email: 'a@example.test', phoneNumber: '01012345678', primary: true, roles: ['SETTLEMENT', 'PRIMARY'] }, { name: '이', email: 'b@example.test', phoneNumber: '01012345679', primary: false }] }
    expect(formOf(detail).contacts.map((c) => c.roles)).toEqual([['SETTLEMENT', 'PRIMARY'], []])
    expect(contactRolesText(['SECURITY', 'PRIMARY', 'CONTRACT'])).toBe('주 담당자·계약·보안')
    expect(changeText({ field: 'contacts', ended: [{ name: '김**', email: 'a***@e***.test', phoneNumber: '****5678', primary: true, order: 1 }],
      added: [{ name: '김**', email: 'a***@e***.test', phoneNumber: '****5678', primary: true, roles: 'PRIMARY,SETTLEMENT', order: 1 }] }))
      .toBe('업무 담당자: 종료 김** a***@e***.test ****5678 (주 담당자) / 추가 김** a***@e***.test ****5678 (주 담당자·정산)')
  })
})
