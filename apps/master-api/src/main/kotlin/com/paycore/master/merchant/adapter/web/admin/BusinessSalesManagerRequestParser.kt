package com.paycore.master.merchant.adapter.web.admin

import com.paycore.master.merchant.application.provided.AdminIdempotencyKey
import com.paycore.master.merchant.application.provided.AdminRequest
import com.paycore.master.merchant.application.provided.AssignBusinessSalesManagerCommand
import com.paycore.master.merchant.domain.ActorRef
import com.paycore.master.merchant.domain.BusinessChangeReason
import com.paycore.master.merchant.domain.BusinessFieldError
import com.paycore.master.merchant.domain.BusinessId
import com.paycore.master.merchant.domain.SalesManagerRef
import tools.jackson.core.StreamReadFeature
import tools.jackson.databind.DeserializationFeature
import tools.jackson.databind.JsonNode
import tools.jackson.databind.json.JsonMapper

/**
 * 영업 담당자 배정 명령 본문 엄격 해석(ADMIN-BIZ-UI-FB-001 B4 — 명세 rev 0.3a §4.5, [ContractIntakeRequestParser]와 같은 JSON 규칙·결과 틀 [BusinessCommandParse]): 객체 하나, 모든 key 필수
 * (선택 값은 `null`), 모르는 key·중복 key·뒤따르는 토큰 거부, 자료형 강제 변환 없음.
 * - key: `idempotencyKey`·`actor`(`admin:` 접두)·`correlationId`·`businessId`·`manager`(문자열 | null = 해제)·`expectedCurrent`(정수 ≥ 0)·`reason`(문자열 | null).
 * - 구조 → `REQUEST_MALFORMED`. 값 → `BUSINESS_VALIDATION_FAILED` + fieldErrors: `manager` = ADMIN 정규형 `admin:adm_<ULID>`만(빈 값 REQUIRED, 그 밖 FORMAT —
 *   `system:demo-seed`도 FORMAT: Demo seed 경로만 쓰는 값, §4.11), `reason` = [BusinessChangeReason](카드번호 패턴 포함 — BR-BIZ-305). 응답·로그에 입력 값 없음.
 */
object BusinessSalesManagerRequestParser {

    private val mapper: JsonMapper = JsonMapper.builder()
        .enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
        .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
        .build()

    private const val ACTOR_PREFIX = "admin:"
    private val ASSIGN = setOf("idempotencyKey", "actor", "correlationId", "businessId", "manager", "expectedCurrent", "reason")
    private val BUSINESS_ID = Regex("^biz_[0-9A-HJKMNP-TV-Z]{26}$")

    fun assign(body: ByteArray): BusinessCommandParse<AssignBusinessSalesManagerCommand> = try {
        val root: JsonNode? = mapper.readTree(body)
        if (root == null || !root.isObject || root.propertyNames().toSet() != ASSIGN) {
            BusinessCommandParse.Malformed
        } else {
            parse(root)
        }
    } catch (_: Malformed) {
        BusinessCommandParse.Malformed
    } catch (_: RuntimeException) {
        // JSON 문법·중복 key·뒤따르는 토큰(Jackson 예외) — 메시지(입력 조각 포함 가능)는 버린다.
        BusinessCommandParse.Malformed
    }

    private fun parse(root: JsonNode): BusinessCommandParse<AssignBusinessSalesManagerCommand> {
        val actor = text(root, "actor")
        if (!actor.startsWith(ACTOR_PREFIX) || actor.length <= ACTOR_PREFIX.length) throw Malformed()
        val request = runCatching { AdminRequest(AdminIdempotencyKey(text(root, "idempotencyKey")), ActorRef(actor), text(root, "correlationId")) }
            .getOrElse { throw Malformed() }
        val id = text(root, "businessId").also { if (!BUSINESS_ID.matches(it)) throw Malformed() }
        val expected = root.get("expectedCurrent")
        if (expected == null || !expected.isIntegralNumber || !expected.canConvertToInt() || expected.asInt() < 0) throw Malformed()

        val errors = mutableListOf<BusinessFieldError>()
        val rawManager = optText(root, "manager")
        val manager = rawManager?.let { raw ->
            val code = BusinessProfileRequestParser.salesManagerErrorOf(raw)
            if (code != null) {
                errors += BusinessFieldError("manager", code)
                null
            } else {
                SalesManagerRef(raw)
            }
        }
        val rawReason = optText(root, "reason")
        val reason = rawReason?.let { raw ->
            val code = BusinessChangeReason.errorOf(raw)
            if (code != null) {
                errors += BusinessFieldError("reason", code)
                null
            } else {
                BusinessChangeReason(raw)
            }
        }
        if (errors.isNotEmpty()) return BusinessCommandParse.Invalid(errors.sortedBy { it.path })
        return BusinessCommandParse.Parsed(AssignBusinessSalesManagerCommand(request, BusinessId(id), manager, expected.asInt(), reason))
    }

    /** 구조 위반 신호(제어 흐름 전용 — 스택 추적 없음). */
    private class Malformed : RuntimeException(null, null, false, false)

    private fun text(node: JsonNode, name: String): String {
        val value = node.get(name)
        if (value == null || !value.isString) throw Malformed()
        return value.asString()
    }

    private fun optText(node: JsonNode, name: String): String? {
        val value = node.get(name) ?: throw Malformed()
        if (value.isNull) return null
        if (!value.isString) throw Malformed()
        return value.asString()
    }
}
