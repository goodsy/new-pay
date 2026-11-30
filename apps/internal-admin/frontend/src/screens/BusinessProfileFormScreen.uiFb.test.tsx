import { describe, expect, it, vi } from 'vitest'
import { render, screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { readFileSync } from 'node:fs'
import { BusinessProfileFormScreen } from './BusinessProfileFormScreen'
import type { BusinessDetail } from '../api/adminApi'
import { createScreenMemory } from '../lib/screenMemory'
import { fakeApi } from '../test/fakeApi'
import { bizId, commandSucceeded, draftMinimalDetail, individualRegisteredDetail } from '../test/businessFixtures'

/**
 * ADMIN-BIZ-UI-FB-001 B1(사용자 Demo 검토 2026-11-29 — Coordinator 결정 가역 화면 세부, 명시 Demo fixture·운영값 아님):
 * ② 필수 표기: 늘 필수(사업체 구분·사업자등록번호·상호) = '*'(대체 글자 "필수"), 등록 완료 때만 필수(개업일·사업체 전화·법인등록번호·사업장 주소·대표자·업태·종목·담당자) = '†'
 *    (대체 글자 "등록 완료 시 필수") + 범례. 이름(label 글자)·설명은 그대로 — 판정은 화면 규칙·서버 그대로.
 * ③ 업태·종목 = 입력 1칸씩(이름 '업태'·'종목'), 행 추가·삭제 없음. 저장 구조는 목록 그대로 — 기존 다건이면 첫 값 + 나머지 읽기 안내, 저장 때 나머지를 그대로 보낸다.
 * ⑥ 칸을 고치면 그 칸 오류를 바로 지우고, 목록 오류(섹션)도 그 목록 행이 바뀌면 지운다. 칸 오류가 하나도 남지 않으면 요약 오류도 지운다.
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
  const api = fakeApi({ lookupBusinessByRegistrationNumber: vi.fn(async () => ({ items: [] })), createBusiness: vi.fn(async () => commandSucceeded(bizId(1))) })
  render(<BusinessProfileFormScreen api={api} mode={{ kind: 'create' }} memory={createScreenMemory()} newSubmissionId={ids()} onSaved={vi.fn()} onOpenBusiness={vi.fn()} />)
  return { api }
}
async function confirmNumber() {
  await paste('사업자등록번호', BRN)
  await press('등록 여부 확인')
  await screen.findByRole('region', { name: '사업자 정보' }) // 기대값 변경(D-GOV-038): 카드 이름 '회사' → '사업자 정보'
}
function renderEdit(detail: BusinessDetail) {
  const api = fakeApi({ updateBusiness: vi.fn(async () => commandSucceeded(detail.business.businessId)) })
  render(<BusinessProfileFormScreen api={api} mode={{ kind: 'edit', detail }} layout="detail" memory={createScreenMemory()} newSubmissionId={ids()} onSaved={vi.fn()} onOpenBusiness={vi.fn()} onBack={vi.fn()} />)
  return { api }
}
const markOf = (label: string) => {
  const name = document.querySelector(`label[for="${field(label).id}"]`)!
  expect(name.textContent, label).toBe(label)
  return name.getAttribute('data-required')
}

describe('ADMIN-BIZ-UI-FB-001 ② 필수 표기', () => {
  it('등록 폼: 늘 필수 = always, 등록 완료 때만 필수 = registration, 선택 칸은 표기 없음; 이름 글자·범례', async () => {
    renderCreate()
    // 1단계 번호 칸도 늘 필수.
    expect(markOf('사업자등록번호')).toBe('always')
    await confirmNumber()
    await user.click(screen.getByRole('radio', { name: '법인' }))
    expect(markOf('상호')).toBe('always')
    const type = screen.getByRole('radiogroup', { name: '사업체 구분' })
    expect(type).toHaveAttribute('aria-required', 'true')
    expect(type.firstElementChild).toHaveAttribute('data-required', 'always')
    expect(screen.getByRole('group', { name: '사업자등록번호' }).firstElementChild).toHaveAttribute('data-required', 'always')
    // 기대값 변경(BIZ-KYC-CONTACT-001 S2 — D-GOV-040 ①): 사업체 전화는 선택(표기 없음), 업무 담당자 역할 줄에 †(주 담당자 1명 이상).
    for (const label of ['개업일', '법인등록번호', '사업장 우편번호', '사업장 기본주소', '대표자 1 이름', '업태', '종목', '업무 담당자 이름', '업무 담당자 이메일', '업무 담당자 전화']) {
      expect(markOf(label), label).toBe('registration')
    }
    expect(markOf('사업체 전화(선택)')).toBeNull()
    // 기대값 변경(사용자 요청 2026-11-30 — 등록 = 상세 편집 배치, 국가 줄 없음): 남은 선택 칸 단언은 그대로.
    expect(screen.queryByLabelText('국가')).toBeNull()
    for (const label of ['영문 상호(선택)', '사업체 이메일(선택)', '사업장 상세주소(선택)']) expect(markOf(label), label).toBeNull()
    const legend = screen.getByRole('note', { name: '필수 표기' })
    expect(legend).toHaveTextContent('* 필수 · † 등록 완료 시 필수')
  })

  it('수정 폼(상세 배치)에도 같은 표기와 범례', () => {
    renderEdit(individualRegisteredDetail(1))
    expect(markOf('상호')).toBe('always')
    expect(markOf('개업일')).toBe('registration')
    expect(screen.getByRole('note', { name: '필수 표기' })).toBeInTheDocument()
  })

  it('workspace.css: 표기 기호와 대체 글자("필수"·"등록 완료 시 필수") — 토큰 색만', () => {
    const css = readFileSync('src/workspace.css', 'utf8')
    // 리뷰 N-3: 대체 글자 문법을 모르는 브라우저용 기호만 선언이 먼저(같은 규칙 안 — 뒤 선언이 이해되면 이긴다).
    expect(css).toContain('[data-required="always"]::after{content:"*";content:"*" / " 필수";color:var(--ds-tone-danger-fg)}')
    expect(css).toContain('[data-required="registration"]::after{content:"†";content:"†" / " 등록 완료 시 필수";color:var(--ds-text-muted)}')
  })
})

describe('ADMIN-BIZ-UI-FB-001 ③ 업태·종목 한 칸', () => {
  it('등록 폼: 업태·종목 입력 1칸씩, 추가·삭제 버튼 없음; 넣은 값은 목록 한 개로 보낸다', async () => {
    const { api } = renderCreate()
    await confirmNumber()
    expect(screen.getAllByLabelText(/^업태/)).toHaveLength(1)
    expect(screen.getAllByLabelText(/^종목/)).toHaveLength(1)
    expect(screen.queryByRole('button', { name: /^(업태|종목)/ })).toBeNull()
    await user.click(screen.getByRole('radio', { name: '개인' }))
    await paste('상호', '데모 사업자')
    await paste('업태', '도소매')
    await press('임시저장')
    const body = vi.mocked(api.createBusiness).mock.calls[0]![0]
    expect(body.categories).toEqual([{ categoryType: 'BUSINESS_TYPE', name: '도소매' }])
  })

  it('기존 다건: 첫 값만 칸에, 나머지는 읽기 안내 — 다른 칸만 고쳐 저장하면 나머지를 그대로 보낸다(지우지 않는다)', async () => {
    const detail: BusinessDetail = {
      ...individualRegisteredDetail(1),
      categories: [
        { categoryType: 'BUSINESS_TYPE', name: '도소매' }, { categoryType: 'BUSINESS_TYPE', name: '서비스' }, { categoryType: 'BUSINESS_TYPE', name: '제조' },
        { categoryType: 'BUSINESS_ITEM', name: '전자상거래' },
      ],
    }
    const { api } = renderEdit(detail)
    expect(field('업태')).toHaveValue('도소매')
    expect(screen.getByRole('note', { name: '기존 업태' })).toHaveTextContent('기존 업태 2개 더 있음: 서비스, 제조')
    expect(screen.queryByRole('note', { name: '기존 종목' })).toBeNull()
    await paste('사업체 이메일(선택)', 'biz.demo@example.test')
    await press('저장')
    const body = vi.mocked(api.updateBusiness).mock.calls[0]![1]
    expect(body.categories).toEqual(detail.categories)
  })

  it('첫 값을 바꾸면 첫 값만 바뀌고 나머지는 그대로', async () => {
    const detail: BusinessDetail = {
      ...individualRegisteredDetail(1),
      categories: [{ categoryType: 'BUSINESS_TYPE', name: '도소매' }, { categoryType: 'BUSINESS_TYPE', name: '서비스' }, { categoryType: 'BUSINESS_ITEM', name: '전자상거래' }],
    }
    const { api } = renderEdit(detail)
    await user.clear(field('업태'))
    await paste('업태', '소매')
    await press('저장')
    expect(vi.mocked(api.updateBusiness).mock.calls[0]![1].categories).toEqual([
      { categoryType: 'BUSINESS_TYPE', name: '소매' }, { categoryType: 'BUSINESS_TYPE', name: '서비스' }, { categoryType: 'BUSINESS_ITEM', name: '전자상거래' },
    ])
  })
})

describe('ADMIN-BIZ-UI-FB-001 ⑥ 고친 칸의 오류는 바로 지운다', () => {
  it('등록 완료 검사 뒤 상호를 넣으면 상호 오류만 지우고 개업일 오류는 남는다; 업태를 넣으면 사업 내용 목록 오류도 지운다', async () => {
    renderCreate()
    await confirmNumber()
    await user.click(screen.getByRole('radio', { name: '개인' }))
    await press('등록 완료')
    expect(field('상호')).toHaveAccessibleDescription('필수 입력입니다.')
    expect(field('개업일')).toHaveAccessibleDescription('필수 입력입니다.')
    // 기대값 변경(사용자 요청 2026-11-30 — 등록 = 상세 편집 배치): 업태·종목 목록 오류는 '회사' 섹션에.
    const content = screen.getByRole('region', { name: '사업자 정보' }) // 기대값 변경(D-GOV-038): 카드 이름 '회사' → '사업자 정보'
    expect(content).toHaveTextContent('업태와 종목을 각각 1개 이상 입력하세요.')
    await paste('상호', '데모')
    expect(field('상호')).not.toHaveAccessibleDescription('필수 입력입니다.')
    expect(field('개업일')).toHaveAccessibleDescription('필수 입력입니다.')
    await paste('업태', '도소매')
    expect(content).not.toHaveTextContent('업태와 종목을 각각 1개 이상 입력하세요.')
    expect(screen.getByRole('alert')).toHaveTextContent('입력을 확인하세요')
  })

  it('사업체 구분을 고르면 그 오류를 지우고, 칸 오류가 하나도 남지 않으면 요약 오류도 지운다', async () => {
    renderCreate()
    await confirmNumber()
    await paste('상호', '임시 사업자')
    await press('임시저장')
    const type = screen.getByRole('radiogroup', { name: '사업체 구분' })
    expect(type).toHaveAccessibleDescription('필수 입력입니다.')
    expect(screen.getByRole('alert')).toHaveTextContent('입력을 확인하세요')
    await user.click(within(type).getByRole('radio', { name: '개인' }))
    expect(type).not.toHaveAccessibleDescription('필수 입력입니다.')
    expect(screen.queryByRole('alert')).toBeNull()
  })

  it('대표자 행을 고치면 그 행 오류와 대표자 목록 오류를 지운다', async () => {
    renderCreate()
    await confirmNumber()
    await user.click(screen.getByRole('radio', { name: '개인' }))
    await press('등록 완료')
    const reps = screen.getByRole('region', { name: '대표자' })
    expect(reps).toHaveTextContent('필수 입력입니다.')
    await paste('대표자 1 이름', '홍길동')
    expect(reps).not.toHaveTextContent('필수 입력입니다.')
  })
})

describe('ADMIN-BIZ-UI-FB-001 리뷰 N-2·N-7 — 조건부 필수 표기', () => {
  // 기대값 변경(BIZ-KYC-CONTACT-001 S2 — D-GOV-040 ①): 사업체 전화는 선택 — † 표기도 없다(도움말 글자 없음은 그대로).
  it('N-7: 사업체 전화(S2부터 선택)는 표기 없음 — "등록 완료 시 필수" 도움말 글자도 없다', () => {
    renderEdit(individualRegisteredDetail(1))
    expect(markOf('사업체 전화(선택)')).toBeNull()
    expect(field('사업체 전화(선택)')).not.toHaveAccessibleDescription('등록 완료 시 필수')
  })

  it('N-2: 중요정보 변경(2인 경로)이면 사유 및 비고·근거 참조에 * 표기, 일반 변경의 선택 칸에는 없음', async () => {
    renderEdit(individualRegisteredDetail(1))
    await paste('사업체 이메일(선택)', 'biz.demo@example.test')
    // 등록 완료 사업자의 일반 변경 = 선택 사유 칸(표기 없음). 근거 참조 칸은 2인 경로에서만 보인다.
    expect(markOf('사유 및 비고(선택)')).toBeNull()
    await user.clear(field('상호'))
    await paste('상호', '데모 사업자 새 상호')
    expect(markOf('사유 및 비고')).toBe('always')
    expect(markOf('근거 참조')).toBe('always')
  })

  it('N-2: 이력 없는 임시저장(1인 경로)의 중요 변경은 사유만 * — 근거 참조는 선택(표기 없음)', async () => {
    renderEdit({ ...draftMinimalDetail(2), registration: { ...draftMinimalDetail(2).registration, openingDate: '2026-01-01' }, criticalChangeMode: 'SINGLE' })
    await user.clear(field('개업일'))
    expect(markOf('사유 및 비고')).toBe('always')
    expect(markOf('근거 참조(선택)')).toBeNull()
  })
})

