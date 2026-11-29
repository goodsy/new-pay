package com.paycore.admin.audit.adapter.persistence

import com.paycore.admin.audit.application.required.AdminAuditStore
import com.paycore.admin.audit.domain.AdminAuditEvent
import jakarta.persistence.EntityManager
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Propagation
import org.springframework.transaction.annotation.Transactional

/**
 * [AdminAuditStore]: persist + flush(제약 위반이 호출자 TX의 이 지점에서 드러난다 — 감사 실패 = 행위 실패).
 * ADMIN-BIZ-UI-FB-001 B3(§3.5a): 사업자 목록 감사 행은 flush로 생성된 `event_id`(IDENTITY)를 받아 반환 키 행([JpaAdminAuditBusinessListItemEntity])을 응답 순서(ordinal 1..)로
 * persist + flush한다 — **같은 호출자 TX**라 키 행 실패(권한·CHECK·FK)는 감사 행까지 rollback한다. 연관 매핑은 두지 않는다(append-only 두 표를 명시 순서로 쓴다).
 */
@Component
@Transactional(propagation = Propagation.MANDATORY)
class JpaAdminAuditStore(private val entityManager: EntityManager) : AdminAuditStore {

    override fun append(event: AdminAuditEvent) {
        val row = JpaAdminAuditEventEntity.newRow(
            event.occurredAt, event.actorKind.name, event.actorId, event.actorDisplayName, event.executorActorId, event.action, event.targetActorId,
            event.resultCode, event.approvalId, event.correlationId, event.remoteIp, event.loginNameHmac, event.detail, event.reason, event.targetRef,
            event.targetMerchantId,
        )
        entityManager.persist(row)
        entityManager.flush()
        if (event.businessListTargets.isEmpty()) return
        val eventId = checkNotNull(row.eventId) { "audit event id is assigned on flush" }
        event.businessListTargets.forEachIndexed { index, businessId ->
            entityManager.persist(JpaAdminAuditBusinessListItemEntity.newRow(eventId, (index + 1).toShort(), businessId))
        }
        entityManager.flush()
    }
}
