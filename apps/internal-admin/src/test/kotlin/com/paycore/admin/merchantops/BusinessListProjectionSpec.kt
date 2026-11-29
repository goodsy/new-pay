package com.paycore.admin.merchantops

import com.paycore.admin.merchantops.application.BusinessListProjection
import com.paycore.admin.merchantops.application.BusinessPermissions
import io.kotest.assertions.withClue
import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.shouldBe

/**
 * ADMIN-BIZ-UI-FB-001 B3 T3-04(명세 §3.2·§3.3 — D-GOV-028 ①): 사업자 목록 대표자 역할 투영(순수 함수, Spring 없음). 원문 역할 = [BusinessPermissions.LIST_REPRESENTATIVE_RAW]
 * (OPERATOR·APPROVER — VIEW와 같은 집합이지만 공유하지 않는 별도 상수), 그 밖 역할 집합은 MASTER `BusinessPiiMask.name`과 같은 마스킹(첫 code point + 나머지 `*`, 1글자 `김*`).
 * null은 null. 항목의 다른 키·순서는 그대로이고 `representativeName` 바로 뒤에 `representativeNameView`(RAW·MASKED)가 붙는다. UNMASK는 관여하지 않는다(BR-BIZ-297 KYC 전용).
 */
class BusinessListProjectionSpec : BehaviorSpec({

    fun item(name: String?) = linkedMapOf<String, Any?>(
        "businessId" to "biz_01JC0000000000000000000001", "businessName" to "DEMO 상호", "representativeName" to name, "representativeCount" to 2L, "merchantCount" to 0L,
    )

    // MASTER `BusinessPiiMask.name` 벡터(MASTER BusinessReaderSpec·BusinessDirectoryLogTextSpec과 같은 입력 — 앱 경계를 넘는 import 없이 값으로 대조).
    val maskVectors = linkedMapOf("이공동" to "이**", "김" to "김*", "😀대표" to "😀**", "DEMO 대표" to "D******", "Kim Ann" to "K******")

    Given("the raw-name role constant") {
        Then("it is exactly OPERATOR and APPROVER and is a separate constant from VIEW (no shared instance)") {
            BusinessPermissions.LIST_REPRESENTATIVE_RAW shouldBe setOf("OPERATOR", "APPROVER")
            (BusinessPermissions.LIST_REPRESENTATIVE_RAW === BusinessPermissions.VIEW) shouldBe false
        }
    }

    Given("a list item with a raw representative name from MASTER") {
        Then("OPERATOR or APPROVER (alone or with other roles) → RAW: the raw name and view RAW, other keys and order unchanged") {
            listOf(setOf("OPERATOR"), setOf("APPROVER"), setOf("APPROVER", "VIEWER"), setOf("OPERATOR", "UNMASK")).forEach { roles ->
                withClue(roles) {
                    val projected = BusinessListProjection.project(roles, item("이공동"))
                    projected.keys.toList() shouldBe listOf("businessId", "businessName", "representativeName", "representativeNameView", "representativeCount", "merchantCount")
                    projected["representativeName"] shouldBe "이공동"
                    projected["representativeNameView"] shouldBe "RAW"
                    BusinessListProjection.view(roles) shouldBe BusinessListProjection.RAW
                }
            }
        }
        Then("any other role set (VIEWER, SECURITY_ADMIN, UNMASK, empty) → MASKED with the BusinessPiiMask.name vectors") {
            listOf(setOf("VIEWER"), setOf("SECURITY_ADMIN"), setOf("UNMASK"), setOf("VIEWER", "SECURITY_ADMIN", "UNMASK"), emptySet()).forEach { roles ->
                maskVectors.forEach { (raw, masked) ->
                    withClue("$roles $raw") {
                        val projected = BusinessListProjection.project(roles, item(raw))
                        projected["representativeName"] shouldBe masked
                        projected["representativeNameView"] shouldBe "MASKED"
                    }
                }
                BusinessListProjection.view(roles) shouldBe BusinessListProjection.MASKED
            }
            BusinessListProjection.maskName("") shouldBe "*"
        }
        Then("null stays null for both views (view still reported)") {
            BusinessListProjection.project(setOf("OPERATOR"), item(null)).let { it["representativeName"] shouldBe null; it["representativeNameView"] shouldBe "RAW" }
            BusinessListProjection.project(setOf("VIEWER"), item(null)).let { it["representativeName"] shouldBe null; it["representativeNameView"] shouldBe "MASKED" }
        }
        Then("rawNameCount (T3-14 지표 입력): RAW roles count the non-null names; VIEWER, SECURITY_ADMIN, UNMASK and empty roles count 0") {
            val items = listOf(item("이공동"), item(null), item("김"))
            listOf(setOf("OPERATOR"), setOf("APPROVER"), setOf("APPROVER", "VIEWER")).forEach { roles ->
                withClue(roles) { BusinessListProjection.rawNameCount(roles, items) shouldBe 2 }
            }
            listOf(setOf("VIEWER"), setOf("SECURITY_ADMIN"), setOf("UNMASK"), emptySet()).forEach { roles ->
                withClue(roles) { BusinessListProjection.rawNameCount(roles, items) shouldBe 0 }
            }
            BusinessListProjection.rawNameCount(setOf("OPERATOR"), emptyList()) shouldBe 0
            BusinessListProjection.rawNameCount(setOf("OPERATOR"), listOf(item(null))) shouldBe 0
        }
        Then("the input item is not changed (a new map)") {
            val source = item("이공동")
            BusinessListProjection.project(setOf("VIEWER"), source)
            source shouldBe item("이공동")
        }
    }
})
