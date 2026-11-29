-- BIZ-GUIDE-ALIGN-001 S2-1(명세 §4.5 — r1 MINOR-9) V31 부분 실패 복구 — 점검 SQL. V31의 두 ALTER는 문장마다 암묵 commit이라 원자적이지 않다(하나만 남을 수 있다).
-- 되돌림 전(어디까지 적용됐나)·후(V30 상태인가)·V31 재실행 후(완료인가) 세 번 실행해 기록한다. 읽기만 한다(데이터·스키마 변경 없음).
-- 결과 열: updated_index(ix_business_updated_id 있음 1/없음 0 — 문장 1), manager_index(ix_bsm_manager_current 1/0 — 문장 2), updated_columns·manager_columns(색인 열 목록 — SEQ_IN_INDEX 순),
-- v31_state(COMPLETE = 둘 다 + 열 목록 정확, PARTIAL = 하나만, ABSENT = 둘 다 없음, MISMATCH = 같은 이름의 다른 정의), flyway_v31(flyway_schema_history V31 행 — NONE | SUCCESS | FAILED).
-- V30 상태 = 0, 0, ABSENT, NONE(또는 실패 행 정리 전이면 FAILED). 완료 = 1, 1, COMPLETE, SUCCESS.

SET @updated_columns = (SELECT GROUP_CONCAT(COLUMN_NAME ORDER BY SEQ_IN_INDEX SEPARATOR ',') FROM information_schema.STATISTICS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'business' AND INDEX_NAME = 'ix_business_updated_id');
SET @manager_columns = (SELECT GROUP_CONCAT(COLUMN_NAME ORDER BY SEQ_IN_INDEX SEPARATOR ',') FROM information_schema.STATISTICS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'business_sales_manager' AND INDEX_NAME = 'ix_bsm_manager_current');
SET @updated_index = IF(@updated_columns IS NULL, 0, 1);
SET @manager_index = IF(@manager_columns IS NULL, 0, 1);

-- COMPLETE는 두 색인이 있고 열 목록이 정확히 V31 정의(updated_at,business_id / manager_ref,current_key)일 때만. 이름만 같은 다른 정의 = MISMATCH(사람 확인 — 자동 되돌림 대상 아님).
SELECT
    @updated_index AS updated_index,
    @manager_index AS manager_index,
    @updated_columns AS updated_columns,
    @manager_columns AS manager_columns,
    CASE
        WHEN @updated_index + @manager_index = 0 THEN 'ABSENT'
        WHEN (@updated_columns IS NOT NULL AND @updated_columns <> 'updated_at,business_id') OR (@manager_columns IS NOT NULL AND @manager_columns <> 'manager_ref,current_key') THEN 'MISMATCH'
        WHEN @updated_index + @manager_index = 2 THEN 'COMPLETE'
        ELSE 'PARTIAL'
    END AS v31_state,
    (SELECT CASE WHEN COUNT(*) = 0 THEN 'NONE' WHEN MIN(success) = 1 THEN 'SUCCESS' ELSE 'FAILED' END FROM flyway_schema_history WHERE version = '31') AS flyway_v31;
