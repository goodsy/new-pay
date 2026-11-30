# BIZ — 사업자·가맹점 기준정보 업무 규칙 대장 (초안 rev 0.1)

- 작성: 2026-11-25, RULE-GOV-001 2단계 추출(문서만 — 코드·DECISIONS·questions·명세 변경 없음). 사용자 확인 전 초안이며, `확정` 표시는 "근거 결정이 사용자 답(또는 baseline 확정 문서)"이라는 뜻이다.
- 형식: `docs/rules/README.md`. 원천: `docs/DECISIONS.md`(D-MD·MS·MS2·MOPS·MCODE·BIZ·BIZLOOKUP·FLOW·ADMIN-UI 업무 의미 부분·PII-001), `harness/questions.json`, baseline(도메인구조-Seed-MID-Site 확정본 = "구조", 초기-확정사항 = "초기", 사업자관리 정책서 PC-BIZ-POL-001 = "POL", 개발지침서 PC-BIZ-DEV-001 = "DEV"), 명세, `apps/master-api`·`apps/internal-admin`·`apps/payment-api` 시험.
- 검증 열: `시험파일::시험 요약`. 파일 위치는 각 앱 `src/test`(화면 시험은 `apps/internal-admin/frontend/src`). (M)=master-api, (A)=internal-admin, (P)=payment-api, (F)=frontend. 같은 이름 파일이 두 앱에 있으면 표시.
- 번호(BIZ-CRIT-APPROVAL-001 S5 반영, 2026-11-29): 최대 사용 BR-BIZ-400(373~400 = BIZ-CRIT-APPROVAL-001 §14). **348~372는 SITE-CHANNEL-POL-001 예약**(대장 미반영 — 다른 작업이 쓰지 않음). ADMIN-BIZ-UI-FB-001 B3 반영(2026-11-29): BR-BIZ-401·402·406·408~413(§15). **401~426은 ADMIN-BIZ-UI-FB-001 B3·B4 명세 몫 — B4 반영(2026-11-29): BR-BIZ-403~405·407·414~426(§16).** **427~455는 BIZ-GUIDE-ALIGN-001 명세 몫 — S1 반영(2026-11-30): BR-BIZ-427~431·439~443·455(§17), S2·S3 반영(2026-11-30): BR-BIZ-432~437·444~454(§18), S4-5 반영(2026-11-30): BR-BIZ-438(§19).** **456~468 = BIZ-GUIDE-ALIGN-001 S4 — S4-5 반영(2026-11-30, §19).** BR-BIZ-469 = BIZ-GUIDE-ALIGN-001 S3-3(D-GOV-032, §18 — S4 예약 456~468이 모두 차 있어 그 뒤 번호). **470~509는 BIZ-KYC-CONTACT-001 명세 몫(§12 — rev 0.3 사용 470~504) — S2 반영(2026-11-30): BR-BIZ-470~474·490~492·502·503(§20).** **다음 사용 ID(다른 작업): BR-BIZ-510.**
- 결제 허용 판정(§9)은 PAYMENT가 판정하지만 입력 조건이 D-MD/D-MS 결정이라 여기에 둔다. PAY 대장과 중복 정리는 진단 (b)-7 참고.

## 0. 용어 (사업자)

사업자 기능의 정식 용어. 형식 `**용어**: 정의. _Avoid_: 피할 말` — 정의에 구현 세부는 넣지 않는다. 근거는 결정 ID. 화면 문구가 아직 이 용어와 다른 곳은 GOV-BIZ-001·SKILL-PILOT-001 후속 구현 대상이다.

- **사업자**: PayCore에 등록된 개인·법인 사업자. 여러 가맹점을 가질 수 있다. _Avoid_: 사업 주체, 회사, 법인(개인사업자 포함), 가맹점. — D-GOV-008 ⑨
- **사업자등록번호**: 국세청이 부여한 숫자 10자리 번호. `000-00-00000` 모양은 관리자 화면 표시일 뿐이다(유일·불변·식별자 미사용은 BR-BIZ-003·004·034). 검증번호(체크섬)가 맞는 번호만 새로 받는다 — 진위확인이 아니다(BR-BIZ-429). _Avoid_: 사업자번호, 등록번호, 사업자 ID. — D-MD-008, D-BIZ-005·007, D-PII-001, D-GOV-030 ⑩
- **사업자 키**: 시스템 내부 식별자(화면 노출 규칙은 BR-BIZ-034). _Avoid_: 사업자 ID(화면). — D-ADMIN-UI-004 ③
- **상호**: 사업자등록증에 적힌 사업자 이름. _Avoid_: 사업자명, 회사명, 가맹점 이름. — D-BIZ-002
- **사업체 구분**: 개인사업자인지 법인사업자인지. _Avoid_: 사업자 유형, 업태. — D-BIZ-002
- **업태·종목**: 사업자등록증의 업종 표시(각 여러 개). _Avoid_: 사업체 구분, 업종분류(계약 접수 리스크 표시 항목). — D-FLOW-003 ⑥
- **대표자 유형**: 대표자가 단독·공동·각자 중 어느 방식인지. _Avoid_: 대표자 구분. — D-GOV-008 ⑧ (조합 규칙은 BR-BIZ-309)
- **사업자 담당자**: 사업자 측에서 PayCore와 연락하는 사람. 사업자마다 1명이다(옛 용어 '등록 담당자'·'기본 등록 담당자' — 뜻이 바뀌었다, BR-BIZ-403·414). _Avoid_: 등록 담당자(옛 뜻), 기본 등록 담당자, 담당자(단독), 연락처. — D-GOV-028 ②(D-GOV-008 ④ 대체)
- **등록 담당자**: 그 사업자를 등록(처음 저장)한 PayCore 내부 운영자. 자동으로 정해지고 바뀌지 않는다(BR-BIZ-404·417). _Avoid_: 사업자 측 담당자(옛 뜻), 작성자, 담당자(단독). — D-GOV-028 ②
- **영업 담당자**: 그 사업자를 맡은 PayCore 내부 운영자 1명(활성 운영자 중 선택). 새 등록 완료부터 필수다(BR-BIZ-405·407). _Avoid_: 계약 담당자, 담당자(단독), 등록 담당자. — D-GOV-028 ②, D-GOV-029 ②
- **계약 담당자**: 계약 접수 건을 맡은 PayCore 내부 관리자. _Avoid_: 담당자(단독), 등록 담당자, 영업 담당자. — D-FLOW-003 ⑤, D-FLOW-004 ③
- **등록 상태**: 기본정보 입력이 어디까지 끝났는지의 축 — 임시저장 / 등록 완료 / 사용중지. 생명주기와 별개다. _Avoid_: 상태(단독), 활성/비활성. — D-BIZ-001
- **임시저장**: 필수 기본정보를 다 채우기 전 저장해 둔 등록 상태(최소 입력 BR-BIZ-009, 가맹점 등록 관문 BR-BIZ-022). _Avoid_: 초안, 미등록. — D-BIZ-001·002
- **등록 완료**: 필수 기본정보를 갖춘 등록 상태. 진위확인·AML/KYB·계약 승인이 아니다. _Avoid_: 승인, 검증 완료, 계약 완료. — D-BIZ-001
- **사용중지**: 사업자를 내부 관리상 멈춘 등록 상태(대상 범위는 생명주기 작업 때 결정 — SKILL-PILOT-001 QT-10). 결제·정산 정지가 아니다. _Avoid_: 비활성, 비활성화, 정지. — D-GOV-008 ① (수정 거절 규칙은 BR-BIZ-311)
- **생명주기**: 사업자가 존속하는지의 축 — 사용 중 / 종료. _Avoid_: 등록 상태, 활성/비활성. — D-MD-006, D-BIZ-001
- **종료**: 생명주기가 끝난 사업자. 사용중지와 다른 축이다(비가역 규칙은 BR-BIZ-007). _Avoid_: 비활성, '활성 상태가 아닌', 해지. — D-GOV-008 ①
- **사업자 등록**: 새 사업자를 처음 저장하는 일(임시저장 포함). 등록 완료와 다르다. _Avoid_: 생성, 등록 완료. — D-GOV-008 ②
- **최초 저장일**: 사업자를 처음 저장한 날. 등록 완료한 날이 아니다. _Avoid_: 등록일, 등록 완료일. — D-GOV-008 ②
- **등록 여부 확인**: 사업자등록번호가 PayCore에 이미 있는지 보는 내부 조회(등록 1단계). 목록·가맹점 쪽 같은 조회는 **번호 조회**라 한다. 외부 진위확인이 아니다. _Avoid_: 번호 확인, 중복확인, 번호 검색. — D-GOV-008 ③, D-ADMIN-UI-011 ①
- **진위확인**: 외부 기관에서 사업자등록번호의 실재·영업상태를 확인한 결과. (현재 상태·실패 처리 규칙은 BR-BIZ-013). _Avoid_: 등록 여부 확인, 등록 완료. — BR-BIZ-013
- **중요정보**: 바꿀 때 사유와 변경 전후 이력이 반드시 남는 정보. 범위는 BR-BIZ-016, 첫 입력 예외는 BR-BIZ-310. _Avoid_: 민감정보, 개인정보. — BR-BIZ-016, D-GOV-008 ⑦
- **사유 및 비고**: 한 번 저장할 때 함께 적는 공통 칸 하나. 필수 여부·입력 검사는 BR-BIZ-304·305. _Avoid_: 변경 사유, 메모. — D-FLOW-006
- **변경 이력**: 언제 누가 무엇을 바꿨는지의 기록(개인정보는 가린 값). _Avoid_: 감사 기록(열람·조회·명령 시도를 남기는 별도 기록). — BR-BIZ-040·043, D-PII-001
- **연결 가맹점**: 그 사업자에 속한 가맹점. 화면별 개수 기준은 BR-BIZ-312. _Avoid_: 하위 가맹점, 관련 가맹점. — D-GOV-008 ⑤
- **계약 완료**: 접수 건에서 계약서 수령까지 끝났다는 영업 기록. 이때 사업자 계약을 만들거나 새 버전을 더한다(BR-BIZ-314·324). 결제 허용 근거가 아니다(결제 허용은 가맹점 계약 승인). _Avoid_: 계약 승인, 승인. — D-FLOW-001, D-GOV-008 ⑥, D-GOV-013 ①
- **계약 해지**: 사업자 계약을 끝내는 기록(종결, 되돌리지 못함 — 효과 규칙은 BR-BIZ-321). 접수 건의 전이가 아니다(BR-BIZ-338). _Avoid_: 사업자 종료, 계약 철회(가맹점 계약), 접수 해지. — D-GOV-018 ②ⓑ
- **사업자 계약**: 새 가맹점 등록 자격을 정하는 사업자 단위 계약(BR-BIZ-313). 결제 허용 근거가 아니다. _Avoid_: 계약(단독), 가맹점 계약, 기본 계약. — D-GOV-013 ①
- **계약 버전**: 사업자 계약의 범위·기간 한 판. 효력 시작 시점부터 적용된다(BR-BIZ-316). _Avoid_: Revision(가맹점 계약 용어). — D-GOV-014 ①, D-GOV-018 ①
- **변경 접수**: 사업자 계약이 있을 때(효력 전·유효·정지) 만드는 접수 건(BR-BIZ-325). 반려되어도 기존 계약은 유효하다(BR-BIZ-319). _Avoid_: 재접수. — D-GOV-014 ①, D-GOV-018 ①ⓔ
- **정지·만료(사업자 계약)**: 새 가맹점 등록만 막는 사업자 계약 상태(BR-BIZ-321). 가맹점 결제 정지가 아니다. _Avoid_: 사용중지(사업자 등록 상태), 비활성. — D-GOV-013 ②, D-GOV-018 ①ⓑ

## 1. 사업자(Business) 기본정보·상태

| ID | 규칙 | 상태 | 출처 | 근거 | 적용 명세 | 검증 |
|---|---|---|---|---|---|---|
| BR-BIZ-001 | 하나의 Business는 여러 Merchant를 가질 수 있고, 같은 사업자의 모든 브랜드를 한 Merchant로 강제하지 않는다 | 확정 | 기준 | 초기 §가맹점·계약·MID | docs/repository/MASTER-DOMAIN-001-MASTER-DOMAIN.md §2.2 Business | MerchantOperationsApiSpec(M)::B1 등록 단계별 SUCCEEDED(같은 사업자에 가맹점 추가) — 직접 단언 없음 |
| BR-BIZ-002 | 사업자등록번호는 ASCII 숫자 10자리만 받고 하이픈·전각 등 다른 표기는 정규화 없이 거절한다 [부분 대체: ADMIN 입구는 BR-BIZ-427·439(D-GOV-030 ⑨) — MASTER 경계의 '정규화 없이 거절'은 유지] | 확정 | 사용자 | D-MD-008, POL §5, D-GOV-030 ⑨ | MASTER-DOMAIN-001 §2.2, BUSINESS-PROFILE-001 §4.2, BIZ-GUIDE-ALIGN-001 §3.1 | MasterValuesSpec(M)::10자리 숫자만, 하이픈·전각 거절; BusinessRegistrationNumberChecksumSpec(M)::새 입력 판정 형식 먼저(하이픈 FORMAT); RegistrationNumberInputSpec(A)::T1-05 하이픈·공백·탭만 제거, 그 밖 표기 형식 오류 |
| BR-BIZ-003 | 사업자등록번호당 Business는 하나이며(UNIQUE), 동시 요청에서도 DB 제약으로 하나만 커밋되고 나머지는 중복 거절(기존 Business 참조)이 된다 | 확정 | 사용자 | D-MD-008, POL POL-001, DEV §6 | BUSINESS-PROFILE-001 §5, §6.7 | BusinessProfileConcurrencySpec(M)::n 연결 중 1건 SUCCEEDED 나머지 DUPLICATE; MerchantOperationsConcurrencySpec(M)::같은 번호 다른 키 1건만 |
| BR-BIZ-004 | 사업자등록번호는 저장 후 변경할 수 없다(DRAFT 오입력 포함, 정정·해제 정책은 TBD-04·05 결정 전까지 기능 없음) | 확정 | 사용자 | D-BIZ-005, POL POL-004·TBD-04, D-GOV-016 ③ | BUSINESS-PROFILE-001 §3.3, §4.5 | BusinessHttpSpec(A)::수정 본문의 registrationNumber는 400 |
| BR-BIZ-005 | Business 식별자와 사업자등록번호를 같은 것으로 취급하지 않으며, 1차는 Business 1건에 등록정보 1건만 만든다 | 확정 | 기준 | POL §1-3·§3 | BUSINESS-PROFILE-001 §3.3 TBD-03 | BusinessSchemaSpec(M)::registration 표 사업자당 1행 |
| BR-BIZ-006 | 법인등록번호 일치만으로 사업자를 자동 연결·병합하지 않는다(본점·지점 판정은 후속) | 확정 | 기준 | POL §1-4, TBD-01 | BUSINESS-PROFILE-001 §3.3 | 없음 |
| BR-BIZ-007 | 사업자 생명주기(ACTIVE/TERMINATED, 종료 비가역)와 등록 상태(DRAFT/REGISTERED/INACTIVE)는 별도 축이다 | 확정 | 사용자 | D-BIZ-001, D-MD-006 | BUSINESS-PROFILE-001 §4.4 | BusinessProfileChangeSpec(M)::생성 시 두 상태 축·version 0 |
| BR-BIZ-008 | REGISTERED는 내부 기본정보 등록 완료일 뿐 진위확인·AML/KYB·계약 승인이 아니다 | 확정 | 사용자 | D-BIZ-001, POL §4 | BUSINESS-PROFILE-001 §3.3 TBD-02 | 없음(화면 문구 시험만 — 업무 단언 아님) |
| BR-BIZ-009 | DRAFT 최초 생성의 최소 입력은 사업체 구분(개인/법인)·사업자등록번호·상호이고, 그 밖 항목은 선택이되 입력된 값의 형식은 검사한다 | 확정 | 사용자 | D-BIZ-002, POL §4·§5 | BUSINESS-PROFILE-001 §4.3 | BusinessProfileRulesSpec(M)::TC-04 DRAFT 최소 3항목, 빠지면 REQUIRED; BusinessProfileRequestParserSpec(M)::T1-03 DRAFT·REGISTERED 생성 체크섬 불일치 FORMAT; BusinessProfileServiceSpec(A)::T1-07 DRAFT 생성도 같은 검사 |
| BR-BIZ-010 | REGISTERED는 POL §5 필수 항목(구분·상호·번호·개업일·업태·종목 각 1개 이상·사업장 주소·현재 대표자 1명 이상·주 담당자 1명 이상(유효 전화·이메일 — BR-BIZ-472, BIZ-KYC-CONTACT-001 S2가 옛 '사업체 연락처'·'사업자 담당자 1명(BR-BIZ-403·414)' 대체 — 사업체 전화·이메일은 선택 BR-BIZ-473), 새 등록 완료는 영업 담당자(BR-BIZ-407))을 모두 충족해야 하며, REGISTERED 수정도 필수값을 지우면 거절한다(마지막 주 담당자 역할 제거 = PRIMARY_CONTACT_REQUIRED) | 확정 | 기준 | POL §5·POL-003, DEV §4, D-GOV-040 ①⑧ | BUSINESS-PROFILE-001 §4.3·§4.4, BIZ-KYC-CONTACT-001 §7 | BusinessProfileRulesSpec(M)::TC-05·TC-09·TC-11 필수 누락·T2-01 주 담당자 0명 PRIMARY_CONTACT_REQUIRED·사업체 전화 없음 통과; BusinessProfileApiSpec(M)::REGISTERED 수정에서 주 담당자 제거 400 PRIMARY_CONTACT_REQUIRED |
| BR-BIZ-011 | 법인 사업자는 REGISTERED에 법인등록번호(13자리 숫자)가 필수다 | 확정 | 기준 | POL §5, §9-1 | BUSINESS-PROFILE-001 §4.2·§4.3 | BusinessProfileRulesSpec(M)::TC-03 법인 REGISTERED 법인등록번호 필요 |
| BR-BIZ-012 | 1차 사업자 대상은 국내 개인·법인사업자이며 등록국가는 KR만 허용한다 | 확정 | 기준 | POL §1-6, §5, TBD-10 | BUSINESS-PROFILE-001 §3.3 | BusinessProfileRulesSpec(M)::country KR only |
| BR-BIZ-013 | 진위확인 결과는 등록 상태와 별도 속성이며, 연동 전에는 NOT_CHECKED만 가능하고 외부기관 통신 실패를 검증 성공으로 보지 않는다 | 확정 | 기준 | POL POL-002·POL-005, TBD-06 | BUSINESS-PROFILE-001 §3.3 | BusinessProfileChangeSpec(M)::TC-21 NOT_CHECKED only; BusinessSchemaSpec(M)::NOT_CHECKED 외 3819 |
| BR-BIZ-014 | 상태 전이는 생성→DRAFT/REGISTERED, DRAFT→DRAFT, DRAFT→REGISTERED, REGISTERED→REGISTERED만 허용하고, 등록 완료는 DRAFT에서만 된다(REGISTERED 재요청은 BUSINESS_NOT_DRAFT) | 확정 | 기준 | DEV §4, POL §4 | BUSINESS-PROFILE-001 §4.4 | BusinessProfileChangeSpec(M)::M-1 REGISTERED는 다시 완료 불가; BusinessProfileApiSpec(M)::다른 키 BUSINESS_NOT_DRAFT |
| BR-BIZ-015 | INACTIVE 전이·재활성화는 정책(TBD-08) 결정 전까지 만들지 않으며, INACTIVE가 생겨도 결제·정산 정지로 연결하지 않는다 | 확정 | 기준 | POL §4·POL-006, DEV §4, TBD-08 | BUSINESS-PROFILE-001 §3.3·§4.4 | 없음 |
| BR-BIZ-016 | 상호·대표자·개업일·법인등록번호 등 중요정보 변경에는 사유가 필수이고 변경 전후 이력을 남긴다(일반정보 변경은 사유 선택, 첫 입력 예외는 BR-BIZ-310) | 확정 | 기준 | POL POL-004 | BUSINESS-PROFILE-001 §4.5 | BusinessProfileServiceSpec(M)::TC-12 일반 변경 사유 없이 성공, TC-13 중요 변경 사유 없으면 거절 — **TC-13 변경(BIZ-CRIT-APPROVAL-001 §7.1)**: 등록 완료 사업자의 상호 변경·대표자 추가는 사유 없이도 `BUSINESS_CRITICAL_CHANGE_APPROVAL_REQUIRED`(1인 경로 거절, 이력 1·version 불변), 사유·마스킹 대표자 기록은 BusinessCriticalChangeServiceSpec(M)::moved TC-13 근거 실행 이력 |
| BR-BIZ-017 | 사업체 구분 변경과 REGISTERED 사업자의 대표자 추가만 하는 변경도 중요정보 변경으로 본다 | 확정 | 사용자 | BUSINESS-PROFILE-001 C-12·M-2(Coordinator·리뷰), D-GOV-010 ① | BUSINESS-PROFILE-001 §4.5, BIZ-CRIT-APPROVAL-001 §9.3(기존 값 구분 변경의 처리는 BR-BIZ-374·384·385) | BusinessProfileChangeSpec(M)::TC-13 구분 변경 중요, M-2 대표자 추가만도 중요 |
| BR-BIZ-018 | 중요정보 변경은 2인 승인·재검증 없이 OPERATOR 1인 + 사유 + 전후 이력으로 처리한다(TBD-07 결정 전 기본값) | 대체됨→BR-BIZ-373, BR-BIZ-374, BR-BIZ-375 | 적용 | POL TBD-07, BUSINESS-PROFILE-001 §3.3 → D-GOV-016 ③, D-GOV-025 ④, D-GOV-026 ① | — | — |
| BR-BIZ-019 | 사업자 수정은 version 비교로 동시 수정 덮어쓰기를 거절한다(BUSINESS_VERSION_CONFLICT) | 확정 | 기준 | POL POL-004, DEV §8 | BUSINESS-PROFILE-001 §4.5 | BusinessProfileConcurrencySpec(M)::1건 성공 1건 VERSION_CONFLICT; BusinessProfileChangeSpec(M)::version 불일치 거절 |
| BR-BIZ-020 | 등록 완료 사업자는 물리 삭제하지 않는다 | 확정 | 기준 | POL POL-006 | BUSINESS-PROFILE-001 §5.4 | BusinessSchemaSpec(M)::BIZ-1-6 runtime 계정 DELETE 불가 |
| BR-BIZ-021 | 사업자 등록·수정은 계약·Merchant·MID·권리·정산 데이터를 만들거나 바꾸지 않는다 | 확정 | 기준 | POL §1-2·§9-7 | BUSINESS-PROFILE-001 §10 | BusinessProfileServiceSpec(M)::BIZ-1-14 TC-19 merchant·contract·MID·entitlement 불변 |
| BR-BIZ-022 | 새 가맹점 등록은 REGISTERED 사업자만 허용하고(DRAFT는 BUSINESS_NOT_REGISTERED), 이미 있는 가맹점·계약·MID의 후속 명령은 등록 상태의 영향을 받지 않는다 | 확정 | 사용자 | D-BIZ-001 | BUSINESS-PROFILE-001 §4.4·§6.7 | MerchantRegistrationGateSpec(M)::DRAFT 거절; MerchantRegistrationGateUseCaseSpec(M)::기존 가맹점 후속 명령 성공; MerchantRegistrationGateApiSpec(M)::DRAFT REJECTED |
| BR-BIZ-023 | 사업자 상호(개인 이름 포함 가능)는 마스킹하지 않는다 | 미결(Q-PII-7) | — | PII-MASKING-POLICY §7.3·§8 | BUSINESS-PROFILE-001 L-3 | 없음 |
| BR-BIZ-024 | 사업자 개인정보(종료 행·이력·감사·백업)의 보관·파기 기간은 결정 전까지 파기 기능 없이 보관한다 | 미결(Q-PII-5) | — | POL POL-006, D-FLOW-002 ④ | BUSINESS-PROFILE-001 §3.3 | 없음 |
| BR-BIZ-309 | 대표자 유형 '단독'은 현재 대표자가 1명일 때만 쓰고, 공동·각자는 한 사업자 안에서 섞일 수 있다 | 확정 | 사용자 | D-GOV-008 ⑧(대장 행 추가 후 D-GOV-005 ④ 일괄 확인에서 현행 유지 확인 예정), BUSINESS-PROFILE-001 §4.3 C-22, D-GOV-010 ① | BUSINESS-PROFILE-001 §4.3 | BusinessProfileRulesSpec(M)::SOLE means exactly one representative; JOINT/EACH mixes are allowed (C-22) |
| BR-BIZ-310 | 개업일·법인등록번호를 처음 입력하는 저장은 일반정보 변경으로 보아 사유를 요구하지 않는다(이미 값이 있을 때 바꾸면 중요정보) | 확정 | 사용자 | D-GOV-008 ⑦(대장 행 추가 후 D-GOV-005 ④ 일괄 확인에서 현행 유지 확인 예정), BUSINESS-PROFILE-001 §4.5, D-GOV-010 ① | BUSINESS-PROFILE-001 §4.5 | BusinessProfileChangeSpec(M)::first input is general |
| BR-BIZ-311 | 사용중지(INACTIVE) 사업자의 정보 수정은 업무 거절로 처리한다 | 확정 | 사용자 | D-GOV-005 ②(U-09 권장안 원문 '그 전 INACTIVE 수정은 업무 거절'), GOV-BIZ-001 M-3 | BUSINESS-PROFILE-001 §4.4·§8.6 | BusinessProfileChangeSpec(M)::INACTIVE update → BUSINESS_INACTIVE(version·내용보다 먼저), complete → BUSINESS_NOT_DRAFT 고정, TERMINATED+INACTIVE → BUSINESS_NOT_ACTIVE; BusinessProfileServiceSpec(M)::admin_request REJECTED·같은 키 재생·이력·Outbox 0(MySQL); BusinessProfileApiSpec(M)::200 REJECTED 재생 replayed=true(이전 503); MasterBusinessGatewaySpec(A)·BusinessProfileServiceSpec(A)::Decided REJECTED(잠금 아님); BusinessesScreen.bizNorm002.test.tsx(F)::INACTIVE 읽기 표시·안내, 결과 불명 편집은 폼 유지 (BIZ-NORM-002 — 리뷰 APPROVED·FULL PASS·Demo 확인) |
| BR-BIZ-312 | 사업자의 연결 가맹점 수는 연결 가맹점 탭·목록에서는 종료된 가맹점을 포함하고, 계약 해지 안내에서는 종료되지 않은 가맹점만 센다 | 확정 | 사용자 | D-GOV-008 ⑤ | MERCHANT-FLOW-001 §4A.3 | 없음 |

## 2. 사업자등록번호·사업자 개인정보 노출·조회 감사

| ID | 규칙 | 상태 | 출처 | 근거 | 적용 명세 | 검증 |
|---|---|---|---|---|---|---|
| BR-BIZ-030 | 관리자 화면 전체(사업자·가맹점 목록·상세, 번호 조회 결과, 등록 중복 안내, 가맹점 등록의 사업자 표시, 변경 이력 대상 표시)와 그 값을 주는 ADMIN·MASTER 조회 응답은 사업자등록번호 원문을 보여 준다 | 확정 | 사용자 | D-BIZ-007, D-PII-001 ① | docs/repository/BRN-UNMASK-001-BRN-DISPLAY.md §1·§2, PII-MASKING-POLICY §3 | BusinessShapeGoldenSpec(A)::원문 10자리, 마스킹·하이픈 거부; MerchantLookupHttpSpec(A)::응답 원문·감사 마스킹; MerchantsScreen.test.tsx(F)::이력 대상 상호·번호 |
| BR-BIZ-031 | 가맹점용 화면·외부 API·내보내기의 사업자등록번호 표시는 그 채널이 생길 때 따로 정한다 [부분 해소: 사업자 목록 내보내기 = 앞 5자리 BR-BIZ-458·460(D-GOV-031 ③). 가맹점용 화면·외부 API·다른 내보내기는 그대로] | 확정 | 사용자 | D-PII-001 ①, D-GOV-031 ③ | BRN-UNMASK-001 §1, BIZ-GUIDE-ALIGN-001 §6.1 | BusinessRegistrationNumberExportMaskSpec(M)::T4-02 `123-45-*****`·저장된 무효 번호 같은 마스크·감사 마스크 앞 3자리 회귀; PoiBusinessListWorkbookWriterSpec(A)::T4-14 파일 번호 `123-45-*****`·T4-15 원문 canary 0건 (가맹점용 화면·외부 API·다른 내보내기는 채널 없음) |
| BR-BIZ-032 | 감사 detail·변경 이력 저장값·로그·지표·오류 메시지의 사업자등록번호는 앞 3자리만 남기고 마스킹(형식 오류는 INVALID)한다 | 확정 | 사용자 | D-BIZ-007, D-PII-001, D-MD-008, D-MOPS-006 ④ | BRN-UNMASK-001 §3 | BusinessHttpSpec(A)::canary — ADMIN 문자열 열 0건, 감사 brn=731*******; BusinessProfileApiSpec(M)::canary 로그·admin_request·이력·outbox 0건 |
| BR-BIZ-033 | Outbox·통합 이벤트 payload에 사업자등록번호를 싣지 않는다 | 확정 | 사용자 | D-MD-008 | MASTER-DOMAIN-001 §2.2 | MerchantOnboardingServiceSpec(M)::번호는 이력에 마스킹만, outbox payload에 없음 |
| BR-BIZ-034 | 사업자등록번호를 식별자로 쓰지 않는다 — 조회 응답에 내부 사업자 키를 주되 화면에는 표시하지 않고, 원문 번호는 조회 요청에서만 1회 보내며 URL·브라우저 저장소에 두지 않는다 | 확정 | 사용자 | D-BIZLOOKUP-001, D-MCODE-003 ② | MERCHANT-BIZ-LOOKUP-001, BRN-UNMASK-001 §3 | BusinessQueryServiceSpec(A)::조회 문서에 businessId·registrationStatus; MerchantsScreen.test.tsx(F)::MC-2b DOM에 biz_ 없음; BusinessProfileFormScreen.iaB5b.test.tsx(F)::DOM·URL·저장소에 원문 없음 |
| BR-BIZ-035 | 사업자등록번호 정확 일치 검색(가맹점 검색·사업자 번호 조회)은 OPERATOR·APPROVER만 할 수 있다(VIEWER·SECURITY_ADMIN·UNMASK 단독 제외) | 확정 | 사용자 | D-MOPS-003(Q-MOPS-05), D-BIZ-006 ① | MERCHANT-OPS-001 §5.3, BUSINESS-PROFILE-001 §7 | MerchantLookupServiceSpec(A)::VIEWER·SECURITY_ADMIN 금지·감사; BusinessQueryServiceSpec(A)::VIEWER·SECURITY_ADMIN·UNMASK 403 |
| BR-BIZ-036 | 사업자등록번호 검색·조회는 찾음/못 찾음·형식 오류·권한 거절·한도 초과를 포함한 모든 시도를 감사한다(평문 없음 — 마스킹 값·결과 수·찾으면 대상 businessId) | 확정 | 사용자 | D-MOPS-003(Q-MOPS-06·07) | MERCHANT-OPS-001 §5.2·§5.4 | MerchantLookupServiceSpec(A)::찾음·못 찾음·INVALID·UNAVAILABLE·RATE_LIMITED 감사; MerchantLookupHttpSpec(A)::VIEWER 형식 오류도 FORBIDDEN 감사 |
| BR-BIZ-037 | 번호 검색은 oracle로 다룬다 — 찾음/못 찾음 같은 응답 모양, 호출 전 형식 검사, 오류·로그에 값 없음, 속도 제한 [형식 = ADMIN 정규화 뒤 10자리(찾기 경로 — 검증번호 없음). 검증번호는 등록 1단계 화면 사전 검사·생성 경로만 — BR-BIZ-427·430, D-GOV-031 ①, BIZ-GUIDE-ALIGN-001 §3.3] | 확정 | 사용자 | D-MOPS-003, D-GOV-030 ⑨⑩, D-GOV-031 ① | MERCHANT-OPS-001 §5.5, BIZ-GUIDE-ALIGN-001 §3.1·§3.3 | MerchantOpsApiSpec(M)::찾음·못 찾음 같은 모양; BusinessReaderSpec(M)::번호 조회 0/1건 같은 모양 |
| BR-BIZ-038 | 번호 검색·사업자 번호 조회·사업자 등록(중복 결과 포함)은 하나의 공유 횟수 제한 버킷을 쓴다 | 확정 | 사용자 | D-MOPS-006 ④, D-BIZ-003, D-BIZ-007 | BUSINESS-PROFILE-001 §7.3, MERCHANT-OPS-002 C-13 | BusinessQueryServiceSpec(A)::C-3 공유 버킷 — 조회·가맹점 번호 검색·사업자 등록이 같은 버킷 |
| BR-BIZ-039 | 번호 검색 요청 본문 크기 상한(16 KiB)을 넘으면 해석 없이 거절하고 감사하지 않는다 | Demo값 | 사용자 | D-MOPS-003(Q-MOPS-08) | MERCHANT-OPS-001 §5.2 | MerchantLookupHttpSpec(A)::16 KiB 초과 413, 감사 없음 |
| BR-BIZ-040 | 가맹점·사업자 상세 열람은 매번 감사하고(MERCHANT_VIEWED·BUSINESS_VIEWED, 감사 실패 시 결과 미반환), 목록·변경 이력 조회는 원문 번호가 보여도 감사하지 않는다 **[부분 대체: 사업자 목록은 BR-BIZ-402·408(D-GOV-028 ①·D-GOV-029 ③ — ADMIN-BIZ-UI-FB-001 B3). 상세 감사·가맹점 목록·변경 이력 '감사 없음'은 유지]** | 확정 | 사용자 | D-MOPS-002, D-BIZ-006 ②, D-PII-001 ② | MERCHANT-OPS-001 §5.1, BUSINESS-PROFILE-001 §7.4 | MerchantLookupServiceSpec(A)::FOUND·NOT_FOUND MERCHANT_VIEWED, 감사 실패 시 미반환; BusinessQueryServiceSpec(A)::BUSINESS_VIEWED 반환 전, 이력 감사 없음(사업자 목록 감사는 BR-BIZ-402) |
| BR-BIZ-041 | 사업자 목록·상세·이력 조회는 OPERATOR·APPROVER, 사업자 등록·수정·등록 완료는 OPERATOR만 할 수 있다 | 확정 | 사용자 | D-BIZ-006 ①, D-ADMIN-UI-004 ④ | BUSINESS-PROFILE-001 §7 | BusinessProfileServiceSpec(A)::VIEW={OPERATOR,APPROVER}, CREATE=UPDATE=COMPLETE={OPERATOR}; BusinessHttpSpec(A)::APPROVER 조회 200·명령 403 |
| BR-BIZ-042 | 사업자 상세는 조회 역할에 대표자·담당자(= 사업자 담당자 — BR-BIZ-403) 이름·전화·이메일·주소·법인등록번호를 원문 표시하고, 상세 열람마다 감사 + 속도 제한을 적용한다 | 확정 | 사용자 | D-BIZ-006 ② | BUSINESS-PROFILE-001 §9 | BusinessReaderSpec(M)::상세 원문 개인정보; BusinessHttpSpec(A)::31번째 상세 429 RATE_LIMITED 감사 |
| BR-BIZ-043 | 사업자 개인정보는 로그·감사·변경 이력에 항상 마스킹 값만 남긴다 | 확정 | 사용자 | D-BIZ-006 ② | BUSINESS-PROFILE-001 §9 | BusinessProfileChangeSpec(M)::이력 값 마스킹; BusinessProfileServiceSpec(A)::canary 로그 0건 |
| BR-BIZ-044 | 사업자 등록에서 번호가 이미 있으면 조회 권한자에게 기존 사업자의 상호·사업자등록번호·상세 링크를 보여 주고(내부 키 화면 미표시), 그 시도는 감사하고 공유 버킷을 쓴다 | 확정 | 사용자 | D-BIZ-003, D-BIZ-007 | BUSINESS-PROFILE-001 §6.7·§7.3 | BusinessHttpSpec(A)::D-BIZ-003 중복 200 REJECTED existing, 감사 대상 기존 businessId; BusinessProfileServiceSpec(A)::버킷 소비 유지 |
| BR-BIZ-045 | 사업자 등록 중복 시 "이미 등록된 번호"만 표시하고 기존 businessId는 ADMIN 응답·화면·감사에 내보내지 않는다 | 대체됨→BR-BIZ-044 | 사용자 | D-MOPS-006 ③ → D-BIZ-003 | MERCHANT-OPS-002 §4.4(옛) | — |
| BR-BIZ-046 | 사업자등록번호는 어디서나(화면·응답 포함) 마스킹한다 | 대체됨→BR-BIZ-030 | 사용자 | D-BIZ-006 ② → D-BIZ-007, D-PII-001 | BUSINESS-PROFILE-001 §9(옛) | — |
| BR-BIZ-047 | 번호 검색·사업자 번호 조회·중복 안내·가맹점 등록의 사업자 표시 응답은 마스킹 번호(앞 3자리)만 준다 | 대체됨→BR-BIZ-030 | 사용자 | D-MOPS-003, D-ADMIN-UI-004 ⑦, D-BIZ-003, D-MCODE-003 ② → D-BIZ-007, D-PII-001 | MERCHANT-OPS-001 §5(옛) | — |
| BR-BIZ-048 | 사업자 명령 요청 지문의 사업자등록번호 자리는 원문 무염 SHA-256이 아니라 MASTER 비밀 키 HMAC 값으로 저장한다(같은 키·다른 내용=충돌 유지, 기존 행 호환 비교는 Demo 한정) | 확정 | 사용자 | D-MOPS-010 ②(Q-MOPS-26), D-GOV-001 ② | MERCHANT-OPS-002 §9.29·C-46·C-47 rev 0.9.5, PII-MASKING-POLICY §7.1 X-2 | AdminRequestFingerprintSpec(M)::h1: HMAC = canonical 전체 MAC·다른 키 다른 값·m1과 다름; AdminRequestFingerprintHmacSpec(M)::DB 지문 원문·무염 사전 대조 불가, 같은 키 재생·다른 내용 409, m1 행 Demo 재생·다른 내용 409·LIVE 409; RequestFingerprintKeySpec(M)::키 없음·Base64 아님·32바이트 미만·서명 키 동일·LIVE Demo 키 기동 실패, toString 가림 (SEC-BIZ-001 — 리뷰 APPROVED·FULL SEC-gate1 PASS·Demo 확인(439fa1a)) |
| BR-BIZ-049 | 사업자등록번호 마스킹 해제(UNMASK) 절차는 두지 않는다 | 확정 | 사용자 | D-PII-001 ③, Q-MOPS-04 | PII-MASKING-POLICY §8 | 없음 |

## 3. 가맹점(Merchant)·가맹점 코드

| ID | 규칙 | 상태 | 출처 | 근거 | 적용 명세 | 검증 |
|---|---|---|---|---|---|---|
| BR-BIZ-060 | Merchant는 소속 Business가 불변이고, 여러 Site와 여러 MID를 가질 수 있다 | 확정 | 기준 | 구조 §13, 초기 | MASTER-DOMAIN-001 §2.2 Merchant | 없음(직접 단언 없음) |
| BR-BIZ-061 | 가맹점 생명주기는 ACTIVE/TERMINATED(종료 비가역)이고 신규 결제 중지는 사유·행위자를 가진 별도 차단 기록이며 여러 건이 독립이다(신규 승인만 막고 조회·취소·정산은 허용) | 확정 | 사용자 | D-MD-006 | MASTER-DOMAIN-001 §2.2 | EntitlementEvaluatorSpec(P)::TERMINATED·차단은 MERCHANT_SUSPENDED(차단 기록 생성 명령은 미구현) |
| BR-BIZ-062 | 같은 사업자 아래 같은 가맹점 이름을 허용한다(중복 클릭은 같은 요청키 재전송으로 막는다) | 확정 | 사용자 | D-MOPS-006 ⑥ | MERCHANT-OPS-002 §4.4 | 없음 |
| BR-BIZ-063 | 가맹점마다 사람이 읽는 가맹점 코드를 등록 때 필수로 발급하며, 코드는 영문 소문자+숫자 14자 이내이고 운영자가 제안값을 고치거나 직접 입력할 수 있다 | 확정 | 사용자 | D-MCODE-001(Q-MC-2·5·6), D-ADMIN-UI-004 ③ | docs/repository/MERCHANT-CODE-001-MERCHANT-CODE.md §3.1·§3.3 | MerchantCodeRegistrationSpec(M)::MC-1-2 가맹점·seq-1 배정 함께 저장 |
| BR-BIZ-064 | 가맹점 코드 형식은 첫 글자 영문, 6~14자(^[a-z][a-z0-9]{5,13}$)이며 예약어(paycore·admin·system·test·live·demo·api·root·null·undefined) 완전·접두 일치는 거절한다 | 확정 | 사용자 | MERCHANT-CODE-001 C-1·C-2, D-GOV-010 ① | MERCHANT-CODE-001 §3.1 | MerchantCodeSpec(M)::MC-1-1 형식·경계, 예약어 MERCHANT_CODE_RESERVED |
| BR-BIZ-065 | 가맹점 코드는 MASTER 전체(TEST·LIVE·Demo 공통)에서 하나뿐이고, 사용 중·은퇴 코드와 같으면 거절한다(동시 등록도 하나만 성공) | 확정 | 사용자 | D-MCODE-001(Q-MC-3), D-MCODE-002(Q-MC-7) | MERCHANT-CODE-001 §3.2 | MerchantCodeSchemaSpec(M)::현재·은퇴 코드 1062; MerchantCodeRegistrationSpec(M)::MC-1-3 동시 등록 1건만 |
| BR-BIZ-066 | 가맹점 코드는 첫 계약 승인 전까지 2인 승인으로 한 번만 바꿀 수 있고, 첫 계약 승인 뒤에는 불변이다 | 확정 | 사용자 | D-MCODE-002(Q-MC-7) | MERCHANT-CODE-001 §3.7 | MerchantCodeChangeSpec(M)::이미 변경·계약 승인 뒤 LOCKED; MerchantCodeChangeApprovalSpec(M)::MC-1b-3 거절 목록 |
| BR-BIZ-067 | "첫 계약 승인"은 그 가맹점 대상 계약의 어느 Revision이든 승인 사실이 하나라도 있는 것이다(효력 시작 전 승인 포함, 철회·종료 뒤에도 승인 뒤로 본다) | 확정 | 사용자 | MERCHANT-CODE-001 C-14, D-GOV-011 ② | MERCHANT-CODE-001 §3.7.1; PAYMENT 하류 방어 MCODE-SNAPSHOT-GUARD-001(BR-PAY-132) | MerchantCodeChangeApprovalSpec(M)::LOCKED(계약 승인 뒤) |
| BR-BIZ-068 | 바뀌기 전 코드는 영구 예약되어 어떤 가맹점도(같은 가맹점의 되돌리기 포함) 다시 쓸 수 없다 | 확정 | 사용자 | D-MCODE-002(Q-MC-7) | MERCHANT-CODE-001 §3.2·MC-1b-5 | MerchantCodeChangeApprovalSpec(M)::MC-1b-5 은퇴 코드 재사용 불가 |
| BR-BIZ-069 | 가맹점 코드 변경 2인 승인은 요청자≠승인자만 강제하고, 원 가맹점 등록자도 승인할 수 있다 | 확정 | 사용자 | D-MCODE-002(Q-MC-10) | MERCHANT-CODE-001 §5.5 | MerchantCodeChangeApprovalSpec(M)::승인자=가맹점 created_by 성공, 요청자=승인자 SAME_ACTOR |
| BR-BIZ-070 | 가맹점 코드 변경 사유는 고정 목록(TYPO_CORRECTION·MERCHANT_REQUEST·OTHER_POLICY)에서 고른다 | Demo값 | 적용 | MERCHANT-CODE-001 C-12 | MERCHANT-CODE-001 §3.7 | MerchantCodeChangeSpec(M)::고정 사유 목록 |
| BR-BIZ-071 | 가맹점 코드는 웹훅·결제 생성·조회 응답에 출력만 하고(요청 본문 입력 불가), 식별·인증은 MID·API 키로 한다 | 확정 | 사용자 | D-MCODE-001(Q-MC-1), D-MCODE-002(Q-MC-8) | MERCHANT-CODE-001 §6 | CreatePaymentApiSpec(P)::응답·재생·GET에 merchantCode, 요청 본문 merchantCode 400; MerchantWebhookDeliveryDbSpec(P)::승격 뒤 이벤트에 merchantCode |
| BR-BIZ-072 | 가맹점 코드는 정산서에도 노출한다 | 확정 | 사용자 | D-MCODE-001(Q-MC-1) | MERCHANT-CODE-001 §6 | 없음(정산서 미구현) |
| BR-BIZ-073 | 가맹점 코드는 기관(Simulator·REAL) 전송과 결제 Domain·요청 지문에 쓰지 않는다 | 확정 | 사용자 | D-MCODE-002(Q-MC-8) | MERCHANT-CODE-001 §6 | MerchantCodeExposureScanSpec(P)::MC-4-3 기관 adapter에 코드 없음, MC-4-4 결제 Domain·지문 비의존 |
| BR-BIZ-074 | 새 감사·승인 기록의 가맹점 대상은 가맹점 코드로 남기고, 기존 감사·승인 행은 고치지 않으며 코드로 찾으면 대응 내부 키 행도 함께 보여 준다 | 확정 | 사용자 | D-MCODE-001(Q-MC-4), D-MCODE-002(Q-MC-9) | MERCHANT-CODE-001 §5 | AdminAuditEventTargetRefSpec(A)::MC-3-6 코드 대상; AdminSchemaSpec(A)::MC-3-2·8 기존 행 보존; AuditScreen.targetLabels.test.tsx(F)::은퇴 코드 일치 |

## 4. Site(MerchantSite)·채널·Site 심사

| ID | 규칙 | 상태 | 출처 | 근거 | 적용 명세 | 검증 |
|---|---|---|---|---|---|---|
| BR-BIZ-080 | Site 채널 식별값은 소문자 정규형만 받는다(WEB = 도메인 host만, APP = 점 구분 ID) — 대문자·scheme·경로·포트·IP 리터럴은 자동 정규화 없이 거절하고 www. 등 서브도메인은 다른 채널이다 | 확정 | 사용자 | D-MD-009, D-MD-014 | MASTER-DOMAIN-001 §2.2 MerchantSite | MasterValuesSpec(M)::대문자·scheme·포트·IP 거절; SiteChannelHostVectorsSpec(M)::WEB 벡터 |
| BR-BIZ-081 | 활성 채널 식별값은 같은 Merchant 안에서도, 다른 Merchant와도 중복 등록할 수 없다(예외는 승인 기록 — 후속), 동시 등록도 하나만 성공한다 | 확정 | 사용자 | D-MD-008 | MASTER-DOMAIN-001 §2.2 | MerchantOnboardingServiceSpec(M)::다른 Merchant 활성 채널 거절; MerchantOperationsConcurrencySpec(M)::같은 채널 두 Merchant 1건만 |
| BR-BIZ-082 | 다른 Merchant의 Site가 종료된 뒤 그 채널 식별값을 다른 Merchant가 등록할 수 있는지 | 미결(Q-MD-18) — **반영 대기: D-GOV-004 ② 답(같은 가맹점 허용, 다른 가맹점은 예외 승인 없으면 거절), 대장 상태 전환은 RULE-CONFIRM 반영 때** | — | Q-MD-18, D-GOV-004 ② | MASTER-DOMAIN-001 §5 | 없음 |
| BR-BIZ-083 | 신규 Site의 PG 심사 상태는 PENDING이고 상태는 PENDING/APPROVED/REJECTED/SUSPENDED, 결정은 사유·행위자를 가진 append-only 기록이며 현재 상태는 마지막 결정이다 | 확정 | 사용자 | D-MS-002(a), D-MD-016 | MASTER-SNAPSHOT-001 §4.4 | SiteConfirmationAndReviewSpec(M)::PENDING 시작, 현재 = 마지막 결정 |
| BR-BIZ-084 | Site 심사 전이는 PENDING→APPROVED/REJECTED, APPROVED→SUSPENDED, SUSPENDED→APPROVED/REJECTED만 허용하고 같은 상태·PENDING 결정은 거절한다 | 제안 | 적용 | MASTER-SNAPSHOT-001 §4.4(관례 — 출처에 개별 전이 없음) | MASTER-SNAPSHOT-001 §4.4 | SiteConfirmationAndReviewSpec(M)::REJECTED 종결, 같은 상태·PENDING 거절 |
| BR-BIZ-085 | Site 심사 REJECTED는 종료 상태로 재심사·재승인하지 않으며, 재신청은 새 Site 등록으로 처음부터 심사한다 | 확정 | 사용자 | D-MS-005 | MASTER-SNAPSHOT-001 §4.4 | SiteConfirmationAndReviewSpec(M)::REJECTED terminal |
| BR-BIZ-086 | 결제는 Site 심사 APPROVED에서만 허용하고, 미승인은 NotEligible METHOD_NOT_ENABLED(내부 로그에만 SITE_REVIEW 구분)로 답한다 | 확정 | 사용자 | D-MS-002(a) | MASTER-SNAPSHOT-001 §6.1 E3 | EntitlementEvaluatorSpec(P)::review 거절 METHOD_NOT_ENABLED 순서; EntitlementSnapshotSpec(M)::결정 없는 Site는 PENDING |
| BR-BIZ-087 | Site 등록은 OPERATOR 1인, Site 심사 APPROVED(재승인 포함)는 2인, Site 심사 REJECTED는 1인이다 | 확정 | 사용자 | D-MOPS-004, D-MOPS-007 ③ | MERCHANT-OPS-002 §9.12·§9B | MerchantActivationApprovalServiceSpec(A)::reject code는 2인 경로에서 400 NOT_ALLOWED; MerchantRegistrationServiceSpec(A)::Site 심사 거절 1인 명령 |
| BR-BIZ-088 | Site 등록자는 그 Site의 심사 승인자가 될 수 없고, SUSPENDED→APPROVED 재승인도 원 Site 등록자는 금지한다(중지 실행자는 금지 대상 아님) | 확정 | 사용자 | D-MOPS-009 ③, D-MOPS-010 ①(Q-MOPS-25) | MERCHANT-OPS-002 §9.27 | SiteConfirmationAndReviewSpec(M)::APPROVER_IS_SITE_REGISTRANT PENDING·SUSPENDED, 중지 실행자 허용; MerchantActivationApprovalServiceSpec(A)::Site 등록자 403 |

## 5. 계약(Contract·Revision)·서비스 계약(CSA)

| ID | 규칙 | 상태 | 출처 | 근거 | 적용 명세 | 검증 |
|---|---|---|---|---|---|---|
| BR-BIZ-100 | 계약은 Contract(당사자·Scope·Revision·승인/효력) 1:N ContractServiceAgreement(서비스별 권리) 2단 구조이며, 'ServiceAgreement'·'Agreement'는 CSA의 줄임말이다 | 확정 | 사용자 | D-MD-001 | MASTER-DOMAIN-001 §2.2 Contract | ContractSpec(M)::Revision 1·CSA 없음으로 시작 |
| BR-BIZ-101 | CSA 1건 = 서비스 종류 1개이며, 같은 계약 안 같은 서비스 종류 CSA는 하나다(동시 등록도 하나만) | 확정 | 사용자 | D-MD-002 | MASTER-DOMAIN-001 §2.2 CSA | ContractSpec(M)::같은 종류 두 번째 CSA SERVICE_KIND_DUPLICATE; MerchantOperationsConcurrencySpec(M)::같은 종류 동시 1건만 |
| BR-BIZ-102 | 계약 당사자는 Business, Scope는 MERCHANT 또는 SITES(1개 이상)이고, Scope Merchant는 당사자 Business 소속·SITES는 그 Merchant의 Site만 담는다 | 확정 | 사용자 | D-MD-004, D-MD-010 | MASTER-DOMAIN-001 §2.2 | ContractSpec(M)::다른 Business Merchant·다른 Merchant Site 거절, 빈 SITES 불가 |
| BR-BIZ-103 | 한 계약의 모든 Revision은 같은 Merchant를 대상으로 하며, 다른 Merchant는 새 계약이다 | 확정 | 사용자 | D-MD-013 | MASTER-DOMAIN-001 §2.2 | ContractSpec(M)::다른 Merchant 대상 Revision 거절; MerchantOnboardingServiceSpec(M)::같은 Business 다른 Merchant 거절 |
| BR-BIZ-104 | Scope 변경은 새 Revision이며 Revision 내용은 불변, 승인 사실은 append-only, 효력은 UTC [from, to)이다 | 확정 | 사용자 | D-MD-004, D-MD-005 | MASTER-DOMAIN-001 §2.2 | ContractSpec(M)::Revision 연속 번호, 승인 1회만; MasterValuesSpec(M)::[from,to) |
| BR-BIZ-105 | 시각 t에 적용되는 Revision은 t를 포함하는 승인된 Revision 중 번호가 가장 큰 것이며 이전 Revision은 기간이 남아도 대체된다 | 확정 | 사용자 | D-MD-011 | MASTER-SNAPSHOT-001 §1 R17 | ContractSpec(M)::t5부터 Rev2가 Rev1 대체; EntitlementSnapshotSpec(M)::나중 SITES Revision이 경계에서 대체 |
| BR-BIZ-106 | 효력 기간이 이미 끝난 Revision에는 승인을 기록하지 않는다(판정 시각 = 잠금 뒤 시각) | 확정 | 사용자 | D-MD-014 | MASTER-DOMAIN-001 §2.2 | ContractSpec(M)::끝난 Revision 승인 거절; FirstDefaultIssuanceAtomicitySpec(M)::대기 중 끝난 Revision 거절 |
| BR-BIZ-107 | 계약(Revision 1)과 새 Revision의 효력 시작이 판정 시각의 KST 오늘 00:00보다 앞이면 CONTRACT_START_RETROACTIVE로 거절한다(ADMIN은 판정하지 않고 MASTER 결과를 전달) | 확정 | 사용자 | D-MOPS-006 ⑤, D-MOPS-007 ② | MERCHANT-OPS-002 §3.4·§9.2 | ContractSpec(M)::KST 경계표 Revision 1·2; MerchantOnboardingServiceSpec(M)::어제 KST 저장된 거절 재생; MerchantRegistrationServiceSpec(A)::ADMIN은 과거 시작을 판정하지 않음 |
| BR-BIZ-108 | 종료(TERMINATED)된 당사자 Business·Scope Merchant로 계약을 등록하지 않는다 | 확정 | 사용자 | D-MD-006 | MASTER-DOMAIN-001 §2.2 | ContractSpec(M)::종료 Business·종료 Scope Merchant 거절 |
| BR-BIZ-109 | 계약 승인과 효력은 다른 개념이다 — 승인 후 효력 시작 전에도 MID 선발급은 되지만 결제는 효력·개통 조건 충족 시에만 허용한다 | 확정 | 기준 | 초기 셋째 문단, 구조 경계 §1, D-MD-015 | MASTER-DOMAIN-001 §2.2 | MerchantOnboardingServiceSpec(M)::미래 Revision에 MID 발급, 결제 허용은 별도 판정; EntitlementEvaluatorSpec(P)::미래 계약 창 시작 전 거절 |
| BR-BIZ-110 | 계약 철회 시 발급 이력은 보존하고 그 계약의 신규 결제를 차단하며, 재승인만으로 자동 재활성화하지 않는다(재활성화 = 새 Revision 승인 + 사유·행위자를 가진 명시 재활성화 명령) | 확정 | 사용자 | 초기 셋째 문단, D-MD-004 | MASTER-DOMAIN-001 §2.3 | 없음(MASTER-LIFECYCLE-001 미구현) |
| BR-BIZ-111 | 철회와 종료는 다르며 CSA 단위 철회를 허용한다 | 확정 | 사용자 | D-MD-004 | MASTER-DOMAIN-001 §2.2 | 없음(MASTER-LIFECYCLE-001 미구현) |
| BR-BIZ-112 | 같은 CSA 갱신은 재검증 후 MID를 유지하며 MID의 발급 근거 Revision은 바뀌지 않는다(현재 적용 Revision은 판정 시 계산) | 확정 | 사용자 | D-MD-004 | MASTER-DOMAIN-001 §2.2 | 없음(갱신 명령 미구현) |
| BR-BIZ-113 | 계약 초안(계약·Revision·CSA) 등록은 OPERATOR 1인, 계약 Revision 승인은 2인(요청자≠승인자)이다 | 확정 | 사용자 | D-MOPS-004 | MERCHANT-OPS-002 §9 | MerchantContractApprovalDomainSpec(A)::OPERATOR 요청·APPROVER 승인·요청자≠승인자 |
| BR-BIZ-114 | 계약 Revision 등록자는 그 Revision의 승인자가 될 수 없다(ADMIN·MASTER 양쪽 검사) | 확정 | 사용자 | D-MOPS-008 ③ | MERCHANT-OPS-002 §9.3 판정 5 | ContractSpec(M)::APPROVER_IS_REVISION_REGISTRANT Rev1·Rev2; MerchantOpsApprovalServiceSpec(A)::Revision 등록자 403 |
| BR-BIZ-115 | 계약 Scope는 GID에 계약·수수료·정산·접근 권한을 자동 상속하지 않는다 | 확정 | 기준 | 초기 §가맹점·계약·MID 둘째 문단 | MASTER-DOMAIN-001 §2.2 | 없음(GID 모델 없음) |

## 6. MID(MerchantAccount) 발급·Default·Site 연결

| ID | 규칙 | 상태 | 출처 | 근거 | 적용 명세 | 검증 |
|---|---|---|---|---|---|---|
| BR-BIZ-130 | MID 하나는 계약 계정 하나이고 TEST/LIVE는 Credential·요청의 축이며, 발급되는 MID는 모두 계약 승인이 필요한 Production MID다(계약 없는 체험용 식별자 없음) | 확정 | 사용자 | D-MD-003 | MASTER-DOMAIN-001 §2.2 MID | MerchantAccountIssuanceSpec(M)::미승인 Revision 거절; MerchantOnboardingServiceSpec(M)::미승인 계약 거절 |
| BR-BIZ-131 | MID는 하나의 Merchant에만 속하며 다른 Merchant 간 MID 공유를 금지한다 | 확정 | 기준 | 구조 §8·§13 | MASTER-DOMAIN-001 §2.2 | MerchantAccountIssuanceSpec(M)::다른 Merchant PRIMARY Site 거절; SiteAssignmentRulesSpec(M)::같은 Business 다른 Merchant Site 거절 |
| BR-BIZ-132 | MID는 BusinessId·카드사 가맹점번호·GID와 다른 개념이며 발급 근거 CSA와 Revision 번호를 명시·보존하고 발급 후 바꾸지 않는다 | 확정 | 기준 | 초기 둘째 문단 | MASTER-DOMAIN-001 §2.2 | MerchantAccountIssuanceSpec(M)::발급 근거 CSA·Revision 보존; MasterReconstitutionSpec(M)::Revision 0 근거 복원 거절 |
| BR-BIZ-133 | MID 발급 근거는 발급 시각에 적용되는 Revision만이고, 적용 Revision이 없을 때(효력 시작 전)는 자기 시작 시각에 적용될 승인 Revision만 선발급 근거로 허용한다 — 그 밖은 거절(fail-closed) | 확정 | 사용자 | D-MD-012, D-MD-015 | MASTER-DOMAIN-001 §2.2 | ContractSpec(M)::선발급 (1)~(4) 경계; MerchantOnboardingServiceSpec(M)::대체된 Rev1 REVISION_NOT_APPLICABLE |
| BR-BIZ-134 | 최초 MID는 Default이며, Merchant에 이미 MID가 있으면 "최초 Default" 발급을 거절한다(다른 키 동시 최초 발급도 하나만 성공) | 확정 | 기준 | 초기 §가맹점·계약·MID, 구조 경계 §1 | MASTER-DOMAIN-001 §2.2 Merchant | MerchantAccountIssuanceSpec(M)::두 번째 최초 Default 거절; FirstDefaultIssuanceAtomicitySpec(M)::동시 발급 1건만; FirstMidApprovalApiSpec(M)::다른 approvalId 동시 1건 |
| BR-BIZ-135 | Default MID는 기본 계정 선택 용도이며 계약·권한·정산 조건을 자동 상속하지 않고 SiteAssignment PRIMARY와 다른 개념이다 | 확정 | 기준 | 초기, 구조 경계 §2 | MASTER-DOMAIN-001 §2.2 | 없음 |
| BR-BIZ-136 | Production MID는 최초 발급 때 같은 Merchant 소속이고 발급 근거 Scope가 허용하는 Site를 적어도 하나 PRIMARY로 연결한다 | 확정 | 기준 | 구조 §7 기본 규칙, 구조 경계 §1 | MASTER-DOMAIN-001 §2.2 | MerchantAccountIssuanceSpec(M)::첫 연결 PRIMARY ACTIVE, Scope 밖 Site 거절 |
| BR-BIZ-137 | 최초 Default 발급의 MID·Default 지정·최초 SiteAssignment·요청 결과·Outbox는 한 MASTER 로컬 TX이며 중간 실패에 잔존 MID·부분 지정이 남지 않는다 | 확정 | 기준 | 구조 경계 §1, 초기 셋째 문단 | MASTER-DOMAIN-001 §3.1 | FirstDefaultIssuanceAtomicitySpec(M)::실패 지점마다 아무것도 남지 않음 |
| BR-BIZ-138 | 첫 Default MID 발급은 2인 승인이며 업무 근거 참조가 필수다(계약 Revision 등록자도 MID 발급은 승인할 수 있다) | 확정 | 사용자 | D-MOPS-004, D-MOPS-008 ① | MERCHANT-OPS-002 §9 | FirstMidApprovalApiSpec(M)::Revision 등록자 규칙은 계약 승인에만; MerchantFirstMidDomainSpec(A)::근거 필수 |
| BR-BIZ-139 | MID 발급(ACTIVE)만으로 결제를 허용하지 않는다 — 결제 허용은 MID ACTIVE ∧ SiteAssignment 유효 ∧ 개통 ACTIVE ∧ 계약 유효 ∧ Credential 유효 ∧ Route 가능일 때만이다 | 확정 | 기준 | 구조 §11, 초기 §4 | MASTER-DOMAIN-001 §2.2 | MerchantOnboardingServiceSpec(M)::선발급 MID, 결제 허용은 별도; EntitlementEvaluatorSpec(P)::조건별 거절 |
| BR-BIZ-140 | MID 생명주기는 ACTIVE(발급 완료)/TERMINATED(비가역)이고 운영 중지는 생명주기가 아니라 별도 차단 기록이며, 종료 뒤 과거 MID·Assignment는 보존한다 | 확정 | 사용자 | D-MD-006, 구조 경계 §1 | MASTER-DOMAIN-001 §2.2 | ActivationSpec(M)::종료 MID는 권리 확대 전이 거절·축소 허용 |
| BR-BIZ-141 | 추가 MID 발급의 근거·승인(사유 코드, CSA당 복수 MID, 요청자≠승인자) | 미결(Q-MD-06) | — | Q-MD-06, 초기 | MASTER-DOMAIN-001 §2.2 | 없음 |
| BR-BIZ-142 | Default 교체·종료(발급 전·종료 후 0개, 자동 승격 여부) | 미결(Q-MD-07) | — | Q-MD-07 | MASTER-DOMAIN-001 §2.2 | 없음 |
| BR-BIZ-143 | MID–Site 관계는 SiteAssignment(역할 PRIMARY/ADDITIONAL, 기간, 상태)로 N:M을 수용하되 기본은 MID 1 : Site 1이며, 관계 이력을 지우지 않고 거래 당시 Site와 근거를 보존한다 | 확정 | 기준 | 구조 §6·§9·§10·§13 | MASTER-DOMAIN-001 §2.2 SiteAssignment | SiteAssignmentRulesSpec(M)::같은 MID–Site 재연결은 새 행 |
| BR-BIZ-144 | 1 MID : N Site 공유는 동일 Merchant·동일 CSA·동일 개통 적용 가능·동일 정산 정책·기관 심사상 동일 MID 허용 다섯 조건을 모두 충족할 때만이며, ADDITIONAL 생성 명령은 이 증거(같은 CSA·정산 정책·기관 근거 참조)를 받는다 | 확정 | 사용자 | 구조 §7, D-MD-016 | MASTER-DOMAIN-001 §2.2 | 없음(ADDITIONAL 생성 명령 미구현 — MASTER-LIFECYCLE-001) |
| BR-BIZ-145 | Site 전용 Scope 계약의 MID에 Scope 밖 Site를 추가하지 않는다 | 확정 | 기준 | 구조 경계 §2 | MASTER-DOMAIN-001 §2.2 | MerchantAccountIssuanceSpec(M)::SITES Scope 밖 PRIMARY 거절(추가 연결 명령은 미구현) |
| BR-BIZ-146 | Assignment 기간은 UTC [from, to)이고 같은 MID–Site 기간 중첩 금지·소급 시작·종료 금지·미래 종료 예약 허용, 상태는 ACTIVE/SUSPENDED/ENDED다 | 확정 | 사용자 | D-MD-005 | MASTER-DOMAIN-001 §2.2 | SiteAssignmentRulesSpec(M)::중첩·소급 거절, 예약 종료 뒤 재연결; MasterReconstitutionSpec(M)::소급 시작 복원 거절 |
| BR-BIZ-147 | MID당 유효 PRIMARY는 최대 1개이고, 교체는 기존 종료 + 새 시작을 한 TX로 하며 자동 승격은 없다 | 확정 | 사용자 | D-MD-007 | MASTER-DOMAIN-001 §2.2 | SiteAssignmentRulesSpec(M)::두 번째 PRIMARY 중첩 거절, 종료 시각 정확 교체 허용(교체 명령은 미구현) |
| BR-BIZ-148 | 유효 PRIMARY 없이 ADDITIONAL만 남거나 유효 Site 연결이 없으면 신규 결제를 차단한다(fail-closed) | 확정 | 사용자 | D-MD-007, 구조 경계 §1 | MASTER-SNAPSHOT-001 §6.1 F1 | EntitlementEvaluatorSpec(P)::Assignment 없음·PRIMARY 없음 NotFoundOrForbidden |
| BR-BIZ-149 | 한 결제 시도 도중 다른 MID로 바꿔 주문 중복 제어를 우회하지 않는다 | 확정 | 기준 | 구조 경계 §2 | MASTER-DOMAIN-001 §2.2 | 없음(PAY 주문 키 규칙으로 보장 — PAY 대장) |

## 7. 결제수단 개통·Site 적용 확인·통화 활성화·카드사 Route

| ID | 규칙 | 상태 | 출처 | 근거 | 적용 명세 | 검증 |
|---|---|---|---|---|---|---|
| BR-BIZ-160 | 결제수단 개통(PaymentMethodActivation)은 발급과 별개이며 (MID, 결제수단) 단위로 UNDER_REVIEW/ACTIVE/SUSPENDED/TERMINATED 상태와 근거 참조를 가진다(Site Scope 확장 경계 유지) | 확정 | 사용자 | D-MD-017, 구조 §12 | MASTER-SNAPSHOT-001 §4.1 | ActivationSpec(M)::신규 등록 UNDER_REVIEW |
| BR-BIZ-161 | 개통 전이는 UNDER_REVIEW→ACTIVE(기관 근거 필수), UNDER_REVIEW→TERMINATED(심사 거절), ACTIVE→SUSPENDED(사유), SUSPENDED→ACTIVE(새 기관 근거 필수), ACTIVE·SUSPENDED→TERMINATED(비가역)만 허용한다 | 확정 | 사용자 | D-MS-003 | MASTER-SNAPSHOT-001 §4.1 | ActivationSpec(M)::승인 전 중지·재개 불가, 두 번 승인 불가, 종료 비가역 |
| BR-BIZ-162 | 재개의 "새 기관 근거"는 그 개통에서 한 번도 쓰지 않은 근거 참조여야 한다 | 확정 | 사용자 | MASTER-SNAPSHOT-001 §4.1(관례 해석), review m-2, D-GOV-010 ① | MASTER-SNAPSHOT-001 §4.1 | ActivationSpec(M)::이전에 쓴 근거로 재개 거절 |
| BR-BIZ-163 | 재개통은 새 Activation 행이며 같은 (MID, 수단)에 종료되지 않은 행은 하나다 | 확정 | 사용자 | D-MS-003 | MASTER-SNAPSHOT-001 §4.1 | MerchantEntitlementServiceSpec(M)::종료 뒤 새 행 등록, MID·수단당 하나 |
| BR-BIZ-164 | 결제 허용에는 해당 (MID, Site, 수단)의 Site 적용 확인 기록(append-only, 기관 근거·행위자)이 필요하며, PRIMARY 확인은 개통 승인 때 함께 기록하고 ADDITIONAL은 기록 전 결제 차단이다 | 확정 | 사용자 | D-MD-016 | MASTER-SNAPSHOT-001 §4.2 | ActivationSpec(M)::승인 때 PRIMARY 확인 기록, 유효 PRIMARY 없으면 확인 없음; SiteConfirmationAndReviewSpec(M)::ADDITIONAL 근거 확인 |
| BR-BIZ-165 | 추가 Site는 MID의 개통을 자동 상속하지 않으며, 기관 승인 근거가 그 Site를 포함하는지 확인해야 한다 | 확정 | 기준 | 구조 경계 §1, 초기 §v0.1 | MASTER-DOMAIN-001 §2.2 | SiteConfirmationAndReviewSpec(M)::열린 Assignment 없는 Site·다른 Merchant Site 확인 거절 |
| BR-BIZ-166 | Site 적용 확인 철회는 append-only 철회 기록(확인 참조·사유·근거·행위자)이고 재확인은 새 확인 행이며, 개통 재개 때 기존 Site 확인은 유지된다 | 확정 | 사용자 | D-MS-003 | MASTER-SNAPSHOT-001 §4.2 | SiteConfirmationAndReviewSpec(M)::철회 1회, 새 확인 행; 중지된 개통은 확인 유지 |
| BR-BIZ-167 | 개통이 UNDER_REVIEW인 동안 PRIMARY Site의 별도 적용 확인은 거절하고, 같은 (개통, Site)의 유효 확인은 하나만 둔다 | 확정 | 사용자 | MASTER-SNAPSHOT-001 §4.2 review M-1, D-GOV-010 ① | MASTER-SNAPSHOT-001 §4.2 | SiteConfirmationAndReviewSpec(M)::승인 전 PRIMARY 확인 거절; ActivationSpec(M)::두 번째 유효 PRIMARY 확인 없음 |
| BR-BIZ-168 | 개통 등록(UNDER_REVIEW)은 OPERATOR 1인, 개통 승인은 2인이며 개통 등록자는 그 개통의 승인자가 될 수 없다 | 확정 | 사용자 | D-MOPS-004, D-MOPS-007 ③, D-MOPS-009 ③ | MERCHANT-OPS-002 §9.27 | ActivationSpec(M)::APPROVER_IS_ACTIVATION_REGISTRANT; MerchantActivationApprovalServiceSpec(A)::개통 등록자 403 |
| BR-BIZ-169 | 결제수단·카드 Route 재개 2인 승인자는 요청자와 다르고 원 개통(Route) 등록자여도 안 된다(중지 실행자는 금지 대상 아님) | 확정 | 사용자 | D-MOPS-007 ③, D-MOPS-010 ①(Q-MOPS-25) | MERCHANT-OPS-002 §9.27 | 없음(재개 2인 경로 미구현 — B3-4) |
| BR-BIZ-170 | 지금 개통할 수 있는 결제수단은 신용카드뿐이다(목록 구조는 확장 가능하게 — 새 결제수단 정책 채택 아님) | 확정 | 사용자 | D-ADMIN-UI-004 ⑤ | MERCHANT-OPS-002 §4.3 | MerchantRegistrationServiceSpec(A)::CARD 외 결제수단 400 |
| BR-BIZ-171 | 통화 허용은 MID 통화 활성화 기록(MID, 통화, 기간, 근거)이 CreatePayment CURRENCY_NOT_ENABLED 판정 근거이고, 승인 시작에는 (CSA, MID, 통화) 정책 Assignment도 함께 필요하다(어느 하나만으로 허용하지 않음) | 확정 | 사용자 | D-MD-018, D-CP-002 | MASTER-SNAPSHOT-001 §4.3 | EntitlementEvaluatorSpec(P)::통화 거절 CURRENCY_NOT_ENABLED; AuthorizationTermsEvaluatorSpec(P)::A3 수수료·정산 Assignment 각각 필요 |
| BR-BIZ-172 | 통화 활성화는 소급 시작·소급 종료 금지, 미래 종료 예약 허용, 같은 (MID, 통화) 기간 중첩 금지다 | 확정 | 사용자 | MASTER-SNAPSHOT-001 §4.3·§14-10(D-MD-005 유추 해석), D-GOV-010 ① | MASTER-SNAPSHOT-001 §4.3 | CurrencyEnablementSpec(M)::소급 시작 거절, 중첩 거절, 미래 종료 1회 |
| BR-BIZ-173 | 통화 활성화는 2인 승인이며 효력 시작은 "승인 실행 즉시"(MASTER가 잠금 뒤 시각으로 확정) 또는 "KST 날짜 00:00(내일 이후)" 중 선택한다 | 확정 | 사용자 | D-MOPS-004, D-MOPS-009 ② | MERCHANT-OPS-002 §9.26 | CurrencyEnablementSpec(M)::AT_EXECUTION·DATE 경계; CurrencyEnablementApiSpec(M)::AT_EXECUTION 성공, 비자정 400 |
| BR-BIZ-174 | 통화 단위(ISO 4217 minor unit)는 표준 사실 기준정보이며 허용 통화가 아니다 | 확정 | 사용자 | D-CP-002 | MASTER-SNAPSHOT-001 §4.3 | CurrencyEnablementSpec(M)::minor unit 0..4 |
| BR-BIZ-175 | 카드사 개통(card route activation)은 매입사 코드를 키로 하며 (MID, CARD, 매입사)당 종료되지 않은 개통 1개 = Route 1개(대체 Route 없음)이고, 결제수단 개통이 종료되지 않았을 때만 만들 수 있으며 전이는 결제수단 개통과 같다 | 확정 | 사용자 | D-MS2-004 | MASTER-SNAPSHOT-002 §3.4 | AuthorizationTermsSpec(M)::매입사당 Route 1개, 근거 필요, 종료 비가역 |
| BR-BIZ-176 | 일부 카드사만 개통된 경우 개통된 카드사/Route만 쓸 수 있고, 발급사 지원 여부는 기관 프로파일 allowlist로 판정하며 결제창 선택값은 서버 검증값과 대조만 한다 | 확정 | 사용자 | D-MS2-004, 허용 §4.1-6 | MASTER-SNAPSHOT-002 §3.4 | AuthorizationTermsEvaluatorSpec(P)::A2 Route 없음·비ACTIVE CARD_COMPANY_NOT_ENABLED |
| BR-BIZ-177 | 기관 가맹점 참조(institutionMerchantRef)는 Secret은 아니지만 내부 식별자 등급이다 — 서명 Snapshot으로만 PAYMENT에 전달하고 로그·지표·API 응답·예외 메시지에 원문을 두지 않으며 기관 Credential은 Secret 저장소에만 둔다 | 확정 | 사용자 | D-MS2-005 | MASTER-SNAPSHOT-002 §3.4 | AuthorizationTermsSpec(M)::toString 비노출; MerchantOpsApiSpec(M)::상세에 기관 참조 없음 |
| BR-BIZ-178 | 기관 가맹점 참조는 OPERATOR가 1인 Route 등록에서 입력하고 ADMIN은 저장하지 않으며(감사 detail은 imr=PRESENT만), 관리 조회는 뒤 4자리 마스킹만·원문 조회 없음, 정정은 Route 종료 후 재등록이다 | 확정 | 사용자 | D-MOPS-009 ①, D-MOPS-010 ③ | MERCHANT-OPS-002 §9.25 | 없음(B3-3 미구현) |
| BR-BIZ-179 | 카드사 Route 등록은 1인, Route 개통 승인은 2인이며 Route 등록자는 그 Route의 개통 승인자가 될 수 없다 | 확정 | 사용자 | D-MOPS-004, D-MOPS-009 ③ | MERCHANT-OPS-002 §9.27 | 없음(B3-3 미구현) |

## 8. 거래 한도·수수료/정산 정책 Assignment(승인 시작 조건 원본)

| ID | 규칙 | 상태 | 출처 | 근거 | 적용 명세 | 검증 |
|---|---|---|---|---|---|---|
| BR-BIZ-190 | 같은 (MID, 통화)에 유효한 MID_OVERRIDE 한도가 있으면 그 정책 하나만 적용하고 CSA_DEFAULT와 필드별 병합하지 않는다 | 확정 | 사용자 | D-MS2-001 | MASTER-SNAPSHOT-002 §3.1 | AuthorizationTermsEvaluatorSpec(P)::override 유효 동안 기본 전체 대체 |
| BR-BIZ-191 | 같은 수준·같은 키 한도 정책의 효력 기간 중첩은 MASTER 등록에서 거절하고, PAYMENT에서 2개 이상이면 승인 시작을 fail-closed한다 | 확정 | 사용자 | D-MS2-001 | MASTER-SNAPSHOT-002 §3.1 | AuthorizationTermsSpec(M)::같은 수준·대상·통화 중첩 거절 |
| BR-BIZ-192 | 한도 정책 효력 시작·종료는 Asia/Seoul 00:00 경계만 허용하고(첫 정책 포함) 소급을 금지하며, 하루 중 긴급 축소는 한도 변경이 아니라 신규 결제 중지·카드사 개통 정지로 한다 | 확정 | 사용자 | D-MS2-002, D-MS2-006 | MASTER-SNAPSHOT-002 §3.1 | AuthorizationTermsSpec(M)::Seoul 자정 외 경계 거절, 명령 시각 전 시작 거절 |
| BR-BIZ-193 | 신규 MID는 첫 한도 정책 효력 전까지 승인 시작을 fail-closed(LimitPolicyUnavailable)한다 | 확정 | 사용자 | D-MS2-006 | MASTER-SNAPSHOT-002 §3.1 | AuthorizationTermsEvaluatorSpec(P)::A4 유효 한도 없음 Missing(기본값 없음) |
| BR-BIZ-194 | policy_version은 종류·코드·버전 번호·상태·내용 hash만 가진 식별 등록부이며, 내용 없는 버전은 TEST/Simulator 전용으로 LIVE 허용 Gate의 차단 조건이다 | 확정 | 사용자 | D-MS2-003 | MASTER-SNAPSHOT-002 §3.2 | AuthorizationTermsSpec(M)::버전 번호 1부터, 잘못된 hash 거절(LIVE Gate 차단은 없음) |
| BR-BIZ-195 | 정책 Assignment의 CSA는 그 MID의 발급 CSA여야 하고, (통화, 종류)당 동시에 하나이며 수수료·정산은 독립이다 | 확정 | 사용자 | D-MD-018, D-MD-001 | MASTER-SNAPSHOT-002 §3.3 | AuthorizationTermsSpec(M)::발급 CSA만, (통화, 종류)당 하나 |
| BR-BIZ-196 | 한도 상향 등록/교체·수수료 정책 배정·정산 정책 배정·배정 종료·한도 종료는 2인, 한도 하향은 1인이다 | 확정 | 사용자 | D-MOPS-004, D-MOPS-007 ③ | MERCHANT-OPS-002 §9.12 | 없음(B4·B5 미구현 — seed 경로만) |
| BR-BIZ-197 | 수수료·VAT는 원승인 Snapshot 기준이고 실제 요율·주기·한도 숫자는 기준정보(운영값 아님 Demo Seed)로 두며 코드에 하드코딩하지 않는다 | 확정 | 기준 | 구조 §13, CLAUDE.md 핵심 규칙 | MASTER-SNAPSHOT-002 §10 | 없음(FIN 대장 소관 — 진단 b-7) |

## 9. 권리 Snapshot·결제 허용 입력(MASTER 원본 → PAYMENT 판정)

| ID | 규칙 | 상태 | 출처 | 근거 | 적용 명세 | 검증 |
|---|---|---|---|---|---|---|
| BR-BIZ-210 | TEST 환경 CreatePayment eligibility도 LIVE와 같은 조건(계약 효력·개통 ACTIVE·Site 적용 확인·Site 심사·통화 활성화)으로 판정하며 Snapshot에 환경 축이 없다 | 확정 | 사용자 | D-MS-001 | MASTER-SNAPSHOT-001 §6.1 | EntitlementEligibilitySpec(P)::TEST는 LIVE처럼 판정 |
| BR-BIZ-211 | 유효 Assignment가 있어도 MID 발급 계약의 현재 적용 Revision Scope 밖 Site는 CONTRACT_NOT_EFFECTIVE로 거절한다 | 확정 | 사용자 | D-MS-002(b) | MASTER-SNAPSHOT-001 §6.1 E2 | EntitlementEvaluatorSpec(P)::계약·심사·개통·확인·통화 거절 순서; EntitlementSnapshotSpec(M)::Scope 경계에서 Site 이탈 |
| BR-BIZ-212 | MID 운영 중지와 MID TERMINATED는 CreatePayment 계약 변경 없이 NotEligible MERCHANT_SUSPENDED로 답하고, Business/Merchant/MID 구분은 내부 로그·감사에만 남긴다 | 확정 | 사용자 | D-MD-019, D-MS-002(c) | MASTER-SNAPSHOT-001 §6.2 | EntitlementEvaluatorSpec(P)::운영 중지 MERCHANT_SUSPENDED + 내부 scope |
| BR-BIZ-213 | 결제 허용 판정 순서는 Unavailable(Snapshot 없음·미지원·만료) → NotFoundOrForbidden(관계) → MERCHANT_SUSPENDED → CONTRACT_NOT_EFFECTIVE → Site 심사 → 개통·적용 확인 → 통화다 | 확정 | 사용자 | MASTER-SNAPSHOT-001 §6.1(순서 관례), D-GOV-010 ① | MASTER-SNAPSHOT-001 §6.1 | EntitlementEvaluatorSpec(P)::Unavailable 먼저, 관계 거절, 고정 순서 |
| BR-BIZ-214 | MASTER→PAYMENT 권리 채널은 봉투 HMAC-SHA256 서명(환경별 키, 저장소 미포함, 교체용 2키 동시 허용, 불일치·키 없음 거절) + 운영망 mTLS이며, 운영 키·mTLS는 LIVE 허용 전 별도 구성한다 | 확정 | 사용자 | D-MS-004 | MASTER-SNAPSHOT-001 §7 | EntitlementSettingsSpec(M)::HMAC-SHA256 서명; EntitlementRelaySpec(M)::유효 서명 전달(2키·mTLS 시험 없음) |
| BR-BIZ-215 | 결제 허용 입력(MID·개통·Site·Site 심사·통화·계약 Revision 승인 등)이 바뀌는 명령은 같은 MASTER TX에서 권리 revision을 올리고 Snapshot을 발행하며, 거절된 명령은 revision·Snapshot을 바꾸지 않는다 | 확정 | 기준 | MASTER-SNAPSHOT-001 §1 R9·R2, MERCHANT-OPS-002 review M-2 | MASTER-SNAPSHOT-001 §4.6 | MerchantEntitlementServiceSpec(M)::명령마다 revision +1·HIGH Snapshot, 거절은 변화 없음; EntitlementRevisionMatrixSpec(M)::내용이 바뀌면 같은 명령에서 revision 변경 |
| BR-BIZ-216 | 평상시 승인 요청마다 MASTER를 동기 조회하지 않고 PAYMENT 로컬 Snapshot + 만료 있는 lease로 판정하며, 만료·누락·확인 불가 버전은 신규 승인을 차단한다 | 확정 | 기준 | 초기 §4, MASTER-SNAPSHOT-001 R1·R3 | MASTER-SNAPSHOT-001 §3.3 | EntitlementEligibilitySpec(P)::미전파 SNAPSHOT_MISSING, lease 만료 SNAPSHOT_EXPIRED |
| BR-BIZ-217 | 권리 차단 버전은 늦게 도착한 과거 허용 이벤트로 되돌릴 수 없고, 차단 Snapshot 적용 ACK 뒤에는 옛 권리로 결제를 만들지 않는다 | 확정 | 기준 | 허용 §4.2, MASTER-SNAPSHOT-001 R2·R5 | MASTER-SNAPSHOT-001 §3.4·§3.5 | EntitlementEligibilitySpec(P)::차단 ACK 뒤 옛 권리 사용 없음 |

## 10. 관리 명령 권한·2인 승인·근거(MERCHANT-OPS)

| ID | 규칙 | 상태 | 출처 | 근거 | 적용 명세 | 검증 |
|---|---|---|---|---|---|---|
| BR-BIZ-230 | 등록(Business·Merchant·Site·계약 초안·CSA)과 UNDER_REVIEW로 남는 등록은 OPERATOR 1인이고, 권리를 넓히는 명령(계약 승인·첫 Default MID·결제수단 개통 승인·Site 적용 확인·Site 심사 APPROVED·통화 활성화·Route 개통 승인·한도 상향·수수료/정산 정책 배정·재개)은 2인(요청자≠승인자)이며, 안전 방향(중지·철회·종료)은 1인 즉시다 | 확정 | 사용자 | D-MOPS-004, D-MOPS-007 ③ | MERCHANT-OPS-002 §2·§9.12 | MerchantContractApprovalDomainSpec(A)::2-TX OPERATOR 요청·APPROVER 승인; MerchantRegistrationServiceSpec(A)::VIEWER·APPROVER·SECURITY_ADMIN 등록 403 |
| BR-BIZ-231 | 2인 승인 명령은 MASTER도 승인 근거(요청자·승인자·승인 ID·시각)를 저장하고 요청자≠승인자를 재확인하며, 위반·승인 ID 재사용·실행 기한 경과는 저장된 거절이다 | 확정 | 사용자 | D-MOPS-007 ① | MERCHANT-OPS-002 §9.3 | ApprovalEvidenceSpec(M)::같은 행위자 APPROVAL_SAME_ACTOR, 창·만료; ApprovedCommandAtomicitySpec(M)::같은 행위자·창 위반·approvalId 재사용 저장 |
| BR-BIZ-232 | 계약 승인·첫 MID 발급(그리고 B3 개통 승인류) 2인 요청은 업무 근거 참조가 필수이며 재매입 evidence_ref와 같은 형식(자유 문구 불가, 카드번호 모양 거부)이고 MASTER 승인 근거 행·지문에 포함한다 | 확정 | 사용자 | D-MOPS-008 ① | MERCHANT-OPS-002 §9.3·§9.15 | MerchantContractApprovalDomainSpec(A)::근거 필수·카드번호 모양 거부; MerchantOpsApprovalServiceSpec(A)::근거 빈 값 400 |
| BR-BIZ-233 | 업무 근거 참조는 APPROVER와 요청자만 별도로 조회할 수 있고 조회마다 감사하며, 승인 상세에는 근거가 없다 | 확정 | 사용자 | D-MOPS-008 ① | MERCHANT-OPS-002 §9.7 | MerchantOpsApprovalServiceSpec(A)::요청자·APPROVER만 근거 조회, 조회마다 감사 |
| BR-BIZ-234 | 업무 근거 참조는 LIVE 전에 원천(계약 문서·심사 기록) 대조가 동작해야 하며, 그 전에는 LIVE에서 2인 명령을 열지 않는다 | 확정 | 사용자 | MERCHANT-OPS-002 L-15·L-13(LIVE Gate 메모), D-GOV-010 ① | MERCHANT-OPS-002 §12 | 없음 |
| BR-BIZ-235 | ADMIN→MASTER 가맹점 등록·개통 명령은 조회와 같은 키(ADMIN_SERVICE)로 서명하고 별도 조작 키·권한을 두지 않는다(유출 위험 수용, 2인 승인·멱등·감사는 그대로) | 확정 | 사용자 | D-MOPS-005 | MERCHANT-OPS-002 §3.1 | MerchantOperationsApiSpec(M)::무서명·다른 키 401; MerchantOpsApiSpec(M)::ADMIN_SERVICE만 허용 |
| BR-BIZ-236 | 1인 등록 명령의 ADMIN 감사는 MASTER 호출 전 시도와 결과 두 번 남기며, 등록번호가 오간 모든 시도(성공·중복·403·형식 오류)를 감사한다 | 확정 | 사용자 | D-MOPS-006 ②④ | MERCHANT-OPS-002 §6 | MerchantRegistrationServiceSpec(A)::REQUESTED → MASTER → 결과 행; BusinessProfileServiceSpec(A)::create 위반 brn=INVALID 감사 |
| BR-BIZ-237 | 관리 명령은 같은 요청키·같은 내용이면 저장된 결과(업무 거절 포함)를 재생하고, 같은 키·다른 내용은 충돌이다 | 확정 | 기준 | CLAUDE.md 핵심 규칙, MASTER-DOMAIN-001 §3.2 | MASTER-DOMAIN-001 §3.2 | MerchantOnboardingServiceSpec(M)::같은 키 재생, 다른 내용 IdempotencyKeyReused; BusinessProfileApiSpec(M)::같은 키 다른 본문 409 |
| BR-BIZ-238 | Demo seed의 근거 없는 승인 경로는 행위자 system:demo-seed·Demo 모드에서만 허용하고 운영에서는 설정 관문·ArchUnit으로 막는다 | 확정 | 사용자 | D-MOPS-008 ② | MERCHANT-OPS-002 §9.3, DEMO-SEED-001 §4.6 | ApprovedCommandAtomicitySpec(M)::seed 경로 허용, 다른 행위자·LIVE 거절; DemoSeedModeGateSpec(M)::DEMO 외 모드 exit 3 |

## 11. 사람용 식별자·내부 키 노출

| ID | 규칙 | 상태 | 출처 | 근거 | 적용 명세 | 검증 |
|---|---|---|---|---|---|---|
| BR-BIZ-250 | 내부 키(biz_·mer_·site_·ctr_·csa_·act_·apr_ 등)는 시스템 안에서 유지하고 관리자 화면에 표시하지 않으며, 사람에게는 사람용 값(가맹점 코드·상호·사업자등록번호·채널 식별값·종류명)으로 보인다 | 확정 | 사용자 | D-ADMIN-UI-004 ③, D-MCODE-003, D-ADMIN-UI-005, D-ADMIN-UI-010 ③ | MERCHANT-IA-001, MERCHANT-CODE-001 §5.6 | MerchantsScreen.iaB4.test.tsx(F)::모든 탭 내부 키 0; WorkspaceShell.test.tsx(F)::mer_/biz_ 없음 |
| BR-BIZ-251 | Site·계약에 사람용 코드를 시스템이 자동 발급하며 형식은 site-<가맹점코드>-NN / ctr-<가맹점코드>-NN이다 | 확정 | 사용자 | D-ADMIN-UI-005, Q-SC-1, Q-SC-4 | docs/repository/SITE-CONTRACT-CODE-001-SITE-CONTRACT-CODE.md §3.1 | 없음(미구현) |
| BR-BIZ-252 | Site·계약 코드는 MASTER 전체에서 하나(TEST·LIVE 공통)이고 발급 후 불변·재사용 금지(종료 Site·철회 계약 번호 포함)이며, 가맹점 코드가 나중에 바뀌어도 이미 발급된 코드는 발급 당시 값을 유지한다 | 확정 | 사용자 | D-ADMIN-UI-007 ①②, Q-SC-2·3·5 | SITE-CONTRACT-CODE-001 §3.5 | 없음(미구현) |
| BR-BIZ-253 | 서비스 계약(CSA)은 코드를 발급하지 않고 '<계약 코드> · 서비스 종류'로 표시한다 | 확정 | 사용자 | D-ADMIN-UI-007 ③, Q-SC-6 | SITE-CONTRACT-CODE-001 §2 | 없음(미구현) |
| BR-BIZ-254 | Site·계약 코드는 외부 연동(웹훅·결제 응답)·정산서·Snapshot에 노출하지 않으며 외부 Site 식별은 merchantSiteId(site_<ULID>) 그대로다 | 확정 | 사용자 | D-ADMIN-UI-007 ④, Q-SC-7 | SITE-CONTRACT-CODE-001 §6 | 없음(미구현) |
| BR-BIZ-255 | 가맹점 API 연동에 필요한 merchantSiteId는 가맹점 상세 한 곳에만 표시한다 | 확정 | 사용자 | Q-SC-8 | SITE-CONTRACT-CODE-001 §5.2 | 없음(미구현) |
| BR-BIZ-256 | Site·계약 대상의 감사·승인 기록 저장값은 내부 키를 유지하고 화면은 MASTER 라벨 읽기로 코드를 보여 준다(새 등록 감사 detail에 code= 추가) | 확정 | 사용자 | D-ADMIN-UI-007 ⑤, Q-SC-9 | SITE-CONTRACT-CODE-001 §5.3 | 없음(미구현) |
| BR-BIZ-257 | 가맹점 등록 화면은 Site·계약을 채널·채널 식별값·계약 초안 표시로만 보여 준다 | 대체됨→BR-BIZ-251 | 사용자 | D-ADMIN-UI-005(같은 날 재질문으로 대체) | — | — |

## 12. 사업자 계약 접수(MERCHANT-FLOW-001)

FLOW-1(접수 건 읽기 전용 섹션·V19/V20)은 병합 완료(FLOW1-gate2 PASS)다. 아래 행의 검증 칸 연결은 아직 하지 않았고(검증 `없음` 그대로 — 연결은 해당 배치 게이트 때), 생성·전이 명령은 FLOW-2(rev 0.4 — 2a~2d)에서 구현한다.

| ID | 규칙 | 상태 | 출처 | 근거 | 적용 명세 | 검증 |
|---|---|---|---|---|---|---|
| BR-BIZ-270 | 사업자 아래 MASTER 소유 '계약 접수 건'(사업자 1:N)을 두며, 가맹점 단위 계약 Revision·2인 승인·MID 발급·결제 권리는 그대로이고 접수 건은 결제 권리·정산·Snapshot에 효과가 없다 | 확정 | 사용자 | D-FLOW-001 ① | docs/repository/MERCHANT-FLOW-001-BUSINESS-CONTRACT-FLOW.md §4A.1·§4A.2 | 없음 |
| BR-BIZ-271 | 접수 건 상태는 상담 중·계약서 접수(열린 건)와 계약 완료·계약 불가·계약 해지(종결)이며, 허용 전이는 상담 중→계약서 접수, 계약서 접수→상담 중(되돌리기), 계약서 접수→계약 완료, 상담 중→계약 불가, 계약서 접수→계약 불가, 계약 완료→계약 해지뿐이다(상담 중→계약 완료 직접 전이 거절) | 대체됨→BR-BIZ-338 | 사용자 | D-FLOW-001 ①, D-FLOW-003 ①, D-FLOW-005 ① → D-GOV-018 ②ⓑ | — | — |
| BR-BIZ-272 | 종결은 되돌리지 못하며 다시 진행하려면 새 접수 건을 만든다(과거 건은 지우지 않음) | 확정 | 사용자 | D-FLOW-001 ② | MERCHANT-FLOW-001 §4A.3 | 없음 |
| BR-BIZ-273 | 접수 건 상태 변경은 운영자 1인이며 모든 전이를 감사·이력으로 남긴다 | 확정 | 사용자 | D-FLOW-001 ② | MERCHANT-FLOW-001 §4A.3 | 없음 |
| BR-BIZ-274 | 계약 완료 전이에는 계약서 수령 근거 참조(업무 근거 참조 형식, 자유 문구 불가, 카드번호 패턴 거부)가 필수이고 계약서 파일은 받지 않는다 | 확정 | 사용자 | D-FLOW-001 ②, D-FLOW-003 ⑨ | MERCHANT-FLOW-001 §4A.4 | 없음 |
| BR-BIZ-275 | 계약서 수령 근거 참조는 사업자 조회 역할 전체(OPERATOR·APPROVER)에 원문으로 보이고 사업자 상세 열람 감사에 포함된다 | 확정 | 사용자 | D-FLOW-004 ④ | MERCHANT-FLOW-001 §4A.4 | 없음 |
| BR-BIZ-276 | 계약 불가·계약 해지·되돌리기에는 사유가 필수(1~200자, 카드번호 패턴 거부, 이력에 원문)이고 해지 근거 참조는 선택이다 | 대체됨→BR-BIZ-339 | 사용자 | D-FLOW-004 ②, D-FLOW-005 ② → D-GOV-018 ②ⓑ | — | — |
| BR-BIZ-277 | 사업자당 열린 접수 건은 하나 이하이고, 계약 완료 건이 있으면 새 접수를 거절한다(해지 뒤에만 새 접수) | 대체됨→BR-BIZ-318 | 사용자 | D-FLOW-003 ①, D-FLOW-004 ① → D-GOV-014 ① | — | — |
| BR-BIZ-278 | 사업자 DRAFT에서도 접수 건을 만들고 계약 완료까지 진행할 수 있다 | 확정 | 사용자 | D-FLOW-003 ①, D-FLOW-004 ① | MERCHANT-FLOW-001 §4A.3 | 없음 |
| BR-BIZ-279 | 새 가맹점 등록은 사업자 REGISTERED이고 그 사업자의 (최신) 접수 건이 계약 완료일 때만 허용한다(기존 가맹점의 후속 명령은 접수 건을 보지 않는다) | 대체됨→BR-BIZ-320 | 사용자 | D-FLOW-001 ①, D-BIZ-001 → D-GOV-013 ①, D-GOV-014 ① | — | — |
| BR-BIZ-280 | 관문의 "최신 접수 건"은 사업자 안 생성 순번이 가장 큰 건이다 | 대체됨→BR-BIZ-319 | 적용 | MERCHANT-FLOW-001 §4A.5 리뷰 m-3 → D-GOV-011 ①, D-GOV-014 ① | — | — |
| BR-BIZ-281 | 계약 해지는 기록만 한다 — 새 가맹점 등록만 막고 기존 가맹점의 결제·계약·MID·Snapshot은 바꾸지 않으며 '연결 가맹점 n개 — 개별 중지/철회 필요'를 안내한다(연쇄는 MASTER-LIFECYCLE-001) | 대체됨→BR-BIZ-321 | 사용자 | D-FLOW-003 ② → D-GOV-013 ②, D-GOV-018 ②ⓑ | — | — |
| BR-BIZ-282 | 기존 사업자는 모두 '계약 완료(이관)' 접수 건으로 이관한다(근거 참조·계약 담당자 없음 허용은 이관 건만) | 확정 | 사용자 | D-FLOW-001 ② | MERCHANT-FLOW-001 §4A.9 | 없음 |
| BR-BIZ-283 | 사업자에 효력 있는 수수료율을 두지 않는다 — 요율은 현행 정책 배정(2인)·원승인 Snapshot이고, 사업자 화면 집계는 SETTLEMENT-CONTRACT-001 뒤 읽기 전용이다 | 대체됨→BR-BIZ-322 | 사용자 | D-FLOW-001 ③ → D-GOV-014 ① | — | — |
| BR-BIZ-284 | 접수 항목: 접수일(KST 달력 날짜, 기본 오늘, 미래 불가), 접수 경로 고정 목록(직접 영업·전화·홈페이지·영업대행사·기타), 영업대행사는 경로가 '영업대행사'일 때만 필수, 계약 담당자(관리자 계정) 필수, 희망 서비스 = 카드 인증 결제(선택 가능)·카드 키인·가상계좌('준비 전') | 확정 | 사용자 | D-FLOW-003 ③⑤, D-FLOW-004 ③ | MERCHANT-FLOW-001 §4A.6 | 없음 |
| BR-BIZ-285 | 계약 담당자는 ACTIVE OPERATOR 계정만 고를 수 있다 | 확정 | 사용자 | MERCHANT-FLOW-001 §4A.6(구현 관례), D-GOV-010 ① | MERCHANT-FLOW-001 §4A.6 | 없음 |
| BR-BIZ-286 | 희망 서비스는 체크 기록만이며 효력이 없다(실제 서비스는 가맹점 계약 승인·개통에서 정함) | 확정 | 사용자 | D-FLOW-003 ③ | MERCHANT-FLOW-001 §4A.6 | 없음 |
| BR-BIZ-287 | 접수 항목(경로·대행사·담당자·희망 서비스)과 접수일은 열린 건에서만 OPERATOR 1인이 수정하고 이력을 남기며, 접수일 수정은 사유 필수·미래 불가다 | 확정 | 사용자 | D-FLOW-007 ④, D-FLOW-009 ① | MERCHANT-FLOW-001 §4A.3 | 없음 |
| BR-BIZ-288 | 영업대행사는 MASTER 기준 목록(이름·사용/중지 상태만, 수수료·정산 없음)이며 등록·이름 수정·중지는 OPERATOR 1인 + 이력, 삭제 없음, 이름 UNIQUE, 중지 대행사는 새 접수에서 선택 불가(기존 표시 유지)다 | 확정 | 사용자 | D-FLOW-003 ⑤, D-FLOW-005 ④ | MERCHANT-FLOW-001 §4A.7 | 없음 |
| BR-BIZ-289 | 담보는 참고 기록만이다 — 효력 없음(선지급·지급 판단에 쓰지 않음), 운영자 1인, 이력, 화면에 '참고 기록 — 선지급·지급 판단에 쓰이지 않음'을 표시한다 | 확정 | 사용자 | D-FLOW-003 ④ | MERCHANT-FLOW-001 §4A.8 | 없음 |
| BR-BIZ-290 | 담보 참고 기록은 사업자 하위 증권별 여러 건(보증보험사·증권번호·금액(정수, 원)·KRW 고정·시작일·만기일)이고 정정은 새 행, 해지·반환은 새 행으로 종료일 + 사유, 만기 알림은 없다 | 확정 | 사용자 | D-FLOW-005 ⑤, D-FLOW-007 ⑥ | MERCHANT-FLOW-001 §4A.8 | 없음 |
| BR-BIZ-291 | 현재 증권 기록 사이에 (보증보험사, 증권번호)가 같으면 거절한다 | 확정 | 사용자 | MERCHANT-FLOW-001 §4A.8 리뷰 MINOR-C, D-GOV-010 ① | MERCHANT-FLOW-001 §4A.8 | 없음 |
| BR-BIZ-292 | 업종분류(직접 입력 1~50자, 빈 값 허용)와 가상자산 취급 여부(예/아니오/미확인, 기본 미확인)는 표시용이며 효력이 없고, 변경은 운영자 1인 + 사유 필수 + 이력이다. 가맹점 등급은 쓰지 않는다 | 확정 | 사용자 | D-FLOW-003 ⑥, D-FLOW-005 ③ | MERCHANT-FLOW-001 §4A.10 | 없음 |
| BR-BIZ-293 | 영중소 등급·상점/카드사 그룹은 지금 두지 않는다 | 확정 | 사용자 | D-FLOW-003 ⑦ | MERCHANT-FLOW-001 §4A.13 | 없음 |
| BR-BIZ-294 | KYC로 대표자 생년월일(대표자마다)과 실소유자('대표자와 같음' 기본, 다르면 이름·생년월일·지분율, 최대 4명)를 수집하며 성별·국적·영문 이름·대표자 본인 지분율은 받지 않는다 | 확정 | 사용자 | D-FLOW-001 ④, D-FLOW-002 ②③, D-FLOW-003 ⑪, D-FLOW-007 ③ | MERCHANT-FLOW-001 §4A.11 | 없음 |
| BR-BIZ-295 | 실소유자 지분율은 0.01~100.00이고 합이 100 이하이며, 25%는 입력 거부 기준이 아닌 안내 기준이다 | Demo값 | 사용자 | D-FLOW-002 ③, D-FLOW-005 ⑦ | MERCHANT-FLOW-001 §4A.11 | 없음 |
| BR-BIZ-296 | KYC 입력·변경은 OPERATOR 1인 + 사유 필수이며 등록 완료(REGISTERED)의 필수 조건이 아니다 | 확정 | 사용자 | D-FLOW-005 ⑦ | MERCHANT-FLOW-001 §4A.11 | 없음 |
| BR-BIZ-297 | 대표자 생년월일·실소유자는 마스킹 표시(생년월일 ****-**-**, 실소유자 이름 홍**, 지분율 비마스킹)하고 원문 조회는 별도 권한·사유(카드번호 패턴 거부)·직전 재인증·조회마다 감사이며, 원문 조회 1회 = 사업자 하나의 KYC 현재 값 전체(감사 1행)다 | 확정 | 사용자 | D-FLOW-002 ①, D-FLOW-005 ⑥⑧, D-FLOW-008 ③ | MERCHANT-FLOW-001 §4A.11 | 없음 |
| BR-BIZ-298 | UNMASK 권한은 Demo seed 계정에 미리 주지 않고 SECURITY_ADMIN이 기존 2인 역할 부여 절차로 준다 | 확정 | 사용자 | D-FLOW-005 ⑧ | MERCHANT-FLOW-001 §4A.11 | 없음 |
| BR-BIZ-299 | 마스킹된 KYC 수정은 입력한 칸만 바꾸고(빈 칸 유지), 수정 화면에 원문을 채우지 않으며, 등록된 값 지우기는 칸마다 사유 필수이고 과거 값은 이력으로 저장만 한다 | 확정 | 사용자 | D-FLOW-008 ①, D-FLOW-009 ② | MERCHANT-FLOW-001 §4A.11 | 없음 |
| BR-BIZ-300 | 대표자 이름 수정·순서 변경에도 같은 사람이면 생년월일을 유지하고(대표자 안정 식별자), 대표자를 지우고 새 사람을 추가하면 새로 입력한다 | 확정 | 사용자 | D-FLOW-008 ② | MERCHANT-FLOW-001 §4A.11 | 없음 |
| BR-BIZ-301 | KYC 현재 값·마스킹 표시·원문 조회는 현재 대표자 행만 대상으로 하고 종료된 대표자 행은 저장만 하며 응답하지 않는다 | 확정 | 사용자 | D-FLOW-009 Coordinator 적용 메모(3차 리뷰 MAJOR-3), D-GOV-003 ④, D-GOV-010 ② | MERCHANT-FLOW-001 §4A.11 | 없음 |
| BR-BIZ-302 | KYC 보관·파기 기간은 LIVE 전에 정하고 그때까지 파기 기능이 없다(Demo는 지금 수집) | 확정 | 사용자 | D-FLOW-002 ④ | MERCHANT-FLOW-001 §4A.11 | 없음 |
| BR-BIZ-303 | 사업자 메모는 추가만 가능(ADMIN 소유 append-only, 종류 고정 일반·상담·계약·리스크, 1~1,000자, 카드번호 패턴 거부)이며 종료 사업자에도 허용한다 | 확정 | 사용자 | D-FLOW-003 ⑧, D-FLOW-004 ③, D-FLOW-007 ⑤ | MERCHANT-FLOW-001 §4A.12 | 없음 |
| BR-BIZ-304 | 저장(또는 전이) 한 번에 공통 '사유 및 비고' 칸 하나를 두며, 그 저장에 사유 필수 항목이 하나라도 있으면 필수, 없으면 선택이다 | 확정 | 사용자 | D-FLOW-006 | MERCHANT-FLOW-001 §4A.3a | BusinessesScreen.bizNorm002.test.tsx(F)::칸 이름 '사유 및 비고'(중요정보 변경 — 필수)·'사유 및 비고(선택)'(일반정보만), '변경 사유' 이름 없음 (BIZ-NORM-002 — 칸 이름만, 필수 규칙 시험은 기존 BusinessProfileFormScreen.test·iaB5 — 리뷰 APPROVED·FULL NORM2-gate1 PASS(bdf4e42)) |
| BR-BIZ-305 | 공통 '사유 및 비고' 칸 전체에 항상 카드번호 패턴 검사를 적용한다(기존 사업자 중요정보 사유 포함, 새 저장부터) | 확정 | 사용자 | D-FLOW-007 ①, Q-PII-6 | MERCHANT-FLOW-001 §4A.3a, BUSINESS-PROFILE-001 §4.2 `BusinessChangeReason`, PII-MASKING-POLICY §4.4 | BusinessProfileRulesSpec(M)::공통 벡터 양성 10 CARD_NUMBER_PATTERN·음성 6 통과, 문자 규칙 먼저; BusinessProfileRequestParserSpec(M)::update·complete 사유 CARD_NUMBER_PATTERN; BusinessProfileApiSpec(M)::400 값 없음·admin_request·이력 0행·version 불변; BusinessProfileServiceSpec(A)::MASTER 미호출 400·정본 containsCardNumber와 벡터 일치; MasterBusinessGatewaySpec(A)::MASTER 400 code 수용; businessProfile.test.ts(F)::reasonError 공통 벡터·안내 문구 (SEC-BIZ-001 — 리뷰 APPROVED·FULL SEC-gate1 PASS·Demo 확인(439fa1a). 사업자 중요정보 사유에 적용 — 새 섹션 칸은 FLOW-2) |
| BR-BIZ-306 | KYC·리스크 표시·담보는 섹션별로 따로 저장한다(섹션 저장 1회 = MASTER 명령·TX 1개) | 확정 | 사용자 | D-FLOW-007 ② | MERCHANT-FLOW-001 §4A.3a | 없음 |
| BR-BIZ-307 | 기존 대표자·담당자(= 사업자 담당자 — BR-BIZ-403) 개인정보 표시는 현행(원문) 유지한다 | 확정 | 사용자 | D-FLOW-003 ⑩ | MERCHANT-FLOW-001 §4A.13 | BusinessReaderSpec(M)::상세 원문 개인정보(현행) |
| BR-BIZ-308 | 대표자 생년월일·국적·지분·실소유자 등 AML/KYB 자료는 최초 등록 화면에서 받지 않는다 | 대체됨→BR-BIZ-294 | 기준 | POL POL-003 → D-FLOW-001 ④ | — | — |

## 13. 사업자 계약·새 가맹점 등록 자격(MERCHANT-FLOW-001 FLOW-2·3, GOV-MER-ELIG-001)

정본 후보 `docs/governance/GOV-MER-ELIG-001-MERCHANT-REGISTRATION-ELIGIBILITY.md` rev 0.3a §4의 변경안을 반영했다(2026-11-26). BR-BIZ-324·326~334·340·344~347은 Coordinator 해석 제안이었고 D-GOV-021로 사용자가 그대로 확정했다(근거 칸의 [해석 I…]은 끌어낸 경로 표시). §12의 BR-BIZ-271·276·277·279·280·281·283은 이 절의 행으로 대체됐다. 적용 명세의 MERCHANT-FLOW-001 절은 rev 0.4 기준이다. 구현 전이라 검증은 모두 `없음`이다.

| ID | 규칙 | 상태 | 출처 | 근거 | 적용 명세 | 검증 |
|---|---|---|---|---|---|---|
| BR-BIZ-313 | 사업자 아래 MASTER 소유 '사업자 계약'을 계약 접수 건과 분리해 두며, 유효 축은 유효·정지·해지·만료이고, 결제 권리·정산·Snapshot에 효과가 없다(결제 허용은 가맹점 계약 Revision 승인 2인) | 확정 | 사용자 | D-GOV-013 ① | docs/repository/MERCHANT-FLOW-001-BUSINESS-CONTRACT-FLOW.md §4A.1·§4A.2, GOV-MER-ELIG-001 §1 | 없음 |
| BR-BIZ-314 | 사업자 계약은 접수 건의 계약 완료 전이 때 만들거나 갱신한다 | 확정 | 사용자 | D-GOV-013 ① | MERCHANT-FLOW-001 §4A.3 | 없음 |
| BR-BIZ-315 | 사업자당 동시에 유효한 사업자 계약은 1개이고, 한 계약에 서비스 종류 여러 개를 담을 수 있다(현재 카드 PG 결제 하나) | 확정 | 사용자 | D-GOV-014 ① | GOV-MER-ELIG-001 §1 | 없음 |
| BR-BIZ-316 | 계약 변경·갱신은 같은 계약의 새 버전이며 새 버전은 승인 시점이 아니라 효력 시작 시점부터 적용된다 | 확정 | 사용자 | D-GOV-014 ① | GOV-MER-ELIG-001 §2.3 | 없음 |
| BR-BIZ-317 | 사업자 계약 버전별 유효기간은 겹치지 않으며 버전 이력을 보존한다 | 확정 | 사용자 | D-GOV-014 ① | GOV-MER-ELIG-001 §2.3 | 없음 |
| BR-BIZ-318 | 사업자당 열린 접수 건은 하나 이하이고, 유효한 사업자 계약이 있으면 변경 접수만 허용한다(범위는 BR-BIZ-325) | 확정 | 사용자 | D-GOV-014 ①(D-FLOW-004 ① 변경), D-FLOW-003 ① | MERCHANT-FLOW-001 §4A.3 | 없음 |
| BR-BIZ-319 | 변경 심사가 진행 중이거나 반려되어도 기존 사업자 계약은 유효를 유지하며, 관문은 '최신 접수 건'이 아니라 사업자 계약의 현재 유효 상태로 판정한다 | 확정 | 사용자 | D-GOV-014 ①, D-GOV-011 ① | MERCHANT-FLOW-001 §4A.5 | 없음 |
| BR-BIZ-320 | 새 가맹점 등록은 사업자 ACTIVE·REGISTERED이고 그 사업자의 현재 유효한 사업자 계약과 그 서비스 범위에 해당할 때만 허용하며, 접수 건의 진행 상태는 판정 입력이 아니다 | 확정 | 사용자 | D-GOV-013 ①, D-GOV-014 ①, D-BIZ-001, D-MD-006 | MERCHANT-FLOW-001 §4A.5 | 없음 |
| BR-BIZ-321 | 사업자 계약 해지·정지·만료는 새 가맹점 등록만 막고, 기존 가맹점의 신규 승인·취소·매입·정산·지급·계약·MID·Snapshot은 바꾸지 않으며 '연결 가맹점 n개 — 개별 중지/철회 필요'를 안내한다(연쇄는 MASTER-LIFECYCLE-001) | 확정 | 사용자 | D-GOV-013 ②, D-FLOW-003 ② | MERCHANT-FLOW-001 §4A.3 | 없음 |
| BR-BIZ-322 | 사업자 계약은 수수료율·정산주기 등 가맹점 운영 조건과 구분하며, 사업자와 사업자 계약에 효력 있는 수수료율을 두지 않는다 — 요율은 현행 정책 배정(2인)·원승인 Snapshot이고, 사업자 화면 집계는 SETTLEMENT-CONTRACT-001 뒤 읽기 전용이다 | 확정 | 사용자 | D-FLOW-001 ③, D-GOV-014 ① | MERCHANT-FLOW-001 §4A.6 | 없음 |
| BR-BIZ-323 | 서비스 범위 변경·계약 해지가 기존 가맹점의 신규 승인·취소·매입·정산에 주는 영향은 별도 정책으로 정하며 그 전에는 BR-BIZ-321을 적용한다 | 확정 | 사용자 | D-GOV-014 ① | GOV-MER-ELIG-001 §7 F-1 | 없음 |
| BR-BIZ-324 | 접수 건 종류는 신규·변경이며, 신규 계약 완료는 사업자 계약과 버전 1을, 변경 계약 완료는 같은 계약의 새 버전을 만든다 | 확정 | 사용자 | D-GOV-021, [해석 I02] ← D-GOV-013 ①, D-GOV-014 ①, D-GOV-018 ①ⓔ | MERCHANT-FLOW-001 §4A.3 | 없음 |
| BR-BIZ-325 | 접수 종류 판정의 '사업자 계약 있음'은 효력 전·유효·정지이고 이때는 변경 접수만 허용하며, 없음·해지·만료이면 신규 접수만 만든다 | 확정 | 사용자 | D-GOV-018 ①ⓔ, D-GOV-014 ① | MERCHANT-FLOW-001 §4A.3 | 없음 |
| BR-BIZ-326 | 정지 중 새 버전이 생겨도 정지는 해제되지 않는다 | 확정 | 사용자 | D-GOV-021, [해석 I04b] ← D-GOV-013 ① | GOV-MER-ELIG-001 §2.2 | 없음 |
| BR-BIZ-327 | 효력 시작 전인 사업자 계약은 유효가 아니므로 새 가맹점 등록을 허용하지 않는다 | 확정 | 사용자 | D-GOV-021, [해석 I05] ← D-GOV-014 ① | MERCHANT-FLOW-001 §4A.5 | 없음 |
| BR-BIZ-328 | 관문의 서비스 범위 판정은 적용 중 버전 범위에 카드 PG 결제가 있는지로 한다 | 확정 | 사용자 | D-GOV-021, [해석 I06] ← D-GOV-014 ① | MERCHANT-FLOW-001 §4A.5 | 없음 |
| BR-BIZ-329 | 버전 범위는 서비스 종류 하나 이상이고 버전 내용(범위·기간)은 저장 뒤 바꾸지 않는다(닫는 기록만 덧붙임) | 확정 | 사용자 | D-GOV-021, [해석 I07] ← D-GOV-014 ①, D-GOV-018 ①ⓒ | GOV-MER-ELIG-001 §2.3 | 없음 |
| BR-BIZ-330 | 희망 서비스는 사업자 계약 범위와 다른 값이며 자동 복사하지 않는다 | 확정 | 사용자 | D-GOV-021, [해석 I08] ← D-GOV-014 ①, D-FLOW-003 ③ | MERCHANT-FLOW-001 §4A.6 | 없음 |
| BR-BIZ-331 | 관문 판정과 사업자 계약 명령은 사업자 행 잠금 뒤 같은 MASTER 로컬 TX에서 잠금 뒤 시각으로 한다 | 확정 | 사용자 | D-GOV-021, [해석 I09] ← MERCHANT-FLOW-001 §4A.5 | MERCHANT-FLOW-001 §4A.5 | 없음 |
| BR-BIZ-332 | 사업자 DRAFT에서도 계약 완료로 사업자 계약을 만들 수 있다(가맹점 등록은 REGISTERED 관문이 막음) | 확정 | 사용자 | D-GOV-021, [해석 I10] ← BR-BIZ-278, D-GOV-013 ① | MERCHANT-FLOW-001 §4A.3 | 없음 |
| BR-BIZ-333 | 변경 접수가 열린 동안 사업자 계약이 해지·만료되면 그 접수 건의 계약 완료 전이는 거절하고 계약 불가로만 닫는다 | 확정 | 사용자 | D-GOV-021, [해석 I11] ← D-GOV-014 ①, D-GOV-018 ①ⓓ (리뷰 m-3) | MERCHANT-FLOW-001 §4A.3 | 없음 |
| BR-BIZ-334 | 기존 사업자의 이관 접수 건마다 사업자 계약·버전 1(이관, 범위 카드 PG 결제)을 만든다 | 확정 | 사용자 | D-GOV-021, [해석 I12] ← BR-BIZ-282, D-GOV-018 ①ⓕ | MERCHANT-FLOW-001 §4A.9 | 없음 |
| BR-BIZ-335 | 사업자 계약 버전 시작일은 필수이고 소급할 수 없으며(KST 날짜), 종료일은 선택이고 종료일이 지나면 만료다 | 확정 | 사용자 | D-GOV-018 ①ⓐⓑ | GOV-MER-ELIG-001 §2.3 | 없음 |
| BR-BIZ-336 | 사업자 계약 버전 생성(계약 완료 전이)·정지·정지 해제·해지는 모두 OPERATOR 1인 + 근거·사유이다 | 확정 | 사용자 | D-GOV-018 ②ⓐ, D-GOV-022 ①(정지·정지 해제·해지의 '근거·사유' = 사유 필수 + 근거 참조 선택) | MERCHANT-FLOW-001 §4A.3, §4B.7 | BusinessContractCommandServiceSpec(M)::정지·정지 해제·해지 사유 필수·근거 선택 |
| BR-BIZ-337 | 가맹점 등록 때 근거 사업자 계약 ID·버전 번호를 등록 이력에 불변으로 기록하며, 이 기록은 판정에 사용하지 않는다 | 확정 | 사용자 | D-GOV-018 ③ | MERCHANT-FLOW-001 §4A.5 | 없음 |
| BR-BIZ-338 | 접수 건 상태는 상담 중·계약서 접수(열린 건)와 계약 완료·계약 불가(종결)이며, 허용 전이는 상담 중→계약서 접수, 계약서 접수→상담 중(되돌리기), 계약서 접수→계약 완료, 상담 중·계약서 접수→계약 불가뿐이다(상담 중→계약 완료 직접 전이 거절). 계약 해지는 사업자 계약 명령이다 | 확정 | 사용자 | D-GOV-018 ②ⓑ, D-FLOW-001 ①, D-FLOW-003 ①, D-FLOW-005 ① | MERCHANT-FLOW-001 §4A.3 | 없음 |
| BR-BIZ-339 | 접수 건의 계약 불가·되돌리기와 사업자 계약 해지에는 사유가 필수(1~200자, 카드번호 패턴 거부, 이력에 원문)이고 해지 근거 참조는 선택이다 | 확정 | 사용자 | D-GOV-018 ②ⓑ, D-FLOW-004 ②, D-FLOW-005 ② | MERCHANT-FLOW-001 §4A.3 | 없음 |
| BR-BIZ-340 | 기존 가맹점의 후속 명령(Site·계약·CSA·MID·개통)은 사업자 계약을 보지 않는다(CSA 범위 검사는 후속 F-2) | 확정 | 사용자 | D-GOV-021, [해석 I06b] ← BR-BIZ-279 괄호 원칙, D-BIZ-001 — Q-ELIG-2 ⑦ 후속 (리뷰 E-m1) | MERCHANT-FLOW-001 §4A.5 | 없음 |
| BR-BIZ-341 | 버전 기간 겹침은 새 버전 시작이 직전 버전을 닫는 기록으로 막고, 예정 버전은 계약당 하나만 둔다 | 확정 | 사용자 | D-GOV-018 ①ⓒ | GOV-MER-ELIG-001 §2.3 | 없음 |
| BR-BIZ-342 | 사업자 계약 해지·만료 뒤에는 같은 계약을 갱신하지 않고 신규 접수로 새 사업자 계약을 만든다 | 확정 | 사용자 | D-GOV-018 ①ⓓ | MERCHANT-FLOW-001 §4A.3 | 없음 |
| BR-BIZ-343 | 기존 사업자 이관 버전은 이관 시각 시작·종료일 없음이다 | 확정 | 사용자 | D-GOV-018 ①ⓕ | MERCHANT-FLOW-001 §4A.9 | 없음 |
| BR-BIZ-344 | 효력 전 사업자 계약도 정지·해지할 수 있다 | 확정 | 사용자 | D-GOV-021, [해석 I13] ← D-GOV-018 ②ⓐ(Q-ELIG-5 ⓐ 권장안 본문) | GOV-MER-ELIG-001 §2.2 | 없음 |
| BR-BIZ-345 | 예정 버전이 이미 있으면 변경 접수의 계약 완료 전이를 거절한다 | 확정 | 사용자 | D-GOV-021, [해석 I14] ← D-GOV-018 ①ⓒ | MERCHANT-FLOW-001 §4A.3 | 없음 |
| BR-BIZ-346 | 새 버전 시작일은 직전 버전 종료일(있으면) 이전 또는 같은 날이어야 한다(공백 금지 — 종료일 당일 포함 여부, 즉 종료 경계의 포함·제외는 구현 명세에서 정함) | 확정 | 사용자 | D-GOV-021, [해석 I15] ← D-GOV-018 ①ⓑⓒⓓ | GOV-MER-ELIG-001 §2.3, MERCHANT-FLOW-001 §4B.3 | 없음 |
| BR-BIZ-347 | 사업자 계약은 결제수단을 정하지 않는다 — 결제수단은 지금처럼 가맹점 MID의 결제수단 개통(2인)에서 정한다 | 확정 | 사용자 | D-GOV-021, [해석] ← D-GOV-014 ①('결제수단 등 운영 조건과 구분'), BR-BIZ-160·168 (리뷰 E-1) | MERCHANT-FLOW-001 §4A.6 | 없음 |

## 14. 사업자 중요정보 변경 승인(BIZ-CRIT-APPROVAL-001)

BIZ-CRIT-APPROVAL-001 §9.1(확정 행 — 사용자 결정 원문)·§9.2(제안 행 — Coordinator 해석·구현 관례, D-GOV-005 ④ 일괄 확인 대상)을 옮겼다. 규칙·상태·출처·근거 열은 명세 표 원문 그대로다. BR-BIZ-018(§1)은 대체됨→BR-BIZ-373·374·375. 사업자등록번호 불변은 새 행 없이 BR-BIZ-004 근거 열(D-GOV-016 ③). 중요정보 범위는 BR-BIZ-016·017·310 그대로.

| ID | 규칙 | 상태 | 출처 | 근거 | 적용 명세 | 검증 |
|---|---|---|---|---|---|---|
| BR-BIZ-373 | 등록 완료 사업자의 중요정보(범위 BR-BIZ-016·017·310) 변경은 OPERATOR 요청 + APPROVER 승인(직전 TOTP)의 2인이고 요청자 ≠ 승인자이며 MASTER도 근거를 재판정한다 | 확정 | 사용자 | D-GOV-016 ③, D-GOV-025 ④, D-ADMIN-003, D-MOPS-007 ① | BIZ-CRIT-APPROVAL-001 §3.1·§3.3·§4.1(§9.1) | BusinessCriticalChangeSpec(M)::§1.1 1인 수정은 사유가 있어도 2인 칸을 대신하지 못함; BusinessCriticalChangeServiceSpec(M)::등록 완료 상호 변경 + 사유 → APPROVAL_REQUIRED; BusinessCriticalChangeApiSpec(M)::APPROVAL_SAME_ACTOR 저장 거절; BusinessChangeApprovalServiceSpec(A)::요청 OPERATOR만, 요청자=승인자 SELF_APPROVAL, 잘못된 TOTP StepUpFailed |
| BR-BIZ-374 | 임시저장 사업자의 수정은 정정이 아니라 등록 정보 수정이며, 계약·가맹점 이력이 없으면 사업체 구분·법인등록번호를 포함해 OPERATOR 1인 + 사유·이력으로 수정한다. 정정·승인 정책은 등록 완료 이후부터 적용한다 | 확정 | 사용자 | D-GOV-026 ①③, D-GOV-025 ④ | BIZ-CRIT-APPROVAL-001 §1.1·§3.6(§9.1) | BusinessCriticalChangeSpec(M)::① 이력 없는 임시저장 구분 변경 1인 + 사유(근거 없음); BusinessCriticalChangeServiceSpec(M)::이력 없는 임시저장 → BUSINESS_CHANGE_APPROVAL_NOT_REQUIRED; BusinessProfileFormScreen.criticalChange.test.tsx(F)::SINGLE 임시저장 1인 |
| BR-BIZ-375 | 임시저장 사업자라도 사업자 계약이 있으면 중요정보 변경은 2인이다(범위 해석은 BR-BIZ-394) | 확정 | 사용자 | D-GOV-025 ④ **[유지: D-GOV-026 Coordinator 해석]** — 사용자 보고 — 이의 시 변경 대상(BR-BIZ-391과 함께) | BIZ-CRIT-APPROVAL-001 §1.1(§9.1) | BusinessCriticalChangeSpec(M)::§7.1 계약 이력 임시저장 상호 변경 → APPROVAL_REQUIRED; BusinessCriticalChangeServiceSpec(M)::계약 이력 임시저장 update·completeRegistration 같은 거절, 임시저장 유지 |
| BR-BIZ-376 | 일반정보 변경은 OPERATOR 1인 + 사유 선택 + 이력이다 | 확정 | 사용자 | D-GOV-016 ③ | BIZ-CRIT-APPROVAL-001 §1.1(§9.1) | BusinessCriticalChangeSpec(M)::general = SINGLE; BusinessProfileFormScreen.criticalChange.test.tsx(F)::APPROVAL 모드에서도 일반 변경은 저장(1인) |
| BR-BIZ-377 | 승인 실행 전까지 사업자 정보는 바뀌지 않는다 | 확정 | 사용자 | D-GOV-016 ③ | BIZ-CRIT-APPROVAL-001 §3.3(§9.1) | BusinessCriticalChangeServiceSpec(M)::제안은 사업자·하위 행·version·이력·Outbox 불변; BusinessProfileFormScreen.criticalChange.test.tsx(F)::승인 요청 성공 뒤 폼은 저장된 정보 |
| BR-BIZ-378 | 승인 요청 뒤 사업자가 바뀌면 그 요청은 무효다 | 확정 | 사용자 | D-ADMIN-003 | BIZ-CRIT-APPROVAL-001 §3.3·§4.1(§9.1) | BusinessChangeApprovalServiceSpec(A)::A 단계 version 변경·INACTIVE → INVALIDATED(TARGET_CHANGED) MASTER 미호출; BusinessCriticalChangeSpec(M)::base version 불일치 → BUSINESS_VERSION_CONFLICT; BusinessCriticalChangeConcurrencySpec(M)::실행 vs 1인 수정 하나만 |
| BR-BIZ-379 | 중요정보 변경의 요청·승인·반려와 변경 전후를 보존한다 | 확정 | 사용자 | D-GOV-016 ③ | BIZ-CRIT-APPROVAL-001 §3.7(§9.1) | BusinessCriticalChangeServiceSpec(M)::실행 이력 approvalId·proposalId·requester·approver·revalidation + EXECUTED 근거 행 같은 TX; BusinessChangeApprovalServiceSpec(A)::요청·EXECUTING·EXECUTED 감사(값 없음) |
| BR-BIZ-380 | 사업자 정보 변경은 기존 거래·정산·계약 이력을 소급 변경하지 않는다 | 확정 | 사용자 | D-GOV-016 ③ | BIZ-CRIT-APPROVAL-001 §3.8(§9.1) | BusinessCriticalChangeServiceSpec(M)::실행 성공 — 번호·계약·가맹점 행 불변 |
| BR-BIZ-381 | 사업자 중요정보 승인 정책은 Demo·TEST·LIVE가 같다 | 확정 | 사용자 | D-GOV-016 ③ | BIZ-CRIT-APPROVAL-001 §3.9(§9.1) | 없음 |
| BR-BIZ-382 | 모든 중요정보 변경에 기존 형식 업무 근거 참조가 필수다(임시저장 1인 등록 정보 수정은 BR-BIZ-391 참조) | 확정 | 사용자 | D-GOV-025 ① | BIZ-CRIT-APPROVAL-001 §3.5(§9.1) | BusinessChangeApprovalServiceSpec(A)::① 근거 누락·형식·카드번호 모양 400(MASTER 미호출); BusinessCriticalChangeApiSpec(M)::evidenceRef 누락 400; BusinessProfileFormScreen.criticalChange.test.tsx(F)::근거 참조 필수·형식 |
| BR-BIZ-383 | 재검증은 승인자가 근거와 변경 후 대표자·상호·사업자등록번호를 대조했다는 필수 확인이고 승인자·시각을 기록하며, 진위확인 상태는 바꾸지 않고 외부 진위확인 연동은 LIVE 전 조건이다 | 확정 | 사용자 | D-GOV-025 ① | BIZ-CRIT-APPROVAL-001 §3.5(§9.1) | BusinessChangeApprovalServiceSpec(A)::⑤ 대조 확인 없으면 TOTP 전 400, 같은 TOTP 뒤에 사용 가능; ApprovalsScreen.businessCriticalChange.test.tsx(F)::대조 체크 + 인증 코드 전 승인 비활성, revalidated=true |
| BR-BIZ-384 | 계약·가맹점 이력이 없는 등록 완료 사업자의 기존 값 있는 사업체 구분 변경·법인등록번호 변경·삭제는 2인 승인 정정이며, 첫 입력은 허용한다 | 확정 | 사용자 | D-GOV-025 ②, D-GOV-026 ③ | BIZ-CRIT-APPROVAL-001 §3.6(§9.1) | BusinessCriticalChangeSpec(M)::④ 접수만 있는 등록 완료 법인번호 변경 = 2인 정정, 첫 입력은 일반; BusinessProfileFormScreen.criticalChange.test.tsx(F)::ALLOWED_WITH_APPROVAL 정정 경고·승인 요청 |
| BR-BIZ-385 | 계약·가맹점 이력이 있으면 임시저장 여부와 관계없이 사업체 구분·법인등록번호를 직접 변경할 수 없다(첫 입력은 허용) | 확정 | 사용자 | D-GOV-026 ④ | BIZ-CRIT-APPROVAL-001 §3.6(§9.1) | BusinessCriticalChangeSpec(M)::② 이력 있는 임시저장 구분 변경 차단, ③ 해지 계약만 있는 등록 완료 차단; BusinessProfileFormScreen.criticalChange.test.tsx(F)::BLOCKED 구분·법인번호 잠금(첫 입력 열림) |
| BR-BIZ-386 | '계약·가맹점 이력 있음'은 사업자 계약(해지·만료 포함)이나 가맹점(종료 포함)이 한 번이라도 있었음을 뜻하고, 계약 접수 건만 있으면 이력 없음이다. BR-BIZ-325의 '사업자 계약 있음'과 다른 기준이다 | 확정 | 사용자 | D-GOV-026 ② | BIZ-CRIT-APPROVAL-001 §3.6(§9.1) | BusinessCriticalChangeServiceSpec(M)::사업자 잠금 뒤 이력 판정 — 접수만은 이력 없음, 이관 가맹점만은 이력; BusinessCriticalChangeSpec(M)::③ 해지 계약만 있어도 이력 |
| BR-BIZ-387 | 실제 사업자 주체 변경은 신규 사업자 등록 + 계약 절차로 처리한다 | 확정 | 사용자 | D-GOV-026 ⑥, D-GOV-016 ③ | BIZ-CRIT-APPROVAL-001 §3.6(§9.1) | BusinessProfileFormScreen.criticalChange.test.tsx(F)::BLOCKED 안내 문구(신규 등록 + 계약 절차) |
| BR-BIZ-388 | 이관 데이터의 식별정보 오류는 사업자 수정이 아니라 별도 데이터 정정 절차로 처리한다 | 확정 | 사용자 | D-GOV-026 ⑤ — MIGRATED-ID-CORRECTION-001(이 명세 범위 밖) | BIZ-CRIT-APPROVAL-001 §3.6·§11(§9.1) | 없음 |
| BR-BIZ-389 | 중요·일반이 섞인 한 저장은 통째로 승인 뒤 반영하고, 승인 대기 중 그 사업자의 다른 수정·등록 완료는 막으며 철회·반려·만료 뒤 허용한다 | 확정 | 사용자 | D-GOV-025 ③ | BIZ-CRIT-APPROVAL-001 §3.4(§9.1) | BusinessCriticalChangeSpec(M)::섞인 저장은 가장 강한 칸, 섞인 제안은 일반 항목까지 함께 반영; BusinessProfileServiceSpec(A)::대기 중 수정·등록 완료 409 BUSINESS_CHANGE_PENDING(MASTER 미호출); BusinessChangeApprovalHttpSpec(A)::대기 중 PUT 409 |
| BR-BIZ-390 | '법인명'은 법인 사업자의 상호다 | 제안 | 적용 | [해석] D-GOV-016 ③ | BIZ-CRIT-APPROVAL-001 §1(§9.2) | 없음 |
| BR-BIZ-391 | 임시저장 1인 등록 정보 수정에서는 업무 근거 참조가 선택이고(사유·이력 규칙은 BR-BIZ-016 그대로) 승인자 대조 확인은 없다 | 제안 | 적용 | [해석] D-GOV-026 ① '등록 정보 수정' 정의(D-GOV-026 원문의 Coordinator 해석, R2-M1) — 사용자 보고 — 이의 시 변경 대상(BR-BIZ-375와 함께). 선택 근거 원문 저장·조회는 2인 경로와 같음(R3-m2) | BIZ-CRIT-APPROVAL-001 §3.5(§9.2) | BusinessCriticalChangeServiceSpec(M)::BR-BIZ-391 선택 근거 원문은 business_change_evidence에만, 이력 PRESENT/ABSENT; BusinessReaderSpec(M)::이력 evidence PRESENT·ABSENT(원문 없음); BusinessProfileFormScreen.criticalChange.test.tsx(F)::SINGLE 근거 참조(선택) |
| BR-BIZ-392 | 대조 확인은 대표자 건만이 아니라 2인 경로의 모든 사업자 중요정보 승인에 필수다 | 제안 | 적용 | [해석] D-GOV-025 ① | BIZ-CRIT-APPROVAL-001 §3.5(§9.2) | BusinessChangeApprovalServiceSpec(A)::⑤ 대조 확인 없으면 400(이 종류 모든 승인) |
| BR-BIZ-393 | 구분·법인번호 차단 안내는 '신규 사업자 등록 + 계약 절차'와 '입력 오류는 별도 데이터 정정 절차'로 표시하고, 새 재심사 기능은 만들지 않는다(D-GOV-025 ② '계약 재심사'를 D-GOV-026 ⑥으로 구체화) | 제안 | 적용 | [해석] D-GOV-025 ②, D-GOV-026 ⑤⑥ | BIZ-CRIT-APPROVAL-001 §3.6(§9.2) | BusinessProfileFormScreen.criticalChange.test.tsx(F)::BLOCKED 안내 문구 |
| BR-BIZ-394 | BR-BIZ-375의 '사업자 계약이 있으면'은 BR-BIZ-386의 계약·가맹점 이력 기준으로 읽어, 가맹점 이력만 있는 임시저장 사업자의 중요정보 변경도 2인이다 | 제안 | 적용 | [해석] D-GOV-025 ④ + D-GOV-026 ②(D-GOV-026 원문의 Coordinator 해석) | BIZ-CRIT-APPROVAL-001 §1.1·§3.6(§9.2) | BusinessCriticalChangeSpec(M)::⑤ 종료 가맹점만 있는 임시저장 상호 변경 = 2인; BusinessCriticalChangeServiceSpec(M)::이관 가맹점만 있는 임시저장은 이력(BR-BIZ-386·394) |
| BR-BIZ-395 | 2인 대상 중요 변경과 등록 완료는 한 요청으로 할 수 없다 | 제안 | 적용 | [구현 관례] §3.3 | BIZ-CRIT-APPROVAL-001 §3.3(§9.2) | BusinessCriticalChangeSpec(M)::§7.1 completeRegistration에 2인 변경이 섞이면 APPROVAL_REQUIRED |
| BR-BIZ-396 | 사업자 중요정보 승인에는 등록자 규칙이 없다(요청자 ≠ 승인자만) | 제안 | 적용 | D-ADMIN-003, 선례 Q-MC-10 | BIZ-CRIT-APPROVAL-001 §3.3(§9.2) | 없음 |
| BR-BIZ-397 | 변경 제안 원문은 MASTER에만 두고 ADMIN 승인 기록에는 상호·개인정보 원문을 두지 않으며, 원문은 APPROVER와 그 요청 요청자만, 승인 요청이 미해결일 때만, 열람마다 감사·속도 제한으로 본다 | 제안 | 적용 | D-ADMIN-005, D-BIZ-006 ②, D-GOV-003 ④, Coordinator 결정(R2-m4) | BIZ-CRIT-APPROVAL-001 §3.2·§5.2(§9.2) | BusinessChangeApprovalServiceSpec(A)::명령 행 열에 상호·개인정보 없음, 원문 APPROVER·요청자만, 종료 6상태 409 MASTER 미호출, 열람마다 감사·속도 제한; BusinessChangeApprovalGuardSpec(A)::감사 실패 503 원문 미반환 |
| BR-BIZ-398 | 제안을 만든 요청자와 승인 요청자가 다르면 실행을 거절한다 | 제안 | 적용 | [구현 관례] M-6 | BIZ-CRIT-APPROVAL-001 §3.3(§9.2) | BusinessCriticalChangeSpec(M)::M-6 PROPOSAL_REQUESTER_MISMATCH; BusinessCriticalChangeServiceSpec(M)::M-6 REJECTED 근거 행; BusinessChangeApprovalServiceSpec(A)::NIT-5 응답 요청자 ≠ 세션 요청자 → 무결성 |
| BR-BIZ-399 | 승인 실행 때 인원은 다시 판정하지 않고, 대기 중 계약·가맹점 이력이 생겨 차단 대상이 된 구분·법인번호 변경만 거절한다(대기 중 계약·가맹점 등록은 막지 않음) | 제안 | 적용 | [해석] D-GOV-026 ④, R2-m1 | BIZ-CRIT-APPROVAL-001 §3.6(§9.2) | BusinessCriticalChangeSpec(M)::R2-m1 인원 재판정 없음, 대기 중 차단된 정정만 거절; BusinessCriticalChangeConcurrencySpec(M)::② 정정 vs 계약 완료 잠금 직렬화 |
| BR-BIZ-400 | 승인 대기 표시는 사업자 조회 권한(OPERATOR·APPROVER)에게 상태·요청 시각만 보인다 | 제안 | 적용 | [구현 관례] 가맹점 선례 | BIZ-CRIT-APPROVAL-001 §5.2(§9.2) | BusinessChangeApprovalServiceSpec(A)::대기 SPI OPERATOR·APPROVER만 {status, requestedAt}; BusinessesScreen.criticalChange.test.tsx(F)::대기 배지 상태·요청 시각만 |

## 15. 사업자 목록 대표자 원문·목록 조회 감사(ADMIN-BIZ-UI-FB-001 B3)

ADMIN-BIZ-UI-FB-001 B3·B4 명세 rev 0.3a §8.1(확정 행 — 사용자 결정 원문)·§8.2(제안 행 — Coordinator 해석·구현 관례, D-GOV-005 ④ 일괄 확인 대상) 중 **B3 범위 행**을 옮겼다. 규칙·상태·출처·근거 열은 명세 표 원문 그대로다. B4 범위 행(BR-BIZ-403~405·407·414~426 — 담당자 구조)은 §16. BR-BIZ-040은 사업자 목록 범위에서 BR-BIZ-402·408로 부분 대체(§2 행 표기).

| ID | 규칙 | 상태 | 출처 | 근거 | 적용 명세 | 검증 |
|---|---|---|---|---|---|---|
| BR-BIZ-401 | 사업자 목록에 대표자명 원문을 표시하며, 원문 조회 권한은 OPERATOR·APPROVER이고 다른 역할은 마스킹을 유지한다 | 확정 | 사용자 | D-GOV-028 ① | ADMIN-BIZ-UI-FB-001 B3 §3.1~§3.3 | BusinessReaderSpec(M)::T3-01 현재 첫 순서 대표자 원문; BusinessListProjectionSpec(A)::OPERATOR·APPROVER RAW, 그 밖 MASKED(BusinessPiiMask.name 벡터); BusinessQueryServiceSpec(A)::T3-04·T3-14 RAW; BusinessesScreen.listPii.test.tsx(F)::RAW·MASKED 표시 |
| BR-BIZ-402 | 사업자 목록 조회 1회마다 조회자·조건·건수를 감사한다(BR-BIZ-040 '목록 감사 없음'을 이 범위에서 대체) | 확정 | 사용자 | D-GOV-028 ① | ADMIN-BIZ-UI-FB-001 B3 §3.4·§3.5 | BusinessQueryServiceSpec(A)::T3-05 OK 1행 detail·반환 전 기록; BusinessListAuditHttpSpec(A)::T3-10 호출마다 1행 |
| BR-BIZ-406 | 목록 조회 감사의 상호 접두 조건은 유무·글자 수만 기록한다(원문·digest 없음) | 확정 | 사용자 | D-GOV-029 ① | ADMIN-BIZ-UI-FB-001 B3 §3.5 | BusinessQueryServiceSpec(A)::T3-05 name=Y;nameLen=n, 접두 원문 없음; BusinessListAuditHttpSpec(A)::T3-09 canary 0건 |
| BR-BIZ-408 | 목록 조회 감사 행에 그 조회가 반환한 사업자 내부 키 목록(쪽당 최대 50)을 기록한다(원문 개인정보 없음) | 확정 | 사용자 | D-GOV-029 ③ | ADMIN-BIZ-UI-FB-001 B3 §3.5a | AdminSchemaSpec(A)::V19 자식 표; AdminAuditEventBusinessListTargetsSpec(A)::최대 50·형식·action 전용; BusinessListAuditHttpSpec(A)::T3-10 키 = 응답 순서 |
| BR-BIZ-409 | 목록 감사 단위는 ADMIN 목록 조회 호출 1회이고('더 보기'·다시 읽기는 쪽마다), OK·권한 거절·한도 초과·MASTER 실패를 남기며 형식 오류는 남기지 않는다 | 제안 | 적용 | [해석] §3.4·§3.6 | ADMIN-BIZ-UI-FB-001 B3 §3.4·§3.6 | BusinessQueryServiceSpec(A)::T3-06 FORBIDDEN(MALFORMED)·400 감사 없음, T3-07 RATE_LIMITED·UNAVAILABLE; BusinessListAuditHttpSpec(A)::T3-10 더 보기 2행·다시 읽기 3행 |
| BR-BIZ-410 | 목록 감사 detail은 고정 key=value이며 대표자 이름·번호·상호 원문을 담지 않는다 | 제안 | 적용 | [해석] §3.5, BR-BIZ-043, C-13 | ADMIN-BIZ-UI-FB-001 B3 §3.5 | BusinessQueryServiceSpec(A)::T3-05 고정 key 순서; BusinessListAuditHttpSpec(A)::T3-09 admin_audit_event 전 열 canary 0건 |
| BR-BIZ-411 | 목록 감사 행 또는 반환 키 기록에 실패하면(같은 TX) 목록을 돌려주지 않는다(503) | 제안 | 적용 | [해석] BR-BIZ-040 상세 선례 | ADMIN-BIZ-UI-FB-001 B3 §3.4·§3.5a | BusinessListAuditHttpSpec(A)::T3-08 감사 행 실패·키 행 실패(권한 회수 1142) → 503, 두 표 0행; BusinessQueryServiceSpec(A)::T3-05 감사 실패 미반환 |
| BR-BIZ-412 | MASTER 목록 응답은 대표자 원문을 ADMIN에 주고 역할별 마스킹은 ADMIN이 하며, 원문은 로그·toString·지표·오류에 남기지 않는다 | 제안 | 적용 | [해석] §3.1·§3.8 | ADMIN-BIZ-UI-FB-001 B3 §3.1·§3.3·§3.8 | BusinessProfileShapeGoldenSpec(M)::T3-02 v3; BusinessDirectoryLogTextSpec(M)::T3-03 toString 마스킹; BusinessShapeGoldenSpec(A)::T3-11 옛 키 해석 불가; BusinessListAuditHttpSpec(A)::T3-09 로그·오류 본문 0건; BusinessProfileApiSpec(M)::BIZ-2-8 로그·이력·Outbox 0건 |
| BR-BIZ-413 | 목록 원문 반환 수를 지표로 남기고, 목록 전용 한도·경보는 LIVE Gate에서 정한다 | 제안 | 적용 | [구현 관례] §3.7 | ADMIN-BIZ-UI-FB-001 B3 §3.7 | BusinessListProjectionSpec(A)::rawNameCount RAW 역할 = 비null 원문 수, 그 밖 역할 0; BusinessListAuditHttpSpec(A)::T3-14 카운터 = 비null 원문 수, label 없음; BusinessQueryServiceSpec(A)::T3-14 RAW 카운트·403·감사 실패 시 증가 없음 |


## 16. 사업자 담당자·등록 담당자·영업 담당자(ADMIN-BIZ-UI-FB-001 B4)

ADMIN-BIZ-UI-FB-001 B3·B4 명세 rev 0.3a §8.1(확정 행 — 사용자 결정 원문)·§8.2(제안 행 — Coordinator 해석·구현 관례, D-GOV-005 ④ 일괄 확인 대상) 중 **B4 범위 행**을 옮겼다. 규칙·상태·출처·근거 열은 명세 표 원문 그대로다.
용어 반전(§0): '등록 담당자'는 사업자 측 연락 담당자 → 내부 운영자로 뜻이 바뀌었다(사업자 측 = '사업자 담당자'). BR-BIZ-010 필수 항목 표기를 함께 바꿨다. 검증 열의 (M) 시험은 B4-S1·S2(MASTER), (A)·(F) 시험은 B4-S3·S4.

| ID | 규칙 | 상태 | 출처 | 근거 | 적용 명세 | 검증 |
|---|---|---|---|---|---|---|
| BR-BIZ-403 | 사업자 측 연락 담당자는 '사업자 담당자' 1명이다(기존 용어 '등록 담당자' 변경) | 대체됨→BR-BIZ-470 | 사용자 | D-GOV-028 ②(D-GOV-008 ④ 대체) → D-GOV-040 ⑤ | ADMIN-BIZ-UI-FB-001 B4 §4.1·§4.2(옛), BIZ-KYC-CONTACT-001 S2 | — |
| BR-BIZ-404 | 사업자마다 내부 '등록 담당자'(등록한 운영자, 자동) 1명을 둔다 | 확정 | 사용자 | D-GOV-028 ② | ADMIN-BIZ-UI-FB-001 B4 §4.3 | BusinessSalesManagerServiceSpec(M)::상세 Reader registeredBy = 생성 행위자; BusinessProfileApiSpec(M)::상세 키 registeredBy; BusinessInternalManagersSpec(A)::T4-07 registrant 변환 표; BusinessSalesManagerHttpSpec(A)::T4-07 실제 계정 표시명; BusinessesScreen.salesManager.test.tsx(F)::등록 담당자 표시 |
| BR-BIZ-405 | 사업자마다 내부 '영업 담당자'(활성 운영자 중 선택) 1명을 두며, 계약 접수별 '계약 담당자'와 별개다 | 확정 | 사용자 | D-GOV-028 ② | ADMIN-BIZ-UI-FB-001 B4 §4.5 | BusinessSalesManagerSpec(M)::T4-08 배정·해제; BusinessSalesManagerServiceSpec(A)::T4-11 후보·자격; BusinessSalesManagerHttpSpec(A)::T4-11 계약 담당자 대응표와 별개; BusinessesScreen.salesManager.test.tsx(F)::지정·변경·계약 담당자와 다른 안내 |
| BR-BIZ-407 | 영업 담당자는 새 등록 완료부터 필수다 — 이 규칙 적용 뒤 등록 완료(REGISTERED 전이)하는 사업자는 필수이고, 이미 REGISTERED인 사업자는 미지정을 허용한다 | 확정 | 사용자 | D-GOV-029 ② | ADMIN-BIZ-UI-FB-001 B4 §4.6 | BusinessSalesManagerServiceSpec(M)::T4-17 등록 완료·REGISTERED 생성 REQUIRED, 기존 REGISTERED 미지정 유지; BusinessSalesManagerHttpSpec(A)::생성·등록 완료 본문 salesManager·저장 거절 REQUIRED 전달; BusinessProfileFormScreen.salesManager.test.tsx(F)::등록 완료 시 필수 † ·선택 없음 미전송 |
| BR-BIZ-414 | '사업자 담당자 1명'은 등록 완료 사업자에서 정확히 1명, 임시저장에서 0~1명이며 1명이면 기본 담당자다 | 대체됨→BR-BIZ-472, BR-BIZ-490 | 적용 | [해석] BR-BIZ-403 + BR-BIZ-010 → D-GOV-040 ⑤⑧ | ADMIN-BIZ-UI-FB-001 B4 §4.2(옛), BIZ-KYC-CONTACT-001 S2 | — |
| BR-BIZ-415 | 사업자 담당자 변경은 일반정보 변경이다 | 제안 | 적용 | [해석] BR-BIZ-016 범위 유지 | ADMIN-BIZ-UI-FB-001 B4 §4.2 | BusinessSalesManagerSpec(M)::T4-02 담당자 교체 = 일반정보; BusinessProfileFormScreen.salesManager.test.tsx(F)::REGISTERED 수정에서 담당자 교체 = 저장(사유·승인 없음) |
| BR-BIZ-416 | 기존 사업자 담당자가 여럿이면 기본(없으면 첫 순서)만 남기고 나머지 현재 행은 종료·보존하며(이미 기본·순서 1이면 그 행 유지), 그 사업자와 새 규칙을 어기는 승인 대기 제안이 있는 사업자의 version을 올리고 마스킹 이력을 남긴다 | 제안 | 적용 | [해석] §4.4 (가) — 사용자 보고 대상 | ADMIN-BIZ-UI-FB-001 B4 §4.4 | BusinessContactMigrationSpec(M)::T4-03·T4-04·T4-05·T4-05b V28 이전·복구·대기 제안 version + 1; BusinessContactConsolidationExecutionSpec(M)::T4-05·T4-05b 실행 BUSINESS_VERSION_CONFLICT; BusinessShapeGoldenSpec(A)::이관 이력 행(seq 45) 모양 |
| BR-BIZ-417 | '등록 담당자'는 사업자를 처음 저장(사업자 등록)한 행위자이며 바뀌지 않는다. 표시는 운영자 표시명·'Demo seed'·'시스템(이관)'·'확인 불가'이고 그 필드는 계정 키를 화면에 보내지 않는다 | 제안 | 적용 | [해석] D-GOV-008 ② + [구현 관례] §4.3 | ADMIN-BIZ-UI-FB-001 B4 §4.3 | BusinessInternalManagersSpec(A)::T4-07 ADMIN·UNKNOWN(없음·조회 실패)·DEMO_SEED·SYSTEM·옛 형식, registeredBy 제거·계정 키 0건; BusinessHttpSpec(A)::상세 registrant UNKNOWN·adm_ 0건; BusinessesScreen.salesManager.test.tsx(F)::T4-07 DOM adm_·admin: 0건 |
| BR-BIZ-418 | '활성 운영자'는 ADMIN 계정 ACTIVE이고 OPERATOR 역할을 가진 계정이다 | 제안 | 적용 | [해석] BR-BIZ-285 선례 | ADMIN-BIZ-UI-FB-001 B4 §4.1·§4.5 | BusinessSalesManagerServiceSpec(A)::T4-11 계정 없음·정지·APPROVER → NOT_ALLOWED; BusinessSalesManagerHttpSpec(A)::T4-12 정지 계정 NOT_ALLOWED·후보 제외 |
| BR-BIZ-419 | 영업 담당자 지정·변경·해제는 OPERATOR 1인 + 사유 선택 + 이력이고, 사업자 version을 바꾸지 않으며 사용중지·종료 사업자는 거절한다 | 제안 | 적용 | [해석] §4.5 | ADMIN-BIZ-UI-FB-001 B4 §4.5 | BusinessSalesManagerServiceSpec(M)::T4-08·T4-09·T4-16 거절 표·version 불변·이력 1행·rollback; BusinessSalesManagerServiceSpec(A)::APPROVER 403 + FORBIDDEN 감사, 시도·결과 감사; BusinessesScreen.salesManager.test.tsx(F)::사용중지 사업자 버튼 없음 |
| BR-BIZ-420 | 영업 담당자 지정은 사업자 중요정보 승인 대기 중에도 허용한다 | 제안 | 적용 | [해석] §4.5 — BR-BIZ-389 대상 아님 | ADMIN-BIZ-UI-FB-001 B4 §4.5 | BusinessSalesManagerServiceSpec(M)::T4-10 대기 제안 있는 사업자 배정 → 제안 실행 성공(version 불변) |
| BR-BIZ-421 | 영업 담당자 선택은 세션 불투명 참조(계약 담당자와 별도 대응표)이고 명령 때 활성 운영자를 다시 확인하며, 배정된 운영자가 비활성·역할 상실이어도 자동 해제하지 않고 표시만 하며 그 사업자의 업무를 막지 않는다 | 제안 | 적용 | [구현 관례] D-GOV-024 ② | ADMIN-BIZ-UI-FB-001 B4 §4.5·§4.6 | BusinessSalesManagerHttpSpec(A)::T4-11 smg_ 참조·계약 담당자 목록 재발급 뒤에도 유효·옛 목록 무효, T4-12 정지 뒤 같은 참조 NOT_ALLOWED; BusinessInternalManagersSpec(A)::T4-12 active=false·operator=false 표시; BusinessesScreen.salesManager.test.tsx(F)::재지정 필요 표시 |
| BR-BIZ-422 | 'REGISTERED 전이'에는 등록 완료와 등록 완료 상태로의 사업자 등록(생성)이 모두 포함되고, 판정은 배포 뒤 MASTER 전이 TX에서 한다 | 제안 | 적용 | [해석] BR-BIZ-407 §4.6 | ADMIN-BIZ-UI-FB-001 B4 §4.6 | BusinessSalesManagerServiceSpec(M)::T4-17 생성(REGISTERED)·등록 완료 판정 ①~④; BusinessCommandFingerprintGoldenSpec(M)::T4-19 지문 호환; BusinessSalesManagerHttpSpec(A)::담당자 없으면 key 없음(지문 불변) |
| BR-BIZ-423 | 새 규칙으로 영업 담당자가 필수가 된 사업자는 담당자를 해제할 수 없고(교체만), 경과 규정 사업자는 해제할 수 있다 | 제안 | 적용 | [해석] BR-BIZ-010 취지 §4.6 | ADMIN-BIZ-UI-FB-001 B4 §4.6 | BusinessSalesManagerServiceSpec(M)::T4-17 required=1 해제 거절·교체 성공; BusinessesScreen.salesManager.test.tsx(F)::필수 사업자 해제 버튼 없음·경과 규정 해제 |
| BR-BIZ-424 | 사용중지 재활성화는 등록 완료가 아니므로 BR-BIZ-407로 새로 필수가 되지 않는다(재활성화 정책 TBD-08 때 다시 확인) | 제안 | 적용 | [해석] BR-BIZ-015 §4.6 | ADMIN-BIZ-UI-FB-001 B4 §4.6 | (검증 대상 전이 없음 — 재활성화 경로가 아직 없다, TBD-08) |
| BR-BIZ-425 | 영업 담당자 변경 이력은 화면에 계정 키 대신 운영자 표시명으로 보인다 | 제안 | 적용 | [구현 관례] §4.8 | ADMIN-BIZ-UI-FB-001 B4 §4.8 | BusinessShapeGoldenSpec(A)::T4-18 전용 변형만(임의 문자열·다른 system:* 거부); BusinessInternalManagersSpec(A)::T4-18 투영 뒤 adm_·admin: 0건·조회 실패 name null·다른 행 actorRef 현행; BusinessesScreen.salesManager.test.tsx(F)::이력 '영업 담당자: 없음 → 이름' |
| BR-BIZ-426 | Demo seed가 만드는 등록 완료 사업자의 영업 담당자는 `system:demo-seed`('Demo seed' 표시)이고, 이 값은 Demo seed 경로만 쓸 수 있으며 관리 채널은 거부한다 | 제안 | 적용 | [구현 관례] Coordinator 결정(가역 — Demo fixture, D-GOV-023 ① 선례) §4.11 | ADMIN-BIZ-UI-FB-001 B4 §4.11 | BusinessDemoSeedSpec(M)::T4-20 seed 배정·required=1; BusinessSalesManagerRequestParserSpec(M)::T4-20 system:demo-seed 400 FORMAT; BusinessShapeGoldenSpec(A)::managerRef system:demo-seed만 통과; BusinessInternalManagersSpec(A)::DEMO_SEED 투영; BusinessesScreen.salesManager.test.tsx(F)::'Demo seed' 표시 |

## 17. 사업자등록번호 정규화·검증번호(BIZ-GUIDE-ALIGN-001 S1)

BIZ-GUIDE-ALIGN-001 명세 rev 0.2a(BR-BIZ-430·442는 rev 0.3 — D-GOV-031 ① 반영) §11.1(확정 행 — 사용자 결정 원문, D-GOV-030 ⑨⑩)·§11.2(제안 행 — Coordinator 해석·구현 관례, D-GOV-005 ④ 일괄 확인 대상) 중 **S1 범위 행**을 옮겼다. 규칙·상태·출처·근거 열은 명세 표 원문 그대로다.
BR-BIZ-430 적용 범위는 **D-GOV-031 ①(Q-GUIDE-14 대안, 2026-11-30)**로 닫았다 — 찾기 경로는 형식만, 검증번호는 등록 1단계 화면 사전 검사와 생성 경로(S1-3b).

| ID | 규칙 | 상태 | 출처 | 근거 | 적용 명세 | 검증 |
|---|---|---|---|---|---|---|
| BR-BIZ-427 | 사업자등록번호는 ADMIN 입구에서 하이픈·공백을 제거한 뒤 숫자 10자리로 MASTER에 전달하며, MASTER는 계속 숫자 10자리만 받는다(등록·번호 조회·중요정보 변경) | 확정 | 사용자 | D-GOV-030 ⑨ | BIZ-GUIDE-ALIGN-001 §3.1 | BusinessQueryServiceSpec(A)::T1-06b·T1-08 세 경로 MASTER 인자·criteria·본문 = 정규화 10자리; BusinessProfileServiceSpec(A)::T1-06 하이픈 생성 본문 10자리; StoredChecksumInvalidBusinessApiSpec(M)::T1-03 하이픈 본문 FORMAT(MASTER 계약 불변) |
| BR-BIZ-428 | 사업자등록번호의 감사·중복·멱등 지문은 정규화 값 기준이다 | 확정 | 사용자 | D-GOV-030 ⑨ | BIZ-GUIDE-ALIGN-001 §3.1 | BusinessQueryServiceSpec(A)::T1-06b FORBIDDEN·RATE_LIMITED·OK 감사 정규화 값 마스킹, 원 입력 0건; BusinessProfileServiceSpec(A)::T1-11 같은 submissionId 하이픈·무하이픈 → 같은 키·같은 본문; BusinessCommandFingerprintGoldenSpec(M)::지문 바이트 불변 |
| BR-BIZ-429 | 새 임시저장·등록·중요정보 변경의 새 사업자등록번호는 체크섬이 맞지 않으면 거절하고, 이미 저장된 번호는 인정한다(기존 임시저장의 등록 완료 포함 예외). 체크섬은 진위 확인이 아니다 | 확정 | 사용자 | D-GOV-030 ⑩ | BIZ-GUIDE-ALIGN-001 §3.2 | BusinessRegistrationNumberChecksumSpec(M)::T1-02 생성 factory 결함·저장 행 수정·등록 완료·중요정보 제안/승인 실행 성공; StoredChecksumInvalidBusinessApiSpec(M)::T1-03 400 FORMAT·admin_request 0행, T1-04 저장된 무효 번호 DRAFT 등록 완료; BusinessProfileServiceSpec(A)::T1-07 FORMAT·brn=INVALID·버킷·MASTER 미사용; BusinessProfileFormScreen.test.tsx(F)::T1-14 검증번호 문구·조회 미호출 |
| BR-BIZ-430 | 체크섬은 등록 1단계 '등록 여부 확인'(새 입력 사전 검사 — 불일치면 호출 전 형식 오류)과 새 입력 생성 경로에만 적용하고, 찾기 경로(사업자 목록 번호 조회·가맹점 번호 검색·가맹점 등록 ①)는 형식(정규화 뒤 10자리)만 본다 — 이미 저장된 무효 번호 사업자도 번호로 찾는다 | 확정 | 사용자 | D-GOV-030 ⑩, D-GOV-031 ① | BIZ-GUIDE-ALIGN-001 §3.3 | BusinessQueryServiceSpec(A)::T1-08b 찾기 경로 형식만 — 저장된 무효 번호 조회·검색·MASTER 인자 정규화·감사 마스킹(INVALID 아님)·FORBIDDEN 마스킹; BusinessProfileRequestParserSpec(M)::T1-08b 번호 조회·가맹점 번호 검색 parser 무효 번호 통과; StoredChecksumInvalidBusinessApiSpec(M)::T1-17 번호 조회·가맹점 번호 검색 찾음; BusinessProfileFormScreen.test.tsx(F)::T1-14 1단계 검증번호 문구·조회 미호출; BusinessesScreen.test.tsx(F)::T1-08b 번호 조회 형식만; MerchantsScreen.test.tsx(F)::T1-08b 번호 검색 형식만; MerchantRegistrationScreen.test.tsx(F)::① T1-08b 형식만 |
| BR-BIZ-431 | Demo 시드·테스트의 사업자등록번호는 체크섬이 맞는 값으로 교체한다 | 확정 | 사용자 | D-GOV-030 ⑩ | BIZ-GUIDE-ALIGN-001 §3.6 | TestRegistrationNumbers(M)(A) 교체표·무작위 유효 번호 생성; BusinessRegistrationNumberChecksumSpec(M)::Demo seed `0000000000` 유효 |
| BR-BIZ-439 | 정규화가 지우는 문자는 하이픈(U+002D)·공백(U+0020)·탭(U+0009)뿐이고(위치 무관), 전각 숫자·다른 대시·NBSP 등은 바꾸지 않아 형식 오류가 된다. 정규화 전 20자를 넘으면 형식 오류다 | 제안 | 적용 | [구현 관례] §3.1, BR-BIZ-002 취지 | BIZ-GUIDE-ALIGN-001 §3.1 | RegistrationNumberInputSpec(A)::T1-05 제거 문자·비변환 표기·21자 상한 |
| BR-BIZ-440 | 체크섬은 새 번호를 받아들이는 곳(MASTER 생성 해석·생성 factory, ADMIN 사전 검사)에서만 판정하고, 저장 행 복원·수정·등록 완료·중요정보 변경 실행에는 적용하지 않는다. ADMIN 판정은 MASTER와 같은 벡터로 고정한다 | 제안 | 적용 | [해석] §3.2 | BIZ-GUIDE-ALIGN-001 §3.2 | BusinessRegistrationNumberChecksumSpec(M)::T1-01·T1-09 복제 벡터·SHA-256 상수; RegistrationNumberInputSpec(A)::T1-09 같은 상수; registrationNumber.test.ts(F)::T1-09 같은 상수 |
| BR-BIZ-441 | 체크섬 불일치 오류는 기존 `registrationNumber` 형식 오류(FORMAT)로 돌려주고, 화면은 10자리 입력의 형식 오류를 '검증번호 불일치' 문구로 보인다 | 제안 | 적용 | [구현 관례] §3.4 | BIZ-GUIDE-ALIGN-001 §3.4 | BusinessProfileRequestParserSpec(M)::T1-03 FORMAT만; registrationNumber.test.ts(F)::문구 선택; BusinessProfileFormScreen.test.tsx(F)::T1-14 1단계·저장 400 FORMAT 문구 |
| BR-BIZ-442 | 체크섬이 적용되는 서버 경로(생성)에서 불일치한 번호의 감사 detail은 역할 거절·한도 초과 행을 포함해 `brn=INVALID`이고, 찾기 경로(번호 조회·가맹점 번호 검색 — 형식만, BR-BIZ-430)는 정규화 값의 마스킹이다. 모든 감사 행은 정규화 뒤 값으로 만들고, 마스킹 함수는 경로마다 체크섬 적용 여부를 명시한다(기본값 없음) | 제안 | 적용 | [해석] §3.1·§3.4, BR-BIZ-032, D-GOV-031 ① | BIZ-GUIDE-ALIGN-001 §3.1·§3.4 | RegistrationNumberInputSpec(A)::maskedNumber 체크섬 적용 여부; BusinessQueryServiceSpec(A)::생성 체크섬 불일치 FORBIDDEN brn=INVALID, T1-08b 찾기 경로 무효 번호 OK·FORBIDDEN 마스킹 |
| BR-BIZ-443 | 사업자등록번호를 바꾸는 기능은 아직 없으므로(BR-BIZ-004) '중요정보 변경의 새 번호' 규칙은 번호 정정 기능(TBD-04·05)이 생길 때 그 경로에 적용한다 | 제안 | 적용 | [해석] §3.5 | BIZ-GUIDE-ALIGN-001 §3.5 | BusinessProfileServiceSpec(A)::T1-07 등록 완료 본문에 번호 없음(판정 없음) |
| BR-BIZ-455 | 체크섬은 새 입력의 사전 검사에서만 쓰고, 저장된 번호를 읽는 곳(값 객체 생성·복원, 응답 모양 검사, 화면 표시·형식 판정)은 숫자 10자리 형식만 본다 | 제안 | 적용 | [해석] §3.2, BR-BIZ-429 '저장된 번호 인정' | BIZ-GUIDE-ALIGN-001 §3.2 | BusinessRegistrationNumberChecksumSpec(M)::생성자·errorOf 형식만; StoredChecksumInvalidBusinessApiSpec(M)::T1-17 상세·목록·번호 조회·가맹점 등록·가맹점 목록/번호 검색·중요정보 승인 실행; BusinessShapeGoldenSpec(A)::T1-17 저장된 무효 번호 모양 통과; registrationNumber.test.ts(F)::저장 번호 하이픈 표시 |

## 18. 사업자 목록 정렬·검색 조건 / 등록 화면 보완(BIZ-GUIDE-ALIGN-001 S2·S3)

BIZ-GUIDE-ALIGN-001 명세 rev 0.2a §11.1(확정 행 — 사용자 결정 원문, D-GOV-030 ⑫⑬)·§11.2(제안 행 — Coordinator 해석·구현 관례, D-GOV-005 ④ 일괄 확인 대상) 중 **S2·S3 범위 행**을 옮겼다. 규칙·상태·출처·근거 열은 명세 표 원문 그대로다.
S2·S3는 한 배포 단위(골든 `business-profile-response-shapes-v4` 하나 — 목록 `next` 값 커서·요약 `merchantCount`). BR-BIZ-438(마스킹 엑셀)은 S4(Q-GUIDE-15~17 답 뒤)에 옮긴다. BR-BIZ-469(APPROVER 영업 담당자 조건 — D-GOV-032)는 S3-3(2026-11-30)에서 더했다.

| ID | 규칙 | 상태 | 출처 | 근거 | 적용 명세 | 검증 |
|---|---|---|---|---|---|---|
| BR-BIZ-432 | 사업자 목록 정렬은 최초 저장일·수정일·상호의 오름·내림차순이고 '더 보기' 커서를 유지한다 | 확정 | 사용자 | D-GOV-030 ⑫ | BIZ-GUIDE-ALIGN-001 §4.1·§4.2 | BusinessDirectoryFilterSortSpec(M)::T2-02 정렬 6가지 × 동률·쪽 경계 중복/누락 0, T2-03 긴 4바이트 상호 커서 이어 읽기; BusinessListCursorCodecSpec(M)::T2-03 왕복·571자·1,025자 해독 전 거부·정규형 base64url·엄격 UTF-8; BusinessProfileRequestParserSpec(M)::T2-01 짝·다른 정렬 커서·옛 키 단독 거부; BusinessesScreen.listSort.test.tsx(F)::정렬 6가지·첫 쪽 새 검색·'더 보기' 정렬 유지 |
| BR-BIZ-433 | 사업자 목록 검색 조건에 계약 상태·영업 담당자('내 담당' 포함)·수정일 기간을 더하고, 대표자명 검색은 두지 않는다 | 확정 | 사용자 | D-GOV-030 ⑫ | BIZ-GUIDE-ALIGN-001 §4.3 | BusinessDirectoryFilterSortSpec(M)::T2-04 수정일 KST 경계, T2-05 현재 배정만, T2-06 계약 상태 SQL = Domain; BusinessProfileRequestParserSpec(M)::T2-01 값·대표자명 필드 거부; BusinessQueryServiceSpec(A)::T2-09 내 담당 = 세션 계정·형식 오류 400; SalesManagerListFilterReferencesSpec(A)::T2-09 LIST_FILTER 참조·TTL; BusinessesScreen.listSort.test.tsx(F)::새 조건 3종·빈 조건 생략 |
| BR-BIZ-434 | 사업자 등록 화면은 누락된 칸으로 자동 이동한다 | 확정 | 사용자 | D-GOV-030 ⑬ | BIZ-GUIDE-ALIGN-001 §5.1 | BusinessProfileFormScreen.guideAlign.test.tsx(F)::T3-01 화면 검사·서버 400 화면 순서 첫 칸·숨은 오류 요약 초점·고칠 때 이동 없음 |
| BR-BIZ-435 | 사업체 구분을 법인에서 개인으로 바꾸면 법인등록번호를 지우고 안내한다 | 확정 | 사용자 | D-GOV-030 ⑬ | BIZ-GUIDE-ALIGN-001 §5.2 | BusinessProfileFormScreen.guideAlign.test.tsx(F)::T3-02 지움·안내·되살리지 않음·수정 모드 삭제 안내; BusinessProfileFormScreen.test.tsx(F)::다시 법인 → 빈 칸 |
| BR-BIZ-436 | 등록 중 번호가 중복이면 기존 사업자의 가맹점 수와 '이 사업자로 가맹점 등록' 링크를 보인다 | 확정 | 사용자 | D-GOV-030 ⑬ | BIZ-GUIDE-ALIGN-001 §5.3 | BusinessReaderSpec(M)::T3-03 merchantCount = 목록 값(종료 포함); BusinessProfileShapeGoldenSpec(M)::T3-04 골든 v4; BusinessShapeGoldenSpec(A)::T3-05 6키·5키 정확 집합; BusinessProfileFormScreen.guideAlign.test.tsx(F)::T3-06 가맹점 n개·이관 버튼 |
| BR-BIZ-437 | 등록 완료 뒤에는 사업자 상세 상단에 다음 업무를 안내하며 별도 완료 화면은 두지 않는다 | 확정 | 사용자 | D-GOV-030 ⑬ | BIZ-GUIDE-ALIGN-001 §5.4 | BusinessProfileFormScreen.guideAlign.test.tsx(F)::T3-07 등록 완료 뒤 상세 안내·닫기·다른 사업자 없음 |
| BR-BIZ-444 | 목록 정렬의 동률은 사업자 키로 가르고, '더 보기' 커서는 정렬 기준·방향·정렬 값·사업자 키를 담는 MASTER 불투명 값이며(다른 정렬의 커서는 거절), 상호 정렬은 문자 코드 순이다 | 제안 | 적용 | [구현 관례] §4.1·§4.2 | BIZ-GUIDE-ALIGN-001 §4.1·§4.2 | BusinessDirectoryFilterSortSpec(M)::T2-02 동률·문자 코드 순; BusinessListCursorCodecSpec(M)::T2-03; BusinessShapeGoldenSpec(A)::T2-11 커서 모양·옛 모양 503 |
| BR-BIZ-445 | 목록 기본 정렬은 최초 저장일 최신순(최초 저장일, 사업자 키 내림차순)이다 | 제안 | 적용 | [해석] §4.1 | BIZ-GUIDE-ALIGN-001 §4.1 | BusinessReaderSpec(M)::T2-13 기본 정렬 기대값(이의 시 되돌림); BusinessDirectoryFilterSortSpec(M)::기본 정렬 |
| BR-BIZ-446 | 계약 상태 검색 조건은 목록 '계약 상태' 칸 값 하나(계약 없음·접수 4상태·사업자 계약 5상태)이고, 조회 시각 MASTER 시계로 판정하며 SQL 판정은 Domain 판정과 같음을 시험으로 고정한다 | 제안 | 적용 | [해석] §4.4 | BIZ-GUIDE-ALIGN-001 §4.4 | BusinessDirectoryFilterSortSpec(M)::T2-06 10개 조건 중 정확히 하나 = Domain 칸 값(±1ms·늦은 사건·세션 시간대 3종); BusinessDirectoryJudgementTimeSpec(M)::T2-07 조회 전 판정 시각 1회·어긋남 지표 |
| BR-BIZ-447 | 목록 '수정일'(칸·검색 조건)은 사업자 기본정보 반영 시각이며 영업 담당자 배정·계약 접수/계약 사건은 포함하지 않는다 | 제안 | 적용 | [해석] §4.3 | BIZ-GUIDE-ALIGN-001 §4.3 | BusinessDirectoryFilterSortSpec(M)::T2-04 배정 뒤 updated_at 불변 |
| BR-BIZ-448 | 영업 담당자 검색 조건은 현재 배정만 보고, '내 담당'은 조회자 계정, 다른 운영자는 영업 담당자 후보(활성 OPERATOR)의 별도 불투명 참조로 고르며 계정 키를 화면에 보내지 않는다(목록 조회 역할 OPERATOR·APPROVER 모두 — BR-BIZ-469) | 제안 | 적용 | [해석] + [구현 관례] §4.3, BR-BIZ-421, D-GOV-032 | BIZ-GUIDE-ALIGN-001 §4.3·S3-3 | BusinessDirectoryFilterSortSpec(M)::T2-05; SalesManagerListFilterReferencesSpec(A)::T2-09; MasterBusinessGatewaySpec(A)::MASTER 본문 admin:계정; BusinessesScreen.listSort.test.tsx(F)::불투명 참조·DOM 계정 키 0건·'더 보기'·다시 읽기 400 재선택; BusinessSalesManagerHttpSpec(A)::LIST_FILTER 배선·REGISTRATION/다른 세션 참조 400·S3-3 APPROVER 특정 담당자 MASTER 본문 admin:계정; BusinessesScreen.listSort.test.tsx(F)::S3-3 APPROVER 후보 드롭다운 |
| BR-BIZ-449 | 목록 감사 detail에 수정일 기간·계약 상태·영업 담당자(`MINE` 또는 계정 키)·정렬·방향을 더하고, `after`는 커서의 사업자 키만 기록한다(상호 원문 없음) | 제안 | 적용 | [해석] §4.6, BR-BIZ-410 | BIZ-GUIDE-ALIGN-001 §4.6 | BusinessQueryServiceSpec(A)::T2-10 키 순서·after 사업자 키만·canary·500자 이하; BusinessListAuditHttpSpec(A)::감사 행 |
| BR-BIZ-450 | 중복 안내의 가맹점 수는 종료된 가맹점을 포함한 전체 수이며(목록 기준), 번호 조회 결과와 저장 시 중복 거절 모두에 보인다 | 제안 | 적용 | [해석] §5.3, BR-BIZ-312 | BIZ-GUIDE-ALIGN-001 §5.3 | BusinessReaderSpec(M)::T3-03; BusinessProfileApiSpec(M)::existing·번호 조회 merchantCount |
| BR-BIZ-451 | 중복 안내의 '이 사업자로 가맹점 등록'은 기존 사업자가 등록 완료이고 조회자가 OPERATOR일 때만 보이며, 상세 화면과 같은 이관 경로를 쓰고 자격 판정은 MASTER 등록 관문이 한다 | 제안 | 적용 | [해석] §5.3, BR-BIZ-022·320 | BIZ-GUIDE-ALIGN-001 §5.3 | BusinessProfileFormScreen.guideAlign.test.tsx(F)::T3-06 REGISTERED만·DRAFT 안내·진행 중 확인·잠김 안내 |
| BR-BIZ-452 | 누락 칸 이동은 화면 검사 실패와 서버 입력 오류 모두에서 화면 순서상 첫 오류 칸으로 하며, 칸이 없는 오류는 요약으로 초점을 옮긴다 | 제안 | 적용 | [구현 관례] §5.1 | BIZ-GUIDE-ALIGN-001 §5.1 | BusinessProfileFormScreen.guideAlign.test.tsx(F)::T3-01 |
| BR-BIZ-453 | 법인→개인 전환은 등록·수정 모두 법인등록번호 칸을 비우고, 다시 법인으로 바꿔도 되살리지 않는다(수정 모드 삭제는 중요정보 변경 판정 그대로) | 제안 | 적용 | [구현 관례] §5.2 | BIZ-GUIDE-ALIGN-001 §5.2 | BusinessProfileFormScreen.guideAlign.test.tsx(F)::T3-02 승인 요청 경로 유지 |
| BR-BIZ-454 | 다음 업무 안내는 그 화면에서 등록 완료 전이가 성공한 직후 상세에 한 번 보이고 닫을 수 있으며, 계약 접수 → 계약 완료 → 가맹점 등록 순서를 안내한다 | 제안 | 적용 | [구현 관례] §5.4 | BIZ-GUIDE-ALIGN-001 §5.4 | BusinessProfileFormScreen.guideAlign.test.tsx(F)::T3-07; BusinessProfileFormScreen.test.tsx(F)::onSaved 전이 여부(임시저장·수정 false) |
| BR-BIZ-469 | APPROVER도 사업자 목록에서 영업 담당자별 검색(전체·내 담당·특정 영업 담당자)을 할 수 있다. 선택 가능한 담당자는 로그인 사용자의 조회 권한 범위로 제한하고, 검색 조건 추가로 기존 데이터 조회 권한이 확대되지 않으며, 조회 권한·검색 조건·수정/승인 권한은 각각 분리 관리하고(목록 조건 후보만 APPROVER에 열고 등록·배정 후보는 OPERATOR 전용), 서버에서도 조회 권한을 검증한다 | 확정 | 사용자 | D-GOV-032 | BIZ-GUIDE-ALIGN-001 S3-3 | BusinessSalesManagerServiceSpec(A)::S3-3 목록 조건 후보 = 조회 범위 함수·APPROVER 후보·VIEW 밖 null·등록/배정 후보 null; BusinessSalesManagerHttpSpec(A)::S3-3 APPROVER LIST_FILTER 200·REGISTRATION/ASSIGN 403·VIEWER/SECURITY_ADMIN 403·위조/다른 세션/다른 쓰임새 참조 400 MASTER 미호출·VIEWER 403 먼저; BusinessQueryServiceSpec(A)::S3-3 APPROVER 특정 담당자 = 무조건 조건 + 계정만(좁히기)·Unresolved 400·VIEWER 403; BusinessDirectoryFilterSortSpec(M)::T2-05 담당자 조건 결과 ⊆ 무조건 결과; BusinessesScreen.listSort.test.tsx(F)::S3-3 APPROVER 후보 드롭다운·DOM 계정 키 0건·후보 실패 → 전체 |

## 19. 사업자 목록 마스킹 엑셀 내보내기(BIZ-GUIDE-ALIGN-001 S4)

BIZ-GUIDE-ALIGN-001 명세 rev 0.3c §11.1(확정 행 — 사용자 결정 원문, D-GOV-030 ⑦·D-GOV-031 ②~④)·§11.2(제안 행 — Coordinator 해석·구현 관례, D-GOV-005 ④ 일괄 확인 대상) 중 **S4 범위 행**을 옮겼다(S4-5, 2026-11-30). 규칙·상태·출처 열은 명세 표 원문이고, S4-3 구현·리뷰 기록(명세 §17)과 D-GOV-035(Q-GUIDE-18 권장안 — 파일 키 기록 안 함)로 정해진 부분은 규칙 칸의 `[…]` 표기로 덧붙였다(새 정책 아님).
배포 단위는 S4 한 묶음(MASTER 내보내기·ADMIN·화면 — 명세 §9). 1,000행·분당 3회·읽기 15초는 Demo 값이며 다중 인스턴스 창·MASTER 상한·조회 permit 공유는 LIVE Gate다(명세 §17 S4-3 '남은 것').

| ID | 규칙 | 상태 | 출처 | 근거 | 적용 명세 | 검증 |
|---|---|---|---|---|---|---|
| BR-BIZ-438 | 사업자 목록 엑셀 내보내기는 마스킹 값만 담고, OPERATOR·APPROVER가 쓰며, 내려받을 때마다 감사한다 | 확정 | 사용자 | D-GOV-030 ⑦ | BIZ-GUIDE-ALIGN-001 §6.1·§6.4·§6.7 | BusinessExportServiceSpec(A)::T4-09 OPERATOR·APPROVER만 파일·VIEWER/SECURITY_ADMIN 403 감사·시도마다 감사 1행; BusinessExportHttpSpec(A)::T4-15 원문 canary 0건; BusinessesScreen.export.test.tsx(F)::버튼 canExport(OPERATOR·APPROVER)만 |
| BR-BIZ-456 | 사업자 목록 내보내기는 현재 목록 조건·정렬 그대로이며, 행 상한을 넘으면 파일을 만들지 않고 '조건을 좁혀 주세요'로 안내한다(부분 파일 없음) | 확정 | 사용자 | D-GOV-031 ② | BIZ-GUIDE-ALIGN-001 §6.2·§6.7 | BusinessExportReaderSpec(M)::T4-04 목록과 같은 조건·정렬·`limit + 1` 초과 빈 items, T4-05 목록 전 쪽 합 대조; BusinessExportServiceSpec(A)::T4-09 `more` 422 파일 없음; BusinessExportHttpSpec(A)::T4-09 422 `maxRows`; BusinessesScreen.export.test.tsx(F)::마지막 검색 조건·정렬 전송(입력 중 조건 아님)·422 문구 응답 숫자 |
| BR-BIZ-457 | 내보내기 한 파일의 행 상한은 1,000행이다(Demo 값 — 운영값 아님) | Demo값 | 사용자 | D-GOV-031 ② | BIZ-GUIDE-ALIGN-001 §6.2 | BusinessExportSettingsSpec(A)::max-rows 1..1,000·기본값 없음; BusinessExportRequestParserSpec(M)::T4-06 limit 1..1,000 |
| BR-BIZ-458 | 내보내기 열은 목록 칸과 같고(내부 키 제외), 사업자등록번호는 앞 5자리만 보이며(`123-45-*****`), 대표자는 마스킹, 상호는 원문, 영업 담당자 열은 없다 | 확정 | 사용자 | D-GOV-031 ③ | BIZ-GUIDE-ALIGN-001 §6.1·§6.5 | BusinessRegistrationNumberExportMaskSpec(M)::T4-02; BusinessExportShapeSpec(M)::T4-07 골든 v1 9키·원문 0건; BusinessExportShapeGoldenSpec(A)::T4-08 정확 9키·추가 키 거절; PoiBusinessListWorkbookWriterSpec(A)::T4-14 머리글 9열 = 화면 SEARCH_COLUMNS(상세 제외) |
| BR-BIZ-459 | 내보내기 파일은 xlsx이고, 내려받을 때마다 사유 입력이 필수이며(감사에는 입력 여부만), `=`·`+`·`-`·`@`로 시작하는 값은 수식 주입을 막는다 | 확정 | 사용자 | D-GOV-031 ④ | BIZ-GUIDE-ALIGN-001 §6.3·§6.5·§6.6 | BusinessExportRowsSpec(A)::T4-03 수식 주입 방어; BusinessExportServiceSpec(A)::T4-10 사유 필수 400·T4-11 reason Y/N/INVALID만; BusinessExportHttpSpec(A)::T4-13 xlsx 헤더; BusinessesScreen.export.test.tsx(F)::사유 필수 화면 검사·API 미호출 |
| BR-BIZ-460 | 내보내기 파일의 사업자등록번호 마스크(앞 5자리)는 내보내기 전용 항목 모양에서 MASTER가 만들며(원문은 내보내기 경로에서 MASTER 밖으로 나가지 않음), 감사 detail·이력·로그·지표는 계속 앞 3자리 마스킹(BR-BIZ-032)이다. 저장된 무효 번호도 같은 마스크로 내보낸다 | 제안 | 적용 | [해석] §6.1, BR-BIZ-031·032·455 | BIZ-GUIDE-ALIGN-001 §6.1·§6.2 | BusinessRegistrationNumberExportMaskSpec(M)::T4-02; BusinessExportApiSpec(M)::T4-07 응답 원문 0건; BusinessExportShapeGoldenSpec(A)::T4-08 마스크 모양 위반 503 |
| BR-BIZ-461 | 내보내기는 MASTER 한 읽기 TX·한 판정 시각에서 상한 + 1행을 읽어 초과를 판정하고, 초과면 MASTER가 행을 보내지 않는다(쪽 반복 읽기 없음) [S4-3 리뷰 MINOR-1: 응답 최상위 `evaluatedAt` = 그 판정 시각] | 제안 | 적용 | [구현 관례] §6.2 | BIZ-GUIDE-ALIGN-001 §6.2 | BusinessExportReaderSpec(M)::T4-04 `limit + 1`·한 판정 시각; MasterBusinessExportGatewaySpec(A)::items ≤ limit·`more`면 빈 items |
| BR-BIZ-462 | 내보내기 감사는 시도마다 `BUSINESS_LIST_EXPORTED` 1행(OK·FORBIDDEN·RATE_LIMITED·LIMIT_EXCEEDED·UNAVAILABLE)이고, detail은 목록 조건 키 + `reason`(감사 시점 실제 입력 — `Y`·`N`·`INVALID`, 해석 실패 본문은 `-`)·상한·행 수·파일 결과이며(사유 원문·길이·digest 없음), 감사 쓰기에 실패하면 파일을 돌려주지 않는다. 형식 오류는 감사하지 않고, 해석 실패 본문은 내보내기 역할 밖만 `FORBIDDEN body=MALFORMED`로 감사한다. 파일 키 기록은 Q-GUIDE-18 답에 따른다 [D-GOV-035: 파일 키·digest는 남기지 않는다(자식 표 0행). detail에 MASTER 판정 시각 `at`(`max`와 `rows` 사이, MASTER 응답 전 결과는 `-`)] | 제안 | 적용 | [구현 관례] §6.3·§6.4, BR-BIZ-409·411, D-GOV-035 | BIZ-GUIDE-ALIGN-001 §6.3·§6.4·§17 | BusinessExportServiceSpec(A)::T4-09 판정 순서·T4-11 detail 키 순서·reason 분류·키 0건; BusinessExportHttpSpec(A)::T4-12 감사 쓰기 실패 503 파일 없음 |
| BR-BIZ-463 | 내보내기는 actor별 전용 창(분당 3회 — Demo 값)과 사업자 조회 창을 함께 쓴다 [비고(S4-3 리뷰 NIT-4): 창 초과 시 앞 창은 환불하지 않는다 — 조회 창에서 막힌 내려받기도 내보내기 창 1회를 쓴다(조회 창 '환불 없음' 관례)] | 제안 | 적용 | [구현 관례] §6.3 | BIZ-GUIDE-ALIGN-001 §6.3 | BusinessExportServiceSpec(A)::T4-09 창 2개 429 `window` EXPORT·BUSINESS_READ 감사; BusinessExportSettingsSpec(A)::per-minute 1..60; BusinessesScreen.export.test.tsx(F)::429 window별 문구·perMinute 응답 숫자 |
| BR-BIZ-464 | 내보내기 응답은 `no-store`·`nosniff`이고 파일명에는 생성 시각만 있으며(조건·상호·번호·사유 없음), 파일은 MASTER 호출 뒤 ADMIN 메모리에서만 만든다(임시 파일·저장 없음, 메타데이터 비움) | 제안 | 적용 | [구현 관례] §6.3·§6.5 | BIZ-GUIDE-ALIGN-001 §6.3·§6.5 | BusinessExportHttpSpec(A)::T4-13 헤더·파일명·T4-15 임시 파일 0건; PoiBusinessListWorkbookWriterSpec(A)::T4-14 메타데이터 비움·T4-13 파일명; PoiUsageSourceSpec(A)::T4-17 쓰기 전용·SXSSF 없음; api/businessExport.test.ts(F)::서버 파일명 모양만 저장 이름 |
| BR-BIZ-465 | 내려받는 사유는 앞뒤 공백 제거 뒤 1~200자(제어문자 금지)이고, 없거나 어긋나면 400(MASTER 미호출·감사 없음)이며, 사유 원문은 감사·로그·지표·오류·브라우저 저장소에 남기지 않는다 [정의(S4-3 구현·리뷰 MINOR-2): '앞뒤 공백'은 U+0020만 제거, 길이는 code point. 제거 뒤 비었거나 공백 문자만(U+00A0·U+2000..U+200A·U+2028·U+2029·U+202F·U+205F·U+3000·U+1680, U+200B·U+FEFF)이면 REQUIRED(감사 `N`). 제어문자 U+0000..U+001F·U+007F(줄바꿈·탭 포함 — 줄바꿈만이어도)·짝 없는 서로게이트·문자열 아님은 FORMAT, 200 초과는 TOO_LONG(FORMAT 먼저). 화면은 같은 규칙으로 미리 안내만 하고 판정은 서버] | 제안 | 적용 | [구현 관례] §6.3·§6.7, D-GOV-031 ④ | BIZ-GUIDE-ALIGN-001 §6.3·§6.7·§17 | BusinessExportServiceSpec(A)::T4-10 사유 벡터(공백 문자만 REQUIRED·줄바꿈 FORMAT·201 TOO_LONG)·MASTER 미호출·감사 0행; BusinessExportHttpSpec(A)::T4-15 사유 canary 0건; lib/businessExport.test.ts(F)::같은 벡터 화면 복제; BusinessesScreen.export.test.tsx(F)::URL·저장소·App 메모리·콘솔 사유 0건 |
| BR-BIZ-466 | 수식 주입 방어는 모든 문자열 셀에 적용하고(`=`·`+`·`-`·`@`·탭·CR·전각 `＝＋－＠` 시작 → 앞에 `'`), 수식 셀은 만들지 않는다 | 제안 | 적용 | [구현 관례] §6.5, D-GOV-031 ④ | BIZ-GUIDE-ALIGN-001 §6.5 | BusinessExportRowsSpec(A)::T4-03; PoiBusinessListWorkbookWriterSpec(A)::T4-14 수식 셀 0개·`'` 접두; PoiUsageSourceSpec(A)::T4-17 setCellFormula 0건 |
| BR-BIZ-467 | 파일의 구분·등록 상태·계약 상태 표기는 화면 표기와 같고(복제 목록 해시 대조), 모르는 값이면 파일을 만들지 않는다 [사용자 요청(2026-11-30): 접수 상태는 상태 이름만(상담 중·계약서 접수·계약 완료·계약 불가 — '계약 진행 · ' 접두 없음), 화면·파일 함께] | 제안 | 적용 | [구현 관례] §6.5 | BIZ-GUIDE-ALIGN-001 §6.5·§17 | BusinessExportRowsSpec(A)::T4-16 SHA-256 상수·모르는 값 거절; businessExportLabels.test.ts(F)::T4-16 같은 상수 |
| BR-BIZ-468 | 내보내기 버튼은 OPERATOR·APPROVER에게만 보이고, 마지막으로 검색한 목록 조건으로 내려받으며(번호 조회 결과에는 없음), 사유는 대화상자 메모리에만 둔다 | 제안 | 적용 | [구현 관례] §6.7 | BIZ-GUIDE-ALIGN-001 §6.7 | BusinessesScreen.export.test.tsx(F)::canExport만·목록 전/번호 입력 중/번호 조회 결과 비활성·마지막 검색 조건·검색 밖 조건 변경(참조 옮김·조건 400) 뒤 다시 검색 전 차단·화면 수준 진행 중 1회·떠난 뒤 응답 파일 저장 안 함·다음 tick revoke·사유 지움; BusinessExportHttpSpec(A)::T4-18 서버 부분 영업 담당자 참조 LIST_FILTER만 |

## 20. 업무 담당자 여러 명·역할(BIZ-KYC-CONTACT-001 S2)

BIZ-KYC-CONTACT-001 명세 rev 0.3a §12.2(확정 행 — 사용자 결정 원문, D-GOV-040)·§12.3(제안 행 — Coordinator 해석·구현 관례, D-GOV-005 ④ 일괄 확인 대상) 중 **S2 범위 행**을 옮겼다(S2, 2026-11-30). §12.1 개정: BR-BIZ-010 개정(위 §1 표), BR-BIZ-403 대체됨→470, BR-BIZ-414 대체됨→472·490(§16 표). BR-BIZ-502·503은 S3·S4에도 같은 규칙이 이어진다(지금은 담당자 `roles` 부분만 적용).
배포 단위는 S2 한 묶음(MASTER V32~V34·MASTER 해석·지문·ADMIN·화면 — 전면 정지 배포, V32 뒤 MASTER 되돌림 미지원 — 명세 §5.1).

| ID | 규칙 | 상태 | 출처 | 근거 | 적용 명세 | 검증 |
|---|---|---|---|---|---|---|
| BR-BIZ-470 | 사업자 측 연락 담당자는 '업무 담당자'이며 여러 명 등록할 수 있다 | 확정 | 사용자 | D-GOV-040 ⑤ | BIZ-KYC-CONTACT-001 §4.2·§10.4 | BusinessProfileRulesSpec(M)::T2-02 5명 통과·6명 TOO_MANY; BusinessContactRolesServiceSpec(M)::T2-06 2명 저장; BusinessShapeGoldenSpec(A)::상세 contacts ≤ 5(6 해석 불가); BusinessesScreen.bizNorm002.test.tsx(F)::업무 담당자 칸·담당자 추가·옛 문구 0건 |
| BR-BIZ-471 | 한 업무 담당자에 여러 역할을 줄 수 있고 역할은 주 담당자·계약·정산·기술·보안이다 | 확정 | 사용자 | D-GOV-040 ⑥⑦ | BIZ-KYC-CONTACT-001 §4.2·§5.3 | BusinessContactRoleMigrationSpec(M)::T2-05 역할 CHECK·PK·FK; BusinessContactRolesServiceSpec(M)::T2-06 역할 행 정규 순서; BusinessProfileFormScreen.workContacts.test.tsx(F)::역할 체크 → 본문 roles 선언 순서 |
| BR-BIZ-472 | 등록 완료에는 주 담당자 1명 이상과 유효한 전화번호·이메일이 필요하다 | 확정 | 사용자 | D-GOV-040 ⑧ | BIZ-KYC-CONTACT-001 §7 | BusinessProfileRulesSpec(M)::T2-01; BusinessContactRolesServiceSpec(M)::REGISTERED 주 담당자 없음 400; BusinessProfileServiceSpec(A)::T2-08 PRIMARY_CONTACT_REQUIRED(복제); BusinessProfileFormScreen.workContacts.test.tsx(F)::주 담당자 해제 저장 차단 |
| BR-BIZ-473 | 사업체 대표전화·공용 이메일은 선택이며 등록 완료 필수가 아니고 기존 데이터를 유지한다 | 확정 | 사용자 | D-GOV-040 ①② | BIZ-KYC-CONTACT-001 §7·§10.1 | BusinessProfileRulesSpec(M)::T2-01 사업체 전화 없음 통과; BusinessProfileServiceSpec(A)::사업체 전화 없음 등록 완료 통과; BusinessProfileFormScreen.kycContact.test.tsx(F)::사업체 전화 누락 오류 없음·† 없음 |
| BR-BIZ-474 | 사업체·대표자·업무 담당자 연락처는 따로 관리하고 운영 연락은 업무 담당자 기준이며, 대표자 연락처 필수 여부는 계약·심사 정책에서 정한다 | 확정 | 사용자 | D-GOV-040 ③④⑨ | BIZ-KYC-CONTACT-001 §2 G-3 | — (구조 분리 — 사업체 전화는 `business_registration`, 업무 담당자는 `business_contact`·`business_contact_role`; 운영 연락 송신 기능 없음 — 명세 §17 R-5) |
| BR-BIZ-490 | 업무 담당자마다 역할 1개 이상·전화·이메일 필수, 같은 이름·이메일·전화 중복 거절, 기술 상한 5명, 임시저장은 0명·주 담당자 없음 허용, 주 담당자 여러 명 허용 | 제안 | 적용 | [해석] §4.2 | BIZ-KYC-CONTACT-001 §4.2 | BusinessProfileRulesSpec(M)::T2-02; BusinessProfileRequestParserSpec(M)::S2 roles 값·구조; BusinessProfileServiceSpec(A)::T2-08; BusinessProfileFormScreen.workContacts.test.tsx(F)::validateForm 복제 |
| BR-BIZ-491 | 주 담당자 1명 이상은 Domain·ADMIN·화면 규칙, DB는 역할 값·중복·고아 역할만 | 제안 | 적용 | [해석] §5.3 | BIZ-KYC-CONTACT-001 §5.3 | BusinessContactRoleMigrationSpec(M)::T2-05 CHECK 3819·PK 1062·FK 1452·현재 2명(기본·비기본) INSERT 성공; BusinessSchemaSpec(M)::두 번째 현재 행 성공·같은 순서 1062 |
| BR-BIZ-492 | 기존 기본 사업자 담당자(현재 행)는 주 담당자로 이관하고 종료 행에는 역할을 만들지 않는다 | 제안 | 적용 | [해석] §5.3 | BIZ-KYC-CONTACT-001 §5.3 | BusinessContactRoleMigrationSpec(M)::T2-05 PRIMARY 수 = 현재 기본 행 수·종료 행 역할 0·역할 없는 현재 행 0·T2-12 precheck 실패(현재 비기본 행·살아 있는 primary:false 제안) |
| BR-BIZ-502 | 새 key가 없는 요청은 저장된 값을 유지하고, 비교할 현재 값이 없을 때만 옛 본문 의미로 정한다 [S2: 담당자 `roles` 없음 — 같은 순서·같은 사람·같은 주 담당자 여부의 현재 행 역할 유지, 주 담당자 여부가 다르면 같은 행 아님(rev 0.3a MINOR-5)] | 제안 | 적용 | [구현 관례] §6.1 | BIZ-KYC-CONTACT-001 §6.1 | BusinessProfileRulesSpec(M)::T2-11 Domain; BusinessContactRolesServiceSpec(M)::T2-11 SETTLEMENT 보존·불일치 ROLE_REQUIRED; BusinessProfileServiceSpec(A)::T2-11 ADMIN은 MASTER에 맡김 |
| BR-BIZ-503 | 2인 제안 content는 새 항목이 기본값이면 key를 내지 않아 옛 제안의 digest를 유지한다 [S2: 담당자 `roles`는 {PRIMARY}일 때 생략, 변경 행·이력의 `roles`는 enum 순서 문자열(rev 0.3a MINOR-1 (b))] | 제안 | 적용 | [구현 관례] §5.7 | BIZ-KYC-CONTACT-001 §5.7 | BusinessContactRolesServiceSpec(M)::T2-09 옛 content 리터럴 → digest 동일·실행 성공·T2-10 roles 제안 왕복·실행; BusinessContactRolesProposalMapperSpec(M)::T2-03·T2-10 content·changes 왕복 |

## 지침 대응표 (PC-BIZ-GUIDE-001 → BR-BIZ)

[PC-BIZ-GUIDE-001](../baseline/PayCore-사업자관리-개선지침서-v1.0.md) 번호를 이 대장 ID로 찾는 표다(D-GOV-033 ③). 규칙 행이 아니다 — 규칙은 각 BR 행에서 읽는다. 관계: **일치** · **부분** · **유지(다름)**(기존 결정 유지 — BASELINE-INDEX BI-BIZ-11~17) · **새 채택** · **미구현(대장에 없음)**. 범위: D-GOV-030·D-GOV-031·D-GOV-032. 요약(BIZ-POL 20개): 일치 11 · 부분 3 · 부분 / 유지(다름) 2 · 새 채택 2 · 미구현 2.

| 지침 | 뜻 | 대장 | 관계 | 비고 |
|---|---|---|---|---|
| GUIDE BIZ-POL-001 | 번호 정규화 | BR-BIZ-427·428·439, BR-BIZ-002 | 새 채택 | D-GOV-030 ⑨. 002는 MASTER 경계 유지(부분 대체 표기) |
| GUIDE BIZ-POL-002 | 중복 등록 방지 | BR-BIZ-003·044 | 일치 | 중복 안내 보완은 아래 GUIDE §5.12 |
| GUIDE BIZ-POL-003 | 사업자 1 : MID N | BR-BIZ-001·060·131 | 일치 | |
| GUIDE BIZ-POL-004 | 유형별 필수값 | BR-BIZ-009~012 | 부분 / 유지(다름) | '기타' 유형 후속(D-GOV-030 ⑪ — BI-BIZ-17) |
| GUIDE BIZ-POL-005 | 형식·검증번호 | BR-BIZ-429·430·431·440~443·455 | 새 채택 | D-GOV-030 ⑩, 적용 경로 D-GOV-031 ①(찾기 경로는 형식만) |
| GUIDE BIZ-POL-006 | 상태 조회와 진위 확인 분리 | BR-BIZ-013·008 | 부분 | 운영 상태(휴·폐업) 미구현 |
| GUIDE BIZ-POL-007 | 등록과 거래 활성화 분리 | BR-BIZ-008·021·022·139 | 일치 | |
| GUIDE BIZ-POL-008 | KYC·계약을 등록 상태와 분리 | BR-BIZ-007·008·296·313 | 일치 | KYC 기능 미구현 |
| GUIDE BIZ-POL-009 | 중요정보 변경 승인 | BR-BIZ-373·375·377·389 | 일치 | 상태 명칭 대응 BI-BIZ-15 |
| GUIDE BIZ-POL-010 | 기본계좌와 MID 계좌 구분 | 없음(참고 BR-FIN-105) | 미구현(대장에 없음) | MASTER-PAYOUT-ACCOUNT-001 BACKLOG |
| GUIDE BIZ-POL-011 | 기본계좌 변경의 MID 비반영 | 없음(참고 BR-BIZ-380) | 미구현(대장에 없음) | 같음 |
| GUIDE BIZ-POL-012 | 변경 전후·작업자 기록 | BR-BIZ-016·379·043·032 | 일치 | |
| GUIDE BIZ-POL-013 | 물리 삭제 제한 | BR-BIZ-020 | 일치 | 현행이 더 엄격 |
| GUIDE BIZ-POL-014 | 거래중지·정산보류 독립 | BR-BIZ-061·140·015(참고 BR-FIN-107·108) | 부분 | 사업자 단위 중지·보류 없음 |
| GUIDE BIZ-POL-015 | 외부 검증 장애 처리 | BR-BIZ-013 | 일치 | 외부 연동 없음 |
| GUIDE BIZ-POL-016 | 임시저장의 거래 기준 제외 | BR-BIZ-022·320·008 | 일치 | DRAFT 계약 접수는 허용(BR-BIZ-278·332) |
| GUIDE BIZ-POL-017 | 동시·중복 요청 방지 | BR-BIZ-003·237 | 일치 | |
| GUIDE BIZ-POL-018 | 개인정보 권한·마스킹 | BR-BIZ-030·041·042·401·402·297·032 | 부분 / 유지(다름) | 목록 대표자 원문 유지(BI-BIZ-12). 엑셀은 아래 GUIDE §5.4 엑셀. 계좌정보 부분은 미구현(GUIDE BIZ-POL-010 행) |
| GUIDE BIZ-POL-019 | 신규 거래 제한과 기존 취소·정산 구분 | BR-BIZ-061·321·323·212 | 일치 | |
| GUIDE BIZ-POL-020 | 변경 시 검증 재평가 | BR-BIZ-378·383·013 | 부분 | 진위 확인 연동 때 행 추가 |
| GUIDE §5.4 목록 컬럼 | 대표자 표시·'등록일' 명칭 | BR-BIZ-401·402, §0 '최초 저장일' | 부분 / 유지(다름) | BI-BIZ-12·13. 지침의 다른 칸(사업자 ID·MID·GID·AID·유형·등록 상태·운영 상태·고객확인 상태)은 결정 없음. 지침 원문 VID → AID로 재정의(D-GOV-034) |
| GUIDE §5.4 정렬·검색 | 목록 정렬·검색 조건 | BR-BIZ-432·433·444~449 | 부분 / 새 채택 | D-GOV-030 ⑫. 대표자명 검색 없음. 지침의 다른 조건(사업자 ID·MID·GID·AID·유형·등록 상태·운영 상태·고객확인 상태·등록 기간)은 결정 없음. 지침 원문 VID → AID로 재정의(D-GOV-034) |
| GUIDE §5.4 엑셀 | 마스킹 엑셀 내보내기 | BR-BIZ-438·456~468, BR-BIZ-031(부분 해소) | 새 채택 | D-GOV-030 ⑦, D-GOV-031 ②~④, D-GOV-035(파일 키 기록 안 함). §19 |
| GUIDE §5.5 | 누락 칸 자동 이동 | BR-BIZ-434·452 | 새 채택 | D-GOV-030 ⑬ |
| GUIDE §5.6 | 법인→개인 전환 | BR-BIZ-435·453 | 새 채택 | D-GOV-030 ⑬ |
| GUIDE §5.7 | 사업장 홈페이지 | 없음 | 유지(다름) | BI-BIZ-14. Site 쪽은 SITE-CHANNEL-POL-001 |
| GUIDE §5.8 | 담당자 복수 행 | BR-BIZ-403·414 | 유지(다름) | BI-BIZ-11 |
| GUIDE §5.12 | 중복 등록 안내 | BR-BIZ-044, BR-BIZ-436·450·451 | 일치 / 새 채택 | 044 일치(기존 안내 기반), 436·450·451 새 채택(D-GOV-030 ⑬). 진위 확인 단계 미구현 |
| GUIDE §5.14 | 등록 완료 뒤 안내 | BR-BIZ-437·454 | 새 채택 | D-GOV-030 ⑬. 별도 완료 화면 없음 |
| GUIDE §6.2 BusinessType | 유형 '기타' | BR-BIZ-012 | 유지(다름) | BI-BIZ-17 |
| GUIDE §6.2 ApprovalStatus | 승인 상태 명칭 | BR-BIZ-373·377·379 | 유지(다름) | BI-BIZ-15 |
| GUIDE §7.1·§7.2 | 임시저장 별도 표·API | BR-BIZ-007·009·014 | 유지(다름) | BI-BIZ-16 |
| GUIDE §8.1 | 권한 관리 — 조회·등록·수정·심사·승인·다운로드 권한 구분, 서버 권한 검증, 객체 수준 인가 | BR-BIZ-041·469 | 부분 | 041 일치. 469 새 채택(D-GOV-032). 객체 수준 인가는 대장에 없음. 다운로드 권한은 BR-BIZ-438·468(OPERATOR·APPROVER — 서버 재판정, GUIDE §5.4 엑셀 행) |
| GUIDE §5.10 | 기본 정산계좌 | 없음 | 미구현(대장에 없음) | GUIDE BIZ-POL-010·011 행 |
| GUIDE §5.11 | 증빙서류 | 없음 | 미구현(대장에 없음) | 기능 작업 카드가 생길 때 행 추가 |
| GUIDE §4.1·§5.13 | 고객확인·심사 | 없음(참고 BR-BIZ-294·296·297 — 수집 범위만) | 미구현(대장에 없음) | 심사 기능 없음 |
| GUIDE §5.4·§5.6·§6.2 | 사업자 운영 상태 | 없음 | 미구현(대장에 없음) | 휴·폐업 속성 없음 |
| GUIDE §3.2·§4.1 | GID·대리점(Agency, AID) | 없음 | 미구현(대장에 없음) | 지침 원문 VID → AID로 재정의(D-GOV-034). 대리점 도메인과 AID 식별자 형식은 미구현·미정 |

## 진단

### (a) 대체 사슬

1. 사업자등록번호 노출: D-MD-008("등록번호 노출 통제") → D-MOPS-003(검색 응답 마스킹만) → D-MOPS-006 ③(중복 시 번호만 안내, businessId 비노출) → D-ADMIN-UI-004 ⑦(조회 응답 상호·마스킹 번호만) → D-MCODE-003 ②("사업자: 상호 · 마스킹 값") → D-BIZ-003(중복 시 상호·마스킹 번호·상세 링크) → D-BIZ-006 ②("어디서나 마스킹") → **D-BIZ-007**(화면·조회 응답 원문) → **D-PII-001**(범위 = 관리자 전체, 목록 감사 없음, Q-MOPS-04 닫음). 대장: BR-BIZ-045·046·047 대체됨 → BR-BIZ-030·044.
2. 중복 사업자 안내: D-MOPS-006 ③ → D-BIZ-003 → (번호 표기만) D-BIZ-007. BR-BIZ-045 → BR-BIZ-044.
3. 사업자 번호 조회 권한·응답: MERCHANT-BIZ-LOOKUP-001 "권한 OPERATOR"·D-ADMIN-UI-004 ⑦ → D-BIZ-006 ①③(OPERATOR·APPROVER, registrationStatus 포함) → D-BIZ-004(BUSINESS-PROFILE-001에 합침).
4. Site·계약 표시: D-ADMIN-UI-005 1안(채널·식별값 표시) → 같은 날 재질문 → 사람용 코드 발급(D-ADMIN-UI-005 괄호 안) → D-ADMIN-UI-007 세부. BR-BIZ-257 → BR-BIZ-251.
5. 계약 시작 소급: D-MOPS-006 ⑤(Revision 1) → D-MOPS-007 ②(새 Revision으로 확장) — 대체가 아닌 확장, BR-BIZ-107 하나로 둠.
6. 2인 승인 범위: D-MOPS-004 → D-MOPS-007 ③(빠진 명령 분류 추가) → D-MOPS-009 ③·D-MOPS-010 ①(등록자≠승인자 확대). 확장 사슬.
7. AML/KYB 수집: POL POL-003·§1-5("이번에 받지 않음") → D-FLOW-001 ④(이번에 수집) → D-FLOW-002·005·007·008·009 세부. BR-BIZ-308 → BR-BIZ-294.
8. 사업자 상세 편집 방식: D-ADMIN-UI-010 ⑥ → D-ADMIN-UI-011 ② → D-FLOW-007 ②(새 섹션 예외). 화면 배치라 규칙 행은 BR-BIZ-306만.
9. 미결 → 답: Q-MD-08 → D-MD-016, Q-MD-09 → D-MD-017, Q-MD-10 → D-MD-018(MASTER-DOMAIN-001 본문은 아직 "미결" — (c)-1), Q-PII-6 → D-FLOW-007 ①.
10. 사업자 중요정보 변경 승인 수준: POL TBD-07(BUSINESS-PROFILE-001 §3.3 Coordinator 기본값 — 1인 + 사유) → D-GOV-016 ③(2인 승인) → D-GOV-025(근거 필수·대조 확인·정정·혼합 저장) → D-GOV-026(임시저장 = 등록 정보 수정, 이력 기준·차단). 대장: BR-BIZ-018 대체됨→BR-BIZ-373·374·375(§14, BIZ-CRIT-APPROVAL-001).

### (b) 결정 간 충돌·긴장

1. **D-MS-005 × D-MD-008(BR-BIZ-085 × BR-BIZ-081)**: REJECTED Site는 "새 Site 등록으로 재신청"인데, REJECTED는 Site 생명주기를 바꾸지 않고(`MerchantSite` lifecycle ACTIVE 유지 — Site 종료 명령 없음) 채널 중복 검사가 활성 Site 기준이라 같은 채널로 새 Site를 등록하면 `SITE_CHANNEL_DUPLICATE`로 막힌다. 재신청 경로가 사실상 없다. Q-MD-18과 함께 정해야 한다.
2. **D-MOPS-010 번호 매김 불일치**: DECISIONS는 ① 재개 승인자 규칙(Q-25) ② BRN 지문 HMAC(Q-26) ③ Route 종료 먼저(Q-27)인데, MERCHANT-OPS-002 §9.29·L-4는 HMAC을 "D-MOPS-010 ①", §11.2는 Q-MOPS-25를 "D-MOPS-010 ②"로 적고 시험 `SiteConfirmationAndReviewSpec`도 "D-MOPS-010 ②"를 재승인 규칙으로 쓴다. 의미 충돌은 아니나 BR-ID 연결 시 혼동 — 대장은 DECISIONS 번호를 따랐다.
3. **가맹점 코드와 Site·계약 코드의 감사 대상 방침 차이**: D-MCODE-001 Q-MC-4(새 감사·승인 대상 = 코드) vs D-ADMIN-UI-007 ⑤/Q-SC-9(Site·계약은 내부 키 유지 + 화면 라벨). 둘 다 사용자 답이라 충돌은 아니지만 대상 종류마다 저장 규칙이 다르다 — 의도 확인 권장.
4. **가맹점 코드 외부 노출 범위**: D-MCODE-001 Q-MC-1 "외부 연동·정산서에도 노출" vs D-MCODE-002 Q-MC-8 "응답에 보여주기만" — 후자는 "출력 전용(입력·식별 아님)"이라는 한정으로 읽히며 충돌 아님. 정산서 노출(BR-BIZ-072)은 정산서 기능이 없어 미검증.
5. **D-BIZ-003 "마스킹 번호(앞 3자리)" 문구가 D-BIZ-007 후에도 DECISIONS 행에 그대로**: D-BIZ-007이 "응답 마스킹 번호의 화면·응답 부분을 변경"이라고만 적어, D-BIZ-003 행 자체에는 대체 표지가 없다(D-MOPS-006 ③처럼 굵은 대체 표기 없음). **→ 해소(BIZ-NORM-003): D-BIZ-003과 BR-BIZ-045~047 원천 옛 행(D-MOPS-003·D-MOPS-006 ③·D-ADMIN-UI-004 ⑦·D-MCODE-003 ②·D-BIZ-006 ②)에 `[변경: D-BIZ-007·D-PII-001 ① — …]` 역참조 추가(결정 문언 무변경 — GOV-BIZ-001 M-5, NP-06·PC-52)**
6. **D-FLOW-001 ① "사업자 REGISTERED + 계약 완료" vs MERCHANT-FLOW-001 §4A.5 "최신 접수 건이 계약 완료"**: 사용자 문구에는 "최신"이 없다. 계약 완료 건이 있으면 새 접수를 막으므로(D-FLOW-004 ①) "해지 뒤 새 접수 진행 중"인 경우만 차이가 난다 — 그때 관문을 막는 것이 맞는지(해지된 이력이 있어도 새 건이 완료되기 전까지 막힘) 확인 필요. BR-BIZ-280 제안. **→ 해소(D-GOV-011 ①·D-GOV-013 ①·D-GOV-014 ①): '최신 접수 건' 기준 폐기, 관문은 사업자 계약 유효 상태(BR-BIZ-319·320). BR-BIZ-280 대체됨→BR-BIZ-319**
7. **도메인 경계 중복**: §9(결제 허용 판정)·§8(한도·정책 Assignment)는 D-MD/D-MS/D-MS2 결정이라 BIZ에 두었지만 판정 소유자는 PAYMENT(PAY 대장), 요율·Snapshot(BR-BIZ-197)은 FIN. 3단계 종합 때 한 곳을 정본으로 정하고 다른 쪽은 참조만 두어야 한다.
8. **BR-BIZ-002 근거 분류와 정규화 문언 불일치**(BIZ-NORM-003 리뷰 MINOR-2): BR-BIZ-002는 `확정`·`사용자`(근거 D-MD-008·POL §5)인데, D-MD-008 문언에는 정규화 내용이 없고("사업자번호 UNIQUE … 등록번호 노출 통제"), POL §5·DEV §6 제약 1은 "10자리 숫자 정규화"라고 적는다. "정규화 없이 거절"은 BUSINESS-PROFILE-001 X-14가 정한 처리다(외부 동작: 하이픈 입력 400). 행 상태는 바꾸지 않았다 — D-GOV-005 ④ 일괄 확인 후보(BASELINE-INDEX BI-BIZ-7). **→ 해소(D-GOV-030 ⑨ — BIZ-GUIDE-ALIGN-001 S1): ADMIN 입구에서 하이픈·공백 정규화(BR-BIZ-427·439), MASTER 경계는 숫자 10자리만(BR-BIZ-002 부분 대체 표기)**

### (c) 정책서·명세 본문이 현재 결정과 다른 곳

1. `docs/repository/MASTER-DOMAIN-001-MASTER-DOMAIN.md` §2.2 MerchantSite·SiteAssignment·PaymentMethodActivation·통화 활성화 행, §2.3: "미결 Q-MD-08/09/10"으로 남아 있음 — D-MD-016·017·018(2026-10-13)로 답해졌다.
2. `MASTER-DOMAIN-001` §3.3: "Site 등록은 entitlement revision을 올리지 않는다" — 코드·MERCHANT-OPS-002 L-6은 올린다(review M-2). 문서 정정 미완.
3. `docs/baseline/PayCore-사업자관리-업무정의-정책서-v1.1.md` §1-5·§6 POL-003("생년월일·실제소유자 정보 등 AML/KYB 자료는 받지 않는다"): D-FLOW-001 ④로 변경됐으나 본문 미반영(RULE-GOV-001 P-3 사례). **→ 해소(BIZ-NORM-003): baseline 원문은 보존하고 `docs/BASELINE-INDEX.md` 'baseline 대체 표' BI-BIZ-1에 대체 결정·현행(BR-BIZ-294) 기록(D-GOV-006 ④)**
4. 같은 정책서 §7 범위 밖 표: "접수일·접수경로·상담중 → 이용신청·영업관리", "담보·보증보험 → 리스크/수납", "가상자산 취급 → AML/KYB·위험평가"로 분리돼 있으나 D-FLOW-001·003은 이들을 사업자 하위(MASTER)에 둔다 — 본문 미반영. **→ 해소(BIZ-NORM-003): BASELINE-INDEX 대체 표 BI-BIZ-8(원문 보존, D-GOV-006 ④)**
5. 같은 정책서 §4 업무 흐름 "사업자 등록 → … → Merchant 신청": D-FLOW-001 ① 관문(계약 완료)이 흐름에 없음. **→ 해소(BIZ-NORM-003): BASELINE-INDEX 대체 표 BI-BIZ-2(원문 보존, D-GOV-006 ④). 관문 구현(BR-BIZ-279, (e)-5)은 별개로 남음**
6. `MERCHANT-OPS-002` §4.4·L-7: D-MOPS-006 ③(기존 businessId 비노출)을 현행처럼 서술 — D-BIZ-003으로 변경됨(L-7에 일부 언급).
7. `MERCHANT-OPS-002` §9.29·§11.2·L-4: D-MOPS-010 ①/② 번호가 DECISIONS와 반대((b)-2).
8. `MERCHANT-OPS-001` §2(27행) "응답은 마스킹 값만"(D-MOPS-003 원문)·§1(14행) "Q-MOPS-04(PROPOSED, 보류)": D-BIZ-007·D-PII-001로 응답 원문, Q-MOPS-04는 ANSWERED(닫힘). BRN-UNMASK-001은 반영했으나 MERCHANT-OPS-001 본문은 rev 0.1 그대로.
9. `docs/repository/MERCHANT-BIZ-LOOKUP-001-BUSINESS-LOOKUP.md`: 수용 기준 "권한 OPERATOR"·응답 마스킹 — D-BIZ-006 ①③·D-BIZ-007로 변경(작업은 BACKLOG로 남아 있으나 D-BIZ-004로 BUSINESS-PROFILE-001에 합쳐짐 — tasks 상태와 결정 불일치).
10. `docs/repository/PII-MASKING-POLICY.md` §7.3·§8 Q-PII-6: "결정 없음"으로 남아 있음 — D-FLOW-007 ①(2026-11-25)로 닫힘.
11. `MASTER-SNAPSHOT-001` §4.4: "재심사 허용 여부는 새 질문 후보 Q-MS-05" — D-MS-005로 답해짐.

12. BR-BIZ-309(제안): 정책서 POL §5는 대표자 유형을 공동·각자만 정의('단독' 없음) — 일괄 확인 시 정책서 대체 표 대상. **→ 해소(BIZ-NORM-003 — 대체 표 행만): BASELINE-INDEX BI-BIZ-5에 '제안 — 일괄 확인 대기'로 등록. 규칙 확정(D-GOV-005 ④ 일괄 확인)은 남음**
13. BR-BIZ-310(제안): POL-004는 개업일자를 단서 없이 중요정보로 적음 — 첫 입력 예외 반영 여부는 일괄 확인 결과로. **→ 해소(BIZ-NORM-003 — 대체 표 행만): BASELINE-INDEX BI-BIZ-6에 '제안 — 일괄 확인 대기'로 등록. 규칙 확정은 일괄 확인 결과로(남음)**
14. 용어 정본 이동(D-GOV-008 ⑨) 후속: DOMAIN-DEFINITION §3.1(:93) Business 정의 '법적 사업 주체', MASTER-DOMAIN-001:75·193의 DD 용어 참조, NORMALIZATION-PLAN:272(Glossary 정본 = DD 제안)는 기준선 문서 정리(S3) 때 BIZ.md §0 참조로 전환.

### (d) 시험 없는 확정 규칙

- 미구현 기능이라 시험 없음: BR-BIZ-110·111·112(계약 철회·CSA 철회·갱신 — MASTER-LIFECYCLE-001), BR-BIZ-144(ADDITIONAL 공유 조건 명령), BR-BIZ-169(재개 등록자 규칙 — B3-4), BR-BIZ-178·179(기관 가맹점 참조 입력·마스킹, Route 등록자 — B3-3), BR-BIZ-196(한도·정책 배정 2인/1인 — B4·B5), BR-BIZ-072(정산서 코드), BR-BIZ-251~256(SITE-CONTRACT-CODE-001 BACKLOG), BR-BIZ-270~306 중 확정 전부(MERCHANT-FLOW-001 미병합), BR-BIZ-313~347 전부(MERCHANT-FLOW-001 FLOW-2·3 미구현).
- BIZ-CRIT-APPROVAL-001 확정 행 중 직접 단언 시험 없음: BR-BIZ-381(Demo·TEST·LIVE 동일 — 환경 분기 코드 없음을 단언하는 시험 없음), BR-BIZ-388(이관 식별정보 정정 — MIGRATED-ID-CORRECTION-001 범위, 기능 없음).
- 구현은 있으나 직접 단언 시험을 찾지 못함: BR-BIZ-001(사업자 1:N 가맹점), BR-BIZ-006(법인번호 자동 병합 없음), BR-BIZ-008(REGISTERED ≠ 심사 승인), BR-BIZ-015(INACTIVE 전이 없음·결제 비연결), BR-BIZ-060(Merchant 소속 불변), BR-BIZ-062(같은 이름 허용), BR-BIZ-115(GID 비상속), BR-BIZ-135(Default 비상속), BR-BIZ-149(결제 중 MID 변경 금지 — PAY 쪽 확인 필요), BR-BIZ-197.
- 부분 검증: BR-BIZ-061(평가 매핑만, 차단 기록 생성·해제·다건 독립 없음), BR-BIZ-140(종료 명령 없음), BR-BIZ-147(교체 한 TX 명령 없음), BR-BIZ-194(LIVE Gate 차단 시험 없음), BR-BIZ-214(2키 교체·mTLS 없음), BR-BIZ-230(1인 즉시 안전 방향 명령은 Site 심사 거절만).

### (e) 코드가 규칙과 다른 곳

1. BR-BIZ-048(D-MOPS-010 ②): `apps/master-api/src/main/kotlin/com/paycore/master/merchant/application/AdminCommandExecutor.kt:427-428` — 모든 관리 명령 지문이 `m1:` 무염 SHA-256(사업자등록번호 원문 포함 필드). PII-MASKING-POLICY X-2와 같음, 예정 배치 B3-3a(LIVE Gate). **→ SEC-BIZ-001(2026-11-25)에서 지문 전체 `h1:` HMAC으로 시행(리뷰 APPROVED·FULL SEC-gate1 PASS·Demo 확인(439fa1a))**.
2. BR-BIZ-305(D-FLOW-007 ①): `apps/master-api/src/main/kotlin/com/paycore/master/merchant/domain/BusinessChangeReason.kt:8-21` — 사업자 중요정보 사유에 카드번호 패턴 검사 없음(`BusinessTextRule`만). **→ SEC-BIZ-001(2026-11-25)에서 화면·ADMIN·MASTER Domain 세 계층 시행(리뷰 APPROVED·FULL SEC-gate1 PASS·Demo 확인(439fa1a))**.
3. BR-BIZ-082·085 상호작용: `apps/master-api/src/main/kotlin/com/paycore/master/merchant/application/MerchantOnboardingService.kt:128-129` — 채널 중복을 `findActiveByChannel`(활성 Site 기준)로만 본다. 종료 Site 채널은 다른 가맹점이 재사용 가능(Q-MD-18 미결인데 코드가 "허용"으로 정해 둔 상태 — 다만 Site 종료 명령이 없어 지금은 발생 경로 없음), REJECTED Site 채널은 재신청을 막는다((b)-1).
4. BR-BIZ-169(D-MOPS-010 ①): `apps/master-api/src/main/kotlin/com/paycore/master/merchant/domain/PaymentMethodActivation.kt:82`·`CardRouteActivation.kt:50` `resume(...)`에 원 등록자 검사 없음 — 2인 재개 경로가 아직 없어 위반은 아니나, 경로를 열 때 함께 넣어야 한다.
5. BR-BIZ-279(D-FLOW-001 ①): `apps/master-api/src/main/kotlin/com/paycore/master/merchant/domain/MasterRejection.kt:105` 근처 — 계약 완료 관문 거절 코드 없음, `Merchant.register`는 REGISTERED만 본다(main 기준 미구현). **→ 규칙은 BR-BIZ-320(사업자 계약 기준)으로 대체 — 관문 구현은 MERCHANT-FLOW-001 FLOW-3(rev 0.4). 접수 건 `COMPLETED → TERMINATED` 전이(`ContractIntakeStatus.kt:31`·V19 `ck_cint_move`)는 BR-BIZ-338과 다름 — FLOW-2a 정비 대상**
6. BR-BIZ-178(D-MOPS-009 ①): 관리 조회 `****1234` 미구현 — 현재는 SELECT 자체를 하지 않아 결정보다 엄격(위반 아님, PII X-3).

### (f) 미결·질문 후보(금융·보안·개인정보·상태 의미)

1. **Q-MD-18(PROPOSED)** 종료 Site 채널의 다른 가맹점 재사용 — 코드는 사실상 "허용"(e-3). 권장안 "예외 승인 없으면 거절"과 다름. 상태 의미.
2. **REJECTED Site 재신청 경로**(새 질문 후보): D-MS-005 "새 Site 등록"과 D-MD-008 활성 채널 중복이 함께 있으면 같은 채널 재신청 불가. ① REJECTED Site를 채널 중복 검사에서 빼기 ② 재신청 전 Site 종료(1인 안전 방향) ③ 예외 승인 기록 — 중 선택 필요. 상태·식별값 의미.
3. **Q-MD-06·Q-MD-07(PROPOSED)** 추가 MID·Default 교체/종료 — MASTER-LIFECYCLE-001 착수 전 필요. 금융 권리 의미.
4. **최신 접수 건 관문**((b)-6): 해지 뒤 새 접수 진행 중이면 새 가맹점 등록을 막는지 — 사용자 문구 확인. **→ 해소((b)-6과 같음 — D-GOV-011 ①·D-GOV-013 ①·D-GOV-014 ①·D-GOV-018, 대장 §13)**
5. **D-FLOW-009 적용 메모·BR-BIZ-301**(종료된 대표자 KYC 비응답): 사용자 답이 아닌 Coordinator 적용 — 개인정보 노출 범위라 다음 보고에서 확인 필요.
6. **"첫 계약 승인" 정의(BR-BIZ-067, C-14)**: 효력 전 승인·철회된 계약도 "승인 뒤"로 보는 해석 — 가맹점 코드 불변 시점(외부 노출 키) 의미라 확인 권장. **[처리: D-GOV-011 ② 확정 — 최초 승인 이후 영구 잠금, 일관성 검증 GOV-MCODE-001]**
7. **Site 심사 개별 전이(BR-BIZ-084)·통화 활성화 소급 금지(BR-BIZ-172)·재개 "새 근거" 정의(BR-BIZ-162)·판정 순서(BR-BIZ-213)**: 명세가 "관례/해석"으로 정한 상태·금융 판정 — 사용자 확인 전 `제안`.
8. **사업체 구분·대표자 추가의 중요정보 취급(BR-BIZ-017)·중요정보 1인 처리(BR-BIZ-018, TBD-07 기본값)**: 감사·승인 수준 의미 — 확인 필요. **→ 해소(BIZ-CRIT-APPROVAL-001 S5, PC-72 — RULE-CONFIRM-001 Q12): D-GOV-016 ③·D-GOV-025·D-GOV-026으로 BR-BIZ-018 대체됨→BR-BIZ-373·374·375(§14). BR-BIZ-017은 확정 유지 + 처리 참조(BR-BIZ-374·384·385)**
9. **Q-PII-5(개인정보 보관·파기)**·**Q-PII-7(상호 마스킹)**: 미결. KYC 수집(D-FLOW-002 ④ LIVE 전 결정)과 묶어 LIVE Gate 질문으로. **→ 해소(BIZ-NORM-003 — 질문 대장 누락만): `harness/questions.json`에 Q-PII-3(남은 부분)·5·7·8·9·10 PROPOSED 등록(답 없음 — 미결 상태 그대로, NP-103·PC-47)**
10. **업무 근거 참조 원천 대조(BR-BIZ-234)·HMAC 키 관리(L-23)**: LIVE Gate 메모 수준 — 사용자 결정 필요 여부 Coordinator 판단.
11. **사업자 번호 조회 작업 상태**: D-BIZ-004로 MERCHANT-BIZ-LOOKUP-001을 합쳤는데 `harness/tasks.json`에는 BACKLOG — 질문이 아니라 Coordinator 정리 항목. **→ 부분(BIZ-NORM-003): 닫기 제안을 BIZ-NORM-003 openItems에 기록(근거 D-BIZ-004, BUSINESS-PROFILE-001 DONE). 카드 status 변경은 Coordinator — 남음. (c)-9 명세 본문도 그대로**
