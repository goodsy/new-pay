package com.paycore.payment.entitlement.adapter.persistence

/**
 * 가맹점 코드 Hold 근거를 inbox 원문에서 읽는 SQL(MCODE-SNAPSHOT-GUARD-001 §3.2·§3.9 — Store와 실행 계획 시험이 같은 문장을 쓴다).
 * inbox 원문은 봉투 JSON(payload = 정규 내용 + lease)이라 코드·businessId는 `$.payload.merchantCode`·`$.payload.businessId`다(코드 키가 없으면 SQL NULL — v1~v3).
 * JSON 함수 결과(utf8mb4_bin)와 비교 값 양쪽에 `COLLATE utf8mb4_0900_bin`을 명시한다(collation 혼합 오류·암묵 변환 방지).
 */
internal object InboxCodeEvidenceSql {
    const val CODE = "JSON_UNQUOTE(JSON_EXTRACT(payload, '$.payload.merchantCode'))"
    const val BUSINESS = "JSON_UNQUOTE(JSON_EXTRACT(payload, '$.payload.businessId'))"

    /** ⓐ 근거: 이벤트 한 건의 inbox 행 id와 원문 코드(UNIQUE (consumer, event_id)). 파라미터: consumer, eventId. */
    const val SOURCE_CODE: String = "SELECT id, $CODE FROM inbox_event WHERE consumer = ?1 AND event_id = ?2"

    /** 막힘형 증거 조건(코드 ≠ H 또는 코드 없음, 또는 businessId ≠ 저장 내용). 파라미터 번호는 [heldCode]·[businessId] 자리. */
    fun codeOrIdentityDiffers(heldCode: Int, businessId: Int): String =
        "($CODE IS NULL OR $CODE COLLATE utf8mb4_0900_bin <> CONVERT(?$heldCode USING utf8mb4) COLLATE utf8mb4_0900_bin " +
            "OR $BUSINESS COLLATE utf8mb4_0900_bin <> CONVERT(?$businessId USING utf8mb4) COLLATE utf8mb4_0900_bin)"

    /**
     * 막힘형 증거 첫 행(§3.2 MINOR-A): `FORCE INDEX (ix_inbox_event_aggregate)` + `ORDER BY aggregate_version, id` — 같은 aggregate 범위를 인덱스 순서로 읽고 첫 일치에서
     * 멈춘다(보조 인덱스는 PK id를 포함 — `id >`도 인덱스 범위 안에서 걸러진다). 막힘 증거 행의 aggregate_version은 id 순서로 커진다(NIT-C — G-7a는 막히지 않은 head에서만,
     * G-4는 highestSeen보다 큰 revision에서만 생긴다). 파라미터: merchantId, fromRevision, afterInboxId, heldCode, businessId.
     */
    val FIRST_CODE_BLOCK: String =
        "SELECT $CODE, $BUSINESS FROM inbox_event FORCE INDEX (ix_inbox_event_aggregate) " +
            "WHERE aggregate_id = ?1 AND aggregate_version >= ?2 AND id > ?3 AND outcome = 'INTEGRITY_CONFLICT' AND ${codeOrIdentityDiffers(4, 5)} " +
            "ORDER BY aggregate_version, id LIMIT 1"
}
