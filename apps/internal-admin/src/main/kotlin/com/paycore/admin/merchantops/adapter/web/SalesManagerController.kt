package com.paycore.admin.merchantops.adapter.web

import com.paycore.admin.account.application.provided.AdminRequestContext
import com.paycore.admin.merchantops.application.provided.BusinessSalesManagerUseCase
import io.micrometer.core.instrument.MeterRegistry
import jakarta.servlet.http.HttpServletRequest
import org.springframework.http.CacheControl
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
 * 사업자 영업 담당자(ADMIN-BIZ-UI-FB-001 B4 — 명세 rev 0.3a §4.5, D-GOV-028 ②). 세션 + CSRF(보안 체인), 모두 `no-store`.
 * - 후보 `GET /api/sales-managers?purpose=REGISTRATION|ASSIGN|LIST_FILTER`(필수 — 없거나 다르면 400; LIST_FILTER = 사업자 목록 영업 담당자 조건 — BIZ-GUIDE-ALIGN-001 §4.3): REGISTRATION·ASSIGN은 활성 OPERATOR 조회자만,
 *   LIST_FILTER는 사업자 목록 조회 범위(활성 OPERATOR·APPROVER — S3-3, D-GOV-032)만(아니면 403). 응답 `{"items":[{"ref","displayName","self"}],"truncated"}` —
 *   계정 키 대신 이 세션의 **그 쓰임새 전용** 대응표([SalesManagerReferences.Purpose] — 계약 담당자 대응표와도, 다른 쓰임새와도 다른 속성, 응답마다 새로 발급해 그 쓰임새의 옛 참조만 무효 —
 *   B4 리뷰 MINOR-2) 불투명 참조. 로그인 이름·이메일·역할·상태 없음.
 * - 배정 `POST /api/businesses/{businessId}/sales-manager`: 본문 [SalesManagerBodyParser](참조는 ASSIGN 대응표로만) → Use Case. 응답 [BusinessCommandResponses](사업자 명령과 같은 모양 — 화면은 성공 뒤 상세를 다시 읽는다).
 *   읽기 전 거절(감사 없음): JSON이 아니면 415, 16 KiB 초과 413.
 */
@RestController
class SalesManagerController(
    private val salesManagers: BusinessSalesManagerUseCase,
    private val references: SalesManagerReferences,
    private val registry: MeterRegistry,
) {

    @GetMapping("/api/sales-managers")
    fun candidates(authentication: Authentication, request: HttpServletRequest, @RequestParam(required = false) purpose: String?): ResponseEntity<out Any> {
        val scope = SalesManagerReferences.Purpose.entries.firstOrNull { it.name == purpose }
            ?: return ResponseEntity.badRequest().cacheControl(CacheControl.noStore()).body(mapOf("error" to "INVALID_INPUT"))
        // BIZ-GUIDE-ALIGN-001 S3-3(D-GOV-032 ④): 목록 조건 후보는 목록 조회 범위(OPERATOR·APPROVER), 등록·배정 후보는 OPERATOR 전용 — 권한을 쓰임새마다 따로 판정한다.
        val candidates = (if (scope == SalesManagerReferences.Purpose.LIST_FILTER) salesManagers.listFilterCandidates(authentication.name) else salesManagers.candidates(authentication.name))
            ?: return ResponseEntity.status(HttpStatus.FORBIDDEN).cacheControl(CacheControl.noStore()).body(mapOf("error" to "FORBIDDEN"))
        val refs = references.issue(request.getSession(true), scope, candidates.candidates.map { it.actorId })
        val items = candidates.candidates.zip(refs).map { (c, ref) -> linkedMapOf<String, Any>("ref" to ref, "displayName" to c.displayName, "self" to c.self) }
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(linkedMapOf("items" to items, "truncated" to candidates.truncated))
    }

    @PostMapping("/api/businesses/{businessId}/sales-manager")
    fun assign(@PathVariable businessId: String, authentication: Authentication, request: HttpServletRequest): ResponseEntity<out Any> {
        if (!isJson(request.contentType)) return rejectBody(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "UNSUPPORTED_MEDIA_TYPE")
        if (request.contentLengthLong > BusinessCommandController.MAX_BODY_BYTES) return rejectBody(HttpStatus.CONTENT_TOO_LARGE, "REQUEST_TOO_LARGE")
        val body = request.inputStream.readNBytes(BusinessCommandController.MAX_BODY_BYTES + 1)
        if (body.size > BusinessCommandController.MAX_BODY_BYTES) return rejectBody(HttpStatus.CONTENT_TOO_LARGE, "REQUEST_TOO_LARGE")
        val context = AdminRequestContext(UUID.randomUUID().toString(), request.remoteAddr?.take(REMOTE_IP_MAX))
        // 담당자 참조는 **이 세션**의 배정용(ASSIGN) 대응표로만 푼다(다른 세션·만료·옛 목록·등록용 참조·계약 담당자 참조 → Unresolved → 400 NOT_ALLOWED).
        val parsed = SalesManagerBodyParser.parse(businessId, body) { ref -> references.resolve(request.getSession(false), SalesManagerReferences.Purpose.ASSIGN, ref) }
        return BusinessCommandResponses.of(
            if (parsed == null) salesManagers.rejectMalformed(authentication.name, businessId, context) else salesManagers.assign(authentication.name, parsed, context),
        )
    }

    private fun isJson(contentType: String?): Boolean =
        contentType != null && runCatching { MediaType.APPLICATION_JSON.equalsTypeAndSubtype(MediaType.parseMediaType(contentType)) }.getOrDefault(false)

    private fun rejectBody(status: HttpStatus, code: String): ResponseEntity<Any> {
        registry.counter(BusinessQueryController.BODY_REJECTED_METRIC, "reason", if (status == HttpStatus.UNSUPPORTED_MEDIA_TYPE) code else "TOO_LARGE").increment()
        return BusinessCommandResponses.error(status, code)
    }

    private companion object {
        const val REMOTE_IP_MAX = 45
    }
}
