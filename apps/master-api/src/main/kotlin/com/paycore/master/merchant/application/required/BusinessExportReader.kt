package com.paycore.master.merchant.application.required

import com.paycore.master.merchant.application.provided.BusinessExportFilter
import java.time.Instant

/**
 * 사업자 목록 내보내기 읽기 Port(BIZ-GUIDE-ALIGN-001 §6.2 — CQRS 조회 측, 제안 BR-BIZ-461). 구현은 jOOQ `adapter.query`(**한 읽기 전용 REPEATABLE READ TX**). 목록 Reader와 **같은 조건·정렬
 * SQL**(같은 함수 — 조건 규칙 한 곳)로 커서 없이 `limit + 1`행을 읽고, 넘으면 행·계약·접수 건을 읽지 않은 [BusinessExportSnapshot.more] 결과를 돌려준다. [at] = 판정 시각(Query Service가
 * 조회 전에 정한 MASTER 시계 ms — 계약 상태 조건과 칸 계산이 같은 시각).
 */
interface BusinessExportReader {
    fun read(filter: BusinessExportFilter, at: Instant): BusinessExportSnapshot
}
