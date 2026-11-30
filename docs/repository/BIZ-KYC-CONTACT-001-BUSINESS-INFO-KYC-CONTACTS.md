# BIZ-KYC-CONTACT-001 사업자 정보 화면 정리·업종분류 코드·대표자/실소유자 KYC·업무 담당자 복수 역할 명세 (초안 rev 0.2)

- rev 0.1(2026-11-30): 첫 초안(질문 Q-KYC-1~8).
- **rev 0.2(2026-11-30)**: 사용자 답 **D-GOV-043**(Q-KYC-1~8 — ① 실소유자 변경 2인 승인, ②~⑧ 권장안) + rev 0.1 독립 리뷰 CHANGES_REQUIRED(MAJOR 4·MINOR 10·NIT 5) 반영. 대응표 §19. **문서만** — 소스·시험·migration·대장·`docs/DECISIONS.md`·`harness/*.json`·PII 문서 변경 없음, 커밋 없음. 구현자 자기 완료 판정 아님.
- 기준 revision: `main` `e61e120`(작업 트리에 다른 작업 BIZ-GUIDE-ALIGN-001 S4-5 변경 있음 — 이 문서는 그 파일들을 바꾸지 않았다). file:line은 이 revision 기준이며 각 단계 S-1에서 다시 확인한다.
- 근거 결정(원문 `docs/DECISIONS.md:294-299`): **D-GOV-038**(화면), **D-GOV-039**(대표자 항목), **D-GOV-040**(연락처 구조), **D-GOV-041**(실소유자), **D-GOV-042**(업종분류), **D-GOV-043**(Q-KYC-1~8 답). 조사: `docs/governance/INDUSTRY-CLASSIFICATION-RESEARCH.md` §4.1·§5·§6.
- 관련: BR-BIZ-010·042·292·294~302·306·307·309·373~395·403·407·414, BUSINESS-PROFILE-001, MERCHANT-FLOW-001 §4A.10~§4A.15(FLOW-7·FLOW-10 — **미구현**), BIZ-CRIT-APPROVAL-001, ADMIN-BIZ-UI-FB-001 B4, PII-MASKING-POLICY, ARCHITECTURE-CONVENTIONS §14, `docs/TECHNOLOGY-AND-PRINCIPLES.md`.
- 표기: **[결정]** 사용자 답 원문, **[사실]** 저장소 확인, **[해석]** Coordinator/작성자 해석(D-GOV-005 ④ 일괄 확인 대상), **[해석 ← D-x]** 그 결정에서 끌어낸 해석, **[Coordinator 결정]** 리뷰 지시로 정한 가역 결정, **[구현 관례]** 가역 구현 세부, **[Demo]** Demo 값(운영값 아님).
- 경로 약칭: M/ = `apps/master-api/src/main/kotlin/com/paycore/master/merchant/`, MT/ = `apps/master-api/src/test/kotlin/com/paycore/master/merchant/`, MSQL/ = `apps/master-api/src/main/resources/db/migration/master/`, MPRIV/ = `apps/master-api/src/main/resources/db/runtime-privilege/master/`, A/ = `apps/internal-admin/src/main/kotlin/com/paycore/admin/`, AT/ = `apps/internal-admin/src/test/kotlin/com/paycore/admin/`, ASQL/ = `apps/internal-admin/src/main/resources/db/migration/admin/`, F/ = `apps/internal-admin/frontend/src/`.

---

## 1. 목적·범위

### 1.1 목적

사업자 등록·수정·상세 폼(한 묶음 `fieldSections`)을 사용자 지시(D-GOV-038)대로 정리하고 필요한 MASTER 데이터 구조를 만든다.

1. '회사' 카드 → **'사업자 정보'**, 업종분류(공통 코드) 추가, 업태·종목 한 행, 사업체 전화·이메일은 그 카드에서 뺌(선택 항목으로 유지 — 업무 담당자 영역의 '사업체 연락처(선택)' 줄).
2. **업무 담당자**(복수, 담당자마다 복수 역할).
3. **대표자 추가 정보**(이름(영문)·휴대전화·지분율 — 원문) + **대표자 KYC**(생년월일·성별 — 가림).
4. **실소유자**(별도 저장 명령, 등록 완료 사업자는 2인 승인 — D-GOV-043 ①).
5. 가림 항목의 **원문 조회**(UNMASK — BR-BIZ-297·298).

### 1.2 범위 / 1.3 비범위

- 범위: MASTER Domain·JPA adapter·jOOQ Reader·서명 채널 명령/조회·Flyway(schema·DML·권한·recovery)·Demo seed 값, ADMIN 본문 해석·규칙 복제·gateway·감사·승인 흐름(실소유자 제안 종류)·UNMASK 공급 Port, 화면(`BusinessProfileFormScreen.tsx`·승인 화면·상세 카드·라벨).
- 비범위: 가상자산 취급 여부·리스크 표시·담보(FLOW-7 나머지), 업종 관리 화면·MCC·카드사 대응표(D-GOV-042 ①), Site 단위 업종(④), 심사 수준의 업무 효과(②), 대표자 연락처 필수 여부(D-GOV-040 ⑨), 실소유자 영문명 등(D-GOV-041 ⑧), KYC 보관·파기 기능(BR-BIZ-302 — KYC-RETENTION-001), 운영 DB·키·기관 송신.

---

## 2. 결정 근거 요약

| # | 결정 [결정] | 근거 | 절 |
|---|---|---|---|
| G-1 | 카드 이름 '사업자 정보', 업종분류 추가, 업태·종목 한 행, 사업체 전화·이메일은 이 카드에서 뺌, UI 정리, 대표자 항목, 실소유자 추가 | D-GOV-038 ①~⑦ | §10 |
| G-2 | 대표자에 이름(영문)·생년월일·성별·휴대전화·지분율 — BR-BIZ-294 '성별·영문 이름·대표자 본인 지분율은 받지 않는다' 대체. 생년월일·성별 = KYC 가림, 영문 이름·휴대전화·지분율 = 원문. 선택 항목(등록 완료 필수 아님), 등록 완료 뒤 변경은 사유 필수·이력 | D-GOV-039 | §4.3, §8, §9 |
| G-3 | 사업체 대표전화·공용 이메일: 선택, 등록 완료 필수 제외, 기존 열·데이터 유지. 사업체·대표자·업무 담당자 연락처 분리, 운영 연락은 업무 담당자 기준. 업무 담당자 복수·복수 역할(주 담당자·계약·정산·기술·보안 등). 등록 완료 = 주 담당자 1명 이상 + 유효 전화·이메일. 대표자 연락처 필수 여부는 별도 정책 | D-GOV-040 | §4.2, §7 |
| G-4 | 실소유자: 성명·생년월일·국적·지분율, '대표자와 동일' 기본 미선택(선택 시 대표자 정보), 복수·인원 제한 없음, 지분율은 근거 지분 소유일 때만 필수, 0.01~100%·합계 ≤100%, 25% 미만 허용, 근거 = 지분 소유·사실상 지배 등·대표자 | D-GOV-041 | §4.4 |
| G-5 | 업종분류 = 공통 코드 INDUSTRY_CLASSIFICATION(버전 관리, 빈 값 = 미분류, 기타 설명 필수), 표시용, 등록 불가 업종은 목록에 없음(`PROHIBITED_BUSINESS`), 사업자 단위, §4.1 19개 Demo | D-GOV-042 | §4.5 |
| G-6 | **실소유자 변경은 2인 승인**. 대표자 추가 정보·업종분류 = 운영자 1인 + 사유, 업무 담당자 = 일반 | D-GOV-043 ① | §8 |
| G-7 | 2인 승인 대상 변경과 KYC 변경을 한 저장에 섞으면 거절(KYC 원문이 승인 제안 내용에 퍼지지 않게) | D-GOV-043 ② | §8 |
| G-8 | 등록 완료 사업자의 KYC·업종 변경은 첫 입력 포함 사유 필수, 임시저장은 선택 | D-GOV-043 ③ | §8 |
| G-9 | 성별 = MALE·FEMALE | D-GOV-043 ④ | §4.3, §5 |
| G-10 | 국적 = ISO 3166-1 alpha-2 전체, **원문 표시** | D-GOV-043 ⑤ | §4.4, §9 |
| G-11 | '대표자와 동일' 실소유자 지분율 = 대표자 지분율 | D-GOV-043 ⑥ | §4.4 |
| G-12 | 업무 담당자 전화 = 현행 형식(숫자 8~12자리), 대표자 휴대전화 = `01[016789]` + 7~8자리 | D-GOV-043 ⑦ | §4.2, §4.3 |
| G-13 | 실소유자 업무 제한 없음, 기술 상한 20명(본문 한도) | D-GOV-043 ⑧ | §6.6 |
| G-14 | (유지) 가림 형식·원문 조회 단위·UNMASK Demo 미부여·마스킹 칸 편집·대표자 안정 식별자·종료 대표자 비응답·파기 없음 | BR-BIZ-297~302 | §4.3, §9 |
| G-15 | (유지) 업종 변경 = 운영자 1인 + 사유 + 이력 | BR-BIZ-292 | §8 |

---

## 3. AS-IS 조사 [사실]

### 3.1 FLOW-7·FLOW-10 구현 여부·번호

- `apps/master-api/src/main`에서 `kyc|beneficial|birth|industry|gender|nationality` grep **0건** → 업종 직접 입력·KYC 데이터 이관 없음.
- MASTER migration 마지막 V31(schema)·V30(권한). 두 위치가 한 Flyway 번호 공간(`apps/master-api/src/main/resources/application.yml:29`). **다음 V32**. ADMIN 마지막 V19(schema)·V20(권한) — 같은 구조(`apps/internal-admin/src/main/resources/application.yml:27`), **다음 V21**.
- ADMIN UNMASK 틀: `A/account/application/UnmaskService.kt:18`(공급 Port 없음), `:63`(`NoDataSource`), 사유 카드번호 패턴 검사 없음 `:32-33`(PII-MASKING-POLICY §7.1 X-9).

### 3.2 사업자 데이터 구조(MASTER)

| 사실 | 위치 |
|---|---|
| `BusinessProfile(registration, representatives, categories, addresses, contacts)` — 현재 행만 | `M/domain/BusinessProfile.kt:8-14` |
| `BusinessRegistration`에 사업체 전화·이메일 | `M/domain/BusinessRegistration.kt:10-17` |
| `BusinessRepresentative(name, type)` — 안정 식별자 없음 | `M/domain/BusinessRepresentative.kt:4` |
| `BusinessContact(name, email, phoneNumber, primary)` | `M/domain/BusinessContact.kt:7` |
| `MAX_CONTACTS = 1`, 1명이면 기본, REGISTERED 필수에 사업체 전화·담당자 정확히 1명 | `M/domain/BusinessProfileRules.kt:17,65-70,75,85-89` |
| 변경 계산: 사업체 전화·이메일 일반, REGISTERED 대표자 집합 변경 중요(M-2), 담당자 일반 | `M/domain/BusinessProfileChange.kt:73-82,83-94,104-109` |
| 인원 판정 `SINGLE`·`SINGLE_WITH_REASON`(KDoc "이력 없는 DRAFT 중요정보")·`DUAL`·`DUAL_CORRECTION`·`BLOCKED` | `M/domain/BusinessChangeApprovalLevel.kt:7-45` |
| 저장 짝짓기 = 내용 + 순서 | `M/adapter/persistence/JpaBusinessRepository.kt:88-95` |
| 2인 제안 content = 변경 후 원문 전체(`contentMap`), digest는 저장된 content로 **실행 때 다시 계산** | `M/domain/BusinessChangeProposal.kt:55-79`, `M/application/BusinessCriticalChangeService.kt:133-135` |
| 멱등 지문 평탄화: 고정 순서·목록 개수 접두, 선택 필드는 **있을 때만 끝에**(옛 바이트 보존 선례) | `M/application/BusinessCommandFingerprintFields.kt:9-66` |
| 본문 해석: 모든 key 필수·모르는 key 거부, 선택 key 선례 `evidenceRef`·`salesManager` | `M/adapter/web/admin/BusinessProfileRequestParser.kt:60-103` |
| 서명 채널 본문 상한 `MAX_BODY_BYTES = 16 * 1024` | `M/adapter/web/admin/AdminChannelAuthenticationFilter.kt:28-34,64` |
| 상세 응답(골든 v4) | `M/adapter/web/admin/BusinessProfileJson.kt:56-83` |
| UNIQUE 위반 분류표: `uk_bcon_current_primary`·`uk_bcon_current_business` → `BUSINESS_PROFILE_ROW` | `M/adapter/persistence/PersistenceFailures.kt:124,141` |
| Demo seed 사업자(담당자 1명 primary, 사업체 전화 있음) | `M/adapter/batch/DemoMerchantSeedValues.kt:59-67` |

### 3.3 DB(MASTER)

| 사실 | 위치 |
|---|---|
| `business_registration.phone_number`·`email` NULL 허용 | `MSQL/V15__business_profile.sql:55-56,62-63` |
| `business_representative` 유효기간 행, 순서 1~5 | `MSQL/V15__business_profile.sql:71-90` |
| `business_contact`: `contact_role` CHECK `('REGISTRATION')`, email·phone NOT NULL, `uk_bcon_current_primary`, 순서 1~5 | `MSQL/V15__business_profile.sql:145-174` |
| V28 위반 대기 제안 version + 1 선례, V29 `uk_bcon_current_business` | `MSQL/V28__business_contact_consolidation.sql:1-14`, `MSQL/V29__business_sales_manager.sql:2,13-15` |
| runtime 권한 표 단위 `SELECT, INSERT, UPDATE`(registration·대표자·담당자) | `MPRIV/V16__business_profile_privileges.sql:8,12,15` |
| `admin_request`는 지문만(본문 원문 없음) | `MSQL/V1__master_core.sql:270-285` |

### 3.4 ADMIN·화면

| 사실 | 위치 |
|---|---|
| 입력 규칙 복제 `MAX_CONTACTS = 1`, 사업체 전화 REQUIRED | `A/merchantops/application/BusinessProfileInputRules.kt:42-43,173-186` |
| 상세 열람 감사 `BUSINESS_VIEWED` | `A/merchantops/application/BusinessQueryService.kt:24,223` |
| 2인 승인 ADMIN 명령 표(`content_digest`) | `ASQL/V17__business_critical_change_approval.sql:66-83` |
| 폼 섹션 회사 / 대표자 / 사업자 담당자 / 영업 담당자 | `F/screens/BusinessProfileFormScreen.tsx:826-855` |
| 사업체 전화 필수 표시·담당자 1명 문구 | `F/screens/BusinessProfileFormScreen.tsx:169,611,765-778` |
| 규칙 복제·라벨·문구 | `F/lib/businessProfile.ts:38,49,325-336,383,397` |
| 상세 InfoCard(대표자 등) | `F/screens/BusinessesScreen.tsx:1290-1294` |
| 승인 화면 사업자 변경 컴포넌트 | `F/components/BusinessCriticalChangeApproval.tsx` |
| 이력 변경 종류 라벨(`BusinessContactsConsolidated` 등) | `F/lib/merchantChangeTypes.ts:14-18` |
| `PROHIBITED_BUSINESS` Demo 거절 사유 | `F/components/MerchantActivationArea.tsx:41` |

### 3.5 기술 기준

- Spring Boot 4.1.1 BOM, Kotlin 2.3.21(BOM과 같음), Modulith 2.1.1, Fixture Monkey 1.2.3(시험 전용) — `gradle/libs.versions.toml:5-15`. **새 의존성 없음.**

---

## 4. TO-BE 도메인 모델(순수 Domain)

### 4.1 개요·Aggregate/Store 배치(ARCHITECTURE-CONVENTIONS §14 판정 — 리뷰 MINOR-5)

| 대상 | 판정 | 이유 | 불변식 위치 |
|---|---|---|---|
| 업무 담당자·역할, 업종 선택 | `Business` Aggregate의 `BusinessProfile` 하위(기존 수정 단위) | 같은 수정·같은 version·같은 저장 | `BusinessProfileRules` |
| 대표자 추가 정보(영문 이름·휴대전화·지분율) | `BusinessProfile`의 대표자 key별 값 → 저장은 **`BusinessRepresentativeDetailStore`**(INSERT 전용 버전 로그) | 자기 식별자 없이 (사업자, 순번)으로 쌓이는 기록(§14 기준 ①), 수정은 프로필 저장과 같은 TX | `BusinessProfileRules`(대표자 지분율 합·key 현재성) |
| 대표자 KYC(생년월일·성별) | 위와 같은 값 → **`BusinessKycStore`**(INSERT 전용, 원문 보관 범위를 이 표로 한정 — MINOR-10) | 같음 | `BusinessProfileRules` |
| 실소유자 집합 | **새 Aggregate `BeneficialOwnership`**(식별자 = 사업자 키, version = 실소유자 순번 `ownershipSeq`) → `BeneficialOwnershipRepository` / `JpaBeneficialOwnershipRepository` | 자기 명령·자기 기대 version(Versioned)·자기 2인 승인 — §14 'Aggregate 저장 Port' 기준 | `BeneficialOwnership`(합계·근거·연결) + 잠금 아래 현재 대표자 key 입력 |
| 실소유자 변경 제안 | 상태 없는 INSERT 기록 → **`BeneficialOwnershipChangeProposalStore`**(기존 `BusinessChangeProposalStore`와 같은 관례) | 결정 로그 | `BeneficialOwnershipChangeProposal` 생성자 |
| 업종 목록 | 기준정보 조회 → `IndustryClassificationReader`(jOOQ) | 읽기 전용 목록 | Domain `IndustrySelection` 규칙 + 잠금 아래 목록 조회 |

- **동일성 원칙**: 대표자 행 동일성(이름·유형·순서)과 BR-BIZ-017 판정은 지금과 같다. 추가 정보·KYC는 대표자 안정 key에 붙는 별도 값 → 그것만 바꾸면 대표자 집합 변경이 아니다(2인 아님).
- JPA Entity는 행 모양만, 규칙은 Domain(§11.2).

### 4.2 업무 담당자 [결정 D-GOV-040·D-GOV-043 ⑦ + 해석]

```kotlin
data class BusinessContact(val name: PersonName, val email: EmailAddress, val phoneNumber: PhoneNumber, val roles: Set<ContactRole>) {
    val primary: Boolean get() = ContactRole.PRIMARY in roles   // 호환 파생(DB is_primary·옛 본문 primary)
}
enum class ContactRole { PRIMARY, CONTRACT, SETTLEMENT, TECHNICAL, SECURITY }   // 주 담당자·계약·정산·기술·보안
```

- 화면·대장 이름 '업무 담당자'(BR-BIZ-403 대체). 전화 = 기존 `PhoneNumber`(숫자 8~12자리, 0/1 시작 — G-12).
- 규칙: 역할 1개 이상(`ROLE_REQUIRED`), 전화·이메일 모든 담당자 필수(기존 NOT NULL), 같은 이름·이메일·전화 두 행 DUPLICATE, 같은 역할 여러 명 허용(주 담당자 여러 명 포함), 기술 상한 5명(기존 `ck_bcon_order` 1~5 — DDL COPY 회피), 임시저장은 0명·주 담당자 없음 허용 [해석].
- DB `contact_role` 열은 `'REGISTRATION'` 그대로(행 종류 상수 — 업무 역할은 새 표, 리뷰 MINOR-4) [구현 관례].
- 사업체 전화·이메일(`BusinessRegistration`)은 그대로 — 선택, 일반정보(G-3).

### 4.3 대표자 추가 정보·KYC [결정 D-GOV-039·043 ④⑦ + MERCHANT-FLOW-001 §4A.11 채택]

```kotlin
@JvmInline value class RepresentativeKey(val value: String)        // rep_<ULID> | rep_m<20자리>(이관)
data class RepresentativeDetails(val englishName: EnglishPersonName?, val mobilePhone: MobilePhoneNumber?, val shareRatio: ShareRatio?)   // 원문
data class RepresentativeKyc(val birthDate: LocalDate?, val gender: Gender?)                                                            // 가림
enum class Gender { MALE, FEMALE }                                                                                                       // D-GOV-043 ④
```

- 대표자 안정 key = MERCHANT-FLOW-001 §4A.11 설계 그대로(key 규칙 ②~④, 고정 거절 `REPRESENTATIVE_KEY_INVALID`, key 없는 옛 요청 = 내용 동일 행 DB key 유지, 이력에 key 없음, 배포 MASTER → ADMIN).
- 값 규칙: `MobilePhoneNumber` = `^01[016789][0-9]{7,8}$`(G-12), `EnglishPersonName` = 1~100자 `^[A-Za-z][A-Za-z .'-]{0,99}$` [구현 관례], `ShareRatio` = 문자열 `^[0-9]{1,3}(\.[0-9]{1,2})?$`, 0.01~100.00(`DECIMAL(5,2)`), 생년월일 1900-01-01 ~ 판정일(KST) [구현 관례].
- 대표자 지분율 합 ≤ 100.00 [해석].
- 가림 칸(생년월일·성별) 편집 = 칸마다 KEEP / SET / CLEAR(BR-BIZ-299 — 수정 화면 원문 채움 없음, CLEAR는 사유 필수, 과거 값은 이력 저장만).
- 원문 칸(영문 이름·휴대전화·지분율)은 상세·수정 화면 원문, 일반 칸처럼 편집.
- **실소유자 연결 대표자 보호** [해석 ← D-GOV-043 ①⑥]: 현재 실소유자 행이 '대표자와 동일'로 가리키는 대표자의 **지분율·생년월일**은 실소유자 정보이기도 하다(성명·생년월일·지분율을 대표자 값으로 씀). 1인 프로필 저장에서 이 두 칸을 바꾸면 실소유자 2인 승인을 우회하므로 `REPRESENTATIVE_LINKED_TO_OWNER`로 거절하고, 바꾸려면 실소유자 명령(§4.4 `linkedRepresentativeUpdates`)으로 한다. 연결된 대표자 삭제도 같은 code로 거절(먼저 실소유자 명령으로 연결을 푼다). 연결된 대표자의 **이름** 변경은 REGISTERED에서 이미 2인(대표자 행 중요 변경)이라 그대로 둔다. — Coordinator 확인 항목 C-1(§15).
- 종료 대표자 key 값은 저장만, 응답하지 않음(BR-BIZ-301).

### 4.4 실소유자 `BeneficialOwnership` Aggregate [결정 D-GOV-041·043 + 해석]

```kotlin
class BeneficialOwnership(val businessId: BusinessId, val ownershipSeq: Int /* 0 = 아직 없음 */, val owners: List<BeneficialOwner>)
data class BeneficialOwner(
    val key: BeneficialOwnerKey,              // bo_<ULID> — 내부 키(화면 미표시)
    val identity: OwnerIdentity,              // SameAsRepresentative(representativeKey) | Own(name: PersonName, birthDate: LocalDate)
    val nationality: CountryCode,             // ISO 3166-1 alpha-2, '대표자와 동일' 행도 필수(대표자에는 국적이 없다 — MINOR-8)
    val basis: OwnershipBasis,                // SHAREHOLDING | CONTROL | REPRESENTATIVE
    val shareRatio: ShareRatio?,              // Own 행만 저장. SameAsRepresentative 행은 대표자 지분율(G-11)
)
```

- 불변식(생성·변경 모두 — Aggregate 안):
  - 근거 `SHAREHOLDING`이면 지분율 필수(Own = 자기 값, 동일 = 대표자 지분율이 있어야 함 — 없으면 `SHARE_REQUIRED`). 그 밖 근거는 선택 [해석].
  - 지분율 범위 0.01~100.00, **실효 지분율 합**(Own 값 + 동일 행의 대표자 지분율) ≤ 100.00. 25% 미만 허용.
  - `REPRESENTATIVE` 근거는 '대표자와 동일' 행만(`BASIS_NOT_ALLOWED`) [해석].
  - '대표자와 동일' 행은 **잠금 아래 현재 대표자 key**만, 한 대표자를 두 행이 가리킬 수 없음(DUPLICATE).
  - Own 행: 성명·생년월일·국적 필수 [해석]. 기술 상한 20명(G-13).
- 편집: 성명·생년월일은 Own 행의 가림 칸 → KEEP / SET(CLEAR 없음 — 필수 칸이므로 '값 지우기'는 행 삭제로만, MINOR-8). 국적·근거·지분율은 원문 칸(평범한 값). 행 삭제는 사유 필수. 0명 = 실소유자 미입력(등록 완료 필수 아님).
- 명령 거절: 생명주기 TERMINATED → `BUSINESS_NOT_ACTIVE`(`requireActive`), INACTIVE → `BUSINESS_INACTIVE`, 기대 순번 불일치 → `BENEFICIAL_OWNERSHIP_VERSION_CONFLICT`(MINOR-8).
- **2인 승인 범위**(G-6) [해석 ← D-GOV-043 ①, BIZ-CRIT-APPROVAL-001 §1.1 관례]: REGISTERED 사업자와 계약·가맹점 이력 있는 DRAFT = 2인(OPERATOR 제안 + APPROVER 승인, 직전 TOTP, 요청자 ≠ 승인자). 이력 없는 DRAFT = 1인(사유 선택 — G-8). — Coordinator 확인 항목 C-2(§15).
- `linkedRepresentativeUpdates`: 같은 명령으로 연결 대표자의 지분율·생년월일(KEEP/SET/CLEAR)을 바꿀 수 있다(§4.3 보호의 짝). 실행 TX가 대표자 추가 정보·KYC 새 버전과 실소유자 새 버전을 함께 쓴다.

### 4.5 업종분류 `IndustrySelection` [결정 D-GOV-042]

```kotlin
data class IndustrySelection(val code: IndustryCode, val listVersion: Int, val otherText: IndustryOtherText?)
enum class IndustryReviewLevel { STANDARD, ENHANCED, RESTRICTED }   // 일반·강화·제한 — 표시용
```

- `BusinessRegistration.industry: IndustrySelection?`(null = 미분류). 새 선택은 현재 목록 버전 코드만(`INDUSTRY_CODE_NOT_CURRENT`), 저장된 (버전, 코드) 유지 저장은 허용, 사용 중지 = 새 목록에 없음 표시 [해석].
- `OTHER` 설명 1~50자 필수(`OTHER_TEXT_REQUIRED`), 제어 문자·카드번호 패턴 거부. 다른 코드에 설명 = `NOT_ALLOWED`.
- 효과 없음(권리·한도·지급·Route·결제 허용·MID 발급·등록 완료 판정에서 읽지 않음 — ArchUnit T3-04). 이력에 코드·이름·목록 버전 스냅샷.

### 4.6 변경 계산·인원 판정 확장

- `BusinessProfileChange`에 파생값 `reasonRequiredFields`(사유 필수 항목: `representatives.details`, `representatives.kyc`, `registration.industry`) — 등록 완료 사업자는 첫 입력 포함, 임시저장은 비움(G-8).
- `BusinessChangeApprovalLevel.of`: 정정 → 중요 → 사유 필수 항목 → 일반. 사유 필수 항목은 기존 값 `SINGLE_WITH_REASON`을 쓴다 — 이름은 유지하고 KDoc을 "1인 + 사유 필수(이력 없는 DRAFT 중요정보 / 등록 완료 사업자의 대표자 추가 정보·KYC·업종)"로 넓힌다(리뷰 NIT — 새 값을 만들면 ADMIN pinned·advisory 대응표가 늘어남) [구현 관례].
- **섞인 저장 거절**(G-7 + 리뷰 MAJOR-4): 2인 칸(`DUAL`·`DUAL_CORRECTION`)과 `representatives.details`·`representatives.kyc`가 한 저장에 있으면 `BUSINESS_DETAILS_WITH_CRITICAL_CHANGE`로 거절(저장된 거절, 판정은 정정 차단 다음·2인 필요 전). 추가 정보(원문)까지 막는 것은 [해석 ← D-GOV-043 ②, Coordinator 결정] — 2인 제안 content에 KYC·추가 정보를 넣지 않아 제안 모양이 커지지 않고(MAJOR-1 '옛 digest 유지'와 맞물림) 운영자 안내가 한 가지다. 업종·업무 담당자는 일반/1인 항목이라 2인 제안에 함께 담을 수 있다(제안 content는 기존처럼 변경 후 프로필 전체).
- 실소유자는 별도 명령이라 프로필 저장과 섞이지 않는다.

---

## 5. DB migration (MASTER·ADMIN) — 단계별 예약 번호·파일 분리(리뷰 MAJOR-1)

### 5.1 원칙

- 단계마다 **DDL 파일 / DML 파일(백필·seed) / 권한 파일**을 나눈다(MySQL DDL 암묵 commit — DML은 한 TX, V28/V29 관례). 나중에 채울 빈 파일 없음 — 모든 CHECK 값은 D-GOV-043으로 정해졌다.
- ALGORITHM 명시: 열 추가 `INSTANT`, 새 표 `CREATE TABLE`, 색인 삭제 `INPLACE, LOCK = NONE`, CHECK·FK·NOT NULL·STORED 생성 열 추가 `COPY, LOCK = SHARED`(작은 표, Demo 즉시, 운영 적용 창 = LIVE Gate).
- 단계마다 recovery SQL `db/recovery/master/<step>-{precheck,inspect,revert}.sql` + Testcontainers 정확성 시험.
- 기존 열·데이터 유지: `business_registration.phone_number`·`email`, `business_contact.is_primary`·`contact_role`, 종료 행.
- 새 기록 표는 INSERT 전용(runtime `SELECT, INSERT`), JPA `@Immutable`.
- CHECK 접두: `ck_bcrl_`·`ck_icl_`·`ck_ic_`·`ck_brdv_`·`ck_brd_`·`ck_bkyv_`·`ck_brk_`·`ck_bbov_`·`ck_bbo_`·`ck_bbop_`·`ck_bbopo_`.

### 5.2 예약 번호

| 단계 | MASTER | ADMIN |
|---|---|---|
| S2 업무 담당자 | V32 DDL `business_contact_roles` · V33 DML `business_contact_roles_backfill` · V34 권한 | 없음 |
| S3 업종분류 | V35 DDL `industry_classification` · V36 DML `industry_classification_demo_seed` · V37 권한 | 없음 |
| S4 대표자 key·추가 정보·KYC | V38 DDL `business_representative_key_column`(NULL 열) · V39 DML `business_representative_key_backfill` · V40 DDL `business_representative_key_constraints_and_details`(NOT NULL·CHECK·UNIQUE + 추가 정보·KYC 표) · V41 권한 | 없음 |
| S5 실소유자 | V42 DDL `business_beneficial_ownership`(실소유자 + 제안 표) · V43 권한 | V21 DDL `admin_business_change_command` 종류 열 · V22 권한(필요 시 — 없으면 번호 비움 기록) |

- 번호는 구현 시점 재확인(다른 작업이 먼저 쓰면 뒤로 민다 — 단계 안 순서 유지).

### 5.3 S2 — V32/V33/V34

```sql
-- V32 DDL
CREATE TABLE business_contact_role (
    contact_id BIGINT NOT NULL,
    role       VARCHAR(16) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_bin NOT NULL,
    CONSTRAINT pk_business_contact_role PRIMARY KEY (contact_id, role),
    CONSTRAINT fk_bcrl_contact FOREIGN KEY (contact_id) REFERENCES business_contact (contact_id),
    CONSTRAINT ck_bcrl_role CHECK (role IN ('PRIMARY', 'CONTRACT', 'SETTLEMENT', 'TECHNICAL', 'SECURITY'))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_bin;
ALTER TABLE business_contact DROP INDEX uk_bcon_current_business, ALGORITHM = INPLACE, LOCK = NONE;   -- 복수 담당자
ALTER TABLE business_contact DROP INDEX uk_bcon_current_primary,  ALGORITHM = INPLACE, LOCK = NONE;   -- 주 담당자 여러 명
-- 생성 열(current_business_key·current_primary_key)은 남긴다(STORED 열 삭제 = COPY, 읽는 곳 없음).
```

- **V33 DML(한 TX)**: 현재 행(`effective_to IS NULL`) 중 `is_primary = 1`에 `PRIMARY` 1행 INSERT. 종료 행에는 역할을 만들지 않는다(종료 행은 Aggregate에 싣지 않고 이력은 `master_change_history` 마스킹 값으로 읽음 — 리뷰 MINOR-9). 불변식 "현재 행 역할 ≥1"은 **현재 행에만** 적용.
  - precheck: 현재 비기본 행 수 = 0(V28 뒤 기대). 0이 아니면 V33 실패(fail-closed — 수동 판단).
  - inspect: `SELECT COUNT(*) FROM business_contact c WHERE c.effective_to IS NULL AND NOT EXISTS (SELECT 1 FROM business_contact_role r WHERE r.contact_id = c.contact_id)` = 0, PRIMARY 행 수 = 현재 기본 행 수.
  - revert: `DELETE FROM business_contact_role`(migration 계정) + 색인 재생성(현재 2명 이상이 생겼으면 revert 불가 — 그 경우 앞으로 수정으로 복구).
- V34 권한: `business_contact_role` `SELECT, INSERT`.
- `PersistenceFailures.kt:124,141`의 두 옛 키 분류 행은 **남긴다**(색인이 없어 다시 나지 않지만 옛 로그·시험 해석용 — 삭제는 S2 리뷰에서 결정) [구현 관례]. 새 `business_contact_role.PRIMARY` → `BUSINESS_PROFILE_ROW` 추가.
- '주 담당자 1명 이상'은 여러 행 규칙이라 DB CHECK 불가 → Domain + ADMIN·화면 복제 + 시험. DB는 역할 값·담당자 안 역할 중복·고아 역할을 막는다.

### 5.4 S3 — V35/V36/V37

```sql
-- V35 DDL
CREATE TABLE industry_classification_list (
    list_version SMALLINT NOT NULL, status VARCHAR(12) NOT NULL, demo_values TINYINT(1) NOT NULL,
    effective_from DATETIME(3) NOT NULL, created_by VARCHAR(64) NOT NULL,
    current_key TINYINT GENERATED ALWAYS AS (IF(status = 'CURRENT', 1, NULL)) STORED,
    CONSTRAINT pk_industry_classification_list PRIMARY KEY (list_version),
    CONSTRAINT uk_icl_current UNIQUE (current_key),
    CONSTRAINT ck_icl_status CHECK (status IN ('CURRENT', 'SUPERSEDED')),
    CONSTRAINT ck_icl_demo CHECK (demo_values IN (0, 1))
);
CREATE TABLE industry_classification (
    list_version SMALLINT NOT NULL, code VARCHAR(32) NOT NULL, name VARCHAR(50) NOT NULL, description VARCHAR(200) NOT NULL,
    review_level VARCHAR(12) NOT NULL, other_text_required TINYINT(1) NOT NULL, display_order SMALLINT NOT NULL,
    CONSTRAINT pk_industry_classification PRIMARY KEY (list_version, code),
    CONSTRAINT uk_ic_order UNIQUE (list_version, display_order),
    CONSTRAINT fk_ic_list FOREIGN KEY (list_version) REFERENCES industry_classification_list (list_version),
    CONSTRAINT ck_ic_code CHECK (REGEXP_LIKE(code, '^[A-Z][A-Z0-9_]{1,31}$', 'c')),
    CONSTRAINT ck_ic_level CHECK (review_level IN ('STANDARD', 'ENHANCED', 'RESTRICTED'))
);
ALTER TABLE business_registration
    ADD COLUMN industry_code VARCHAR(32) NULL, ADD COLUMN industry_list_version SMALLINT NULL, ADD COLUMN industry_other_text VARCHAR(50) NULL,
    ALGORITHM = INSTANT;
ALTER TABLE business_registration
    ADD CONSTRAINT fk_breg_industry FOREIGN KEY (industry_list_version, industry_code) REFERENCES industry_classification (list_version, code),
    ADD CONSTRAINT ck_breg_industry_pair CHECK ((industry_code IS NULL) = (industry_list_version IS NULL)),
    ADD CONSTRAINT ck_breg_industry_other CHECK (industry_other_text IS NULL OR industry_code = 'OTHER'),
    ALGORITHM = COPY, LOCK = SHARED;
```

- (문자 열은 모두 `CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_bin`, 표 끝 `ENGINE = InnoDB …` — V15 관례.)
- **V36 DML [Demo]**: `list_version = 1`, CURRENT, `demo_values = 1`, 조사 §4.1 19행 그대로(심사 수준은 조사 '작성자 제안' — 어느 카드사 기준도 아님, `OTHER`만 `other_text_required = 1`). FK 때문에 V35 뒤 별도 파일.
- V37 권한: 두 목록 표 `SELECT`만. `business_registration`은 표 단위 기존 권한(`MPRIV/V16__business_profile_privileges.sql:8`)이라 추가 없음.

### 5.5 S4 — V38/V39/V40/V41

- V38 DDL: `business_representative.representative_key VARCHAR(32) NULL` INSTANT.
- V39 DML: 모든 행(현재·종료)에 `CONCAT('rep_m', LPAD(representative_id, 20, '0'))`(행마다 별도 key — 같은 사람 추정 안 함). inspect: NULL 0건, 형식 일치 수 = 행 수.
- V40 DDL: `MODIFY representative_key … NOT NULL`, `ck_brep_key CHECK (REGEXP_LIKE(representative_key, '^rep_(m[0-9]{20}|[0-9A-HJKMNP-TV-Z]{26})$', 'c'))`, 생성 열 `current_rep_key = IF(effective_to IS NULL, CONCAT(business_id, '#', representative_key), NULL)` STORED + UNIQUE — `COPY, LOCK = SHARED`. 그리고 새 표(원문 추가 정보와 KYC를 **다른 표**로 — 리뷰 MINOR-10):

```sql
CREATE TABLE business_representative_detail_version (business_id VARCHAR(64) NOT NULL, detail_seq INT NOT NULL, request_record_id VARCHAR(64) NOT NULL,
    created_at DATETIME(3) NOT NULL, created_by VARCHAR(64) NOT NULL,
    CONSTRAINT pk_brdv PRIMARY KEY (business_id, detail_seq), CONSTRAINT fk_brdv_business FOREIGN KEY (business_id) REFERENCES business (business_id),
    CONSTRAINT ck_brdv_seq CHECK (detail_seq >= 1));
CREATE TABLE business_representative_detail (business_id VARCHAR(64) NOT NULL, detail_seq INT NOT NULL, representative_key VARCHAR(32) NOT NULL,
    english_name VARCHAR(100) NULL, mobile_phone VARCHAR(11) NULL, share_ratio DECIMAL(5,2) NULL,
    CONSTRAINT pk_brd PRIMARY KEY (business_id, detail_seq, representative_key),
    CONSTRAINT fk_brd_version FOREIGN KEY (business_id, detail_seq) REFERENCES business_representative_detail_version (business_id, detail_seq),
    CONSTRAINT ck_brd_english CHECK (english_name IS NULL OR REGEXP_LIKE(english_name, '^[A-Za-z][A-Za-z .''-]{0,99}$', 'c')),
    CONSTRAINT ck_brd_mobile CHECK (mobile_phone IS NULL OR REGEXP_LIKE(mobile_phone, '^01[016789][0-9]{7,8}$', 'c')),
    CONSTRAINT ck_brd_share CHECK (share_ratio IS NULL OR share_ratio BETWEEN 0.01 AND 100.00),
    CONSTRAINT ck_brd_any CHECK (COALESCE(english_name, mobile_phone, share_ratio) IS NOT NULL));
CREATE TABLE business_kyc_version (business_id VARCHAR(64) NOT NULL, kyc_seq INT NOT NULL, request_record_id VARCHAR(64) NOT NULL,
    created_at DATETIME(3) NOT NULL, created_by VARCHAR(64) NOT NULL,
    CONSTRAINT pk_bkyv PRIMARY KEY (business_id, kyc_seq), CONSTRAINT fk_bkyv_business FOREIGN KEY (business_id) REFERENCES business (business_id),
    CONSTRAINT ck_bkyv_seq CHECK (kyc_seq >= 1));
CREATE TABLE business_representative_kyc (business_id VARCHAR(64) NOT NULL, kyc_seq INT NOT NULL, representative_key VARCHAR(32) NOT NULL,
    birth_date DATE NULL, gender VARCHAR(8) NULL,
    CONSTRAINT pk_brk PRIMARY KEY (business_id, kyc_seq, representative_key),
    CONSTRAINT fk_brk_version FOREIGN KEY (business_id, kyc_seq) REFERENCES business_kyc_version (business_id, kyc_seq),
    CONSTRAINT ck_brk_gender CHECK (gender IS NULL OR gender IN ('MALE', 'FEMALE')),
    CONSTRAINT ck_brk_any CHECK (birth_date IS NOT NULL OR gender IS NOT NULL));
```

- 현재 값 = 사업자별 최신 순번 묶음, 현재 대표자 key 행만 응답(종료 key 행은 새 묶음에 옮기지 않음 — §4A.11 MINOR-E).
- V41 권한: 네 표 `SELECT, INSERT`. KYC 두 표를 읽는 Reader = 상세(가림)·원문 조회 두 개뿐(T-OBS).

### 5.6 S5 — V42/V43(MASTER), V21/V22(ADMIN)

```sql
CREATE TABLE business_beneficial_ownership_version (business_id VARCHAR(64) NOT NULL, ownership_seq INT NOT NULL, request_record_id VARCHAR(64) NOT NULL,
    proposal_id VARCHAR(40) NULL,                       -- 2인 실행이면 제안 ID, 1인이면 NULL
    created_at DATETIME(3) NOT NULL, created_by VARCHAR(64) NOT NULL,
    CONSTRAINT pk_bbov PRIMARY KEY (business_id, ownership_seq), CONSTRAINT fk_bbov_business FOREIGN KEY (business_id) REFERENCES business (business_id),
    CONSTRAINT ck_bbov_seq CHECK (ownership_seq >= 1));
CREATE TABLE business_beneficial_owner (business_id VARCHAR(64) NOT NULL, ownership_seq INT NOT NULL, owner_key VARCHAR(32) NOT NULL, display_order SMALLINT NOT NULL,
    representative_key VARCHAR(32) NULL, name VARCHAR(50) NULL, birth_date DATE NULL,
    nationality CHAR(2) NOT NULL, basis VARCHAR(16) NOT NULL, share_ratio DECIMAL(5,2) NULL,
    CONSTRAINT pk_bbo PRIMARY KEY (business_id, ownership_seq, owner_key),
    CONSTRAINT uk_bbo_order UNIQUE (business_id, ownership_seq, display_order),
    CONSTRAINT uk_bbo_rep UNIQUE (business_id, ownership_seq, representative_key),
    CONSTRAINT fk_bbo_version FOREIGN KEY (business_id, ownership_seq) REFERENCES business_beneficial_ownership_version (business_id, ownership_seq),
    CONSTRAINT ck_bbo_key CHECK (REGEXP_LIKE(owner_key, '^bo_[0-9A-HJKMNP-TV-Z]{26}$', 'c')),
    CONSTRAINT ck_bbo_basis CHECK (basis IN ('SHAREHOLDING', 'CONTROL', 'REPRESENTATIVE')),
    CONSTRAINT ck_bbo_identity CHECK ((representative_key IS NULL) = (name IS NOT NULL AND birth_date IS NOT NULL)),
    CONSTRAINT ck_bbo_linked_values CHECK (representative_key IS NULL OR (name IS NULL AND birth_date IS NULL AND share_ratio IS NULL)),
    CONSTRAINT ck_bbo_rep_basis CHECK (basis <> 'REPRESENTATIVE' OR representative_key IS NOT NULL),
    CONSTRAINT ck_bbo_share CHECK (share_ratio IS NULL OR share_ratio BETWEEN 0.01 AND 100.00),
    CONSTRAINT ck_bbo_share_required CHECK (basis <> 'SHAREHOLDING' OR representative_key IS NOT NULL OR share_ratio IS NOT NULL),
    CONSTRAINT ck_bbo_nationality CHECK (REGEXP_LIKE(nationality, '^[A-Z]{2}$', 'c')),
    CONSTRAINT ck_bbo_order CHECK (display_order BETWEEN 1 AND 20));
-- 2인 제안(원문을 JSON이 아니라 열로 — 보관·파기 범위를 열 단위로 셀 수 있게)
CREATE TABLE business_beneficial_ownership_proposal (proposal_id VARCHAR(40) NOT NULL, business_id VARCHAR(64) NOT NULL, base_ownership_seq INT NOT NULL,
    base_detail_seq INT NOT NULL, base_kyc_seq INT NOT NULL, content_digest CHAR(67) NOT NULL, reason VARCHAR(200) NOT NULL, evidence_ref VARCHAR(128) NOT NULL,
    requested_by VARCHAR(64) NOT NULL, requested_at DATETIME(3) NOT NULL,
    CONSTRAINT pk_bbop PRIMARY KEY (proposal_id), CONSTRAINT fk_bbop_business FOREIGN KEY (business_id) REFERENCES business (business_id),
    CONSTRAINT ck_bbop_digest CHECK (REGEXP_LIKE(content_digest, '^h1:[0-9a-f]{64}$', 'c')));
CREATE TABLE business_beneficial_ownership_proposal_owner (/* business_beneficial_owner와 같은 열·CHECK, (business_id, ownership_seq) 대신 proposal_id */);
CREATE TABLE business_beneficial_ownership_proposal_rep_update (proposal_id VARCHAR(40) NOT NULL, representative_key VARCHAR(32) NOT NULL,
    share_op VARCHAR(5) NOT NULL, share_ratio DECIMAL(5,2) NULL, birth_op VARCHAR(5) NOT NULL, birth_date DATE NULL,
    CONSTRAINT pk_bbopr PRIMARY KEY (proposal_id, representative_key), CONSTRAINT ck_bbopr_ops CHECK (share_op IN ('KEEP','SET','CLEAR') AND birth_op IN ('KEEP','SET','CLEAR')));
```

- 기존 사업자 = 실소유자 버전 0개(이관 없음). V43 권한: 다섯 표 `SELECT, INSERT`.
- ADMIN V21: `admin_business_change_command`에 `change_kind VARCHAR(24) NOT NULL DEFAULT 'BUSINESS_PROFILE'` + CHECK(`'BUSINESS_PROFILE','BENEFICIAL_OWNERSHIP'`) — INSTANT 열 추가 + CHECK COPY(ADMIN 작은 표). ADMIN은 원문을 저장하지 않는다(ID·digest·항목 이름만 — M-5 그대로). V22는 권한 변화 없으면 만들지 않고 번호 비움을 기록.

### 5.7 2인 제안 digest 호환(리뷰 MAJOR-1 — **선택: '기본값이면 새 key를 내지 않아 옛 digest 유지'**)

- 대상: `BusinessChangeProposal.contentMap`(`M/domain/BusinessChangeProposal.kt:62-79`) — 실행 때 저장 content로 digest를 다시 계산(`BusinessCriticalChangeService.kt:133-135`)하므로 같은 content가 같은 정규 JSON을 내야 한다.
- 단계별:
  - S2: contact map에 `roles`는 **`roles ≠ {PRIMARY}`일 때만** 넣는다. 옛 content(V28 뒤 현재 담당자는 모두 primary true)는 `roles` 없음 → 읽을 때 `{PRIMARY}` → 다시 쓰면 `roles` 없음 → 같은 바이트.
  - S3: `registration.industry`는 **null이면 넣지 않는다**(옛 content = 업종 없음).
  - S4: 대표자 map에 `key`는 **값이 있을 때만**(옛 content는 key 없음 → 실행 때 '내용 동일 행 DB key 유지' 규칙). 추가 정보·KYC는 2인 제안에 담지 않는다(§4.6 섞인 저장 거절) → contentMap에 추가 없음.
  - S5: 실소유자는 별도 제안 종류(§8.3) — 기존 contentMap 불변.
- 이유: 무효화 DML(V28 선례)은 승인 대기 중인 정상 제안까지 운영자가 다시 올리게 하고 DML 파일이 단계마다 하나씩 는다. 위 규칙은 옛 content의 의미가 새 모델에서 정확히 '기본값'과 같을 때만 성립하는데, 담당자(V28로 모두 primary)·업종(없음)·key(규칙이 이미 있음) 모두 그렇다. 그래서 **무효화 DML 없음**.
- 시험: T2-09(옛 content 고정 벡터 → digest 바이트 동일, 실행 성공), T3-08, T4-10(같은 형식), T2-10(`roles = {PRIMARY, SETTLEMENT}` 제안은 `roles` 포함 정규 JSON — 기본값과 다른 digest).

---

## 6. API

### 6.1 공통 [구현 관례]

- 흐름 불변: 브라우저 → ADMIN(세션·CSRF·권한·규칙 복제·감사) → TX 밖 서명 채널 → MASTER(엄격 해석 → Use Case → 한 로컬 TX).
- MASTER가 새 key를 **선택 key**로 먼저 받고(배포 MASTER → ADMIN) 계속 선택 key로 둔다(옛 본문 재전송 대비).
- **key 없음 규칙 하나(리뷰 MAJOR-2)**: *"key가 없으면 그 값은 현재 저장된 값을 유지한다. 비교 대상 현재 값이 없을 때만 옛 본문 의미로 정한다."*
  - 대표자 `representativeKey` 없음 → 내용 + 순서가 같은 현재 행의 key(없으면 새 key).
  - 대표자 추가 정보·KYC key 없음 → 그 key의 현재 값 유지(새 대표자면 없음).
  - 담당자 `roles` 없음 → 이름·이메일·전화·순서가 같은 현재 행의 역할 유지, 같은 현재 행이 없으면 `primary`에서 정함(true → `{PRIMARY}`, false → `ROLE_REQUIRED`).
  - `registration.industry` 없음 → 현재 업종 유지(생성은 미분류).
  - 이 규칙이라 옛 ADMIN으로 되돌려도 옛 ADMIN이 모르는 값(역할·추가 정보·업종)을 지우지 않는다. 단 옛 ADMIN은 담당자 2명 이상 상세를 해석하지 못한다(ADMIN `BusinessShapeGoldenSpec` T4-06) → **S2 데이터가 생긴 뒤 ADMIN을 S2 이전으로 되돌리는 것은 지원하지 않는다**(되돌림 = 앞으로 수정 배포). 화면에 원문이 채워지지 않는 KYC 칸이 '유지'로 처리되는 것도 같은 규칙이다(T2-11).
- 오류는 path·code만. 시각·날짜·필드 순서 고정, 지분율은 문자열 십진.

### 6.2 MASTER 프로필 명령(create·update·complete·2인 프로필 제안)

```jsonc
{ "registration": { /* 기존 6키 */, "industry": null | { "code": "OTHER", "listVersion": 1, "otherText": "예시 설명" } },
  "representatives": [ { "name": "…", "representativeType": "SOLE", "representativeKey": null | "rep_…",
      "englishName": null | "GILDONG HONG", "mobilePhone": null | "01012345678", "shareRatio": null | "60.00",
      "birthDate": { "op": "KEEP" } | { "op": "SET", "value": "1980-01-31" } | { "op": "CLEAR" },
      "gender":    { "op": "KEEP" } | { "op": "SET", "value": "MALE" } | { "op": "CLEAR" } } ],
  "contacts": [ { "name": "…", "email": "…", "phoneNumber": "0212345678", "primary": true, "roles": ["PRIMARY", "SETTLEMENT"] } ] }
```

- 대표자 새 key 묶음(`englishName`·`mobilePhone`·`shareRatio`·`birthDate`·`gender`)은 **다섯 개 모두 있거나 모두 없음**(일부만 = 구조 위반) [구현 관례]. 생성에서 가림 칸 op는 SET 또는 `null`(값 없음).
- `roles`가 있으면 `primary`는 `roles ∋ PRIMARY`와 같아야 함(다르면 400). 역할은 집합 — 순서는 지문·저장에서 enum 순서로 정규화.
- `KEEP`은 그 사업자의 현재 대표자 key에만, 아니면 `REPRESENTATIVE_KEY_INVALID`(존재 여부 비노출).
- 2인 프로필 제안 본문에 대표자 새 key 묶음이 있고 값이 현재와 다르면 `BUSINESS_DETAILS_WITH_CRITICAL_CHANGE`(§4.6).

### 6.3 MASTER 실소유자 명령(S5 — 새 operation, 1인 실행·2인 제안·2인 실행)

```jsonc
{ "idempotencyKey", "actor", "correlationId", "businessId": "biz_…", "baseOwnershipSeq": 0, "reason": null | "…", "evidenceRef": null | "…",
  "beneficialOwners": [ { "ownerKey": null | "bo_…", "sameAsRepresentativeKey": null | "rep_…",
      "name": { "op": "KEEP" } | { "op": "SET", "value": "이소유" } | null,       // 동일 행은 null
      "birthDate": { "op": "KEEP" } | { "op": "SET", "value": "1975-05-05" } | null,
      "nationality": "KR", "basis": "SHAREHOLDING", "shareRatio": "30.00" | null } ],
  "linkedRepresentativeUpdates": [ { "representativeKey": "rep_…", "shareRatio": { "op": "SET", "value": "40.00" }, "birthDate": { "op": "KEEP" } } ] }
```

- 모든 key 필수(새 명령이라 옛 본문 없음). 목록 = 전체 교체(빠진 기존 행 = 삭제 → 사유 필수).
- 1인 실행 가능 칸(§4.4 2인 범위 밖)이 아니면 1인 실행은 `BENEFICIAL_OWNERSHIP_APPROVAL_REQUIRED`(저장된 거절) — 제안 operation을 써야 한다.
- 2인 실행 operation 본문 = `proposalId` + `contentDigest`(BIZ-CRIT-APPROVAL-001 실행 본문 관례).

### 6.4 MASTER 조회

- **상세**(골든 단계별 새 판 — 추가형, 기존 키·값 불변):

```jsonc
"registration": { …, "industry": null | { "code", "listVersion", "name", "reviewLevel", "otherText", "retired": false } },
"representatives": [ { "name", "representativeType", "representativeKey", "englishName", "mobilePhone", "shareRatio",
    "birthDate": { "registered": true, "masked": "****-**-**" }, "gender": { "registered": false, "masked": null } } ],
"contacts": [ { "name", "email", "phoneNumber", "primary", "roles": ["PRIMARY"] } ],
"beneficialOwnership": { "ownershipSeq": 3, "owners": [ { "ownerKey", "sameAsRepresentativeKey",
    "name": { "registered": true, "masked": "이**" }, "birthDate": { "registered": true, "masked": "****-**-**" },
    "nationality": "KR", "basis": "SHAREHOLDING", "shareRatio": "30.00", "effectiveShareRatio": "30.00" } ],
  "pendingProposal": null | { "proposalId", "requestedAt" } }
```

  - 가림은 MASTER에서(원문은 일반 응답으로 ADMIN에 오지 않음). 동일 행 name·birthDate = `null`, `effectiveShareRatio` = 대표자 지분율.
- **업종 목록**: 현재 목록 코드 전체 + `listVersion` + `demoValues`(골든 `industry-classification-list-v1`).
- **실소유자 제안 조회**(승인 화면용): 행마다 성명·생년월일 **가림 값**, 국적·근거·지분율 원문, 변경 전후 구분(추가·변경·삭제 — 값 없이 행 단위), `linkedRepresentativeUpdates`는 지분율 원문·생년월일 '변경 있음/없음'만(골든 `beneficial-ownership-proposal-v1`).
- **KYC 원문**(S6): 사업자 하나의 현재 KYC 전체(대표자 생년월일·성별, 실소유자 Own 행 성명·생년월일) 한 스냅샷 — MERCHANT-FLOW-001 §4A.11 FLOW-10 MASTER 쪽 그대로, `no-store`, 골든 `business-kyc-original-v1`. **실소유자 제안 원문**(S6): 제안 하나의 Own 행 성명·생년월일·연결 대표자 생년월일 SET 값(골든 `beneficial-ownership-proposal-original-v1`).

### 6.5 새 값 오류·거절 code [구현 관례 이름]

| code | 종류 | 뜻 |
|---|---|---|
| `PRIMARY_CONTACT_REQUIRED` | 400 `contacts` | REGISTERED 목표에 주 담당자 0명(옛 `REQUIRED`·`PRIMARY_REQUIRED`는 담당자에 더 쓰지 않음) |
| `ROLE_REQUIRED` | 400 `contacts[i].roles` | 역할 0개 |
| `SHARE_REQUIRED` | 400 | 지분 소유 근거에 (실효) 지분율 없음 |
| `SHARE_SUM_EXCEEDED` | 400 | 대표자 또는 실소유자 실효 합 > 100.00 |
| `BASIS_NOT_ALLOWED` | 400 | '대표자' 근거인데 동일 행 아님 |
| `INDUSTRY_CODE_NOT_CURRENT`·`OTHER_TEXT_REQUIRED` | 400 | §4.5 |
| `REPRESENTATIVE_KEY_INVALID`·`BENEFICIAL_OWNER_KEY_INVALID` | 저장된 거절 | key 규칙(존재 여부 비노출) |
| `REPRESENTATIVE_LINKED_TO_OWNER` | 저장된 거절 | 1인 프로필 저장이 연결 대표자 지분율·생년월일 변경·삭제(§4.3) |
| `BUSINESS_DETAILS_WITH_CRITICAL_CHANGE` | 저장된 거절 | 2인 칸 + 대표자 추가 정보·KYC 섞임(§4.6) |
| `BENEFICIAL_OWNERSHIP_APPROVAL_REQUIRED`·`BENEFICIAL_OWNERSHIP_VERSION_CONFLICT` | 저장된 거절 | §6.3·§4.4 |

### 6.6 본문 크기(리뷰 MINOR-2 — 계산 스크립트로 모든 칸 최대 길이·한글 3바이트·최대 개수 가정, `MAX_BODY_BYTES = 16,384`)

| 본문 | 최악 크기(바이트) | 판정 |
|---|---|---|
| 현행 프로필 수정(대표자 5·업태+종목 20·주소 2·담당자 5 기준, 사유 200자·근거 128자) | 11,705 | 통과 |
| 새 프로필 수정(+ 대표자 key·추가 정보·KYC op, 담당자 역할 5개씩, 업종 기타 50자) | 13,778 | 통과(여유 2.6 KB) |
| 새 프로필 + 실소유자 20명(한 본문이었다면) | 21,139 | **초과** |
| 실소유자 명령 단독(20명, 연결 대표자 갱신 5건, 사유·근거 최대) | 9,056 | 통과 |

- 실소유자 1행 최대 366바이트. 그래서 실소유자는 **자기 명령·자기 화면 저장**으로 나눈다(2인 제안 종류와도 맞음). 시험 T5-09: 위 네 본문을 같은 생성기로 만들어 크기 단언(16 KiB 이하 / 초과 시 `BODY_TOO_LARGE`), ADMIN 쪽 본문 상한도 같은 값.

### 6.7 ADMIN API

- 프로필 명령 본문에 §6.2 key(ADMIN `BusinessProfileBodyParser` 같은 엄격 규칙, `BusinessProfileInputRules` 복제 — MASTER 호출 전 400).
- 새 `POST /api/businesses/{businessId}/beneficial-ownership`(OPERATOR — 1인 칸이면 실행, 2인 칸이면 제안 생성 → 승인 대기), 승인 목록·상세·승인/반려는 기존 사업자 승인 화면 경로에 `change_kind = BENEFICIAL_OWNERSHIP`.
- `GET /api/industry-classifications`(OPERATOR·APPROVER, 감사 없음 — 기준정보).
- 원문(S6): 기존 UNMASK 경로에 대상 종류 '사업자 KYC'(targetRef = 사업자 키)·'실소유자 제안'(targetRef = 제안 ID), 공급 Port `BusinessKycOriginalSource`.

### 6.8 골든·계약 변경

| 계약 | 변경 | 단계 |
|---|---|---|
| `business-profile-response-shapes-v5` | 상세 `contacts[].roles` | S2 |
| `…-v6` | `registration.industry` | S3 |
| `…-v7` | `representatives[]` key·추가 정보·가림 KYC | S4 |
| `…-v8` | `beneficialOwnership` | S5 |
| 이력 응답 | 키 불변. `changes`: `contacts` 행 map에 `roles`(값이 `{PRIMARY}`이면 생략 — 옛 이력과 같은 모양), `registration.industry`(코드·이름·버전, 기타 설명 원문), `representatives.details`(영문 이름 마스킹·휴대전화 `****5678`·지분율), `representatives.kyc`·`beneficialOwnership`(값·칸 이름 없음 — BR-BIZ-299 개정) | S2~S5 |
| `industry-classification-list-v1`, `beneficial-ownership-proposal-v1`, `business-kyc-original-v1`, `beneficial-ownership-proposal-original-v1` | 신규 | S3·S5·S6 |
| 목록 v4·내보내기 v1 | 불변 | — |

- 골든·canary 값은 **합성 값만**(예 `가나다`·`1900-01-02`·`01000000000`) — 실존 인물·실제 번호처럼 보이는 값 금지(리뷰 NIT).

### 6.9 멱등 지문 확장 형식(리뷰 MAJOR-2 — `M/application/BusinessCommandFingerprintFields.kt:50-66`)

- **옛 본문 = 옛 바이트**: 새 key가 하나도 없으면 지금 목록 그대로(선택 필드 끝붙임 선례 — 배포를 건넌 같은 키 재전송 = 재생).
- 새 key가 하나라도 있으면 기존 목록(선택 필드 끝붙임까지) **뒤에** 확장 구역을 붙인다. 고정 순서:
  1. 표지 `"fp2"`
  2. 업종: `industryPresent`(`"Y"`/`"N"`) → Y면 `code`·`listVersion`·`otherText`(null `~`)
  3. 대표자: `count` → 행마다 `detailsPresent`(`Y`/`N`) → Y면 `representativeKey`(null `~`)·`englishName`·`mobilePhone`·`shareRatio`·`birthDate.op`·`birthDate.value`·`gender.op`·`gender.value`(op 이름 `KEEP`·`SET`·`CLEAR`, 값 없으면 `~`); N이고 key만 있으면 `representativeKey`만
  4. 담당자: `count` → 행마다 `rolesPresent` → Y면 `roleCount` + 역할(enum 선언 순서로 정렬 — 집합)
- 실소유자 명령 지문(새 명령): `businessId`·`baseOwnershipSeq`·`reason`·`evidenceRef` → `ownerCount` + 행마다 `ownerKey`·`sameAsRepresentativeKey`·`name.op`·`name.value`·`birthDate.op`·`birthDate.value`·`nationality`·`basis`·`shareRatio` → `updateCount` + 행마다 `representativeKey`·`share.op`·`share.value`·`birth.op`·`birth.value`.
- 원문(생년월일·성명 등)이 지문 입력에 들어가지만 저장 지문은 MASTER 비밀 키 HMAC(`h1:` — D-GOV-001 ②)이라 DB 행만으로 대입 확인 불가(기존 L-13 해소 근거 그대로).
- 시험 T2-04: 옛 본문 고정 벡터 지문 불변 / `roles` 순서만 다른 두 본문 같은 지문 / `KEEP` vs `CLEAR` 다른 지문 / 모호성 반례(대표자 1행 + 담당자 2행 vs 대표자 2행 + 담당자 1행, `detailsPresent N`+key vs Y+같은 문자열 자리, 업종 없음 vs 업종 `~` 값) 서로 다른 지문.

---

## 7. 등록 완료 필수 조건 — 새 정의 [결정 D-GOV-040 + BR-BIZ-010]

| 항목 | 지금 | 새 정의 | 근거 |
|---|---|---|---|
| 구분·상호·번호·개업일·업태·종목·사업장 주소·현재 대표자 1명 이상·법인이면 법인등록번호 | 필수 | 유지 | BR-BIZ-010 |
| 사업체 전화 | 필수 | **선택**(형식만) | D-GOV-040 ① |
| 사업체 이메일 | 선택 | 선택 | D-GOV-040 ① |
| 사업자 담당자 정확히 1명·기본 | 필수 | **주 담당자 1명 이상**, 모든 담당자 전화·이메일 유효 | D-GOV-040 ⑧ |
| 영업 담당자 | 새 등록 완료 필수 | 유지 | BR-BIZ-407 |
| 대표자 연락처·추가 정보·KYC·실소유자·업종 | — | 필수 아님 | D-GOV-039·040 ⑨·041, BR-BIZ-296 |

- REGISTERED 수정도 필수값 제거 거절(마지막 주 담당자 역할 제거 = `PRIMARY_CONTACT_REQUIRED`). 기존 REGISTERED는 V33 뒤 조건 충족.

### 7.1 기대값이 바뀌는 기존 시험(정책 완화 아님 — 사용자 결정 반영, 리뷰 MINOR-3)

| 시험 | 바뀌는 기대 | 근거 |
|---|---|---|
| `MT/adapter/persistence/BusinessSchemaSpec.kt:189-196` | 두 번째 현재 행(기본·비기본) 1062 → **성공**(색인 삭제). 같은 현재 순서 1062는 유지 | D-GOV-040 ⑤⑧ |
| `MT/adapter/persistence/BusinessPersistenceFailuresSpec.kt:20-24` | 분류 키 목록에 `business_contact_role.PRIMARY` 추가(옛 두 키 행은 §5.3대로 유지) | D-GOV-040 ⑥ |
| `MT/application/BusinessProfileServiceSpec.kt:413-419` | 위반 예시 키 `uk_bcon_current_primary` → 남아 있는 `uk_bcon_current_order`(분류 결과 기대 불변) | D-GOV-040 ⑧ |
| `BusinessProfileApiSpec`(M) `:347`(`contacts REQUIRED`)·`:771-781`·`:824-826`(`PRIMARY_REQUIRED`) | → `PRIMARY_CONTACT_REQUIRED` | D-GOV-040 ⑧ |
| `BusinessProfileRulesSpec`(M) T4-01·TC-05/09/11 | 2명 TOO_MANY → 통과(6명 TOO_MANY), 1명 비기본 PRIMARY_REQUIRED → DRAFT 통과·REGISTERED `PRIMARY_CONTACT_REQUIRED`, 사업체 전화 누락 REQUIRED → 통과 | D-GOV-040 ①⑤⑧ |
| `AT/merchantops/BusinessShapeGoldenSpec.kt` T4-06 | 상세 contacts 2개 해석 불가 → v5 골든으로 해석 가능(옛 v4 시험은 v4 파일에 대해 유지) | D-GOV-040 ⑤ |
| `AT/merchantops/MasterBusinessGatewaySpec.kt` | 담당자 1명 본문 구조 거절 → 5명까지 수용, 새 code 수용 | D-GOV-040 ⑤ |
| `BusinessProfileServiceSpec`(A) 담당자 1명 규칙 | 복제 규칙 새 정의 | D-GOV-040 |
| `F/screens/BusinessesScreen.bizNorm002.test.tsx` | '사업자 담당자' 칸·문구 → '업무 담당자' | D-GOV-040, BR-BIZ-403 대체 |
| `F/App.businessNextSteps.test.tsx`, `F/screens/MerchantRegistrationScreen*.test.tsx` | 등록 완료 필수 안내 문구(사업체 전화 제거·주 담당자) | D-GOV-040 ①⑧ |
| `F/screens/ApprovalsScreen.businessCriticalChange.test.tsx` 외 `ApprovalsScreen.*` 중 사업자 담당자 라벨 사용분 | 라벨·실소유자 제안 종류 추가 | D-GOV-040, D-GOV-043 ① |
| `F/lib/businessProfile.test.ts` | `MAX_CONTACTS` 1 → 5, 전화 REQUIRED 제거, 새 code 문구 | D-GOV-040 |
| `BusinessProfileFormScreen.salesManager.test.tsx`(F) 담당자 본문 `primary true` | 본문에 `roles` 추가 | D-GOV-040 ⑥ |

- 각 시험 수정에는 "기대값 변경(BIZ-KYC-CONTACT-001 — D-GOV-0xx, 정책 반영)" 주석(B4 관례). 위 목록 밖 기대값 변경은 리뷰 대상.

---

## 8. 사유·인원 분류와 승인 흐름

### 8.1 분류표 [결정 D-GOV-043 ①③ + 기존]

| 항목 | 분류 | 사유 | 인원 |
|---|---|---|---|
| 업무 담당자(추가·삭제·역할·연락처) | 일반 | 선택 | 1인 |
| 사업체 전화·이메일 | 일반 | 선택 | 1인 |
| 대표자 추가 정보·KYC | 사유 필수(등록 완료 사업자 — 첫 입력 포함, 임시저장 선택) | | 1인 |
| 업종분류 | 사유 필수(같음) | | 1인 |
| **실소유자** | 2인(REGISTERED·이력 있는 DRAFT), 1인(이력 없는 DRAFT, 사유 선택) [해석 ← ①] | 2인 경로는 사유·근거 필수 | §4.4 |
| 대표자 행(이름·유형·순서·추가·삭제) | 중요(현행) | 필수 | REGISTERED 2인 — 불변 |

- BR-BIZ-296·292의 임시저장 '사유 필수' 부분은 D-GOV-043 ③으로 완화된다(사용자 결정).

### 8.2 프로필 저장

- 판정 순서: 생명주기 → 사용중지 → version → 변경 계산 → 변경 없음 → 정정 차단 → **섞인 저장 거절** → 2인 필요 → **연결 대표자 보호** → 사유(사유 필수 항목 포함, 없으면 기존 `BUSINESS_CHANGE_REASON_REQUIRED`) → 상태 규칙.
- 2인 프로필 제안 content = 기존 + 담당자 역할·업종·대표자 key(§5.7 기본값 생략). 추가 정보·KYC 없음.
- 공통 '사유 및 비고' 칸 이름(BR-BIZ-304): 사유 필수 항목이 있으면 필수 표시. 안내 문구에 "대표자 추가 정보·업종분류를 바꾸려면 사유가 필요합니다(등록 완료 사업자)" 추가.

### 8.3 실소유자 2인 승인(리뷰 MAJOR-4 — 별도 제안 종류)

- 제안: OPERATOR가 실소유자 카드에서 저장 → ADMIN(권한·규칙 복제·사유 카드번호 패턴·근거 참조) → MASTER 제안 operation: 사업자 잠금 → 기대 `ownershipSeq` → Aggregate 규칙(현재 대표자 key 입력) → 제안 행 + 제안 소유자 행 + 연결 대표자 갱신 행 INSERT(원문은 **MASTER 제안 표 열에만**) → digest = `h1:` HMAC(정규 JSON {businessId, baseOwnershipSeq, baseDetailSeq, baseKycSeq, owners, linkedRepresentativeUpdates}). ADMIN에는 제안 ID·digest·항목 이름만(M-5 그대로).
- 승인: APPROVER(요청자 ≠ 승인자, 직전 TOTP — Demo 간편 로그인 세션은 재인증 생략 DEMO 한정, PII-MASKING-POLICY §5.3) — 승인 화면은 §6.4 제안 조회(성명·생년월일 가림, 국적·지분율·근거 원문). 원문 확인이 필요하면 **UNMASK**(승인자도 UNMASK 권한 필요, 감사 `UNMASK_REQUESTED` target = 제안 ID).
- 실행: MASTER가 저장된 제안 행으로 digest를 다시 계산 → 대조 → 사업자 잠금 → base 세 순번이 현재와 같은지(다르면 `BENEFICIAL_OWNERSHIP_VERSION_CONFLICT` — 승인 화면 INVALIDATED) → Aggregate 규칙 재판정(현재 대표자 key) → 실소유자 새 버전(+ 필요 시 대표자 추가 정보·KYC 새 버전) + 이력 + `admin_request` 한 TX.
- 반려·무효: 제안 행은 그대로(INSERT 전용, 상태 = ADMIN 명령 행·근거 실행 여부).
- **보관·파기**: 제안 표 원문은 KYC 원문과 같은 등급 — BR-BIZ-302(LIVE 전 기간 결정, 그때까지 파기 기능 없음) 적용 대상에 **제안 표 세 개를 명시**한다. KYC-RETENTION-001 범위 = `business_representative_kyc`·`business_beneficial_owner`·`business_beneficial_ownership_proposal_owner`·`…_proposal_rep_update`(원문 열 목록 §5.5·§5.6). 원문이 JSON에 섞이지 않아 열 단위 파기가 가능하다.

---

## 9. PII 가림·원문 조회

### 9.1 항목별

| 항목 | 화면 | MASTER 상세 응답 | 변경 이력 | 감사·로그 | 원문 조회 |
|---|---|---|---|---|---|
| 업무 담당자 이름·전화·이메일(복수)·역할 | 원문 | 원문 | 마스킹 + 역할 원문 | 없음 | 해당 없음(상세 열람 감사) |
| 대표자 영문 이름·휴대전화·지분율 | 원문(D-GOV-039) | 원문 | 영문 이름 `G***`·`****5678`·지분율 원문 | 없음 | 해당 없음 |
| 대표자 생년월일·성별 | `****-**-**`·`*` | `{registered, masked}` | 'KYC 변경'만 | 없음 | UNMASK |
| 실소유자 성명·생년월일(직접 입력) | `홍**`·`****-**-**` | 같음 | '실소유자 변경'만(값 없음) | 없음 | UNMASK |
| 실소유자 **국적** | **원문** — D-GOV-043 ⑤ 사용자 결정으로 BR-BIZ-297의 '실소유자 가림'을 이 칸만 **의도적으로 부분 완화** | 원문 | 값 없음 | 없음 | 해당 없음 |
| 실소유자 근거·지분율·'대표자와 동일' 여부 | 원문 — 지분율·동일 여부는 BR-BIZ-297·D-FLOW-005 ⑥, **근거 원문은 [해석]**(지분율과 같은 비식별 업무 정보) | 원문 | 값 없음 | 없음 | 해당 없음 |
| 업종 코드·이름·심사 수준·기타 설명 | 원문 | 원문 | 원문 | 설명 원문 금지 | 해당 없음 |

- 위에 명시하지 않은 새 실소유자 항목은 기본 **가림**(리뷰 MAJOR-3 — 새 항목 추가 시 원문 표시는 결정이 필요).

### 9.2 원문 조회(UNMASK) [결정 BR-BIZ-297·298]

- 권한 `UNMASK`(Demo seed 미부여, SECURITY_ADMIN 2인 부여) + 사유(카드번호 패턴 거부 — X-9 이행) + 직전 TOTP(Demo 간편 로그인 세션 생략은 DEMO 한정) + 조회마다 `UNMASK_REQUESTED` 1행(`SUCCESS` = 허가됨, MASTER 실패 시 원문 없는 고정 오류·추가 감사 없음).
- 대상 두 종류: 사업자 KYC 현재 값 전체(대표자 생년월일·성별 — D-GOV-039로 성별 포함, 실소유자 Own 행 성명·생년월일), 실소유자 제안 하나의 원문(§8.3).
- 화면: '원문 보기'는 UNMASK 권한일 때만, 결과는 화면 메모리만(저장소·URL 없음), 수정 폼 원문 채움 없음.

### 9.3 감사

- 상세 열람 `BUSINESS_VIEWED` 현행 1행(새 원문 항목 열람 포함). 저장 감사 detail에 값 없음, 플래그만(`kyc=Y|N`, `owners=Y|N`) [구현 관례].

### 9.4 PII-MASKING-POLICY 반영안(각 단계 커밋에서 — 지금 다른 작업이 그 파일 수정 중)

- §3 #3·#4·#5 '담당자' → '업무 담당자(복수)'. #26 KYC: 성별 추가·'성별 수집 안 함' 삭제, 국적 원문(D-GOV-043 ⑤ 부분 완화 명기), 인원 제한 없음, 실소유자 제안 표 저장 위치. 새 행: 대표자 영문 이름·휴대전화·지분율(원문), 업종 기타 설명(카드번호 패턴 거부), 대표자 key·실소유자 key(#25 내부 키).
- §4.1 생년월일 `****-**-**`·성별 `*`. §4.4 적용 목록에 업종 기타 설명·UNMASK 사유. §5.1 S6 완료 시 첫 적용 데이터.

---

## 10. UI 배치(`BusinessProfileFormScreen.tsx` `fieldSections`)

카드 순서: **사업자 정보 → 대표자 → 실소유자 → 업무 담당자 → 영업 담당자(새 등록 완료만)**.

### 10.1 사업자 정보(옛 '회사') — **S1, 데이터·API 변경 없이 바로 시작 가능**

| 줄 | 왼쪽 | 오른쪽 |
|---|---|---|
| 1 | 사업체 구분 | 사업자등록번호(HelpTip 현행) |
| 2 | 상호 | 영문 상호 |
| 3 | 법인등록번호(법인만) | 개업일 |
| 4 | 업종분류(S3 — 드롭다운 + HelpTip + 심사 수준 배지, '기타'면 설명) | — |
| 5 | 업태 · 종목 한 행(전체 폭) | |
| 6 | 사업장 주소(전체 폭) | |

- S1 범위: 카드 이름, 칸 배치(1~3·5·6), 사업체 전화·이메일을 이 카드에서 빼서 **업무 담당자 영역의 '사업체 연락처(선택)' 한 줄**(전화·이메일 두 칸)로 옮김. S1 시점에는 등록 완료 규칙이 아직 그대로라 사업체 전화의 † 표시를 그 줄에서 유지하고, S2에서 † 제거·'(선택)'. 본문·API·서버 규칙 불변(칸 위치만) → 화면 시험만.
- 업종분류 HelpTip(S3): "카드사 가맹점 등록 심사와 위험 관리에서 보는 업종입니다. 표시용이며 등록·MID 발급에는 영향이 없습니다. 목록은 Demo 값입니다." 빈 값 '미분류', 배지 일반·강화·제한(ADMIN-DS-001 토큰), 사용 중지 코드 '(사용 중지)'.

### 10.2 대표자(S4)

- 대표자마다: 1줄 이름·유형, 2줄 이름(영문)·휴대전화, 3줄 생년월일·성별(남·여), 4줄 지분율(%). 가림 칸은 '등록됨(가림)' + '바꾸기'·'지우기'(지우기 = 사유 필수 표시). 모두 '(선택)'. 실소유자와 연결된 대표자는 지분율·생년월일 칸 잠금 + 안내 "실소유자 카드에서 바꿉니다(승인 필요)".

### 10.3 실소유자(S5 — 카드 자체 저장 단추)

- 안내: "AML 확인용 최소 정보입니다. 25% 이상 지분 소유자를 우선 확인하세요(25% 미만도 등록할 수 있습니다)." [Demo 안내]
- 행마다: '대표자와 동일'(기본 해제) → 체크 시 대표자 고르기, 성명·생년월일 숨김('대표자 n과 같음'), 지분율은 대표자 값 표시(변경 = 연결 대표자 갱신 칸). 해제 시 성명·생년월일(가림 칸 규칙). 국적(ISO 전체 목록 — 검색 선택, 모든 행 필수), 확인 근거, 지분율(근거 '지분 소유'만 †).
- '실소유자 추가'(20명 도달 시 비활성 + 안내), 행 삭제(사유 필수 안내), 합계 표시.
- 카드 하단 '실소유자 저장'(등록 완료 사업자는 '승인 요청' — 사유·근거 칸), 대기 제안이 있으면 '승인 대기 중' 표시·편집 잠금. 프로필 저장 단추와 독립(본문 분리 — §6.6).

### 10.4 업무 담당자(S2)

- 담당자마다: 이름·이메일·전화 + 역할 체크(주 담당자·계약·정산·기술·보안). '담당자 추가'(최대 5)·'삭제'. 안내: "사업자 측에서 PayCore와 실제로 연락하는 담당자입니다. 등록 완료에는 주 담당자 1명 이상이 필요합니다(PayCore 내부 등록·영업 담당자와 다릅니다)." † = 주 담당자.
- 아래 '사업체 연락처(선택)' 한 줄(S1에서 옮긴 사업체 전화·이메일).

### 10.5 그 밖 화면(리뷰 MINOR-4)

- `F/lib/businessProfile.ts`: 라벨(`registration.phoneNumber` '사업체 전화' 유지), `MAX_CONTACTS`, 새 code 문구(`PRIMARY_REQUIRED` 문구 `:383` 대체), 전화 형식 안내 `:397` + 휴대전화 안내.
- `F/screens/BusinessesScreen.tsx` 상세 InfoCard(`:1290-1294` 대표자 등): 업무 담당자 복수·역할, 대표자 추가 정보·가림 KYC, 실소유자 카드(**다른 작업이 이 파일 수정 중 — S2 시작 전 커밋 확인**).
- `F/components/BusinessCriticalChangeApproval.tsx`: 실소유자 제안 종류 표시(가림 값·원문 칸·UNMASK 단추).
- `F/lib/merchantChangeTypes.ts`: 새 변경 종류 라벨(`BusinessContactRolesChanged` 등 — 이력 changeType 이름 [구현 관례]), `BeneficialOwnershipChanged` '실소유자 변경'.
- `F/api/adminApi.ts`·`F/test/fakeApi.ts`(다른 작업 수정 중 — 같은 주의).

---

## 11. 구현 구조·JPA·jOOQ·기술 조합

### 11.1 이름·위치(기존 `com.paycore.master.merchant`·`com.paycore.admin.merchantops`/`approval` 안, 새 모듈·`@NamedInterface` 변경 없음)

| 대상 | 이름 |
|---|---|
| Domain 값 | `ContactRole.kt`, `RepresentativeKey.kt`, `RepresentativeDetails.kt`, `RepresentativeKyc.kt`(+ `Gender`), `EnglishPersonName.kt`, `MobilePhoneNumber.kt`, `ShareRatio.kt`, `CountryCode.kt`(ISO 고정 사본), `IndustrySelection.kt`, `BeneficialOwnerKey.kt` |
| Aggregate | `BeneficialOwnership.kt`(+ `BeneficialOwner`·`OwnerIdentity`·`OwnershipBasis` 같은 파일 — §14 작은 타입 규칙) → `BeneficialOwnershipRepository` / `JpaBeneficialOwnershipRepository` |
| Store | `BusinessRepresentativeDetailStore`→`JpaBusinessRepresentativeDetailStore`, `BusinessKycStore`→`JpaBusinessKycStore`, `BeneficialOwnershipChangeProposalStore`→`JpaBeneficialOwnershipChangeProposalStore` |
| Entity | `JpaBusinessContactRoleEntity`, `JpaBusinessRepresentativeDetail(Version)Entity`, `JpaBusinessKycVersionEntity`, `JpaBusinessRepresentativeKycEntity`, `JpaBusinessBeneficialOwnership(Version)Entity`, `JpaBusinessBeneficialOwnerEntity`, 제안 Entity 3종, `JpaIndustryClassificationEntity`(읽기) + 각 Mapper |
| Reader | `IndustryClassificationReader`→`JooqIndustryClassificationReader`, `BusinessKycOriginalReader`→`JooqBusinessKycOriginalReader`, `BeneficialOwnershipProposalReader`→`Jooq…` |
| Use Case·Service | `BeneficialOwnershipCommandUseCase`/`BeneficialOwnershipService`(MASTER), ADMIN `BeneficialOwnershipChangeService`, `BusinessKycOriginalSource`→`HttpMasterBusinessKycOriginalSource` |

### 11.2 JPA 선택(이번 코드 기준)

- **순수 Domain ↔ Entity**: "지분 소유면 지분율 필수·합계 ≤100·'대표자' 근거는 동일 행만"은 `BeneficialOwnership`이 DB 없이 판정, `JpaBusinessBeneficialOwnerEntity`는 열만. 이유: 빠른 Domain 시험·Domain의 Spring/JPA 비의존(ArchUnit 기존 규칙). 주의: KEEP/SET/CLEAR 해석은 Application이 현재 버전 값과 합쳐 **완성된 새 값**을 만든 뒤 Mapper에 준다(Entity에 op가 들어가지 않음).
- **INSERT 전용**: 역할·버전·제안 Entity는 `@Immutable` + `persist`만(Spring Data `save`가 merge가 될 수 있음 — `PessimisticRowLock.kt` 관례). DB 권한 `SELECT, INSERT`로 이중 방어(UPDATE·DELETE 1142 시험).
- **연관관계 매핑 없음**: 역할·버전 행은 `@OneToMany` cascade 없이 `IN (…)` 한 번 조회. 이유: 현재 행만 명시 조회 관례, orphanRemoval DELETE·N+1 방지. 주의: persist 순서(담당자 → flush → 역할, 버전 머리 → 행).
- **잠금**: 모든 저장·제안·실행은 사업자 행 `PESSIMISTIC_WRITE`(`lockRow`) 뒤, 순번 = 잠금 아래 `max + 1` + PK 이중 방어. 이유: 합계·현재 대표자 key·대표자 삭제 vs 실소유자 연결은 여러 행·여러 Aggregate 규칙. 주의: 잠금 순서 사업자 → 하위 행 고정, 외부 호출 TX 밖.
- **version**: 프로필 = `business.version`(역할·업종·추가 정보·KYC만 바꿔도 +1), 실소유자 = `ownershipSeq`(Aggregate 기대 version — 프로필 version 불변). 생성 열은 `insertable = false, updatable = false`, `ddl-auto: validate`.

### 11.3 jOOQ(CQRS)

- 상세 Reader 확장(현재 버전 + 현재 대표자 key 조인, 가림은 MASTER `BusinessPiiMask` — view 타입이 가린 값만 담게). 목록·내보내기·번호 조회 Reader는 KYC·실소유자·추가 정보 표를 SELECT하지 않음(T-OBS). 원문 Reader는 한 스냅샷(`readOnly` + `REPEATABLE_READ` 또는 한 SQL). 업종 검색 조건은 S7. jOOQ 생성 = 파일 SQL만(Java migration 금지).

### 11.4 기술 조합

- Boot 4.1.1 BOM·Kotlin 2.3.21·Modulith 2.1.1 그대로, 새 의존성 없음. 국적 목록은 JDK `Locale.getISOCountries()`가 아니라 **고정 사본 + 사본 버전**(JDK 바뀌면 검증 결과가 바뀌지 않게) [구현 관례].
- **Kafka/Redis 도입 없음**: MASTER 한 DB 로컬 TX의 기준정보 변경이다. 멱등 = `admin_request` UNIQUE + HMAC 지문, 동시성 = MySQL 잠금·UNIQUE·PK, 원문 비캐시 = `no-store`. Kafka/Redis는 이 보장을 대신하지 않고 도입 근거(소비자·공유 캐시)가 없다(ADR-001). Outbox 없음, 권리 Snapshot 불변.

---

## 12. BR 대장 변경안(`docs/rules/BIZ.md` — 각 단계 커밋에서 반영, 번호는 반영 시점 확인)

- 대장 "다음 사용 ID: BR-BIZ-470"(`docs/rules/BIZ.md:6`). **470~509 예약 제안**.

### 12.1 기존 행 개정(새 행으로 되풀이하지 않음 — 리뷰 MINOR-6)

| ID | 처리 | 근거 |
|---|---|---|
| BR-BIZ-010 | 개정: '사업체 연락처' 삭제, '사업자 담당자 1명' → '주 담당자 1명 이상(유효 전화·이메일)' | D-GOV-040 ①⑧ |
| BR-BIZ-042·307 | 개정: '담당자' = 업무 담당자(복수), 대표자 영문 이름·휴대전화·지분율 원문 추가 | D-GOV-039·040 |
| BR-BIZ-292 | 부분 대체: 업종분류 부분 → BR-BIZ-481~485. **가상자산·가맹점 등급 문장은 이 행에 남김**(리뷰 NIT — 업종과 분리) | D-GOV-042 |
| BR-BIZ-294 | 대체됨 → BR-BIZ-475·477·478·479 | D-GOV-039·041 |
| BR-BIZ-295 | 대체됨 → BR-BIZ-480(규칙)·486(25% 안내 Demo값 — 리뷰 NIT 분리) | D-GOV-041 |
| BR-BIZ-296 | 개정: KYC 입력 위치 = 등록·수정 폼(실소유자는 실소유자 카드 명령), 사유 = 등록 완료 사업자 필수·임시저장 선택, 실소유자 인원은 BR-BIZ-487 | D-GOV-039, D-GOV-043 ①③ |
| BR-BIZ-297 | 개정: 가림 대상에 대표자 성별 추가(원문 조회 포함), 실소유자 **국적은 원문**(D-GOV-043 ⑤ — 부분 완화 명기), 원문 조회 대상에 실소유자 제안 추가 | D-GOV-039, D-GOV-043 ⑤ |
| BR-BIZ-299 | 개정: 칸마다 KEEP/SET/CLEAR(실소유자 성명·생년월일은 CLEAR 없음 — 행 삭제), KYC·실소유자 변경 이력은 'KYC 변경'·'실소유자 변경' + 사유만(D-FLOW-008 ③), 일반 응답에 원문 없음 | D-FLOW-008 ①③, D-GOV-041 |
| BR-BIZ-306 | 부분 대체: 대표자 KYC는 프로필 저장, 실소유자는 실소유자 카드 별도 명령(D-GOV-038 ⑦ + [해석] — 2인 승인·본문 크기), 리스크 표시·담보는 섹션 저장 유지 | D-GOV-039, D-GOV-038 ⑦, D-GOV-043 ① |
| BR-BIZ-403 | 대체됨 → BR-BIZ-470 | D-GOV-040 ⑤ |
| BR-BIZ-414 | 대체됨 → BR-BIZ-472·489 | D-GOV-040 ⑧ |

### 12.2 새 확정 행

| ID | 규칙 | 상태 | 근거 |
|---|---|---|---|
| BR-BIZ-470 | 사업자 측 연락 담당자는 '업무 담당자'이며 여러 명 등록할 수 있다 | 확정 | D-GOV-040 ⑤ |
| BR-BIZ-471 | 한 업무 담당자에 여러 역할을 줄 수 있고 역할은 주 담당자·계약·정산·기술·보안이다 | 확정 | D-GOV-040 ⑥⑦ |
| BR-BIZ-472 | 등록 완료에는 주 담당자 1명 이상과 유효한 전화번호·이메일이 필요하다 | 확정 | D-GOV-040 ⑧ |
| BR-BIZ-473 | 사업체 대표전화·공용 이메일은 선택이며 등록 완료 필수가 아니고 기존 데이터를 유지한다 | 확정 | D-GOV-040 ①② |
| BR-BIZ-474 | 사업체·대표자·업무 담당자 연락처는 따로 관리하고 운영 연락은 업무 담당자 기준이며, 대표자 연락처 필수 여부는 계약·심사 정책에서 정한다 | 확정 | D-GOV-040 ③④⑨ |
| BR-BIZ-475 | 대표자에 이름(영문)·생년월일·성별(MALE·FEMALE)·휴대전화·지분율을 받으며 선택 항목이다 | 확정 | D-GOV-039, D-GOV-043 ④ |
| BR-BIZ-476 | 업무 담당자 전화는 숫자 8~12자리(0/1 시작), 대표자 휴대전화는 01[016789] + 7~8자리다 | 확정 | D-GOV-043 ⑦ |
| BR-BIZ-477 | 실소유자는 성명·생년월일·국적·지분율·확인 근거(지분 소유·사실상 지배 등·대표자)를 관리하고 영문명 등은 AML 규격 확정 때 더한다 | 확정 | D-GOV-041 ①⑦⑧ |
| BR-BIZ-478 | '대표자와 동일'은 기본 미선택이며 선택하면 대표자 정보를 쓰고, 그 지분율은 대표자 지분율이다 | 확정 | D-GOV-041 ②, D-GOV-043 ⑥ |
| BR-BIZ-479 | 실소유자 국적은 ISO 3166-1 alpha-2 전체 목록에서 고르고 원문 표시한다 | 확정 | D-GOV-043 ⑤ |
| BR-BIZ-480 | 실소유자 지분율은 근거가 지분 소유일 때만 필수이고 0.01~100%, 합계 100% 이하이며 25% 미만도 등록할 수 있다 | 확정 | D-GOV-041 ④⑤⑥ |
| BR-BIZ-481 | 업종분류는 공통 코드 INDUSTRY_CLASSIFICATION(버전 관리)에서 고르고 빈 값 = 미분류, '기타'는 설명 필수. MCC·카드사 대응표는 카드사 규격 확보 뒤 | 확정 | D-GOV-042 ① |
| BR-BIZ-482 | 업종분류·심사 수준은 표시용(배지·검색 조건)이며 등록·MID 발급 효과가 없고 변경은 운영자 1인 + 사유 + 이력이다 | 확정 | D-GOV-042 ②, BR-BIZ-292 |
| BR-BIZ-483 | 등록 불가 업종은 목록에 넣지 않고 Site 심사 거절 PROHIBITED_BUSINESS로 처리한다 | 확정 | D-GOV-042 ③ |
| BR-BIZ-484 | 업종은 사업자 단위로 판단한다(Site별은 카드사 확인 C-6 뒤) | 확정 | D-GOV-042 ④ |
| BR-BIZ-485 | 업종 목록은 조사 §4.1의 19개(심사 수준 포함)다 | Demo값 | D-GOV-042 ⑤ |
| BR-BIZ-486 | 실소유자 25% 기준은 입력 거부가 아니라 안내 문구다 | Demo값 | D-FLOW-005 ⑦, D-GOV-041 ⑥ |
| BR-BIZ-487 | 실소유자는 업무 인원 제한이 없고 한 번에 20명까지 저장한다(기술 상한 — 본문 한도) | 확정 | D-GOV-041 ③, D-GOV-043 ⑧ |
| BR-BIZ-488 | 실소유자 변경은 2인 승인이다. 대표자 추가 정보·업종분류는 운영자 1인 + 사유, 업무 담당자는 일반 정보다. 2인 대상 변경과 KYC 변경은 한 저장에 섞을 수 없다. 등록 완료 사업자의 KYC·업종 변경은 첫 입력 포함 사유 필수, 임시저장은 선택이다 | 확정 | D-GOV-043 ①②③ |
| BR-BIZ-489 | 사업자 폼 첫 카드는 '사업자 정보'(업종분류 포함, 업태·종목 한 행)이고 사업체 전화·이메일은 업무 담당자 영역의 선택 줄에 둔다 | 확정 | D-GOV-038 ①~④ |

### 12.3 제안 행([해석]·[구현 관례] — D-GOV-005 ④)

| ID | 규칙 | 근거 |
|---|---|---|
| BR-BIZ-490 | 업무 담당자마다 역할 1개 이상·전화·이메일 필수, 같은 이름·이메일·전화 중복 거절, 기술 상한 5명, 임시저장은 0명·주 담당자 없음 허용, 주 담당자 여러 명 허용 | [해석] §4.2 |
| BR-BIZ-491 | 주 담당자 1명 이상은 Domain·ADMIN·화면 규칙, DB는 역할 값·중복·고아 역할만 | [해석] §5.3 |
| BR-BIZ-492 | 기존 기본 사업자 담당자(현재 행)는 주 담당자로 이관하고 종료 행에는 역할을 만들지 않는다 | [해석] §5.3 |
| BR-BIZ-493 | 대표자 추가 정보·KYC는 대표자 안정 key에 붙고 대표자 동일성·중요 판정에 들어가지 않는다 | [해석] §4.1 |
| BR-BIZ-494 | 대표자 지분율 합은 100 이하, 생년월일은 1900-01-01~판정일(KST) | [해석]·[구현 관례] §4.3 |
| BR-BIZ-495 | 실소유자와 연결된 대표자의 지분율·생년월일 변경·대표자 삭제는 1인 프로필 저장에서 거절하고 실소유자 명령(2인)으로 한다 | [해석 ← D-GOV-043 ①⑥] §4.3 |
| BR-BIZ-496 | 2인 칸 변경과 대표자 추가 정보(원문 칸 포함)·KYC가 한 저장에 섞이면 거절한다 | [해석 ← D-GOV-043 ②, Coordinator 결정] §4.6 |
| BR-BIZ-497 | 실소유자 2인 범위는 등록 완료 사업자와 계약·가맹점 이력 있는 임시저장, 이력 없는 임시저장은 1인 | [해석 ← D-GOV-043 ①] §4.4 |
| BR-BIZ-498 | '대표자' 근거는 '대표자와 동일' 행만, 직접 입력 행은 성명·생년월일·국적 필수, 동일 행도 국적 필수, 한 대표자를 두 행이 가리킬 수 없다 | [해석] §4.4 |
| BR-BIZ-499 | 실소유자 제안 원문은 MASTER 제안 표 열에만 두고 ADMIN에는 ID·digest·항목 이름만, 승인 화면은 가림 값, 원문은 UNMASK, 보관·파기는 BR-BIZ-302 범위 | [해석] §8.3 |
| BR-BIZ-500 | 업종 선택은 (목록 버전, 코드)로 저장, 새 선택은 현재 목록만, 이력에 코드·이름·버전 | [해석] §4.5 |
| BR-BIZ-501 | 업종 '기타' 설명은 1~50자, 제어 문자·카드번호 패턴 거부 | [조사 §4 ③] |
| BR-BIZ-502 | 새 key가 없는 요청은 저장된 값을 유지하고, 비교할 현재 값이 없을 때만 옛 본문 의미로 정한다 | [구현 관례] §6.1 |
| BR-BIZ-503 | 2인 제안 content는 새 항목이 기본값이면 key를 내지 않아 옛 제안의 digest를 유지한다 | [구현 관례] §5.7 |

---

## 13. 시험 계획

Fixture: Domain Factory → Named Fixture(`aRegisteredBusinessWithPrimaryContact()`, `aContactWithRoles(PRIMARY, SETTLEMENT)`, `aShareholdingOwner("30.00")`, `anOwnerSameAsRepresentative(key)`, `anIndustrySelection(OTHER, "합성 설명")`) → Fixture Monkey(정상 Fixture는 불변식 만족 — 지분율 합·근거·key를 독립 random으로 만들지 않음, 무효 Fixture는 이름에 의도). 모두 `src/test`, 값은 합성 값.

| T-ID | 계층 | 내용 |
|---|---|---|
| T1-01 | 화면 | S1: 카드 이름 '사업자 정보', 업태·종목 한 행, 사업체 전화·이메일이 업무 담당자 영역 '사업체 연락처(선택)' 줄에 있고 본문 바이트 불변(같은 입력 → 같은 요청 본문) |
| T2-01 | Domain | REGISTERED 주 담당자 0 → `PRIMARY_CONTACT_REQUIRED`, 1·2명 통과, 사업체 전화 없음 통과 |
| T2-02 | Domain | 역할 0 `ROLE_REQUIRED`, 중복 DUPLICATE, 6명 TOO_MANY, DRAFT 0명·주 담당자 없음 통과 |
| T2-03 | Domain | 역할만 바뀜 = 행 종료 + 추가, 일반(SINGLE), 이력 `roles`(`{PRIMARY}`면 생략) |
| T2-04 | 지문(M) | §6.9 벡터 전부 |
| T2-05 | Migration | V32~V34: PRIMARY 백필 수 = 현재 기본 행 수, 종료 행 역할 0, inspect 0건, precheck 비기본 >0 실패, 색인 삭제 뒤 현재 2명 INSERT 성공, revert 정확성 |
| T2-06 | API(M) | 담당자 2명·역할 복수 저장 → 골든 v5, 등록 완료 주 담당자 없음 400 |
| T2-07 | 권한 | runtime `business_contact_role` UPDATE·DELETE → 1142 |
| T2-08 | ADMIN·화면 | 규칙 복제 공통 벡터 = MASTER, 역할 체크·† 주 담당자, '업무 담당자' 문구 |
| T2-09 | digest | 옛 제안 content 고정 벡터 → 재계산 digest 바이트 동일 + 실행 성공 |
| T2-10 | digest | `roles = {PRIMARY, SETTLEMENT}` 제안은 `roles` 포함 JSON, 기본값과 다른 digest |
| T2-11 | 호환 | `roles` 없는 본문: 같은 현재 행 → 역할 유지(SETTLEMENT 보존), 새 행 → primary에서, primary false + 새 행 → `ROLE_REQUIRED` |
| T3-01 | Domain | 업종 null 통과, OTHER 설명 없음/다른 코드 설명, 설명 카드번호 공통 벡터 |
| T3-02 | Domain | 옛 버전 유지 저장 통과, 바꾸며 옛 버전 → `INDUSTRY_CODE_NOT_CURRENT`, REGISTERED 업종 첫 선택 사유 없음 → `BUSINESS_CHANGE_REASON_REQUIRED`, DRAFT 사유 없음 통과 |
| T3-03 | Migration | V36 seed 19행 = 조사 표 대조, CURRENT 하나, FK·CHECK 위반 거부 |
| T3-04 | ArchUnit | 권리·정산·Route·결제 허용·MID 발급 코드 → `Industry*`·`BeneficialOwner*`·`*Kyc*` 의존 금지 |
| T3-05 | 골든 | list-v1, 상세 v6, 이력 코드·이름·버전 |
| T3-08 | digest | 업종 null 옛 content digest 동일 |
| T4-01 | Domain | 추가 정보·KYC만 변경 = 대표자 집합 변경 아님(2인 아님, REGISTERED 사유 필수), 이름 변경 = 현행 2인 |
| T4-02 | Domain·API | MERCHANT-FLOW-001 §4A.11 key 시험 목록 전부 |
| T4-03 | Domain | 휴대전화(`01012345678` 통과·`0101234567` 통과·`01512345678` 거부·`0212345678` 거부), 성별 2값, 지분율 형식·합, 생년월일 경계 |
| T4-04 | Application | KEEP·SET·CLEAR → 새 KYC 버전, CLEAR 사유 없음 거절, 변경 없으면 버전 0행 |
| T4-05 | Migration | V38~V41 key 백필 수·형식·현재 UNIQUE, 추가 정보·KYC 표 CHECK |
| T4-06 | 응답 | 상세에 생년월일·성별 canary 부재, `registered`, 종료 key 값 없음 |
| T4-07 | Domain | 섞인 저장(상호 변경 + 휴대전화 변경) → `BUSINESS_DETAILS_WITH_CRITICAL_CHANGE`, 상호 + 업종 → 2인 제안(업종 포함) |
| T4-08 | Domain | 연결 대표자 지분율·생년월일 변경·삭제 → `REPRESENTATIVE_LINKED_TO_OWNER`, 연결 없는 대표자는 1인 + 사유 |
| T4-10 | digest | 대표자 key 없는 옛 content digest 동일 |
| T5-01 | Domain | 실소유자: 지분 소유 지분율 없음 `SHARE_REQUIRED`(동일 행 = 대표자 지분율 없음), 사실상 지배 통과, 합 100.00/100.01, 24.99 통과, `BASIS_NOT_ALLOWED`, 같은 대표자 두 행, 국적 없음(동일 행 포함) REQUIRED, 21명 TOO_MANY, Own 행 성명 CLEAR 구조 거절 |
| T5-02 | Application | 1인 칸(이력 없는 DRAFT) 실행, REGISTERED 1인 → `BENEFICIAL_OWNERSHIP_APPROVAL_REQUIRED`, TERMINATED `BUSINESS_NOT_ACTIVE`, INACTIVE `BUSINESS_INACTIVE`, 순번 불일치 CONFLICT |
| T5-03 | 동시성(실제 MySQL) | 같은 순번 실소유자 저장 2건 → 1 성공·1 CONFLICT, 대표자 삭제 vs 실소유자 연결 동시 → 직렬화 결과 중 하나(끊긴 연결 저장 0), 제안 실행 vs 프로필 저장(연결 대표자) 동시 |
| T5-04 | 2인 흐름 | 제안 → 승인(요청자 ≠ 승인자·TOTP) → 실행 digest 재계산 대조, base 순번 변경 시 INVALIDATED, 승인 화면 응답에 성명·생년월일 원문 없음·국적·지분율 원문 |
| T5-05 | 이력·로그 | '실소유자 변경' 항목 값 없음, MASTER·ADMIN 로그 canary 0건, ADMIN DB에 원문 열 없음 |
| T5-06 | Migration·권한 | V42·V43 CHECK(동일 행 값 NULL·국적 필수·근거), 다섯 표 UPDATE·DELETE 1142, ADMIN V21 종류 열 |
| T5-09 | 본문 크기 | §6.6 네 본문 생성기 크기 단언, 20명 실소유자 명령 ≤ 16 KiB |
| T6-01 | ADMIN | UNMASK 두 대상: 권한 없음 DENIED·MASTER 미호출, 재인증 실패, 사유 카드번호 패턴 거부, 성공 감사 커밋 뒤 MASTER, 실패 고정 오류, `no-store`, Demo 간편 로그인 생략은 DEMO 프로필만 |
| T6-02 | MASTER | 원문 한 스냅샷, 캐시 구성 부재, 골든 두 개 |
| T6-03 | 화면 | '원문 보기' UNMASK 권한만, 메모리만, 폼 원문 채움 0 |
| T-OBS | 전 단계 | 목록·내보내기·번호 조회 렌더 SQL에 KYC·실소유자·추가 정보 표 없음, 지표 label 사업자 키 없음 |
| T-REG | 전 단계 | §7.1 목록 외 기존 기대값 불변 |

---

## 14. 단계 계획(각 단계 = 리뷰 + SCOPED 관문 + 커밋 + Demo 반영, 공유 FULL은 마지막 — D-PROC-007)

| 단계 | 내용 | 선행 |
|---|---|---|
| S0 | rev 0.2 재리뷰, BIZ-GUIDE-ALIGN-001 S4-5 커밋 확인 | — |
| **S1** | 화면만(§10.1 S1 범위) — 데이터·API·서버 규칙 불변, `BusinessProfileFormScreen.tsx`·그 시험만(다른 작업 파일과 겹치지 않음) | **바로 시작 가능** |
| S2 | 업무 담당자(V32~V34, Domain·Parser·지문·Repository·digest 규칙·ADMIN·화면·골든 v5·Demo seed `roles = [PRIMARY]`·§7.1 기대값 변경) | S4-5 커밋(공유 화면 파일) |
| S3 | 업종분류(V35~V37, 목록 API·드롭다운·골든 v6·list-v1) | S2 |
| S4 | 대표자 key·추가 정보·KYC(V38~V41, 섞인 저장 거절, 골든 v7) | S2 |
| S5 | 실소유자 Aggregate·명령·2인 제안(V42·V43, ADMIN V21, 승인 화면, 연결 대표자 보호 활성화, 골든 v8) | S4 |
| S6 | 원문 조회 두 대상(UNMASK Port·사유 패턴 거부·화면) | S5 |
| S7(선택) | 목록 업종 배지·검색 조건 | 화면 검토 뒤 |
| FULL | 공유 FULL → Coordinator DONE 판정(구현자 아님), 대장·PII 반영 확인 | — |

- 연결 대표자 보호(§4.3)는 실소유자 데이터가 생기는 S5부터 효과(S4에서는 연결 행이 없어 규칙만 구현·시험).

---

## 15. 질문 상태와 Coordinator 확인 항목

### 15.1 답한 질문 — 모두 ANSWERED(D-GOV-043, 2026-11-30)

| ID | 질문 | 답 | 적용 |
|---|---|---|---|
| Q-KYC-1 | 2인 변경 + KYC 섞임 | 거절(권장안) | §4.6, BR-BIZ-488·496 |
| Q-KYC-2 | 새 2인 대상 | **대안 — 실소유자 변경 2인**, 대표자 추가 정보·업종 1인 + 사유, 업무 담당자 일반 | §4.4, §8, BR-BIZ-488 |
| Q-KYC-3 | 사유 필수 범위 | 등록 완료: 첫 입력 포함 필수 / 임시저장: 선택 | §4.6, §8.1 |
| Q-KYC-4 | 성별 값 | MALE·FEMALE | §4.3, §5.5 |
| Q-KYC-5 | 국적 | ISO 3166-1 alpha-2 전체, 원문 표시 | §4.4, §9.1 |
| Q-KYC-6 | 동일 행 지분율 | 대표자 지분율 | §4.4 |
| Q-KYC-7 | 전화 형식 | 담당자 현행, 대표자 휴대전화 01[016789] + 7~8 | §4.2, §4.3 |
| Q-KYC-8 | 기술 상한 | 업무 제한 없음, 20명 | §6.6, BR-BIZ-487 |

- 남은 사용자 질문 없음. 단계 막힘 없음(S2는 공유 화면 파일 커밋 순서만).

### 15.2 Coordinator 확인 항목(결정에서 끌어낸 해석 — 사용자 보고 대상, 이의 시 변경)

| # | 항목 | 이 명세의 처리 |
|---|---|---|
| C-1 | 연결 대표자의 지분율·생년월일·삭제를 실소유자 2인 경로로만 | §4.3 — 하지 않으면 1인 프로필 저장으로 실소유자 값이 바뀌어 D-GOV-043 ①을 우회 |
| C-2 | 실소유자 2인 범위(REGISTERED + 이력 있는 DRAFT) | §4.4 — BIZ-CRIT-APPROVAL-001 §1.1 관례 |
| C-3 | 섞인 저장 거절을 대표자 원문 추가 정보까지 확대 | §4.6 — 리뷰 MAJOR-4 지시 |
| C-4 | 실소유자 근거 원문 표시 | §9.1 — 지분율과 같은 비식별 업무 정보 |
| C-5 | S2 이후 ADMIN을 S2 이전으로 되돌리기 미지원 | §6.1 — 되돌림 = 앞으로 수정 |

---

## 16. 8대 원칙 증거 계획

| 원칙 | 의미 | 완료 증거 |
|---|---|---|
| Financial Consistency | 기준정보 변경, 금융 효과 0 | 명령 전후 `merchant.entitlement_revision`·권리 Snapshot 불변, `outbox_event` 증가 0, ArchUnit T3-04 |
| Transaction Safety | 업무 행·역할·버전·제안·이력·`admin_request` 결과 = MASTER 한 로컬 TX, 외부 호출 TX 밖, ADMIN 감사·명령 = ADMIN 한 TX | 이력·버전 쓰기 실패 주입 → 전부 rollback, PENDING 커밋 없음 |
| Idempotency | 같은 키 + 같은 내용 = 과거 결과, 다른 내용 = 충돌, 옛 본문 지문 불변 | T2-04, 실소유자 명령 재전송·내용 충돌 |
| Concurrency Control | 사업자 잠금 아래 version·순번, 대표자 삭제 vs 실소유자 연결, 제안 실행 vs 프로필 저장 | T5-03 실제 MySQL, PK 위반 고정 code(DB 문구 비노출) |
| Recoverability | ADMIN→MASTER 응답 유실, migration 부분 실패 | 같은 키 재전송 결과 회수, recovery SQL 정확성(T2-05·T3-03·T4-05·T5-06) |
| Reconciliation | 이관 정확성 대사 | V33 PRIMARY 수 = 현재 기본 행 수·현재 행 역할 0건 = 0, V39 key 수 = 행 수, V36 seed = 조사 표, 옛 제안 digest 동일(T2-09) |
| Auditability | 변경 이력(KYC·실소유자는 종류 + 사유), 2인 승인 기록, UNMASK 감사, append-only | 이력 1/저장, 승인 요청자 ≠ 승인자, UNMASK 감사 1/시도(fail-closed), INSERT 전용 표 UPDATE·DELETE 1142, 업종 이력 이름·버전 |
| Observability | 로그·지표·오류에 KYC·연락처·기타 설명 원문 없음 | canary 0건(T5-05), 오류 path·code만, `no-store`, T-OBS |

- Simulator·Demo 반영은 운영 준비 완료가 아니다. LIVE Gate: COPY ALTER 적용 창, KYC 보관·파기(KYC-RETENTION-001 — 제안 표 포함), 카드사 업종 규격 C-1~C-6, AML 연동 규격.

---

## 17. 위험·충돌

| # | 위험 | 대응 |
|---|---|---|
| R-1 | 동시 작업(BIZ-GUIDE-ALIGN-001 S4-5)이 `BusinessesScreen.tsx`·`fakeApi.ts`·`adminApi.ts`·`errorCodes.ts`·`messages.ts`·`BIZ.md`·PII 문서 수정 중 | S1은 `BusinessProfileFormScreen.tsx`만, S2는 그 커밋 뒤 |
| R-2 | 엄격 해석기 key 추가·배포 순서 | 선택 key + MASTER 먼저, §6.1 key 없음 규칙 |
| R-3 | 대기 제안 digest | §5.7 기본값 생략 + T2-09·T3-08·T4-10 |
| R-4 | 기대값 변경이 정책 완화로 오인 | §7.1 목록 + 시험 주석 |
| R-5 | 운영 연락이 사업체 전화로 가는 코드 | S2에서 `registration.phoneNumber` 비화면 사용 grep 기록(현재 알림 없음) |
| R-6 | KYC 원문 누출(프로필 제안·로그·예외) | 섞인 저장 거절, 실소유자 제안 열 저장·ADMIN 미전달, `toString` 가림, canary |
| R-7 | 업종 심사 수준이 업무 효과를 갖게 되는 변경 | BR-BIZ-482 + T3-04 |
| R-8 | 실소유자 2인 우회(연결 대표자 1인 수정) | §4.3 보호 + T4-08 |

## 18. 하지 않은 것(이 rev)

- 소스·시험·migration·대장·DECISIONS·questions·tasks·PII 문서·BIZ-GUIDE-ALIGN-001 명세·STUDY.md 변경, 커밋 — 하지 않음.
- 카드사 업종코드·MCC 추정 — 하지 않음.

## 19. rev 0.1 리뷰 대응표

| 지적 | 대응 | 절 |
|---|---|---|
| MAJOR-1 migration 파일 분리·예약 번호·digest 처리 | 단계별 DDL/DML/권한 분리·번호 예약, 답으로 모든 CHECK 확정, 기본값 생략으로 옛 digest 유지(무효화 DML 없음) + T2-09·T2-10·T3-08·T4-10 | §5.2~§5.7 |
| MAJOR-2 지문 형식·key 없음 규칙 충돌 | `fp2` 확장 구역 고정 순서·개수 접두·op 이름, 옛 바이트 유지, HMAC 근거, 벡터 T2-04, '저장 값 유지 → 없을 때만 옛 의미' 한 규칙 + 되돌림 범위 | §6.1, §6.9 |
| MAJOR-3 국적 표시 | D-GOV-043 ⑤로 원문 — BR-BIZ-297 의도적 부분 완화 명기, 그 밖 새 항목 기본 가림, 근거 원문 [해석] | §9.1, §12.1 |
| MAJOR-4 섞인 저장·실소유자 2인 | 추가 정보까지 섞임 거절, 실소유자 별도 Aggregate·명령·제안 종류, 승인 화면 가림·UNMASK, 제안 원문 열 저장·보관 BR-BIZ-302 | §4.4, §4.6, §8.3 |
| MINOR-1 질문 상태 | 전부 ANSWERED, 막힘 표기 삭제 | §15.1 |
| MINOR-2 본문 크기 | 계산표·실소유자 명령 분리·T5-09 | §6.6 |
| MINOR-3 기대값 변경 목록 | 결정 ID와 함께 열거 | §7.1 |
| MINOR-4 분류표·화면 파일 | PersistenceFailures 처리, 상세 InfoCard·승인 컴포넌트·변경 종류 라벨·문구, `contact_role` 유지 | §5.3, §4.2, §10.5 |
| MINOR-5 Aggregate vs Store | 판정표·불변식 위치 | §4.1 |
| MINOR-6 대장 중복 | 477/503/504·KYC 이력 행 삭제 → BR-BIZ-297·299 개정 | §12.1 |
| MINOR-7 BR-BIZ-306 근거 | D-GOV-038 ⑦ + [해석] | §12.1 |
| MINOR-8 실소유자 세부 | 동일 행 국적 필수, CLEAR 없음(행 삭제), 생명주기 거절 | §4.4 |
| MINOR-9 백필 불변식 | 현재 행만 + inspect SQL | §5.3 |
| MINOR-10 표 분리 | 추가 정보 표와 KYC 표 분리 | §5.5 |
| NIT application.yml 줄 | `:29` | §3.1 |
| NIT Demo값 행 분리 | BR-BIZ-485·486 | §12.2 |
| NIT 업종·가상자산 분리 | BR-BIZ-292에 가상자산 남김 | §12.1 |
| NIT Demo 간편 로그인 TOTP | §8.3·§9.2·T6-01 | — |
| NIT 합성 값 | §6.8·§13 | — |
| NIT SINGLE_WITH_REASON 이름 | 이름 유지·KDoc 확대 이유 | §4.6 |
| 추가 지시 S1 독립 | 화면만·바로 시작·'사업체 연락처(선택)' 줄 | §10.1, §14 |
