package com.paycore.master.merchant.application

import com.paycore.master.merchant.domain.BusinessChangeEntry
import com.paycore.master.merchant.domain.BusinessChangeReason
import com.paycore.master.merchant.domain.BusinessSalesManagerChange

/** 사업자 변경 이력 `changes` 항목 모양(값은 Domain이 마스킹한 값 — §9). 1인 수정(BusinessProfileService)과 근거 실행(BusinessCriticalChangeService)이 같은 모양을 쓴다. */
internal object BusinessHistoryEntries {
    /** 생성은 이전 값 키를 두지 않는다(before 없음). */
    fun of(entry: BusinessChangeEntry, created: Boolean): Map<String, Any?> = when (entry) {
        is BusinessChangeEntry.Value -> if (created) {
            mapOf("field" to entry.field, "after" to entry.after)
        } else {
            mapOf("field" to entry.field, "before" to entry.before, "after" to entry.after)
        }
        is BusinessChangeEntry.Rows -> if (created) {
            mapOf("field" to entry.field, "added" to entry.added)
        } else {
            mapOf("field" to entry.field, "ended" to entry.ended, "added" to entry.added)
        }
    }

    /**
     * ADMIN-BIZ-UI-FB-001 B4(§4.8): 영업 담당자 배정 이력 detail(`BusinessSalesManagerAssigned` — 배정 명령·등록 완료·REGISTERED 생성 공통). 항목 `{"field":"salesManager","before","after"}`는
     * 계정 참조 원문(ADMIN이 화면에 보내기 전 표시명으로 바꾼다 — BR-BIZ-425), 사업자 version은 바뀌지 않으므로 현재 값 그대로, [reason]은 '사유 및 비고' 원문(있을 때만).
     */
    fun salesManagerDetail(change: BusinessSalesManagerChange, version: Long, reason: BusinessChangeReason?): Map<String, Any?> = buildMap {
        put("businessId", change.businessId.value)
        put("version", version)
        put("assignmentSeq", change.added?.assignmentSeq)
        if (reason != null) put("reason", reason.value)
        put("changes", listOf(mapOf("field" to SALES_MANAGER_FIELD, "before" to change.before?.value, "after" to change.after?.value)))
    }

    const val SALES_MANAGER_ASSIGNED = "BusinessSalesManagerAssigned"
    private const val SALES_MANAGER_FIELD = "salesManager"

    /** 이력 detail의 1인 근거 표시(R3-m2 — 원문 없음). */
    fun evidenceFlag(present: Boolean): String = if (present) "PRESENT" else "ABSENT"
}
