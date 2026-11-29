package com.paycore.payment.entitlement.domain

/**
 * 코드가 있는 head(H ≠ null)를 판정하기 전에 Application이 head 잠금 아래에서 읽어 넘기는 근거(MCODE-SNAPSHOT-GUARD-001 §3.2). 코드 없는 head에는 쓰지 않는다.
 *
 * - [acceptedCode]: head가 지금 내용·lease를 받은 이벤트(`head.sourceEventId`)의 수신 코드. 그 이벤트를 찾지 못하면 [CodeEvidence.Missing](fail-safe — Hold로 판정).
 * - [appliedContent]: head.revision의 저장 내용 전체(I-4 소속 비교, G-6 '코드만 다름' 재계산). 없으면 Application이 판정 전에 수신을 거부한다.
 * - [block]: head가 막혀 있을 때(사유 무관) sourceEventId 행 뒤의 첫 '코드·소속 무결성 막힘' 행(INTEGRITY_CONFLICT이면서 코드 ≠ H 또는 businessId ≠ 저장 내용). 없으면 null.
 *
 * 막힌 head도 sourceEventId·revision·코드를 유지하므로 [acceptedCode]·[appliedContent]는 막힘 여부와 관계없이 읽는다(§3.3 MAJOR-2).
 */
data class PriorCodeState(
    val acceptedCode: CodeEvidence,
    val appliedContent: EntitlementContent,
    val block: BlockEvidence?,
) {
    /** 이벤트 원문에서 읽은 코드(null = 코드 없음) 또는 확인 불가. */
    sealed interface CodeEvidence {
        data class Known(val code: String?) : CodeEvidence

        data object Missing : CodeEvidence
    }

    /** 막은 이벤트의 코드·businessId(원문). */
    data class BlockEvidence(val code: String?, val businessId: String)
}
