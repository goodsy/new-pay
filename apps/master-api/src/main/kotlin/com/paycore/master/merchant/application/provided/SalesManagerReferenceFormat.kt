package com.paycore.master.merchant.application.provided

/**
 * 관리 채널이 받는 영업 담당자 참조 형식(ADMIN-BIZ-UI-FB-001 B4 — 명세 rev 0.3a §4.5·§4.11, 리뷰 NIT-2): ADMIN 정규형 `admin:adm_<ULID>`만. Demo seed 표시는 관리 채널 형식이 아니다
 * (Demo seed 경로 전용 — 판정·이중 방어는 application `BusinessSalesManagerRefs`). web parser와 application 관문이 같은 문법을 쓰도록 공개 경계에 둔다.
 */
object SalesManagerReferenceFormat {
    val ADMIN_ACCOUNT: Regex = Regex("^admin:adm_[0-9A-HJKMNP-TV-Z]{26}$")
}
