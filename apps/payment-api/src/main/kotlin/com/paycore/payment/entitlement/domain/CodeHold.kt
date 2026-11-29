package com.paycore.payment.entitlement.domain

/**
 * 가맹점 코드 Hold(MCODE-SNAPSHOT-GUARD-001 §3.3 — D-GOV-019 ③). **저장 상태가 아니라 파생 값**이다: head·head가 마지막으로 받은 이벤트·head.revision
 * 저장 내용·막힘 증거로 매번 다시 계산한다(새 열·표 없음, 가맹점당 최대 1개). 코드 값은 담지 않는다(로그·지표·목록에 코드가 나가지 않게).
 */
data class CodeHold(val type: Type, val kind: Kind) {
    /** APPLIED = 권리는 반영되고 코드만 기존 값으로 고정됨, BLOCKED = 코드·소속 무결성 막힘(head 막힘과 함께). */
    enum class Type { APPLIED, BLOCKED }

    /** REPLACED = 다른 코드, REMOVED = 코드 없음, IDENTITY = 가맹점 소속(businessId) 다름, EVIDENCE_MISSING = 근거 이벤트 행을 찾지 못함(fail-safe). */
    enum class Kind { REPLACED, REMOVED, IDENTITY, EVIDENCE_MISSING }

    companion object {
        /** 코드 증거 하나의 kind(null = 코드 없음 → REMOVED). */
        fun kindOf(code: String?): Kind = if (code == null) Kind.REMOVED else Kind.REPLACED
    }
}
