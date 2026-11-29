package com.paycore.master.merchant.application.required

import com.paycore.master.merchant.domain.SnapshotPriority

/**
 * MASTER 운영 지표(명세 §11 Observability, MASTER-DOMAIN-001 review m-7·m-8). label에 MID·merchantId 같은 식별자를 쓰지 않는다
 * (연산 코드·결과 분류만).
 */
interface MasterOperationalMetrics {
    fun adminOutcomeUnknown(operation: String)

    fun adminRetriesExhausted(operation: String)

    fun adminIdentifierCollision(operation: String)

    fun snapshotIssued(priority: SnapshotPriority)

    fun relayResult(result: String)

    /** 같은 revision인데 다시 조립한 내용이 다르다(revision 증가 누락 결함 — PAYMENT는 INTEGRITY_CONFLICT로 막는다). */
    fun revisionHashDrift()

    /** 옛 schemaVersion 발행 뒤 갱신 시점에 revision을 올려 현재 버전으로 다시 발행했다(MASTER-SNAPSHOT-002 §5.2). */
    fun schemaPromotion()

    /**
     * BIZ-CRIT-APPROVAL-001 S2 리뷰 MINOR-2: 승인 근거 실행 중 무결성 결함(정상 경로에서 불가능한 상태 — 업무 거절로 닫지 않고 TX rollback, ADMIN은 결과 불명 → 회복·만료 경로).
     * label은 연산 코드만.
     */
    fun integrityDefect(operation: String)

    /**
     * BIZ-GUIDE-ALIGN-001 §4.4(어긋남 방어): 목록 '계약 상태' 검색 조건(SQL 판정)으로 나온 행의 칸 값(Domain 판정)이 조건과 다르다 — 행마다 1. label 없음(표시용 — 결제·정산 효과 없음).
     */
    fun businessListContractFilterDrift()
}
