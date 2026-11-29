package com.paycore.master.merchant.application.required

import com.paycore.master.merchant.domain.BusinessId
import com.paycore.master.merchant.domain.BusinessSalesManagerChange
import com.paycore.master.merchant.domain.BusinessSalesManagerState

/**
 * 영업 담당자 기간 행 저장 Port(ADMIN-BIZ-UI-FB-001 B4 — 명세 rev 0.3a §4.5·§4.9, ARCHITECTURE-CONVENTIONS §14: 사업자 Aggregate가 아닌 기록 → `…Store`).
 * 두 연산 모두 **사업자 행 잠금 뒤**(같은 사업자 배정은 그 잠금으로 직렬화 — DB `uk_bsm_current`는 이중 방어, 위반은 결함 `StoreConstraint.BUSINESS_SALES_MANAGER_ROW`).
 */
interface BusinessSalesManagerStore {
    /** 현재 배정 1행(없으면 null)과 종료 행 포함 최신 순번(없으면 0). */
    fun state(businessId: BusinessId): BusinessSalesManagerState

    /** 현재 행 종료(effective_to·ended_by) → flush → 새 행 persist(고정 순서 — 같은 TX에서 INSERT가 먼저 나가 `uk_bsm_current` 1062가 나지 않게). */
    fun apply(change: BusinessSalesManagerChange)
}
