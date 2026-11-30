import { describe, expect, it, vi } from 'vitest'
import { render, screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { App } from './App'
import type { AdminApi, Me } from './api/adminApi'
import { DEMO_SALES_MANAGER_REF, fakeApi } from './test/fakeApi'
import { bizId, commandSucceeded, individualRegisteredDetail, listItemOf } from './test/businessFixtures'

/**
 * BIZ-GUIDE-ALIGN-001 §5.4 T3-07(App 연결 — 리뷰 NIT-4): 사업자 등록 탭에서 REGISTERED 생성이 성공하면 사업자 조회 상세 상단에 다음 업무 안내가 보이고,
 * 다른 탭으로 갔다 돌아오면 사라진다(App 메모리만 — URL·저장소 없음). 시험 값은 명시 Demo fixture.
 */
const user = userEvent.setup({ delay: null })
const BRN = '7781234566'
const DETAIL = individualRegisteredDetail(1, '데모 사업자')

describe('App — 등록 완료 뒤 다음 업무 안내(§5.4)', { timeout: 30_000 }, () => {
  it('REGISTERED create → the detail shows the next-steps notice; switching tabs and back clears it', async () => {
    const api = fakeApi({
      me: vi.fn(async (): Promise<Me> => ({ actorId: 'adm_01JC00000000000000000000V3', displayName: '운영자', roles: ['OPERATOR'] })),
      approvals: vi.fn(async () => ({ approvals: [] })),
      searchBusinesses: vi.fn(async () => ({ items: [listItemOf(DETAIL)], next: null })),
      businessDetail: vi.fn(async () => DETAIL),
      lookupBusinessByRegistrationNumber: vi.fn(async () => ({ items: [] })),
      createBusiness: vi.fn(async () => commandSucceeded(bizId(1))),
      merchantSearch: vi.fn(async () => ({ items: [], nextCursor: null })),
    } as Partial<AdminApi>)
    render(<App api={api} />)
    await user.click(within(await screen.findByRole('navigation', { name: '메뉴' })).getByRole('button', { name: '사업자·가맹점' }))
    await user.click(screen.getByRole('tab', { name: '사업자' }))
    await user.click(await screen.findByRole('button', { name: '＋ 사업자 등록' }))
    const paste = async (label: string, value: string) => {
      const input = screen.getByLabelText(label)
      if ((input as HTMLInputElement).type === 'date') return user.type(input, value)
      await user.click(input)
      await user.paste(value)
    }
    await paste('사업자등록번호', BRN)
    await user.click(screen.getByRole('button', { name: '등록 여부 확인' }))
    await screen.findByRole('region', { name: '사업자 정보' }) // 기대값 변경(D-GOV-038): 카드 이름 '회사' → '사업자 정보'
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
    await user.selectOptions(await screen.findByRole('combobox', { name: '영업 담당자' }), DEMO_SALES_MANAGER_REF)
    await user.click(screen.getByRole('button', { name: '등록 완료' }))
    expect(await screen.findByRole('status', { name: '다음 업무 안내' })).toBeInTheDocument()
    await user.click(screen.getByRole('tab', { name: '가맹점' }))
    await user.click(screen.getByRole('tab', { name: '사업자' }))
    await screen.findByRole('region', { name: '사업자 상세' })
    expect(screen.queryByRole('status', { name: '다음 업무 안내' })).toBeNull()
  })
})
