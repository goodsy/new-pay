import { useEffect, useRef, useState } from 'react'
import type { AdminApi, SalesManagerCandidate, SalesManagerPurpose } from '../api/adminApi'
import { SESSION_ENDING, type ConsoleErrorCode } from '../errors/errorCodes'
import { codeOf, ERROR_MESSAGES } from '../errors/messages'
import { NativeSelect } from './ui/native-select'

/**
 * 영업 담당자 고르기(ADMIN-BIZ-UI-FB-001 B4 — 명세 rev 0.3a §4.5, D-GOV-024 방식): [enabled]일 때 한 번 `GET /api/sales-managers`를 읽어 활성 운영자 표시명을 보인다.
 * 값은 이 세션의 **불투명 참조**(`smg_…` — 계정 키 없음, 계약 담당자 참조와 다른 대응표). 목록을 새로 받으면 옛 참조는 무효라, 고른 값이 새 목록에 없으면 비운다.
 * 결과 불명 잠금 중에는([enabled] = false) 새 목록을 받지 않는다 — 같은 내용 재전송의 참조가 그대로 유효하게. 화면 상태(App 메모리)만 — 브라우저 저장소 없음.
 */
export function SalesManagerPicker({ api, purpose, id, value, onChange, enabled, describedBy, invalid, onSessionEnded }: {
  api: AdminApi
  /** 참조 쓰임새(서버 대응표 — 등록용·배정용이 따로, 리뷰 MINOR-2). */
  purpose: SalesManagerPurpose
  id: string
  value: string
  onChange: (ref: string) => void
  enabled: boolean
  describedBy?: string
  invalid?: boolean
  onSessionEnded?: (code: ConsoleErrorCode) => void
}) {
  const [items, setItems] = useState<SalesManagerCandidate[] | null>(null)
  const [error, setError] = useState<string | null>(null)
  const loaded = useRef(false)
  const load = async () => {
    loaded.current = true
    setError(null)
    try {
      const list = await api.listSalesManagers(purpose)
      setItems(list.items)
      if (value !== '' && !list.items.some((c) => c.ref === value)) onChange('')
    } catch (e) {
      const code = codeOf(e)
      if (SESSION_ENDING.includes(code)) onSessionEnded?.(code)
      else setError(code === 'FORBIDDEN' ? '영업 담당자는 운영자만 지정할 수 있습니다.' : ERROR_MESSAGES[code])
    }
  }
  useEffect(() => {
    if (enabled && !loaded.current) void load()
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [enabled])
  return (
    <span className="flex flex-col gap-1">
      <NativeSelect id={id} aria-label="영업 담당자" value={value} disabled={items === null} onChange={(e) => onChange(e.target.value)} aria-describedby={describedBy} aria-invalid={invalid || undefined}>
        <option value="">{items === null ? '불러오는 중…' : '선택'}</option>
        {(items ?? []).map((c) => <option key={c.ref} value={c.ref}>{c.self ? `${c.displayName} (본인)` : c.displayName}</option>)}
      </NativeSelect>
      {error && (
        <span role="alert" className="flex flex-wrap items-center gap-2 text-xs text-destructive">
          {`영업 담당자 목록을 불러오지 못했습니다 — ${error}`}
          <button type="button" className="underline" onClick={() => void load()}>다시 불러오기</button>
        </span>
      )}
    </span>
  )
}
