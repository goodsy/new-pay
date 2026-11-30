package com.paycore.master.merchant.domain

/**
 * 업무 담당자(BIZ-KYC-CONTACT-001 §4.2 — D-GOV-040 ⑤⑥⑦, BR-BIZ-470·471·490. 옛 '사업자 담당자' BR-BIZ-403 대체). 사업자 측에서 PayCore와 실제로 연락하는 사람 — 내부 '등록 담당자'
 * (`business.created_by`)·'영업 담당자'([SalesManagerRef])와 다르다. 사업자마다 여러 명(기술 상한 [BusinessProfileRules.MAX_CONTACTS]), 담당자마다 역할 1개 이상([roles]).
 * [primary]는 호환 파생값(DB `is_primary`·본문 `primary`) = 역할에 [ContactRole.PRIMARY]가 있음.
 */
data class BusinessContact(val name: PersonName, val email: EmailAddress, val phoneNumber: PhoneNumber, val roles: Set<ContactRole>) {
    val primary: Boolean get() = ContactRole.PRIMARY in roles

    /** 정규 순서(선언 순서) 역할 목록. */
    val orderedRoles: List<ContactRole> get() = ContactRole.ordered(roles)

    /** 같은 사람(이름·이메일·전화 — 역할 무관). 중복 판정·`roles` 없는 본문의 '같은 현재 행' 판정에 쓴다. */
    fun samePersonAs(other: BusinessContact): Boolean = name == other.name && email == other.email && phoneNumber == other.phoneNumber

    companion object {
        /** 옛 본문·옛 content의 `primary` 불리언에서 역할을 정한다(true → {PRIMARY}, false → 빈 집합 = 역할 없음 — 규칙이 `ROLE_REQUIRED`로 거절). */
        fun rolesFromPrimary(primary: Boolean): Set<ContactRole> = if (primary) ContactRole.DEFAULT else emptySet()

        /**
         * `roles` key가 없는 담당자 행의 역할 해석(§6.1 key 없음 규칙 — BR-BIZ-502, rev 0.3a MINOR-5). [requested]의 i번째 행이 `roles` 없이 왔으면([rolesGiven] i번째가 false 또는 없음 —
         * 그 행의 역할은 해석기가 `primary`에서 임시로 정한 값), **같은 순서의 현재 행**이 같은 사람이고 그 행의 주 담당자 여부가 본문 `primary`와 같을 때만 현재 역할을 유지한다.
         * 그 밖(같은 행 없음·주 담당자 여부 불일치)은 `primary`에서 정한 값 그대로다(본문의 명시 값 `primary`가 저장 값보다 우선 — 주 담당자 여부가 조용히 뒤집히지 않는다).
         */
        fun keepStoredRoles(requested: List<BusinessContact>, rolesGiven: List<Boolean>, current: List<BusinessContact>): List<BusinessContact> =
            requested.mapIndexed { i, c ->
                if (rolesGiven.getOrElse(i) { false }) return@mapIndexed c
                val same = current.getOrNull(i)?.takeIf { it.samePersonAs(c) && it.primary == c.primary }
                if (same != null) c.copy(roles = same.roles) else c
            }
    }
}
