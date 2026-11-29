# BIZ-GUIDE-ALIGN-001 사업자 관리 지침서 대조 반영 — 번호 정규화·체크섬 / 목록 정렬·검색 / 등록 화면 보완 / 마스킹 엑셀(보류) 명세 (초안 rev 0.2a — 리뷰 r2 APPROVED)

- rev 0.1(2026-11-30): 첫 초안.
- **rev 0.2(2026-11-30)**: 독립 리뷰 r1(CHANGES_REQUESTED — MAJOR 4·MINOR 14) 반영 + Coordinator 결정(MINOR-6 S2·S3 한 배포 단위·골든 v4 하나, MINOR-11 지금은 Q-GUIDE-14만, MINOR-4 '더 보기' 400 → 첫 쪽 다시 읽기 + 안내). 대응표 §14. 문서만 — 소스·시험·migration·대장·DECISIONS·questions·tasks 변경 없음, 커밋 없음. 자기 완료 판정 아님.
- **rev 0.2a(2026-11-30)**: 재리뷰 r2 **APPROVED**(문구 MINOR 7건) 반영 — 대응표 §15. 재리뷰 불요(Coordinator). 문서만.
- 기준 revision: rev 0.1 `b3471f3`, **rev 0.2 `444ac7b`**(그 사이 변경 = 문서 `docs/governance/GUIDE-DOC-STRUCTURE-ANALYSIS.md`·`harness/tasks.json`·시험 단언 메시지 1곳(`BusinessProfileApiSpec.kt`) — 아래 file:line 영향 없음, rev 0.2 인용 행은 444ac7b에서 다시 확인). 각 배치 S-1에서 다시 확인한다. §2는 코드·문서 읽기로 확인한 사실이며 실행 검증이 아니다.
- 근거 결정: **D-GOV-030**(Q-GUIDE-1~7·9~13 — 이 명세 범위 ⑦⑨⑩⑫⑬, 유지 항목 ①~⑥·⑪은 코드 변경 없음, ⑧ 보류 = Q-GUIDE-8), D-MD-008, D-BIZ-003·005·007, D-BIZLOOKUP-001, D-MOPS-003·006 ④, D-PII-001, D-GOV-008 ②, D-GOV-024 ②, D-GOV-028·029, D-ADMIN-003(마스킹 해제 대량 다운로드 2인), D-TXOPS-004. 관련 명세: BUSINESS-PROFILE-001 §4.2·§6.2·§6.3·§6.7·X-14·C-6·C-16, BRN-UNMASK-001, MERCHANT-OPS-001 §5, MERCHANT-FLOW-001 §4A·FLOW-2d, ADMIN-BIZ-UI-FB-001 B2~B4(rev 0.3a), PII-MASKING-POLICY §3·§8.
- 사용자 지침서('PayCore IMS 사업자 관리 도메인 및 신규 등록 기능 개선 지침서')는 **참고 자료**다. 채택 범위는 D-GOV-030 답이 정한다(지침 §5.4 열 목록·§5.5 섹션 구성·§5.12 진위 확인 등 답에 없는 항목은 범위 밖 — §11).
- 표기: M/ = `apps/master-api/src/main/kotlin/com/paycore/master/merchant/`, MSQL/ = `apps/master-api/src/main/resources/db/migration/master/`, A/ = `apps/internal-admin/src/main/kotlin/com/paycore/admin/merchantops/`, F/ = `apps/internal-admin/frontend/src/`. **[사실]** 코드·문서로 확인, **[결정]** 사용자 결정 원문, **[해석]** Coordinator 해석(Reviewer 확인 대상, 대장에서는 '제안' 행), **[구현 관례]** 가역 세부, **[질문]** 사용자 답이 필요한 미결(§10).

---

## 1. 정책 문장

| # | 정책 [결정] | 근거 | 배치 |
|---|---|---|---|
| P-1 | 사업자등록번호는 **ADMIN 입구에서 하이픈·공백을 제거**한 뒤 숫자 10자리로 MASTER에 전달한다. MASTER 계약(숫자 10자리만)은 바꾸지 않는다. | D-GOV-030 ⑨ | S1 |
| P-2 | 감사·중복·멱등 지문은 **정규화 값** 기준이다. 적용 경로: 등록(임시저장 포함)·번호 조회·중요정보 변경. | D-GOV-030 ⑨ | S1 |
| P-3 | **새 입력 번호**(새 임시저장·등록·중요정보 변경의 새 번호)는 **체크섬 불일치 시 거절**한다. | D-GOV-030 ⑩ | S1 |
| P-4 | **이미 저장된 번호는 인정**한다(기존 임시저장의 등록 완료 포함 예외). | D-GOV-030 ⑩ | S1 |
| P-5 | 번호 조회는 체크섬 불일치를 **호출 전 형식 오류**로 거절한다. | D-GOV-030 ⑩ | S1 |
| P-6 | Demo 시드·테스트 번호는 **유효 값으로 교체**한다. 체크섬은 **진위 확인이 아니다**. | D-GOV-030 ⑩ | S1 |
| P-7 | 목록 정렬 = **최초 저장일·수정일·상호 오름·내림차순**, '더 보기' 커서 유지. | D-GOV-030 ⑫ | S2 |
| P-8 | 목록 검색 조건 추가 = **계약 상태·영업 담당자('내 담당' 포함)·수정일 기간**. 대표자명 검색은 추가하지 않는다. | D-GOV-030 ⑫ | S2 |
| P-9 | 등록 화면: **누락 칸 자동 이동**, **법인→개인 전환 시 법인번호 지움+안내**, **중복 시 기존 사업자 가맹점 수 + '이 사업자로 가맹점 등록' 링크**, **등록 완료 뒤 상세 상단 다음 업무 안내**(별도 완료 화면 없음). | D-GOV-030 ⑬ | S3 |
| P-10 | 사업자 목록 **마스킹 엑셀 내보내기** — 마스킹 값만, OPERATOR·APPROVER, 내려받을 때마다 감사. 건수 상한 등 세부는 작업 시작 시 질문. | D-GOV-030 ⑦ | S4(보류) |

함께 유효한 확정 규칙(재질문 대상 아님): BR-BIZ-003(번호 UNIQUE·동시 1건), **BR-BIZ-004(번호 저장 후 변경 불가 — TBD-04)**, BR-BIZ-009·010·011, BR-BIZ-022·320(새 가맹점 등록 자격), BR-BIZ-030~038(번호 원문 표시·감사 마스킹·oracle·공유 버킷), BR-BIZ-040·041·043, BR-BIZ-312(연결 가맹점 수 기준), BR-BIZ-401~426(목록 원문·목록 감사·담당자 구조), D-GOV-008 ②('최초 저장일').

---

## 2. 현재 구현 사실

### 2.1 사업자등록번호 값 객체·입력 경로 [사실]

| 위치 | 내용 |
|---|---|
| M/`domain/BusinessRegistrationNumber.kt:3-12` | `value class` — init에서 **10 ASCII 숫자만**(`require`). KDoc: "하이픈 등 다른 표기를 암묵 정규화하지 않고 거절", "**검증번호(체크섬) 검사는 하지 않는다(형식만, 관례)**" |
| 같은 파일 `:27` | `errorOf(raw)` = `BusinessTextRule.digitsErrorOf(raw, 10)`(빈 값 REQUIRED, 그 밖 FORMAT) — 생성자와 같은 집합 |
| M/`adapter/persistence/MasterPersistenceMapper.kt:46` | **저장 행 복원도 같은 생성자**를 쓴다 → 생성자(init)에 체크섬을 넣으면 기존 무효 번호 행(Demo 4건)을 읽지 못한다 |
| M/`adapter/web/admin/BusinessProfileRequestParser.kt:110-123` | 생성(create) 본문만 `registrationNumber`를 받는다(`errorOf`로 FORMAT 판정). update·complete·제안(`PROPOSAL = UPDATE + EVIDENCE`, `:95-96`)에는 번호 key가 없다(오면 모르는 key 400 — TBD-04·P-6) |
| 같은 파일 `:343-357,368` | `finish`가 update·complete에서 규칙 번호 자리에 `PLACEHOLDER_NUMBER = "0009999999"`(체크섬 불일치 값)를 넣는다 — `BusinessProfileRules.validate`는 번호 null 여부만 본다(`BusinessProfileRules.kt:36`) |
| M/`domain/Business.kt:239-285` | `createDraft`·`createRegistered` → 공통 `create`가 `BusinessProfileRules.require` 재검사(C-16 — 위반은 결함, `BusinessProfileRuleViolation`) |
| M/`adapter/web/admin/BusinessLookupRequestParser.kt:19-24`, `MerchantSearchRequestParser.kt:46` | MASTER 번호 조회·가맹점 번호 검색 parser도 `errorOf`(형식만) |
| M/`adapter/batch/DemoMerchantSeedValues.kt:39,52` | Demo seed 번호 `0000000000`(KDoc "형식만 검사된다") — **체크섬 계산상 유효**(가중합 0 → 검증번호 0) |
| MSQL/`V1__master_core.sql:20,29-31` | `registration_number CHAR(10)` UNIQUE + CHECK `^[0-9]{10}$` |
| `docs/rules/BIZ.md:50` | **BR-BIZ-002** "하이픈·전각 등 다른 표기는 **정규화 없이 거절**"(확정·사용자, 진단 (b)-8 `BIZ.md:450` — POL §5·DEV §6은 '10자리 숫자 정규화'라고 적어 문언 불일치) |

→ [사실] **'중요정보 변경의 새 번호' 경로는 현재 없다.** 번호는 저장 후 변경 불가(BR-BIZ-004·TBD-04)이고 중요정보 변경 승인 요청 본문(ADMIN `domain/BusinessCriticalChangeCommandBody.kt`, MASTER `PROPOSAL`)에 번호 필드가 없다(grep — 0건). 새 번호가 들어오는 MASTER 명령은 **사업자 생성(DRAFT·REGISTERED)뿐**이다.

### 2.2 ADMIN 번호 입력 경로 [사실]

| 경로 | 위치 | 형식 판정·감사 |
|---|---|---|
| 사업자 등록(생성) `POST /api/businesses` | A/`adapter/web/BusinessProfileBodyParser.kt:32,67` → A/`application/BusinessProfileService.kt:66-106` | `BusinessProfileInputRules.kt:64,206-210` `digits(…,10)` FORMAT → 400 fieldErrors(`registrationNumber`), 감사 `INVALID_INPUT`(CREATE만 — `:142-148`), detail `PreDetail`의 `BusinessAudit.maskedNumber`(`:238`). 번호 공유 버킷 예약 `:89-93` |
| 번호 조회 `POST /api/businesses/registration-number-lookups` | A/`adapter/web/BusinessQueryController.kt:39-42`, `BusinessSearchBodyParser.kt:44-54` → A/`application/BusinessLookupService.kt:37-67` | `BusinessAudit.REGISTRATION_NUMBER`(`^[0-9]{10}$`) 불일치 → `INVALID_INPUT` 감사 `brn=INVALID`(버킷 소모 전), 그 뒤 버킷·창·MASTER |
| 가맹점 번호 검색 `POST /api/merchants/searches`의 `registrationNumber` | A/`adapter/web/MerchantSearchBodyParser.kt:16-73` → A/`application/MerchantLookupService.kt:76-90,216` | 같은 정규식, 불일치 → `INVALID_INPUT` 감사 `brn=INVALID` |
| 감사 마스킹 | A/`application/BusinessAudit.kt:56-62` | `maskedNumber` = 10자리면 `brn=123*******`, 아니면 `brn=INVALID` |
| 멱등 | A/`application/BusinessProfileService.kt:156-164` | ADMIN은 `submissionId`로 MASTER 멱등키를 만들고 **본문 번호를 그대로** MASTER에 보낸다. 지문은 MASTER `admin_request`(본문 canonical — `BusinessCommandFingerprintGoldenSpec`)가 계산 → ADMIN이 정규화 값을 보내면 지문은 자동으로 정규화 값 기준 |
| **감사 detail을 만드는 시점(r1 MAJOR-4)** | A/`application/BusinessProfileService.kt:58`, A/`application/BusinessLookupService.kt:39`, A/`application/MerchantLookupService.kt:77-79,96` | 생성은 `PreDetail(request)`(`:58`)를 역할(`:65`)·형식(`:66-68`) 검사보다 **먼저** 만들고, 번호 조회는 `maskedNumber(registrationNumber)`(`:39`)를 역할 검사 전에 만든다. 가맹점 번호 검색은 자체 마스킹(`:77-79`) 뒤 **`gateway.search(criteria)`(`:96`)에 원 criteria를 그대로** 넘긴다 → 정규화를 형식 검사 자리에 넣으면 FORBIDDEN·RATE_LIMITED 감사와 MASTER 본문이 원 입력 기준으로 남는다 |
| 생성 감사 행 순서(r1 MAJOR-2) | A/`application/BusinessProfileService.kt:99,105,112-114,201-218` | `REQUESTED` 행(`:99`) → MASTER → 최종 행(`:112` — `OK`·`REJECTED`·`INVALID_INPUT`·`KEY_REUSED`·`BUSY`·**`OUTCOME_UNKNOWN`**(`:216-217`, 상수 `:262`)도 최종 행을 쓴다). 최종 행 쓰기 실패면 `AUDIT_UNAVAILABLE`(`:113`) — 그때는 `REQUESTED`만 남는다. correlation = `mos.<submissionId>`(`:105`, `CORRELATION_PREFIX`), action `BUSINESS_CREATE`(`BusinessProfileUseCase.kt:23`), MASTER operation `CreateBusiness` |
| 번호 공유 버킷(r1 MINOR-13) | A/`application/RegistrationNumberBudget.kt:20` | **계정(actor)별** 분당 창 — 번호 값과 무관하다(번호를 키로 쓰지 않음) |
| 응답 모양의 번호 검사(r1 MAJOR-3) | A/`adapter/integration/MasterResponseShape.kt:100,125,290,313,330,351,637` | `REGISTRATION_NUMBER = Text(^[0-9]{10}$)` — 가맹점 목록·중복 요약·사업자 목록·번호 조회·상세·가맹점 등록 응답이 공유. **저장된 번호를 읽는 모양 검사**다 |

### 2.3 화면의 번호 입력 [사실]

- F/`lib/registrationNumber.ts:8-19`: 서버 형식 `^[0-9]{10}$`, `digitsOf`는 ASCII 숫자만 남긴다(하이픈·공백·그 밖 문자 버림, 11자리 이상은 11자리로 — 잘라 맞추지 않음). F/`components/RegistrationNumberInput.tsx`가 표시 `000-00-00000` ↔ 숫자 변환. → **화면은 이미 숫자만 보낸다.** P-1은 API 직접 호출·다른 클라이언트·붙여넣기 경로 방어(서버 권위)다.
- 번호 조회 호출자 3곳: F/`screens/BusinessesScreen.tsx:287`(목록 번호 조회), F/`screens/BusinessProfileFormScreen.tsx:377`(등록 1단계 '등록 여부 확인'), F/`screens/MerchantRegistrationScreen.tsx:279`(가맹점 등록 ①). **가맹점 번호 검색** 1곳: F/`screens/MerchantsScreen.tsx:558-587`(`isRegistrationNumber` 사전 검사 후 `searchMerchants({…, registrationNumber})` — r1 MINOR-2).
- 표시·형식 함수: F/`lib/registrationNumber.ts:10`(`isRegistrationNumber` — 사전 검사·표시 공용), `:46`(`displayRegistrationNumber` — 응답 번호가 `isRegistrationNumber`일 때만 하이픈 표시). **저장된 번호 표시에도 쓰인다**(r1 MAJOR-3).

### 2.4 목록 조회 [사실]

| 위치 | 내용 |
|---|---|
| M/`adapter/web/admin/BusinessSearchRequestParser.kt:29-49` | 필드 = `displayNamePrefix`·`businessType`·`registrationStatus`·`createdFrom`·`createdTo`·`after`(`biz_`+ULID)·`limit`(1..50, 기본 20) |
| M/`application/provided/BusinessProfileQueryUseCase.kt:54-80,82-83` | `BusinessSearchFilter`(KST 날짜 → 경계 순간), `BusinessDirectoryPage(items, next)` — `next` = 마지막 항목 businessId |
| M/`adapter/query/JooqBusinessDirectoryReader.kt:40-83` | 조건 → **`ORDER BY business_id DESC`**(ULID), keyset `business_id < after`, `limit + 1`. 쪽 사업자들의 최신 계약(`JooqLatestBusinessContracts`)·최신 접수 건 상태를 `IN (…)` 일괄로 읽는다 |
| M/`application/BusinessProfileQueryService.kt:44-59` | 읽은 뒤 `at = clock.now()`(ms)로 **계약 상태를 Domain이 계산**(`BusinessContractSummary.of` — M/`application/provided/BusinessContractSummary.kt:15-31`, `BusinessContract.statusAt` — M/`domain/BusinessContract.kt:61-69`). **저장 열 없음, SQL이 만들지 않음**(§4B.4) |
| MSQL/`V15__business_profile.sql:39-43` | 색인 `ix_business_status_id (registration_status, business_id)`, `ix_business_name_id (display_name, business_id)`, `ix_business_created_id (created_at, business_id)`. **`updated_at` 색인 없음** |
| MSQL/`V29__business_sales_manager.sql:26-43` | `business_sales_manager`(PK (business_id, assignment_seq), 생성 열 `current_key` UNIQUE, `manager_ref` CHECK `admin:adm_<ULID>|system:demo-seed`). **`manager_ref` 색인 없음** |
| MSQL 최신 | 스키마 V28·V29, 권한 V30 → 다음 **V31**(권한 변경 없으면 V31 하나) |
| `business.display_name` | `VARCHAR(100) … COLLATE utf8mb4_0900_bin`(`V1__master_core.sql:22`) — 정렬은 **문자 코드 순** |
| A/`application/BusinessQueryService.kt:66-89,117-135,227-236` | 목록 = 앞단→VIEW→형식(`wellFormed` — `after`는 `BusinessAudit.BUSINESS_ID`)→창→MASTER→감사(`BUSINESS_LIST_VIEWED` + 반환 키 행)→반환. detail 고정 9키(`name;nameLen;type;status;from;to;after;limit;count;more`) |
| A/`adapter/web/BusinessSearchBodyParser.kt:18`, A/`application/provided/BusinessQueryUseCase.kt:37-49`, A/`adapter/integration/HttpMasterBusinessGateway.kt:56-66` | ADMIN 본문 필드·조건 객체·MASTER 본문 조립(필드 생략, null 없음) |
| A/`adapter/integration/MasterResponseShape.kt:303-322` | `BUSINESS_LIST` 항목 12키, `"next" to opt(BUSINESS_ID)` |
| A/`adapter/web/SalesManagerReferences.kt:15-23` | 영업 담당자 불투명 참조 — 쓰임새별 세션 속성(`REGISTRATION`·`ASSIGN`) |
| F/`screens/BusinessesScreen.tsx:63,80,83,264,713-746` | 필터 상태 5개, 표 칸(…'최초 저장일'·'수정일'), 필드 생략 조립, 필터 UI |

### 2.5 등록 화면·중복 안내 [사실]

| 위치 | 내용 |
|---|---|
| F/`screens/BusinessProfileFormScreen.tsx:259-323` | 제출: 화면 검사 `validateForm` → 오류 map(`setErrors`), 서버 400 `INVALID_INPUT` fieldErrors → `fieldErrorMap`. **오류 칸으로 이동·초점 없음** |
| 같은 파일 `:216-219` | `unshownErrors` — 칸이 없거나 숨은 칸의 오류(국가·버전·숨은 번호·**개인일 때 법인번호**·숨은 사유·근거) |
| 같은 파일 `:524`, F/`lib/businessProfile.ts:182` | 구분 라디오는 `update({ businessType })`만 — **법인번호 폼 값은 남는다**(본문에서만 개인이면 null로 보냄). 다시 법인으로 바꾸면 옛 값이 되살아난다 |
| M/`domain/BusinessProfileRules.kt:41-42` | 개인 + 법인번호 → `NOT_ALLOWED`(서버 규칙) |
| F/`screens/BusinessProfileFormScreen.tsx:367-395,467-479` | 1단계 '등록 여부 확인' — 있으면 "이미 등록한 사업자입니다" + 상호·번호·등록 상태 + '정보 보기'. **가맹점 수·가맹점 등록 링크 없음** |
| 같은 파일 `:851-863` | 저장 시 중복 거절(`existing`) — 상호·번호 + '기존 사업자 상세 보기' |
| M/`application/provided/BusinessProfileQueryUseCase.kt:110-121` | `BusinessSummary` 4필드(businessId·businessName·registrationNumber·registrationStatus) — 번호 조회 항목·중복 `existing` 공용 |
| A/`adapter/integration/MasterResponseShape.kt:288-291,327-336,618-620` | `BUSINESS_SUMMARY` 4키(중복 `existing`), `BUSINESS_LOOKUP` 항목 = 4키 + `businessContractStatus`(FLOW-2d) |
| F/`screens/BusinessesScreen.tsx:505-535`, F/`App.tsx:198-201` | 상세 '이 사업자로 가맹점 등록'(OPERATOR·REGISTERED만) → `continueToMerchantRegistration`(내부 키는 가맹점 등록 메모리로만, 진행 중 등록이 있으면 확인/잠김 안내) |
| 성공 뒤 | `onSaved(reference)` → 호출자가 상세를 다시 읽는다(C-18). 완료 안내 없음 |

### 2.6 체크섬 불일치 번호 현황(정적 조사) [사실 — 근사]

검사식(국세청 사업자등록번호 검증번호): d1..d9 가중치 `1,3,7,1,3,7,1,3,5`의 곱의 합 + ⌊d9×5/10⌋ = S, 검증번호 d10 = (10 − S mod 10) mod 10.

조사(scratchpad 스크립트, 따옴표 안 10자리·`000-00-00000` 모양 리터럴, 같은 줄에 번호 관련 이름이 있는 것만 — 전화번호 10자리 오탐 일부 포함):

| 범위 | 체크섬 불일치 리터럴이 있는 파일 | 비고 |
|---|---|---|
| master-api `src/test` | 약 21~36개 | `1234567890`(최다), `7781234560`, `7781234567`, `9120000001`, `7780000001`, `7319024865` 등 |
| internal-admin `src/test`(Kotlin) | 약 19개 | 같은 번호들 |
| frontend `src/**/*.test.tsx`·fixture | 약 44개 | `1234567890`·`7781234560`(화면 시험은 API를 흉내 내므로 화면 사전 검사(§3.4)가 막는 시험만 교체 필수) |
| production(main) | 5개 | F/`lib/registrationNumber.ts`(주석 예), F/`uiref/data/modules.ts`·`uiref/features/MerchantWizard.tsx`(참고 시안 데이터), M/`BusinessProfileRequestParser.kt:368` `PLACEHOLDER_NUMBER`(규칙 자리값 — 체크섬 판정에 쓰지 않음), Demo seed `0000000000`은 **유효** |
| payment-api | 1~3개 | 사업자번호가 아닌 10자리(서명 벡터 등) 오탐 — 교체 대상 아님(S1-1에서 확인) |

- 서로 다른 불일치 번호 약 18~35개, 교체 대상 파일 합계 **약 80~110개**(정확한 목록은 S1-1 보고에 기록). 단순히 검증번호만 바꾸면 충돌하는 쌍이 있다(예 `7781234560`·`7781234567` → 둘 다 `7781234566`) → 교체표는 **서로 다른 번호를 서로 다른 유효 번호로** 대응시킨다(§3.6).
- **교체하지 않는 시험(의도된 Invalid Fixture)**: ① 지문 골든(`BusinessCommandFingerprintGoldenSpec`)처럼 배포 전 저장된 요청·이력을 고정하는 벡터 ② '이미 저장된 무효 번호 행'을 읽기·수정·등록 완료하는 시험(P-4 — 새로 만든다) ③ 체크섬 거절 자체를 시험하는 벡터. 이 셋은 이름·주석에 의도를 적는다(Test Fixture Policy).
- Demo DB: 사업자 6건 중 4건이 체크섬 불일치(D-GOV-030 대조 보고). **행은 그대로 둔다**(P-4).
- **Demo 실행 스크립트**(r1 MINOR-3 — rev 0.1 "harness에는 없음" 정정): `harness/e2e/merchant_code_e2e.py:229-237` `brn()`이 사업자를 만들 때 **이미 체크섬이 맞는 무작위 번호**를 만든다(교체 불요). S1 Demo 검증 목록에 이 e2e 실행을 넣는다(정규화·체크섬 뒤에도 생성 성공 확인). 그 밖 `harness/`·`docker/` 스크립트는 S1-1에서 다시 grep.

---

## 3. 설계 — S1 사업자등록번호 정규화·체크섬

### 3.1 정규화(ADMIN 입구) [결정 P-1·P-2 + 구현 관례]

- 위치: ADMIN 순수 함수 `RegistrationNumberInput.normalize(raw: String): String?` [구현 관례 — A/`application/` 안, Domain 아님(ADMIN에는 사업자 Domain이 없다)].
- **적용 시점 = Use Case 진입 직후, 감사 detail을 만들기 전·역할 검사 전**(r1 MAJOR-4 — §2.2 '감사 detail을 만드는 시점') [해석]:
  - 생성: `BusinessProfileService.execute`가 `PreDetail(request)`(`:58`)를 만들기 **전에** `request`를 정규화 값으로 다시 만든다(`Create.copy(registrationNumber = normalize(raw) ?: raw)` — 정규화 실패면 원 값을 두어 기존 형식 오류 경로(FORMAT·`brn=INVALID`)를 그대로 탄다).
  - 번호 조회: `BusinessLookupService.lookup`이 `maskedNumber(…)`(`:39`) **전에** 정규화.
  - 가맹점 번호 검색: `MerchantLookupService.searchByRegistrationNumber`가 마스킹(`:77-79`) 전에 정규화하고 **정규화 값으로 `criteria`를 다시 만들어** `gateway.search`(`:96`)에 넘긴다(원 criteria를 MASTER로 보내지 않는다).
  - web parser(`BusinessSearchBodyParser.lookupNumber`·`MerchantSearchBodyParser`·`BusinessProfileBodyParser`)는 지금처럼 원 문자열만 꺼낸다(정규화를 parser에 두지 않는 이유: parser 실패 경로의 '시도' 감사 규칙(`MerchantSearchBodyParser.kt:16`)을 바꾸지 않기 위해).
  - 결과: FORBIDDEN·RATE_LIMITED·INVALID_INPUT·OK 모든 감사 행이 정규화 값 마스킹(`brn=123*******`)으로 남는다(T1-06b).
- 제거 문자 [구현 관례 — 제안 BR-BIZ-439]: `-`(U+002D), ASCII 공백 U+0020, 탭 U+0009 — **위치와 개수 무관**하게 모두 제거. 그 밖 문자(전각 숫자·전각/긴 하이픈 U+2010~2015·U+FF0D·NBSP U+00A0 등)는 제거하지 않는다 → 결과가 10 ASCII 숫자가 아니면 **FORMAT**(BR-BIZ-002의 fail-closed 취지 유지 — 다른 표기를 숫자로 바꾸지 않는다).
- 정규화 전 길이 상한 20자(넘으면 FORMAT, 제거하지 않음) [구현 관례 — 본문 16 KiB 상한 안에서 비정상 입력 처리 비용 고정].
- 정규화 결과만 그 뒤 모든 단계에 쓴다: 형식·체크섬 판정, 감사 `maskedNumber`, MASTER 본문, 로그. 번호 공유 버킷은 **계정별**(`RegistrationNumberBudget.kt:20` — 번호 값과 무관)이라 정규화의 영향을 받지 않는다(r1 MINOR-13). **원 입력은 어디에도 남기지 않는다**(감사·로그·오류에 값 없음 — BR-BIZ-032·037).
- 멱등(P-2): ADMIN이 MASTER에 정규화 값을 보내므로 MASTER `admin_request` 지문은 정규화 값 기준이다. 같은 `submissionId`로 `123-45-67891`과 `1234567891`을 보내면 **같은 요청(재생)**, 다른 키로 보내면 UNIQUE가 하나만 남긴다(BR-BIZ-003). MASTER 지문 함수는 바꾸지 않는다(T1-12).
- MASTER: **변경 없음**(P-1 — 계약 불변). MASTER는 여전히 10 ASCII 숫자만 받고 하이픈 입력은 400이다(BR-BIZ-002는 MASTER 경계에서 그대로 참, ADMIN 경계에서 부분 대체 — §8.3).
- 지표 [구현 관례]: `paycore.admin.ops.registration_number_normalized{path=create|lookup|merchant_search}` — 원 입력이 정규화로 바뀐 횟수(값·길이 없음).

### 3.2 체크섬 — 어디서 판정하는가 [해석]

| 안 | 내용 | 판단 |
|---|---|---|
| (A) | 값 객체 생성자(init)에 체크섬 | **비채택** — 저장 행 복원(`MasterPersistenceMapper.kt:46`)·조회·감사가 같은 생성자를 쓴다. 기존 무효 번호 행(Demo 4건)을 읽는 순간 결함이 되어 P-4('이미 저장된 번호 인정')를 어긴다 |
| **(B)** | **'새 번호 받아들이기'에만 체크섬**: 값 객체에 순수 판정 `hasValidCheckDigit()` + `newInputErrorOf(raw)`(형식 → 체크섬 순, 불일치 FORMAT)를 두고, MASTER **생성 parser**(`BusinessProfileRequestParser.create`)가 `errorOf` 대신 `newInputErrorOf`를 쓴다. Domain **생성 factory**(`Business.createDraft`·`createRegistered`)가 같은 판정을 재검사(C-16 관례 — 위반은 결함 `BusinessProfileRuleViolation`, 저장 거절 아님). 복원·수정·등록 완료·중요정보 변경은 판정하지 않는다 | **채택** |
| (C) | ADMIN에서만 판정 | 비채택 — MASTER가 권위(다른 호출자·테스트 경로가 우회) |

- `BusinessProfileRules.validate`에는 넣지 않는다 [해석] — 그 함수는 update·complete에서도 돌고(번호 자리 `PLACEHOLDER_NUMBER`), 등록 완료는 저장된 번호(P-4 예외)라 판정 대상이 아니다. 따라서 **기존 임시저장의 등록 완료는 번호를 다시 보지 않는다**(본문에 번호가 없다 — §2.1).
- **ADMIN 복제 판정도 둔다** [해석]: `BusinessProfileInputRules`(생성)·번호 조회·가맹점 번호 검색이 MASTER 호출 **전에** 같은 판정 → 버킷·MASTER 호출 없이 400(oracle 규칙 BR-BIZ-037 '호출 전 형식 검사'와 같은 자리).
- 동일성 고정(r1 MINOR-1 — rev 0.1 "같은 벡터 파일을 읽는다"는 사실과 다름: 선례 `BusinessCardNumberVectors.kt`(A)·`CardNumberVectors.kt`(M)는 **각 앱의 복제 목록**이다) [구현 관례]: 선례대로 **세 곳 복제 목록**(M `RegistrationNumberChecksumVectors.kt`, A `RegistrationNumberChecksumVectors.kt`, F `lib/registrationNumber.vectors.ts`) + 각 목록의 **같은 내용 대조 시험**. 직렬화(r2 ②): 항목마다 `valid|<번호>` 또는 `invalid|<번호>`, **고정 순서**(목록에 적힌 순서), `\n`으로 이음(끝 줄바꿈 없음), UTF-8 바이트 → SHA-256 소문자 16진. 세 시험(M·A·F)은 **같은 상수 해시 문자열 하나**를 단언한다(한쪽 목록만 바뀌면 그 시험이 RED). 앱 사이 공유 리소스 파일은 빌드 경계(모듈별 `src/test/resources`)를 넘으므로 쓰지 않는다.
- **불변식(r1 MAJOR-3)** [해석 — 제안 BR-BIZ-455]: 체크섬은 **새 입력 사전 검사(`hasValidCheckDigit`)에서만** 쓴다. 저장된 번호를 다루는 곳 — MASTER 값 객체 생성자·`errorOf`(복원·조회 parser가 Q-GUIDE-14 답 전까지 씀)·DB CHECK, ADMIN 응답 모양 `REGISTRATION_NUMBER`(`MasterResponseShape.kt:100` — 목록·상세·중복·가맹점 응답 공유), 화면 `isRegistrationNumber`·`displayRegistrationNumber`(`lib/registrationNumber.ts:10,46` — 표시) — 는 **형식(10 ASCII 숫자)만** 본다. 체크섬을 여기에 넣으면 기존 무효 번호 사업자의 목록·상세가 503이 되거나 하이픈 표시가 깨진다. 화면 사전 검사는 새 함수 `isNewRegistrationNumber = isRegistrationNumber && hasValidCheckDigit`로 분리한다.
- MASTER 조회 parser(`BusinessLookupRequestParser`·`MerchantSearchRequestParser`)의 체크섬 적용 여부는 **Q-GUIDE-14 답에 따른다**(§3.3).
- Demo seed: `0000000000`은 유효 → seed 동작 불변. KDoc "형식만 검사된다"는 "형식·검증번호 검사(가중합 0)"로 고친다.
- 체크섬은 진위 확인이 아니다(P-6): 진위확인 상태(`verification_status = NOT_CHECKED`, BR-BIZ-013)는 바뀌지 않는다. 화면 문구에도 '확인됨'·'유효한 사업자' 같은 말을 쓰지 않는다(§3.4).

### 3.3 번호 조회의 체크섬 — 저장된 무효 번호와 충돌 [질문 Q-GUIDE-14]

- [결정] P-5 "번호 조회는 호출 전 형식 오류". [결정] P-4 "이미 저장된 번호는 인정".
- [사실] 번호 조회는 3경로(등록 1단계 '등록 여부 확인', 사업자 목록 번호 조회, 가맹점 번호 검색 — 가맹점 등록 ①도 같은 API)다. **체크섬 불일치 번호를 조회에서 형식 오류로 막으면, 이미 저장된 무효 번호 사업자(Demo 4건)는 번호로 찾을 수 없다**(상호 검색·목록으로만 찾는다).
- 등록 1단계 영향(r1 MINOR-10 보강): 무효 번호는 어차피 새로 등록할 수 없다(P-3). 다만 **기존 무효 번호와 같은 번호를 다시 등록하려는 사람은 ⑬ 중복 안내(가맹점 수·'이 사업자로 가맹점 등록') 대신 형식 오류를 본다** — 기존 사업자가 있다는 사실을 등록 화면에서 알 수 없다.
- 찾기 경로 영향: 사업자 목록 번호 조회·가맹점 번호 검색으로 찾을 수 없고, **가맹점 등록 ①에서 번호로 사업자를 고를 수 없다**(대신 사업자 상세의 '이 사업자로 가맹점 등록'은 그대로 된다 — 상세 진입은 상호 검색·목록).
- 질문 Q-GUIDE-14(§10): 권장 = **모든 번호 조회에 적용**(답 문언 그대로, oracle 입력 규칙 하나, 운영에는 무효 번호 행이 생기지 않음 — Demo 4건은 상호 검색으로). 대안 = 등록 1단계 '등록 여부 확인'만 체크섬, 찾기 경로는 형식만(저장된 무효 번호도 번호로 찾음).
- 답 전까지: S1의 생성 경로(P-1~P-4·P-6)는 진행한다. 조회 경로는 **정규화만** 먼저 넣고(P-1 — 답과 무관), 체크섬은 답을 받은 뒤 넣는다(S1-3b).

### 3.4 오류 모양·화면 [구현 관례 + 해석]

- 오류 code: **기존 `registrationNumber` `FORMAT`을 그대로 쓴다**(새 code 없음) [구현 관례 — 제안 BR-BIZ-441]. MASTER `BusinessFieldErrorCode`(M/`domain/BusinessFieldError.kt:10-25`)·ADMIN fieldErrors 모양·골든 불변. oracle 관점에서도 '형식 오류' 하나로 묶인다(값·이유 미반환).
- 감사 detail [해석 — 제안 BR-BIZ-442]: `BusinessAudit.maskedNumber(normalized, checksum: Boolean)`로 경로가 체크섬 적용 여부를 넘긴다 — **생성 = true**, 번호 조회·가맹점 번호 검색 = **Q-GUIDE-14 답에 따름**(답 전 false). 적용 경로에서 불일치면 `brn=INVALID`(형식 오류와 같은 값 — BR-BIZ-032 확장), 그 밖은 정규화 값 10자리면 `brn=123*******`. 생성 경로는 PreDetail(역할 검사 전)이 이 함수를 쓰므로 체크섬 불일치 번호로 온 FORBIDDEN 행도 `brn=INVALID`다(번호를 판정 전에 남기지 않는 쪽 — fail-closed).
- 화면: 새 입력 칸(등록 1단계·등록 폼)은 `isNewRegistrationNumber`(형식 + 체크섬 — 복제 벡터 시험), 찾기 칸(사업자 목록 번호 조회·가맹점 번호 검색 F/`MerchantsScreen.tsx:558-587`·가맹점 등록 ①)은 Q-GUIDE-14 답에 따라 같은 함수 또는 기존 `isRegistrationNumber`. 화면은 입력을 알고 있으므로 문구를 나눈다: 10자리가 아니면 기존 "사업자등록번호는 숫자 10자리입니다.", 10자리인데 체크섬 불일치면 **"사업자등록번호의 검증번호가 맞지 않습니다. 번호를 다시 확인하세요."**(진위 확인 아님 — '유효'·'확인됨' 문구 금지). 서버 400 FORMAT도 같은 규칙으로 문구를 고른다(보낸 번호가 화면 상태에 있을 때).
- 사전 검사에 걸리면 번호 조회 API를 부르지 않는다(감사·버킷 소모 없음 — 기존 형식 오류와 같음).

### 3.5 '중요정보 변경의 새 번호' [해석 — 제안 BR-BIZ-443]

[사실 §2.1] 지금은 번호 변경 경로가 없다. 이번에는 코드 변경이 없고, 대장에 "번호 정정 기능(TBD-04·05)이 생기면 그 새 번호에도 P-1 정규화·P-3 체크섬을 적용한다"를 남긴다. 중요정보 변경 승인 요청의 다른 필드(법인등록번호 13자리 등)는 이번 범위가 아니다(⑨⑩은 사업자등록번호만 — 법인번호 정규화가 필요하면 별도 결정, §11).

### 3.6 Demo 시드·테스트 번호 교체 [결정 P-6 + 구현 관례]

- 교체표(S1-1 산출물): 불일치 번호마다 **앞 9자리는 유지하고 검증번호만 고친 값**을 우선, 같은 시험 묶음 안에서 충돌하면 9번째 자리를 바꿔 다시 계산한다. 교체표는 `src/test`의 Named Fixture 상수(`TestRegistrationNumbers` — 업무 의미가 드러나는 이름, 예 `VALID_INDIVIDUAL`·`VALID_OTHER`·`LEGACY_CHECKSUM_INVALID`)로 모으고 시험이 상수를 쓰게 바꾼다 [구현 관례 — 반복 생성 로직은 Fixture로].
- S1-1은 **행동 변경 없는 시험 데이터 교체만**(체크섬 규칙 전) — 교체 뒤 기존 시험 전부 통과가 RED 전 기준선이다. 기대값을 바꾸는 시험(골든 지문 등)은 교체하지 않는다(§2.6).
- frontend 참고 시안(`uiref/`)·주석 예(`lib/registrationNumber.ts`)의 번호도 유효 값으로 바꾼다(화면에 보이는 예가 거절되는 번호이면 안 됨).
- Demo DB 기존 4건은 건드리지 않는다(P-4). Demo 반영 뒤 시나리오는 유효 번호로 새 사업자를 만든다(Demo 스크립트: `harness/e2e/merchant_code_e2e.py` `brn()`은 이미 유효 번호 생성기 — 교체 불요, §2.6. 그 밖은 S1-1에서 grep).

### 3.7 배포·위험

- 배포 단위: MASTER(생성 parser·Domain)·ADMIN(정규화·복제 판정)·화면 **같은 배포 단위**. 순서 의존: ADMIN만 먼저 올라가면 ADMIN이 막으므로 안전, MASTER만 먼저면 화면·ADMIN이 400을 받는다(같은 단위로 묶어 과도기 없음).
- **배포 경계 재전송 위험** [해석]: 배포 전에 체크섬 불일치 번호로 보낸 생성이 결과 불명(화면 잠금)이면, 배포 뒤 같은 `submissionId` 재전송이 ADMIN·MASTER 사전 검사에서 400이 되어 **저장된 결과(성공일 수 있음)를 재생하지 못한다.** 재생 순서를 바꾸는 설계(지문 조회 → 판정)는 C-16(parser는 Use Case 전) 관례와 충돌하고 이점이 작아 택하지 않는다.
- **배포 전 점검 절차**(r1 MAJOR-2 — rev 0.1 기준 "REQUESTED 뒤 최종 행 없음"은 틀림: `OUTCOME_UNKNOWN`·`BUSY`도 최종 행을 쓴다, §2.2) — 읽기 전용 점검 SQL 두 개, **DB별로 따로 실행하고 결과를 사람이 대조**(cross-DB 조인 없음): ADMIN `apps/internal-admin/src/main/resources/db/recovery/admin/business-create-unresolved-inspect.sql`(ADMIN에는 아직 `db/recovery/`가 없다 — MASTER `db/recovery/master/` 선례로 새로 둔다), MASTER `db/recovery/master/business-create-request-inspect.sql`(멱등키 목록을 입력으로) [구현 관례]:
  1. ADMIN `admin_audit_event`에서 action `BUSINESS_CREATE`, correlation `mos.%`를 correlation별로 묶어 **마지막 행**(순서 = `occurred_at`(DATETIME(3)), 같으면 PK `event_id` — 색인 `ix_admin_audit_event_time (occurred_at, event_id)`, r2 ⑦)의 result_code가 `OUTCOME_UNKNOWN`·`BUSY`이거나, `REQUESTED`만 있고 그 뒤 `OK`·`REJECTED`·`INVALID_INPUT`·`KEY_REUSED` 행이 없는 correlation을 뽑는다(최근 7일 — Demo 값).
  2. 같은 건을 MASTER `admin_request`(operation `CreateBusiness`, 계정 이름공간 멱등키 — `BusinessProfileService.kt:156-160`)와 대조한다. MASTER의 PENDING 예약은 업무 효과와 **같은 TX**라 커밋된 행은 결과가 확정된 행(SUCCESS·REJECTED)뿐이다(r2 ⑦) → 분류는 **'행 있음(SUCCESS/REJECTED) — 화면 재전송으로 재생 가능' / '행 없음 — MASTER 미도달 또는 rollback'** 둘이다.
  3. 대상 건의 detail `brn=…`는 마스킹 값이라 체크섬을 판정할 수 없다 → **대상이 1건이라도 있으면 배포 전에 그 운영자가 화면에서 재전송해 닫거나(현행 경로), 결과를 확인해 화면 잠금을 버리게 한다.** 0건이면 배포.
  4. **배포 직전에 1~3을 다시 실행해 0건을 확인한다**(r2 ⑥) — 가능하면 먼저 ADMIN 사업자 등록 작업을 멈추게 알리고(운영자 공지, Demo는 사용자에게) 그 뒤 실행해, 점검과 배포 사이에 새 결과 불명 건이 생기지 않게 한다.
  - Demo 반영 절차(Coordinator 체크리스트)에 1~3을 넣는다. 운영은 LIVE Gate(같은 절차).
- 남는 위험(§12 #3): 점검을 건너뛰어 재전송이 400이 되면, MASTER에 성공한 생성(**DRAFT 또는 REGISTERED 사업자 행**)이 있는데 화면은 형식 오류를 보인다. 사업자는 지워지지 않으므로(삭제 경로 없음) 운영자가 같은 번호로 다시 시도하면 형식 오류(체크섬) — 기존 사업자는 상호 검색으로 찾아 이어서 입력한다. 정리(DRAFT 삭제)는 하지 않는다(기능 없음 — BR-BIZ-004 정정 정책 TBD-04·05).
- 실제 발급 번호 중 체크섬 예외가 있는지는 확인하지 않았다 — 운영 전 근거 확인은 LIVE Gate 항목(사용자 결정 ⑩ '새 입력부터 거절' 자체는 유지).

---

## 4. 설계 — S2 목록 정렬·검색 조건

### 4.1 정렬 [결정 P-7 + 구현 관례]

- 요청 필드(ADMIN·MASTER 같음): `sort` ∈ `CREATED_AT` | `UPDATED_AT` | `DISPLAY_NAME`, `direction` ∈ `ASC` | `DESC`. 둘 다 선택, 없으면 **`CREATED_AT` `DESC`**(최초 저장일 최신순). 한쪽만 오면 400 [구현 관례].
- 정렬 열·동률 처리: `(정렬 열, business_id)` 같은 방향 — 유일·안정. 지금의 `business_id DESC`는 ULID 생성 시각 순이라 `created_at DESC`와 거의 같지만 완전히 같지는 않다 → **기본 정렬을 `(created_at, business_id) DESC`로 바꾼다** [해석 — 제안 BR-BIZ-445, 화면에 보이는 '최초 저장일' 순서와 정확히 맞춤].
- 상호 정렬 = `display_name`의 **문자 코드 순**(`utf8mb4_0900_bin` — 한글은 가나다 순, 영문은 대문자가 소문자 앞, 숫자·영문이 한글 앞) [해석 — 제안 BR-BIZ-444, 화면 정렬 선택지 이름은 '상호 가나다순/역순'이 아니라 '상호 오름차순/내림차순'].
- 화면: 정렬 선택 1개(6가지 — '최초 저장일 최신순·오래된순', '수정일 최신순·오래된순', '상호 오름차순·내림차순'). 바꾸면 새 검색(첫 쪽)이다 [구현 관례]. 표 머리 클릭 정렬은 두지 않는다(기준 3개만 — Q-GUIDE-12a 답).

### 4.2 커서 [구현 관례 — Reviewer 확인]

| 안 | 내용 | 판단 |
|---|---|---|
| (a) | `after` = 사업자 키 그대로, MASTER가 그 사업자의 현재 정렬 값을 읽어 이어 감 | 비채택 — 수정일·상호는 바뀌는 값이라 기준 사업자가 수정되면 다음 쪽이 처음부터 다시 나온다(중복 다량) |
| **(b)** | **값 커서**: `next` = `<사업자 키>.<v>.<s>.<d>.<base64url(k)>` — `v` = `1`, `s` = `C`·`U`·`N`(정렬), `d` = `A`·`D`(방향), `k` = 그 행의 정렬 값 바이트(시각은 UTC epoch ms 10진 ASCII, 상호는 **원문 UTF-8 바이트** — JSON을 쓰지 않아 이스케이프 팽창이 없다) | **채택** |

- **길이 상한(r1 MAJOR-1)** [구현 관례 — 최장 기준 계산]: 상호는 최대 100 code point(M/`domain/DisplayName.kt:24` `MAX_CODE_POINTS`), UTF-8 최대 4바이트 → `k` ≤ 400바이트 → base64url(패딩 없음) ≤ ⌈400×4/3⌉ = 534자. 시각 `k`는 13자 → 18자. 커서 전체 ≤ 30(사업자 키) + 1 + 1 + 1 + 1 + 1 + 1 + 1 + 534 = **571자**. 상한은 여유를 두어 **1,024자**: ADMIN 모양 `^biz_<ULID>\.1\.[CUN]\.[AD]\.[A-Za-z0-9_-]{1,987}$`(앞 고정부 37자 + 987 = **1,024자** — MASTER 전체 상한과 같음, r2 ③; 구현은 정규식과 별도로 전체 길이 ≤ 1,024도 검사), MASTER는 **base64 해독 전에** 전체 길이 ≤ 1,024·각 조각 형식을 검사하고, 해독 뒤 `k`가 정렬 종류의 값 규칙(시각 = 0..253402300799999 정수, 상호 = `DisplayName.errorOf == null`)을 만족해야 한다.
- **해독 엄격성(r2 ④)** [구현 관례]: base64url은 패딩(`=`) 없는 **정규형만**(길이 mod 4 = 1 거절, 마지막 문자의 남는 비트가 0이 아니면 거절 — 다시 인코딩한 값이 입력과 같아야 함). UTF-8은 **엄격 디코더**(`CodingErrorAction.REPORT` — 잘못된 바이트·서로게이트 조각이면 400, 대체 문자 U+FFFD로 바꾸지 않음). 시각 값은 10진 ASCII 숫자, **앞자리 0 없음**(`0` 자체만 예외). 어느 하나라도 어긋나면 400. ADMIN 본문 상한(16 KiB)·감사 detail에는 영향 없음(감사에는 사업자 키만).
- MASTER가 만들고 MASTER가 해석한다. 요청 `after`의 `s`·`d`가 요청 정렬과 다르거나, 길이·조각 형식·`v` 모름·base64 오류·`k` 규칙 위반이면 400 `REQUEST_MALFORMED` [구현 관례].
- keyset: DESC는 `k < :k OR (k = :k AND business_id < :id)`, ASC는 반대(행 값 비교 대신 풀어 쓴 OR — MySQL 색인 범위 사용 관례) [구현 관례].
- ADMIN은 커서를 **불투명**하게 다룬다: 위 모양만 검사하고 그대로 넘긴다. 감사 `after`에는 **앞의 사업자 키만** 남긴다(지금과 같은 값 — 상호 원문이 들어 있는 뒤 조각은 감사·로그에 남기지 않는다, C-13·BR-BIZ-043) [구현 관례].
- 커서에 상호 원문이 들어간다: 화면 메모리(App)·요청 본문에만 있고 URL·브라우저 저장소에 두지 않는다(목록 메모리 규칙 그대로). 상호는 목록 응답에 이미 보이는 값이다 [해석].
- 응답 모양: MASTER `next`·ADMIN `BUSINESS_LIST` `"next"`가 `opt(BUSINESS_ID)` → `opt(CURSOR)`로 바뀐다 → **골든 v4**(v3 파일 보존 — B3 선례, S3 변경과 같은 v4 — §9 배포 단위). ADMIN 모양은 **새 커서 모양만** 통과시킨다: MASTER가 옛 모양 `next = biz_…`(`.` 조각 없음)를 주면 해석 불가 503(fail-closed — 같은 배포 단위라 정상 경로에서는 나오지 않음) (r1 MINOR-5 — rev 0.1 T2-11 문구 모순 정리).
- **'더 보기' 400 처리(r1 MINOR-4 — Coordinator 결정)**: 지금은 '더 보기' 실패에 오류 문구만 보인다(F/`screens/BusinessesScreen.tsx:177-191` `runSearch` → `fail(e)`). 바뀐 뒤: append 요청이 **400**(옛 커서 — 쪽 중간에 배포, 변조·만료 커서, 영업 담당자 참조 만료 §4.3)이면 화면이 **같은 조건·정렬로 첫 쪽을 다시 읽고**(감사 1행 더 — 호출 1회 = 1행 규칙 그대로) 안내 "목록 기준이 바뀌어 처음부터 다시 불러왔습니다."를 보인다. 영업 담당자 참조 만료가 원인일 수 있으므로 다시 읽기 전에 후보 목록을 다시 받고, 고른 운영자의 **표시명과 정확히 같은 후보가 꼭 1명일 때만** 그 새 참조로 다시 고른다. 0명이거나 2명 이상(동명이인 — 표시명만으로는 같은 사람인지 알 수 없다)이면 조건을 '전체'로 되돌리고 안내 "선택한 영업 담당자를 다시 골라 주세요."를 더한다(r2 ⑤). 첫 쪽 다시 읽기도 400이면 기존 오류 문구(반복 없음 — 1회만). 400 밖(429·503)은 지금 처리 그대로 [구현 관례].
- 동시 변경 [해석]: 값 커서는 쪽 사이에 정렬 값이 바뀐 행을 **건너뛰거나 한 번 더** 보일 수 있다(예: 수정일 내림차순에서 2쪽을 읽기 전 수정된 행은 맨 위로 가서 이번 '더 보기'에 다시 나오지 않는다). 목록은 표시용이고 감사 키 행이 실제로 돌려준 사업자를 기록하므로(BR-BIZ-408) 허용한다. 화면 '다시 읽기'(`reloadList`)는 같은 정렬로 첫 쪽부터 다시 읽는다.

### 4.3 검색 조건 [결정 P-8 + 해석]

| 조건 | 요청 필드 | MASTER 판정 | 성격 |
|---|---|---|---|
| 수정일 기간 | `updatedFrom`·`updatedTo` | KST 달력 날짜 `yyyy-MM-dd`(실재 날짜, from ≤ to, to는 그 날 끝 포함) → `updated_at` 범위. 최초 저장일과 같은 규칙 | [구현 관례] |
| 계약 상태 | `contractStatus` | 값 하나: `NONE` · `INTAKE_CONSULTING` · `INTAKE_DOCUMENT_RECEIVED` · `INTAKE_COMPLETED` · `INTAKE_REJECTED` · `CONTRACT_NOT_YET_EFFECTIVE` · `CONTRACT_ACTIVE` · `CONTRACT_SUSPENDED` · `CONTRACT_TERMINATED` · `CONTRACT_EXPIRED` — **목록 '계약 상태' 칸(`contractSummary`)과 같은 값**(§4.4) | [해석] |
| 영업 담당자 | ADMIN 화면 본문 `salesManager` = `MINE` 또는 불투명 참조 `salesManagerRef`; ADMIN→MASTER `salesManager` = `admin:adm_<ULID>` | 현재 배정 행(`effective_to IS NULL`)의 `manager_ref` 일치(EXISTS). 종료된 배정은 보지 않는다 | [해석] |

- '수정일' = `business.updated_at` [해석 — 제안 BR-BIZ-447]: 기본정보 저장·등록 완료·중요정보 변경 반영 때 바뀐다. **영업 담당자 배정(사업자 version 불변 — BR-BIZ-419)·계약 접수/계약 사건은 '수정일'을 바꾸지 않는다**(목록 '수정일' 칸·상세 '수정'과 같은 값). 화면 필터 이름 '수정일'은 칸 이름과 같게 둔다.
- '내 담당' [해석]: ADMIN이 조회자 세션 계정으로 `admin:<actorId>`를 만든다(화면은 계정 키를 모른다 — D-GOV-024 ②). APPROVER도 쓸 수 있다(영업 담당자는 OPERATOR만 배정되므로 결과가 대개 0건 — 막지 않음).
- 다른 운영자 선택 [구현 관례 — 제안 BR-BIZ-448]: 영업 담당자 후보 API(활성 OPERATOR 표시명)의 불투명 참조를 쓴다. 대응표는 **새 쓰임새 `SalesManagerReferences.Purpose.LIST_FILTER`(별도 세션 속성)** — 등록 폼의 `REGISTRATION` 참조를 무효화하지 않게(B4 BR-BIZ-421 '별도 대응표' 선례). 참조를 풀 수 없으면 400(MASTER 미호출, 감사 없음 — 형식 오류 규칙).
- 참조 수명(r1 MINOR-7): 공용 규칙 TTL 30분(`SalesManagerReferences.kt:9` — `OperatorReferenceTable`), 후보를 다시 받으면 옛 참조 무효. 그래서 같은 조건으로 '더 보기'·다시 읽기를 하는 중에도 400이 날 수 있다 → 화면 처리는 §4.2 '더 보기 400 처리'(후보 다시 받기 + 조건 재선택 안내). 첫 검색에서 400이면 같은 안내로 후보를 다시 받게 한다. 비활성이 된 옛 담당자·'Demo seed'로는 거를 수 없다(후보에 없음 — §11 후속 후보).
- 대표자명 검색은 없다(P-8).
- 기존 '사업자등록번호 필드 없음'(C-6) 유지.

### 4.4 계약 상태 조건 — SQL 판정과 Domain 판정의 동일성 [해석 — Reviewer 중점]

[사실 §2.4] 계약 상태는 저장 열이 없고 시각에 따라 바뀐다(효력 전 → 유효 → 만료). 저장 열(비정규화)은 시간 경과 전이를 따라가지 못한다.

| 안 | 내용 | 판단 |
|---|---|---|
| **(a)** | jOOQ가 같은 판정을 SQL 식으로 만든다(판정 시각 `:at` 매개변수): 최신 계약(계약 순번 최대)이 있으면 — 해지 사건 있음 → `TERMINATED`, 마지막 버전 `end_date`가 있고 `:at' ≥ (end_date + 1일) 00:00 KST` → `EXPIRED`, 해지 외 마지막 사건이 정지 → `SUSPENDED`, `:at' < 첫 버전 starts_at` → `NOT_YET_EFFECTIVE`, 그 밖 `ACTIVE`(`:at'` = `GREATEST(:at, 마지막 사건 시각)` — `judgedAt`); 계약이 없으면 최신 접수 건 상태; 둘 다 없으면 `NONE` | **채택** |
| (b) | 읽은 뒤 Application에서 거름 | 비채택 — keyset 쪽 크기를 지킬 수 없고 조건에 맞는 행이 드물면 무한정 읽는다 |
| (c) | 저장 열 + 배치 갱신 | 비채택 — 만료·효력 시작이 시각 경과로 바뀌어 배치 사이 틀린 값 |

- (a)안은 조회 전용 SQL에서 Domain 계산 상태를 재현한 선례가 있다(ACQ-VIEW-001 §4.3 — 레코드 `status`를 SQL로 계산하되 `RecordResultRule.status`와 같은 정의, r1 MINOR-8).
- 만료 순간 SQL 식(r1 MINOR-8) [구현 관례]: Domain `expiresAt = (end_date + 1일) 00:00 KST`(M/`domain/BusinessContractVersion.kt:45`)를 **고정 +09:00**으로 `TIMESTAMP(end_date + INTERVAL 1 DAY) - INTERVAL 9 HOUR`(저장 UTC)로 쓴다 — V21 `ck_bcv_shape`의 `starts_at = TIMESTAMP(start_date) - INTERVAL 9 HOUR` 선례. **`CONVERT_TZ` 금지**(서버 시간대표 의존).
- 동일성 고정: `MasterSqlText.maskedPersonName` ↔ `BusinessPiiMask.name` 대조 시험(`BusinessReaderSpec`) 선례처럼 **SQL 판정 = `BusinessContractSummary.of` 대조 시험**(T2-06 — 상태 전 경우 × 경계 시각 ±1ms × 판정 시각보다 늦은 사건).
- 같은 판정 시각: Query Service가 **조회 전에** `at`(ms)을 정해 Reader에 넘기고, 같은 `at`으로 칸 값을 계산한다(지금은 조회 뒤 `clock.now()` — `BusinessProfileQueryService.kt:59`, 순서를 바꾼다) [구현 관례]. **`at`과 스냅샷 사이 커밋된 사건**(정지·해지가 `at`보다 늦은 시각으로 기록 — r1 MINOR-8): SQL과 Domain 모두 `judgedAt = max(at, 마지막 사건 시각)`을 쓰므로 같은 스냅샷이면 같은 값이다. 스냅샷(REPEATABLE_READ 첫 읽기) 뒤 커밋은 둘 다 보지 않는다 → 칸과 조건이 일치(T2-06·07에 이 경우 추가).
- 갱신할 문장: M/`application/provided/BusinessContractSummary.kt:10`·M/`adapter/query/JooqBusinessDirectoryReader.kt:33` KDoc("SQL이 만들지 않는다"), ADMIN-BIZ-UI-FB-001 B2 명세 §4B.4 해당 문장 → "칸 값은 Domain 계산, 검색 조건은 같은 판정의 SQL(대조 시험 고정 — BIZ-GUIDE-ALIGN-001 §4.4)".
- 어긋남 방어 [해석]: 조건에 걸려 나온 행의 Domain 계산 값이 조건과 다르면 행은 그대로 돌려주고(칸은 Domain 값 — 표시 진실은 Domain) WARN + 지표 `business_list_contract_filter_drift`(label 없음)를 남긴다. 결제·정산 효과 없음(BR-BIZ-313 — 표시용).
- 비용: 쪽마다 상관 하위 질의(최신 계약·사건·버전·접수 건). Demo 규모는 문제 없음, LIVE Gate에서 EXPLAIN·지연 기록(L-11 선례 — 운영 준비 완료 아님).

### 4.5 색인·DDL [구현 관례]

- MSQL/`V31__business_list_sort_filter.sql`: `ALTER TABLE business ADD INDEX ix_business_updated_id (updated_at, business_id), ALGORITHM = INPLACE, LOCK = NONE;` + `ALTER TABLE business_sales_manager ADD INDEX ix_bsm_manager_current (manager_ref, current_key), ALGORITHM = INPLACE, LOCK = NONE;`(V15 (4) 선례 — 온라인 색인, 데이터 변경 없음). 권한 변경 없음(SELECT 이미 있음 — S2-1에서 V30 확인).
- 상호·최초 저장일 정렬은 기존 `ix_business_name_id`·`ix_business_created_id`. 조건 + 정렬 조합의 filesort는 L-11 그대로(LIVE Gate EXPLAIN).
- 복구(r1 MINOR-9 — 두 ALTER는 문장마다 암묵 commit이라 **원자적이지 않다**, V29 머리 주석 선례): `db/recovery/master/business-list-v31-{inspect,revert}.sql` — inspect는 `information_schema.statistics`로 두 색인 각각의 존재를 보여 주고(부분 실패 = 하나만 있음), revert는 있는 색인만 지운다 — 선례 `business-contacts-v28-v29-revert.sql:65`처럼 `information_schema` 조건으로 `ALTER … DROP INDEX …` 또는 `DO 0`을 고르는 PREPARE 문(재실행 안전), 그 뒤 `flyway_schema_history` V31 실패 행 처리(선례 절차 그대로). 데이터 변경이 없어 precheck는 불요 [구현 관례].

### 4.6 목록 감사 detail 확장 [해석 — 제안 BR-BIZ-449]

B3 detail(고정 key 순서, `;` 구분, 값 문자 `[A-Za-z0-9_:.,*-]`, 500자)에 키를 더한다 — **기존 키의 상대 순서·값은 유지하고, 새 키는 `to`와 `after` 사이에 넣는다**(r1 MINOR-13 문구 정정):

`name=Y;nameLen=2;type=-;status=REGISTERED;from=-;to=-;ufrom=2026-11-01;uto=-;contract=CONTRACT_ACTIVE;sm=MINE;sort=UPDATED_AT;dir=DESC;after=biz_…;limit=20;count=20;more=Y`

| key | 값 |
|---|---|
| `ufrom`·`uto` | `yyyy-MM-dd` / `-` / `INVALID` |
| `contract` | 열거 값 / `-` / `INVALID` |
| `sm` | `MINE` / `adm_<ULID>`(풀린 계정 키 — 서버 감사 안에서만, 화면 미노출) / `-` / `INVALID`(참조 실패 — FORBIDDEN 행에서만 나올 수 있음) |
| `sort`·`dir` | 열거 값(없으면 기본 `CREATED_AT`·`DESC`) / `INVALID` |
| `after` | 커서 앞 사업자 키 / `-` / `INVALID` |

- [해석] 운영자 계정 키는 사업자 개인정보가 아니며 감사 행 `actor_id`와 같은 종류의 내부 식별자다. 상호 원문·커서 뒤 조각·대표자 이름은 넣지 않는다. 최장 길이 약 330자(< 500).
- 감사 단위·실패 처리·키 행은 B3 그대로(BR-BIZ-409~411).

### 4.7 화면 [구현 관례]

- 필터: '계약 상태'(목록 칸과 같은 이름의 선택 1개 — 접수 상태는 목록 칸의 '계약 진행 · 상담 중' 접두로 구분 — S2·S3 구현 기록 ③), '영업 담당자'(선택: 전체 / 내 담당 / 후보 목록 — 후보는 처음 열 때 한 번 읽음), '수정일'(시작·끝 날짜 — '최초 저장일'과 같은 모양). 번호 조회 입력 시 다른 조건 비활성(기존)은 새 조건에도 적용.
- 정렬 선택(§4.1)은 필터 줄 끝. 빈 조건은 키 생략(기존 BIZ-3 리뷰 1).
- `reloadList`·'더 보기'는 현재 정렬·조건을 그대로 보낸다.

---

## 5. 설계 — S3 등록 화면 보완

### 5.1 누락 칸 자동 이동 [결정 P-9 + 구현 관례 — 제안 BR-BIZ-452]

- 시점: 화면 검사 실패(`status = invalid`)와 서버 400 `INVALID_INPUT` fieldErrors 둘 다. 오류 map을 반영한 **다음 렌더 뒤**(`useEffect` — 오류 세대 번호가 바뀔 때만) 폼 안에서 **화면 순서상 첫 `[aria-invalid="true"]`** 입력으로 `scrollIntoView({ block: 'center' })` + `focus()`. 서버 path 정렬(사전순)이 아니라 DOM 순서를 쓴다.
- 칸이 없거나 숨은 오류(`unshownErrors` — §2.5)만 있으면 요약 오류(`ErrorNotice`, `tabIndex=-1`)로 초점.
- 목록 묶음 오류(`contacts` 등 묶음 하나로 합친 오류)는 그 묶음 첫 입력으로.
- 사용자가 칸을 고쳐 오류가 지워질 때는 이동하지 않는다(세대 번호는 제출마다만 증가).
- 접근성: 초점 이동은 제출 1회당 1번, `aria-describedby` 오류 문구 연결은 기존 `FormRow` 그대로.

### 5.2 법인→개인 전환 [결정 P-9 + 구현 관례 — 제안 BR-BIZ-453]

- 구분을 법인 → 개인으로 바꾸면 폼의 `corporateRegistrationNumber`를 **빈 값으로 지우고**, 구분 칸 아래 안내 "개인사업자로 바꾸어 입력한 법인등록번호를 지웠습니다."(수정 모드에서 저장된 법인번호가 있었으면 "저장하면 기존 법인등록번호가 삭제됩니다. 사업체 구분 변경은 중요정보 변경입니다."). 다시 법인으로 바꿔도 **복원하지 않는다**(되살아나는 값이 보이지 않게 — §2.5 현재 동작 교정).
- 안내는 다음 구분 변경·저장 성공·폼 초기화 때 사라진다. 법인번호 칸 오류도 함께 지운다(`dropError`).
- 수정 모드 `subjectCorrection = BLOCKED`로 구분이 잠긴 경우(BIZ-CRIT-APPROVAL-001 §3.6)는 전환 자체가 없다(기존). 승인 경로·중요정보 판정(`importantChange`·`subjectCorrectionChange`)은 지금 규칙이 법인번호 변경을 이미 보므로 바뀌지 않는다 — 지운 결과도 같은 판정으로 승인 요청이 된다.
- 서버 규칙 불변(개인 + 법인번호 NOT_ALLOWED — 화면은 본문에서 이미 null로 보낸다).

### 5.3 중복 시 가맹점 수 + '이 사업자로 가맹점 등록' [결정 P-9 + 해석]

- 데이터: `BusinessSummary`에 **`merchantCount`**(그 사업자의 가맹점 수 — 종료 포함, 목록 '가맹점 수'와 같은 기준 BR-BIZ-312) 추가 [해석 — 제안 BR-BIZ-450]. 쓰는 곳 = 번호 조회 항목(`BUSINESS_LOOKUP` 5키 → 6키) + 저장 시 중복 거절 `existing`(`BUSINESS_SUMMARY` 4키 → 5키). MASTER `JooqBusinessLookupReader`·`existingSummary`가 같은 상관 하위 질의(목록 `merchantCount`와 같은 식)로 읽는다.
- `existing`은 `admin_request`에 저장되지 않고 TX 밖에서 다시 읽는 값이다(§2.5 — m-1) → 재생 때도 최신 수. 지문 불변.
- 응답 모양: MASTER·ADMIN 골든 **v4 하나**에 S2(`next` 커서)와 함께 담는다 — **S2·S3 응답 모양 변경은 한 배포 단위**(r1 MINOR-6, Coordinator 결정: 다른 배포 단위가 같은 v4를 고치지 않게). ADMIN `BUSINESS_SUMMARY`·`BUSINESS_LOOKUP` 정확 키 집합 갱신. 가맹점 등록 화면 ①(같은 API)은 새 키를 쓰지 않아도 된다(무시).
- 감사: 번호 조회 감사 detail 불변(`brn=…;results=n` — 가맹점 수는 감사 대상 아님). 권한·oracle 규칙 불변(OPERATOR·APPROVER, 같은 응답 모양 0/1건).
- 화면 — 등록 1단계 '이미 등록한 사업자입니다' 상자와 저장 시 중복 거절 상자 모두:
  - "상호 · 번호 (등록 상태) · 가맹점 n개" + '정보 보기'(기존).
  - **'이 사업자로 가맹점 등록'** — 기존 사업자가 **REGISTERED**이고 조회자가 OPERATOR일 때만(BR-BIZ-022 — DRAFT면 버튼 대신 "임시저장 사업자에는 새 가맹점을 등록할 수 없습니다" 한 줄) [해석 — 제안 BR-BIZ-451]. 동작은 상세의 같은 버튼과 **같은 이관 경로**(`continueToMerchantRegistration` — 내부 키는 가맹점 등록 메모리로만, 진행 중 가맹점 등록이 있으면 확인, 결과 불명 잠금이면 안내만). 사업자 계약 자격(BR-BIZ-320)은 화면이 판정하지 않는다(가맹점 등록 ① 사전 안내·MASTER 등록 관문이 판정).
  - 등록 폼 자체에 결과 불명 잠금이 있으면 이관 버튼을 막는다(다른 화면으로 넘어가 잠금 안내를 놓치지 않게) [구현 관례].

### 5.4 등록 완료 뒤 다음 업무 안내 [결정 P-9 + 구현 관례 — 제안 BR-BIZ-454]

- 조건: 이 화면 세션에서 **REGISTERED 전이 명령이 SUCCEEDED**(REGISTERED 생성 또는 등록 완료 — 재생 결과 포함)한 직후 상세를 열 때 1회. 임시저장·일반 수정·승인 요청에는 보이지 않는다.
- 위치: 사업자 상세 머리 바로 아래 알림 상자(`role="status"`), '닫기' 버튼. 상세를 떠나거나 다른 사업자를 열면 사라진다. App 메모리 표시만(URL·저장소 없음).
- 내용(고정 문구 + 기존 화면으로 가는 링크): "등록을 완료했습니다. 다음 업무: ① 계약 접수 등록(아래 '계약 진행') → ② 계약 완료(계약서 수령) → ③ 가맹점 등록(유효한 사업자 계약이 있어야 합니다)." ①은 '계약 진행' 섹션으로 스크롤, ③은 기존 '이 사업자로 가맹점 등록' 버튼으로 안내(새 판정 없음). 등록 완료가 진위확인·계약 승인이 아니라는 기존 문구는 유지(BR-BIZ-008).
- 별도 완료 화면 없음(P-9).

### 5.5 배포 [구현 관례]

S3의 MASTER(요약 `merchantCount`)·ADMIN(모양)·화면은 **S2와 같은 배포 단위**(§9 — r1 MINOR-6). 구현·리뷰는 S2·S3 배치로 나누되, 골든 v4는 S2-1에서 만들고 S3-1이 같은 v4를 갱신하며, Demo 반영·배포는 S3-2 끝에 한 번. 5.1·5.2·5.4는 화면만이라 같은 배포에 묶는다.

---

## 6. S4 사업자 목록 마스킹 엑셀 내보내기 — 보류 절

### 6.1 정해진 것 [결정 P-10]

- 사업자 **목록** 내보내기를 추가한다(사업자 상세·가맹점·거래 내보내기는 아님 — D-TXOPS-004 유지).
- 파일에는 **마스킹 값만** 넣는다(원문 해제 대량 다운로드가 아니므로 D-ADMIN-003 2인 승인 대상 아님 [해석]).
- 권한 OPERATOR·APPROVER.
- **내려받을 때마다 감사**한다.
- Q-PII-10(내보내기 규칙 미결) 중 사업자 목록 부분을 이 작업이 닫는다(권장안 '보류'와 다른 답).

### 6.2 정하지 않은 것 — S4 시작 시 질문(≤3) [질문 초안 — 지금 묻지 않음]

r1 MINOR-11(Coordinator 결정): 지금 묻는 질문은 Q-GUIDE-14 하나다. 아래 세 질문은 **S4를 시작할 때** 다시 다듬어 묻는다(D-GOV-030 ⑦ '작업 시작 시 질문'). 아래 권장안은 초안이다.

| ID | 질문 | 권장안 | 대안 | 영향 |
|---|---|---|---|---|
| **Q-GUIDE-15** | 내보내기 범위·건수 상한 | 현재 목록의 조건·정렬 그대로, **한 파일 최대 1,000행**(Demo 값 — 운영값 아님), 넘으면 만들지 않고 "조건을 좁혀 주세요"(부분 파일 없음) | ⓐ 상한 5,000행 ⓑ 상한 없이 비동기 작업(대기열·완료 알림) ⓒ 화면에 읽은 행만 | 응답 크기·MASTER 질의 시간·감사에 남길 대상 범위(반환 키를 행마다 남길지 — 목록 감사 키 행은 쪽당 50 상한) |
| **Q-GUIDE-16** | 열과 마스킹 수준(BR-BIZ-031 — 내보내기의 사업자등록번호 표시는 채널이 생길 때 정한다) | 목록 칸과 같은 열(내부 키 제외), 사업자등록번호 `123-**-*****`(앞 3자리 — 감사·이력 마스킹과 같은 수준), 대표자 `BusinessPiiMask.name`(`홍**`), 상호 원문, **영업 담당자 열 없음** | ⓐ 번호 앞 5자리 ⓑ 번호 열 없음 ⓒ 개인사업자 상호도 마스킹 ⓓ 영업 담당자 표시명 열 포함 | 파일 유출 시 식별 가능성, 운영 업무 활용도. **주의(r1 MINOR-12)**: 개인사업자 상호에는 사람 이름이 들어 있을 수 있어(L-3 — `BusinessSearchCriteria.toString`이 상호 접두를 가리는 이유) '상호 원문'은 D-GOV-030 ⑦ '마스킹 값만'과 부딪힐 수 있다 — 사용자가 상호를 '마스킹 대상 아님'으로 볼지 확인이 필요하다. 영업 담당자 표시명은 직원 이름(내부 개인정보)이라 포함하면 파일에 원문 이름이 들어간다 → 권장은 열 없음 |
| **Q-GUIDE-17** | 파일 형식·내려받기 사유 | **xlsx**(Apache POI — Boot BOM 밖 새 의존성, 버전 고정·보안 검토), 사유 입력 없음(마스킹 값만이라) — 수식 주입 방어(`=`·`+`·`-`·`@` 시작 값 앞 `'`) 공통 | ⓐ CSV(UTF-8 BOM, 의존성 없음) ⓑ 내려받을 때 사유 입력 필수(감사에 유무만) | 의존성·보안 검토 범위, 감사 detail, 화면 흐름 |

- 질문하지 않고 저장소 관례로 정할 것(답 뒤 명세에 기록): 조회 창 공유 + 내보내기 전용 Demo 한도(예 분당 3회 — 운영값 아님, LIVE Gate), 감사 action `BUSINESS_LIST_EXPORTED`(detail = §4.6 조건 키 + `rows`·`truncated` 없음), 감사 실패면 파일 미반환(BR-BIZ-411 선례), 응답 `no-store`·`Content-Disposition` 파일명에 조건 원문 없음, 파일 생성은 MASTER 호출 뒤 ADMIN에서(TX 밖), 로그·지표에 값 없음.
- 이 절 밖의 구현 설계(API 경로·파일 조립 위치·배치 구성)는 답 뒤 rev에서 정한다.

---

## 7. 판단 표 요약

| 쟁점 | 선택 | 성격 |
|---|---|---|
| 정규화 위치 | ADMIN 입구 3경로, MASTER 불변 | [결정] ⑨ |
| 제거 문자 | `-`·공백·탭만, 그 밖 FORMAT | [구현 관례] |
| 체크섬 위치 | 값 객체 순수 판정 + MASTER 생성 parser·생성 factory, ADMIN·화면 복제(복제 목록 + 해시 대조). 생성자·복원·validate·응답 모양·표시 밖 | [해석] |
| 정규화 시점 | Use Case 진입 직후(감사 detail·역할 검사 전), 가맹점 검색은 criteria 재구성 | [해석] |
| 체크섬 오류 code | 기존 FORMAT, 화면이 문구 구분 | [구현 관례] |
| 조회의 체크섬 | Q-GUIDE-14 답 대기(정규화는 먼저) | [질문] |
| 중요정보 변경 새 번호 | 경로 없음 — 번호 정정 기능 때 적용 | [해석] |
| 기본 정렬 | `(created_at, business_id) DESC` | [해석] |
| 커서 | 값 커서(MASTER 소유, ADMIN 불투명, 감사는 사업자 키만) | [구현 관례] |
| 계약 상태 조건 | SQL 판정 + Domain 대조 시험, 같은 판정 시각 | [해석] |
| 수정일 | `business.updated_at`(배정·계약 사건 제외) | [해석] |
| 영업 담당자 조건 | 현재 배정, '내 담당' = 세션 계정, 별도 참조 대응표 | [해석] + [구현 관례] |
| 가맹점 수 | 종료 포함, 요약 2곳에 추가 | [해석] |
| 가맹점 등록 링크 | REGISTERED·OPERATOR, 상세와 같은 이관 경로 | [해석] |
| 완료 안내 | REGISTERED 전이 직후 1회, 메모리 | [구현 관례] |
| 엑셀 | 보류(질문 3개) | [결정] + [질문] |

---

## 8. 시험 계획

배치마다 RED → 최소 구현 → 관련 검증 → Verifier(SCOPED) → Reviewer. 공유 FULL은 작업 끝(D-PROC-007).

### 8.1 S1 번호 정규화·체크섬

| ID | 계층 | 내용 |
|---|---|---|
| T1-01 | Domain(M) | `hasValidCheckDigit` 벡터: 유효(`0000000000`·교체표 값·경계 d9 = 9) / 불일치(`1234567890`·`7781234560` 등), 복제 목록(M) |
| T1-02 | Domain(M) | `createDraft`·`createRegistered`에 불일치 번호 → `BusinessProfileRuleViolation`(결함), `reconstitute`·수정·등록 완료·중요정보 제안 실행은 불일치 번호 행에서 성공(**P-4**) |
| T1-03 | MASTER parser | 생성 본문 불일치 → 400 `BUSINESS_VALIDATION_FAILED` `registrationNumber FORMAT`(값 없음), `admin_request` 0행. 하이픈 본문은 지금처럼 FORMAT(MASTER 계약 불변 — P-1) |
| T1-04 | MASTER MySQL | 기존 무효 번호 DRAFT 행(Invalid Fixture — SQL로 넣음) → 등록 완료 성공·이력 정상·번호 불변(**P-4 회귀**) |
| T1-05 | ADMIN 순수 | `normalize`: `123-45-67891`·` 1234567891 `·`123 45 67891`·탭 → `1234567891`; 전각 숫자·U+2010·U+FF0D·NBSP·21자 → null(FORMAT); 빈 값 REQUIRED |
| T1-06 | ADMIN 서비스 | 생성: 하이픈 입력 → MASTER 본문 숫자 10자리(gateway 기록), 감사 detail `brn=123*******`(정규화 값), 원 입력 문자열 0건(감사·로그) |
| **T1-06b** | ADMIN 서비스(r1 MAJOR-4) | 세 경로(생성·번호 조회·가맹점 번호 검색)에 하이픈 입력 + **VIEW/CREATE 밖 역할 → FORBIDDEN 감사 detail `brn=123*******`**(정규화 값), **창·버킷 초과 → RATE_LIMITED 감사 같은 값**, 가맹점 검색 gateway에 넘긴 criteria 번호 = 정규화 값(원 입력 0건). 생성 경로 체크섬 불일치 번호의 FORBIDDEN 행 = `brn=INVALID` |
| T1-07 | ADMIN 서비스 | 생성 체크섬 불일치 → 400 fieldErrors `registrationNumber FORMAT`, 감사 `INVALID_INPUT` `brn=INVALID`, **번호 버킷 미소모·MASTER 미호출** |
| T1-08 | ADMIN 서비스 | 번호 조회·가맹점 번호 검색: 하이픈 입력 정규화 후 조회(감사 마스킹 값), 형식 오류 `brn=INVALID`·버킷 미소모. 체크섬 적용은 Q-GUIDE-14 답 뒤 T1-08b |
| T1-09 | M·A·F 벡터(r1 MINOR-1·r2 ②) | 세 복제 목록(M·A·F)을 §3.2 직렬화로 SHA-256 → **세 시험 모두 같은 상수 해시 문자열** 단언 + 각 판정이 자기 목록을 통과 — 한쪽 목록만 바뀌면 RED |
| T1-10 | MySQL 경쟁 | 같은 번호를 `123-45-67891`·`1234567891`로 다른 키 동시 생성 n건 → SUCCEEDED 1·DUPLICATE n-1(BR-BIZ-003), 현재 행 1 |
| T1-11 | 멱등 | 같은 `submissionId`로 하이픈·무하이픈 본문 → 두 번째는 재생(409 아님), 응답 유실 뒤 재전송 → 저장 결과 재생 |
| T1-12 | 지문 골든 | `BusinessCommandFingerprintGoldenSpec` 바이트 불변(교체하지 않는 벡터 — §2.6 ①) |
| T1-13 | canary | 원 입력(하이픈 포함)·원문 번호: 로그·`admin_audit_event`·`admin_request`·이력·outbox 0건(BR-BIZ-032·033) |
| **T1-17** | 저장된 무효 번호 회귀(r1 MAJOR-3) | MASTER MySQL: 무효 번호 행(Invalid Fixture)이 사업자 목록·상세·가맹점 목록·가맹점 번호 검색(Q-GUIDE-14 답 전 = 형식만)에 나오고, 그 사업자로 **가맹점 등록 성공**(BR-BIZ-022·320 자격 충족 Fixture), **중요정보 변경 제안 실행 성공**. ADMIN: 무효 번호를 담은 목록·상세·중복·가맹점 응답이 `MasterResponseShape` 통과(503 아님). 화면: 무효 번호 응답이 `displayRegistrationNumber`로 하이픈 표시. Q-GUIDE-14 답 뒤: 답에 맞춰 조회 경로 단언 갱신(T1-08b) |
| T1-14 | 화면 | 1단계 확인·등록 폼·**가맹점 번호 검색(F/`MerchantsScreen.tsx:558-587`)·사업자 목록 번호 조회·가맹점 등록 ①**(뒤 셋은 Q-GUIDE-14 답 범위): 10자리 불일치 → 검증번호 문구, API 미호출; 9자리 → 기존 문구; 서버 400 FORMAT → 같은 문구 규칙; '확인됨'·'유효' 문구 0건 |
| T1-15 | Demo seed·e2e | 새 DB seed 성공(`0000000000` 유효), 기존 `DemoSeedModeGateSpec` 통과 유지, Demo에서 `harness/e2e/merchant_code_e2e.py` 생성 단계 성공(r1 MINOR-3) |
| T1-18 | 배포 점검(r1 MAJOR-2) | ADMIN·MASTER inspect SQL: `OUTCOME_UNKNOWN`·`BUSY` 마지막 행, `REQUESTED`만 남은 건(최종 감사 실패 주입), 정상 OK·REJECTED 건 제외를 고정 데이터로 단언 |
| T1-16 | 회귀 | S1-1 교체 뒤 기존 시험 전부 통과(행동 변경 전 기준선), 교체 파일 목록·교체표 보고 |

### 8.2 S2 목록 정렬·검색

| ID | 계층 | 내용 |
|---|---|---|
| T2-01 | MASTER parser | `sort`·`direction` 열거·짝, 한쪽만 400, `updatedFrom`/`To` 날짜 규칙, `contractStatus` 10값, `salesManager` 형식(`admin:adm_` + `system:demo-seed` 거부 — 관리 채널), 모르는 필드 400 |
| T2-02 | MASTER jOOQ(MySQL) | 6가지 정렬 × 동률(같은 created_at·같은 상호) → business_id 순, 쪽 경계 중복·누락 0(정렬 값 고정 데이터) |
| T2-03 | MASTER jOOQ | 커서: 다른 정렬의 커서 400, 변조 커서(`k` 형식·`v` 모름·base64 오류) 400, 옛 `biz_…` 단독 400, **1,025자 이상 → 해독 전 400**, **최장 상호 벡터(4바이트 문자 100개 — 571자 커서) 왕복 성공**(r1 MAJOR-1) |
| T2-04 | MASTER jOOQ | 수정일 기간 KST 경계(00:00 포함·다음 날 00:00 제외), 배정 변경은 `updated_at` 불변(BR-BIZ-447) |
| T2-05 | MASTER jOOQ | 영업 담당자: 현재 배정만, 종료 배정 제외, 해제 사업자 제외 |
| **T2-06** | MASTER 대조 | 계약 상태 SQL 판정 = `BusinessContractSummary.of`: 효력 전/유효/정지/정지 해제/해지/만료(end_date 다음 날 00:00 KST ±1ms — 고정 +09:00 식, DB 세션 시간대를 바꿔도 같은 결과)/판정 시각보다 늦은 사건(`judgedAt`)/계약 없음 + 접수 4상태/둘 다 없음. 조건 조회 결과 행의 칸 값 = 조건 값 |
| T2-07 | MASTER 서비스 | 판정 시각을 조회 전에 정해 Reader·칸 계산이 같은 `at`; **`at` 뒤·스냅샷 전 커밋된 정지 사건(사건 시각 > `at`) → 칸·조건 모두 SUSPENDED**(r1 MINOR-8); 어긋남 주입 → 행 유지 + 지표 증가 |
| T2-08 | MASTER 계약 | 골든 v4 목록 `next` 커서 모양, v3 파일 보존 |
| T2-09 | ADMIN 서비스 | 새 조건 형식 검사(400 감사 없음), '내 담당' → MASTER `salesManager = admin:<세션 계정>`, 참조 풀기 실패 400·MASTER 미호출, `LIST_FILTER` 참조가 `REGISTRATION` 참조를 무효화하지 않음, **TTL 30분 경과·후보 재발급 뒤 옛 참조 400**(r1 MINOR-7) |
| T2-10 | ADMIN 감사 | detail 새 키 순서·값(§4.6), `after` = 커서 앞 사업자 키만, 커서 뒤 조각·상호 원문 0건(canary), 500자 이하(최장 조합) |
| T2-11 | ADMIN 모양 | `BUSINESS_LIST` `next` 새 커서 모양 통과(최장 571자 벡터 포함), **옛 모양 `biz_…`(조각 없음) next → 503**, 1,025자 이상 → 503 (r1 MINOR-5·MAJOR-1) |
| T2-12 | 화면 | 정렬 선택 6가지·바꾸면 첫 쪽, '더 보기'·다시 읽기에 정렬·조건 유지, 새 필터 3종, 번호 조회 시 비활성, 빈 조건 키 생략, URL·저장소에 커서·조건 없음. **'더 보기' 400 → 첫 쪽 다시 읽기 1회 + 안내, 영업 담당자 조건이면 후보 다시 받기 — 같은 표시명 1명이면 다시 선택, 0명·**동명이인 2명**이면 '전체' + 재선택 안내, 다시 읽기도 400 → 오류 문구(반복 없음)**(r1 MINOR-4·7) |
| T2-13 | 회귀 | 기존 목록 감사 시험(T3-05~10)·목록 원문 투영 통과. 기본 정렬 기대 순서 = created_at — **근거는 사용자 결정 ⑫가 아니라 제안 행 BR-BIZ-445(Coordinator 해석, D-GOV-005 ④ 일괄 확인 대상)**임을 시험 주석에 적는다(r1 MINOR-14). 사용자가 이의하면 기본 정렬을 `business_id DESC`로 되돌리고 이 기대값도 되돌린다 |
| T2-14 | V31 | 색인 2개 생성, 데이터 불변, **inspect가 부분 실패(색인 하나만) 상태를 보이고 revert가 두 상태 모두 재실행 안전**(r1 MINOR-9) |

### 8.3 S3 등록 화면

| ID | 계층 | 내용 |
|---|---|---|
| T3-01 | 화면 | 화면 검사 실패 → DOM 첫 오류 칸 초점·scrollIntoView 1회, 서버 400(path 사전순 ≠ 화면 순서) → 화면 순서 첫 칸, 숨은 오류만 → 요약으로 초점, 칸 고칠 때 이동 없음 |
| T3-02 | 화면 | 법인→개인: 법인번호 값 지움·안내, 다시 법인 → 빈 칸, 수정 모드 저장된 법인번호 → 삭제 안내 + 중요정보 판정(승인 경로) 유지, BLOCKED 잠김 불변 |
| T3-03 | MASTER jOOQ | 번호 조회 항목·중복 `existing`의 `merchantCount` = 목록 `merchantCount`(종료 포함), 0개 사업자 0 |
| T3-04 | MASTER 계약 | 골든 v4 조회·중복 모양 갱신, 찾음/못 찾음 같은 모양(BR-BIZ-037 회귀) |
| T3-05 | ADMIN 모양 | `BUSINESS_LOOKUP` 6키·`BUSINESS_SUMMARY` 5키 정확 집합(옛 모양 503), 감사 detail 불변 |
| T3-06 | 화면 | 1단계·저장 중복 상자에 '가맹점 n개', REGISTERED + OPERATOR만 '이 사업자로 가맹점 등록', DRAFT 안내 줄, 이관 = 가맹점 등록 메모리(내부 키 DOM 0건 — BR-BIZ-034), 진행 중 등록 확인·잠김 안내, 폼 결과 불명 잠금 중 버튼 비활성 |
| T3-07 | 화면 | REGISTERED 생성·등록 완료 성공 뒤 상세 상단 안내 1회·닫기·다른 사업자에서 없음, 임시저장·수정·승인 요청 뒤 없음, 재생 성공도 표시, 저장소·URL 0건 |
| T3-08 | 화면 회귀 | 기존 B5b 시험(DOM·URL·저장소 원문 0건), MerchantRegistrationScreen 조회(새 키 무시) 통과 |

### 8.4 8대 원칙 증거

| 원칙 | S1 | S2 | S3 |
|---|---|---|---|
| Financial Consistency | 결제·정산 효과 없음(사업자 기본정보 입력 검증) — Outbox에 번호 원문 0건(T1-13; 생성 명령의 기존 Outbox 행은 그대로) | 읽기 전용, 계약 상태 조건은 표시용(BR-BIZ-313) | 읽기 + 화면 |
| Transaction Safety | MASTER 생성 TX 불변, ADMIN 판정은 TX 밖 사전 검사 | 조회 TX(REPEATABLE_READ) 하나 안에서 행·계약·접수 읽기, 감사 한 TX(B3) | 요약은 TX 밖 재읽기(기존) |
| Idempotency | 정규화 값 지문 — 하이픈 차이 재생(T1-11), 지문 골든 불변(T1-12) | 조회 = 호출마다 감사(의도) | 중복 `existing` 재생에도 최신 수 |
| Concurrency Control | 정규화 뒤 UNIQUE 1건(T1-10) | 값 커서 중복·누락 규칙(T2-02·§4.2) | 해당 없음 |
| Recoverability | 배포 경계 재전송 점검 절차(§3.7·T1-18), 결과 불명 재전송(T1-11) | V31 revert(T2-14), 옛 커서 400 → 첫 쪽 | 해당 없음 |
| Reconciliation | 기존 무효 번호 행 보존·목록·상세·가맹점 등록 가능(T1-17), 번호 조회 가능 여부는 Q-GUIDE-14 | SQL 판정 = Domain 판정 대조(T2-06) + 어긋남 지표(T2-07), 감사 키 행으로 실제 반환 대조 | `merchantCount` = 목록 값(T3-03) |
| Auditability | 정규화 값 마스킹 감사, 체크섬 실패 `brn=INVALID`(T1-07) | 새 조건 감사 키(T2-10) | 조회 감사 불변(T3-05) |
| Observability | 정규화 지표, 기존 거절 지표 | 어긋남 지표, LIVE Gate EXPLAIN | — |

### 8.5 Fixture

- 번호는 Named Fixture `TestRegistrationNumbers`(§3.6)로만. 무효 번호는 `LEGACY_CHECKSUM_INVALID_*` 이름 + 주석(의도: 저장된 기존 행 / 거절 벡터)으로만 쓰고, 생성 경로 Fixture(`BusinessCommandFixture`·`BusinessFixtures`·`OnboardingFixture` 등)는 유효 번호만 만든다(규칙 우회 금지).
- 저장된 무효 번호 행은 SQL INSERT 또는 `reconstitute` 경유 Invalid Fixture(Domain factory 우회가 의도임을 이름에 적음).
- 계약 상태 대조 시험은 상태별 Named Fixture(`contractSuspendedAt(t)`·`contractExpiringOn(date)` 등). Fixture Monkey는 상관 값 없는 필드에만, `src/test`에만.

---

## 9. 단계

| 단계 | 내용 | 막힘 |
|---|---|---|
| S1-1 | file:line 재확인, 불일치 번호 전수 목록·교체표, `TestRegistrationNumbers` 도입, 시험·참고 시안·주석 번호 교체(행동 변경 없음 — T1-16) | 없음 |
| S1-2 | MASTER 값 객체 판정·생성 parser·생성 factory, 복제 벡터(T1-01~04·09·12·15·17 MASTER분) | 없음 |
| S1-3a | ADMIN 정규화 3경로(Use Case 진입 직후) + 생성 체크섬 복제, 감사 마스킹, 배포 점검 SQL(T1-05~06b·07·08 정규화분·10·11·13·17 ADMIN분·18) | 없음 |
| S1-3b | 번호 조회·가맹점 번호 검색 체크섬(ADMIN·MASTER parser — T1-08b) | **Q-GUIDE-14** |
| S1-4 | 화면 `isNewRegistrationNumber`·문구(T1-14 새 입력 칸·17 화면분), 대장·BUSINESS-PROFILE-001 §4.2 문서 | 없음(찾기 칸 사전 검사는 S1-3b와 함께) |
| S2-1 | MASTER V31, parser·filter·Reader(정렬·커서·조건·계약 상태 SQL)·판정 시각 순서, 골든 v4(T2-01~08·14) | 없음 |
| S2-2 | ADMIN 본문·조건·모양·감사 detail·`LIST_FILTER` 참조(T2-09~11) | 없음 |
| S2-3 | 화면 정렬·필터(T2-12·13) | 없음 |
| S3-1 | MASTER `merchantCount`·골든 v4 갱신, ADMIN 모양(T3-03~05) | 없음 |
| S3-2 | 화면 4가지(T3-01·02·06~08) | 없음 |
| S4 | S4 시작 때 질문 Q-GUIDE-15~17(§6.2 초안 다듬기) → 답 → 명세 rev → 구현 | **Q-GUIDE-15~17**(S4 시작 시에 묻는다 — 지금 묻지 않음) |

배포 단위(r1 MINOR-6 — Coordinator 결정): **① S1**(S1-2~S1-4, S1-3b는 답 시점에 따라 ①에 넣거나 따로) **② S2+S3 한 단위**(응답 모양 변경 둘 — 목록 `next`·요약 `merchantCount` — 을 골든 v4 하나로 함께 올림) — 각 MASTER·ADMIN·화면 같은 배포. ②의 V31은 온라인 색인이라 전면 정지 불요, ①은 DDL 없음. ① 배포 전에는 §3.7 점검 절차. Demo는 단위마다 반영하고 화면 검토 목록에 올린다(screen-review-batched). S2 배치 끝(S2-3)에는 Verifier SCOPED만 하고 Demo 반영은 S3-2 뒤 한 번.

---

## 10. 사용자 결정

| ID | 질문 | 권장안 | 대안 | 영향 | 막히는 작업 |
|---|---|---|---|---|---|
| **Q-GUIDE-14** | 번호 조회의 체크섬 적용 범위 — 사업자 목록 번호 조회·가맹점 번호 검색·가맹점 등록 ①에서 체크섬 불일치를 형식 오류로 막으면, **이미 저장된 무효 번호 사업자(Demo 4건)는 번호로 찾을 수 없고 가맹점 등록 ①에서 번호로 고를 수 없다**(상세의 '이 사업자로 가맹점 등록'은 됨). 또 같은 무효 번호로 새로 등록하려는 사람은 ⑬ 중복 안내 대신 형식 오류를 본다(P-4 '저장된 번호 인정'과 부딪힘 — r1 MINOR-10) | **모든 번호 조회에 적용**(답 문언 그대로 — 운영에는 무효 번호 행이 생기지 않고, Demo 4건은 상호 검색으로 찾는다) | 등록 1단계 '등록 여부 확인'만 체크섬, 찾기 경로(목록 번호 조회·가맹점 번호 검색)는 형식만 | 키 동일성(번호로 기존 사업자 찾기), oracle 입력 규칙 수(하나 vs 둘) | S1-3b(조회 체크섬). 정규화·생성 체크섬은 막지 않음 |
| (Q-GUIDE-15~17) | **지금 묻지 않는다**(r1 MINOR-11) — S4 시작 때 §6.2 초안을 다듬어 묻는다 | — | — | — | S4 |

- Q-GUIDE-8(문서 체계)은 이 명세 밖(D-GOV-030 ⑧ 보류).
- 남은 해석(§11.2 제안 행 — 특히 BR-BIZ-440 체크섬 위치, 444·445 정렬 의미, 446 계약 상태 조건 값, 447 '수정일' 범위, 450 가맹점 수 기준)은 금융·키 동일성 의미가 없고 되돌릴 수 있어 제안 행으로 일괄 확인한다(D-GOV-005 ④).

---

## 11. 대장 변경안 (`docs/rules/BIZ.md`)

번호: 현재 최대 BR-BIZ-426, 다음 BR-BIZ-427(`BIZ.md:6`). 348~372는 SITE-CHANNEL-POL-001 예약. 이 명세는 **427~455**(S4 답 뒤 추가 행은 456~).

### 11.1 확정 행 (사용자 결정 원문 — 해석을 넣지 않음)

| ID | 규칙 | 상태 | 출처 | 근거 |
|---|---|---|---|---|
| BR-BIZ-427 | 사업자등록번호는 ADMIN 입구에서 하이픈·공백을 제거한 뒤 숫자 10자리로 MASTER에 전달하며, MASTER는 계속 숫자 10자리만 받는다(등록·번호 조회·중요정보 변경) | 확정 | 사용자 | D-GOV-030 ⑨ |
| BR-BIZ-428 | 사업자등록번호의 감사·중복·멱등 지문은 정규화 값 기준이다 | 확정 | 사용자 | D-GOV-030 ⑨ |
| BR-BIZ-429 | 새 임시저장·등록·중요정보 변경의 새 사업자등록번호는 체크섬이 맞지 않으면 거절하고, 이미 저장된 번호는 인정한다(기존 임시저장의 등록 완료 포함 예외). 체크섬은 진위 확인이 아니다 | 확정 | 사용자 | D-GOV-030 ⑩ |
| BR-BIZ-430 | 번호 조회는 체크섬 불일치를 호출 전 형식 오류로 거절한다 | 확정 | 사용자 | D-GOV-030 ⑩ (적용 범위 Q-GUIDE-14) |
| BR-BIZ-431 | Demo 시드·테스트의 사업자등록번호는 체크섬이 맞는 값으로 교체한다 | 확정 | 사용자 | D-GOV-030 ⑩ |
| BR-BIZ-432 | 사업자 목록 정렬은 최초 저장일·수정일·상호의 오름·내림차순이고 '더 보기' 커서를 유지한다 | 확정 | 사용자 | D-GOV-030 ⑫ |
| BR-BIZ-433 | 사업자 목록 검색 조건에 계약 상태·영업 담당자('내 담당' 포함)·수정일 기간을 더하고, 대표자명 검색은 두지 않는다 | 확정 | 사용자 | D-GOV-030 ⑫ |
| BR-BIZ-434 | 사업자 등록 화면은 누락된 칸으로 자동 이동한다 | 확정 | 사용자 | D-GOV-030 ⑬ |
| BR-BIZ-435 | 사업체 구분을 법인에서 개인으로 바꾸면 법인등록번호를 지우고 안내한다 | 확정 | 사용자 | D-GOV-030 ⑬ |
| BR-BIZ-436 | 등록 중 번호가 중복이면 기존 사업자의 가맹점 수와 '이 사업자로 가맹점 등록' 링크를 보인다 | 확정 | 사용자 | D-GOV-030 ⑬ |
| BR-BIZ-437 | 등록 완료 뒤에는 사업자 상세 상단에 다음 업무를 안내하며 별도 완료 화면은 두지 않는다 | 확정 | 사용자 | D-GOV-030 ⑬ |
| BR-BIZ-438 | 사업자 목록 엑셀 내보내기는 마스킹 값만 담고, OPERATOR·APPROVER가 쓰며, 내려받을 때마다 감사한다(세부는 작업 시작 시 결정) | 확정 | 사용자 | D-GOV-030 ⑦ |

### 11.2 제안 행 (Coordinator 해석·구현 관례 — D-GOV-005 ④ 일괄 확인 대상)

| ID | 규칙 | 상태 | 출처 | 근거 |
|---|---|---|---|---|
| BR-BIZ-439 | 정규화가 지우는 문자는 하이픈(U+002D)·공백(U+0020)·탭(U+0009)뿐이고(위치 무관), 전각 숫자·다른 대시·NBSP 등은 바꾸지 않아 형식 오류가 된다. 정규화 전 20자를 넘으면 형식 오류다 | 제안 | 적용 | [구현 관례] §3.1, BR-BIZ-002 취지 |
| BR-BIZ-440 | 체크섬은 새 번호를 받아들이는 곳(MASTER 생성 해석·생성 factory, ADMIN 사전 검사)에서만 판정하고, 저장 행 복원·수정·등록 완료·중요정보 변경 실행에는 적용하지 않는다. ADMIN 판정은 MASTER와 같은 벡터로 고정한다 | 제안 | 적용 | [해석] §3.2 |
| BR-BIZ-441 | 체크섬 불일치 오류는 기존 `registrationNumber` 형식 오류(FORMAT)로 돌려주고, 화면은 10자리 입력의 형식 오류를 '검증번호 불일치' 문구로 보인다 | 제안 | 적용 | [구현 관례] §3.4 |
| BR-BIZ-442 | 체크섬이 적용되는 경로(생성, Q-GUIDE-14 답 범위의 번호 조회)에서 불일치한 번호의 감사 detail은 역할 거절·한도 초과 행을 포함해 `brn=INVALID`이고, 그 밖 경로는 정규화 값의 마스킹이다. 모든 감사 행은 정규화 뒤 값으로 만든다 | 제안 | 적용 | [해석] §3.1·§3.4, BR-BIZ-032 |
| BR-BIZ-443 | 사업자등록번호를 바꾸는 기능은 아직 없으므로(BR-BIZ-004) '중요정보 변경의 새 번호' 규칙은 번호 정정 기능(TBD-04·05)이 생길 때 그 경로에 적용한다 | 제안 | 적용 | [해석] §3.5 |
| BR-BIZ-444 | 목록 정렬의 동률은 사업자 키로 가르고, '더 보기' 커서는 정렬 기준·방향·정렬 값·사업자 키를 담는 MASTER 불투명 값이며(다른 정렬의 커서는 거절), 상호 정렬은 문자 코드 순이다 | 제안 | 적용 | [구현 관례] §4.1·§4.2 |
| BR-BIZ-445 | 목록 기본 정렬은 최초 저장일 최신순(최초 저장일, 사업자 키 내림차순)이다 | 제안 | 적용 | [해석] §4.1 |
| BR-BIZ-446 | 계약 상태 검색 조건은 목록 '계약 상태' 칸 값 하나(계약 없음·접수 4상태·사업자 계약 5상태)이고, 조회 시각 MASTER 시계로 판정하며 SQL 판정은 Domain 판정과 같음을 시험으로 고정한다 | 제안 | 적용 | [해석] §4.4 |
| BR-BIZ-447 | 목록 '수정일'(칸·검색 조건)은 사업자 기본정보 반영 시각이며 영업 담당자 배정·계약 접수/계약 사건은 포함하지 않는다 | 제안 | 적용 | [해석] §4.3 |
| BR-BIZ-448 | 영업 담당자 검색 조건은 현재 배정만 보고, '내 담당'은 조회자 계정, 다른 운영자는 영업 담당자 후보(활성 OPERATOR)의 별도 불투명 참조로 고르며 계정 키를 화면에 보내지 않는다 | 제안 | 적용 | [해석] + [구현 관례] §4.3, BR-BIZ-421 |
| BR-BIZ-449 | 목록 감사 detail에 수정일 기간·계약 상태·영업 담당자(`MINE` 또는 계정 키)·정렬·방향을 더하고, `after`는 커서의 사업자 키만 기록한다(상호 원문 없음) | 제안 | 적용 | [해석] §4.6, BR-BIZ-410 |
| BR-BIZ-450 | 중복 안내의 가맹점 수는 종료된 가맹점을 포함한 전체 수이며(목록 기준), 번호 조회 결과와 저장 시 중복 거절 모두에 보인다 | 제안 | 적용 | [해석] §5.3, BR-BIZ-312 |
| BR-BIZ-451 | 중복 안내의 '이 사업자로 가맹점 등록'은 기존 사업자가 등록 완료이고 조회자가 OPERATOR일 때만 보이며, 상세 화면과 같은 이관 경로를 쓰고 자격 판정은 MASTER 등록 관문이 한다 | 제안 | 적용 | [해석] §5.3, BR-BIZ-022·320 |
| BR-BIZ-452 | 누락 칸 이동은 화면 검사 실패와 서버 입력 오류 모두에서 화면 순서상 첫 오류 칸으로 하며, 칸이 없는 오류는 요약으로 초점을 옮긴다 | 제안 | 적용 | [구현 관례] §5.1 |
| BR-BIZ-453 | 법인→개인 전환은 등록·수정 모두 법인등록번호 칸을 비우고, 다시 법인으로 바꿔도 되살리지 않는다(수정 모드 삭제는 중요정보 변경 판정 그대로) | 제안 | 적용 | [구현 관례] §5.2 |
| BR-BIZ-454 | 다음 업무 안내는 그 화면에서 등록 완료 전이가 성공한 직후 상세에 한 번 보이고 닫을 수 있으며, 계약 접수 → 계약 완료 → 가맹점 등록 순서를 안내한다 | 제안 | 적용 | [구현 관례] §5.4 |
| BR-BIZ-455 | 체크섬은 새 입력의 사전 검사에서만 쓰고, 저장된 번호를 읽는 곳(값 객체 생성·복원, 응답 모양 검사, 화면 표시·형식 판정)은 숫자 10자리 형식만 본다 | 제안 | 적용 | [해석] §3.2, BR-BIZ-429 '저장된 번호 인정' |

### 11.3 그 밖

- **BR-BIZ-002**: "[부분 대체: ADMIN 입구는 BR-BIZ-427·439(D-GOV-030 ⑨) — MASTER 경계의 '정규화 없이 거절'은 유지]" 표기. 진단 (b)-8(`BIZ.md:450` 정규화 문언 불일치)은 D-GOV-030 ⑨로 해소 표기.
- BR-BIZ-009·BR-BIZ-002 검증 열: 체크섬 시험 추가(BusinessRegistrationNumberSpec(M)·RegistrationNumberInputSpec(A)).
- BR-BIZ-037('호출 전 형식 검사'): 형식 = 정규화 뒤 10자리 + (Q-GUIDE-14 답 범위의) 체크섬.
- BR-BIZ-031(내보내기 번호 표시): S4 답(Q-GUIDE-16) 때 갱신.
- 용어 절: '사업자등록번호' 정의에 "검증번호(체크섬)가 맞는 번호만 새로 받는다 — 진위확인 아님(BR-BIZ-429)" 한 줄.
- BUSINESS-PROFILE-001 §4.2(번호 형식)·§6.2(목록 조건·정렬)·§6.3(조회 항목)·§6.7(중복 요약), PII-MASKING-POLICY §3·§8(Q-PII-10 사업자 목록 부분 — S4 답 뒤): `[변경: D-GOV-030]` 표기.
- DECISIONS D-GOV-030 행 역참조·Q-GUIDE-14~17 questions.json 등록은 Coordinator 몫.

---

## 12. 기존 규칙과의 충돌·위험

1. **BR-BIZ-002 / X-14 / `BusinessRegistrationNumber` KDoc·V1 주석**("정규화 없이 거절", "체크섬 검사 안 함"): D-GOV-030 ⑨⑩이 ADMIN 입구·새 번호 범위에서 대체 — 갱신 대상(정책 충돌 아님).
2. **P-4 vs P-5**: 저장된 무효 번호의 번호 조회 — Q-GUIDE-14.
3. **배포 경계 재전송**(§3.7): 배포 전 결과 불명 생성의 재전송이 400 — 배포 전 점검 절차(ADMIN 감사 마지막 행 `OUTCOME_UNKNOWN`·`BUSY`·`REQUESTED`만 + MASTER `admin_request` 대조)로 0건 확인. 건너뛰면 MASTER에 만들어진 사업자(DRAFT 또는 REGISTERED)가 남은 채 화면은 형식 오류를 보이고, 같은 번호 재시도도 형식 오류다 — 삭제·정리 기능은 없다(상호 검색으로 찾아 이어서 입력, BR-BIZ-004·TBD-04).
4. **기본 정렬 변경**(`business_id` → `created_at`): ⑫가 요구한 것이 아니라 **제안 행 BR-BIZ-445**(r1 MINOR-14). Demo seed·migration으로 만든 행처럼 ULID 시각과 `created_at`이 다른 행은 순서가 바뀐다. 기존 목록 순서 단언 시험의 기대값 변경 근거는 이 제안 행이며, 사용자 이의 시 되돌린다.
5. **값 커서의 쪽 사이 변경**(§4.2): 수정일 정렬에서 건너뜀·반복 가능 — 표시용 허용, 감사 키 행이 실제 반환을 기록.
6. **계약 상태 SQL 복제**(§4.4): Domain 판정 규칙이 바뀌면 SQL도 바꿔야 한다 — 대조 시험(T2-06)이 RED로 알린다. 질의 비용은 LIVE Gate EXPLAIN(**운영 준비 완료 아님**).
7. 응답 모양 변경(목록 `next`, 조회·중복 요약 `merchantCount`) — S2+S3 한 배포 단위, 골든 v4 하나.
8. 교체 대상 시험 파일 약 80~110개 — S1-1을 행동 변경과 분리해 리뷰 부담을 나눈다. 교체 누락은 S1-2 뒤 RED로 드러난다(생성 경로 Fixture).
9. 실제 발급 번호의 체크섬 예외 여부 미확인(§3.7) — LIVE Gate 근거 확인 항목.
10. **저장된 무효 번호 경로 회귀**(r1 MAJOR-3): 응답 모양·화면 표시·복원 생성자에 체크섬이 잘못 들어가면 목록·상세 503·표시 깨짐 — 불변식(§3.2, BR-BIZ-455)과 T1-17로 막는다.

---

## 13. 하지 않은 것

- 소스·시험·migration·대장·DECISIONS·questions·tasks 수정, 커밋 — 이 문서(scratchpad 초안)만 썼다. 시험·게이트·Demo 실행 없음(§2는 읽기, §2.6은 정적 문자열 조사 — 근사치).
- D-GOV-030 유지 항목 ①~⑥·⑪(담당자 1명, 목록 원문 + 감사, '최초 저장일', 홈페이지 없음, 승인 상태 대응표, DRAFT 행 모델, 개인·법인만) — 코드 변경 없음. 승인 상태 대응표(⑤)는 문서 표기만 필요하면 Q-GUIDE-8 정리 때.
- Q-GUIDE-8 문서 체계(docs/domains/business/·BIZ-POL 번호).
- 지침서의 범위 밖 항목: 목록 열 추가(사업자 운영 상태·고객확인 상태·영업 담당자 열), 표 머리 클릭 정렬, 섹션 내비게이션·체크리스트 레이아웃(§5.5), 진위 확인 연동(§5.12 ④), 증빙서류, 정산계좌.
- 법인등록번호 정규화·체크섬(⑨⑩은 사업자등록번호만).
- 영업 담당자 '미지정' 검색, 비활성 옛 담당자·'Demo seed'로 거르기(후속 후보).
- 엑셀 내보내기 구현 설계(§6 — 질문 뒤).
- 목록 전용 한도·경보 값, 계약 상태 조건 질의 성능 기준(LIVE Gate).

---

## 14. rev 0.1 리뷰(r1) 대응표

| 지적 | 확인(444ac7b) | 반영 |
|---|---|---|
| MAJOR-1 커서 상한 300자 부족 | `DisplayName.kt:24` 최대 100 code point 확인 — JSON+base64면 600자 이상 가능 | 커서를 JSON 없는 조각 형식으로 바꾸고 최장 571자 계산, 상한 1,024자(ADMIN 모양·MASTER 해독 전 검사) §4.2, T2-03·T2-11 최장 벡터 |
| MAJOR-2 배포 점검 기준 오류 | `BusinessProfileService.kt:112`가 `OUTCOME_UNKNOWN`(`:216-217`)·`BUSY`에도 최종 행, `:113` 실패면 `REQUESTED`만 — 확인 | §2.2 사실 행, §3.7 점검 절차(ADMIN 마지막 행 기준 + MASTER `admin_request` 대조, DB별 inspect SQL 둘), §12 #3 남는 DRAFT/REGISTERED 위험, T1-18 |
| MAJOR-3 저장 무효 번호 회귀 | `MasterResponseShape.kt:100`(공유 `REGISTRATION_NUMBER`)·`lib/registrationNumber.ts:10,46` 확인 | §2.2·§2.3 사실, §3.2 불변식(형식만 vs 새 입력 사전 검사), 화면 `isNewRegistrationNumber` 분리, 제안 BR-BIZ-455, T1-17, §12 #10 |
| MAJOR-4 정규화가 감사보다 뒤 | `BusinessProfileService.kt:58`(PreDetail)·`BusinessLookupService.kt:39`·`MerchantLookupService.kt:77-79,96` 확인 | §3.1 적용 시점 = Use Case 진입 직후(PreDetail·마스킹·역할 검사 전), 가맹점 검색 criteria 재구성, BR-BIZ-442 갱신, T1-06b |
| MINOR-1 공통 벡터 서술 오류 | 선례 두 파일은 앱별 복제 목록 — 확인 | 세 복제 목록(M·A·F) + SHA-256 대조 시험 §3.2, T1-09 |
| MINOR-2 가맹점 번호 검색 화면 누락 | `MerchantsScreen.tsx:558-587` 확인 | §2.3, §3.4 화면, T1-14 |
| MINOR-3 e2e 생성기 | `harness/e2e/merchant_code_e2e.py:229-237` 유효 생성기 확인 | §2.6 정정, §3.6, T1-15 |
| MINOR-4 '더 보기' 400 | `BusinessesScreen.tsx:177-191` 오류 문구만 확인 | Coordinator 결정대로 첫 쪽 다시 읽기 + 안내(1회) §4.2, T2-12 |
| MINOR-5 T2-11 모순 | — | 옛 `biz_…` next → 503으로 통일 §4.2, T2-11 |
| MINOR-6 v4 두 배포 단위 | — | Coordinator 결정: S2+S3 한 배포 단위, 골든 v4 하나 §5.3·§5.5·§9 |
| MINOR-7 참조 TTL | `SalesManagerReferences.kt:9` TTL 30분 확인 | §4.3 참조 수명, §4.2 400 처리에 후보 재수신, T2-09·T2-12 |
| MINOR-8 계약 상태 SQL | ACQ-VIEW-001 §4.3 선례 확인, `BusinessContractVersion.kt:45` | 고정 +09:00 식·`CONVERT_TZ` 금지, KDoc·B2 명세 갱신 목록, `at`~스냅샷 사이 사건 경우 §4.4, T2-06·T2-07 |
| MINOR-9 V31 비원자 | V29 머리 주석·`business-contacts-v28-v29-revert.sql:65` 조건부 PREPARE 선례 확인 | inspect + 조건부 revert §4.5, T2-14 |
| MINOR-10 Q-GUIDE-14 영향 | — | 가맹점 등록 ① 선택 불가·⑬ 대신 FORMAT 추가 §3.3·§10 |
| MINOR-11 질문 수 | — | Coordinator 결정: 지금은 Q-GUIDE-14만, Q-15~17은 S4 시작 시(§6.2 초안 표기, §9·§10) |
| MINOR-12 Q-GUIDE-16 근거 | `BusinessSearchCriteria.toString`(L-3) 확인 | 상호 원문 ↔ '마스킹 값만' 충돌 가능성, 영업 담당자 = 직원 이름 → 권장 '열 없음', 대안 추가 §6.2 |
| MINOR-13 문구 | `RegistrationNumberBudget.kt:20` 계정별 확인 | §3.1 버킷 문구, §4.6 "새 키는 `to`와 `after` 사이" |
| MINOR-14 기본 정렬 근거 | — | T2-13·§12 #4에 근거 = 제안 행 BR-BIZ-445, 이의 시 되돌림 |
| 기타 Outbox 표현 | — | §8.4 "Outbox에 번호 원문 0건" |

이견 없음 — 지적 18건 모두 코드로 확인했고 수용했다.

---

## 15. 재리뷰 r2(APPROVED) 문구 MINOR 대응표 — rev 0.2a

| # | 지적 | 반영 |
|---|---|---|
| ① | T1-01 '공통 벡터 파일' 잔재 | '복제 목록(M)'으로 정정(§8.1 T1-01) |
| ② | SHA-256 직렬화 미정의 | `valid|<번호>`/`invalid|<번호>`, 고정 순서, `\n` 이음, UTF-8, 세 시험 같은 상수 해시(§3.2, T1-09) |
| ③ | ADMIN 정규식 상한 ≠ MASTER 1,024 | 마지막 조각 `{1,987}`(고정부 37자 + 987 = 1,024 — 리뷰 제안 986은 고정부를 38자로 셈, 계산식 기재) + 전체 길이 검사 병행(§4.2) |
| ④ | 해독 엄격성 | 정규형 base64url(패딩·남는 비트 거절), 엄격 UTF-8(대체 문자 없음), 시각 앞자리 0 없음(§4.2) |
| ⑤ | 후보 재수신 뒤 재선택 기준 | 같은 표시명 정확히 1명일 때만 재선택, 0명·동명이인이면 '전체' + 안내(§4.2, T2-12 동명이인 경우) |
| ⑥ | 점검과 배포 사이 공백 | 배포 직전 재실행·0건 확인, 가능하면 등록 작업 멈춤 공지 뒤(§3.7 4단계) |
| ⑦ | 점검 세부 | ADMIN 마지막 행 순서 = 발생 시각 ms → PK, MASTER 분류 = 행 있음(SUCCESS/REJECTED)/없음(PENDING은 같은 TX라 커밋되지 않음), §12 번호 순서 정정(10을 9 뒤로)(§3.7, §12) |

## 16. S1 구현 기록 (2026-11-30, 구현 리뷰 APPROVED)

- **편차 1 (리뷰 MINOR-1, Coordinator 수용):** S1-1에서 시험의 무효 번호 약 74개 파일은 리터럴 값만 유효 번호로 교체했다. `TestRegistrationNumbers` 상수는 새 시험·생성기·Invalid Fixture에만 쓴다.
  - 이유: JSON 문자열 안 리터럴까지 상수로 바꾸면 변경량과 위험이 크다.
  - 남는 위험: 무효 리터럴이 다시 들어오는 것을 막는 장치가 없다. 생성 경로에서는 RED가 난다.
  - 후속 후보: 상수 전환을 정리 작업으로 둔다.
- **편차 2 (리뷰 MINOR-6):** T1-10은 두 시험의 합으로 증명한다. ADMIN `BusinessProfileServiceSpec`은 하이픈 유무와 관계없이 같은 본문·키·correlation이 만들어짐을 보이고, 기존 MASTER `BusinessProfileConcurrencySpec`은 같은 번호 동시 생성이 1건만 되는 것을 보인다(BR-BIZ-003).
- **편차 3:** T1-15(Demo e2e)와 §3.7 점검 1~4단계는 Demo 반영 때 실행하고, 결과를 tasks.json에 기록한다.
- 리뷰 후속(MINOR-2·3·4·7, NIT-3)은 반영했다. NIT-1(`maskedNumber` 기본값 제거)은 S1-3b에서 한다.

### S2·S3 구현 기록 (2026-11-30, MASTER 리뷰 APPROVED·ADMIN/화면 리뷰 CHANGES_REQUESTED 반영)

- ① **APPROVER는 다른 운영자를 고를 수 없다**: 영업 담당자 후보 API(`/api/sales-managers`)는 OPERATOR 전용 그대로다(권한 변경은 하지 않았다 — 보안 의미). APPROVER 화면의 '영업 담당자' 조건은 '전체'·'내 담당'만. **사용자 확인 대상**(BR-BIZ-448 비고).
- ② **MASTER만 거르는 커서 거절은 ADMIN에서 503**: ADMIN은 커서 모양만 본다(§4.2). 모양은 맞지만 MASTER가 해독·정렬 일치에서 거절하는 커서(다른 정렬의 커서·값 규칙 위반)는 MASTER 400 → ADMIN 결과 불명이 아닌 조회 실패 503(fail-closed)으로 보인다. 화면의 '400 → 첫 쪽 다시 읽기'는 ADMIN 400(옛 모양·만료 참조)에만 걸린다. 정상 경로(MASTER가 준 커서를 같은 정렬로 그대로 보냄)에서는 나오지 않는다.
- ③ 계약 상태 조건 이름은 목록 칸 이름을 그대로 쓴다(§4.7 예시 정정 — 접수 상태 = '계약 진행 · 상담 중' 등).
- ④ `INTAKE_COMPLETED`는 공식 경로로 만들 수 없다(접수 완료 = 계약 생성) — T2-06은 '아무 사업자도 걸리지 않음'으로만 확인한다.
- ⑤ T3-03 종료 가맹점은 가맹점 종료 명령이 아직 없어 lifecycle 열만 SQL로 TERMINATED(의도 주석).
- ⑥ 영업 담당자 현재 배정 조건은 `effective_to IS NULL`과 같은 뜻인 V29 생성 열 `current_key = business_id`(V31 색인 `(manager_ref, current_key)` 등치 조회).
- ⑦ '더 보기'·저장 뒤 다시 읽기의 ADMIN 400은 같은 처리(후보 다시 받기 → 첫 쪽 1회 + 안내). 참조를 다시 고를 때의 표시명은 **그 목록 조건이 검색될 때의 이름**(입력칸의 지금 값 아님). 후보를 받을 때마다 입력칸·목록 조건의 참조를 같은 규칙(같은 표시명 정확히 1명 → 새 참조, 아니면 '전체' + 안내)으로 옮긴다.
- ⑧ 리뷰 반영: T2-06 사례 추가(버전 2 종료일, 해지 계약 1 뒤 계약 2, 정지 중 만료, 해지 + 종료일 지남), V31 inspect 열 목록 대조(같은 이름 다른 정의 = MISMATCH), HTTP 배선·커서 canary 시험, 법인번호가 빈 칸이면 '지웠습니다' 안내 없음, 다른 탭으로 가면 다음 업무 안내 지움.
