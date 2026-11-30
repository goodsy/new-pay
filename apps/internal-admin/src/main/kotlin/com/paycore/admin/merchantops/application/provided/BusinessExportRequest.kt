package com.paycore.admin.merchantops.application.provided

/**
 * 내려받기 요청: 화면 목록과 같은 조건·정렬([criteria] — `after`·`limit` 없음)과 내려받는 사유.
 * 사유 원문은 형식 판정에만 쓰고 감사·로그·예외에 남기지 않는다.
 */
data class BusinessExportRequest(val criteria: BusinessSearchCriteria, val reason: Reason) {

    /** 본문의 `reason` 필드. */
    sealed interface Reason {
        /** 필드 없음 또는 JSON null. */
        data object Absent : Reason

        /** 문자열이 아닌 JSON 값. */
        data object NotText : Reason

        class Text(val value: String) : Reason {
            override fun toString(): String = "Text(***)"
        }
    }
}
