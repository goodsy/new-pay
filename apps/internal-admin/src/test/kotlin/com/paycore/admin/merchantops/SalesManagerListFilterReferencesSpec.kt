package com.paycore.admin.merchantops

import com.paycore.admin.merchantops.adapter.web.BusinessSearchBodyParser
import com.paycore.admin.merchantops.adapter.web.SalesManagerReferences
import com.paycore.admin.merchantops.application.provided.BusinessListSalesManagerFilter
import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import org.springframework.mock.web.MockHttpSession
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset

/**
 * BIZ-GUIDE-ALIGN-001 S2-2 **T2-09**(§4.3 — r1 MINOR-7, 순수 시험: 움직이는 시계·MockHttpSession): 목록 조건 전용 쓰임새 `LIST_FILTER` 대응표 — 발급한 참조가 풀리고, 등록 폼(`REGISTRATION`)
 * 참조를 무효화하지 않으며(별도 세션 속성 — B4 BR-BIZ-421 선례), 쓰임새를 건너 풀리지 않는다. **TTL 30분 경과·후보 재발급 뒤 옛 참조는 풀리지 않는다**(→ Use Case 400).
 * 본문 해석: `MINE` → [BusinessListSalesManagerFilter.Mine], 풀린 참조 → 계정, 못 푼 참조 → Unresolved(참조 원문은 넘기지 않는다). 계정 키는 시험 값이다.
 */
class SalesManagerListFilterReferencesSpec : BehaviorSpec({

    class MovingClock(var now: Instant) : Clock() {
        override fun getZone() = ZoneOffset.UTC
        override fun withZone(zone: java.time.ZoneId?) = this
        override fun instant(): Instant = now
    }

    val a = "adm_01JC00000000000000000000S1"
    val b = "adm_01JC00000000000000000000S2"

    Given("the LIST_FILTER purpose") {
        Then("its refs resolve only as LIST_FILTER; issuing it keeps REGISTRATION refs valid; a re-issue invalidates its old refs; TTL 30 minutes") {
            val clock = MovingClock(Instant.parse("2026-11-30T01:00:00Z"))
            val refs = SalesManagerReferences(clock)
            val session = MockHttpSession()
            val registration = refs.issue(session, SalesManagerReferences.Purpose.REGISTRATION, listOf(a)).single()
            val filter = refs.issue(session, SalesManagerReferences.Purpose.LIST_FILTER, listOf(a, b))
            refs.resolve(session, SalesManagerReferences.Purpose.LIST_FILTER, filter[1]) shouldBe b
            refs.resolve(session, SalesManagerReferences.Purpose.REGISTRATION, registration) shouldBe a
            refs.resolve(session, SalesManagerReferences.Purpose.LIST_FILTER, registration).shouldBeNull()
            refs.resolve(session, SalesManagerReferences.Purpose.REGISTRATION, filter[0]).shouldBeNull()
            refs.resolve(session, SalesManagerReferences.Purpose.ASSIGN, filter[0]).shouldBeNull()
            refs.resolve(MockHttpSession(), SalesManagerReferences.Purpose.LIST_FILTER, filter[0]).shouldBeNull()

            val reissued = refs.issue(session, SalesManagerReferences.Purpose.LIST_FILTER, listOf(a))
            refs.resolve(session, SalesManagerReferences.Purpose.LIST_FILTER, filter[0]).shouldBeNull()
            refs.resolve(session, SalesManagerReferences.Purpose.LIST_FILTER, reissued.single()) shouldBe a
            refs.resolve(session, SalesManagerReferences.Purpose.REGISTRATION, registration) shouldBe a

            clock.now = clock.now.plus(Duration.ofMinutes(30)).minusMillis(1)
            refs.resolve(session, SalesManagerReferences.Purpose.LIST_FILTER, reissued.single()) shouldBe a
            clock.now = clock.now.plusMillis(1)
            refs.resolve(session, SalesManagerReferences.Purpose.LIST_FILTER, reissued.single()).shouldBeNull()
        }

        Then("the search body: MINE, a resolved reference → account, an unresolved one → Unresolved; a non-string or null value is a malformed body") {
            fun parse(json: String, resolve: (String) -> String? = { null }) = BusinessSearchBodyParser.parse(json.toByteArray(Charsets.UTF_8), resolve)
            parse("""{"salesManager":"MINE"}""")!!.salesManager shouldBe BusinessListSalesManagerFilter.Mine
            parse("""{"salesManager":"smg_x"}""") { if (it == "smg_x") a else null }!!.salesManager shouldBe BusinessListSalesManagerFilter.Account(a)
            parse("""{"salesManager":"smg_y"}""")!!.salesManager shouldBe BusinessListSalesManagerFilter.Unresolved
            parse("""{"salesManager":"mine"}""")!!.salesManager shouldBe BusinessListSalesManagerFilter.Unresolved
            parse("""{"salesManager":null}""").shouldBeNull()
            parse("""{"salesManager":1}""").shouldBeNull()
            parse("""{"representativeName":"홍"}""").shouldBeNull() // 대표자명 검색 없음(P-8)
            parse("""{"sort":"UPDATED_AT","direction":"ASC","updatedFrom":"2026-11-01","updatedTo":"2026-11-30","contractStatus":"NONE"}""")!!.let {
                listOf(it.sort, it.direction, it.updatedFrom, it.updatedTo, it.contractStatus) shouldBe listOf("UPDATED_AT", "ASC", "2026-11-01", "2026-11-30", "NONE")
            }
        }
    }
})
