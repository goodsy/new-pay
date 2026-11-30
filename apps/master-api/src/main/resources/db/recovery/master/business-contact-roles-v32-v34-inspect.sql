-- BIZ-KYC-CONTACT-001 S2 점검 SQL(V32~V34 적용 결과 — 대사). 되돌림 전(어디까지 적용됐나)·후(V31 상태인가)·재실행 후(완료인가) 실행해 기록한다.
-- 실행 계정: DBA(대상 DB를 기본 DB로 연결 — DATABASE()). 운영 실행은 LIVE Gate. 정확성은 BusinessContactRoleMigrationSpec이 고정한다.
-- 결과 열:
--   role_table (V32 (1) — 0|1), uk_current_business / uk_current_primary (V32 (2)(3)이 지웠으면 0, 남아 있으면 1),
--   current_without_role (역할 없는 현재 담당자 행 수 — V33 뒤 0), primary_role_rows (현재 행의 PRIMARY 역할 행 수), current_primary_rows (현재 기본 행 수 — V33 뒤 primary_role_rows와 같다),
--   ended_role_rows (종료 행의 역할 행 수 — V33은 만들지 않는다, 앱 사용 뒤에는 0이 아닐 수 있다), runtime_role_privilege (V34 — runtime role의 역할 표 권한 목록. role 이름은 이 저장소 초기화 스크립트 기본값 paycore_master_runtime — 운영은 DBA가 실제 이름으로 치환).
-- V31 상태 = 0, 1, 1, N, 0, N, 0, NULL(N = 현재 행 수). V34 완료(앱 사용 전) = 1, 0, 0, 0, P, P, 0, 'INSERT,SELECT'.

SET @role_table = (SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'business_contact_role');
SET @without = NULL;
SET @primary_roles = 0;
SET @ended_roles = 0;
SET @s = IF(@role_table = 1,
    'SELECT (SELECT COUNT(*) FROM business_contact c WHERE c.effective_to IS NULL AND NOT EXISTS (SELECT 1 FROM business_contact_role r WHERE r.contact_id = c.contact_id)),
        (SELECT COUNT(*) FROM business_contact_role r JOIN business_contact c ON c.contact_id = r.contact_id WHERE c.effective_to IS NULL AND r.role = ''PRIMARY''),
        (SELECT COUNT(*) FROM business_contact_role r JOIN business_contact c ON c.contact_id = r.contact_id WHERE c.effective_to IS NOT NULL)
     INTO @without, @primary_roles, @ended_roles',
    'SELECT (SELECT COUNT(*) FROM business_contact WHERE effective_to IS NULL) INTO @without');
PREPARE st FROM @s;
EXECUTE st;
DEALLOCATE PREPARE st;

SELECT
    @role_table AS role_table,
    (SELECT COUNT(DISTINCT INDEX_NAME) FROM information_schema.STATISTICS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'business_contact'
        AND INDEX_NAME = 'uk_bcon_current_business') AS uk_current_business,
    (SELECT COUNT(DISTINCT INDEX_NAME) FROM information_schema.STATISTICS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'business_contact'
        AND INDEX_NAME = 'uk_bcon_current_primary') AS uk_current_primary,
    @without AS current_without_role,
    @primary_roles AS primary_role_rows,
    (SELECT COUNT(*) FROM business_contact WHERE effective_to IS NULL AND is_primary = 1) AS current_primary_rows,
    @ended_roles AS ended_role_rows,
    (SELECT GROUP_CONCAT(PRIVILEGE_TYPE ORDER BY PRIVILEGE_TYPE SEPARATOR ',') FROM information_schema.TABLE_PRIVILEGES
        WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'business_contact_role' AND GRANTEE = '''paycore_master_runtime''@''%''') AS runtime_role_privilege;
