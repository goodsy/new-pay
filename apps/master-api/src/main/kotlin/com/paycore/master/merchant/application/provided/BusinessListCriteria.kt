package com.paycore.master.merchant.application.provided

import com.paycore.master.merchant.domain.BusinessRegistrationStatus
import com.paycore.master.merchant.domain.BusinessType
import com.paycore.master.merchant.domain.DisplayName
import com.paycore.master.merchant.domain.SalesManagerRef
import java.time.Instant
import java.time.LocalDate

/**
 * 사업자 목록의 **조건·정렬**(BIZ-GUIDE-ALIGN-001 §6.2 — 목록 [BusinessSearchFilter]와 내보내기 [BusinessExportFilter]가 같은 값·같은 규칙을 쓰도록 한 곳에 둔다). 쪽 정보(`after`·`limit`)는 없다.
 * 필드 의미·검사는 [BusinessSearchFilter]와 같다(BR-BIZ-432·433, 제안 BR-BIZ-444~448). jOOQ 조건·정렬 SQL도 이 값 하나로 만든다(`JooqBusinessListQuery`).
 */
data class BusinessListCriteria(
    val displayNamePrefix: DisplayName? = null,
    val businessType: BusinessType? = null,
    val registrationStatus: BusinessRegistrationStatus? = null,
    val createdFrom: LocalDate? = null,
    val createdTo: LocalDate? = null,
    val sort: BusinessListSort = BusinessListSort.CREATED_AT,
    val direction: BusinessListSortDirection = BusinessListSortDirection.DESC,
    val updatedFrom: LocalDate? = null,
    val updatedTo: LocalDate? = null,
    val contractStatus: BusinessListContractStatus? = null,
    val salesManager: SalesManagerRef? = null,
) {
    init {
        require(createdFrom == null || createdTo == null || !createdFrom.isAfter(createdTo)) { "createdFrom must not be after createdTo" }
        require(updatedFrom == null || updatedTo == null || !updatedFrom.isAfter(updatedTo)) { "updatedFrom must not be after updatedTo" }
        require(salesManager == null || SalesManagerReferenceFormat.ADMIN_ACCOUNT.matches(salesManager.value)) { "salesManager must be an ADMIN account reference" }
    }

    /** 포함 하한 = createdFrom의 KST 00:00. */
    val createdAtFrom: Instant? get() = createdFrom?.let(::startOf)

    /** 제외 상한 = createdTo 다음 날의 KST 00:00(그 날 끝 포함). */
    val createdAtBefore: Instant? get() = createdTo?.plusDays(1)?.let(::startOf)

    /** 포함 하한 = updatedFrom의 KST 00:00. */
    val updatedAtFrom: Instant? get() = updatedFrom?.let(::startOf)

    /** 제외 상한 = updatedTo 다음 날의 KST 00:00(그 날 끝 포함). */
    val updatedAtBefore: Instant? get() = updatedTo?.plusDays(1)?.let(::startOf)

    /** 로그에 상호 접두를 남기지 않는다(L-3). */
    override fun toString(): String =
        "BusinessListCriteria(displayNamePrefix=${if (displayNamePrefix == null) "null" else "***"}, businessType=$businessType, registrationStatus=$registrationStatus, " +
            "createdFrom=$createdFrom, createdTo=$createdTo, sort=$sort, direction=$direction, updatedFrom=$updatedFrom, updatedTo=$updatedTo, " +
            "contractStatus=$contractStatus, salesManager=${salesManager?.value})"

    private fun startOf(date: LocalDate): Instant = date.atStartOfDay(BusinessSearchFilter.KST).toInstant()
}
