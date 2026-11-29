package com.paycore.master.merchant.adapter.web.admin

import com.paycore.master.merchant.application.provided.AssignBusinessSalesManagerCommand
import com.paycore.master.merchant.application.provided.CompleteBusinessRegistrationCommand
import com.paycore.master.merchant.application.provided.CreateBusinessCommand
import com.paycore.master.merchant.domain.BusinessFieldError
import com.paycore.master.merchant.domain.BusinessFieldErrorCode
import io.kotest.assertions.withClue
import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf

/**
 * ADMIN-BIZ-UI-FB-001 B4 관리 채널 본문 해석(명세 rev 0.3a §4.5·§4.6·§4.11 — 순수, DB 없음):
 * - 생성(REGISTERED)·등록 완료의 선택 key `salesManager`: 없음·null = 지정 없음(배포 전 본문 그대로 해석), ADMIN 정규형만, 빈 값 REQUIRED, **`system:demo-seed`·다른 `system:*` FORMAT**(T4-20 —
 *   Demo seed 경로만 쓰는 값), DRAFT 생성 본문에 key가 있으면 구조 위반, 수정 본문에는 모르는 key.
 * - 배정 명령 본문(T4-08 입력): 모든 key 필수(`manager`·`reason` null 허용), `expectedCurrent` 정수 ≥ 0, 형식 위반은 fieldErrors(path·code만).
 */
class BusinessSalesManagerRequestParserSpec : BehaviorSpec({

    val number = "1234567891"
    val id = "biz_01JC0000000000000000000001"
    val manager = BusinessBodies.DEMO_SALES_MANAGER
    fun create(map: Map<String, Any?>) = BusinessProfileRequestParser.create(BusinessBodies.json(map).toByteArray(Charsets.UTF_8))
    fun complete(json: String) = BusinessProfileRequestParser.completeRegistration(json.toByteArray(Charsets.UTF_8))
    fun assign(map: Map<String, Any?>) = BusinessSalesManagerRequestParser.assign(BusinessBodies.json(map).toByteArray(Charsets.UTF_8))
    val assignBase: Map<String, Any?> = linkedMapOf(
        "idempotencyKey" to "mo1.adm.s1", "actor" to "admin:adm_01JC00000000000000000000V1", "correlationId" to "mos.s1", "businessId" to id, "manager" to manager,
        "expectedCurrent" to 0, "reason" to null,
    )

    Given("create / complete-registration carry an optional salesManager key (§4.6)") {
        Then("REGISTERED create: absent or null = no manager (the pre-deploy body still parses), an ADMIN reference is kept") {
            create(BusinessBodies.createMap(number = number, salesManager = null)).shouldBeInstanceOf<BusinessCommandParse.Parsed<CreateBusinessCommand>>().command.salesManager shouldBe null
            create(BusinessBodies.with(BusinessBodies.createMap(number = number, salesManager = null), "salesManager", null))
                .shouldBeInstanceOf<BusinessCommandParse.Parsed<CreateBusinessCommand>>().command.salesManager shouldBe null
            create(BusinessBodies.createMap(number = number)).shouldBeInstanceOf<BusinessCommandParse.Parsed<CreateBusinessCommand>>().command.salesManager!!.value shouldBe manager
        }
        Then("T4-20 system:demo-seed and other system:* → 400 FORMAT on salesManager; empty → REQUIRED; a DRAFT create with the key is malformed") {
            listOf("system:demo-seed", "system:migration", "admin:other", "adm_01JC00000000000000000000V1").forEach { raw ->
                withClue(raw) {
                    create(BusinessBodies.createMap(number = number, salesManager = raw)).shouldBeInstanceOf<BusinessCommandParse.Invalid>().errors shouldBe
                        listOf(BusinessFieldError("salesManager", BusinessFieldErrorCode.FORMAT))
                }
            }
            create(BusinessBodies.createMap(number = number, salesManager = "")).shouldBeInstanceOf<BusinessCommandParse.Invalid>().errors shouldBe
                listOf(BusinessFieldError("salesManager", BusinessFieldErrorCode.REQUIRED))
            create(BusinessBodies.createMap(status = "DRAFT", number = number, content = BusinessBodies.draftMinimal(), salesManager = manager)) shouldBe BusinessCommandParse.Malformed
            create(BusinessBodies.with(BusinessBodies.createMap(number = number), "salesManager", 1)) shouldBe BusinessCommandParse.Malformed
        }
        Then("complete-registration: optional key (absent = none), system:demo-seed → FORMAT; update bodies do not know the key") {
            complete(BusinessBodies.complete(businessId = id, version = 0, salesManager = null))
                .shouldBeInstanceOf<BusinessCommandParse.Parsed<CompleteBusinessRegistrationCommand>>().command.salesManager shouldBe null
            complete(BusinessBodies.complete(businessId = id, version = 0)).shouldBeInstanceOf<BusinessCommandParse.Parsed<CompleteBusinessRegistrationCommand>>()
                .command.salesManager!!.value shouldBe manager
            complete(BusinessBodies.complete(businessId = id, version = 0, salesManager = "system:demo-seed")).shouldBeInstanceOf<BusinessCommandParse.Invalid>().errors shouldBe
                listOf(BusinessFieldError("salesManager", BusinessFieldErrorCode.FORMAT))
            BusinessProfileRequestParser.update(
                BusinessBodies.json(BusinessBodies.with(BusinessBodies.updateMap(businessId = id, version = 0), "salesManager", manager)).toByteArray(Charsets.UTF_8),
            ) shouldBe BusinessCommandParse.Malformed
        }
    }

    Given("the assignment body (§4.5)") {
        Then("parses manager / release (null), expectedCurrent and the optional reason") {
            assign(assignBase).shouldBeInstanceOf<BusinessCommandParse.Parsed<AssignBusinessSalesManagerCommand>>().command.let {
                listOf(it.businessId.value, it.manager?.value, it.expectedCurrent, it.reason, it.request.actor.value) shouldBe
                    listOf(id, manager, 0, null, "admin:adm_01JC00000000000000000000V1")
            }
            assign(BusinessBodies.with(BusinessBodies.with(assignBase, "manager", null), "reason", "담당 교체"))
                .shouldBeInstanceOf<BusinessCommandParse.Parsed<AssignBusinessSalesManagerCommand>>().command.let { listOf(it.manager, it.reason?.value) shouldBe listOf(null, "담당 교체") }
        }
        Then("T4-20 system:demo-seed / other system:* / empty → 400 fieldErrors manager; a card-number-shaped reason → reason CARD_NUMBER_PATTERN") {
            assign(BusinessBodies.with(assignBase, "manager", "system:demo-seed")).shouldBeInstanceOf<BusinessCommandParse.Invalid>().errors shouldBe
                listOf(BusinessFieldError("manager", BusinessFieldErrorCode.FORMAT))
            assign(BusinessBodies.with(assignBase, "manager", "")).shouldBeInstanceOf<BusinessCommandParse.Invalid>().errors shouldBe
                listOf(BusinessFieldError("manager", BusinessFieldErrorCode.REQUIRED))
            assign(BusinessBodies.with(assignBase, "reason", "4111-1111-1111-1111")).shouldBeInstanceOf<BusinessCommandParse.Invalid>().errors.map { it.path } shouldBe listOf("reason")
        }
        Then("structure violations → REQUEST_MALFORMED (missing / unknown key, negative or textual expectedCurrent, non-admin actor, bad business id, duplicate key)") {
            listOf(
                BusinessBodies.with(assignBase, "manager", BusinessBodies.REMOVE),
                BusinessBodies.with(assignBase, "extra", 1),
                BusinessBodies.with(assignBase, "expectedCurrent", -1),
                BusinessBodies.with(assignBase, "expectedCurrent", "0"),
                BusinessBodies.with(assignBase, "expectedCurrent", 1.5),
                BusinessBodies.with(assignBase, "actor", "system:demo-seed"),
                BusinessBodies.with(assignBase, "businessId", "biz_short"),
                BusinessBodies.with(assignBase, "manager", 3),
            ).forEach { body -> withClue(body) { assign(body) shouldBe BusinessCommandParse.Malformed } }
            BusinessSalesManagerRequestParser.assign("""{"manager":null,"manager":null}""".toByteArray()) shouldBe BusinessCommandParse.Malformed
        }
    }
})
