import { describe, expect, it, vi } from 'vitest'
import { render, screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { App } from '../App'
import { BusinessProfileFormScreen } from './BusinessProfileFormScreen'
import { ActionButton } from '../components/ActionButton'
import type { AdminApi, BusinessCommandOutcome, BusinessLookupItem } from '../api/adminApi'
import { createScreenMemory } from '../lib/screenMemory'
import { apiError, fakeApi } from '../test/fakeApi'
import { domOccurrences } from '../test/domScan'
import { commandRejected, individualRegisteredDetail, lookupItemOf } from '../test/businessFixtures'
import { DetailRow, InfoCard } from '../components/DetailCard'

/**
 * ADMIN-UI-WORKSPACE-001 사업자·가맹점 › 사업자 등록("모양만"): 참고 시안 사업자 등록 양식(카드 제목 줄 · 본문 · .btn/.btn.primary)을 실제 사업자 등록 폼(섹션 1~6)에 입힌다.
 * 사업자 조회 상세 안의 수정 폼(같은 구성요소, workspace 표시 없음)은 LAYOUT-ROLLOUT B5부터 같은 폼 줄·섹션 카드(껍데기만 다름 — 아래 B5 describe). 동작은 BusinessProfileFormScreen.test.tsx가 그대로 지킨다.
 * 명시 Demo Fixture: 시험 입력 전용 사업자등록번호(실제 번호 아님), 기존 사업자 1곳(데모 사업자 · 778-12-34571).
 */
const BRN = '7781234566'
const user = userEvent.setup({ delay: null })
const shape = (el: Element) => Array.from(el.children).map((c) => [c.tagName.toLowerCase(), ...Array.from(c.classList)].join('.'))
// 기대값 변경(ADMIN-BIZ-UI-FB-001 B4 — D-GOV-028 ② 용어 변경, 완화 아님): 6번 섹션 '업무 담당자'(옛 '등록 담당자'). 새 등록 완료 폼(생성·임시저장)에는 번호 없는 '영업 담당자' 섹션이 뒤에 붙는다.
// 기대값 변경(사용자 요청 2026-11-30 "등록하기 UI를 수정 및 상세보기와 동일하게"): 등록·수정 폼도 상세 편집 폼과 같은 섹션 회사(2열)·대표자·업무 담당자(번호 없는 이름).
const SECTIONS = ['사업자 정보', '대표자', '업무 담당자'] // 기대값 변경(D-GOV-038): 카드 이름 '회사' → '사업자 정보'
const CREATE_SECTIONS = [...SECTIONS, '영업 담당자']
const paste = async (label: string, value: string) => {
  await user.click(screen.getByLabelText(label))
  await user.paste(value)
}
/** 기대값 변경(MERCHANT-IA-001 B5b — 사용자 결정 D-ADMIN-UI-011 ① "사업자 등록 = 사업자등록번호 먼저 확인"): 1단계 — 번호 입력 → '확인'(번호 조회 "없음") → 2단계 입력 폼. */
const confirmNumber = async () => {
  await paste('사업자등록번호', BRN)
  await user.click(screen.getByRole('button', { name: '등록 여부 확인' }))
  await screen.findByRole('region', { name: '사업자 정보' }) // 기대값 변경(D-GOV-038): 카드 이름 '회사' → '사업자 정보'
}
const fillDraft = async () => {
  await confirmNumber()
  await user.click(screen.getByRole('radio', { name: '개인' }))
  await paste('상호', '데모 사업자')
}
/** 폼 줄(사용자 결정 2026-11-19): 입력이 든 .fieldrow — 첫 자식 label(for = 입력 id, 이름 왼쪽), 둘째 .fieldcontrol(입력 + 줄 끝 버튼). */
const rowOf = (input: HTMLElement) => input.closest('.fieldrow') as HTMLElement
/**
 * 기대값 변경(사용자 요청 2026-11-30 — 이름 굵게·1px 크게, 설명은 '?' 말풍선): 줄 이름 label(.fieldlabel — 옛 text-xs). 말풍선이 있는 줄은 이름과 '?'가 첫 열 .fieldlabelgroup에 같이 있다.
 * 입력의 aria-describedby는 입력 열 아래 .fieldnote(오류·상태) 또는 말풍선(role=tooltip)만 가리킨다.
 */
const nameOf = (row: HTMLElement) => row.querySelector(':scope > label, :scope > .fieldlabelgroup > label') as HTMLLabelElement
const expectDescribedByNotesOrTips = (input: HTMLElement) => {
  for (const id of (input.getAttribute('aria-describedby') ?? '').split(' ').filter(Boolean)) {
    const target = document.getElementById(id)!
    expect(target.classList.contains('fieldnote') || target.getAttribute('role') === 'tooltip', id).toBe(true)
  }
}
/** '?' 말풍선: 버튼 이름 `<항목> 설명`, 말풍선 role=tooltip(버튼 aria-describedby) 글자. */
const tooltipOf = (label: string) => {
  const button = screen.getByRole('button', { name: `${label} 설명` })
  return document.getElementById(button.getAttribute('aria-describedby')!)!
}
const saveButtons = () => within(screen.getByRole('group', { name: '저장' })).getAllByRole('button')
function renderWorkspace(overrides: Partial<AdminApi> = {}) {
  // 기대값 변경(MERCHANT-IA-001 B5b — 사용자 결정 D-ADMIN-UI-011 ① "사업자 등록 = 사업자등록번호 먼저 확인"): 번호 조회 기본 대역 = "없음"(2단계로 간다).
  const api = fakeApi({ lookupBusinessByRegistrationNumber: vi.fn(async () => ({ items: [] })), ...overrides })
  const view = render(<BusinessProfileFormScreen api={api} mode={{ kind: 'create' }} memory={createScreenMemory()} workspace onSaved={vi.fn()} onOpenBusiness={vi.fn()} />)
  return { api, view }
}
/** 2단계(입력 폼)까지 연 등록 화면 — 폼 모양 시험용. */
async function renderWorkspaceForm(overrides: Partial<AdminApi> = {}) {
  const rendered = renderWorkspace(overrides)
  await confirmNumber()
  return rendered
}

describe('ADMIN-UI-WORKSPACE-001: 사업자·가맹점 › 사업자 등록 in the reference layout', { timeout: 20_000 }, () => {
  it('flush in the menu card: .mapnote(h2) → .cardnote(필수 안내) → form(번호 섹션 카드 h3 "n. 이름" · 폼 줄 · 저장 줄); buttons .btn/.btn.primary', async () => {
    const api = fakeApi({
      me: vi.fn(async () => ({ actorId: 'adm_01JC00000000000000000000V1', displayName: '운영자', roles: ['OPERATOR'] })),
      approvals: vi.fn(async () => ({ approvals: [] })),
      lookupBusinessByRegistrationNumber: vi.fn(async () => ({ items: [] })),
    })
    render(<App api={api} />)
    await user.click(within(await screen.findByRole('navigation', { name: '메뉴' })).getByRole('button', { name: '사업자·가맹점' }))
    // D-ADMIN-UI-006 기대값 변경(LAYOUT-ROLLOUT B1): 사업자 등록은 탭이 아니라 '사업자' 탭 목록의 '＋ 사업자 등록' 버튼으로 연다(같은 탭 패널 — 아래 구조 단언 그대로).
    await user.click(screen.getByRole('tab', { name: '사업자' }))
    await user.click(await screen.findByRole('button', { name: '＋ 사업자 등록' }))
    const panel = screen.getByRole('main').querySelector(':scope > section.card > [role="tabpanel"]')!
    // 기대값 변경(MERCHANT-IA-001 B5b — 사용자 결정 D-ADMIN-UI-011 ① "사업자 등록 = 사업자등록번호 먼저 확인"): 처음 화면은 .mapnote + 번호 확인 form(.cardbody) — 확인 뒤 아래 구조(단언 그대로).
    expect(shape(panel)).toEqual(['div.mapnote', 'form.cardbody'])
    expect(within(panel.querySelector(':scope > form')! as HTMLElement).getByRole('button', { name: '등록 여부 확인' })).toHaveClass('btn')
    await confirmNumber()
    expect(shape(panel)).toEqual(['div.mapnote', 'div.cardnote', 'form'])
    const mapnote = panel.querySelector('.mapnote') as HTMLElement
    expect(within(mapnote).getByRole('heading', { level: 2, name: '사업자 등록' })).toBeInTheDocument()
    expect(mapnote).toHaveTextContent('사업자 기본정보를 입력합니다. 임시저장 뒤 이어서 입력할 수 있습니다.')
    expect(panel.querySelector(':scope > .cardnote > p.subtle')).toHaveTextContent('임시저장은 사업체 구분·사업자등록번호·상호만 있으면 됩니다.')
    expect(panel.querySelector(':scope > .cardnote > p.subtle')).toHaveTextContent('등록 완료는 내부 기본정보 등록 완료를 뜻하며 진위확인·AML/KYB·계약 승인이 아닙니다.')

    const form = panel.querySelector(':scope > form')!
    // fieldset(여백 0 utility)·저장 줄 .cardbody(오른쪽 정렬 utility items-end)에는 utility가 붙는다 — 태그와 시안 class만 본다(green1·green2 시험 자체 오류 수정).
    expect(Array.from(form.children).map((c) => c.tagName.toLowerCase())).toEqual(['fieldset', 'div'])
    expect(form.lastElementChild).toHaveClass('cardbody')
    const fieldset = form.querySelector(':scope > fieldset')!
    // 기대값 변경(사용자 지시 2026-11-19 — 사업자 조회 상세와 같은 문서 모양): 섹션 카드는 .cardbody 안 lg 2열 grid(DetailInfo 'grid gap-4 lg:grid-cols-2'),
    // 각 섹션은 InfoCard와 같은 카드(같은 class)·h3 `n. 이름`(text-sm font-semibold) + 폼 줄 묶음. 시안 .cardtop/.cardbody 카드 제목 줄 단언을 대체(구조 단언 강도 같음).
    // 기대값 변경(사용자 요청 2026-11-30 "등록하기 UI를 수정 및 상세보기와 동일하게"): .cardbody 안 섹션 카드는 상세 편집 폼과 같은 회사(2열)·대표자·업무 담당자·영업 담당자(이름만, 번호 없음).
    // 카드 class·h3 모양 단언 강도 같음 — 칸 순서·열·폭의 같음은 BusinessProfileFormScreen.sameLayout.test.tsx.
    expect(shape(fieldset)).toEqual(['div.cardbody'])
    expect(shape(fieldset.firstElementChild!)).toEqual(['div.flex.flex-col.gap-4'])
    expect(shape(fieldset.firstElementChild!.firstElementChild!)).toEqual(Array(4).fill('section.flex.flex-col.gap-1.rounded-xl.border.bg-card.px-4.py-3'))
    expect(screen.getAllByRole('region').map((r) => r.getAttribute('aria-label'))).toEqual(CREATE_SECTIONS)
    SECTIONS.forEach((name) => {
      const section = screen.getByRole('region', { name })
      expect(shape(section)).toEqual(['h3.text-sm.font-semibold', 'div.flex.flex-col'])
      expect(section.querySelector(':scope > h3')).toHaveTextContent(new RegExp(`^${name}$`))
    })
    expect(screen.getByRole('region', { name: '영업 담당자' }).querySelector(':scope > h3')).toHaveTextContent(/^영업 담당자$/)
    // 기대값 변경(MERCHANT-IA-001 B5b — 사용자 결정 D-ADMIN-UI-011 ① "사업자 등록 = 사업자등록번호 먼저 확인"): 2단계 번호 줄의 '번호 다시 입력'(1단계로)도 .btn.
    expect(screen.getByRole('button', { name: '번호 다시 입력' })).toHaveClass('btn')
    // 기대값 변경(ADMIN-BIZ-UI-FB-001 ③ — 사용자 Demo 검토 2026-11-29 "업태·종목 한 칸"): 업태·종목 추가·삭제 버튼 없음 — 남은 행 버튼의 모양 단언은 그대로.
    // 기대값 변경(BIZ-KYC-CONTACT-001 S2 — D-GOV-040 ⑤, 옛 B4 '1명 — 버튼 없음' 대체): 업무 담당자 '담당자 추가'(1명일 때 '삭제' 없음)도 같은 .btn 모양.
    expect(screen.queryByRole('button', { name: /업무 담당자 1? ?삭제/ })).toBeNull()
    for (const name of ['대표자 추가', '대표자 1 삭제', '담당자 추가']) {
      expect(screen.getByRole('button', { name })).toHaveClass('btn')
      expect(screen.getByRole('button', { name })).not.toHaveClass('primary')
    }

    // 저장 줄: D-BIZ-005 안내 p.subtle + 저장 group(임시저장 .btn · 등록 완료 .btn.primary · 취소 .btn).
    const bar = form.querySelector(':scope > .cardbody') as HTMLElement
    expect(bar.querySelector(':scope > p.subtle')).toHaveTextContent('사업자등록번호는 저장 후 변경할 수 없습니다.')
    expect(saveButtons().map((b) => b.textContent)).toEqual(['임시저장', '등록 완료', '취소'])
    // 기대값 변경(reviewFix1 NIT-3 — 이번 화면 새 시험만): 시안 버튼에도 shadcn Button처럼 줄바꿈·줄어듦 막음(whitespace-nowrap shrink-0).
    expect(saveButtons().map((b) => b.className)).toEqual(['btn whitespace-nowrap shrink-0', 'btn whitespace-nowrap shrink-0 primary', 'btn whitespace-nowrap shrink-0'])
    expect(document.querySelectorAll('[style]')).toHaveLength(0)
    expect(domOccurrences(document.body, 'biz_')).toEqual([])
  })

  it('visible busy cues: 번호 확인 "확인 중…" and 저장 "저장 중…" (polite live text; button names and the draft body unchanged)', async () => {
    let finishLookup: (v: { items: BusinessLookupItem[] }) => void = () => {}
    let finishCreate: (v: BusinessCommandOutcome) => void = () => {}
    const { api } = renderWorkspace({
      lookupBusinessByRegistrationNumber: vi.fn(() => new Promise<{ items: BusinessLookupItem[] }>((resolve) => { finishLookup = resolve })),
      createBusiness: vi.fn(() => new Promise<BusinessCommandOutcome>((resolve) => { finishCreate = resolve })),
    })
    // 기대값 변경(MERCHANT-IA-001 B5b — 사용자 결정 D-ADMIN-UI-011 ① "사업자 등록 = 사업자등록번호 먼저 확인"): 번호 확인은 1단계 '확인'(같은 보이는 진행 글자) — "없음"이면 결과 상자 없이 2단계로.
    await paste('사업자등록번호', BRN)
    const check = screen.getByRole('button', { name: '등록 여부 확인' })
    const checkLive = check.parentElement!.querySelector(':scope > span.subtle')!
    expect(checkLive).toHaveAttribute('aria-live', 'polite')
    expect(checkLive).toBeEmptyDOMElement()
    await user.click(check)
    expect(checkLive).toHaveTextContent('확인 중…')
    expect(screen.getByRole('button', { name: '등록 여부 확인' })).toHaveAttribute('aria-busy', 'true')
    finishLookup({ items: [] })
    expect(await screen.findByRole('region', { name: '사업자 정보' })).toBeInTheDocument() // 기대값 변경(D-GOV-038): 카드 이름 '회사' → '사업자 정보'
    await user.click(screen.getByRole('radio', { name: '개인' }))
    await paste('상호', '데모 사업자')

    const saveLive = screen.getByRole('group', { name: '저장' }).parentElement!.querySelector(':scope > span.subtle')!
    expect(saveLive).toHaveAttribute('aria-live', 'polite')
    expect(saveLive).toBeEmptyDOMElement()
    await user.click(screen.getByRole('button', { name: '임시저장' }))
    expect(saveLive).toHaveTextContent('저장 중…')
    expect(saveButtons().map((b) => b.textContent)).toEqual(['임시저장', '등록 완료', '취소'])
    expect(api.createBusiness).toHaveBeenCalledWith(expect.objectContaining({ registrationStatus: 'DRAFT', registrationNumber: BRN, displayName: '데모 사업자' }))
    finishCreate(commandRejected('BUSINESS_REGISTRATION_NUMBER_DUPLICATE'))
    expect(await screen.findByRole('alert')).toHaveTextContent('이미 등록된 사업자등록번호입니다')
    expect(saveLive).toBeEmptyDOMElement()
  })

  it('notices sit in a .cardnote under the form: duplicate rejection with 기존 사업자 상세 보기 .btn; result unknown buttons (.btn.primary · .btn · destructive-solid)', async () => {
    const existing = lookupItemOf(individualRegisteredDetail(1))
    const { view } = renderWorkspace({
      createBusiness: vi.fn(async () => ({ ...commandRejected('BUSINESS_REGISTRATION_NUMBER_DUPLICATE'), existing })),
    })
    await fillDraft()
    await user.click(screen.getByRole('button', { name: '임시저장' }))
    const alert = await screen.findByRole('alert')
    const note = alert.closest('.cardnote')!
    expect(note.parentElement).toBe(view.container)
    expect(view.container.lastElementChild).toBe(note)
    expect(within(alert).getByRole('button', { name: '기존 사업자 상세 보기' })).toHaveClass('btn')
    expect(domOccurrences(document.body, 'biz_')).toEqual([])
    view.unmount()

    renderWorkspace({ createBusiness: vi.fn(async () => { throw apiError(503, 'MASTER_OUTCOME_UNKNOWN') }) })
    await fillDraft()
    await user.click(screen.getByRole('button', { name: '임시저장' }))
    const group = await screen.findByRole('group', { name: '결과 확인 필요' })
    expect(group.parentElement).toHaveClass('cardnote')
    expect(within(group).getByRole('button', { name: '같은 내용 다시 보내기' })).toHaveClass('btn', 'primary')
    expect(within(group).getByRole('button', { name: '취소하고 새로 입력' })).toHaveClass('btn')
    expect(within(group).getByRole('button', { name: '취소하고 새로 입력' })).not.toHaveClass('primary')
    await user.click(within(group).getByRole('button', { name: '취소하고 새로 입력' }))
    expect(within(group).getByRole('button', { name: '그래도 새로 입력' })).toHaveClass('btn', 'border-destructive-solid', 'bg-destructive-solid', 'text-white')
  })

  it('reviewFix1 MINOR-2: result unknown → 같은 내용 다시 보내기 resends the same submissionId and identical body; 그래도 새로 입력 unlocks the form', async () => {
    const createBusiness = vi.fn(async () => { throw apiError(503, 'MASTER_OUTCOME_UNKNOWN') })
    renderWorkspace({ createBusiness })
    await fillDraft()
    await user.click(screen.getByRole('button', { name: '임시저장' }))
    const group = await screen.findByRole('group', { name: '결과 확인 필요' })
    const fieldset = screen.getByRole('region', { name: '사업자 정보' }).closest('fieldset')! // 기대값 변경(D-GOV-038): 카드 이름 '회사' → '사업자 정보'
    expect(fieldset).toBeDisabled()
    expect(createBusiness).toHaveBeenCalledTimes(1)
    const first = (createBusiness.mock.calls[0] as unknown[])[0] as { submissionId: string }
    expect(first).toEqual(expect.objectContaining({ registrationStatus: 'DRAFT', registrationNumber: BRN, displayName: '데모 사업자' }))
    await user.click(within(group).getByRole('button', { name: '같은 내용 다시 보내기' }))
    await vi.waitFor(() => expect(createBusiness).toHaveBeenCalledTimes(2))
    expect((createBusiness.mock.calls[1] as unknown[])[0]).toEqual(first)
    expect(((createBusiness.mock.calls[1] as unknown[])[0] as { submissionId: string }).submissionId).toBe(first.submissionId)
    const still = await screen.findByRole('group', { name: '결과 확인 필요' })
    expect(fieldset).toBeDisabled()
    await user.click(within(still).getByRole('button', { name: '취소하고 새로 입력' }))
    await user.click(within(still).getByRole('button', { name: '그래도 새로 입력' }))
    expect(screen.queryByRole('group', { name: '결과 확인 필요' })).toBeNull()
    expect(fieldset).toBeEnabled()
  })

  it('reviewFix1 NIT-4: the workspace ActionButton defaults to type="button" (a caller-given type wins)', () => {
    render(<form><ActionButton workspace>기본</ActionButton><ActionButton workspace type="submit">제출</ActionButton></form>)
    expect(screen.getByRole('button', { name: '기본' })).toHaveAttribute('type', 'button')
    expect(screen.getByRole('button', { name: '제출' })).toHaveAttribute('type', 'submit')
  })

  // 기대값 변경(MERCHANT-IA-001 B5b — 사용자 결정 D-ADMIN-UI-011 ① "사업자 등록 = 사업자등록번호 먼저 확인"): 인라인 '중복 확인' → 1단계 '확인'(같은 폼 줄 — 입력 바로 오른쪽, 결과 상자는 줄 아래 입력 열). "이미 있음" 결과로 상자 위치를 본다.
  it('userFeedback1-1: 확인 sits on the 사업자등록번호 input row (wrapping, input-height button); help text and the result box stay below the row', async () => {
    renderWorkspace({ lookupBusinessByRegistrationNumber: vi.fn(async () => ({ items: [lookupItemOf(individualRegisteredDetail(1))] })) })
    const input = screen.getByLabelText('사업자등록번호')
    const check = screen.getByRole('button', { name: '등록 여부 확인' })
    const row = check.parentElement!
    expect(row.contains(input)).toBe(true)
    expect(row).toHaveClass('fieldcontrol')
    expect(check).toHaveClass('btn', 'h-9', 'py-0')
    expect(row.querySelector(':scope > span.subtle[aria-live="polite"]')).not.toBeNull()
    expect(input).toHaveAccessibleDescription('사업자등록번호는 저장 후 변경할 수 없습니다. 저장 전에 번호를 확인하세요.')
    const hint = document.getElementById(input.getAttribute('aria-describedby')!)!
    expect(row.contains(hint)).toBe(false)
    expect(hint.parentElement).toBe(row.parentElement)
    await paste('사업자등록번호', BRN)
    await user.click(check)
    const result = await screen.findByRole('status', { name: '등록 여부 확인 결과' })
    expect(rowOf(input).contains(result)).toBe(false)
    // 결과 상자는 줄 아래 입력 열 정렬(.fieldoffset).
    expect(result.parentElement).toHaveClass('fieldoffset')
    expect(hint.compareDocumentPosition(result) & Node.DOCUMENT_POSITION_FOLLOWING).toBeTruthy()
    // 형식 오류도 같은 줄 아래 설명(aria-describedby)으로.
    await user.clear(input)
    await paste('사업자등록번호', '123')
    await user.click(check)
    expect(input).toHaveAccessibleDescription('사업자등록번호는 숫자 10자리입니다.')
    expect(input).toHaveAttribute('aria-invalid', 'true')
  })

  // 기대값 변경(ADMIN-BIZ-UI-FB-001 ③ — 사용자 Demo 검토 2026-11-29 "업태·종목 한 칸, 삭제·추가 버튼 없음"): 옛 단언(줄 끝 '업태 n 삭제'·'업태 추가'·최대 10개)은
  // 이 결정으로 대체 — 업태·종목은 각 한 칸(md 폭 폼 줄), 추가·삭제 버튼 없음. 개수 상한은 화면에서 늘릴 수 없어 서버 상한(TOO_MANY 문구)만 남는다.
  it('userFeedback1-2 → ADMIN-BIZ-UI-FB-001 ③: 업태/종목 = one form-row input each (md), no add/remove buttons', async () => {
    await renderWorkspaceForm()
    for (const label of ['업태', '종목']) {
      const input = screen.getByLabelText(label)
      expect(input.closest('.fieldcontrol')).toHaveClass('fw-md')
      expect(within(input.closest('.fieldcontrol') as HTMLElement).queryByRole('button')).toBeNull()
      expect(screen.queryByRole('button', { name: `${label} 추가` })).toBeNull()
    }
  })

  it('userFeedback1-3 (사용자 결정 2026-11-19): every field is a .fieldrow — name on the left as a real <label for>, input (+ row buttons) on the right, help/error under the input column; names and descriptions unchanged', async () => {
    await renderWorkspaceForm()
    // 기대값 변경(MERCHANT-IA-001 B5b — 사용자 결정 D-ADMIN-UI-011 ① "사업자 등록 = 사업자등록번호 먼저 확인"): 2단계 번호는 입력이 아니라 읽기 전용 줄(group) — 이름표 목록에서 빼고 따로 본다.
    const numberRow = screen.getByRole('group', { name: '사업자등록번호' })
    expect(numberRow).toHaveClass('fieldrow', 'border-b', 'py-2', 'last:border-b-0')
    expect(numberRow.firstElementChild).toHaveTextContent('사업자등록번호')
    // 기대값 변경(사용자 요청 2026-11-30 "등록 UI = 수정·상세 UI"): 국가 줄 없음(상세 편집 폼과 같음 — 본문은 그대로 KR).
    const labels = [
      '상호', '개업일', '영문 상호(선택)', '업태', '종목', '사업장 우편번호', '사업장 기본주소', '사업장 상세주소(선택)',
      '대표자 1 이름', '대표자 1 유형', '사업체 전화(선택)', '사업체 이메일(선택)', '업무 담당자 이름', '업무 담당자 이메일', '업무 담당자 전화',
    ]
    for (const label of labels) {
      const input = screen.getByLabelText(label)
      const row = rowOf(input)
      expect(row, label).not.toBeNull()
      const name = nameOf(row)
      expect(name.tagName.toLowerCase()).toBe('label')
      expect(name.htmlFor).toBe(input.id)
      expect(name.textContent).toBe(label)
      expect(input.closest('.fieldcontrol')!.parentElement).toBe(row)
      // 줄 사이 선은 상세 DetailRow와 같다(사용자 지시 2026-11-19). 이름 글자는 사용자 요청(2026-11-30)으로 굵게·13px(.fieldlabel).
      expect(name).toHaveClass('fieldlabel', 'text-muted-foreground')
      expect(row).toHaveClass('border-b', 'py-2', 'last:border-b-0')
      expectDescribedByNotesOrTips(input)
    }
    expect(screen.queryByLabelText('국가')).toBeNull()
    // 기대값 변경(ADMIN-BIZ-UI-FB-001 리뷰 N-7): '등록 완료 시 필수' 도움말 글자 없음. 기대값 변경(BIZ-KYC-CONTACT-001 S2 — D-GOV-040 ①): 사업체 전화는 선택 — † 표기 없음.
    expect(screen.getByLabelText('사업체 전화(선택)')).not.toHaveAccessibleDescription('등록 완료 시 필수')
    expect(document.querySelector(`label[for="${screen.getByLabelText('사업체 전화(선택)').id}"]`)).not.toHaveAttribute('data-required')
    // 사업체 구분: 같은 줄 모양의 radiogroup(이름 왼쪽 — aria-label 그대로), 법인일 때 법인등록번호 줄.
    const type = screen.getByRole('radiogroup', { name: '사업체 구분' })
    expect(type).toHaveClass('fieldrow')
    expect(type.firstElementChild).toHaveTextContent('사업체 구분')
    await user.click(screen.getByRole('radio', { name: '법인' }))
    expect(rowOf(screen.getByLabelText('법인등록번호')).firstElementChild).toHaveTextContent('법인등록번호')
    // 줄 밖 보조 요소(실사업장 체크·추가 버튼·대표자 안내)는 입력 열에 맞춘다.
    expect(screen.getByRole('checkbox', { name: '실사업장이 사업장과 다름' }).closest('label')).toHaveClass('fieldoffset')
    for (const name of ['대표자 추가']) expect(screen.getByRole('button', { name }).parentElement).toHaveClass('fieldoffset')
    // 기대값 변경(사용자 요청 2026-11-30 — 설명은 '?' 말풍선): 대표자 안내는 '대표자 1 유형' 이름 뒤 말풍선(글자 그대로), 입력도 그 설명을 참조한다.
    expect(tooltipOf('대표자 1 유형')).toHaveTextContent('단독 대표는 1명일 때만, 2명 이상이면 공동·각자를 고르세요.')
    expect(screen.getByLabelText('대표자 1 유형')).toHaveAccessibleDescription('단독 대표는 1명일 때만, 2명 이상이면 공동·각자를 고르세요.')
    // 대표자·담당자 삭제도 업태와 같은 짧은 '삭제'(이름 그대로).
    expect(screen.getByRole('button', { name: '대표자 1 삭제' })).toHaveTextContent(/^삭제$/)
    expect(screen.queryByRole('button', { name: /담당자 1 삭제/ })).toBeNull()
    expect(document.querySelectorAll('[style]')).toHaveLength(0)
  })

  it('userFeedback1-4 (사용자 결정 2026-11-19): input widths follow the DB column length steps (xs ≤5 · sm ≤14 · md ≤50 · lg ≤100 · full >100)', async () => {
    await renderWorkspaceForm()
    await user.click(screen.getByRole('radio', { name: '법인' }))
    const width = (label: string) => {
      const control = screen.getByLabelText(label).closest('.fieldcontrol')!
      return Array.from(control.classList).find((c) => c.startsWith('fw-')) ?? 'full'
    }
    // 기대값 변경(MERCHANT-IA-001 B5b — 사용자 결정 D-ADMIN-UI-011 ① "사업자 등록 = 사업자등록번호 먼저 확인"): 2단계 번호는 읽기 전용 줄 — 같은 sm 폭(fieldcontrol fw-sm)을 따로 본다.
    expect(screen.getByRole('group', { name: '사업자등록번호' }).querySelector('.fieldcontrol')).toHaveClass('fw-sm')
    // 기대값 변경(사용자 요청 2026-11-30 "등록 UI = 수정·상세 UI"): 국가 줄 없음 — 나머지 칸 폭은 그대로.
    expect(screen.queryByLabelText('국가')).toBeNull()
    expect(Object.fromEntries([
      '법인등록번호', '상호', '개업일', '영문 상호(선택)', '업태', '종목', '사업장 우편번호', '사업장 기본주소', '사업장 상세주소(선택)',
      '대표자 1 이름', '대표자 1 유형', '사업체 전화(선택)', '사업체 이메일(선택)', '업무 담당자 이름', '업무 담당자 이메일', '업무 담당자 전화',
    ].map((label) => [label, width(label)]))).toEqual({
      법인등록번호: 'fw-sm', 상호: 'fw-lg', 개업일: 'fw-sm', '영문 상호(선택)': 'fw-lg', '업태': 'fw-md', '종목': 'fw-md',
      '사업장 우편번호': 'fw-xs', '사업장 기본주소': 'full', '사업장 상세주소(선택)': 'full', '대표자 1 이름': 'fw-md', '대표자 1 유형': 'fw-sm',
      '사업체 전화(선택)': 'fw-sm', '사업체 이메일(선택)': 'full', '업무 담당자 이름': 'fw-md', '업무 담당자 이메일': 'full', '업무 담당자 전화': 'fw-sm',
    })
  })

  // ADMIN-DS-B1(§7.2): 폼 줄(.fieldrow·.fw-*) 원문 정규식(모양 전용)은 §7.4 캡처(사업자 등록 1024px 12자리 번호 다 보임·720px 이하 쌓임)와 designTokens.test.ts 리터럴 위치로 옮겼다 — ADMIN-DS-001 §11 매핑표.

  it('사용자 지시 2026-11-19: the form section card and row match the 사업자 조회 상세 InfoCard / DetailRow (same card classes, same 140px row look)', async () => {
    const detail = render(<InfoCard title="1. 사업자 기본"><DetailRow term="상호">데모 사업자</DetailRow></InfoCard>)
    const card = detail.container.firstElementChild!
    const row = card.querySelector('dl > div')!
    const cardClass = card.className
    const rowClasses = ['border-b', 'py-2', 'last:border-b-0']
    detail.unmount()
    await renderWorkspaceForm()
    const section = screen.getByRole('region', { name: '사업자 정보' }) // 기대값 변경(D-GOV-038): 카드 이름 '회사' → '사업자 정보'
    expect(section.className).toBe(cardClass)
    expect(row).toHaveClass(...rowClasses, 'sm:grid-cols-[140px_1fr]')
    expect(rowOf(screen.getByLabelText('상호'))).toHaveClass(...rowClasses)
  })

  // LAYOUT-ROLLOUT B5 기대값 변경(사용자 결정 폼 줄): workspace 표시가 없어도 번호 줄·업태 줄은 폼 줄(중복 확인은 입력과 같은 .fieldcontrol, 짧은 '삭제' — 이름 그대로).
  // 버튼 모양(.btn 아님)만 workspace를 따른다 — 옛 단언 중 '.btn 아님'은 그대로 유지.
  // 기대값 변경(MERCHANT-IA-001 B5b — 사용자 결정 D-ADMIN-UI-011 ① "사업자 등록 = 사업자등록번호 먼저 확인"): 번호 칸·'확인'은 1단계 폼 줄, 업태 줄은 확인 뒤 2단계에서 본다(단언 그대로).
  it('userFeedback1 + B5: without the workspace flag the number row and 업태 rows are form rows too (확인 beside the input, short 삭제 with the same name); buttons keep the non-workspace look', async () => {
    render(<BusinessProfileFormScreen api={fakeApi({ lookupBusinessByRegistrationNumber: vi.fn(async () => ({ items: [] })) })} mode={{ kind: 'create' }} onSaved={vi.fn()} onOpenBusiness={vi.fn()} />)
    const check = screen.getByRole('button', { name: '등록 여부 확인' })
    expect(check.parentElement!.contains(screen.getByLabelText('사업자등록번호'))).toBe(true)
    expect(check.parentElement).toHaveClass('fieldcontrol', 'fw-sm')
    expect(check).not.toHaveClass('btn')
    await confirmNumber()
    // 기대값 변경(ADMIN-BIZ-UI-FB-001 ③): 업태 줄 끝 '삭제' 없음 — 같은 줄 끝 짧은 '삭제' 모양은 대표자 줄로 본다.
    expect(screen.getByRole('button', { name: '대표자 1 삭제' })).toHaveTextContent(/^삭제$/)
    expect(screen.getByRole('button', { name: '대표자 1 삭제' }).parentElement).toBe(screen.getByLabelText('대표자 1 이름').closest('.fieldcontrol'))
    expect(screen.getByRole('button', { name: '대표자 1 삭제' })).not.toHaveClass('btn')
    expect(screen.queryByRole('button', { name: '업태 1 삭제' })).toBeNull()
  })

  // LAYOUT-ROLLOUT B5 기대값 변경(사용자 결정 폼 줄): 수정 폼(workspace 없음)도 옛 Card 6개 대신 등록 탭과 같은 번호 섹션 카드 6개. 껍데기(.mapnote·.cardtop 없음) 단언은 그대로.
  it('without the workspace flag (사업자 조회 상세 안의 수정 폼) the shell stays non-workspace but the six sections are the numbered section cards (B5)', () => {
    const { container } = render(<BusinessProfileFormScreen api={fakeApi()} mode={{ kind: 'edit', detail: individualRegisteredDetail(1) }} onSaved={vi.fn()} onOpenBusiness={vi.fn()} />)
    expect(container.querySelector('.mapnote')).toBeNull()
    expect(container.querySelector('.cardtop')).toBeNull()
    expect(container.querySelectorAll('[data-slot="card"]')).toHaveLength(0)
    // 기대값 변경(사용자 요청 2026-11-30 "등록 UI = 수정·상세 UI"): 섹션 묶음은 등록·수정·상세가 한 배치(회사 2열 / 대표자 / 업무 담당자) — 카드 class 단언은 그대로.
    expect(screen.getAllByRole('region').map((r) => r.getAttribute('aria-label'))).toEqual(SECTIONS)
    for (const region of screen.getAllByRole('region')) expect(region).toHaveClass('rounded-xl', 'border', 'bg-card', 'px-4', 'py-3')
  })
})

/**
 * LAYOUT-ROLLOUT B5(사용자 결정 2026-11-19 폼 줄 — 모든 입력 화면): 사업자 조회 상세 안의 수정 폼(workspace 표시 없음)도 등록 탭과 같은 폼 줄·번호 섹션 카드.
 * 껍데기(.mapnote/.cardnote/.cardbody·'← 목록으로'·.btn)는 workspace만 — 수정 폼은 PageHeader + 기존 버튼 모양 그대로. 동작은 BusinessesScreen.test.tsx·BusinessProfileFormScreen.test.tsx가 지킨다.
 * 명시 Demo Fixture: individualRegisteredDetail(데모 사업자 · 778-12-34571, REGISTERED v3).
 */
const EDIT_WIDTHS: Record<string, string> = {
  상호: 'fw-lg', 개업일: 'fw-sm', '영문 상호(선택)': 'fw-lg', '업태': 'fw-md', '종목': 'fw-md',
  '사업장 우편번호': 'fw-xs', '사업장 기본주소': 'full', '사업장 상세주소(선택)': 'full', '대표자 1 이름': 'fw-md', '대표자 1 유형': 'fw-sm',
  '사업체 전화(선택)': 'fw-sm', '사업체 이메일(선택)': 'full', '업무 담당자 이름': 'fw-md', '업무 담당자 이메일': 'full', '업무 담당자 전화': 'fw-sm',
}
/** 입력 하나의 폼 줄: label[for] = 입력 id(이름 글자 그대로) · .fieldcontrol이 줄의 자식 · 폭 class(full = fw-* 없음). */
const expectFormRow = (label: string, width: string) => {
  const input = screen.getByLabelText(label)
  const row = rowOf(input)
  expect(row, label).not.toBeNull()
  const name = nameOf(row)
  expect(name.tagName.toLowerCase()).toBe('label')
  expect(name.htmlFor).toBe(input.id)
  expect(name.textContent).toBe(label)
  expect(name).toHaveClass('fieldlabel', 'text-muted-foreground')
  expect(row).toHaveClass('border-b', 'py-2', 'last:border-b-0')
  const control = input.closest('.fieldcontrol') as HTMLElement
  expect(control.parentElement).toBe(row)
  const step = Array.from(control.classList).find((c) => c.startsWith('fw-')) ?? 'full'
  expect(step, label).toBe(width)
  expectDescribedByNotesOrTips(input)
  return { input, row, control }
}
/** 읽기 전용 사업자등록번호 줄(B2 ReadOnlyGroup과 같은 방식): group(이름 = aria-label) 자체가 .fieldrow — 이름 span aria-hidden 왼쪽 · 값 상자 .fieldcontrol(sm) · 안내 .fieldnote. */
const expectReadOnlyNumberRow = () => {
  const group = screen.getByRole('group', { name: '사업자등록번호' })
  expect(group).toHaveClass('fieldrow', 'border-b', 'py-2', 'last:border-b-0')
  // 기대값 변경(사용자 요청 2026-11-30): 첫 열 = 이름(aria-hidden, .fieldlabel 굵게·13px) + '?' 말풍선(.fieldlabelgroup).
  const nameGroup = group.children[0] as HTMLElement
  expect(nameGroup).toHaveClass('fieldlabelgroup')
  const label = nameGroup.firstElementChild as HTMLElement
  expect(label.tagName.toLowerCase()).toBe('span')
  expect(label).toHaveAttribute('aria-hidden', 'true')
  expect(label.textContent).toBe('사업자등록번호')
  expect(label).toHaveClass('fieldlabel', 'text-muted-foreground')
  const control = group.children[1] as HTMLElement
  expect(control).toHaveClass('fieldcontrol', 'fw-sm')
  // 기대값 변경(BRN-UNMASK-001 — D-BIZ-007·D-PII-001 ①): 읽기 전용 번호는 원문 하이픈 표시.
  expect(control.firstElementChild).toHaveTextContent(/^778-12-34571$/)
  expect(control.firstElementChild).toHaveClass('border-dashed', 'font-mono')
  // 기대값 변경(사용자 요청 2026-11-30 — 설명은 '?' 말풍선): 변경 미지원 문구(글자 그대로)는 입력 열 아래 .fieldnote가 아니라 말풍선, 줄(group)의 설명으로도 읽힌다.
  expect(group.children).toHaveLength(2)
  expect(tooltipOf('사업자등록번호')).toHaveTextContent('사업자등록번호 변경은 정책 미정으로 지원하지 않습니다.')
  expect(group).toHaveAccessibleDescription('사업자등록번호 변경은 정책 미정으로 지원하지 않습니다.')
  // 수정 모드에는 번호 입력·중복 확인이 없다(읽기 전용 — 기존 동작).
  expect(within(group).queryByRole('textbox')).toBeNull()
  expect(screen.queryByRole('button', { name: '중복 확인' })).toBeNull()
  return group
}

describe('LAYOUT-ROLLOUT B5: 사업자 상세 안 수정 폼 = 폼 줄(이름 왼쪽 · 입력 오른쪽 · DB 열 길이 폭) + 번호 섹션 카드', { timeout: 20_000 }, () => {
  const renderEdit = (workspace = false) =>
    render(<BusinessProfileFormScreen api={fakeApi()} mode={{ kind: 'edit', detail: individualRegisteredDetail(1) }} workspace={workspace} onSaved={vi.fn()} onOpenBusiness={vi.fn()} onCancel={vi.fn()} />)

  it('수정 폼: 껍데기는 PageHeader 그대로(.mapnote/.cardnote/.cardbody 없음), 섹션은 등록 탭과 같은 번호 섹션 카드(lg 2열 grid) — 옛 Card 없음', () => {
    const { container } = renderEdit()
    expect(screen.getByRole('heading', { name: '사업자 수정' })).toBeInTheDocument()
    expect(container.querySelector('.mapnote')).toBeNull()
    expect(container.querySelector('.cardnote')).toBeNull()
    expect(container.querySelector('.cardbody')).toBeNull()
    expect(container.querySelector('.cardtop')).toBeNull()
    expect(container.querySelectorAll('[data-slot="card"]')).toHaveLength(0)
    const fieldset = container.querySelector('form > fieldset')!
    // 기대값 변경(사용자 요청 2026-11-30 "등록 UI = 수정·상세 UI"): 옛 2열 grid 안 번호 섹션 카드 6개 → 상세 편집 폼과 같은 섹션 카드 3개(회사 안이 2열 grid, 이름만 — 번호 없음). 카드 class·h3 단언 강도 같음.
    expect(shape(fieldset)).toEqual(Array(3).fill('section.flex.flex-col.gap-1.rounded-xl.border.bg-card.px-4.py-3'))
    expect(screen.getByRole('region', { name: '사업자 정보' }).querySelector('.grid.lg\\:grid-cols-2')).not.toBeNull() // 기대값 변경(D-GOV-038): 카드 이름 '회사' → '사업자 정보'
    SECTIONS.forEach((name) => {
      const section = screen.getByRole('region', { name })
      expect(shape(section)).toEqual(['h3.text-sm.font-semibold', 'div.flex.flex-col'])
      expect(section.querySelector(':scope > h3')).toHaveTextContent(new RegExp(`^${name}$`))
    })
    expect(document.querySelectorAll('[style]')).toHaveLength(0)
  })

  it('수정 폼: 모든 입력이 .fieldrow(label[for]=id) · DB 열 길이 폭 · 사업자등록번호는 읽기 전용 줄(sm) + 변경 미지원 문구 · 사업체 구분 radiogroup 줄', () => {
    renderEdit()
    for (const [label, width] of Object.entries(EDIT_WIDTHS)) expectFormRow(label, width)
    // 기대값 변경(사용자 요청 2026-11-30 "등록 UI = 수정·상세 UI"): 국가 줄 없음(상세 편집 폼과 같음 — 본문은 그대로 KR).
    expect(screen.queryByLabelText('국가')).toBeNull()
    // 기대값 변경(ADMIN-BIZ-UI-FB-001 리뷰 N-7): '등록 완료 시 필수' 도움말 글자 없음. 기대값 변경(BIZ-KYC-CONTACT-001 S2 — D-GOV-040 ①): 사업체 전화는 선택 — † 표기 없음.
    expect(screen.getByLabelText('사업체 전화(선택)')).not.toHaveAccessibleDescription('등록 완료 시 필수')
    expect(document.querySelector(`label[for="${screen.getByLabelText('사업체 전화(선택)').id}"]`)).not.toHaveAttribute('data-required')
    const group = expectReadOnlyNumberRow()
    expect(group.closest('section')).toBe(screen.getByRole('region', { name: '사업자 정보' })) // 기대값 변경(D-GOV-038): 카드 이름 '회사' → '사업자 정보'
    const type = screen.getByRole('radiogroup', { name: '사업체 구분' })
    expect(type).toHaveClass('fieldrow')
    expect(type.firstElementChild).toHaveAttribute('aria-hidden', 'true')
    expect(type.firstElementChild).toHaveTextContent('사업체 구분')
    expect(screen.getByRole('checkbox', { name: '실사업장이 사업장과 다름' }).closest('label')).toHaveClass('fieldoffset')
    // 기대값 변경(사용자 요청 2026-11-30 — 설명은 '?' 말풍선): 대표자 안내는 '대표자 1 유형' 이름 뒤 말풍선(글자 그대로), 입력도 그 설명을 참조한다.
    expect(tooltipOf('대표자 1 유형')).toHaveTextContent('단독 대표는 1명일 때만, 2명 이상이면 공동·각자를 고르세요.')
    expect(screen.getByLabelText('대표자 1 유형')).toHaveAccessibleDescription('단독 대표는 1명일 때만, 2명 이상이면 공동·각자를 고르세요.')
    expect(document.querySelectorAll('[style]')).toHaveLength(0)
  })

  it('수정 폼: 줄 끝 짧은 "삭제"(이름 그대로 · 입력과 같은 .fieldcontrol) · "추가"는 입력 열(.fieldoffset) — 버튼은 수정 폼 기존 모양(.btn 아님)', () => {
    renderEdit()
    // 기대값 변경(ADMIN-BIZ-UI-FB-001 ③): 업태·종목 줄의 '삭제'·'추가' 없음 — 대표자·담당자 단언은 그대로.
    expect(screen.queryByRole('button', { name: /^(업태|종목)/ })).toBeNull()
    for (const [label, remove] of [['대표자 1 이름', '대표자 1 삭제']] as const) {
      const button = screen.getByRole('button', { name: remove })
      expect(button).toHaveTextContent(/^삭제$/)
      expect(button.parentElement).toBe(screen.getByLabelText(label).closest('.fieldcontrol'))
      expect(button).not.toHaveClass('btn')
    }
    // 기대값 변경(BIZ-KYC-CONTACT-001 S2 — D-GOV-040 ⑤): 업무 담당자 '담당자 추가'(입력 열 .fieldoffset), 1명일 때 '삭제' 없음.
    expect(screen.queryByRole('button', { name: /업무 담당자 1? ?삭제/ })).toBeNull()
    for (const name of ['대표자 추가', '담당자 추가']) {
      const add = screen.getByRole('button', { name })
      expect(add.parentElement).toHaveClass('fieldoffset')
      expect(add).not.toHaveClass('btn')
    }
    // 저장 줄(수정 폼 고유): 저장·취소 그대로, 기존 버튼 모양.
    expect(saveButtons().map((b) => b.textContent)).toEqual(['저장', '취소'])
    for (const b of saveButtons()) expect(b).not.toHaveClass('btn')
  })

  it('수정 폼: 중요 변경(법인으로) → 법인등록번호 줄(sm)·변경 사유 줄(full, 안내 = 설명) — 사유 칸은 섹션 밖 fieldset 안', async () => {
    renderEdit()
    expect(screen.queryByLabelText('사유 및 비고')).toBeNull()
    await user.click(screen.getByRole('radio', { name: '법인' }))
    expectFormRow('법인등록번호', 'fw-sm')
    const reason = expectFormRow('사유 및 비고', 'full')
    expect(reason.input).toHaveAccessibleDescription('중요정보(상호·사업체 구분·대표자·개업일·법인등록번호)를 바꾸려면 사유가 필요합니다. 개인정보를 적지 마세요.')
    expect(reason.row.closest('section[aria-label]')).toBeNull() // 섹션 카드(region) 밖 — 바깥 화면 section(PageHeader 껍데기)은 이름 없음
    expect(reason.row.closest('fieldset')).not.toBeNull()
    expect(document.querySelectorAll('[style]')).toHaveLength(0)
  })

  it('reviewNIT(B5): workspace + 수정 모드도 사업자등록번호는 같은 읽기 전용 줄(sm) — 등록 탭 껍데기(.mapnote·.cardbody)는 그대로', () => {
    const { container } = renderEdit(true)
    expectReadOnlyNumberRow()
    expect(container.querySelector(':scope > .mapnote')).not.toBeNull()
    expect(container.querySelector('form > fieldset > div.cardbody')).not.toBeNull()
    expect(document.querySelectorAll('[style]')).toHaveLength(0)
  })
})
