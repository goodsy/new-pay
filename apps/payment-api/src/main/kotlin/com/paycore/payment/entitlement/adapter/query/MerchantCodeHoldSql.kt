package com.paycore.payment.entitlement.adapter.query

/**
 * 가맹점 코드 Hold gauge·목록 SQL(MCODE-SNAPSHOT-GUARD-001 §3.9 — Reader와 실행 계획 시험이 같은 문장을 쓴다). Domain `SnapshotApplicationRule.holdOf`와 같은 정의:
 *
 * H = `entitlement_head.merchant_code` ≠ NULL이고
 * - ⓐ head.sourceEventId의 inbox 행이 없거나(source_event_id NULL 포함 — EVIDENCE_MISSING, MINOR-5) 그 원문 코드 ≠ H(코드 없음 포함), 또는
 * - ⓑ head.revision 저장 내용(`entitlement_snapshot`) 코드 ≠ H(코드 없음 포함) — 막힘 여부와 무관(MAJOR-2), 또는
 * - 저장 내용 행이 없다(MINOR-C — 수신은 T-10b로 거부되어 Hold가 풀릴 수 없으므로 EVIDENCE_MISSING으로 센다), 또는
 * - 막힘형: head가 막혀 있고(사유 무관) sourceEventId 행 뒤(`id >`)·`aggregate_version >=` head.revision에 코드·소속 무결성 막힘 행
 *   (INTEGRITY_CONFLICT이면서 원문 코드 ≠ H 또는 원문 businessId ≠ 저장 내용 businessId)이 있다.
 *
 * inbox 원문은 봉투 JSON(payload = 정규 내용 + lease)이라 코드·businessId는 `$.payload.merchantCode`·`$.payload.businessId`, 저장 내용은 `$.merchantCode`·`$.businessId`다
 * (Application의 `InboxCodeEvidenceSql`과 같은 경로). JSON 함수 결과(utf8mb4_bin)와 열(utf8mb4_0900_bin) 비교는 양쪽에 `COLLATE utf8mb4_0900_bin`을 명시한다.
 * 막힘형 증거 조회는 `FORCE INDEX (ix_inbox_event_aggregate)`로 고정한다(§3.2 MINOR-A — PRIMARY 전체 스캔 금지). gauge는 `EXISTS`(정렬 없음), 목록은 첫 행
 * (`ORDER BY aggregate_version, id LIMIT 1`). 결과에 코드 값을 넣지 않는다(비교 결과 flag만 읽는다). 모든 문장은 읽기 전용이다.
 */
internal object MerchantCodeHoldSql {
    private const val BIN = "COLLATE utf8mb4_0900_bin"
    private const val HEAD_CODE = "h.merchant_code $BIN"
    private const val SOURCE_CODE = "JSON_UNQUOTE(JSON_EXTRACT(src.payload, '$.payload.merchantCode'))"
    private const val STORED_CODE = "JSON_UNQUOTE(JSON_EXTRACT(s.payload, '$.merchantCode'))"
    private const val STORED_BUSINESS = "JSON_UNQUOTE(JSON_EXTRACT(s.payload, '$.businessId'))"
    private const val EVENT_CODE = "JSON_UNQUOTE(JSON_EXTRACT(e.payload, '$.payload.merchantCode'))"
    private const val EVENT_BUSINESS = "JSON_UNQUOTE(JSON_EXTRACT(e.payload, '$.payload.businessId'))"

    /** Application이 head.sourceEventId를 찾는 consumer(`EntitlementInboxService.CONSUMER` — 모듈 내부 상수를 SQL 리터럴로 둔다). */
    private const val CONSUMER = "payment-api"

    private fun differsFromHead(code: String) = "($code IS NULL OR $code $BIN <> $HEAD_CODE)"

    private val identityDiffers = "($EVENT_BUSINESS $BIN <> $STORED_BUSINESS $BIN)"

    /** 코드·소속 무결성 막힘 행(alias e, h·s 참조). */
    private val codeOrIdentityBlock = "e.outcome = 'INTEGRITY_CONFLICT' AND (${differsFromHead(EVENT_CODE)} OR $identityDiffers)"

    private const val HEADS =
        "FROM entitlement_head h " +
            "LEFT JOIN inbox_event src ON src.consumer = '$CONSUMER' AND src.event_id = h.source_event_id " +
            "LEFT JOIN entitlement_snapshot s ON s.merchant_id = h.merchant_id AND s.revision = h.revision"

    /** 막힘형 증거 범위(alias e): 그 가맹점·sourceEventId 행 뒤·head.revision 이상. */
    private val blockRange =
        "FROM inbox_event e FORCE INDEX (ix_inbox_event_aggregate) " +
            "WHERE e.aggregate_id = h.merchant_id AND e.aggregate_version >= h.revision AND e.id > src.id AND $codeOrIdentityBlock"

    private val held =
        "h.merchant_code IS NOT NULL AND (src.id IS NULL OR s.merchant_id IS NULL OR ${differsFromHead(SOURCE_CODE)} OR ${differsFromHead(STORED_CODE)} " +
            "OR (h.blocked_reason IS NOT NULL AND EXISTS (SELECT 1 $blockRange)))"

    /** gauge: 현재 Hold 가맹점 수. */
    val COUNT: String = "SELECT COUNT(*) $HEADS WHERE $held"

    /**
     * 목록 1단계: Hold head마다 kind 판정 flag와 막힘형 첫 행 id(막힌 head만). 열 순서 = merchant_id, revision, evidence_missing, source_code_differs,
     * source_code_missing, stored_code_differs, stored_code_missing, first_block_id.
     */
    val HELD_HEADS: String =
        "SELECT h.merchant_id, h.revision, (src.id IS NULL OR s.merchant_id IS NULL) AS evidence_missing, " +
            "${differsFromHead(SOURCE_CODE)} AS source_code_differs, ($SOURCE_CODE IS NULL) AS source_code_missing, " +
            "${differsFromHead(STORED_CODE)} AS stored_code_differs, ($STORED_CODE IS NULL) AS stored_code_missing, " +
            "CASE WHEN h.blocked_reason IS NOT NULL THEN (SELECT e.id $blockRange ORDER BY e.aggregate_version, e.id LIMIT 1) END AS first_block_id " +
            "$HEADS WHERE $held ORDER BY h.merchant_id"

    /** 목록 2단계: 막힘형 첫 행의 kind flag(행 id 하나 — PK). 열 = identity_differs, code_missing. 파라미터: inbox id. */
    val BLOCK_KIND: String =
        "SELECT $identityDiffers AS identity_differs, ($EVENT_CODE IS NULL) AS code_missing " +
            "FROM inbox_event e JOIN entitlement_head h ON h.merchant_id = e.aggregate_id " +
            "JOIN entitlement_snapshot s ON s.merchant_id = h.merchant_id AND s.revision = h.revision WHERE e.id = ?"

    /**
     * 목록 3단계: 시작 행 = 마지막 정상 수락 행(APPLIED·LEASE_EXTENDED — 수락 revision은 id 순서로 줄지 않으므로 (aggregate_version, id) 역순 첫 행) 뒤의 첫 Hold 행
     * (`_CODE_HELD` 또는 코드·소속 막힘). Hold 행의 aggregate_version도 id 순서로 줄지 않는다(§3.2 NIT-C). 열 = aggregate_version, event_id. 파라미터: merchantId 두 번.
     */
    val START: String =
        "SELECT e.aggregate_version, e.event_id FROM inbox_event e FORCE INDEX (ix_inbox_event_aggregate) " +
            "JOIN entitlement_head h ON h.merchant_id = e.aggregate_id " +
            "JOIN entitlement_snapshot s ON s.merchant_id = h.merchant_id AND s.revision = h.revision " +
            "LEFT JOIN (SELECT n.id, n.aggregate_version FROM inbox_event n FORCE INDEX (ix_inbox_event_aggregate) " +
            "WHERE n.aggregate_id = ? AND n.outcome IN ('APPLIED', 'LEASE_EXTENDED') ORDER BY n.aggregate_version DESC, n.id DESC LIMIT 1) normal ON 1 = 1 " +
            "WHERE e.aggregate_id = ? AND e.aggregate_version >= COALESCE(normal.aggregate_version, 0) AND e.id > COALESCE(normal.id, 0) " +
            "AND (e.outcome IN ('APPLIED_CODE_HELD', 'LEASE_EXTENDED_CODE_HELD') OR ($codeOrIdentityBlock)) " +
            "ORDER BY e.aggregate_version, e.id LIMIT 1"
}
