package com.paycore.admin.merchantops

import com.paycore.admin.account.application.provided.AdminRequestContext
import com.paycore.admin.account.application.provided.AdminSessionPolicy
import com.paycore.admin.account.application.provided.AdminSessionQuery
import com.paycore.admin.account.application.provided.AdminSessionView
import com.paycore.admin.audit.application.provided.AdminAuditRecorder
import com.paycore.admin.audit.application.provided.AuditRecord
import com.paycore.admin.merchantops.application.BusinessExportService
import com.paycore.admin.merchantops.application.BusinessExportWindow
import com.paycore.admin.merchantops.application.BusinessReadWindow
import com.paycore.admin.merchantops.application.provided.BusinessExportRequest
import com.paycore.admin.merchantops.application.provided.BusinessExportResult
import com.paycore.admin.merchantops.application.provided.BusinessFieldError
import com.paycore.admin.merchantops.application.provided.BusinessListSalesManagerFilter
import com.paycore.admin.merchantops.application.provided.BusinessSearchCriteria
import com.paycore.admin.merchantops.application.required.BusinessExportLimits
import com.paycore.admin.merchantops.application.required.BusinessExportMetrics
import com.paycore.admin.merchantops.application.required.BusinessListWorkbookRow
import com.paycore.admin.merchantops.application.required.BusinessListWorkbookWriter
import com.paycore.admin.merchantops.application.required.BusinessReadLimits
import com.paycore.admin.merchantops.application.required.MasterBusinessExportGateway
import com.paycore.admin.merchantops.application.required.MasterCallResult
import com.paycore.admin.merchantops.application.required.MerchantOpsMetrics
import io.kotest.assertions.withClue
import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.ints.shouldBeLessThanOrEqual
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldNotContain
import io.kotest.matchers.types.shouldBeInstanceOf
import org.springframework.transaction.TransactionDefinition
import org.springframework.transaction.support.AbstractPlatformTransactionManager
import org.springframework.transaction.support.DefaultTransactionStatus
import java.time.Duration
import java.time.Instant

/**
 * BIZ-GUIDE-ALIGN-001 T4-09~T4-11 내려받기 Use Case(대역 Port, Spring 없음): 판정 순서·감사 detail·사유 규칙·사유 원문 0건·파일 키 미기록(D-GOV-035).
 */
class BusinessExportServiceSpec : BehaviorSpec({

    val actorId = "adm_01JC00000000000000000000V1"
    val managerId = "adm_01JC00000000000000000000S1"
    val ctx = AdminRequestContext("req-x", "127.0.0.1")
    val reasonCanary = "내려받기사유캔어리"
    val valid = BusinessExportRequest.Reason.Text(reasonCanary)
    fun item(name: String = "DEMO 상호", representative: String? = "홍**") = linkedMapOf<String, Any?>(
        "businessName" to name, "registrationNumberMasked" to "123-45-*****", "representativeNameMasked" to representative, "businessType" to "INDIVIDUAL",
        "registrationStatus" to "REGISTERED", "contractSummary" to linkedMapOf("kind" to "CONTRACT", "status" to "ACTIVE"), "merchantCount" to 2L,
        "createdAt" to "2026-11-17T00:30:00.000Z", "updatedAt" to "2026-11-17T01:00:00.000Z",
    )

    class Fixture(roles: Set<String> = setOf("OPERATOR"), status: String = "ACTIVE", exportsPerMinute: Int = 3, reads: Int = 30) {
        val audits = mutableListOf<AuditRecord>()
        val calls = mutableListOf<Pair<BusinessSearchCriteria, Int>>()
        val metrics = mutableListOf<String>()
        val written = mutableListOf<List<BusinessListWorkbookRow>>()
        var failAudit = false
        var failWriter = false
        var reply: MasterCallResult = MasterCallResult.Found(linkedMapOf("items" to emptyList<Any>(), "more" to false, "evaluatedAt" to EVALUATED_AT))
        val view = AdminSessionView("adm_01JC00000000000000000000V1", "Exporter", status, 1, 1, roles)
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
        val gateway = object : MasterBusinessExportGateway {
            override fun export(criteria: BusinessSearchCriteria, limit: Int): MasterCallResult = reply.also { calls += criteria to limit }
        }
        val exportLimits = object : BusinessExportLimits {
            override val maxRows = 1000
            override val perMinute = exportsPerMinute
        }
        val readLimits = object : BusinessReadLimits {
            override val businessReadsPerMinute = reads
        }
        val writer = object : BusinessListWorkbookWriter {
            override fun write(header: List<String>, rows: List<BusinessListWorkbookRow>): ByteArray {
                if (failWriter) throw IllegalStateException("injected writer failure")
                written += rows
                return byteArrayOf(0x50, 0x4B)
            }
        }
        val opsMetrics = object : MerchantOpsMetrics {
            override fun rateLimited(kind: String) {
                metrics += "rate:$kind"
            }
            override fun command(operation: String, result: String) = Unit
            override fun commandUnknown(operation: String) = Unit
            override fun registrationNumberNormalized(path: String) = Unit
        }
        val exportMetrics = object : BusinessExportMetrics {
            override fun exported(result: String) {
                metrics += "export:$result"
            }
            override fun exportedRows(rows: Int) {
                metrics += "rows:$rows"
            }
        }
        val readWindow = BusinessReadWindow(readLimits) { 0L }
        val service = BusinessExportService(
            tx, sessions, recorder, gateway, BusinessExportWindow(exportLimits) { 0L }, readWindow, exportLimits, readLimits, writer, opsMetrics, exportMetrics,
        ) { Instant.parse("2026-11-30T03:04:05Z") }
        fun rows() = audits.map { "${it.action}|${it.resultCode}|${it.detail}|${it.targetRef}" }
    }

    val defaults = "name=N;type=-;status=-;from=-;to=-;ufrom=-;uto=-;contract=-;sm=-;sort=CREATED_AT;dir=DESC"

    Given("T4-09 judgement order") {
        Then("front gate (inactive, no session role) → 403, no audit, MASTER not called") {
            listOf(Fixture(status = "SUSPENDED"), Fixture(roles = setOf("UNMASK"))).forEach { f ->
                f.service.export(actorId, BusinessExportRequest(BusinessSearchCriteria(), valid), ctx) shouldBe BusinessExportResult.Forbidden
                f.service.rejectMalformed(actorId, ctx) shouldBe BusinessExportResult.Forbidden
                f.audits.shouldBeEmpty()
                f.calls.shouldBeEmpty()
                f.metrics shouldBe listOf("export:FORBIDDEN_FRONT", "export:FORBIDDEN_FRONT")
            }
            // NIT-2: 감사한 FORBIDDEN은 앞단 거절과 다른 분류.
            Fixture(roles = setOf("VIEWER")).also { it.service.export(actorId, BusinessExportRequest(BusinessSearchCriteria(), valid), ctx) }.metrics shouldBe listOf("export:FORBIDDEN")
        }
        Then("MINOR-B6 a malformed body: outside the export roles 403 + FORBIDDEN body=MALFORMED;reason=-, inside 400 without audit") {
            listOf(setOf("VIEWER"), setOf("SECURITY_ADMIN")).forEach { roles ->
                val f = Fixture(roles = roles)
                f.service.rejectMalformed(actorId, ctx) shouldBe BusinessExportResult.Forbidden
                f.rows() shouldBe listOf("BUSINESS_LIST_EXPORTED|FORBIDDEN|body=MALFORMED;reason=-|null")
            }
            listOf(setOf("OPERATOR"), setOf("APPROVER")).forEach { roles ->
                val f = Fixture(roles = roles)
                f.service.rejectMalformed(actorId, ctx) shouldBe BusinessExportResult.InvalidInput()
                f.audits.shouldBeEmpty()
            }
        }
        Then("MAJOR-B1 VIEWER·SECURITY_ADMIN → 403 + FORBIDDEN with the actual reason class (none N, 201 code points INVALID, valid Y) and actual condition keys") {
            listOf(setOf("VIEWER"), setOf("SECURITY_ADMIN")).forEach { roles ->
                val f = Fixture(roles = roles)
                listOf(BusinessExportRequest.Reason.Absent, BusinessExportRequest.Reason.Text("가".repeat(201)), valid).forEach { reason ->
                    f.service.export(actorId, BusinessExportRequest(BusinessSearchCriteria(businessType = "X", sort = "UPDATED_AT", direction = "ASC"), reason), ctx) shouldBe
                        BusinessExportResult.Forbidden
                }
                val d = "name=N;type=INVALID;status=-;from=-;to=-;ufrom=-;uto=-;contract=-;sm=-;sort=UPDATED_AT;dir=ASC"
                f.rows() shouldBe listOf("N", "INVALID", "Y").map { "BUSINESS_LIST_EXPORTED|FORBIDDEN|$d;reason=$it;max=1000;at=-;rows=-;file=-|null" }
                f.calls.shouldBeEmpty()
            }
        }
        Then("S3-3 the view scope is re-judged: a role in the export set but outside the list scope cannot occur, and a resolved manager outside the scope would be 400") {
            // 지금 목록 범위는 전체(AllBusinesses)라 범위 밖 담당자 분기는 도달하지 않는다 — 풀린 담당자 조건은 MASTER까지 간다(범위가 좁아지면 이 단언을 바꾼다).
            val f = Fixture(roles = setOf("APPROVER"))
            f.service.export(actorId, BusinessExportRequest(BusinessSearchCriteria(salesManager = BusinessListSalesManagerFilter.Account(managerId)), valid), ctx)
                .shouldBeInstanceOf<BusinessExportResult.File>()
            f.calls.single().first.salesManager shouldBe BusinessListSalesManagerFilter.Account(managerId)
        }
        Then("condition format errors and an unresolved sales manager reference → 400, no audit, MASTER not called") {
            val f = Fixture()
            listOf(
                BusinessSearchCriteria(businessType = "X"), BusinessSearchCriteria(sort = "UPDATED_AT"), BusinessSearchCriteria(createdFrom = "2026-11-30", createdTo = "2026-11-01"),
                BusinessSearchCriteria(contractStatus = "ACTIVE"), BusinessSearchCriteria(salesManager = BusinessListSalesManagerFilter.Unresolved),
                BusinessSearchCriteria(displayNamePrefix = " 앞공백"),
            ).forEach { c ->
                withClue(c) { f.service.export(actorId, BusinessExportRequest(c, valid), ctx) shouldBe BusinessExportResult.InvalidInput() }
            }
            f.audits.shouldBeEmpty()
            f.calls.shouldBeEmpty()
        }
        Then("the export window (3/min Demo) then the business read window: 429 + RATE_LIMITED audit with window and perMinute; MASTER not called") {
            val f = Fixture(exportsPerMinute = 3)
            repeat(3) { f.service.export(actorId, BusinessExportRequest(BusinessSearchCriteria(), valid), ctx).shouldBeInstanceOf<BusinessExportResult.File>() }
            f.service.export(actorId, BusinessExportRequest(BusinessSearchCriteria(), valid), ctx) shouldBe BusinessExportResult.RateLimited(BusinessExportResult.Window.EXPORT, 3)
            f.calls.size shouldBe 3
            f.rows().last() shouldBe "BUSINESS_LIST_EXPORTED|RATE_LIMITED|$defaults;reason=Y;max=1000;at=-;rows=-;file=-|null"
            val g = Fixture(exportsPerMinute = 3, reads = 2)
            g.readWindow.admit(actorId) shouldBe true // 같은 분에 목록 조회 1회
            g.service.export(actorId, BusinessExportRequest(BusinessSearchCriteria(), valid), ctx).shouldBeInstanceOf<BusinessExportResult.File>()
            g.service.export(actorId, BusinessExportRequest(BusinessSearchCriteria(), valid), ctx) shouldBe BusinessExportResult.RateLimited(BusinessExportResult.Window.BUSINESS_READ, 2)
            g.calls.size shouldBe 1
            g.metrics.filter { it.startsWith("rate:") } shouldBe listOf("rate:BUSINESS_READ")
            f.metrics.filter { it.startsWith("rate:") } shouldBe listOf("rate:BUSINESS_EXPORT")
        }
        Then("MASTER failure → 503 + UNAVAILABLE audit; more → 422 TooLarge(maxRows) + LIMIT_EXCEEDED file=TOO_LARGE, no file written") {
            val f = Fixture()
            f.reply = MasterCallResult.Unavailable("TIMEOUT")
            f.service.export(actorId, BusinessExportRequest(BusinessSearchCriteria(), valid), ctx) shouldBe BusinessExportResult.Unavailable("TIMEOUT")
            f.reply = MasterCallResult.Found(linkedMapOf("items" to emptyList<Any>(), "more" to true, "evaluatedAt" to EVALUATED_AT))
            f.service.export(actorId, BusinessExportRequest(BusinessSearchCriteria(), valid), ctx) shouldBe BusinessExportResult.TooLarge(1000)
            f.written.shouldBeEmpty()
            f.rows() shouldBe listOf(
                "BUSINESS_LIST_EXPORTED|UNAVAILABLE|$defaults;reason=Y;max=1000;at=-;rows=-;file=-|null",
                "BUSINESS_LIST_EXPORTED|LIMIT_EXCEEDED|$defaults;reason=Y;max=1000;at=$EVALUATED_AT;rows=-;file=TOO_LARGE|null",
            )
        }
        Then("a row that cannot be labelled or a writer failure → 503 + UNAVAILABLE file=FAILED (no blank cell, no partial file)") {
            val f = Fixture()
            f.reply = MasterCallResult.Found(linkedMapOf("items" to listOf(item() + ("registrationStatus" to "ARCHIVED")), "more" to false, "evaluatedAt" to EVALUATED_AT))
            f.service.export(actorId, BusinessExportRequest(BusinessSearchCriteria(), valid), ctx) shouldBe BusinessExportResult.Unavailable("FILE_FAILED")
            f.reply = MasterCallResult.Found(linkedMapOf("items" to listOf(item()), "more" to false, "evaluatedAt" to EVALUATED_AT))
            f.failWriter = true
            f.service.export(actorId, BusinessExportRequest(BusinessSearchCriteria(), valid), ctx) shouldBe BusinessExportResult.Unavailable("FILE_FAILED")
            f.rows().map { it.substringAfterLast(";file=") } shouldBe listOf("FAILED|null", "FAILED|null")
        }
        Then("OK: MINE → the session account, limit = max-rows, file + OK audit with rows; audit failure → AuditUnavailable (no file)") {
            val f = Fixture(roles = setOf("APPROVER"))
            f.reply = MasterCallResult.Found(linkedMapOf("items" to listOf(item(), item(representative = null)), "more" to false, "evaluatedAt" to EVALUATED_AT))
            val c = BusinessSearchCriteria(displayNamePrefix = "상호", registrationStatus = "REGISTERED", contractStatus = "CONTRACT_ACTIVE", salesManager = BusinessListSalesManagerFilter.Mine, sort = "UPDATED_AT", direction = "DESC")
            val file = f.service.export(actorId, BusinessExportRequest(c, valid), ctx).shouldBeInstanceOf<BusinessExportResult.File>()
            file.rows shouldBe 2
            file.createdAt shouldBe Instant.parse("2026-11-30T03:04:05Z")
            f.calls.single() shouldBe (c.copy(salesManager = BusinessListSalesManagerFilter.Account(actorId)) to 1000)
            f.written.single().map { it.representativeNameMasked } shouldBe listOf("홍**", "")
            f.rows().single() shouldBe
                "BUSINESS_LIST_EXPORTED|OK|name=Y;nameLen=2;type=-;status=REGISTERED;from=-;to=-;ufrom=-;uto=-;contract=CONTRACT_ACTIVE;sm=MINE;sort=UPDATED_AT;dir=DESC;reason=Y;max=1000;at=$EVALUATED_AT;rows=2;file=OK|null"
            f.metrics shouldBe listOf("export:OK", "rows:2")
            f.failAudit = true
            f.service.export(actorId, BusinessExportRequest(c, valid), ctx) shouldBe BusinessExportResult.AuditUnavailable
            f.metrics.last() shouldBe "export:AUDIT_UNAVAILABLE"
        }
    }

    Given("T4-10 reason rules (400, MASTER not called, no audit)") {
        Then("absent, null or spaces only → REQUIRED; 201 code points → TOO_LONG; newline, control, DEL, a lone surrogate or a non-string → FORMAT; surrounding spaces are trimmed first") {
            val f = Fixture()
            fun code(reason: BusinessExportRequest.Reason) = f.service.export(actorId, BusinessExportRequest(BusinessSearchCriteria(), reason), ctx)
            val blanks = listOf("\u00A0", "\u2000\u2005\u200A", "\u200B", "\u3000\u3000", "\uFEFF", " \u00A0 ").map(BusinessExportRequest.Reason::Text)
            (listOf(BusinessExportRequest.Reason.Absent, BusinessExportRequest.Reason.Text(""), BusinessExportRequest.Reason.Text("   ")) + blanks).forEach {
                code(it) shouldBe BusinessExportResult.InvalidInput(listOf(BusinessFieldError("reason", "REQUIRED")))
            }
            listOf("가".repeat(201), "😀".repeat(201)).forEach { code(BusinessExportRequest.Reason.Text(it)) shouldBe BusinessExportResult.InvalidInput(listOf(BusinessFieldError("reason", "TOO_LONG"))) }
            listOf("사유\n", "\n", " \u3000\n", "사\t유", "사\u0000유", "사\u007F유", "사\uD800유", "사\uDC00유").map(BusinessExportRequest.Reason::Text).plus(BusinessExportRequest.Reason.NotText).forEach {
                withClue(it.toString()) { code(it) shouldBe BusinessExportResult.InvalidInput(listOf(BusinessFieldError("reason", "FORMAT"))) }
            }
            f.audits.shouldBeEmpty()
            f.calls.shouldBeEmpty()
            code(BusinessExportRequest.Reason.Text("  " + "가".repeat(200) + "  ")).shouldBeInstanceOf<BusinessExportResult.File>()
            code(BusinessExportRequest.Reason.Text("😀".repeat(200))).shouldBeInstanceOf<BusinessExportResult.File>()
        }
        Then("MINOR-2 a whitespace-only reason is classified as none (N) in the FORBIDDEN audit; a newline-only reason is INVALID") {
            val f = Fixture(roles = setOf("VIEWER"))
            listOf("\u3000", "\u00A0\u200B", "\n").forEach { f.service.export(actorId, BusinessExportRequest(BusinessSearchCriteria(), BusinessExportRequest.Reason.Text(it)), ctx) }
            f.rows().map { it.substringAfter(";reason=").substringBefore(';') } shouldBe listOf("N", "N", "INVALID")
        }
        Then("a condition error and a reason error together → 400 carrying only the reason field error") {
            Fixture().service.export(actorId, BusinessExportRequest(BusinessSearchCriteria(businessType = "X"), BusinessExportRequest.Reason.Absent), ctx) shouldBe
                BusinessExportResult.InvalidInput(listOf(BusinessFieldError("reason", "REQUIRED")))
        }
    }

    Given("T4-11 audit detail") {
        Then("key order is fixed; reason is only Y·N·INVALID·-; the reason text and its length never reach any audit column; no business keys are recorded (D-GOV-035); ≤ 500 chars") {
            val f = Fixture(roles = setOf("OPERATOR"))
            f.reply = MasterCallResult.Found(linkedMapOf("items" to listOf(item()), "more" to false, "evaluatedAt" to EVALUATED_AT))
            val longest = BusinessSearchCriteria(
                displayNamePrefix = "가".repeat(100), businessType = "CORPORATION", registrationStatus = "REGISTERED", createdFrom = "2026-01-01", createdTo = "2026-11-30",
                updatedFrom = "2026-01-01", updatedTo = "2026-11-30", contractStatus = "INTAKE_DOCUMENT_RECEIVED", salesManager = BusinessListSalesManagerFilter.Account(managerId),
                sort = "DISPLAY_NAME", direction = "DESC",
            )
            f.service.export(actorId, BusinessExportRequest(longest, BusinessExportRequest.Reason.Text(reasonCanary)), ctx).shouldBeInstanceOf<BusinessExportResult.File>()
            val record = f.audits.single()
            val detail = requireNotNull(record.detail)
            detail.split(';').map { it.substringBefore('=') } shouldBe listOf(
                "name", "nameLen", "type", "status", "from", "to", "ufrom", "uto", "contract", "sm", "sort", "dir", "reason", "max", "at", "rows", "file",
            )
            detail.length shouldBeLessThanOrEqual 500
            record.businessListTargets.shouldBeEmpty()
            record.targetRef shouldBe null
            record.reason shouldBe null
            listOf(record.detail, record.actorDisplayName, record.correlationId, record.remoteIp, record.targetRef, record.toString()).forEach { v ->
                withClue(v) {
                    (v ?: "") shouldNotContain reasonCanary
                    (v ?: "") shouldNotContain "reasonLen"
                }
            }
            detail shouldNotContain "=${reasonCanary.length};"
        }
    }
})

private const val EVALUATED_AT = "2026-11-30T03:00:00.000Z"
