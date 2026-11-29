package com.paycore.admin.merchantops.application

import com.paycore.admin.account.application.provided.AdminSessionView

/**
 * 사업자 **목록** 조회 범위(BIZ-GUIDE-ALIGN-001 S3-3 — 사용자 결정 D-GOV-032 ②③④⑤). 목록 Use Case와 영업 담당자 조건 후보(`LIST_FILTER`)가 **같은 범위 함수**를 쓴다 —
 * 후보·조건은 역할 분기가 아니라 이 범위에서 나온다(범위가 좁아지면 [admitsManager]가 좁아져 후보·조건도 함께 좁아진다).
 * - 지금 범위: 활성 계정 + [BusinessPermissions.VIEW](OPERATOR·APPROVER — D-BIZ-006 ①) → [AllBusinesses]. MASTER 목록 조회에는 조회자별 범위 조건이 없다(전체 사업자) —
 *   그래서 이 범위에서 보이는 사업자의 영업 담당자가 될 수 있는 사람 = 모든 활성 OPERATOR(BR-BIZ-418)이고, OPERATOR·APPROVER의 후보가 같다.
 * - 그 밖(VIEWER·SECURITY_ADMIN·UNMASK·비활성·세션 없음) → null(목록 403, 후보 403 — 목록 VIEW 규칙과 정확히 같다).
 * 검색 조건은 범위를 넓히지 않는다: 조건은 MASTER 목록 조회에 AND로 붙는 좁히기뿐이다(D-GOV-032 ③).
 */
internal sealed interface BusinessListViewScope {

    /** 이 범위에서 [actorId]가 담당하는 사업자를 볼 수 있는가(후보에 넣고, 목록 조건으로 MASTER에 보낼 수 있는가). */
    fun admitsManager(actorId: String): Boolean

    /** 전체 사업자 목록(지금 VIEW 역할 모두). */
    data object AllBusinesses : BusinessListViewScope {
        override fun admitsManager(actorId: String): Boolean = true
    }

    companion object {
        fun of(view: AdminSessionView?): BusinessListViewScope? =
            view?.takeIf { it.isActive && it.roles.any { role -> role in BusinessPermissions.VIEW } }?.let { AllBusinesses }
    }
}
