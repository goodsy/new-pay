package com.paycore.admin.merchantops.application

import com.paycore.admin.account.application.provided.AdminRequestContext
import com.paycore.admin.account.application.provided.AdminSessionQuery
import com.paycore.admin.account.application.provided.AdminSessionView
import com.paycore.admin.audit.application.provided.AdminAuditRecorder
import com.paycore.admin.merchantops.application.provided.BusinessExportRequest
import com.paycore.admin.merchantops.application.provided.BusinessExportResult
import com.paycore.admin.merchantops.application.provided.BusinessExportUseCase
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
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.stereotype.Service
import org.springframework.transaction.PlatformTransactionManager
import java.time.Instant

/**
 * [BusinessExportUseCase] 구현(BIZ-GUIDE-ALIGN-001 §6.3·§6.4).
 *
 * MASTER 호출과 파일 생성은 DB TX 밖이고, 감사 1행은 ADMIN 로컬 TX 하나다. 감사가 커밋된 뒤에만 파일을 돌려준다.
 * 감사 detail은 목록 조건 키 + `reason`·`max`·`at`(MASTER 판정 시각)·`rows`·`file`이다. 파일에 담긴 사업자 키는 남기지 않는다(D-GOV-035).
 */
@Service
class BusinessExportService internal constructor(
    transactionManager: PlatformTransactionManager,
    sessions: AdminSessionQuery,
    recorder: AdminAuditRecorder,
    private val gateway: MasterBusinessExportGateway,
    private val exportWindow: BusinessExportWindow,
    private val readWindow: BusinessReadWindow,
    private val exportLimits: BusinessExportLimits,
    private val readLimits: BusinessReadLimits,
    private val writer: BusinessListWorkbookWriter,
    private val opsMetrics: MerchantOpsMetrics,
    private val metrics: BusinessExportMetrics,
    private val clock: () -> Instant,
) : BusinessExportUseCase {

    @Autowired
    constructor(
        transactionManager: PlatformTransactionManager,
        sessions: AdminSessionQuery,
        recorder: AdminAuditRecorder,
        gateway: MasterBusinessExportGateway,
        exportWindow: BusinessExportWindow,
        readWindow: BusinessReadWindow,
        exportLimits: BusinessExportLimits,
        readLimits: BusinessReadLimits,
        writer: BusinessListWorkbookWriter,
        opsMetrics: MerchantOpsMetrics,
        metrics: BusinessExportMetrics,
    ) : this(transactionManager, sessions, recorder, gateway, exportWindow, readWindow, exportLimits, readLimits, writer, opsMetrics, metrics, Instant::now)

    private val audit = BusinessAudit(transactionManager, sessions, recorder)

    override fun export(actorId: String, request: BusinessExportRequest, context: AdminRequestContext): BusinessExportResult {
        val view = audit.frontGate(actorId) ?: return finish(BusinessExportResult.Forbidden, FORBIDDEN_FRONT)
        val criteria = request.criteria
        val reason = BusinessExportReasonRule.classify(request.reason)
        val maxRows = exportLimits.maxRows

        fun audited(resultCode: String, outcome: BusinessExportResult, file: String = NONE, rows: Int? = null, at: String? = null): BusinessExportResult {
            val tail = listOf("reason=$reason", "max=$maxRows", "at=${at ?: NONE}", "rows=${rows ?: NONE}", "file=$file")
            val detail = (BusinessListCriteriaRules.conditionDetail(criteria) + tail).joinToString(";")
            return finish(if (audit.record(view, context, context.correlationId, ACTION, resultCode, detail, null)) outcome else BusinessExportResult.AuditUnavailable)
        }

        val scope = scopeOf(view) ?: return audited(FORBIDDEN, BusinessExportResult.Forbidden)
        val reasonErrors = BusinessExportReasonRule.fieldErrors(request.reason)
        if (!BusinessListCriteriaRules.wellFormed(criteria) || reasonErrors.isNotEmpty() || !admitsManager(scope, criteria)) {
            return finish(BusinessExportResult.InvalidInput(reasonErrors))
        }
        if (!exportWindow.admit(actorId)) {
            opsMetrics.rateLimited(EXPORT_KIND)
            return audited(RATE_LIMITED, BusinessExportResult.RateLimited(BusinessExportResult.Window.EXPORT, exportLimits.perMinute))
        }
        if (!readWindow.admit(actorId)) {
            opsMetrics.rateLimited(READ_KIND)
            return audited(RATE_LIMITED, BusinessExportResult.RateLimited(BusinessExportResult.Window.BUSINESS_READ, readLimits.businessReadsPerMinute))
        }
        val outbound = if (criteria.salesManager == BusinessListSalesManagerFilter.Mine) criteria.copy(salesManager = BusinessListSalesManagerFilter.Account(actorId)) else criteria
        val document = when (val reply = gateway.export(outbound, maxRows)) {
            is MasterCallResult.Found -> reply.document
            MasterCallResult.NotFound -> return audited(UNAVAILABLE, BusinessExportResult.Unavailable(UNEXPECTED_NOT_FOUND))
            is MasterCallResult.Unavailable -> return audited(UNAVAILABLE, BusinessExportResult.Unavailable(reply.reason))
        }
        val at = document["evaluatedAt"] as? String
        if (document["more"] == true) return audited(LIMIT_EXCEEDED, BusinessExportResult.TooLarge(maxRows), file = "TOO_LARGE", at = at)
        val createdAt = clock()
        val (bytes, rows) = workbook(document) ?: return audited(UNAVAILABLE, BusinessExportResult.Unavailable(FILE_FAILED), file = "FAILED", at = at)
        val outcome = audited(OK, BusinessExportResult.File(bytes, createdAt, rows), file = "OK", rows = rows, at = at)
        if (outcome is BusinessExportResult.File) metrics.exportedRows(rows)
        return outcome
    }

    override fun rejectMalformed(actorId: String, context: AdminRequestContext): BusinessExportResult {
        val view = audit.frontGate(actorId) ?: return finish(BusinessExportResult.Forbidden, FORBIDDEN_FRONT)
        if (scopeOf(view) != null) return finish(BusinessExportResult.InvalidInput())
        val recorded = audit.record(view, context, context.correlationId, ACTION, FORBIDDEN, MALFORMED_BODY, null)
        return finish(if (recorded) BusinessExportResult.Forbidden else BusinessExportResult.AuditUnavailable)
    }

    /** 내보내기 역할이면서 목록 조회 범위 안일 때만 범위를 돌려준다(내보내기가 목록 범위를 넓히지 않는다 — D-GOV-032). */
    private fun scopeOf(view: AdminSessionView): BusinessListViewScope? =
        view.takeIf { v -> v.roles.any { it in BusinessPermissions.EXPORT } }?.let { BusinessListViewScope.of(it) }

    private fun admitsManager(scope: BusinessListViewScope, criteria: BusinessSearchCriteria): Boolean =
        (criteria.salesManager as? BusinessListSalesManagerFilter.Account)?.let { scope.admitsManager(it.actorId) } != false

    /** MASTER 문서 → 파일 바이트와 행 수. 표기 변환·생성 실패는 null(빈 칸이나 부분 파일로 내보내지 않는다). */
    private fun workbook(document: Map<String, Any?>): Pair<ByteArray, Int>? = try {
        val rows: List<BusinessListWorkbookRow> = (document["items"] as List<*>).map {
            @Suppress("UNCHECKED_CAST")
            BusinessExportRows.row(it as Map<String, Any?>)
        }
        writer.write(BusinessExportRows.HEADER, rows) to rows.size
    } catch (e: RuntimeException) {
        log.warn("operation=business-export-file result=failed failure={}", e.javaClass.simpleName)
        null
    }

    /** [front]는 감사 없는 앞단 거절의 지표 분류(감사한 FORBIDDEN과 구분)다. */
    private fun finish(result: BusinessExportResult, front: String? = null): BusinessExportResult {
        val label = front ?: when (result) {
            is BusinessExportResult.File -> OK
            is BusinessExportResult.InvalidInput -> "INVALID_INPUT"
            BusinessExportResult.Forbidden -> FORBIDDEN
            is BusinessExportResult.RateLimited -> RATE_LIMITED
            is BusinessExportResult.TooLarge -> LIMIT_EXCEEDED
            is BusinessExportResult.Unavailable -> UNAVAILABLE
            BusinessExportResult.AuditUnavailable -> "AUDIT_UNAVAILABLE"
        }
        metrics.exported(label)
        log.info("operation=business-export result={} rows={}", label, (result as? BusinessExportResult.File)?.rows ?: NONE)
        return result
    }

    private companion object {
        val log = LoggerFactory.getLogger(BusinessExportService::class.java)
        const val ACTION = "BUSINESS_LIST_EXPORTED"
        const val MALFORMED_BODY = "body=MALFORMED;reason=-"
        const val NONE = "-"
        const val OK = "OK"
        const val FORBIDDEN = "FORBIDDEN"
        const val FORBIDDEN_FRONT = "FORBIDDEN_FRONT"
        const val RATE_LIMITED = "RATE_LIMITED"
        const val LIMIT_EXCEEDED = "LIMIT_EXCEEDED"
        const val UNAVAILABLE = "UNAVAILABLE"
        const val EXPORT_KIND = "BUSINESS_EXPORT"
        const val READ_KIND = "BUSINESS_READ"
        const val UNEXPECTED_NOT_FOUND = "UNEXPECTED_NOT_FOUND"
        const val FILE_FAILED = "FILE_FAILED"
    }
}
