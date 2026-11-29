package com.paycore.admin.merchantops.application

import com.paycore.admin.account.application.provided.AdminSessionQuery
import com.paycore.admin.account.application.provided.AdminSessionView
import org.slf4j.LoggerFactory

/**
 * 사업자 내부 담당자 화면 투영(ADMIN-BIZ-UI-FB-001 B4 — 명세 rev 0.3a §4.3·§4.7·§4.8, BR-BIZ-417·421·425). MASTER 문서(모양 검사 통과분)의 **계정 참조 원문을 지우고** ADMIN 계정 현재값
 * ([AdminSessionQuery.current] — PK 단건 비잠금 읽기, DB TX 밖)으로 바꾼다. 계정 키(`adm_…`)·`admin:` 참조는 이 필드들로 화면에 가지 않는다.
 *
 * - 상세: `business.registeredBy` → 최상위 `registrant` `{kind, name, active, operator}`, `salesManager` → `{kind, name, active, operator, since}` 또는 null.
 *   kind = `ADMIN`(계정 있음 — active = ACTIVE, operator = 현재 OPERATOR 역할) · `UNKNOWN`(계정 없음·조회 실패·옛 형식 — name null) · `DEMO_SEED`(`system:demo-seed` — §4.11) ·
 *   `SYSTEM`(그 밖 `system:*` — 등록 담당자만, 예 이관). ADMIN 아닌 kind의 name·active·operator는 null([구현 관례] — 키 집합 고정).
 * - 이력: `changes`의 `salesManager` 항목만 before/after → `{kind, name, active}` 또는 null(§4.8). 다른 항목·`actorRef`는 현행 그대로(§4.3 사실 정정 — 후속 후보).
 * - fail-safe: 표시명 조회 예외는 그 참조만 `UNKNOWN`(name null)으로 닫는다 — 상세·상세 열람 감사·이력 자체는 실패시키지 않는다(`BusinessContractProgress` 선례).
 *   투영 자체가 예상 밖이면(모양 검사 뒤라 도달하지 않음) 원 참조를 지운 `UNKNOWN`으로 닫는다(계정 키를 흘리지 않는 쪽).
 * '등록 담당자'는 기록이다 — 계정이 비활성이어도 바꾸지 않고 통제 근거로 쓰지 않는다. 영업 담당자가 비활성·역할 상실이어도 자동 해제하지 않고 표시만 한다(BR-BIZ-421).
 */
internal class BusinessInternalManagers(private val sessions: AdminSessionQuery) {

    @Suppress("UNCHECKED_CAST")
    fun detail(document: Map<String, Any?>): Map<String, Any?> {
        val names = Lookup(sessions)
        val business = document["business"] as? Map<String, Any?> ?: return document
        val out = LinkedHashMap(document)
        val registeredBy = business["registeredBy"] as? String
        out["business"] = LinkedHashMap(business).apply { remove(REGISTERED_BY) }
        out["registrant"] = try {
            person(registeredBy, names, registrant = true)
        } catch (e: RuntimeException) {
            log.warn("operation=business-internal-managers part=registrant result=unknown failure={}", e.javaClass.simpleName)
            unknown()
        }
        out[SALES_MANAGER] = (document[SALES_MANAGER] as? Map<String, Any?>)?.let { m ->
            val view = try {
                person(m["managerRef"] as? String, names, registrant = false)
            } catch (e: RuntimeException) {
                log.warn("operation=business-internal-managers part=sales-manager result=unknown failure={}", e.javaClass.simpleName)
                unknown()
            }
            LinkedHashMap(view).apply { put("since", m["since"]) }
        }
        return out
    }

    @Suppress("UNCHECKED_CAST")
    fun history(document: Map<String, Any?>): Map<String, Any?> {
        val names = Lookup(sessions)
        val items = document["items"] as? List<Map<String, Any?>> ?: return document
        return LinkedHashMap(document).apply {
            put(
                "items",
                items.map { item ->
                    val changes = item["changes"] as? List<Map<String, Any?>> ?: return@map item
                    if (changes.none { it["field"] == SALES_MANAGER }) return@map item
                    LinkedHashMap(item).apply {
                        put(
                            "changes",
                            changes.map { c ->
                                if (c["field"] != SALES_MANAGER) {
                                    c
                                } else {
                                    linkedMapOf("field" to SALES_MANAGER, "before" to historyPerson(c["before"] as? String, names), "after" to historyPerson(c["after"] as? String, names))
                                }
                            },
                        )
                    }
                },
            )
        }
    }

    private fun historyPerson(ref: String?, names: Lookup): Map<String, Any?>? {
        if (ref == null) return null
        val view = try {
            person(ref, names, registrant = false)
        } catch (e: RuntimeException) {
            log.warn("operation=business-internal-managers part=history result=unknown failure={}", e.javaClass.simpleName)
            unknown()
        }
        return linkedMapOf("kind" to view["kind"], "name" to view["name"], "active" to view["active"])
    }

    /** 참조 → 화면 값(계정 키 없음). [registrant]만 그 밖 `system:*`를 SYSTEM으로 둔다(영업 담당자 모양은 그 값을 받지 않는다). */
    private fun person(ref: String?, names: Lookup, registrant: Boolean): Map<String, Any?> = when {
        ref == null -> unknown()
        ADMIN_ACTOR.matches(ref) -> names.account(ref.removePrefix(ADMIN_PREFIX))?.let { a ->
            linkedMapOf("kind" to ADMIN, "name" to a.displayName, "active" to a.isActive, "operator" to (OPERATOR in a.roles))
        } ?: unknown()
        ref == DEMO_SEED_ACTOR -> fixed(DEMO_SEED)
        registrant && ref.startsWith(SYSTEM_PREFIX) -> fixed(SYSTEM)
        else -> unknown()
    }

    /** 한 문서 안의 같은 계정 조회는 한 번만. 조회 예외는 그 계정만 null(UNKNOWN). */
    private class Lookup(private val sessions: AdminSessionQuery) {
        private val cache = HashMap<String, AdminSessionView?>()

        fun account(actorId: String): AdminSessionView? = cache.getOrPut(actorId) {
            runCatching { sessions.current(actorId) }.onFailure { log.warn("operation=business-internal-managers result=lookup-failed failure={}", it.javaClass.simpleName) }.getOrNull()
        }
    }

    private fun fixed(kind: String): Map<String, Any?> = linkedMapOf("kind" to kind, "name" to null, "active" to null, "operator" to null)

    private fun unknown(): Map<String, Any?> = fixed(UNKNOWN)

    companion object {
        private val log = LoggerFactory.getLogger(BusinessInternalManagers::class.java)
        private const val REGISTERED_BY = "registeredBy"
        private const val SALES_MANAGER = "salesManager"
        private const val ADMIN_PREFIX = "admin:"
        private const val SYSTEM_PREFIX = "system:"
        private const val DEMO_SEED_ACTOR = "system:demo-seed"
        private const val OPERATOR = "OPERATOR"
        private const val ADMIN = "ADMIN"
        private const val UNKNOWN = "UNKNOWN"
        private const val DEMO_SEED = "DEMO_SEED"
        private const val SYSTEM = "SYSTEM"
        private val ADMIN_ACTOR = Regex("^admin:adm_[0-9A-HJKMNP-TV-Z]{26}$")
    }
}
