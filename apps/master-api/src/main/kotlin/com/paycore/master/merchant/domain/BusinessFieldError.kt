package com.paycore.master.merchant.domain

/**
 * 필드 오류(명세 §4.6 — 지침서 §8 "필드별 오류 반환"). [path]·[code]만 담고 **입력 값을 담지 않는다**. path 문법은 §4.6
 * (`registration.phoneNumber`, `representatives[0].name`, `categories` 등 — i는 요청 목록의 0부터 위치).
 */
data class BusinessFieldError(val path: String, val code: BusinessFieldErrorCode)

/** §4.6 code 집합(API 응답 값 — BIZ-2 골든이 고정한다). */
enum class BusinessFieldErrorCode {
    REQUIRED,
    FORMAT,
    TOO_LONG,
    TOO_MANY,
    DUPLICATE,
    NOT_ALLOWED,
    SOLE_WITH_OTHERS,
    /** 옛 B4 담당자 규칙 code — BIZ-KYC-CONTACT-001 S2부터 담당자에 쓰지 않는다([PRIMARY_CONTACT_REQUIRED]·[ROLE_REQUIRED]로 대체). 골든 code 집합 호환을 위해 남긴다. */
    PRIMARY_REQUIRED,
    /** 옛 B4 담당자 규칙 code — S2부터 주 담당자 여러 명 허용이라 쓰지 않는다(호환을 위해 남긴다). */
    PRIMARY_MULTIPLE,
    ACTUAL_SAME_AS_REGISTERED,
    BUSINESS_TYPE_ITEM_REQUIRED,

    /** BIZ-KYC-CONTACT-001 S2(§6.5 — BR-BIZ-472): 등록 완료 목표에 주 담당자 0명(path `contacts`). */
    PRIMARY_CONTACT_REQUIRED,

    /** BIZ-KYC-CONTACT-001 S2(§6.5 — BR-BIZ-490): 업무 담당자 역할 0개(path `contacts[i].roles`). */
    ROLE_REQUIRED,

    /** SEC-BIZ-001 M-1(BR-BIZ-305): '사유 및 비고'에 카드번호 패턴 — 고정 code(ADMIN `OperatorCancelInputRules.CARD_NUMBER_PATTERN`·MERCHANT-FLOW-001과 같은 이름). */
    CARD_NUMBER_PATTERN,
}