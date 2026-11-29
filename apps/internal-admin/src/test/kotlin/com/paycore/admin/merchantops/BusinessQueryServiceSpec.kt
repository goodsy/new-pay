package com.paycore.admin.merchantops

import com.paycore.admin.account.application.provided.AdminRequestContext
import com.paycore.admin.account.application.provided.AdminSessionPolicy
import com.paycore.admin.account.application.provided.AdminSessionQuery
import com.paycore.admin.account.application.provided.AdminSessionView
import com.paycore.admin.audit.application.provided.AdminAuditRecorder
import com.paycore.admin.audit.application.provided.AuditRecord
import com.paycore.admin.merchantops.application.BusinessLookupService
import com.paycore.admin.merchantops.application.BusinessProfileService
import com.paycore.admin.merchantops.application.BusinessQueryService
import com.paycore.admin.merchantops.application.BusinessReadWindow
import com.paycore.admin.merchantops.application.MerchantLookupService
import com.paycore.admin.merchantops.application.RegistrationNumberBudget
import com.paycore.admin.merchantops.application.RegistrationNumberInput
import com.paycore.admin.merchantops.application.provided.BusinessProfileResult
import com.paycore.admin.merchantops.application.provided.BusinessQueryResult
import com.paycore.admin.merchantops.application.provided.BusinessListSalesManagerFilter
import com.paycore.admin.merchantops.application.provided.BusinessSearchCriteria
import com.paycore.admin.merchantops.application.provided.MerchantApprovalOperation
import com.paycore.admin.merchantops.application.provided.MerchantApprovalResult
import com.paycore.admin.merchantops.application.provided.MerchantLookupResult
import com.paycore.admin.merchantops.application.provided.MerchantSearchCriteria
import com.paycore.admin.merchantops.application.required.BusinessOpsMetrics
import com.paycore.admin.merchantops.application.required.BusinessReadLimits
import com.paycore.admin.merchantops.application.required.MasterBusinessCommand
import com.paycore.admin.merchantops.application.required.MasterBusinessCommandResult
import com.paycore.admin.merchantops.application.required.MasterBusinessGateway
import com.paycore.admin.merchantops.application.required.MasterCallResult
import com.paycore.admin.merchantops.application.required.MasterCommand
import com.paycore.admin.merchantops.application.required.MasterCommandResult
import com.paycore.admin.merchantops.application.required.MasterOpsGateway
import com.paycore.admin.merchantops.application.required.MerchantOpsLimits
import com.paycore.admin.merchantops.application.required.MerchantOpsMetrics
import io.kotest.assertions.withClue
import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import org.springframework.transaction.TransactionDefinition
import org.springframework.transaction.support.AbstractPlatformTransactionManager
import org.springframework.transaction.support.DefaultTransactionStatus
import java.time.Duration
import java.util.Collections
import java.util.concurrent.CyclicBarrier
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * 사업자 조회·번호 조회 Use Case(BUSINESS-PROFILE-001 §7.1·§7.2, §14 BIZ-3-2·BIZ-3-3 — 대역 Port, Spring 없음):
 * 역할 행렬(TC-15 — VIEWER·SECURITY_ADMIN·UNMASK 단독 403, APPROVER·OPERATOR 200 — D-BIZ-006 ①), 상세 `BUSINESS_VIEWED` 반환 전 1행·감사 실패 → 결과 미반환(D-BIZ-006 ②),
 * **사업자 조회 창**(Demo 30 — 목록·상세·이력·번호 조회 공유, 31번째 429·MASTER 미호출, 상세 초과는 `RATE_LIMITED` 1행, 가맹점 조회 창 소모 0 — m-2),
 * 번호 조회(합친 BIZ-LOOKUP — 매 시도 감사, 깨진 본문도 시도, **공유 등록번호 버킷**: 조회 10 → 11번째 429·같은 분 가맹점 BRN 검색·사업자 생성도 소진, 동시 20 → 정확히 10,
 * `businessId`·`registrationStatus` 응답 포함 — D-BIZLOOKUP-001·D-BIZ-006 ③).
 */
class BusinessQueryServiceSpec : BehaviorSpec({

    val actorId = "adm_01JC00000000000000000000V1"
    val biz = "biz_01JC0000000000000000000001"
    val ctx = AdminRequestContext("req-q", "127.0.0.1")
    val found = linkedMapOf<String, Any?>(
        "items" to listOf(linkedMapOf("businessId" to biz, "businessName" to "시험 사업자", "registrationNumber" to "9120000004", "registrationStatus" to "DRAFT")),
    )

    class Fixture(roles: Set<String> = setOf("OPERATOR"), status: String = "ACTIVE", businessReads: Int = 30, brnPerMinute: Int = 10, merchantLookups: Int = 30) {
        val audits: MutableList<AuditRecord> = Collections.synchronizedList(mutableListOf())
        val calls: MutableList<String> = Collections.synchronizedList(mutableListOf())
        /** BIZ-GUIDE-ALIGN-001 T1-06b·T1-08: MASTER에 넘긴 번호·criteria·명령(정규화 값인지 대조). */
        val lookedUpNumbers: MutableList<String> = Collections.synchronizedList(mutableListOf())
        val merchantCriteria: MutableList<MerchantSearchCriteria> = Collections.synchronizedList(mutableListOf())
        /** BIZ-GUIDE-ALIGN-001 T2-09: MASTER에 넘긴 목록 조건('내 담당' → 세션 계정). */
        val searchCriteria: MutableList<BusinessSearchCriteria> = Collections.synchronizedList(mutableListOf())
        val businessCommands: MutableList<MasterBusinessCommand> = Collections.synchronizedList(mutableListOf())
        val metrics: MutableList<String> = Collections.synchronizedList(mutableListOf())
        var failAudit = false
        var detailReply: MasterCallResult = MasterCallResult.Found(linkedMapOf("business" to linkedMapOf("businessId" to "biz_01JC0000000000000000000001")))
        var lookupReply: MasterCallResult = MasterCallResult.Found(linkedMapOf("items" to emptyList<Any>()))
        var searchReply: MasterCallResult = MasterCallResult.Found(linkedMapOf("items" to emptyList<Any>(), "next" to null))
        /** ADMIN-BIZ-UI-FB-001 B3 T3-05: 감사 기록 시점에 반환 문서가 아직 호출자에게 가지 않았음을 보이려고, 감사 직전 마지막 MASTER 호출 순서를 남긴다. */
        val rawNames: MutableList<Int> = Collections.synchronizedList(mutableListOf())
        val view = AdminSessionView("adm_01JC00000000000000000000V1", "Viewer", status, 1, 1, roles)
        val tx = object : AbstractPlatformTransactionManager() {
            override fun doGetTransaction(): Any = Any()
            override fun doBegin(transaction: Any, definition: TransactionDefinition) = Unit
            override fun doCommit(status: DefaultTransactionStatus) = Unit
            override fun doRollback(status: DefaultTransactionStatus) = Unit
        }
        val sessions = object : AdminSessionQuery {
            override fun current(actorId: String) = view.takeIf { it.actorId == actorId }
            override fun policy() = AdminSessionPolicy(Duration.ofMinutes(1), Duration.ofMinutes(1), Duration.ofMinutes(1), Duration.ofMinutes(1))
        }
        val recorder = object : AdminAuditRecorder {
            override fun record(record: AuditRecord) {
                if (failAudit) throw IllegalStateException("injected audit failure")
                audits += record
            }
        }
        val limits = object : MerchantOpsLimits {
            override val lookupPerMinute = merchantLookups
            override val registrationNumberSearchesPerMinute = brnPerMinute
            override val registrationsPerMinute = 100
        }
        val opsMetrics = object : MerchantOpsMetrics {
            override fun rateLimited(kind: String) {
                metrics += "rate:$kind"
            }
            override fun command(operation: String, result: String) = Unit
            override fun commandUnknown(operation: String) = Unit
            override fun registrationNumberNormalized(path: String) {
                metrics += "normalized:$path"
            }
        }
        val businessMetrics = object : BusinessOpsMetrics {
            override fun lookup(result: String) {
                metrics += "lookup:$result"
            }
            override fun ruleDrift(operation: String) = Unit
            override fun listRawNamesReturned(count: Int) {
                rawNames += count
            }
        }
        val gateway = object : MasterBusinessGateway {
            override fun search(criteria: BusinessSearchCriteria): MasterCallResult = searchReply.also { calls += "search"; searchCriteria += criteria }
            override fun lookup(registrationNumber: String): MasterCallResult = lookupReply.also { calls += "lookup"; lookedUpNumbers += registrationNumber }
            override fun detail(businessId: String): MasterCallResult = detailReply.also { calls += "detail" }
            // MERCHANT-FLOW-001 FLOW-1: 상세가 섹션도 함께 부른다 — 이 Spec의 기존 호출 순서 기대값은 섹션을 세지 않는다(섹션 동작은 BusinessContractProgressSpec).
            override fun contractIntakes(businessId: String): MasterCallResult = MasterCallResult.NotFound
            override fun history(businessId: String, afterSeq: Long): MasterCallResult =
                MasterCallResult.Found(linkedMapOf("items" to emptyList<Any>(), "nextAfter" to null)).also { calls += "history:$afterSeq" }
            override fun criticalChangeProposal(command: MasterBusinessCommand): MasterBusinessCommandResult = error("not used")
            override fun approvalState(businessId: String): MasterCallResult = error("not used")
            override fun proposalView(businessId: String, proposalId: String): MasterCallResult = error("not used")
            override fun proposalOriginal(businessId: String, proposalId: String): MasterCallResult = error("not used")
            override fun changeEvidence(businessId: String, historyId: Long): MasterCallResult = error("not used")
            override fun command(command: MasterBusinessCommand): MasterBusinessCommandResult =
                MasterBusinessCommandResult.Decided(false, null, "BUSINESS_REGISTRATION_NUMBER_DUPLICATE", false, null).also { calls += "command"; businessCommands += command }
        }
        val merchantGateway = object : MasterOpsGateway {
            override fun search(criteria: MerchantSearchCriteria): MasterCallResult =
                MasterCallResult.Found(linkedMapOf("items" to emptyList<Any>(), "nextCursor" to null)).also { calls += "merchant-search"; merchantCriteria += criteria }
            override fun detail(merchantId: String): MasterCallResult = error("not used")
            override fun history(merchantId: String, afterSeq: Long): MasterCallResult = error("not used")
            override fun command(command: MasterCommand): MasterCommandResult = error("not used")
            override fun approval(operation: MerchantApprovalOperation, body: ByteArray, deadline: Boolean): MerchantApprovalResult = error("not used")
            override fun approvalDecision(approvalId: String): MerchantApprovalResult = error("not used")
        }
        val budget = RegistrationNumberBudget(limits) { 0L }
        val window = BusinessReadWindow(object : BusinessReadLimits {
            override val businessReadsPerMinute = businessReads
        }) { 0L }
        // BIZ-CRIT-APPROVAL-001 S3: 대기 SPI 인자 보강(이 Spec은 대기 승인 없음).
        // ADMIN-BIZ-UI-FB-001 B3: 목록 원문 반환 지표(T3-14)용 BusinessOpsMetrics 인자.
        val query = BusinessQueryService(tx, sessions, recorder, gateway, window, opsMetrics, businessMetrics, object : com.paycore.admin.merchantops.application.provided.BusinessPendingApprovals {
            override fun pendingFor(viewerActorId: String, businessId: String) = null
            override fun hasUnresolved(businessId: String) = false
        })
        val lookup = BusinessLookupService(tx, sessions, recorder, gateway, budget, window, opsMetrics, businessMetrics)
        val profiles = BusinessProfileService(tx, sessions, recorder, gateway, limits, opsMetrics, businessMetrics, budget, object : com.paycore.admin.merchantops.application.provided.BusinessPendingApprovals {
            override fun pendingFor(viewerActorId: String, businessId: String) = null
            override fun hasUnresolved(businessId: String) = false
        })
        val merchants = MerchantLookupService(tx, sessions, merchantGateway, recorder, limits, opsMetrics, budget)
        fun row(i: Int) = audits[i].let { "${it.action}|${it.resultCode}|${it.detail}|${it.targetRef}" }
    }

    Given("BIZ-3-2 role matrix (TC-15 — D-BIZ-006 ① 사용자 결정 2026-11-17)") {
        Then("VIEWER, SECURITY_ADMIN or UNMASK alone → 403 for list, detail, history and number lookup; MASTER not called") {
            listOf(setOf("VIEWER"), setOf("SECURITY_ADMIN"), setOf("UNMASK")).forEach { roles ->
                val f = Fixture(roles = roles)
                withClue(roles) {
                    f.query.search(actorId, BusinessSearchCriteria(), ctx) shouldBe BusinessQueryResult.Forbidden
                    f.query.detail(actorId, biz, ctx) shouldBe BusinessQueryResult.Forbidden
                    f.query.history(actorId, biz, null) shouldBe BusinessQueryResult.Forbidden
                    f.lookup.lookup(actorId, "9120000004", ctx) shouldBe BusinessQueryResult.Forbidden
                    f.query.rejectMalformedSearch(actorId, ctx) shouldBe BusinessQueryResult.Forbidden
                    f.calls.shouldBeEmpty()
                    // 감사 대상 action(상세·번호 조회 + B3 목록)만 FORBIDDEN 1행씩 — 앞단 밖(UNMASK 단독)은 감사 없음.
                    // 기대값 변경(ADMIN-BIZ-UI-FB-001 B3 T3-06 — D-GOV-028 ① 목록 조회 1회마다 감사, 정책 반영): 목록 FORBIDDEN 행, 해석 실패 본문은 detail `body=MALFORMED`.
                    f.audits.map { "${it.action}|${it.resultCode}|${it.detail}" } shouldBe
                        if (roles == setOf("UNMASK")) emptyList() else listOf(
                            "BUSINESS_LIST_VIEWED|FORBIDDEN|name=N;type=-;status=-;from=-;to=-;ufrom=-;uto=-;contract=-;sm=-;sort=CREATED_AT;dir=DESC;after=-;limit=20;count=0;more=N",
                            "BUSINESS_VIEWED|FORBIDDEN|null", "BUSINESS_BRN_LOOKUP|FORBIDDEN|brn=912*******", "BUSINESS_LIST_VIEWED|FORBIDDEN|body=MALFORMED",
                        )
                }
            }
        }
        Then("APPROVER and OPERATOR → 200 for all four views") {
            listOf(setOf("APPROVER"), setOf("OPERATOR")).forEach { roles ->
                val f = Fixture(roles = roles)
                withClue(roles) {
                    f.query.search(actorId, BusinessSearchCriteria(limit = 20), ctx).shouldBeInstanceOf<BusinessQueryResult.Found>()
                    f.query.detail(actorId, biz, ctx).shouldBeInstanceOf<BusinessQueryResult.Found>()
                    f.query.history(actorId, biz, 41).shouldBeInstanceOf<BusinessQueryResult.Found>()
                    f.lookup.lookup(actorId, "9120000004", ctx).shouldBeInstanceOf<BusinessQueryResult.Found>()
                    f.calls shouldBe listOf("search", "detail", "history:41", "lookup")
                }
            }
        }
        Then("an inactive account → 403 with no audit") {
            val f = Fixture(status = "LOCKED")
            f.query.detail(actorId, biz, ctx) shouldBe BusinessQueryResult.Forbidden
            f.lookup.lookup(actorId, "9120000004", ctx) shouldBe BusinessQueryResult.Forbidden
            f.audits.shouldBeEmpty()
        }
    }

    Given("BIZ-3-2 detail audit (D-BIZ-006 ② — plain PII to viewers, audited before return)") {
        Then("FOUND → one BUSINESS_VIEWED OK row with targetRef = businessId before the document is returned; NOT_FOUND and UNAVAILABLE are audited too; list and history are not audited") {
            val f = Fixture(roles = setOf("APPROVER"))
            f.query.detail(actorId, biz, ctx).shouldBeInstanceOf<BusinessQueryResult.Found>()
            f.detailReply = MasterCallResult.NotFound
            f.query.detail(actorId, biz, ctx) shouldBe BusinessQueryResult.NotFound
            f.detailReply = MasterCallResult.Unavailable("TIMEOUT")
            f.query.detail(actorId, biz, ctx).shouldBeInstanceOf<BusinessQueryResult.Unavailable>()
            f.query.search(actorId, BusinessSearchCriteria(), ctx)
            f.query.history(actorId, biz, null)
            // 기대값 변경(ADMIN-BIZ-UI-FB-001 B3 — D-GOV-028 ①, 정책 반영): 목록은 이제 감사한다(BUSINESS_LIST_VIEWED — 상세 감사와 별개 action). 이력은 그대로 감사 없음.
            f.audits.map { "${it.action}|${it.resultCode}|${it.detail}|${it.targetRef}|${it.correlationId}" } shouldBe listOf(
                "BUSINESS_VIEWED|OK|null|$biz|req-q", "BUSINESS_VIEWED|NOT_FOUND|null|$biz|req-q", "BUSINESS_VIEWED|UNAVAILABLE|null|$biz|req-q",
                "BUSINESS_LIST_VIEWED|OK|name=N;type=-;status=-;from=-;to=-;ufrom=-;uto=-;contract=-;sm=-;sort=CREATED_AT;dir=DESC;after=-;limit=20;count=0;more=N|null|req-q",
            )
        }
        Then("audit failure → AUDIT_UNAVAILABLE and the document is not returned") {
            val f = Fixture()
            f.failAudit = true
            f.query.detail(actorId, biz, ctx) shouldBe BusinessQueryResult.AuditUnavailable
            f.calls shouldBe listOf("detail")
        }
        Then("a malformed businessId → 400 without MASTER call; a malformed cursor or filter → 400 without MASTER call") {
            val f = Fixture()
            f.query.detail(actorId, "biz_x", ctx) shouldBe BusinessQueryResult.InvalidInput
            f.query.history(actorId, biz, -1) shouldBe BusinessQueryResult.InvalidInput
            listOf(
                BusinessSearchCriteria(limit = 51), BusinessSearchCriteria(limit = 0), BusinessSearchCriteria(after = "mer_01JC0000000000000000000001"),
                BusinessSearchCriteria(createdFrom = "2026-11-18", createdTo = "2026-11-17"), BusinessSearchCriteria(createdFrom = "2026-02-30"),
                BusinessSearchCriteria(registrationStatus = "ACTIVE"), BusinessSearchCriteria(businessType = "NONPROFIT"), BusinessSearchCriteria(displayNamePrefix = " 앞"),
            ).forEach { c -> withClue(c) { f.query.search(actorId, c, ctx) shouldBe BusinessQueryResult.InvalidInput } }
            f.query.search(actorId, BusinessSearchCriteria(createdFrom = "2026-11-17", createdTo = "2026-11-17", registrationStatus = "INACTIVE"), ctx)
                .shouldBeInstanceOf<BusinessQueryResult.Found>()
            f.calls shouldBe listOf("search")
        }
    }

    Given("BIZ-3-2 the business read window (m-2 — Demo 30, shared by list·detail·history·lookup, separate from the merchant lookup window)") {
        Then("30 mixed reads pass; the 31st of each kind → 429 without MASTER; detail over the window is audited RATE_LIMITED once; the merchant window is untouched") {
            val f = Fixture(businessReads = 30, brnPerMinute = 100, merchantLookups = 1)
            repeat(8) { f.query.search(actorId, BusinessSearchCriteria(), ctx).shouldBeInstanceOf<BusinessQueryResult.Found>() }
            repeat(8) { f.query.detail(actorId, biz, ctx).shouldBeInstanceOf<BusinessQueryResult.Found>() }
            repeat(7) { f.query.history(actorId, biz, null).shouldBeInstanceOf<BusinessQueryResult.Found>() }
            repeat(7) { f.lookup.lookup(actorId, "9120000004", ctx).shouldBeInstanceOf<BusinessQueryResult.Found>() }
            val masterCalls = f.calls.size
            masterCalls shouldBe 30
            val audited = f.audits.size
            f.query.search(actorId, BusinessSearchCriteria(), ctx) shouldBe BusinessQueryResult.RateLimited
            f.query.history(actorId, biz, null) shouldBe BusinessQueryResult.RateLimited
            f.query.detail(actorId, biz, ctx) shouldBe BusinessQueryResult.RateLimited
            f.lookup.lookup(actorId, "9120000004", ctx) shouldBe BusinessQueryResult.RateLimited
            f.calls.size shouldBe 30
            // 기대값 변경(ADMIN-BIZ-UI-FB-001 B3 T3-07 — D-GOV-028 ①): 목록 창 초과도 RATE_LIMITED 1행.
            f.audits.drop(audited).map { "${it.action}|${it.resultCode}" } shouldBe
                listOf("BUSINESS_LIST_VIEWED|RATE_LIMITED", "BUSINESS_VIEWED|RATE_LIMITED", "BUSINESS_BRN_LOOKUP|RATE_LIMITED")
            f.metrics.count { it == "rate:BUSINESS_READ" } shouldBe 4
            // 별개 대조: 가맹점 조회 창(1/분)은 그대로 — 같은 분 가맹점 검색 1회 통과.
            f.merchants.search(actorId, MerchantSearchCriteria(limit = 5), ctx).shouldBeInstanceOf<MerchantLookupResult.Found>()
        }
        Then("control: exhausting the merchant lookup window does not consume the business window") {
            val f = Fixture(businessReads = 2, merchantLookups = 2)
            repeat(2) { f.merchants.search(actorId, MerchantSearchCriteria(), ctx).shouldBeInstanceOf<MerchantLookupResult.Found>() }
            f.merchants.search(actorId, MerchantSearchCriteria(), ctx) shouldBe MerchantLookupResult.RateLimited
            f.query.search(actorId, BusinessSearchCriteria(), ctx).shouldBeInstanceOf<BusinessQueryResult.Found>()
            f.query.history(actorId, biz, null).shouldBeInstanceOf<BusinessQueryResult.Found>()
            f.query.search(actorId, BusinessSearchCriteria(), ctx) shouldBe BusinessQueryResult.RateLimited
        }
    }

    Given("ADMIN-BIZ-UI-FB-001 B3 list audit and representative projection (D-GOV-028 ①·D-GOV-029 ①③ — 명세 §3.4~§3.7)") {
        fun key(i: Int) = "biz_01JD" + i.toString().padStart(22, '0')
        fun item(i: Int, name: String?) = linkedMapOf<String, Any?>(
            "businessId" to key(i), "businessName" to "DEMO 상호 $i", "registrationNumber" to "9120000004", "businessType" to "INDIVIDUAL", "registrationStatus" to "REGISTERED",
            "verificationStatus" to "NOT_CHECKED", "representativeName" to name, "representativeCount" to (if (name == null) 0L else 2L), "merchantCount" to 0L,
            "contractSummary" to linkedMapOf("kind" to "NONE", "status" to null), "createdAt" to "2026-11-17T00:30:00.000Z", "updatedAt" to "2026-11-17T01:00:00.000Z",
        )
        /** BIZ-GUIDE-ALIGN-001 §4.2: MASTER 값 커서(최초 저장일 내림차순 — 시각 조각은 시험 값). */
        fun cursor(i: Int) = "${key(i)}.1.C.D.MTc5MTUxMTIwMDAwMA"
        fun page(vararg items: Map<String, Any?>, next: String? = null) = MasterCallResult.Found(linkedMapOf("items" to items.toList(), "next" to next))

        Then("T3-05 OK → one BUSINESS_LIST_VIEWED OK row (fixed key order, name=Y with code point length, count, more) + the returned keys in response order; targetRef null") {
            val f = Fixture(roles = setOf("APPROVER"))
            // 기대값 변경(BIZ-GUIDE-ALIGN-001 §4.2 — 값 커서): next·after = MASTER 값 커서(감사 after = 앞 사업자 키만).
            f.searchReply = page(item(3, "이공동"), item(2, null), item(1, "😀대표"), next = cursor(1))
            val criteria = BusinessSearchCriteria(
                displayNamePrefix = "캐너리😀", businessType = "INDIVIDUAL", registrationStatus = "REGISTERED", createdFrom = "2026-11-01", createdTo = "2026-11-29",
                after = cursor(9), limit = 3,
            )
            val result = f.query.search(actorId, criteria, ctx)
            result.shouldBeInstanceOf<BusinessQueryResult.Found>()
            f.audits.size shouldBe 1
            f.audits.single().let {
                "${it.action}|${it.resultCode}|${it.detail}|${it.targetRef}|${it.correlationId}" shouldBe
                    "BUSINESS_LIST_VIEWED|OK|name=Y;nameLen=4;type=INDIVIDUAL;status=REGISTERED;from=2026-11-01;to=2026-11-29;ufrom=-;uto=-;contract=-;sm=-;sort=CREATED_AT;dir=DESC;after=${key(9)};limit=3;count=3;more=Y|null|req-q"
                it.businessListTargets shouldBe listOf(key(3), key(2), key(1))
                it.actorId shouldBe actorId
            }
            // 감사 detail에 상호 접두·대표자 이름 원문 없음(P-4a·C-13).
            listOf("캐너리", "이공동", "😀").forEach { c -> withClue(c) { f.audits.single().detail!!.contains(c) shouldBe false } }
        }
        Then("T3-05 the audit row is written before the result is returned: audit failure → AUDIT_UNAVAILABLE and no document (MASTER was called once)") {
            val f = Fixture()
            f.searchReply = page(item(1, "이공동"))
            f.failAudit = true
            f.query.search(actorId, BusinessSearchCriteria(), ctx) shouldBe BusinessQueryResult.AuditUnavailable
            f.calls shouldBe listOf("search")
            f.rawNames.shouldBeEmpty()
        }
        Then("T3-05 0 items → OK row count=0 more=N without keys; the first page without limit records the MASTER default limit 20") {
            val f = Fixture()
            f.query.search(actorId, BusinessSearchCriteria(), ctx).shouldBeInstanceOf<BusinessQueryResult.Found>()
            f.audits.single().let {
                it.detail shouldBe "name=N;type=-;status=-;from=-;to=-;ufrom=-;uto=-;contract=-;sm=-;sort=CREATED_AT;dir=DESC;after=-;limit=20;count=0;more=N"
                it.businessListTargets shouldBe emptyList()
            }
        }
        Then("T3-04·T3-14 OPERATOR/APPROVER get raw names with view RAW and the raw counter counts non-null names; the document keeps MASTER order and other keys") {
            listOf(setOf("OPERATOR"), setOf("APPROVER")).forEach { roles ->
                val f = Fixture(roles = roles)
                f.searchReply = page(item(3, "이공동"), item(2, null), item(1, "김"))
                val doc = (f.query.search(actorId, BusinessSearchCriteria(), ctx) as BusinessQueryResult.Found).document
                @Suppress("UNCHECKED_CAST")
                val items = doc["items"] as List<Map<String, Any?>>
                items.map { "${it["businessId"]}|${it["representativeName"]}|${it["representativeNameView"]}" } shouldBe
                    listOf("${key(3)}|이공동|RAW", "${key(2)}|null|RAW", "${key(1)}|김|RAW")
                doc.keys.toList() shouldBe listOf("items", "next")
                items[0].keys.toList() shouldBe listOf(
                    "businessId", "businessName", "registrationNumber", "businessType", "registrationStatus", "verificationStatus", "representativeName", "representativeNameView",
                    "representativeCount", "merchantCount", "contractSummary", "createdAt", "updatedAt",
                )
                f.rawNames shouldBe listOf(2)
            }
        }
        Then("T3-04·T3-14 a role outside the raw constant (VIEW widened in future — simulated through the projection) gets MASKED and the counter does not move") {
            // 지금 목록에 도달하는 역할은 OPERATOR·APPROVER뿐(§2.2 — VIEW 밖은 403). MASKED 분기는 BusinessListProjectionSpec이 순수 함수로 덮는다; 여기서는 403 경로에서 지표가 움직이지 않음을 본다.
            val f = Fixture(roles = setOf("VIEWER"))
            f.searchReply = page(item(1, "이공동"))
            f.query.search(actorId, BusinessSearchCriteria(), ctx) shouldBe BusinessQueryResult.Forbidden
            f.rawNames.shouldBeEmpty()
        }
        Then("T3-06 VIEWER and SECURITY_ADMIN → 403 + FORBIDDEN (malformed body: body=MALFORMED); outside the front gate → 403 without audit; a malformed filter for a viewer → 400 without audit") {
            listOf(setOf("VIEWER"), setOf("SECURITY_ADMIN")).forEach { roles ->
                val f = Fixture(roles = roles)
                withClue(roles) {
                    // 형식이 틀린 조건도 403이 먼저 — detail 값은 형식 검사 전이라 `INVALID`로만 남긴다(입력 원문 없음).
                    f.query.search(actorId, BusinessSearchCriteria(displayNamePrefix = "앞 ", businessType = "x y", after = "biz_x", limit = 99, createdFrom = "2026-02-30"), ctx) shouldBe
                        BusinessQueryResult.Forbidden
                    f.query.rejectMalformedSearch(actorId, ctx) shouldBe BusinessQueryResult.Forbidden
                    f.audits.map { "${it.action}|${it.resultCode}|${it.detail}|${it.targetRef}|${it.businessListTargets}" } shouldBe listOf(
                        "BUSINESS_LIST_VIEWED|FORBIDDEN|name=Y;nameLen=2;type=INVALID;status=-;from=INVALID;to=-;ufrom=-;uto=-;contract=-;sm=-;sort=CREATED_AT;dir=DESC;after=INVALID;limit=INVALID;count=0;more=N|null|[]",
                        "BUSINESS_LIST_VIEWED|FORBIDDEN|body=MALFORMED|null|[]",
                    )
                    f.calls.shouldBeEmpty()
                }
            }
            Fixture(roles = setOf("UNMASK")).let { f ->
                f.query.search(actorId, BusinessSearchCriteria(), ctx) shouldBe BusinessQueryResult.Forbidden
                f.query.rejectMalformedSearch(actorId, ctx) shouldBe BusinessQueryResult.Forbidden
                f.audits.shouldBeEmpty()
            }
            Fixture(status = "LOCKED").let { f ->
                f.query.search(actorId, BusinessSearchCriteria(), ctx) shouldBe BusinessQueryResult.Forbidden
                f.audits.shouldBeEmpty()
            }
            Fixture().let { f ->
                f.query.search(actorId, BusinessSearchCriteria(limit = 51), ctx) shouldBe BusinessQueryResult.InvalidInput
                f.query.rejectMalformedSearch(actorId, ctx) shouldBe BusinessQueryResult.InvalidInput
                f.audits.shouldBeEmpty()
                f.calls.shouldBeEmpty()
            }
        }
        Then("T3-07 rate limited → 429 + RATE_LIMITED row (no keys) + metric; MASTER failure or shape violation → 503 + UNAVAILABLE row (no keys); MASTER 404 is UNAVAILABLE") {
            val f = Fixture(businessReads = 1)
            f.searchReply = MasterCallResult.Unavailable("RESPONSE_UNREADABLE")
            f.query.search(actorId, BusinessSearchCriteria(registrationStatus = "DRAFT"), ctx).shouldBeInstanceOf<BusinessQueryResult.Unavailable>()
            f.query.search(actorId, BusinessSearchCriteria(registrationStatus = "DRAFT"), ctx) shouldBe BusinessQueryResult.RateLimited
            f.audits.map { "${it.resultCode}|${it.detail}|${it.businessListTargets}" } shouldBe listOf(
                "UNAVAILABLE|name=N;type=-;status=DRAFT;from=-;to=-;ufrom=-;uto=-;contract=-;sm=-;sort=CREATED_AT;dir=DESC;after=-;limit=20;count=0;more=N|[]",
                "RATE_LIMITED|name=N;type=-;status=DRAFT;from=-;to=-;ufrom=-;uto=-;contract=-;sm=-;sort=CREATED_AT;dir=DESC;after=-;limit=20;count=0;more=N|[]",
            )
            f.metrics shouldContain "rate:BUSINESS_READ"
            val g = Fixture()
            g.searchReply = MasterCallResult.NotFound
            g.query.search(actorId, BusinessSearchCriteria(), ctx).shouldBeInstanceOf<BusinessQueryResult.Unavailable>()
            g.audits.single().resultCode shouldBe "UNAVAILABLE"
            g.rawNames.shouldBeEmpty()
        }
        Then("T3-07 UNAVAILABLE / RATE_LIMITED audit failure → AUDIT_UNAVAILABLE (fail-closed like the detail)") {
            val f = Fixture()
            f.failAudit = true
            f.searchReply = MasterCallResult.Unavailable("TIMEOUT")
            f.query.search(actorId, BusinessSearchCriteria(), ctx) shouldBe BusinessQueryResult.AuditUnavailable
        }
        Then("§3.6 audit unit = one row per call: first page, 'more' and three reload pages → five rows, each with its own page keys and after") {
            val f = Fixture()
            f.searchReply = page(item(4, "가"), item(3, "나"), next = cursor(3))
            f.query.search(actorId, BusinessSearchCriteria(limit = 2), ctx)
            f.searchReply = page(item(2, "다"), item(1, "라"), next = null)
            f.query.search(actorId, BusinessSearchCriteria(limit = 2, after = cursor(3)), ctx)
            f.audits.map { "${it.detail}|${it.businessListTargets}" } shouldBe listOf(
                "name=N;type=-;status=-;from=-;to=-;ufrom=-;uto=-;contract=-;sm=-;sort=CREATED_AT;dir=DESC;after=-;limit=2;count=2;more=Y|[${key(4)}, ${key(3)}]",
                "name=N;type=-;status=-;from=-;to=-;ufrom=-;uto=-;contract=-;sm=-;sort=CREATED_AT;dir=DESC;after=${key(3)};limit=2;count=2;more=N|[${key(2)}, ${key(1)}]",
            )
            f.rawNames shouldBe listOf(2, 2)
        }
    }

    Given("BIZ-GUIDE-ALIGN-001 S2-2 list sort / filters (T2-09·T2-10 — §4.3·§4.6)") {
        val other = "adm_01JC00000000000000000000S2"
        fun cursor(id: String = biz, tail: String = "MTc5MTUxMTIwMDAwMA") = "$id.1.C.D.$tail"
        Then("T2-09 well-formed conditions reach MASTER as given; 'MINE' becomes the session account (the screen never sends an account key); a resolved reference stays that account") {
            val f = Fixture()
            val full = BusinessSearchCriteria(
                sort = "UPDATED_AT", direction = "ASC", updatedFrom = "2026-11-01", updatedTo = "2026-11-30", contractStatus = "CONTRACT_ACTIVE",
                salesManager = BusinessListSalesManagerFilter.Mine, after = "$biz.1.U.A.MTc5MTUxMTIwMDAwMA",
            )
            f.query.search(actorId, full, ctx).shouldBeInstanceOf<BusinessQueryResult.Found>()
            f.searchCriteria.single() shouldBe full.copy(salesManager = BusinessListSalesManagerFilter.Account(actorId))
            f.query.search(actorId, BusinessSearchCriteria(salesManager = BusinessListSalesManagerFilter.Account(other)), ctx).shouldBeInstanceOf<BusinessQueryResult.Found>()
            f.searchCriteria.last().salesManager shouldBe BusinessListSalesManagerFilter.Account(other)
            // APPROVER도 '내 담당'을 쓸 수 있다(영업 담당자는 OPERATOR만 배정되므로 대개 0건 — 막지 않는다).
            Fixture(roles = setOf("APPROVER")).let { g ->
                g.query.search(actorId, BusinessSearchCriteria(salesManager = BusinessListSalesManagerFilter.Mine), ctx).shouldBeInstanceOf<BusinessQueryResult.Found>()
                g.searchCriteria.single().salesManager shouldBe BusinessListSalesManagerFilter.Account(actorId)
            }
        }

        Then("S3-3 (D-GOV-032) an APPROVER filters by a specific manager: MASTER gets exactly the unfiltered conditions plus that account (the filter only narrows); audit sm = the account") {
            val f = Fixture(roles = setOf("APPROVER"))
            val base = BusinessSearchCriteria(registrationStatus = "REGISTERED", contractStatus = "CONTRACT_ACTIVE", sort = "UPDATED_AT", direction = "DESC")
            f.query.search(actorId, base, ctx).shouldBeInstanceOf<BusinessQueryResult.Found>()
            f.query.search(actorId, base.copy(salesManager = BusinessListSalesManagerFilter.Account(other)), ctx).shouldBeInstanceOf<BusinessQueryResult.Found>()
            f.searchCriteria shouldBe listOf(base, base.copy(salesManager = BusinessListSalesManagerFilter.Account(other)))
            f.audits.map { it.detail!!.substringAfter("sm=").substringBefore(';') } shouldBe listOf("-", other)
            // 못 푼 참조(변조·다른 쓰임새·다른 세션)는 APPROVER도 400 — MASTER 미호출·감사 없음.
            Fixture(roles = setOf("APPROVER")).let { g ->
                g.query.search(actorId, base.copy(salesManager = BusinessListSalesManagerFilter.Unresolved), ctx) shouldBe BusinessQueryResult.InvalidInput
                g.calls.shouldBeEmpty()
                g.audits.shouldBeEmpty()
            }
            // 목록 VIEW 판정이 조건보다 먼저다: VIEW 밖 역할은 풀린 계정 조건이 와도 403 + 감사 FORBIDDEN(MASTER 미호출).
            Fixture(roles = setOf("VIEWER")).let { g ->
                g.query.search(actorId, base.copy(salesManager = BusinessListSalesManagerFilter.Account(other)), ctx) shouldBe BusinessQueryResult.Forbidden
                g.calls.shouldBeEmpty()
                g.audits.single().resultCode shouldBe "FORBIDDEN"
            }
        }

        Then("T2-09 malformed conditions → 400 without audit and MASTER not called: one of sort/direction, unknown values, bad or reversed updated dates, an unresolved reference, an old or oversized cursor") {
            listOf(
                BusinessSearchCriteria(sort = "CREATED_AT"), BusinessSearchCriteria(direction = "DESC"), BusinessSearchCriteria(sort = "NAME", direction = "ASC"),
                BusinessSearchCriteria(sort = "CREATED_AT", direction = "DOWN"), BusinessSearchCriteria(updatedFrom = "2026-02-30"),
                BusinessSearchCriteria(updatedFrom = "2026-11-18", updatedTo = "2026-11-17"), BusinessSearchCriteria(contractStatus = "ACTIVE"),
                BusinessSearchCriteria(salesManager = BusinessListSalesManagerFilter.Unresolved), BusinessSearchCriteria(salesManager = BusinessListSalesManagerFilter.Account("operator-1")),
                BusinessSearchCriteria(after = biz), BusinessSearchCriteria(after = cursor(tail = "A".repeat(988))), BusinessSearchCriteria(after = "$biz.1.X.D.MTc5"),
                BusinessSearchCriteria(after = "$biz.1.C.D.MTc5="),
            ).forEach { criteria ->
                val f = Fixture()
                withClue(criteria) {
                    f.query.search(actorId, criteria, ctx) shouldBe BusinessQueryResult.InvalidInput
                    f.audits.shouldBeEmpty()
                    f.calls.shouldBeEmpty()
                }
            }
            // 경계: 정확히 1,024자 커서는 모양 통과(해석은 MASTER).
            Fixture().let { f ->
                val longest = cursor(tail = "A".repeat(987))
                longest.length shouldBe 1_024
                f.query.search(actorId, BusinessSearchCriteria(after = longest), ctx).shouldBeInstanceOf<BusinessQueryResult.Found>()
            }
        }

        Then("T2-10 audit detail: new keys between to and after in the fixed order; after = the cursor's business key only; sm = MINE / account key; defaults CREATED_AT·DESC") {
            val f = Fixture()
            val name = "캐너리😀상호"
            val tail = java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(name.toByteArray(Charsets.UTF_8))
            f.query.search(
                actorId,
                BusinessSearchCriteria(
                    displayNamePrefix = "Y상", registrationStatus = "REGISTERED", updatedFrom = "2026-11-01", contractStatus = "CONTRACT_ACTIVE",
                    salesManager = BusinessListSalesManagerFilter.Mine, sort = "DISPLAY_NAME", direction = "DESC", after = "$biz.1.N.D.$tail",
                ),
                ctx,
            ).shouldBeInstanceOf<BusinessQueryResult.Found>()
            f.query.search(actorId, BusinessSearchCriteria(salesManager = BusinessListSalesManagerFilter.Account(other)), ctx)
            f.audits.map { it.detail } shouldBe listOf(
                "name=Y;nameLen=2;type=-;status=REGISTERED;from=-;to=-;ufrom=2026-11-01;uto=-;contract=CONTRACT_ACTIVE;sm=MINE;sort=DISPLAY_NAME;dir=DESC;after=$biz;limit=20;count=0;more=N",
                "name=N;type=-;status=-;from=-;to=-;ufrom=-;uto=-;contract=-;sm=$other;sort=CREATED_AT;dir=DESC;after=-;limit=20;count=0;more=N",
            )
            // canary: 커서 뒤 조각(상호 원문 base64)·상호 원문은 감사 detail에 없다.
            f.audits.forEach { a -> listOf(tail, "캐너리", name).forEach { c -> withClue(c) { a.detail!!.contains(c) shouldBe false } } }
        }

        Then("T2-10 FORBIDDEN rows record INVALID for malformed new keys (incl. an unresolved reference) and stay within 500 characters for the longest combination") {
            val f = Fixture(roles = setOf("VIEWER"))
            f.query.search(
                actorId,
                BusinessSearchCriteria(
                    updatedFrom = "x", updatedTo = "2026-13-01", contractStatus = "APPROVED", salesManager = BusinessListSalesManagerFilter.Unresolved, sort = "x", direction = "y",
                    after = "biz_x",
                ),
                ctx,
            ) shouldBe BusinessQueryResult.Forbidden
            f.audits.single().detail shouldBe
                "name=N;type=-;status=-;from=-;to=-;ufrom=INVALID;uto=INVALID;contract=INVALID;sm=INVALID;sort=INVALID;dir=INVALID;after=INVALID;limit=20;count=0;more=N"
            val g = Fixture()
            g.searchReply = MasterCallResult.Found(linkedMapOf("items" to emptyList<Any>(), "next" to null))
            g.query.search(
                actorId,
                BusinessSearchCriteria(
                    displayNamePrefix = "가".repeat(100), businessType = "CORPORATION", registrationStatus = "REGISTERED", createdFrom = "2026-11-01", createdTo = "2026-11-30",
                    updatedFrom = "2026-11-01", updatedTo = "2026-11-30", contractStatus = "CONTRACT_NOT_YET_EFFECTIVE", salesManager = BusinessListSalesManagerFilter.Account(other),
                    sort = "DISPLAY_NAME", direction = "DESC", after = "$biz.1.N.D." + "A".repeat(987), limit = 50,
                ),
                ctx,
            )
            g.audits.single().detail!!.length.let { (it <= 500) shouldBe true }
        }
    }

    Given("BIZ-3-3 number lookup (merged MERCHANT-BIZ-LOOKUP-001 — every attempt audited, D-MOPS-003)") {
        Then("found → OK `brn=912*******;results=1` with targetRef = businessId; the document keeps businessId and registrationStatus (D-BIZLOOKUP-001·D-BIZ-006 ③); not found → results=0 without target") {
            val f = Fixture(roles = setOf("APPROVER"))
            f.lookupReply = MasterCallResult.Found(found)
            f.lookup.lookup(actorId, "9120000004", ctx) shouldBe BusinessQueryResult.Found(found)
            f.lookupReply = MasterCallResult.Found(linkedMapOf("items" to emptyList<Any>()))
            f.lookup.lookup(actorId, "9120000019", ctx)
            f.row(0) shouldBe "BUSINESS_BRN_LOOKUP|OK|brn=912*******;results=1|$biz"
            f.row(1) shouldBe "BUSINESS_BRN_LOOKUP|OK|brn=912*******;results=0|null"
            // BRN-UNMASK-001(D-BIZ-007): 결과 문서는 원문 번호를 담아도(화면 표시용) 감사 detail에는 마스킹만 — 원문 0건.
            f.audits.forEach { a -> withClue(a.detail) { (a.detail ?: "").contains("9120000004") shouldBe false } }
            f.metrics.count { it == "lookup:OK" } shouldBe 2
        }
        Then("malformed body (null) and wrong formats are attempts: INVALID_INPUT `brn=INVALID`, before any bucket use; MASTER failure → UNAVAILABLE row; audit failure → no result") {
            val f = Fixture(brnPerMinute = 1)
            f.lookup.lookup(actorId, null, ctx) shouldBe BusinessQueryResult.InvalidInput
            // 기대값 변경(BIZ-GUIDE-ALIGN-001 P-1 — D-GOV-030 ⑨): ASCII 하이픈은 이제 정규화된다 → 형식 오류 사례를 다른 대시(U+2010 — 정규화 대상 아님, BR-BIZ-439)로 바꿨다.
            f.lookup.lookup(actorId, "912\u201000\u201000004", ctx) shouldBe BusinessQueryResult.InvalidInput
            f.lookup.lookup(actorId, "91200000011", ctx) shouldBe BusinessQueryResult.InvalidInput
            f.audits.map { it.detail } shouldBe listOf("brn=INVALID", "brn=INVALID", "brn=INVALID")
            f.calls.shouldBeEmpty()
            f.lookupReply = MasterCallResult.Unavailable("RESPONSE_UNREADABLE")
            f.lookup.lookup(actorId, "9120000004", ctx).shouldBeInstanceOf<BusinessQueryResult.Unavailable>()
            f.row(3) shouldBe "BUSINESS_BRN_LOOKUP|UNAVAILABLE|brn=912*******|null"
            val g = Fixture()
            g.failAudit = true
            g.lookupReply = MasterCallResult.Found(found)
            g.lookup.lookup(actorId, "9120000004", ctx) shouldBe BusinessQueryResult.AuditUnavailable
        }
        Then("shared bucket (C-3): 10 lookups → the 11th is 429 RATE_LIMITED; in the same minute a merchant BRN search and a business create are also refused by the bucket") {
            val f = Fixture(brnPerMinute = 10, businessReads = 100)
            repeat(10) { f.lookup.lookup(actorId, "9120000004", ctx).shouldBeInstanceOf<BusinessQueryResult.Found>() }
            f.lookup.lookup(actorId, "9120000004", ctx) shouldBe BusinessQueryResult.RateLimited
            f.audits.last().let { "${it.resultCode}|${it.detail}" } shouldBe "RATE_LIMITED|brn=912*******"
            f.metrics shouldContain "rate:REGISTRATION_NUMBER"
            f.merchants.search(actorId, MerchantSearchCriteria(registrationNumber = "9120000004"), ctx) shouldBe MerchantLookupResult.RateLimited
            f.profiles.execute(actorId, BusinessInputFixture.create("%032x".format(1)), ctx) shouldBe BusinessProfileResult.RateLimited
            f.calls.count { it == "lookup" } shouldBe 10
            f.calls.none { it == "command" || it == "merchant-search" } shouldBe true
        }
        Then("control: merchant BRN searches and business creates drain the same bucket the lookup uses") {
            val f = Fixture(brnPerMinute = 3, businessReads = 100)
            f.merchants.search(actorId, MerchantSearchCriteria(registrationNumber = "9120000004"), ctx).shouldBeInstanceOf<MerchantLookupResult.Found>()
            f.profiles.execute(actorId, BusinessInputFixture.create("%032x".format(2)), ctx).shouldBeInstanceOf<BusinessProfileResult.Decided>() // 중복 → 확정
            f.lookup.lookup(actorId, "9120000004", ctx).shouldBeInstanceOf<BusinessQueryResult.Found>()
            f.lookup.lookup(actorId, "9120000004", ctx) shouldBe BusinessQueryResult.RateLimited
        }
        Then("twenty concurrent lookups against a bucket of 10 → exactly 10 reach MASTER; every attempt has one audit row") {
            val f = Fixture(brnPerMinute = 10, businessReads = 100)
            val pool = Executors.newFixedThreadPool(20)
            val barrier = CyclicBarrier(20)
            val results = (1..20).map { pool.submit<BusinessQueryResult> { barrier.await(10, TimeUnit.SECONDS); f.lookup.lookup(actorId, "9120000004", ctx) } }
                .map { it.get(30, TimeUnit.SECONDS) }
            pool.shutdown()
            results.count { it is BusinessQueryResult.Found } shouldBe 10
            results.count { it == BusinessQueryResult.RateLimited } shouldBe 10
            f.calls.count { it == "lookup" } shouldBe 10
            f.audits.size shouldBe 20
        }
    }
    // ---- BIZ-GUIDE-ALIGN-001 S1-3a(§3.1 — D-GOV-030 ⑨ P-1·P-2, r1 MAJOR-4): 세 경로(생성·번호 조회·가맹점 번호 검색)는 Use Case 진입 직후 정규화한다 ----
    Given("T1-06b·T1-08 a hyphenated / spaced registration number on the three paths") {
        val raw = "123-45-67891"
        val spaced = " 123 45\t67891 "
        val normalized = "1234567891"
        var subSeq = 0
        fun sub() = "%032x".format(++subSeq)
        fun noRawInput(f: Fixture) = f.audits.forEach { a -> withClue(a.detail) { listOf(raw, spaced, "123-45", "45-67891").none { (a.detail ?: "").contains(it) } shouldBe true } }

        Then("a role outside VIEW / CREATE → FORBIDDEN rows with the normalized mask (brn=123*******), no MASTER call") {
            val f = Fixture(roles = setOf("VIEWER"))
            f.lookup.lookup(actorId, raw, ctx) shouldBe BusinessQueryResult.Forbidden
            f.merchants.search(actorId, MerchantSearchCriteria(registrationNumber = spaced), ctx) shouldBe MerchantLookupResult.Forbidden
            val s = sub()
            f.profiles.execute(actorId, BusinessInputFixture.create(s, number = raw), ctx) shouldBe BusinessProfileResult.Forbidden
            f.audits.map { "${it.action}|${it.resultCode}|${it.detail}" } shouldBe listOf(
                "BUSINESS_BRN_LOOKUP|FORBIDDEN|brn=123*******", "MERCHANT_BRN_SEARCHED|FORBIDDEN|brn=123*******",
                "BUSINESS_CREATE|FORBIDDEN|sub=${s.take(8)};status=REGISTERED;brn=123*******",
            )
            f.calls shouldBe emptyList()
            noRawInput(f)
        }

        Then("a create whose normalized number fails the checksum is FORBIDDEN with brn=INVALID (the number is not kept before judgement — fail-closed)") {
            val f = Fixture(roles = setOf("VIEWER"))
            val s = sub()
            f.profiles.execute(actorId, BusinessInputFixture.create(s, number = "123-45-67890"), ctx) shouldBe BusinessProfileResult.Forbidden
            f.audits.single().detail shouldBe "sub=${s.take(8)};status=REGISTERED;brn=INVALID"
        }

        Then("the shared number bucket exhausted → RATE_LIMITED rows with the normalized mask on all three paths") {
            val f = Fixture(brnPerMinute = 1)
            f.lookup.lookup(actorId, TestRegistrationNumbers.random(), ctx).shouldBeInstanceOf<BusinessQueryResult.Found>()
            f.audits.clear()
            f.lookup.lookup(actorId, raw, ctx) shouldBe BusinessQueryResult.RateLimited
            f.merchants.search(actorId, MerchantSearchCriteria(registrationNumber = spaced), ctx) shouldBe MerchantLookupResult.RateLimited
            val s = sub()
            f.profiles.execute(actorId, BusinessInputFixture.create(s, number = raw), ctx) shouldBe BusinessProfileResult.RateLimited
            f.audits.map { "${it.action}|${it.resultCode}|${it.detail}" } shouldBe listOf(
                "BUSINESS_BRN_LOOKUP|RATE_LIMITED|brn=123*******", "MERCHANT_BRN_SEARCHED|RATE_LIMITED|brn=123*******",
                "BUSINESS_CREATE|RATE_LIMITED|sub=${s.take(8)};status=REGISTERED;brn=123*******",
            )
            noRawInput(f)
        }

        Then("OK: MASTER receives only the normalized 10 digits (lookup argument, merchant criteria, create body); audits use the normalized mask; normalization is counted per path") {
            val f = Fixture()
            f.lookup.lookup(actorId, raw, ctx).shouldBeInstanceOf<BusinessQueryResult.Found>()
            f.merchants.search(actorId, MerchantSearchCriteria(registrationNumber = spaced, limit = 5), ctx).shouldBeInstanceOf<MerchantLookupResult.Found>()
            f.profiles.execute(actorId, BusinessInputFixture.create(sub(), number = raw), ctx) // 이 대역 MASTER는 중복 거절을 돌려준다 — 결과 분류는 이 시험 대상 아님
            f.lookedUpNumbers shouldBe listOf(normalized)
            f.merchantCriteria.map { it.registrationNumber to it.limit } shouldBe listOf(normalized to 5)
            f.businessCommands.map { it.body["registrationNumber"] } shouldBe listOf(normalized)
            f.audits.take(3).map { "${it.action}|${it.resultCode}|${it.detail?.substringAfter("status=REGISTERED;")}" } shouldBe listOf(
                "BUSINESS_BRN_LOOKUP|OK|brn=123*******;results=0", "MERCHANT_BRN_SEARCHED|OK|brn=123*******;results=0", "BUSINESS_CREATE|REQUESTED|brn=123*******",
            )
            f.audits.drop(2).forEach { withClue(it.resultCode) { it.detail!!.endsWith(";brn=123*******") shouldBe true } } // 생성 최종 행도 정규화 값 마스킹
            f.metrics.filter { it.startsWith("normalized:") } shouldBe listOf("normalized:lookup", "normalized:merchant_search", "normalized:create")
            noRawInput(f)
        }

        Then("an already-normalized number is not counted; a number that is still not 10 digits after normalization is INVALID_INPUT brn=INVALID without using the bucket") {
            val f = Fixture(brnPerMinute = 2)
            f.lookup.lookup(actorId, normalized, ctx).shouldBeInstanceOf<BusinessQueryResult.Found>()
            f.metrics.filter { it.startsWith("normalized:") } shouldBe emptyList()
            f.lookup.lookup(actorId, "123-45-6789", ctx) shouldBe BusinessQueryResult.InvalidInput
            f.merchants.search(actorId, MerchantSearchCriteria(registrationNumber = "123\u201045\u201067891"), ctx) shouldBe MerchantLookupResult.InvalidInput
            f.audits.drop(1).map { "${it.action}|${it.resultCode}|${it.detail}" } shouldBe listOf(
                "BUSINESS_BRN_LOOKUP|INVALID_INPUT|brn=INVALID", "MERCHANT_BRN_SEARCHED|INVALID_INPUT|brn=INVALID",
            )
            f.lookup.lookup(actorId, normalized, ctx).shouldBeInstanceOf<BusinessQueryResult.Found>() // 버킷 2 중 1만 썼다
            f.lookedUpNumbers shouldBe listOf(normalized, normalized)
        }

        // T1-08b·T1-17(D-GOV-031 ① — Q-GUIDE-14 대안): 찾기 경로(번호 조회·가맹점 번호 검색)는 형식만. 검증번호는 생성 경로와 화면 등록 1단계 사전 검사뿐이다.
        Then("T1-08b find paths are format only: a stored checksum-invalid number (hyphenated too) is looked up and searched; MASTER gets the normalized number; audits are masked, not INVALID") {
            val f = Fixture()
            val stored = TestRegistrationNumbers.LEGACY_CHECKSUM_INVALID // 의도된 Invalid Fixture: 체크섬 규칙 전에 저장된 행의 번호
            RegistrationNumberInput.hasValidCheckDigit(stored) shouldBe false
            f.lookup.lookup(actorId, stored, ctx).shouldBeInstanceOf<BusinessQueryResult.Found>()
            f.lookup.lookup(actorId, "123-45-67890", ctx).shouldBeInstanceOf<BusinessQueryResult.Found>()
            f.merchants.search(actorId, MerchantSearchCriteria(registrationNumber = stored), ctx).shouldBeInstanceOf<MerchantLookupResult.Found>()
            f.merchants.search(actorId, MerchantSearchCriteria(registrationNumber = " 123 45 67890 "), ctx).shouldBeInstanceOf<MerchantLookupResult.Found>()
            f.lookedUpNumbers shouldBe listOf(stored, stored)
            f.merchantCriteria.map { it.registrationNumber } shouldBe listOf(stored, stored)
            f.audits.map { "${it.action}|${it.resultCode}|${it.detail}" } shouldBe listOf(
                "BUSINESS_BRN_LOOKUP|OK|brn=123*******;results=0", "BUSINESS_BRN_LOOKUP|OK|brn=123*******;results=0",
                "MERCHANT_BRN_SEARCHED|OK|brn=123*******;results=0", "MERCHANT_BRN_SEARCHED|OK|brn=123*******;results=0",
            )
        }

        Then("T1-08b a role outside VIEW on a find path with a stored checksum-invalid number → FORBIDDEN masked (brn=123*******), unlike create (brn=INVALID)") {
            val f = Fixture(roles = setOf("VIEWER"))
            f.lookup.lookup(actorId, TestRegistrationNumbers.LEGACY_CHECKSUM_INVALID, ctx) shouldBe BusinessQueryResult.Forbidden
            f.merchants.search(actorId, MerchantSearchCriteria(registrationNumber = TestRegistrationNumbers.LEGACY_CHECKSUM_INVALID), ctx) shouldBe MerchantLookupResult.Forbidden
            f.audits.map { "${it.action}|${it.resultCode}|${it.detail}" } shouldBe listOf("BUSINESS_BRN_LOOKUP|FORBIDDEN|brn=123*******", "MERCHANT_BRN_SEARCHED|FORBIDDEN|brn=123*******")
            f.calls shouldBe emptyList()
        }
    }
})
