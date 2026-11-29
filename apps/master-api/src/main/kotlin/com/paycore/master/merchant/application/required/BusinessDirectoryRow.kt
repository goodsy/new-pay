package com.paycore.master.merchant.application.required

import com.paycore.master.merchant.application.provided.BusinessContractSummary
import com.paycore.master.merchant.application.provided.BusinessDirectoryItem
import com.paycore.master.merchant.application.provided.registrationNumberLogText
import java.time.Instant

/**
 * 목록 한 행(SQL 결과 — §6.2 열 + ADMIN-BIZ-UI-FB-001 B2 `createdAt` = `business.created_at`, D-GOV-008 ② '최초 저장일'). '계약 상태'는 없다 — [toItem]에서 Query Service가 계산한 값을 붙인다.
 * 등록번호는 원문(D-BIZ-007), 로그 문자열은 마스킹([toString]).
 */
data class BusinessDirectoryRow(
    val businessId: String,
    val businessName: String,
    val registrationNumber: String,
    val businessType: String?,
    val registrationStatus: String,
    val verificationStatus: String,
    val representativeNameMasked: String?,
    val representativeCount: Long,
    val merchantCount: Long,
    val createdAt: Instant,
    val updatedAt: Instant,
) {
    fun toItem(contractSummary: BusinessContractSummary) = BusinessDirectoryItem(
        businessId, businessName, registrationNumber, businessType, registrationStatus, verificationStatus, representativeNameMasked, representativeCount, merchantCount,
        contractSummary, createdAt, updatedAt,
    )

    /** 로그 마스킹 유지(D-BIZ-007). */
    override fun toString(): String =
        "BusinessDirectoryRow(businessId=$businessId, businessName=$businessName, registrationNumber=${registrationNumberLogText(registrationNumber)}, " +
            "businessType=$businessType, registrationStatus=$registrationStatus, verificationStatus=$verificationStatus, representativeNameMasked=$representativeNameMasked, " +
            "representativeCount=$representativeCount, merchantCount=$merchantCount, createdAt=$createdAt, updatedAt=$updatedAt)"
}
