package com.paycore.master.merchant.adapter.persistence

import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param

/** 업무 담당자 역할 행(BIZ-KYC-CONTACT-001 S2) — 현재 담당자 행 ID 묶음으로 한 번에 읽는다(N+1 없음). 쓰기는 `EntityManager.persist`만(INSERT 전용). */
interface BusinessContactRoleJpaRepository : JpaRepository<JpaBusinessContactRoleEntity, BusinessContactRoleKey> {
    @Query("select r from JpaBusinessContactRoleEntity r where r.key.contactId in :contactIds")
    fun findByContactIds(@Param("contactIds") contactIds: Collection<Long>): List<JpaBusinessContactRoleEntity>
}
