package com.paycore.admin.merchantops

import com.paycore.admin.account.application.provided.ActiveOperatorPage
import com.paycore.admin.account.application.provided.ActiveOperatorQuery
import com.paycore.admin.account.application.provided.ActiveOperatorView
import com.paycore.admin.account.application.provided.AdminRequestContext
import com.paycore.admin.account.application.provided.AdminSessionPolicy
import com.paycore.admin.account.application.provided.AdminSessionQuery
import com.paycore.admin.account.application.provided.AdminSessionView
import com.paycore.admin.audit.application.provided.AdminAuditRecorder
import com.paycore.admin.audit.application.provided.AuditRecord
import com.paycore.admin.merchantops.application.BusinessPermissions
import com.paycore.admin.merchantops.application.BusinessSalesManagerService
import com.paycore.admin.merchantops.application.provided.BusinessFieldError
import com.paycore.admin.merchantops.application.provided.BusinessProfileResult
import com.paycore.admin.merchantops.application.provided.SalesManagerAssignRequest
import com.paycore.admin.merchantops.application.provided.SalesManagerChoice
import com.paycore.admin.merchantops.application.required.BusinessOpsMetrics
import com.paycore.admin.merchantops.application.required.MasterBusinessCommandResult
import com.paycore.admin.merchantops.application.required.MasterSalesManagerCommand
import com.paycore.admin.merchantops.application.required.MasterSalesManagerGateway
import com.paycore.admin.merchantops.application.required.MerchantOpsLimits
import com.paycore.admin.merchantops.application.required.MerchantOpsMetrics
import io.kotest.assertions.withClue
import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldNotContain
import org.springframework.transaction.TransactionDefinition
import org.springframework.transaction.support.AbstractPlatformTransactionManager
import org.springframework.transaction.support.DefaultTransactionStatus
import org.springframework.transaction.support.TransactionSynchronizationManager
import java.time.Duration

/**
 * ADMIN-BIZ-UI-FB-001 B4 영업 담당자 Use Case(명세 rev 0.3a §4.5 — 대역 Port, Spring 없음, 명시 Demo fixture):
 * - T4-11: 후보 = 활성 OPERATOR 표시명(계정 키는 adapter만 — 응답 모양은 HTTP 시험), 조회자 활성 OPERATOR만(APPROVER·비활성 → null = 403). 명령: 참조 풀기 실패·계정 없음·비활성·OPERATOR 아님
 *   → 400 `salesManager NOT_ALLOWED`(MASTER 미호출·감사 없음), APPROVER 403 + 감사 `FORBIDDEN`.
 * - T4-12: 배정 운영자가 비활성·역할 상실이면 후보에서 빠진다(ActiveOperatorQuery — 계정 모듈이 활성 OPERATOR만 준다), 새 지정은 NOT_ALLOWED, 해제는 자격 검사 대상이 아니다.
 * - T4-15: 응답 유실·timeout(Unknown)·503(RetrySameKey) → 결과 불명(감사 OUTCOME_UNKNOWN·지표), **같은 submissionId 재전송** = 같은 MASTER 키·본문 → 저장 결과 재생(배정 1개),
 *   다른 submissionId 재시도는 MASTER 판정(CHANGED·UNCHANGED)을 그대로 돌려준다. MASTER 호출은 DB TX 밖, 감사 = 시도 + 결과, 원문(계정 키·사유) 없음.
 */
class BusinessSalesManagerServiceSpec : BehaviorSpec({

    val operatorId = "adm_01JC00000000000000000000V1"
    val managerId = "adm_01JC00000000000000000000S1"
    val suspendedId = "adm_01JC00000000000000000000S2"
    val approverId = "adm_01JC00000000000000000000S3"
    val biz = "biz_01JC0000000000000000000001"
    val ctx = AdminRequestContext("req-sm", "127.0.0.1")
    var subSeq = 0
    fun sub() = "%032x".format(++subSeq)
    fun assign(manager: SalesManagerChoice = SalesManagerChoice.Account(managerId), s: String = sub(), expected: Long = 0, reason: String? = null, businessId: String = biz) =
        SalesManagerAssignRequest(businessId, s, manager, expected, reason)

    class Fixture(roles: Set<String> = setOf("OPERATOR"), status: String = "ACTIVE", perMinute: Int = 100) {
        val audits = mutableListOf<AuditRecord>()
        val commands = mutableListOf<MasterSalesManagerCommand>()
        val metrics = mutableListOf<String>()
        val callInTx = mutableListOf<Boolean>()
        var failAuditAt: Int? = null
        var operators = listOf(ActiveOperatorView("adm_01JC00000000000000000000V1", "운영 담당"), ActiveOperatorView("adm_01JC00000000000000000000S1", "영업 김"))
        var truncated = false
        var reply: (MasterSalesManagerCommand) -> MasterBusinessCommandResult = { MasterBusinessCommandResult.Decided(true, it.businessId, null, false, null) }
        val views = mutableMapOf(
            "adm_01JC00000000000000000000V1" to AdminSessionView("adm_01JC00000000000000000000V1", "운영 담당", status, 1, 1, roles),
            "adm_01JC00000000000000000000S1" to AdminSessionView("adm_01JC00000000000000000000S1", "영업 김", "ACTIVE", 1, 1, setOf("OPERATOR")),
            "adm_01JC00000000000000000000S2" to AdminSessionView("adm_01JC00000000000000000000S2", "정지 담당", "SUSPENDED", 1, 1, setOf("OPERATOR")),
            "adm_01JC00000000000000000000S3" to AdminSessionView("adm_01JC00000000000000000000S3", "승인 담당", "ACTIVE", 1, 1, setOf("APPROVER")),
        )
        val tx = object : AbstractPlatformTransactionManager() {
            override fun doGetTransaction(): Any = Any()
            override fun doBegin(transaction: Any, definition: TransactionDefinition) = Unit
            override fun doCommit(status: DefaultTransactionStatus) = Unit
            override fun doRollback(status: DefaultTransactionStatus) = Unit
        }
        val service = BusinessSalesManagerService(
            tx,
            object : AdminSessionQuery {
                override fun current(actorId: String) = views[actorId]
                override fun policy() = AdminSessionPolicy(Duration.ofMinutes(1), Duration.ofMinutes(1), Duration.ofMinutes(1), Duration.ofMinutes(1))
            },
            object : AdminAuditRecorder {
                override fun record(record: AuditRecord) {
                    if (failAuditAt == audits.size) {
                        failAuditAt = null
                        throw IllegalStateException("injected audit failure")
                    }
                    audits += record
                }
            },
            object : ActiveOperatorQuery {
                override fun activeOperators() = ActiveOperatorPage(operators, truncated)
            },
            object : MasterSalesManagerGateway {
                override fun assignSalesManager(command: MasterSalesManagerCommand): MasterBusinessCommandResult {
                    callInTx += TransactionSynchronizationManager.isActualTransactionActive()
                    commands += command
                    return reply(command)
                }
            },
            object : MerchantOpsLimits {
                override val lookupPerMinute = 100
                override val registrationNumberSearchesPerMinute = 100
                override val registrationsPerMinute = perMinute
            },
            object : MerchantOpsMetrics {
                override fun rateLimited(kind: String) {
                    metrics += "rate:$kind"
                }
                override fun command(operation: String, result: String) {
                    metrics += "command:$operation:$result"
                }
                override fun commandUnknown(operation: String) {
                    metrics += "unknown:$operation"
                }
            },
            object : BusinessOpsMetrics {
                override fun lookup(result: String) = Unit
                override fun ruleDrift(operation: String) {
                    metrics += "drift:$operation"
                }
                override fun listRawNamesReturned(count: Int) = Unit
            },
        )
        fun rows() = audits.map { "${it.action}|${it.resultCode}|${it.detail}|${it.targetRef}|${it.correlationId}" }
    }

    fun notAllowed() = BusinessProfileResult.InvalidInput(listOf(BusinessFieldError("salesManager", "NOT_ALLOWED")))

    Given("T4-11 candidates (활성 OPERATOR 표시명만 — 계정 키는 웹 adapter가 불투명 참조로)") {
        Then("the permission constant is OPERATOR only (separate from the contract-intake constant)") {
            BusinessPermissions.SALES_MANAGER shouldBe setOf("OPERATOR")
        }
        Then("an active OPERATOR gets the active operators with self flagged; a truncated list without the viewer adds the viewer first") {
            val f = Fixture()
            f.service.candidates(operatorId)!!.candidates.map { "${it.displayName}|${it.self}" } shouldBe listOf("운영 담당|true", "영업 김|false")
            f.operators = listOf(ActiveOperatorView(managerId, "영업 김"))
            f.truncated = true
            f.service.candidates(operatorId)!!.let {
                it.candidates.map { c -> "${c.actorId}|${c.self}" } shouldBe listOf("$operatorId|true", "$managerId|false")
                it.truncated shouldBe true
            }
            f.service.candidates(operatorId).toString() shouldNotContain managerId
        }
        Then("APPROVER, VIEWER, an inactive OPERATOR or an unknown session → null (web 403)") {
            listOf(setOf("APPROVER"), setOf("VIEWER")).forEach { roles -> withClue(roles) { Fixture(roles = roles).service.candidates(operatorId).shouldBeNull() } }
            Fixture(status = "SUSPENDED").service.candidates(operatorId).shouldBeNull()
            Fixture().service.candidates("adm_01JC00000000000000000000ZZ").shouldBeNull()
        }
    }

    Given("BIZ-GUIDE-ALIGN-001 S3-3 list-filter candidates (D-GOV-032 — 조회 권한 범위의 함수, 등록·배정 후보와 분리)") {
        Then("an active APPROVER gets the list-filter candidates = the active operators (all self=false — APPROVER is not a sales manager, '내 담당' is MINE); REGISTRATION/ASSIGN candidates stay null") {
            val f = Fixture()
            f.service.listFilterCandidates(approverId)!!.let {
                it.candidates.map { c -> "${c.actorId}|${c.displayName}|${c.self}" } shouldBe listOf("$operatorId|운영 담당|false", "$managerId|영업 김|false")
                it.truncated shouldBe false
            }
            f.service.candidates(approverId).shouldBeNull()
            // 잘린 목록에도 APPROVER 자신은 더하지 않는다(배정 대상이 아니다).
            f.operators = listOf(ActiveOperatorView(managerId, "영업 김"))
            f.truncated = true
            f.service.listFilterCandidates(approverId)!!.let {
                it.candidates.map { c -> c.actorId } shouldBe listOf(managerId)
                it.truncated shouldBe true
            }
        }
        Then("the list view scope is global for OPERATOR and APPROVER today → the same candidate accounts; an OPERATOR's list-filter candidates equal its assignment candidates") {
            val f = Fixture()
            f.service.listFilterCandidates(operatorId) shouldBe f.service.candidates(operatorId)
            f.service.listFilterCandidates(approverId)!!.candidates.map { it.actorId }.toSet() shouldBe f.service.listFilterCandidates(operatorId)!!.candidates.map { it.actorId }.toSet()
            // 잘려서 OPERATOR 자신이 빠지면 자신을 맨 앞에 더하는 규칙도 배정 후보와 같다.
            f.operators = listOf(ActiveOperatorView(managerId, "영업 김"))
            f.truncated = true
            f.service.listFilterCandidates(operatorId) shouldBe f.service.candidates(operatorId)
        }
        Then("roles outside the business-list VIEW (VIEWER·SECURITY_ADMIN·UNMASK), an inactive APPROVER or an unknown session → null (web 403) — the same rule as the list") {
            listOf(setOf("VIEWER"), setOf("SECURITY_ADMIN"), setOf("UNMASK")).forEach { roles ->
                withClue(roles) { Fixture(roles = roles).service.listFilterCandidates(operatorId).shouldBeNull() }
            }
            Fixture(roles = setOf("APPROVER"), status = "SUSPENDED").service.listFilterCandidates(operatorId).shouldBeNull()
            // 리뷰 MINOR-2: 비활성(정지·잠김 등 ACTIVE 아님) OPERATOR도 목록 조회 범위 밖 → null.
            listOf("SUSPENDED", "LOCKED").forEach { status -> withClue(status) { Fixture(status = status).service.listFilterCandidates(operatorId).shouldBeNull() } }
            Fixture().service.listFilterCandidates("adm_01JC00000000000000000000ZZ").shouldBeNull()
            BusinessPermissions.VIEW shouldBe setOf("OPERATOR", "APPROVER")
            BusinessPermissions.SALES_MANAGER shouldBe setOf("OPERATOR")
        }
    }

    Given("T4-11·T4-12 manager eligibility before MASTER (D-GOV-024 ② — ADMIN이 명령 직전 다시 판정)") {
        Then("unresolved reference, unknown account, inactive account and a non-OPERATOR → 400 salesManager NOT_ALLOWED; MASTER not called; no audit row") {
            val f = Fixture()
            listOf(
                SalesManagerChoice.Unresolved, SalesManagerChoice.Account("adm_01JC00000000000000000000ZZ"), SalesManagerChoice.Account(suspendedId),
                SalesManagerChoice.Account(approverId), SalesManagerChoice.Account("not-an-account"),
            ).forEach { choice -> withClue(choice) { f.service.assign(operatorId, assign(choice), ctx) shouldBe notAllowed() } }
            f.commands.shouldBeEmpty()
            f.audits.shouldBeEmpty()
        }
        Then("T4-12 the assigned operator loses the OPERATOR role → a new assignment to them is NOT_ALLOWED and they are no longer a candidate; a release is not an eligibility check") {
            val f = Fixture()
            f.views[managerId] = AdminSessionView(managerId, "영업 김", "ACTIVE", 1, 2, setOf("VIEWER"))
            f.operators = listOf(ActiveOperatorView(operatorId, "운영 담당"))
            f.service.assign(operatorId, assign(), ctx) shouldBe notAllowed()
            f.service.candidates(operatorId)!!.candidates.map { it.actorId } shouldBe listOf(operatorId)
            f.service.assign(operatorId, assign(SalesManagerChoice.Release, expected = 1), ctx) shouldBe BusinessProfileResult.Decided("SUCCEEDED", biz, null, false)
            f.commands.single().manager.shouldBeNull()
        }
        Then("reason rules (BR-BIZ-305 card number, 200 code points) → 400 reason; malformed identifiers → 400 without field errors") {
            val f = Fixture()
            f.service.assign(operatorId, assign(reason = "카드 4111111111111111"), ctx) shouldBe BusinessProfileResult.InvalidInput(listOf(BusinessFieldError("reason", "CARD_NUMBER_PATTERN")))
            f.service.assign(operatorId, assign(reason = "가".repeat(201)), ctx) shouldBe BusinessProfileResult.InvalidInput(listOf(BusinessFieldError("reason", "TOO_LONG")))
            f.service.assign(operatorId, assign(s = "XYZ"), ctx) shouldBe BusinessProfileResult.InvalidInput()
            f.service.assign(operatorId, assign(businessId = "mer_01JC0000000000000000000001"), ctx) shouldBe BusinessProfileResult.InvalidInput()
            f.service.assign(operatorId, assign(expected = -1), ctx) shouldBe BusinessProfileResult.InvalidInput()
            f.service.assign(operatorId, assign(expected = Int.MAX_VALUE.toLong() + 1), ctx) shouldBe BusinessProfileResult.InvalidInput()
            f.commands.shouldBeEmpty()
        }
        Then("APPROVER → 403 + one FORBIDDEN audit row (target businessId); malformed body by APPROVER is also audited; front-gate failures are not audited") {
            val f = Fixture(roles = setOf("APPROVER"))
            f.service.assign(operatorId, assign(), ctx) shouldBe BusinessProfileResult.Forbidden
            f.service.rejectMalformed(operatorId, biz, ctx) shouldBe BusinessProfileResult.Forbidden
            f.rows().map { it.split('|').take(2).joinToString("|") } shouldBe listOf("BUSINESS_SALES_MANAGER_ASSIGN|FORBIDDEN", "BUSINESS_SALES_MANAGER_ASSIGN|FORBIDDEN")
            f.audits.map { it.targetRef } shouldBe listOf(biz, biz)
            f.commands.shouldBeEmpty()
            Fixture().service.rejectMalformed(operatorId, biz, ctx) shouldBe BusinessProfileResult.InvalidInput()
            Fixture(status = "SUSPENDED").let { s ->
                s.service.assign(operatorId, assign(), ctx) shouldBe BusinessProfileResult.Forbidden
                s.audits.shouldBeEmpty()
            }
        }
    }

    Given("a successful assignment (MASTER outside TX, audit attempt + result, no raw values)") {
        Then("MASTER gets key mo1.<ULID>.<sub>, actor admin:<id>, correlation mos.<sub>, manager admin:adm_…, expectedCurrent, reason; audit rows carry presence only") {
            val f = Fixture()
            val s = sub()
            f.service.assign(operatorId, assign(s = s, expected = 3, reason = "CANARY 영업 교체"), ctx) shouldBe BusinessProfileResult.Decided("SUCCEEDED", biz, null, false)
            val c = f.commands.single()
            listOf(c.idempotencyKey, c.actor, c.correlationId, c.businessId, c.manager, c.expectedCurrent, c.reason) shouldBe listOf(
                "mo1.01JC00000000000000000000V1.$s", "admin:$operatorId", "mos.$s", biz, "admin:$managerId", 3, "CANARY 영업 교체",
            )
            f.callInTx shouldBe listOf(false)
            f.rows() shouldBe listOf(
                "BUSINESS_SALES_MANAGER_ASSIGN|REQUESTED|sub=${s.take(8)};expected=3;manager=ASSIGN;reason=PRESENT|$biz|mos.$s",
                "BUSINESS_SALES_MANAGER_ASSIGN|OK|sub=${s.take(8)};replayed=false;expected=3;manager=ASSIGN;reason=PRESENT|$biz|mos.$s",
            )
            f.audits.forEach { a -> listOf("CANARY", managerId, "영업 김").forEach { needle -> withClue(needle) { a.toString() + a.detail shouldNotContain needle } } }
            c.toString() shouldNotContain managerId
            f.metrics shouldBe listOf("command:AssignBusinessSalesManager:OK")
        }
        Then("a stored MASTER rejection → 200 REJECTED with the code; a success for another business → outcome unknown (REFERENCE_MISMATCH)") {
            val f = Fixture()
            listOf("BUSINESS_SALES_MANAGER_CHANGED", "BUSINESS_SALES_MANAGER_UNCHANGED", "BUSINESS_SALES_MANAGER_REQUIRED", "BUSINESS_INACTIVE").forEach { code ->
                f.reply = { MasterBusinessCommandResult.Decided(false, null, code, false, null) }
                withClue(code) { f.service.assign(operatorId, assign(), ctx) shouldBe BusinessProfileResult.Decided("REJECTED", null, code, false) }
            }
            f.reply = { MasterBusinessCommandResult.Decided(true, "biz_01JC0000000000000000000002", null, false, null) }
            f.service.assign(operatorId, assign(), ctx) shouldBe BusinessProfileResult.OutcomeUnknown
        }
        Then("window exceeded → 429 + RATE_LIMITED audit, MASTER not called; attempt audit failure → 503 AUDIT_UNAVAILABLE, MASTER not called") {
            val f = Fixture(perMinute = 1)
            f.service.assign(operatorId, assign(), ctx)
            f.service.assign(operatorId, assign(), ctx) shouldBe BusinessProfileResult.RateLimited
            f.commands.size shouldBe 1
            f.metrics.contains("rate:SALES_MANAGER") shouldBe true
            val g = Fixture().also { it.failAuditAt = 0 }
            g.service.assign(operatorId, assign(), ctx) shouldBe BusinessProfileResult.AuditUnavailable
            g.commands.shouldBeEmpty()
        }
    }

    Given("T4-15 response loss / timeout (결과 불명 — 같은 멱등키 재전송으로 수렴)") {
        Then("timeout (Unknown) → OUTCOME_UNKNOWN; the same submissionId is resent with the same MASTER key and body and returns the stored (replayed) result — one assignment") {
            val f = Fixture()
            val s = sub()
            val stored = mutableMapOf<String, String>()
            var lose = true
            f.reply = { c ->
                val first = stored.putIfAbsent(c.idempotencyKey, c.manager.toString()) == null
                if (lose) {
                    lose = false
                    MasterBusinessCommandResult.Unknown("TIMEOUT")
                } else {
                    MasterBusinessCommandResult.Decided(true, c.businessId, null, !first, null)
                }
            }
            f.service.assign(operatorId, assign(s = s, expected = 0), ctx) shouldBe BusinessProfileResult.OutcomeUnknown
            f.service.assign(operatorId, assign(s = s, expected = 0), ctx) shouldBe BusinessProfileResult.Decided("SUCCEEDED", biz, null, true)
            f.commands.map { listOf(it.idempotencyKey, it.correlationId, it.manager, it.expectedCurrent, it.reason) }.distinct().size shouldBe 1
            stored.size shouldBe 1
            f.rows().map { it.split('|')[1] } shouldBe listOf("REQUESTED", "OUTCOME_UNKNOWN", "REQUESTED", "OK")
            f.metrics.contains("unknown:AssignBusinessSalesManager") shouldBe true
        }
        Then("503 REQUEST_IN_PROGRESS (RetrySameKey) → MASTER_RETRY_SAME_KEY; a different submissionId afterwards gets MASTER's CHANGED / UNCHANGED as is") {
            val f = Fixture()
            f.reply = { MasterBusinessCommandResult.RetrySameKey("REQUEST_IN_PROGRESS") }
            f.service.assign(operatorId, assign(), ctx) shouldBe BusinessProfileResult.RetrySameKey
            f.reply = { MasterBusinessCommandResult.Decided(false, null, "BUSINESS_SALES_MANAGER_CHANGED", false, null) }
            f.service.assign(operatorId, assign(expected = 0), ctx) shouldBe BusinessProfileResult.Decided("REJECTED", null, "BUSINESS_SALES_MANAGER_CHANGED", false)
            f.reply = { MasterBusinessCommandResult.Decided(false, null, "BUSINESS_SALES_MANAGER_UNCHANGED", false, null) }
            f.service.assign(operatorId, assign(expected = 1), ctx) shouldBe BusinessProfileResult.Decided("REJECTED", null, "BUSINESS_SALES_MANAGER_UNCHANGED", false)
            f.commands.map { it.idempotencyKey }.distinct().size shouldBe 3
        }
        Then("result audit failure after MASTER → 503 AUDIT_UNAVAILABLE (effect may exist — resend the same submissionId); key reuse → 409; MASTER 400 → 400 + drift") {
            val f = Fixture().also { it.failAuditAt = 1 }
            f.service.assign(operatorId, assign(), ctx) shouldBe BusinessProfileResult.AuditUnavailable
            f.commands.size shouldBe 1
            f.reply = { MasterBusinessCommandResult.KeyReused }
            f.service.assign(operatorId, assign(), ctx) shouldBe BusinessProfileResult.KeyReused
            f.reply = { MasterBusinessCommandResult.Invalid(listOf(BusinessFieldError("salesManager", "FORMAT"))) }
            f.service.assign(operatorId, assign(), ctx) shouldBe BusinessProfileResult.InvalidInput(listOf(BusinessFieldError("salesManager", "FORMAT")))
            f.metrics.contains("drift:AssignBusinessSalesManager") shouldBe true
        }
    }
})
