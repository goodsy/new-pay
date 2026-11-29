package com.paycore.admin.merchantops.adapter.web

import com.paycore.admin.merchantops.application.provided.SalesManagerAssignRequest
import com.paycore.admin.merchantops.application.provided.SalesManagerChoice
import tools.jackson.core.StreamReadFeature
import tools.jackson.databind.DeserializationFeature
import tools.jackson.databind.JsonNode
import tools.jackson.databind.json.JsonMapper

/**
 * 화면 영업 담당자 배정 본문 엄격 해석(ADMIN-BIZ-UI-FB-001 B4 — §4.5, [BusinessProfileBodyParser]와 같은 JSON 규칙): 객체 하나, 모든 key 필수
 * `{submissionId, managerRef(문자열 | null = 해제), expectedCurrent(JSON 정수 ≥ 0), reason(문자열 | null)}`, 모르는 key·중복 key·뒤따르는 토큰·자료형 강제 변환 거부.
 * `managerRef`는 이 세션의 영업 담당자 대응표([SalesManagerReferences])로만 푼다 — 못 풀면 [SalesManagerChoice.Unresolved](Use Case가 `salesManager NOT_ALLOWED`). 실패하면 null(본문 값은 넘기지 않는다).
 */
object SalesManagerBodyParser {

    private val mapper: JsonMapper = JsonMapper.builder()
        .enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
        .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
        .build()

    private val KEYS = setOf("submissionId", "managerRef", "expectedCurrent", "reason")

    fun parse(businessId: String, body: ByteArray, resolve: (String) -> String?): SalesManagerAssignRequest? = try {
        val root: JsonNode? = mapper.readTree(body)
        if (root == null || !root.isObject || root.propertyNames().toSet() != KEYS) {
            null
        } else {
            val expected = root.get("expectedCurrent")
            if (!expected.isIntegralNumber || !expected.canConvertToLong() || expected.asLong() < 0) throw Malformed()
            val manager = when (val ref = optText(root, "managerRef")) {
                null -> SalesManagerChoice.Release
                else -> resolve(ref)?.let { SalesManagerChoice.Account(it) } ?: SalesManagerChoice.Unresolved
            }
            SalesManagerAssignRequest(businessId, text(root, "submissionId"), manager, expected.asLong(), optText(root, "reason"))
        }
    } catch (_: Malformed) {
        null
    } catch (_: RuntimeException) {
        // JSON 문법·중복 key·뒤따르는 토큰(Jackson 예외) — 메시지(입력 조각 포함 가능)는 버린다.
        null
    }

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
