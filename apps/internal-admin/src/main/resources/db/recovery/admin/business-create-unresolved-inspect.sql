-- BIZ-GUIDE-ALIGN-001 §3.7 배포 전 점검(① ADMIN DB — 읽기 전용, MASTER `business-create-request-inspect.sql`과 **DB별로 따로** 실행해 사람이 대조한다. cross-DB 조인 없음).
-- 목적: 체크섬 배포 전에 보낸 사업자 생성이 결과 불명(화면 잠금)이면 배포 뒤 같은 submissionId 재전송이 사전 검사 400이 되어 저장 결과를 재생하지 못한다(§3.7 위험).
-- 대상: action `BUSINESS_CREATE`, correlation `mos.<submissionId>`(MASTER 호출 경로 행만 — 역할 거절·한도 초과·입력 오류 행은 요청 correlation이라 제외된다)를 correlation별로 묶어
-- **마지막 행**(순서 = occurred_at(DATETIME(3)) → 같으면 PK event_id, 색인 ix_admin_audit_event_time)의 result_code가 `OUTCOME_UNKNOWN`·`BUSY`이거나 `REQUESTED`(최종 행 쓰기 실패 —
-- 그 뒤 OK·REJECTED·INVALID_INPUT·KEY_REUSED 행이 없음)인 건. 기간 = @inspect_since 이후(기본 최근 7일 — Demo 값).
-- 결과 열: correlation_id, actor_id, last_result_code, last_occurred_at, master_idempotency_key(MASTER 계정 이름공간 멱등키 `mo1.<계정 ULID>.<submissionId>` —
-- BusinessProfileService.command와 같은 식, MASTER 점검 SQL의 입력). detail(`brn=…`)은 마스킹 값이라 체크섬을 판정할 수 없다 — 1건이라도 있으면 배포 전에 처리한다(§3.7 3단계),
-- 배포 직전 다시 실행해 0건을 확인한다(4단계). 실행 계정: 읽기 권한 운영 계정(대상 DB를 기본 DB로 연결). 운영 실행은 LIVE Gate. 정확성은 BusinessCreateUnresolvedInspectSpec이 고정한다.

SET @inspect_since = COALESCE(@inspect_since, UTC_TIMESTAMP(3) - INTERVAL 7 DAY);

SELECT t.correlation_id, t.actor_id, t.result_code AS last_result_code, t.occurred_at AS last_occurred_at,
    CONCAT('mo1.', SUBSTRING(t.actor_id, 5), '.', SUBSTRING(t.correlation_id, 5)) AS master_idempotency_key
FROM (
    SELECT e.correlation_id, e.actor_id, e.result_code, e.occurred_at,
        ROW_NUMBER() OVER (PARTITION BY e.correlation_id ORDER BY e.occurred_at DESC, e.event_id DESC) AS rn
    FROM admin_audit_event e
    WHERE e.action = 'BUSINESS_CREATE' AND e.correlation_id LIKE 'mos.%' AND e.occurred_at >= @inspect_since
) t
WHERE t.rn = 1 AND t.result_code IN ('OUTCOME_UNKNOWN', 'BUSY', 'REQUESTED')
ORDER BY t.occurred_at, t.correlation_id;
