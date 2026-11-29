package com.paycore.master.merchant.application.provided

import com.paycore.master.merchant.domain.BusinessId
import java.time.Instant

/**
 * BIZ-GUIDE-ALIGN-001 §4.2(값 커서 — 제안 BR-BIZ-444): '더 보기'가 이어 갈 자리 = 앞 쪽 마지막 행의 (정렬 값, 사업자 키)와 그 쪽의 정렬 기준·방향. MASTER가 만들고 MASTER가 해석한다
 * (글자 모양은 web adapter `BusinessListCursorCodec`, ADMIN은 불투명하게 넘긴다). 수정일·상호는 바뀌는 값이라 사업자 키만으로는 이어 갈 수 없다(§4.2 (a) 비채택).
 * [key]는 [sort]의 종류와 맞아야 한다(시각 정렬 = [Key.At], 상호 정렬 = [Key.Name]). 상호는 목록 응답에 이미 보이는 값이며 감사·로그에는 남기지 않는다([toString] — C-13·BR-BIZ-043).
 */
data class BusinessListCursor(
    val businessId: BusinessId,
    val sort: BusinessListSort,
    val direction: BusinessListSortDirection,
    val key: Key,
) {
    init {
        require((sort == BusinessListSort.DISPLAY_NAME) == (key is Key.Name)) { "cursor key kind must match the sort" }
    }

    /** 정렬 값. [At]은 UTC ms 순간, [Name]은 저장된 상호 원문. */
    sealed interface Key {
        data class At(val at: Instant) : Key

        data class Name(val value: String) : Key {
            override fun toString(): String = "Name(***)"
        }
    }

    override fun toString(): String = "BusinessListCursor(businessId=${businessId.value}, sort=$sort, direction=$direction)"
}
