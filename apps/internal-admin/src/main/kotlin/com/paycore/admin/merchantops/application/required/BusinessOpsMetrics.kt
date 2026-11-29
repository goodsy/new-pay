package com.paycore.admin.merchantops.application.required

/**
 * 사업자 관리 지표 Port(BUSINESS-PROFILE-001 §11 Observability — 구현 Micrometer). label은 고정 분류뿐(값·ID·이름 없음).
 * 속도 제한·명령 결과·결과 불명은 기존 [MerchantOpsMetrics](`rate_limited{kind}`·`command{operation,result}`·`command_unknown{operation}`)를 쓴다.
 */
interface BusinessOpsMetrics {
    /** 번호 조회 결과(`paycore.admin.merchant_ops.business_lookup{result}` — FORBIDDEN·INVALID_INPUT·RATE_LIMITED·OK·UNAVAILABLE·AUDIT_UNAVAILABLE). */
    fun lookup(result: String)

    /** MASTER 400 `BUSINESS_VALIDATION_FAILED` — ADMIN 복제 규칙이 통과시킨 값을 MASTER가 거절했다(복제 규칙 불일치 신호 `paycore.admin.merchant_ops.business_rule_drift{operation}`). */
    fun ruleDrift(operation: String)

    /**
     * ADMIN-BIZ-UI-FB-001 B3(명세 §3.7 — 대량 수집 관찰): 사업자 목록이 원문(RAW)으로 돌려준 대표자 이름 수(비null만, MASKED 투영은 0) — 카운터
     * `paycore.admin.ops.business_list_raw_names_returned`(**label 없음** — actor label은 cardinality 때문에 두지 않는다; 운영자별 집계는 감사 자식 표). 목록 전용 한도·경보 값은 LIVE Gate.
     */
    fun listRawNamesReturned(count: Int)
}
