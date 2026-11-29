package com.paycore.admin.merchantops.application.provided

/**
 * BIZ-GUIDE-ALIGN-001 §4.3(D-GOV-030 ⑫ — BR-BIZ-433, 제안 BR-BIZ-448): 사업자 목록 '영업 담당자' 조건. 화면 본문 `salesManager`는 `MINE` 또는 영업 담당자 후보의 **불투명 참조**
 * (목록 조건 전용 대응표 `LIST_FILTER` — 등록 폼의 참조를 무효화하지 않는다)이고, web adapter가 참조를 풀어 이 값으로 넘긴다(화면은 계정 키를 모른다 — D-GOV-024 ②).
 * - [Mine]: 조회자 자신(Use Case가 세션 계정으로 `admin:<actorId>`를 만든다 — APPROVER도 쓸 수 있다, 대개 0건).
 * - [Account]: 풀린 운영자 계정 키(`adm_<ULID>` — 서버 감사 안에서만, 화면 미노출). S3-3(D-GOV-032): 후보는 조회자의 목록 조회 범위에서 발급되고(APPROVER 포함), Use Case가 범위를 다시 본다.
 * - [Unresolved]: 참조를 풀 수 없음(만료·다른 쓰임새·옛 목록) — Use Case가 역할 판정 뒤 형식 오류 400(MASTER 미호출, 감사 없음 — FORBIDDEN 행에서만 `sm=INVALID`).
 */
sealed interface BusinessListSalesManagerFilter {
    data object Mine : BusinessListSalesManagerFilter

    data class Account(val actorId: String) : BusinessListSalesManagerFilter

    data object Unresolved : BusinessListSalesManagerFilter
}
