-- BIZ-KYC-CONTACT-001 S2 부분 실패 복구 — 되돌림 SQL. V32·V33·V34 중 하나가 중간에 실패한 MASTER DB를 V31 완료 상태로 되돌린다(적용된 V32 객체만 제거):
-- business_contact_role 표(V33 백필 행 포함 — PRIMARY만, 위 판정으로 확인) → 지운 두 UNIQUE(uk_bcon_current_business·uk_bcon_current_primary) 다시 만들기.
-- **운영 되돌림용이 아니다**(명세 §5.1): V34까지 성공한 DB·복수 담당자/복수 주 담당자/PRIMARY 아닌 역할이 생긴 DB는 거부한다 — 그 뒤 장애 대응은 앞으로 수정 배포.
-- V32 첫 문장 precheck UPDATE는 실패했다면 0행도 바꾸지 못했고, 성공했다면 0행 갱신이라 되돌릴 것이 없다.
-- **머리의 전제 점검(business-contact-roles-v32-v34-precheck.sql과 같은 판정)이 하나라도 0이 아니면 첫 변경 전에 오류로 멈춘다**(없는 표를 PREPARE —
-- 오류 1146 `v32_revert_refused_precheck_failed`). 오류에서 멈추는 실행기로 실행한다(mysql 클라이언트 기본 동작 — `--force` 금지).
-- 실행 계정: DBA(PROCESS 권한·대상 DB DDL). 뒤이어 점검 SQL로 V31 상태 확인 → `flyway repair` → `migrate`(V32~V34 재실행) → 점검 SQL로 완료 확인 → 기동.
-- 각 단계는 그 단계가 적용됐을 때만 실행한다(information_schema 판정 — 어느 문장에서 실패한 DB든 같은 스크립트, 재실행 안전). 정확성은 BusinessContactRoleMigrationSpec이 고정한다.
-- 유지 주의: 아래 판정 블록(SET @runtime_user … SET @revert_violations)은 business-contact-roles-v32-v34-precheck.sql과 business-contact-roles-v32-v34-revert.sql에 **같은 내용으로 두 번**
-- 있다(되돌림이 별도 점검 없이 단독 실행돼도 스스로 거부하게 — V28/V29 복구 스크립트 관례). 한쪽을 고치면 다른 쪽도 같이 고친다 — BusinessContactRoleMigrationSpec이 두 스크립트를 함께 시험한다.
-- @runtime_user는 환경마다 runtime 계정 이름으로 바꿔 넣는다(이 저장소 초기화 스크립트 기본값 = paycore_master — 운영은 DBA가 실제 계정 이름으로 치환).
SET @runtime_user = 'paycore_master';
SET @runtime_connections = (SELECT COUNT(*) FROM information_schema.PROCESSLIST WHERE USER = @runtime_user);

-- 되돌림은 **V31 완료 뒤 V32·V33·V34 중 하나가 실패로 기록된 DB에서만**(실패 행 정확히 하나, V34 성공 없음, V35 이후 없음). 완료된 V34 DB(앱이 쓴 역할은 업무 기록이다)·
-- 실패 기록이 없는 DB는 거부한다(운영 되돌림 미지원 — 앞으로 수정 배포, 명세 §5.1).
SET @flyway_mismatch = IF(
    (SELECT COUNT(*) FROM flyway_schema_history WHERE version = '31' AND success = 1) = 1
    AND (SELECT COUNT(*) FROM flyway_schema_history WHERE version IN ('32', '33', '34') AND success = 0) = 1
    AND (SELECT COUNT(*) FROM flyway_schema_history WHERE version = '34' AND success = 1) = 0
    AND (SELECT COUNT(*) FROM flyway_schema_history WHERE version REGEXP '^[0-9]+$' AND CAST(version AS UNSIGNED) >= 35) = 0, 0, 1);

-- migration 밖 데이터가 하나라도 있으면 거부(지우면 업무 기록이 사라지거나 옛 UNIQUE를 다시 만들 수 없다): PRIMARY 아닌 역할 행, 현재 담당자 2명 이상 사업자, 현재 기본 2명 이상 사업자.
SET @foreign_rows = 0;
SET @c = 0;
SET @s = IF(EXISTS(SELECT 1 FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'business_contact_role'),
    'SELECT COUNT(*) INTO @c FROM business_contact_role WHERE role <> ''PRIMARY''', 'DO 0');
PREPARE st FROM @s;
EXECUTE st;
DEALLOCATE PREPARE st;
SET @foreign_rows = @foreign_rows + @c
    + (SELECT COUNT(*) FROM (SELECT business_id FROM business_contact WHERE effective_to IS NULL GROUP BY business_id HAVING COUNT(*) > 1) AS crowded)
    + (SELECT COUNT(*) FROM (SELECT business_id FROM business_contact WHERE effective_to IS NULL AND is_primary = 1 GROUP BY business_id HAVING COUNT(*) > 1) AS crowded_primary);

SET @revert_violations = @runtime_connections + @flyway_mismatch + @foreign_rows;

SET @s = IF(@revert_violations = 0, 'DO 0', 'SELECT 1 FROM v32_revert_refused_precheck_failed');
PREPARE guard FROM @s;
EXECUTE guard;
DEALLOCATE PREPARE guard;

-- (1) 역할 표(위 판정으로 PRIMARY 백필 행만 있음 확인됨 — 원천 = business_contact.is_primary라 정보 손실 없음).
DROP TABLE IF EXISTS business_contact_role;

-- (2) 현재 기본 1명 UNIQUE(V15) — 없을 때만.
SET @s = IF(NOT EXISTS(SELECT 1 FROM information_schema.STATISTICS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'business_contact' AND INDEX_NAME = 'uk_bcon_current_primary'),
    'ALTER TABLE business_contact ADD CONSTRAINT uk_bcon_current_primary UNIQUE (current_primary_key), ALGORITHM = INPLACE, LOCK = NONE', 'DO 0');
PREPARE st FROM @s;
EXECUTE st;
DEALLOCATE PREPARE st;

-- (3) 현재 1명 UNIQUE(V29) — 없을 때만.
SET @s = IF(NOT EXISTS(SELECT 1 FROM information_schema.STATISTICS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'business_contact' AND INDEX_NAME = 'uk_bcon_current_business'),
    'ALTER TABLE business_contact ADD CONSTRAINT uk_bcon_current_business UNIQUE (current_business_key), ALGORITHM = INPLACE, LOCK = NONE', 'DO 0');
PREPARE st FROM @s;
EXECUTE st;
DEALLOCATE PREPARE st;
