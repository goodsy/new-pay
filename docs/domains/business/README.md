# 사업자(Business) — 도메인 안내

- **정본: [docs/rules/BIZ.md](../../rules/BIZ.md)**(사업자·가맹점 기준정보 업무 규칙 대장). 이 문서는 규칙 문장을 다시 쓰지 않는다. 규칙은 BR ID로 찾아 대장에서 읽는다.
- 관리 원칙: [docs/domains/README.md](../README.md)(D-GOV-033). 이 문서는 하네스 검사를 받지 않는다.
- 작성: 2026-11-30(DOC-DOMAIN-GUIDE-001). 대장 기준 BR-BIZ-001~455·469(S4 내보내기 행 438·456~468은 반영 대기).

## 1. 도메인 정의

- **사업자**: PayCore에 등록된 개인·법인 사업자다. 정식 정의와 피할 말은 대장 §0 용어 '사업자'.
- 소유: MASTER DB(`apps/master-api`). 관리자 화면·API는 `apps/internal-admin`이 MASTER를 호출한다.
- 다른 개념과의 관계:

| 개념 | 관계 | 대장 |
|---|---|---|
| 가맹점(Merchant) | 사업자 1 : 가맹점 N | BR-BIZ-001, BR-BIZ-060 |
| MID | 가맹점에 속한다 | BR-BIZ-131, §6 |
| Site | 가맹점에 속하고 MID와 연결된다 | §4, §6 |
| 사업자 계약 | 사업자 아래 계약 기록. 계약 접수 건(영업 진행 기록)과 구분한다 | BR-BIZ-313, §12, §13 |
| 가맹점 계약·CSA | 가맹점 단위 계약·서비스 계약 | §5 |

- 상태 축: 생명주기와 등록 상태 — BR-BIZ-007, §0 용어 '등록 상태'·'생명주기'.

## 2. 주요 업무 흐름

| 흐름 | 요약 | 대장 | 명세 |
|---|---|---|---|
| 등록 1단계 — 등록 여부 확인 | 번호를 먼저 넣어 등록 여부를 본다(번호 정규화·검증번호 사전 검사 단계) | §17(BR-BIZ-427~431·439~443·455), BR-BIZ-037 | [BIZ-GUIDE-ALIGN-001](../../repository/BIZ-GUIDE-ALIGN-001-BUSINESS-GUIDE-ALIGNMENT.md) §3, [MERCHANT-IA-001](../../repository/MERCHANT-IA-001-SCREEN-ITEMS.md) §4.2a |
| 중복 확인 | 이미 있는 사업자 안내와 그 사업자로 가맹점 등록 이동 | BR-BIZ-003, BR-BIZ-044, BR-BIZ-436, BR-BIZ-450·451 | [BUSINESS-PROFILE-001](../../repository/BUSINESS-PROFILE-001-BUSINESS-PROFILE.md) §6.7, BIZ-GUIDE-ALIGN-001 §5.3 |
| 등록 2단계 — 입력·임시저장·등록 완료 | 기본정보 입력, 임시저장, 등록 완료 | §1(BR-BIZ-008~014), §16(담당자), BR-BIZ-434·435·437 | BUSINESS-PROFILE-001 §4, BIZ-GUIDE-ALIGN-001 §5 |
| 정보 수정·중요정보 변경 승인 | 일반정보 수정과 중요정보 변경 승인 경로 | BR-BIZ-016·310, §14(BR-BIZ-373~400) | [BIZ-CRIT-APPROVAL-001](../../repository/BIZ-CRIT-APPROVAL-001-BUSINESS-CRITICAL-CHANGE-APPROVAL.md) |
| 계약 접수 → 사업자 계약 효력 | 계약 접수 건 진행, 계약 완료, 사업자 계약 | §12(BR-BIZ-270~308), §13(BR-BIZ-313~347) | [MERCHANT-FLOW-001](../../repository/MERCHANT-FLOW-001-BUSINESS-CONTRACT-FLOW.md), [GOV-MER-ELIG-001](../../governance/GOV-MER-ELIG-001-MERCHANT-REGISTRATION-ELIGIBILITY.md) |
| 가맹점 등록 관문 | 새 가맹점 등록 자격 판정 | BR-BIZ-022, BR-BIZ-320·321, §13 | [MERCHANT-OPS-002](../../repository/MERCHANT-OPS-002-MERCHANT-ONBOARDING.md), MERCHANT-FLOW-001 |
| 목록·검색·정렬 | 목록 표시·조회 감사, 정렬·검색 조건 | §2, §15(BR-BIZ-401·402·406·408~413), §18(BR-BIZ-432·433·444~449) | [ADMIN-BIZ-UI-FB-001](../../repository/ADMIN-BIZ-UI-FB-001-B3-B4-LIST-PII-AND-CONTACTS.md) B3, BIZ-GUIDE-ALIGN-001 §4 |
| 영업 담당자 검색(APPROVER 포함) | APPROVER의 영업 담당자 검색 조건(D-GOV-032) | BR-BIZ-448·469 (§18) | BIZ-GUIDE-ALIGN-001 S3-3 |
| 목록 마스킹 엑셀 내보내기 | 마스킹 엑셀 내려받기(D-GOV-030 ⑦·D-GOV-031) | BR-BIZ-438·456~468(대장 반영 대기) | BIZ-GUIDE-ALIGN-001 §6(S4) |
| 개인정보 표시·조회 감사 | 번호·대표자 표시, 상세 열람 감사, 로그·이력 마스킹 | §2(BR-BIZ-030~049), §11 | [PII-MASKING-POLICY](../../repository/PII-MASKING-POLICY.md), [BRN-UNMASK-001](../../repository/BRN-UNMASK-001-BRN-DISPLAY.md) |

## 3. 관련 정책(대장 절)

| 대장 절 | 다루는 것 |
|---|---|
| §0 용어 | 사업자 정식 용어와 피할 말 |
| §1 | 기본정보·상태 |
| §2 | 사업자등록번호·개인정보 노출·조회 감사 |
| §10 | 관리 명령 권한·2인 승인·근거 |
| §11 | 사람용 식별자·내부 키 노출 |
| §12 | 사업자 계약 접수(KYC 수집 범위 결정 포함) |
| §13 | 사업자 계약·새 가맹점 등록 자격 |
| §14 | 중요정보 변경 승인 |
| §15 | 목록 대표자 원문·목록 조회 감사 |
| §16 | 사업자 담당자·등록 담당자·영업 담당자 |
| §17 | 번호 정규화·검증번호 |
| §18 | 목록 정렬·검색 조건, 등록 화면 보완 |
| 지침 대응표 | 사용자 지침서 `GUIDE BIZ-POL-nnn` → BR-BIZ |
| 진단 | 대체 사슬, 충돌, 시험 없는 확정 규칙, 코드 차이, 미결 |

결정 원문은 [DECISIONS](../../DECISIONS.md)(D-BIZ·D-FLOW·D-GOV 계열).

## 4. 기능 명세

| 명세 | 다루는 것 |
|---|---|
| [MASTER-DOMAIN-001](../../repository/MASTER-DOMAIN-001-MASTER-DOMAIN.md) §2.2 | Entity별 명세 중 Business |
| [BUSINESS-PROFILE-001](../../repository/BUSINESS-PROFILE-001-BUSINESS-PROFILE.md) | 기본정보 등록·조회·수정, 상태, DB, MASTER API |
| [MERCHANT-BIZ-LOOKUP-001](../../repository/MERCHANT-BIZ-LOOKUP-001-BUSINESS-LOOKUP.md) | 사업자등록번호 정확 일치 조회 |
| [BRN-UNMASK-001](../../repository/BRN-UNMASK-001-BRN-DISPLAY.md) | 관리자 화면 번호 원문 표시 |
| [PII-MASKING-POLICY](../../repository/PII-MASKING-POLICY.md) | 개인정보·민감정보 마스킹 |
| [BIZ-CRIT-APPROVAL-001](../../repository/BIZ-CRIT-APPROVAL-001-BUSINESS-CRITICAL-CHANGE-APPROVAL.md) | 중요정보 변경 2인 승인 |
| [ADMIN-BIZ-UI-FB-001](../../repository/ADMIN-BIZ-UI-FB-001-B3-B4-LIST-PII-AND-CONTACTS.md) | 목록 대표자 원문·목록 감사(B3), 담당자 구조(B4) |
| [BIZ-GUIDE-ALIGN-001](../../repository/BIZ-GUIDE-ALIGN-001-BUSINESS-GUIDE-ALIGNMENT.md) | 지침서 대조 반영 — 정규화·검증번호(S1), 정렬·검색(S2), 등록 화면(S3), 마스킹 엑셀(S4) |
| [MERCHANT-FLOW-001](../../repository/MERCHANT-FLOW-001-BUSINESS-CONTRACT-FLOW.md) | 사업자·계약 접수·사업자 계약·가맹점 등록 흐름 |
| [MERCHANT-OPS-001](../../repository/MERCHANT-OPS-001-MERCHANT-READ.md) | 가맹점 조회(read-only) |
| [MERCHANT-OPS-002](../../repository/MERCHANT-OPS-002-MERCHANT-ONBOARDING.md) | 가맹점 등록·개통 명령 |
| [DEMO-SEED-001](../../repository/DEMO-SEED-001-DEMO-MERCHANT-SEED.md) | Demo 사업자·가맹점 시드 |
| [DOMAIN-DEFINITION](../../repository/DOMAIN-DEFINITION.md) | 전체 도메인 색인(정의 정본은 대장 §0) |

## 5. 화면

- 화면 항목 정본: [MERCHANT-IA-001](../../repository/MERCHANT-IA-001-SCREEN-ITEMS.md) — §3.9 사업자 목록, §3.10 사업자 상세, §4.1·§4.2 목표 구조, §4.2a 등록 1단계.
- 지침서의 화면 ID(IMS-BIZ-nnn)는 쓰지 않는다(D-GOV-033 — [분석안](../../governance/GUIDE-DOC-STRUCTURE-ANALYSIS.md) §4).

## 6. 기준 원문(baseline)

| 문서 | 상태 |
|---|---|
| [PC-BIZ-POL-001 업무정의·정책서 v1.1](../../baseline/PayCore-사업자관리-업무정의-정책서-v1.1.md) | 개발 기준. [확정] 항목만 확정 |
| [PC-BIZ-DEV-001 개발 지침서 v1.1](../../baseline/PayCore-사업자관리-개발지침서-v1.1.md) | 개발 기준 |
| [PC-BIZ-GUIDE-001 개선 지침서 v1.0](../../baseline/PayCore-사업자관리-개선지침서-v1.0.md) | 참고 자료. 채택 범위 D-GOV-030~033 |

원문과 현행이 다른 곳: [BASELINE-INDEX](../../BASELINE-INDEX.md) 'baseline 대체 표' BI-BIZ-1~17.

## 7. 해설·진단

- 해설: [가맹점 온보딩 문서](../../merchant-onboarding/README.md) — [업무 흐름](../../merchant-onboarding/01-business-flow.md), [서비스 흐름](../../merchant-onboarding/02-service-flow.md), [시스템 구성](../../merchant-onboarding/03-system-composition.md), [MASTER DB](../../merchant-onboarding/db/master.md). 해설이 대장·명세와 다르면 대장·명세가 우선한다.
- 진단: [GOV-BIZ-001](../../governance/GOV-BIZ-001-BUSINESS-CRUD-CONSISTENCY.md)(등록·조회·수정 정합성), [GOV-MER-ELIG-001](../../governance/GOV-MER-ELIG-001-MERCHANT-REGISTRATION-ELIGIBILITY.md)(가맹점 등록 자격), [SITE-CHANNEL-POL-001](../../governance/SITE-CHANNEL-POL-001-SITE-REVIEW-CHANNEL.md)(Site 채널 — 사업자 홈페이지와 구분), [GUIDE-DOC-STRUCTURE-ANALYSIS](../../governance/GUIDE-DOC-STRUCTURE-ANALYSIS.md)(지침서 문서 체계).

## 8. 미구현·후속

아래는 **규칙이 아니다**. 아직 만들지 않은 기능이다. 작업이 시작되면 그 명세와 대장 행이 생긴다.

| 항목 | 상태 | 근거·대기 |
|---|---|---|
| 정산계좌(사업자 기본계좌·MID 적용 계좌) | 미구현 | GUIDE BIZ-POL-010·011, 작업 카드 MASTER-PAYOUT-ACCOUNT-001(BACKLOG), 참고 BR-FIN-105 |
| KYC 수집·고객확인 심사 | 미구현 | 수집 범위 결정은 대장 §12(BR-BIZ-294·296·297)에 있으나 기능 없음. 보관·파기는 KYC-RETENTION-001 |
| 증빙서류 | 미구현 | GUIDE §5.11. 결정 없음 |
| 사업자 운영 상태(계속·휴업·폐업) | 미구현 | GUIDE §5.6·§6.2. 결정 없음 |
| GID(가맹점 그룹)·대리점(Agency, AID) | 미구현 | GUIDE §3.2·§4.1. 지침 원문 VID → AID로 재정의(D-GOV-034). 대리점 도메인과 AID 식별자 형식은 미구현·미정 |
| 사업자 유형 '기타' | 후속 | D-GOV-030 ⑪, POL TBD-10 — BI-BIZ-17 |
| 휴·폐업·진위 확인 외부 연동 | 미구현 | 진위확인 상태 축만 있음(BR-BIZ-013). 외부 연동은 LIVE 전 조건(BR-BIZ-383) |
| 사업자 목록 마스킹 엑셀(S4) | 설계 완료·구현 중 — 배포 대기 | 파일에 담긴 사업자 키 기록 방식 사용자 답 대기(Q-GUIDE-18). 행 BR-BIZ-438·456~468 대장 반영 대기 |
