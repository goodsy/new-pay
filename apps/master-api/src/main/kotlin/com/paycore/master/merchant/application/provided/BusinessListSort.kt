package com.paycore.master.merchant.application.provided

/**
 * BIZ-GUIDE-ALIGN-001 §4.1(D-GOV-030 ⑫ — BR-BIZ-432·444): 사업자 목록 정렬 기준. [code]는 '더 보기' 값 커서의 정렬 조각(`C`·`U`·`N` — [BusinessListCursor])이다.
 * - [CREATED_AT] '최초 저장일'(`business.created_at` — D-GOV-008 ②), [UPDATED_AT] '수정일'(`business.updated_at` — 제안 BR-BIZ-447), [DISPLAY_NAME] 상호(`utf8mb4_0900_bin` 문자 코드 순 — 제안 BR-BIZ-444).
 * 동률은 사업자 키(`business_id`)로 같은 방향에서 가른다(유일·안정).
 */
enum class BusinessListSort(val code: Char) {
    CREATED_AT('C'),
    UPDATED_AT('U'),
    DISPLAY_NAME('N'),
    ;

    companion object {
        fun ofCode(code: Char): BusinessListSort? = entries.firstOrNull { it.code == code }
    }
}
