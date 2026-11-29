package com.paycore.payment.entitlement.application.provided

/** 권리 투영 신선도(운영 조회·지표, jOOQ). */
interface EntitlementFreshnessQuery {
    fun overview(): FreshnessOverview

    /**
     * 현재 가맹점 코드 Hold 가맹점 수(MCODE-SNAPSHOT-GUARD-001 §3.9 gauge — 경보 기준, BR-PAY-141 제안). DB에서 매번 다시 계산한다(응답 유실·재시작과 무관).
     * Domain Hold 정의(`SnapshotApplicationRule.holdOf`)와 같은 식 + 저장 내용 없는 코드 head도 EVIDENCE_MISSING으로 센다(MINOR-C).
     */
    fun merchantCodeHoldCount(): Long

    /** 현재 Hold 목록(§3.9 — merchantId 순, 코드 값 없음). */
    fun merchantCodeHolds(): List<MerchantCodeHoldRow>
}

data class FreshnessOverview(
    val heads: Long,
    val blockedHeads: Long,
    val expiredHeads: Long,
    val minLeaseRemainingMillis: Long?,
)
