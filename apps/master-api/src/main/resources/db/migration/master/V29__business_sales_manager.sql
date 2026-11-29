-- ADMIN-BIZ-UI-FB-001 B4-S1(명세 rev 0.3a §4.2·§4.5·§4.6·§4.10·§4.11 — D-GOV-028 ②, D-GOV-029 ②, BR-BIZ-403·405·407·414·422·423·426): V28 정리 뒤 DDL.
-- (1) 사업자 담당자 1명 DB 이중 방어: business_contact 생성 열 current_business_key(현재 행일 때만 business_id) + UNIQUE. ck_bcon_order(1~5)는 과거 종료 행 때문에 좁히지 않는다.
-- (2) business.sales_manager_required(새 등록 완료부터 영업 담당자 필수 표시 — 기존 행 0 = 경과 규정, DRAFT는 0만).
-- (3) 영업 담당자 기간 행 표 business_sales_manager(사업자 version을 바꾸지 않는 내부 배정 — §4.5 (b)). 해제 = 현재 행 종료만(빈 배정 행 없음).
--     manager_ref = ADMIN 정규형 계정 참조 또는 Demo seed(`system:demo-seed` — §4.11, Demo seed 경로만 쓴다; 다른 system:*는 CHECK가 거부 — fail-closed).
--
-- * MySQL DDL은 문장마다 암묵 commit → 이 파일은 원자적이지 않다. 부분 실패 복구 = db/recovery/master/business-contacts-v28-v29-{precheck,inspect,revert}.sql(V19·V21 관례).
-- * ALTER는 문장마다 ALGORITHM = COPY(STORED 생성 열·UNIQUE·CHECK 추가 — V21 관례) + LOCK = SHARED(이번 새 명시 — NIT-A: COPY 동안 읽기만 허용, 전면 정지 배포라 경쟁 쓰기는 없다).
-- * runtime 권한은 V30(business_sales_manager SELECT·INSERT·UPDATE — 종료 열만, Entity updatable = false).

-- (1) 사업자 담당자 1명(§4.2). V28이 현재 2명 이상을 남기지 않았어야 한다 — 남아 있으면 UNIQUE 추가가 1062로 실패한다(precheck가 같은 판정을 본다).
ALTER TABLE business_contact
    ADD COLUMN current_business_key VARCHAR(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_bin
        GENERATED ALWAYS AS (IF(effective_to IS NULL, business_id, NULL)) STORED,
    ADD CONSTRAINT uk_bcon_current_business UNIQUE (current_business_key),
    ALGORITHM = COPY, LOCK = SHARED;

-- (2) 영업 담당자 필수 표시(§4.6). 한 번 1이면 0으로 돌아가지 않는다(Domain 불변식 — DB는 값 범위와 DRAFT 0만 고정).
ALTER TABLE business
    ADD COLUMN sales_manager_required TINYINT(1) NOT NULL DEFAULT 0,
    ADD CONSTRAINT ck_business_sales_manager_required CHECK (sales_manager_required IN (0, 1) AND (sales_manager_required = 0 OR registration_status <> 'DRAFT')),
    ALGORITHM = COPY, LOCK = SHARED;

-- (3) 영업 담당자 기간 행(§4.5). assignment_seq = 사업자 안 1부터(종료 행 포함 최댓값 + 1 — 명령의 expectedCurrent 대조값). 현재 행 하나(uk_bsm_current — 동시 배정 이중 방어).
CREATE TABLE business_sales_manager (
    business_id    VARCHAR(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_bin NOT NULL,
    assignment_seq INT         NOT NULL,
    manager_ref    VARCHAR(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_bin NOT NULL,
    effective_from DATETIME(3) NOT NULL,
    effective_to   DATETIME(3) NULL,
    assigned_by    VARCHAR(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_bin NOT NULL,
    ended_by       VARCHAR(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_bin NULL,
    current_key    VARCHAR(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_bin
        GENERATED ALWAYS AS (IF(effective_to IS NULL, business_id, NULL)) STORED,
    CONSTRAINT pk_business_sales_manager PRIMARY KEY (business_id, assignment_seq),
    CONSTRAINT uk_bsm_current UNIQUE (current_key),
    CONSTRAINT fk_bsm_business FOREIGN KEY (business_id) REFERENCES business (business_id),
    CONSTRAINT ck_bsm_seq CHECK (assignment_seq >= 1),
    CONSTRAINT ck_bsm_manager CHECK (REGEXP_LIKE(manager_ref, '^(admin:adm_[0-9A-HJKMNP-TV-Z]{26}|system:demo-seed)$', 'c')),
    CONSTRAINT ck_bsm_period CHECK (effective_to IS NULL OR effective_to >= effective_from),
    CONSTRAINT ck_bsm_ended CHECK ((effective_to IS NULL) = (ended_by IS NULL))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_bin;
