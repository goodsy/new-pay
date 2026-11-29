package com.paycore.payment.entitlement.application.provided

import com.paycore.payment.entitlement.domain.CodeHold

/**
 * 현재 가맹점 코드 Hold 한 건(MCODE-SNAPSHOT-GUARD-001 §3.9 Hold 목록 — 읽기 전용, 운영 화면·API 없음). **코드 값은 담지 않는다**(로그·지표와 같은 비노출).
 * [startRevision]·[startEventId] = 그 가맹점 inbox에서 마지막 정상 수락 행(APPLIED·LEASE_EXTENDED) 뒤의 첫 Hold 행(`_CODE_HELD` 또는 코드·소속 막힘 INTEGRITY_CONFLICT).
 * [kind]가 EVIDENCE_MISSING이면 근거 행이 없으므로 둘 다 null이다.
 */
data class MerchantCodeHoldRow(
    val merchantId: String,
    val type: CodeHold.Type,
    val kind: CodeHold.Kind,
    val startRevision: Long?,
    val startEventId: String?,
)
