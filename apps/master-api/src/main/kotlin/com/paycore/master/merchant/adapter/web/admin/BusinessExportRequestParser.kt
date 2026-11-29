package com.paycore.master.merchant.adapter.web.admin

import com.paycore.master.merchant.application.provided.BusinessExportFilter

/**
 * 사업자 목록 내보내기 본문 엄격 해석(BIZ-GUIDE-ALIGN-001 §6.2 — `POST /internal/v1/admin/businesses/exports`): JSON 객체, 목록과 **같은 조건·정렬 필드·규칙**([BusinessListCriteriaParser] —
 * 같은 함수) + **`limit` 필수**(JSON 정수 1..[BusinessExportFilter.MAX_LIMIT]). `after`·`registrationNumber`·모르는 필드·중복 key·뒤따르는 토큰은 거부. 어긋나면 null(400 `REQUEST_MALFORMED` —
 * 필드·값 미반환).
 */
object BusinessExportRequestParser {

    private val FIELDS = BusinessListCriteriaParser.FIELDS + "limit"

    fun parse(body: ByteArray): BusinessExportFilter? = runCatching {
        val root = BusinessListCriteriaParser.mapper.readTree(body)
        if (root == null || !root.isObject || root.propertyNames().any { it !in FIELDS }) return null
        val limit = BusinessListCriteriaParser.intIn(root.get("limit") ?: return null, 1..BusinessExportFilter.MAX_LIMIT)
        BusinessExportFilter(BusinessListCriteriaParser.parse(root), limit)
    }.getOrNull()
}
