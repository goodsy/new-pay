package com.paycore.master.merchant.application.provided

/**
 * 사업자 목록 내보내기 읽기 조건(BIZ-GUIDE-ALIGN-001 §6.2 — 제안 BR-BIZ-461): 목록과 같은 [criteria] + 행 상한 [limit](1..[MAX_LIMIT]). 커서는 없다(한 스냅샷 한 번 읽기).
 * 실제 상한(Demo 1,000)은 ADMIN 설정이 `limit`으로 보낸다. **[MAX_LIMIT] 자체도 LIVE Gate 항목**(운영 상한이 정해지면 ADMIN 설정 상한과 함께 다시 정한다 — NIT-B11).
 */
data class BusinessExportFilter(val criteria: BusinessListCriteria, val limit: Int) {
    init {
        require(limit in 1..MAX_LIMIT) { "limit must be within 1..$MAX_LIMIT" }
    }

    companion object {
        /** Demo 값과 같은 수(운영값 아님 — LIVE Gate). */
        const val MAX_LIMIT = 1_000
    }
}
