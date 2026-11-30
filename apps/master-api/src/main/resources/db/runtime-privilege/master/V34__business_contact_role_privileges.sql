-- BIZ-KYC-CONTACT-001 S2(명세 rev 0.3a §5.3): V32 업무 담당자 역할 표의 runtime 표 단위 권한. **INSERT 전용**(UPDATE·DELETE 없음 — 역할이 바뀌면 담당자 행이 종료 + 새 행이 되고
-- 역할 행은 새 담당자 행에 새로 쓴다. JpaBusinessContactRoleEntity는 @Immutable + persist만 — 권한으로 이중 방어, runtime UPDATE·DELETE = 1142).
-- INSERT = JpaBusinessRepository(insert·update의 새 담당자 행 persist 뒤), SELECT = lockWithProfile(사업자 잠금 뒤 현재 담당자 역할)·상세 Reader(JOIN).
-- business_contact 권한은 바꾸지 않는다(V16 — SELECT, INSERT, UPDATE).
CALL ${flyway:database}_privilege.set_runtime_table_privileges('business_contact_role', 'SELECT, INSERT');
