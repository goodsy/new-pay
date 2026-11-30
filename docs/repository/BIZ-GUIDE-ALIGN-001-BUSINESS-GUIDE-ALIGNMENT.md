# BIZ-GUIDE-ALIGN-001 사업자 관리 지침서 대조 반영 — 번호 정규화·체크섬 / 목록 정렬·검색 / 등록 화면 보완 / 마스킹 엑셀 명세 (rev 0.3c — S4-3 ADMIN 내려받기, D-GOV-035 반영)

- rev 0.1(2026-11-30): 첫 초안.
- **rev 0.2(2026-11-30)**: 독립 리뷰 r1(CHANGES_REQUESTED — MAJOR 4·MINOR 14) 반영 + Coordinator 결정(MINOR-6 S2·S3 한 배포 단위·골든 v4 하나, MINOR-11 지금은 Q-GUIDE-14만, MINOR-4 '더 보기' 400 → 첫 쪽 다시 읽기 + 안내). 대응표 §14. 문서만 — 소스·시험·migration·대장·DECISIONS·questions·tasks 변경 없음, 커밋 없음. 자기 완료 판정 아님.
- **rev 0.2a(2026-11-30)**: 재리뷰 r2 **APPROVED**(문구 MINOR 7건) 반영 — 대응표 §15. 재리뷰 불요(Coordinator). 문서만.
- **rev 0.3(2026-11-30)**: 사용자 결정 **D-GOV-031**(Q-GUIDE-14 대안·Q-GUIDE-15·16 대안 ⓐ·17 — ④는 커밋 `3cb7237`에서 '내려받기 사유 필수'로 바뀜) 반영. §3.3 해결(찾기 경로 형식만 — S1-3b는 체크섬 추가가 아니라 '형식만'을 최종 규칙으로 닫는 일), §6 S4 마스킹 엑셀을 '보류'에서 구현 설계로(API·MASTER export 읽기·xlsx·감사·한도·화면·시험 T4·대장 BR-BIZ-456~·8대 원칙·단계 S4-1~5). 기준 `f659b59`(+`3cb7237` DECISIONS·questions). 대응 기록 §17. **S4 설계는 Reviewer 확인 전**.
- **rev 0.3a(2026-11-30)**: S4 설계 리뷰(CHANGES_REQUESTED — MAJOR-B1·B2, MINOR-B3·B4·B6, NIT-B7~B11) 반영 — 감사 `reason` 3값(Y·N·INVALID), Q-GUIDE-18 사용자 대기(S4-3 감사 키 부분·S4 배포 WAITING_DECISION), 최악 직렬화 크기 시험, 내보내기 전용 항목 모양 + MASTER 마스킹, 해석 실패 본문, 상한 응답 반환 등. 문서만(코드 없음). 기록 §17.
- **rev 0.3b(2026-11-30)**: S4 설계 재리뷰(APPROVED — MINOR-R1, NIT-R2~R4) 반영 — Q-GUIDE-18 ⓑ·ⓒ의 행별 키(`businessId` 추가 또는 MASTER `keysDigest`)와 골든 v1·ADMIN 정확 키 검사 고정 보류, 대표자 마스크 정규식 경계(첫 code point `*`), 429 `window`, BIZ.md 6행 굵게 표기. S4-1 POI 의존성 확인 결과 §6.6. 기록 §17.
- **rev 0.3c(2026-11-30)**: 사용자 답 **D-GOV-035**(Q-GUIDE-18 권장안 ⓐ — 내보내기 감사에 파일 사업자 키를 남기지 않음, MASTER 항목 9키 그대로) 반영 + S4-3 구현(ADMIN Use Case·controller·gateway·모양·감사·설정, 골든 v1 고정). 기록 §17 끝 'S4-3 구현 기록'. 구현자 작성, 리뷰·검증 전.
- **rev 0.3d(2026-11-30)**: S4-4 화면(버튼·대화상자·다운로드 — T4-18)·S4-5 대장(BR-BIZ-438·456~468 §19, BR-BIZ-031 부분 해소)·PII-MASKING-POLICY Q-PII-10 부분 해소 표기. 기록 §17 끝 'S4-4·S4-5 구현 기록'. 구현자 작성, 리뷰·검증 전. Demo T4-19는 Coordinator 몫(미실행).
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
| P-5 | 번호 조회는 체크섬 불일치를 **호출 전 형식 오류**로 거절한다. **적용 범위(D-GOV-031 ①)**: 등록 1단계 '등록 여부 확인'(새 입력 사전 검사 — 화면)과 생성 경로만. 찾기 경로(사업자 목록 번호 조회·가맹점 번호 검색·가맹점 등록 ①)는 **형식(정규화 뒤 10자리)만** — 저장된 무효 번호 사업자도 번호로 찾는다. | D-GOV-030 ⑩, D-GOV-031 ① | S1 |
| P-6 | Demo 시드·테스트 번호는 **유효 값으로 교체**한다. 체크섬은 **진위 확인이 아니다**. | D-GOV-030 ⑩ | S1 |
| P-7 | 목록 정렬 = **최초 저장일·수정일·상호 오름·내림차순**, '더 보기' 커서 유지. | D-GOV-030 ⑫ | S2 |
| P-8 | 목록 검색 조건 추가 = **계약 상태·영업 담당자('내 담당' 포함)·수정일 기간**. 대표자명 검색은 추가하지 않는다. | D-GOV-030 ⑫ | S2 |
| P-9 | 등록 화면: **누락 칸 자동 이동**, **법인→개인 전환 시 법인번호 지움+안내**, **중복 시 기존 사업자 가맹점 수 + '이 사업자로 가맹점 등록' 링크**, **등록 완료 뒤 상세 상단 다음 업무 안내**(별도 완료 화면 없음). | D-GOV-030 ⑬ | S3 |
| P-10 | 사업자 목록 **마스킹 엑셀 내보내기** — 마스킹 값만, OPERATOR·APPROVER, 내려받을 때마다 감사. | D-GOV-030 ⑦ | S4 |
| P-11 | 범위 = 현재 목록 조건·정렬 그대로, 한 파일 최대 **1,000행(Demo 값 — 운영값 아님)**, 넘으면 파일 없이 '조건을 좁혀 주세요'(부분 파일 없음). | D-GOV-031 ② | S4 |
| P-12 | 열 = 목록 칸과 같음(내부 키 제외), 사업자등록번호 **앞 5자리 표시(`123-45-*****`)**, 대표자 마스킹(`홍**`), 상호 원문, 영업 담당자 열 없음. | D-GOV-031 ③ | S4 |
| P-13 | 형식 xlsx(Apache POI 새 의존성 — 버전 고정·보안 검토), **내려받을 때마다 사유 입력 필수**(감사에는 입력 여부만 — 사유 원문 없음), 수식 주입 방어(`=`·`+`·`-`·`@` 시작 값). | D-GOV-031 ④(커밋 `3cb7237` — 사유 필수로 변경) | S4 |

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
- **불변식(r1 MAJOR-3)** [해석 — 제안 BR-BIZ-455]: 체크섬은 **새 입력 사전 검사(`hasValidCheckDigit`)에서만** 쓴다. 저장된 번호를 다루는 곳 — MASTER 값 객체 생성자·`errorOf`(복원·찾기 parser — D-GOV-031 ① 형식만)·DB CHECK, ADMIN 응답 모양 `REGISTRATION_NUMBER`(`MasterResponseShape.kt:100` — 목록·상세·중복·가맹점 응답 공유), 화면 `isRegistrationNumber`·`displayRegistrationNumber`(`lib/registrationNumber.ts:10,46` — 표시) — 는 **형식(10 ASCII 숫자)만** 본다. 체크섬을 여기에 넣으면 기존 무효 번호 사업자의 목록·상세가 503이 되거나 하이픈 표시가 깨진다. 화면 사전 검사는 새 함수 `isNewRegistrationNumber = isRegistrationNumber && hasValidCheckDigit`로 분리한다.
- MASTER 찾기 parser(`BusinessLookupRequestParser`·`MerchantSearchRequestParser`)는 **형식만**(`errorOf`) — D-GOV-031 ①(§3.3). 체크섬을 넣지 않는다.
- Demo seed: `0000000000`은 유효 → seed 동작 불변. KDoc "형식만 검사된다"는 "형식·검증번호 검사(가중합 0)"로 고친다.
- 체크섬은 진위 확인이 아니다(P-6): 진위확인 상태(`verification_status = NOT_CHECKED`, BR-BIZ-013)는 바뀌지 않는다. 화면 문구에도 '확인됨'·'유효한 사업자' 같은 말을 쓰지 않는다(§3.4).

### 3.3 번호 조회의 체크섬 — 저장된 무효 번호와 충돌 [해결: D-GOV-031 ① — Q-GUIDE-14 대안]

- [결정] P-5 "번호 조회는 호출 전 형식 오류". [결정] P-4 "이미 저장된 번호는 인정".
- [사실] 번호 조회는 3경로(등록 1단계 '등록 여부 확인', 사업자 목록 번호 조회, 가맹점 번호 검색 — 가맹점 등록 ①도 번호 조회 API)다. 체크섬 불일치 번호를 조회에서 막으면 저장된 무효 번호 사업자(Demo 4건)는 번호로 찾을 수 없었다(rev 0.2a 질문).
- **[결정] D-GOV-031 ①(2026-11-30, Q-GUIDE-14 대안)**: 체크섬은 **등록 1단계 '등록 여부 확인'(새 입력 사전 검사)과 새 입력 생성 경로에만** 적용한다. **찾기 경로**(사업자 목록 번호 조회·가맹점 번호 검색·가맹점 등록 ①)는 **형식(정규화 뒤 10자리)만** — 이미 저장된 무효 번호 사업자도 번호로 찾는다. D-GOV-030 ⑩ '번호 조회는 호출 전 형식 오류'의 '형식' = 10자리.
- 적용 위치 [사실 — `f659b59` 코드 확인, S1-3b]:
  - 등록 1단계: 화면 F/`screens/BusinessProfileFormScreen.tsx` `isNewRegistrationNumber`(형식 + 검증번호) 사전 검사 — 불일치면 검증번호 문구·**API 미호출**. 1단계는 **찾기 경로와 같은 번호 조회 API**(`POST /api/businesses/registration-number-lookups`)를 쓰므로, 서버의 검증번호 판정은 없다(화면 사전 검사뿐). 서버에 '목적' 매개변수를 두지 않는다 — 1단계를 우회해 무효 번호를 조회해도 얻는 것은 찾기 경로와 같은 결과이고, 새 번호 수용은 생성 경로(MASTER 생성 parser·factory·ADMIN 생성 사전 검사 — S1)가 막는다 [해석].
  - 찾기 경로: MASTER `BusinessLookupRequestParser`·`MerchantSearchRequestParser` = `errorOf`(형식만), ADMIN `BusinessLookupService`·`MerchantLookupService` = 정규화 뒤 `^[0-9]{10}$` 형식만, 감사 `BusinessAudit.maskedNumber(…, checksum = false)`(무효 번호도 `brn=123*******` — INVALID 아님), 화면 찾기 칸(F/`BusinessesScreen.tsx` 번호 조회·F/`MerchantsScreen.tsx` 번호 검색·F/`MerchantRegistrationScreen.tsx` ①) = `isRegistrationNumber`(형식만).
- 결과: 같은 무효 번호로 새로 등록하려는 사람은 1단계에서 검증번호 문구를 본다(⑬ 중복 안내는 보이지 않음 — 화면 사전 검사가 조회 전에 막는다). 기존 사업자는 사업자 목록 번호 조회로 찾을 수 있다 [사실 — 남는 영향, 사용자 답의 범위].
- S1-3b = 체크섬 추가가 아니라 **'찾기 경로 형식만'을 최종 규칙으로 닫는 일**: 단언 이름·대장·주석의 'Q-GUIDE-14 답 전' 표현 제거, `maskedNumber` 기본값 제거(S1 리뷰 NIT-1 — 모든 호출자가 `checksum`을 명시), 가맹점 번호 검색의 자체 마스킹을 `BusinessAudit.maskedNumber(…, checksum = false)`로 통일(동작 불변), 찾기 칸 화면 시험 추가(T1-08b).

### 3.4 오류 모양·화면 [구현 관례 + 해석]

- 오류 code: **기존 `registrationNumber` `FORMAT`을 그대로 쓴다**(새 code 없음) [구현 관례 — 제안 BR-BIZ-441]. MASTER `BusinessFieldErrorCode`(M/`domain/BusinessFieldError.kt:10-25`)·ADMIN fieldErrors 모양·골든 불변. oracle 관점에서도 '형식 오류' 하나로 묶인다(값·이유 미반환).
- 감사 detail [해석 — 제안 BR-BIZ-442]: `BusinessAudit.maskedNumber(normalized, checksum: Boolean)`로 경로가 체크섬 적용 여부를 넘긴다 — **생성 = true**, 번호 조회·가맹점 번호 검색 = **false**(D-GOV-031 ① — 찾기 경로 형식만). 기본값 없음(모든 호출자가 명시 — S1-3b NIT-1). 적용 경로에서 불일치면 `brn=INVALID`(형식 오류와 같은 값 — BR-BIZ-032 확장), 그 밖은 정규화 값 10자리면 `brn=123*******`. 생성 경로는 PreDetail(역할 검사 전)이 이 함수를 쓰므로 체크섬 불일치 번호로 온 FORBIDDEN 행도 `brn=INVALID`다(번호를 판정 전에 남기지 않는 쪽 — fail-closed).
- 화면: 새 입력 칸(등록 1단계·등록 폼)은 `isNewRegistrationNumber`(형식 + 체크섬 — 복제 벡터 시험), 찾기 칸(사업자 목록 번호 조회·가맹점 번호 검색 F/`MerchantsScreen.tsx:558-587`·가맹점 등록 ①)은 기존 `isRegistrationNumber`(형식만 — D-GOV-031 ①). 화면은 입력을 알고 있으므로 문구를 나눈다: 10자리가 아니면 기존 "사업자등록번호는 숫자 10자리입니다.", 10자리인데 체크섬 불일치면 **"사업자등록번호의 검증번호가 맞지 않습니다. 번호를 다시 확인하세요."**(진위 확인 아님 — '유효'·'확인됨' 문구 금지). 서버 400 FORMAT도 같은 규칙으로 문구를 고른다(보낸 번호가 화면 상태에 있을 때).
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
- 다른 운영자 선택 [구현 관례 — 제안 BR-BIZ-448]: 영업 담당자 후보 API(활성 OPERATOR 표시명)의 불투명 참조를 쓴다. 목록 조회 역할(OPERATOR·APPROVER) 모두 쓸 수 있다(D-GOV-032 — S3-3 구현 기록, BR-BIZ-469). 대응표는 **새 쓰임새 `SalesManagerReferences.Purpose.LIST_FILTER`(별도 세션 속성)** — 등록 폼의 `REGISTRATION` 참조를 무효화하지 않게(B4 BR-BIZ-421 '별도 대응표' 선례). 참조를 풀 수 없으면 400(MASTER 미호출, 감사 없음 — 형식 오류 규칙).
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

## 6. 설계 — S4 사업자 목록 마스킹 엑셀 내보내기

### 6.1 정해진 것 [결정]

| # | 결정 | 근거 |
|---|---|---|
| E-1 | 사업자 **목록** 내보내기를 추가한다(사업자 상세·가맹점·거래 내보내기는 아님 — D-TXOPS-004 유지). 파일에는 **마스킹 값만**(원문 해제 대량 다운로드가 아니므로 D-ADMIN-003 2인 승인 대상 아님 [해석]). 권한 OPERATOR·APPROVER. 내려받을 때마다 감사 | D-GOV-030 ⑦ |
| E-2 | 범위 = **현재 목록 조건·정렬 그대로**. 한 파일 최대 **1,000행(Demo 값 — 운영값 아님, LIVE Gate)**. 넘으면 **파일을 만들지 않고** '조건을 좁혀 주세요'(부분 파일 없음) | D-GOV-031 ② |
| E-3 | 열 = 목록 칸과 같음(내부 키 제외). 사업자등록번호 **앞 5자리 표시 `123-45-*****`**, 대표자 마스킹 `홍**`(`BusinessPiiMask.name`), **상호 원문**, 영업 담당자 열 없음 | D-GOV-031 ③(Q-GUIDE-16 대안 ⓐ) |
| E-4 | 형식 **xlsx**(Apache POI — 새 의존성, 버전 고정·보안 검토). 수식 주입 방어(`=`·`+`·`-`·`@`로 시작하는 값) | D-GOV-031 ④ |
| E-5 | **내려받을 때마다 사유 입력 필수**(화면 입력 + API 필드). 감사에는 **입력 여부 분류만**(`reason=Y`·`N`·`INVALID` — rev 0.3a, §6.4) — 사유 원문·길이·digest는 감사·로그·지표 어디에도 남기지 않는다 | D-GOV-031 ④(커밋 `3cb7237` — Coordinator 전달 변경) |
| E-6 | Q-PII-10(내보내기 규칙 미결) 중 **사업자 목록 부분을 이 작업이 닫는다**(그 밖 내보내기 — 가맹점·거래·정산 — 는 Q-PII-10에 남음). questions.json 표기는 Coordinator 몫 | D-GOV-030 ⑦, D-GOV-031 |

- E-3 '상호 원문' [사실]: rev 0.2a가 지적한 개인사업자 상호의 사람 이름 가능성(r1 MINOR-12 — L-3)은 사용자가 Q-GUIDE-16에서 '상호 원문'을 골라 정했다. 재질문하지 않는다.
- E-3 번호 마스크는 감사·이력 마스킹(BR-BIZ-032 — 앞 3자리 `123*******`)과 **다르다**. 이 마스크는 **내보내기 전용 항목 모양에서만** 쓰고(BR-BIZ-031 '내보내기 채널의 번호 표시'를 이번에 정함), 감사 detail·로그·지표는 계속 BR-BIZ-032 규칙이다 [해석 — 제안 BR-BIZ-460]. 마스킹 위치 = **MASTER**(§6.2 '항목 모양' — rev 0.3a MINOR-B4).

### 6.2 MASTER에서 최대 1,000행을 읽는 방법 [구현 관례 — Reviewer 확인]

[사실 `f659b59`] MASTER 목록 `POST /internal/v1/admin/businesses/searches`는 `limit` 1..50(`BusinessSearchFilter.MAX_LIMIT`, M/`adapter/web/admin/BusinessSearchRequestParser.kt:48-49`), 값 커서 keyset(§4.2). ADMIN 사업자 gateway 응답 읽기 상한은 조회 32 KiB(A/`adapter/integration/HttpMasterBusinessGateway.kt:34,390`), ADMIN 모양 `BUSINESS_LIST` `items` max 50(A/`adapter/integration/MasterResponseShape.kt` `BUSINESS_LIST`). 목록 한 호출 = 사업자 조회 창 1회(`business-reads-per-minute: 30` Demo).

| 안 | 내용 | 판단 |
|---|---|---|
| (a) | ADMIN이 기존 목록 API를 50행씩 최대 20쪽 + 1 반복 | **비채택** — 쪽마다 다른 스냅샷·다른 계약 상태 판정 시각 → 쪽 사이 변경 행 건너뜀·반복(§4.2 동시 변경)이 **한 파일 안에** 생긴다. 1,000행 초과 판정도 21번째 쪽을 읽어야 한다. 한 번 내려받기가 조회 창 21회를 쓴다(30/분 창과 충돌). 목록 감사(BR-BIZ-402·408 — 호출 1회 1행)가 21행 생긴다 |
| **(b)** | **MASTER 새 읽기 endpoint** `POST /internal/v1/admin/businesses/exports` — 목록과 같은 조건·정렬, **한 읽기 TX(REPEATABLE_READ, read-only) + 한 판정 시각 `at`**으로 `limit + 1`행 읽기 | **채택** |
| (c) | 기존 목록 endpoint의 `limit` 상한만 1,000으로 | 비채택 — 화면 목록 경로의 상한(50)·모양·감사 키 행(쪽당 50 — BR-BIZ-408)을 함께 바꾸게 된다 |

(b) 계약 [구현 관례]:

- 요청 본문: 목록 본문과 **같은 조건·정렬 필드**(`displayNamePrefix`·`businessType`·`registrationStatus`·`createdFrom`·`createdTo`·`updatedFrom`·`updatedTo`·`contractStatus`·`salesManager`·`sort`·`direction`) + **`limit`(필수, 1..1,000 정수)**. `after`는 없다(오면 모르는 필드 400). 파싱은 목록 parser의 조건·정렬 해석을 **같은 함수로 공유**(조건 규칙 한 곳 — M/`BusinessSearchRequestParser`에서 조건 부분을 추출, 목록·내보내기 두 진입점) [구현 관례].
- 상한: MASTER 상수 `BusinessExportFilter.MAX_LIMIT = 1_000`(Demo 값과 같은 수 — MASTER는 이보다 큰 요청을 400). 실제 행 수 상한(Demo 1,000)은 **ADMIN 설정**(`paycore.admin.merchant-ops.business-export.max-rows`, 기본값 없음, 1..1,000 — 기동 시 검사)이고 ADMIN이 `limit`으로 보낸다. 운영값은 LIVE Gate. **MASTER `MAX_LIMIT = 1,000` 자체도 LIVE Gate 항목**(운영 상한이 정해지면 MASTER 상수·ADMIN 설정 상한을 함께 다시 정한다 — NIT-B11).
- 읽기: Reader가 `limit + 1`행을 읽는다(목록 Reader와 같은 조건·정렬·계약 상태 SQL 판정 — §4.4, 커서 없음). 응답 `{"items": [...≤ limit], "more": true|false}` — `more = true`이면 **`items`는 비운다**(MASTER가 초과 사실만 알린다 — 부분 데이터를 ADMIN에 보내지 않음, E-2) [구현 관례].
- **항목 모양 = 내보내기 전용 9키**(rev 0.3a MINOR-B4 — 데이터 최소화): `businessName`(원문)·`registrationNumberMasked`(`123-45-*****`)·`representativeNameMasked`(`BusinessPiiMask.name`, 없으면 null)·`businessType`·`registrationStatus`·`contractSummary`·`merchantCount`·`createdAt`·`updatedAt`. **내부 키(`businessId`)·`verificationStatus`·`representativeCount`·번호/대표자 원문·영업 담당자 키는 없다**(파일 열에 쓰지 않는 값은 보내지 않는다).
- **마스킹 위치 = MASTER** [구현 관례 — Reviewer 확인]: 번호 5자리 마스크는 MASTER Domain `BusinessRegistrationNumber.exportMasked()`(새 함수 — 10자리 형식만, 저장된 무효 번호도 같은 마스크, BR-BIZ-455), 대표자는 MASTER `BusinessPiiMask.name`(원본 — ADMIN `maskName`은 그 복제). **BR-BIZ-412 선례(MASTER는 원문, ADMIN이 역할별 마스킹)와 다르게 하는 이유**: BR-BIZ-412는 같은 응답을 역할에 따라 원문(OPERATOR·APPROVER)·마스킹으로 나눠 보여야 하는 목록 화면용이다. 내보내기는 **원문이 필요한 역할이 없는 채널**(E-3 — 모든 역할 마스킹)이라 원문을 ADMIN으로 보낼 이유가 없고, MASTER에서 가리면 ADMIN 메모리·응답 버퍼·장애 덤프에 원문이 생기지 않는다(최소 노출). 상호는 원문 채널이므로 그대로.
- 판정 시각: 목록과 같이 Query Service가 **조회 전에** `at`을 정해 Reader·칸 계산에 넘긴다(§4.4 — 파일 전체가 한 시각 기준).
- MASTER는 감사하지 않는다(목록과 같음 — 감사는 ADMIN 몫). MASTER 로그는 연산·결과·행 수만.
- 질의 비용: 1,000행 × 상관 하위 질의(계약·가맹점 수·대표자) — Demo 규모는 문제 없음, **LIVE Gate EXPLAIN·지연 기록**(L-11 선례 — 운영 준비 완료 아님). MASTER 질의 시간 상한 = **읽기 한 번 전체 예산 상수** `JooqBusinessExportReader.READ_BUDGET_MILLIS`(12s — Demo 값, 운영값 아님 — **LIVE Gate**에서 EXPLAIN·지연 기록과 함께 ADMIN read timeout과 같이 다시 정함)를 문장(최대 7 — 행 1·계약 5·접수 1)마다 **남은 시간**(올림, 최소 1초)으로 jOOQ `queryTimeout`에 건다 — 전체 ≤ 예산 + 1초 < ADMIN 내보내기 read timeout 15s(시험 고정, rev 0.3b 리뷰 MINOR-2). 설정 키는 두지 않는다 [구현 관례].
- MASTER endpoint는 기존 관리 채널과 같이 **`AdminCallSignature` 서명 검증·16 KiB 본문 상한** 아래에 둔다(서명 없음·위조 → 401, 초과 → 413 — 기존 필터 그대로, T4-06).
- 계약 고정: **새 골든 파일** `business-export-response-shape-v1`(목록 v4 파일은 건드리지 않음 — B3 선례), MASTER·ADMIN 같은 배포 단위(§6.10). **골든 v1 고정과 ADMIN 정확 키 검사는 Q-GUIDE-18 답 뒤**(rev 0.3b MINOR-R1 — 답이 ⓑ·ⓒ면 항목 모양이 바뀐다, §6.4). 그 전에는 MASTER Reader·parser·endpoint와 '잠정 모양' 시험(이름에 'Q-GUIDE-18 답 전 잠정'을 적음)만 둔다. ADMIN 모양 `BUSINESS_EXPORT`는 **정확한 키 집합**(9키 — 모르는 키·옛 목록 키 `businessId`·`registrationNumber`·`representativeName` 등이 오면 해석 불가 503)이고, `registrationNumberMasked` = `^[0-9]{3}-[0-9]{2}-\*{5}$`, `representativeNameMasked` = 첫 code point(제어문자·서로게이트 조각 아님 — **`*`도 허용**) + `*` 1~49개(합 2~50 code point) 또는 null — **원문처럼 보이는 값(10자리 숫자·둘째 code point부터 `*` 아닌 이름)은 모양 위반 503**. 경계(rev 0.3b NIT-R2): MASTER 대표자 이름 규칙(`PersonName` — `BusinessTextRule.errorOf`)은 빈 값을 금지하지만(REQUIRED) **첫 글자 `*`는 금지하지 않는다** → 이름 `*`·`*김`의 마스크 `**`는 통과해야 하고, 빈 이름에서만 나오는 `*`(1 code point)는 정상 경로에서 나오지 않으므로 거절(T4-08)(fail-closed — MASTER 결함으로 원문이 와도 파일에 들어가지 않음).
- ADMIN gateway: 내보내기 전용 응답 읽기 상한(+1바이트까지만 읽음 — 넘으면 해석 불가 503), 전용 read timeout(Demo 15s, 기동 시 1..60s 검사). **상한 도출 규칙(rev 0.3a MINOR-B3)**: 상한 = ⌈(최악 직렬화 크기 실측 × 1.25) / 64 KiB⌉ × 64 KiB. 최악 = 1,000행 × 모든 필드 최대 길이(상호 100 code point·대표자 마스크 최대 — 모두 4바이트 문자, 시각 최장, 열거 최장 값, `contractSummary` 최장 모양)를 MASTER 실제 직렬화기로 만든 바이트 수(T4-07에서 측정·기록). 계산 추정 ≈ 0.8 MB(항목 ≈ 800바이트 — 상호 400바이트 + 키 이름·나머지 값) → **1 MiB 후보**, 실측이 후보 × 0.8을 넘으면 규칙대로 올린다. ADMIN 모양 `BUSINESS_EXPORT` = `items` max(설정 `max-rows`) + `more` 불리언, `more = true`면 `items` 빈 배열이어야 함(아니면 해석 불가 503) [구현 관례].

### 6.3 ADMIN API [구현 관례]

- `POST /api/businesses/exports` — 본문(JSON, 16 KiB 상한 — 기존 ADMIN 본문 상한): 화면 목록 본문과 같은 조건·정렬 필드(`salesManager` = `MINE` 또는 `salesManagerRef` 불투명 참조 — §4.3 `LIST_FILTER`) + **`reason`**. `after`·`limit`·`registrationNumber`는 없다(오면 400). POST인 이유: 조건·사유를 URL·접근 로그에 두지 않는다(C-6 관례).
- `reason` [결정 E-5 + 구현 관례 — 제안 BR-BIZ-465]: JSON 문자열, **앞뒤 공백 제거 뒤 1~200 code point**, 제어문자(U+0000~U+001F·U+007F, 줄바꿈 포함) 금지, 짝 없는 서로게이트 금지. 없음·null·공백만 → `REQUIRED`, 200 초과 → `TOO_LONG`, 그 밖 → `FORMAT`. 오류는 기존 fieldErrors 모양 `[{path:"reason", code}]`(값 없음). **감사용 분류**(rev 0.3a MAJOR-B1 — 감사 시점의 실제 입력): 규칙을 만족 → `Y`, 없음·null·공백만 → `N`, 그 밖 위반(길이·제어문자·서로게이트·문자열 아님) → `INVALID`. 분류는 Use Case 진입 직후 한 번 계산하고 원문은 그 뒤 형식 판정 외에는 쓰지 않는다(원문·길이·digest를 감사·로그에 남기지 않음).
- 성공 응답 200: 본문 = xlsx 바이트, `Content-Type: application/vnd.openxmlformats-officedocument.spreadsheetml.sheet`, `Content-Disposition: attachment; filename="businesses-<yyyyMMdd-HHmmss>.xlsx"`(KST 생성 시각만 — **조건·상호·번호·사유 없음**), `Cache-Control: no-store`, `Pragma: no-cache`, `X-Content-Type-Options: nosniff`, `Content-Length`.
- 실패 응답(JSON — 기존 ADMIN 오류 모양): 400 `INVALID_INPUT`(조건·사유 형식, 영업 담당자 참조 실패), 403 `FORBIDDEN`, 422 **`EXPORT_TOO_LARGE`**(행 상한 초과 — 본문에 `maxRows`(설정 값) 포함, 화면 '조건을 좁혀 주세요'), 429 `RATE_LIMITED`(본문에 **`window`** = `EXPORT`(내보내기 전용 창) | `BUSINESS_READ`(사업자 조회 공용 창) 열거와 `perMinute`(찬 창의 설정 값) — rev 0.3b NIT-R3, 화면 문구는 `window`로 고른다), 503 `UNAVAILABLE`(MASTER 실패·해석 불가·파일 생성 실패)·`AUDIT_UNAVAILABLE`. 오류 본문에 조건·사유·행 값 없음.
- 판정 순서(목록 B3 선례 + 사유) — **Use Case `BusinessExportService`**(A/`application/`, 포트 `BusinessExportUseCase`):
  1. 앞단: 계정 ACTIVE + 업무 조회 역할(`BusinessAudit.frontGate`) — 아니면 403, **감사 없음**(기존 앞단 규칙).
  1a. **해석 실패 본문**(rev 0.3a MINOR-B6 — 목록 `rejectMalformedSearch` 선례, A/`application/BusinessQueryService.kt:94`): JSON 해석 실패·중복 key·모르는 필드·본문 상한 이내 비객체 → 내보내기 역할(OPERATOR·APPROVER — 목록의 VIEW 자리) **밖이면 403 + 감사 `FORBIDDEN` detail 고정 `body=MALFORMED;reason=-`**(본문에서 아무것도 꺼내지 않음), **안이면 400, 감사 없음**. 본문 16 KiB 초과는 해석 없이 413·감사 없음(BR-BIZ-039 관례).
  2. 역할: **OPERATOR·APPROVER**(`BusinessPermissions.EXPORT` 새 집합) — 아니면 403 + 감사 `FORBIDDEN`. 이 행은 사유 판정 **전**이므로 detail `reason`은 실제 입력 분류(`Y`·`N`·`INVALID` — 사유 없이 온 VIEWER는 `reason=N`), 조건 키도 목록 관례대로 실제 입력(형식 위반 값은 `INVALID`).
  3. 형식: 조건·정렬(목록과 같은 `wellFormed`) + `reason`(위 규칙) + 영업 담당자 참조 풀기 — 실패면 **400, MASTER 미호출, 감사 없음**(BR-BIZ-409 '형식 오류는 남기지 않는다' 관례 — Coordinator 전달 '사유 없음 → 400·MASTER 미호출·감사 없음'과 같음).
  4. 한도: **내보내기 전용 창**(actor별 분당 **3회 — Demo 값**, `paycore.admin.merchant-ops.business-export.per-minute`, 기본값 없음 1..60) → 그다음 **사업자 조회 창**(`business-reads-per-minute` 공용 — 1회 소비). 하나라도 초과면 429 + 감사 `RATE_LIMITED`.
  5. MASTER 호출(**DB TX 밖** — gateway가 TX 안 호출을 거부하는 기존 관례). 실패·해석 불가 → 503 + 감사 `UNAVAILABLE`.
  6. `more = true` → 422 `EXPORT_TOO_LARGE` + 감사 `LIMIT_EXCEEDED`(파일 없음).
  7. 파일 생성(ADMIN 메모리 — §6.5). 실패 → 503 + 감사 `UNAVAILABLE`(`file=FAILED`).
  8. 감사 `OK`(아래 detail) — **감사 쓰기 실패면 파일을 돌려주지 않는다**(503 `AUDIT_UNAVAILABLE` — BR-BIZ-411 선례). 감사가 커밋된 뒤에만 응답 본문을 쓴다.
- 응답 유실 [해석]: 감사 커밋 뒤 응답이 끊기면 감사는 'OK'인데 사용자는 파일이 없다 — 내보내기는 읽기 전용(금융·업무 효과 없음)이므로 다시 내려받는다(새 사유 입력, 새 감사 행). 감사 행은 '파일을 만들어 보냄'의 기록이지 '받음'의 증명이 아니다(문서·화면 안내 불요 — 운영 매뉴얼 항목).

### 6.4 감사 [구현 관례 — 제안 BR-BIZ-462]

- action **`BUSINESS_LIST_EXPORTED`**(새 action — ADMIN 감사 action 허용 목록·감사 화면 라벨에 추가), 결과 `OK`·`FORBIDDEN`·`RATE_LIMITED`·`LIMIT_EXCEEDED`·`UNAVAILABLE`. 한 호출 = 1행. 대상(targetRef) 없음.
- detail = 목록 감사 detail(§4.6 — 고정 key 순서, 값 문자 `[A-Za-z0-9_:.,*-]`, 500자)에서 `after`·`limit`·`count`·`more`를 빼고 내보내기 키를 더한다:
  `name=Y;nameLen=2;type=-;status=REGISTERED;from=-;to=-;ufrom=-;uto=-;contract=CONTRACT_ACTIVE;sm=MINE;sort=UPDATED_AT;dir=DESC;reason=Y;max=1000;rows=37;file=OK`
  | key | 값 |
  |---|---|
  | `reason` | `Y`(유효 사유 입력) / `N`(없음·null·공백만) / `INVALID`(형식 위반) / `-`(해석 실패 본문 `body=MALFORMED`) — **감사 시점의 실제 입력 분류**(rev 0.3a MAJOR-B1: FORBIDDEN 행은 사유 판정 전이라 `N`·`INVALID`가 나올 수 있다. OK·RATE_LIMITED·LIMIT_EXCEEDED·UNAVAILABLE 행은 형식 통과 뒤라 항상 `Y`). 사유 원문·길이·digest 없음(E-5) |
  | `max` | 이번 호출의 행 상한(설정 값 — 상한 변경 추적) |
  | `rows` | 파일 행 수(`OK`) / `-`(그 밖) |
  | `file` | `OK` / `TOO_LARGE`(`LIMIT_EXCEEDED`) / `FAILED`(파일 생성 실패) / `-` |
- **파일에 담긴 사업자 키의 기록 = Q-GUIDE-18 사용자 답 대기(WAITING_DECISION — rev 0.3a MAJOR-B2)**: 안 ⓐ 기록 안 함(조건·정렬·판정 시각·행 수만 — 기존 자식 표는 쪽당 50·action `BUSINESS_LIST_VIEWED` 전용, AdminAuditEventBusinessListTargetsSpec) / ⓑ 자식 표에 키 최대 1,000개(상한·action 확장 — ADMIN migration, 감사 TX 1,000행 쓰기) / ⓒ 순서 있는 키 목록의 SHA-256 digest + 행 수(detail `keys=<64 hex>` — 재현 시 같은 조건 재조회로 대조, 데이터가 바뀌면 불일치만 알 수 있음). ⓐ는 데이터가 바뀐 뒤 '어느 사업자가 파일에 있었나'를 재현하지 못한다. **답 전에는 이 부분을 구현·배포하지 않는다**(감사 detail의 다른 키·나머지 S4-3은 진행 가능 — 답이 ⓒ면 detail에 `keys` 키를 `rows` 앞에 더하고, ⓑ면 자식 표 확장 단계가 추가된다).
- **행별 키의 출처**(rev 0.3b MINOR-R1): §6.2 9키 모양에는 `businessId`가 없어 ADMIN이 ⓑ·ⓒ의 키를 만들 수 없다. 답이 **ⓑ**면 내보내기 항목에 **`businessId`(내부 키 — 개인정보 아님, 파일 열에는 쓰지 않음)**를 더한다(10키). 답이 **ⓒ**면 같은 `businessId` 추가 또는 **MASTER가 응답에 `keysDigest`(items 순서 키 목록의 SHA-256 hex 64자 — 직렬화는 ⓒ 답 때 고정)를 싣는** 안 중 하나를 그때 정한다(구현 관례 — 키 원본이 ADMIN에 오지 않는 쪽이 후자). 답이 ⓐ면 9키 그대로. 따라서 **골든 `business-export-response-shape-v1` 고정과 ADMIN `BUSINESS_EXPORT` 정확 키 검사는 Q-GUIDE-18 답 뒤**에 하고, MASTER Reader·parser·endpoint(행 선택·순서·`more`)는 답과 무관하므로 먼저 진행한다.
- 실패 처리: 감사 쓰기 실패 → 파일 미반환(위 8). FORBIDDEN·RATE_LIMITED·LIMIT_EXCEEDED·UNAVAILABLE의 감사 실패 → `AUDIT_UNAVAILABLE`(503).

### 6.5 파일 생성(ADMIN) [결정 E-3·E-4 + 구현 관례]

- 위치: ADMIN `adapter/export/PoiBusinessListWorkbookWriter`(포트 `BusinessListWorkbookWriter` — Application은 POI 타입을 모른다; 입력 = 마스킹·표기가 끝난 행 목록, 출력 = `ByteArray`). 표기 변환(마스킹은 MASTER — §6.2)은 Application 순수 함수 `BusinessExportRows`(POI 무관 — 단위 시험 대상).
- 시트 1개(이름 `사업자 목록`), 1행 머리글, 그 뒤 데이터 행. 열(목록 화면 칸 순서 — F/`screens/BusinessesScreen.tsx:103` `SEARCH_COLUMNS`에서 '상세' 제외):

| 열 | 값 |
|---|---|
| 사업자등록번호 | MASTER가 보낸 `registrationNumberMasked`(`123-45-*****` — MASTER `exportMasked`, §6.2) 그대로. ADMIN은 모양만 다시 본다 |
| 상호 | 원문(E-3) — 수식 주입 방어 대상 |
| 대표자 | MASTER가 보낸 `representativeNameMasked`(`BusinessPiiMask.name`) 그대로 — **조회자 역할과 무관하게 항상 마스킹**(목록 화면은 OPERATOR·APPROVER 원문 — BR-BIZ-401 — 이지만 파일은 E-3). null → 빈 칸 |
| 사업체 구분 | 화면 표기(`BUSINESS_TYPE_LABELS` — '개인'·'법인', 없음 '미입력' — rev 0.3b 사실 정정: 화면 문구는 '개인사업자'가 아니다) |
| 등록 상태 | 화면 표기(임시저장·등록 완료 등) |
| 계약 상태 | 화면 표기(목록 칸과 같은 문구 — 접수는 '계약 진행 · …' 접두) |
| 가맹점 수 | 숫자 셀(정수) |
| 최초 저장일·수정일 | KST `yyyy-MM-dd HH:mm:ss`(화면 F/`lib/format.ts` `formatKst`와 같은 표기) 문자열 셀 |

- 표기 대응표(구분·등록 상태·계약 상태 문구): 화면 상수(F/`lib/businessProfile.ts`·`BUSINESS_CONTRACT_STATUS_LABELS` 등)의 **ADMIN 복제 목록** + 직렬화 SHA-256 상수 대조 시험(§3.2 체크섬 벡터 선례 — 한쪽만 바뀌면 RED) [구현 관례 — 제안 BR-BIZ-467]. 모르는 열거 값 → 파일 생성 실패(503, fail-closed — 빈 칸으로 내보내지 않음).
- 셀 종류: 가맹점 수만 숫자, **나머지는 모두 문자열 셀**(`setCellValue(String)`) — **수식 셀을 만들지 않는다**(POI `setCellFormula` 사용 금지 — 소스 검사 시험).
- **수식 주입 방어** [결정 E-4 + 구현 관례 — 제안 BR-BIZ-466]: 문자열 셀 값이 `=`·`+`·`-`·`@` 또는 **탭(U+0009)·CR(U+000D)**, 전각 `＝`(U+FF1D)·`＋`(U+FF0B)·`－`(U+FF0D)·`＠`(U+FF20)로 시작하면 앞에 **`'`(U+0027)를 붙인다**(값이 바뀐 것이 보이고, 사용자가 CSV로 다시 저장해도 무력화가 유지된다). 대상 = 모든 문자열 셀(실제로 걸릴 수 있는 것은 상호 — 대표자 마스크·번호 마스크·표기·시각은 숫자·한글로 시작). 탭·CR은 상호 규칙(`DisplayName` — 제어문자 금지)상 나오지 않지만 방어를 같은 함수 하나로 둔다.
- 문서 메타데이터: 작성자·마지막 수정자·회사 등 core/extended properties를 **비운다**(POI 기본 작성자 `Apache POI` 제거, 운영자 이름 없음). 숨은 시트·이름 정의·외부 링크·하이퍼링크·주석·매크로(xlsm 아님) 없음.
- 메모리: `XSSFWorkbook`(메모리) — **`SXSSFWorkbook` 금지**(행을 임시 파일로 디스크에 내려 마스킹 데이터라도 서버 디스크에 남는다). 1,000행 × 9열은 수 MB 이내. 쓰기 뒤 `close()`. 서버 임시 파일 0건을 시험으로 확인(`java.io.tmpdir` 전후 비교).
- 파일 바이트는 ADMIN 메모리에서만 만들고 응답으로 보낸 뒤 버린다(저장·캐시·로그 없음).

### 6.6 Apache POI 의존성·보안 검토 [결정 E-4 + 구현 관례 — S4-1 산출물]

- 모듈: `org.apache.poi:poi-ooxml`만(`internal-admin` `implementation` — 다른 앱·`libs`에 넣지 않음). **Boot BOM 관리 밖** → version catalog `libs.versions.toml`에 정확한 버전 고정(범위·`+`·`latest` 금지).
- 버전 선택 기준(S4-1에서 확정·기록): Apache POI **5.x 최신 안정 GA**, 공개 2주 이상 경과, 알려진 CVE 없음(OSV/NVD 확인 기록). 이 문서 작성 시점의 후보 = 5.4.x 계열 [사실 확인 필요 — S4-1에서 Maven Central·POI 공식 changes 페이지로 확인하고 정확한 버전을 기록한다. 이 문서는 버전을 확정하지 않는다].
- Boot BOM 호환(S4-1 확인 — `./gradlew :apps:internal-admin:dependencyInsight`·`dependencies` 결과를 보고서에 남김):
  - 전이 의존성 `commons-codec`·`commons-io`·`commons-compress`·`commons-collections4`·`commons-math3`·`xmlbeans`·`SparseBitSet`·`curvesapi`·`log4j-api` 중 **Boot BOM이 관리하는 것(`commons-codec`·`log4j-api` 등)은 BOM 버전으로 정렬**되는지, POI가 요구하는 하한을 만족하는지 확인. 하한 불만족이면 POI 버전을 낮추거나 Coordinator에 보고(BOM 버전을 임의로 덮어쓰지 않는다).
  - `log4j-api`: Boot 기본 Logback + `log4j-to-slf4j` 브리지로 흘러야 한다(`log4j-core` 유입 금지 — 의존성 시험). POI 내부 로그에 셀 값이 나오지 않음을 canary로 확인.
  - Java 25·Kotlin 컴파일·`frontendTypecheck`와 무관 — ADMIN 기동·기존 시험 회귀.
- **S4-1 확인 결과(2026-11-30, rev 0.3b — 구현자 기록, Verifier 재확인 대상)**:
  - 버전 = **`org.apache.poi:poi-ooxml:5.5.1`**(catalog `apache-poi = "5.5.1"` — Maven Central `maven-metadata.xml` 5.x 최신, `poi-ooxml-5.5.1.pom` Last-Modified 2025-11-26 → 공개 1년 경과. 6.0.0(2026-10-19)은 새 major라 제외).
  - `:apps:internal-admin:dependencies --configuration runtimeClasspath`: `poi-ooxml`·`poi`·`poi-ooxml-lite` 5.5.1, `xmlbeans` 5.3.0, `commons-compress` 1.28.0, `commons-io` 2.21.0, `commons-collections4` 4.5.0, `commons-math3` 3.6.1, `SparseBitSet` 1.3, `curvesapi` 1.08 — 이들은 Boot 4.1.1 BOM이 관리하지 않는다(BOM pom에 버전 속성 없음 — POI 요구 버전 그대로). **BOM 관리 항목은 BOM 버전으로 정렬**: `commons-codec` 1.20.0 → **1.21.0**(BOM), `log4j-api` 2.24.3 → **2.25.5**(BOM `log4j2.version`), `commons-lang3`(xmlbeans) 3.18.0 → 3.20.0(BOM). 모두 POI 요구 하한 이상(상향만). `commons-logging` 1.4.0은 POI 이전부터(spring-session-core 경유) 같다.
  - `log4j-core` 0건(모든 앱 runtime), `log4j-api`는 Boot BOM `log4j-to-slf4j` 2.25.5 브리지로 Logback에 흐른다. POI 선택 의존성(BouncyCastle·xmlsec·PDFBox·Batik)은 runtime에 없다.
  - 다른 앱 runtime에 POI 0건(master-api·payment-api·financial-batch·institution-simulator) — 관문 `verifyRuntimeDependencyPolicy`(build-logic `paycore.kotlin-app`, `check`에 연결: log4j-core 금지 전 앱, POI는 internal-admin만; 허용 목록을 비우면 internal-admin이 실패함을 변이로 확인).
  - OSV(`api.osv.dev/v1/query`, 2026-11-30) 취약점 0건: poi-ooxml·poi·poi-ooxml-lite 5.5.1, xmlbeans 5.3.0, commons-compress 1.28.0, commons-io 2.21.0, commons-collections4 4.5.0, commons-math3 3.6.1, SparseBitSet 1.3, curvesapi 1.08, commons-codec 1.20.0. 라이선스(Maven pom 표기): POI·xmlbeans·SparseBitSet·commons = Apache-2.0, curvesapi 1.08 = 'BSD License'(POI 배포 의존성 — 판본 세부는 SBOM으로 Verifier 재확인).
  - POI 내부 로그 canary(셀 값이 로그에 없음)는 writer 단계(S4-3/파일 생성)에서 확인한다.
- 보안 검토 체크리스트(S4-1 보고서): ① **쓰기 전용** — ADMIN은 xlsx를 **읽지 않는다**(업로드·파싱 경로 없음 → XXE·zip bomb 입력 위험 없음; POI 읽기 API 사용 금지를 소스 검사 시험으로 고정) ② 수식 셀 없음·수식 주입 방어(§6.5) ③ 매크로·외부 링크·OLE 개체 없음(xlsx, 생성 코드가 만들지 않음 — 생성 파일의 zip 항목 목록이 허용 목록과 같음을 시험) ④ 메타데이터 비움 ⑤ 임시 파일 없음(XSSF) ⑥ 전이 의존성 CVE 확인(OSV) ⑦ 라이선스 Apache-2.0 확인.

### 6.7 화면 [구현 관례 — 제안 BR-BIZ-468]

- F/`screens/BusinessesScreen.tsx` 목록 필터 줄 끝(정렬 선택 옆)에 **'엑셀 내려받기'** 버튼 — **OPERATOR·APPROVER에게만** 보인다(세션 역할 — 서버가 다시 판정).
- 기준 조건: **마지막으로 검색해 목록에 보이는 결과의 조건·정렬**(입력 중인 조건이 아님 — 화면 목록 메모리의 '적용된 조건'). 번호 조회 결과를 보고 있을 때·목록을 아직 읽지 않았을 때는 버튼 비활성(번호 조회는 목록이 아니다 — C-6).
- 누르면 대화상자: 안내("현재 목록 조건으로 최대 행 수(Demo 값)까지 내려받습니다. 파일에는 사업자등록번호 앞 5자리·대표자 마스킹 값이 들어가고 상호는 원문입니다. 파일은 **내려받는 시점의 데이터**로 다시 만들어지므로 지금 화면에 보이는 목록과 다를 수 있습니다. 내려받기는 감사 기록에 남습니다.")(rev 0.3a NIT-B9), **'내려받는 사유'** 입력(필수, 1~200자 — 글자 수 표시), '내려받기'·'취소'. 사유가 비면 화면 오류 '내려받는 사유를 입력하세요.'(API 미호출). 서버 400 `reason` fieldErrors도 같은 칸에 표시.
- 영업 담당자 조건: 대화상자는 목록 조건을 그대로 쓰므로 **목록의 영업 담당자 조건 규칙을 그대로 물려받는다** — S3-3(D-GOV-032, BR-BIZ-469)부터 APPROVER도 조회 권한 범위 안의 특정 영업 담당자를 고를 수 있다(이전 판의 'BR-BIZ-448 비고 — APPROVER는 전체·내 담당만'은 대체). 내보내기가 목록 조회 범위를 넓히지 않는다.
- 사유는 **대화상자 메모리에만** — URL·브라우저 저장소·콘솔 로그 없음, 대화상자를 닫거나 성공하면 지운다.
- 성공: 응답 Blob → `URL.createObjectURL` → 임시 `<a download>` 클릭 → **다음 tick(`setTimeout(…, 0)`)에** `revokeObjectURL`·요소 제거(같은 tick에 해제하면 일부 브라우저에서 다운로드가 시작되기 전에 끊긴다 — NIT-B8). 파일명은 응답 `Content-Disposition`의 값(서버 값 그대로 — 화면이 조건으로 이름을 만들지 않음).
- 422 `EXPORT_TOO_LARGE` → 대화상자 안에 '조건을 좁혀 주세요. 한 번에 최대 {maxRows}행(Demo 값)까지 내려받을 수 있습니다.' 429 → `window = EXPORT`면 '내려받기는 분당 {perMinute}회(Demo 값)까지입니다.', `BUSINESS_READ`면 기존 사업자 조회 한도 문구(분당 {perMinute}회 — rev 0.3b NIT-R3) — **숫자는 응답 본문 값**(화면 상수 없음 — NIT-B7; 대화상자 안내의 '최대 1,000행'도 같은 이유로 숫자 없이 '최대 행 수(Demo 값)'로 쓰거나, 화면 설정 응답이 생기면 그 값) 503·`AUDIT_UNAVAILABLE` → 기존 오류 문구(파일 없음). 400 영업 담당자 참조 만료 → '선택한 영업 담당자를 다시 골라 주세요.'(목록 '다시 읽기' 처리와 같은 후보 다시 받기 — §4.2 ⑦ 규칙 재사용).
- 진행 중에는 버튼·대화상자 '내려받기' 비활성(중복 클릭 1회만 — 감사 행 중복 방지 겸).

### 6.8 로그·지표 [구현 관례]

- 로그: `operation=business-export result=<분류> rows=<n>`만 — 조건 값·상호·번호·대표자·사유·파일명 없음. MASTER 로그도 연산·결과·행 수만.
- 지표: `paycore.admin.ops.business_list_export{result}`(counter — result 열거만), `paycore.admin.ops.business_list_export_rows`(distribution summary, label 없음). 조건·사유 label 없음.
- 사유·요청 본문은 예외 메시지·`toString`에 넣지 않는다(본문 객체 `toString` 가림 — `BusinessSearchCriteria.toString` L-3 선례).

### 6.9 8대 원칙 증거 (S4)

| 원칙 | S4 |
|---|---|
| Financial Consistency | 읽기 전용 — 결제·정산·기준정보 효과 없음. 파일 행 = MASTER 한 스냅샷의 목록 행(칸 값은 목록과 같은 Domain 계산) |
| Transaction Safety | MASTER 한 읽기 TX(REPEATABLE_READ read-only) + 한 판정 시각. MASTER 호출·파일 생성은 ADMIN DB TX 밖, 감사 1행 = ADMIN 로컬 TX 하나, 감사 커밋 뒤에만 응답 |
| Idempotency | 읽기라 멱등키 없음 — 같은 내려받기를 다시 하면 새 감사 행(의도: 내려받을 때마다 감사 E-1). 화면 중복 클릭 방지 |
| Concurrency Control | 쪽 반복 대신 한 스냅샷(§6.2 (a) 비채택 근거 — 파일 안 중복·누락 없음, T4-04) |
| Recoverability | 실패 시 파일 없음(부분 파일 없음 — E-2), 응답 유실은 다시 내려받기. 의존성 롤백 = 배포 단위 되돌림(DDL 없음) |
| Reconciliation | 파일 행 = 같은 조건의 목록 결과(대조 시험 T4-05), 감사 `rows`·조건 키로 범위 재현, 파일 키 기록은 Q-GUIDE-18 답(ⓐ 없음·ⓑ 키·ⓒ digest) |
| Auditability | 시도마다 `BUSINESS_LIST_EXPORTED` 1행(사유 입력 여부·조건·행 수·결과), 감사 실패 = 파일 미반환 |
| Observability | 결과별 counter·행 수 분포, 값 없는 로그. 질의 시간·EXPLAIN은 LIVE Gate |

- Kafka·Redis는 쓰지 않는다 — 동기 읽기 1회와 actor별 메모리 창으로 충분하고(Demo 단일 인스턴스), 금융 안전성은 MASTER 스냅샷·ADMIN 감사 TX가 보장한다(도입이 이를 대체하지 않는다). 다중 인스턴스 한도 공유는 기존 창들과 같이 LIVE Gate 항목.
- JPA: 이번 변경은 jOOQ 읽기(MASTER Reader — CQRS 조회)와 ADMIN 감사 기록(기존 감사 모듈 경로)뿐이라 **새 JPA Entity·매핑 변경이 없다**. 감사 action 추가는 기존 감사 Entity의 값 추가다(열·제약 변경 없음 — S4-3에서 action 허용 목록이 DB CHECK인지 코드인지 확인, DB CHECK이면 ADMIN migration 1개 — 다음 V 번호는 S4-3에서 확인).

### 6.10 배포·단계 [구현 관례]

- 배포 단위: MASTER(export endpoint·parser·Reader limit·골든 v1)·ADMIN(의존성·Use Case·gateway·모양·감사 action·설정)·화면 **같은 배포 단위**. **S4 배포는 Q-GUIDE-18 답 뒤**(WAITING_DECISION — 감사 키 기록 방식이 감사 detail·스키마를 정한다). MASTER만 먼저면 쓰는 곳이 없고(안전), ADMIN만 먼저면 MASTER 404 → 503(파일 없음 — 안전). DDL 없음(감사 action이 DB CHECK면 ADMIN migration — 온라인 변경 여부 S4-3 확인).
- 단계는 §9 S4-1~S4-5.

---

## 7. 판단 표 요약

| 쟁점 | 선택 | 성격 |
|---|---|---|
| 정규화 위치 | ADMIN 입구 3경로, MASTER 불변 | [결정] ⑨ |
| 제거 문자 | `-`·공백·탭만, 그 밖 FORMAT | [구현 관례] |
| 체크섬 위치 | 값 객체 순수 판정 + MASTER 생성 parser·생성 factory, ADMIN·화면 복제(복제 목록 + 해시 대조). 생성자·복원·validate·응답 모양·표시 밖 | [해석] |
| 정규화 시점 | Use Case 진입 직후(감사 detail·역할 검사 전), 가맹점 검색은 criteria 재구성 | [해석] |
| 체크섬 오류 code | 기존 FORMAT, 화면이 문구 구분 | [구현 관례] |
| 조회의 체크섬 | 찾기 경로 형식만, 등록 1단계 = 화면 사전 검사 | [결정] D-GOV-031 ① |
| 중요정보 변경 새 번호 | 경로 없음 — 번호 정정 기능 때 적용 | [해석] |
| 기본 정렬 | `(created_at, business_id) DESC` | [해석] |
| 커서 | 값 커서(MASTER 소유, ADMIN 불투명, 감사는 사업자 키만) | [구현 관례] |
| 계약 상태 조건 | SQL 판정 + Domain 대조 시험, 같은 판정 시각 | [해석] |
| 수정일 | `business.updated_at`(배정·계약 사건 제외) | [해석] |
| 영업 담당자 조건 | 현재 배정, '내 담당' = 세션 계정, 별도 참조 대응표 | [해석] + [구현 관례] |
| 가맹점 수 | 종료 포함, 요약 2곳에 추가 | [해석] |
| 가맹점 등록 링크 | REGISTERED·OPERATOR, 상세와 같은 이관 경로 | [해석] |
| 완료 안내 | REGISTERED 전이 직후 1회, 메모리 | [구현 관례] |
| 엑셀 범위·열·형식·사유 | 현재 조건·정렬, 1,000행(Demo), 번호 앞 5자리·대표자 마스킹·상호 원문, xlsx, 사유 필수(감사는 입력 여부만) | [결정] D-GOV-031 ②③④ |
| 엑셀 MASTER 읽기 | 새 export endpoint — 한 스냅샷·한 판정 시각, `limit + 1`, 초과면 items 비움 | [구현 관례] |
| 엑셀 파일 생성 | ADMIN 메모리 XSSF(임시 파일 없음), 문자열 셀 + `'` 접두 방어, 메타데이터 비움 | [구현 관례] |
| 엑셀 감사 | `BUSINESS_LIST_EXPORTED` 시도마다 1행, `reason`(Y·N·INVALID·-)·`rows`, 파일 키 기록은 Q-GUIDE-18 대기 | [구현 관례] + [사용자 대기] |
| 엑셀 항목 모양·마스킹 | 내보내기 전용 9키, 번호·대표자 마스킹은 MASTER(원문 미전송), ADMIN 정확 키·마스크 모양 검사 | [구현 관례] |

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
| T1-08 | ADMIN 서비스 | 번호 조회·가맹점 번호 검색: 하이픈 입력 정규화 후 조회(감사 마스킹 값), 형식 오류 `brn=INVALID`·버킷 미소모 |
| **T1-08b** | 찾기 경로 형식만(D-GOV-031 ①) | ADMIN 서비스: 저장된 무효 번호(하이픈 포함)로 번호 조회·가맹점 번호 검색 → 찾음, MASTER 인자 = 정규화 값, 감사 `brn=123*******`(INVALID 아님), VIEWER FORBIDDEN 행도 마스킹(생성은 `brn=INVALID`). MASTER parser: 번호 조회·가맹점 번호 검색 parser가 무효 번호 통과. 화면: 사업자 목록 번호 조회·가맹점 번호 검색·가맹점 등록 ①이 10자리 무효 번호로 API 호출·검증번호 문구 없음, 등록 1단계는 검증번호 문구·미호출(T1-14) |
| T1-09 | M·A·F 벡터(r1 MINOR-1·r2 ②) | 세 복제 목록(M·A·F)을 §3.2 직렬화로 SHA-256 → **세 시험 모두 같은 상수 해시 문자열** 단언 + 각 판정이 자기 목록을 통과 — 한쪽 목록만 바뀌면 RED |
| T1-10 | MySQL 경쟁 | 같은 번호를 `123-45-67891`·`1234567891`로 다른 키 동시 생성 n건 → SUCCEEDED 1·DUPLICATE n-1(BR-BIZ-003), 현재 행 1 |
| T1-11 | 멱등 | 같은 `submissionId`로 하이픈·무하이픈 본문 → 두 번째는 재생(409 아님), 응답 유실 뒤 재전송 → 저장 결과 재생 |
| T1-12 | 지문 골든 | `BusinessCommandFingerprintGoldenSpec` 바이트 불변(교체하지 않는 벡터 — §2.6 ①) |
| T1-13 | canary | 원 입력(하이픈 포함)·원문 번호: 로그·`admin_audit_event`·`admin_request`·이력·outbox 0건(BR-BIZ-032·033) |
| **T1-17** | 저장된 무효 번호 회귀(r1 MAJOR-3) | MASTER MySQL: 무효 번호 행(Invalid Fixture)이 사업자 목록·상세·번호 조회·가맹점 목록·가맹점 번호 검색(찾기 경로 = 형식만, D-GOV-031 ①)에 나오고, 그 사업자로 **가맹점 등록 성공**(BR-BIZ-022·320 자격 충족 Fixture), **중요정보 변경 제안 실행 성공**. ADMIN: 무효 번호를 담은 목록·상세·중복·가맹점 응답이 `MasterResponseShape` 통과(503 아님). 화면: 무효 번호 응답이 `displayRegistrationNumber`로 하이픈 표시. 조회 경로 = 형식만(D-GOV-031 ① — T1-08b) |
| T1-14 | 화면 | 1단계 확인·등록 폼(새 입력 칸): 10자리 불일치 → 검증번호 문구, API 미호출; 9자리 → 기존 문구; 서버 400 FORMAT → 같은 문구 규칙; '확인됨'·'유효' 문구 0건. 찾기 칸(가맹점 번호 검색·사업자 목록 번호 조회·가맹점 등록 ①)은 형식만 — T1-08b |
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

### 8.3a S4 마스킹 엑셀 내보내기

| ID | 계층 | 내용 |
|---|---|---|
| T4-01 | 의존성(S4-1) | `poi-ooxml` 정확한 버전 고정(catalog), `dependencyInsight` 보고 — Boot BOM 관리 전이 의존성이 BOM 버전, `log4j-core` 없음, 다른 앱 classpath에 POI 없음(의존성 시험). OSV 확인 기록 |
| T4-02 | MASTER Domain | `BusinessRegistrationNumber.exportMasked`: `1234567891` → `123-45-*****`, 저장된 무효 번호도 같은 마스크(BR-BIZ-455). 감사 마스크 `masked()`(앞 3자리)는 그대로(BR-BIZ-032 회귀). 내보내기 항목의 대표자 = `BusinessPiiMask.name`(기존 벡터) |
| T4-03 | ADMIN 순수 | 수식 주입 방어: `=`·`+`·`-`·`@`·탭·CR·전각 4자로 시작 → `'` 접두, 중간에 있는 문자·숫자/한글 시작 → 그대로, 빈 문자열 → 그대로. MASTER가 준 마스크 값을 역할과 무관하게 그대로 씀(OPERATOR·APPROVER도 원문 아님) |
| T4-04 | MASTER jOOQ(MySQL) | export Reader: 목록과 같은 조건·정렬 6가지 결과 순서 = 목록을 끝까지 '더 보기'한 순서(정렬 값 고정 데이터), `limit + 1` 초과 → `more = true`·`items` 빈 배열, 정확히 `limit`행 → `more = false`, 한 판정 시각(계약 상태 칸·조건 같은 `at`) |
| T4-05 | MASTER 대조 | 같은 조건으로 목록 전 쪽 합 = export items(키·순서·칸 값) — Reconciliation. **파일 = 내려받는 시점의 스냅샷**(화면 목록과 같다고 단언하지 않는다 — 화면 목록을 읽은 뒤 바뀐 행은 파일에 새 값, NIT-B9) |
| T4-06 | MASTER parser | export 본문: 조건·정렬 규칙 = 목록 parser(같은 거절 벡터 재사용), `limit` 필수·1..1,000·정수, `after`·모르는 필드 400. **관리 채널 보호**: 서명 없음·위조 서명(`AdminCallSignature`) → 401·Reader 미호출, 16 KiB 초과 → 413 (NIT-B10) |
| T4-07 | MASTER 계약 | 골든 `business-export-response-shape-v1`(정확히 9키·`more` — **고정은 Q-GUIDE-18 답 뒤**, 그 전에는 잠정 모양 시험만 — rev 0.3b MINOR-R1), 목록 v4 파일 바이트 불변. **최악 직렬화 크기**(MINOR-B3): 1,000행 × 모든 필드 최대 길이(4바이트 문자 상호 100 code point·최장 대표자 마스크·최장 열거·시각) 직렬화 바이트를 측정해 보고서에 기록하고, ADMIN 읽기 상한이 §6.2 규칙(실측 × 1.25, 64 KiB 올림) 이상임을 단언. 원문 번호·대표자 원문이 응답에 0건 |
| T4-08 | ADMIN 모양 | `BUSINESS_EXPORT`: 정확한 9키 — **추가 키(`businessId`·`registrationNumber`·`representativeName`·`salesManager…` 등) 거부 503**, 마스크 모양 위반(10자리 원문·`*` 없는 이름) 503, **대표자 마스크 경계(NIT-R2)**: `**`(이름 `*`)·`*****`(이름 `*가나다라` — 첫 글자 `*`)·4바이트 첫 글자 + `*` 통과, `*`(1 code point)·`*김`·`김*김`·51 code point 거절, items ≤ max-rows·`more` 불리언·`more = true`면 items 빈 배열(아니면 503), T4-07 최악 크기 응답 통과·상한 + 1바이트 → 해석 불가 503 |
| T4-09 | ADMIN 서비스 | 판정 순서: 앞단 403 감사 없음 → **해석 실패 본문: 내보내기 역할 밖 403 `FORBIDDEN` `body=MALFORMED;reason=-`, 안 400 감사 없음**(MINOR-B6) → VIEWER·SECURITY_ADMIN 403 `FORBIDDEN` 감사(**사유 없이 → `reason=N`, 201자 사유 → `reason=INVALID`, 유효 사유 → `reason=Y`** — MAJOR-B1) → 조건·사유 형식 400 감사 없음·MASTER 미호출 → 내보내기 창(3/분 Demo)·조회 창 초과 429 감사(본문 `window`·`perMinute` — 각 창 `EXPORT`·`BUSINESS_READ`) → MASTER 실패 503 감사 → `more` 422 `LIMIT_EXCEEDED` 감사 파일 없음(본문 `maxRows`) → OK S3-3(D-GOV-032 — 리뷰 NIT-5): 내보내기 Use Case도 목록 조회 범위를 `BusinessListViewScope`로 **다시 판정**한다 — 범위 밖 역할 403(조건 값 무관), 풀린 영업 담당자 계정이 범위 밖이면 400(MASTER 미호출·감사 없음) 단언. |
| T4-10 | ADMIN 서비스 | 사유: 없음·null·공백만 → `REQUIRED`, 201 code point → `TOO_LONG`, 줄바꿈·제어문자·짝 없는 서로게이트 → `FORMAT`, 앞뒤 공백은 제거 뒤 길이 판정. 모두 400·MASTER 미호출·감사 0행 |
| T4-11 | ADMIN 감사 | detail 키 순서·값(§6.4) — `reason`은 `Y`·`N`·`INVALID`·`-`만(사유 canary 문자열·그 길이 숫자가 `admin_audit_event` 전 열·로그·지표·오류 본문에 0건), 조건 값 규칙은 목록과 같음, 500자 이하(최장 조합 — Q-GUIDE-18 ⓒ면 `keys` 64자 포함), **파일 키 기록 = Q-GUIDE-18 답에 따름**(ⓐ 자식 표 0행 / ⓑ 키 = 파일 행 순서 / ⓒ digest = 파일 키 순서의 SHA-256) |
| T4-12 | ADMIN HTTP(MySQL) | 감사 행 쓰기 실패(권한 회수 주입) → 503 `AUDIT_UNAVAILABLE`, 응답 본문에 xlsx 바이트 없음 |
| T4-13 | ADMIN HTTP | 200 헤더: Content-Type xlsx·`attachment` 파일명 `businesses-yyyyMMdd-HHmmss.xlsx`(조건·상호·사유 없음)·`no-store`·`nosniff`·Content-Length. 오류는 JSON |
| T4-14 | ADMIN 파일 | 생성 파일을 시험에서만 POI로 다시 읽어(src/test) — 시트 1개·머리글 9열 순서 = 화면 `SEARCH_COLUMNS`(상세 제외)·행 수 = items·번호 `123-45-*****`·대표자 마스킹·상호 원문·`'` 접두·가맹점 수만 숫자 셀·수식 셀 0개·메타데이터(작성자 등) 비어 있음·zip 항목 허용 목록(매크로·외부 링크·주석 없음) |
| T4-15 | ADMIN 파일 | 원문 canary(MASTER 대역이 아닌 실제 MASTER 응답 경로 HTTP 시험 포함): 대표자 원문·번호 원문 10자리·번호 앞 6자리 이상 연속이 파일 바이트(압축 해제 XML 포함)에 0건. 서버 `java.io.tmpdir` 새 파일 0건 |
| T4-16 | ADMIN 표기 | 구분·등록 상태·계약 상태 표기 ADMIN 복제 목록 SHA-256 = 화면 목록 SHA-256(같은 상수 — 한쪽만 바뀌면 RED), 모르는 열거 값 → 503(빈 칸 아님) |
| T4-17 | ADMIN 소스 | `setCellFormula`·POI 읽기 API(`WorkbookFactory.create`·`XSSFWorkbook(InputStream)`·`OPCPackage.open`)·`SXSSFWorkbook`이 main 소스에 0건, POI import는 `adapter/export` 패키지에만(Application·Domain에 POI 타입 없음 — ArchUnit/소스 검사) |
| T4-18 | 화면 | 버튼 OPERATOR·APPROVER만, 번호 조회 결과·목록 미조회 시 비활성, 대화상자 사유 필수(빈 값 API 미호출·안내), 보낸 본문 = 마지막 검색 조건·정렬 + 사유(입력 중 조건 아님, 빈 조건 키 생략), 성공 시 Blob 다운로드·revoke·사유 지움, 422/429 문구의 숫자 = 응답 `maxRows`·`perMinute`(대역에 다른 값을 주어 확인 — NIT-B7), 429 문구는 `window`(`EXPORT`·`BUSINESS_READ`)로 고름(NIT-R3), 503/참조 만료 문구, `revokeObjectURL`은 다음 tick, 안내에 '내려받는 시점의 데이터' 문구, 영업 담당자 조건은 목록 규칙 그대로(S3-3 — APPROVER도 특정 담당자 참조, D-GOV-032), 진행 중 중복 클릭 1회, URL·저장소·콘솔에 사유·조건 0건 S3-3(리뷰 NIT-5): 내보내기 controller는 영업 담당자 참조를 **이 세션의 `LIST_FILTER` 대응표로만** 푼다(목록 검색과 같은 대응표 — 다른 쓰임새·다른 세션·위조 참조 → 400, MASTER 미호출) — HTTP 단언. |
| T4-19 | Demo | Demo에서 OPERATOR로 조건 1개 내려받기 → 파일 열기(마스킹·`'` 접두 확인용 상호를 가진 Demo 사업자 — 명시 Demo fixture), 1,000행 초과 조건(Demo 사업자 수가 부족하면 `max-rows`를 시험 설정에서만 낮춰 HTTP 시험으로 대신 — Demo 설정은 1,000 유지) |

### 8.4 8대 원칙 증거 (S1~S3 — S4는 §6.9)

| 원칙 | S1 | S2 | S3 |
|---|---|---|---|
| Financial Consistency | 결제·정산 효과 없음(사업자 기본정보 입력 검증) — Outbox에 번호 원문 0건(T1-13; 생성 명령의 기존 Outbox 행은 그대로) | 읽기 전용, 계약 상태 조건은 표시용(BR-BIZ-313) | 읽기 + 화면 |
| Transaction Safety | MASTER 생성 TX 불변, ADMIN 판정은 TX 밖 사전 검사 | 조회 TX(REPEATABLE_READ) 하나 안에서 행·계약·접수 읽기, 감사 한 TX(B3) | 요약은 TX 밖 재읽기(기존) |
| Idempotency | 정규화 값 지문 — 하이픈 차이 재생(T1-11), 지문 골든 불변(T1-12) | 조회 = 호출마다 감사(의도) | 중복 `existing` 재생에도 최신 수 |
| Concurrency Control | 정규화 뒤 UNIQUE 1건(T1-10) | 값 커서 중복·누락 규칙(T2-02·§4.2) | 해당 없음 |
| Recoverability | 배포 경계 재전송 점검 절차(§3.7·T1-18), 결과 불명 재전송(T1-11) | V31 revert(T2-14), 옛 커서 400 → 첫 쪽 | 해당 없음 |
| Reconciliation | 기존 무효 번호 행 보존·목록·상세·번호 조회·가맹점 등록 가능(T1-17·T1-08b — D-GOV-031 ①) | SQL 판정 = Domain 판정 대조(T2-06) + 어긋남 지표(T2-07), 감사 키 행으로 실제 반환 대조 | `merchantCount` = 목록 값(T3-03) |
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
| S1-3b | 찾기 경로 '형식만' 최종 규칙으로 닫기(D-GOV-031 ①): 시험 이름·단언(T1-08b·T1-17), `maskedNumber` 기본값 제거(NIT-1), 가맹점 번호 검색 마스킹 통일, 찾기 칸 화면 시험, 대장 BR-BIZ-430·442·037 | 없음(D-GOV-031 답) |
| S1-4 | 화면 `isNewRegistrationNumber`·문구(T1-14 새 입력 칸·17 화면분), 대장·BUSINESS-PROFILE-001 §4.2 문서 | 없음(찾기 칸은 형식만 — S1-3b) |
| S2-1 | MASTER V31, parser·filter·Reader(정렬·커서·조건·계약 상태 SQL)·판정 시각 순서, 골든 v4(T2-01~08·14) | 없음 |
| S2-2 | ADMIN 본문·조건·모양·감사 detail·`LIST_FILTER` 참조(T2-09~11) | 없음 |
| S2-3 | 화면 정렬·필터(T2-12·13) | 없음 |
| S3-1 | MASTER `merchantCount`·골든 v4 갱신, ADMIN 모양(T3-03~05) | 없음 |
| S3-2 | 화면 4가지(T3-01·02·06~08) | 없음 |
| S4-1 | POI 버전 확정·고정, 의존성·보안 검토 보고(§6.6), ADMIN 순수 함수(번호 마스크·수식 방어·표기 복제 목록)·workbook writer(T4-01~03·14~17) | 없음 |
| S4-2 | MASTER export endpoint·parser 조건 공유·Reader `limit + 1`·잠정 모양 시험(T4-04~07) | **골든 v1 고정만 Q-GUIDE-18 답 뒤**(ⓑ·ⓒ면 `businessId` 또는 `keysDigest` 추가 — §6.4 rev 0.3b MINOR-R1) |
| S4-3 | ADMIN Use Case·controller·gateway(전용 상한·timeout)·모양·감사 action·창 설정(T4-08~13) | **감사 파일 키 기록 부분과 `BUSINESS_EXPORT` 정확 키 집합 고정만 WAITING_DECISION(Q-GUIDE-18)** — 나머지(판정 순서·detail 다른 키·마스크 모양·헤더)는 진행 S3-3(리뷰 NIT-5): 내보내기 controller의 영업 담당자 참조 = 이 세션 `LIST_FILTER` 대응표만, Use Case는 `BusinessListViewScope`로 범위 재판정(T4-09·T4-18). |
| S4-4 | 화면 버튼·대화상자·다운로드(T4-18) | 없음 |
| S4-5 | 대장 BR-BIZ-438·456~468 반영·BR-BIZ-031 갱신, PII-MASKING-POLICY §8 Q-PII-10 사업자 목록 부분 표기, Demo 반영(T4-19) | 없음 |

S4-1·S4-2·S4-4와 S4-3의 Q-GUIDE-18 밖 부분은 진행한다. **S4 배포(Demo 반영 포함)는 Q-GUIDE-18 답 뒤**(WAITING_DECISION).

배포 단위(r1 MINOR-6 — Coordinator 결정): **① S1**(S1-2~S1-4, S1-3b는 동작 변경 없음 — 시험·문서·감사 마스킹 통일만이라 다음 배포에 함께) **② S2+S3 한 단위**(응답 모양 변경 둘 — 목록 `next`·요약 `merchantCount` — 을 골든 v4 하나로 함께 올림) **③ S4**(S4-1~S4-5 — MASTER export·ADMIN·화면 같은 배포, §6.10) — 각 MASTER·ADMIN·화면 같은 배포. ②의 V31은 온라인 색인이라 전면 정지 불요, ①은 DDL 없음. ① 배포 전에는 §3.7 점검 절차. Demo는 단위마다 반영하고 화면 검토 목록에 올린다(screen-review-batched). S2 배치 끝(S2-3)에는 Verifier SCOPED만 하고 Demo 반영은 S3-2 뒤 한 번.

---

## 10. 사용자 결정

| ID | 질문 | 답 | 반영 |
|---|---|---|---|
| Q-GUIDE-14 | 번호 조회의 체크섬 적용 범위 | **대안** — 등록 1단계 '등록 여부 확인'(새 입력 사전 검사)과 생성 경로만, 찾기 경로는 형식만(D-GOV-031 ①) | §1 P-5, §3.3, S1-3b, BR-BIZ-430·442·037 |
| Q-GUIDE-15 | S4 범위·건수 상한 | 권장안 — 현재 조건·정렬, 1,000행(Demo 값), 넘으면 파일 없이 '조건을 좁혀 주세요'(D-GOV-031 ②) | §1 P-11, §6.1 E-2, §6.2 |
| Q-GUIDE-16 | S4 열·마스킹 | 대안 ⓐ — 번호 앞 5자리 `123-45-*****`, 그 밖 권장안(대표자 마스킹·상호 원문·영업 담당자 열 없음)(D-GOV-031 ③) | §1 P-12, §6.1 E-3, §6.5 |
| Q-GUIDE-17 | S4 형식·사유 | xlsx(POI 버전 고정·보안 검토), **사유 입력 필수**(커밋 `3cb7237`에서 변경 — 감사는 입력 여부만), 수식 주입 방어(D-GOV-031 ④) | §1 P-13, §6.1 E-4·E-5, §6.3·§6.5·§6.6 |

**사용자 대기 질문**(rev 0.3a — Coordinator가 사용자에게 물음, 이 문서는 답을 정하지 않는다):

| ID(후보) | 질문 | 권장안 | 대안 | 영향 | 막히는 작업 |
|---|---|---|---|---|---|
| **Q-GUIDE-18**(사용자 대기 — Coordinator가 물음) | 내보내기 감사에 파일에 담긴 사업자 키(최대 1,000개)를 기록할지 — 목록 조회는 쪽마다 반환 키를 기록한다(BR-BIZ-408, D-GOV-029 ③) | ⓐ 기록 안 함(조건·정렬·시각·행 수만 — 파일은 마스킹 값만) | ⓑ 자식 표에 키 최대 1,000개(상한·action 확장 — ADMIN migration, 감사 TX 1,000행) / ⓒ 순서 있는 키 목록 SHA-256 digest + 행 수(detail 한 키 — 같은 조건 재조회로 대조만 가능) | 감사 재현성, 감사 TX 크기·스키마 | S4-3 감사 키 부분·S4 배포(WAITING_DECISION). 나머지 S4는 진행 |

- Q-GUIDE-8(문서 체계)은 이 명세 밖(D-GOV-030 ⑧ 보류).
- 남은 해석(§11.2 제안 행 — 특히 BR-BIZ-440 체크섬 위치, 444·445 정렬 의미, 446 계약 상태 조건 값, 447 '수정일' 범위, 450 가맹점 수 기준, **460 내보내기 번호 마스크의 적용 범위·461 MASTER 한 스냅샷 읽기·462 감사 detail**)은 금융·키 동일성 의미가 없고 되돌릴 수 있어 제안 행으로 일괄 확인한다(D-GOV-005 ④).

---

## 11. 대장 변경안 (`docs/rules/BIZ.md`)

번호: 현재 최대 BR-BIZ-426, 다음 BR-BIZ-427(`BIZ.md:6`). 348~372는 SITE-CHANNEL-POL-001 예약. 이 명세는 **427~468**(S4 행 456~468 — rev 0.3).

### 11.1 확정 행 (사용자 결정 원문 — 해석을 넣지 않음)

| ID | 규칙 | 상태 | 출처 | 근거 |
|---|---|---|---|---|
| BR-BIZ-427 | 사업자등록번호는 ADMIN 입구에서 하이픈·공백을 제거한 뒤 숫자 10자리로 MASTER에 전달하며, MASTER는 계속 숫자 10자리만 받는다(등록·번호 조회·중요정보 변경) | 확정 | 사용자 | D-GOV-030 ⑨ |
| BR-BIZ-428 | 사업자등록번호의 감사·중복·멱등 지문은 정규화 값 기준이다 | 확정 | 사용자 | D-GOV-030 ⑨ |
| BR-BIZ-429 | 새 임시저장·등록·중요정보 변경의 새 사업자등록번호는 체크섬이 맞지 않으면 거절하고, 이미 저장된 번호는 인정한다(기존 임시저장의 등록 완료 포함 예외). 체크섬은 진위 확인이 아니다 | 확정 | 사용자 | D-GOV-030 ⑩ |
| BR-BIZ-430 | 체크섬은 등록 1단계 '등록 여부 확인'(새 입력 사전 검사 — 불일치면 호출 전 형식 오류)과 새 입력 생성 경로에만 적용하고, 찾기 경로(사업자 목록 번호 조회·가맹점 번호 검색·가맹점 등록 ①)는 형식(정규화 뒤 10자리)만 본다 — 이미 저장된 무효 번호 사업자도 번호로 찾는다 | 확정 | 사용자 | D-GOV-030 ⑩, D-GOV-031 ① |
| BR-BIZ-431 | Demo 시드·테스트의 사업자등록번호는 체크섬이 맞는 값으로 교체한다 | 확정 | 사용자 | D-GOV-030 ⑩ |
| BR-BIZ-432 | 사업자 목록 정렬은 최초 저장일·수정일·상호의 오름·내림차순이고 '더 보기' 커서를 유지한다 | 확정 | 사용자 | D-GOV-030 ⑫ |
| BR-BIZ-433 | 사업자 목록 검색 조건에 계약 상태·영업 담당자('내 담당' 포함)·수정일 기간을 더하고, 대표자명 검색은 두지 않는다 | 확정 | 사용자 | D-GOV-030 ⑫ |
| BR-BIZ-434 | 사업자 등록 화면은 누락된 칸으로 자동 이동한다 | 확정 | 사용자 | D-GOV-030 ⑬ |
| BR-BIZ-435 | 사업체 구분을 법인에서 개인으로 바꾸면 법인등록번호를 지우고 안내한다 | 확정 | 사용자 | D-GOV-030 ⑬ |
| BR-BIZ-436 | 등록 중 번호가 중복이면 기존 사업자의 가맹점 수와 '이 사업자로 가맹점 등록' 링크를 보인다 | 확정 | 사용자 | D-GOV-030 ⑬ |
| BR-BIZ-437 | 등록 완료 뒤에는 사업자 상세 상단에 다음 업무를 안내하며 별도 완료 화면은 두지 않는다 | 확정 | 사용자 | D-GOV-030 ⑬ |
| BR-BIZ-438 | 사업자 목록 엑셀 내보내기는 마스킹 값만 담고, OPERATOR·APPROVER가 쓰며, 내려받을 때마다 감사한다 | 확정 | 사용자 | D-GOV-030 ⑦ |
| BR-BIZ-456 | 사업자 목록 내보내기는 현재 목록 조건·정렬 그대로이며, 행 상한을 넘으면 파일을 만들지 않고 '조건을 좁혀 주세요'로 안내한다(부분 파일 없음) | 확정 | 사용자 | D-GOV-031 ② |
| BR-BIZ-457 | 내보내기 한 파일의 행 상한은 1,000행이다(Demo 값 — 운영값 아님) | Demo값 | 사용자 | D-GOV-031 ② |
| BR-BIZ-458 | 내보내기 열은 목록 칸과 같고(내부 키 제외), 사업자등록번호는 앞 5자리만 보이며(`123-45-*****`), 대표자는 마스킹, 상호는 원문, 영업 담당자 열은 없다 | 확정 | 사용자 | D-GOV-031 ③ |
| BR-BIZ-459 | 내보내기 파일은 xlsx이고, 내려받을 때마다 사유 입력이 필수이며(감사에는 입력 여부만), `=`·`+`·`-`·`@`로 시작하는 값은 수식 주입을 막는다 | 확정 | 사용자 | D-GOV-031 ④ |

### 11.2 제안 행 (Coordinator 해석·구현 관례 — D-GOV-005 ④ 일괄 확인 대상)

| ID | 규칙 | 상태 | 출처 | 근거 |
|---|---|---|---|---|
| BR-BIZ-439 | 정규화가 지우는 문자는 하이픈(U+002D)·공백(U+0020)·탭(U+0009)뿐이고(위치 무관), 전각 숫자·다른 대시·NBSP 등은 바꾸지 않아 형식 오류가 된다. 정규화 전 20자를 넘으면 형식 오류다 | 제안 | 적용 | [구현 관례] §3.1, BR-BIZ-002 취지 |
| BR-BIZ-440 | 체크섬은 새 번호를 받아들이는 곳(MASTER 생성 해석·생성 factory, ADMIN 사전 검사)에서만 판정하고, 저장 행 복원·수정·등록 완료·중요정보 변경 실행에는 적용하지 않는다. ADMIN 판정은 MASTER와 같은 벡터로 고정한다 | 제안 | 적용 | [해석] §3.2 |
| BR-BIZ-441 | 체크섬 불일치 오류는 기존 `registrationNumber` 형식 오류(FORMAT)로 돌려주고, 화면은 10자리 입력의 형식 오류를 '검증번호 불일치' 문구로 보인다 | 제안 | 적용 | [구현 관례] §3.4 |
| BR-BIZ-442 | 체크섬이 적용되는 서버 경로(생성)에서 불일치한 번호의 감사 detail은 역할 거절·한도 초과 행을 포함해 `brn=INVALID`이고, 찾기 경로(번호 조회·가맹점 번호 검색 — 형식만, BR-BIZ-430)는 정규화 값의 마스킹이다. 모든 감사 행은 정규화 뒤 값으로 만들고, 마스킹 함수는 경로마다 체크섬 적용 여부를 명시한다(기본값 없음) | 제안 | 적용 | [해석] §3.1·§3.4, BR-BIZ-032, D-GOV-031 ① |
| BR-BIZ-443 | 사업자등록번호를 바꾸는 기능은 아직 없으므로(BR-BIZ-004) '중요정보 변경의 새 번호' 규칙은 번호 정정 기능(TBD-04·05)이 생길 때 그 경로에 적용한다 | 제안 | 적용 | [해석] §3.5 |
| BR-BIZ-444 | 목록 정렬의 동률은 사업자 키로 가르고, '더 보기' 커서는 정렬 기준·방향·정렬 값·사업자 키를 담는 MASTER 불투명 값이며(다른 정렬의 커서는 거절), 상호 정렬은 문자 코드 순이다 | 제안 | 적용 | [구현 관례] §4.1·§4.2 |
| BR-BIZ-445 | 목록 기본 정렬은 최초 저장일 최신순(최초 저장일, 사업자 키 내림차순)이다 | 제안 | 적용 | [해석] §4.1 |
| BR-BIZ-446 | 계약 상태 검색 조건은 목록 '계약 상태' 칸 값 하나(계약 없음·접수 4상태·사업자 계약 5상태)이고, 조회 시각 MASTER 시계로 판정하며 SQL 판정은 Domain 판정과 같음을 시험으로 고정한다 | 제안 | 적용 | [해석] §4.4 |
| BR-BIZ-447 | 목록 '수정일'(칸·검색 조건)은 사업자 기본정보 반영 시각이며 영업 담당자 배정·계약 접수/계약 사건은 포함하지 않는다 | 제안 | 적용 | [해석] §4.3 |
| BR-BIZ-448 | 영업 담당자 검색 조건은 현재 배정만 보고, '내 담당'은 조회자 계정, 다른 운영자는 영업 담당자 후보(활성 OPERATOR)의 별도 불투명 참조로 고르며 계정 키를 화면에 보내지 않는다 | 제안 | 적용 | [해석] + [구현 관례] §4.3, BR-BIZ-421 |
| BR-BIZ-469 | APPROVER도 사업자 목록에서 영업 담당자별 검색(전체·내 담당·특정)을 할 수 있고, 선택 가능한 담당자는 조회 권한 범위로 제한되며, 검색 조건이 조회 권한을 넓히지 않고, 조회·검색 조건·수정/승인 권한은 분리되며(목록 조건 후보만 APPROVER, 등록·배정 후보는 OPERATOR 전용) 서버가 조회 권한을 검증한다 | 확정 | 사용자 | D-GOV-032 |
| BR-BIZ-449 | 목록 감사 detail에 수정일 기간·계약 상태·영업 담당자(`MINE` 또는 계정 키)·정렬·방향을 더하고, `after`는 커서의 사업자 키만 기록한다(상호 원문 없음) | 제안 | 적용 | [해석] §4.6, BR-BIZ-410 |
| BR-BIZ-450 | 중복 안내의 가맹점 수는 종료된 가맹점을 포함한 전체 수이며(목록 기준), 번호 조회 결과와 저장 시 중복 거절 모두에 보인다 | 제안 | 적용 | [해석] §5.3, BR-BIZ-312 |
| BR-BIZ-451 | 중복 안내의 '이 사업자로 가맹점 등록'은 기존 사업자가 등록 완료이고 조회자가 OPERATOR일 때만 보이며, 상세 화면과 같은 이관 경로를 쓰고 자격 판정은 MASTER 등록 관문이 한다 | 제안 | 적용 | [해석] §5.3, BR-BIZ-022·320 |
| BR-BIZ-452 | 누락 칸 이동은 화면 검사 실패와 서버 입력 오류 모두에서 화면 순서상 첫 오류 칸으로 하며, 칸이 없는 오류는 요약으로 초점을 옮긴다 | 제안 | 적용 | [구현 관례] §5.1 |
| BR-BIZ-453 | 법인→개인 전환은 등록·수정 모두 법인등록번호 칸을 비우고, 다시 법인으로 바꿔도 되살리지 않는다(수정 모드 삭제는 중요정보 변경 판정 그대로) | 제안 | 적용 | [구현 관례] §5.2 |
| BR-BIZ-454 | 다음 업무 안내는 그 화면에서 등록 완료 전이가 성공한 직후 상세에 한 번 보이고 닫을 수 있으며, 계약 접수 → 계약 완료 → 가맹점 등록 순서를 안내한다 | 제안 | 적용 | [구현 관례] §5.4 |
| BR-BIZ-455 | 체크섬은 새 입력의 사전 검사에서만 쓰고, 저장된 번호를 읽는 곳(값 객체 생성·복원, 응답 모양 검사, 화면 표시·형식 판정)은 숫자 10자리 형식만 본다 | 제안 | 적용 | [해석] §3.2, BR-BIZ-429 '저장된 번호 인정' |
| BR-BIZ-460 | 내보내기 파일의 사업자등록번호 마스크(앞 5자리)는 내보내기 전용 항목 모양에서 MASTER가 만들며(원문은 내보내기 경로에서 MASTER 밖으로 나가지 않음), 감사 detail·이력·로그·지표는 계속 앞 3자리 마스킹(BR-BIZ-032)이다. 저장된 무효 번호도 같은 마스크로 내보낸다 | 제안 | 적용 | [해석] §6.1, BR-BIZ-031·032·455 |
| BR-BIZ-461 | 내보내기는 MASTER 한 읽기 TX·한 판정 시각에서 상한 + 1행을 읽어 초과를 판정하고, 초과면 MASTER가 행을 보내지 않는다(쪽 반복 읽기 없음) | 제안 | 적용 | [구현 관례] §6.2 |
| BR-BIZ-462 | 내보내기 감사는 시도마다 `BUSINESS_LIST_EXPORTED` 1행(OK·FORBIDDEN·RATE_LIMITED·LIMIT_EXCEEDED·UNAVAILABLE)이고, detail은 목록 조건 키 + `reason`(감사 시점 실제 입력 — `Y`·`N`·`INVALID`, 해석 실패 본문은 `-`)·상한·행 수·파일 결과이며(사유 원문·길이·digest 없음), 감사 쓰기에 실패하면 파일을 돌려주지 않는다. 형식 오류는 감사하지 않고, 해석 실패 본문은 내보내기 역할 밖만 `FORBIDDEN body=MALFORMED`로 감사한다. 파일 키 기록은 Q-GUIDE-18 답에 따른다 | 제안 | 적용 | [구현 관례] §6.3·§6.4, BR-BIZ-409·411 |
| BR-BIZ-463 | 내보내기는 actor별 전용 창(분당 3회 — Demo 값)과 사업자 조회 창을 함께 쓴다 | 제안 | 적용 | [구현 관례] §6.3 |
| BR-BIZ-464 | 내보내기 응답은 `no-store`·`nosniff`이고 파일명에는 생성 시각만 있으며(조건·상호·번호·사유 없음), 파일은 MASTER 호출 뒤 ADMIN 메모리에서만 만든다(임시 파일·저장 없음, 메타데이터 비움) | 제안 | 적용 | [구현 관례] §6.3·§6.5 |
| BR-BIZ-465 | 내려받는 사유는 앞뒤 공백 제거 뒤 1~200자(제어문자 금지)이고, 없거나 어긋나면 400(MASTER 미호출·감사 없음)이며, 사유 원문은 감사·로그·지표·오류·브라우저 저장소에 남기지 않는다 | 제안 | 적용 | [구현 관례] §6.3·§6.7, D-GOV-031 ④ |
| BR-BIZ-466 | 수식 주입 방어는 모든 문자열 셀에 적용하고(`=`·`+`·`-`·`@`·탭·CR·전각 `＝＋－＠` 시작 → 앞에 `'`), 수식 셀은 만들지 않는다 | 제안 | 적용 | [구현 관례] §6.5, D-GOV-031 ④ |
| BR-BIZ-467 | 파일의 구분·등록 상태·계약 상태 표기는 화면 표기와 같고(복제 목록 해시 대조), 모르는 값이면 파일을 만들지 않는다 | 제안 | 적용 | [구현 관례] §6.5 |
| BR-BIZ-468 | 내보내기 버튼은 OPERATOR·APPROVER에게만 보이고, 마지막으로 검색한 목록 조건으로 내려받으며(번호 조회 결과에는 없음), 사유는 대화상자 메모리에만 둔다 | 제안 | 적용 | [구현 관례] §6.7 |

> S3-3 정정(2026-11-30): BR-BIZ-469는 사용자 결정 D-GOV-032 확정 행이지만 S4 예약 456~468 뒤 번호라 §11.1이 아니라 BR-BIZ-448 옆에 둔다. BR-BIZ-448은 비고(APPROVER 제한)를 지우고 D-GOV-032를 근거에 더했다(대장 §18).

### 11.3 그 밖

- **BR-BIZ-002**: "[부분 대체: ADMIN 입구는 BR-BIZ-427·439(D-GOV-030 ⑨) — MASTER 경계의 '정규화 없이 거절'은 유지]" 표기. 진단 (b)-8(`BIZ.md:450` 정규화 문언 불일치)은 D-GOV-030 ⑨로 해소 표기.
- BR-BIZ-009·BR-BIZ-002 검증 열: 체크섬 시험 추가(BusinessRegistrationNumberSpec(M)·RegistrationNumberInputSpec(A)).
- BR-BIZ-037('호출 전 형식 검사'): 형식 = 정규화 뒤 10자리(찾기 경로 — 체크섬 없음, D-GOV-031 ①). 체크섬은 등록 1단계 화면 사전 검사·생성 경로만.
- **BR-BIZ-031**(가맹점용 화면·외부 API·내보내기의 번호 표시는 채널이 생길 때): **사업자 목록 내보내기 채널은 정해짐** — `[부분 해소: 사업자 목록 내보내기 = 앞 5자리 BR-BIZ-458·460(D-GOV-031 ③). 가맹점용 화면·외부 API·다른 내보내기는 그대로]` 표기, 검증 열에 T4-02·T4-14 시험(S4-5).
- **Q-PII-10**(내보내기 규칙): 사업자 목록 부분은 D-GOV-030 ⑦·D-GOV-031로 닫힘 — questions.json 표기(부분 해결)는 Coordinator 몫, PII-MASKING-POLICY §8에 `[부분 해소: 사업자 목록 내보내기 — BIZ-GUIDE-ALIGN-001 §6]` 표기(S4-5).
- 용어 절: '사업자등록번호' 정의에 "검증번호(체크섬)가 맞는 번호만 새로 받는다 — 진위확인 아님(BR-BIZ-429)" 한 줄.
- BUSINESS-PROFILE-001 §4.2(번호 형식)·§6.2(목록 조건·정렬)·§6.3(조회 항목)·§6.7(중복 요약), PII-MASKING-POLICY §3·§8(Q-PII-10 사업자 목록 부분 — S4 답 뒤): `[변경: D-GOV-030]` 표기.
- DECISIONS D-GOV-030 행 역참조·Q-GUIDE-14~17 questions.json 등록은 Coordinator 몫.

---

## 12. 기존 규칙과의 충돌·위험

1. **BR-BIZ-002 / X-14 / `BusinessRegistrationNumber` KDoc·V1 주석**("정규화 없이 거절", "체크섬 검사 안 함"): D-GOV-030 ⑨⑩이 ADMIN 입구·새 번호 범위에서 대체 — 갱신 대상(정책 충돌 아님).
2. **P-4 vs P-5**: 저장된 무효 번호의 번호 조회 — **D-GOV-031 ①로 해소**(찾기 경로 형식만). 남는 영향: 같은 무효 번호로 새 등록하려는 사람은 1단계에서 중복 안내 대신 검증번호 문구를 본다(사용자 답의 범위).
3. **배포 경계 재전송**(§3.7): 배포 전 결과 불명 생성의 재전송이 400 — 배포 전 점검 절차(ADMIN 감사 마지막 행 `OUTCOME_UNKNOWN`·`BUSY`·`REQUESTED`만 + MASTER `admin_request` 대조)로 0건 확인. 건너뛰면 MASTER에 만들어진 사업자(DRAFT 또는 REGISTERED)가 남은 채 화면은 형식 오류를 보이고, 같은 번호 재시도도 형식 오류다 — 삭제·정리 기능은 없다(상호 검색으로 찾아 이어서 입력, BR-BIZ-004·TBD-04).
4. **기본 정렬 변경**(`business_id` → `created_at`): ⑫가 요구한 것이 아니라 **제안 행 BR-BIZ-445**(r1 MINOR-14). Demo seed·migration으로 만든 행처럼 ULID 시각과 `created_at`이 다른 행은 순서가 바뀐다. 기존 목록 순서 단언 시험의 기대값 변경 근거는 이 제안 행이며, 사용자 이의 시 되돌린다.
5. **값 커서의 쪽 사이 변경**(§4.2): 수정일 정렬에서 건너뜀·반복 가능 — 표시용 허용, 감사 키 행이 실제 반환을 기록.
6. **계약 상태 SQL 복제**(§4.4): Domain 판정 규칙이 바뀌면 SQL도 바꿔야 한다 — 대조 시험(T2-06)이 RED로 알린다. 질의 비용은 LIVE Gate EXPLAIN(**운영 준비 완료 아님**).
7. 응답 모양 변경(목록 `next`, 조회·중복 요약 `merchantCount`) — S2+S3 한 배포 단위, 골든 v4 하나.
8. 교체 대상 시험 파일 약 80~110개 — S1-1을 행동 변경과 분리해 리뷰 부담을 나눈다. 교체 누락은 S1-2 뒤 RED로 드러난다(생성 경로 Fixture).
9. 실제 발급 번호의 체크섬 예외 여부 미확인(§3.7) — LIVE Gate 근거 확인 항목.
10. **저장된 무효 번호 경로 회귀**(r1 MAJOR-3): 응답 모양·화면 표시·복원 생성자에 체크섬이 잘못 들어가면 목록·상세 503·표시 깨짐 — 불변식(§3.2, BR-BIZ-455)과 T1-17로 막는다.
11. **S4 새 의존성**(Apache POI — Boot BOM 밖): 전이 의존성 CVE·BOM 충돌은 S4-1 검토(§6.6), 쓰기 전용(읽기 API 금지 시험)으로 입력 공격면 없음. 버전은 이 문서가 확정하지 않는다(S4-1에서 Maven Central 확인).
12. **S4 파일 유출**: 파일은 마스킹 값이지만 상호 원문(개인사업자 이름 포함 가능 — 사용자 결정 E-3)과 번호 앞 5자리가 있다. 다운로드 사유·감사로 추적하되 파일 자체의 이후 유통은 시스템이 막지 못한다(운영 통제 — 운영 준비 항목).
13. **S4 질의 비용**: 1,000행 × 상관 하위 질의 — LIVE Gate EXPLAIN·지연(운영 준비 완료 아님).

---

## 13. 하지 않은 것

- 소스·시험·migration·대장·DECISIONS·questions·tasks 수정, 커밋 — 이 문서(scratchpad 초안)만 썼다. 시험·게이트·Demo 실행 없음(§2는 읽기, §2.6은 정적 문자열 조사 — 근사치).
- D-GOV-030 유지 항목 ①~⑥·⑪(담당자 1명, 목록 원문 + 감사, '최초 저장일', 홈페이지 없음, 승인 상태 대응표, DRAFT 행 모델, 개인·법인만) — 코드 변경 없음. 승인 상태 대응표(⑤)는 문서 표기만 필요하면 Q-GUIDE-8 정리 때.
- Q-GUIDE-8 문서 체계(docs/domains/business/·BIZ-POL 번호).
- 지침서의 범위 밖 항목: 목록 열 추가(사업자 운영 상태·고객확인 상태·영업 담당자 열), 표 머리 클릭 정렬, 섹션 내비게이션·체크리스트 레이아웃(§5.5), 진위 확인 연동(§5.12 ④), 증빙서류, 정산계좌.
- 법인등록번호 정규화·체크섬(⑨⑩은 사업자등록번호만).
- 영업 담당자 '미지정' 검색, 비활성 옛 담당자·'Demo seed'로 거르기(후속 후보).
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
- 리뷰 후속(MINOR-2·3·4·7, NIT-3)은 반영했다. NIT-1(`maskedNumber` 기본값 제거)은 S1-3b에서 한다(rev 0.3 — 반영, §17).

### S2·S3 구현 기록 (2026-11-30, MASTER 리뷰 APPROVED·ADMIN/화면 리뷰 CHANGES_REQUESTED 반영)

- ① ~~**APPROVER는 다른 운영자를 고를 수 없다**: 영업 담당자 후보 API(`/api/sales-managers`)는 OPERATOR 전용 그대로다(권한 변경은 하지 않았다 — 보안 의미). APPROVER 화면의 '영업 담당자' 조건은 '전체'·'내 담당'만. **사용자 확인 대상**(BR-BIZ-448 비고).~~ → **사용자 결정 D-GOV-032(2026-11-30)로 대체 — 아래 'S3-3 구현 기록'.**
- ② **MASTER만 거르는 커서 거절은 ADMIN에서 503**: ADMIN은 커서 모양만 본다(§4.2). 모양은 맞지만 MASTER가 해독·정렬 일치에서 거절하는 커서(다른 정렬의 커서·값 규칙 위반)는 MASTER 400 → ADMIN 결과 불명이 아닌 조회 실패 503(fail-closed)으로 보인다. 화면의 '400 → 첫 쪽 다시 읽기'는 ADMIN 400(옛 모양·만료 참조)에만 걸린다. 정상 경로(MASTER가 준 커서를 같은 정렬로 그대로 보냄)에서는 나오지 않는다.
- ③ 계약 상태 조건 이름은 목록 칸 이름을 그대로 쓴다(§4.7 예시 정정 — 접수 상태 = '계약 진행 · 상담 중' 등).
- ④ `INTAKE_COMPLETED`는 공식 경로로 만들 수 없다(접수 완료 = 계약 생성) — T2-06은 '아무 사업자도 걸리지 않음'으로만 확인한다.
- ⑤ T3-03 종료 가맹점은 가맹점 종료 명령이 아직 없어 lifecycle 열만 SQL로 TERMINATED(의도 주석).
- ⑥ 영업 담당자 현재 배정 조건은 `effective_to IS NULL`과 같은 뜻인 V29 생성 열 `current_key = business_id`(V31 색인 `(manager_ref, current_key)` 등치 조회).
- ⑦ '더 보기'·저장 뒤 다시 읽기의 ADMIN 400은 같은 처리(후보 다시 받기 → 첫 쪽 1회 + 안내). 참조를 다시 고를 때의 표시명은 **그 목록 조건이 검색될 때의 이름**(입력칸의 지금 값 아님). 후보를 받을 때마다 입력칸·목록 조건의 참조를 같은 규칙(같은 표시명 정확히 1명 → 새 참조, 아니면 '전체' + 안내)으로 옮긴다.
- ⑧ 리뷰 반영: T2-06 사례 추가(버전 2 종료일, 해지 계약 1 뒤 계약 2, 정지 중 만료, 해지 + 종료일 지남), V31 inspect 열 목록 대조(같은 이름 다른 정의 = MISMATCH), HTTP 배선·커서 canary 시험, 법인번호가 빈 칸이면 '지웠습니다' 안내 없음, 다른 탭으로 가면 다음 업무 안내 지움.

### S3-3 구현 기록 (2026-11-30 — D-GOV-032 반영, 구현자 작성·리뷰·검증 전)

- **결정**: D-GOV-032 ①~⑤(APPROVER 영업 담당자 검색 — 전체·내 담당·특정, 후보는 조회 권한 범위, 조건이 조회 권한을 넓히지 않음, 조회·검색 조건·수정/승인 권한 분리, 서버 검증). 대장 BR-BIZ-469(확정, S4 예약 456~468 뒤 번호)·BR-BIZ-448 비고 삭제.
- **조회 범위 조사 [사실]**: 사업자 목록 VIEW = `BusinessPermissions.VIEW`(OPERATOR·APPROVER — D-BIZ-006 ①), 앞단 = 활성 계정 + FRONT 역할. 목록 Use Case(`BusinessQueryService.search`)·ADMIN gateway·MASTER 목록 조회 어디에도 조회자별 범위 조건(팀·담당·조직)이 없다 — **두 역할 모두 전체 사업자 목록**. 그래서 '조회 범위 안 사업자의 담당자가 될 수 있는 사람' = 모든 활성 OPERATOR(BR-BIZ-418)이고, OPERATOR·APPROVER의 후보 계정 집합이 같다.
- **구현 [구현 관례]**: 새 `application/BusinessListViewScope`(범위 함수 — 지금 `AllBusinesses` 하나, `admitsManager`). 목록 `search`의 VIEW 판정을 이 범위로 하고(같은 결과 — 범위 밖 403 + 감사 `FORBIDDEN`), 형식 검사 뒤 풀린 계정이 범위 밖이면 400(MASTER 미호출·감사 없음 — 지금 범위는 전체라 걸리는 값 없음, 범위가 좁아질 때의 방어). Use Case `listFilterCandidates`(같은 범위 함수로 활성 OPERATOR를 거름 — 역할 분기 아님)를 새로 두고, `GET /api/sales-managers?purpose=LIST_FILTER`만 이 메서드로 판정한다. `REGISTRATION`·`ASSIGN`은 기존 `candidates`(`SALES_MANAGER` = OPERATOR 전용) 그대로.
  - 목록 조건 후보의 '본인': 본인이 배정 대상(OPERATOR)일 때만 표시·잘린 목록 앞에 더함(OPERATOR는 기존과 같은 결과 — 시험으로 고정). APPROVER 본인은 후보에 넣지 않는다(영업 담당자가 될 수 없다 — 본인 담당은 '내 담당' `MINE`).
  - 참조 풀기는 그대로 **이 세션의 `LIST_FILTER` 대응표만** — 다른 쓰임새(REGISTRATION·ASSIGN)·다른 세션 참조·위조 값·계정 키·`admin:` 값 그대로 → Unresolved → 400. 대응표는 그 세션의 후보 응답(조회 범위 함수 결과)으로만 채워지므로 범위 밖 담당자는 MASTER에 닿지 않는다.
  - 감사 불변(`BUSINESS_LIST_VIEWED` detail `sm=<계정>` — 행의 actor가 APPROVER일 수 있게 된 것뿐). 후보 조회는 기존처럼 감사 없음.
  - 화면: `BusinessesScreen`의 후보 읽기에서 `canEdit` 조건을 뺐다(이 화면은 VIEW 역할에게만 보임 — `navigation.ts`). 실패하면 '전체'·'내 담당'만 + 고른 참조는 '전체'로(기존 fail-safe). 편집·배정 UI는 `canEdit` 그대로.
- **조건은 좁히기만**: ADMIN은 받은 조건에 담당자 키만 더해 MASTER에 보낸다(BusinessQueryServiceSpec — 무조건 조건 + 계정), MASTER SQL은 AND EXISTS(BusinessDirectoryFilterSortSpec T2-05에 '담당자 조건 결과 ⊆ 무조건 결과' 단언 추가).
- **기대값 변경(사용자 결정 반영, 완화 아님)**: 화면 시험 'APPROVER does not load candidates (전체·내 담당 only)' → D-GOV-032에 따라 'APPROVER loads LIST_FILTER candidates'로 바꿈(번호 입력 시 비활성 단언은 별도 시험으로 유지).
- **RED**: Kotlin — 새 Use Case 메서드 미구현으로 시험 컴파일 실패. 화면 — APPROVER 드롭다운 `['전체','내 담당']`(기대 4개)·후보 API 0회 호출로 2개 실패. HTTP 민감도는 변이로 확인: controller가 LIST_FILTER도 `candidates`로 판정하게 되돌리면 `BusinessSalesManagerHttpSpec` 2개 실패(복원 뒤 통과).
- **8대 원칙**: 금융 효과 없음(조회 조건·후보 목록 — Financial Consistency·Transaction Safety·Idempotency·Concurrency·Recoverability·Reconciliation 해당 없음, 기존 목록 읽기 경로·창·DB TX 밖 MASTER 호출 그대로). Auditability — 목록 감사 1행 규칙 불변(APPROVER 행 포함). Observability — 기존 지표·로그(값 없음) 그대로. 보안 — 서버 판정(쓰임새별 권한·세션 대응표·범위 재확인), 계정 키 화면·DOM 0건.
- **남은 것**: 조회 범위가 좁아지는 정책(팀·조직 등)이 생기면 `BusinessListViewScope`에 범위를 더하고 MASTER 목록 조회에도 같은 범위 조건을 넣어야 한다(지금은 없음 — 정책 미정, 질문 아님).
- **후속(리뷰 NIT-5)**: 좁은 범위를 도입할 때 함께 더할 시험 — ① `admitsManager` 거절 분기(목록 `search`·내보내기·`listFilterCandidates`: 범위 밖 담당자 → 후보에서 빠짐·조건 400·MASTER 미호출), ② MASTER 목록·내보내기 조회의 범위 조건(SQL — 범위 밖 사업자 0건, 조건 결과 ⊆ 범위 결과). 지금은 범위가 `AllBusinesses` 하나라 ①은 도달할 수 없는 분기다.
- **리뷰(APPROVED) 반영**: MINOR-2 비활성 OPERATOR `listFilterCandidates` null 시험, NIT-1 `rejectMalformedSearch`도 `BusinessListViewScope.of`로 판정, NIT-3 화면 시험 이름에서 편집 UI 주장 제거(APPROVER 보기 전용은 `BusinessesScreen.salesManager.test.tsx` T4-07이 단언), NIT-4 §11.2에 BR-BIZ-469 행·정정 메모, NIT-5 T4-09·T4-18·S4-3 문구와 위 후속.

## 17. rev 0.3 기록 (2026-11-30 — D-GOV-031 반영, 구현자 작성·리뷰 전)

- **S1-3b 구현(코드·시험)**: Q-GUIDE-14 대안이 현재 코드와 같은 규칙임을 `f659b59`에서 확인했다 — MASTER 찾기 parser `errorOf`(형식만), ADMIN 번호 조회·가맹점 번호 검색 형식만, 화면 찾기 칸 `isRegistrationNumber`, 등록 1단계만 `isNewRegistrationNumber`. 동작 변경 없이 닫았다: `BusinessAudit.maskedNumber`의 `checksum` 기본값 제거(NIT-1 — 호출자 모두 명시), `MerchantLookupService`의 자체 마스킹을 `BusinessAudit.maskedNumber(…, checksum = false)`로 통일(같은 출력 — 중복 상수 `VISIBLE_DIGITS`·`MASKED_DIGITS` 제거), 'Q-GUIDE-14 답 전' 시험 이름·주석을 최종 규칙으로 바꾸고 단언 보강(T1-08b), 찾기 칸 화면 시험 3개 추가.
  - RED: 새 단언은 기존 코드에서 통과한다(규칙이 이미 형식만이었다 — 업무 RED 없음). 시험 민감도는 변이로 확인했다: `MerchantLookupService` 마스킹을 `checksum = true`로 바꾸면 T1-08b ADMIN 시험 2개가 실패(복원 뒤 통과). NIT-1은 컴파일 시점 강제(기본값 없으면 인자 누락 호출은 컴파일 실패).
- **S4 설계(문서만)**: §6 전체 다시 씀, §1 P-11~13, §7, §8.3a T4-01~19, §9 S4-1~5, §10(답 표 + 질문 후보 Q-GUIDE-18), §11 BR-BIZ-456~468·BR-BIZ-031·Q-PII-10 표기 계획, §12 #11~13. 코드·대장(S4 행)·DECISIONS·questions·tasks 변경 없음.
- **Q-GUIDE-17 변경 반영**: Coordinator 전달(커밋 `3cb7237`) — 사유 입력 필수, 감사는 입력 여부(`reason=Y`)만, 형식 오류는 400·MASTER 미호출·감사 없음(목록 형식 오류 감사 없음 관례 BR-BIZ-409와 같음).
- 편차·남은 확인: POI 정확한 버전은 S4-1에서 확정(이 문서는 후보 계열만), 감사 action 허용 목록이 DB CHECK인지 S4-3 확인(V19는 자식 표만 — 코드 허용 목록으로 보임).

### rev 0.3a 변경 기록 (S4 설계 리뷰 CHANGES_REQUESTED 반영 — 문서만)

| 지적 | 반영 |
|---|---|
| MAJOR-B1 FORBIDDEN 행의 `reason=Y`가 거짓 | `reason` = 감사 시점 실제 입력 분류 `Y`(유효)·`N`(없음·null·공백)·`INVALID`(형식 위반)·`-`(해석 실패 본문) — 원문·길이·digest 없음. §6.3 사유·판정 순서 2, §6.4 표, T4-09(사유 없는 VIEWER → `reason=N` 등), T4-11, BR-BIZ-462 |
| MAJOR-B2 Q-GUIDE-18 사용자 대기 | §6.4 대안 ⓐ 기록 안 함·ⓑ 자식 표 키 최대 1,000·ⓒ 순서 있는 키 SHA-256 + 행 수, 답 전 미구현. §9 S4-3 감사 키 부분·S4 배포 WAITING_DECISION(S4-1·2·4·S4-3 나머지 진행), §6.10, §10 질문 표, T4-11 '답에 따름' |
| MINOR-B3 최악 크기 | T4-07 최악 직렬화(1,000행 × 최대 길이 4바이트 문자) 측정·기록, 상한 규칙 = ⌈실측 × 1.25 / 64 KiB⌉ × 64 KiB(후보 1 MiB), T4-08 최악 응답 통과·상한 + 1 거부 |
| MINOR-B4 데이터 최소화 | 내보내기 전용 9키(내부 키·원문·영업 담당자 키 없음), 마스킹 = MASTER(`exportMasked`·`BusinessPiiMask.name`) — BR-BIZ-412와 다른 이유(원문이 필요한 역할이 없는 채널) 기재, ADMIN `BUSINESS_EXPORT` 정확 키·마스크 모양 검사(T4-08), T4-02 MASTER로 이동, BR-BIZ-460 |
| MINOR-B6 해석 실패 본문 | §6.3 1a: 내보내기 역할 밖 `FORBIDDEN body=MALFORMED;reason=-`, 안 400 감사 없음(목록 `rejectMalformedSearch` 선례), T4-09 |
| NIT-B7 상한 문구 | 422 본문 `maxRows`·429 본문 `perMinute`, 화면 숫자는 응답 값(T4-18) |
| NIT-B8 | `revokeObjectURL` 다음 tick |
| NIT-B9 | 대화상자 '내려받는 시점의 데이터' 안내, T4-05 스냅샷 명시 |
| NIT-B10 | MASTER endpoint `AdminCallSignature`·16 KiB 상한, T4-06 서명 없음·위조 401·413 |
| NIT-B11 | MASTER `MAX_LIMIT = 1,000` LIVE Gate 항목(§6.2) |
| 추가 | 대화상자는 BR-BIZ-448 비고의 APPROVER 영업 담당자 제한('전체'·'내 담당')을 그대로 물려받음(§6.7, T4-18) |

### rev 0.3b 변경 기록 (S4 설계 재리뷰 지적 반영 + S4-1·S4-2 구현 — 구현자 작성, 리뷰·검증 전)

| 지적·단계 | 반영 |
|---|---|
| MINOR-R1 행별 키 | §6.4 '행별 키의 출처'(ⓑ → `businessId` 추가 10키, ⓒ → `businessId` 추가 또는 MASTER `keysDigest`), §6.2·T4-07·§9 S4-2: 골든 v1·ADMIN 정확 키 검사 고정은 Q-GUIDE-18 답 뒤, Reader·parser·endpoint는 진행 |
| NIT-R2 대표자 마스크 경계 | MASTER `PersonName`은 빈 값만 금지(첫 글자 `*` 허용) → §6.2 정규식 = 첫 code point(`*` 허용) + `*` 1~49, T4-08 경계(`**`·`*****` 통과, `*`·`*김` 거절) |
| NIT-R3 429 창 | §6.3 본문 `window`(`EXPORT`·`BUSINESS_READ`) + `perMinute`, §6.7·T4-09·T4-18 문구 선택 |
| NIT-R4 | `docs/rules/BIZ.md` 6행 굵게 표기 중첩 정리(내용 불변) |
| S4-1 | §6.6 확인 결과(POI 5.5.1, BOM 정렬, log4j-core 0, 다른 앱 0, OSV 0). 관문 `verifyRuntimeDependencyPolicy`, 소스 검사 `PoiUsageSourceSpec`(T4-17 — 읽기 API·SXSSF·수식 0건, POI import는 `merchantops.adapter.export`만) |
| S4-2 | MASTER `BusinessRegistrationNumber.exportMasked`(T4-02), `BusinessListCriteria`(목록·내보내기 공용 조건·정렬)·`BusinessListCriteriaParser`(조건 해석 한 곳)·`BusinessExportRequestParser`(T4-06), `JooqBusinessListQuery`(조건·정렬·행 SELECT 공용)·`JooqBusinessExportReader`(한 TX `limit + 1` — T4-04·T4-05), `POST …/exports`(T4-06 401·413·400), 잠정 모양·최악 크기(T4-07 — 실측 789,024바이트 → 규칙 상한 1 MiB 유지) |
| S4 ADMIN 순수 | `SpreadsheetCellText.guard`(T4-03), `BusinessExportRows`·`BusinessExportLabels`(T4-08 마스크 모양 일부·T4-16 SHA-256 = 화면 시험 상수), port `BusinessListWorkbookWriter` |
| S3-3(D-GOV-032) | APPROVER 영업 담당자 특정 선택 — 목록 조회 범위 함수(`BusinessListViewScope`)·`listFilterCandidates`·LIST_FILTER만 APPROVER 허용, 등록·배정 OPERATOR 전용 유지, §4.3·§6.7·T4-18 문구 갱신, 대장 BR-BIZ-448 비고 삭제·BR-BIZ-469 추가(§16 'S3-3 구현 기록') |

- 편차 ① **MASTER 질의 시간 상한**(리뷰 MINOR-2 반영): 설정 키 대신 상수 — 처음 구현(문장마다 10s × 최대 7문장)은 ADMIN read timeout 15s를 넘을 수 있었다. 지금은 전체 예산 `READ_BUDGET_MILLIS = 12_000`을 남은 시간 기준으로 문장마다 건다(`JooqStatementBudget` — 예산 소진은 값 없는 예외 → 503). `JooqStatementBudgetSpec`이 예산 + 1초 < 15s를, `BusinessExportApiSpec`이 내보내기 문장 timeout 1..12초·목록 문장 0을 고정. LIVE Gate 항목.
- 결정 ② **`adapter.export` 계층**(Coordinator 결정 (a) — 가역적 구현 관례): 공통 규칙 `PayCoreArchitectureRules.classesResideInKnownLayers`에 `adapter.export`를 알려진 adapter 계층으로 더했다. domain·application은 이 계층에 의존하지 않는다(기존 `domainIsPure`·`applicationDependsOnlyOnPorts` — meta-test fixture `knownlayers.ok…adapter.export`·`domainpurity.badexport`·`appports.badexport`). `docs/repository/ARCHITECTURE-CONVENTIONS.md` 계층 소속·Export adapter 행에 기록. writer = `merchantops.adapter.export.PoiBusinessListWorkbookWriter`(port `BusinessListWorkbookWriter`).
  - T4-14(POI 다시 읽기는 src/test만 — 시트·머리글·셀 종류·`'` 접두·수식 0·메타데이터 비움·zip 항목 허용 목록; extended properties를 비우면 POI가 `docProps/app.xml`을 쓰지 않아 허용 목록은 8항목), T4-15 단위분(원문 canary 0·`java.io.tmpdir` 새 파일 0·POI 로그(TRACE)에 셀 값 0), T4-13 순수분(파일 이름 `BusinessExportFileName`). **T4-13 응답 헤더·T4-15 실제 MASTER 응답 경로 HTTP canary는 controller(S4-3) 뒤.**
- 리뷰(APPROVED, MINOR 2·NIT 6) 반영: MINOR-1 공통 규칙 `exportAdapterIsEncapsulated`(adapter.export 타입은 그 밖에서 쓰지 않음 — Port로만, fixture `exportadapter.badweb`·`badapplication`, internal-admin·master-api·payment-api·financial-batch ArchitectureSpec 등록, ARCHITECTURE-CONVENTIONS 'Export adapter' 행 정정). NIT-1 POI 임시 파일은 시험 전용 TempFile 전략 디렉터리로 모든 새 파일을 센다(공용 tmpdir 비교는 보조 — 이름 거르기 이유 주석). NIT-2 읽기 진입점 금지 목록 확장(`HSSFWorkbook`·`POIFSFileSystem`·`ZipPackage`·`openPackage`·`ExtractorFactory`). NIT-3 T4-15 단위 시험 이름 = 형식 검사(실제 canary는 S4-3 HTTP). NIT-4 build-logic runtime 모듈 순회 함수 공유. NIT-6 `BusinessExportItem.toString` 상호 가림.
- NIT-5 경보 로그: 불변식 경보 줄의 목록 형식은 그대로(`… alert=BUSINESS_CONTRACT_LOAD_INVARIANT scope=businessList businessId=… aggregate=…` — `scope=businessList`는 B2부터 있던 값), 내보내기는 같은 형식에 **`scope=businessExport`**(새 값). 이 줄을 해석하는 곳은 저장소에 시험(`BusinessProfileApiSpec`·`ContractIntakeCommandServiceSpec`·`MerchantRegistrationBasisSpec` — `alert=` 뒤 문자열 비교)뿐이고 경보 설정·harness 파서는 없다(`git grep` 확인). 운영 경보 규칙을 만들 때 `scope` 값 두 개를 함께 본다.
- 기대값 변경(구조 이동, 완화 아님): `BusinessContractArchitectureSpec` — 계약 상태 조건 사용처 `JooqBusinessDirectoryReader` → 공용 `JooqBusinessListQuery`, 최신 계약 복원 사용처에 `JooqBusinessExportReader` 추가. `BusinessProfileApiSpec` 경로 목록·서명 채널 대상에 `POST …/exports` 추가.
- RED: 새 API는 시험 먼저 작성 → 컴파일 실패(미구현 기호). 행동 민감도는 변이로 확인 — `exportMasked` 6자리 노출·Reader 초과 판정 `>=` → T4-02 3개·T4-04/05 3개 실패, 표기 1개 변경·수식 방어 `@` 제거 → T4-16·T4-03 3개 실패(모두 복원 뒤 통과).

### S4-3 구현 기록 (2026-11-30, rev 0.3c — D-GOV-035 반영, 구현자 작성·리뷰·검증 전)

- **결정 반영 [결정]**: D-GOV-035(Q-GUIDE-18 ⓐ) — `BUSINESS_LIST_EXPORTED` 감사는 조건·정렬·행 상한·행 수·결과·`reason` 분류만, **사업자 키·digest 없음**(자식 표 0행, `businessListTargets` 빈 목록 — AdminAuditEvent 규칙상 `BUSINESS_LIST_VIEWED` OK 행 전용 그대로). MASTER 항목 9키 그대로(`businessId`·`keysDigest` 없음). §6.4 'Q-GUIDE-18 대기'·§9 S4-3 막힘·§6.10 배포 보류 문구는 이 답으로 풀렸다(본문 표는 기록 보존을 위해 그대로 두고 이 기록이 대체한다).
- **골든 v1 고정**: `apps/master-api/src/test/resources/contracts/business-export-response-shape-v1.golden.json`(`export` 3항목 — 계약·접수·없음 각 1, `exportOverLimit`) — MASTER `BusinessExportShapeSpec`가 `BusinessProfileJson.export` + 관리 채널 기본 `JsonMapper` 출력과 같음을 단언(잠정 모양 시험 이름·KDoc 정리, 최악 크기 시험 유지). ADMIN 바이트 동일 사본 `apps/internal-admin/src/test/resources/contracts/` + `BusinessExportShapeGoldenSpec`(T4-08 — 정확 9키, 추가 키 `businessId`·`registrationNumber`·`representativeName`·`salesManager…`·`keysDigest` 거절, 번호 마스크·대표자 마스크 경계 NIT-R2, items ≤ 1,000, 최악 크기 통과). 목록 골든 v4 불변.
- **ADMIN 구현 [구현 관례]** (A/ 기준):
  - Port: `application/provided/BusinessExportUseCase`·`BusinessExportRequest`(사유 = `Absent`·`NotText`·`Text` — `toString` 가림)·`BusinessExportResult`(File·InvalidInput(fieldErrors)·Forbidden·RateLimited(window, perMinute)·TooLarge(maxRows)·Unavailable·AuditUnavailable), `application/required/MasterBusinessExportGateway`·`BusinessExportLimits`·`BusinessExportMetrics`(기존 Port에 메서드를 더하지 않고 새 Port — 기존 시험 대역 불변).
  - Use Case `application/BusinessExportService`: §6.3 판정 순서 그대로 — 앞단(감사 없음) → `BusinessPermissions.EXPORT`(새 집합 OPERATOR·APPROVER) **그리고** `BusinessListViewScope.of`(S3-3 재판정) 밖 403 + `FORBIDDEN`(실제 사유 분류·조건 키) → 조건 형식(목록과 같은 규칙)·사유·풀린 담당자 범위 → 400 감사 없음·MASTER 미호출 → 내보내기 창(`BusinessExportWindow`, 3/분 Demo) → 사업자 조회 창(1회 소비) → MASTER(TX 밖, `MINE` → 세션 계정, `limit` = `max-rows`) → `more` 422 `LIMIT_EXCEEDED`(`file=TOO_LARGE`) → 표기 변환·xlsx(실패 `file=FAILED` 503) → 감사 `OK` → 감사 실패면 파일 미반환. 창 초과 시 앞 창은 환불하지 않는다(조회 창 관례 '환불 없음' — **제안 BR-BIZ-463 비고**: 조회 창에서 막힌 내려받기도 내보내기 창 1회를 쓴다).
  - 목록 조건 규칙 공유: `BusinessQueryService`의 형식 검사·감사 조건 키를 `application/BusinessListCriteriaRules`(internal object)로 옮겼다 — 동작 불변(목록 detail 문자열 동일, `BusinessQueryServiceSpec` 34·`BusinessListAuditHttpSpec` 6 그대로 통과).
  - 사유 규칙 `application/BusinessExportReasonRule`(제안 **BR-BIZ-465** 정의 — 대장 행은 S4-5): 앞뒤 **U+0020만** 제거(`trim()` 전체 공백 제거면 끝 줄바꿈이 통과해 T4-10 '줄바꿈 → FORMAT'과 어긋남 — 변이로 확인), 빈 값 REQUIRED, 제어문자(U+0000..U+001F·U+007F)·짝 없는 서로게이트·문자열 아님 FORMAT, 200 code point 초과 TOO_LONG(FORMAT 먼저 본다). 리뷰 MINOR-2: 제거 뒤 **공백 문자만**(`Character.isWhitespace`·`isSpaceChar` — U+00A0·U+2000..U+200A·U+3000 등 — 과 U+200B·U+FEFF, 제어문자 제외)이면 REQUIRED(감사 `N`). 줄바꿈 등 제어문자가 섞이면(줄바꿈만이어도) FORMAT 그대로. 조건 오류와 사유 오류가 함께면 400 본문 fieldErrors는 사유만.
  - 감사 detail: `<목록 조건 키 name…dir>;reason=<Y|N|INVALID>;max=<max-rows>;at=<MASTER 판정 시각 ISO-8601 ms Z | ->;rows=<n|->;file=<OK|TOO_LARGE|FAILED|->`, 해석 실패 본문(역할 밖) `body=MALFORMED;reason=-`. targetRef·`reason` 열 null. 판정 시각은 리뷰 MINOR-1(Coordinator 결정)로 MASTER 응답 최상위 `evaluatedAt`을 남긴다(아래 '리뷰 반영').
  - 감사 action 허용 목록 확인 [사실]: `admin_audit_event.action`은 `VARCHAR(48)`, DB CHECK 없음(V1), 코드 검사도 문법 정규식(`AdminAuditEvent.CODE`)뿐 — **ADMIN migration 불필요**(migration 10개 그대로, `BusinessHttpSpec` 단언 불변). 감사 화면 라벨만 추가: F/`lib/labels.ts` `BUSINESS_LIST_EXPORTED: '사업자 목록 엑셀 내려받기'`·`labels.test.ts` 서버 action 목록.
  - 웹: `BusinessQueryController` `POST /api/businesses/exports`(기존 415·413·16 KiB 본문 처리 공유), 본문 해석 `BusinessSearchBodyParser.parseExport`(조건 필드 = 목록 − `after`, + `reason`; `after`·`limit`·`registrationNumber`·중복 key·비객체 → 해석 실패), 영업 담당자 참조 = 이 세션 `LIST_FILTER` 대응표만. 200 = xlsx(`Content-Type` xlsx, `Content-Disposition: attachment; filename="businesses-yyyyMMdd-HHmmss.xlsx"`, `Cache-Control: no-store`, `Pragma: no-cache`, `X-Content-Type-Options: nosniff`, `Content-Length`). 오류 JSON: 400 `INVALID_INPUT`(+사유 fieldErrors), 403, 422 `{"error":"EXPORT_TOO_LARGE","maxRows":n}`, 429 `{"error":"RATE_LIMITED","window":"EXPORT|BUSINESS_READ","perMinute":n}`, 503 `UNAVAILABLE`(§6.3 문구대로 — 목록의 `MASTER_UNAVAILABLE`과 다름)·`AUDIT_UNAVAILABLE`. 리뷰 NIT-1: 모든 오류(403·503 포함)는 `Content-Type: application/json`을 명시해 `Accept`가 xlsx뿐이어도 JSON(406 아님 — HTTP 시험).
  - Gateway `HttpMasterBusinessGateway.export`(같은 객체가 새 Port 구현): 목록 본문 + `limit`, 조회 permit 공유, **전용 RestClient(read timeout = 설정)**, 응답 상한 `EXPORT_RESPONSE_MAX_BYTES = 1 MiB`(+1바이트까지만 읽음), 모양 `MasterResponseShape.BUSINESS_EXPORT` 뒤 `items ≤ limit`·`more`이면 빈 `items` 확인(아니면 RESPONSE_UNREADABLE).
  - 설정 `adapter/integration/BusinessExportSettings`(`paycore.admin.merchant-ops.business-export` — `max-rows` 1..1,000·`per-minute` 1..60·`read-timeout` 1..60s, 기본값 없음): main Demo 1,000·3·15s, 시험 1,000·3·2s.
  - 지표 `paycore.admin.ops.business_list_export{result}`(8분류만 허용 — 리뷰 NIT-2: 감사 없는 앞단 403 `FORBIDDEN_FRONT`와 감사한 `FORBIDDEN` 구분, 번호 조회 선례), `…_rows`(distribution, label 없음), 창 초과 `rate_limited{kind=BUSINESS_EXPORT|BUSINESS_READ}`. 로그 `operation=business-export result=<분류> rows=<n|->`만.
- **시험**: 새 `BusinessExportServiceSpec` 12(T4-09·T4-10·T4-11), `BusinessExportShapeGoldenSpec` 6(T4-08), `MasterBusinessExportGatewaySpec` 5(T4-08 gateway — 본문·서명·상한 경계 1 MiB/+1·최악 크기·전용 timeout·TX 안 거부), `BusinessExportSettingsSpec` 4, `BusinessExportHttpSpec` 8(T4-12 저장 Port 실패·실제 DB INSERT 회수 1142 → 503 파일 없음, T4-13 헤더·POI 다시 읽기, 422·429·400·403 본문, T4-18 서버 부분 LIST_FILTER만, T4-15 canary — 사유·원문 대표자·원문 번호가 로그·감사 전 열·지표·오류 본문·압축 해제 XML에 0건, POI TempFile 전략 디렉터리 새 파일 0건). MASTER `BusinessExportShapeSpec` 4 → 6(골든 2).
  - T4-15 '실제 MASTER 응답 경로': ADMIN HTTP 시험의 대역 응답은 MASTER 생성기로 고정한 골든 v1 바이트이고, 원문이 MASTER 응답에 0건임은 MASTER `BusinessExportApiSpec`(실제 MySQL·실제 마스킹)이 본다. 두 앱을 함께 띄운 종단 시험은 없다(S4-5 Demo T4-19에서 확인).
  - 기대값 변경(추가형, 완화 아님): `BusinessHttpSpec` 경로 목록에 `/api/businesses/exports`, `labels.test.ts` 서버 action 목록에 `BUSINESS_LIST_EXPORTED`.
- **RED [사실 — 정직 기록, 리뷰 MINOR-3 — TDD 순서 예외]**: 이번 단계는 구현 골격을 먼저 쓰고 시험을 뒤따라 썼다(시험 먼저 → 컴파일 실패 단계를 거치지 않음 — CLAUDE.md TDD 순서의 예외, 다음 단계부터 시험 먼저). 시험 민감도는 변이로 확인했다 — ① 감사 실패를 무시하고 파일 반환 → Service 1·HTTP 2 실패 ② 사유 `trim()` → T4-10 1 실패 ③ 번호 모양에 10자리 원문 허용 → 골든 1 실패 ④ `Pragma` 제거 → T4-13 1 실패 ⑤ gateway `items ≤ limit`·`more` 일관성 검사 제거 → gateway 1 실패 ⑥ MASTER 골든 대표자 마스크 1글자 변경 → MASTER 골든 1·ADMIN 바이트 동일 1 실패. 모두 복원 뒤 통과.
- **8대 원칙(S4-3)**: Financial Consistency — 읽기 전용, 금융·기준정보 효과 없음. Transaction Safety — MASTER 호출·파일 생성은 DB TX 밖(gateway TX 안 호출 거부 시험), 감사 1행 = ADMIN 로컬 TX 하나, 감사 커밋 뒤에만 응답. Idempotency — 멱등키 없음(내려받을 때마다 새 감사 행 — 의도). Concurrency Control — 창 확인·차감 한 동작(`ActorMinuteWindows`), 파일은 MASTER 한 스냅샷(S4-2). Recoverability — 실패 시 파일 없음(부분 파일 없음), 응답 유실은 다시 내려받기, DDL 없음. Reconciliation — 감사 조건 키·`max`·`rows`로 범위 재현(파일 키는 D-GOV-035로 기록하지 않음 — 데이터가 바뀐 뒤 '어느 사업자가 있었나'는 재현 불가, 사용자 선택). Auditability — 앞단·형식 오류 밖 모든 시도 1행, 사유는 Y·N·INVALID·-만. Observability — 결과 counter·행 수 분포·값 없는 로그.
- **JPA·jOOQ·Kafka/Redis**: 새 JPA Entity·매핑 변경 없음 — 감사 행은 기존 감사 모듈(`AdminAuditRecorder` → 순수 `AdminAuditEvent` → JPA 저장 adapter) 경로를 그대로 쓰고 action은 값 추가뿐(DB CHECK 없음). jOOQ 조회는 MASTER `JooqBusinessExportReader`(S4-2, 변경 없음). Kafka·Redis 미사용 — 창은 인스턴스 메모리(다중 인스턴스 합산 LIVE Gate), 안전성은 MASTER 스냅샷·ADMIN 감사 TX가 맡는다.
- **ktlint**: 저장소에 ktlint 도구·설정이 없어(D-STYLE-001 ③ — 도입 보류) 실행하지 못했다. 새 파일은 표준 스타일(import 사전순·java 마지막, 뒤따르는 쉼표, 와일드카드 없음, 4칸)을 손으로 맞췄다 — 도구 검증 아님.
- **남은 것**: ① 화면(S4-4 — 버튼·대화상자·다운로드, `Accept`에 xlsx와 JSON을 함께 보내야 오류 JSON이 406이 되지 않는다) ② S4-5 대장 BR-BIZ-456~468 반영·Demo T4-19 ③ 다중 인스턴스 창·MASTER `MAX_LIMIT`·read timeout 운영값 LIVE Gate ④ **LIVE Gate 목록 항목(NIT-5)**: 내보내기가 목록·상세와 MASTER 조회 permit(`master-ops.permits` 4)을 공유 — 15초 읽기가 permit을 오래 잡을 수 있음(Demo 문제 없음, 운영 전 전용 permit 여부 결정).

#### S4-3 리뷰(APPROVED — MINOR 3·NIT) 반영 + 사용자 요청 (2026-11-30, 구현자 작성)

| 지적 | 반영 |
|---|---|
| MINOR-1 판정 시각 (Coordinator 결정: 권장안) | MASTER 내보내기 응답 최상위에 **`evaluatedAt`**(읽기·칸 계산에 쓴 판정 시각, ms Z — `items` 밖, 항목은 D-GOV-035대로 9키). `BusinessExportPage.evaluatedAt`, 응답 순서 `items`·`more`·`evaluatedAt`. 골든 v1 두 사본 갱신(아직 커밋 전이라 v1 유지, 바이트 동일). ADMIN `BUSINESS_EXPORT` 정확 키에 포함(누락·형식·null·항목 안 위치 거절 시험), 감사 detail `at=<evaluatedAt>`(`max`와 `rows` 사이 — OK·LIMIT_EXCEEDED·파일 실패 행, MASTER 응답 전 결과는 `at=-`). 앞 기록의 '판정 시각 = 감사 행 occurred_at' 해석은 이것으로 대체 |
| MINOR-2 공백 문자만 사유 | REQUIRED(`N`) — 위 사유 규칙 행(BR-BIZ-465 정의), T4-10 벡터 U+00A0·U+2000/2005/200A·U+200B·U+3000·U+FEFF·혼합, 줄바꿈만·공백+줄바꿈 → FORMAT, FORBIDDEN 감사 분류 N·N·INVALID |
| MINOR-3 TDD 순서 | 위 RED 행에 예외와 변이 증거를 적었다 |
| NIT-1 | 403·503 오류도 JSON `errorBody`(Accept xlsx 전용 요청 → 403 JSON 시험) |
| NIT-2 | 지표 `FORBIDDEN_FRONT` 분리(Service 시험) |
| NIT-4·NIT-5 | BR-BIZ-463 비고(창 환불 없음), LIVE Gate 목록에 공유 조회 permit |

- **사용자 요청(2026-11-30) — 접수 상태 표기에서 '계약 진행 · ' 접두 제거 [결정 — 사용자 요청, 표기 변경]**: 목록 '계약 상태' 칸·상세 머리 배지·목록 계약 상태 조건 선택지·엑셀 파일의 접수 상태 = 상태 이름만(상담 중·계약서 접수·계약 완료·계약 불가). 상세 '계약 진행' 섹션 제목·'계약 진행으로 이동' 버튼은 그대로. 화면 F/`lib/contractProgress.ts` `intakeProgressLabel`(접두 상수 `CONTRACT_PROGRESS_PREFIX` 제거 — 다른 사용처 없음), ADMIN `BusinessExportLabels.intakeProgress`(BR-BIZ-467 '파일 표기 = 화면 표기')를 함께 바꾸고 **두 SHA-256 상수를 함께** `f94fd66f…bebe26` → `e33e391c…cd2904`로(의도된 표기 변경 — 기대값 변경 주석). 기대값 변경: `BusinessesScreen.uiFb.test.tsx`·`BusinessesScreen.listSort.test.tsx`(새 표기 정확 단언), `BusinessExportRowsSpec`·`PoiBusinessListWorkbookWriterSpec`·`BusinessExportHttpSpec`(`상담 중`). 사업자 계약 상태 이름(효력 전·유효·정지·해지·만료)과 접수 상태 이름은 겹치지 않아 접두 없이도 구분된다. §6.5 표 '접수는 계약 진행 · … 접두' 문구는 이 기록이 대체한다(대장 BR-BIZ-467 반영은 S4-5). 다른 화면 작업의 미커밋 변경(`BusinessesScreen.tsx` 등)은 그대로 두고 그 위에 주석 2곳만 고쳤다.

### S4-4·S4-5 구현 기록 (2026-11-30, rev 0.3d — 구현자 작성·리뷰·검증 전, 기준 `3c21a7a`)

- **S4-4 화면 [구현 관례 — 제안 BR-BIZ-468·465]** (F/ 기준):
  - API: `api/client.ts` `apiDownload`(같은 출처 `/api/`·쿠키·CSRF·`no-store`·`redirect: error` — `apiFetch`와 요청 구성 함수 공유, **Accept = `<xlsx>, application/json`**), 오류는 기존 `ApiError` + 새 선택 필드 `limit`(422 `maxRows`, 429 `window`·`perMinute` — 양의 정수·열거 밖 값은 버림). 200인데 Content-Type이 xlsx가 아니면 `SERVER_ERROR`(파일 없음). 저장 이름은 `Content-Disposition` `filename`이 `businesses-yyyyMMdd-HHmmss.xlsx` 모양일 때만, 아니면 `businesses.xlsx`(경로·따옴표·다른 확장자 차단 — 화면이 조건으로 이름을 만들지 않음). `api/adminApi.ts` `exportBusinesses(criteria, reason)`·`businessExportBody`(목록 본문 규칙 — 빈 값 키 생략, `after`·`limit` 제거, `reason`은 입력 그대로 — 판정은 서버). 오류 code 표에 `EXPORT_TOO_LARGE`(422)·`UNAVAILABLE`(503) 추가(ADMIN에서 이 두 code를 오류 본문으로 쓰는 곳은 내보내기뿐 — 확인).
  - 사유 규칙 화면 복제 `lib/businessExport.ts` `exportReasonError`: S4-3 `BusinessExportReasonRule`과 같은 순서(U+0020만 제거 → 빈 값·공백 문자만(Zs·Zl·Zp + U+200B·U+FEFF) REQUIRED → U+0000..U+001F·U+007F·짝 없는 서로게이트 FORMAT → 200 code point 초과 TOO_LONG). 글자 수 표시도 code point. 안내용이며 서버 400 `reason` fieldErrors도 같은 칸에 보인다.
  - 화면: `screens/BusinessesScreen.tsx` 목록 표 바로 위 오른쪽에 '엑셀 내려받기'(outline sm) + `HelpTip`('?' — 번호 앞 5자리·대표자 가림·상호 원문·영업 담당자 열 없음·최대 행 수(Demo 값) 초과 시 파일 없음·번호 조회 결과 불가). 새 prop `canExport`(App: OPERATOR 또는 APPROVER — 표시만). 비활성: 목록 전·번호 조회 결과·번호 입력 중·목록 검색 중·대화상자 열림. 보내는 조건 = 메모리 목록의 `criteria`(마지막으로 실행한 검색 — 조회 기간 기준·정렬·`MINE`/LIST_FILTER 참조 포함, 입력 중 조건 아님).
  - 대화상자 `screens/BusinessExportDialog.tsx`(비모달 `role=dialog` form — overlay·portal 없음, CSP): §6.7 안내(최대 행 수(Demo 값)·내려받는 시점의 데이터·감사), `FormRow` '내려받는 사유'(필수 표기·`n/200자`), '취소'·'내려받기'. 사유는 **이 컴포넌트 상태에만**(App 메모리·URL·저장소·콘솔 없음 — 닫거나 성공하면 사라짐). 진행 중 '내려받기'·'취소' 비활성 + 같은 tick 두 번째 제출 무시(ref). 성공: `createObjectURL` → 숨은 `<a download>`를 body에 붙여 클릭 → `setTimeout(0)`에 revoke·제거(NIT-B8) → 닫고 '파일을 내려받았습니다(내려받는 시점의 데이터)' 상태 안내, 초점은 버튼으로. Esc = 취소(보내는 중 제외).
  - 오류 문구(숫자는 응답 값 — NIT-B7): 422 '조건을 좁혀 주세요. 한 번에 최대 {maxRows}행(Demo 값)까지…', 429 `EXPORT` '내려받기는 분당 {n}회(Demo 값)까지…' / `BUSINESS_READ` '사업자 조회가 너무 잦습니다…(사업자 조회 분당 {n}회 — 목록·상세·이력·번호 조회·내려받기 합산…)', 숫자·창이 없으면 숫자 없는 문구, 503 `UNAVAILABLE`·`AUDIT_UNAVAILABLE` 각각 '파일을 만들지/내려주지 않았습니다', 400 `reason` → 사유 칸, 그 밖 400 + 고른 영업 담당자 참조 → 후보 다시 받기(목록과 같은 `loadManagers` — 입력칸·목록 조건 참조 옮김) + '선택한 영업 담당자를 다시 골라 주세요.'(자동 재전송 없음), 참조 없으면 '검색 조건이 올바르지 않습니다. 목록을 다시 검색한 뒤…', 403 기존 문구, 세션 종료 code는 로그인으로.
- **판단(가역 화면 세부 — 저장소 관례로 정함)**: ① 버튼 위치는 §6.7 '정렬 옆'이 아니라 표 위 도구 줄(필터 form 안에 두면 대화상자 form이 중첩되고, 버튼이 '검색' 조건 입력과 섞임) ② 대화상자 안내·말풍선에 '1,000' 숫자를 쓰지 않음(NIT-B7 — 화면 상수 없음, 422 응답에서 숫자) ③ 사유 칸은 한 줄 `input`(줄바꿈은 FORMAT이라 여러 줄 입력을 열지 않음), `maxLength` 속성 없음(UTF-16 단위라 code point 규칙과 어긋남 — 글자 수 표시·검사로 대신) ④ 대화상자가 열린 동안 여는 버튼 비활성 ⑤ 상세로 가거나 목록이 번호 조회 결과가 되거나 목록이 없어지면('초기화') 대화상자를 닫는다(돌아와도 저절로 열리지 않음). 검색 결과 0행 목록은 내려받을 수 있다(머리글만 있는 파일 — 리뷰 NIT-3).
- **시험(RED → GREEN)**: 새 `lib/businessExport.test.ts` 5(사유 벡터 — 서버 T4-10 복제), `api/businessExport.test.ts` 7(본문·Accept·CSRF·파일명·비 xlsx 200·422/429 숫자·400/403/503), `screens/BusinessesScreen.export.test.tsx` 19(T4-18). RED: 구현 전 3파일 실행 — 24 실패/1 통과(모듈·`exportBusinesses`·버튼 없음 — 통과 1건은 'canExport 없으면 버튼 없음'). 변이 확인: 같은 tick revoke → 1 실패(처음엔 통과해서 시험을 microtask 시점 단언으로 보강), 화면 사유 검사 제거 → 1 실패, 입력 중 조건 전송 → 1 실패, 진행 중 막기 제거 → 1 실패, 상세로 갔다 오면 대화상자 닫기 제거 → 1 실패. 모두 복원 뒤 통과. 기존 시험 기대값 변경 없음(로컬 vitest 전체 114파일 1066건 통과 — 새 30건 포함 — 그 뒤 상세 이동 시험 1건 추가, 시험 대역 `fakeApi`에 `exportBusinesses` 기본 미구현 항목만 추가).
- **실행 결과(구현자 실행 — Verifier 검증 아님)**: 2026-11-30 13:14:55~13:18:52 KST, 기준 `3c21a7a` + 작업 트리 변경(`git diff` SHA-256 앞 16자 `0dfc989b7364ddc3`, 새 파일 5개 별도), 맥 OrbStack·JDK 25. `./gradlew :apps:internal-admin:frontendTypecheck :apps:internal-admin:frontendTest :apps:internal-admin:test --continue` → BUILD SUCCESSFUL exit 0. 보고서: `apps/internal-admin/build/test-results/frontend/TEST-vitest.xml` 1,067건(실패·오류·skip 0), `apps/internal-admin/build/test-results/test/` 182파일 1,517건(실패·오류·skip 0).
- **S4-5 대장·문서**: `docs/rules/BIZ.md` §19 새 절(BR-BIZ-438·456~468 — 명세 §11 원문 + S4-3 기록·D-GOV-035로 정해진 부분은 `[…]` 표기: 461 `evaluatedAt`, 462 파일 키 없음·`at`, 463 창 환불 없음, 465 공백·제어문자 정의, 467 접수 상태 접두 없음), BR-BIZ-031 `[부분 해소: 사업자 목록 내보내기 = 앞 5자리 BR-BIZ-458·460]`·검증 열, 머리 번호 줄(456~468 반영 — 다음 ID 470 그대로), 지침 대응표 'GUIDE §5.4 엑셀'·'GUIDE §8.1' 행. `docs/repository/PII-MASKING-POLICY.md` §4.1 내보내기 파일 번호 마스크 행, §8 Q-PII-10 `[부분 해소: 사업자 목록 내보내기 — BIZ-GUIDE-ALIGN-001 §6]`·부분 답 문단, 개정 이력 0.1e. questions.json(Q-PII-10 부분 해결)·tasks.json·DECISIONS는 Coordinator 몫이라 바꾸지 않음. `python3 harness/scripts/rule-trace.py`(경고 모드) exit 0 — 형식 위반 0, 이번 행(031·438·456~468) 경고 0건.
- **8대 원칙(S4-4·S4-5)**: Financial Consistency·Transaction Safety — 화면은 읽기 전용 파일 요청만(금융·기준정보 효과 없음, TX는 서버 S4-3 그대로). Idempotency — 멱등키 없음(내려받을 때마다 새 감사 행이 의도), 화면 중복 제출 1회로 막음. Concurrency Control — 진행 중 버튼·제출 잠금. Recoverability — 실패면 파일 없음·사유 유지(다시 시도), 응답 유실은 다시 내려받기. Reconciliation — 보낸 조건 = 마지막 검색 조건(서버 감사 조건 키와 대조 가능). Auditability — 감사는 서버 1행/시도(화면은 사유 원문을 어디에도 남기지 않음). Observability — 화면 로그 없음(서버 지표·로그 S4-3).
- **JPA·jOOQ·Kafka/Redis**: 이번 변경은 화면·문서뿐 — JPA Entity·jOOQ 조회·migration 변경 없음. Kafka·Redis 미도입(금융 안전성은 서버 감사 TX·MASTER 스냅샷이 맡음 — S4-3 기록).
- **남은 것**: ① **Demo 반영·T4-19**(OPERATOR로 조건 1개 내려받기·파일 열기, 1,000행 초과는 HTTP 시험으로 대신 — Coordinator 몫, 이 단계에서 실행하지 않음) ② questions.json Q-PII-10 부분 해결 표기·tasks.json 상태(Coordinator) ③ S4-3 기록의 LIVE Gate 항목 그대로 ④ 리뷰·Verifier 검증.

#### S4-4·S4-5 리뷰(CHANGES_REQUESTED) 반영 (2026-11-30, 구현자 작성 — 기준 `e61e120`, Coordinator 결정)

| 지적 | 반영 |
|---|---|
| MAJOR-1 검색 밖 조건 변경 | 목록 메모리에 `exportable: false` 표시(F/`screens/BusinessesScreen.tsx` `ListState`): 후보 다시 받기(`loadManagers`·`migrateRef`)가 목록 조건의 영업 담당자 참조를 옮기거나 풀 때, 내려받기가 사유 밖 400을 받았을 때. **첫 쪽 검색이 성공해야만 풀린다**('더 보기'는 표시를 그대로 이어감). 사유 밖 400이면 대화상자를 닫고 목록 안내 '목록을 다시 검색한 뒤 내려받으세요.'(+ 참조가 있으면 후보 다시 받기 뒤 '선택한 영업 담당자를 다시 골라 주세요.'). 시험: X로 검색 → 400 → 새 후보에 X 없음 → 버튼 차단·두 번째 요청 없음·모든 호출 criteria에 X, 다시 그린 화면에서 후보가 참조를 옮김 → 다시 검색 전 차단·뒤 새 참조 전송, 참조 없는 400 → 다시 검색 뒤 풀림 |
| MINOR-1 | 대화상자 안내에 '사업자등록번호 앞 5자리·가린 대표자 이름이 들어가고 상호는 원문입니다.' 복원(말풍선 유지) |
| MINOR-2 (Coordinator 결정) | 진행 중 잠금을 화면 수준으로(`exportInFlight` ref + `exportSending` 상태 — 여는 버튼도 막음). 보내는 중 대화상자가 사라지면(상세 이동 등) **응답 파일은 저장하지 않고 조용히 버린다**(감사는 서버에 이미 남음 — 사용자가 떠난 화면에서 다운로드가 시작되지 않게). 시험: 보내는 중 상세 → 목록 → 버튼 차단·두 번째 요청 없음 → 응답 뒤 파일 0건·버튼 풀림 |
| MINOR-3 | BR-BIZ-464·465 검증 열 경로 `api/businessExport.test.ts`·`lib/businessExport.test.ts` |
| MINOR-4 | PII-MASKING-POLICY §1 채널 표 '지원 파일/내보내기'에 '사업자 목록 내보내기만 있음 — BR-BIZ-438·456~468'(링크만) |
| NIT-1 | 새 소스·시험의 비 ASCII 공백·제어 문자를 모두 `\uXXXX` 이스케이프로(U+200B·U+FEFF 포함) |
| NIT-2 | 시험 추가: '조회 기간' 기준 수정일 → `updatedFrom`·`updatedTo`만, 대화상자를 연 채 정렬 변경 → 새 검색 조건 전송 |
| NIT-3 | 0행 결과는 버튼 활성(시험 추가), 위 ⑤ 문구를 코드에 맞춤 |
| NIT-4 | 여는 버튼 `aria-controls`(열렸을 때만 대화상자 id) |
| NIT-5 | 그대로 — D-GOV-033 정리 때 함께 볼 항목으로 남김 |

- 변이 확인: 차단 조건 제거 → 3 실패, 떠난 뒤 저장 막기 제거 → 1 실패, 여는 버튼의 진행 중 차단 제거 → 1 실패, 참조 옮김 때 표시 제거 → 1 실패. 모두 복원 뒤 통과. 화면 시험 `BusinessesScreen.export.test.tsx` 19 → 25(400 두 시험은 기대값 변경 — 대화상자 안 오류 → 닫고 목록 안내, MAJOR-1 결정).
- 실행 결과(구현자 실행 — Verifier 검증 아님): 2026-11-30 13:27:17~13:31:07 KST, 기준 `e61e120` + 작업 트리(`git diff` SHA-256 앞 16자 `1043cbd3fd3c5fce` — 이 줄을 쓰기 전, 새 파일 5개 별도). `./gradlew :apps:internal-admin:frontendTypecheck :apps:internal-admin:frontendTest :apps:internal-admin:test --continue` → BUILD SUCCESSFUL exit 0. vitest 1,073건·Kotlin 182파일 1,517건 — 실패·오류·skip 0. rule-trace(경고 모드) exit 0·형식 위반 0.
