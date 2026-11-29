-- ADMIN-BIZ-UI-FB-001 B4-S1(명세 rev 0.3a §4.5·§4.10): V29 영업 담당자 기간 행 표의 runtime 표 단위 권한. DELETE 없음(해제 = 현재 행 종료 — 행을 지우지 않는다).
-- INSERT = JpaBusinessSalesManagerStore(새 배정 행 persist), UPDATE = 같은 Store의 종료 기록(effective_to·ended_by만 — 다른 열 Entity updatable = false, MASTER DB에는 열 단위
-- UPDATE procedure가 없다 — V16 관례), SELECT = 사업자 행 잠금 뒤 현재 행·최신 순번 읽기, 상세 Reader.
-- business·business_contact 권한은 바꾸지 않는다(V2·V16 — 새 열 sales_manager_required·current_business_key 포함).
CALL ${flyway:database}_privilege.set_runtime_table_privileges('business_sales_manager', 'SELECT, INSERT, UPDATE');
