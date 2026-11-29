package com.paycore.payment.entitlement.domain

/** head를 막은 사유(명세 §3.5). 막힌 head로는 판정하지 않는다(Unavailable VERSION_UNSUPPORTED). */
enum class HeadBlock { VERSION_UNSUPPORTED, INTEGRITY_CONFLICT }

/**
 * 수신 판정 결과(Inbox outcome — 저장 값, 명세 §3.5). DUPLICATE는 application이 Inbox 조회로 정한다.
 * `_CODE_HELD` 둘(MCODE-SNAPSHOT-GUARD-001 §3.2 — D-GOV-019 ③ "오류 Snapshot을 정상 반영 완료로 처리하지 않는다"): 수락된 결과(APPLIED·LEASE_EXTENDED)인데
 * 적용 뒤 head가 코드 Hold다. 권리는 반영됐다 — [base]가 MASTER ACK에 싣는 기본 값이다(MASTER는 6종만 읽는다, §3.6).
 */
enum class InboxOutcome {
    APPLIED,
    LEASE_EXTENDED,
    STALE,
    DUPLICATE,
    INTEGRITY_CONFLICT,
    UNSUPPORTED,
    APPLIED_CODE_HELD,
    LEASE_EXTENDED_CODE_HELD,
    ;

    /** MASTER가 아는 기본 값(`_CODE_HELD` → 수락 기본 값, 그 밖은 자기 자신). */
    val base: InboxOutcome get() = when (this) {
        APPLIED_CODE_HELD -> APPLIED
        LEASE_EXTENDED_CODE_HELD -> LEASE_EXTENDED
        else -> this
    }

    val isCodeHeld: Boolean get() = this == APPLIED_CODE_HELD || this == LEASE_EXTENDED_CODE_HELD
}

/**
 * Merchant별 현재 적용 상태(PAYMENT `entitlement_head`). revision 0 = "아직 없음"(IODKU로 만든 자리). [blockedRevision]은 막은 Snapshot의 revision
 * (지원하지 않는 더 새 버전, 또는 같은 revision·다른 내용). [merchantCode]는 적용한 Snapshot이 v4일 때의 가맹점 코드(MERCHANT-CODE-001 §6 — 웹훅·결제 응답 출력 전용,
 * 판정 입력 아님). 막힘(INTEGRITY_CONFLICT·VERSION_UNSUPPORTED)·lease 연장은 적용 내용을 바꾸지 않으므로 코드도 그대로다.
 */
data class EntitlementHead(
    val merchantId: String,
    val revision: Long,
    val contentHash: String?,
    val schemaVersion: Int?,
    val lease: Lease?,
    val sourceEventId: String?,
    val blocked: HeadBlock?,
    val blockedRevision: Long?,
    val merchantCode: String? = null,
) {
    init {
        require(revision >= 0) { "head revision must not be negative" }
        require((revision == 0L) == (contentHash == null && lease == null && schemaVersion == null)) { "an empty head has no content; a filled head has all" }
        require((blocked == null) == (blockedRevision == null)) { "block reason and revision are recorded together" }
        require(merchantCode == null || (revision >= 1 && isMerchantCodeFormat(merchantCode))) { "only a filled head carries a merchant code of the code format" }
    }

    val isEmpty: Boolean get() = revision == 0L

    /** 지금까지 본 가장 큰 revision(적용했거나 막은 것). 이 값 이하의 새 내용은 되돌릴 수 없다(R2). */
    val highestSeen: Long get() = maxOf(revision, blockedRevision ?: 0)

    companion object {
        fun empty(merchantId: String) = EntitlementHead(merchantId, 0, null, null, null, null, null, null)
    }
}
