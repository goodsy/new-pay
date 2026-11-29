package com.paycore.master.merchant.adapter.web.admin

import com.paycore.master.merchant.application.provided.BusinessListContractStatus
import com.paycore.master.merchant.application.provided.BusinessListSort
import com.paycore.master.merchant.application.provided.BusinessListSortDirection
import io.kotest.assertions.withClue
import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import java.time.Instant

/**
 * BIZ-GUIDE-ALIGN-001 S4-2 **T4-06**(명세 rev 0.3b §6.2 — 해석 부분, 채널 보호는 BusinessExportApiSpec): 내보내기 본문의 조건·정렬 규칙 = 목록 parser(같은 함수 — 같은 거절 벡터를 두 parser에
 * 돌린다), `limit` 필수·JSON 정수 1..1,000, `after`·`registrationNumber`·모르는 필드 거부. 기대값은 명세 리터럴(구현 상수와 독립).
 */
class BusinessExportRequestParserSpec : BehaviorSpec({

    fun export(json: String) = BusinessExportRequestParser.parse(json.toByteArray(Charsets.UTF_8))
    fun list(json: String) = BusinessSearchRequestParser.parse(json.toByteArray(Charsets.UTF_8))

    /** `{…}` 본문 앞에 limit을 더한다(빈 객체면 limit만). */
    fun withLimit(body: String, limit: String = "1000"): String = if (body == "{}") """{"limit":$limit}""" else """{"limit":$limit,""" + body.removePrefix("{")

    // 조건·정렬 부분의 거절 벡터(목록 parser 시험 T2-01과 같은 규칙) — 두 parser 모두 거부해야 한다.
    val criteriaRejections = listOf(
        """{"businessType":"FOREIGN"}""", """{"registrationStatus":"draft"}""", """{"createdFrom":"2026-02-30"}""",
        """{"createdFrom":"2026-11-18","createdTo":"2026-11-17"}""", """{"createdFrom":"20261117"}""", """{"displayNamePrefix":""}""", """{"displayNamePrefix":" a"}""",
        """{"sort":"CREATED_AT"}""", """{"direction":"DESC"}""", """{"sort":"created_at","direction":"DESC"}""", """{"sort":"NAME","direction":"ASC"}""",
        """{"sort":"CREATED_AT","direction":"DOWN"}""", """{"sort":null,"direction":null}""", """{"updatedFrom":"2026-02-30"}""",
        """{"updatedFrom":"2026-11-18","updatedTo":"2026-11-17"}""", """{"updatedTo":"20261117"}""", """{"contractStatus":"ACTIVE"}""", """{"contractStatus":"none"}""",
        """{"salesManager":"system:demo-seed"}""", """{"salesManager":"adm_01JC00000000000000000000S1"}""", """{"salesManager":"admin:operator-1"}""",
        """{"representativeName":"홍"}""", """{"registrationNumber":"1234567891"}""", """{"businessType":1}""",
    )

    Given("T4-06 the export body shares the list criteria rules") {
        Then("every criteria rejection vector is rejected by the list parser and by the export parser (with a valid limit)") {
            criteriaRejections.forEach { body ->
                withClue(body) {
                    list(body) shouldBe null
                    export(withLimit(body)) shouldBe null
                }
            }
        }
        Then("valid criteria parse to the same criteria on both entry points (sort, direction, dates, contract status, sales manager)") {
            val bodies = listOf(
                "{}",
                """{"displayNamePrefix":"50%_!","businessType":"CORPORATION","registrationStatus":"DRAFT","createdFrom":"2026-11-17","createdTo":"2026-11-17"}""",
                """{"sort":"DISPLAY_NAME","direction":"ASC","updatedFrom":"2026-11-01","updatedTo":"2026-11-30","contractStatus":"CONTRACT_ACTIVE"}""",
                """{"sort":"UPDATED_AT","direction":"DESC","salesManager":"admin:adm_01JC00000000000000000000S1"}""",
            ) + BusinessListContractStatus.entries.map { """{"contractStatus":"${it.name}"}""" } +
                BusinessListSort.entries.flatMap { s -> BusinessListSortDirection.entries.map { d -> """{"sort":"${s.name}","direction":"${d.name}"}""" } }
            bodies.forEach { body ->
                withClue(body) {
                    val e = export(withLimit(body, "37"))
                    e shouldNotBe null
                    e!!.limit shouldBe 37
                    e.criteria shouldBe list(body)!!.criteria
                }
            }
            export("""{"limit":1,"createdFrom":"2026-11-17","createdTo":"2026-11-17"}""")!!.criteria.let {
                it.createdAtFrom shouldBe Instant.parse("2026-11-16T15:00:00Z")
                it.createdAtBefore shouldBe Instant.parse("2026-11-17T15:00:00Z")
                it.sort shouldBe BusinessListSort.CREATED_AT // 기본 정렬(제안 BR-BIZ-445) — 목록과 같다
                it.direction shouldBe BusinessListSortDirection.DESC
            }
        }
        Then("limit is required and a JSON integer 1..1000; after, unknown fields, duplicate keys, trailing tokens and non-objects are rejected") {
            export("""{"limit":1}""")!!.limit shouldBe 1
            export("""{"limit":1000}""")!!.limit shouldBe 1000
            listOf(
                "{}", """{"limit":0}""", """{"limit":1001}""", """{"limit":-1}""", """{"limit":"1000"}""", """{"limit":10.5}""", """{"limit":null}""",
                """{"limit":2147483648}""", """{"limit":1,"limit":2}""", """{"limit":1} []""", "[]", "null", "",
                """{"limit":10,"after":"biz_01JC0000000000000000000001.1.C.D.MTc5MTUxMTIwMDAwMA"}""", """{"limit":10,"reason":"x"}""", """{"limit":10,"unknown":1}""",
            ).forEach { withClue(it) { export(it) shouldBe null } }
        }
    }
})
