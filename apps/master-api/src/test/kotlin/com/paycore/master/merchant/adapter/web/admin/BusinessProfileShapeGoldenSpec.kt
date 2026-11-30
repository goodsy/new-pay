package com.paycore.master.merchant.adapter.web.admin

import com.paycore.master.merchant.application.provided.BusinessContractSummary
import com.paycore.master.merchant.application.provided.BusinessDetailView
import com.paycore.master.merchant.application.provided.BusinessDirectoryItem
import com.paycore.master.merchant.application.provided.BusinessDirectoryPage
import com.paycore.master.merchant.application.provided.BusinessHistoryEntry
import com.paycore.master.merchant.application.provided.BusinessHistoryPage
import com.paycore.master.merchant.application.provided.BusinessListCursor
import com.paycore.master.merchant.application.provided.BusinessListSort
import com.paycore.master.merchant.application.provided.BusinessListSortDirection
import com.paycore.master.merchant.application.provided.BusinessSummary
import com.paycore.master.merchant.domain.BusinessFieldError
import com.paycore.master.merchant.domain.BusinessId
import com.paycore.master.merchant.domain.BusinessFieldErrorCode
import io.kotest.assertions.withClue
import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldNotContain
import tools.jackson.databind.JsonNode
import tools.jackson.databind.json.JsonMapper
import java.time.Instant
import java.time.LocalDate

/**
 * BUSINESS-PROFILE-001 §6.8(BIZ-2 골든 — 교차 배치 계약): 고정 Demo 값 view를 응답 Map 생성기 [BusinessProfileJson]으로 만들고 기본 `JsonMapper`(관리 채널 `AdminChannelResponses`와 같은
 * 빌더 호출)로 직렬화한 **압축 JSON 문자열**이 골든 `business-profile-response-shapes-v5.golden.json`(BIZ-KYC-CONTACT-001 S2 — v4·v3·v2는 보존)의 항목을 같은 mapper로 다시 직렬화한 문자열과 같다(키 순서·값 비교).
 * 항목: 목록·번호 조회 찾음/못 찾음·상세·이력·명령 성공·재생·중복 거절(existing)·다른 거절·400 fieldErrors(정확히 10개 — 값은 모두 Demo 값, 운영값 아님). 실제 HTTP 응답의 키 구조가 이 골든과 같음은 BusinessProfileApiSpec이 확인한다.
 * **ADMIN 사본은 BIZ-3에서 바이트 동일로 추가한다**(`apps/internal-admin/src/test/resources/contracts/` — ADMIN `MasterResponseShape` 해석, MERCHANT-CODE-001 §1.5 교훈). 이 골든을 바꾸면
 * 그 사본도 함께 바꾼다.
 */
class BusinessProfileShapeGoldenSpec : BehaviorSpec({

    val mapper = JsonMapper.builder().build()
    fun resource(name: String): JsonNode = mapper.readTree(BusinessProfileShapeGoldenSpec::class.java.getResource("/contracts/$name")!!.readText(Charsets.UTF_8))
    // BIZ-GUIDE-ALIGN-001 S2·S3(한 배포 단위 — 골든 v4 하나): 목록 `next` 값 커서, 번호 조회 항목·중복 existing `merchantCount`. v2·v3 파일은 바이트 그대로 보존만 한다(읽기 대조용).
    // 기대값 변경(BIZ-KYC-CONTACT-001 S2 — D-GOV-040 ⑤⑥, 추가형): 현재 계약 = v5(상세 contacts[].roles·담당자 2명). v4는 바이트 그대로 보존(읽기 대조용).
    val golden: JsonNode = resource("business-profile-response-shapes-v5.golden.json")
    val v4: JsonNode = resource("business-profile-response-shapes-v4.golden.json")
    val v3: JsonNode = resource("business-profile-response-shapes-v3.golden.json")
    fun same(produced: Map<String, Any?>, key: String) = mapper.writeValueAsString(produced) shouldBe mapper.writeValueAsString(golden.get(key))
    fun at(text: String) = Instant.parse(text)
    val id = "biz_01JC0000000000000000000001"
    val name = "DEMO 사업자 (운영값 아님)"
    val operator = "admin:adm_01JC00000000000000000000V1"
    val salesManager = "admin:adm_01JC00000000000000000000S1"
    // 기대값 변경(BIZ-GUIDE-ALIGN-001 S3 T3-04 — 추가형): 요약에 가맹점 수(종료 포함 — 제안 BR-BIZ-450).
    val summary = BusinessSummary(id, name, "0000000000", "REGISTERED", 1)

    Given("§6.8 fixed Demo views serialized by the MASTER response generator") {
        Then("BRN-UNMASK-001 M-1: the contract is v2 (registrationNumber); the v1 golden is gone — MASTER fixes only the current version (golden 관례: 생산자는 현재 버전만)") {
            BusinessProfileShapeGoldenSpec::class.java.getResource("/contracts/business-profile-response-shapes-v1.golden.json") shouldBe null
            mapper.writeValueAsString(golden) shouldNotContain "registrationNumberMasked"
        }
        Then("ADMIN-BIZ-UI-FB-001 B3 T3-02 (D-GOV-028 ①): the contract is v3 — list items carry representativeName (raw); the v2 file is kept unchanged (old key) and no longer read") {
            val v2 = mapper.readTree(BusinessProfileShapeGoldenSpec::class.java.getResource("/contracts/business-profile-response-shapes-v2.golden.json")!!.readText(Charsets.UTF_8))
            v2.get("list").get("items").get(0).has("representativeNameMasked") shouldBe true
            mapper.writeValueAsString(v3) shouldNotContain "representativeNameMasked"
            v3.get("list").get("items").get(0).get("representativeName").asString() shouldBe "DEMO 대표"
            // v2 → v3: B3은 목록 대표자 키 하나, B4(ADMIN-BIZ-UI-FB-001 §4.7·§4.8 — 같은 v3에 묶음, 명세 §3.3)는 상세 추가 키와 이력 추가 항목만 바꾼다(그 밖 모양 동일).
            v3.propertyNames().toList().filter { it !in setOf("list", "detail", "history") }.forEach { key -> withClue(key) { v3.get(key) shouldBe v2.get(key) } }
        }
        Then("ADMIN-BIZ-UI-FB-001 B4 (§4.7·§4.8): v3 detail = v2 detail + registeredBy·salesManager·latestAssignmentSeq·salesManagerRequired (additive), history = v2 items + salesManager / migration items") {
            val v2 = mapper.readTree(BusinessProfileShapeGoldenSpec::class.java.getResource("/contracts/business-profile-response-shapes-v2.golden.json")!!.readText(Charsets.UTF_8))
            v3.get("detail").propertyNames().toList() shouldBe v2.get("detail").propertyNames().toList() + listOf("salesManager", "latestAssignmentSeq", "salesManagerRequired")
            v3.get("detail").get("business").propertyNames().toList() shouldBe v2.get("detail").get("business").propertyNames().toList() + "registeredBy"
            v2.get("detail").propertyNames().forEach { key ->
                if (key != "business") withClue(key) { v3.get("detail").get(key) shouldBe v2.get("detail").get(key) }
            }
            v3.get("detail").get("salesManager").propertyNames().toList() shouldBe listOf("managerRef", "assignmentSeq", "since")
            val items = v3.get("history").get("items")
            (0 until v2.get("history").get("items").size()).forEach { i -> items.get(i) shouldBe v2.get("history").get("items").get(i) }
            (0 until items.size()).map { items.get(it).get("changeType").asString() }.takeLast(2) shouldBe listOf("BusinessSalesManagerAssigned", "BusinessContactsConsolidated")
        }

        Then("BIZ-GUIDE-ALIGN-001 T2-08·T3-04: v4 = v3 except list.next (value cursor) and merchantCount after registrationStatus in the lookup item and the duplicate existing; v3·v2 files are kept") {
            fun text(node: JsonNode) = mapper.writeValueAsString(node)
            v3.propertyNames().toList() shouldBe v4.propertyNames().toList()
            v4.propertyNames().toList().filter { it !in setOf("list", "lookupFound", "duplicateRejected") }.forEach { key -> withClue(key) { text(v4.get(key)) shouldBe text(v3.get(key)) } }
            text(v4.get("list").get("items")) shouldBe text(v3.get("list").get("items"))
            v3.get("list").get("next").asString() shouldBe "biz_01JC0000000000000000000000"
            v4.get("list").get("next").asString() shouldBe "biz_01JC0000000000000000000000.1.C.D.MTc5MTUxMTIwMDAwMA" // base64url("1791511200000") = 2026-10-09T02:00:00Z
            v4.get("lookupFound").get("items").get(0).propertyNames().toList() shouldBe
                listOf("businessId", "businessName", "registrationNumber", "registrationStatus", "merchantCount", "businessContractStatus")
            v3.get("lookupFound").get("items").get(0).propertyNames().toList() shouldBe listOf("businessId", "businessName", "registrationNumber", "registrationStatus", "businessContractStatus")
            v3.get("duplicateRejected").get("existing").has("merchantCount") shouldBe false
            text(v4.get("lookupNotFound")) shouldBe text(v3.get("lookupNotFound"))
        }

        Then("BIZ-KYC-CONTACT-001 T2-06 (§6.8): v5 = v4 except detail.contacts (roles added after primary, a second contact); v4 is kept") {
            fun text(node: JsonNode) = mapper.writeValueAsString(node)
            golden.propertyNames().toList() shouldBe v4.propertyNames().toList()
            golden.propertyNames().toList().filter { it != "detail" }.forEach { key -> withClue(key) { text(golden.get(key)) shouldBe text(v4.get(key)) } }
            golden.get("detail").propertyNames().toList() shouldBe v4.get("detail").propertyNames().toList()
            golden.get("detail").propertyNames().toList().filter { it != "contacts" }.forEach { key -> withClue(key) { text(golden.get("detail").get(key)) shouldBe text(v4.get("detail").get(key)) } }
            val contacts = golden.get("detail").get("contacts")
            contacts.size() shouldBe 2
            contacts.get(0).propertyNames().toList() shouldBe v4.get("detail").get("contacts").get(0).propertyNames().toList() + "roles"
            text(contacts.get(0).get("roles")) shouldBe "[\"PRIMARY\"]"
            text(contacts.get(1).get("roles")) shouldBe "[\"CONTRACT\",\"SETTLEMENT\"]"
        }

        Then("NIT-1 the golden holds exactly the ten §6.8 shapes (no extra or missing top-level key)") {
            golden.propertyNames().toList() shouldBe listOf(
                "list", "lookupFound", "lookupNotFound", "detail", "history", "commandSucceeded", "commandReplayed", "duplicateRejected", "otherRejected", "validationFailed",
            )
        }

        Then("list (12 item keys — B2 adds contractSummary·createdAt, next), lookup found / not found (same shape) and detail equal the golden") {
            same(
                BusinessProfileJson.directory(
                    BusinessDirectoryPage(
                        listOf(
                            // 기대값 변경(ADMIN-BIZ-UI-FB-001 B2 — 사용자 Demo 검토, 추가형·완화 아님): 항목에 '계약 상태' `contractSummary`(kind·status)와 '최초 저장일' `createdAt`.
                            // 기대값 변경(ADMIN-BIZ-UI-FB-001 B3 — D-GOV-028 ①, v3): 목록 대표자 = 원문(`representativeName`).
                            BusinessDirectoryItem(
                                id, name, "0000000000", "INDIVIDUAL", "REGISTERED", "NOT_CHECKED", "DEMO 대표", 1, 1,
                                BusinessContractSummary(BusinessContractSummary.Kind.CONTRACT, "ACTIVE"), at("2026-11-17T00:30:00Z"), at("2026-11-17T01:00:00Z"),
                            ),
                            BusinessDirectoryItem(
                                "biz_01JC0000000000000000000000", "DEMO 옛 사업자", "9999999999", null, "DRAFT", "NOT_CHECKED", null, 0, 0,
                                BusinessContractSummary.NONE, at("2026-10-09T02:00:00Z"), at("2026-10-09T02:00:00Z"),
                            ),
                        ),
                        // 기대값 변경(BIZ-GUIDE-ALIGN-001 §4.2 T2-08 — 골든 v4): next = 값 커서(마지막 항목의 사업자 키 + 기본 정렬 최초 저장일 내림차순 + 그 행의 최초 저장일 UTC ms).
                        BusinessListCursor(
                            BusinessId("biz_01JC0000000000000000000000"), BusinessListSort.CREATED_AT, BusinessListSortDirection.DESC,
                            BusinessListCursor.Key.At(at("2026-10-09T02:00:00Z")),
                        ),
                    ),
                ),
                "list",
            )
            // FLOW-2d: 고정 Demo 계약 상태(ACTIVE).
            same(BusinessProfileJson.lookup(listOf(summary)) { "ACTIVE" }, "lookupFound")
            same(BusinessProfileJson.lookup(emptyList()) { null }, "lookupNotFound")
            same(
                BusinessProfileJson.detail(
                    BusinessDetailView(
                        BusinessDetailView.BusinessBlock(
                            id, name, "0000000000", "INDIVIDUAL", "REGISTERED", "NOT_CHECKED", "ACTIVE", 0, at("2026-11-17T01:00:00Z"), at("2026-11-17T01:00:00Z"), 1,
                            operator,
                        ),
                        BusinessDetailView.RegistrationBlock(null, LocalDate.parse("2026-01-01"), "KR", null, "0200000000", null),
                        listOf(BusinessDetailView.Representative("DEMO 대표", "SOLE")),
                        listOf(BusinessDetailView.Category("BUSINESS_TYPE", "DEMO 업태"), BusinessDetailView.Category("BUSINESS_ITEM", "DEMO 종목")),
                        listOf(BusinessDetailView.Address("REGISTERED", "00000", "DEMO 주소 (운영값 아님)", null)),
                        // 기대값 변경(BIZ-KYC-CONTACT-001 S2 — D-GOV-040 ⑤⑥, v5): 업무 담당자 2명·역할(정규 순서).
                        listOf(
                            BusinessDetailView.Contact("DEMO 담당", "demo@paycore.test", "01000000000", true, listOf("PRIMARY")),
                            BusinessDetailView.Contact("DEMO 정산", "settle@paycore.test", "01000000001", false, listOf("CONTRACT", "SETTLEMENT")),
                        ),
                        // 기대값 변경(ADMIN-BIZ-UI-FB-001 B4 §4.7 — 추가형): 현재 영업 담당자·최신 배정 순번·필수 표시.
                        BusinessDetailView.SalesManager(salesManager, 1, at("2026-11-17T01:00:00Z")), 1, true,
                    ),
                ),
                "detail",
            )
        }

        Then("history (seq, changeType, actorRef, occurredAt, reason, changes — stored masked values, nextAfter) equals the golden") {
            same(
                BusinessProfileJson.history(
                    BusinessHistoryPage(
                        listOf(
                            BusinessHistoryEntry(
                                41, "BusinessCreated", operator, at("2026-11-17T01:00:00Z"), null,
                                listOf(
                                    linkedMapOf("field" to "displayName", "after" to name),
                                    linkedMapOf("field" to "representatives", "added" to listOf(linkedMapOf("name" to "D******", "type" to "SOLE", "order" to 1L))),
                                ),
                            ),
                            BusinessHistoryEntry(
                                42, "BusinessProfileUpdated", operator, at("2026-11-17T02:00:00Z"), "DEMO 상호 정정",
                                listOf(
                                    linkedMapOf("field" to "displayName", "before" to name, "after" to "DEMO 사업자"),
                                    linkedMapOf(
                                        "field" to "contacts",
                                        "ended" to listOf(
                                            linkedMapOf("name" to "D******", "email" to "d***@p***.test", "phoneNumber" to "****0000", "primary" to true, "order" to 1L),
                                        ),
                                        "added" to emptyList<Any>(),
                                    ),
                                ),
                            ),
                            // 기대값 변경(BIZ-CRIT-APPROVAL-001 S4 리뷰 N-3 — 추가형): 근거 유무 `evidence`가 있는 수정 이력 변형(값 PRESENT만 — 원문 없음). 앞 두 항목은 그대로(키 없음).
                            BusinessHistoryEntry(
                                43, "BusinessProfileUpdated", operator, at("2026-11-17T03:00:00Z"), "DEMO 등록 정보 수정",
                                listOf(linkedMapOf("field" to "registration.phoneNumber", "before" to "****0000", "after" to "****0001")),
                                evidence = "PRESENT",
                            ),
                            // 기대값 변경(ADMIN-BIZ-UI-FB-001 B4 §4.8 — 추가형): 영업 담당자 배정 이력(계정 참조 원문 — ADMIN이 표시명으로 투영)·V28 담당자 정리 이력(system:migration, 마스킹 값).
                            BusinessHistoryEntry(
                                44, "BusinessSalesManagerAssigned", operator, at("2026-11-17T04:00:00Z"), "DEMO 영업 담당 지정",
                                listOf(linkedMapOf("field" to "salesManager", "before" to null, "after" to salesManager)),
                            ),
                            BusinessHistoryEntry(
                                45, "BusinessContactsConsolidated", "system:migration", at("2026-11-17T05:00:00Z"), null,
                                listOf(
                                    linkedMapOf(
                                        "field" to "contacts",
                                        "ended" to listOf(
                                            linkedMapOf("name" to "D******", "email" to "d***@p***.test", "phoneNumber" to "****0000", "primary" to false, "order" to 1L),
                                            linkedMapOf("name" to "D******", "email" to "d***@p***.test", "phoneNumber" to "****0001", "primary" to true, "order" to 2L),
                                        ),
                                        "added" to listOf(
                                            linkedMapOf("name" to "D******", "email" to "d***@p***.test", "phoneNumber" to "****0001", "primary" to true, "order" to 1L),
                                        ),
                                    ),
                                ),
                            ),
                        ),
                        null,
                    ),
                ),
                "history",
            )
        }

        Then("commands: success and replay, duplicate rejection with existing (D-BIZ-003), another rejection without reference (C-12), 400 fieldErrors (path·code only)") {
            same(BusinessProfileJson.succeeded(id, false), "commandSucceeded")
            same(BusinessProfileJson.succeeded(id, true), "commandReplayed")
            same(BusinessProfileJson.rejected("BUSINESS_REGISTRATION_NUMBER_DUPLICATE", false, summary), "duplicateRejected")
            same(BusinessProfileJson.rejected("BUSINESS_VERSION_CONFLICT", true), "otherRejected")
            same(
                BusinessProfileJson.validationFailed(
                    listOf(
                        BusinessFieldError("contacts", BusinessFieldErrorCode.REQUIRED),
                        BusinessFieldError("registration.corporateRegistrationNumber", BusinessFieldErrorCode.REQUIRED),
                    ),
                ),
                "validationFailed",
            )
            golden.get("duplicateRejected").get("existing").propertyNames().toList() shouldBe
                listOf("businessId", "businessName", "registrationNumber", "registrationStatus", "merchantCount")
            golden.get("otherRejected").propertyNames().toList() shouldBe listOf("outcome", "rejection", "replayed")
        }
    }
})
