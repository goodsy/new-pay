-- ADMIN-BIZ-UI-FB-001 B4-S1(명세 docs/repository/ADMIN-BIZ-UI-FB-001-B3-B4-LIST-PII-AND-CONTACTS.md rev 0.3a §4.4 — D-GOV-028 ②, BR-BIZ-403·414·416):
-- 사업자 측 담당자('사업자 담당자' — 옛 '등록 담당자')를 사업자마다 1명으로 정리하고, 새 규칙(담당자 1명·1명이면 기본)을 어기는 **승인 대기 제안**이 있는 사업자의 version을 올린다.
--
-- * **DML 전용**(DDL 없음): InnoDB DML은 Flyway가 한 TX로 실행한다 — 문장 하나라도 실패하면 전부 rollback(MySQL DDL 암묵 commit이 섞이지 않게 DDL은 V29로 분리 — §4.4).
-- * 대상 계산은 각 문장 안의 CTE로 한다(임시 표 없음 — GTID 일관성 모드·복제 위험, NIT-C). CTE는 창 함수(ROW_NUMBER)·집계로 실체화되어 갱신 대상 표를 읽어도 1093이 나지 않는다.
-- * 시각 @now = UTC_TIMESTAMP(3)(V21 관례 — 세션 time_zone과 무관한 UTC 벽시계; 명세의 NOW(3)를 저장 관례 UTC로 고정). 종료 시각 = GREATEST(effective_from, @now)라 @now와 다를 수 있으므로
--   뒤 문장은 대상을 @now로 찾지 않는다(MINOR-D): (4) = `ended_by = 'system:migration'` 종료 행이 있고 현재 행이 0개인 사업자, (5) = (2)가 쓴 이력 행(request_record_id)의 사업자.
-- * 처리(§4.4 표): 현재 0명 → 변경 없음 / 현재 1명·기본·순서 1 → 그대로(NIT-2) / 그 밖 → 남길 사람 = 현재 기본, 없으면 순서가 가장 앞선 행. 남길 사람이 이미 기본·순서 1이면 그 행을
--   유지하고 나머지만 종료, 아니면 현재 행 모두 종료 + 남길 사람으로 새 행(primary = 1, display_order = 1, created_by = 'system:migration').
-- * 승인 대기 제안(MAJOR-1 (가)): 현재 version을 base로 하는 제안(실행된 제안은 version이 +1 되어 base < version) 원문이 담당자 2명 이상이거나 primary = false 담당자를 포함하면
--   그 사업자도 version + 1과 이력 행(`changes: []`)을 남긴다 → ADMIN A 단계 INVALIDATED(TARGET_CHANGED)·MASTER `requireVersion`의 BUSINESS_VERSION_CONFLICT(업무 거절)로 닫힌다.
-- * 이력 행(master_change_history): request_record_id = 'migration:V28:<business_id>'(실제 admin_request 행 없음 — 이력 Reader는 이 열로 JOIN하지 않는다), operation =
--   MigrateBusinessContacts, aggregate = Business, change_type = BusinessContactsConsolidated, actor_ref = system:migration, detail 값은 BusinessPiiMask와 같은 마스킹(T4-03 대조).
-- * **Outbox 없음(의도)**: 사업자 이벤트 소비자가 없고 MASTER relay는 권리 Snapshot 전용이다(§2.5 — B4-S1 grep 재확인). 종료 행은 지우지 않는다(BR-BIZ-024 보관).
-- * 부분 실패 복구·점검: db/recovery/master/business-contacts-v28-v29-{precheck,inspect,revert}.sql(BusinessContactMigrationSpec이 정확성을 고정). 운영 실행은 LIVE Gate(전면 정지 배포 — §4.10).

-- (0) 판정 시각과 이력 detail 조립 길이(GROUP_CONCAT 기본 1024 — 담당자 5행 × 마스킹 JSON이 넘을 수 있다). 세션 변수만(이 migration 연결 한정).
SET @now = UTC_TIMESTAMP(3);
SET SESSION group_concat_max_len = 65536;

-- (2) 이력 행: 대상 = 담당자 정리 대상 ∪ 위반 대기 제안 사업자. 종료 전 현재 행 값으로 마스킹 detail을 만든다(ended = 종료할 행, added = 새로 만들 행 — 유지면 빈 목록).
INSERT INTO master_change_history (request_record_id, operation, aggregate_type, aggregate_id, change_type, actor_ref, occurred_at, detail)
WITH cur AS (
    SELECT c.contact_id, c.business_id, c.name, c.email, c.phone_number, c.is_primary, c.display_order,
        COUNT(*) OVER (PARTITION BY c.business_id) AS cnt,
        ROW_NUMBER() OVER (PARTITION BY c.business_id ORDER BY c.is_primary DESC, c.display_order ASC) AS rn
    FROM business_contact c
    WHERE c.effective_to IS NULL
),
keeper AS (
    SELECT business_id, contact_id, name, email, phone_number, is_primary, display_order, cnt,
        (is_primary = 1 AND display_order = 1) AS retained
    FROM cur
    WHERE rn = 1
),
contact_target AS (
    SELECT business_id, contact_id AS keeper_id, name, email, phone_number, retained
    FROM keeper
    WHERE cnt >= 2 OR NOT retained
),
proposal_target AS (
    SELECT DISTINCT p.business_id
    FROM business_change_proposal p
    JOIN business b ON b.business_id = p.business_id AND p.base_version = b.version
    WHERE JSON_LENGTH(p.content, '$.contacts') > 1
        OR JSON_CONTAINS(JSON_EXTRACT(p.content, '$.contacts[*].primary'), 'false')
),
target AS (
    SELECT business_id FROM contact_target
    UNION
    SELECT business_id FROM proposal_target
),
ended AS (
    SELECT cur.business_id,
        CAST(CONCAT('[', GROUP_CONCAT(JSON_OBJECT(
            'name', CONCAT(LEFT(cur.name, 1), REPEAT('*', GREATEST(1, CHAR_LENGTH(cur.name) - 1))),
            'email', CONCAT(LEFT(SUBSTRING_INDEX(cur.email, '@', 1), 1), '***@', LEFT(SUBSTRING_INDEX(SUBSTRING_INDEX(cur.email, '@', -1), '.', 1), 1), '***.',
                SUBSTRING_INDEX(SUBSTRING_INDEX(cur.email, '@', -1), '.', -1)),
            'phoneNumber', CONCAT('****', RIGHT(cur.phone_number, 4)),
            'primary', CAST(IF(cur.is_primary = 1, 'true', 'false') AS JSON),
            'order', cur.display_order
        ) ORDER BY cur.display_order SEPARATOR ','), ']') AS JSON) AS rows_json
    FROM cur
    JOIN contact_target t ON t.business_id = cur.business_id
    WHERE NOT (t.retained AND cur.contact_id = t.keeper_id)
    GROUP BY cur.business_id
)
SELECT CONCAT('migration:V28:', b.business_id), 'MigrateBusinessContacts', 'Business', b.business_id, 'BusinessContactsConsolidated', 'system:migration', @now,
    JSON_OBJECT(
        'businessId', b.business_id,
        'registrationStatus', b.registration_status,
        'version', b.version + 1,
        'reason', NULL,
        'changes', IF(t.business_id IS NULL, JSON_ARRAY(), JSON_ARRAY(JSON_OBJECT(
            'field', 'contacts',
            'ended', COALESCE(e.rows_json, JSON_ARRAY()),
            'added', IF(t.retained, JSON_ARRAY(), JSON_ARRAY(JSON_OBJECT(
                'name', CONCAT(LEFT(t.name, 1), REPEAT('*', GREATEST(1, CHAR_LENGTH(t.name) - 1))),
                'email', CONCAT(LEFT(SUBSTRING_INDEX(t.email, '@', 1), 1), '***@', LEFT(SUBSTRING_INDEX(SUBSTRING_INDEX(t.email, '@', -1), '.', 1), 1), '***.',
                    SUBSTRING_INDEX(SUBSTRING_INDEX(t.email, '@', -1), '.', -1)),
                'phoneNumber', CONCAT('****', RIGHT(t.phone_number, 4)),
                'primary', CAST('true' AS JSON),
                'order', 1
            )))
        )))
    )
FROM target x
JOIN business b ON b.business_id = x.business_id
LEFT JOIN contact_target t ON t.business_id = x.business_id
LEFT JOIN ended e ON e.business_id = x.business_id
ORDER BY b.business_id;

-- (3) 종료 UPDATE: 담당자 정리 대상 사업자의 현재 행 중 '유지할 남길 사람'이 아닌 행 전부. 종료 시각은 기간 CHECK(ck_bcon_period)를 시계와 무관하게 지킨다.
WITH cur AS (
    SELECT c.contact_id, c.business_id, c.is_primary, c.display_order,
        COUNT(*) OVER (PARTITION BY c.business_id) AS cnt,
        ROW_NUMBER() OVER (PARTITION BY c.business_id ORDER BY c.is_primary DESC, c.display_order ASC) AS rn
    FROM business_contact c
    WHERE c.effective_to IS NULL
),
keeper AS (
    SELECT business_id, contact_id, cnt, (is_primary = 1 AND display_order = 1) AS retained
    FROM cur
    WHERE rn = 1
),
to_end AS (
    SELECT cur.contact_id
    FROM cur
    JOIN keeper k ON k.business_id = cur.business_id
    WHERE (k.cnt >= 2 OR NOT k.retained) AND NOT (k.retained AND cur.contact_id = k.contact_id)
)
UPDATE business_contact c
JOIN to_end x ON x.contact_id = c.contact_id
SET c.effective_to = GREATEST(c.effective_from, @now), c.ended_by = 'system:migration';

-- (4) 새 행: (3)이 종료한 행(`ended_by = 'system:migration'`, 이 migration의 이력 행이 있는 사업자)이 있고 현재 행이 0개인 사업자 — 남길 사람 = 그 종료 행 중 기본, 없으면 순서가
-- 가장 앞선 행. 시작 시각 = 그 사업자 종료 행의 가장 늦은 종료 시각(기간이 겹치지 않게 — 미래 시각 행이어도 시작 ≥ 종료).
INSERT INTO business_contact (business_id, contact_role, name, email, phone_number, is_primary, display_order, effective_from, effective_to, created_by, ended_by)
WITH migrated AS (
    SELECT c.business_id, c.contact_role, c.name, c.email, c.phone_number, c.effective_to,
        ROW_NUMBER() OVER (PARTITION BY c.business_id ORDER BY c.is_primary DESC, c.display_order ASC, c.contact_id ASC) AS rn,
        MAX(c.effective_to) OVER (PARTITION BY c.business_id) AS last_end
    FROM business_contact c
    JOIN master_change_history h ON h.request_record_id = CONCAT('migration:V28:', c.business_id) AND h.aggregate_type = 'Business'
    WHERE c.ended_by = 'system:migration'
        AND NOT EXISTS (SELECT 1 FROM business_contact o WHERE o.business_id = c.business_id AND o.effective_to IS NULL)
)
SELECT business_id, contact_role, name, email, phone_number, 1, 1, last_end, NULL, 'system:migration', NULL
FROM migrated
WHERE rn = 1
ORDER BY business_id;

-- (5) version + 1: (2)에서 이력 행을 쓴 사업자(담당자 정리 대상 ∪ 위반 대기 제안 사업자와 정확히 같은 집합). 갱신 시각은 단조(줄지 않는다).
UPDATE business b
JOIN master_change_history h ON h.request_record_id = CONCAT('migration:V28:', b.business_id) AND h.aggregate_type = 'Business' AND h.aggregate_id = b.business_id
SET b.version = b.version + 1, b.updated_at = GREATEST(b.updated_at, @now), b.updated_by = 'system:migration';
