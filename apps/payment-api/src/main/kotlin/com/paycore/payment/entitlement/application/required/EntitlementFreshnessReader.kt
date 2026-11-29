package com.paycore.payment.entitlement.application.required

import com.paycore.payment.entitlement.application.provided.FreshnessOverview
import com.paycore.payment.entitlement.application.provided.MerchantCodeHoldRow
import java.time.Instant

/** 신선도 조회(jOOQ adapter.query). */
interface EntitlementFreshnessReader {
    fun overview(now: Instant): FreshnessOverview

    /** MCODE-SNAPSHOT-GUARD-001 §3.9: 현재 코드 Hold 가맹점 수(gauge — 막힘형 조건은 `EXISTS`, 정렬 없음). */
    fun merchantCodeHoldCount(): Long

    /** §3.9: 현재 Hold 목록(종류·kind·시작 revision·eventId — 시작 행 조회는 Hold 가맹점에 대해서만). */
    fun merchantCodeHolds(): List<MerchantCodeHoldRow>
}
