package com.paycore.master.merchant.domain

import java.time.Instant

/**
 * 영업 담당자 배정 한 건(ADMIN-BIZ-UI-FB-001 B4 — 명세 rev 0.3a §4.5, BR-BIZ-405·419). 사업자 안 순번 [assignmentSeq](1부터, 종료 행 포함 최댓값 + 1)·담당자·시작 시각·배정한 행위자.
 * 사업자 Aggregate 밖의 기간 행이다 — 배정·해제는 사업자 version을 바꾸지 않는다(§4.5 (b): 승인 대기 제안 무효·동시 수정 충돌을 만들지 않게).
 */
class BusinessSalesManagerAssignment(
    val businessId: BusinessId,
    val assignmentSeq: Int,
    val manager: SalesManagerRef,
    val since: Instant,
    val assignedBy: ActorRef,
) {
    init {
        require(assignmentSeq >= 1) { "assignment sequence starts at 1" }
    }

    override fun equals(other: Any?): Boolean =
        this === other || (other is BusinessSalesManagerAssignment && businessId == other.businessId && assignmentSeq == other.assignmentSeq &&
            manager == other.manager && since == other.since && assignedBy == other.assignedBy)

    override fun hashCode(): Int = 31 * businessId.hashCode() + assignmentSeq

    override fun toString(): String = "BusinessSalesManagerAssignment(businessId=${businessId.value}, seq=$assignmentSeq)"
}
