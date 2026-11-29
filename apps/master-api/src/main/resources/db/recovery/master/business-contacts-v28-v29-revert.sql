-- ADMIN-BIZ-UI-FB-001 B4-S1 부분 실패 복구 — 되돌림 SQL. V29가 중간에 실패한 MASTER DB를 V28 완료 상태로 되돌린다(적용된 V29 객체만 역순 제거):
-- business_sales_manager 표 → business 영업 담당자 필수 CHECK·열 → business_contact 현재 사업자 UNIQUE·생성 열.
-- **V28 DML은 되돌리지 않는다**: V28은 한 TX(실패하면 전부 rollback)라 성공 기록이 있으면 완료된 업무 정리다. 사람이 V28 전 상태가 필요하다고 결정하면 inspect 결과의
-- 이전 이력 행(migration:V28:<id>)·종료 행(ended_by = system:migration)·새 행(created_by = system:migration)이 되돌림 경로의 근거다(자동 되돌림 없음 — Coordinator 보고).
-- **머리의 전제 점검(business-contacts-v28-v29-precheck.sql과 같은 판정)이 하나라도 0이 아니면 첫 변경 전에 오류로 멈춘다**(없는 표를 PREPARE —
-- 오류 1146 `v29_revert_refused_precheck_failed`). 오류에서 멈추는 실행기로 실행한다(mysql 클라이언트 기본 동작 — `--force` 금지).
-- 실행 계정: DBA(PROCESS 권한·대상 DB DDL). 뒤이어 점검 SQL로 V28 완료 상태 확인 → `flyway repair` → `migrate`(V29·V30 재실행) → 점검 SQL로 완료 확인 → 기동.
-- 각 단계는 그 단계가 적용됐을 때만 실행한다(information_schema 판정 — 어느 문장에서 실패한 DB든 같은 스크립트). 운영 실행은 이 개발 요청 범위 밖(LIVE Gate).
-- 정확성은 BusinessContactMigrationSpec이 고정한다.
-- 유지 주의: 아래 판정 블록(SET @runtime_user … SET @revert_violations)은 business-contacts-v28-v29-precheck.sql과 business-contacts-v28-v29-revert.sql에 **같은 내용으로 두 번** 있다
-- (되돌림이 별도 점검 없이 단독 실행돼도 스스로 거부하게 — V15·V19·V21 복구 스크립트 관례). 한쪽을 고치면 다른 쪽도 같이 고친다 — BusinessContactMigrationSpec이 두 스크립트를 함께 시험한다.
-- @runtime_user는 환경마다 runtime 계정 이름으로 바꿔 넣는다(이 저장소 초기화 스크립트 기본값 = paycore_master — 운영은 DBA가 실제 계정 이름으로 치환).
SET @runtime_user = 'paycore_master';
SET @runtime_connections = (SELECT COUNT(*) FROM information_schema.PROCESSLIST WHERE USER = @runtime_user);

-- 되돌림은 **V28 완료·V29가 실패로 기록된 DB에서만** — version 28 행 하나 success = 1, version 29 행 하나 success = 0, version 30 행 없음.
-- 완료된 V29·V30 DB(영업 담당자 배정은 업무 기록이다), V29가 아직 없는 DB, 기록이 다른 DB는 모두 거부한다.
SET @flyway_mismatch = IF(
    (SELECT COUNT(*) FROM flyway_schema_history WHERE version = '28' AND success = 1) = 1
    AND (SELECT COUNT(*) FROM flyway_schema_history WHERE version = '29') = 1
    AND (SELECT COUNT(*) FROM flyway_schema_history WHERE version = '29' AND success = 0) = 1
    AND (SELECT COUNT(*) FROM flyway_schema_history WHERE version = '30') = 0, 0, 1);

-- migration 밖 행이 하나라도 있으면 거부(앱·사람이 쓴 기록을 지우지 않는다): 영업 담당자 배정 행, 영업 담당자 필수 표시가 1인 사업자(V29는 0만 만든다).
SET @foreign_rows = 0;
SET @c = 0;
SET @s = IF(EXISTS(SELECT 1 FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'business_sales_manager'),
    'SELECT COUNT(*) INTO @c FROM business_sales_manager', 'DO 0');
PREPARE st FROM @s;
EXECUTE st;
DEALLOCATE PREPARE st;
SET @foreign_rows = @foreign_rows + @c;
SET @c = 0;
SET @s = IF(EXISTS(SELECT 1 FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'business' AND COLUMN_NAME = 'sales_manager_required'),
    'SELECT COUNT(*) INTO @c FROM business WHERE sales_manager_required <> 0', 'DO 0');
PREPARE st FROM @s;
EXECUTE st;
DEALLOCATE PREPARE st;
SET @foreign_rows = @foreign_rows + @c;

SET @revert_violations = @runtime_connections + @flyway_mismatch + @foreign_rows;

SET @s = IF(@revert_violations = 0, 'DO 0', 'SELECT 1 FROM v29_revert_refused_precheck_failed');
PREPARE guard FROM @s;
EXECUTE guard;
DEALLOCATE PREPARE guard;

-- (3) 영업 담당자 표(위 판정으로 행 0개 확인됨).
DROP TABLE IF EXISTS business_sales_manager;

-- (2) 영업 담당자 필수 CHECK → 열(CHECK가 열을 참조하므로 CHECK 먼저).
SET @s = IF(EXISTS(SELECT 1 FROM information_schema.CHECK_CONSTRAINTS WHERE CONSTRAINT_SCHEMA = DATABASE() AND CONSTRAINT_NAME = 'ck_business_sales_manager_required'),
    'ALTER TABLE business DROP CHECK ck_business_sales_manager_required, ALGORITHM = COPY', 'DO 0');
PREPARE st FROM @s;
EXECUTE st;
DEALLOCATE PREPARE st;
SET @s = IF(EXISTS(SELECT 1 FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'business' AND COLUMN_NAME = 'sales_manager_required'),
    'ALTER TABLE business DROP COLUMN sales_manager_required, ALGORITHM = COPY', 'DO 0');
PREPARE st FROM @s;
EXECUTE st;
DEALLOCATE PREPARE st;

-- (1) 현재 사업자 담당자 UNIQUE → 생성 열.
SET @s = IF(EXISTS(SELECT 1 FROM information_schema.STATISTICS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'business_contact' AND INDEX_NAME = 'uk_bcon_current_business'),
    'ALTER TABLE business_contact DROP INDEX uk_bcon_current_business, ALGORITHM = COPY', 'DO 0');
PREPARE st FROM @s;
EXECUTE st;
DEALLOCATE PREPARE st;
SET @s = IF(EXISTS(SELECT 1 FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'business_contact' AND COLUMN_NAME = 'current_business_key'),
    'ALTER TABLE business_contact DROP COLUMN current_business_key, ALGORITHM = COPY', 'DO 0');
PREPARE st FROM @s;
EXECUTE st;
DEALLOCATE PREPARE st;
