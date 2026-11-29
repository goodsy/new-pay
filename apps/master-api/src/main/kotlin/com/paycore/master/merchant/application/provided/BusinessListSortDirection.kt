package com.paycore.master.merchant.application.provided

/** BIZ-GUIDE-ALIGN-001 §4.1: 사업자 목록 정렬 방향. [code]는 값 커서의 방향 조각(`A`·`D` — [BusinessListCursor]). */
enum class BusinessListSortDirection(val code: Char) {
    ASC('A'),
    DESC('D'),
    ;

    companion object {
        fun ofCode(code: Char): BusinessListSortDirection? = entries.firstOrNull { it.code == code }
    }
}
