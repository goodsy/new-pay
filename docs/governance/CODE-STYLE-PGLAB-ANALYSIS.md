# pg-lab 코드 스타일 문서 vs PayCore 현황 비교 (읽기 전용 분석)

- 기준: main `3cb7237`(작업 트리에 BIZ-GUIDE-ALIGN-001 S1-3b 진행 중 변경 — `BusinessAudit.kt`·`MerchantLookupService.kt` 포함). 이 분석은 파일을 읽기만 했다. **제안 문서** — 채택 범위는 사용자 답(Q-STYLE-1~3) 뒤 확정.
- 입력 문서(pg-lab)는 참고 자료로만 다뤘다. PayCore 규칙과 결정이 우선한다.
- 표본: main Kotlin 1,784개 파일(`apps/*/src/main/kotlin`, `libs/*/src/main/kotlin`). 숫자는 grep으로 센 대략값이다.

## 0. PayCore에 이미 있는 스타일 관련 규칙

| 위치 | 내용 |
|---|---|
| `CLAUDE.md`, `docs/repository/ARCHITECTURE-CONVENTIONS.md` §14 | 파일·타입 명명(주요 타입마다 파일 하나, `…Repository`/`…Store`/`…Reader`, `<업무><책임>Service`). 줄 수만 보고 나누지 않는다 |
| ARCHITECTURE-CONVENTIONS §3·§8 L48·L113·L131·L132 | Domain 순수성(ArchUnit `domainIsPure`), 식별자는 `@JvmInline value class`, 요청 ID 형식은 domain 값 객체 생성자가 강제하고 web은 같은 규칙으로 먼저 400을 낸다. 검증 메시지에 입력값을 넣지 않는다 |
| ARCHITECTURE-CONVENTIONS §10 L233 | 서버 시계는 `MasterClock` Port에서 받아 ms로 자른다. 명령은 잠근 뒤 `lockedNow()`로 판정한다 |
| `build-logic/.../paycore.kotlin-base.gradle.kts` | `allWarningsAsErrors = true`만 있다. **ktlint·detekt·.editorconfig·`.claude/rules`는 없다** |
| `docs/DECISIONS.md` | Result, Clock, 주석, 리팩토링 기법에 대한 결정 ID는 없다. D-PROC-001·007(게이트 운영), D-PROC-004(순수 Domain 유지)가 관련된다 |
| `.claude/agents/paycore-reviewer.md` (13줄) | 코드 스타일 체크리스트가 없다 |
| harness BACKLOG | ARCH-NAMING-002, ARCH-SUBPKG-MASTER, ARCH-SUBPKG-PAYMENT(이름과 패키지 정비 후속 작업) |

## 1. 항목별 비교

| # | pg-lab 항목 | PayCore 현재 상태 | 충돌 여부 | 권장 | 비용·위험 | 우선순위 |
|---|---|---|---|---|---|---|
| 1 | **Composed Method**: 흐름 메서드는 단계 호출만 한다 | **부분.** 조정자 서비스는 이미 단계로 나뉜다. 예: `ConfirmPaymentService.confirm`(payment-api `.../application/ConfirmPaymentService.kt:25`)은 start → dispatch → view 순서다. master `BusinessProfileService`(L64~)는 공통 실행기(`AdminCommandExecutor`)와 private `record*`로 나눴다. 그래도 application `*Service` 함수 898개 중 30줄 이상이 82개, 40줄 이상이 46개다. 상위: `ConfirmStartService.kt:141`(약 106줄), `AcquisitionSealService.kt:118`(105), admin `MerchantOpsApprovalService.kt:567`(90), `ApprovalService.kt:139`(87). 추정치다 | 직접 충돌은 없다. 다만 **TX 경계(`executor.execute { }`, `inTransaction`)와 잠금 순서는 메서드를 나눠도 그대로 둬야 한다**(§14 "이름 때문에 TX 경계를 옮기지 않는다"). 잠금 뒤 읽기 순서(예: `lockWithProfile` → `lockedNow` → 이력 조회)도 바뀌면 안 된다 | **변형 채택.** 새 코드와 손대는 코드에만 적용한다. 일괄 적용은 상위 긴 함수 몇 개에서만 별도 작업으로 한다. "TX 블록 하나는 한 메서드 안에 보이게 둔다"는 PayCore 조건을 붙인다 | 상위 5~10개 파일. 금융 흐름이 중심이라 기존 경쟁·rollback·장애 주입 시험을 그대로 통과해야 한다. 변경 diff 검토 비용이 크다 | 중 |
| 2 | **Introduce Explaining Variable**: 뜻 있는 복합 조건과 인자 속 도메인 호출을 이름 붙은 `val`로 뺀다 | **부분.** 규칙이 없다. 160자를 넘는 줄이 6,792줄이다(포매터가 없다). 예: `BusinessProfileService.kt:117`은 인자 11개를 한 호출에 넣는다. 반대로 payment 쪽은 `val now`, `val leaseUntil`처럼 이미 이름을 붙인다(`AuthorizationDispatchService.kt:122,161`) | 충돌 없음 | **채택(새 코드, 손대는 코드).** 일괄 적용은 하지 않는다 | 낮음. 동작이 바뀌지 않는다 | 낮음 |
| 3 | **Replace Magic Literal**: 분기에 쓰는 코드값은 지식을 가진 모듈에 상수로 한 번만 둔다 | **대체로 같음.** `const val` 1,956개, `enum class` 273개가 있다. VAN 응답코드 같은 `"0000"` 리터럴은 0건이다. 남은 것: `== "LIT"`/`!= "LIT"` 비교 97줄(48개 파일). internal-admin이 29개 파일로 가장 많다(예: `SecurityConfig.kt:64,184`의 `mode == "LIVE"`). `actorKind = "ADMIN"`은 18곳에 반복된다. financial-batch 파일 형식 파서의 `"H"`, `"D"`, `"T"`(`AcquisitionFileFormat.kt:61,85,95`)는 규격 코드표에 가깝다 | 충돌 없음. 파일 규격 레코드 구분자는 pg-lab의 "코드표 자체는 값 그대로 둔다" 예외에 해당할 수 있다 | **채택.** 정리 대상은 internal-admin의 `mode` 문자열과 `actorKind` 정도다 | 10~20개 파일. 낮음. 감사 `actorKind` 값은 저장값이라 상수값이 같은지 시험으로 고정해야 한다 | 낮음 |
| 4 | **Replace Primitive with Object**: 섞이면 사고 나는 식별자와 규칙 있는 값은 값 객체로 만든다. DTO와 DB는 원시 타입, 경계에서 바꾼다 | **master·payment는 이미 같음. internal-admin은 다름.** value class가 있는 파일 60개: master 38, payment 17, admin 3, simulator 2. 문서 근거: §8 L113·L131, §10 L223(`biz_` + ULID, 생성자와 DB CHECK가 형식 강제). internal-admin application Port는 `merchantId: String, merchantAccountId: String, activationId: String`처럼 문자열을 쓴다(`MerchantApprovalClient.kt:22~31`) | 충돌 없음. PayCore 규칙과 같은 방향이다. 다만 internal-admin은 MASTER·PAYMENT를 HTTP로 부르는 **비소유 클라이언트**다. 값 형식은 소유 서비스가 강제하므로 같은 검증을 admin에 복제하면 규칙이 두 군데에 생긴다. 예외 종류가 바뀌어 HTTP 응답이 달라질 위험도 있다(pg-lab 문서도 같은 주의를 적었다) | **변형 채택.** 소유 서비스에서는 현행을 유지한다. internal-admin에는 "형식 검증 없는 얇은 ID 타입"을 섞임 방지 목적에 한해 선택적으로 쓴다. 일괄 도입은 하지 않는다 | admin 전환 시 수십 개 파일. 응답 코드 회귀 위험이 있다. 효과는 중간 | 낮음~중 |
| 5 | **Introduce Parameter Object**: 셋 이상 함께 다니는 인자는 `…Command`로 묶는다 | **대체로 같음.** `…Command(` 197줄(80개 파일)이 있다. Use Case 입력은 `CreateBusinessCommand`, `ConfirmPaymentCommand` 등 provided DTO로 통일되어 있다. 반면 내부 domain 호출 인자 목록은 길다. 예: `Business.completeRegistration(...)`은 인자 11개다(`BusinessProfileService.kt:117`) | 충돌 없음. 단, provided DTO는 ArchUnit 제약을 받는다(Jackson·jakarta.validation 금지, §3 L75). domain 전이 인자를 묶으면 Domain 타입이 늘어나고 fingerprint 필드 정의(`BusinessCommandFingerprintFields`)와 맞물린다 | **채택(Service 입력은 이미 충족).** domain 메서드의 긴 인자 목록은 별도로 판단한다. 같은 묶음이 세 곳 이상에 나올 때만 묶는다 | 낮음 | 낮음 |
| 6 | **같은 일은 같은 모양으로**: 실패를 값으로 돌려줄 때는 sealed를 쓰고 Kotlin `Result`는 쓰지 않는다 | **같음(반환 타입 기준).** `sealed interface` 203줄(166개 파일), `sealed class` 16개다. `kotlin.Result`를 반환하는 곳은 0건이다(`Result<`가 붙은 13줄은 모두 자체 sealed `MerchantTargetResult<T>`, `MerchantApprovalClient.kt:70`). **다른 점:** `runCatching`이 191줄(107개 파일)에 있다. 대부분 정리·파싱용 `getOrNull()`이다. 다만 application에서 값 객체 검증 실패를 삼키는 용도로도 쓴다. 예: `AdminOwnedCommandService.kt:63,68,108,161`의 `runCatching { AdminActorId(it) }.getOrNull()`, `MerchantOpsApprovalService.kt:170,236,286,404,461,468`. `runCatching`은 `Throwable` 전체(Error, 취소 포함)를 잡는다 | 충돌 없음. 규칙으로 정하면 `runCatching`을 업무 판정에 쓰는 것이 "예외 종류를 숨겨 결과를 단정하지 않는다"는 원칙과 부딪힌다는 점이 드러난다 | **채택 + PayCore 보강.** "결과는 sealed, `kotlin.Result` 반환 금지"는 그대로 받는다. 덧붙여 "application과 domain에서 `runCatching`으로 검증 실패를 삼키지 않는다. 필요하면 `…OrNull` 팩토리나 특정 예외 catch를 쓴다"를 넣는다. adapter의 정리·best-effort(`stop`, metric)는 허용한다 | 업무 판정 쪽 약 10개 파일. 시험 기대값은 그대로다 | 중 |
| 7 | **현재 시각 한 번 읽기**: 한 TX 블록과 한 번의 전송은 Clock을 한 번만 읽는다 | **master·payment는 같음. internal-admin은 일부 다름.** master: 실행기 `work.lockedNow()` → `work.now`(`lockedNow()` 45줄, 11개 파일, §10 L233). payment: TX마다 `val now = clock.now().truncatedTo(MILLIS)` 하나를 넘긴다(`AuthorizationDispatchService.kt:122` 이후 `now` 재사용). **어긋난 곳:** internal-admin application이 `AuditClock` Port(`admin/audit/application/required/AuditClock.kt`)를 두고도 `Instant.now()`를 직접 읽는다. 6곳: `MerchantLookupService.kt:192`, `BusinessAudit.kt:40`, `MerchantRegistrationService.kt:191`, `TransactionLookupService.kt:147`, `AcquisitionLookupService.kt:137`, `OperatorCancelJustificationService.kt:88`. 그 밖의 `Instant.now()` 23줄은 `System*Clock` 구현이나 설정 쪽에 있다 | 충돌 없음. PayCore Clock Port 원칙(시각은 Port에서 온다)을 오히려 강화한다. Auditability(감사 시각을 재현할 수 있어야 함)에도 맞는다 | **채택.** 규칙 문장은 "시각은 Clock Port에서 받고, 한 TX와 한 전송 안에서는 한 번 읽어 넘긴다(ms 절삭 포함)"로 쓴다. admin 6곳은 별도 리팩토링 작업에서 고친다 | 6개 파일과 그 시험. 이 중 `BusinessAudit.kt`, `MerchantLookupService.kt`는 S1-3b 작업 중 변경 파일이라 S1-3b 커밋 뒤에 착수해야 한다 | **상** (가장 실익이 크다) |
| 8 | **주석 규칙**: 왜와 약속만 쓴다. 선언 위는 태그 없는 KDoc, 메서드 안은 `//`, 한글, 근거 표시, 일괄 규칙 없음 | **형식은 대체로 같고 밀도는 다름.** 한글이고, 근거를 많이 표시한다(`(BUSINESS-PROFILE-001 §6.7 — BIZ-1, M-3)` 같은 명세·결정 ID). TODO·FIXME는 0건이다. KDoc `/**`는 5,070줄로 1,784개 파일 중 1,719개에 있다. 즉 사실상 모든 파일에 있다. `@param` 61줄(21개 파일, financial-batch·payment 위주, 예: `HoldReleaseRule.kt:16~18`), `@return` 4줄이 있다. **다른 점:** PayCore KDoc은 단계 순서, 잠금 순서, 명세 절 번호까지 적는 "추적성 문서" 역할을 한다(`BusinessProfileService.kt:32~45`). pg-lab 기준의 "무엇" 주석이 많고, 길어서 낡을 위험이 있다 | 부분 충돌. PayCore는 명세와 결정의 추적성(Auditability, 하네스 검증)을 중시하므로 근거 ID를 주석에서 빼면 손해다. 잠금 순서, TX 경계, UNKNOWN 같은 "약속"은 pg-lab도 주석을 달라는 대상이라 서로 맞는다 | **변형 채택.** ① 새 코드에는 `@param`/`@return`을 쓰지 않는다(기존 21개 파일은 손댈 때 정리). ② "이름을 되풀이하는 무엇 주석 금지", "TX·잠금·동시성·UNKNOWN 약속과 근거 ID는 유지"를 명시한다. ③ **기존 KDoc을 일괄로 다시 쓰지 않는다**(1,700여 개 파일을 바꾸면 추적성을 잃고 리뷰가 불가능하다) | 일괄 적용은 수천 줄이라 비권장. 새 규칙만이면 비용이 거의 없다 | 중 (새 코드 규칙만) |
| (참고) | 적용 방법: 규칙 문서와 결정 기록을 먼저 만들고, 리팩토링 커밋을 분리하고, 시험 기대값을 바꾸지 않고, 세 번째 등장 때 묶고, 버그는 별도 기능 커밋으로, ktlint와 전체 시험 | **대체로 같음.** CLAUDE.md "정책·테스트 기대값을 바꿔서 통과시키지 않는다", ARCH-STRUCTURE-001이 동작 보존 리팩토링 선례(매핑 문서, 변경 매핑과 보존 검사), D-PROC-001·007 게이트. **다른 점:** 포매터와 린터(ktlint·detekt)가 없다 | 충돌 없음. 포매터를 도입하면 1,784개 파일 전체 diff, git blame 손상, 진행 중 작업과 충돌이 생긴다 | **절차는 채택. ktlint는 보류(질문 3)** | 포매터를 전면 적용하면 매우 크다 | 낮음 |

## 2. 도입 방안

### 2.1 규칙을 둘 곳

| 선택지 | 판단 |
|---|---|
| `docs/repository/ARCHITECTURE-CONVENTIONS.md`에 **§24 "코드 작성 관례(가독성)"** 추가 | **권장.** §14(명명)와 같은 "가역적 구현 관례"에 속한다. CLAUDE.md는 이미 §14를 가리키므로 한 줄만 추가하면 된다. 새 파일을 만들면 읽을 문서가 늘어난다 |
| `.claude/rules/code-style.md` 새로 만들기(pg-lab 방식) | 보류. PayCore에는 `.claude/rules` 관례가 없다. 만든다면 §24를 가리키는 짧은 포인터만 둔다 |
| CLAUDE.md "파일·타입 명명" 문단에 한 줄 추가 | §24 링크만 넣는다. 전체 교체는 금지 |

§24 초안 항목은 위 표에서 "채택"과 "변형 채택"한 문장(1~8)이다. 각 문장에 PayCore 예외를 붙인다(TX 블록 유지, runCatching 금지 범위, 근거 ID 유지, 소유 서비스만 형식 검증).

### 2.2 결정 기록

- 금융·보안 의미가 아닌 **가역적 구현 관례**다. 따라서 CLAUDE.md 기준으로는 Coordinator가 결정해 기록할 수 있다.
- 다만 사용자가 외부 문서를 직접 제시했으므로 채택 범위를 확인받고 `docs/DECISIONS.md`에 기록하는 것을 권장한다. 예: `D-STYLE-001`, 질문 ID `Q-STYLE-1~3`, `questions.json`에 등록.
- Clock 항목(7)은 Auditability 근거를 함께 적는다.

### 2.3 별도 리팩토링 작업 (기능 커밋과 섞지 않는다)

| 작업 후보 | 범위 | 선행 조건 | 검증 |
|---|---|---|---|
| STYLE-RULES-001 (문서) | ARCHITECTURE-CONVENTIONS §24, CLAUDE.md 링크, reviewer 체크리스트 | 사용자 답 | 문서 리뷰. D-PROC-007에 따라 SCOPED |
| STYLE-CLOCK-ADMIN-001 | internal-admin의 `Instant.now()` 6곳 → `AuditClock`(또는 해당 모듈 Clock Port), TX와 요청 안에서 한 번 읽기 | S1-3b 커밋 뒤 | 고정 Clock 시험 추가(시각이 같은지). 기존 감사 시험 무변경. admin SCOPED 뒤 FULL |
| STYLE-RESULT-001 | application의 `runCatching { 값객체(..) }.getOrNull()` → `…OrNull` 팩토리나 특정 예외 catch(admin `AdminOwnedCommandService`, `MerchantOpsApprovalService` 등 약 10개 파일) | 없음 | 기존 시험 무변경. 응답 코드 회귀 확인 |
| STYLE-LITERAL-ADMIN-001 | admin `mode` 문자열, `actorKind = "ADMIN"` 상수화 | 없음 | 저장값이 같은지 시험 |
| STYLE-COMPOSE-001 (선택) | 상위 긴 흐름 메서드 5개 내외, 파일당 커밋 하나 | 금융 흐름 파일은 진행 중 기능 작업과 겹치지 않을 때 | 경쟁·rollback·장애 주입 시험 포함 FULL |

- 한 커밋에 목적 하나만 담는다. 시험 기대값을 바꾸지 않는다. 동작 버그를 발견하면 그 자리에서 고치지 않고 기록 → 실패 시험 → 기능 작업 순서로 분리한다(현 CLAUDE.md 원칙과 같다).
- 기존 KDoc 일괄 재작성, 전 모듈 value class 전환, 포매터 전면 적용은 **작업으로 만들지 않는다.**

### 2.4 리뷰 체크리스트 (paycore-reviewer에 추가할 항목 후보)

1. 흐름 메서드가 단계 호출로 읽히는가. 나눴다면 TX 블록, 잠금 순서, 외부 호출이 TX 밖이라는 점이 그대로인가
2. 업무 조건식에 이름(`val`/메서드)이 있는가. 두 곳 이상 쓰는 도메인 판정은 Domain 메서드인가
3. 분기 코드값이 소유 모듈 상수나 enum인가(규격 코드표와 시험 데이터는 예외)
4. 섞이면 위험한 식별자가 domain 값 객체인가. DTO와 DB는 원시 타입이고 변환은 경계에서 하는가. 검증 예외가 바뀌어 HTTP 응답이 달라지지 않았는가
5. 실패 결과가 sealed 타입인가. `kotlin.Result` 반환이 없는가. application과 domain에 `runCatching` 삼키기가 없는가
6. 시각이 Clock Port에서 오는가. 한 TX와 한 전송에서 한 번만 읽는가(`Instant.now()`는 `System*Clock`에서만)
7. 주석이 "왜와 약속"(TX, 잠금, UNKNOWN, 근거 ID)인가. `@param`/`@return`이 새로 생기지 않았는가
8. 리팩토링 커밋에 기능 변경이나 시험 기대값 변경이 섞이지 않았는가

6번은 ArchUnit 규칙으로 기계 검사할 수 있다. 예: "application 패키지는 `java.time.Instant.now`를 호출하지 않는다". 이 규칙은 별도 작업에서 RED를 확인한 뒤 넣는다.

### 2.5 사용자에게 물을 질문 (3개)

| ID | 질문 | 권장안 | 대안 | 영향 |
|---|---|---|---|---|
| Q-STYLE-1 | 채택 범위 | **새 코드와 손대는 코드에 적용하고, 일괄 리팩토링은 Clock·runCatching·리터럴 3개 작업만** | (나) pg-lab처럼 기법별 전면 리팩토링 / (다) 문서만 | 작업량. 금융 흐름 파일의 diff 위험 |
| Q-STYLE-2 | 주석 정책 | **기존 근거 ID·약속 중심 KDoc 유지. 새 코드는 태그 없는 KDoc과 "무엇" 주석 금지** | (나) 기존 KDoc도 pg-lab 기준으로 점진 축소 | 추적성 대 간결성 |
| Q-STYLE-3 | 포매터·린터(ktlint/detekt) 도입 | **지금은 도입하지 않음.** 필요하면 새 파일·변경 줄에만 적용하는 별도 작업으로 | (나) 전면 적용 1회 커밋(1,784개 파일 diff) / (다) detekt 일부 규칙만(긴 메서드 경고 등) | 빌드 게이트, blame, 진행 중 작업 충돌 |

## 3. 요약

- PayCore는 이미 pg-lab 규칙의 절반 이상을 지킨다. 값 객체 식별자(master·payment), Service 입력 `…Command`, sealed 결과(`kotlin.Result` 반환 0건), TX당 시각 한 번(`lockedNow`, `val now`), 한글 주석과 근거 표시가 그렇다.
- 실제로 어긋난 곳은 세 군데다. ① internal-admin application의 `Instant.now()` 직접 호출 6곳(AuditClock 우회) ② application에서 `runCatching`으로 검증 실패를 삼키는 약 10개 파일 ③ internal-admin의 문자열 리터럴 분기와 원시 ID.
- 주석은 PayCore 고유 방식(명세와 결정 추적)이 pg-lab과 다르다. 기존 주석은 유지하고 새 코드만 태그 없는 KDoc으로 맞추는 것을 권장한다.
- 규칙은 ARCHITECTURE-CONVENTIONS §24로 넣고, 결정은 D-STYLE-001로 기록한다. 리팩토링은 기능 커밋과 분리한 작은 작업으로 진행한다(Clock이 최우선). 포매터는 보류한다.
