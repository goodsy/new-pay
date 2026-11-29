package com.paycore.admin.merchantops.application

/**
 * 스프레드시트 수식 주입 방어(BIZ-GUIDE-ALIGN-001 §6.5 — D-GOV-031 ④, 제안 BR-BIZ-466 — 순수 함수, POI 무관). 문자열 셀 값이 `=`·`+`·`-`·`@`·탭(U+0009)·CR(U+000D)·
 * 전각 `＝`(U+FF1D)·`＋`(U+FF0B)·`－`(U+FF0D)·`＠`(U+FF20)로 **시작**하면 앞에 `'`(U+0027)를 붙인다(값이 바뀐 것이 보이고 CSV로 다시 저장해도 무력화 유지). 중간의 같은 문자·빈 문자열은 그대로.
 * 모든 문자열 셀에 같은 함수 하나로 적용한다(workbook writer).
 */
object SpreadsheetCellText {
    private val TRIGGERS = setOf('=', '+', '-', '@', '\t', '\r', '＝', '＋', '－', '＠')
    const val PREFIX = "'"

    fun guard(value: String): String = if (value.isNotEmpty() && value[0] in TRIGGERS) PREFIX + value else value
}
