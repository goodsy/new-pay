package com.paycore.master.merchant.application.required

import com.paycore.master.merchant.application.provided.BusinessContractSummary
import com.paycore.master.merchant.application.provided.BusinessDirectoryItem
import com.paycore.master.merchant.application.provided.BusinessExportItem
import com.paycore.master.merchant.application.provided.registrationNumberLogText
import com.paycore.master.merchant.application.provided.representativeNameLogText
import com.paycore.master.merchant.domain.BusinessPiiMask
import com.paycore.master.merchant.domain.BusinessRegistrationNumber
import java.time.Instant

/**
 * 목록 한 행(SQL 결과 — §6.2 열 + ADMIN-BIZ-UI-FB-001 B2 `createdAt` = `business.created_at`, D-GOV-008 ② '최초 저장일'). '계약 상태'는 없다 — [toItem]에서 Query Service가 계산한 값을 붙인다.
 * 등록번호·대표자 이름은 원문(D-BIZ-007, ADMIN-BIZ-UI-FB-001 B3 — D-GOV-028 ①), 로그 문자열은 마스킹([toString] — BR-BIZ-043).
 */
data class BusinessDirectoryRow(
    val businessId: String,
    val businessName: String,
    val registrationNumber: String,
    val businessType: String?,
    val registrationStatus: String,
    val verificationStatus: String,
    val representativeName: String?,
    val representativeCount: Long,
    val merchantCount: Long,
    val createdAt: Instant,
    val updatedAt: Instant,
) {
    fun toItem(contractSummary: BusinessContractSummary) = BusinessDirectoryItem(
        businessId, businessName, registrationNumber, businessType, registrationStatus, verificationStatus, representativeName, representativeCount, merchantCount,
        contractSummary, createdAt, updatedAt,
    )

    /**
     * 내보내기 항목(BIZ-GUIDE-ALIGN-001 §6.2 — 마스킹 위치 = MASTER, 제안 BR-BIZ-460): 번호 앞 5자리([BusinessRegistrationNumber.exportMasked] — 형식만, 저장된 무효 번호도 같은 마스크),
     * 대표자 [BusinessPiiMask.name]. 원문 번호·대표자 원문·내부 키·확인 상태·대표자 수는 싣지 않는다.
     */
    fun toExportItem(contractSummary: BusinessContractSummary) = BusinessExportItem(
        businessName = businessName, registrationNumberMasked = BusinessRegistrationNumber(registrationNumber).exportMasked(),
        representativeNameMasked = representativeName?.let(BusinessPiiMask::name), businessType = businessType, registrationStatus = registrationStatus,
        contractSummary = contractSummary, merchantCount = merchantCount, createdAt = createdAt, updatedAt = updatedAt,
    )

    /** 로그 마스킹 유지(D-BIZ-007 번호, BR-BIZ-043 대표자 이름 — [representativeNameLogText]). */
    override fun toString(): String =
        "BusinessDirectoryRow(businessId=$businessId, businessName=$businessName, registrationNumber=${registrationNumberLogText(registrationNumber)}, " +
            "businessType=$businessType, registrationStatus=$registrationStatus, verificationStatus=$verificationStatus, representativeName=${representativeNameLogText(representativeName)}, " +
            "representativeCount=$representativeCount, merchantCount=$merchantCount, createdAt=$createdAt, updatedAt=$updatedAt)"
}
