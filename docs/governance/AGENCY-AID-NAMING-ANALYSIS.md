# 대리점 표준 용어(AID) AS-IS 조사와 전환 계획 (AGENCY-AID-NAMING-ANALYSIS)

- 작성: 2026-11-30 08:05 KST, 기준 revision `main` `eeed8b9` + 작업 트리(다른 작업의 미커밋 변경 포함, 그대로 보존).
- 근거: **D-GOV-034**(STD-NAMING-001, 원문 [baseline](../baseline/PayCore-대리점-표준용어-STD-NAMING-001.md)). 용어 정의: [DOMAIN-GLOSSARY](../standards/DOMAIN-GLOSSARY.md).
- 성격: **조사·계획 문서**다(원문 §8 '최초 작업 범위'). 소스·DB Migration·API·시험·업무 규칙 대장은 바꾸지 않았다. 아래 '승인 지점'을 사용자가 확인한 뒤에만 코드·DB·API를 바꾼다.
- 주의: `docs/rules/BIZ.md`·`docs/domains/**`·지침서 baseline 머리말은 같은 시각 다른 작업이 고치고 있다. 아래 줄 번호는 조사 시각 값이라 조금 움직일 수 있다.

## 0. 결론 요약

| 질문 | 결론 |
|---|---|
| 코드·DB에 대리점(Agency) 도메인이 있는가 | **없다.** Agency·AgencyId·AID·VID 타입, 표·열, API(`/agencies`·`/vendors`), 관리자 메뉴 모두 0건. 가장 가까운 것은 계약 접수 경로 값 `SALES_AGENCY`(영업대행사)인데, 저장이 막혀 있고 기준 목록 표도 아직 없다(§2.2) |
| 대리점 뜻의 `Vendor`·`VID`가 코드에 있는가 | **없다.** 코드의 `vendor`는 전부 MySQL **vendor 오류 코드**(`vendorCode`) — 외부 공급업체 뜻이라 바꾸지 않는다. `VID`는 로컬 미리보기 전용 UI 참고 키트(uiref)의 샘플 문구에만 있다 |
| 따라서 전환 작업의 성격 | 대부분 **문서 재정의 + 앞으로 만들 이름 규칙**이다. DB·API 호환성·데이터 이관 영향은 **없다**(바꿀 기존 데이터가 없음) |
| 정산 우선순위 MID→GID→VID→사업자 | PayCore 문서·결정 어디에도 **없다**. 지침서는 '수수료·정산 정책 우선순위'를 미확정 항목으로만 적었다. 오히려 PayCore 정산 기준은 **숨은 우선순위를 만들지 않는다**(BR-FIN-070 확정, SCP §28). 그래서 'MID→GID→AID→사업자'로 바꿀 대상 자체가 없다(§4) |

## 1. 조사 방법

| 항목 | 내용 |
|---|---|
| 대상 | `git ls-files` + 추적 안 된 파일(ignore 제외) 3,655개 — apps·libs·harness·docs·db migration·frontend. `build/`·`node_modules`·`.git` 제외. 이 문서·용어집·STD-NAMING-001 baseline은 셈에서 뺐다 |
| 패턴 | 대소문자 무시, **단어 경계 인식**: `VID`·`vid`는 앞에 영문자가 없고 뒤에 소문자가 없을 때만(→ `provider`·`video`·`David` 제외), `AID`도 같음(→ `paid`·`said` 제외), `GID`도 같음(→ `guid` 제외). `vendor`·`agency/agencies`는 단어 안 어디든(camelCase `vendorCode`·`SalesAgency` 포함 — 다른 영어 단어 안에 우연히 들어가지 않음). `대리점`·`MerchantGroup`(`merchant_group` 포함)은 문자 그대로 |
| 제외한 잡음 | `provider`·`video` 계열 약 1,270줄, `paid`·`said`·`guid` 3줄 — 모두 대상 아님 |
| 셈 단위 | (용어, 파일, 줄) 하나. 한 줄에 용어 두 개가 있으면 용어마다 센다 |

## 2. 사용처 조사 결과

### 2.1 용어 × 위치 (줄 수 / 파일 수)

| 용어 | main 코드 | DB·Migration | 프론트엔드 | 테스트 | baseline 문서 | 기타 문서 | 합계(줄) |
|---|---|---|---|---|---|---|---|
| VID | 0 | 0 | 14 / 11 | 3 / 1 | 7 / 1 | 9 / 7 | 33 |
| Vendor·vendor | 64 / 30 | 0 | 0 | 10 / 8 | 0 | 12 / 6 | 86 |
| 대리점 | 0 | 0 | 9 / 9 | 0 | 5 / 1 | 8 / 7 | 22 |
| agency·Agency | 8 / 4 | 1 / 1 | 3 / 1 | 18 / 6 | 2 / 1 | 6 / 5 | 38 |
| AID | 0 | 0 | 0 | 0 | 1 / 1 | 8 / 5 | 9 |
| GID | 1 / 1 | 0 | 14 / 11 | 3 / 1 | 13 / 7 | 22 / 10 | 53 |
| MerchantGroup | 0 | 0 | 0 | 0 | 1 / 1 | 1 / 1 | 2 |

- 프론트엔드 열은 `apps/internal-admin/frontend/**`와 UI 참고 키트 `docs/pg-workspace-react-kit/**`를 함께 센다.
- AID·대리점·agency의 '기타 문서'는 대부분 오늘(2026-11-30) 기록된 D-GOV-033·034 행과 그 반영(BIZ.md 대응표, 도메인 안내)이다.

### 2.2 의미 분류 (원문 §4의 9분류)

| 분류 | 줄 수 | 내용 | 예 (file:line) | 판정 |
|---|---|---|---|---|
| 대리점 도메인 | **0** (실제 Agency 모델) / 8 (영업대행사 경로 값) | Agency 타입·식별자 없음. 있는 것은 계약 접수 경로 enum 값 `SALES_AGENCY`(영업대행사)와 그 거절 규칙뿐 | `apps/master-api/src/main/kotlin/com/paycore/master/merchant/domain/ContractIntakeChannel.kt:8`, `apps/master-api/.../adapter/web/admin/ContractIntakeRequestParser.kt:58`, `apps/internal-admin/.../application/ContractIntakeInputRules.kt:27·121`, `apps/internal-admin/.../adapter/integration/MasterResponseShape.kt:449` | 바꿀 것 없음. `SALES_AGENCY`는 이미 Agency 계열 표기이고 "영속 값이라 바꾸지 않는다"(같은 파일 주석). 영업대행사와 대리점의 관계는 질문 Q-AID-1 |
| 외부 공급업체 | 85 | MySQL **vendor 오류 코드**(`vendorCode`·`StoreDiagnostic`·로그 필드) — 30개 main 파일, 8개 시험 파일, 5개 명세 | `apps/payment-api/.../application/provided/StoreDiagnostic.kt:7`, `apps/payment-api/.../entitlement/application/provided/EntitlementEvaluationQuery.kt:20`, `apps/financial-batch/.../paymentfact/application/required/PaymentFactPersistenceFailure.kt:14`, `docs/repository/CP-API-001-CREATE-PAYMENT-API.md:444` | **유지**(D-GOV-034 ③ 외부 공급업체 뜻). 가드 허용 목록에 넣는다(§6.3) |
| 외부 연동 인터페이스 | **0** | 외부 시스템이 VID를 주고받는 연동 없음. 기관 연동은 Simulator·가상 VAN뿐이고 대리점 식별자를 쓰지 않는다 | — | 지금 매핑할 것 없음. 생기면 Adapter 경계 규칙(§6.2) |
| DB·Migration | 1 (주석) | 표·열·제약 0건. `V19__contract_intake.sql:8` 주석이 "영업대행사 참조 열·FK는 FLOW-4 migration이 더한다", `:42` CHECK `ck_cin_channel`은 `SALES_AGENCY`를 받지 않는다 | `apps/master-api/src/main/resources/db/migration/master/V19__contract_intake.sql:8` | 이관 영향 없음. FLOW-4 열 이름은 Q-AID-1 답을 따른다 |
| 수수료 정책 | 문서 3 | 지침서 'VID = 대리점 및 수수료 관계', '영업 출처와 실제 VID 수수료 지급 관계를 동일한 정보로 취급하지 않는다', MERCHANT-FLOW G-7 '대리점 수수료 [추측]'. PayCore 수수료 규칙(BR-FIN)에 대리점 수수료는 없다 | `docs/baseline/PayCore-사업자관리-개선지침서-v1.0.md:74·365`, `docs/repository/MERCHANT-FLOW-001-BUSINESS-CONTRACT-FLOW.md:100` | 문서 재정의만. 대리점 수수료 정책은 미정(§5) |
| 정산 정책 | 문서 4 + 프론트 2 | baseline 아키텍처의 `AgentSettlement`(대리점 정산, 미결 A00), UI 참고 키트의 '대리점 정산' 탭 | `docs/baseline/architecture/00-architecture-overview.md:17`, `docs/baseline/architecture/02-database-ownership-and-transaction.md:17`, `docs/repository/DOMAIN-DEFINITION.md:160`, `apps/internal-admin/frontend/src/uiref/data/modules.ts:57` | baseline 원문 유지. 새 문서는 `AgencySettlement`. 정산 규칙 자체는 미정 |
| 프론트엔드 | VID 14, 대리점 9, agency 3 | ① uiref(UI 참고 키트 이식본 — **로컬 미리보기 전용, 운영 번들에 없음**, `vite.config.ts:8`)의 샘플 'GID / VID' 탭·'GID: G-DEMO01 · VID: V-DEMO01' 문구·메뉴 'GID/VID 현황'·'대리점정산' ② 운영 화면은 접수 경로 '영업대행사 — 준비 전'(선택 불가)뿐 | `apps/internal-admin/frontend/src/uiref/data/modules.ts:11`, `.../uiref/features/DetailPanel.tsx:49`, `.../uiref/data/legacy.json:1`, `apps/internal-admin/frontend/src/lib/contractProgress.ts:39` | uiref 샘플 문구를 AID로 바꿀지는 승인 지점 A-4. 원본 키트 `docs/pg-workspace-react-kit/reference/original/**`은 원본 보존 |
| 테스트 | VID 3, agency 18, vendor 10 | uiref 시험이 'GID / VID' 문구를 단언, 접수 경로 `SALES_AGENCY` 거절 시험, 오류 응답 모양 시험의 `agencyId` 필드 이름(필드 경로 형식만 보는 값), DB vendor 코드 보조 함수 | `apps/internal-admin/frontend/src/uiref/UiRefKit.test.tsx:184·186·261`, `apps/master-api/.../adapter/persistence/ContractIntakeSchemaSpec.kt:105·172`, `apps/internal-admin/.../ContractIntakeHttpSpec.kt:200`, `apps/internal-admin/.../MasterBusinessGatewaySpec.kt:381` | `agencyId`는 이미 표준 표기(AgencyId 계열). uiref 시험은 A-4와 함께 |
| 문서 | 나머지 | D-GOV-033·034 기록, BIZ.md 지침 대응표(이미 AID로 재정의 반영 중), 도메인 안내, 거버넌스 분석, 과거 작업 기록(`harness/archive/tasks-2026-11-20.json:7533` 'GID/VID 탭 만들지 않음') | `docs/rules/BIZ.md:497·498·514`, `docs/domains/business/README.md:107`, `docs/domains/README.md:39`, `docs/governance/GUIDE-DOC-STRUCTURE-ANALYSIS.md:56`, `docs/repository/ADMIN-UI-001-SHADCN.md:208` | 과거 기록·archive는 고치지 않는다. 현행 문서는 §3 표대로 |

GID·MerchantGroup은 대리점과 무관하지만 함께 조사했다: 코드는 `ContractScope.kt:4` 주석('GID 상속 없음') 1줄뿐이고 모델·표가 없다(MASTER-DOMAIN-001 §2 'GID 모델 없음', BR-BIZ-115).

### 2.3 대리점 도메인 존재 여부 — 확인 근거

| 확인 | 결과 |
|---|---|
| Kotlin 타입·패키지 `Agency*`·`*Vendor*`(대리점 뜻)·`agency` 디렉터리 | 0 |
| Flyway migration(MASTER·PAYMENT·FINANCIAL) 표·열 `agency`·`vendor`·`vid`·`aid` | 0 (V19 주석 1줄만) |
| API 경로 `/agencies`·`/vendors`, 요청·응답 필드 | 0 (시험 문자열 `agencyId` 2곳은 오류 모양·여분 필드 시험값이며 실제 계약 필드가 아님) |
| 운영 관리자 메뉴·화면 | 0 (uiref 미리보기 샘플만) |
| 영업대행사 기준 목록(BR-BIZ-288) | 결정만 있고 표·화면 없음 — MERCHANT-FLOW-001 FLOW-4(미착수). 작업 카드 MERCHANT-FLOW-001 `IN_PROGRESS` |

## 3. 지침서·baseline·정책 문서의 VID/대리점 언급과 재정의안

원문은 고치지 않는다(D-GOV-033 ②, D-GOV-034 ⑦). 재정의는 **BIZ.md 지침 대응표**와 **도메인 안내 README**에 둔다. 두 문서는 지금 다른 작업이 편집 중이라 이 문서는 고치지 않고 **제안**만 적는다.

### 3.1 사업자 관리 개선 지침서 (PC-BIZ-GUIDE-001, [원문](../baseline/PayCore-사업자관리-개선지침서-v1.0.md))

| 원문 위치(줄) | 원문 표현 | AID 재정의 | 둘 곳 | 현재 반영 |
|---|---|---|---|---|
| §3.2 (74) | `VID 대리점 및 수수료 관계` | AID — 대리점(Agency)과 수수료 관계. 이번 조사 결과: 대리점 모델 없음, 대리점 수수료 규칙 없음 | BIZ.md 대응표 'GUIDE §3.2·§4.1' 행 | **반영됨**(`BIZ.md:514`) |
| §3.2 (77) | `수수료 정책 관리 및 적용 우선순위` | 대리점과 무관한 일반 항목. PayCore는 숨은 우선순위 금지(BR-FIN-070) | BIZ.md 대응표 새 행 제안 'GUIDE §3.2 수수료 우선순위 → BR-FIN-070(기준)' | 없음 — 제안 |
| §4.1 (114·115) | `MerchantGroup GID 관리`, `Agency VID 관리` | MerchantGroup = GID, **Agency = AID 관리** | 같은 'GUIDE §3.2·§4.1' 행 | **반영됨**(`BIZ.md:514`) |
| §4.3 (154) | `사업자와 MID, GID, VID의 정확한 관계` | 사업자·MID·GID·**AID** 관계 — 현재 결정은 §5.1 표, 나머지는 미정 | BIZ.md 대응표 새 행 제안 'GUIDE §4.3 관계 → BR-BIZ-001·060·131·115, 대리점 미정' | 없음 — 제안 |
| §4.3 (163) | `수수료·정산 정책 우선순위` | 미확정 항목으로 유지. PayCore 기준은 BR-FIN-070 | 위 §3.2(77) 행과 같이 | 없음 — 제안 |
| §5.1 (178·179) | 메뉴 `가맹점 그룹 관리(GID)`, `대리점 관리(VID)` | **대리점 관리(AID)** — 메뉴 없음(미구현) | BIZ.md 대응표 새 행 제안 'GUIDE §5.1 메뉴 → 미구현', 사업자 안내 README 미구현 표 | 없음 — 제안 |
| §5.4 (232·233) | 목록 검색 조건 `GID`, `VID` | 검색 조건 **AID** — 결정 없음 | BIZ.md 대응표 'GUIDE §5.4 목록 컬럼·정렬·검색' 행 | **반영됨**(`BIZ.md:497·498`) |
| §5.9 (359) | 영업 정보 `대리점 또는 제휴사` | 영업 유입 대리점(AID) 또는 제휴사. 현재 가장 가까운 것은 계약 접수의 '영업대행사'(BR-BIZ-284·288) — 같은 대상인지 Q-AID-1 | BIZ.md 대응표 새 행 제안 'GUIDE §5.9 → BR-BIZ-284·288(부분), 대리점 관계 미정' | 없음 — 제안 |
| §5.9 (363) | `대리점 영업을 선택하면 기존 대리점 조회 및 선택 기능` | 영업대행사 선택(BR-BIZ-284 '경로가 영업대행사일 때만 필수')과 대응. 대리점 = 영업대행사이면 '기존 AID 조회·선택' | 위 행 | 없음 — 제안 |
| §5.9 (365) | `영업 출처와 실제 VID 수수료 지급 관계를 동일한 정보로 취급하지 않는다` | **영업 유입 대리점과 수수료 지급 대상 대리점(AID)을 구분**(D-GOV-034 ⑤와 같은 뜻) | 위 행 + 대리점 안내 README(예정) | 없음 — 제안 |
| 머리말 (10) | D-GOV-034 채택 범위 줄 | 이미 'VID는 AID로 재정의' 적힘(원문 절 밖) | — | **반영됨** |

### 3.2 그 밖의 baseline·정책 문서

| 문서(줄) | 표현 | 재정의안 | 둘 곳 |
|---|---|---|---|
| `docs/baseline/architecture/00-architecture-overview.md:17`, `.../02-database-ownership-and-transaction.md:17` | FINANCIAL 소유 `AgentSettlement` | **AgencySettlement**(대리점 정산)로 읽는다. 정산 규칙은 미결(A00) 그대로 | BASELINE-INDEX '대체 결정 없이 남은 원문' 줄(현재 'AgentSettlement 미결 A00') 옆에 'D-GOV-034 표준명 AgencySettlement' 표시 제안, [DOMAIN-DEFINITION](../repository/DOMAIN-DEFINITION.md) §3.3 `:160` 표에 같은 표시 제안 |
| `docs/baseline/architecture/00-architecture-overview.md:23` | `Business가 Merchant/Agent/Seller 역할` | D-GOV-034 ⑤ '대리점은 사업자의 단순 속성이 아닌 독립 도메인'과 맞지 않는 옛 표현. 유지·삭제는 이미 질문 후보(BASELINE-INDEX S3-DOC-001 갈래 A) | 그 질문 후보에 D-GOV-034 ⑤를 근거로 덧붙이기 제안 |
| `docs/baseline/PayCore-실서비스-착수검토-2026-10-03.md:96` | `Agent/Seller/Marketplace … 초기 미지원` | Agent = 대리점(Agency). 초기 미지원 판단은 그대로 | 고칠 필요 없음(용어집 §2 비표준 표기로 충분) |
| 사업자관리 정책서 v1.1·개발지침서 v1.1·정산 계열 baseline | VID·대리점 언급 없음 | — | — |

## 4. 정산(수수료·정산 정책) 우선순위 확인

원문 §6: "MID → GID → VID → 사업자로 정의되어 있다면 MID → GID → AID → 사업자로 변경, PayCore 적용 여부는 기존 업무 정책 분석으로 확인."

| 확인한 곳 | 내용 | 줄 |
|---|---|---|
| 사업자 관리 개선 지침서 | 우선순위 **체인은 없다**. '수수료 — 정책 관리 및 적용 우선순위'(분석 항목), '수수료·정산 정책 우선순위'(미확정 항목)로만 적었다 | `docs/baseline/PayCore-사업자관리-개선지침서-v1.0.md:77·163` |
| Settlement Control Policy §28 Policy Resolver | 적용 정책은 정확히 하나, 둘 이상이면 `AmbiguousPolicy` 실패. **"다음처럼 숨겨진 우선순위를 만들지 않는다: MID → GID → Merchant → Default"** | [`PayCore-Settlement-Control-Policy-v0.1.md`](../baseline/PayCore-Settlement-Control-Policy-v0.1.md) `:860~889` (체인 `:883~886`) |
| 같은 문서 'C. 정책 해석' | 명시적 MID Override와 Agreement Assignment는 하나의 유효 정책에 수렴, 숨은 GID/Default 상속 금지 | 같은 문서 `:1039` |
| 같은 문서 §11 AdvancePayoutPolicy | Scope = CSA 또는 명시적 MerchantAccount Override, GID 기반 자동 상속 없음 | 같은 문서 `:355~363` |
| 정산지급방식 확정과 상세권장안 | CSA + MID + Currency 명시 Assignment, GID/Default 자동 상속 없음, "중복 적용 기간/우선순위를 확정한다"(후속 확정 대상) | `docs/baseline/PayCore-정산지급방식-확정과-상세권장안.md:39` |
| 업무 규칙 대장 FIN | **BR-FIN-070 확정**: 정확히 하나, 아니면 AmbiguousPolicy, MID→GID→Merchant→Default 같은 숨은 우선순위 금지. **BR-FIN-075 확정**: Default MID·GID 자동 상속 없음. BR-FIN-100 제안: 선지급 Scope 같은 취지 | [`docs/rules/FIN.md`](../rules/FIN.md) `:134·139·174` |
| 업무 규칙 대장 BIZ | BR-BIZ-115 확정: 계약 Scope는 GID에 계약·수수료·정산·권한 자동 상속 없음 | `docs/rules/BIZ.md:156` |
| 결정 DECISIONS | 수수료·정산 정책 우선순위를 정한 D- 결정 없음 | — |

**판정**: MID→GID→VID→사업자 우선순위는 PayCore에 **없다(부재)**. PayCore의 확정 기준은 반대로 **우선순위 체인을 두지 않고 명시 Assignment 하나로 수렴**하는 것이다(BR-FIN-070, 출처 '기준'). 그래서 이름만 AID로 바꿀 대상이 없다. 대리점(AID)이 수수료·정산 정책 해석에 들어가는지, 들어간다면 Assignment 범위로 들어가는지는 **미정**이다 — 이 문서는 정하지 않는다(질문 Q-AID-2). AID 명칭 변경만으로 기존 수수료·정산 정책을 바꾸지 않는다(D-GOV-034 ⑥).

## 5. 업무 관계 — 현재와 미정

### 5.1 지금 있는 것

| 관계 | 현재 | 근거 |
|---|---|---|
| Business 1 : N Merchant | 구현·확정. 가맹점 소속 사업자 불변 | BR-BIZ-001·060 |
| Merchant 1 : N MID | 구현·확정. MID는 한 가맹점에만 | BR-BIZ-060·131 |
| MID – Site | SiteAssignment, 기본 1:1, 조건부 공유(같은 가맹점) | BR-BIZ-143·144 |
| 계약 당사자·Scope | 당사자 = Business, Scope = MERCHANT 또는 SITES | BR-BIZ-102 |
| MerchantGroup(GID) | **모델 없음.** 상속 금지만 확정 | BR-BIZ-115, BR-FIN-075 |
| Agency(AID) | **모델 없음.** 용어만 확정 | D-GOV-034 |
| 영업대행사 | 결정만(MASTER 기준 목록 — 이름·사용/중지, 수수료·정산 없음, 접수 경로 '영업대행사'일 때만 필수). 표·화면 미구현(FLOW-4) | BR-BIZ-284·287·288, D-FLOW-003 ⑤, D-FLOW-005 ④ |
| 영업 담당자 | 사업자를 맡은 **PayCore 내부 운영자**(대리점 아님) | BR-BIZ-405·407, BIZ.md §0 |
| 대리점 정산 | `AgentSettlement` 미결(A00) — FINANCIAL 소유 후보 | DOMAIN-DEFINITION §3.3 `:160` |

### 5.2 미정 — 별도 업무 정책 (지금 묻지 않는 후속 질문 후보)

D-GOV-034 ⑤가 "별도 업무 정책으로 정의"한다고 했으므로 아래는 대리점 도메인 작업 착수 때 묻는다. 그 전에는 코드·DB·API로 정하지 않는다.

| # | 미정 항목 | 영향 | 막히는 작업 |
|---|---|---|---|
| F-1 | 사업자(또는 가맹점)에 대리점 **복수 연결** 허용 여부·단위(사업자/가맹점/MID/계약) | 연결 표 키·UNIQUE | 대리점 연결 기능 |
| F-2 | **상하위 대리점**(총판–지사 등) 계층 여부·깊이 | 자기 참조 관계, 정산 분배 | 대리점 기준정보 |
| F-3 | **수수료 지급 대상** 대리점 지정 방식·단위 | FINANCIAL 정산 대상, 원승인 Snapshot 포함 여부 | 대리점 정산 |
| F-4 | 대리점 연결·지급 관계의 **적용기간**(효력 시작/끝, 소급 금지 여부, 버전) | 기간 표, 승인 당시 Snapshot | 대리점 연결·정산 |
| F-5 | **영업 유입 대리점 vs 수수료 지급 대상 대리점** 분리 모델(같을 수 있는가, 바뀌면 이력) | 두 관계 또는 역할 칸 | 계약 접수·정산 |
| F-6 | 대리점 자체가 사업자(Business)로 등록되어야 하는가, 대리점 정산계좌·세금계산서 | MASTER 소유·PII | 대리점 기준정보·지급 |
| F-7 | GID와 대리점의 관계(대리점이 그룹을 가지는가) | 없음/연결 | 그룹·대리점 |

## 6. AID 전환 계획

### 6.1 단계

| 단계 | 내용 | 대상 파일 | DB·API 호환·이관 영향 | 상태 |
|---|---|---|---|---|
| S1 문서 | 원문 baseline 보존, AS-IS 조사·계획(이 문서), 지침서 VID 재정의(BIZ.md 대응표·도메인 안내) | 새 파일: `docs/baseline/PayCore-대리점-표준용어-STD-NAMING-001.md`, 이 문서. 다른 작업 소관: `docs/rules/BIZ.md` 대응표(§3.1 '제안' 행 4개 추가), `docs/domains/business/README.md`, `docs/BASELINE-INDEX.md`(새 baseline 등록, AgentSettlement 표시), `docs/repository/DOMAIN-DEFINITION.md` §3.3 | 없음 | 이 문서·baseline 작성 완료. 대응표 일부 반영됨(§3.1), 나머지 제안 |
| S2 용어집 | 공통 용어 정의서 | `docs/standards/DOMAIN-GLOSSARY.md`(작성), 링크: `docs/domains/README.md`(이미 연결됨) | 없음 | 작성 완료 |
| S3 명명 규칙 | ARCHITECTURE-CONVENTIONS §14에 '대리점 명명' 행 추가 + 소스 검사 가드 | [`docs/repository/ARCHITECTURE-CONVENTIONS.md`](../repository/ARCHITECTURE-CONVENTIONS.md) §14, 새 시험(§6.3), 선택: uiref 샘플 문구·시험(A-4) | 없음(기존 표·API 없음). 가드는 시험 코드만 추가 | **승인 대기**(A-3·A-4) |
| S4 대리점 도메인 | 후속 작업 카드(가칭 AGENCY-001): MASTER 대리점 기준정보, 연결·지급 관계, 관리자 화면, FINANCIAL 대리점 정산 | 새 패키지·migration·API(아래 이름 규칙) | **새 표·새 API만** — 기존 데이터 이관 없음. FLOW-4의 접수 건 대행사 열 이름은 Q-AID-1 답을 따른다 | **미착수** — Q-AID-1·F-1~F-7 답 뒤 |

S4 이름 규칙(§14 관례 적용, 업무 규칙 아님):

| 층 | 이름 |
|---|---|
| Domain Aggregate·식별자 | `Agency`, `AgencyId`(값 객체 파일 하나), 사람용 식별자 이름 `aid`(형식 미정) |
| 저장 Port·구현 | `AgencyRepository`(application.required) → `JpaAgencyRepository` + `JpaAgencyEntity` + Mapper |
| 조회 | `AgencyDirectoryReader` → `JooqAgencyDirectoryReader` |
| 서비스 | `Agency<책임>Service`(예 `AgencyRegistrationService`) |
| 정책·정산 | `AgencyFeePolicy`, `AgencySettlement`(FINANCIAL) |
| DB | 표 `agency`, 열 `agency_id`(내부 키)·`aid`(사람용, 형식 미정) |
| API·화면 | `/api/agencies`, 메뉴 '대리점 관리' |
| 프론트 | `Agency` 타입, `agencyId` 변수 |

### 6.2 외부 연동 Adapter 매핑 규칙

| 규칙 | 내용 |
|---|---|
| 위치 | 외부 시스템이 VID를 쓰면 **`adapter.integration`(또는 외부 연동 전용 adapter) 안에서만** VID 표기를 쓴다 |
| 매핑 | 외부 DTO의 `vid` → Adapter가 `AgencyId`/AID로 바꿔 Application Port에 넘긴다. 반대 방향도 Adapter가 바꾼다 |
| 금지 | Domain·Application·provided Port·DB 표·내부 API에 `vid`/`VID`/`Vendor`(대리점 뜻) 전파 금지 |
| 기록 | 외부 원문 값이 필요하면 `externalAgencyRef` 같은 Agency 계열 이름으로 보존(원문 키 이름 `vid`는 Adapter 상수로만) |
| 현재 | 해당 외부 연동 **없음** — 규칙만 둔다 |

### 6.3 가드 제안 (S3, 승인 뒤)

| 항목 | 제안 |
|---|---|
| 형태 | 기존 관례와 같은 **소스 검사 시험**(예 `MerchantCodeExposureScanSpec`, `ContractIntakeArchitectureSpec`처럼 각 앱 `architecture` 패키지). 이름 예: `AgencyNamingScanSpec` — 새 하네스 검사 체계는 만들지 않는다 |
| 검사 대상 | 각 앱 `src/main/kotlin/**`(특히 `domain`·`application` 패키지), `src/main/resources/db/migration/**`, `apps/internal-admin/frontend/src/**`(vitest 한 개) |
| 금지 패턴 | 단어 경계 `\bVID\b`·`\bvid\b`, `Vendor(Id\|Repository\|Service\|FeePolicy\|Settlement)`, `vendorId`, `vendor_id`, `/vendors`, 대리점 뜻의 `Agent(Settlement\|Id)` |
| 허용 목록(외부 공급업체 뜻) | `vendorCode`·`vendor code`·`vendor 코드`·`vendor 오류 코드`(MySQL 오류 코드 — `StoreDiagnostic` 등 현재 30개 main 파일), `adapter/integration/**` 중 외부 VID 매핑 파일(명시 목록, 지금 0개) |
| 제외 | `src/uiref/**`(A-4를 승인하지 않을 때), `docs/pg-workspace-react-kit/**`(원본 키트), 과거 Flyway 주석은 바꾸지 않음 |
| 시험 자체 검증 | 금지 문자열을 넣은 고정 입력에서 실패하는 대조군 1개(가드가 0건 통과로 빈 검사가 되지 않게) |
| 게이트 | 기존 Gradle test·frontend test 게이트에 들어간다(별도 명령 없음) |

### 6.4 승인 지점 (코드·DB·API를 바꾸기 전에 사용자가 확인)

| # | 승인 지점 | 시점 | 영향 |
|---|---|---|---|
| A-1 | 영업대행사(BR-BIZ-288)와 대리점(Agency)의 관계 — Q-AID-1 | FLOW-4 migration 전 | 접수 건 대행사 열 이름·FK 대상, 메뉴 하나/둘 |
| A-2 | 대리점이 수수료·정산 정책 해석에 들어가는 방식 — Q-AID-2 | 대리점 정산 설계 전 | BR-FIN-070 유지/대체 |
| A-3 | ARCHITECTURE-CONVENTIONS §14 명명 행 + 소스 검사 가드 도입 — Q-AID-3 | S3 착수 전 | 시험 코드 추가만, 동작 변경 없음 |
| A-4 | uiref 미리보기 샘플 'GID / VID'·'VID: V-DEMO01'을 AID로 바꿀지(시험 `UiRefKit.test.tsx` 3곳 함께) — Q-AID-3에 포함 | S3 | 로컬 미리보기 문구만, 운영 번들 영향 없음 |
| A-5 | AID 값 형식·발급 주체·사람용 코드와 내부 키 분리, F-1~F-7 | S4 착수 전 | 새 표·API 설계 |
| A-6 | 외부 VID 연동이 생길 때 그 매핑 명세 | 연동 작업 때 | Adapter만 |

## 7. 사용자 질문 (최대 3개, 후보 ID — questions.json에는 Coordinator가 기록)

### Q-AID-1 영업대행사와 대리점은 같은 대상인가

- 배경: 계약 접수의 '영업대행사'는 확정 결정(BR-BIZ-284·288 — 이름·사용/중지, 수수료·정산 없음)이고 FLOW-4에서 표를 만든다. 지침서 §5.9는 영업 정보에 '대리점 또는 제휴사'를 두고 기존 대리점을 고르게 한다. D-GOV-034 ⑤는 영업 유입 대리점과 수수료 지급 대상 대리점을 구분한다.
- **권장 A**: 영업대행사 기준 목록을 **대리점(Agency, AID) 도메인의 첫 단계**로 만든다. 접수 건은 '영업 유입 대리점(AgencyId)'을 참조한다. BR-BIZ-288의 '수수료·정산 없음'은 그대로이고, 수수료 지급 대상 관계는 나중에 따로 정한다. 이유: 같은 거래처를 목록 두 개로 관리하지 않고, 원문 §5 '대리점은 독립 도메인'과 맞는다. 접수 경로 값 `SALES_AGENCY`는 그대로 둔다(영속 값, 이미 Agency 표기).
- 대안 B: 영업대행사(`SalesAgency`)와 대리점(`Agency`)을 **별개 목록**으로 둔다 — 대행사는 영업 출처 기록만, 대리점은 수수료·정산 상대방.
- 대안 C: FLOW-4 착수 때 다시 묻는다(그때까지 둘 다 만들지 않음).
- 영향: FLOW-4 migration 열 이름(`agency_id` vs `sales_agency_id`)·FK 대상, 관리자 메뉴 수, 용어집 '영업대행사' 행.
- 막히는 작업: MERCHANT-FLOW-001 FLOW-4, 대리점 도메인(S4).

### Q-AID-2 대리점(AID)을 수수료·정산 우선순위 체인에 넣는가

- 배경: 'MID→GID→VID→사업자' 체인은 PayCore에 없고, PayCore 기준은 숨은 우선순위 금지·명시 Assignment 하나로 수렴(BR-FIN-070 확정, SCP §28)이다(§4).
- **권장 A**: **BR-FIN-070을 그대로 유지**한다 — 'MID→GID→AID→사업자' 체인을 채택하지 않는다. 대리점 수수료는 가맹점 수수료 정책을 고르는 순서가 아니라 **별도 정산 대상(AgencyFeePolicy·AgencySettlement)** 으로 나중에 정한다.
- 대안 B: 대리점을 정책 Assignment 범위의 하나로 넣되 여전히 '정확히 하나'(체인 없음).
- 대안 C: 지침서식 우선순위 체인을 채택 — BR-FIN-070·SCP §28 대체가 필요하고, 정산 기준 재검토가 따른다.
- 영향: FIN 대장, FINANCIAL 정책 resolver 설계, 원승인 Snapshot 범위.
- 막히는 작업: 대리점 정산 설계(현재 미착수라 지금 막히는 구현은 없음).

### Q-AID-3 명명 규칙·소스 검사 가드를 지금 넣는가

- **권장 A**: S3를 진행한다 — ARCHITECTURE-CONVENTIONS §14에 '대리점 명명(Agency·AgencyId·AID, Vendor는 외부 공급업체 뜻만, 외부 VID는 Adapter 매핑)' 행 추가, 앱별 `AgencyNamingScanSpec` 가드(허용 목록: `vendorCode` 계열), uiref 샘플 문구 'VID' → 'AID'와 그 시험 3곳 수정. DB·API 변경 없음.
- 대안 B: 문서 규칙만 추가하고 가드는 S4(대리점 도메인) 착수 때 넣는다.
- 대안 C: 가드는 넣되 uiref 샘플은 원본 키트 그대로 두고 검사에서 제외한다.
- 영향: 시험 코드·관례 문서만. 코드 동작 변경 없음.
- 막히는 작업: 없음(가드가 없으면 새 코드에 VID가 들어오는 것을 리뷰로만 막는다).
