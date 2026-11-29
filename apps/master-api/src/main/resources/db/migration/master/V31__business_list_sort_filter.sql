-- BIZ-GUIDE-ALIGN-001 S2-1(명세 rev 0.2a §4.5 — D-GOV-030 ⑫, BR-BIZ-432·433, 제안 BR-BIZ-447·448): 사업자 목록 정렬·검색 조건용 온라인 색인 2개. 데이터 변경 없음.
-- (1) '수정일' 정렬·기간 조건 — business (updated_at, business_id). 최초 저장일·상호 정렬은 기존 ix_business_created_id·ix_business_name_id(V15 (4)).
-- (2) 영업 담당자 조건(현재 배정) — business_sales_manager (manager_ref, current_key). current_key = IF(effective_to IS NULL, business_id, NULL)(V29 생성 열)이라
--     `manager_ref = ? AND current_key = business.business_id` 가 색인 등치 조회가 된다.
--
-- * 온라인 색인(ALGORITHM = INPLACE, LOCK = NONE — V15 (4) 선례): 전면 정지 불요. runtime 권한 변경 없음(두 표 SELECT는 V15·V30에 이미 있다).
-- * MySQL DDL은 문장마다 암묵 commit → 두 ALTER는 원자적이지 않다(하나만 적용된 부분 실패 가능 — V29 머리 주석 선례).
--   부분 실패 복구 = db/recovery/master/business-list-v31-{inspect,revert}.sql(데이터 변경이 없어 precheck 불요).

ALTER TABLE business ADD INDEX ix_business_updated_id (updated_at, business_id), ALGORITHM = INPLACE, LOCK = NONE;

ALTER TABLE business_sales_manager ADD INDEX ix_bsm_manager_current (manager_ref, current_key), ALGORITHM = INPLACE, LOCK = NONE;
