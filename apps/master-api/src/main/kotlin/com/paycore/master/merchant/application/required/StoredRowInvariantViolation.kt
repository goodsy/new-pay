package com.paycore.master.merchant.application.required

import com.paycore.master.merchant.domain.BusinessId

/**
 * 조회 Reader가 저장 행을 Domain으로 복원하다 불변식 위반을 만났다(데이터 손상 신호 — 숨기지 않는다). [businessId]는 내부 키(ULID)만 담고, 메시지에는 값·사유·번호·이름을 넣지 않는다.
 * ADMIN-BIZ-UI-FB-001 B2 리뷰 m-1·n-1: 목록 경보가 어느 사업자·어느 묶음([aggregate])의 행인지 말할 수 있게 한다. [IllegalArgumentException] 하위라 기존 호출자 처리(503)는 그대로다.
 */
class StoredRowInvariantViolation(val businessId: BusinessId, val aggregate: Aggregate, cause: IllegalArgumentException) :
    IllegalArgumentException("stored rows violate a domain invariant", cause) {
    enum class Aggregate(val label: String) { CONTRACT("contract"), INTAKE("intake") }
}
