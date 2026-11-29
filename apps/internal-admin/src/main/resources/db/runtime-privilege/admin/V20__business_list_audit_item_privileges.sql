-- ADMIN-BIZ-UI-FB-001 B3 runtime 권한(위치 db/runtime-privilege/admin — 업무 schema V19와 분리). 초기화 스크립트의 procedure만 부른다. 기존 표 권한은 바꾸지 않는다.
-- 사업자 목록 감사 반환 키 행: 감사(admin_audit_event)와 같이 append-only — SELECT·INSERT만(UPDATE·DELETE·잠금 읽기 1142). 시험: AdminDatabaseAccountSpec(T3-15).
CALL ${flyway:database}_privilege.set_runtime_table_privileges('admin_audit_business_list_item', 'SELECT, INSERT');
