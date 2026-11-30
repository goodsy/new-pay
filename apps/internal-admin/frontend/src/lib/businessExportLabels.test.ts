// @vitest-environment node
import { describe, expect, it } from 'vitest'
import type { BusinessContractSummary } from '../api/adminApi'
import { BUSINESS_TYPE_LABELS, labelIn, REGISTRATION_STATUS_LABELS } from './businessProfile'
import { BUSINESS_CONTRACT_STATUS_LABELS, CONTRACT_STATUS_LABELS, contractSummaryLabel, intakeProgressLabel } from './contractProgress'

/**
 * BIZ-GUIDE-ALIGN-001 T4-16 화면분(§6.5 — 제안 BR-BIZ-467): 사업자 목록 내보내기 파일의 구분·등록 상태·계약 상태 표기는 ADMIN 복제 목록(`BusinessExportLabels`)과 같다.
 * 화면 상수로 같은 직렬화(고정 순서, `\n` 이음, 끝 줄바꿈 없음, UTF-8)를 만들고 ADMIN 시험(`BusinessExportRowsSpec`)과 **같은 SHA-256 상수**로 대조한다 — 한쪽만 바꾸면 RED.
 */
// 기대값 변경(2026-11-30 사용자 요청 — 접수 상태 표기에서 '계약 진행 · ' 접두 제거, BR-BIZ-467에 따라 ADMIN 복제 목록과 함께 바꿈): 새 상수.
const EXPORT_LABELS_SHA256 = 'e33e391cf476a1f7cbcf1a5e857dc82bc542b8c05bfb2639b9a3654b42cd2904'

async function sha256(text: string): Promise<string> {
  const digest = await globalThis.crypto.subtle.digest('SHA-256', new TextEncoder().encode(text))
  return [...new Uint8Array(digest)].map((b) => b.toString(16).padStart(2, '0')).join('')
}

function serialized(): string {
  const lines: string[] = []
  for (const [code, text] of Object.entries(BUSINESS_TYPE_LABELS)) lines.push(`type|${code}|${text}`)
  lines.push(`type|-|${labelIn(BUSINESS_TYPE_LABELS, null)}`)
  for (const [code, text] of Object.entries(REGISTRATION_STATUS_LABELS)) lines.push(`registration|${code}|${text}`)
  for (const code of Object.keys(BUSINESS_CONTRACT_STATUS_LABELS)) lines.push(`contract|${code}|${contractSummaryLabel({ kind: 'CONTRACT', status: code } as BusinessContractSummary)}`)
  for (const code of Object.keys(CONTRACT_STATUS_LABELS)) lines.push(`intake|${code}|${intakeProgressLabel(code)}`)
  lines.push(`none|-|${contractSummaryLabel({ kind: 'NONE', status: null })}`)
  return lines.join('\n')
}

describe('business export labels (T4-16)', () => {
  it('the screen labels serialize to the constant shared with the ADMIN replicated list', async () => {
    expect(serialized().endsWith('\n')).toBe(false)
    expect(await sha256(serialized())).toBe(EXPORT_LABELS_SHA256)
  })
})
