package com.paycore.master.merchant.adapter.web.admin

import com.paycore.master.merchant.application.provided.BusinessSearchFilter

/**
 * 사업자 목록 검색 본문 엄격 해석(BUSINESS-PROFILE-001 §6.2 — [MerchantSearchRequestParser]와 같은 규칙): JSON 객체, **모든 필드 선택**, 모르는 필드·중복 key·뒤따르는 토큰·
 * 자료형 강제 변환 거부. `displayNamePrefix`는 상호 문자 규칙([DisplayName]), `businessType`·`registrationStatus`는 enum 이름, `createdFrom`·`createdTo`는 KST 달력 날짜
 * `yyyy-MM-dd`(실재 날짜, from ≤ to), `limit`은 JSON 정수 1..50(기본 20). **`registrationNumber` 필드는 없다**(번호 검색은 번호 조회만 — C-6,
 * 보내면 모르는 필드 400). 어긋나면 null(400 `REQUEST_MALFORMED` — 필드·값 미반환).
 *
 * BIZ-GUIDE-ALIGN-001 S2(§4.1~§4.3): `sort` ∈ CREATED_AT·UPDATED_AT·DISPLAY_NAME와 `direction` ∈ ASC·DESC는 **둘 다 오거나 둘 다 없다**(한쪽만 400 — 없으면 최초 저장일 최신순),
 * `after` = 값 커서([BusinessListCursorCodec] — 해독 전 길이·조각 검사, 요청 정렬·방향과 다른 커서 400, 옛 `biz_…` 단독 400), `updatedFrom`·`updatedTo` = 수정일 KST 날짜(최초 저장일과 같은 규칙),
 * `contractStatus` = `BusinessListContractStatus` 이름 하나, `salesManager` = 관리 채널 형식 `admin:adm_<ULID>`만(`system:demo-seed` 등 그 밖 거부).
 * 조건·정렬 해석은 [BusinessListCriteriaParser](내보내기 parser와 공유 — BIZ-GUIDE-ALIGN-001 §6.2), 이 parser는 쪽(`after`·`limit`)만 더한다.
 */
object BusinessSearchRequestParser {

    /** 목록 본문 필드 = 조건·정렬([BusinessListCriteriaParser.FIELDS] — 내보내기와 같은 해석) + 쪽(`after`·`limit`). */
    private val FIELDS = BusinessListCriteriaParser.FIELDS + setOf("after", "limit")
    val BUSINESS_ID = Regex("^biz_[0-9A-HJKMNP-TV-Z]{26}$")

    fun parse(body: ByteArray): BusinessSearchFilter? = runCatching {
        val root = BusinessListCriteriaParser.mapper.readTree(body)
        if (root == null || !root.isObject || root.propertyNames().any { it !in FIELDS }) return null
        val limit = root.get("limit")?.let { BusinessListCriteriaParser.intIn(it, 1..BusinessSearchFilter.MAX_LIMIT) } ?: BusinessSearchFilter.DEFAULT_LIMIT
        val c = BusinessListCriteriaParser.parse(root)
        val after = BusinessListCriteriaParser.text(root, "after")?.let { BusinessListCursorCodec.decode(it) ?: return null }
        if (after != null && (after.sort != c.sort || after.direction != c.direction)) return null
        BusinessSearchFilter(
            displayNamePrefix = c.displayNamePrefix,
            businessType = c.businessType,
            registrationStatus = c.registrationStatus,
            createdFrom = c.createdFrom,
            createdTo = c.createdTo,
            after = after,
            limit = limit,
            sort = c.sort,
            direction = c.direction,
            updatedFrom = c.updatedFrom,
            updatedTo = c.updatedTo,
            contractStatus = c.contractStatus,
            salesManager = c.salesManager,
        )
    }.getOrNull()
}
