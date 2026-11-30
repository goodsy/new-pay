package com.paycore.master.merchant.adapter.persistence

import jakarta.persistence.Column
import jakarta.persistence.Embeddable
import jakarta.persistence.EmbeddedId
import jakarta.persistence.Entity
import jakarta.persistence.Table
import org.hibernate.Hibernate
import org.hibernate.annotations.Immutable
import java.io.Serializable

/** (contact_id, role) 복합 키 — 담당자 한 행 안 역할 중복은 PK가 막는다. */
@Embeddable
class BusinessContactRoleKey protected constructor() : Serializable {
    @field:Column(name = "contact_id", nullable = false, updatable = false)
    var contactId: Long = 0
        protected set

    @field:Column(name = "role", nullable = false, updatable = false, length = 16)
    lateinit var role: String
        protected set

    override fun equals(other: Any?): Boolean = this === other || (other is BusinessContactRoleKey && contactId == other.contactId && role == other.role)

    override fun hashCode(): Int = 31 * contactId.hashCode() + role.hashCode()

    override fun toString(): String = "BusinessContactRoleKey($contactId#$role)"

    companion object {
        fun of(contactId: Long, role: String) = BusinessContactRoleKey().also {
            it.contactId = contactId
            it.role = role
        }
    }
}

/**
 * business_contact_role 행(BIZ-KYC-CONTACT-001 S2 §5.3 — V32). 업무 담당자 한 행의 역할 하나. **INSERT 전용**(`@Immutable` + `persist`만 — 역할이 바뀌면 담당자 행 자체가
 * 종료 + 새 행이 되므로 역할 행은 고칠 일이 없다, runtime 권한 `SELECT, INSERT`로 이중 방어 — V34). 연관 매핑 없음(담당자 Entity에 `@OneToMany` 없이 `IN (…)` 한 번 조회 —
 * cascade·orphanRemoval DELETE 경로 없음). 역할 값 범위는 `ck_bcrl_role`, 고아 역할은 `fk_bcrl_contact`가 막는다. 규칙(역할 1개 이상·주 담당자 1명 이상)은 Domain.
 */
@Entity
@Immutable
@Table(name = "business_contact_role")
class JpaBusinessContactRoleEntity protected constructor() {
    @field:EmbeddedId
    lateinit var key: BusinessContactRoleKey
        protected set

    override fun equals(other: Any?): Boolean =
        this === other || (other != null && Hibernate.getClass(this) == Hibernate.getClass(other) && key == (other as JpaBusinessContactRoleEntity).key)

    override fun hashCode(): Int = key.hashCode()

    override fun toString(): String = "JpaBusinessContactRoleEntity(key=$key)"

    companion object {
        fun newRow(contactId: Long, role: String) = JpaBusinessContactRoleEntity().also { it.key = BusinessContactRoleKey.of(contactId, role) }
    }
}
