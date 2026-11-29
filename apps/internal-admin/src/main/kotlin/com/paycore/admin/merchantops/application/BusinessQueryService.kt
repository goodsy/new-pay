package com.paycore.admin.merchantops.application

import com.paycore.admin.account.application.provided.AdminRequestContext
import com.paycore.admin.account.application.provided.AdminSessionQuery
import com.paycore.admin.account.application.provided.AdminSessionView
import com.paycore.admin.audit.application.provided.AdminAuditRecorder
import com.paycore.admin.merchantops.application.provided.BusinessListSalesManagerFilter
import com.paycore.admin.merchantops.application.provided.BusinessPendingApprovals
import com.paycore.admin.merchantops.application.provided.BusinessQueryResult
import com.paycore.admin.merchantops.application.provided.BusinessQueryUseCase
import com.paycore.admin.merchantops.application.provided.BusinessSearchCriteria
import com.paycore.admin.merchantops.application.required.BusinessOpsMetrics
import com.paycore.admin.merchantops.application.required.MasterBusinessGateway
import com.paycore.admin.merchantops.application.required.MasterCallResult
import com.paycore.admin.merchantops.application.required.MerchantOpsMetrics
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.stereotype.Service
import org.springframework.transaction.PlatformTransactionManager
import java.time.Instant
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.ResolverStyle

/**
 * [BusinessQueryUseCase](BUSINESS-PROFILE-001 §7.2). 순서 = 앞단(감사 없음) → 권한 [BusinessPermissions.VIEW](D-BIZ-006 ①) → 형식(MASTER `BusinessSearchRequestParser` 규칙 복제 — 400, MASTER 미호출)
 * → 사업자 조회 창([BusinessReadWindow] — 번호 조회와 공유, m-2) → MASTER(TX 밖) → 감사(상세 `BUSINESS_VIEWED`, 목록 `BUSINESS_LIST_VIEWED` — ADMIN-BIZ-UI-FB-001 B3; 이력은 없음) → 반환.
 * - 상세(MERCHANT-FLOW-001 FLOW-1): 찾은 상세에는 '계약 진행' 섹션([BusinessContractProgress] — 키 `contractProgress`)을 붙인다. 섹션 조회 실패는 상세를 실패시키지 않는다.
 * - 상세(D-BIZ-006 ②): 개인정보 원문을 돌려주므로 **열람마다 반환 전 감사**(OK·NOT_FOUND·UNAVAILABLE), 역할 부족 `FORBIDDEN`·창 초과 `RATE_LIMITED`도 1행(열람 시도 기록). 감사 실패 →
 *   [BusinessQueryResult.AuditUnavailable](결과 미반환). targetRef = businessId(형식이 맞을 때).
 * - 목록(ADMIN-BIZ-UI-FB-001 B3 — D-GOV-028 ①·D-GOV-029 ①③, 명세 §3.4~§3.7): 대표자 원문을 돌려줄 수 있으므로 **API 호출 1회마다 감사** `BUSINESS_LIST_VIEWED`(targetRef null) —
 *   앞단 → 역할(VIEW 밖 `FORBIDDEN`, 해석 실패 본문 `body=MALFORMED`) → 형식(400 감사 없음) → 창(`RATE_LIMITED`) → MASTER(DB TX 밖) → 감사(`OK` + 반환 키 행 / `UNAVAILABLE`, ADMIN 로컬 TX 하나)
 *   → 반환. 감사 실패 = [BusinessQueryResult.AuditUnavailable](결과 미반환). detail = 고정 key=value(상호 접두는 유무·글자 수만 — 원문·digest 없음). 대표자는 [BusinessListProjection]으로
 *   역할 투영(OPERATOR·APPROVER 원문, 그 밖 마스킹)하고 원문 반환 수를 지표로 남긴다(label 없음).
 * - 이력: 감사 없음(D-MOPS-002), 창 초과는 지표 `rate_limited{kind=BUSINESS_READ}`만. 영업 담당자 배정 항목은 표시명으로 투영([BusinessInternalManagers] — ADMIN-BIZ-UI-FB-001 B4).
 * 로그: 연산·결과 분류만(상호 접두·번호·이름 없음).
 */
@Service
class BusinessQueryService internal constructor(
    transactionManager: PlatformTransactionManager,
    sessions: AdminSessionQuery,
    recorder: AdminAuditRecorder,
    private val gateway: MasterBusinessGateway,
    private val window: BusinessReadWindow,
    private val metrics: MerchantOpsMetrics,
    private val businessMetrics: BusinessOpsMetrics,
    clock: () -> Instant,
    private val pendingChanges: BusinessPendingApprovals?,
) : BusinessQueryUseCase {

    @Autowired
    constructor(
        transactionManager: PlatformTransactionManager,
        sessions: AdminSessionQuery,
        recorder: AdminAuditRecorder,
        gateway: MasterBusinessGateway,
        window: BusinessReadWindow,
        metrics: MerchantOpsMetrics,
        businessMetrics: BusinessOpsMetrics,
        pendingChanges: BusinessPendingApprovals,
    ) : this(transactionManager, sessions, recorder, gateway, window, metrics, businessMetrics, Instant::now, pendingChanges)

    private val audit = BusinessAudit(transactionManager, sessions, recorder)
    private val contractProgress = BusinessContractProgress(sessions, clock)
    private val internalManagers = BusinessInternalManagers(sessions)

    override fun search(actorId: String, criteria: BusinessSearchCriteria, context: AdminRequestContext): BusinessQueryResult {
        val view = audit.frontGate(actorId) ?: return BusinessQueryResult.Forbidden
        fun audited(resultCode: String, outcome: BusinessQueryResult, count: Int = 0, more: Boolean = false, targets: List<String> = emptyList()): BusinessQueryResult =
            if (audit.record(view, context, context.correlationId, LIST_VIEWED, resultCode, listDetail(criteria, count, more), null, targets)) outcome
            else BusinessQueryResult.AuditUnavailable

        // BIZ-GUIDE-ALIGN-001 S3-3(D-GOV-032 ⑤): 목록 VIEW(= 조회 범위)를 조건보다 먼저 본다 — 범위 밖이면 조건 값과 무관하게 403 + 감사.
        val scope = BusinessListViewScope.of(view) ?: return audited("FORBIDDEN", BusinessQueryResult.Forbidden)
        if (!wellFormed(criteria)) return BusinessQueryResult.InvalidInput
        // 풀린 담당자 계정이 조회 범위 밖이면(지금 범위는 전체라 없음 — 범위가 좁아질 때의 방어) 못 푼 참조와 같이 400(MASTER 미호출·감사 없음). 조건은 좁히기만 한다(D-GOV-032 ③).
        if ((criteria.salesManager as? BusinessListSalesManagerFilter.Account)?.let { scope.admitsManager(it.actorId) } == false) return BusinessQueryResult.InvalidInput
        if (!window.admit(actorId)) {
            metrics.rateLimited(BUSINESS_READ)
            return audited("RATE_LIMITED", BusinessQueryResult.RateLimited)
        }
        // BIZ-GUIDE-ALIGN-001 §4.3: '내 담당'은 조회자 세션 계정(화면은 계정 키를 모른다 — D-GOV-024 ②). MASTER에는 `admin:<actorId>`만 간다(gateway).
        val outbound = if (criteria.salesManager == BusinessListSalesManagerFilter.Mine) criteria.copy(salesManager = BusinessListSalesManagerFilter.Account(actorId)) else criteria
        val result = when (val reply = gateway.search(outbound)) {
            is MasterCallResult.Found -> projected(view.roles, reply.document)?.let { page ->
                val outcome = audited("OK", BusinessQueryResult.Found(page.document), page.keys.size, page.more, page.keys)
                // 원문 반환 수는 실제로 돌려줄 때만(감사 성공 뒤) 센다 — MASKED 투영은 0.
                if (outcome is BusinessQueryResult.Found) businessMetrics.listRawNamesReturned(page.rawNames)
                outcome
            } ?: audited("UNAVAILABLE", BusinessQueryResult.Unavailable(UNREADABLE))
            MasterCallResult.NotFound -> audited("UNAVAILABLE", BusinessQueryResult.Unavailable(UNEXPECTED_NOT_FOUND))
            is MasterCallResult.Unavailable -> audited("UNAVAILABLE", BusinessQueryResult.Unavailable(reply.reason))
        }
        return result.also { log.info("operation=business-search result={}", it.javaClass.simpleName) }
    }

    override fun rejectMalformedSearch(actorId: String, context: AdminRequestContext): BusinessQueryResult {
        val view = audit.frontGate(actorId) ?: return BusinessQueryResult.Forbidden
        // S3-3 리뷰 NIT-1: 목록 판정은 조회 범위 함수 하나로(search와 같은 기준).
        if (BusinessListViewScope.of(view) != null) return BusinessQueryResult.InvalidInput
        return if (audit.record(view, context, context.correlationId, LIST_VIEWED, "FORBIDDEN", MALFORMED_BODY, null)) BusinessQueryResult.Forbidden
        else BusinessQueryResult.AuditUnavailable
    }

    /** 투영된 목록 한 쪽: 화면 문서, 반환 키(응답 순서), 다음 쪽 여부, 원문으로 돌려준 비null 대표자 수. */
    private class ProjectedPage(val document: Map<String, Any?>, val keys: List<String>, val more: Boolean, val rawNames: Int)

    /** MASTER 문서(모양 검사 통과분)를 역할로 투영한다. 예상 밖 구조면 null(→ UNAVAILABLE — fail-closed). */
    private fun projected(roles: Set<String>, document: Map<String, Any?>): ProjectedPage? {
        val items = (document["items"] as? List<*>)?.map { it as? Map<*, *> ?: return null } ?: return null
        val projectedItems = items.map { item ->
            @Suppress("UNCHECKED_CAST")
            BusinessListProjection.project(roles, item as Map<String, Any?>)
        }
        val keys = items.map { it["businessId"] as? String ?: return null }
        val next = document["next"]
        return ProjectedPage(linkedMapOf("items" to projectedItems, "next" to next), keys, next != null, BusinessListProjection.rawNameCount(roles, items))
    }

    /**
     * 목록 감사 detail(명세 §3.5 — 고정 key 순서, `;` 구분 — 감사 detail 문법 `key=value(;key=value)*`): 상호 접두는 유무·code point 수만(D-GOV-029 ①), 열거·날짜·after는 형식이 맞을 때만
     * 그 값, 틀리면 `INVALID`(형식 검사 전 FORBIDDEN 행 — 입력 원문 없음), 없으면 `-`. limit 없음 = MASTER 기본 20(MASTER `BusinessSearchFilter.DEFAULT_LIMIT` 복제). count·more는 OK 외 0·N.
     * BIZ-GUIDE-ALIGN-001 §4.6(제안 BR-BIZ-449): 기존 키의 상대 순서·값은 그대로, 새 키는 `to`와 `after` 사이 — `ufrom`·`uto`(수정일), `contract`(계약 상태), `sm`(`MINE` / 풀린 계정 키
     * `adm_<ULID>` / `-` / `INVALID` = 참조 실패), `sort`·`dir`(없으면 기본 `CREATED_AT`·`DESC`). `after`는 값 커서의 **앞 사업자 키만**(뒤 조각 = 상호 원문 base64 — 감사·로그에 남기지 않는다).
     */
    private fun listDetail(c: BusinessSearchCriteria, count: Int, more: Boolean): String {
        fun token(value: String?, ok: (String) -> Boolean) = when {
            value == null -> NONE
            ok(value) -> value
            else -> INVALID
        }
        val name = c.displayNamePrefix?.let { "name=Y;nameLen=" + it.codePointCount(0, it.length) } ?: "name=N"
        val salesManager = when (val sm = c.salesManager) {
            null -> NONE
            BusinessListSalesManagerFilter.Mine -> MINE
            is BusinessListSalesManagerFilter.Account -> if (ACCOUNT_ID.matches(sm.actorId)) sm.actorId else INVALID
            BusinessListSalesManagerFilter.Unresolved -> INVALID
        }
        return listOf(
            name,
            "type=" + token(c.businessType) { it in BUSINESS_TYPES },
            "status=" + token(c.registrationStatus) { it in REGISTRATION_STATUSES },
            "from=" + token(c.createdFrom) { date(it) != null },
            "to=" + token(c.createdTo) { date(it) != null },
            "ufrom=" + token(c.updatedFrom) { date(it) != null },
            "uto=" + token(c.updatedTo) { date(it) != null },
            "contract=" + token(c.contractStatus) { it in CONTRACT_STATUSES },
            "sm=$salesManager",
            "sort=" + (c.sort?.let { if (it in SORTS) it else INVALID } ?: DEFAULT_SORT),
            "dir=" + (c.direction?.let { if (it in DIRECTIONS) it else INVALID } ?: DEFAULT_DIRECTION),
            "after=" + (c.after?.let { if (cursor(it)) it.substringBefore('.') else INVALID } ?: NONE),
            "limit=" + (c.limit?.let { if (it in 1..MAX_LIMIT) it.toString() else INVALID } ?: DEFAULT_LIMIT.toString()),
            "count=$count",
            "more=" + if (more) "Y" else "N",
        ).joinToString(";")
    }

    override fun detail(actorId: String, businessId: String, context: AdminRequestContext): BusinessQueryResult {
        val view = audit.frontGate(actorId) ?: return BusinessQueryResult.Forbidden
        val target = businessId.takeIf { BusinessAudit.BUSINESS_ID.matches(it) }
        fun audited(resultCode: String, outcome: BusinessQueryResult): BusinessQueryResult =
            if (audit.record(view, context, context.correlationId, VIEWED, resultCode, null, target)) outcome else BusinessQueryResult.AuditUnavailable

        if (view.roles.none { it in BusinessPermissions.VIEW }) return audited("FORBIDDEN", BusinessQueryResult.Forbidden)
        if (target == null) return BusinessQueryResult.InvalidInput
        if (!window.admit(actorId)) {
            metrics.rateLimited(BUSINESS_READ)
            return audited("RATE_LIMITED", BusinessQueryResult.RateLimited)
        }
        return when (val result = gateway.detail(target)) {
            // ADMIN-BIZ-UI-FB-001 B4(§4.3·§4.7): 등록·영업 담당자 원 참조를 표시명으로 바꾼다(계정 키 제거, 표시명 조회 실패는 UNKNOWN — 상세·감사는 계속).
            is MasterCallResult.Found -> audited("OK", BusinessQueryResult.Found(internalManagers.detail(withContractProgress(result.document, target, actorId))))
            MasterCallResult.NotFound -> audited("NOT_FOUND", BusinessQueryResult.NotFound)
            is MasterCallResult.Unavailable -> audited("UNAVAILABLE", BusinessQueryResult.Unavailable(result.reason))
        }.also { log.info("operation=business-detail result={}", it.javaClass.simpleName) }
    }

    override fun history(actorId: String, businessId: String, afterSeq: Long?): BusinessQueryResult {
        viewer(actorId) ?: return BusinessQueryResult.Forbidden
        val after = afterSeq ?: 0L
        if (!BusinessAudit.BUSINESS_ID.matches(businessId) || after < 0) return BusinessQueryResult.InvalidInput
        if (!window.admit(actorId)) return rateLimited()
        return when (val result = gateway.history(businessId, after)) {
            // ADMIN-BIZ-UI-FB-001 B4(§4.8 MAJOR-2): 영업 담당자 배정 항목만 계정 참조 → 표시명(다른 항목·actorRef는 현행 그대로).
            is MasterCallResult.Found -> BusinessQueryResult.Found(internalManagers.history(result.document))
            MasterCallResult.NotFound -> BusinessQueryResult.NotFound
            is MasterCallResult.Unavailable -> BusinessQueryResult.Unavailable(result.reason)
        }.also { log.info("operation=business-history result={}", it.javaClass.simpleName) }
    }

    /**
     * MERCHANT-FLOW-001 FLOW-1(Coordinator 결정 Q1 — D-FLOW-004 ④ 적용): 상세를 찾았을 때만 같은 열람 처리 안에서 MASTER '계약 진행' 섹션을 함께 부른다(DB TX 밖, 사업자 조회 창 추가 소모 없음).
     * 섹션 전용·조회별 감사는 없다 — 감사는 상세 열람 1행(`BUSINESS_VIEWED`, 반환 전)뿐이고 근거 참조 원문 열람도 그 행에 포함된다. 섹션 실패는 섹션만 `available=false`(fail-safe).
     */
    private fun withContractProgress(document: Map<String, Any?>, businessId: String, viewerActorId: String): Map<String, Any?> =
        LinkedHashMap(document).apply {
            // 표시명 조회(ADMIN 계정)·재구성 중 예외도 섹션만 불러오지 못함으로 닫는다 — 예외가 새어 상세 열람 감사 행이 빠지지 않게(로그 = 분류만).
            val raw = runCatching { gateway.contractIntakes(businessId) }.getOrElse { MasterCallResult.Unavailable(it.javaClass.simpleName) }
            val section = try {
                contractProgress.of(raw)
            } catch (e: RuntimeException) {
                log.warn("operation=business-contract-progress result=unavailable failure={}", e.javaClass.simpleName)
                BusinessContractProgress.unavailable()
            }
            put(BusinessContractProgress.KEY, section)
            // BIZ-CRIT-APPROVAL-001 §3.6·§5.1(advisory — 비권위, 권위는 MASTER 잠금 뒤 판정): 계약 이력 = 섹션의 최신 사업자 계약 있음(상태 무관), 가맹점 이력 = merchantCount(종료 포함) > 0.
            // 섹션을 읽지 못하면 null(화면은 판정 보류 — 저장은 MASTER가 판정한다).
            BusinessChangeAdvisory.of(document, raw).let { (mode, subject) ->
                put("criticalChangeMode", mode)
                put("subjectCorrection", subject)
            }
            // §5.2(m-2): 대기 표시는 사업자 조회 권한자(OPERATOR·APPROVER)에게만 — 상태·요청 시각, 내용·요청자 없음.
            put("pendingCriticalChange", runCatching { pendingChanges?.pendingFor(viewerActorId, businessId) }.getOrNull()?.let { linkedMapOf("status" to it.status, "requestedAt" to it.requestedAt) })
        }

    override fun evidence(actorId: String, businessId: String, historyId: Long, context: AdminRequestContext): BusinessQueryResult {
        val view = audit.frontGate(actorId) ?: return BusinessQueryResult.Forbidden
        val target = businessId.takeIf { BusinessAudit.BUSINESS_ID.matches(it) }
        fun audited(resultCode: String, outcome: BusinessQueryResult): BusinessQueryResult =
            if (audit.record(view, context, context.correlationId, EVIDENCE_VIEWED, resultCode, "historyId=$historyId".takeIf { historyId >= 1 }, target)) outcome
            else BusinessQueryResult.AuditUnavailable
        if (view.roles.none { it in BusinessPermissions.VIEW }) return audited("FORBIDDEN", BusinessQueryResult.Forbidden)
        if (target == null || historyId < 1) return BusinessQueryResult.InvalidInput
        if (!window.admit(actorId)) {
            metrics.rateLimited(BUSINESS_READ)
            return audited("RATE_LIMITED", BusinessQueryResult.RateLimited)
        }
        return when (val result = gateway.changeEvidence(target, historyId)) {
            is MasterCallResult.Found -> {
                // APPROVER 또는 그 저장의 요청자(MASTER 저장 행위자 — 재리뷰 nit)만.
                val mayView = APPROVER in view.roles || result.document["recordedBy"] == ACTOR_PREFIX + actorId
                if (mayView) audited("OK", BusinessQueryResult.Found(result.document)) else audited("FORBIDDEN", BusinessQueryResult.Forbidden)
            }
            MasterCallResult.NotFound -> audited("NOT_FOUND", BusinessQueryResult.NotFound)
            is MasterCallResult.Unavailable -> audited("UNAVAILABLE", BusinessQueryResult.Unavailable(result.reason))
        }.also { log.info("operation=business-change-evidence result={}", it.javaClass.simpleName) }
    }

    /** 앞단 + 조회 권한(감사 없음 — 이력). */
    private fun viewer(actorId: String): AdminSessionView? = audit.frontGate(actorId)?.takeIf { v -> v.roles.any { it in BusinessPermissions.VIEW } }

    private fun rateLimited(): BusinessQueryResult {
        metrics.rateLimited(BUSINESS_READ)
        return BusinessQueryResult.RateLimited
    }

    /**
     * MASTER `BusinessSearchRequestParser` 값 규칙 복제(§6.2 — 모든 필드 선택, 상호 접두 = 상호 문자 규칙, KST 날짜 from ≤ to, limit 1..50). BIZ-GUIDE-ALIGN-001 S2: 정렬·방향은 짝으로,
     * 수정일 기간은 최초 저장일과 같은 규칙, 계약 상태 10값, 영업 담당자 참조 풀림(계정 키 형식), `after`는 MASTER 값 커서 **모양만**([cursor] — 불투명, 정렬 일치·값 해독은 MASTER가 본다).
     */
    private fun wellFormed(c: BusinessSearchCriteria): Boolean {
        if (c.displayNamePrefix != null && !BusinessProfileInputRules.displayNameWellFormed(c.displayNamePrefix)) return false
        if (c.businessType != null && c.businessType !in BUSINESS_TYPES) return false
        if (c.registrationStatus != null && c.registrationStatus !in REGISTRATION_STATUSES) return false
        if (c.after != null && !cursor(c.after)) return false
        if (c.limit != null && c.limit !in 1..MAX_LIMIT) return false
        if ((c.sort == null) != (c.direction == null)) return false
        if (c.sort != null && c.sort !in SORTS) return false
        if (c.direction != null && c.direction !in DIRECTIONS) return false
        if (c.contractStatus != null && c.contractStatus !in CONTRACT_STATUSES) return false
        when (val sm = c.salesManager) {
            null, BusinessListSalesManagerFilter.Mine -> Unit
            is BusinessListSalesManagerFilter.Account -> if (!ACCOUNT_ID.matches(sm.actorId)) return false
            BusinessListSalesManagerFilter.Unresolved -> return false
        }
        return ordered(c.createdFrom, c.createdTo) && ordered(c.updatedFrom, c.updatedTo)
    }

    private fun ordered(fromText: String?, toText: String?): Boolean {
        val from = fromText?.let { date(it) ?: return false }
        val to = toText?.let { date(it) ?: return false }
        return from == null || to == null || !from.isAfter(to)
    }

    /** MASTER 값 커서 모양(BIZ-GUIDE-ALIGN-001 §4.2 — 정규식 + 전체 길이 ≤ 1,024 따로). */
    private fun cursor(value: String): Boolean = value.length <= CURSOR_MAX_LENGTH && CURSOR.matches(value)

    private fun date(value: String): LocalDate? =
        value.takeIf { DATE_TEXT.matches(it) }?.let { runCatching { LocalDate.parse(it, DATE) }.getOrNull() }

    private companion object {
        val log = LoggerFactory.getLogger(BusinessQueryService::class.java)
        const val VIEWED = "BUSINESS_VIEWED"
        const val LIST_VIEWED = "BUSINESS_LIST_VIEWED"
        const val MALFORMED_BODY = "body=MALFORMED"
        const val NONE = "-"
        const val INVALID = "INVALID"
        const val UNREADABLE = "RESPONSE_UNREADABLE"
        const val DEFAULT_LIMIT = 20
        const val EVIDENCE_VIEWED = "BUSINESS_CHANGE_EVIDENCE_VIEWED"
        const val APPROVER = "APPROVER"
        const val ACTOR_PREFIX = "admin:"
        const val BUSINESS_READ = "BUSINESS_READ"
        const val UNEXPECTED_NOT_FOUND = "UNEXPECTED_NOT_FOUND"
        const val MAX_LIMIT = 50
        val BUSINESS_TYPES = setOf("INDIVIDUAL", "CORPORATION")
        val REGISTRATION_STATUSES = setOf("DRAFT", "REGISTERED", "INACTIVE")
        val DATE_TEXT = Regex("^[0-9]{4}-[0-9]{2}-[0-9]{2}$")
        const val MINE = "MINE"
        const val DEFAULT_SORT = "CREATED_AT"
        const val DEFAULT_DIRECTION = "DESC"
        val SORTS = setOf("CREATED_AT", "UPDATED_AT", "DISPLAY_NAME")
        val DIRECTIONS = setOf("ASC", "DESC")

        /** MASTER `BusinessListContractStatus` 값 복제(목록 '계약 상태' 칸과 같은 값 — BIZ-GUIDE-ALIGN-001 §4.3). */
        val CONTRACT_STATUSES = setOf(
            "NONE", "INTAKE_CONSULTING", "INTAKE_DOCUMENT_RECEIVED", "INTAKE_COMPLETED", "INTAKE_REJECTED", "CONTRACT_NOT_YET_EFFECTIVE", "CONTRACT_ACTIVE",
            "CONTRACT_SUSPENDED", "CONTRACT_TERMINATED", "CONTRACT_EXPIRED",
        )
        val ACCOUNT_ID = Regex("^adm_[0-9A-HJKMNP-TV-Z]{26}$")

        /** MASTER 값 커서 모양(앞 고정부 37자 + 987 = 1,024자 — MASTER 전체 상한과 같다, r2 ③). */
        val CURSOR = Regex("^biz_[0-9A-HJKMNP-TV-Z]{26}\\.1\\.[CUN]\\.[AD]\\.[A-Za-z0-9_-]{1,987}$")
        const val CURSOR_MAX_LENGTH = 1_024
        val DATE: DateTimeFormatter = DateTimeFormatter.ofPattern("uuuu-MM-dd").withResolverStyle(ResolverStyle.STRICT)
    }
}
