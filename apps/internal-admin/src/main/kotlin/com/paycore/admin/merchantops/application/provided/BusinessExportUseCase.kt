package com.paycore.admin.merchantops.application.provided

import com.paycore.admin.account.application.provided.AdminRequestContext

/**
 * 사업자 목록 마스킹 엑셀 내려받기(BIZ-GUIDE-ALIGN-001 §6.3).
 *
 * 판정 순서는 앞단 → 내보내기 역할·조회 범위 → 조건·사유 형식 → 내보내기 창 → 사업자 조회 창 → MASTER → 행 상한 → 파일 생성 → 감사다.
 * 앞단 거절과 형식 오류는 감사하지 않고, 그 밖의 결과는 호출마다 `BUSINESS_LIST_EXPORTED` 1행을 남긴다. 감사가 실패하면 파일을 돌려주지 않는다.
 */
interface BusinessExportUseCase {
    fun export(actorId: String, request: BusinessExportRequest, context: AdminRequestContext): BusinessExportResult

    /** 본문이 엄격 해석에 실패했다. 내보내기 역할 밖이면 403과 감사(`body=MALFORMED;reason=-`), 안이면 감사 없는 400이다. */
    fun rejectMalformed(actorId: String, context: AdminRequestContext): BusinessExportResult
}
