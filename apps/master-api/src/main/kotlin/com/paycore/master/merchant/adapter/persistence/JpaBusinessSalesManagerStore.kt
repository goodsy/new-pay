package com.paycore.master.merchant.adapter.persistence

import com.paycore.master.merchant.adapter.persistence.PersistenceFailures.translate
import com.paycore.master.merchant.application.required.BusinessSalesManagerStore
import com.paycore.master.merchant.domain.ActorRef
import com.paycore.master.merchant.domain.BusinessId
import com.paycore.master.merchant.domain.BusinessSalesManagerAssignment
import com.paycore.master.merchant.domain.BusinessSalesManagerChange
import com.paycore.master.merchant.domain.BusinessSalesManagerState
import com.paycore.master.merchant.domain.SalesManagerRef
import jakarta.persistence.EntityManager
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Propagation
import org.springframework.transaction.annotation.Transactional

/**
 * 영업 담당자 기간 행 저장(ADMIN-BIZ-UI-FB-001 B4 — 명세 rev 0.3a §4.5·§4.9; JPA 선택의 역할·예·이유·주의는 [JpaBusinessSalesManagerEntity]). 호출자는 **사업자 행 잠금 뒤**에 부른다
 * (같은 사업자의 배정은 그 잠금으로 직렬화된다 — 이 표에 별도 잠금 없음). 저장 순서: 현재 행 종료 → **명시 flush**(종료 UPDATE를 먼저 DB에 반영) → 새 행 persist → flush
 * (제약 위반을 Port 안에서 [com.paycore.master.merchant.application.required.PersistenceFailure]로 드러낸다 — 현재 1행 UNIQUE·PK 위반은 결함 `BUSINESS_SALES_MANAGER_ROW`).
 * 저장 전 확인(결함 방어): 종료할 행이 지금 현재 행과 같고, 새 순번 = 최신 순번 + 1이어야 한다(잠금 우회·오래된 상태로 덮어쓰지 않는다).
 */
@Component
@Transactional(propagation = Propagation.MANDATORY)
class JpaBusinessSalesManagerStore(
    private val rows: BusinessSalesManagerJpaRepository,
    private val entityManager: EntityManager,
) : BusinessSalesManagerStore {

    override fun state(businessId: BusinessId): BusinessSalesManagerState = translate(ENTITY) {
        val current = rows.findCurrent(businessId.value)
        check(current.size <= 1) { "a business has at most one current sales manager" }
        BusinessSalesManagerState(businessId, current.singleOrNull()?.let(::toAssignment), rows.latestSeq(businessId.value))
    }

    override fun apply(change: BusinessSalesManagerChange): Unit = translate(ENTITY) {
        val id = change.businessId.value
        // ① 읽기·확인을 모두 먼저(리뷰 m-1): 읽기 JPQL의 auto-flush가 종료 UPDATE를 대신 내보내 명시 flush의 의미를 가리지 않게, 종료 기록 전에 끝낸다.
        val current = rows.findCurrent(id).singleOrNull()
        check(current?.assignmentSeq == change.ended?.assignmentSeq) { "the change must end the assignment that is current under the business lock" }
        val latest = rows.latestSeq(id)
        change.added?.let { check(it.assignmentSeq == latest + 1) { "a new assignment takes the next sequence" } }
        // ② 종료 → 명시 flush(종료 UPDATE를 DB에 먼저 — 없으면 Hibernate가 INSERT를 먼저 보내 uk_bsm_current 1062) → 새 행 persist → flush.
        current?.end(change.at, change.by.value)
        entityManager.flush()
        change.added?.let { added ->
            entityManager.persist(JpaBusinessSalesManagerEntity.newRow(id, added.assignmentSeq, added.manager.value, added.since, added.assignedBy.value))
        }
        entityManager.flush()
    }

    private fun toAssignment(row: JpaBusinessSalesManagerEntity) = BusinessSalesManagerAssignment(
        BusinessId(row.businessId), row.assignmentSeq, SalesManagerRef(row.managerRef), row.effectiveFrom, ActorRef(row.assignedBy),
    )

    private companion object {
        const val ENTITY = "BusinessSalesManager"
    }
}
