package com.paycore.admin.merchantops.application.required

import com.paycore.admin.merchantops.application.provided.BusinessSearchCriteria

/**
 * MASTER 사업자 목록 내보내기 읽기(`POST /internal/v1/admin/businesses/exports`). DB TX 안에서 부르면 `IllegalStateException`이다.
 *
 * [criteria]의 영업 담당자 조건은 계정으로 풀린 값이어야 한다. 찾음 문서는 `{items, more}`이고 `items`는 [limit] 이하, `more`이면 비어 있다.
 * 모양이 다르거나 응답이 상한을 넘으면 Unavailable이다.
 */
interface MasterBusinessExportGateway {
    fun export(criteria: BusinessSearchCriteria, limit: Int): MasterCallResult
}
