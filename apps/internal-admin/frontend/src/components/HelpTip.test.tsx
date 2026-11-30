import { describe, expect, it } from 'vitest'
import { fireEvent, render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { HelpTip } from './HelpTip'
import { FormRow } from './FormRow'
import { Input } from './ui/input'

/**
 * 사용자 요청(2026-11-30): 설명이 꼭 필요한 칸만 이름 뒤 '?' 말풍선. 버튼 이름 `<항목> 설명`, 말풍선 role=tooltip(버튼 aria-describedby),
 * 올리기·키보드 초점으로 열리고 Esc·초점 이동·마우스 나감으로 닫힌다. 이름 글자는 굵게·13px(.fieldlabel).
 */
const user = userEvent.setup({ delay: null })
const TEXT = '사업자등록번호 변경은 정책 미정으로 지원하지 않습니다.'

describe('HelpTip — 항목 설명 말풍선', () => {
  it('버튼 이름 = "<항목> 설명", 말풍선 role=tooltip이 버튼 설명; 닫혀 있을 때 숨김', () => {
    render(<HelpTip label="사업자등록번호">{TEXT}</HelpTip>)
    const button = screen.getByRole('button', { name: '사업자등록번호 설명' })
    expect(button).toHaveAttribute('type', 'button')
    expect(button).toHaveAccessibleDescription(TEXT)
    expect(screen.queryByRole('tooltip')).toBeNull()
    expect(screen.getByRole('tooltip', { hidden: true })).toHaveTextContent(TEXT)
    expect(document.querySelectorAll('[style]')).toHaveLength(0)
  })

  it('키보드 초점이 가면 열리고 Esc로 닫힌다; 초점이 떠나도 닫힌다', async () => {
    render(<><HelpTip label="사업자등록번호">{TEXT}</HelpTip><button type="button">다음</button></>)
    await user.tab()
    expect(screen.getByRole('button', { name: '사업자등록번호 설명' })).toHaveFocus()
    expect(screen.getByRole('tooltip')).toHaveTextContent(TEXT)
    await user.keyboard('{Escape}')
    expect(screen.queryByRole('tooltip')).toBeNull()
    await user.tab({ shift: true })
    await user.tab()
    expect(screen.getByRole('tooltip')).toBeVisible()
    await user.tab()
    expect(screen.queryByRole('tooltip')).toBeNull()
  })

  it('마우스를 올리면 열리고 나가면 닫힌다', () => {
    render(<HelpTip label="대표자 1 유형">설명</HelpTip>)
    const wrapper = screen.getByRole('button', { name: '대표자 1 유형 설명' }).parentElement!
    fireEvent.mouseEnter(wrapper)
    expect(screen.getByRole('tooltip')).toHaveTextContent('설명')
    fireEvent.mouseLeave(wrapper)
    expect(screen.queryByRole('tooltip')).toBeNull()
  })

  it('FormRow [help]: label은 이름 글자 그대로(.fieldlabel), "?"는 label 밖 같은 첫 열; 입력은 오류·말풍선을 둘 다 설명으로 참조', () => {
    render(
      <FormRow label="대표자 1 유형" width="sm" error="필수 입력입니다." help="단독 대표는 1명일 때만">
        {(describedBy, id) => <Input id={id} aria-describedby={describedBy} />}
      </FormRow>,
    )
    const input = screen.getByLabelText('대표자 1 유형')
    expect(input).toHaveAccessibleDescription('필수 입력입니다. 단독 대표는 1명일 때만')
    const row = input.closest('.fieldrow')!
    const group = row.firstElementChild!
    expect(group).toHaveClass('fieldlabelgroup')
    expect(group.querySelector(':scope > label')).toHaveClass('fieldlabel')
    expect(group.querySelector(':scope > label')).toHaveTextContent(/^대표자 1 유형$/)
    expect(group.querySelector(':scope > .helptip > button')).toHaveAccessibleName('대표자 1 유형 설명')
  })

  it('FormRow [help] 없음: 첫 자식은 label(.fieldlabel) 그대로, "?" 없음', () => {
    render(<FormRow label="상호">{(describedBy, id) => <Input id={id} aria-describedby={describedBy} />}</FormRow>)
    const row = screen.getByLabelText('상호').closest('.fieldrow')!
    expect(row.firstElementChild!.tagName.toLowerCase()).toBe('label')
    expect(row.firstElementChild).toHaveClass('fieldlabel')
    expect(screen.queryByRole('button')).toBeNull()
  })
})
