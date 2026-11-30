import { describe, expect, it, vi } from 'vitest'
import { render, screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { BusinessProfileFormScreen } from './BusinessProfileFormScreen'
import type { BusinessChangeInput, BusinessCreateInput, BusinessDetail } from '../api/adminApi'
import { createScreenMemory } from '../lib/screenMemory'
import { fakeApi } from '../test/fakeApi'
import { bizId, commandSucceeded, individualRegisteredDetail } from '../test/businessFixtures'

/**
 * BIZ-KYC-CONTACT-001 S1(§10.1·§14 T1-01 — D-GOV-038 ①③④⑤, 화면만 — 본문·API·서버 규칙 불변):
 * - 카드 이름 '회사' → '사업자 정보'. 2열 줄 짝: 구분|번호 · 상호|영문 상호 · (법인번호)|개업일, 업태·종목 한 행, 사업장 주소 전체 폭.
 * - 사업체 전화·이메일은 사업자 정보 카드에서 빠져 담당자 영역 '사업체 연락처(선택)' 한 줄로(S1 시점 등록 완료 규칙 그대로 — 사업체 전화 † 유지, S2에서 제거).
 * - 같은 입력 → 같은 요청 본문(바이트 동일 — 아래 골든은 변경 전 HEAD f42dd86 코드가 보낸 본문 그대로).
 * 명시 Demo Fixture: 시험 입력 전용 사업자등록번호(실제 번호 아님)·individualRegisteredDetail(명시 Demo 값).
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
function ids() {
  let n = 0
  return () => (++n).toString(16).padStart(32, '0')
}

function renderCreate() {
  const createBusiness = vi.fn(async (_input: BusinessCreateInput) => commandSucceeded(bizId(1)))
  const api = fakeApi({ lookupBusinessByRegistrationNumber: vi.fn(async () => ({ items: [] })), createBusiness })
  const view = render(<BusinessProfileFormScreen api={api} mode={{ kind: 'create' }} memory={createScreenMemory()} workspace newSubmissionId={ids()} onSaved={vi.fn()} onOpenBusiness={vi.fn()} />)
  return { createBusiness, view }
}
async function confirmNumber() {
  await paste('사업자등록번호', BRN)
  await press('등록 여부 확인')
  return screen.findByRole('region', { name: '사업자 정보' })
}
function renderEdit(detail: BusinessDetail) {
  const updateBusiness = vi.fn(async (_id: string, _input: BusinessChangeInput) => commandSucceeded(detail.business.businessId))
  const view = render(<BusinessProfileFormScreen api={fakeApi({ updateBusiness })} mode={{ kind: 'edit', detail }} layout="detail" memory={createScreenMemory()} newSubmissionId={ids()} onSaved={vi.fn()} onOpenBusiness={vi.fn()} />)
  return { updateBusiness, view }
}
/** 칸 이름(폼 줄 label·라디오/읽기 줄 aria-hidden 이름). */
const nameOf = (row: Element) =>
  row.querySelector(':scope > label, :scope > span[aria-hidden], :scope > .fieldlabelgroup > label, :scope > .fieldlabelgroup > span[aria-hidden]')?.textContent?.trim() ?? ''

describe('BIZ-KYC-CONTACT-001 S1 — 사업자 정보 카드(D-GOV-038)', { timeout: 20_000 }, () => {
  it("카드 이름 '사업자 정보'(옛 '회사' 없음), 섹션 순서 그대로; 사업체 전화·이메일은 이 카드에 없다", async () => {
    renderCreate()
    const card = await confirmNumber()
    expect(screen.queryByRole('region', { name: '회사' })).toBeNull()
    expect(within(card).getByRole('heading', { level: 3 })).toHaveTextContent('사업자 정보')
    expect(Array.from(document.querySelectorAll('form section[aria-label]')).map((s) => s.getAttribute('aria-label'))).toEqual(['사업자 정보', '대표자', '업무 담당자', '영업 담당자'])
    expect(within(card).queryByLabelText('사업체 전화(선택)')).toBeNull()
    expect(within(card).queryByLabelText('사업체 이메일(선택)')).toBeNull()
  })

  it('2열 줄 짝: 구분|번호 · 상호|영문 상호 · 법인번호|개업일(개인은 개업일 + 빈 칸 장식) · 업태|종목 한 행 · 주소 전체 폭', async () => {
    renderCreate()
    const card = await confirmNumber()
    const grid = card.querySelector('.bizinfo')!
    expect(grid).not.toBeNull()
    // 줄 짝 = grid 자식 순서(2열 — 왼쪽, 오른쪽 차례). 빈 칸 장식은 aria-hidden.
    const cells = () => Array.from(grid.children).map((c) => (c.getAttribute('aria-hidden') === 'true' && c.children.length === 0 ? '—' : nameOf(c.matches('.fieldrow, [role]') ? c : c.querySelector('.fieldrow')!)))
    expect(cells().slice(0, 6)).toEqual(['사업체 구분', '사업자등록번호', '상호', '영문 상호(선택)', '개업일', '—'])
    await user.click(screen.getByRole('radio', { name: '법인' }))
    expect(cells().slice(0, 6)).toEqual(['사업체 구분', '사업자등록번호', '상호', '영문 상호(선택)', '법인등록번호', '개업일'])
    // 업태·종목은 같은 행(나란히) — 두 칸이 한 묶음(목록 오류 표시) 안, 업태가 새 행 첫 칸.
    const categories = grid.querySelector('[data-category-row]')!
    expect(Array.from(categories.querySelectorAll('.fieldrow')).map(nameOf)).toEqual(['업태', '종목'])
    expect(categories.children[0]).toHaveClass('lg:col-start-1')
    // 주소는 2열 전체 폭(마지막 칸).
    const address = grid.lastElementChild!
    expect(address).toHaveClass('lg:col-span-2')
    expect(Array.from(address.querySelectorAll('.fieldrow')).map(nameOf)).toEqual(['사업장 우편번호', '사업장 기본주소', '사업장 상세주소(선택)'])
  })

  it("사업체 전화·이메일 = 담당자 영역 '사업체 연락처(선택)' 한 줄(두 칸); 사업체 전화 † 유지(S1 — 등록 완료 규칙 그대로)", async () => {
    renderCreate()
    await confirmNumber()
    const contacts = screen.getByRole('region', { name: '업무 담당자' })
    const line = within(contacts).getByRole('group', { name: '사업체 연락처(선택)' })
    expect(line).toHaveTextContent('사업체 연락처(선택)')
    expect(Array.from(line.querySelectorAll('.fieldrow')).map(nameOf)).toEqual(['사업체 전화(선택)', '사업체 이메일(선택)'])
    expect(line.querySelector('.lg\\:grid-cols-2')).not.toBeNull()
    // 기대값 변경(BIZ-KYC-CONTACT-001 S2 — D-GOV-040 ①, §10.1): 사업체 전화는 선택 — † 제거·이름 '(선택)'.
    const phoneName = document.querySelector(`label[for="${within(line).getByLabelText('사업체 전화(선택)').id}"]`)!
    expect(phoneName).not.toHaveAttribute('data-required')
    expect(document.querySelector(`label[for="${within(line).getByLabelText('사업체 이메일(선택)').id}"]`)).not.toHaveAttribute('data-required')
  })

  // 기대값 변경(BIZ-KYC-CONTACT-001 S2 — D-GOV-040 ①): 사업체 전화 누락은 더 오류가 아니다(선택) — 형식 오류는 옮긴 칸에 그대로 표시.
  it('등록 완료 검사: 사업체 전화 누락은 오류 아님(S2 — 선택), 형식 오류는 옮긴 칸에 그대로 표시(aria-invalid)', async () => {
    renderCreate()
    await confirmNumber()
    await user.click(screen.getByRole('radio', { name: '개인' }))
    await paste('상호', '데모 사업자')
    await press('등록 완료')
    const line = screen.getByRole('group', { name: '사업체 연락처(선택)' })
    expect(within(line).getByLabelText('사업체 전화(선택)')).not.toHaveAttribute('aria-invalid')
    // 업태·종목 누락은 목록 오류(categories) — 한 행 묶음에 표시(이동 대상), 칸 자체는 표시 안 함(기존 규칙 그대로).
    const card = screen.getByRole('region', { name: '사업자 정보' })
    expect(card.querySelector('[data-category-row]')).toHaveAttribute('data-invalid-group', 'true')
    expect(within(card).getByLabelText('업태')).not.toHaveAttribute('aria-invalid')
    await paste('사업체 전화(선택)', '9123')
    await press('등록 완료')
    expect(within(line).getByLabelText('사업체 전화(선택)')).toHaveAttribute('aria-invalid', 'true')
  })

  it('수정·상세 배치도 같은 카드·같은 줄(공용 fieldSections)', () => {
    renderEdit(individualRegisteredDetail(1))
    const card = screen.getByRole('region', { name: '사업자 정보' })
    expect(card.querySelector('.bizinfo')).not.toBeNull()
    expect(within(card).queryByLabelText('사업체 전화(선택)')).toBeNull()
    const line = within(screen.getByRole('region', { name: '업무 담당자' })).getByRole('group', { name: '사업체 연락처(선택)' })
    expect(within(line).getByLabelText('사업체 전화(선택)')).toHaveValue('02-1234-5678')
  })
})

describe('BIZ-KYC-CONTACT-001 S1 — 요청 본문 바이트 불변(T1-01)', { timeout: 20_000 }, () => {
  it('등록 임시저장: 같은 입력 → 변경 전과 같은 본문', async () => {
    const { createBusiness } = renderCreate()
    await confirmNumber()
    await user.click(screen.getByRole('radio', { name: '법인' }))
    await paste('상호', '데모 사업자')
    await paste('영문 상호(선택)', 'Demo Biz')
    await paste('법인등록번호', '1101111234567')
    await paste('개업일', '2026-01-02')
    await paste('업태', '도소매')
    await paste('종목', '전자상거래')
    await paste('사업장 우편번호', '04524')
    await paste('사업장 기본주소', '서울특별시 중구 세종대로 110')
    await paste('대표자 1 이름', '홍길동')
    await paste('업무 담당자 이름', '김담당')
    await paste('업무 담당자 이메일', 'contact.demo@example.test')
    await paste('업무 담당자 전화', '01012345678')
    await paste('사업체 전화(선택)', '0212345678')
    await paste('사업체 이메일(선택)', 'biz.demo@example.test')
    await press('임시저장')
    expect(createBusiness).toHaveBeenCalledTimes(1)
    expect(JSON.stringify(createBusiness.mock.calls[0]![0])).toBe(CREATE_GOLDEN)
  })

  it('수정 저장: 사업체 전화·이메일 변경 → 변경 전과 같은 본문', async () => {
    const { updateBusiness } = renderEdit(individualRegisteredDetail(1))
    await user.clear(field('사업체 전화(선택)'))
    await paste('사업체 전화(선택)', '0298765432')
    await paste('사업체 이메일(선택)', 'biz.demo@example.test')
    await press('저장')
    expect(updateBusiness).toHaveBeenCalledTimes(1)
    expect(updateBusiness.mock.calls[0]![0]).toBe(bizId(1))
    expect(JSON.stringify(updateBusiness.mock.calls[0]![1])).toBe(UPDATE_GOLDEN)
  })
})

/** 골든(변경 전 HEAD f42dd86 코드가 같은 입력으로 보낸 본문 — 그대로 캡처). */
// 기대값 변경(BIZ-KYC-CONTACT-001 S2 — D-GOV-040 ⑥, §6.2): 담당자 행에 `roles`(정규 순서) 추가 — 그 밖 바이트는 S1 골든 그대로.
const CREATE_GOLDEN = '{"submissionId":"00000000000000000000000000000001","registrationStatus":"DRAFT","registrationNumber":"7781234566","businessType":"CORPORATION","displayName":"데모 사업자","registration":{"corporateRegistrationNumber":"1101111234567","openingDate":"2026-01-02","countryCode":"KR","englishName":"Demo Biz","phoneNumber":"0212345678","email":"biz.demo@example.test"},"representatives":[{"name":"홍길동","representativeType":"SOLE"}],"categories":[{"categoryType":"BUSINESS_TYPE","name":"도소매"},{"categoryType":"BUSINESS_ITEM","name":"전자상거래"}],"addresses":[{"addressType":"REGISTERED","postalCode":"04524","baseAddress":"서울특별시 중구 세종대로 110","detailAddress":null}],"contacts":[{"name":"김담당","email":"contact.demo@example.test","phoneNumber":"01012345678","primary":true,"roles":["PRIMARY"]}]}'
const UPDATE_GOLDEN = '{"submissionId":"00000000000000000000000000000001","version":3,"reason":null,"businessType":"INDIVIDUAL","displayName":"데모 사업자","registration":{"corporateRegistrationNumber":null,"openingDate":"2026-01-01","countryCode":"KR","englishName":null,"phoneNumber":"0298765432","email":"biz.demo@example.test"},"representatives":[{"name":"홍길동","representativeType":"SOLE"}],"categories":[{"categoryType":"BUSINESS_TYPE","name":"도소매"},{"categoryType":"BUSINESS_ITEM","name":"전자상거래"}],"addresses":[{"addressType":"REGISTERED","postalCode":"04524","baseAddress":"서울특별시 중구 세종대로 110","detailAddress":"데모동 101호"}],"contacts":[{"name":"김담당","email":"contact.demo@example.test","phoneNumber":"01012345678","primary":true,"roles":["PRIMARY"]}]}'
