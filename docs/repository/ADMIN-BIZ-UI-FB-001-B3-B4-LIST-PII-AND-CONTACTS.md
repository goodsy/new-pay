# ADMIN-BIZ-UI-FB-001 B3·B4 사업자 목록 대표자 원문·목록 조회 감사 / 담당자 구조 명세 (초안 rev 0.3a)

- rev 0.1(2026-11-29): 첫 초안. 질문 Q-UIFB-3·Q-UIFB-4.
- **rev 0.2(2026-11-29)**: 사용자 답 **D-GOV-029**(Q-UIFB-3 상호 조건 유무·글자 수만, Q-UIFB-4 영업 담당자 새 등록 완료부터 필수, Q-UIFB-5 목록 감사에 반환 사업자 키 기록) + rev 0.1 독립 리뷰 CHANGES_REQUESTED(MAJOR 4·MINOR 9·NIT 4) 반영. 대응표 §12. 문서만 — 소스·시험·migration·대장·DECISIONS·questions·tasks 변경 없음, 커밋 없음. 자기 완료 판정 아님.
- **rev 0.3(2026-11-29)**: rev 0.2(커밋 `75c3277`) 재리뷰 — 이전 17건 해소, 새 MAJOR-A·MINOR-A~C·NIT-A~D 반영(대응표 §13). MAJOR-A는 Coordinator 결정(가역 — Demo fixture, D-GOV-023 선례) §4.11. 문서만, 커밋 없음.
- **rev 0.3a(2026-11-29)**: rev 0.3 재리뷰(MAJOR 없음) MINOR-D·MINOR-E·NIT-E 반영(대응표 §14). 문서만, 커밋 없음.
- 기준 revision: `main` `d4ba7ec`(rev 0.1 작성 당시 작업 트리 깨끗함). 아래 file:line은 이 revision 기준이고, 각 배치 S-1에서 다시 확인한다.
- 근거 결정: **D-GOV-028**(Q-UIFB-1·2), **D-GOV-029**(Q-UIFB-3·4·5), D-BIZ-006 ①②, D-PII-001 ②, D-GOV-008 ②④, D-GOV-024 ①②, D-FLOW-003 ⑤·D-FLOW-004 ③(계약 담당자), D-ADMIN-005, D-MOPS-002, D-ADMIN-UI-004 ③. 관련 명세: BUSINESS-PROFILE-001 §5.5·§6.2·§7·§9·C-13, PII-MASKING-POLICY §3 #3, MERCHANT-FLOW-001 §4A.6·FLOW-2d, BIZ-CRIT-APPROVAL-001 §3·§4.1·§9.
- 표기: M/ = `apps/master-api/src/main/kotlin/com/paycore/master/merchant/`, MSQL/ = `apps/master-api/src/main/resources/db/migration/master/`, A/ = `apps/internal-admin/src/main/kotlin/com/paycore/admin/merchantops/`, ASQL/ = `apps/internal-admin/src/main/resources/db/migration/admin/`, F/ = `apps/internal-admin/frontend/src/`. **[사실]** 코드·문서로 확인, **[결정]** 사용자 결정 원문, **[해석]** Coordinator 해석(Reviewer 확인 대상, 대장에서는 '제안' 행), **[구현 관례]** 가역 세부.

---

## 1. 정책 문장

| # | 정책 [결정] | 근거 | 배치 |
|---|---|---|---|
| P-1 | 사업자 **목록에 대표자명 원문**을 표시한다. | D-GOV-028 ① | B3 |
| P-2 | 원문 조회 권한은 **OPERATOR·APPROVER**, 다른 역할은 마스킹을 유지한다. | D-GOV-028 ① | B3 |
| P-3 | **목록 조회 1회마다** 조회자·조건·건수를 감사한다. | D-GOV-028 ① | B3 |
| P-4 | P-1~P-3은 BR-BIZ-040 '목록 감사 없음'과 PII-MASKING-POLICY #3 목록 마스킹을 이 범위(사업자 목록)에서 대체한다. | D-GOV-028 ① | B3 |
| P-4a | 감사 조건 중 상호 접두는 **유무·글자 수만** 기록한다(원문·digest 없음, C-13·BR-BIZ-043 유지). | D-GOV-029 ① | B3 |
| P-4b | 목록 감사 행에 **그 조회가 반환한 사업자 내부 키 목록(쪽당 최대 50)**도 기록한다(원문 PII 없음). | D-GOV-029 ③ | B3 |
| P-5 | 사업자 측 연락 담당자는 **'사업자 담당자' 1명**이다(기존 용어 '등록 담당자' 변경 — D-GOV-008 ④ 대체). | D-GOV-028 ② | B4 |
| P-6 | 사업자마다 내부 **'등록 담당자'**(등록한 운영자, 자동) 1명. | D-GOV-028 ② | B4 |
| P-7 | 사업자마다 내부 **'영업 담당자'**(활성 운영자 중 선택) 1명. | D-GOV-028 ② | B4 |
| P-7a | 영업 담당자는 **새 등록 완료부터 필수** — 이 규칙 적용 뒤 등록 완료(REGISTERED 전이)하는 사업자는 필수, 이미 REGISTERED인 사업자는 미지정 허용(경과 규정). | D-GOV-029 ② | B4 |
| P-8 | 위 내부 담당자는 계약 접수별 **'계약 담당자'와 별개**다. | D-GOV-028 ② | B4 |

함께 유효한 확정 규칙(재질문 대상 아님): BR-BIZ-010(등록 완료 필수 항목, REGISTERED 수정도 필수값을 지우면 거절), BR-BIZ-015(INACTIVE 전이·재활성화 없음), BR-BIZ-041, BR-BIZ-042, **BR-BIZ-043**, BR-BIZ-030·032, BR-BIZ-016, BR-BIZ-378, BR-BIZ-389, BR-BIZ-395, BR-BIZ-284·285·287, D-GOV-024.

---

## 2. 현재 구현 사실

### 2.1 목록 SQL·응답의 대표자 필드 [사실]

| 위치 | 내용 |
|---|---|
| M/`adapter/query/JooqBusinessDirectoryReader.kt:26-27` | KDoc: "대표자는 현재 첫 순서 이름의 SQL 마스킹 … 대표자 원문·연락처·주소·법인등록번호는 SELECT하지 않는다(§9)" |
| 같은 파일 `:49-53` | 상관 하위 질의 `SELECT maskedPersonName(rep.NAME) … effective_to IS NULL ORDER BY display_order LIMIT 1` |
| M/`adapter/query/MasterSqlText.kt:35-40` | `maskedPersonName` = Domain `BusinessPiiMask.name`과 같은 모양(BusinessReaderSpec `apps/master-api/src/test/.../adapter/query/BusinessReaderSpec.kt:149-165`가 대조) |
| M/`application/required/BusinessDirectoryRow.kt:19,26,33` | 필드 `representativeNameMasked`, `toString`에 그대로 |
| M/`application/provided/BusinessProfileQueryUseCase.kt:16-17,84,94,104` | "목록 … 대표자는 마스킹 이름만", 항목 `representativeNameMasked`, `toString`에 그대로 |
| M/`adapter/web/admin/BusinessProfileJson.kt:16-27` | 목록 JSON 키 `representativeNameMasked`, 골든 `business-profile-response-shapes-v2`(`BusinessProfileShapeGoldenSpec.kt:22,31`), 키 집합 `BusinessProfileApiSpec.kt:600` |
| A/`adapter/integration/MasterResponseShape.kt:305-319` | ADMIN `BUSINESS_LIST` 정확 키 12개, `"representativeNameMasked" to opt(PERSON_NAME)`(`PERSON_NAME = plain(50)` — `:275`). **MASTER와 같은 배포 단위**(`:306-307`) |
| F/`api/adminApi.ts:581-596`, F/`screens/BusinessesScreen.tsx:772` | 화면 필드·표 칸 `representativeSummary(item.representativeNameMasked, …)` |

### 2.2 ADMIN 목록 조회 흐름·권한·감사 [사실]

| 위치 | 내용 |
|---|---|
| A/`adapter/web/BusinessQueryController.kt:22,31-36,80` | `POST /api/businesses/searches`, 해석 실패면 `rejectMalformedSearch`, 응답 `no-store` |
| A/`application/BusinessQueryService.kt:29,58-63` | 목록 = 앞단+VIEW(아니면 **감사 없이** 403) → 형식 → 조회 창 → MASTER(TX 밖) → 반환, **감사 없음** |
| 같은 파일 `:68-85` | 상세 = 역할 부족·창 초과·OK·NOT_FOUND·UNAVAILABLE 감사, 감사 실패면 `AuditUnavailable`(결과 미반환) — B3 선례 |
| 같은 파일 `:87-97` | 이력 = MASTER 문서를 **그대로** 돌려준다(가공 없음) |
| 같은 파일 `:103-122` | 상세의 '계약 진행' 섹션: 표시명 조회·재구성 예외를 `runCatching`으로 섹션만 실패시킨다(상세 감사 행이 빠지지 않게) |
| A/`application/BusinessPermissions.kt:5-6,10,28` | 상수 분리 원칙, `VIEW = {OPERATOR, APPROVER}`, `FRONT = {VIEWER, OPERATOR, APPROVER, SECURITY_ADMIN}` |
| A/`application/BusinessAudit.kt:14-45` | 감사 1행 = ADMIN 로컬 TX 하나, detail 고정 `key=value`(값 문자 `[A-Za-z0-9_:.,*-]`) — 상호·이름·번호 평문 금지(C-13), targetRef `biz_…`/null, 실패 = false |
| A/`../audit/application/provided/AdminAuditRecorder.kt:9-17` | `record(record: AuditRecord): Unit` — 감사 모듈 소유, 행 ID를 돌려주지 않는다 |
| ASQL/`V1__admin_core.sql:140-163` | `admin_audit_event` append-only(runtime SELECT·INSERT), `event_id BIGINT AUTO_INCREMENT`, `detail VARCHAR(500)`. ADMIN 스키마 마지막 V17, 권한 마지막 `runtime-privilege/admin/V18__…` → 다음 **V19(스키마)·V20(권한)** |
| A/`application/BusinessReadWindow.kt:7-21`, `apps/internal-admin/src/main/resources/application.yml:165` | 사업자 조회 창 actor별 분당 30(Demo — 운영값 아님), 목록·상세·이력·번호 조회 공유, 인스턴스 메모리(L-9) |

→ [사실] 목록을 부를 수 있는 역할은 이미 OPERATOR·APPROVER뿐이다. P-2 "다른 역할 마스킹"은 지금 도달하는 응답이 없는 분기이며, VIEW가 넓어질 때의 기본값 규칙이다.

### 2.3 화면의 목록 읽기 단위 [사실]

- F/`screens/BusinessesScreen.tsx:193-196` 첫 진입 자동 첫 쪽, `:176-191` 검색·'더 보기'(append `after`), `:198-229` 저장 뒤 다시 읽기 `reloadList` = 첫 쪽부터 전에 읽은 쪽 수까지 쪽마다 API 1회(`:201` 주석 "감사 단위는 B3가 정한다"), `:152-165` 목록은 App 메모리(URL·저장소 아님 — 상세에서 돌아와 다시 그릴 때 서버 호출 없음).
- `searchBusinesses` 호출자는 `BusinessesScreen.tsx:180,212`뿐(grep).

### 2.4 사업자 측 담당자(현재 '등록 담당자') [사실]

| 위치 | 내용 |
|---|---|
| MSQL/`V15__business_profile.sql:143-174` | `business_contact`(이름·이메일·전화 NOT NULL, `is_primary`, `display_order` 1~5, 기간 행, 현재 순서 UNIQUE·현재 기본 UNIQUE, `contact_role IN ('REGISTRATION')`) |
| M/`domain/BusinessContact.kt:3-4`, M/`domain/BusinessProfileRules.kt:13,61-64,78-83` | `MAX_CONTACTS = 5`, 기본 2명 `PRIMARY_MULTIPLE`, REGISTERED 1명 이상 + 기본 1명 |
| M/`domain/BusinessProfileChange.kt:104-109` | 담당자 변경 = 일반정보, 이력 값 마스킹 + `primary`·`order` |
| M/`domain/Business.kt:145-157` | 승인 제안 실행: digest·요청자 대조 → 활성·INACTIVE → **`requireVersion(proposal.baseVersion)`(:150)** → 재계산 요약 대조(`check`, :153) → 인원 판정 → **`BusinessProfileRules.require`(:157 — 현재 규칙으로 제안 원문 재검사)** |
| M/`application/BusinessCriticalChangeService.kt:111-131` | `integrityGuarded`: `IllegalStateException`·`IllegalArgumentException`(규칙 위반 포함)은 **업무 거절이 아니라 무결성 결함** — WARN·지표 `integrity_defect` 후 rollback, ADMIN은 503을 결과 불명(EXECUTION_UNKNOWN)으로 받아 기한 뒤 `APPROVAL_EXPIRED`로 닫힌다 |
| A/`application/BusinessProfileInputRules.kt:42,164`, A/`adapter/web/BusinessProfileBodyParser.kt:44,85` | ADMIN 복제 규칙·본문 해석 상한 `MAX_CONTACTS = 5` |
| A/`adapter/integration/MasterResponseShape.kt:353,363,555` | 상세 `contacts` max 5, 이력 행 모양, 제안 원문 `contacts` max 5 |
| 화면 문구 | F/`screens/BusinessProfileFormScreen.tsx:149,471,647-664,670,711`(상한·안내·칸 이름·추가 버튼·섹션 제목 '등록 담당자'), F/`lib/businessProfile.ts:39,352-357`(이력 항목 이름·오류 문구 '등록 담당자 5'·'기본 등록 담당자'), F/`screens/BusinessesScreen.tsx:890-892`(상세 '등록 담당자 n (기본 등록 담당자)'), F/`components/BusinessCriticalChangeApproval.tsx:51,71`(승인 화면 항목 이름) |
| `docs/rules/BIZ.md:20,56` | 용어 '등록 담당자'(D-GOV-008 ④), BR-BIZ-010 "등록 담당자 1명 이상" |

### 2.5 내부 담당자 재료 [사실]

| 위치 | 내용 |
|---|---|
| MSQL/`V1__master_core.sql:26`, M/`adapter/persistence/JpaBusinessEntity.kt:44-45` | `business.created_by NOT NULL`, JPA `updatable = false` |
| M/`application/BusinessProfileService.kt:63-81` | 생성 명령이 `command.request.actor`를 `createdBy`로. **DRAFT·REGISTERED 두 상태로 생성 가능**(`createDraft`·`createRegistered`) — 생성 자체가 등록 완료일 수 있다 |
| M/`adapter/web/admin/BusinessProfileRequestParser.kt:79` | ADMIN 행위자 `admin:` 접두(정규형 `admin:adm_<ULID>`) |
| `DemoMerchantSeedValues.kt:47`, MSQL/`V19__contract_intake.sql:13,90` | `system:demo-seed`, 이관 행위자 `system:migration` |
| M/`domain/ActorRef.kt:3-6` | 행위자 참조는 "기록만"(통제 근거 아님) |
| M/`adapter/web/admin/BusinessProfileJson.kt:37-58` | 상세 응답에 `createdBy` 없음 |
| 계약 담당자 | MSQL/`V19__contract_intake.sql:26,43`, A/`application/ContractManagerQueryService.kt:13-52`(후보 = 활성 OPERATOR 표시명, 상한 100), A/`adapter/web/ContractManagerReferences.kt:13-60`(불투명 참조, **세션 속성 하나에 대응표 하나 — 새 목록이 옛 참조를 무효화**, TTL 30분), A/`application/BusinessContractProgress.kt:12,26-27,54,78-79`(표시명 변환, 비활성도 표시, `system:demo-seed` → "Demo seed") |
| **이력 화면의 계정 키** | 이력 응답은 가공 없이 전달(`BusinessQueryService.kt:87-97`)되고 화면이 `actorRef`(`admin:adm_…`)를 **그대로 표시**(F/`screens/BusinessesScreen.tsx:948`)하며 근거 열람 권한 판정에도 쓴다(`:638`). → **[사실] 현재도 이력 화면에는 계정 키가 보인다.** D-GOV-024 ①의 "계정 키를 브라우저에 보내지 않음"은 계약 담당자 **선택**(후보·지정 명령) 경로의 결정이다 |
| ADMIN 이력 모양 | A/`adapter/integration/MasterResponseShape.kt:356-400`: 값 변경 필드는 **고정 목록 `HISTORY_VALUE_FIELDS`(:365-368)**, 행 변경 필드는 `HISTORY_ROWS`(:357-364) — 목록 밖 field는 해석 불가(503). `changeType`은 `CODE`, `actorRef`는 `ACTOR`(`:104` `^[A-Za-z0-9._:@-]{1,64}$` — `system:migration` 통과), 행 상한 `ROWS = 20`(:286) |
| JPA 관례 | M/`adapter/persistence/JpaBusinessRepository.kt:22-35`(하위 행 연관 매핑 없음, **종료 UPDATE → 명시 flush → 새 행 persist** 고정 순서, Root 불변이면 `PESSIMISTIC_FORCE_INCREMENT`), M/`adapter/persistence/JpaContractIntakeEntity.kt:15-24`(**사업자 행 `PESSIMISTIC_WRITE` — version 증가 없음**, 리뷰 m-4) |
| Outbox | 사업자 명령은 `AdminCommandExecutor.record`로 이력 + Outbox 같은 TX(`AdminCommandExecutor.kt:387-413`). MASTER Outbox relay는 권리 Snapshot 전용(`adapter/persistence/JpaEntitlementRelayStore.kt`), PAYMENT·FINANCIAL에 사업자 이벤트 소비 코드 없음(grep `BusinessProfileUpdated`·`BusinessRegistered` — ADMIN 이력 모양 외 0건) |
| migration | MASTER 스키마 마지막 V26, 권한 V27 → 다음 V28~. 복구 스크립트 선례 `db/recovery/master/{business-profile-v15,contract-intake-v19,business-contract-v21}-{precheck,inspect,revert}.sql`. ALTER `ALGORITHM = COPY` 명시 선례 MSQL/`V21__business_contract.sql:10,34` |

---

## 3. 설계 — B3 목록 대표자 원문 + 목록 조회 감사

### 3.1 원문을 어디서 푸는가 [해석]

| 안 | 내용 | 판단 |
|---|---|---|
| **(A)** | MASTER 목록 응답이 대표자 원문을 ADMIN에 주고, ADMIN이 조회자 역할로 화면 응답을 만든다 | **채택**. 상세(BR-BIZ-042)와 같은 구조. MASTER는 ADMIN 역할을 검증할 수 없다(D-ADMIN-005) |
| (B) | ADMIN이 "원문 필요"를 주장하고 MASTER가 그때만 원문 | 비채택 — 검증 못 하는 주장 |
| (C) | 원문·마스킹 두 필드 | 비채택 — 관리 지점만 늘어남 |

### 3.2 역할

- 원문 역할 = 새 상수 `BusinessPermissions.LIST_REPRESENTATIVE_RAW = {OPERATOR, APPROVER}` [구현 관례 — VIEW와 같은 집합이지만 공유하지 않음, `BusinessPermissions.kt:5-6`].
- 그 밖 역할 = ADMIN이 `BusinessPiiMask.name`과 같은 규칙으로 마스킹. 순수 함수 `BusinessListProjection.project(roles, item)`로 단위 시험(T3-04). UNMASK 권한은 관여하지 않는다(BR-BIZ-297 KYC 전용) [해석].

### 3.3 필드·모양·배포 [구현 관례]

| 경계 | 지금 | B3 뒤 |
|---|---|---|
| MASTER SQL | `maskedPersonName(rep.NAME)` | `rep.NAME`(원문), KDoc §9 문장 갱신 |
| MASTER Row·Item | `representativeNameMasked` | `representativeName`, **`toString` 마스킹**(BR-BIZ-043) |
| MASTER JSON | `representativeNameMasked` | `representativeName`, 골든 **v3**(v2 파일 보존). B4 상세·이력 추가분도 같은 v3에 묶는다(§7 — B3 먼저 v3 생성, B4가 v3 갱신) |
| ADMIN 모양 `BUSINESS_LIST` | `"representativeNameMasked" to opt(PERSON_NAME)` | `"representativeName" to opt(PERSON_NAME)`(정확 키 집합 유지) |
| ADMIN → 화면 | MASTER 문서 그대로 | 항목마다 `representativeName` + `representativeNameView: "RAW" \| "MASKED"` |
| 화면 | `representativeNameMasked` | `representativeName` + view, 문구 그대로("홍길동 외 N명") |

배포: MASTER·ADMIN(화면 번들 포함) **같은 배포 단위**, 과도기 모양 없음(`MasterResponseShape.kt:306-307`). `no-store` 유지, 목록은 App 메모리에만.

### 3.4 감사 기록 — ADMIN, ADMIN DB, MASTER 호출 뒤·반환 전

- 소유 ADMIN, 테이블 `admin_audit_event` + 자식 표 §3.5a. MASTER는 조회를 기록하지 않는다.
- 순서 = 앞단 → 역할 → 형식 → 조회 창 → MASTER(**DB TX 밖**) → **감사(ADMIN 로컬 TX 하나 — 감사 행 + 반환 키 행)** → 반환.
- action `BUSINESS_LIST_VIEWED` [구현 관례], targetRef null.

| 경우 | 응답 | 감사 |
|---|---|---|
| 세션 없음·비활성·앞단 역할 없음 | 403 | 없음(앞단 규칙) |
| 앞단 통과·VIEW 밖 | 403 | `FORBIDDEN` 1행(해석 실패 본문이면 detail `body=MALFORMED`) |
| 형식 위반(VIEW 역할) | 400 | 없음(상세 선례) |
| 조회 창 초과 | 429 | `RATE_LIMITED` 1행 + 지표 |
| MASTER 성공 | 200 | `OK` 1행 + 반환 키 행 |
| MASTER 실패·모양 위반 | 503 `MASTER_UNAVAILABLE` | `UNAVAILABLE` 1행 |
| 감사(행 또는 키 행) 쓰기 실패 | **503 `AUDIT_UNAVAILABLE`, 결과 미반환** | 같은 TX라 둘 다 없음 |

[해석] 상세 선례 그대로(BR-BIZ-040 "감사 실패 시 결과 미반환"). 응답 유실은 과기록 쪽으로만 어긋난다.

### 3.5 감사 detail(조건·건수) [결정 P-4a + 구현 관례]

고정 `key=value`, `;` 구분(B3 구현 때 정정 — 기존 `AdminAuditEvent.DETAIL` 문법, `,`는 값 문자), 값 문자 `[A-Za-z0-9_:.,*-]`, 최대 500자:

| key | 값 |
|---|---|
| `name` | `N` 또는 `Y` — **D-GOV-029 ①**, `Y`면 `nameLen=<code point 수>` |
| `type` / `status` | 열거 값 또는 `-` |
| `from` / `to` | `yyyy-MM-dd` 또는 `-` |
| `after` | `biz_<ULID>` 또는 `-` |
| `limit` | 1..50 |
| `count` | 반환 항목 수(`OK` 외 0) |
| `more` | `Y`/`N` |

예: `name=Y;nameLen=2;type=-;status=REGISTERED;from=-;to=-;after=-;limit=20;count=20;more=Y`(구분자 `;` — 기존 `AdminAuditEvent.DETAIL` 문법 `key=value(;key=value)*`, B3 구현 때 정정). 대표자 이름·번호·상호 원문 없음.

### 3.5a 반환 사업자 키 기록 [결정 P-4b + 해석]

- [해석] detail(500자)에 키 50개(각 30자)를 넣을 수 없으므로 **ADMIN 새 자식 표** `admin_audit_business_list_item`(ASQL V19):
  `event_id BIGINT NOT NULL`(FK `admin_audit_event.event_id`), `ordinal SMALLINT NOT NULL`(1..50, 응답 순서), `business_id VARCHAR(30) NOT NULL`(CHECK `^biz_[0-9A-HJKMNP-TV-Z]{26}$`), PK (event_id, ordinal), INDEX (business_id, event_id)("이 사업자 대표자 원문을 누가 봤나" 조회용). 원문 PII·상호 없음.
- 권한(ASQL runtime V20): SELECT·INSERT만(감사와 같이 append-only — UPDATE·DELETE 없음).
- 쓰기: 감사 모듈 안에서 감사 행 INSERT → 생성된 `event_id`로 키 행 일괄 INSERT, **같은 ADMIN 로컬 TX**. `AuditRecord`에 선택 필드 `businessListTargets: List<String>`(최대 50, 형식 위반이면 쓰지 않고 실패 — fail-closed)를 더한다 [구현 관례 — 감사 모듈 소유 표를 다른 모듈이 직접 쓰지 않게]. `OK`에만 키 행, 0건이면 키 행 없음(`count=0`).
- 이 표는 사업자 목록 감사 전용이다(다른 action의 대상 표기 확장 아님) [구현 관례].
- FK 메모(NIT-D): `event_id` FK는 감사 행보다 키 행이 먼저 지워지지 않게 하지만, 앞으로 보관·파기(BR-BIZ-024 — 지금은 파기 기능 없음)를 만들 때는 키 행 → 감사 행 순서로 지우는 절차가 필요하다(그때 명세에서 정함). 키 행을 읽는 Reader·화면은 이 범위에 없다(§11) — 조사는 DB 조회로만 한다.

### 3.6 감사 단위 — '더 보기'·다시 읽기 [해석]

- **ADMIN 목록 API 호출 1회 = 감사 1행(+ 그 쪽의 키 행)**. 첫 진입·검색·'더 보기' 각 1행, 다시 읽기 N쪽 = N행(화면이 보내는 표시는 신뢰하지 않음). 상세에서 돌아와 메모리 목록을 다시 그리는 것은 서버 호출이 없어 감사 없음.
- `BusinessesScreen.tsx:201` 주석을 이 결정으로 바꾼다.

### 3.7 조회 창·대량 수집 위험 [구현 관례 + 해석]

- 공유 창 30/분(Demo)은 그대로다. 다시 읽기 N쪽 = N회 소모, 429면 기존 stale 처리(`BusinessesScreen.tsx:221-224`).
- **위험(MINOR-1)**: 원문 목록은 쪽당 50명, 창 한도 안에서 분당 최대 30쪽 = **1,500명/분/운영자**의 대표자 원문을 모을 수 있다. 상세(1건/호출)와 달리 목록 원문은 대량 수집 경로다.
  - 지표: `paycore.admin.ops.business_list_raw_names_returned`(카운터, 반환한 원문 대표자 수, label 없음 — actor label은 cardinality 때문에 두지 않는다). 운영자별 집계는 감사 자식 표(`event_id`→`actor_id`) 조회로 한다.
  - LIVE Gate 항목: ① 목록 전용 한도(운영자별 시간당 원문 반환 수 상한 — 값 미정, 운영값) ② 경보 규칙(카운터 증가율·운영자별 감사 집계 임계) ③ 인스턴스 간 공유 창(L-9). Demo에는 값을 정하지 않는다(운영값 아님).
- Redis 등 공유 저장소를 도입해도 감사 fail-closed·원문 추적(키 행)을 대신하지 않는다.

### 3.8 로그·지표 [결정 BR-BIZ-043]

원문 대표자 이름은 로그·예외 메시지·지표·`toString`에 남기지 않는다. 시험 T3-09(canary).

---

## 4. 설계 — B4 담당자 구조

### 4.1 용어

| 용어(화면) | 뜻 | 개수 | 저장 |
|---|---|---|---|
| **사업자 담당자** | 사업자 측에서 PayCore와 연락하는 사람(옛 '등록 담당자'·'기본 등록 담당자') [결정] | 1명 [결정]; REGISTERED는 정확히 1·DRAFT 0~1 [해석] | 기존 `business_contact` |
| **등록 담당자** | 그 사업자를 등록한 운영자, 자동 [결정] | 1 | 기존 `business.created_by` |
| **영업 담당자** | 활성 운영자 중 선택 [결정]. '활성 운영자' = ADMIN 계정 ACTIVE + OPERATOR 역할 [해석 — BR-BIZ-285 선례] | 0~1, 새 등록 완료부터 필수 [결정 D-GOV-029 ②] | 새 표 `business_sales_manager` |
| 계약 담당자(기존) | 계약 접수 건 담당 운영자 | 접수 건마다 1 | `contract_intake.contract_manager`(변경 없음) |

- **용어 반전 주의 [해석]**: '등록 담당자'가 사업자 측 → 내부 운영자로 바뀐다. 같은 배포에서 §2.4 '화면 문구'의 모든 위치(`BusinessProfileFormScreen.tsx:149,471,647-664,670,711`, `lib/businessProfile.ts:39,352-357`, `BusinessesScreen.tsx:890-892`, `BusinessCriticalChangeApproval.tsx:51,71`), 대장 용어, V15 주석, `BusinessContact` KDoc, 이력 항목 이름을 함께 바꾼다(T4-13이 화면 전체에서 옛 문구 '등록 담당자 n'·'기본 등록 담당자' 0건을 단언). DB 코드 값 `contact_role='REGISTRATION'`은 유지하고 주석만 바꾼다 [구현 관례].

### 4.2 사업자 담당자 1명 [해석 + 구현 관례]

- Domain `BusinessProfileRules.MAX_CONTACTS = 1`, 담당자 1명이면 `primary = true` 필수(아니면 `contacts PRIMARY_REQUIRED`, 상태 무관), REGISTERED 0명 `REQUIRED`. 배열 키 `contacts`·`primary`는 호환을 위해 유지, 화면은 항상 `primary: true`.
- 상한 1로 바꾸는 곳: MASTER Domain·parser 구조 상한(C-19), ADMIN `BusinessProfileInputRules.kt:42`·**`BusinessProfileBodyParser.kt:44`**, 상세 모양 `contacts` max 1(`MasterResponseShape.kt:353`), 화면. **제안 원문 모양(`:555`)·이력 행 모양(`:363`)은 max 5 유지**(옛 제안·이력 열람).
- DB 이중 방어: `business_contact`에 생성 열 `current_business_key = IF(effective_to IS NULL, business_id, NULL)` STORED + UNIQUE(§4.4 데이터 정리 뒤 V29). `ck_bcon_order`(1~5)는 과거 종료 행 때문에 좁히지 않는다.
- 중요정보 여부: **일반정보 유지 [해석]**(BR-BIZ-016 범위 불변, `BusinessProfileChange.kt:104-109`). 가맹점용 채널(알림·계정 복구)에 쓰이게 되면 그 채널 명세에서 다시 판정한다.

### 4.3 등록 담당자 [해석 + 구현 관례]

- 값 = `business.created_by`, 새 저장·변경 명령 없음.
- MASTER 상세 응답 `business.registeredBy`(원 참조) 추가. ADMIN이 화면 응답을 만들 때 원 참조를 지우고 `registrant`로 바꾼다 [구현 관례]:

| 저장 값 | 화면 `registrant` |
|---|---|
| `admin:adm_<ULID>`, 계정 있음 | `{kind:"ADMIN", name, active, operator}`(`active` = 계정 ACTIVE, `operator` = 현재 OPERATOR 역할 보유) |
| `admin:adm_<ULID>`, 계정 없음 / 조회 실패 | `{kind:"UNKNOWN", name:null}` |
| `system:demo-seed` | `{kind:"DEMO_SEED"}` |
| 그 밖 `system:*` | `{kind:"SYSTEM"}` |
| 그 밖(옛 형식) | `{kind:"UNKNOWN"}` |

- **사실 정정(MAJOR-2)**: 계정 키 비노출은 이 새 필드의 [구현 관례]다. 현재 이력 화면은 `actorRef`의 계정 키를 그대로 보여 주며(`BusinessesScreen.tsx:948`, 근거 권한 판정 `:638`), 이 명세는 그 기존 동작을 바꾸지 않는다(후속 후보 §11).
- 표시명 조회는 `withContractProgress`처럼 `runCatching` — 실패하면 `UNKNOWN`으로 닫고 상세 자체와 상세 열람 감사는 그대로 진행한다(`BusinessQueryService.kt:103-113` 선례).
- '등록 담당자'는 등록 사실의 기록이다 — 계정이 비활성이어도 바꾸지 않고, 통제 근거로 쓰지 않는다(`ActorRef.kt:3-6`).

### 4.4 기존 1~5명 데이터 이전과 승인 대기 제안 무효화 [해석]

**이전 대상과 처리**

| 사업자 | 처리 |
|---|---|
| 현재 담당자 0명 | 담당자 변경 없음 |
| 현재 1명·`primary=1`·`display_order=1` | **그 행을 그대로 둔다(NIT-2)** |
| 현재 2명 이상, 또는 1명인데 기본 아님·순서 ≠ 1 | 남길 사람 = 현재 기본, 없으면 순서가 가장 앞선 행. **남길 사람이 이미 기본·순서 1이면 그 행은 유지하고 나머지만 종료**, 아니면 현재 행 모두 종료 + 남길 사람으로 새 행(`primary=1`, `display_order=1`, `created_by='system:migration'`) |

**승인 대기 제안(MAJOR-1)** — 위 표에서 담당자가 바뀌지 않는 사업자라도, **현재 version을 base로 하는 제안**(실행된 제안은 version이 +1 되어 base < version이므로 미실행 건만 해당)의 원문이 새 규칙을 어기면(`JSON_LENGTH(content->'$.contacts') > 1` 또는 `primary=false` 담당자 포함) 실행 때 `Business.kt:157` 규칙 재검사가 `IllegalArgumentException` → `integrityGuarded`(`BusinessCriticalChangeService.kt:116-131`)의 **무결성 결함 503**이 된다(업무 거절 아님 — 기한까지 결과 불명).

| 안 | 내용 | 판단 |
|---|---|---|
| **(가)** | V28이 그런 사업자도 `version + 1` + 이력 행을 남긴다 → ADMIN A 단계가 version 변경을 보고 `INVALIDATED(TARGET_CHANGED)`로 닫고(BR-BIZ-378), MASTER에 가도 `requireVersion`(:150)이 :157보다 먼저 `BUSINESS_VERSION_CONFLICT` 업무 거절 | **채택 [해석]**. 기존 경로·기존 거절 코드로 닫힌다. 새 코드·새 ADMIN 매핑이 없다 |
| (나) | 실행 시 새 업무 거절 코드(`PROPOSAL_RULE_OUTDATED`)로 바꿈 | 비채택 — 실행 경로·ADMIN 결정 매핑·화면 문구 추가, 배포 뒤 새 제안은 어차피 parser가 막아 쓸모가 일회성 |

→ **version + 1 대상 = (담당자 변경 대상) ∪ (현재 version base 제안 중 원문이 새 규칙 위반인 사업자)**. 뒤쪽만 해당하는 사업자의 이력 행은 `changes: []`(빈 목록 — 모양 허용 `MasterResponseShape.kt:391`)로 남긴다.

**V28(데이터 DML 전용 — 한 TX) [구현 관례]**

- DDL이 섞이면 MySQL 암묵 commit으로 원자성이 깨지므로 **V28은 DML만** 두고(InnoDB DML은 Flyway가 한 TX로 실행 — 실패하면 전부 rollback), DDL은 V29로 분리한다.
- 문장 순서: (0) `SET @now = NOW(3)` → (1) 대상 집합은 **각 문장 안의 CTE(`WITH …`)/파생 표**로 계산한다 — 남길 행·종료 행·제안 위반 여부(NIT-C: `CREATE TEMPORARY TABLE`은 GTID 일관성 모드·binlog 형식에 따라 거부·복제 위험이 있어 쓰지 않는다). 앞 문장이 바꾼 상태로 뒤 문장 대상을 다시 찾되 **`@now` 시각으로 찾지 않는다**(MINOR-D — `effective_to = GREATEST(effective_from, @now)`라 `@now`와 다를 수 있다): 종료 UPDATE 전에 이력 INSERT, (4)·(5)의 대상은 아래 정의 [구현 관례 — S4-1에서 SQL 확정] → (2) `master_change_history` INSERT(종료 전 현재 행 값으로 마스킹 detail 생성) → (3) 종료 UPDATE(`effective_to = GREATEST(effective_from, @now)`, `ended_by='system:migration'`) → (4) 새 행 INSERT → (5) `business` UPDATE `version = version + 1`, `updated_at = GREATEST(updated_at, @now)`(단조), `updated_by = 'system:migration'`.
  - **(4) 대상(MINOR-D)** = `ended_by = 'system:migration'`인 종료 행이 있고 **현재 행이 0개**인 사업자. 남길 사람 = 그 migration 종료 행들 중 기본(`is_primary = 1`), 없으면 `display_order`가 가장 작은 행. → NIT-2 유지 경우(순서 1 기본 행이 현재로 남음)는 현재 행이 1개라 대상이 아니다(UNIQUE 1062 없음). `effective_from > @now`(미래 시각으로 기록된 행)여도 종료 판정이 `ended_by`로 되므로 새 행이 빠져 담당자 0명으로 commit되는 일이 없다.
  - **(5) 대상(MINOR-D)** = (2)에서 이력 행을 쓴 사업자 — `master_change_history.request_record_id = CONCAT('migration:V28:', business_id)`로 찾는다(담당자 이전 대상 ∪ 제안 위반 대상과 정확히 같은 집합).
- 이력 행 값:

| 열 | 값 |
|---|---|
| `request_record_id`(NOT NULL, `V1:256` — 형식 CHECK 없음) | `migration:V28:<business_id>`(44자 — 14 + 30, VARCHAR(64) 안) — 실제 `admin_request` 행 없음(이력 Reader는 이 열로 JOIN하지 않음 — S4-1 확인) |
| `operation` | `MigrateBusinessContacts` |
| `aggregate_type` / `aggregate_id` | `Business` / `<business_id>` |
| `change_type` | `BusinessContactsConsolidated`(PascalCase — `BusinessProfileUpdated` 관례, NIT-1) |
| `actor_ref` | `system:migration` |
| `occurred_at` | `@now` |
| `detail` | `{"businessId","registrationStatus","version":<올린 뒤 값>,"reason":null,"changes":[{"field":"contacts","ended":[…],"added":[…]}]}` — 행 = `{name,email,phoneNumber,primary,order}` **마스킹 값**(ADMIN `HISTORY_ROWS["contacts"]` `:363`·`ROWS=20` 통과). 남길 행을 유지한 경우 `added` 빈 목록, 제안 무효화만이면 `changes: []` |

- SQL 마스킹은 `BusinessPiiMask.name/email/phone`(`domain/BusinessPiiMask.kt:9,17,24`)과 같은 결과여야 한다 — 대조 시험 T4-03.
- **Outbox 없음(의도)**: 사업자 명령은 보통 Outbox도 쓰지만(`AdminCommandExecutor.kt:401`), 사업자 이벤트 소비자가 없고(§2.5 grep) relay는 권리 Snapshot 전용이다. migration 이력에는 Outbox를 쓰지 않는다 — S4-1에서 소비자 0건을 다시 grep으로 확인하고 결과를 기록.
- 종료 행은 지우지 않는다(BR-BIZ-024 보관). 효과: 그 사업자의 열린 수정 화면은 `BUSINESS_VERSION_CONFLICT`, '수정일' 열이 이전 시각으로 바뀐다.

### 4.5 영업 담당자

**저장 모델 [해석]**

| 안 | 판단 |
|---|---|
| (a) `business.sales_manager` 열 | 비채택 — 사업자 version이 바뀌어 승인 대기 제안 무효(BR-BIZ-378)·동시 수정 충돌 |
| **(b)** 새 기간 행 표 `business_sales_manager` | **채택** |

V29(DDL): `business_sales_manager` — `business_id`, `assignment_seq INT`(사업자 안 1부터), `manager_ref VARCHAR(64)`(CHECK `^(admin:adm_[0-9A-HJKMNP-TV-Z]{26}|system:demo-seed)$` — `system:demo-seed`는 §4.11 Demo seed 경로만), `effective_from`, `effective_to NULL`, `assigned_by`, `ended_by NULL`, `ck ((effective_to IS NULL) = (ended_by IS NULL))`, 생성 열 `current_key = IF(effective_to IS NULL, business_id, NULL)` UNIQUE, PK (business_id, assignment_seq), FK business. 해제는 현재 행 종료만(빈 배정 행 없음).

추가로 V29에 `business.sales_manager_required TINYINT(1) NOT NULL DEFAULT 0`(기존 행 0 = 경과 규정) — §4.6.

**명령 `AssignBusinessSalesManager` [구현 관례: 이름]**

- 입력: `businessId`, `manager`(`admin:adm_<ULID>` 또는 null = 해제), **`expectedCurrent` = 그 사업자의 최신 `assignment_seq`(종료 행 포함 최댓값, 없으면 0) — MINOR-3**, 공통 '사유 및 비고'(선택, BR-BIZ-304·305), 공통 멱등키·행위자·상관 ID.
- TX: 사업자 행 **`PESSIMISTIC_WRITE`(version 증가 없음 — `JpaContractIntakeEntity.kt:21` 선례)** → 판정 → 현재 행 종료 UPDATE → **명시 flush** → 새 행 persist(`JpaBusinessRepository.kt:29-31` 선례 — 같은 TX에서 INSERT가 먼저 나가 `current_key` UNIQUE 1062가 나지 않게) → `admin_request`·이력(`BusinessSalesManagerAssigned`) 같은 TX. **Outbox 없음**(권리·Snapshot·정산 무효과, BR-BIZ-021 성격 — 이력 전용 executor 모드 `AdminCommandExecutor.recordHistory` `:424-426`).
- 거절 코드(MINOR-9 — 모두 `admin_request` REJECTED 저장·같은 키 재생):

| 순서 | 조건 | 코드 |
|---|---|---|
| 1 | 사업자 없음 | `BUSINESS_NOT_FOUND` |
| 2 | 생명주기 종료 | `BUSINESS_NOT_ACTIVE` |
| 3 | 사용중지 | `BUSINESS_INACTIVE`(BR-BIZ-311 선례) |
| 4 | `expectedCurrent` ≠ 최신 seq | `BUSINESS_SALES_MANAGER_CHANGED` |
| 5 | 지정 대상 = 현재 담당자(또는 해제인데 현재 없음) | `BUSINESS_SALES_MANAGER_UNCHANGED` |
| 6 | 해제인데 `sales_manager_required = 1` | `BUSINESS_SALES_MANAGER_REQUIRED` |

  형식 위반(참조 형식·사유 문자)은 parser 400(저장 없음). ADMIN 쪽 거절: 참조 풀기 실패·비활성·OPERATOR 아님 → 400 `fieldErrors salesManager NOT_ALLOWED`(MASTER 미호출), OPERATOR 아닌 요청자 403, 같은 키 다른 내용 409. ADMIN 명령 응답 모양: 기존 사업자 명령 결과 모양(Decided SUCCEEDED/REJECTED + code)에 위 MASTER 코드 3개를 추가(`MasterResponseShape`·ADMIN 응답 골든·화면 문구). **NIT-E**: `BUSINESS_SALES_MANAGER_REQUIRED`·`BUSINESS_SALES_MANAGER_CHANGED`는 **사업자 생성·등록 완료 명령의 ADMIN 거절 코드 집합에도** 추가한다(§4.6 — 없으면 ADMIN이 모르는 거절을 결과 불명으로 처리한다).
- 승인 대기 중 허용: **[해석]** 사업자 정보 변경이 아니라 내부 배정이고 version을 바꾸지 않아 제안 원문과 겹치지 않는다(BR-BIZ-389 '다른 수정 차단'의 대상이 아니라고 읽음 — Reviewer 확인 대상).
- MASTER는 ADMIN 계정 상태를 모른다 — 형식만 검사, 활성 OPERATOR 판정은 ADMIN이 명령 직전에 한다(D-GOV-024 ②).

**ADMIN**

- 권한 `BusinessPermissions.SALES_MANAGER = {OPERATOR}` [구현 관례].
- 후보 = `ActiveOperatorQuery` 재사용, 참조 = D-GOV-024 방식 불투명 참조, **계약 담당자와 다른 세션 속성** [구현 관례](`ContractManagerReferences.kt:19` — 새 목록이 대응표를 바꾸므로 같은 화면의 두 후보 목록이 서로를 무효화하지 않게. 속성 이름을 받는 공용 컴포넌트로 일반화).
- 명령 시: 참조 풀기 → 계정 ACTIVE + OPERATOR 재검사 → MASTER(DB TX 밖) → 기존 사업자 명령 감사·결과 불명 처리(응답 유실·timeout = 결과 불명, 같은 멱등키 재전송으로 수렴 — T4-15).

### 4.6 새 등록 완료부터 필수(D-GOV-029 ②) — 경과 규정의 정밀 정의 [결정 + 해석]

| 항목 | 정의 |
|---|---|
| 적용 시점 | **배포(V29 적용) 뒤 MASTER가 판정하는 REGISTERED 전이**: ① `completeRegistration`(DRAFT → REGISTERED) ② **REGISTERED로 생성**(`createRegistered` — 생성 자체가 등록 완료, `BusinessProfileService.kt:71-73`) [해석: 생성 경로도 '등록 완료'에 포함 — D-GOV-029 ② "REGISTERED 전이"] |
| 판정 | 전이 TX(사업자 행 잠금 아래): ① 명령에 `salesManager`가 없고 현재 배정도 없으면 거절 `BUSINESS_SALES_MANAGER_REQUIRED`(path `salesManager`) ② 명령에 있고 현재 배정이 없으면 같은 TX에서 배정 행 + 이력 `BusinessSalesManagerAssigned` ③ 명령에 있고 현재 배정이 있으면 **같은 사람일 때만 받아들이고(새 배정 행 없음) 다르면 거절 `BUSINESS_SALES_MANAGER_CHANGED`** — 등록 완료가 기존 배정을 조용히 덮어쓰지 않는다(MINOR-A, 교체는 배정 명령으로) ④ 명령에 없고 현재 배정이 있으면 그대로 성공 |
| 표시 | 전이 성공 시 같은 TX에서 `business.sales_manager_required = 1`(이후 0으로 돌아가지 않음 — Domain 불변식) |
| 기존 REGISTERED | `sales_manager_required = 0` 그대로 — 미지정 허용, 지정·변경·해제 모두 허용(경과 규정) |
| 배포 전 DRAFT | 배포 뒤 등록 완료하면 필수(전이 시점 판정) |
| 지정 뒤 해제 | `sales_manager_required = 1`이면 **해제 거절**(교체만 허용) — **[해석, 제안 행]** BR-BIZ-010 "REGISTERED 수정도 필수값을 지우면 거절"과 같은 취지. 경과 규정 사업자(0)는 해제 허용 |
| 사용중지 → 재활성화 | 현재 전이 자체가 없다(BR-BIZ-015). [해석] 생기면 TBD-08 정책에서 정하되, 재활성화는 'DRAFT → REGISTERED 등록 완료'가 아니므로 이 규칙으로 새로 필수가 되지 않는다(이미 1인 사업자는 1 유지) |
| 담당 운영자 비활성·역할 상실 | 배정은 유지(자동 해제 없음), 필수 사업자도 그 상태로 REGISTERED를 유지하고 기본정보 수정을 막지 않는다 [해석 — 운영자 계정 조치가 사업자 업무를 막지 않게]. 화면에 '재지정 필요' 표시 |
| 명령 본문 | 생성(REGISTERED)·등록 완료 본문에 선택 key `salesManager`(ADMIN이 참조를 풀어 `admin:adm_…`로 보냄). 지문 필드에 포함(같은 키·다른 담당자 = 409). **지문 호환(MINOR-B·MINOR-E)**: `salesManager`가 없으면 지문 필드 목록에 아무것도 붙이지 않는다 → 배포 전과 **바이트가 같은 canonical 입력**(배포를 건너 같은 키 재전송 = 재생). 있을 때: ① **등록 완료**는 이미 선택 근거를 `listOfNotNull(evidenceRef)`로 끝에 붙이므로(`BusinessCommandFingerprintFields.kt:29-31`) 담당자가 있으면 **근거 자리를 항상 먼저 내고**(없으면 null 표기 `~`) 그다음 담당자 — `(근거 X, 담당자 없음)`과 `(근거 없음, 담당자 X)`가 같은 바이트가 되지 않는다 ② **생성**(`:18-19`)은 선택 필드가 없으므로 담당자만 끝에 덧붙인다(그 밖 생성 지문 불변). DRAFT 생성·일반 수정 본문에는 없음 |
| 화면 | 사업자 등록(REGISTERED로 저장)·등록 완료 화면에 '영업 담당자' 선택(필수 표기 '등록 완료 시 필수'), 상세 '담당자' 섹션에서 지정·변경·(허용 시) 해제 |
| 2인 승인 | 등록 완료와 2인 대상 중요 변경은 한 요청으로 할 수 없다(BR-BIZ-395) — 영향 없음 |

### 4.7 표시·조회 [구현 관례]

- MASTER 상세 `business`에 `registeredBy`, 최상위에 `salesManager`(`{managerRef, assignmentSeq, since}` 또는 null)·`latestAssignmentSeq`(0 이상)·`salesManagerRequired`(불리언) 추가. ADMIN `BUSINESS_DETAIL` 모양(`MasterResponseShape.kt:337-`)에 같은 키 추가(MINOR-7), 골든 v3.
- ADMIN 상세 투영: `registrant`(§4.3), `salesManager` → `{kind:"ADMIN", name, active, operator, since}`·`{kind:"DEMO_SEED", since}`(§4.11) 또는 null(계정 키 제거), 표시명 조회 실패 → `name:null`(`UNKNOWN`), 상세·감사는 계속(`runCatching`). 역할을 잃은 운영자 = `operator:false` → '운영자 역할 없음 — 재지정 필요' 표시, 후보에서 제외.
- 상세 '담당자' 섹션: 사업자 담당자(원문 — BR-BIZ-042), 등록 담당자, 영업 담당자. 목록 열 추가 없음. 상세 열람 감사에 포함(별도 감사 없음).

### 4.8 이력 모양(MAJOR-2) [구현 관례]

- MASTER 이력 detail의 영업 배정 변경 항목: `{"field":"salesManager","before":"admin:adm_…"|null,"after":"admin:adm_…"|null}`. 등록 완료와 함께 지정되면 등록 완료 이력과 별도 행(`BusinessSalesManagerAssigned`, 같은 `request_record_id`).
- ADMIN 모양: `HISTORY_VALUE_FIELDS`(고정 목록 `:365-368`)에 넣지 않고 **전용 변형** `obj("field" to oneOf("salesManager"), "before" to opt(SALES_MANAGER_REF), "after" to opt(SALES_MANAGER_REF))`(`SALES_MANAGER_REF = ^(admin:adm_<ULID>|system:demo-seed)$` — §4.11)을 `HISTORY_CHANGE`에 추가 — 일반 값 필드처럼 임의 문자열을 받지 않는다.
- ADMIN 이력 투영(새 코드 — 지금은 문서를 그대로 전달 `BusinessQueryService.kt:87-97`): `salesManager` 항목만 `{"field":"salesManager","before":{name,active}|null,"after":{name,active}|null}`로 바꿔 **계정 키를 화면에 보내지 않는다**. 표시명 조회 실패 → `name:null`('확인 불가'), 이력 자체는 실패시키지 않는다. 다른 항목·`actorRef`는 현행대로(§4.3 사실 정정).
- 화면 라벨: changeType `BusinessContactsConsolidated` '사업자 담당자 정리(이관)', `BusinessSalesManagerAssigned` '영업 담당자 지정', field `contacts` '사업자 담당자', `salesManager` '영업 담당자'(`lib/businessProfile.ts:18-39`).

### 4.9 JPA·jOOQ 연결(이번 변경에 한함)

| 대상 | 선택 | 역할·예·이유·주의 |
|---|---|---|
| `JpaBusinessSalesManagerEntity`(새) | 연관 매핑 없는 하위 기간 행, 불변 열 `updatable = false`, 종료 열만 갱신 | **역할**: 배정 기록 저장. **예**: 김OO → 이OO = 김OO 행 `effective_to` 채움 → flush → 이OO 행 persist. **이유**: `JpaBusinessEntity`에 `@OneToMany(cascade)`로 붙이면 Root dirty-check로 사업자 `@Version`이 오를 여지가 있다 → 별도 Store로 명시 저장(`JpaBusinessRepository.kt:26-27` "연관 매핑 없음" 관례). **주의**: Hibernate는 flush 때 INSERT를 UPDATE보다 먼저 보내므로 종료 UPDATE 뒤 **명시 flush** 필수(`:29-31`). 동시 배정은 사업자 행 `PESSIMISTIC_WRITE`(증가 없음) + `current_key` UNIQUE(위반 = 결함 `StoreConstraint` 선례) |
| `JpaBusinessEntity` | `sales_manager_required` 열 추가(전이 메서드가 값을 정함) | Root 열이라 전이 UPDATE의 @Version +1 안에서 바뀐다(추가 증가 없음) |
| Domain | `BusinessSalesManagerAssignment`, `Business.salesManagerRequired`(한 번 true면 false 불가) | 순수 Kotlin, JPA 무의존(ArchUnit T4-14) |
| Port | `BusinessSalesManagerStore` / `JpaBusinessSalesManagerStore` | ARCHITECTURE-CONVENTIONS §14 — Root 아닌 기록 `…Store`. S4-1 재확인 |
| ADMIN 감사 자식 표 | 감사 모듈 adapter(JPA 또는 기존 감사 저장 방식) | 감사 행과 같은 로컬 TX, 실패 = 둘 다 rollback |
| 목록 Reader(jOOQ) | 대표자 원문 SELECT | CQRS 조회, 고정 문장 수 유지 |
| 상세 Reader(jOOQ) | 현재 배정 1행 + 최신 seq + `created_by`·`sales_manager_required` | `current_key` UNIQUE로 단건, 최신 seq는 PK 범위 MAX |

새 라이브러리 없음 — Boot BOM 조합 변경 없음. Kafka/Redis 도입 없음.

### 4.10 배포·DDL(MINOR-8) [구현 관례]

- 순서: MASTER V28(DML, 한 TX) → V29(DDL: `business_sales_manager` 생성, `business_contact` 생성 열 + UNIQUE, `business.sales_manager_required`) → V30(runtime 권한). ADMIN V19(감사 자식 표) → V20(권한).
- ALTER는 문장마다 `ALGORITHM = COPY` 명시(V21 관례 — `V21__business_contract.sql:10`; STORED 생성 열·UNIQUE 추가는 COPY 필요). `LOCK = SHARED`는 V21에 없는 **이번 새 명시**다(NIT-A — COPY는 기본으로 쓰기를 막지만, 명시해 의도를 고정. 전면 정지 배포라 실제 경쟁 쓰기는 없다).
- **전면 정지 배포**: Demo는 단일 인스턴스 — MASTER·ADMIN 중지 → migrate → 둘 다 기동. 무중단(롤링)은 하지 않는다(V28 DML과 앱 쓰기 경쟁 방지, 같은 배포 단위).
- V29 부분 실패 복구: `db/recovery/master/business-contacts-v28-v29-{precheck,inspect,revert}.sql`(V19·V21 선례 — precheck = 현재 담당자 2명 이상 0건 확인, inspect = 객체 존재·이전 이력 수, revert = V29 객체 DROP; V28 DML은 이력 행·종료 행으로 되돌림 경로를 inspect에 기록) + 정확성 시험(T4-04).
- LIVE Gate: COPY 소요 시간 측정, 정지 시간 승인, 목록 전용 한도·경보(§3.7).

---

### 4.11 Demo seed와 영업 담당자 필수(MAJOR-A) — Coordinator 결정(가역, Demo fixture) [구현 관례]

- [사실] 새 DB의 Demo seed는 사업자를 **REGISTERED로 생성**한다(M/`application/DemoMerchantSeedService.kt:225-229`, 행위자 `system:demo-seed` — `adapter/batch/DemoMerchantSeedValues.kt:47`). BR-BIZ-422대로면 `BUSINESS_SALES_MANAGER_REQUIRED`로 seed가 멈추고, seed에는 고를 수 있는 ADMIN 운영자가 없다(MASTER는 ADMIN 계정을 모름).
- **결정(D-GOV-023 ① 계약 담당자 선례 — `MasterResponseShape.kt:415-419` `CONTRACT_MANAGER = ^(admin:adm_<ULID>|system:demo-seed)$`)**: 영업 담당자 참조는 `system:demo-seed`도 받는다.
  - DB CHECK `manager_ref`(§4.5), ADMIN 모양(상세 `salesManager.managerRef`, 이력 `salesManager` before/after — `ADMIN_ACTOR` 대신 `SALES_MANAGER_REF = ^(admin:adm_<ULID>|system:demo-seed)$`), ADMIN 투영 `{kind:"DEMO_SEED"}` → 화면 'Demo seed'. 다른 `system:*`는 모든 곳에서 거부(fail-closed).
  - **쓰는 경로는 Demo seed뿐**: MASTER 관리 채널 parser는 `salesManager`·`manager`에 `admin:adm_<ULID>`만 받는다(`system:*` → 400 FORMAT — 관리 채널 행위자 `admin:` 접두 규칙 `BusinessProfileRequestParser.kt:79`와 같음). Application도 이중 방어: 담당자 값이 `system:demo-seed`이면 요청 행위자도 정확히 `system:demo-seed`여야 한다(아니면 결함 거절).
  - seed 실행 조건(현행 그대로): seed 조정자 빈은 명령 속성 `paycore.master.command=demo-seed`인 **비웹** 프로세스에서만 등록되고(`adapter/batch/OneShotModeGuard.kt` — `@ConditionalOnProperty(prefix="paycore.master", name=["command"])`, 웹 컨텍스트면 기동 실패), 배치 모드가 정확히 `DEMO`가 아니면 `DemoModeRefusedException`(`DEMO_MODE_REQUIRED`, exit 3 — D-DEMO-001)으로 거부한다. 기존 격리 시험: `DemoSeedModeGateSpec`(DEMO 아닌 모드 거부), `MasterWebContextNoSeedBeanSpec`(웹 컨텍스트에 seed 빈 없음).
  - seed의 생성 명령에 `salesManager = system:demo-seed`를 넣는다 → 같은 TX에서 배정 + `sales_manager_required = 1`.
- 운영값·운영 동작 아님: LIVE/REAL에서는 seed가 실행되지 않으므로 이 값이 생기지 않는다. 대장 제안 행 BR-BIZ-426.

## 5. 판단 표 요약

| 쟁점 | 선택 | 성격 |
|---|---|---|
| 원문 해제 위치 | MASTER 원문 → ADMIN 역할 투영 | [해석] |
| 상호 조건 | 유무·글자 수 | [결정] D-GOV-029 ① |
| 반환 키 기록 | ADMIN 자식 표, 같은 TX, fail-closed | [결정] D-GOV-029 ③ + [해석] 저장 방식 |
| 감사 단위·실패 | 호출 1회 = 1행, 503 미반환 | [해석] |
| 대량 수집 | 지표 + LIVE Gate 한도·경보 | [구현 관례] |
| 사업자 담당자 | 1명, DB UNIQUE, 일반정보 | [결정] + [해석] |
| 기존 다건·대기 제안 | V28 DML 한 TX, 이전 + 위반 제안 사업자 version + 1 | [해석] (가) |
| 등록 담당자 | `created_by`, 새 필드 키 비노출(이력 actorRef는 현행) | [해석] |
| 영업 담당자 저장 | 새 기간 행 표, 사업자 version 불변 | [해석] |
| 새 등록 완료부터 필수 | 전이 TX 판정, `sales_manager_required` 표시, 생성(REGISTERED) 포함 | [결정] + [해석] |
| 필수 사업자 해제 | 거절(교체만) | [해석] |
| 승인 대기 중 영업 배정 | 허용 | [해석] |
| 이력 계정 키 | 영업 배정 항목만 ADMIN이 표시명으로 투영 | [구현 관례] |

---

## 6. 시험 계획

### 6.1 B3

| ID | 계층 | 내용 |
|---|---|---|
| T3-01 | MASTER jOOQ(MySQL) | 목록 `representativeName` = 현재 첫 순서 대표자 원문(0명 null, 종료 행 제외). `BusinessReaderSpec.kt:149-165` 마스킹 단언 → 원문 단언(**D-GOV-028 ① 정책 반영, 완화 아님**) |
| T3-02 | MASTER 계약 | 골든 v3 목록 키, `BusinessProfileApiSpec.kt:600` 키 집합 |
| T3-03 | MASTER 로그 | Row·Item `toString` 원문 없음 |
| T3-04 | ADMIN 순수 | 투영: OPERATOR·APPROVER → RAW, 그 밖 역할 집합 → MASKED(`BusinessPiiMask.name` 벡터), null 유지 |
| T3-05 | ADMIN 서비스 | OK → 감사 1행(detail 키 순서·`name`/`nameLen`·`count`·`more`) + 키 행 = 응답 순서 그대로, 반환 **전** 기록 |
| T3-06 | ADMIN 서비스 | VIEWER·SECURITY_ADMIN 403 + `FORBIDDEN`(MALFORMED 포함), 앞단 밖 403 감사 없음, 400 감사 없음 |
| T3-07 | ADMIN 서비스 | 429 `RATE_LIMITED`, 503 `UNAVAILABLE`, 둘 다 키 행 없음 |
| T3-08 | ADMIN 실제 DB | 감사 행 쓰기 실패 / **키 행 쓰기 실패(51번째 키·형식 위반·표 권한 거부 주입)** → 503 `AUDIT_UNAVAILABLE`, 감사 행·키 행 모두 0(같은 TX rollback), 응답에 대표자 없음 |
| T3-09 | ADMIN HTTP + MASTER | canary 대표자·상호 접두: 목록 응답에만, 로그·`admin_audit_event` 전 열·자식 표·오류 본문 0건, detail `name=Y;nameLen=n` |
| T3-10 | ADMIN HTTP | '더 보기' 2쪽 → 2행(두 번째 `after`), 다시 읽기 3쪽 → 3행, 각 행 키 = 그 쪽 키 |
| T3-11 | ADMIN 모양 | MASTER 옛 키 → 503 |
| T3-12 | 화면 | 원문 + "외 N명", view 사용, URL·localStorage·sessionStorage에 원문 없음, `:201` 주석 |
| T3-13 | 화면 Fixture | `businessFixtures.ts:60`·`MerchantRegistrationScreen.test.tsx:1073` 필드 이름(키 이름 기계 변경) |
| T3-14 | 지표 | 원문 반환 카운터 = 반환한 비null 대표자 수, MASKED 투영은 증가 없음 |
| T3-15 | ADMIN 권한 | 자식 표 runtime 계정 UPDATE·DELETE 불가 |

### 6.2 B4

| ID | 계층 | 내용 |
|---|---|---|
| T4-01 | Domain | 2명 `TOO_MANY`, 1명 `primary=false` `PRIMARY_REQUIRED`(상태 무관), REGISTERED 0명 `REQUIRED`, DRAFT 0명 허용(**D-GOV-028 ② 정책 반영**) |
| T4-02 | Domain | 담당자 교체 = 일반정보 |
| T4-03 | V28(MySQL) | §4.4 전 경우: 0명·정상 1명 불변(version 불변), 5명 기본 3번째 → 종료 + 새 행, **기본이 이미 순서 1인 2명 → 순서 1 행 유지·나머지만 종료(NIT-2)**, DRAFT 기본 없음 → 순서 1 사람, 대상 version + 1·이력 1행(`migration:V28:<id>`·`MigrateBusinessContacts`·`BusinessContactsConsolidated`·`system:migration`), `effective_to ≥ effective_from`, `updated_at` 감소 없음, 이력 값 = `BusinessPiiMask` 결과, Outbox 0행. **MINOR-D 경우**: ⓐ 순서 1 기본 행 유지 + 나머지 종료 → 새 행 INSERT 없음·1062 없음·현재 1명 ⓑ 현재 행의 `effective_from > @now` → 종료 + 새 행 1개(현재 0명으로 끝나지 않음), version + 1 대상 = 이력 행 사업자와 정확히 같음 |
| T4-04 | V29·복구 | 이전 뒤 2번째 현재 행 INSERT를 UNIQUE가 거부, precheck/inspect/revert 정확성, V28 도중 실패 주입 → 전부 rollback(DML 한 TX) |
| T4-05 | MySQL | 담당자 3명 원문의 대기 제안(담당자도 3명인 사업자) → 이전 → ADMIN A 단계 `INVALIDATED(TARGET_CHANGED)`, MASTER 직접 실행 `BUSINESS_VERSION_CONFLICT` |
| **T4-05b** | MySQL(MAJOR-1) | 현재 담당자 1명(기본·순서 1 — 담당자 이전 대상 아님)인데 대기 제안 원문이 담당자 2명 또는 `primary=false` → V28이 version + 1·`changes: []` 이력 → 실행 시 `BUSINESS_VERSION_CONFLICT`(업무 거절), `integrity_defect` 지표 증가 없음. 대조: 원문이 규칙에 맞는 대기 제안은 version 불변·실행 성공 |
| T4-06 | ADMIN 모양 | 상세 `contacts` 2개 → 503, 제안 원문·이력 담당자 5개 통과, `registeredBy`·`salesManager`·`latestAssignmentSeq`·`salesManagerRequired` 모양 |
| T4-07 | ADMIN 투영 | `registrant` 변환 표 전 경우, 표시명 조회 예외 → `UNKNOWN`이고 상세·`BUSINESS_VIEWED` 정상, DOM에 새 필드 유래 `adm_` 0건 |
| T4-08 | Domain/Application | 배정 지정·변경·해제, 거절 코드 표 순서 전부, 사업자 version 불변, 이력 1행, Outbox 0 |
| T4-09 | MySQL 경쟁 | 동시 두 배정(같은 `expectedCurrent`) → 1 성공·1 `BUSINESS_SALES_MANAGER_CHANGED`, 현재 행 1개, 종료 뒤 재지정의 `expectedCurrent` = 종료 포함 최신 seq, 같은 키 재생·다른 내용 409 |
| T4-10 | MySQL | 대기 제안 있는 사업자에 배정 성공 → 제안 실행 성공(version 불변) |
| T4-11 | ADMIN | 후보 표시명만, 참조 실패·만료·비활성·OPERATOR 아님 `NOT_ALLOWED`(MASTER 미호출), APPROVER 403, 계약 담당자 후보를 다시 열어도 영업 참조 유효 |
| T4-12 | ADMIN | 배정 운영자 비활성·역할 상실 뒤 상세 `active=false`/`operator=false`, 후보 제외, 배정 불변, 필수 사업자의 기본정보 수정 성공 |
| T4-13 | 화면 | '사업자 담당자' 1묶음, 등록·영업 담당자 표시·변경, 등록 완료 화면 선택·필수 표기, 화면 전체 옛 문구('등록 담당자 n'·'기본 등록 담당자'·'등록 담당자 5') 0건, 이력·승인 화면 라벨. **가맹점 이력**에도 Business 행이 섞이므로(`adapter/query/JooqMerchantHistoryReader.kt:61` — 키에 `(Business, businessId)`) F/`lib/merchantChangeTypes.ts`에 `AssignBusinessSalesManager`·`BusinessSalesManagerAssigned`·`MigrateBusinessContacts`·`BusinessContactsConsolidated` 라벨 추가, 가맹점 이력 화면에서 원 코드가 그대로 보이지 않음(MINOR-C) |
| T4-14 | 구조 | ArchUnit Domain 무의존, 테스트 의존 production 유입 없음 |
| **T4-15** | ADMIN↔MASTER(MINOR-4) | 배정 명령 응답 유실·timeout → 결과 불명 응답, 같은 멱등키 재전송 → 저장 결과 재생(배정 1개), 다른 키 재시도 → `BUSINESS_SALES_MANAGER_CHANGED` 또는 `UNCHANGED` |
| **T4-16** | MASTER(MINOR-4) | 이력 쓰기 실패 주입 → 배정 종료·새 행·`admin_request` 모두 rollback |
| **T4-17** | Domain/MySQL(P-7a) | 배포 뒤 DRAFT→REGISTERED 담당 없음 → `BUSINESS_SALES_MANAGER_REQUIRED`(사업자 DRAFT 유지), 명령에 담당자 → 성공 + 배정 + `required=1`, 현재 배정 있으면 명령 없이 성공, REGISTERED로 생성 담당 없음 거절, 기존 REGISTERED(`required=0`) 미지정 유지·수정 성공·해제 허용, `required=1` 해제 거절·교체 성공, 지문: 같은 키·다른 담당자 409. **MINOR-A**: 현재 배정 A가 있는 DRAFT의 등록 완료에 `salesManager = A` → 성공·배정 행 불변, `= B` → `BUSINESS_SALES_MANAGER_CHANGED`(사업자 DRAFT 유지·배정 A 유지) |
| **T4-19** | MASTER 지문(MINOR-B) | `salesManager` 없는 create·complete 명령의 canonical 지문 입력 = 배포 전 고정 벡터와 바이트 동일(골든 문자열), 배포 전 저장된 `admin_request`에 같은 키·같은 본문 재전송 → 재생, `salesManager`만 다른 본문 → 409. **충돌 벡터(MINOR-E)**: 등록 완료 `(evidenceRef = X, salesManager 없음)`과 `(evidenceRef 없음, salesManager = X와 같은 문자열 자리)`의 canonical 입력이 서로 다르고 같은 키면 409, 생성 지문은 담당자 없을 때 배포 전과 동일 |
| **T4-20** | Demo seed(MAJOR-A) | 새 DB seed 성공: 사업자 REGISTERED·`sales_manager_required = 1`·현재 배정 `system:demo-seed`, ADMIN 상세 'Demo seed'. 관리 채널 배정·생성·등록 완료 본문의 `system:demo-seed` → 400 FORMAT(저장 없음), Application에 행위자 `admin:…` + 담당자 `system:demo-seed` → 거절, 다른 `system:*` DB CHECK 거부. 기존 `DemoSeedModeGateSpec`·`MasterWebContextNoSeedBeanSpec` 통과 유지(LIVE·웹 컨텍스트 seed 미실행) |
| **T4-18** | ADMIN 이력(MAJOR-2) | `salesManager` 이력 항목 모양 통과(일반 값 필드에 임의 문자열 `salesManager`는 거부), 투영 뒤 DOM에 그 행 유래 `adm_`·`admin:` 0건, 표시명 실패 `name:null`, 다른 행 `actorRef` 현행 유지 |

Named Fixture 갱신(MAJOR-A 후속 — REGISTERED를 만드는 시험 도우미는 영업 담당자를 넘겨야 한다): master-api `src/test`의 `application/BusinessCommandFixture.kt`, `application/OnboardingFixture.kt`, `domain/BusinessFixtures.kt`, `domain/MasterFixture.kt`, `domain/ContractIntakeFixtures.kt`, `domain/BusinessCriticalChangeFixtures.kt`(grep `BusinessRegistrationStatus.REGISTERED` — 시험 파일 17개, 위 6개가 도우미). 도우미에 기본값 `salesManager = DEMO_OPERATOR_REF`(업무 의미가 드러나는 이름의 고정 `admin:adm_…`)를 두고, 필수 규칙 자체를 시험하는 곳만 명시적으로 없음을 넘긴다(규칙 우회 금지 — 도우미는 Domain 규칙을 만족하는 값만 만든다). 나머지 11개 시험 파일은 S4-2에서 도우미 경유로 바꾸거나 직접 값을 넣는다(목록은 S4-2 보고에 기록). ADMIN·화면 Fixture(`frontend/src/test/businessFixtures.ts` 등)는 상세 모양의 새 키를 더한다.

Fixture: 업무 조건이 드러나는 Named Fixture(예 `contactsWithPrimaryAt(3, of = 5)`, `pendingProposalWithContacts(2)`), 다건 담당자·위반 제안은 migration 시험 전용 **Invalid Fixture**(의도 표기). Fixture Monkey는 상관 값 없는 필드에만, `src/test`에만.

### 6.3 8대 원칙 증거

| 원칙 | B3 | B4 |
|---|---|---|
| Financial Consistency | 해당 없음(읽기 전용) | 배정·담당자 변경·필수 판정은 권리·Snapshot·정산 무효과(Outbox 0 — T4-03·08) |
| Transaction Safety | MASTER 호출 TX 밖, 감사 행 + 키 행 한 TX(T3-05·08) | 배정 = 잠금 + 행 + 이력 + admin_request 한 TX(T4-16), V28 DML 한 TX(T4-04), 등록 완료 + 배정 한 TX(T4-17) |
| Idempotency | 조회는 호출마다 감사(의도) | 배정·생성·등록 완료 멱등키·지문(T4-09·15·17) |
| Concurrency Control | 해당 없음 | 사업자 행 `PESSIMISTIC_WRITE`(증가 없음) + `current_key` UNIQUE + `expectedCurrent`(T4-09), 담당자 UNIQUE(T4-04) |
| Recoverability | 감사 fail-closed(T3-08) | 결과 불명 재전송(T4-15), 복구 SQL(T4-04), 낡은 제안 업무 거절(T4-05·05b) |
| **Reconciliation** | **감사 키 행으로 "어느 사업자의 대표자 원문을 누가 언제 봤나"를 정확히 대조**(T3-05·10). 조건·`after`만으로는 이후 데이터 변경(상호·상태 변경, 신규 사업자) 때문에 재구성할 수 없다 — D-GOV-029 ③로 키를 기록 | 종료 행 보존 + 이전 이력으로 이전 전후 대조(T4-03), 배정 이력 행 = 배정 표 행 |
| Auditability | 호출마다 1행 + 키(T3-05~10) | 배정·이전·필수 판정 이력, ADMIN 명령 감사 |
| Observability | 원문 반환 카운터(T3-14), 창 초과 지표 | 배정 거절 코드별 기존 명령 지표, 로그에 계정 키·개인정보 없음 |

---

## 7. 단계

배치마다 RED → 최소 구현 → 관련 검증 → Verifier(SCOPED) → Reviewer. 각 배치는 MASTER·ADMIN·화면 같은 배포 단위, 전면 정지 배포.

| 단계 | 내용 | 막힘 |
|---|---|---|
| B3-S1 | file:line 재확인, MASTER 목록 원문·골든 v3 생성(T3-01~03) | 없음 |
| B3-S2 | ADMIN V19·V20 감사 자식 표, 투영·감사·지표·컨트롤러(T3-04~11·14·15) | 없음(D-GOV-029 ①③ 답) |
| B3-S3 | 화면(T3-12·13), PII-MASKING-POLICY·BUSINESS-PROFILE-001·BR-BIZ-040 문서 | 없음 |
| B4-S1 | §14 명명·Demo DB 담당자/`created_by`/대기 제안 분포·Outbox 소비자 grep 재확인, V28·V29·V30, 복구 SQL(T4-03~05b) | 없음 |
| B4-S2 | Domain 담당자 1명·필수 판정, MASTER 상세·이력·배정 명령·생성/등록 완료 `salesManager`(T4-01·02·08~10·16·17), 골든 v3 갱신 | 없음 |
| B4-S3 | ADMIN 후보·참조·명령·상세/이력 투영·모양·응답 골든(T4-06·07·11·12·15·18) | 없음 |
| B4-S4 | 화면(T4-13), 대장·용어·BUSINESS-PROFILE-001 문서 | 없음 |

---

## 8. 대장 변경안 (`docs/rules/BIZ.md`)

번호: 현재 최대 BR-BIZ-400, 다음 BR-BIZ-401(`BIZ.md:6`). 348~372는 SITE-CHANNEL-POL-001 예약. 이 명세는 **401~426**.

### 8.1 확정 행 (사용자 결정 원문 — 해석을 넣지 않음, MINOR-5)

| ID | 규칙 | 상태 | 출처 | 근거 |
|---|---|---|---|---|
| BR-BIZ-401 | 사업자 목록에 대표자명 원문을 표시하며, 원문 조회 권한은 OPERATOR·APPROVER이고 다른 역할은 마스킹을 유지한다 | 확정 | 사용자 | D-GOV-028 ① |
| BR-BIZ-402 | 사업자 목록 조회 1회마다 조회자·조건·건수를 감사한다(BR-BIZ-040 '목록 감사 없음'을 이 범위에서 대체) | 확정 | 사용자 | D-GOV-028 ① |
| BR-BIZ-403 | 사업자 측 연락 담당자는 '사업자 담당자' 1명이다(기존 용어 '등록 담당자' 변경) | 확정 | 사용자 | D-GOV-028 ②(D-GOV-008 ④ 대체) |
| BR-BIZ-404 | 사업자마다 내부 '등록 담당자'(등록한 운영자, 자동) 1명을 둔다 | 확정 | 사용자 | D-GOV-028 ② |
| BR-BIZ-405 | 사업자마다 내부 '영업 담당자'(활성 운영자 중 선택) 1명을 두며, 계약 접수별 '계약 담당자'와 별개다 | 확정 | 사용자 | D-GOV-028 ② |
| BR-BIZ-406 | 목록 조회 감사의 상호 접두 조건은 유무·글자 수만 기록한다(원문·digest 없음) | 확정 | 사용자 | D-GOV-029 ① |
| BR-BIZ-407 | 영업 담당자는 새 등록 완료부터 필수다 — 이 규칙 적용 뒤 등록 완료(REGISTERED 전이)하는 사업자는 필수이고, 이미 REGISTERED인 사업자는 미지정을 허용한다 | 확정 | 사용자 | D-GOV-029 ② |
| BR-BIZ-408 | 목록 조회 감사 행에 그 조회가 반환한 사업자 내부 키 목록(쪽당 최대 50)을 기록한다(원문 개인정보 없음) | 확정 | 사용자 | D-GOV-029 ③ |

### 8.2 제안 행 (Coordinator 해석·구현 관례 — D-GOV-005 ④ 일괄 확인 대상)

| ID | 규칙 | 상태 | 출처 | 근거 |
|---|---|---|---|---|
| BR-BIZ-409 | 목록 감사 단위는 ADMIN 목록 조회 호출 1회이고('더 보기'·다시 읽기는 쪽마다), OK·권한 거절·한도 초과·MASTER 실패를 남기며 형식 오류는 남기지 않는다 | 제안 | 적용 | [해석] §3.4·§3.6 |
| BR-BIZ-410 | 목록 감사 detail은 고정 key=value이며 대표자 이름·번호·상호 원문을 담지 않는다 | 제안 | 적용 | [해석] §3.5, BR-BIZ-043, C-13 |
| BR-BIZ-411 | 목록 감사 행 또는 반환 키 기록에 실패하면(같은 TX) 목록을 돌려주지 않는다(503) | 제안 | 적용 | [해석] BR-BIZ-040 상세 선례 |
| BR-BIZ-412 | MASTER 목록 응답은 대표자 원문을 ADMIN에 주고 역할별 마스킹은 ADMIN이 하며, 원문은 로그·toString·지표·오류에 남기지 않는다 | 제안 | 적용 | [해석] §3.1·§3.8 |
| BR-BIZ-413 | 목록 원문 반환 수를 지표로 남기고, 목록 전용 한도·경보는 LIVE Gate에서 정한다 | 제안 | 적용 | [구현 관례] §3.7 |
| BR-BIZ-414 | '사업자 담당자 1명'은 등록 완료 사업자에서 정확히 1명, 임시저장에서 0~1명이며 1명이면 기본 담당자다 | 제안 | 적용 | [해석] BR-BIZ-403 + BR-BIZ-010 |
| BR-BIZ-415 | 사업자 담당자 변경은 일반정보 변경이다 | 제안 | 적용 | [해석] BR-BIZ-016 범위 유지 |
| BR-BIZ-416 | 기존 사업자 담당자가 여럿이면 기본(없으면 첫 순서)만 남기고 나머지 현재 행은 종료·보존하며(이미 기본·순서 1이면 그 행 유지), 그 사업자와 새 규칙을 어기는 승인 대기 제안이 있는 사업자의 version을 올리고 마스킹 이력을 남긴다 | 제안 | 적용 | [해석] §4.4 (가) — 사용자 보고 대상 |
| BR-BIZ-417 | '등록 담당자'는 사업자를 처음 저장(사업자 등록)한 행위자이며 바뀌지 않는다. 표시는 운영자 표시명·'Demo seed'·'시스템(이관)'·'확인 불가'이고 그 필드는 계정 키를 화면에 보내지 않는다 | 제안 | 적용 | [해석] D-GOV-008 ② + [구현 관례] §4.3 |
| BR-BIZ-418 | '활성 운영자'는 ADMIN 계정 ACTIVE이고 OPERATOR 역할을 가진 계정이다 | 제안 | 적용 | [해석] BR-BIZ-285 선례 |
| BR-BIZ-419 | 영업 담당자 지정·변경·해제는 OPERATOR 1인 + 사유 선택 + 이력이고, 사업자 version을 바꾸지 않으며 사용중지·종료 사업자는 거절한다 | 제안 | 적용 | [해석] §4.5 |
| BR-BIZ-420 | 영업 담당자 지정은 사업자 중요정보 승인 대기 중에도 허용한다 | 제안 | 적용 | [해석] §4.5 — BR-BIZ-389 대상 아님 |
| BR-BIZ-421 | 영업 담당자 선택은 세션 불투명 참조(계약 담당자와 별도 대응표)이고 명령 때 활성 운영자를 다시 확인하며, 배정된 운영자가 비활성·역할 상실이어도 자동 해제하지 않고 표시만 하며 그 사업자의 업무를 막지 않는다 | 제안 | 적용 | [구현 관례] D-GOV-024 ② |
| BR-BIZ-422 | 'REGISTERED 전이'에는 등록 완료와 등록 완료 상태로의 사업자 등록(생성)이 모두 포함되고, 판정은 배포 뒤 MASTER 전이 TX에서 한다 | 제안 | 적용 | [해석] BR-BIZ-407 §4.6 |
| BR-BIZ-423 | 새 규칙으로 영업 담당자가 필수가 된 사업자는 담당자를 해제할 수 없고(교체만), 경과 규정 사업자는 해제할 수 있다 | 제안 | 적용 | [해석] BR-BIZ-010 취지 §4.6 |
| BR-BIZ-424 | 사용중지 재활성화는 등록 완료가 아니므로 BR-BIZ-407로 새로 필수가 되지 않는다(재활성화 정책 TBD-08 때 다시 확인) | 제안 | 적용 | [해석] BR-BIZ-015 §4.6 |
| BR-BIZ-425 | 영업 담당자 변경 이력은 화면에 계정 키 대신 운영자 표시명으로 보인다 | 제안 | 적용 | [구현 관례] §4.8 |
| BR-BIZ-426 | Demo seed가 만드는 등록 완료 사업자의 영업 담당자는 `system:demo-seed`('Demo seed' 표시)이고, 이 값은 Demo seed 경로만 쓸 수 있으며 관리 채널은 거부한다 | 제안 | 적용 | [구현 관례] Coordinator 결정(가역 — Demo fixture, D-GOV-023 ① 선례) §4.11 |

### 8.3 그 밖

- BR-BIZ-040: "사업자 목록은 BR-BIZ-402·408" 부분 대체 표기(상세 감사·가맹점 목록·이력 '감사 없음' 유지).
- BR-BIZ-010: "등록 담당자 1명 이상" → "사업자 담당자 1명(BR-BIZ-403·414), 새 등록 완료는 영업 담당자(BR-BIZ-407)".
- 용어 절(`BIZ.md:20-21`): '등록 담당자' 재정의, '사업자 담당자'·'영업 담당자' 추가, 계약 담당자 _Avoid_에 '영업 담당자'.
- BR-BIZ-042·307: '담당자' = 사업자 담당자 역참조.
- PII-MASKING-POLICY §3 #3(`:63`), BUSINESS-PROFILE-001 §0·§6.2·§9: `[변경: D-GOV-028 ①·D-GOV-029]` 표기.
- D-PII-001 ② DECISIONS 행 역참조(Coordinator 몫).

---

## 9. 기존 규칙과의 충돌·위험

1. BR-BIZ-040 / D-PII-001 ② / PII-MASKING-POLICY #3 / BUSINESS-PROFILE-001 §9 / KDoc(`JooqBusinessDirectoryReader.kt:27`, `BusinessProfileQueryUseCase.kt:16-17`): D-GOV-028 ①이 사업자 목록 범위에서 대체 — 갱신 대상(정책 충돌 아님).
2. 용어 '등록 담당자' 뜻 반전 — §4.1 파일 목록 전부 같은 배포.
3. BR-BIZ-010 필수 항목 변경(사업자 담당자 1명, 새 등록 완료 영업 담당자).
4. V28 version + 1 → 대상 사업자의 대기 제안 무효(의도, (가)), 열린 수정 화면 충돌, '수정일' 변경. Demo 반영 전 대기 건 확인.
5. **대량 수집**(§3.7): 원문 목록은 분당 최대 1,500명/운영자. Demo는 지표만, 한도·경보는 LIVE Gate — **운영 준비 완료 아님**.
6. 이력 화면 `actorRef` 계정 키 노출은 기존 동작 — 이번에 바꾸지 않음(§11 후속).
7. 전면 정지 배포 필요(DDL COPY·DML).
8. 원문 목록은 화면 메모리에 남는다(세션 종료 시 정리는 D-ADMIN-UI-004 ③ 현행).

---

## 10. 사용자 결정

- Q-UIFB-3·4·5는 **D-GOV-029**로 답을 받았다(§1 P-4a·P-4b·P-7a, §8.1 BR-BIZ-406~408). Q-UIFB-4는 권장안('선택')과 다른 답이며 §4.6에 경과 규정을 정밀 정의했다.
- **새 사용자 질문 없음.** 남은 해석(§8.2 — 특히 BR-BIZ-416 이전 규칙, BR-BIZ-420 승인 대기 중 허용, BR-BIZ-422 생성 경로 포함, BR-BIZ-423 해제 금지)은 금융·키 동일성 의미가 없고 되돌릴 수 있어 제안 행으로 일괄 확인한다.

---

## 11. 하지 않은 것

- 소스·시험·migration·대장·DECISIONS·questions·tasks 수정, 커밋 — 이 문서만 고쳤다.
- 시험·게이트·Demo 실행(§2는 코드·문서 읽기로 확인, 실행 검증 아님). Demo DB 분포는 조회하지 않았다(B4-S1).
- 이력 화면 `actorRef` 계정 키 표시 정리(후속 후보 — D-GOV-024 ① 취지 확장 여부는 별도 판단).
- 목록 감사 키 행을 읽는 Reader·조회 화면, 감사 보관·파기 절차(NIT-D).
- 가맹점 목록·상세 대표자 표시, 목록 담당자 열, 영업 담당자별 검색·KPI.
- 목록 전용 한도·경보 값, 조회 창 공유(LIVE Gate), 감사 보관·파기(BR-BIZ-024).

---

## 12. rev 0.1 리뷰 대응표

| 지적 | 반영 위치 |
|---|---|
| MAJOR-1 V28이 건드리지 않는 사업자의 위반 대기 제안 → 실행 시 무결성 결함(`Business.kt:157`, `BusinessCriticalChangeService.kt:116-131`) | §2.4 사실, §4.4 (가) 채택(version + 1·`changes: []` 이력)·(나) 비채택, T4-05b, BR-BIZ-416 |
| MAJOR-2 이력 모양 고정 목록·계정 키 현행 노출 | §2.5 사실(`MasterResponseShape.kt:356-400`, `BusinessQueryService.kt:87-97`, `BusinessesScreen.tsx:948,638`), §4.3 사실 정정, §4.8 전용 변형·ADMIN 투영, T4-18, BR-BIZ-425, §11 후속 |
| MAJOR-3 조건·`after`로 노출 대상 재구성 불가 | D-GOV-029 ③(Q-UIFB-5) → §3.5a 자식 표·같은 TX·fail-closed, §6.3 Reconciliation 정정, T3-05·08·10·15, BR-BIZ-408·411. Q-UIFB-3 영향 문구는 D-GOV-029 반영으로 §10에서 정리 |
| MAJOR-4 V28 세부 | §4.4 V28(DML 전용 한 TX, 문장 순서, `request_record_id` 형식, aggregate·operation·change_type, detail 모양, `GREATEST` 시각·단조 `updated_at`, Outbox 없음 의도·grep), §4.10 V29 DDL·복구 SQL, T4-03·04 |
| MINOR-1 대량 수집 | §3.7 지표·LIVE Gate·위험, §9-5, T3-14, BR-BIZ-413 |
| MINOR-2 JPA Store 순서·잠금 | §4.5 TX, §4.9(종료 UPDATE → flush → persist, `PESSIMISTIC_WRITE` 증가 없음) |
| MINOR-3 `expectedCurrent` | §4.5 입력(종료 포함 최신 seq, 없으면 0), §4.7 `latestAssignmentSeq`, T4-09 |
| MINOR-4 응답 유실·이력 실패 시험 | T4-15·T4-16 |
| MINOR-5 확정 행의 해석 분리 | §8.1 원문 문구, 해석은 §8.2 BR-BIZ-414·417·418·422 |
| MINOR-6 용어 파일 | §2.4 화면 문구 행, §4.1 목록, §4.2 `BusinessProfileBodyParser.kt:44`, T4-13 |
| MINOR-7 상세 모양·표시명 실패·역할 상실 | §4.3 `runCatching`, §4.7 `BUSINESS_DETAIL` 키·`operator` 표시, T4-06·07·12 |
| MINOR-8 배포·DDL | §4.10(ALGORITHM/LOCK, 전면 정지, LIVE Gate) |
| MINOR-9 거절 코드·응답 모양·승인 대기 해석 표시 | §4.5 거절 코드 표·ADMIN 응답 모양, BR-BIZ-420 [해석] |
| NIT-1 PascalCase | §4.4 `MigrateBusinessContacts`·`BusinessContactsConsolidated`, §4.8 `BusinessSalesManagerAssigned` |
| NIT-2 이미 기본·순서 1이면 유지 | §4.4 표, T4-03 |
| NIT-3 `:670`·`:711` | §2.4·§4.1(`BusinessProfileFormScreen.tsx:670` 추가 버튼, `:711` 섹션 제목) |
| NIT-4 기록만 | 반영 없음(리뷰 기록) |
| D-GOV-029 ② 경과 규정 정밀화(Coordinator 지시) | §4.6 표(적용 시점·생성 경로·`sales_manager_required`·해제·재활성화·비활성 운영자), T4-17, BR-BIZ-407·422~424 |

## 13. rev 0.2 재리뷰 대응표

| 지적 | 반영 위치 |
|---|---|
| MAJOR-A Demo seed REGISTERED 생성이 필수 규칙에 막힘(`DemoMerchantSeedService.kt:225-229`) | §4.11 Coordinator 결정(계약 담당자 선례 `MasterResponseShape.kt:415-419` — `system:demo-seed` 허용, seed 경로만 쓰기, 관리 채널 400, seed 게이트 `OneShotModeGuard`·`DemoModeRefusedException` 인용), §4.5 CHECK, T4-20, Named Fixture 갱신 계획(§6.2 끝), BR-BIZ-426 |
| MINOR-A 등록 완료·생성의 `salesManager`가 기존 배정을 덮어씀 | §4.6 판정 ③(같으면 수용·다르면 `BUSINESS_SALES_MANAGER_CHANGED`), T4-17 |
| MINOR-B 지문 호환 | §4.6 명령 본문(없으면 지문 필드 미추가 — 바이트 동일), T4-19 |
| MINOR-C 가맹점 이력의 Business 행 라벨 | T4-13(`JooqMerchantHistoryReader.kt:61`, `lib/merchantChangeTypes.ts`) |
| NIT-A `LOCK = SHARED`는 V21 관례 아님 | §4.10 정정 |
| NIT-B `request_record_id` 길이 | §4.4 44자 |
| NIT-C 임시 표 → CTE | §4.4 V28 문장 순서 |
| NIT-D 감사 자식 표 FK·파기, 키 행 Reader 범위 밖 | §3.5a FK 메모, §11 |

## 14. rev 0.3 재리뷰 대응표

| 지적 | 반영 위치 |
|---|---|
| MINOR-D V28 (4)·(5) 대상 재탐색 | §4.4 문장 순서((4) = migration 종료 행 있음 + 현재 0개, 남길 사람 = 그 중 기본/최소 순서, (5) = 이력 행 `request_record_id`로), T4-03 ⓐⓑ |
| MINOR-E 근거·담당자 지문 충돌 | §4.6 명령 본문(등록 완료는 근거 자리 먼저 `~`, 생성은 담당자만), T4-19 충돌 벡터 |
| NIT-E 생성·등록 완료 ADMIN 거절 코드 집합 | §4.5 ADMIN 응답 모양 문장 |



## 15. B3 구현 뒤 Coordinator 정정(2026-11-29, 가역)

| 항목 | 처리 |
|---|---|
| 감사 detail 구분자 | `,` → `;`(기존 Domain DETAIL 문법, `,`는 값 문자) — §3.5 예시·T3-09 정정 |
| `limit` 생략 | MASTER 기본값 20으로 기록 |
| 형식 검증 전 FORBIDDEN 행 | 잘못된 값은 `INVALID`로 기록(원문 입력을 감사에 넣지 않음) |
| v2 golden | 두 앱에 보존, 읽지 않음(v3와 목록만 다름을 시험으로 고정) |
| T3-08 51개·형식 위반 | ADMIN 모양이 HTTP 경로에서 막으므로 감사 모듈 수준(실제 recorder + TX)에서 시험 |

## 16. B4-S1·S2 구현 뒤 Coordinator 정정(2026-11-29, 가역 — 리뷰 수용)

| 항목 | 처리 |
|---|---|
| §4.4 V28 시각 | `NOW(3)` → `UTC_TIMESTAMP(3)`(V21 관례, 세션 time_zone 무관), 이력 조립용 `SET SESSION group_concat_max_len = 65536` |
| §4.4 (4) 새 행 시작 | `effective_from` = 그 사업자 migration 종료 행 중 최대 `effective_to`(기간 겹침 방지), 이력 행 JOIN 추가 |
| §4.11 판정 위치 | `system:*` 참조 판정·Demo seed 이중 방어는 application `BusinessSalesManagerRefs`(ArchitectureSpec B3-1F-1 — domain에 `system:` 금지), domain `SalesManagerRef`는 불투명 참조 |
| §4.1 V15 주석 | 적용된 migration checksum 때문에 바꾸지 않음 — 새 용어는 V28/V29·KDoc에만 |
| §4.6 판정 순서 | 등록 완료: 생명주기 → DRAFT → version → 정정·2인·사유 → 규칙 → 영업 담당자. REGISTERED 생성: 번호 중복 → 규칙 → 담당자 필수 |
| §4.6 본문 | 생성 `salesManager: null` = 없음(지문 동일), DRAFT 생성 본문의 key는 REQUEST_MALFORMED(ADMIN은 DRAFT 생성에 보내지 않음) |
| §4.8 이력 detail | `version`·`assignmentSeq` 포함(해제 시 `assignmentSeq: null` — ADMIN 이력 모양 허용) |
| §4.5 NIT-E(B4-S3 리뷰 NIT-2) | 사업자 생성·등록 완료의 ADMIN 거절 모양은 공통 `COMMAND_REJECTED`(code 문법 `^[A-Z][A-Z0-9_]{0,47}$`만 — 닫힌 집합 아님)라 `BUSINESS_SALES_MANAGER_REQUIRED`·`…_CHANGED`가 이미 Decided로 읽힌다(결과 불명 아님 — `BusinessShapeGoldenSpec` NIT-E 시험). 배정 명령만 닫힌 거절 집합 `SALES_MANAGER_REJECTIONS` |
| §4.5 영업 담당자 참조(B4-S3 리뷰 MINOR-2) | 세션 대응표를 쓰임새별로 나눈다 — `GET /api/sales-managers?purpose=REGISTRATION\|ASSIGN`(등록용 = 생성·등록 완료 본문, 배정용 = 배정 명령). 한 쓰임새 참조는 다른 쓰임새로 풀리지 않고, 같은 쓰임새의 새 목록만 그 쓰임새 옛 참조를 무효화(D-GOV-024 의미 유지) |
| §4.6 이력·승인 모양(B4-S3 리뷰 MINOR-1) | 영업 담당자 변형은 사업자 **이력** 모양에만. 승인 상세(`BUSINESS_PROPOSAL_VIEW.changes`)는 그 변형을 받지 않는다(내부 담당자 투영을 거치지 않는 경로 — fail-closed) |
| 운영 메모 | precheck/revert의 실행 중 연결 수 확인은 DBA 계정에 PROCESS 권한이 없으면 적게 셈(기존 관례) — LIVE Gate. 기존 Demo DB의 seed 사업자는 seed 단계 재사용으로 `required = 0`·담당자 없음(새 DB에서만 `system:demo-seed` 배정) |
