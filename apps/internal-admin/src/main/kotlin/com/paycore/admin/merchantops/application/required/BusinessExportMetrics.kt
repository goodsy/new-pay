package com.paycore.admin.merchantops.application.required

/** 내려받기 지표. label은 결과 분류뿐이다(조건·사유·actor 없음). */
interface BusinessExportMetrics {
    /** `paycore.admin.ops.business_list_export{result}`. */
    fun exported(result: String)

    /** `paycore.admin.ops.business_list_export_rows` — 파일 행 수 분포(label 없음). */
    fun exportedRows(rows: Int)
}
