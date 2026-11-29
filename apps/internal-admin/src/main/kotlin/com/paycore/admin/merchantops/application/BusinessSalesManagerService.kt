package com.paycore.admin.merchantops.application

import com.paycore.admin.account.application.provided.ActiveOperatorQuery
import com.paycore.admin.account.application.provided.AdminRequestContext
import com.paycore.admin.account.application.provided.AdminSessionQuery
import com.paycore.admin.account.application.provided.AdminSessionView
import com.paycore.admin.audit.application.provided.AdminAuditRecorder
import com.paycore.admin.merchantops.application.provided.BusinessFieldError
import com.paycore.admin.merchantops.application.provided.BusinessProfileResult
import com.paycore.admin.merchantops.application.provided.BusinessSalesManagerUseCase
import com.paycore.admin.merchantops.application.provided.SalesManagerAssignRequest
import com.paycore.admin.merchantops.application.provided.SalesManagerCandidate
import com.paycore.admin.merchantops.application.provided.SalesManagerCandidates
import com.paycore.admin.merchantops.application.provided.SalesManagerChoice
import com.paycore.admin.merchantops.application.required.BusinessOpsMetrics
import com.paycore.admin.merchantops.application.required.MasterBusinessCommandResult
import com.paycore.admin.merchantops.application.required.MasterSalesManagerCommand
import com.paycore.admin.merchantops.application.required.MasterSalesManagerGateway
import com.paycore.admin.merchantops.application.required.MerchantOpsLimits
import com.paycore.admin.merchantops.application.required.MerchantOpsMetrics
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service
import org.springframework.transaction.PlatformTransactionManager

/**
 * [BusinessSalesManagerUseCase](ADMIN-BIZ-UI-FB-001 B4 — 명세 rev 0.3a §4.5). 순서·결과 분류·감사는 사업자 명령([BusinessProfileService])·계약 접수 건 명령([ContractIntakeCommandService])과 같다.
 * - 감사 action `BUSINESS_SALES_MANAGER_ASSIGN`, detail `sub=<8>;replayed;rejection;expected=<n>;manager=ASSIGN|RELEASE;reason=PRESENT|ABSENT` — 계정 키·표시명·사유 원문 없음(원문은 MASTER 이력).
 * - MASTER 본문: `businessId`·`manager`(`admin:adm_…` | null)·`expectedCurrent`·`reason`. 성공 reference가 보낸 사업자가 아니면 결과 불명(`REFERENCE_MISMATCH`).
 * - 결과 불명(Unknown·RetrySameKey)은 효과 유무를 단정하지 않는다 — 화면은 같은 submissionId로 다시 보낸다(MASTER 저장 결과 재생, T4-15). 다른 키 재시도는 MASTER가
 *   `BUSINESS_SALES_MANAGER_CHANGED`(순번이 이미 올라감) 또는 `…_UNCHANGED`(같은 담당자)로 닫는다.
 * 금융 효과 없음(권리·Snapshot·정산 무관 — MASTER는 Outbox를 쓰지 않는다). 로그: 연산·결과 분류·상관 ID만.
 */
@Service
class BusinessSalesManagerService(
    transactionManager: PlatformTransactionManager,
    private val sessions: AdminSessionQuery,
    recorder: AdminAuditRecorder,
    private val operators: ActiveOperatorQuery,
    private val gateway: MasterSalesManagerGateway,
    limits: MerchantOpsLimits,
    private val metrics: MerchantOpsMetrics,
    private val businessMetrics: BusinessOpsMetrics,
) : BusinessSalesManagerUseCase {

    private val audit = BusinessAudit(transactionManager, sessions, recorder)
    /** 이 명령 전용 분 단위 창(자기 계수기 — 사업자 명령·계약 접수 창과 공유하지 않는다). 한도 값만 `registrations-per-minute` 설정과 같다(Demo 값 — 운영값 아님, 리뷰 NIT-3). */
    private val window = ActorMinuteWindows({ limits.registrationsPerMinute })

    override fun candidates(viewerActorId: String): SalesManagerCandidates? {
        val viewer = sessions.current(viewerActorId) ?: return null
        if (!viewer.isActive || viewer.roles.none { it in BusinessPermissions.SALES_MANAGER }) return null
        return activeOperatorsFor(viewer) { true }
    }

    override fun listFilterCandidates(viewerActorId: String): SalesManagerCandidates? {
        val viewer = sessions.current(viewerActorId) ?: return null
        // D-GOV-032 ②④: 목록 조회 범위의 함수(역할 분기 아님) — 범위 밖이면 403, 범위가 담당자를 거르면 후보도 거른다.
        val scope = BusinessListViewScope.of(viewer) ?: return null
        return activeOperatorsFor(viewer, scope::admitsManager)
    }

    /**
     * 활성 OPERATOR 후보(본인 표시). 잘려서 본인이 빠진 경우에만 본인을 맨 앞에 더한다(계약 담당자 후보와 같은 규칙) — 단, 본인이 배정 대상(OPERATOR)이고 [admits]가 받을 때만
     * (APPROVER는 영업 담당자가 될 수 없다 — 본인 담당은 '내 담당'으로 고른다).
     */
    private fun activeOperatorsFor(viewer: AdminSessionView, admits: (String) -> Boolean): SalesManagerCandidates {
        val page = operators.activeOperators()
        val listed = page.operators.filter { admits(it.actorId) }.map { SalesManagerCandidate(it.actorId, it.displayName, it.actorId == viewer.actorId) }
        val selfEligible = OPERATOR in viewer.roles && admits(viewer.actorId)
        val withSelf = if (listed.any { it.self } || !selfEligible) listed else listOf(SalesManagerCandidate(viewer.actorId, viewer.displayName, true)) + listed
        return SalesManagerCandidates(withSelf, page.truncated)
    }

    override fun assign(actorId: String, request: SalesManagerAssignRequest, context: AdminRequestContext): BusinessProfileResult {
        val view = audit.frontGate(actorId) ?: return finish("FORBIDDEN", BusinessProfileResult.Forbidden, context.correlationId)
        val pre = PreDetail(request)
        fun reject(resultCode: String, outcome: BusinessProfileResult) = finish(
            resultCode,
            if (audit.record(view, context, context.correlationId, ACTION, resultCode, pre.text(), pre.target)) outcome else BusinessProfileResult.AuditUnavailable,
            context.correlationId,
        )

        if (view.roles.none { it in BusinessPermissions.SALES_MANAGER }) return reject("FORBIDDEN", BusinessProfileResult.Forbidden)
        if (!wellFormed(request)) return finish(INVALID_INPUT, BusinessProfileResult.InvalidInput(), context.correlationId)
        val reasonErrors = request.reason?.let { BusinessProfileInputRules.reasonError(it) }?.let { listOf(BusinessFieldError("reason", it)) }.orEmpty()
        val errors = reasonErrors + SalesManagerEligibility.errors(sessions, request.manager)
        if (errors.isNotEmpty()) return finish(INVALID_INPUT, BusinessProfileResult.InvalidInput(errors.sortedBy { it.path }), context.correlationId)
        if (window.tryReserve(actorId) == null) {
            metrics.rateLimited(RATE_KIND)
            return reject("RATE_LIMITED", BusinessProfileResult.RateLimited)
        }
        val correlationId = CORRELATION_PREFIX + request.submissionId
        if (!audit.record(view, context, correlationId, ACTION, "REQUESTED", pre.text(), pre.target)) {
            return finish(AUDIT_UNAVAILABLE, BusinessProfileResult.AuditUnavailable, correlationId)
        }

        val result = checkedReference(request, gateway.assignSalesManager(command(actorId, request, correlationId)))

        val (resultCode, outcome) = classify(result)
        val decided = result as? MasterBusinessCommandResult.Decided
        if (!audit.record(view, context, correlationId, ACTION, resultCode, pre.text(replayed = decided?.replayed, rejection = decided?.rejection), pre.target)) {
            return finish(AUDIT_UNAVAILABLE, BusinessProfileResult.AuditUnavailable, correlationId)
        }
        when (result) {
            is MasterBusinessCommandResult.Invalid -> {
                businessMetrics.ruleDrift(MASTER_OPERATION)
                log.warn("operation=business-sales-manager correlationId={} result=BUSINESS_VALIDATION_FAILED errors={}", correlationId, result.fieldErrors.size)
            }
            is MasterBusinessCommandResult.RetrySameKey, is MasterBusinessCommandResult.Unknown -> {
                metrics.commandUnknown(MASTER_OPERATION)
                log.warn("operation=business-sales-manager requestId={} correlationId={} result={} reason={}", context.correlationId, correlationId, resultCode, reason(result))
            }
            else -> Unit
        }
        return finish(resultCode, outcome, correlationId)
    }

    override fun rejectMalformed(actorId: String, businessId: String?, context: AdminRequestContext): BusinessProfileResult {
        val view = audit.frontGate(actorId) ?: return finish("FORBIDDEN", BusinessProfileResult.Forbidden, context.correlationId)
        if (view.roles.any { it in BusinessPermissions.SALES_MANAGER }) return finish(INVALID_INPUT, BusinessProfileResult.InvalidInput(), context.correlationId)
        val target = businessId?.takeIf { BusinessAudit.BUSINESS_ID.matches(it) }
        val audited = audit.record(view, context, context.correlationId, ACTION, "FORBIDDEN", null, target)
        return finish("FORBIDDEN", if (audited) BusinessProfileResult.Forbidden else BusinessProfileResult.AuditUnavailable, context.correlationId)
    }

    private fun wellFormed(request: SalesManagerAssignRequest): Boolean =
        BusinessProfileInputRules.SUBMISSION_ID.matches(request.submissionId) && BusinessAudit.BUSINESS_ID.matches(request.businessId) &&
            request.expectedCurrent in 0..Int.MAX_VALUE.toLong()

    private fun command(actorId: String, request: SalesManagerAssignRequest, correlationId: String): MasterSalesManagerCommand {
        check(ACCOUNT_ID.matches(actorId)) { "session actor id format" }
        // C-4: 계정별 이름공간(사업자 명령과 같은 형식, 63자) — 같은 submissionId 재전송 = 같은 MASTER 키.
        val key = "mo1.${actorId.removePrefix(ACCOUNT_PREFIX)}.${request.submissionId}"
        val manager = when (val m = request.manager) {
            is SalesManagerChoice.Account -> SalesManagerEligibility.masterRef(m)
            SalesManagerChoice.Release -> null
            SalesManagerChoice.Unresolved -> error("an unresolved manager is rejected before the call")
        }
        return MasterSalesManagerCommand(key, ACTOR_PREFIX + actorId, correlationId, request.businessId, manager, request.expectedCurrent.toInt(), request.reason)
    }

    private fun checkedReference(request: SalesManagerAssignRequest, result: MasterBusinessCommandResult): MasterBusinessCommandResult {
        if (result !is MasterBusinessCommandResult.Decided || !result.succeeded) return result
        return if (result.reference == request.businessId) result else MasterBusinessCommandResult.Unknown(REFERENCE_MISMATCH)
    }

    private fun classify(result: MasterBusinessCommandResult): Pair<String, BusinessProfileResult> = when (result) {
        is MasterBusinessCommandResult.Decided ->
            (if (result.succeeded) "OK" else "REJECTED") to BusinessProfileResult.Decided(if (result.succeeded) SUCCEEDED else REJECTED, result.reference, result.rejection, result.replayed)
        is MasterBusinessCommandResult.Invalid -> INVALID_INPUT to BusinessProfileResult.InvalidInput(result.fieldErrors)
        MasterBusinessCommandResult.KeyReused -> "KEY_REUSED" to BusinessProfileResult.KeyReused
        is MasterBusinessCommandResult.Busy -> "BUSY" to BusinessProfileResult.MasterBusy
        is MasterBusinessCommandResult.RetrySameKey -> OUTCOME_UNKNOWN to BusinessProfileResult.RetrySameKey
        is MasterBusinessCommandResult.Unknown -> OUTCOME_UNKNOWN to BusinessProfileResult.OutcomeUnknown
    }

    private fun reason(result: MasterBusinessCommandResult): String = when (result) {
        is MasterBusinessCommandResult.RetrySameKey -> result.reason
        is MasterBusinessCommandResult.Unknown -> result.reason
        else -> "-"
    }

    private fun finish(resultCode: String, outcome: BusinessProfileResult, correlationId: String): BusinessProfileResult {
        metrics.command(MASTER_OPERATION, if (outcome == BusinessProfileResult.AuditUnavailable) AUDIT_UNAVAILABLE else resultCode)
        log.info("operation=business-sales-manager correlationId={} result={}", correlationId, outcome.javaClass.simpleName)
        return outcome
    }

    /** 감사에 남겨도 되는 값만(형식이 맞을 때만 — 계정 키·표시명·사유 원문 없음). */
    private class PreDetail(request: SalesManagerAssignRequest) {
        private val sub = request.submissionId.takeIf { BusinessProfileInputRules.SUBMISSION_ID.matches(it) }?.take(SUB_PREFIX)
        private val tail: List<String> = listOfNotNull(
            request.expectedCurrent.takeIf { it in 0..Int.MAX_VALUE.toLong() }?.let { "expected=$it" },
            "manager=" + if (request.manager == SalesManagerChoice.Release) "RELEASE" else "ASSIGN",
            "reason=" + if (request.reason == null) "ABSENT" else "PRESENT",
        )
        val target: String? = request.businessId.takeIf { BusinessAudit.BUSINESS_ID.matches(it) }

        fun text(replayed: Boolean? = null, rejection: String? = null): String =
            (listOfNotNull(sub?.let { "sub=$it" }, replayed?.let { "replayed=$it" }, rejection?.let { "rejection=$it" }) + tail).joinToString(";")
    }

    private companion object {
        val log = LoggerFactory.getLogger(BusinessSalesManagerService::class.java)
        const val ACTION = "BUSINESS_SALES_MANAGER_ASSIGN"
        const val MASTER_OPERATION = "AssignBusinessSalesManager"
        const val ACCOUNT_PREFIX = "adm_"
        val ACCOUNT_ID = Regex("^adm_[0-9A-HJKMNP-TV-Z]{26}$")
        const val ACTOR_PREFIX = "admin:"
        const val CORRELATION_PREFIX = "mos."
        const val INVALID_INPUT = "INVALID_INPUT"
        const val AUDIT_UNAVAILABLE = "AUDIT_UNAVAILABLE"
        const val OUTCOME_UNKNOWN = "OUTCOME_UNKNOWN"
        const val REFERENCE_MISMATCH = "REFERENCE_MISMATCH"
        const val SUCCEEDED = "SUCCEEDED"
        const val REJECTED = "REJECTED"
        const val RATE_KIND = "SALES_MANAGER"
        const val SUB_PREFIX = 8
        /** 영업 담당자가 될 수 있는 역할(BR-BIZ-418 — [SalesManagerEligibility]와 같은 판정). */
        const val OPERATOR = "OPERATOR"
    }
}
