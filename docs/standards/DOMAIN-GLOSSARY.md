# PayCore 공통 용어 정의서 (DOMAIN-GLOSSARY)

- 작성: 2026-11-30. 근거: **D-GOV-034**(STD-NAMING-001, 원문 [baseline](../baseline/PayCore-대리점-표준용어-STD-NAMING-001.md) §7).
- 역할: 프로젝트 전체가 쓰는 **도메인 표준 용어 목록**이다. 업무 규칙을 새로 정하지 않는다. 정의는 이미 있는 결정(D-)·업무 규칙(BR-)을 짧게 옮기고 근거 ID를 단다.
- 정본 우선순위: 업무 규칙은 `docs/rules/<DOMAIN>.md`가 정본이다(D-GOV-033 ①). 이 표와 대장이 다르면 대장이 우선하고, 이 표를 고친다. 사업자 기능 세부 용어(등록 상태·영업 담당자 등)는 [BIZ.md §0](../rules/BIZ.md)에 있다.
- 모르는 값은 **미정**으로 둔다. 미정 항목은 사용자 결정 전에 코드·DB·API 이름으로 굳히지 않는다.
- AID 전환 조사와 계획: [AGENCY-AID-NAMING-ANALYSIS](../governance/AGENCY-AID-NAMING-ANALYSIS.md).
- 이 문서는 하네스 검사(rule-trace)를 받지 않는다. 고칠 때 링크와 근거 ID를 직접 확인한다.

## 1. 핵심 용어

| 한글명 | 영문명 | 약어 | 정의 | 사용 범위 | 금지 용어 | 근거 |
|---|---|---|---|---|---|---|
| 사업자 | Business | — (내부 키 = 사업자 키) | PayCore에 등록된 개인·법인 사업자. 여러 가맹점을 가질 수 있다 | MASTER 기준정보, 관리자 화면, 문서 전체 | 사업 주체, 회사, 법인(개인사업자 포함 뜻), 가맹점, 사업자 ID(화면) | BIZ.md §0, D-GOV-008 ⑨, BR-BIZ-001 |
| 가맹점 | Merchant | — | PG 서비스를 받는 가맹 단위. 소속 사업자는 바뀌지 않고, 여러 Site와 여러 MID를 가질 수 있다 | MASTER 기준정보, 관리자 화면, 결제·정산 문서 | 사업자(Business)와 혼용, 하위 가맹점·관련 가맹점(연결 가맹점 뜻) | BR-BIZ-001, BR-BIZ-060, BIZ.md §0 '연결 가맹점' |
| 가맹점 계정 | MerchantAccount | **MID** (`merchantAccountId`) | 계약 단위 결제 계정. 한 가맹점에만 속하고, TEST/LIVE는 계정이 아니라 Credential·요청의 축이다 | MASTER 발급, PAYMENT 주문 키(environment+MID+merchantOrderId), 정산 | MID를 사업자 키·카드사 가맹점번호·GID와 같은 뜻으로 쓰기 | D-MD-003, BR-BIZ-130·131·132 |
| 그룹(가맹점 그룹) | MerchantGroup | **GID** | 여러 사업자·MID를 묶는 그룹 식별자. 계약·수수료·정산·접근 권한을 자동 상속하지 않는다. **현재 모델 없음** | 문서(정산 정책·도메인 정의). 코드·DB 없음 | GID로 계약·수수료·정산 조건을 상속한다는 표현 | D-GOV-034 ⑤, BR-BIZ-115, BR-FIN-075, [DOMAIN-DEFINITION §5](../repository/DOMAIN-DEFINITION.md) |
| 사이트 | MerchantSite (Site) | — | 가맹점의 결제 채널(웹·앱). 채널 식별값은 소문자 정규형만 받는다 | MASTER 기준정보, 결제 허용 판정 | — | BR-BIZ-080, D-MD-009, DOMAIN-DEFINITION §5 |
| MID–Site 연결 | SiteAssignment | — | MID와 Site의 연결(역할 PRIMARY/ADDITIONAL, 기간, 상태). 기본 MID 1 : Site 1, 공유는 다섯 조건 충족 때만, 같은 가맹점 안에서만 | MASTER 기준정보, 결제 허용 판정 | Default MID와 PRIMARY를 같은 뜻으로 쓰기 | BR-BIZ-143·144, BR-BIZ-135, D-MD-007 |
| 계약 / 서비스 계약 | Contract / ContractServiceAgreement | CSA | 당사자(사업자)·Scope·Revision과 서비스별 권리. 'ServiceAgreement'·'Agreement'는 CSA의 줄임말 | MASTER 계약, 권리 Snapshot | 사업자 계약(새 가맹점 등록 자격)과 혼용 — BIZ.md §0 '사업자 계약' 참고 | D-MD-001, BR-BIZ-100 |
| **대리점** | **Agency** | **AID** (업무 식별자), 도메인 식별자 **AgencyId** | 사업자 정보의 단순 속성이 아닌 **독립 업무 도메인**. 상태 **CONFIRMED**(명칭). **현재 코드·DB·API 없음.** AID 값 형식·발급 규칙은 **미정** | 도메인 모델, Entity·VO, Application Service, Repository, DB 표·열, API URL·Request/Response, 프론트 타입·변수, 관리자 메뉴·화면, 검색 조건, 수수료·정산 정책, 시험, 샘플 데이터, 업무 정의서, ERD·아키텍처 문서 | **VID**, **Vendor**(대리점 뜻), VendorId·vendorId, VendorRepository·VendorService·VendorFeePolicy·VendorSettlement, `/vendors` — 각각 Agency·AgencyId·agencyId·AgencyRepository·AgencyService·AgencyFeePolicy·AgencySettlement·`/agencies`로 쓴다. 대리점 뜻의 **Agent**(예 baseline `AgentSettlement`)도 표준이 아니다 — Agency로 쓴다(아래 §2) | D-GOV-034 ①②③⑦ |
| 영업 유입 대리점 | 미정 | — | 사업자·계약을 영업으로 끌어온 대리점. 수수료 지급 대상 대리점과 **같은 정보로 다루지 않는다**. 관계 모델은 **미정** | 영업 정보·계약 접수 문서 | 수수료 지급 대상과 같은 칸·같은 관계로 쓰기 | D-GOV-034 ⑤, 지침 원문 GUIDE §5.9 |
| 수수료 지급 대상 대리점 | 미정 | — | 대리점 수수료를 실제로 받는 대리점. 복수 연결·상하위 관계·지급 대상·적용기간은 **별도 업무 정책(미정)** | 수수료·정산 정책 문서 | 영업 유입 대리점과 같은 뜻으로 쓰기 | D-GOV-034 ⑤⑥ |
| 영업대행사 | SalesAgency (가칭, [구현 관례]) — 접수 경로 값 `SALES_AGENCY` | — | 계약 접수 건의 접수 경로가 '영업대행사'일 때 고르는 MASTER 기준 목록(이름·사용/중지만, **수수료·정산 없음**). 기준 목록 표는 아직 없음(FLOW-4 예정). **대리점(Agency)과 같은 대상인지 미정** | 계약 접수(MERCHANT-FLOW-001), 관리자 화면 | 대리점 수수료·정산 대상이라는 뜻으로 쓰기(BR-BIZ-288은 수수료·정산 없음) | BR-BIZ-284·288, D-FLOW-003 ⑤, D-FLOW-004 ③, D-FLOW-005 ④ |

## 2. 같은 말·다른 뜻 (허용과 금지)

| 표기 | 뜻 | 판정 | 근거 |
|---|---|---|---|
| Vendor / vendor | 외부 공급업체, VAN사, 솔루션 공급업체 | **허용** — 대리점과 다른 개념이라 바꾸지 않는다 | D-GOV-034 ③ |
| vendor code (`vendorCode`) | DBMS 공급자(MySQL)의 오류 코드 | **허용** — 외부 공급업체 뜻. 현재 코드의 Vendor 사용은 모두 이 뜻이다 | D-GOV-034 ③, [분석 §2](../governance/AGENCY-AID-NAMING-ANALYSIS.md) |
| Vendor / VID | 대리점 | **금지** — Agency / AID | D-GOV-034 ①③ |
| Agent / AgentSettlement | 대리점 / 대리점 정산(baseline 아키텍처 원문) | **비표준** — 새 문서·코드는 Agency / AgencySettlement. baseline 원문은 고치지 않는다 | D-GOV-034 ⑦, 원문 §3 'VendorSettlement → AgencySettlement' |
| 외부 시스템의 VID | 외부 연동 상대가 쓰는 대리점 식별자 | 외부 연동 Adapter 경계에서만 AID로 매핑. 내부 Domain·Application에 VID 전파 금지 | D-GOV-034 ④ |
| 지침 원문의 VID | 사업자 관리 지침서(PC-BIZ-GUIDE-001)의 대리점 식별자 | 원문 유지, 대응표·안내 문서에서 AID로 읽는다 | D-GOV-034 ⑦, D-GOV-033 ② |

## 3. 미정 (지금 이름으로 굳히지 않음)

| 항목 | 상태 | 근거 |
|---|---|---|
| AID 값 형식·발급 주체·사람용 코드와 내부 키 분리 여부 | 미정 | D-GOV-034, [domains/README](../domains/README.md) §2 |
| 영업대행사(SalesAgency)와 대리점(Agency)의 관계 | 미정 | BR-BIZ-288, D-GOV-034 ⑤ |
| 영업 유입·수수료 지급 대상 대리점의 영문 타입 이름 | 미정 | D-GOV-034 ⑤ |
| 대리점 수수료·정산(AgencyFeePolicy·AgencySettlement)의 업무 규칙 | 미정 — 이름만 표준 | D-GOV-034 ③⑥ |
