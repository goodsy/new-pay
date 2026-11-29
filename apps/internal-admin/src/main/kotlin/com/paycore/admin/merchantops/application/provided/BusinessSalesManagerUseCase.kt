package com.paycore.admin.merchantops.application.provided

import com.paycore.admin.account.application.provided.AdminRequestContext

/**
 * 사업자 영업 담당자(ADMIN-BIZ-UI-FB-001 B4 — 명세 rev 0.3a §4.5, D-GOV-028 ②·D-GOV-029 ②, BR-BIZ-405·419~421·423). 권한 = `BusinessPermissions.SALES_MANAGER`(OPERATOR 1인).
 * - [candidates]: 활성 OPERATOR 표시명 목록(계정 키는 웹 adapter가 세션 불투명 참조로 바꾼다 — D-GOV-024 방식, 계약 담당자와 다른 대응표). 조회자가 활성 OPERATOR가 아니면 null(웹 403).
 * - [assign]: 지정·변경·해제. 순서 = 앞단(403 감사 없음) → 권한(403 + 감사 `FORBIDDEN`) → 형식(400, 감사 없음) → 담당자 자격(활성 OPERATOR — 아니면 400 `salesManager NOT_ALLOWED`,
 *   MASTER 미호출) → 명령 창(429 + 감사) → 시도 감사 `REQUESTED` → MASTER(DB TX 밖, 키 `mo1.<계정>.<submissionId>`) → 결과 감사 → 응답. 응답 유실·timeout은 결과 불명 —
 *   **같은 submissionId 재전송**이 MASTER 저장 결과를 재생한다(T4-15). 결과는 사업자 명령과 같은 [BusinessProfileResult].
 */
interface BusinessSalesManagerUseCase {
    fun candidates(viewerActorId: String): SalesManagerCandidates?

    /**
     * BIZ-GUIDE-ALIGN-001 S3-3(D-GOV-032): 사업자 목록 '영업 담당자' 조건 후보(`LIST_FILTER`). [candidates](등록·배정 — OPERATOR 전용)와 권한이 **따로**다 — 조회자의 사업자 목록 조회 범위
     * (목록 VIEW = OPERATOR·APPROVER)에서 보이는 사업자의 담당자가 될 수 있는 활성 OPERATOR만. 범위 밖(VIEW 없음·비활성)이면 null(웹 403). 조회자 자신은 배정 대상(활성 OPERATOR)일 때만 표시된다.
     */
    fun listFilterCandidates(viewerActorId: String): SalesManagerCandidates?

    fun assign(actorId: String, request: SalesManagerAssignRequest, context: AdminRequestContext): BusinessProfileResult

    /** 본문이 엄격 해석에 실패했다(구조 위반). 권한 밖이면 403 + 감사 `FORBIDDEN`, 아니면 400(감사 없음 — 사업자 수정 관례). */
    fun rejectMalformed(actorId: String, businessId: String?, context: AdminRequestContext): BusinessProfileResult
}

data class SalesManagerCandidates(val candidates: List<SalesManagerCandidate>, val truncated: Boolean)

/** 후보 한 명(계정 키는 서버 안에서만 — 화면에는 불투명 참조). */
data class SalesManagerCandidate(val actorId: String, val displayName: String, val self: Boolean) {
    override fun toString(): String = "SalesManagerCandidate(self=$self, ***)"
}
