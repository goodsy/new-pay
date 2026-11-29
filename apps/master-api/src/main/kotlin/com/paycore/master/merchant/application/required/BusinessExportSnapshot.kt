package com.paycore.master.merchant.application.required

import com.paycore.master.merchant.domain.BusinessContract
import com.paycore.master.merchant.domain.BusinessId
import com.paycore.master.merchant.domain.ContractIntakeStatus

/**
 * [BusinessExportReader.read] 결과(한 읽기 TX의 스냅샷). [more]이면 [rows]·[latestContracts]·[latestIntakeStatuses]는 비어 있다(초과 사실만). 아니면 [rows] = 조건의 모든 행(정렬 그대로, ≤ limit).
 */
data class BusinessExportSnapshot(
    val rows: List<BusinessDirectoryRow>,
    val more: Boolean,
    val latestContracts: Map<BusinessId, BusinessContract>,
    val latestIntakeStatuses: Map<BusinessId, ContractIntakeStatus>,
) {
    init {
        require(!more || (rows.isEmpty() && latestContracts.isEmpty() && latestIntakeStatuses.isEmpty())) { "an over-limit snapshot carries no rows" }
    }

    companion object {
        val OVER_LIMIT = BusinessExportSnapshot(emptyList(), true, emptyMap(), emptyMap())
    }
}
