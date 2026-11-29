package com.paycore.admin.audit.adapter.persistence

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.IdClass
import jakarta.persistence.Table
import org.hibernate.annotations.Immutable
import java.io.Serializable

/**
 * `admin_audit_business_list_item` 행(ADMIN-BIZ-UI-FB-001 B3 §3.5a — D-GOV-029 ③): 사업자 목록 감사 행 하나가 반환한 사업자 키 하나(응답 순서 [ordinal] 1..50).
 * append-only — `@Immutable` + persist만(runtime SELECT·INSERT만, UPDATE·DELETE 1142 — V20). 감사 행 Entity와 **연관 매핑을 두지 않는다**: 부모 `event_id`는 flush로 받은 값을
 * 그대로 넣고([JpaAdminAuditStore]가 감사 행 → 키 행 순서로 같은 TX에서 쓴다), cascade·지연 로딩·dirty-check가 감사 행을 건드릴 여지를 없앤다. 복합 키는 `@IdClass`(값 객체 키 [Key]).
 * 원문 개인정보·상호 열 없음.
 */
@Entity
@Immutable
@Table(name = "admin_audit_business_list_item")
@IdClass(JpaAdminAuditBusinessListItemEntity.Key::class)
class JpaAdminAuditBusinessListItemEntity protected constructor() {
    @field:Id
    @field:Column(name = "event_id", nullable = false, updatable = false)
    var eventId: Long = 0
        protected set

    @field:Id
    @field:Column(name = "ordinal", nullable = false, updatable = false)
    var ordinal: Short = 0
        protected set

    @field:Column(name = "business_id", nullable = false, updatable = false, length = 30)
    lateinit var businessId: String
        protected set

    override fun equals(other: Any?): Boolean = this === other || (other is JpaAdminAuditBusinessListItemEntity && eventId == other.eventId && ordinal == other.ordinal)

    override fun hashCode(): Int = 31 * eventId.hashCode() + ordinal

    override fun toString(): String = "JpaAdminAuditBusinessListItemEntity(eventId=$eventId, ordinal=$ordinal)"

    /** 복합 키(JPA `@IdClass` 규약 — 인자 없는 생성자·equals/hashCode). */
    data class Key(val eventId: Long = 0, val ordinal: Short = 0) : Serializable

    companion object {
        fun newRow(eventId: Long, ordinal: Short, businessId: String) = JpaAdminAuditBusinessListItemEntity().also {
            it.eventId = eventId
            it.ordinal = ordinal
            it.businessId = businessId
        }
    }
}
