package com.paycore.admin.merchantops.application

import com.paycore.admin.account.application.provided.AdminSessionQuery
import com.paycore.admin.merchantops.application.provided.BusinessFieldError
import com.paycore.admin.merchantops.application.provided.SalesManagerChoice

/**
 * 영업 담당자 자격(ADMIN-BIZ-UI-FB-001 B4 — 명세 rev 0.3a §4.1 '활성 운영자' = ADMIN 계정 ACTIVE + OPERATOR 역할(BR-BIZ-418), §4.5 D-GOV-024 ②: 명령 직전 ADMIN이 다시 판정 —
 * MASTER는 ADMIN 계정 상태를 모른다). 참조를 풀지 못했거나(Unresolved) 계정이 없거나·비활성·OPERATOR 아님이면 `salesManager NOT_ALLOWED`(MASTER 미호출 — fail-closed).
 * 같은 submissionId 재전송도 매번 본다(계약 담당자 n-3 관례 — 재전송이 정지 계정을 담당자로 통과시키지 않게). 해제(Release)는 자격 검사 대상이 아니다.
 */
internal object SalesManagerEligibility {
    private val ACCOUNT = Regex("^adm_[0-9A-HJKMNP-TV-Z]{26}$")
    private const val OPERATOR = "OPERATOR"

    fun errors(sessions: AdminSessionQuery, choice: SalesManagerChoice?): List<BusinessFieldError> = when (choice) {
        null, SalesManagerChoice.Release -> emptyList()
        SalesManagerChoice.Unresolved -> notAllowed()
        is SalesManagerChoice.Account -> {
            val account = choice.actorId.takeIf { ACCOUNT.matches(it) }?.let { sessions.current(it) }
            if (account != null && account.isActive && OPERATOR in account.roles) emptyList() else notAllowed()
        }
    }

    /** MASTER 본문 값(`admin:adm_…`) — 자격 검사를 통과한 계정만. */
    fun masterRef(choice: SalesManagerChoice.Account): String = ADMIN_PREFIX + choice.actorId

    private fun notAllowed() = listOf(BusinessFieldError(BusinessProfileInputRules.SALES_MANAGER, "NOT_ALLOWED"))

    private const val ADMIN_PREFIX = "admin:"
}
