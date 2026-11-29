-- BIZ-GUIDE-ALIGN-001 S2-1(명세 §4.5 — r1 MINOR-9) V31 부분 실패 복구 — 되돌림 SQL. V31이 중간에 실패한(또는 되돌리기로 한) MASTER DB를 V30 상태로 되돌린다:
-- **있는 색인만** 지운다(information_schema 판정으로 `ALTER … DROP INDEX …` 또는 `DO 0` — business-contacts-v28-v29-revert.sql 선례, 어느 문장에서 실패한 DB든 같은 스크립트, 재실행 안전).
-- 데이터 변경이 없는 색인 2개뿐이라 precheck·행 판정은 두지 않는다(명세 §4.5 [구현 관례]). 색인 삭제도 온라인(ALGORITHM = INPLACE, LOCK = NONE).
-- 실행 계정: DBA(대상 DB DDL). 순서(V15·V29 복구 절차 그대로): 점검 SQL(business-list-v31-inspect.sql)로 상태 기록 → 이 스크립트 → 점검 SQL로 ABSENT 확인 →
-- `flyway repair`(V31 실패 행 정리 — 이 스크립트는 flyway_schema_history를 고치지 않는다) → `migrate`(V31 재실행) → 점검 SQL로 COMPLETE·SUCCESS 확인 → 기동.
-- 운영 실행은 이 개발 요청 범위 밖(LIVE Gate). 정확성은 BusinessListIndexMigrationSpec이 고정한다(부분 실패 두 상태·재실행).

SET @s = IF(EXISTS(SELECT 1 FROM information_schema.STATISTICS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'business_sales_manager' AND INDEX_NAME = 'ix_bsm_manager_current'),
    'ALTER TABLE business_sales_manager DROP INDEX ix_bsm_manager_current, ALGORITHM = INPLACE, LOCK = NONE', 'DO 0');
PREPARE st FROM @s;
EXECUTE st;
DEALLOCATE PREPARE st;

SET @s = IF(EXISTS(SELECT 1 FROM information_schema.STATISTICS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'business' AND INDEX_NAME = 'ix_business_updated_id'),
    'ALTER TABLE business DROP INDEX ix_business_updated_id, ALGORITHM = INPLACE, LOCK = NONE', 'DO 0');
PREPARE st FROM @s;
EXECUTE st;
DEALLOCATE PREPARE st;
