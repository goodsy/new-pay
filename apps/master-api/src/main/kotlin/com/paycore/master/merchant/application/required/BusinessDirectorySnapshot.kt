package com.paycore.master.merchant.application.required

import com.paycore.master.merchant.application.provided.BusinessListCursor
import com.paycore.master.merchant.domain.BusinessContract
import com.paycore.master.merchant.domain.BusinessId
import com.paycore.master.merchant.domain.ContractIntakeStatus

/**
 * [BusinessDirectoryReader.search] 결과(한 읽기 TX의 스냅샷). [rows] = 목록 한 쪽(정렬 그대로), [next] = 다음 쪽이 있으면 마지막 행 자리의 값 커서(BIZ-GUIDE-ALIGN-001 §4.2).
 * [latestContracts]·[latestIntakeStatuses]는 그 쪽 사업자만 담는다(없는 사업자는 키 없음). 계약 상태는 여기서 계산하지 않는다(Query Service — 표시용).
 */
data class BusinessDirectorySnapshot(
    val rows: List<BusinessDirectoryRow>,
    val next: BusinessListCursor?,
    val latestContracts: Map<BusinessId, BusinessContract>,
    val latestIntakeStatuses: Map<BusinessId, ContractIntakeStatus>,
)
