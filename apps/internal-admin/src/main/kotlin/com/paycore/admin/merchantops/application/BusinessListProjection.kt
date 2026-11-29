package com.paycore.admin.merchantops.application

/**
 * ADMIN-BIZ-UI-FB-001 B3(명세 §3.1 (A)·§3.2·§3.3 — D-GOV-028 ①): 사업자 목록 항목의 대표자 역할 투영(순수 함수). MASTER는 대표자 **원문**을 주고(ADMIN 역할을 검증할 수 없다 — D-ADMIN-005),
 * ADMIN이 조회자 역할로 화면 응답을 만든다: [BusinessPermissions.LIST_REPRESENTATIVE_RAW] 역할 하나라도 있으면 원문(`RAW`), 아니면 MASTER `BusinessPiiMask.name`과 같은 규칙의 마스킹
 * (`MASKED` — 첫 code point + 나머지 `*`, 1글자 `김*`). null은 null. `representativeName` 바로 뒤에 `representativeNameView`를 붙이고 다른 키·순서는 그대로 둔다(새 Map).
 */
object BusinessListProjection {
    const val RAW = "RAW"
    const val MASKED = "MASKED"
    const val NAME = "representativeName"
    const val VIEW = "representativeNameView"

    fun view(roles: Set<String>): String = if (roles.any { it in BusinessPermissions.LIST_REPRESENTATIVE_RAW }) RAW else MASKED

    fun project(roles: Set<String>, item: Map<String, Any?>): Map<String, Any?> {
        val view = view(roles)
        val projected = LinkedHashMap<String, Any?>(item.size + 1)
        item.forEach { (key, value) ->
            if (key == NAME) {
                projected[NAME] = (value as String?)?.let { if (view == RAW) it else maskName(it) }
                projected[VIEW] = view
            } else {
                projected[key] = value
            }
        }
        return projected
    }

    /**
     * 원문(RAW)으로 돌려주는 비null 대표자 수(지표 `business_list_raw_names_returned` 입력 — 명세 §3.7, BR-BIZ-413). MASKED 투영 역할은 0. [items]는 MASTER 항목(투영 전).
     */
    fun rawNameCount(roles: Set<String>, items: List<Map<*, *>>): Int = if (view(roles) == RAW) items.count { it[NAME] != null } else 0

    /** MASTER `BusinessPiiMask.name`과 같은 규칙(앱 경계 — 같은 벡터로 시험한다, BusinessListProjectionSpec). */
    fun maskName(value: String): String {
        if (value.isEmpty()) return "*"
        val first = value.codePointAt(0)
        val count = value.codePointCount(0, value.length)
        return String(Character.toChars(first)) + "*".repeat(maxOf(1, count - 1))
    }
}
