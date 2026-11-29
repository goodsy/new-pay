package com.paycore.master.merchant.application

import com.paycore.master.merchant.application.provided.BusinessContractSummary
import com.paycore.master.merchant.application.required.BusinessDirectoryRow
import com.paycore.master.merchant.domain.BusinessPiiMask
import io.kotest.assertions.withClue
import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.string.shouldNotContain
import java.time.Instant

/**
 * ADMIN-BIZ-UI-FB-001 B3 T3-03(명세 §3.3·§3.8 — BR-BIZ-043): 목록 행·항목은 대표자 **원문**을 담지만(D-GOV-028 ① — 역할별 마스킹은 ADMIN) `toString`(로그·예외 문자열)에는
 * `BusinessPiiMask.name` 마스킹만 나온다. 번호도 기존대로 마스킹(D-BIZ-007). 값은 시험용 canary(운영값 아님).
 */
class BusinessDirectoryLogTextSpec : BehaviorSpec({

    val at = Instant.parse("2026-11-29T00:00:00Z")
    fun row(name: String?) = BusinessDirectoryRow(
        "biz_01JC0000000000000000000001", "DEMO 상호", "7319024863", "INDIVIDUAL", "REGISTERED", "NOT_CHECKED", name, 1, 0, at, at,
    )

    Given("a directory row and item holding a raw representative name") {
        Then("toString shows the masked name only (also 1 code point and a surrogate first code point); null stays null; the value itself is raw") {
            listOf("캐너리대표원문", "김", "😀대표").forEach { name ->
                val r = row(name)
                val item = r.toItem(BusinessContractSummary.NONE)
                item.representativeName shouldBe name
                listOf(r.toString(), item.toString()).forEach { text ->
                    withClue(text) {
                        text shouldContain "representativeName=${BusinessPiiMask.name(name)}"
                        if (name.codePointCount(0, name.length) > 1) text shouldNotContain name
                        text shouldNotContain "7319024863"
                    }
                }
            }
            row(null).toString() shouldContain "representativeName=null"
            row(null).toItem(BusinessContractSummary.NONE).toString() shouldContain "representativeName=null"
        }
    }
})
