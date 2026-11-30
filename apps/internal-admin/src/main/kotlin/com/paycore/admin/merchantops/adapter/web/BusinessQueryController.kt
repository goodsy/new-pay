package com.paycore.admin.merchantops.adapter.web

import com.paycore.admin.account.application.provided.AdminRequestContext
import com.paycore.admin.merchantops.application.BusinessExportFileName
import com.paycore.admin.merchantops.application.provided.BusinessExportResult
import com.paycore.admin.merchantops.application.provided.BusinessExportUseCase
import com.paycore.admin.merchantops.application.provided.BusinessLookupUseCase
import com.paycore.admin.merchantops.application.provided.BusinessQueryResult
import com.paycore.admin.merchantops.application.provided.BusinessQueryUseCase
import io.micrometer.core.instrument.MeterRegistry
import jakarta.servlet.http.HttpServletRequest
import org.springframework.http.CacheControl
import org.springframework.http.ContentDisposition
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.http.ResponseEntity
import org.springframework.security.core.Authentication
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import java.util.UUID

/**
 * 화면 사업자 조회(BUSINESS-PROFILE-001 §7.1 — BIZ-3). 세션 + CSRF(보안 체인), 모두 `no-store`, 오류 본문 `{"error":"<CODE>"}`만(입력 값 없음).
 * 검색·번호 조회는 POST 본문(번호·상호 접두가 URL·접근 로그·브라우저 기록에 남지 않게 — C-6). 읽기 전 거절(감사 없음 — Q-MOPS-08): JSON이 아닌 Content-Type 415
 * `UNSUPPORTED_MEDIA_TYPE`(본문을 읽지 않는다), 16 KiB 초과 413 `REQUEST_TOO_LARGE`(상한 + 1바이트까지만 읽는다).
 * 200 = MASTER 문서(모양 검사 통과분 — 화면은 `businessId`를 그리지 않는다; 목록은 ADMIN-BIZ-UI-FB-001 B3 대표자 역할 투영 `representativeName`·`representativeNameView`) / 400 `INVALID_INPUT` / 403 `FORBIDDEN` / 404 `BUSINESS_NOT_FOUND` / 429 `RATE_LIMITED` /
 * 503 `MASTER_UNAVAILABLE`·`AUDIT_UNAVAILABLE`(원인 분류는 응답에 넣지 않는다).
 */
@RestController
class BusinessQueryController(
    private val query: BusinessQueryUseCase,
    private val lookups: BusinessLookupUseCase,
    private val registry: MeterRegistry,
    private val salesManagers: SalesManagerReferences,
    private val exports: BusinessExportUseCase,
) {

    @PostMapping("/api/businesses/searches")
    fun search(authentication: Authentication, request: HttpServletRequest): ResponseEntity<out Any> {
        val body = readBody(request) ?: return rejectedBody(request)
        // BIZ-GUIDE-ALIGN-001 §4.3: 영업 담당자 참조는 **이 세션**의 목록 조건 전용(LIST_FILTER) 대응표로만 푼다(등록·배정 참조·만료·옛 목록 → Unresolved → 400).
        val criteria = BusinessSearchBodyParser.parse(body) { ref -> salesManagers.resolve(request.getSession(false), SalesManagerReferences.Purpose.LIST_FILTER, ref) }
            ?: return respond(query.rejectMalformedSearch(authentication.name, context(request)))
        return respond(query.search(authentication.name, criteria, context(request)))
    }

    /**
     * 사업자 목록 마스킹 엑셀 내려받기(BIZ-GUIDE-ALIGN-001 §6.3). 영업 담당자 참조는 이 세션의 목록 조건 대응표로만 푼다.
     * 200은 xlsx 바이트(`attachment`, 파일 이름은 생성 시각만, `no-store`), 오류는 JSON이다.
     */
    @PostMapping("/api/businesses/exports")
    fun export(authentication: Authentication, request: HttpServletRequest): ResponseEntity<out Any> {
        val body = readBody(request) ?: return rejectedBody(request)
        val parsed = BusinessSearchBodyParser.parseExport(body) { ref -> salesManagers.resolve(request.getSession(false), SalesManagerReferences.Purpose.LIST_FILTER, ref) }
            ?: return respondExport(exports.rejectMalformed(authentication.name, context(request)))
        return respondExport(exports.export(authentication.name, parsed, context(request)))
    }

    /** 합친 MERCHANT-BIZ-LOOKUP-001: 단일 목적 endpoint — 413·415 뒤 모든 본문이 시도(해석 실패도 감사 `brn=INVALID`, BIZ-LOOKUP C-5). */
    @PostMapping("/api/businesses/registration-number-lookups")
    fun lookup(authentication: Authentication, request: HttpServletRequest): ResponseEntity<out Any> {
        val body = readBody(request) ?: return rejectedBody(request)
        return respond(lookups.lookup(authentication.name, BusinessSearchBodyParser.lookupNumber(body), context(request)))
    }

    @GetMapping("/api/businesses/{businessId}")
    fun detail(@PathVariable businessId: String, authentication: Authentication, request: HttpServletRequest): ResponseEntity<out Any> =
        respond(query.detail(authentication.name, businessId, context(request)))

    @GetMapping("/api/businesses/{businessId}/history")
    fun history(@PathVariable businessId: String, @RequestParam(required = false) after: String?, authentication: Authentication): ResponseEntity<out Any> {
        val afterSeq = when {
            after == null -> null
            SEQ.matches(after) -> after.toLongOrNull() ?: return error(HttpStatus.BAD_REQUEST, "INVALID_INPUT")
            else -> return error(HttpStatus.BAD_REQUEST, "INVALID_INPUT")
        }
        return respond(query.history(authentication.name, businessId, afterSeq))
    }

    /** BIZ-CRIT-APPROVAL-001 R3-m2: 1인 경로 선택 근거 원문(APPROVER·그 저장 요청자만 — 조회마다 감사). */
    @GetMapping("/api/businesses/{businessId}/change-evidence/{historyId}")
    fun changeEvidence(@PathVariable businessId: String, @PathVariable historyId: String, authentication: Authentication, request: HttpServletRequest): ResponseEntity<out Any> {
        val id = historyId.takeIf { SEQ.matches(it) }?.toLongOrNull() ?: return error(HttpStatus.BAD_REQUEST, "INVALID_INPUT")
        return respond(query.evidence(authentication.name, businessId, id, context(request)))
    }

    /** 읽기 전 거절(415·413)이면 null — 호출자가 [rejectedBody]로 응답한다. */
    private fun readBody(request: HttpServletRequest): ByteArray? {
        if (!isJson(request.contentType) || request.contentLengthLong > MAX_BODY_BYTES) return null
        val body = request.inputStream.readNBytes(MAX_BODY_BYTES + 1)
        return body.takeIf { it.size <= MAX_BODY_BYTES }
    }

    private fun rejectedBody(request: HttpServletRequest): ResponseEntity<Any> {
        val unsupported = !isJson(request.contentType)
        registry.counter(BODY_REJECTED_METRIC, "reason", if (unsupported) "UNSUPPORTED_MEDIA_TYPE" else "TOO_LARGE").increment()
        return if (unsupported) error(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "UNSUPPORTED_MEDIA_TYPE") else error(HttpStatus.CONTENT_TOO_LARGE, "REQUEST_TOO_LARGE")
    }

    private fun respond(result: BusinessQueryResult): ResponseEntity<out Any> = when (result) {
        is BusinessQueryResult.Found -> ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(result.document)
        BusinessQueryResult.InvalidInput -> error(HttpStatus.BAD_REQUEST, "INVALID_INPUT")
        BusinessQueryResult.Forbidden -> error(HttpStatus.FORBIDDEN, "FORBIDDEN")
        BusinessQueryResult.NotFound -> error(HttpStatus.NOT_FOUND, "BUSINESS_NOT_FOUND")
        BusinessQueryResult.RateLimited -> error(HttpStatus.TOO_MANY_REQUESTS, "RATE_LIMITED")
        BusinessQueryResult.AuditUnavailable -> error(HttpStatus.SERVICE_UNAVAILABLE, "AUDIT_UNAVAILABLE")
        is BusinessQueryResult.Unavailable -> error(HttpStatus.SERVICE_UNAVAILABLE, "MASTER_UNAVAILABLE")
    }

    private fun respondExport(result: BusinessExportResult): ResponseEntity<out Any> = when (result) {
        is BusinessExportResult.File -> ResponseEntity.ok()
            .contentType(MediaType.parseMediaType(BusinessExportFileName.CONTENT_TYPE))
            .contentLength(result.bytes.size.toLong())
            .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(BusinessExportFileName.of(result.createdAt)).build().toString())
            .cacheControl(CacheControl.noStore())
            .header(HttpHeaders.PRAGMA, "no-cache")
            .header(NOSNIFF_HEADER, "nosniff")
            .body(result.bytes)
        is BusinessExportResult.InvalidInput -> errorBody(
            HttpStatus.BAD_REQUEST,
            linkedMapOf<String, Any>("error" to "INVALID_INPUT").apply {
                if (result.fieldErrors.isNotEmpty()) put("fieldErrors", result.fieldErrors.map { linkedMapOf("path" to it.path, "code" to it.code) })
            },
        )
        BusinessExportResult.Forbidden -> errorBody(HttpStatus.FORBIDDEN, mapOf("error" to "FORBIDDEN"))
        is BusinessExportResult.RateLimited ->
            errorBody(HttpStatus.TOO_MANY_REQUESTS, linkedMapOf("error" to "RATE_LIMITED", "window" to result.window.name, "perMinute" to result.perMinute))
        is BusinessExportResult.TooLarge -> errorBody(HttpStatus.UNPROCESSABLE_CONTENT, linkedMapOf("error" to "EXPORT_TOO_LARGE", "maxRows" to result.maxRows))
        is BusinessExportResult.Unavailable -> errorBody(HttpStatus.SERVICE_UNAVAILABLE, mapOf("error" to "UNAVAILABLE"))
        BusinessExportResult.AuditUnavailable -> errorBody(HttpStatus.SERVICE_UNAVAILABLE, mapOf("error" to "AUDIT_UNAVAILABLE"))
    }

    private fun errorBody(status: HttpStatus, body: Map<String, Any>): ResponseEntity<Any> =
        ResponseEntity.status(status).contentType(MediaType.APPLICATION_JSON).cacheControl(CacheControl.noStore()).body(body)

    private fun isJson(contentType: String?): Boolean =
        contentType != null && runCatching { MediaType.APPLICATION_JSON.equalsTypeAndSubtype(MediaType.parseMediaType(contentType)) }.getOrDefault(false)

    private fun error(status: HttpStatus, code: String): ResponseEntity<Any> = ResponseEntity.status(status).cacheControl(CacheControl.noStore()).body(mapOf("error" to code))

    private fun context(request: HttpServletRequest) = AdminRequestContext(UUID.randomUUID().toString(), request.remoteAddr?.take(REMOTE_IP_MAX))

    companion object {
        /** 검색·번호 조회 본문 상한 — Demo 값(MASTER 채널 16 KiB와 같다, 운영값 아님). */
        const val MAX_BODY_BYTES = 16 * 1024

        /** 내용을 읽지 않고 거절한 사업자 본문 수(감사 없음). label `reason` = TOO_LARGE·UNSUPPORTED_MEDIA_TYPE. */
        const val BODY_REJECTED_METRIC = "paycore.admin.merchant_ops.business_body_rejected"
        private val SEQ = Regex("^[0-9]{1,19}$")
        private const val REMOTE_IP_MAX = 45
        private const val NOSNIFF_HEADER = "X-Content-Type-Options"
    }
}
