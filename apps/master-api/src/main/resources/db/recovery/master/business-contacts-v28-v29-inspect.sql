-- ADMIN-BIZ-UI-FB-001 B4-S1 부분 실패 복구 — 점검 SQL(V28 적용 결과·V29 단계별 적용 여부, business-contract-v21-inspect.sql 관례). 되돌림 전(어디까지 적용됐나)·후(V28 완료 상태인가)·
-- V29 재실행 후(완료인가) 세 번 실행해 기록한다. 실행 계정: DBA(대상 DB를 기본 DB로 연결 — DATABASE()). 운영 실행은 LIVE Gate. 정확성은 BusinessContactMigrationSpec이 고정한다.
-- 결과 열:
--   v28_history_rows (V28 이력 행 수 = version + 1 한 사업자 수), v28_ended_rows (V28이 종료한 담당자 행 수 — ended_by = system:migration, 이력 행 있는 사업자),
--   v28_added_rows (V28이 만든 새 현재 행 수 — created_by = system:migration), multi_current_contacts (현재 담당자 2명 이상 사업자 수 — V28 뒤 0),
--   current_business_key / uk_current_business (V29 1단계 — 0|1), sales_manager_required / ck_sales_manager_required (2단계 — 0|1), sales_manager_table (3단계 — 0|1).
-- V28 완료(V29 전) = N, E, A, 0, 0, 0, 0, 0, 0. V29 완료 = N, E, A, 0, 1, 1, 1, 1, 1.
-- V28 되돌림 근거(자동 되돌림 없음 — 사람이 결정): 이력 행 detail.changes[contacts].ended/added(마스킹 값)와 종료 행·새 행 원문 행이 1:1로 대응한다.

SELECT
    (SELECT COUNT(*) FROM master_change_history WHERE operation = 'MigrateBusinessContacts' AND request_record_id LIKE 'migration:V28:%') AS v28_history_rows,
    (SELECT COUNT(*) FROM business_contact c JOIN master_change_history h ON h.request_record_id = CONCAT('migration:V28:', c.business_id)
        WHERE c.ended_by = 'system:migration') AS v28_ended_rows,
    (SELECT COUNT(*) FROM business_contact WHERE created_by = 'system:migration' AND effective_to IS NULL) AS v28_added_rows,
    (SELECT COUNT(*) FROM (SELECT business_id FROM business_contact WHERE effective_to IS NULL GROUP BY business_id HAVING COUNT(*) > 1) AS crowded) AS multi_current_contacts,
    (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'business_contact' AND COLUMN_NAME = 'current_business_key')
        AS current_business_key,
    (SELECT COUNT(DISTINCT INDEX_NAME) FROM information_schema.STATISTICS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'business_contact'
        AND INDEX_NAME = 'uk_bcon_current_business') AS uk_current_business,
    (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'business' AND COLUMN_NAME = 'sales_manager_required')
        AS sales_manager_required,
    (SELECT COUNT(*) FROM information_schema.CHECK_CONSTRAINTS WHERE CONSTRAINT_SCHEMA = DATABASE() AND CONSTRAINT_NAME = 'ck_business_sales_manager_required')
        AS ck_sales_manager_required,
    (SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'business_sales_manager') AS sales_manager_table;
