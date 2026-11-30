package com.paycore.admin.merchantops

import com.paycore.admin.account.application.provided.AdminSessionPolicy
import com.paycore.admin.account.application.provided.AdminSessionQuery
import com.paycore.admin.account.application.provided.AdminSessionView
import com.paycore.admin.merchantops.adapter.integration.MasterResponseShape
import com.paycore.admin.merchantops.application.BusinessInternalManagers
import io.kotest.assertions.withClue
import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldNotContain
import tools.jackson.databind.json.JsonMapper
import java.time.Duration

/**
 * ADMIN-BIZ-UI-FB-001 B4 내부 담당자 투영(명세 rev 0.3a §4.3·§4.7·§4.8 — 순수, 골든 v3 문서 + 대역 계정 조회):
 * - T4-07: `registrant` 변환 표 전 경우(관리자 계정 있음·없음·조회 실패 / `system:demo-seed` / 그 밖 `system:*` / 옛 형식), 원 참조 `registeredBy` 제거, 영업 담당자 `{kind,name,active,operator,since}`,
 *   투영 결과 직렬화에 계정 키(`adm_`·`admin:`) 0건.
 * - T4-12: 배정 운영자 비활성 → `active=false`, 역할 상실 → `operator=false`(배정 값 자체는 그대로 — 자동 해제 없음).
 * - T4-18: 이력의 `salesManager` 항목만 before/after → `{kind,name,active}`(조회 실패 name null), 그 행 유래 `adm_`·`admin:` 0건, 다른 행의 `actorRef`는 MASTER 문서 그대로.
 */
class BusinessInternalManagersSpec : BehaviorSpec({

    val json = JsonMapper.builder().build()
    // 기대값 변경(BIZ-KYC-CONTACT-001 S2 — D-GOV-040 ⑤⑥): MASTER 현재 응답 = 골든 v5(상세 업무 담당자 roles).
    val golden = json.readTree(requireNotNull(javaClass.getResourceAsStream("/contracts/business-profile-response-shapes-v5.golden.json")).readAllBytes())
    @Suppress("UNCHECKED_CAST")
    fun read(name: String, shape: MasterResponseShape, edit: (tools.jackson.databind.node.ObjectNode) -> Unit = {}): Map<String, Any?> =
        shape.read((golden.get(name).deepCopy() as tools.jackson.databind.node.ObjectNode).also(edit)) as Map<String, Any?>
    val registrantId = "adm_01JC00000000000000000000V1"
    val managerId = "adm_01JC00000000000000000000S1"

    class Accounts {
        val views = mutableMapOf<String, AdminSessionView>()
        val failing = mutableSetOf<String>()
        val calls = mutableListOf<String>()
        val query = object : AdminSessionQuery {
            override fun current(actorId: String): AdminSessionView? {
                calls += actorId
                if (actorId in failing) throw IllegalStateException("injected lookup failure")
                return views[actorId]
            }
            override fun policy() = AdminSessionPolicy(Duration.ofMinutes(1), Duration.ofMinutes(1), Duration.ofMinutes(1), Duration.ofMinutes(1))
        }
    }
    fun view(id: String, name: String, status: String = "ACTIVE", roles: Set<String> = setOf("OPERATOR")) = AdminSessionView(id, name, status, 1, 1, roles)

    Given("T4-07 detail registrant mapping (§4.3 표)") {
        Then("admin account found → ADMIN with name/active/operator; registeredBy is removed from business; no account key anywhere in the projected new fields") {
            val a = Accounts().also { it.views[registrantId] = view(registrantId, "등록 이"); it.views[managerId] = view(managerId, "영업 김") }
            val out = BusinessInternalManagers(a.query).detail(read("detail", MasterResponseShape.BUSINESS_DETAIL))
            out["registrant"] shouldBe mapOf("kind" to "ADMIN", "name" to "등록 이", "active" to true, "operator" to true)
            (out["business"] as Map<*, *>).containsKey("registeredBy") shouldBe false
            out["salesManager"] shouldBe mapOf("kind" to "ADMIN", "name" to "영업 김", "active" to true, "operator" to true, "since" to "2026-11-17T01:00:00.000Z")
            out["latestAssignmentSeq"] shouldBe 1L
            out["salesManagerRequired"] shouldBe true
            json.writeValueAsString(mapOf("r" to out["registrant"], "s" to out["salesManager"], "b" to out["business"])).let { listOf("adm_", "admin:").forEach { k -> it shouldNotContain k } }
        }
        Then("account missing or lookup failure → UNKNOWN name null (the detail itself still projects); demo seed → DEMO_SEED; other system:* → SYSTEM; legacy → UNKNOWN") {
            fun registrantOf(ref: String, accounts: Accounts = Accounts()) = BusinessInternalManagers(accounts.query).detail(
                read("detail", MasterResponseShape.BUSINESS_DETAIL) { (it.get("business") as tools.jackson.databind.node.ObjectNode).put("registeredBy", ref) },
            )["registrant"]
            val unknown = mapOf("kind" to "UNKNOWN", "name" to null, "active" to null, "operator" to null)
            registrantOf(registrantId) shouldBe unknown
            registrantOf(registrantId, Accounts().also { it.failing += registrantId }) shouldBe unknown
            registrantOf("system:demo-seed") shouldBe mapOf("kind" to "DEMO_SEED", "name" to null, "active" to null, "operator" to null)
            registrantOf("system:migration") shouldBe mapOf("kind" to "SYSTEM", "name" to null, "active" to null, "operator" to null)
            listOf("legacy-user", "admin:someone", "merchant:mer_x").forEach { ref -> withClue(ref) { registrantOf(ref) shouldBe unknown } }
        }
        Then("T4-12 the assigned operator is suspended / lost OPERATOR → active=false / operator=false (assignment kept, shown for re-assignment)") {
            val suspended = Accounts().also { it.views[managerId] = view(managerId, "영업 김", status = "SUSPENDED") }
            (BusinessInternalManagers(suspended.query).detail(read("detail", MasterResponseShape.BUSINESS_DETAIL))["salesManager"] as Map<*, *>).let {
                listOf(it["kind"], it["name"], it["active"], it["operator"]) shouldBe listOf("ADMIN", "영업 김", false, true)
            }
            val lost = Accounts().also { it.views[managerId] = view(managerId, "영업 김", roles = setOf("VIEWER")) }
            (BusinessInternalManagers(lost.query).detail(read("detail", MasterResponseShape.BUSINESS_DETAIL))["salesManager"] as Map<*, *>).let {
                listOf(it["active"], it["operator"]) shouldBe listOf(true, false)
            }
        }
        Then("sales manager demo seed → DEMO_SEED with since; none → null; a lookup failure → UNKNOWN with since") {
            val demo = BusinessInternalManagers(Accounts().query).detail(
                read("detail", MasterResponseShape.BUSINESS_DETAIL) { (it.get("salesManager") as tools.jackson.databind.node.ObjectNode).put("managerRef", "system:demo-seed") },
            )
            demo["salesManager"] shouldBe mapOf("kind" to "DEMO_SEED", "name" to null, "active" to null, "operator" to null, "since" to "2026-11-17T01:00:00.000Z")
            BusinessInternalManagers(Accounts().query).detail(read("detail", MasterResponseShape.BUSINESS_DETAIL) { it.putNull("salesManager") })["salesManager"] shouldBe null
            (BusinessInternalManagers(Accounts().also { it.failing += managerId }.query).detail(read("detail", MasterResponseShape.BUSINESS_DETAIL))["salesManager"] as Map<*, *>)
                .let { listOf(it["kind"], it["name"], it["since"]) shouldBe listOf("UNKNOWN", null, "2026-11-17T01:00:00.000Z") }
        }
    }

    Given("T4-18 history projection (§4.8)") {
        Then("only salesManager entries become {kind,name,active}; that row carries no adm_/admin:; other rows (incl. actorRef) are untouched; one lookup per account") {
            val a = Accounts().also { it.views[managerId] = view(managerId, "영업 김", status = "SUSPENDED") }
            val doc = read("history", MasterResponseShape.BUSINESS_HISTORY) { h ->
                val items = h.get("items") as tools.jackson.databind.node.ArrayNode
                val entry = items.get(3).get("changes").get(0) as tools.jackson.databind.node.ObjectNode
                entry.put("before", "admin:$managerId")
            }
            val out = BusinessInternalManagers(a.query).history(doc)
            @Suppress("UNCHECKED_CAST")
            val items = out["items"] as List<Map<String, Any?>>
            items[3]["changes"] shouldBe listOf(
                mapOf("field" to "salesManager", "before" to mapOf("kind" to "ADMIN", "name" to "영업 김", "active" to false), "after" to mapOf("kind" to "ADMIN", "name" to "영업 김", "active" to false)),
            )
            json.writeValueAsString(items[3]["changes"]).let { listOf("adm_", "admin:").forEach { k -> it shouldNotContain k } }
            // 다른 행·actorRef(현행 — §4.3 사실 정정)는 MASTER 문서 그대로.
            @Suppress("UNCHECKED_CAST")
            val original = doc["items"] as List<Map<String, Any?>>
            (items.indices - 3).forEach { i -> withClue(i) { items[i] shouldBe original[i] } }
            items[3]["actorRef"] shouldBe "admin:adm_01JC00000000000000000000V1"
            a.calls shouldBe listOf(managerId)
        }
        Then("lookup failure → name null; demo seed → DEMO_SEED; null stays null; the history itself never fails") {
            val failing = Accounts().also { it.failing += managerId }
            @Suppress("UNCHECKED_CAST")
            val items = BusinessInternalManagers(failing.query).history(read("history", MasterResponseShape.BUSINESS_HISTORY))["items"] as List<Map<String, Any?>>
            items[3]["changes"] shouldBe listOf(mapOf("field" to "salesManager", "before" to null, "after" to mapOf("kind" to "UNKNOWN", "name" to null, "active" to null)))
            @Suppress("UNCHECKED_CAST")
            val demo = BusinessInternalManagers(Accounts().query).history(
                read("history", MasterResponseShape.BUSINESS_HISTORY) { h -> ((h.get("items") as tools.jackson.databind.node.ArrayNode).get(3).get("changes").get(0) as tools.jackson.databind.node.ObjectNode).put("after", "system:demo-seed") },
            )["items"] as List<Map<String, Any?>>
            (demo[3]["changes"] as List<*>).single().let { (it as Map<*, *>)["after"] } shouldBe mapOf("kind" to "DEMO_SEED", "name" to null, "active" to null)
        }
    }
})
