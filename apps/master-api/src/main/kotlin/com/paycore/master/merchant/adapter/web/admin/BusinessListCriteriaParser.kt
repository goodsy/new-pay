package com.paycore.master.merchant.adapter.web.admin

import com.paycore.master.merchant.application.provided.BusinessListContractStatus
import com.paycore.master.merchant.application.provided.BusinessListCriteria
import com.paycore.master.merchant.application.provided.BusinessListSort
import com.paycore.master.merchant.application.provided.BusinessListSortDirection
import com.paycore.master.merchant.application.provided.SalesManagerReferenceFormat
import com.paycore.master.merchant.domain.BusinessRegistrationStatus
import com.paycore.master.merchant.domain.BusinessType
import com.paycore.master.merchant.domain.DisplayName
import com.paycore.master.merchant.domain.SalesManagerRef
import tools.jackson.core.StreamReadFeature
import tools.jackson.databind.DeserializationFeature
import tools.jackson.databind.JsonNode
import tools.jackson.databind.json.JsonMapper
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.ResolverStyle

/**
 * 사업자 목록 **조건·정렬** 해석의 한 곳(BIZ-GUIDE-ALIGN-001 §6.2 — 목록 [BusinessSearchRequestParser]와 내보내기 [BusinessExportRequestParser] 두 진입점이 같은 함수를 쓴다). 규칙은
 * [BusinessSearchRequestParser] KDoc 그대로(상호 문자 규칙, enum 이름, KST 실재 날짜·from ≤ to, `sort`·`direction` 둘 다 또는 둘 다 없음, `contractStatus` 하나, `salesManager` = `admin:adm_<ULID>`).
 * 위반은 예외(호출 parser의 `runCatching`이 null로 바꾼다 — 400 `REQUEST_MALFORMED`, 필드·값 미반환). 필드 집합 검사(모르는 필드)는 호출 parser가 한다.
 */
internal object BusinessListCriteriaParser {

    /** 엄격 JSON: 중복 key·뒤따르는 토큰 거부(두 parser 공용). */
    val mapper: JsonMapper = JsonMapper.builder()
        .enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
        .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
        .build()

    val FIELDS = setOf(
        "displayNamePrefix", "businessType", "registrationStatus", "createdFrom", "createdTo", "sort", "direction", "updatedFrom", "updatedTo", "contractStatus", "salesManager",
    )
    private val DATE_TEXT = Regex("^[0-9]{4}-[0-9]{2}-[0-9]{2}$")
    private val DATE: DateTimeFormatter = DateTimeFormatter.ofPattern("uuuu-MM-dd").withResolverStyle(ResolverStyle.STRICT)

    fun parse(root: JsonNode): BusinessListCriteria {
        val prefix = text(root, "displayNamePrefix")?.also { require(DisplayName.errorOf(it) == null) { "displayNamePrefix" } }
        val sortText = text(root, "sort")
        val directionText = text(root, "direction")
        require((sortText == null) == (directionText == null)) { "sort and direction" }
        val salesManager = text(root, "salesManager")?.also { require(SalesManagerReferenceFormat.ADMIN_ACCOUNT.matches(it)) { "salesManager" } }?.let(::SalesManagerRef)
        return BusinessListCriteria(
            displayNamePrefix = prefix?.let(::DisplayName),
            businessType = text(root, "businessType")?.let { v -> BusinessType.entries.single { it.name == v } },
            registrationStatus = text(root, "registrationStatus")?.let { v -> BusinessRegistrationStatus.entries.single { it.name == v } },
            createdFrom = text(root, "createdFrom")?.let(::date),
            createdTo = text(root, "createdTo")?.let(::date),
            sort = sortText?.let { v -> BusinessListSort.entries.single { it.name == v } } ?: BusinessListSort.CREATED_AT,
            direction = directionText?.let { v -> BusinessListSortDirection.entries.single { it.name == v } } ?: BusinessListSortDirection.DESC,
            updatedFrom = text(root, "updatedFrom")?.let(::date),
            updatedTo = text(root, "updatedTo")?.let(::date),
            contractStatus = text(root, "contractStatus")?.let { v -> BusinessListContractStatus.entries.single { it.name == v } },
            salesManager = salesManager,
        )
    }

    /** JSON 정수 [range] 안이면 그 값, 아니면 예외(문자열·소수·범위 밖). */
    fun intIn(node: JsonNode, range: IntRange): Int {
        require(node.isIntegralNumber && node.canConvertToInt()) { "integer" }
        return node.asInt().also { require(it in range) { "range" } }
    }

    /** 필드가 없으면 null, 있으면 JSON 문자열이어야 한다(아니면 예외 → 전체 null). */
    fun text(root: JsonNode, name: String): String? {
        val node = root.get(name) ?: return null
        require(node.isString) { "type" }
        return node.asString()
    }

    private fun date(value: String): LocalDate {
        require(DATE_TEXT.matches(value)) { "date format" }
        return LocalDate.parse(value, DATE)
    }
}
