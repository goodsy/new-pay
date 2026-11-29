package com.paycore.master.merchant.domain

import java.time.Instant

/**
 * 사업자 행 잠금 뒤 읽은 영업 담당자 상태(ADMIN-BIZ-UI-FB-001 B4 — 명세 rev 0.3a §4.5·§4.6): 현재 배정([current], 없으면 null)과 종료 행 포함 최신 순번([latestSeq], 없으면 0 —
 * 명령의 `expectedCurrent` 대조값, MINOR-3). 판정은 [Business]의 전이 메서드가 한다(이 상태는 입력값).
 */
class BusinessSalesManagerState(val businessId: BusinessId, val current: BusinessSalesManagerAssignment?, val latestSeq: Int) {
    init {
        require(latestSeq >= 0) { "latest assignment sequence must not be negative" }
        require(current == null || (current.businessId == businessId && current.assignmentSeq <= latestSeq)) { "the current assignment belongs to this business and its sequence" }
    }

    /**
     * 판정이 끝난 변경 만들기(Domain 내부 전용): 현재 행 종료([ended]) + 새 행([added] — 해제면 null). 시각 = max(판정 시각, 현재 행 시작)(기간 CHECK `ck_bsm_period`가 시계와 무관하게
     * 성립 — [Business] monotonic 관례). 참조 종류·쓸 수 있는 행위자(§4.11 Demo seed 이중 방어)는 application 관문이 판정한다(domain은 행위자 이름을 모른다).
     */
    internal fun change(manager: SalesManagerRef?, at: Instant, by: ActorRef): BusinessSalesManagerChange {
        val start = current?.since?.let { if (at.isBefore(it)) it else at } ?: at
        val added = manager?.let { BusinessSalesManagerAssignment(businessId, latestSeq + 1, it, start, by) }
        return BusinessSalesManagerChange(businessId, current, added, start, by)
    }

    override fun toString(): String = "BusinessSalesManagerState(businessId=${businessId.value}, currentSeq=${current?.assignmentSeq}, latestSeq=$latestSeq)"

    companion object {
        /** 배정 기록이 없는 사업자(새 사업자 포함). */
        fun none(businessId: BusinessId) = BusinessSalesManagerState(businessId, null, 0)
    }
}

/**
 * 영업 담당자 변경 결과(저장·이력 입력): [ended] = 종료할 현재 행(없으면 null), [added] = 새 현재 행(해제면 null), [at] = 종료·시작 시각, [by] = 행위자.
 * 이력 항목 `{"field":"salesManager","before","after"}`(§4.8)의 값은 [before]·[after](계정 참조 원문 — ADMIN이 화면에 보내기 전에 표시명으로 바꾼다).
 */
class BusinessSalesManagerChange internal constructor(
    val businessId: BusinessId,
    val ended: BusinessSalesManagerAssignment?,
    val added: BusinessSalesManagerAssignment?,
    val at: Instant,
    val by: ActorRef,
) {
    init {
        require(ended != null || added != null) { "a sales manager change ends or adds an assignment" }
    }

    val before: SalesManagerRef? get() = ended?.manager
    val after: SalesManagerRef? get() = added?.manager

    override fun toString(): String =
        "BusinessSalesManagerChange(businessId=${businessId.value}, endedSeq=${ended?.assignmentSeq}, addedSeq=${added?.assignmentSeq})"
}
