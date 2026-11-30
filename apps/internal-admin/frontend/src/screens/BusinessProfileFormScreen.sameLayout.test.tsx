import { describe, expect, it, vi } from 'vitest'
import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { BusinessProfileFormScreen } from './BusinessProfileFormScreen'
import { createScreenMemory } from '../lib/screenMemory'
import { fakeApi } from '../test/fakeApi'
import { draftMinimalDetail } from '../test/businessFixtures'

/**
 * 사용자 요청(2026-11-30): "등록하기 UI를 수정 및 상세보기 UI와 동일하게" — 사업자 등록 2단계 입력 폼(사업자 등록 탭, workspace)과 사업자 상세 편집 폼(layout 'detail')이
 * 같은 섹션·칸 배치를 쓴다: 섹션 회사(2열: 왼쪽 구분·번호·상호·(법인번호)·개업일·영문 상호 / 오른쪽 업태·종목·사업체 전화·이메일, 그 아래 전체 폭 주소) / 대표자 / 사업자 담당자 / 영업 담당자.
 * 칸 이름·순서·열·입력 폭이 같다. 저장 줄·안내·1단계 번호 확인 같은 등록 고유 동작은 따로(기존 시험이 지킨다).
 * 명시 Demo Fixture: 시험 입력 전용 사업자등록번호(실제 번호 아님)·임시저장 사업자 fixture(draftMinimalDetail — 같은 '영업 담당자' 섹션이 보이는 상태).
 */
const BRN = '7781234566'
const user = userEvent.setup({ delay: null })

/** 줄 이름: 폼 줄 label 또는 읽기/라디오 줄의 aria-hidden 이름, 체크박스 줄은 그 글자. '?' 말풍선이 있으면 [?], 입력 폭(fw-*)도 같이(전체 폭 = 표시 없음). */
function rowsOf(root: Element): string[] {
  return Array.from(root.querySelectorAll('.fieldrow, label.fieldoffset')).map((row) => {
    if (row.matches('label.fieldoffset')) return `[ ] ${row.textContent?.trim()}`
    const name = row.querySelector(':scope > label, :scope > span[aria-hidden], :scope > .fieldlabelgroup > label, :scope > .fieldlabelgroup > span[aria-hidden]')?.textContent?.trim() ?? ''
    const help = row.querySelector(':scope > .fieldlabelgroup [role="tooltip"]') ? ' [?]' : ''
    const width = Array.from(row.querySelector('.fieldcontrol')?.classList ?? []).find((c) => c.startsWith('fw-')) ?? ''
    return `${name}${help}${width ? ` (${width})` : ''}`
  })
}
/** 섹션마다: 이름(h3) · 2열 grid면 열별 줄 · 그 밖 줄(grid 밖 — 전체 폭). */
function structureOf(form: Element) {
  return Array.from(form.querySelectorAll('section[aria-label]')).map((section) => {
    const grid = section.querySelector('.lg\\:grid-cols-2')
    const columns = grid ? Array.from(grid.children).map(rowsOf) : []
    const outside = rowsOf(section).filter((r) => !columns.flat().includes(r))
    return { section: section.getAttribute('aria-label'), heading: section.querySelector('h3')?.textContent, columns, outside }
  })
}

describe('사업자 등록 2단계 폼 = 사업자 상세 편집 폼과 같은 섹션·칸 배치(사용자 요청 2026-11-30)', { timeout: 20_000 }, () => {
  it('섹션 순서·이름, 회사 2열의 열별 칸 순서·폭, 전체 폭 주소 줄이 같다', async () => {
    const api = fakeApi({ lookupBusinessByRegistrationNumber: vi.fn(async () => ({ items: [] })) })
    const created = render(<BusinessProfileFormScreen api={api} mode={{ kind: 'create' }} memory={createScreenMemory()} workspace onSaved={vi.fn()} onOpenBusiness={vi.fn()} />)
    await user.click(screen.getByLabelText('사업자등록번호'))
    await user.paste(BRN)
    await user.click(screen.getByRole('button', { name: '등록 여부 확인' }))
    await screen.findByRole('region', { name: '회사' })
    const createStructure = structureOf(created.container.querySelector('form')!)
    created.unmount()

    const edited = render(<BusinessProfileFormScreen api={fakeApi()} mode={{ kind: 'edit', detail: draftMinimalDetail(2) }} layout="detail" memory={createScreenMemory()} onSaved={vi.fn()} onOpenBusiness={vi.fn()} />)
    const editStructure = structureOf(edited.container.querySelector('form')!)

    expect(createStructure.map((s) => s.section)).toEqual(['회사', '대표자', '사업자 담당자', '영업 담당자'])
    // 번호 줄만 모드 고유: 수정은 '변경 미지원' 설명 말풍선, 등록은 D-BIZ-005 경고(저장 후 변경 불가)를 입력 열 아래 늘 보이는 글자 + '번호 다시 입력'. 나머지는 글자 그대로 같다.
    const sameAsCreate = JSON.parse(JSON.stringify(editStructure).replace('사업자등록번호 [?] (fw-sm)', '사업자등록번호 (fw-sm)'))
    expect(JSON.stringify(editStructure)).toContain('사업자등록번호 [?] (fw-sm)')
    expect(createStructure).toEqual(sameAsCreate)
    // '?' 말풍선은 설명이 필요한 칸에만(등록·수정 같은 자리).
    const helpRows = createStructure.flatMap((s) => [...s.columns.flat(), ...s.outside]).filter((r) => r.includes('[?]'))
    expect(helpRows).toEqual(['대표자 1 유형 [?] (fw-sm)', '사업자 담당자 이름 [?] (fw-md)', '영업 담당자 [?] (fw-md)'])
    const company = createStructure[0]!
    expect(company.heading).toBe('회사')
    expect(company.columns).toEqual([
      ['사업체 구분', '사업자등록번호 (fw-sm)', '상호 (fw-lg)', '개업일 (fw-sm)', '영문 상호(선택) (fw-lg)'],
      ['업태 (fw-md)', '종목 (fw-md)', '사업체 전화 (fw-sm)', '사업체 이메일(선택)'],
    ])
    expect(company.outside).toEqual(['사업장 우편번호 (fw-xs)', '사업장 기본주소', '사업장 상세주소(선택)', '[ ] 실사업장이 사업장과 다름'])
    // 국가 줄 없음(늘 KR — Q-IA-2, 본문은 그대로 KR).
    expect(screen.queryByLabelText('국가')).toBeNull()
  })

  it("'?' 말풍선(설명이 필요한 칸만): 옛 입력 열 아래 안내 글자를 말풍선으로 — 글자 그대로; D-BIZ-005 경고는 입력 열 아래 그대로", async () => {
    const tip = (label: string) => document.getElementById(screen.getByRole('button', { name: `${label} 설명` }).getAttribute('aria-describedby')!)!
    const api = fakeApi({ lookupBusinessByRegistrationNumber: vi.fn(async () => ({ items: [] })) })
    const created = render(<BusinessProfileFormScreen api={api} mode={{ kind: 'create' }} memory={createScreenMemory()} workspace onSaved={vi.fn()} onOpenBusiness={vi.fn()} />)
    await user.click(screen.getByLabelText('사업자등록번호'))
    await user.paste(BRN)
    await user.click(screen.getByRole('button', { name: '등록 여부 확인' }))
    await screen.findByRole('region', { name: '회사' })
    expect(tip('대표자 1 유형')).toHaveTextContent('단독 대표는 1명일 때만, 2명 이상이면 공동·각자를 고르세요.')
    expect(tip('사업자 담당자 이름')).toHaveTextContent('사업자 측에서 PayCore와 연락하는 담당자 1명입니다(PayCore 내부 등록·영업 담당자와 다릅니다).')
    expect(tip('영업 담당자')).toHaveTextContent('활성 운영자 중에서 고릅니다(임시저장에는 보내지 않습니다).')
    expect(tip('영업 담당자')).toHaveAttribute('role', 'tooltip')
    // 등록의 번호 줄: 말풍선 없음 — '저장 후 변경할 수 없습니다'(D-BIZ-005)는 결과 경고라 입력 열 아래 늘 보인다.
    expect(screen.queryByRole('button', { name: '사업자등록번호 설명' })).toBeNull()
    expect(screen.getByRole('group', { name: '사업자등록번호' }).querySelector('.fieldnote')).toHaveTextContent('사업자등록번호는 저장 후 변경할 수 없습니다. 저장 전에 번호를 확인하세요.')
    // 옛 입력 열 아래 안내 줄은 없다(말풍선으로 옮김).
    expect(created.container.querySelectorAll('p.fieldoffset')).toHaveLength(0)
    created.unmount()

    render(<BusinessProfileFormScreen api={fakeApi()} mode={{ kind: 'edit', detail: draftMinimalDetail(2) }} layout="detail" memory={createScreenMemory()} onSaved={vi.fn()} onOpenBusiness={vi.fn()} />)
    expect(tip('사업자등록번호')).toHaveTextContent('사업자등록번호 변경은 정책 미정으로 지원하지 않습니다.')
    expect(screen.getByRole('group', { name: '사업자등록번호' })).toHaveAccessibleDescription('사업자등록번호 변경은 정책 미정으로 지원하지 않습니다.')
    // 키보드 초점으로 열린다(role=tooltip이 보인다).
    screen.getByRole('button', { name: '사업자등록번호 설명' }).focus()
    expect(await screen.findByRole('tooltip')).toHaveTextContent('사업자등록번호 변경은 정책 미정으로 지원하지 않습니다.')
  })
})
