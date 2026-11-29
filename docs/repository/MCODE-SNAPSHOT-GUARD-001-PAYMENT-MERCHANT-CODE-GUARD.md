# MCODE-SNAPSHOT-GUARD-001 PAYMENT 가맹점 코드 불변 방어 명세 (rev 0.3c)

- rev 0.1(2026-11-29): 첫 초안, 질문 Q-MSG-1~3.
- rev 0.2(2026-11-29): 1차 리뷰 CHANGES_REQUIRED 반영(§9 대응표) — MAJOR-1 같은 revision 코드 단독 변경(F4) 사실·식별·질문 재구성(Q-MSG-3에 통합, Q-MSG-2 전제 정정), MAJOR-2 ACK 추가 필드 `merchantCodeHeld`(Coordinator 결정), MAJOR-3 Hold gauge 필수·Hold 목록 Reader·응답 유실 시험, MINOR-1~6, NIT. 재리뷰 APPROVED(§10).
- **rev 0.3(2026-11-29)**: Q-MSG-1~3 사용자 답(**D-GOV-027**, 모두 권장안) 반영 — §7을 '답 반영'으로 바꾸고 §1·§2.5·§3.2·§3.3(G-4·G-5·G-6, Hold 정의)·§3.5·§3.7·§3.8·§4·§5·§5.1·§6을 맞춤. 재리뷰 m-1(G-5 전이 '적용 뒤 기준 재계산')·m-2(T-21b 확장) 반영. 대응표 §11. 문서만 — 소스·시험·대장·DECISIONS·questions·tasks 변경 없음, 커밋 없음. 자기 완료 판정 아님.
- **rev 0.3a(2026-11-29)**: rev 0.3 독립 리뷰 CHANGES_REQUESTED 반영(§12 대응표) — MAJOR-1 G-7을 G-7a(코드·소속 무결성 막힘 = 막힘형 Hold)·G-7b로 분리, MAJOR-2 N에 막은 버전 재처리 포함·Hold 정의를 막힘 여부와 무관한 ⓐ/ⓑ OR 막힘형으로 재정의, MINOR-1~7, NIT-1·2, 시험 추가. 문서만, 커밋 없음.
- **rev 0.3b(2026-11-29)**: rev 0.3a 재리뷰 CHANGES_REQUESTED 반영(§13 대응표) — MAJOR-A T-10 ① 기대값 정정·대조 경우 추가, MINOR-A 막힘형 증거 조회 실행 계획(gauge EXISTS·첫 행 조회 인덱스 고정·EXPLAIN 단언·운영 메모), MINOR-B 저장 내용 없는 head의 자동 회복 상실을 의도한 fail-closed로 명시·T-10b, NIT-A·B. 문서만, 커밋 없음. 재리뷰 APPROVED.
- **rev 0.3c(2026-11-29)**: 구현 착수 전 Coordinator 지시 반영(§14) — MINOR-C gauge에 '저장 내용 없는 코드 head'를 EVIDENCE_MISSING으로 셈(T-28 ⑩), NIT-C 정렬 근거 문장, NIT-D 저장 내용 읽기 위치·재시도 제외·T-10b 반복 카운트·로그 양 메모, NIT-E T-10 계열 입력 두 경우.
- 기준 revision: rev 0.2는 `main` `2437e78`, **rev 0.3은 `main` `31c139d`(작업 트리 깨끗함)**. rev 0.2 당시 작업 트리의 무관한 미커밋 변경(BIZ-CRIT-APPROVAL-001 구현 진행분)은 그 뒤 커밋됐다. 이 문서의 file:line은 PAYMENT·MASTER의 Snapshot 관련 파일만 인용하며, 구현 배치(S-1) 시작 때 다시 확인한다.
- 근거 결정: **D-GOV-019 ③**(Q-MCODE-2 사용자 답 '기존 코드 유지 + Hold', 권장안과 다름), **D-GOV-011 ②**(가맹점 코드 영구 잠금), **D-GOV-027**(Q-MSG-1 자동 해소·Q-MSG-2 정정 경로 별도 작업·Q-MSG-3 ① 소속 변경 fail-closed·② 코드 단독 변경 lease 연장 + Hold), D-MCODE-001·002(출력 전용, BR-BIZ-071·BR-WH-015·016), D-GOV-001 ④(PAYMENT 사고 보류의 FINANCIAL 전파). 근거 보고서: `docs/governance/GOV-MCODE-001-MERCHANT-CODE-IMMUTABILITY.md` V-13·C-05·F4·§7 Q-MCODE-2.
- 표기: P/ = `apps/payment-api/src/main/kotlin/com/paycore/payment/`, PT/ = `apps/payment-api/src/test/kotlin/com/paycore/payment/`, PSQL/ = `apps/payment-api/src/main/resources/db/`, M/ = `apps/master-api/src/main/`. **[사실]** 코드·문서로 확인, **[결정]** 사용자 결정, **[해석]** Coordinator 해석(대장에서는 '제안'), **[구현 관례]** 가역 세부, **[질문]** §7.

---

## 1. 정책 문장(D-GOV-019 ③ 원문을 번호로 나눔)

| # | 정책 [결정] |
|---|---|
| P-1 | 가맹점 코드 불변성은 MASTER뿐 아니라 **PAYMENT에서도** 보장한다. |
| P-2 | MASTER는 기준정보의 원천으로 유지한다(PAYMENT가 원천이 되지 않는다). |
| P-3 | 같은 MID(= 그 MID가 속한 가맹점)에 PAYMENT가 이미 가진 코드와 수신 Snapshot의 코드가 다르면 **변경을 차단하고 PAYMENT의 기존 코드를 유지**한다. |
| P-4 | 웹훅·결제 응답 등 외부 연동은 **기존 코드**를 쓴다. |
| P-5 | 기준정보 불일치 **경보**를 내고 **Hold**를 등록한다. |
| P-6 | 코드 불일치만으로 정상 결제·취소를 **일괄 중단하지 않는다**. |
| P-7 | 같은 Snapshot의 다른 기준정보는 코드와 **독립성·정합성이 보장될 때만** 반영한다. |
| P-8 | 오류 Snapshot을 **정상 반영 완료로 처리하지 않는다**. |
| P-9 | 해소 = MASTER에서 원인 확인·정정 → 정상 Snapshot 재수신·정합 검증 → **기존 Hold 해제 정책**. |
| P-10 | 운영자가 PAYMENT의 코드를 **직접 수정하지 못한다**. |
| P-11 | Snapshot 중복·역순 수신을 방어하고, 반복 수신 때 Hold·경보를 **중복 생성하지 않는다**. |
| P-12 | 기존 Hold·동기화 구조를 활용하고, 불필요한 상태·테이블·관리 기능을 만들지 않는다. |
| P-13 | 영향 범위와 시험 시나리오를 작성한다(§3.10·§4). |

함께 유효한 확정 규칙(재질문 대상 아님): BR-BIZ-067(최초 계약 승인 뒤 영구 잠금), BR-BIZ-068(은퇴 코드 영구 예약 — 같은 가맹점 되돌리기 포함), BR-BIZ-071·BR-WH-015(출력 전용, 식별·인증은 MID·API 키), BR-WH-016(코드 없는 MID는 키 생략), MASTER-SNAPSHOT-001 R2(과거 허용으로 차단을 되돌리지 않음)·R3(lease 만료 = fail-closed)·§3.5(같은 revision·다른 hash = INTEGRITY_CONFLICT — 이 규칙과 P-6의 충돌은 D-GOV-027 ③②로 정리: **코드 필드 하나만 다른 경우에 한해** lease 연장 + 코드 Hold, 다른 필드가 다르면 지금처럼 막힘 — §3.5).

---

## 2. 현재 구현 사실

### 2.1 Snapshot 수신·적용 TX [사실]

| 단계 | 위치 | 내용 |
|---|---|---|
| 수신 endpoint | P/`entitlement/adapter/web/EntitlementInboxController.kt:55-70` | HMAC 검증·parse 뒤 use case 호출. 200 응답 = `{consumer, eventId, outcome, appliedRevision[, originalOutcome]}` — `outcome`은 `InboxOutcome.name` 그대로(`:65-67`) |
| TX 경계 | P/`entitlement/application/EntitlementInboxService.kt:43-54` | PAYMENT 로컬 TX 하나(READ COMMITTED), 교착·낙관 충돌·UNIQUE 충돌은 새 TX로 최대 3회 재시도(`:121-128`). commit 단계 실패는 `EntitlementCommitOutcomeUnknownException` → 수신 실패 응답(P/`entitlement/application/EntitlementLocalTransactions.kt:65-66` — MASTER 재전송으로 DUPLICATE/APPLIED에 수렴) |
| 잠금 | `EntitlementInboxService.kt:96`, P/`entitlement/adapter/persistence/JpaEntitlementProjectionStore.kt:44-49` | head IODKU(없으면 revision 0) → `refresh(PESSIMISTIC_WRITE)` = `FOR UPDATE`. 같은 Merchant의 수신은 이 잠금으로 직렬화된다 |
| 중복 eventId | `EntitlementInboxService.kt:97-103` | 같은 원문 SHA-256 → `DUPLICATE`(저장 outcome을 `originalOutcome`으로, head는 그대로). 다른 원문 → `EventIdConflict`(409) |
| 판정 | `EntitlementInboxService.kt:104`, P/`entitlement/domain/SnapshotApplicationRule.kt:31-64` | 순수 Domain 판정(§2.4 표) |
| 기록 | `EntitlementInboxService.kt:106-117` | inbox INSERT(append-only, outcome·`head_revision_after`·봉투 원문 JSON) → APPLIED면 revision별 내용 INSERT(`entitlement_snapshot`, append-only) + MID 소속 기록 → head UPDATE. 모두 같은 TX |
| 커밋 뒤 | `EntitlementInboxService.kt:55-89` | 지표·로그는 커밋된 결과에만. **commit 결과 불명확이면 지표·로그를 남기지 않고**, 재전송은 DUPLICATE라 그때도 남기지 않는다 → 카운터만으로는 경보가 유실될 수 있다(§3.9) |

### 2.2 코드 변경 감지·경보 [사실]

- 감지: `SnapshotApplicationRule.kt:52` — APPLIED 경로에서 `head.merchantCode != null && head.merchantCode != content.merchantCode`면 `merchantCodeChanged = true`. 다른 코드로 바뀜(REPLACED)과 사라짐(REMOVED — v4 head 뒤 더 높은 revision의 v3)을 함께 센다(`:5-8` 주석, 리뷰 MINOR-1).
- **현재 동작은 적용**이다: 새 head에 `content.merchantCode`를 그대로 넣는다(`SnapshotApplicationRule.kt:49`). 웹훅·결제 응답에 새 코드(또는 코드 없음)가 나간다.
- 경보: 커밋 뒤 `metrics.merchantCodeChangedWithMid()` + ERROR 로그(코드 값 없음)(`EntitlementInboxService.kt:79-87`), 카운터 `merchant_code_changed_with_mid`(P/`entitlement/adapter/integration/MicrometerEntitlementMetrics.kt:30-32`, label 없음).
- 현행 동작을 고정한 시험: PT/`entitlement/domain/EntitlementContentV4Spec.kt:90-118`, PT/`entitlement/SchemaRolloutOrderV4Spec.kt:181-196`. **이 기대값은 D-GOV-019 ③로 바뀐다**(§4.4 — 정책 변경 반영이지 완화가 아니다).

### 2.3 외부 노출 경로 — 전부 head의 코드를 읽는다 [사실]

| 경로 | 위치 | 코드 출처 |
|---|---|---|
| 조회 Port | P/`entitlement/application/MerchantCodeService.kt:20-22` | MID 소속 → head 비잠금 읽기 → `head.merchantCode` |
| 결제 생성 응답·멱등 저장 | P/`payment/application/CreatePaymentService.kt:225-227`(결과와 같은 TX에 `result_merchant_code` 저장, 재생은 저장값만) | 같은 Port |
| 결제 조회 응답 | P/`payment/application/PaymentStatusQueryService.kt:47`, P/`payment/adapter/web/GetPaymentController.kt:100` | 같은 Port |
| 웹훅 | P/`payment/application/MerchantNotificationFanoutService.kt:131`(이벤트 생성 때 코드를 넣어 저장, 재전송은 저장 바이트) | 같은 Port |
| 판정 | P/`entitlement/domain/EntitlementEvaluator.kt:62-71` | 코드를 **읽지 않는다**(`EntitlementHead.kt:11-12` "판정 입력 아님"). head 막힘이면 U2 Unavailable(`:63-65`), lease 한도 지나면 U3(`:66-69`), 그 밖에는 head revision·hash와 같은 revision의 저장 내용만 본다(`:71`) |
| 취소 | P/`payment/application/Cancellation*Service.kt` | 권리 투영을 쓰지 않는다(`lockHeadForShare`·`EntitlementEvaluation` 호출은 CreatePayment·Checkout·승인 terms·Site 경로뿐) |

→ **head의 `merchant_code` 열 하나만 지키면 P-4가 모든 외부 경로에서 성립한다.** FINANCIAL·ADMIN은 PAYMENT의 코드를 받지 않는다(grep 결과 없음).

### 2.4 revision 순서·중복 방어 [사실]

`SnapshotApplicationRule.kt:17-30`:

| 수신 | 결과 |
|---|---|
| 지원 버전, revision > `highestSeen`(= max(revision, blockedRevision)) | APPLIED(내용 교체·lease·막힘 해제) |
| revision == head.revision(막힘 없음)·같은 hash | lease가 더 길면 LEASE_EXTENDED(`sourceEventId`도 새 eventId로, `:58-59`), 아니면 STALE |
| revision == head.revision(막힘 없음)·다른 hash | INTEGRITY_CONFLICT(head 막음, `blockedRevision = revision`, `:55-57`) |
| 그 밖(더 작은 revision = 역순 도착, 막힌 head의 같은 revision 등) | STALE(head 불변 — R2) |
| 미지원 버전 | UNSUPPORTED(더 크면 VERSION_UNSUPPORTED로 막음) |
| 같은 eventId 재전송 | DUPLICATE(application, §2.1) |

MASTER의 lease 갱신은 **같은 revision·`leaseSeq + 1`·새 eventId**로 주기 재발행한다(`docs/repository/MASTER-SNAPSHOT-001-ENTITLEMENT-SNAPSHOT.md` §3.3 116행, effect_key 208행; Demo 60초/잔여 30초 — 334-335행). 갱신은 언제나 **현재 MASTER 상태로 다시 조립**한다(M/`kotlin/com/paycore/master/merchant/application/EntitlementSnapshotPublisher.kt:46-57`). → 같은 오류 Snapshot이 lease 주기마다 다시 온다(P-11 반복 수신의 주된 모양).

### 2.5 같은 revision에서 코드만 바뀐 경우(F4) — 현행 동작 [사실]

GOV-MCODE-001 F4(DB 직접 INSERT·결함 배포로 승인 뒤 배정 seq 2가 들어감)처럼 **revision을 올리지 않고** MASTER의 현재 코드가 바뀌면:

| 순서 | 동작 | 근거 |
|---|---|---|
| 1 | 다음 lease 갱신이 현재 상태(새 코드)로 조립 → 같은 revision인데 hash가 직전 발행과 다름 → MASTER ERROR 로그 + `revisionHashDrift` 지표, **그대로 발행** | `EntitlementSnapshotPublisher.kt:50-56`, M/`kotlin/com/paycore/master/merchant/adapter/integration/MicrometerMasterOperationalMetrics.kt:30` |
| 2 | PAYMENT: 같은 revision·다른 hash → `INTEGRITY_CONFLICT`, head 막힘(`blockedRevision = N`) → 그 가맹점 **새 결제 생성 즉시 Unavailable(503)** | `SnapshotApplicationRule.kt:55-57`, `EntitlementEvaluator.kt:63-65` |
| 3 | 이후 같은 revision 갱신: MASTER는 최근 발행 hash(이미 drift된 값)와 같으므로 drift 지표를 더 올리지 않는다. PAYMENT는 막힌 head라 `STALE`, **lease 미연장** | `EntitlementSnapshotPublisher.kt:50`(`latest.contentHash` 비교), `SnapshotApplicationRule.kt:54,62` |
| 4 | 풀림: MASTER가 더 큰 revision을 발행할 때뿐(그 가맹점의 다른 변경 명령이 있어야 함). 그 revision도 새 코드를 담으면 지금은 APPLIED로 코드가 바뀐다(§2.2) | `SnapshotApplicationRule.kt:46` |

즉 현행 확정 규칙(§3.5 같은 revision·다른 hash → fail-closed)은 **코드만 바뀌어도 그 가맹점의 새 결제 생성을 장기 차단**한다. 이것은 P-6("코드 불일치만으로 일괄 중단 금지")과 충돌한다 → D-GOV-027 ③②로 G-6 lease 연장 + 코드 Hold로 바꾼다(§3.3·§3.5). 취소·조회·웹훅은 영향이 없다(§2.3).

### 2.6 Hold 종류와 생명주기 [사실]

| 구조 | 단위 | 효과 | 생성 | 해제 | 이 작업에 쓸 수 있나 |
|---|---|---|---|---|---|
| `incident_hold`(PSQL/`migration/payment/V1__payment_core.sql:80-94`, V11:7-29, V17:37-39) | **주문·Payment**(FK `order_payment_control`, UNIQUE (OrderKey, payment_id, reason, occurrence)) | 그 주문의 새 결제·처리 차단(`INCIDENT_HOLD`), **사고 사실을 FINANCIAL로 전달해 매입 후보·정산 보류**(D-GOV-001 ④) | 늦은 성공·상충 기관 결과·취소 결과 상충 | `incident_hold_release`(V9:216-232): 2인 + 재대사 MATCH 참조, hold당 1회, 재발생은 occurrence + 1 | **불가** — ① 가맹점 단위 사건을 담을 주문 키가 없다(FK·NOT NULL·reason CHECK 변경 필요) ② 해제 조건(기관 재대사 MATCH)이 이 사건과 맞지 않는다 ③ D-GOV-001 ④ 전파로 그 가맹점 정상 거래의 매입·정산이 보류된다 — 코드는 금융 사실이 아니므로 P-6과 충돌 |
| head 막힘 `HeadBlock`(P/`entitlement/domain/EntitlementHead.kt:4`, PSQL/`migration/payment/V3__entitlement_projection.sql:49-51`) | **가맹점**(`blocked_reason`·`blocked_revision`) | 그 가맹점 **새 결제 생성 전부** Unavailable(503) | 미지원 버전·같은 revision 다른 내용 | **자동**: 더 큰 revision의 정상 적용 또는 막은 버전의 재처리. 운영자 해제 명령 없음 | 코드 불일치만으로는 **불가**(P-6). 가맹점 소속 자체가 흔들린 경우만(§3.4) |
| lease 만료 | 가맹점 | 새 결제 생성 Unavailable(SNAPSHOT_EXPIRED) | 갱신이 오지 않음 | 새 lease 적용 | 전체 보류의 **부작용**으로 생긴다(§3.1) |

### 2.7 운영자 쓰기 경로 [사실]

`updateHead` 호출자는 `EntitlementInboxService.kt:117` 하나다(grep). internal-admin·payment admin API에 권리 투영·코드 쓰기 endpoint가 없다. runtime 계정은 `entitlement_head`에 SELECT·INSERT·UPDATE(MERCHANT-CODE-001 rev 0.4.11 — `runtime-privilege/payment/V4…sql:8`)이므로 **DB 권한이 아니라 코드 경로로** P-10이 지켜진다.

### 2.8 ACK 계약 고정 상태 [사실]

- MASTER parser(M/`kotlin/com/paycore/master/merchant/adapter/integration/HttpEntitlementDispatcher.kt:57-75`)는 `outcome`·`appliedRevision`·`consumer`·`originalOutcome`만 `node.get`으로 읽고 **다른 키는 무시**한다. `outcome`·`originalOutcome`이 6종(`:75`) 밖이면 `ACK_UNREADABLE` → Retryable(무한 재시도). MASTER 저장 CHECK도 6종(M/`resources/db/migration/master/V3__entitlement_snapshot.sql:192-195`).
- `EntitlementContractGoldenSpec`(PT/`entitlement/EntitlementContractGoldenSpec.kt:29-133`)은 **요청 봉투**(서명·정규 내용·hash)만 고정하고 ACK 응답은 다루지 않는다. ACK는 PT/`entitlement/EntitlementInboxSpec.kt:60`이 `outcome`·`appliedRevision` 값만 읽고, MASTER 시험은 자체 가짜(`apps/master-api/src/test/kotlin/com/paycore/master/merchant/application/FakePaymentInbox.kt:49-61`)를 쓴다. **ACK 키 집합을 고정한 시험은 없다** → 필드 추가는 기존 시험을 깨지 않고, 새 시험으로 고정한다(T-26).

---

## 3. 설계

### 3.1 핵심 판단 — "전체 보류"는 결국 결제 중단이 된다 [해석]

수신 Snapshot 전체를 적용하지 않고 기다리면(head를 직전 revision에 둠):

1. MASTER는 그 revision(N)의 lease만 갱신한다(§2.4). 직전 revision(N−1)의 lease는 더 오지 않는다.
2. PAYMENT lease(N−1)가 만료되면(Demo 60초) 그 가맹점 새 결제 생성이 전부 SNAPSHOT_EXPIRED(R3).
3. 같은 Snapshot에 담긴 정지·차단(권리 축소)도 반영되지 않는다 — 막아야 할 결제를 lease 동안 허용한다.

따라서 **코드와 독립적인 권리 내용은 반영하고 코드만 기존 값에 고정**한다. "전체 보류"는 권리 내용이 이 가맹점의 것인지 의심될 때(§3.4)만 쓰며, 그때는 기존 head 막힘을 쓴다.

### 3.2 감지·차단 위치(최소 변경)

| 계층 | 변경 |
|---|---|
| Domain `SnapshotApplicationRule.decide` | 판정 표 §3.3을 적용. 순수 함수 유지 — 새 입력 `prior: PriorCodeState`(아래) [구현 관례: 이름] |
| `PriorCodeState`(Domain 값) | `acceptedCode` = head가 지금 내용·lease를 받은 이벤트(`head.sourceEventId`)의 코드, `appliedContent` = head.revision의 저장 내용 **전체**(`EntitlementContent` — businessId·코드·schemaVersion·hash, G-6 '코드만 다름' 재계산에 필요), `blockedCode`·`blockedBusinessId` = head가 INTEGRITY_CONFLICT로 막혀 있으면 막은 이벤트의 코드·businessId. 빈 head면 모두 null. 막힌 head도 revision·hash·sourceEventId·코드를 유지하므로(`SnapshotApplicationRule.kt:37,56` — `head.copy`로 막음만 표시) `acceptedCode`·`appliedContent`는 **막힘 여부와 관계없이** 읽는다(MAJOR-2). 증거 누락 [해석, fail-safe — MINOR-5]: `head.sourceEventId`의 inbox 행 또는 막은 이벤트 행이 없으면 그 값은 '확인 불가'(Domain 값으로 구분, null 코드와 다름)로 두고 Hold 쪽으로 판정한다(§3.3 정의). head.revision 저장 내용이 없으면 판정(`EntitlementEvaluator.kt:70` "a filled head has its stored content")과 같은 불변식 위반으로 보고 수신을 거부한다(rollback → 수신 실패 → MASTER 재시도). **동작 변화** [해석 — 의도한 fail-closed, §8]: 지금은 저장 내용 없는 head도 더 큰 revision이 오면 저장 내용을 읽지 않고 APPLIED로 스스로 회복되는데, 이 변경 뒤에는 H ≠ null인 head에서 그 회복 경로가 없어진다(I-4·G-6 비교 근거가 없으므로). 읽는 위치 [구현 관례 — NIT-D]: 저장 내용 읽기는 중복 eventId 확인(`EntitlementInboxService.kt:97-103`) **뒤**에 둔다 — 같은 eventId 재전송은 저장 내용 없이도 DUPLICATE로 답한다. 새 실패는 `isRetryable`(`:121-123`)에 넣지 않는다(데이터 상태라 TX 재시도로 풀리지 않음). 탐지 [구현 관례]: 지금 이 `IllegalStateException`은 `EntitlementInboxService.kt:44-53`의 catch 목록 밖이라 수신 지표 없이 나간다 → 이름 있는 실패로 바꿔 `ReceiveFailure` 경로(수신 실패 응답)로 보내고 `inboxRejected("STORED_CONTENT_MISSING")` + ERROR 로그(코드 값 없음)를 남긴다(T-10b). 로그 양 메모(NIT-D): MASTER가 재전송할 때마다 카운터 +1·ERROR 1건이 남으므로 그 가맹점이 회복될 때까지 재시도 주기만큼 로그가 쌓인다 — 경보는 카운터 증가율로 묶고 로그는 merchantId만 담는다(코드·원문 없음) |
| Application `EntitlementInboxService.once` | **head에 코드가 있으면 항상**(MINOR-1) 판정 전에 `PriorCodeState`를 읽는다: `findSnapshot(merchantId, head.revision)`(PK), `head.sourceEventId`의 inbox 원문 코드와 행 `id`(UNIQUE (consumer, event_id)), head가 막혀 있으면(사유 무관) 그 가맹점의 sourceEventId 행 뒤(`id >` 그 행, `aggregate_version >= head.revision`, outcome `INTEGRITY_CONFLICT`)에서 코드 ≠ H 또는 businessId ≠ 저장 내용인 첫 행 — §3.3 막힘형 조건. 실행 계획 [구현 관례 — MINOR-A]: 첫 행이 필요한 이 조회(그리고 §3.9 목록 Reader의 시작 행 조회)는 `WHERE aggregate_id = ? AND aggregate_version >= ? AND id > ? AND outcome = 'INTEGRITY_CONFLICT' AND <코드·소속 조건> ORDER BY aggregate_version, id LIMIT 1` 모양에 `FORCE INDEX (ix_inbox_event_aggregate)`로 고정해 `ORDER BY id`가 PRIMARY 전체 스캔을 고르지 않게 한다(InnoDB 보조 인덱스는 PK `id`를 포함하므로 같은 `aggregate_id` 범위 안에서 `id >` 조건이 인덱스로 걸러진다). 정렬 기준이 `(aggregate_version, id)`여도 '첫 코드·소속 막힘 행'은 `id` 순서의 첫 행과 같다 — G-7a는 막히지 않은 head에서만, G-4는 highestSeen보다 큰 revision에서만 생기므로 막힘 증거 행의 aggregate_version은 id 순서로 커진다(NIT-C). 모두 X 잠금 아래 비잠금 읽기. 막힌 head에서만 하는 조회라 비용은 막힌 가맹점의 막힘 이후 행 수에 비례한다(막힌 head의 같은 revision 갱신은 STALE 행으로 쌓인다 — §3.9 비용) |
| `ApplicationDecision` | `merchantCodeChanged: Boolean` → `codeHold: CodeHoldTransition`(NONE / OPENED / CONTINUED / KIND_CHANGED / RESOLVED) [구현 관례] |
| Inbox outcome | 새 값 `APPLIED_CODE_HELD`(17자)·`LEASE_EXTENDED_CODE_HELD`(24자 — D-GOV-027 ③②). 규칙: **수락된 결과(APPLIED·LEASE_EXTENDED)에서 적용 뒤 head가 코드 Hold면 `_CODE_HELD`를 붙인다** — Hold 중 같은 revision 갱신도 정상 완료로 기록하지 않는다(P-8) |
| ACK | §3.6 |
| head | **새 열 없음**. 기존 `merchant_code` = "PAYMENT가 지키는 코드" |

### 3.3 판정 표

H = head 코드, C = 수신 코드(v1~v3면 null). **N**(MAJOR-2) = 지원 버전이고 ① 수신 revision > highestSeen **또는** ② 막은 버전 재처리(head가 `VERSION_UNSUPPORTED`로 막혀 있고 수신 revision = blockedRevision — `SnapshotApplicationRule.kt:44,46` `reprocessesBlockedVersion`). 두 경우 모두 현행 APPLIED 경로이며 G-2/G-3/G-4를 똑같이 적용한다. `ok(I-4)` = §3.4. I-4의 비교 대상은 ①·② 모두 **head.revision의 저장 내용**이다(VERSION_UNSUPPORTED 막힘은 head.revision·내용을 바꾸지 않는다).

| # | 조건 | outcome | head 갱신 | 저장 내용 | Hold 전이 | 경보 |
|---|---|---|---|---|---|---|
| G-1 | H = null | 현행 그대로(APPLIED 등) | 현행(C가 있으면 첫 코드) | 현행 | NONE(코드 없는 head는 코드 Hold가 없다 — §8) | 없음 |
| G-2 | H ≠ null, N, C = H, ok(I-4) | APPLIED | revision·hash·lease·sourceEventId 교체, 코드 H, 막힘 해제 | 받은 그대로 | 적용 뒤 정상 → 직전 Hold면 **RESOLVED** | 해소 INFO 로그 |
| G-3 | H ≠ null, N, C ≠ H(다른 코드 또는 null), ok(I-4) | **APPLIED_CODE_HELD** | G-2와 같되 **코드는 H 유지** | 받은 그대로(MASTER가 보낸 C의 증거) | 직전 정상 → **OPENED**, 직전 Hold → CONTINUED 또는 KIND_CHANGED(아래) | OPENED만 카운터 +1·ERROR, KIND_CHANGED는 INFO(NIT) |
| G-4 | H ≠ null, N, **I-4 위반**(코드 같든 다르든) [결정 D-GOV-027 ③①] | INTEGRITY_CONFLICT(기존 값) | `blocked = INTEGRITY_CONFLICT, blockedRevision = N`, 내용·코드·lease·sourceEventId 불변 | 저장 안 함(inbox 원문만) | 직전 정상 → OPENED(막힘형), 직전 Hold → CONTINUED/KIND_CHANGED | OPENED만 카운터 +1(MINOR-2) + 기존 integrity ERROR |
| G-5 | H ≠ null, 같은 revision(막힘 없음), 같은 hash, lease 더 김 | LEASE_EXTENDED, 적용 뒤 Hold면 **LEASE_EXTENDED_CODE_HELD** | lease·sourceEventId(현행) | — | **적용 뒤 기준 재계산**(m-1): 직전 Hold이고 적용 뒤 정상이면 **RESOLVED**(G-6으로 열린 Hold에 원래 hash 갱신이 다시 온 경우), 그 밖 유지(G-5로 OPENED는 생기지 않는다 — 같은 hash = 저장 내용 코드) | RESOLVED면 해소 INFO 로그 |
| G-6 | H ≠ null, 같은 revision(막힘 없음), 다른 hash, **코드만 다름**(§3.5 판정 순서), lease 더 김 [결정 D-GOV-027 ③②] | **LEASE_EXTENDED_CODE_HELD** | lease·sourceEventId만, 내용·revision·hash·코드 그대로(검증된 저장 내용·기존 코드 H) | 저장 안 함(inbox 원문만) | 적용 뒤 기준 재계산: 직전 정상 → OPENED, 직전 Hold → CONTINUED/KIND_CHANGED. 적용 뒤는 언제나 Hold라 RESOLVED 없음(아래 정의 ⓐ 또는 ⓑ) | OPENED만 카운터 +1·ERROR |
| G-6′ | G-6 조건이나 lease가 더 길지 않음 [해석 — BR-PAY-143 제안] | STALE(G-5의 lease 비교와 같음) | 불변 | — | 유지(직전 Hold면 Hold 유지, 정상이면 정상 — **Hold 근거로 쓰지 않는다**) | 없음 |
| **G-7a** | H ≠ null, 같은 revision(막힘 없음), 다른 hash, G-6 아님(코드 외 필드·schemaVersion 다름 또는 copy 예외), 그리고 **수신 코드 ≠ H 또는 수신 businessId ≠ 저장 내용 businessId**(MAJOR-1) | INTEGRITY_CONFLICT(기존 값) | 현행(`blocked = INTEGRITY_CONFLICT, blockedRevision = revision`) | 저장 안 함 | 적용 뒤 막힘형 Hold: 직전 정상 → OPENED, 직전 Hold → CONTINUED/KIND_CHANGED | OPENED만 카운터 +1 + 기존 integrity ERROR |
| **G-7b** | H ≠ null, 그 밖: 같은 revision·다른 hash이고 코드 = H·businessId 같음(일반 무결성 막힘), G-5의 STALE(lease 짧음), 더 작은 revision, 막힌 head의 같은 revision, 미지원 버전(기록만 또는 VERSION_UNSUPPORTED 막힘) | 기존 규칙 | 기존 | 기존 | **적용 뒤 기준 재계산**: 이 경로는 sourceEventId·저장 내용·막힘형 증거를 바꾸지 않으므로 결과는 언제나 '유지'(직전 Hold면 CONTINUED — 기록·로그 없음, 정상이면 NONE) | 없음 |

**Hold 상태의 정의(파생 — 새 상태·열 없음, 가맹점당 최대 1개)** — 전제 H ≠ null. **Hold = 적용형 조건(ⓐ 또는 ⓑ) OR 막힘형 조건**이며, 적용형 조건은 head의 막힘 여부와 관계없이 평가한다(MAJOR-2 — 막힌 head도 sourceEventId·revision을 유지한다).

- **적용형 조건**: ⓐ `head.sourceEventId` 이벤트(inbox 원문 `$.payload.merchantCode`)의 코드가 H와 다르거나(null 포함) **확인 불가**(행 없음 — fail-safe, MINOR-5), 또는 ⓑ head.revision 저장 내용(`entitlement_snapshot`)의 코드가 H와 다르다(null 포함).
  - ⓑ를 둔 이유 [해석 — D-GOV-027 ①③② 적용, BR-PAY-142 제안]: G-3(저장 코드 B, H = A) 뒤 MASTER가 **revision을 올리지 않고** 코드를 A로 되돌려 같은 revision·코드 A가 오면 G-6(저장 내용과 코드만 다름)이고 sourceEventId 코드는 A = H가 된다. ⓐ만 쓰면 이 같은 revision drift 갱신이 Hold를 해소하는데, D-GOV-027 ①의 해소 조건은 '정상 Snapshot'이고 ③②는 G-6을 언제나 `LEASE_EXTENDED_CODE_HELD` + Hold로 정했다. ⓑ로 이 경우 Hold가 CONTINUED가 되고, 해소는 N의 G-2(저장 코드 = H)나 저장 hash 그대로의 G-5만으로 일어난다.
- **막힘형 조건**(G-4·G-7a): 전제(NIT-A) — inbox `id` 순서 = 가맹점별 처리 순서다. 수신 TX는 head X 잠금을 inbox INSERT보다 먼저 잡으므로(`EntitlementInboxService.kt:96` `lockHeadForUpdate` → `:106` `insertInbox`) 같은 가맹점의 행은 처리 순서대로 AUTO_INCREMENT `id`를 받는다(재시도 TX도 잠금 뒤 INSERT). head가 막혀 있고(사유 무관), **head.sourceEventId 행 뒤(inbox `id` 순서)에 그 가맹점의 '코드·소속 무결성 막힘' 행**이 하나라도 있다. 코드·소속 무결성 막힘 행 = outcome `INTEGRITY_CONFLICT`이면서 그 원문의 코드 ≠ H 또는 businessId ≠ head.revision 저장 내용 businessId. 행의 존재를 확인할 수 없으면(sourceEventId 행 없음) ⓐ에서 이미 Hold다.
  - 사유 무관으로 둔 이유 [해석]: G-4·G-7a로 막힌 head에 더 새 미지원 버전이 오면 막힘 사유가 `VERSION_UNSUPPORTED`로 덮인다(`SnapshotApplicationRule.kt:35-37`). '지금 사유 = INTEGRITY_CONFLICT'로 정의하면 정상 Snapshot 없이 Hold가 RESOLVED가 되어 D-GOV-027 ①과 어긋난다. 수락(APPLIED·LEASE_EXTENDED)만 sourceEventId를 바꾸고, APPLIED는 막힘을 풀므로 'sourceEventId 뒤의 행'은 정확히 '마지막 수락 이후의 막힘 증거'다.
  - 코드·businessId가 같은 일반 무결성 막힘(다른 권리 필드의 revision 증가 누락)은 막힘형이 아니다(G-7b). 다만 적용형 조건이 이미 참이면 Hold는 유지된다(예: G-3 Hold 중 같은 revision 코드 A + 다른 필드 변경 → G-7b, CONTINUED — T-09e).
- **종류·kind** [구현 관례 — MINOR-6]: 종류 = 막힘형 조건이 참이면 BLOCKED, 아니면 APPLIED. kind = BLOCKED면 sourceEventId 뒤 첫 코드·소속 막힘 행 기준(businessId 다름 → IDENTITY, 아니면 그 행 코드가 null → REMOVED, 그 밖 REPLACED). APPLIED면 ⓐ가 확인 불가 → EVIDENCE_MISSING, ⓐ 코드 ≠ H → ⓐ 코드 기준(null → REMOVED, 그 밖 REPLACED), 아니면 ⓑ 저장 코드 기준.
- **전이 계산**: 위 정의를 **직전** head(직전 증거)로 한 번, **적용 뒤** head(이 판정이 바꾼 sourceEventId·저장 내용·막힘과 이 수신 행)로 한 번 계산해 비교한다 — 직전 아님·뒤 Hold → OPENED, 직전 Hold·뒤 아님 → RESOLVED, 둘 다 Hold이고 (종류, kind)가 같음 → CONTINUED, 다름 → KIND_CHANGED(INFO, 경보·카운터 없음), 둘 다 아님 → NONE.
- Hold 이력 = inbox의 `_CODE_HELD`·코드·소속 막힘 `INTEGRITY_CONFLICT` 행(append-only, 원문 포함).
- G-3의 저장 내용은 받은 그대로이므로 `content_hash`·revision 대조(`EntitlementEvaluator.kt:71`)가 그대로 성립한다. head CHECK(`V36…sql` `ck_entitlement_head_merchant_code`)·Domain `init`(`EntitlementHead.kt:29`)은 v3 내용 + 코드 유지 head도 허용한다 — head migration 불필요.

### 3.4 '다른 필드 반영' 조건과 '전체 보류' 조건 [결정 — D-GOV-027 ③①, Q-MSG-3 ① 권장(a)]

독립성·정합성(P-7) = 수신 Snapshot의 권리 내용이 **이 가맹점의 것**임이 코드와 무관한 키로 확인됨:

| # | 확인 | 근거 |
|---|---|---|
| I-1 | 봉투·내용 `merchantId` = head | 이미 강제(`SnapshotApplicationRule.kt:33`, `EntitlementSnapshot.kt:513-516`) |
| I-2 | 받은 hash = 다시 계산한 hash | 이미 강제(`EntitlementSnapshot.kt:517`) |
| I-3 | 내용의 MID가 다른 가맹점 소속이 아님 | 이미 강제(`JpaEntitlementProjectionStore.kt:87-97`) |
| I-4 | `businessId` = head.revision 저장 내용의 businessId | **새 확인**(H ≠ null인 모든 N에서 — G-2·G-3 공통, MINOR-1). MASTER `Merchant.businessId`는 불변(M/`kotlin/com/paycore/master/merchant/domain/Merchant.kt:14` `val`) |

- I-1~I-4 충족 → G-2(코드 같음) 또는 G-3(코드만 고정, 나머지 반영).
- I-4 위반 → G-4(반영하지 않고 기존 head 막힘, 새 결제 생성 즉시 fail-closed, 취소·조회·웹훅은 기존 코드로 계속). 코드가 아니라 가맹점 소속이 흔들린 Snapshot이라 P-6의 "코드 불일치만으로"에 해당하지 않는다 — 사용자 확정(D-GOV-027 ③①).
- I-3 위반의 현행 처리(`check` 실패 → rollback → 수신 실패 → MASTER 재시도)는 범위 밖(§8).

### 3.5 같은 revision 코드 단독 변경(F4)의 식별과 처리 [결정 — D-GOV-027 ③②, Q-MSG-3 ② 권장(b) 채택]

**식별 가능성** [사실 기반 해석]: 같은 revision·다른 hash를 받았을 때 PAYMENT에는 head.revision의 저장 내용(`entitlement_snapshot`, 읽을 때 hash 재검증 — `JpaEntitlementProjectionStore.kt:79-85`)이 있다. 수신 내용에서 `merchantCode`를 저장 내용의 코드로 바꿔 다시 계산한 hash가 저장 hash와 같으면 "코드만 다름"이다(정규 JSON·hash 계산은 Domain `EntitlementContent.contentHash` 그대로 — `copy(merchantCode = stored.merchantCode).contentHash == stored.contentHash`). 추가 조건: H ≠ null, schemaVersion 같음(같은 revision의 v3 → v4 재발행 — `SchemaRolloutOrderV4Spec.kt:113-120` "control" 시험 — 은 코드 단독 변경이 아니므로 현행 INTEGRITY_CONFLICT 유지), I-4 충족(코드 외 동일이면 자동 충족). 순수 Domain 판정으로 가능하다.

| 선택 | 동작 | 대가 |
|---|---|---|
| (a) 현행 유지 — **채택하지 않음** | INTEGRITY_CONFLICT 막힘(§2.5) + 막힘형 코드 Hold·경보. 새 결제 생성이 MASTER가 원래 코드로 더 큰 revision을 낼 때까지 중단 | P-6의 예외 명시가 필요했고, 정정 경로(MCODE-DEFECT-CORRECTION-001) 전까지 중단이 무기한일 수 있었다 |
| **(b) 코드 단독이면 lease만 연장 — 채택(D-GOV-027 ③②)** | 저장 내용(검증된 직전 내용)·코드 H 그대로, 수신 lease가 더 길면 lease·sourceEventId만 갱신(G-6), 더 길지 않으면 STALE(G-6′). outcome `LEASE_EXTENDED_CODE_HELD`, 적용형 Hold·경보(OPENED만) | 사용자가 수용한 대가: ① 확정 규칙 "같은 revision·다른 hash는 무결성 결함으로 막는다"를 코드 필드에 한해 **약화** — PAYMENT가 저장 hash와 다른 내용의 lease를 받아들인다 ② 그 revision의 수신 원문은 inbox에만 있고 `entitlement_snapshot`에는 남지 않는다 ③ MASTER `revisionHashDrift`는 첫 갱신 1회만 오른다(§2.5-3) — 이후 탐지는 PAYMENT Hold(gauge)에 의존 ④ 새 outcome 하나 더(V37 CHECK) ⑤ 다른 필드·schemaVersion이 다르면 지금처럼 막는다(G-7 — 제외 대상은 코드 하나) |

판정 순서 [구현 관례 — MINOR-4]: 같은 revision·막힘 없음에서 ① 같은 hash → G-5 ② 다른 hash이면 **단락 평가**로 H ≠ null → 수신 schemaVersion = 저장 schemaVersion → `received.copy(merchantCode = stored.merchantCode)` 생성 → 그 `contentHash == stored.contentHash`를 차례로 보고, 모두 참이면 G-6/G-6′ ③ 하나라도 거짓이거나 **copy·hash 계산에서 `SnapshotContractViolation`**(Domain 불변식 위반 — P/`entitlement/domain/SnapshotSchema.kt:30`, `EntitlementSnapshot.kt` `init`들이 던지는 예외; 예: 저장 코드를 넣은 내용이 Domain `init`을 어기는 경우)이 나면 G-6이 아니다 → 현행 INTEGRITY_CONFLICT(G-7a/G-7b — 수신 코드·businessId로 구분). catch 범위는 **`SnapshotContractViolation`만**(NIT-B)이며 판정 안에서 잡아 G-7로 보낸다(fail-closed 막힘이 기존 규칙이므로). 그 밖의 예외는 잡지 않고 수신 실패로 나간다. head가 판정·`EntitlementEvaluator`에 쓰는 revision·hash는 G-6 뒤에도 저장 내용 그대로이므로 `EntitlementEvaluator.kt:71` 대조가 성립한다.

### 3.6 revision 처리의 의미와 ACK — "권리는 적용, 코드는 미적용" [ACK 부분: 해석 — Coordinator 결정(가역)]

| 질문 | 답 |
|---|---|
| G-3에서 revision N은 적용됐나 | **권리는 적용**(head.revision = N, 판정·lease N 기준). 코드는 **미적용** |
| inbox 기록 | `APPLIED_CODE_HELD`(P-8), `head_revision_after = N` |
| 다음 revision 대기인가 | 권리는 기다리지 않는다(§3.1). **코드 Hold만** 다음 정상 revision(G-2)을 기다린다 |
| Hold 중 같은 N 갱신 | G-5 → `LEASE_EXTENDED_CODE_HELD`, 전이·경보 없음(P-11). 같은 N·코드만 다른 갱신(G-6)도 `LEASE_EXTENDED_CODE_HELD`, OPENED 1회 뒤 반복은 CONTINUED·경보 없음 |
| 더 큰 revision인데 여전히 C ≠ H | `APPLIED_CODE_HELD`(CONTINUED), 경보 없음 |
| G-4 | 기존 막힘과 같다: `INTEGRITY_CONFLICT`, 같은 N 갱신은 STALE, 더 큰 revision이 G-2/G-3을 통과하면 막힘이 풀린다 |
| **ACK** | `outcome`은 MASTER가 아는 기본 값으로 보낸다(`APPLIED_CODE_HELD` → `"APPLIED"`, `LEASE_EXTENDED_CODE_HELD` → `"LEASE_EXTENDED"`) + **하위 호환 추가 필드 `"merchantCodeHeld": true`**(Hold 결과일 때만, 아니면 키 생략). DUPLICATE도 같은 방식: `originalOutcome`은 기본 값으로, 저장 outcome이 `_CODE_HELD`면 `merchantCodeHeld: true`. 이유: 새 outcome 값을 그대로 보내면 MASTER가 `ACK_UNREADABLE` 무한 재시도(§2.8). ACK의 계약 의미는 권리 효력 확인(R6 `appliedRevision ≥ r`)이고 권리는 실제로 적용됐으므로 기본 값은 사실과 맞고, 추가 필드가 "정상 완료가 아님"(P-8)을 MASTER에도 남긴다. MASTER parser는 이 필드를 무시한다(§2.8) — **MASTER 저장·표시는 후속 작업**(§8) |
| 계약 문서 | MASTER-SNAPSHOT-001 §4(ACK 모양)에 선택 필드 한 줄, "모르는 필드는 무시" 규칙 명시 |

### 3.7 정상 결제·취소 영향 없음 보장(P-6)

- G-3·G-5·G-6: 판정 입력(권리 내용·lease)은 정상 적용과 같다 → 결제 생성·승인 terms·Site 판정 결과가 같다. 코드는 판정 입력이 아니다(§2.3).
- 잠금 순서 불변: Inbox는 head X만 잡는다(`EntitlementProjectionStore.kt:8-11`). `PriorCodeState` 읽기는 PK·UNIQUE·기존 인덱스 비잠금 읽기.
- 취소·조회·웹훅은 권리 판정을 쓰지 않거나(취소) head 코드만 읽는다 → 기존 코드 H(P-4).
- `incident_hold`를 쓰지 않으므로 FINANCIAL 매입·정산 보류 전파(D-GOV-001 ④)가 생기지 않는다.
- 새 결제 생성이 막히는 경우: ① 코드 Hold 규칙으로 새로 막는 것은 G-4(I-4 위반 — D-GOV-027 ③①)뿐이다. ② G-7a는 **기존** 무결성 규칙(같은 revision·코드 외 필드도 다름)으로 막히는 것이며, 이 작업은 그 막힘에 코드 Hold 표시·경보만 더한다. ③ G-6은 D-GOV-027 ③②로 막지 않는다. 취소·조회·웹훅은 G-4·G-7a에서도 영향 없음. (코드와 무관한 기존 막힘 — G-7b 무결성 충돌·미지원 버전·lease 만료 — 은 현행 그대로.)

### 3.8 해소 흐름(P-9)과 운영자 직접 수정 금지(P-10)

1. 경보(§3.9) → 운영자가 MASTER 배정 이력·감사·발행 기록(`entitlement_snapshot_issue`, `revisionHashDrift`)으로 원인을 확인한다(GOV-MCODE-001 §3.3 F1~F4).
2. MASTER 정정: 조립·배포 결함이면 수정 배포 뒤 revision + 1 재발행(MASTER-SNAPSHOT-002 §5.2 승격 경로와 같은 방법). MASTER 배정 이력 자체가 잘못 바뀐 경우의 결함 정정 경로(2인 승인 + 사고 근거, append-only 정정 기록, 정정 발행 revision + 1)는 **별도 작업 MCODE-DEFECT-CORRECTION-001**(D-GOV-027 ②)이며 이 작업 범위가 아니다. 그 작업 전에는 그 경우 Hold가 해소되지 않을 수 있으나, 결제는 G-3·G-6이라 계속 정상이다(P-6).
3. PAYMENT 재수신: 더 큰 revision에서 C = H·I-1~I-4 충족 → G-2 APPLIED + RESOLVED(INFO `merchant code hold resolved`, 근거 = 그 inbox eventId). G-6으로 열린 적용형 Hold는 같은 revision 갱신이 저장 hash 그대로 돌아와도(G-5, 저장 코드 = H) 해소된다(m-1). 같은 revision의 코드 단독 drift 갱신(G-6)은 코드가 H로 돌아왔더라도 해소 근거가 아니다(§3.3 Hold 정의 ⓑ).
4. 해제 정책 = 기존 동기화 구조(head 막힘)의 해제 방식과 같은 **자동 해소** [결정 — D-GOV-027 ①, Q-MSG-1 권장(a)]. 운영자 해제 명령·코드 수정 기능은 두지 않는다. `incident_hold`의 2인·MATCH 해제는 쓰지 않는다(§2.6).
5. 운영자 경로: PAYMENT 코드 쓰기 경로는 Inbox 적용 하나로 고정(T-23). 새 관리 기능·endpoint를 만들지 않는다. Hold 목록 Reader(§3.9)는 읽기 전용이다.

### 3.9 관측 — gauge 필수, Hold 목록 Reader(MAJOR-3)

| 항목 | 내용 |
|---|---|
| 카운터 `merchant_code_changed_with_mid` | OPENED에서만 +1(커밋 뒤). **보조 신호**다 — commit 결과 불명확이면 증가가 유실된다(§2.1) |
| **gauge(필수)** `paycore.payment.entitlement.merchant_code_holds` [이름: 구현 관례] | 현재 코드 Hold 가맹점 수 = §3.3 정의(H ≠ null이고 적용형 조건 ⓐ/ⓑ — 막힘 여부와 무관 — OR 막힘형 조건)를 Domain과 **같은 식**으로 SQL에서 계산(MAJOR-2). ⓐ 행 없음은 Hold로 센다(EVIDENCE_MISSING, fail-safe — MINOR-5). **H ≠ null인데 head.revision 저장 내용(`entitlement_snapshot` 행)이 없는 head도 EVIDENCE_MISSING Hold로 센다**(MINOR-C — Coordinator 결정: 수신은 T-10b로 거부되므로 Hold가 해소될 수 없는 상태이며, BR-PAY-141 'gauge가 경보 기준'을 지키려면 이 head가 gauge에 보여야 한다). G-6′(STALE)는 아무것도 바꾸지 않으므로 **Hold 근거로 쓰지 않는다**(MINOR-2). label 없음. **경보 규칙의 기준은 gauge > 0**(응답 유실·재시작과 무관하게 DB에서 다시 계산) |
| Hold 목록 Reader | `EntitlementFreshnessReader` 확장(새 Port 메서드, `JooqEntitlementFreshnessReader` 구현, REPEATABLE READ 읽기 전용 — 기존 `overview`와 같은 방식). 행 = merchantId · 종류(APPLIED/BLOCKED) · kind(REPLACED/REMOVED/IDENTITY/EVIDENCE_MISSING — §3.3 우선순위 [구현 관례]) · **시작 revision · 시작 eventId**. 시작 = 그 가맹점 inbox에서 마지막 정상 수락 행(outcome APPLIED·LEASE_EXTENDED) 뒤의 첫 Hold 행(`_CODE_HELD` 또는 코드 막힘 INTEGRITY_CONFLICT) — `id` 순서. kind가 EVIDENCE_MISSING이면 시작 revision·eventId는 비운다(근거 행이 없음). 새 표 없음. 코드 값은 결과에 넣지 않는다 |
| 목록 노출 | 이번 배치는 Reader·gauge까지. 운영 화면·API는 만들지 않는다(P-12) — 필요하면 후속 |
| JSON 비교(MINOR-6) | inbox 원문 코드 = `JSON_UNQUOTE(JSON_EXTRACT(payload, '$.payload.merchantCode'))`, 저장 내용 = `…(payload, '$.merchantCode')`, businessId도 같은 방식. JSON 함수 결과는 `utf8mb4_bin`이고 head 열은 `utf8mb4_0900_bin`이라 **비교 양쪽에 `COLLATE utf8mb4_0900_bin`을 명시**한다(암묵 변환·collation 혼합 오류 방지, 기존 `JpaMerchantNotificationFanoutStore.kt:134-150`의 JSON_EXTRACT 사용 선례). null(코드 키 없음)은 `IS NULL`로 따로 판정 |
| 비용(MINOR-6) | gauge: `entitlement_head`(가맹점당 1행) 전체 + 행마다 inbox UNIQUE (consumer, event_id) 1건(`source_event_id`) + `entitlement_snapshot` PK 1건 + 막힌 행만 존재 여부 `EXISTS (SELECT 1 FROM inbox_event WHERE aggregate_id = ? AND aggregate_version >= ? AND id > ? AND outcome = 'INTEGRITY_CONFLICT' AND <코드·소속 조건>)`(gauge는 첫 행이 필요 없으므로 정렬 없음 — MINOR-A). 비용 ∝ 가맹점 수 + 막힌 가맹점의 막힘 이후 행 수(정상 가맹점은 inbox 크기 무관). 막힘 이후 행이 많아져 비용이 보이면 새 인덱스가 아니라 수집 주기로 조정한다(P-12). **운영 메모(MINOR-A)**: 막힌 가맹점은 MASTER lease 갱신마다 STALE 행이 쌓이므로(Demo 30~60초 주기) 막힘형 증거 조회 비용은 '막힘 이후 쌓인 그 가맹점 행 수'에 비례해 막힘이 길수록 커진다. 막힘 장기화는 그 자체로 경보(기존 blocked gauge·이 gauge) 대상이며, 조회 비용 증가를 이유로 막힘을 풀지 않는다. JSON 추출은 행마다 1회. 기존 freshness gauge와 같은 수집 주기. 시작 revision 계산(inbox 범위 조회)은 **목록 Reader에서만**, Hold 가맹점에 대해서만 한다 |

### 3.10 영향 범위

| 대상 | 변경 |
|---|---|
| P/`entitlement/domain/SnapshotApplicationRule.kt`, `EntitlementHead.kt`(InboxOutcome), 새 `PriorCodeState`·`CodeHoldTransition` | 판정 표 G-1~G-7b |
| P/`entitlement/application/EntitlementInboxService.kt`, `required/EntitlementProjectionStore.kt`(+ inbox 원문 코드·막은 이벤트 읽기 메서드), `JpaEntitlementProjectionStore.kt` | PriorCodeState 읽기, 전이 로그·카운터 |
| P/`entitlement/adapter/web/EntitlementInboxController.kt` | ACK 기본 값 변환 + `merchantCodeHeld` |
| P/`entitlement/application/required/EntitlementFreshnessReader.kt`, `adapter/query/JooqEntitlementFreshnessReader.kt`, `adapter/integration/EntitlementFreshnessGauges.kt`, `EntitlementMetrics.kt`·`MicrometerEntitlementMetrics.kt` | gauge·목록 Reader, 카운터 의미. **관측 주의(NIT-2)**: 기존 outcome별 카운터(`MicrometerEntitlementMetrics.INBOX_OUTCOMES`, label `outcome`)에 `APPLIED_CODE_HELD`·`LEASE_EXTENDED_CODE_HELD` 2종 label 값이 새로 생긴다 — `outcome="APPLIED"`만 세는 대시보드·경보는 Hold 중 수락을 놓치므로 함께 갱신 대상(대시보드 자체는 이 저장소 밖이면 운영 메모로 남김) |
| PSQL/`migration/payment/V37__inbox_outcome_code_held.sql`(새) | `inbox_event.outcome` CHECK 교체 — §5.1 |
| 시험 | §4, 기존 MC-4-4 기대값 갱신(§4.4) |
| 문서(구현 배치에서) | MERCHANT-CODE-001 §6 476·483행, MASTER-SNAPSHOT-001 §3.5 표·§4 ACK, GOV-MCODE-001 C-05 닫음, 대장 §6 |
| 변경 없음 | MASTER(api·DB), FINANCIAL, internal-admin·화면, head 열, `incident_hold`, `EntitlementEvaluator`, 웹훅·결제 응답 계약 |

데이터 이전 없음. 이 작업 전 현행 규칙으로 이미 코드가 바뀐 head(정상 경로에서는 불가, 시험·Demo 데이터만)는 지금 head 코드가 "기존 코드"가 된다(되돌릴 근거 값이 PAYMENT에 없음).

---

## 4. 시험 계획

Fixture는 `SnapshotFixture` 명시 Factory(코드·businessId·lease를 이름 있는 인자로)만 쓴다. 독립 random 금지. 실제 MySQL은 `EntitlementDbTest` 구성(PT/`entitlement/EntitlementDbTest.kt:22`).

### 4.1 Domain(순수)

| ID | Given | When | Then |
|---|---|---|---|
| T-01 | head 코드 A(rev 3), 정상 | rev 4 코드 B, 같은 businessId | `APPLIED_CODE_HELD`, newHead rev·hash·lease 4, **코드 A**, OPENED |
| T-02 | 같음 | rev 4 v3 내용(코드 없음) | `APPLIED_CODE_HELD`, 코드 A, OPENED(REMOVED) |
| T-03 | 적용형 Hold(수락 코드 B) | rev 5 코드 B | `APPLIED_CODE_HELD`, CONTINUED |
| T-03b | 적용형 Hold(B) | rev 5 v3(코드 없음) | `APPLIED_CODE_HELD`, KIND_CHANGED(경보 없음, INFO) |
| T-03c | 적용형 Hold(G-3, rev 4, 저장 코드 B) | 더 새 **미지원 버전** rev 5 | UNSUPPORTED, head `VERSION_UNSUPPORTED` 막힘·revision 4·코드 A 유지, **CONTINUED**(적용형 조건은 막힘과 무관 — MAJOR-2), 로그·카운터 없음(DB 판에서 gauge 1 — T-28) |
| T-03d | head 코드 A(rev 3), 정상, rev 4가 미지원 버전으로 막힘(`VERSION_UNSUPPORTED`, blockedRevision 4) | rev 4 **지원 버전 재처리**, 코드 B, 같은 businessId | `APPLIED_CODE_HELD`(N ② — 재처리), 막힘 해제, revision 4, **코드 A 유지**, OPENED |
| T-03e | T-03d와 같음 | rev 4 재처리, **다른 businessId**(rev 3 저장 내용과 비교) | INTEGRITY_CONFLICT(G-4), blockedRevision 4, 막힘형 OPENED(IDENTITY) |
| T-04 | 적용형 Hold(B) | rev 5 코드 A | APPLIED, RESOLVED |
| T-05 | head 코드 A | rev 4 **다른 businessId**(코드 B / 코드 A 각각) | INTEGRITY_CONFLICT, blockedRevision 4, 내용·코드 불변, OPENED(막힘형) |
| T-05b | 막힘형 Hold(rev 4) | rev 5 다른 businessId 계속 | INTEGRITY_CONFLICT, CONTINUED(경보 없음 — MINOR-2) |
| T-05c | 막힘형 Hold(IDENTITY) | rev 5 코드 B·같은 businessId | `APPLIED_CODE_HELD`, 막힘 해제, **KIND_CHANGED**((BLOCKED, IDENTITY) → (APPLIED, REPLACED) — INFO, 경보·카운터 없음) |
| T-05d | 막힘형 Hold | rev 5 코드 A·같은 businessId | APPLIED, 막힘 해제, RESOLVED |
| T-05e | 막힘형 Hold(G-4, blockedRevision 4) | 더 새 **미지원 버전** rev 5 | UNSUPPORTED, 막힘 사유 `VERSION_UNSUPPORTED`로 덮임, **CONTINUED — RESOLVED 아님**(막힘형 조건 '사유 무관·sourceEventId 뒤 행' — §3.3) |
| T-06 | head 코드 null(v3) | rev 4 v4 코드 A | APPLIED, 코드 A, NONE |
| T-07 | 적용형 Hold(G-3, rev 4, 저장 코드 B) | rev 4 같은 hash·더 긴 lease | `LEASE_EXTENDED_CODE_HELD`, 코드 A, 전이 없음(유지) |
| T-07b | 적용형 Hold(G-6, rev 3, 저장 코드 A, 수락 코드 B) | rev 3 **저장 hash 그대로**(코드 A)·더 긴 lease | LEASE_EXTENDED(접미사 없음), lease·sourceEventId 갱신, **RESOLVED**(m-1 — 적용 뒤 기준 재계산) |
| T-08 | 적용형 Hold(rev 4) | rev 3(역순) 코드 A | STALE, head 불변(과거 revision으로 해소하지 않음) |
| T-09 | head 코드 A(rev 3), 정상 | rev 3 같은 schema·**코드만 다름**(B)·더 긴 lease | `LEASE_EXTENDED_CODE_HELD`(D-GOV-027 ③②), revision·hash·내용·코드 A 불변, lease·sourceEventId만 갱신, 막힘 없음, OPENED |
| T-09a | T-09와 같음(정상) / 적용형 Hold 중(G-3 또는 G-6 뒤) | 같은 입력·**같거나 짧은 lease** | STALE(G-6′), head 불변. 정상이면 NONE(Hold 열지 않음), **Hold 중이면 Hold 유지**(CONTINUED, 기록·로그 없음 — MINOR-2) |
| T-09b | head 코드 A(rev 3) | rev 3 코드 같고 다른 권리 필드 다름 | INTEGRITY_CONFLICT, **코드 Hold 아님**(NONE) |
| T-09b′ | head 코드 A(rev 3), 정상 | rev 3 코드 B **이고** 다른 권리 필드도 다름 / rev 3 다른 businessId | INTEGRITY_CONFLICT(**G-7a** — 코드 외 필드가 달라 G-6 아님), 막힘형 OPENED(REPLACED / IDENTITY), 카운터 +1 각 1회. 이어 같은 입력 재수신(다른 eventId) → STALE(막힌 head의 같은 revision), CONTINUED, 카운터 불변 |
| T-09c | head 코드 null v3(rev 1) | rev 1 v4 재발행 | 현행 INTEGRITY_CONFLICT(`SchemaRolloutOrderV4Spec.kt:113-120` 유지 — schemaVersion 다름) |
| T-09d | 적용형 Hold(G-3, rev 4, 저장 코드 B, H = A) | rev 4 코드 A(저장 내용과 코드만 다름)·더 긴 lease | `LEASE_EXTENDED_CODE_HELD`, **CONTINUED**(해소 아님 — §3.3 Hold 정의 ⓑ), 경보 없음 |
| T-09e | 적용형 Hold(G-3, rev 4, 저장 코드 B, H = A) | rev 4 코드 A + **다른 권리 필드 변경** | INTEGRITY_CONFLICT(**G-7b** — 수신 코드 = H·businessId 같음이라 막힘형 아님), head 막힘, **CONTINUED**(적용형 ⓐ/ⓑ가 계속 참), 카운터 없음 |
| T-09f | (단락 평가·예외 — MINOR-4) ① H = null(코드 없는 head) ② 같은 revision·다른 schemaVersion ③ copy·hash 계산 예외가 나는 입력 | 같은 revision·다른 hash | ① G-1 현행 INTEGRITY_CONFLICT ② G-7a/G-7b(copy를 만들지 않음 — 판정 함수가 schemaVersion에서 멈추는 것을 단언) ③ G-7a/G-7b INTEGRITY_CONFLICT, **예외가 판정 밖으로 나가지 않음**. ③의 입력을 실제 Domain 불변식으로 만들 수 없으면 S-1에서 그 사실(불가 근거 file:line)을 기록하고 ③은 생략하지 않고 '도달 불가' 단언으로 바꾼다 |
| T-10 | head 코드 A(rev 3), 저장 코드 A, `PriorCodeState`의 ⓐ 확인 불가(MINOR-5, 직전 Hold EVIDENCE_MISSING) — 입력 두 경우(NIT-E): ⓘ `head.sourceEventId` = NULL ⓙ 값은 있으나 inbox 행 없음 | ① rev 3 저장 hash 그대로·더 긴 lease(G-5) ② rev 4 코드 A 정상(G-2) | ① **`LEASE_EXTENDED`(접미사 없음) + RESOLVED** — G-5가 sourceEventId를 새 이벤트로 바꾸고(ⓐ = A = H) 저장 코드 = H(ⓑ 거짓)라 적용 뒤 Hold가 아니다. 근거 = 새 sourceEventId, 저장 hash 그대로의 정상 갱신이라 D-GOV-027 ①과 맞음(MAJOR-A) ② APPLIED, RESOLVED(새 sourceEventId가 근거) |
| T-10′ | (대조) head 코드 A(rev 3), **저장 코드 B**(G-3 뒤), ⓐ 확인 불가(ⓘ·ⓙ 두 경우) | rev 3 저장 hash 그대로·더 긴 lease(G-5) | `LEASE_EXTENDED_CODE_HELD`, **Hold 유지**(ⓑ 참 — 저장 코드 ≠ H), kind는 EVIDENCE_MISSING → (APPLIED, REPLACED)라 KIND_CHANGED(INFO, 경보·카운터 없음) |

### 4.2 실제 MySQL·HTTP(서명 봉투)

| ID | 시나리오 | 확인 |
|---|---|---|
| T-11 | rev 1(코드 A) → rev 2(코드 B) | ACK `outcome "APPLIED"`·`appliedRevision 2`·`merchantCodeHeld true`, DB inbox `APPLIED_CODE_HELD`, head 코드 A, `entitlement_snapshot` rev 2 코드 B, 카운터 +1, gauge 1 |
| T-12 | T-11 뒤 rev 2 lease 갱신 5회 | 모두 ACK `LEASE_EXTENDED`+`merchantCodeHeld`, inbox `LEASE_EXTENDED_CODE_HELD` 5행, 카운터 불변, gauge 1 |
| T-13 | T-11 뒤 같은 eventId 재전송 | DUPLICATE, `originalOutcome "APPLIED"`+`merchantCodeHeld true`, 카운터 불변 |
| T-13b | G-6(같은 revision 코드 단독 drift) 결과의 같은 eventId 재전송 | DUPLICATE, `originalOutcome "LEASE_EXTENDED"`+`merchantCodeHeld true`, head·카운터·gauge 불변 |
| T-14 | T-11 뒤 rev 1 재도착(역순) | STALE, head 불변 |
| T-15 | rev 3·4(계속 B) | 각 `APPLIED_CODE_HELD`, 카운터 합 +1 |
| T-16 | 해소: rev 5(A) | APPLIED, gauge 0, 해소 로그 1회. 이어 rev 6(B) → 다시 OPENED(+1), 목록 시작 revision 6 |
| T-17 | Hold 중 외부 응답 | 결제 생성 응답·재생·GET·`idempotency_request.result_merchant_code`·웹훅 저장 바이트 모두 A. 결제 생성 판정은 rev 2 권리로 Allowed |
| T-18 | rev 2가 코드 B + MID 정지 | Hold이면서 정지 반영(MERCHANT_SUSPENDED) |
| T-19 | 동시 수신(다른 커넥션) B인 rev 2·3 | head 잠금 직렬화, 카운터 +1, head rev 3·코드 A, gauge 1 |
| T-19b | 경쟁(다른 커넥션): rev 1(A) head에 ⓧ 같은 rev 1 코드 B drift 갱신(G-6)과 ⓨ rev 2 코드 B(G-3)를 동시에 / 같은 조합에서 ⓨ를 rev 2 코드 A(G-2)로 | head 잠금 직렬화. 첫째 조합: 어느 순서든 OPENED **1회**(카운터 +1), 나중 것은 CONTINUED 또는 STALE(ⓨ 뒤의 ⓧ는 더 작은 revision), 최종 head rev 2·코드 A, gauge 1. 둘째 조합: ⓧ 먼저면 OPENED 1회 뒤 ⓨ RESOLVED 1회(gauge 0), ⓨ 먼저면 ⓧ STALE·전이 없음(카운터 0, gauge 0) — 각 전이가 많아야 1회 |
| T-20 | 실패 주입(기존 "each storage point" 확장): inbox INSERT·snapshot INSERT·head UPDATE 뒤 | rollback, 카운터 0, gauge 0, 재전송 시 OPENED 1회 |
| **T-20b** | **응답 유실**: rev 2(B) 커밋 직후 commit-unknown 예외 주입(또는 응답 쓰기 실패) → 수신 실패 응답 → 같은 eventId 재전송 | DB는 1회 적용, 재전송 DUPLICATE(`merchantCodeHeld true`), **gauge 1**, 목록에 그 가맹점 1행(시작 rev 2·eventId), 카운터는 0일 수 있음(유실 — gauge가 기준임을 고정) |
| T-10b | head 코드 A(rev 3), **head.revision 저장 내용 없음**(`entitlement_snapshot` 행 없음 — MINOR-B) | rev 4 코드 A 정상 | 수신 실패 응답(MASTER 재시도 대상), rollback(inbox·head 불변), `inboxRejected("STORED_CONTENT_MISSING")` 카운터 +1·ERROR 로그 1건(코드 값 없음), 재전송해도 같은 결과(자동 회복 없음 — 의도한 fail-closed, §8). **`inboxRejected`는 재전송마다 +1(2회면 +2)**, TX 재시도 없음(NIT-D). 같은 eventId가 이미 저장된 경우는 DUPLICATE가 먼저(저장 내용 읽기 전). 입력: sourceEventId NULL·값 있음 두 경우(NIT-E) |
| T-21 | G-4: rev 2 다른 businessId | INTEGRITY_CONFLICT, 새 결제 생성 Unavailable, **취소 정상**, 조회·웹훅 A, gauge 1(막힘형), rev 2 갱신 STALE·카운터 불변, rev 3(정상 A) → 막힘 해제·gauge 0 |
| T-21b | F4 재현(m-2): rev 1(A) 뒤 같은 rev 1 코드 B drift 갱신 **5회**(leaseSeq 증가·새 eventId) | ACK 5회 모두 `LEASE_EXTENDED`+`merchantCodeHeld true`, inbox `LEASE_EXTENDED_CODE_HELD` **5행**, 카운터 **+1만**, gauge 1(적용형), head revision·hash·코드 A·`entitlement_snapshot` rev 1 불변, lease는 마지막 갱신 값, 막힘 없음 → 새 결제 생성 Allowed(P-6), 웹훅·응답 A. 이어 저장 hash 그대로(A) 갱신 → `LEASE_EXTENDED`(merchantCodeHeld 없음)·RESOLVED·gauge 0·해소 로그 1회 |
| T-21c | G-3 뒤 같은 revision 코드 A 되돌림(T-09d의 DB 판) | `LEASE_EXTENDED_CODE_HELD`, gauge 1 유지, 해소 로그 없음. 이어 더 큰 revision(A) → APPLIED·RESOLVED·gauge 0 |
| T-22 | V37 migration: runtime 계정으로 새 값 INSERT 성공, 모르는 값 3819, 기존 값 유지, 문장 원문·`ALGORITHM=COPY` 고정 | §5.1 |
| T-26 | ACK 키 집합 고정: Hold 아님 `{consumer, eventId, outcome, appliedRevision}`, Hold `+ merchantCodeHeld`, DUPLICATE `+ originalOutcome` | 새 시험(기존 ACK 시험 없음 — §2.8) |
| T-27 | MASTER 호환(MASTER 시험 하나, 소스 변경 없음): `merchantCodeHeld` 포함 ACK를 `HttpEntitlementDispatcher`가 Acknowledged로 읽음 | parser 무시 확인 — Coordinator 결정(2026-11-29): master-api 시험 경로에 추가 허용(시험만, MASTER main 변경 없음) |
| T-28 | 목록 Reader·gauge(MAJOR-2·MINOR-5 — Domain 정의와 같은 식): 가맹점 ① 적용형(G-3) ② 적용형 + `VERSION_UNSUPPORTED` 막힘(T-03c) ③ 막힘형(G-4) ④ 막힘형 뒤 미지원 버전으로 사유 덮임(T-05e) ⑤ 일반 무결성 막힘(코드·소속 같음, 적용형 아님) ⑥ G-3 Hold 중 G-7b 막힘(T-09e) ⑦ ⓐ 행 없음(EVIDENCE_MISSING) ⑧ 정상 ⑨ G-6′만 받은 정상 ⑩ H ≠ null인데 head.revision 저장 내용 없음(MINOR-C) | 목록은 **이 시험이 만든 merchantId로 걸러** ①②③④⑥⑦⑩ 7행(⑤⑧⑨ 제외), 각 종류·kind가 §3.3 우선순위와 같음, ⑦·⑩은 EVIDENCE_MISSING이며 시작 revision·eventId 비움. gauge는 **시험 전 값 대비 증가분 +7**으로 단언(다른 시험·Demo 데이터와 독립). 코드 값 미포함, collation 혼합 오류 없음 **EXPLAIN 단언(MINOR-A)**: 막힘형 첫 행 조회(Application·목록 Reader)의 실행 계획에서 `inbox_event`의 `key = ix_inbox_event_aggregate`이고 `type`이 PRIMARY 전체 스캔(`ALL`/`index` on PRIMARY)이 아님, gauge의 `EXISTS` 부분도 같은 인덱스 사용 |

### 4.3 구조·관측 시험

| ID | 확인 |
|---|---|
| T-23 (ArchUnit) | `updateHead` 호출자 = `EntitlementInboxService` 하나, head `merchantCode`를 만드는 곳 = `SnapshotApplicationRule` 하나(P-10) |
| T-24 (ArchUnit) | Domain이 Spring·JPA·jOOQ에 의존하지 않음(기존 유지) |
| T-25 | 로그·지표에 코드 값 없음(시작·지속 종류 변경·해소 로그 포함) |

### 4.4 기존 시험의 기대값 갱신(정책 변경 — D-GOV-019 ③)

| 시험 | 현재 기대 | 새 기대 |
|---|---|---|
| `EntitlementContentV4Spec.kt:90-102` MC-4-4 | APPLIED, newHead 코드 `othershop01` | `APPLIED_CODE_HELD`, 코드 유지, OPENED. 같은 파일의 renewed(LEASE_EXTENDED) 기대는 Hold 아님이라 유지 |
| `EntitlementContentV4Spec.kt:104-118` MINOR-1 | APPLIED, 코드 null | `APPLIED_CODE_HELD`, 코드 유지 |
| `SchemaRolloutOrderV4Spec.kt:181-196` | ACK APPLIED, head 코드 교체, 카운터 +1·+2 | ACK APPLIED + `merchantCodeHeld`, head 코드 유지, 카운터 +1(두 번째는 KIND_CHANGED라 불변) |
| `EntitlementContentV4Spec.kt:69-78` MC-4-1/5 앞부분(같은 revision·코드만 다름) + 파일 머리 주석 `:19`("같은 revision·다른 코드는 기존 무결성 규칙대로 INTEGRITY_CONFLICT") + 시험 이름(`"MC-4-1/5: same revision with a different code → INTEGRITY_CONFLICT (head blocked), never silently applied"`) | INTEGRITY_CONFLICT, head 막힘, 코드 유지 | 시험이 **두 경우를 모두 단언**(MINOR-3): ① `incoming` 기본 lease(= head lease) → **STALE**(G-6′), head 불변·막힘 없음·전이 없음 ② 더 긴 lease → **`LEASE_EXTENDED_CODE_HELD`** + OPENED, revision·hash·내용·코드 유지, lease·sourceEventId만 갱신. 시험 이름은 '같은 revision 코드 단독 변경 → lease만 연장 + 코드 Hold, 코드는 바뀌지 않음' 뜻으로, 머리 주석 `:19`는 D-GOV-027 ③②(코드 외 필드가 다르면 INTEGRITY_CONFLICT 유지)로 고친다. 같은 시험의 v3 head → 같은 revision v4 대조(MC-4-5)는 schemaVersion이 달라 INTEGRITY_CONFLICT 유지 |
| **구현 중 발견(S-2, Coordinator 확인 대상)** — migration 이력 고정 시험: `PaymentApiContextSmokeSpec.kt:46`, `DatabaseAccountSeparationSpec.kt:451`, `CheckoutWindowCheckMigrationStrategySpec.kt:99`, S-4 전체 실행에서 추가 발견 `CheckoutWindowCheckMigrationStrategySpec.kt:114·161·245·310`(`history().size` 37 → 38)·`OldVolumeStartSpec.kt:65` — Coordinator 확인(2026-11-29) | 적용 버전 목록 … "35", "36" | … "36", "37" — §5.1 V37 추가의 기계적 결과(MERCHANT-CODE-001 V36 선례와 같은 방식, 주석 표기). 정책·업무 기대값 아님 |

완화가 아니라 사용자 정책 변경 반영이다. 시험 이름·주석에 `D-GOV-019 ③`(MC-4-1/5는 `D-GOV-027 ③②`). 코드 외 필드가 다른 같은 revision 시험(`SnapshotApplicationRuleSpec.kt:58-63`, `EntitlementInboxSpec.kt:137-153`, `EntitlementObservabilitySpec.kt:38-47` — 코드 없는 내용)은 INTEGRITY_CONFLICT 그대로이며 바꾸지 않는다. `decide` 서명 변경(`prior` 입력)에 따른 호출부 수정은 기대값 변경이 아니다.

검증은 하네스 등록 명령으로 한다(테스트 0건·skip은 실패, 보고서·revision·exit code 기록).

---

## 5. 단계(한 배치)

| 순서 | 내용 |
|---|---|
| S-1 | **시작 전 확인**(MINOR-5): Demo seed·시험 지원 코드가 `entitlement_head`를 어떤 경로로 만드는지(Inbox 수신 vs 직접 INSERT) 확인해 기록한다 — 직접 INSERT라 sourceEventId inbox 행이 없으면 그 가맹점은 EVIDENCE_MISSING Hold로 세어지므로, 결과를 Coordinator에 보고하고 seed 경로 변경 여부는 정하지 않는다. 함께 확인(MINOR-B): Demo seed와 시험 Fixture `PT/payment/application/MerchantCodeFixtures.kt:23-37`(`MerchantCodeProjection.project` — `entitlement_head`를 직접 INSERT, `entitlement_snapshot` 행·`source_event_id` 없음, `promote`도 head만 UPDATE)의 **'저장 내용 없는 코드 head'**가 이 변경 뒤 수신 거부(T-10b)·EVIDENCE_MISSING gauge에 걸리는지, 그 Fixture를 쓰는 시험(`CreatePaymentApiSpec`·`MerchantWebhookDeliveryDbSpec`)이 이후 Snapshot을 수신하는지. 시험 Fixture가 Domain Invariant를 어기는 상태를 만든다면 Invalid Fixture 의도 표기 여부를 보고한다(기대값은 바꾸지 않는다). 이어 Domain RED: T-01~T-10(G-4·G-6·G-7a·재처리 포함 — D-GOV-027), §4.4 Domain 갱신 → GREEN |
| S-2 | V37(두 값 한 번에) + T-22 |
| S-3 | Application·adapter: PriorCodeState 읽기, 전이, ACK 변환 → T-11~T-21c(T-13b·T-19b 포함), T-26, §4.4 HTTP 갱신 |
| S-4 | gauge·목록 Reader(T-28, T-20b), T-23~T-25, T-27 |
| S-5 | 문서(§3.10) |
| 게이트 | payment-api SCOPED(entitlement·웹훅·생성 응답) → 공유 FULL에서 DONE(D-PROC-007). Q-MSG-1~3은 D-GOV-027로 답을 받았으므로 질문 대기 조건은 없다. DONE은 Verifier·Reviewer 판정이며 구현자가 정하지 않는다 |

### 5.1 V37 migration과 적용 창(MINOR-3)

- 문장: `ALTER TABLE inbox_event DROP CHECK ck_inbox_event_outcome, ADD CONSTRAINT ck_inbox_event_outcome_v2 CHECK (outcome IN ('APPLIED', 'LEASE_EXTENDED', 'STALE', 'INTEGRITY_CONFLICT', 'UNSUPPORTED', 'APPLIED_CODE_HELD', 'LEASE_EXTENDED_CODE_HELD')), ALGORITHM=COPY;` — 한 ALTER 안에서 교체해 CHECK 없는 구간을 만들지 않는다(V11 `ck_incident_hold_reason_v2` 선례). CHECK 추가는 기존 행 검증 때문에 COPY만 가능하므로 **ALGORITHM을 명시**해 MySQL이 다른 방식으로 바꾸지 못하게 한다(V36 선례). 값 목록은 기존 5종 + 새 2종 = **7종 확정**(`LEASE_EXTENDED_CODE_HELD` — D-GOV-027 ③②). 두 값을 한 문장에 넣어 COPY는 한 번만 한다. 열 길이 [사실]: `inbox_event.outcome`은 `VARCHAR(24)`(PSQL/`migration/payment/V3__entitlement_projection.sql:15`)이고 `LEASE_EXTENDED_CODE_HELD`는 정확히 24자라 MODIFY가 필요 없다(T-22에서 24자 값 INSERT 성공으로 고정). 최신 migration은 V36이므로 새 파일은 V37.
- 원문 고정 시험: `SchemaRolloutOrderV4Spec.kt:123-178`처럼 문장별 ALGORITHM 원문을 읽어 고정(T-22).
- **적용 창 조건**: `inbox_event`는 lease 갱신마다 행이 쌓이는 큰 append-only 표(가맹점 수 × 갱신 주기)다. COPY 동안 DML이 막혀 **Snapshot 수신이 대기·실패 → MASTER 재시도**. 표 복사 시간이 lease 잔여(운영 수치 미결, Demo 30~60초)를 넘으면 그 동안 lease가 만료된 가맹점의 새 결제 생성이 503이 된다(R3). 따라서: ① 유지보수 창에서 적용(MERCHANT-CODE-001 L-14 방식 — 표 크기별 예상 시간 기록) ② 적용 전 행 수·크기 측정, 예상 복사 시간 < lease 잔여 하한이 아니면 창 연장 또는 lease 수치 임시 조정을 운영 결정으로 ③ migration이 새 앱 배포보다 먼저(새 값은 새 앱만 씀, 옛 앱은 확장된 CHECK와 호환). 운영 적용은 이 개발 요청 범위 밖이며 Demo 적용 창만 기록한다.

---

## 6. 대장 변경안(PAY 대장, 다음 번호 BR-PAY-132 — 현재 최대 131 확인)

| ID | 규칙 | 상태 | 출처 | 근거 | 적용 명세 | 시험 |
|---|---|---|---|---|---|---|
| BR-PAY-132 | PAYMENT는 가맹점 head에 이미 있는 가맹점 코드를 수신 Snapshot으로 바꾸거나 지우지 않는다(MASTER가 원천, PAYMENT는 기존 코드 유지) | 확정 | 사용자 | D-GOV-019 ③, D-GOV-011 ② | MCODE-SNAPSHOT-GUARD-001 §3.3 | T-01·T-02·T-11 |
| BR-PAY-133 | 웹훅·결제 생성·재생·조회 응답의 가맹점 코드는 PAYMENT가 유지한 기존 코드다 | 확정 | 사용자 | D-GOV-019 ③ | §2.3 | T-17 |
| BR-PAY-134 | 코드가 다른 Snapshot도 코드와 독립적인 권리 내용(정지·lease 포함)은 반영하며, 코드 불일치만으로 결제·취소를 막지 않는다 | 확정 | 사용자 | D-GOV-019 ③ | §3.1·§3.7 | T-17·T-18 |
| BR-PAY-135 | 코드 Hold 상태의 수락 결과는 정상 결과와 구분해 `_CODE_HELD`로 기록하고, ACK에는 기본 결과 값과 `merchantCodeHeld: true`를 싣는다 | 제안 | 적용 | D-GOV-019 ③ "정상 반영 완료로 처리 금지" + [해석] §3.6 | §3.6 | T-11·T-12·T-13·T-26 |
| BR-PAY-136 | 코드 Hold는 가맹점당 하나이며, 같은 오류의 반복 수신(lease 갱신·더 큰 revision·같은 eventId·역순)은 Hold·경보를 새로 만들지 않는다 | 확정 | 사용자 | D-GOV-019 ③ | §3.3 | T-12~T-15·T-19·T-19b·T-05b·T-21b·T-09d |
| BR-PAY-137 | 해소 뒤 같은 가맹점에 다시 코드 불일치가 오면 새 Hold로 보고 경보를 다시 낸다 | 제안 | 적용 | [해석] incident_hold occurrence 선례(V11) | §3.3 | T-16 |
| BR-PAY-138 | 가맹점 소속(businessId)이 직전 내용과 다른 Snapshot은 반영하지 않고 기존 head 막힘으로 새 결제 생성을 fail-closed 한다(취소·조회·웹훅은 기존 코드로 계속) | 확정 | 사용자 | D-GOV-027 ③①(Q-MSG-3 ①) | §3.4 | T-05·T-05b·T-21 |
| BR-PAY-139 | 같은 revision에서 저장 내용과 코드만 다른 Snapshot(같은 schemaVersion)은 검증된 기존 내용·기존 코드로 lease만 연장하고 코드 Hold·경보를 건다(`LEASE_EXTENDED_CODE_HELD`). 코드 외 필드나 schemaVersion이 다르면 지금처럼 INTEGRITY_CONFLICT로 막는다 | 확정 | 사용자 | D-GOV-027 ③②(Q-MSG-3 ②) | §3.5 | T-09·T-09b′·T-09f·T-21b·T-13b |
| BR-PAY-140 | 코드 Hold는 같은 코드의 정상 수신으로 자동 해소되며 운영자 해제·코드 수정 기능은 없다 | 확정 | 사용자 | D-GOV-027 ①(Q-MSG-1), D-GOV-019 ③ "운영자 직접 수정 불허" | §3.8 | T-04·T-07b·T-16·T-21b·T-23·T-09d·T-21c |
| BR-PAY-141 | 코드 Hold의 경보 기준은 DB에서 다시 계산한 현재 Hold 가맹점 수(gauge)다(카운터는 보조) | 제안 | 적용 | [해석] §3.9 | §3.9 | T-20b·T-28 |
| BR-PAY-142 | 같은 revision의 코드 단독 drift(G-6)는 코드가 기존 코드로 돌아왔더라도 Hold 해소 근거가 아니다 — 해소는 더 큰 revision(또는 막은 버전 재처리)의 정상 적용이나 저장 hash 그대로의 lease 갱신으로만 한다. 미지원 버전 막힘이 덮여도 코드 Hold는 해소되지 않는다 | 제안 | 적용 | [해석] §3.3 ⓑ·막힘형 '사유 무관', D-GOV-027 ①·③② | §3.3 | T-09d·T-21c·T-05e·T-03c |
| BR-PAY-143 | 같은 revision 코드 단독 변경이라도 수신 lease가 더 길지 않으면 STALE로 두고 head·Hold를 바꾸지 않는다(Hold 근거로 쓰지 않음) | 제안 | 적용 | [해석] §3.3 G-6′ — G-5 lease 비교 규칙 준용 | §3.3 | T-09a·MC-4-1/5 |

BIZ 대장: BR-BIZ-067 '적용 명세'에 "PAYMENT 하류 방어 MCODE-SNAPSHOT-GUARD-001(BR-PAY-132)" 참조만(새 BIZ 번호 없음 — 348~400 예약 구간 미사용). WH 대장: BR-WH-015 시험 열에 T-17 참조.

---

## 7. 사용자 답 반영(D-GOV-027, 2026-11-29 — 모두 권장안)

| 질문 | 답 | 반영 위치 |
|---|---|---|
| Q-MSG-1 | (a) **자동 해소** — 같은 코드의 정상 Snapshot 재수신·정합 확인으로 해소, 근거 inbox eventId 기록. 운영자 해제·코드 수정 기능 없음 | §3.3(G-2·G-5 RESOLVED, Hold 정의 ⓑ), §3.8-3·4, BR-PAY-140 확정, T-04·T-07b·T-16·T-21b |
| Q-MSG-2 | (a) **결함 정정 경로는 별도 작업 MCODE-DEFECT-CORRECTION-001**(2인 승인 + 사고 근거, append-only 정정 기록, 정정 발행 revision + 1, BR-BIZ-068 예외). 이 작업 범위 아님 — PAYMENT 방어는 독립 진행 | §3.8-2, §8 |
| Q-MSG-3 ① | (a) **businessId가 바뀐 Snapshot은 반영하지 않고 기존 head 막힘**(새 결제 생성 fail-closed, 취소·조회·웹훅은 기존 코드로 계속) | §3.3 G-4, §3.4, §3.7, BR-PAY-138 확정, T-05·T-05b·T-21 |
| Q-MSG-3 ② | (b) **같은 revision에서 코드만 다르면(저장 내용과 코드 제외 동일, 같은 schemaVersion) 검증된 기존 내용·기존 코드로 lease만 연장 + 코드 Hold·경보**(`LEASE_EXTENDED_CODE_HELD`). 다른 필드가 다르면 현행대로 막힘. 대가(코드 필드 한정 무결성 대조 약화, outcome 값 추가) 수용 | §1, §2.5, §3.2, §3.3 G-6·G-6′·G-7, §3.5, §3.6, §3.7, §5.1(V37 7종), BR-PAY-139 확정, T-09·T-09a·T-09b′·T-09d·T-21b·T-21c, §4.4 MC-4-1/5 |

아래는 질문 원문 기록이다(재질문 대상 아님).

### Q-MSG-1 — 코드 Hold 해제 방식 → 답: (a) 자동 해소

- 배경: "기존 Hold 해제 정책"의 기존 Hold는 둘이다 — 주문 단위 `incident_hold`(2인 + 재대사 MATCH), 가맹점 단위 head 막힘(정상 revision 적용으로 **자동**).
- 권장(a): **자동 해소** — MASTER 정정 뒤 같은 코드의 정상 Snapshot을 받으면 정합 검증(코드 = 기존 코드, I-1~I-4)과 함께 해소, 근거 inbox eventId 기록. 운영자 명령 없음(직접 수정 불허와 맞고 새 관리 기능이 없다).
- 대안(b): 자동 정합 확인 뒤에도 **2인 해제 명령**(요청자 ≠ 승인자, 근거 참조)이 있어야 해소. 해제 기록 표·ADMIN 화면·API가 새로 필요(P-12와 충돌). 해제 전까지 '확인 필요'로 남는다.
- 영향: §3.8, BR-PAY-140, T-16.
- 막히는 작업(rev 0.2 당시): 없음 — (a) 채택으로 BR-PAY-140 확정.

### Q-MSG-2 — MASTER 데이터 자체가 바뀐 경우의 정정 수단(키 동일성) → 답: (a) 별도 작업 MCODE-DEFECT-CORRECTION-001

- 배경: 해소는 "MASTER 정정 → 기존 코드로 재발행"이다. 조립·배포 결함이면 수정 배포로 끝난다. 그러나 MASTER 배정 이력에 승인 뒤 seq 2가 들어간 경우(F4)에는 BR-BIZ-068(같은 가맹점 되돌리기 금지)과 배정 표 append-only·seq ≤ 2 때문에 MASTER가 원래 코드로 돌아갈 정상 경로가 없다. 그러면 PAYMENT Hold가 해소되지 않는다. **그동안의 결제 영향은 경우에 따라 다르다**(rev 0.1 "결제는 계속 정상" 정정): F4가 이후 revision 증가와 함께 오면 G-3이라 결제는 정상이다. revision 증가 없이 오면(§2.5) Q-MSG-3 ② (a)일 때 **그 가맹점 새 결제 생성이 무기한 중단**되고, (b)일 때 정상이다.
- 권장(a): **결함 정정 전용 경로를 별도 작업으로 명세** — 2인 승인 + 사고 근거로 "승인 뒤 잘못 들어간 변경"을 무효 표시하고 원래 코드를 현재 코드로 되살리는 append-only 정정 기록(BR-BIZ-068의 되돌리기 금지는 정상 변경에 대한 것이고 결함 정정은 예외). 정정 발행은 revision + 1. 이 작업(PAYMENT 방어)은 그 결정과 독립으로 진행.
- 대안(b): 정정 경로를 만들지 않는다 — 그 경우 PAYMENT Hold 영구(위 결제 영향 그대로), MASTER 표시 코드와 외부 코드가 계속 다름.
- 대안(c): 그 경우에 한해 MASTER의 새 코드를 PAYMENT가 받아들이는 운영 예외(외부 코드가 바뀜 — D-GOV-011 ②·D-GOV-019 ③와 충돌).
- 영향: MASTER 코드 배정 규칙, BR-BIZ-068, 해소 절차.
- 막히는 작업: 이 명세 구현은 막지 않는다. MASTER 정정 작업(신규)만 답 대기.

### Q-MSG-3 — 정합성이 의심되는 Snapshot의 처리(전체 보류와 P-6의 경계) → 답: ① (a) 기존 head 막힘, ② (b) lease만 연장 + 코드 Hold

두 부분을 함께 답해 주세요.

**① 가맹점 소속(businessId)이 바뀐 Snapshot**
- 권장(a): 반영하지 않고 기존 head 막힘(그 가맹점 새 결제 생성 즉시 fail-closed, 취소·조회·웹훅은 기존 코드로 계속). 코드가 아니라 소속이 흔들린 것이라 P-6 대상이 아니라고 본다(§3.4, BR-PAY-138).
- 대안(b): 코드만 고정하고 나머지는 반영(G-3과 같게) — 소속이 바뀐 권리도 반영된다.

**② 같은 revision에서 코드만 바뀐 Snapshot(F4 — revision 증가 없이 MASTER 코드가 바뀜, §2.5)**
- 현행 확정 규칙: 같은 revision·다른 hash → INTEGRITY_CONFLICT 막힘 → 이후 같은 revision 갱신은 STALE·lease 미연장 → **새 결제 생성 장기 차단**. P-6과 충돌한다.
- 대안(a): 현행 fail-closed 유지 + 막힘형 코드 Hold·경보. **P-6의 예외로 명시**("revision 증가 누락을 동반한 코드 변경은 무결성 결함"). Q-MSG-2 정정 경로가 없으면 중단이 무기한일 수 있다.
- **권장(b)**: PAYMENT가 "코드만 다름"을 판정할 수 있으면(저장 내용과 코드 제외 동일, 같은 schemaVersion — §3.5) 검증된 기존 내용·기존 코드로 **lease만 연장** + 적용형 코드 Hold·경보(`LEASE_EXTENDED_CODE_HELD`). 대가: 확정 규칙의 무결성 대조를 코드 필드에 한해 약화(저장 hash와 다른 내용의 lease 수락), 그 revision 원문은 inbox에만 남음, MASTER drift 지표는 첫 1회뿐이라 이후 탐지는 PAYMENT Hold에 의존, outcome 값 하나 추가. 다른 필드가 다르면 지금처럼 막는다.
- 영향: §3.3 G-4·G-6, §3.5, BR-PAY-138·139, V37 값 목록, T-05·T-09·T-21·T-21b.
- 막히는 작업(rev 0.2 당시): G-4(I-4)와 G-6 분기, V37 최종 값 목록 — D-GOV-027로 모두 풀렸다.

---

## 8. 하지 않은 것

- (rev 0.3a까지) 소스·시험·migration·대장(`docs/rules/*`)·`docs/DECISIONS.md`·`harness/*`·다른 명세를 수정하지 않았다. 커밋하지 않았다. 이 문서만 고쳤다.
- 시험·게이트를 실행하지 않았다. §2의 사실은 코드·시험 본문을 읽어 확인한 것이다(실행 검증 아님). V37 COPY 소요 시간은 측정하지 않았다.
- MASTER의 `merchantCodeHeld` 저장·표시(ack 표 열·효력 확인 질의·화면)는 후속 작업으로 남겼다(§3.6). T-27은 master-api 시험 경로에 시험만 추가한다(Coordinator 결정, MASTER main 변경 없음).
- MASTER 배정 이력 결함 정정 경로는 MCODE-DEFECT-CORRECTION-001(D-GOV-027 ②)로 분리했다 — 이 작업에서 명세·구현하지 않는다.
- MID 소속 위반(I-3)의 현행 처리(`check` 실패 → 수신 실패 → MASTER 반복 재시도)는 바꾸지 않았다.
- MASTER 쪽 원인 탐지(GOV-MCODE-001 C-02 — 사후 대사 질의 운영 연결), MASTER 정정 경로(Q-MSG-2)는 범위 밖이다.
- 운영 홈 KPI '확인 필요'(D-GOV-019 ②)에 코드 Hold를 넣을지, Hold 목록의 운영 화면은 판단·설계하지 않았다.
- `questions.json`에 Q-MSG-1~3을 등록하지 않았다(Coordinator 몫).
- **코드 없는 head(G-1, H = null)의 businessId 변경**은 이 작업 범위 밖이며 현행대로 적용한다(MINOR-7). I-4는 코드 Hold의 정합 조건으로만 도입했다. 코드 없는 head까지 소속 변경을 막을지는 범위 확대라 정하지 않았다 — Coordinator의 후속 질문 후보.
- Demo seed의 head 생성 경로는 S-1 시작 때 확인만 하고, 경로 변경은 정하지 않는다(§5 S-1).
- **의도한 fail-closed 선택(MINOR-B)**: 코드가 있는 head(H ≠ null)인데 head.revision 저장 내용이 없으면, 지금은 더 큰 revision의 APPLIED로 저장 내용을 읽지 않고 스스로 회복되지만 이 변경 뒤에는 수신을 거부해 **자동 회복 경로가 없어진다**. I-4(소속)·G-6(코드 단독) 판정 근거가 없는 상태에서 새 내용을 받아들이지 않기 위한 선택이며, 그 head는 판정에서도 이미 불변식 위반(`EntitlementEvaluator.kt:70`)이라 새 결제 생성이 되지 않는다(취소·조회·웹훅은 head 코드만 읽어 영향 없음). 탐지는 `inboxRejected("STORED_CONTENT_MISSING")`·ERROR 로그(T-10b), 회복 수단(데이터 보정)은 이 작업 범위 밖 — 정상 경로(Inbox 적용)에서는 head와 저장 내용이 같은 TX로 쓰여 생기지 않는 상태다.

---

## 9. rev 0.2 리뷰 대응표

| 지적 | 반영 위치 |
|---|---|
| MAJOR-1 같은 revision 코드 단독 변경(F4) | §2.5(사실), §3.3 G-6, §3.5(식별·선택지), Q-MSG-3 ②, Q-MSG-2 전제 정정, T-09·T-09b·T-09c·T-21b, BR-PAY-139 |
| MAJOR-2 ACK `merchantCodeHeld` | §2.8(parser·Golden·ACK 시험 사실), §3.6, T-11~T-13·T-26·T-27, BR-PAY-135 |
| MAJOR-3 gauge 필수·목록 Reader·응답 유실 | §2.1(커밋 뒤 지표 유실 사실), §3.9, T-20b·T-28, BR-PAY-141 |
| MINOR-1 직전 내용 읽기 단순화·G-2/I-4 통일 | §3.2(H ≠ null이면 항상), §3.3 G-2·G-4, §3.4 I-4 |
| MINOR-2 G-4 전이 포함·중복 경보 시험 | §3.3 Hold 정의(막힘형)·전이 계산, T-05b~T-05d |
| MINOR-3 V37 COPY·적용 창·원문 시험 | §5.1, T-22 |
| MINOR-4 재발생 = 새 Hold를 제안 행으로 | BR-PAY-136(확정)·BR-PAY-137(제안) 분리 |
| MINOR-5 머리말 작업 트리 | 머리말 기준 revision 항목 |
| MINOR-6 JSON collation·gauge 비용 | §3.9 |
| NIT REPLACED↔REMOVED INFO | §3.3 G-3 KIND_CHANGED, T-03b |
| incident_hold 미사용 근거 D-GOV-001 ④ | §2.6, §3.7 |


## 10. 재리뷰 메모 (rev 0.2 APPROVED, 2026-11-29)

- m-1·m-2(G-5 전이·Q-MSG-3 (b) 반복 갱신 시험)는 Q-MSG-3 답 뒤 rev 0.3에서 반영 — (b) 채택 시 G-5 전이 열 '적용 뒤 기준 재계산(RESOLVED 가능)', T-21b 확장(drift 갱신 5회 → LEASE_EXTENDED_CODE_HELD 5행, 카운터 +1만).
- 참고: 막힘형 Hold의 막은 이벤트 조회는 비용이 보이면 첫 INTEGRITY_CONFLICT 행만(ORDER BY id LIMIT 1).

## 11. rev 0.3 대응표

| 항목 | 반영 위치 |
|---|---|
| D-GOV-027 ①(Q-MSG-1 자동 해소) | §3.8-4, §7, BR-PAY-140 확정 |
| D-GOV-027 ②(Q-MSG-2 별도 작업) | §3.8-2, §7, §8 |
| D-GOV-027 ③①(businessId 변경 fail-closed) | §3.3 G-4, §3.4, §3.7, BR-PAY-138 확정 |
| D-GOV-027 ③②(같은 revision 코드 단독 → lease 연장 + Hold) | §1, §2.5, §3.2(outcome·PriorCodeState 전체 내용), §3.3 G-6·G-6′·G-7, §3.5(채택·판정 순서), §3.6, §3.7, §5·§5.1(V37 7종·열 길이 24 확인), BR-PAY-139 문구 확정, T-09·T-09a·T-09b′·T-09d·T-21c, §4.4 MC-4-1/5 추가 |
| m-1 G-5 전이 '적용 뒤 기준 재계산(RESOLVED 가능)' | §3.3 G-5·G-6 전이 열, §3.8-3, T-07b |
| m-2 T-21b 확장 | T-21b(drift 갱신 5회 → `LEASE_EXTENDED_CODE_HELD` 5행, 카운터 +1만, 이어 원래 hash로 해소) |
| 새 [해석] — 적용형 Hold 정의 ⓑ(저장 내용 코드 ≠ H도 Hold) | §3.3 Hold 정의. 이유: ⓐ만 쓰면 G-3 뒤 같은 revision 코드 되돌림 drift(G-6)가 Hold를 해소해 D-GOV-027 ①의 '정상 Snapshot' 조건·③②의 'G-6은 언제나 Hold'와 어긋난다. 리뷰 확인 대상 |
| 새 [해석] — G-6′(코드 단독이지만 lease가 길지 않음 → STALE) | §3.3, T-09a. G-5의 lease 비교 규칙을 그대로 적용 |

## 12. rev 0.3a 대응표(rev 0.3 독립 리뷰 CHANGES_REQUESTED)

| 지적 | 반영 위치 |
|---|---|
| MAJOR-1 G-7 → G-7a(코드·소속 무결성 막힘 = 막힘형, OPENED만 카운터 +1)·G-7b | §3.3 표·막힘형 조건 '(G-4·G-7a)', T-09b′(G-7a)·T-09e(G-7b) |
| MAJOR-2 막힌 head·재처리 경로 | §3.3 N 정의(`reprocessesBlockedVersion` 포함, I-4는 head.revision 저장 내용), Hold = ⓐ/ⓑ(막힘 무관) OR 막힘형, §3.2 PriorCodeState·Application 읽기, §3.9 gauge 같은 식, T-03c·T-03d·T-03e·T-09e·T-28 |
| MAJOR-2 추가 발견 — 막힘형 Hold가 미지원 버전 막힘으로 덮이면 정상 Snapshot 없이 RESOLVED | 막힘형 조건을 '막힘(사유 무관) + sourceEventId 행 뒤의 코드·소속 막힘 행'으로 정의(§3.3), T-05e, BR-PAY-142 |
| MINOR-1 BR-PAY-140과 ⓑ 해석 분리·시험 열 | BR-PAY-142 제안 행 신설, BR-PAY-140 시험 열 T-09d·T-21c, BR-PAY-136 시험 열 T-21b·T-09d |
| MINOR-2 G-6′ 확정 문구에서 분리 | BR-PAY-139에서 lease 조건 삭제, BR-PAY-143 제안 행, §3.9 'Hold 근거로 쓰지 않음', T-09a Hold 중 유지 |
| MINOR-3 MC-4-1/5 두 경우 단언·머리 주석·이름 | §4.4 MC-4-1/5 행 |
| MINOR-4 G-6 단락 평가·copy 예외 → G-7 | §3.5 판정 순서, T-09f |
| MINOR-5 증거 없음 EVIDENCE_MISSING fail-safe·T-28 격리·Demo seed 확인 | §3.2, §3.3 ⓐ·kind, §3.9, T-10·T-28, §5 S-1, §8 |
| MINOR-6 kind 우선순위 | §3.3 '종류·kind' [구현 관례] |
| MINOR-7 코드 없는 head 소속 변경 범위 밖 | §8 |
| NIT-1 G-7 H ≠ null·G-5 STALE | §3.3 G-7b |
| NIT-2 outcome 카운터 label 2종·대시보드 주의 | §3.10 |
| 시험 추가 — G-6 DUPLICATE ACK, G-6 drift와 더 큰 revision 경쟁 | T-13b, T-19b |

## 13. rev 0.3b 대응표(rev 0.3a 재리뷰 CHANGES_REQUESTED)

| 지적 | 반영 위치 |
|---|---|
| MAJOR-A T-10 ① 기대값(G-5가 sourceEventId를 바꿔 Hold 해소) | T-10 ① `LEASE_EXTENDED` + RESOLVED, 대조 T-10′(저장 코드 ≠ H → ⓑ로 Hold 유지 `LEASE_EXTENDED_CODE_HELD`) |
| MINOR-A 막힘형 증거 조회 실행 계획 | §3.2(첫 행 조회 모양 + `FORCE INDEX`), §3.9 비용(gauge는 `EXISTS`, 운영 메모), T-28 EXPLAIN 단언 |
| MINOR-B '새 규칙 아님' 삭제·회복 경로 상실 명시 | §3.2 PriorCodeState(동작 변화·탐지), §8(의도한 fail-closed), T-10b(§4.2, `STORED_CONTENT_MISSING`), §5 S-1(Demo seed·`MerchantCodeFixtures.kt:23-37` 확인) |
| NIT-A inbox id 순서 전제 | §3.3 막힘형 조건(`EntitlementInboxService.kt:96,106`) |
| NIT-B catch 범위 | §3.5 판정 순서(`SnapshotContractViolation`만, `SnapshotSchema.kt:30`) |

## 14. rev 0.3c 대응표(구현 착수 전 Coordinator 지시)

| 항목 | 반영 위치 |
|---|---|
| MINOR-C 저장 내용 없는 코드 head = EVIDENCE_MISSING(gauge) | §3.9 gauge, T-28 ⑩ |
| NIT-C 정렬 근거 | §3.2 Application 행 |
| NIT-D 읽기 위치·재시도 제외·반복 카운트·로그 양 | §3.2 PriorCodeState 행, T-10b |
| NIT-E sourceEventId NULL / 행 없음 | T-10·T-10′·T-10b |

## 15. S-4 구현 보고 뒤 Coordinator 결정(2026-11-29, 가역 — 구현 관례)

| 항목 | 결정 |
|---|---|
| migration 이력 고정 시험 추가 5곳 | 승인 — V37 추가의 기계적 결과(V36 선례), §4.4 '구현 중 발견' 행에 기록. 정책·업무 기대값 아님 |
| inbox 원문 JSON 경로 | 명세 오기 정정: 봉투 원문은 `$.payload.merchantCode`·`$.payload.businessId`(`InboxCodeEvidenceSql.kt:5-10`). §3.3·§3.9 문장 수정 |
| ACK 계약 문서 위치 | MASTER-SNAPSHOT-001의 ACK 모양은 §3.4-2에 있으므로 그곳에 선택 필드·'모르는 필드 무시'를 적음(§3.6·§3.10의 '§4'는 오기) |
| T-17 범위 | `MerchantCodePort` 수준 단언으로 충족한다. 근거: 생성 응답·재생·GET·웹훅은 모두 이 Port로만 코드를 읽고(§2.3), 그 경로 자체는 기존 `CreatePaymentApiSpec`·`MerchantWebhookDeliveryDbSpec`이 head 코드 = 응답/저장 바이트로 고정한다. 이번 변경은 head 코드를 바꾸지 않는 것이므로 Port 단언이 변경 지점을 덮는다. 리뷰에서 전 경로 시나리오를 요구하면 추가 |
| T-18 revision | 기존 시험 흐름상 rev 3(코드 B + MID 정지)로 확인 — 의미 동일 |
| `MerchantCodeFixtures.project` | Invalid Fixture 표기 추가(저장 내용·sourceEventId 없는 채워진 head — `EntitlementEvaluator.kt:70` 불변식 위반, Inbox 수신 시 T-10b 거부). 기대값 변경 없음 |

### 15.1 S-4 독립 리뷰(CHANGES_REQUESTED, MAJOR 0) 대응

| 지적 | 처리 |
|---|---|
| MINOR-1 T-20·T-19·T-19b gauge 단언 | 시험 추가 |
| MINOR-2 T-21 취소 정상 | 취소 Application 서비스가 권리 판정·head 공유 잠금에 의존하지 않는 ArchUnit 규칙 + 가능하면 DB 취소 단언 |
| MINOR-3 DB 판 T-03c·T-05e 카운터 불변, T-11 inbox outcome 직접 단언 | 시험 추가 |
| NIT-2 T-09f ③ 도달 불가 근거 file:line | 시험 주석 확인 |
| NIT-5 root 상태 조작 Invalid 의도 표기 | 시험 주석 |
| NIT-1 근거 행 없는 head의 G-4·G-7a에서 그 TX INFO 로그 kind(BLOCKED/IDENTITY)와 DB 파생 kind(EVIDENCE_MISSING) 1회 차이 | **하지 않음** — Hold 여부·개수·경보는 같고 INFO 로그 1건만 다름. 후속 후보 |
| NIT-3 head hash·저장 hash 어긋남 등 불변식 위반이 지표 없이 5xx(기존 I-3 `check`와 같은 유형) | **하지 않음** — 범위 밖, 후속 탐지 후보 |
| NIT-4 jOOQ plain SQL(JSON 함수·COLLATE) | **수용** — bind 파라미터, T-28이 실행으로 고정 |
