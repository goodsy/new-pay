-- BIZ-GUIDE-ALIGN-001 §3.7 배포 전 점검(② MASTER DB — 읽기 전용, ADMIN `business-create-unresolved-inspect.sql` 결과의 master_idempotency_key 목록을 입력으로 **DB별로 따로** 실행해
-- 사람이 대조한다. cross-DB 조인 없음).
-- 입력: @keys = 쉼표로 이은 멱등키 목록(키 문자 집합 `[A-Za-z0-9._:-]` — 쉼표 없음, ck_admin_request_key). 예: SET @keys = 'mo1.01JC….0123abcd…,mo1.…';
-- 분류: MASTER의 PENDING 예약은 업무 효과와 같은 TX라 커밋된 행은 결과가 확정된 행(SUCCESS·REJECTED)뿐이다(r2 ⑦) →
--   ROW_PRESENT = 행 있음(SUCCESS/REJECTED) — 화면에서 같은 submissionId로 재전송하면 재생된다(배포 전에 닫는다),
--   NO_ROW = 행 없음 — MASTER 미도달 또는 rollback(업무 효과 없음 — 화면 잠금을 버려도 된다).
-- 결과 열: idempotency_key, classification, result_kind, result_code, result_reference(만든 사업자 키, 중복 거절이면 기존 사업자 키 — 번호 원문 없음). 입력 순서대로.
-- 실행 계정: 읽기 권한 운영 계정(대상 DB를 기본 DB로 연결). 운영 실행은 LIVE Gate. 정확성은 BusinessCreateRequestInspectSpec이 고정한다.

SELECT k.idempotency_key,
    CASE WHEN r.id IS NULL THEN 'NO_ROW' ELSE 'ROW_PRESENT' END AS classification,
    r.result_kind, r.result_code, r.result_reference
FROM JSON_TABLE(
    CONCAT('["', REPLACE(COALESCE(@keys, ''), ',', '","'), '"]'), '$[*]'
    COLUMNS (ord FOR ORDINALITY, idempotency_key VARCHAR(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_bin PATH '$')
) k
LEFT JOIN admin_request r ON r.operation = 'CreateBusiness' AND r.idempotency_key = k.idempotency_key
WHERE k.idempotency_key <> ''
ORDER BY k.ord;
