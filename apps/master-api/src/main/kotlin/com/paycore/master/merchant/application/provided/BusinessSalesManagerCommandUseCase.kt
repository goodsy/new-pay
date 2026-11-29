package com.paycore.master.merchant.application.provided

import com.paycore.master.merchant.domain.BusinessChangeReason
import com.paycore.master.merchant.domain.BusinessId
import com.paycore.master.merchant.domain.SalesManagerRef

/**
 * 영업 담당자 지정·변경·해제 명령(ADMIN-BIZ-UI-FB-001 B4 — 명세 rev 0.3a §4.5, BR-BIZ-419·420·423). MASTER 로컬 TX 하나: 사업자 행 잠금(`PESSIMISTIC_WRITE` — version 증가 없음) → 판정 →
 * 현재 행 종료 → flush → 새 행 → `admin_request`·이력(`BusinessSalesManagerAssigned`) — **Outbox 없음**(권리·Snapshot·정산 무효과). 결과는 [AdminCommandResult] 틀(성공 reference = businessId,
 * 거절 = 저장·같은 키 재생 — `BUSINESS_NOT_FOUND`·`BUSINESS_NOT_ACTIVE`·`BUSINESS_INACTIVE`·`BUSINESS_SALES_MANAGER_CHANGED`·`_UNCHANGED`·`_REQUIRED`).
 * MASTER는 ADMIN 계정 상태를 모른다 — 활성 OPERATOR 판정은 ADMIN이 명령 직전에 한다(D-GOV-024 ②).
 */
interface BusinessSalesManagerCommandUseCase {
    fun assign(command: AssignBusinessSalesManagerCommand): AdminCommandResult
}

/**
 * [manager] = 새 담당자(null = 해제), [expectedCurrent] = 화면이 본 최신 배정 순번(종료 행 포함 최댓값, 없으면 0 — MINOR-3), [reason] = 공통 '사유 및 비고'(선택, BR-BIZ-304·305 —
 * 원문은 MASTER 이력에만).
 */
data class AssignBusinessSalesManagerCommand(
    val request: AdminRequest,
    val businessId: BusinessId,
    val manager: SalesManagerRef?,
    val expectedCurrent: Int,
    val reason: BusinessChangeReason?,
) {
    init {
        require(expectedCurrent >= 0) { "expected assignment sequence must not be negative" }
    }
}
