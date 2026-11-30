-- BIZ-KYC-CONTACT-001 S2(명세 docs/repository/BIZ-KYC-CONTACT-001-BUSINESS-INFO-KYC-CONTACTS.md rev 0.3a §5.1·§5.3·§5.7 — D-GOV-040 ⑤⑥⑦⑧, BR-BIZ-470·471·490·491):
-- 업무 담당자(옛 '사업자 담당자')를 여러 명·담당자마다 여러 역할로 바꾼다. DDL 파일 — 백필(DML)은 V33, runtime 권한은 V34.
--
-- * 순서: (0) precheck UPDATE 2문장(DDL보다 **먼저** — DDL 암묵 commit 전에 멈춰야 스키마가 반쯤 바뀐 상태가 남지 않는다, §5.1 rev 0.3a MINOR-4)
--         → (1) 역할 표 business_contact_role → (2) 현재 1명 UNIQUE 삭제 → (3) 현재 기본 1명 UNIQUE 삭제.
-- * 생성 열 current_business_key·current_primary_key는 남긴다(STORED 열 삭제 = COPY, 읽는 곳 없음). contact_role 열은 'REGISTRATION' 그대로(행 종류 상수 — 업무 역할은 새 표).
-- * '주 담당자 1명 이상'은 여러 행 규칙이라 DB CHECK로 표현할 수 없다 → Domain·ADMIN·화면 규칙. DB는 역할 값(ck_bcrl_role)·담당자 안 역할 중복(PK)·고아 역할(FK)만 막는다.
-- * 되돌리기(MASTER 이전 판으로) 미지원 지점: 이 파일 뒤 복수 담당자·복수 주 담당자 데이터가 생기면 옛 UNIQUE를 다시 만들 수 없다 — 장애 대응은 앞으로 수정 배포(§5.1).
-- * 배포: 전면 정지(MASTER·ADMIN 정지 → MASTER migrate·기동 → ADMIN migrate·기동). 부분 실패 복구·점검 = db/recovery/master/business-contact-roles-v32-v34-{precheck,inspect,revert}.sql.
-- * precheck 실패 시 복구 절차(§5.1): 위반 데이터를 수동 판단으로 고침(precheck SQL로 대상 확인) → `flyway repair`(실패 이력 행 정리) → `flyway migrate` 재실행.
--   실패한 문장은 0행도 바꾸지 못한 채 끝나므로 되돌릴 것이 없다(SIGNAL·저장 프로시저 없이 — Flyway SQL 관례).

-- (0-a) precheck: 이 문장은 일부러 CHECK ck_bcon_primary(is_primary IN (0, 1))를 어겨, **현재 비기본 담당자 행**(V28 뒤 0이어야 함 — V33 백필 전제)이 하나라도 있으면
--       오류 3819로 migration을 멈춘다. 위반 행이 없으면 0행 갱신(무해).
UPDATE business_contact SET is_primary = 9 WHERE effective_to IS NULL AND is_primary = 0;

-- (0-b) precheck(§5.7 (a) 의미 동치 — 2인 제안 digest 호환): 이 문장은 일부러 CHECK ck_bcp_base_version(base_version >= 0)을 어겨, **살아 있는 제안**(base_version = 현재 사업자
--       version — 실행된 제안은 base < version, V28 proposal_target과 같은 JOIN) content에 primary:false 담당자가 있으면 오류 3819로 멈춘다. 없으면 0행 갱신(무해).
UPDATE business_change_proposal p
JOIN business b ON b.business_id = p.business_id AND p.base_version = b.version
SET p.base_version = -1
WHERE JSON_CONTAINS(JSON_EXTRACT(p.content, '$.contacts[*].primary'), 'false');

-- (1) 업무 담당자 역할(§5.3). 담당자 한 행 = 역할 1개 이상(현재 행만 — Domain 불변식, V33이 기존 현재 기본 행에 PRIMARY를 채운다). INSERT 전용(runtime SELECT, INSERT — V34).
CREATE TABLE business_contact_role (
    contact_id BIGINT      NOT NULL,
    role       VARCHAR(16) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_bin NOT NULL,
    CONSTRAINT pk_business_contact_role PRIMARY KEY (contact_id, role),
    CONSTRAINT fk_bcrl_contact FOREIGN KEY (contact_id) REFERENCES business_contact (contact_id),
    CONSTRAINT ck_bcrl_role CHECK (role IN ('PRIMARY', 'CONTRACT', 'SETTLEMENT', 'TECHNICAL', 'SECURITY'))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_bin;

-- (2) 복수 담당자(D-GOV-040 ⑤ — 옛 B4 '1명' V29 UNIQUE 삭제). 같은 현재 순서 UNIQUE(uk_bcon_current_order)는 유지.
ALTER TABLE business_contact DROP INDEX uk_bcon_current_business, ALGORITHM = INPLACE, LOCK = NONE;

-- (3) 주 담당자 여러 명(D-GOV-040 ⑧ — 'PRIMARY 1명 이상', V15 UNIQUE 삭제).
ALTER TABLE business_contact DROP INDEX uk_bcon_current_primary, ALGORITHM = INPLACE, LOCK = NONE;
