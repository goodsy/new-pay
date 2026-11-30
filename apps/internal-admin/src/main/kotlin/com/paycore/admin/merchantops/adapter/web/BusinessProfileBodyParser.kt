package com.paycore.admin.merchantops.adapter.web

import com.paycore.admin.merchantops.application.provided.BusinessAddressInput
import com.paycore.admin.merchantops.application.provided.BusinessCategoryInput
import com.paycore.admin.merchantops.application.provided.BusinessContactInput
import com.paycore.admin.merchantops.application.provided.BusinessProfileContent
import com.paycore.admin.merchantops.application.provided.BusinessProfileOperation
import com.paycore.admin.merchantops.application.provided.BusinessProfileRequest
import com.paycore.admin.merchantops.application.provided.BusinessRegistrationInput
import com.paycore.admin.merchantops.application.provided.BusinessRepresentativeInput
import com.paycore.admin.merchantops.application.provided.SalesManagerChoice
import tools.jackson.core.StreamReadFeature
import tools.jackson.databind.DeserializationFeature
import tools.jackson.databind.JsonNode
import tools.jackson.databind.json.JsonMapper

/**
 * 화면 사업자 명령 본문 엄격 해석(BUSINESS-PROFILE-001 §7.1 — MASTER `BusinessProfileRequestParser` 1단계(구조)와 같은 규칙): JSON 객체 하나, **모든 key 필수**(선택 값은 `null`),
 * 모르는 key·중복 key·뒤따르는 토큰·자료형 강제 변환 거부, 목록 전체 상한(대표자 5·업태+종목 20·주소 2·사업자 담당자 1 — C-19, ADMIN-BIZ-UI-FB-001 B4 D-GOV-028 ②),
 * create `registrationStatus` ∈ DRAFT·REGISTERED,
 * update·등록 완료 `version` = JSON 정수 ≥ 0. 사업자등록번호·상태는 update·등록 완료 본문에 없다(보내면 모르는 key — TBD-04). 대상 businessId는 경로 값이다.
 * 값 규칙(형식·Aggregate — §4.2·§4.3)은 Use Case(`BusinessProfileInputRules`)가 본다(역할이 형식보다 먼저 — 감사 순서). 실패하면 null(본문 원문·값은 넘기지 않는다).
 */
object BusinessProfileBodyParser {

    private val mapper: JsonMapper = JsonMapper.builder()
        .enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
        .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
        .build()

    private val PROFILE = setOf("businessType", "displayName", "registration", "representatives", "categories", "addresses", "contacts")
    private val CREATE = setOf("submissionId", "registrationStatus", "registrationNumber") + PROFILE
    private val CHANGE = setOf("submissionId", "version", "reason") + PROFILE
    private const val EVIDENCE = "evidenceRef"

    /**
     * ADMIN-BIZ-UI-FB-001 B4(§4.6): REGISTERED 생성·등록 완료의 **선택 key** `salesManagerRef`(영업 담당자 불투명 참조 — 문자열 또는 null = 지정 없음). DRAFT 생성·수정에 오면 구조 위반.
     * 참조는 호출자가 준 해석기(이 세션 대응표)로만 푼다 — 풀리지 않으면 [SalesManagerChoice.Unresolved](Use Case가 NOT_ALLOWED).
     */
    private const val SALES_MANAGER_REF = "salesManagerRef"
    private val REGISTRATION = setOf("corporateRegistrationNumber", "openingDate", "countryCode", "englishName", "phoneNumber", "email")
    private val REPRESENTATIVE = setOf("name", "representativeType")
    private val CATEGORY = setOf("categoryType", "name")
    private val ADDRESS = setOf("addressType", "postalCode", "baseAddress", "detailAddress")
    private val CONTACT = setOf("name", "email", "phoneNumber", "primary")

    /**
     * BIZ-KYC-CONTACT-001 S2(§6.2·§6.7 — MASTER `BusinessProfileRequestParser`와 같은 구조 규칙): 담당자 행의 **선택 key** `roles`(문자열 배열 — 역할 집합). 문자열 아님·같은 이름 두 번·
     * (이름이 모두 알려졌을 때) `primary` ≠ `roles ∋ PRIMARY` = 구조 위반. 모르는 이름은 값 규칙(`contacts[i].roles` FORMAT — [com.paycore.admin.merchantops.application.BusinessProfileInputRules]).
     */
    private const val ROLES = "roles"
    private val CONTACT_ROLES = listOf("PRIMARY", "CONTRACT", "SETTLEMENT", "TECHNICAL", "SECURITY")
    private val CREATE_STATUSES = setOf("DRAFT", "REGISTERED")

    // 목록 전체 상한(구조 — MASTER와 같다, C-19). 업태·종목 유형별 10 초과는 값 규칙(categories TOO_MANY — MINOR-2).
    private const val MAX_REPRESENTATIVES = 5
    private const val MAX_CATEGORIES = 20
    private const val MAX_ADDRESSES = 2
    private const val MAX_CONTACTS = 5 // BIZ-KYC-CONTACT-001 S2(D-GOV-040 ⑤ — 옛 B4 1명 대체, MASTER 구조 상한과 같다)

    /**
     * [resolveSalesManager]: 영업 담당자 불투명 참조 → 계정 키(이 세션 대응표 — 풀 수 없으면 null). 기본값은 늘 null(참조를 받지 않는 호출자 — 승인 요청 본문 등).
     */
    fun parse(operation: BusinessProfileOperation, businessId: String?, body: ByteArray, resolveSalesManager: (String) -> String? = { null }): BusinessProfileRequest? = try {
        val root: JsonNode? = mapper.readTree(body)
        if (root == null || !root.isObject) {
            null
        } else if (operation == BusinessProfileOperation.CREATE) {
            val present = root.propertyNames().toSet()
            if (present != CREATE && present != CREATE + SALES_MANAGER_REF) throw Malformed()
            val status = text(root, "registrationStatus").also { if (it !in CREATE_STATUSES) throw Malformed() }
            // DRAFT 생성 본문의 담당자 key는 구조 위반(MASTER parser와 같다 — 임시저장은 영업 담당자를 보내지 않는다).
            if (status != REGISTERED && root.has(SALES_MANAGER_REF)) throw Malformed()
            BusinessProfileRequest.Create(text(root, "submissionId"), status, text(root, "registrationNumber"), content(root), salesManager(root, resolveSalesManager))
        } else {
            // BIZ-CRIT-APPROVAL-001 BR-BIZ-391: 선택 key `evidenceRef`(없거나 null = 근거 없음 — 기존 본문 그대로). 중요정보 변경 승인 요청도 같은 모양(근거 필수는 Use Case 값 규칙).
            // ADMIN-BIZ-UI-FB-001 B4: 등록 완료만 선택 key `salesManagerRef`를 더 받는다.
            val optional = if (operation == BusinessProfileOperation.COMPLETE_REGISTRATION) setOf(EVIDENCE, SALES_MANAGER_REF) else setOf(EVIDENCE)
            val present = root.propertyNames().toSet()
            if (!present.containsAll(CHANGE) || !(present - CHANGE).all { it in optional }) throw Malformed()
            val version = root.get("version")
            if (!version.isIntegralNumber || !version.canConvertToLong() || version.asLong() < 0) throw Malformed()
            BusinessProfileRequest.Change(
                operation, requireNotNull(businessId), text(root, "submissionId"), version.asLong(), optText(root, "reason"), content(root),
                if (root.has(EVIDENCE)) optText(root, EVIDENCE) else null,
                salesManager(root, resolveSalesManager),
            )
        }
    } catch (_: Malformed) {
        null
    } catch (_: RuntimeException) {
        // JSON 문법·중복 key·뒤따르는 토큰(Jackson 예외) — 메시지(입력 조각 포함 가능)는 버린다.
        null
    }

    private fun content(root: JsonNode): BusinessProfileContent {
        val reg = exact(root.get("registration"), REGISTRATION)
        return BusinessProfileContent(
            businessType = text(root, "businessType"),
            displayName = text(root, "displayName"),
            registration = BusinessRegistrationInput(
                optText(reg, "corporateRegistrationNumber"), optText(reg, "openingDate"), text(reg, "countryCode"), optText(reg, "englishName"),
                optText(reg, "phoneNumber"), optText(reg, "email"),
            ),
            representatives = array(root.get("representatives"), MAX_REPRESENTATIVES).map { exact(it, REPRESENTATIVE).let { r -> BusinessRepresentativeInput(text(r, "name"), text(r, "representativeType")) } },
            categories = array(root.get("categories"), MAX_CATEGORIES).map { exact(it, CATEGORY).let { c -> BusinessCategoryInput(text(c, "categoryType"), text(c, "name")) } },
            addresses = array(root.get("addresses"), MAX_ADDRESSES).map {
                exact(it, ADDRESS).let { a -> BusinessAddressInput(text(a, "addressType"), text(a, "postalCode"), text(a, "baseAddress"), optText(a, "detailAddress")) }
            },
            contacts = array(root.get("contacts"), MAX_CONTACTS).map {
                val hasRoles = it.isObject && it.has(ROLES)
                exact(it, if (hasRoles) CONTACT + ROLES else CONTACT).let { c ->
                    val primary = c.get("primary").also { p -> if (!p.isBoolean) throw Malformed() }.asBoolean()
                    BusinessContactInput(text(c, "name"), text(c, "email"), text(c, "phoneNumber"), primary, if (hasRoles) roles(c.get(ROLES), primary) else null)
                }
            },
        )
    }

    /** `roles` 구조 규칙(위 [ROLES] 주석). 이름 집합이 다 알려졌을 때만 `primary`와 대조한다(모르는 이름은 값 규칙 FORMAT — MASTER와 같은 판정 순서). */
    private fun roles(node: JsonNode?, primary: Boolean): List<String> {
        val names = array(node, CONTACT_ROLES.size).map { r -> if (!r.isString) throw Malformed() else r.asString() }
        if (names.toSet().size != names.size) throw Malformed()
        if (names.all { it in CONTACT_ROLES } && ("PRIMARY" in names) != primary) throw Malformed()
        return names
    }

    /** 구조 위반 신호(제어 흐름 전용 — 스택 추적 없음). */
    private class Malformed : RuntimeException(null, null, false, false)

    /** 선택 key `salesManagerRef`: 없음·null = 지정 없음(null), 문자열 = 이 세션 대응표로 푼 결과(못 풀면 Unresolved). */
    private fun salesManager(root: JsonNode, resolve: (String) -> String?): SalesManagerChoice? {
        if (!root.has(SALES_MANAGER_REF)) return null
        val ref = optText(root, SALES_MANAGER_REF) ?: return null
        return resolve(ref)?.let { SalesManagerChoice.Account(it) } ?: SalesManagerChoice.Unresolved
    }

    private const val REGISTERED = "REGISTERED"

    private fun exact(node: JsonNode?, names: Set<String>): JsonNode {
        if (node == null || !node.isObject || node.propertyNames().toSet() != names) throw Malformed()
        return node
    }

    private fun array(node: JsonNode?, max: Int): List<JsonNode> {
        if (node == null || !node.isArray || node.size() > max) throw Malformed()
        return (0 until node.size()).map { node.get(it) }
    }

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
