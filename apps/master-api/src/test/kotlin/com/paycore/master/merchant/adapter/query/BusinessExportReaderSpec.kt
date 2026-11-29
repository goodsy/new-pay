package com.paycore.master.merchant.adapter.query

import com.paycore.master.MasterDbTest
import com.paycore.master.merchant.application.BusinessCommandFixture
import com.paycore.master.merchant.application.MutableMasterClock
import com.paycore.master.merchant.application.OnboardingFixture.request
import com.paycore.master.merchant.application.OnboardingFixture.succeeded
import com.paycore.master.merchant.application.provided.BusinessContractSummary
import com.paycore.master.merchant.application.provided.BusinessDirectoryItem
import com.paycore.master.merchant.application.provided.BusinessExportFilter
import com.paycore.master.merchant.application.provided.BusinessListContractStatus
import com.paycore.master.merchant.application.provided.BusinessListCriteria
import com.paycore.master.merchant.application.provided.BusinessListSort
import com.paycore.master.merchant.application.provided.BusinessListSortDirection
import com.paycore.master.merchant.application.provided.BusinessProfileCommandUseCase
import com.paycore.master.merchant.application.provided.BusinessProfileQueryUseCase
import com.paycore.master.merchant.application.provided.BusinessSearchFilter
import com.paycore.master.merchant.application.provided.CompleteContractIntakeCommand
import com.paycore.master.merchant.application.provided.ContractIntakeCommandUseCase
import com.paycore.master.merchant.application.provided.MoveContractIntakeCommand
import com.paycore.master.merchant.application.provided.OpenContractIntakeCommand
import com.paycore.master.merchant.application.provided.UpdateBusinessCommand
import com.paycore.master.merchant.application.required.BusinessExportReader
import com.paycore.master.merchant.domain.ActorRef
import com.paycore.master.merchant.domain.BusinessChangeReason
import com.paycore.master.merchant.domain.BusinessContractTerms
import com.paycore.master.merchant.domain.BusinessId
import com.paycore.master.merchant.domain.BusinessPiiMask
import com.paycore.master.merchant.domain.BusinessProfile
import com.paycore.master.merchant.domain.BusinessRegistrationNumber
import com.paycore.master.merchant.domain.BusinessRegistrationStatus
import com.paycore.master.merchant.domain.BusinessType
import com.paycore.master.merchant.domain.ContractDocumentRef
import com.paycore.master.merchant.domain.ContractIntakeChannel
import com.paycore.master.merchant.domain.ContractIntakeItems
import com.paycore.master.merchant.domain.ContractIntakeStatus
import com.paycore.master.merchant.domain.DesiredService
import com.paycore.master.merchant.domain.DisplayName
import com.paycore.master.merchant.domain.SeoulMidnight
import com.paycore.master.merchant.domain.ServiceKind
import io.kotest.assertions.withClue
import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

/**
 * BIZ-GUIDE-ALIGN-001 S4-2(명세 rev 0.3b §6.2 — 실제 MySQL 8.4, 데이터는 공식 Use Case로만 만든다):
 * - **T4-04** export Reader: 목록과 같은 조건·정렬 6가지의 결과 순서 = 목록을 끝까지 '더 보기'한 순서(동률 포함), `limit + 1` 초과 → `more = true`·행/계약/접수 건 없음,
 *   정확히 `limit`행 → `more = false`, 계약 상태 조건과 칸이 같은 판정 시각(조건으로 나온 행의 칸 = 조건 값).
 * - **T4-05** 대조: 같은 조건으로 목록 전 쪽 합 = export(키·순서·칸 값 — 번호·대표자는 MASTER 마스크로만), **파일 = 내려받는 시점의 스냅샷**(목록을 읽은 뒤 바뀐 행은 새 값 — 목록과 같다고
 *   단언하지 않는다, NIT-B9).
 * 공유 DB이므로 시험마다 고유 상호 접두를 쓴다. 모든 값은 시험 값이다(운영값 아님).
 */
@MasterDbTest
class BusinessExportReaderSpec(
    private val query: BusinessProfileQueryUseCase,
    private val exports: BusinessExportReader,
    private val businesses: BusinessProfileCommandUseCase,
    private val intakes: ContractIntakeCommandUseCase,
    private val clock: MutableMasterClock,
) : BehaviorSpec({

    afterAny { clock.reset() }

    val manager = ActorRef("admin:adm_01JCFL0000000000000000OP01")
    val reason = BusinessChangeReason("내보내기 시험")
    fun prefix() = "X" + UUID.randomUUID().toString().take(8) + "-"
    fun today(): LocalDate = clock.now().atZone(SeoulMidnight.ZONE).toLocalDate()
    fun draft(name: String): BusinessId = BusinessCommandFixture.withoutMerchants(businesses, name = name, status = BusinessRegistrationStatus.DRAFT).businessId
    fun registered(name: String): BusinessId = BusinessCommandFixture.withoutMerchants(businesses, name = name).businessId
    fun rename(id: BusinessId, version: Long, name: String) =
        succeeded(businesses.update(UpdateBusinessCommand(request(), id, version, reason, BusinessType.INDIVIDUAL, DisplayName(name), BusinessProfile.EMPTY)))

    fun walk(filter: BusinessSearchFilter): List<BusinessDirectoryItem> = buildList {
        var f = filter
        while (true) {
            val page = query.search(f)
            addAll(page.items)
            f = f.copy(after = page.next ?: break)
        }
    }
    fun listFilter(c: BusinessListCriteria, limit: Int = 2) = BusinessSearchFilter(
        c.displayNamePrefix, c.businessType, c.registrationStatus, c.createdFrom, c.createdTo, null, limit, c.sort, c.direction, c.updatedFrom, c.updatedTo, c.contractStatus,
        c.salesManager,
    )

    Given("T4-04 the export reader shares the list conditions and sort") {
        Then("each of the 6 (sort, direction) orders equals the list walked to the end (ties by business key); one read, no cursor") {
            val p = prefix()
            clock.set(Instant.parse("2026-11-20T01:00:00.000Z"))
            val a = draft("${p}나0")
            draft("${p}가")
            draft("${p}나") // a와 같은 최초 저장일
            clock.set(Instant.parse("2026-11-20T02:00:00.000Z"))
            val d = draft("${p}B0")
            draft("${p}a")
            clock.set(Instant.parse("2026-11-21T00:00:00.000Z"))
            rename(a, 0, "${p}나") // 같은 상호 동률
            rename(d, 0, "${p}B")
            BusinessListSort.entries.forEach { sort ->
                BusinessListSortDirection.entries.forEach { direction ->
                    withClue("$sort/$direction") {
                        val criteria = BusinessListCriteria(displayNamePrefix = DisplayName(p), sort = sort, direction = direction)
                        val snapshot = exports.read(BusinessExportFilter(criteria, 1000), clock.now())
                        snapshot.more shouldBe false
                        snapshot.rows.map { it.businessId } shouldBe walk(listFilter(criteria)).map { it.businessId }
                        snapshot.rows.size shouldBe 5
                    }
                }
            }
        }
        Then("limit + 1 rows → more = true with no rows/contracts/intakes; exactly limit rows → more = false") {
            val p = prefix()
            repeat(3) { draft("$p$it") }
            val criteria = BusinessListCriteria(displayNamePrefix = DisplayName(p))
            exports.read(BusinessExportFilter(criteria, 3), clock.now()).let {
                it.more shouldBe false
                it.rows.size shouldBe 3
            }
            exports.read(BusinessExportFilter(criteria, 2), clock.now()).let {
                it.more shouldBe true
                it.rows.shouldBeEmpty()
                it.latestContracts shouldBe emptyMap()
                it.latestIntakeStatuses shouldBe emptyMap()
            }
            query.export(BusinessExportFilter(criteria, 2)).let {
                it.more shouldBe true
                it.items.shouldBeEmpty()
            }
            query.export(BusinessExportFilter(BusinessListCriteria(displayNamePrefix = DisplayName(p + "없음")), 1)).let {
                it.more shouldBe false
                it.items.shouldBeEmpty()
            }
        }
    }

    Given("T4-05 reconciliation with the list (same criteria)") {
        Then("the list pages joined = the export items (order, column values; number/representative only as MASTER masks); contract condition = column at one instant") {
            val p = prefix()
            clock.set(Instant.parse("2026-11-26T01:00:00Z"))
            fun open(id: BusinessId) =
                succeeded(intakes.open(OpenContractIntakeCommand(request(), id, com.paycore.master.merchant.domain.ContractIntakeKind.NEW,
                    ContractIntakeItems(today(), ContractIntakeChannel.PHONE, manager, setOf(DesiredService.CARD_AUTH)), null)))
            registered("${p}없음")
            val consulting = registered("${p}상담").also { open(it) }
            val active = registered("${p}유효").also {
                open(it)
                succeeded(intakes.move(MoveContractIntakeCommand(request(), it, 1, 0, ContractIntakeStatus.DOCUMENT_RECEIVED, null)))
                succeeded(
                    intakes.complete(
                        CompleteContractIntakeCommand(request(), it, 1, 1, ContractDocumentRef("DOC-S4"), BusinessContractTerms(today(), null, setOf(ServiceKind.CARD_PG_PAYMENT)), null),
                    ),
                )
            }
            draft("${p}임시")
            val criteria = BusinessListCriteria(displayNamePrefix = DisplayName(p), sort = BusinessListSort.DISPLAY_NAME, direction = BusinessListSortDirection.ASC)
            val listed = walk(listFilter(criteria, limit = 1))
            val exported = query.export(BusinessExportFilter(criteria, 1000))
            exported.more shouldBe false
            exported.items.size shouldBe listed.size
            exported.items.zip(listed).forEach { (e, l) ->
                withClue(l.businessName) {
                    e.businessName shouldBe l.businessName
                    e.registrationNumberMasked shouldBe BusinessRegistrationNumber(l.registrationNumber).exportMasked()
                    e.representativeNameMasked shouldBe l.representativeName?.let(BusinessPiiMask::name)
                    e.businessType shouldBe l.businessType
                    e.registrationStatus shouldBe l.registrationStatus
                    e.contractSummary shouldBe l.contractSummary
                    e.merchantCount shouldBe l.merchantCount
                    e.createdAt shouldBe l.createdAt
                    e.updatedAt shouldBe l.updatedAt
                }
            }
            exports.read(BusinessExportFilter(criteria, 1000), clock.now()).rows.map { it.businessId } shouldBe listed.map { it.businessId }
            listed.first { it.businessId == consulting.value }.contractSummary shouldBe BusinessContractSummary(BusinessContractSummary.Kind.INTAKE, "CONSULTING")
            // 계약 상태 조건: 같은 판정 시각의 SQL 조건 = Domain 칸.
            query.export(BusinessExportFilter(criteria.copy(contractStatus = BusinessListContractStatus.CONTRACT_ACTIVE), 1000)).items.let {
                it.map { item -> item.businessName } shouldBe listOf("${p}유효")
                it.single().contractSummary shouldBe BusinessContractSummary(BusinessContractSummary.Kind.CONTRACT, "ACTIVE")
            }
            query.export(BusinessExportFilter(criteria.copy(contractStatus = BusinessListContractStatus.INTAKE_CONSULTING), 1000)).items.map { it.businessName } shouldBe
                listOf("${p}상담")
            active.value.isNotEmpty() shouldBe true
        }
        Then("NIT-B9 the file is the snapshot at download time: a row renamed after the list was read shows its new value") {
            val p = prefix()
            val x = draft("${p}전")
            val criteria = BusinessListCriteria(displayNamePrefix = DisplayName(p))
            walk(listFilter(criteria)).map { it.businessName } shouldBe listOf("${p}전")
            rename(x, 0, "${p}후")
            query.export(BusinessExportFilter(criteria, 1000)).items.map { it.businessName } shouldBe listOf("${p}후")
        }
    }
})
