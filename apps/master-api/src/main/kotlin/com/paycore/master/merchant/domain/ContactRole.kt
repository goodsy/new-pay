package com.paycore.master.merchant.domain

/**
 * 업무 담당자 역할(BIZ-KYC-CONTACT-001 §4.2 — D-GOV-040 ⑥⑦, BR-BIZ-471): 주 담당자·계약·정산·기술·보안. 한 담당자에 여러 역할, 같은 역할 여러 명 허용(주 담당자 여러 명 포함).
 * **선언 순서가 정규 순서**다 — 지문(`fp2`)·제안 content·변경 행 문자열·DB 저장·응답 배열은 모두 이 순서로 정렬한다(입력 순서 무관 — 집합).
 */
enum class ContactRole {
    PRIMARY,
    CONTRACT,
    SETTLEMENT,
    TECHNICAL,
    SECURITY,
    ;

    companion object {
        /** 옛 본문·옛 content의 `primary: true`가 뜻하는 역할 집합(§5.7 기본값 — 이 값이면 새 key를 내지 않는다). */
        val DEFAULT: Set<ContactRole> = setOf(PRIMARY)

        /** 정규 순서(선언 순서) 목록. */
        fun ordered(roles: Set<ContactRole>): List<ContactRole> = roles.sortedBy { it.ordinal }
    }
}
