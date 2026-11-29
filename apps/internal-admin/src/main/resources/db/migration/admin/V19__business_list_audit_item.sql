-- ADMIN-BIZ-UI-FB-001 B3(명세 rev 0.3a §3.5a — D-GOV-028 ①·D-GOV-029 ③): 사업자 목록 조회 감사(`BUSINESS_LIST_VIEWED`) 한 행이 반환한 사업자 내부 키 목록(쪽당 최대 50, 응답 순서).
-- 감사 detail(500자)에는 키 50개를 넣을 수 없어 감사 모듈 소유 자식 표로 둔다. "어느 사업자의 대표자 원문을 누가 언제 봤나"를 조건·after 재구성 없이 대조한다(Reconciliation).
-- 원문 개인정보·상호 열 없음(키만). 쓰기는 감사 모듈만 — 감사 행 INSERT와 **같은 ADMIN 로컬 TX**(실패 = 둘 다 rollback, 목록 미반환 503 AUDIT_UNAVAILABLE).
-- 이 표는 사업자 목록 감사 전용이다(다른 action의 대상 표기 확장 아님). runtime 권한은 V20(SELECT·INSERT만 — append-only).
-- FK 메모(NIT-D): 키 행이 감사 행보다 먼저 지워지지 않는다. 앞으로 보관·파기(BR-BIZ-024)를 만들면 키 행 → 감사 행 순서로 지운다(그때 명세에서 정함). 키 행 Reader·화면은 범위 밖.
-- 새 표 하나(CREATE TABLE 한 문장)라 부분 실패 시 정리 = DROP TABLE admin_audit_business_list_item → `flyway repair` → 다시 migrate.
CREATE TABLE admin_audit_business_list_item (
    event_id    BIGINT      NOT NULL,
    ordinal     SMALLINT    NOT NULL,
    business_id VARCHAR(30) NOT NULL,
    CONSTRAINT pk_admin_audit_business_list_item PRIMARY KEY (event_id, ordinal),
    CONSTRAINT fk_admin_audit_business_list_item_event FOREIGN KEY (event_id) REFERENCES admin_audit_event (event_id),
    CONSTRAINT ck_admin_audit_business_list_item_ordinal CHECK (ordinal BETWEEN 1 AND 50),
    CONSTRAINT ck_admin_audit_business_list_item_business CHECK (REGEXP_LIKE(business_id, '^biz_[0-9A-HJKMNP-TV-Z]{26}$', 'c')),
    INDEX ix_admin_audit_business_list_item_business (business_id, event_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_bin;
