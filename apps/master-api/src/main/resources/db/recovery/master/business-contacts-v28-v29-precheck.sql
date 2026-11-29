-- ADMIN-BIZ-UI-FB-001 B4-S1 전제 점검(명세 rev 0.3a §4.10 — V15·V19·V21 복구 관례). 두 용도:
--   ① V29 실행 **전**(V28 뒤, LIVE Gate): 현재 사업자 담당자 2명 이상인 사업자 0건(V29 UNIQUE uk_bcon_current_business 전제)을 사람이 보고 기록한다(v29_ok = 1이어야 실행).
--   ② V29가 중간에 실패한 DB에서 되돌림(business-contacts-v28-v29-revert.sql) **전**: 되돌림 전제(runtime 연결·Flyway 기록·migration 밖 행)를 보고 기록한다(revert_ok).
--      같은 판정이 되돌림 스크립트 머리에도 들어 있어 하나라도 0이 아니면 되돌림이 실행을 거부한다.
-- 실행 계정: DBA(다른 세션을 볼 수 있는 PROCESS 권한). 대상 DB를 기본 DB로 연결한다(DATABASE()). 운영 실행은 이 개발 요청 범위 밖(LIVE Gate).
-- 정확성은 BusinessContactMigrationSpec이 고정한다.
--
-- 결과 열:
--   multi_current_contacts : 현재 담당자 2명 이상인 사업자 수(0이어야 v29_ok).
--   runtime_connections    : 이 DB의 runtime 계정 연결 수(MASTER web·이전 버전·Demo seed 실행기 정지 확인).
--   flyway_state_mismatch  : flyway_schema_history가 "V28 성공·V29 실패 기록 하나·V30 없음"이 아니면 1.
--   foreign_rows           : migration 밖 행 수(영업 담당자 배정 행·필수 표시 1 — 지우지 않는다) — revert_ok.

SET @multi_current_contacts = (SELECT COUNT(*) FROM (SELECT business_id FROM business_contact WHERE effective_to IS NULL GROUP BY business_id HAVING COUNT(*) > 1) AS crowded);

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

SELECT @multi_current_contacts AS multi_current_contacts, IF(@multi_current_contacts = 0, 1, 0) AS v29_ok,
    @runtime_connections AS runtime_connections, @flyway_mismatch AS flyway_state_mismatch, @foreign_rows AS foreign_rows, IF(@revert_violations = 0, 1, 0) AS revert_ok;
