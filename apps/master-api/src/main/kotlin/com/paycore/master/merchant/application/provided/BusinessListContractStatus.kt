package com.paycore.master.merchant.application.provided

import com.paycore.master.merchant.domain.BusinessContractStatus
import com.paycore.master.merchant.domain.ContractIntakeStatus

/**
 * BIZ-GUIDE-ALIGN-001 §4.3·§4.4(D-GOV-030 ⑫ — 제안 BR-BIZ-446): 목록 '계약 상태' 검색 조건 값 = 목록 '계약 상태' 칸([BusinessContractSummary])과 **같은 값** 하나 — 계약 없음([NONE]),
 * 접수 4상태(`INTAKE_…` — 사업자 계약이 없을 때 최신 접수 건 상태), 사업자 계약 5상태(`CONTRACT_…` — 최신 사업자 계약을 조회 시각에 판정). 표시용(판정 아님 — BR-BIZ-313).
 */
enum class BusinessListContractStatus(val kind: BusinessContractSummary.Kind, val status: String?) {
    NONE(BusinessContractSummary.Kind.NONE, null),
    INTAKE_CONSULTING(BusinessContractSummary.Kind.INTAKE, ContractIntakeStatus.CONSULTING.name),
    INTAKE_DOCUMENT_RECEIVED(BusinessContractSummary.Kind.INTAKE, ContractIntakeStatus.DOCUMENT_RECEIVED.name),
    INTAKE_COMPLETED(BusinessContractSummary.Kind.INTAKE, ContractIntakeStatus.COMPLETED.name),
    INTAKE_REJECTED(BusinessContractSummary.Kind.INTAKE, ContractIntakeStatus.REJECTED.name),
    CONTRACT_NOT_YET_EFFECTIVE(BusinessContractSummary.Kind.CONTRACT, BusinessContractStatus.NOT_YET_EFFECTIVE.name),
    CONTRACT_ACTIVE(BusinessContractSummary.Kind.CONTRACT, BusinessContractStatus.ACTIVE.name),
    CONTRACT_SUSPENDED(BusinessContractSummary.Kind.CONTRACT, BusinessContractStatus.SUSPENDED.name),
    CONTRACT_TERMINATED(BusinessContractSummary.Kind.CONTRACT, BusinessContractStatus.TERMINATED.name),
    CONTRACT_EXPIRED(BusinessContractSummary.Kind.CONTRACT, BusinessContractStatus.EXPIRED.name),
    ;

    /** 칸 값이 이 조건 값과 같은가(어긋남 판정 — §4.4 어긋남 방어). */
    fun matches(summary: BusinessContractSummary): Boolean = summary.kind == kind && summary.status == status

    companion object {
        fun of(summary: BusinessContractSummary): BusinessListContractStatus = entries.single { it.matches(summary) }
    }
}
