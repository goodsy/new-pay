package com.paycore.master.merchant.application

import com.paycore.master.merchant.application.provided.BusinessContractSummary
import com.paycore.master.merchant.application.provided.BusinessListContractStatus
import com.paycore.master.merchant.application.provided.BusinessSearchFilter
import com.paycore.master.merchant.application.required.BusinessDetailReader
import com.paycore.master.merchant.application.required.BusinessDirectoryReader
import com.paycore.master.merchant.application.required.BusinessDirectoryRow
import com.paycore.master.merchant.application.required.BusinessDirectorySnapshot
import com.paycore.master.merchant.application.required.BusinessHistoryReader
import com.paycore.master.merchant.application.required.BusinessLookupReader
import com.paycore.master.merchant.application.required.ContractIntakeReader
import com.paycore.master.merchant.application.required.MasterClock
import com.paycore.master.merchant.application.required.MasterOperationalMetrics
import com.paycore.master.merchant.domain.BusinessId
import com.paycore.master.merchant.domain.ContractIntakeStatus
import com.paycore.master.merchant.domain.SnapshotPriority
import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import java.time.Instant

/**
 * BIZ-GUIDE-ALIGN-001 §4.4 **T2-07**(Application 순서 — 순수 시험, 가짜 Port): 판정 시각은 **조회 전에 한 번** 정해 Reader(계약 상태 조건의 SQL 판정)와 칸 계산에 같이 쓴다
 * (시계가 호출마다 다른 값을 내도 칸 = 조건). 어긋남 주입(조건과 다른 칸 값의 행) → 행은 그대로 돌려주고(표시 진실은 Domain) 지표 `business_list_contract_filter_drift`가 행 수만큼 오른다.
 * 실제 MySQL에서 '판정 시각보다 늦게 기록된 정지'가 칸·조건 모두 SUSPENDED인 것은 BusinessDirectoryFilterSortSpec T2-06이 본다. 값은 시험 값이다.
 */
class BusinessDirectoryJudgementTimeSpec : BehaviorSpec({

    /** 호출마다 1초씩 가는 시계 — 서비스가 시계를 두 번 읽으면 Reader·칸의 시각이 갈라진다. */
    class TickingClock(private var next: Instant) : MasterClock {
        val reads = mutableListOf<Instant>()

        override fun now(): Instant = next.also { reads += it; next = it.plusSeconds(1) }
    }

    class RecordingReader(private val rows: List<BusinessDirectoryRow>, private val intakes: Map<BusinessId, ContractIntakeStatus>) : BusinessDirectoryReader {
        val instants = mutableListOf<Instant>()

        override fun search(filter: BusinessSearchFilter, at: Instant): BusinessDirectorySnapshot {
            instants += at
            return BusinessDirectorySnapshot(rows, null, emptyMap(), intakes)
        }
    }

    class CountingMetrics : MasterOperationalMetrics {
        var drift = 0

        override fun adminOutcomeUnknown(operation: String) = Unit
        override fun adminRetriesExhausted(operation: String) = Unit
        override fun adminIdentifierCollision(operation: String) = Unit
        override fun snapshotIssued(priority: SnapshotPriority) = Unit
        override fun relayResult(result: String) = Unit
        override fun revisionHashDrift() = Unit
        override fun schemaPromotion() = Unit
        override fun integrityDefect(operation: String) = Unit
        override fun businessListContractFilterDrift() {
            drift++
        }
    }

    val unused = object : BusinessLookupReader, BusinessDetailReader, BusinessHistoryReader, ContractIntakeReader {
        override fun lookup(number: com.paycore.master.merchant.domain.BusinessRegistrationNumber) = error("not used")
        override fun read(businessId: BusinessId) = error("not used")
        override fun summary(businessId: BusinessId) = error("not used")
        override fun page(businessId: BusinessId, afterSeq: Long) = error("not used")
        override fun section(businessId: BusinessId) = error("not used")
        override fun latestContract(businessId: BusinessId) = error("not used")
    }

    fun row(id: String) = BusinessDirectoryRow(
        id, "시험 상호", "0000000000", "INDIVIDUAL", "REGISTERED", "NOT_CHECKED", null, 0, 0, Instant.parse("2026-11-20T00:00:00Z"), Instant.parse("2026-11-20T00:00:00Z"),
    )
    val consulting = BusinessId("biz_01JC0000000000000000000001")
    val nothing = BusinessId("biz_01JC0000000000000000000002")

    Given("the list query service") {
        Then("reads the MASTER clock once (ms) before the query and passes that instant to the reader") {
            val clock = TickingClock(Instant.parse("2026-11-26T01:00:00.123456Z"))
            val reader = RecordingReader(listOf(row(consulting.value)), mapOf(consulting to ContractIntakeStatus.CONSULTING))
            val service = BusinessProfileQueryService(reader, unused, unused, unused, unused, clock, CountingMetrics())
            service.search(BusinessSearchFilter(contractStatus = BusinessListContractStatus.INTAKE_CONSULTING)).items.single().contractSummary shouldBe
                BusinessContractSummary(BusinessContractSummary.Kind.INTAKE, "CONSULTING")
            clock.reads.size shouldBe 1
            reader.instants shouldContainExactly listOf(Instant.parse("2026-11-26T01:00:00.123Z"))
        }

        Then("drift: a row whose domain column differs from the condition is kept and counted (one per row); no condition → no drift check") {
            val metrics = CountingMetrics()
            val reader = RecordingReader(listOf(row(consulting.value), row(nothing.value)), mapOf(consulting to ContractIntakeStatus.CONSULTING))
            val service = BusinessProfileQueryService(reader, unused, unused, unused, unused, TickingClock(Instant.parse("2026-11-26T01:00:00Z")), metrics)
            val page = service.search(BusinessSearchFilter(contractStatus = BusinessListContractStatus.CONTRACT_ACTIVE))
            page.items.map { it.businessId } shouldBe listOf(consulting.value, nothing.value)
            page.items.map { it.contractSummary } shouldBe listOf(BusinessContractSummary(BusinessContractSummary.Kind.INTAKE, "CONSULTING"), BusinessContractSummary.NONE)
            metrics.drift shouldBe 2
            service.search(BusinessSearchFilter(contractStatus = BusinessListContractStatus.NONE))
            metrics.drift shouldBe 3
            service.search(BusinessSearchFilter())
            metrics.drift shouldBe 3
        }
    }
})
