-- BIZ-KYC-CONTACT-001 S2 전제 점검(명세 rev 0.3a §5.1·§5.3 — V28/V29 복구 관례). 두 용도:
--   ① V32 실행 **전**(LIVE Gate): V32 첫 문장 precheck가 볼 두 조건을 사람이 먼저 보고 기록한다(v32_ok = 1이어야 실행). 위반이면 대상 행을 수동 판단으로 고친다.
--      precheck가 migration 안에서 실패했다면: 이 SQL로 대상 확인 → 데이터 수정 → `flyway repair` → `flyway migrate`(§5.1 복구 절차).
--   ② V32~V34 중 하나가 중간에 실패한 DB에서 되돌림(business-contact-roles-v32-v34-revert.sql) **전**: 되돌림 전제를 보고 기록한다(revert_ok).
-- 실행 계정: DBA(PROCESS 권한). 대상 DB를 기본 DB로 연결한다(DATABASE()). 운영 실행은 이 개발 요청 범위 밖(LIVE Gate). 정확성은 BusinessContactRoleMigrationSpec이 고정한다.
--
-- 결과 열:
--   non_primary_current_contacts : 현재 비기본 담당자 행 수(0이어야 — V33 백필 전제, V32·V33 첫 문장 ck_bcon_primary 위반 대상).
--   live_proposals_non_primary   : 살아 있는 2인 제안(base_version = 사업자 version) 중 content에 primary:false 담당자가 있는 수(0이어야 — §5.7 (a), V32 둘째 문장 ck_bcp_base_version 위반 대상).
--   runtime_connections / flyway_state_mismatch / foreign_rows : 되돌림 전제(revert_ok).

SET @non_primary = (SELECT COUNT(*) FROM business_contact WHERE effective_to IS NULL AND is_primary = 0);
SET @live_non_primary = (SELECT COUNT(*) FROM business_change_proposal p JOIN business b ON b.business_id = p.business_id AND p.base_version = b.version
    WHERE JSON_CONTAINS(JSON_EXTRACT(p.content, '$.contacts[*].primary'), 'false'));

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

SELECT @non_primary AS non_primary_current_contacts, @live_non_primary AS live_proposals_non_primary, IF(@non_primary = 0 AND @live_non_primary = 0, 1, 0) AS v32_ok,
    @runtime_connections AS runtime_connections, @flyway_mismatch AS flyway_state_mismatch, @foreign_rows AS foreign_rows, IF(@revert_violations = 0, 1, 0) AS revert_ok;
