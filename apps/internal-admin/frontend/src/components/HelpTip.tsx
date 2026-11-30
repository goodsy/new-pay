import { useEffect, useId, useState, type ReactNode } from 'react'

/**
 * 항목 설명 말풍선(사용자 요청 2026-11-30 — 설명이 꼭 필요한 칸에만): 항목 이름 바로 뒤 작은 동그라미 '?' 버튼, 마우스를 올리거나 키보드 초점이 가면 어두운 말풍선(.helptipbubble — 토스트와 같은 토큰 쌍)이 뜬다.
 * - 버튼 이름 = `<항목> 설명`, 말풍선은 role=tooltip이고 버튼의 aria-describedby로 이어진다. Esc로 닫는다. 터치 화면을 위해 누르면 열고 닫는다.
 * - 말풍선은 닫혀 있어도 DOM에 남는다(hidden) — 입력 칸도 [id]를 aria-describedby로 참조해 설명을 읽을 수 있다(숨은 요소도 직접 참조하면 설명이 계산된다).
 * - 오류·결과 경고·상태 안내는 여기 넣지 않는다(입력 열 아래 그대로).
 */
export function HelpTip({ label, id, children }: { label: string; /** 말풍선 id(입력이 aria-describedby로 같이 참조할 때). 없으면 자체 id. */ id?: string; children: ReactNode }) {
  const own = useId()
  const tipId = id ?? `${own}-tip`
  const [open, setOpen] = useState(false)
  useEffect(() => {
    if (!open) return
    const onKey = (e: KeyboardEvent) => { if (e.key === 'Escape') setOpen(false) }
    document.addEventListener('keydown', onKey)
    return () => document.removeEventListener('keydown', onKey)
  }, [open])
  return (
    <span className="helptip" onMouseEnter={() => setOpen(true)} onMouseLeave={() => setOpen(false)}>
      <button type="button" className="helptipbtn" aria-label={`${label} 설명`} aria-describedby={tipId}
        onFocus={() => setOpen(true)} onBlur={() => setOpen(false)} onClick={() => setOpen((o) => !o)}>
        <span aria-hidden="true">?</span>
      </button>
      <span role="tooltip" id={tipId} className="helptipbubble" hidden={!open}>{children}</span>
    </span>
  )
}
