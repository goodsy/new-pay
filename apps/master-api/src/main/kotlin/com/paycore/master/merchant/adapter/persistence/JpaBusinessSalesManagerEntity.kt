package com.paycore.master.merchant.adapter.persistence

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.IdClass
import jakarta.persistence.Table
import org.hibernate.Hibernate
import java.io.Serializable
import java.time.Instant

/**
 * `business_sales_manager` 행(ADMIN-BIZ-UI-FB-001 B4 V29 — 명세 rev 0.3a §4.5·§4.9: 영업 담당자 기간 행). DB 행 모양만 가진다 — 지정·변경·해제 판정은 순수 Domain
 * `Business.assignSalesManager`·`BusinessSalesManagerState`, 변환은 [JpaBusinessSalesManagerStore].
 *
 * JPA 선택(이 코드의 역할·예·이유·주의점):
 * - **역할**: 배정 기록 저장. **예**: 김OO → 이OO 변경 = 김OO 행 [end](effective_to·ended_by 채움) → 명시 flush → 이OO 행 persist(순번 + 1). 해제는 종료만(빈 배정 행 없음).
 * - **연관 매핑 없음**: `JpaBusinessEntity`에 `@OneToMany(cascade)`로 붙이지 않는다 — Root 변경 감지·cascade가 사업자 `@Version`을 올리거나(배정은 사업자 version 불변이어야 한다 —
 *   승인 대기 제안 무효 방지, BR-BIZ-420) 종료 행을 지우는 경로를 구조적으로 없앤다. 별도 Store가 명시적으로 저장한다(`JpaBusinessRepository`의 하위 행 관례).
 * - **불변 열 `updatable = false`**: 소속·순번·담당자·시작 시각·배정자는 INSERT 때만 쓴다. 변경 감지 UPDATE의 SET에 들어갈 수 있는 열은 종료 기록뿐이다(표 단위 UPDATE 권한의
 *   adapter 측 방어 — V30, V16 관례).
 * - **@Version 없음**: 이 행은 낙관적 잠금 대상이 아니다 — 동시 배정은 사업자 행 `PESSIMISTIC_WRITE`(version 증가 없음)로 직렬화되고, 생성 열 `current_key` UNIQUE(매핑하지 않음 — DB 계산)가
 *   이중 방어다. 복합 PK는 `@IdClass`(접수 건 선례).
 * - **주의(flush 순서)**: Hibernate는 flush 때 INSERT를 UPDATE보다 먼저 보낸다 → 종료 UPDATE 뒤 명시 flush를 하지 않으면 새 행 INSERT가 아직 열린 옛 행과 `uk_bsm_current`에서 1062.
 * - data class가 아니다. equals/hashCode는 바뀌지 않는 키만, toString은 키·종료 여부만(계정 참조 값 없음).
 */
@Entity
@IdClass(JpaBusinessSalesManagerEntity.Key::class)
@Table(name = "business_sales_manager")
class JpaBusinessSalesManagerEntity protected constructor() {
    @field:Id
    @field:Column(name = "business_id", nullable = false, updatable = false, length = 64)
    lateinit var businessId: String
        protected set

    @field:Id
    @field:Column(name = "assignment_seq", nullable = false, updatable = false)
    var assignmentSeq: Int = 0
        protected set

    @field:Column(name = "manager_ref", nullable = false, updatable = false, length = 64)
    lateinit var managerRef: String
        protected set

    @field:Column(name = "effective_from", nullable = false, updatable = false)
    lateinit var effectiveFrom: Instant
        protected set

    @field:Column(name = "effective_to")
    var effectiveTo: Instant? = null
        protected set

    @field:Column(name = "assigned_by", nullable = false, updatable = false, length = 64)
    lateinit var assignedBy: String
        protected set

    @field:Column(name = "ended_by", length = 64)
    var endedBy: String? = null
        protected set

    /** 종료 기록(유일한 UPDATE — effective_to·ended_by). 이미 종료된 행은 다시 종료하지 않는다. */
    fun end(at: Instant, by: String) {
        check(effectiveTo == null) { "assignment already ended" }
        effectiveTo = at
        endedBy = by
    }

    data class Key(var businessId: String = "", var assignmentSeq: Int = 0) : Serializable

    override fun equals(other: Any?): Boolean =
        this === other || (
            other != null && Hibernate.getClass(this) == Hibernate.getClass(other) && businessId == (other as JpaBusinessSalesManagerEntity).businessId &&
                assignmentSeq == other.assignmentSeq
            )

    override fun hashCode(): Int = 31 * businessId.hashCode() + assignmentSeq

    override fun toString(): String = "JpaBusinessSalesManagerEntity(businessId=$businessId, assignmentSeq=$assignmentSeq, ended=${effectiveTo != null})"

    companion object {
        fun newRow(businessId: String, seq: Int, managerRef: String, at: Instant, by: String) = JpaBusinessSalesManagerEntity().also {
            it.businessId = businessId
            it.assignmentSeq = seq
            it.managerRef = managerRef
            it.effectiveFrom = at
            it.assignedBy = by
        }
    }
}
