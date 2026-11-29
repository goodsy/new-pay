package com.paycore.master.merchant.adapter.persistence

import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param

/** 영업 담당자 기간 행 읽기(쓰기는 [JpaBusinessSalesManagerStore]가 persist·종료 기록으로만 — Spring Data save는 쓰지 않는다). 둘 다 사업자 행 잠금 뒤 일반 SELECT. */
interface BusinessSalesManagerJpaRepository : JpaRepository<JpaBusinessSalesManagerEntity, JpaBusinessSalesManagerEntity.Key> {
    @Query("select r from JpaBusinessSalesManagerEntity r where r.businessId = :businessId and r.effectiveTo is null")
    fun findCurrent(@Param("businessId") businessId: String): List<JpaBusinessSalesManagerEntity>

    @Query("select coalesce(max(r.assignmentSeq), 0) from JpaBusinessSalesManagerEntity r where r.businessId = :businessId")
    fun latestSeq(@Param("businessId") businessId: String): Int
}
