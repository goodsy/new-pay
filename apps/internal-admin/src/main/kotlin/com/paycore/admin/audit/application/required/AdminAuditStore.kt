package com.paycore.admin.audit.application.required

import com.paycore.admin.audit.domain.AdminAuditEvent

/**
 * append-only 감사 기록(§14 Store ① — 결정 로그). 호출자 TX 안에서만(감사 저장 실패 = 행위 실패 — 같은 TX rollback). 수정·삭제 연산 없음.
 * ADMIN-BIZ-UI-FB-001 B3: [AdminAuditEvent.businessListTargets]가 있으면 같은 호출(같은 TX)에서 그 행의 반환 사업자 키 행도 쓴다(감사 행 → 키 행 순서, 하나라도 실패하면 예외).
 */
interface AdminAuditStore {
    fun append(event: AdminAuditEvent)
}
