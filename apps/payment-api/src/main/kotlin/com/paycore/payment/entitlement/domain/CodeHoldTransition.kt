package com.paycore.payment.entitlement.domain

/**
 * 한 수신 판정 전후의 코드 Hold 변화(MCODE-SNAPSHOT-GUARD-001 §3.3 전이 계산). 직전 Hold와 적용 뒤 Hold를 비교해 정한다.
 * 경보(카운터 +1·ERROR)는 [OPENED]에서만, [RESOLVED]·[KIND_CHANGED]는 INFO, [CONTINUED]·[NONE]은 기록하지 않는다(반복 수신에 경보를 다시 만들지 않음 — P-11).
 */
enum class CodeHoldTransition {
    NONE,
    OPENED,
    CONTINUED,
    KIND_CHANGED,
    RESOLVED,
    ;

    companion object {
        fun between(before: CodeHold?, after: CodeHold?): CodeHoldTransition = when {
            before == null && after == null -> NONE
            before == null -> OPENED
            after == null -> RESOLVED
            before == after -> CONTINUED
            else -> KIND_CHANGED
        }
    }
}
