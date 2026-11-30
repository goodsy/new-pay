import { useId, type ReactNode } from 'react'
import { cn } from '../lib/utils'
import { HelpTip } from './HelpTip'

/**
 * 폼 줄(ADMIN-UI-WORKSPACE-001 — 사용자 결정 2026-11-19, 사업자 등록 탭이 처음 적용): 이름은 왼쪽(140px 열 — 사업자 조회 상세 [DetailRow](DetailCard.tsx)와 같은 열·이름 글자·줄 사이 선),
 * 입력은 오른쪽 같은 줄 — 상세 화면과 같은 문서를 편집 모드로 보는 모양.
 * 도움말·오류는 입력 열 아래, 줄 끝 버튼(중복 확인·찾기·삭제 등 — [trailing])은 입력 바로 오른쪽. 720px 이하는 이름이 입력 위로(지금처럼) — 배치는 workspace.css
 * `.fieldrow`·`.fieldcontrol`·`.fieldnote`·`.fieldoffset`·`.fw-*`(PayCore 적응 블록, 색 없음).
 *
 * 접근성: 이름은 진짜 `<label for>`(입력 id — children 둘째 인자로 받아 입력에 붙인다)라 접근 가능한 이름은 [Field]와 같은 글자 그대로.
 * 도움말·오류는 [Field]와 같이 aria-describedby(children 첫째 인자)로 연결한다. 버튼은 label 밖이라 입력 이름에 섞이지 않는다.
 *
 * [width] = 입력 칸 폭 단계(DB 열 길이 기준 — xs ≤5자 · sm ≤14자 · md ≤50자 · lg ≤100자 · full >100자). `.fieldcontrol`의 첫 자식(입력 또는 선택 감싸개)에 최대 폭을 준다.
 * 다른 화면이 쓰는 법: [Field] 자리에 `<FormRow label hint error width trailing>{(describedBy, id) => <Input id={id} aria-describedby={describedBy} … />}</FormRow>`.
 *
 * [required] = 필수 표기(ADMIN-BIZ-UI-FB-001 — 사용자 Demo 검토 2026-11-29, Coordinator 결정 가역 화면 세부): 'always' = 늘 필수(`*`), 'registration' = 등록 완료 때만 필수(`†`).
 * 표기는 이름 label의 `data-required` + workspace.css `::after`(보이는 기호 · CSS 대체 글자 "필수"/"등록 완료 시 필수"). 실제 브라우저는 이 대체 글자를 입력의
 * 접근 가능한 이름 끝에 붙인다(예: "상호 필수"). jsdom은 ::after를 계산하지 않아 시험의 이름은 label 글자 그대로다. 대체 글자 문법을 모르는 브라우저는 기호만 선언으로 떨어진다(리뷰 N-3).
 * label 글자·aria-describedby는 그대로 둔다. 기호 뜻은 화면이 [RequiredLegend]로 한 번 알린다. 검사·판정은 화면 규칙·서버 그대로(표기는 안내일 뿐).
 *
 * 사용자 요청(2026-11-30): 이름 글자는 굵게(600)·13px(.fieldlabel — 옛 text-xs 12px보다 1px 크게). 모든 폼 줄 공통(관리자 폼이 같은 모양을 유지한다).
 * [help] = 설명이 꼭 필요한 칸만 이름 바로 뒤 '?' 말풍선([HelpTip] — 버튼 이름 `<이름> 설명`). 이름 label과 '?'는 .fieldlabelgroup(첫 열)에 같이 둔다(label 이름에 버튼 글자가 섞이지 않게 label 밖).
 * 입력은 말풍선 id도 aria-describedby로 참조한다(닫혀 있어도 설명을 읽을 수 있다). 입력 열 아래 [hint]는 상태·경고처럼 늘 보여야 하는 글자에만 쓴다.
 */
export type FieldWidth = 'xs' | 'sm' | 'md' | 'lg' | 'full'
/** 필수 표기 종류(§6.3 열거형 — boolean 모양 분기 없음). */
export type RequiredMark = 'always' | 'registration'

export function FormRow({ label, hint, help, error, width = 'full', required, trailing, className, children }: {
  label: string
  /** 이름 뒤 '?' 말풍선 설명(설명이 꼭 필요한 칸만). */
  help?: ReactNode
  required?: RequiredMark
  hint?: ReactNode
  error?: ReactNode
  width?: FieldWidth
  /** 입력 바로 오른쪽 같은 줄에 둘 버튼·진행 글자(선택). */
  trailing?: ReactNode
  className?: string
  children: (describedBy: string | undefined, id: string) => ReactNode
}) {
  const id = useId()
  const inputId = `${id}-input`
  const noteId = error || hint ? `${id}-desc` : undefined
  const helpId = help ? `${id}-help` : undefined
  const describedBy = [noteId, helpId].filter(Boolean).join(' ') || undefined
  // LAYOUT-ROLLOUT B2: 잠금(fieldset disabled) 때 줄 전체가 아니라 이름만 흐리게 — 입력·선택·.btn은 자기 disabled 모양(opacity)이 있고, 도움말·오류는 흐리지 않는다.
  // 조건은 입력 칸(input·select·textarea)이 disabled일 때만(reviewFix1 NIT-1 — trailing 버튼만 막힌 경우(예: 보내는 중 '찾기')에는 이름을 흐리지 않는다).
  const nameLabel = <label htmlFor={inputId} data-required={required} className="fieldlabel text-muted-foreground group-has-[:is(input,select,textarea):disabled]/fieldrow:opacity-50">{label}</label>
  return (
    <div className={cn('group/fieldrow fieldrow border-b py-2 last:border-b-0', className)}>
      {help ? (
        <span className="fieldlabelgroup">
          {nameLabel}
          <HelpTip label={label} id={helpId}>{help}</HelpTip>
        </span>
      ) : nameLabel}
      <div className={cn('fieldcontrol', width !== 'full' && `fw-${width}`)}>
        {children(describedBy, inputId)}
        {trailing}
      </div>
      {(error || hint) && (
        <p id={noteId} className={cn('fieldnote text-xs', error ? 'text-destructive' : 'text-muted-foreground')}>
          {error ?? hint}
        </p>
      )}
    </div>
  )
}

/** 필수 표기 범례(FormRow [required] 기호 뜻 — 폼마다 한 번). 기호는 aria-hidden, 뜻은 글자로. */
export function RequiredLegend() {
  return (
    <p role="note" aria-label="필수 표기" className="m-0 text-xs text-muted-foreground">
      <span aria-hidden="true" className="reqsym always">*</span> 필수
      {' · '}<span aria-hidden="true" className="reqsym registration">†</span> 등록 완료 시 필수
    </p>
  )
}
