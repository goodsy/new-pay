-- BIZ-KYC-CONTACT-001 S2(명세 rev 0.3a §5.3 — BR-BIZ-492): 기존 현재 기본 담당자 행을 주 담당자(PRIMARY)로 이관한다. DML 전용(한 TX — 문장 하나라도 실패하면 전부 rollback).
-- * 대상 = 현재 행(effective_to IS NULL)·is_primary = 1. 종료 행에는 역할을 만들지 않는다(종료 행은 Aggregate에 싣지 않고 이력은 master_change_history 마스킹 값으로 읽는다 — MINOR-9).
-- * 불변식 '현재 행 역할 ≥ 1'은 현재 행에만 적용(V28 뒤 현재 행은 모두 기본 — V32 첫 문장이 확인했고 아래 첫 문장이 같은 TX에서 한 번 더 확인한다).
-- * 점검: db/recovery/master/business-contact-roles-v32-v34-inspect.sql(역할 없는 현재 행 0, PRIMARY 행 수 = 현재 기본 행 수).

-- (0) precheck(V32 첫 문장 반복 — 같은 TX 방어): 이 문장은 일부러 CHECK ck_bcon_primary(is_primary IN (0, 1))를 어겨, 현재 비기본 담당자 행이 있으면 오류 3819로
--     이 DML TX 전체를 rollback하고 migration을 멈춘다. 없으면 0행 갱신(무해). 복구 절차는 V32 머리 주석.
UPDATE business_contact SET is_primary = 9 WHERE effective_to IS NULL AND is_primary = 0;

-- (1) 현재 기본 행 → PRIMARY 1행.
INSERT INTO business_contact_role (contact_id, role)
SELECT c.contact_id, 'PRIMARY'
FROM business_contact c
WHERE c.effective_to IS NULL AND c.is_primary = 1
ORDER BY c.contact_id;
