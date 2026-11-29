package com.paycore.master.merchant.adapter.query

import com.paycore.master.MasterDbTest
import com.paycore.master.merchant.application.BusinessCommandFixture
import com.paycore.master.merchant.application.JooqStatementRecorder
import com.paycore.master.merchant.application.MutableMasterClock
import com.paycore.master.merchant.application.OnboardingFixture.request
import com.paycore.master.merchant.application.OnboardingFixture.succeeded
import com.paycore.master.merchant.application.provided.AdminCommandResult
import com.paycore.master.merchant.application.provided.BusinessContractCommandUseCase
import com.paycore.master.merchant.application.provided.BusinessContractEventCommand
import com.paycore.master.merchant.application.provided.BusinessContractSummary
import com.paycore.master.merchant.application.provided.BusinessDirectoryItem
import com.paycore.master.merchant.application.provided.BusinessProfileCommandUseCase
import com.paycore.master.merchant.application.provided.BusinessProfileQueryUseCase
import com.paycore.master.merchant.application.provided.BusinessSearchFilter
import com.paycore.master.merchant.application.provided.CompleteContractIntakeCommand
import com.paycore.master.merchant.application.provided.ContractIntakeCommandUseCase
import com.paycore.master.merchant.application.provided.MoveContractIntakeCommand
import com.paycore.master.merchant.application.provided.OpenContractIntakeCommand
import com.paycore.master.merchant.application.provided.UpdateBusinessCommand
import com.paycore.master.merchant.domain.ActorRef
import com.paycore.master.merchant.domain.BusinessChangeReason
import com.paycore.master.merchant.domain.BusinessContractTerms
import com.paycore.master.merchant.domain.BusinessProfile
import com.paycore.master.merchant.domain.BusinessRegistrationStatus
import com.paycore.master.merchant.domain.BusinessId
import com.paycore.master.merchant.domain.BusinessType
import com.paycore.master.merchant.domain.ContractDocumentRef
import com.paycore.master.merchant.domain.ContractIntakeChannel
import com.paycore.master.merchant.domain.ContractIntakeItems
import com.paycore.master.merchant.domain.ContractIntakeKind
import com.paycore.master.merchant.domain.ContractIntakeStatus
import com.paycore.master.merchant.domain.DesiredService
import com.paycore.master.merchant.domain.DisplayName
import com.paycore.master.merchant.domain.SeoulMidnight
import com.paycore.master.merchant.domain.ServiceKind
import io.kotest.assertions.withClue
import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldNotContain
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

/**
 * ADMIN-BIZ-UI-FB-001 B2(사용자 Demo 검토 2026-11-29 — 실제 MySQL 8.4): 사업자 목록 항목의 '최초 저장일'(`createdAt` = `business.created_at`, D-GOV-008 ②)과 '계약 상태'
 * (`contractSummary` — 최신 사업자 계약이 있으면 **MASTER 시계로 Domain `statusAt`이 계산한** 상태, 없으면 최신 접수 건 상태, 둘 다 없으면 NONE). 계약·접수 건은 공식 Use Case로만 만든다.
 * 쪽의 계약·접수 건은 **쪽마다 고정 수의 일괄 조회**로 읽는다(행마다 조회 없음 — 1건 쪽과 여러 건 쪽의 문장 수가 같다). 상태 문자열은 SQL에서 만들지 않는다.
 * 공유 DB이므로 시험마다 고유 상호 접두를 쓴다. 모든 값은 시험 값이다(운영값 아님).
 */
@MasterDbTest
class BusinessDirectoryContractSummarySpec(
    private val query: BusinessProfileQueryUseCase,
    private val businesses: BusinessProfileCommandUseCase,
    private val intakes: ContractIntakeCommandUseCase,
    private val contracts: BusinessContractCommandUseCase,
    private val recorder: JooqStatementRecorder,
    private val clock: MutableMasterClock,
) : BehaviorSpec({

    afterAny { clock.reset(); recorder.recording = false }

    val manager = ActorRef("admin:adm_01JCFL0000000000000000OP01")
    val reason = BusinessChangeReason("목록 시험")
    fun prefix() = "S" + UUID.randomUUID().toString().take(8) + "-"
    fun today(): LocalDate = clock.now().atZone(SeoulMidnight.ZONE).toLocalDate()
    fun business(name: String): BusinessId = BusinessCommandFixture.withoutMerchants(businesses, name = name).businessId
    fun ok(result: AdminCommandResult) = succeeded(result)

    fun open(id: BusinessId, kind: ContractIntakeKind = ContractIntakeKind.NEW) =
        ok(intakes.open(OpenContractIntakeCommand(request(), id, kind, ContractIntakeItems(today(), ContractIntakeChannel.PHONE, manager, setOf(DesiredService.CARD_AUTH)), null)))
    fun move(id: BusinessId, seq: Int, version: Long, to: ContractIntakeStatus, why: BusinessChangeReason? = null) =
        ok(intakes.move(MoveContractIntakeCommand(request(), id, seq, version, to, why)))
    fun complete(id: BusinessId, seq: Int, version: Long, start: LocalDate, end: LocalDate? = null) = ok(
        intakes.complete(
            CompleteContractIntakeCommand(request(), id, seq, version, ContractDocumentRef("DOC-B2"), BusinessContractTerms(start, end, setOf(ServiceKind.CARD_PG_PAYMENT)), null),
        ),
    )
    fun contracted(id: BusinessId, start: LocalDate = today(), end: LocalDate? = null) {
        open(id)
        move(id, 1, 0, ContractIntakeStatus.DOCUMENT_RECEIVED)
        complete(id, 1, 1, start, end)
    }
    fun page(p: String): Map<String, BusinessDirectoryItem> =
        query.search(BusinessSearchFilter(displayNamePrefix = DisplayName(p), limit = 50)).items.associateBy { it.businessId }
    fun summary(kind: BusinessContractSummary.Kind, status: String?) = BusinessContractSummary(kind, status)

    Given("ADMIN-BIZ-UI-FB-001 B2 '최초 저장일' column") {
        Then("createdAt is business.created_at (the MASTER clock at creation) and stays put when the business is updated later (updatedAt moves)") {
            val p = prefix()
            clock.set(Instant.parse("2026-11-20T01:00:00.123Z"))
            // 임시 저장(DRAFT) 사업자 — 수정은 중요정보 승인 대상이 아니다(수정 시각만 움직이게).
            val id = BusinessCommandFixture.withoutMerchants(businesses, name = "${p}최초저장", status = BusinessRegistrationStatus.DRAFT).businessId
            clock.set(Instant.parse("2026-11-21T02:00:00.000Z"))
            succeeded(businesses.update(UpdateBusinessCommand(request(), id, 0, BusinessChangeReason("상호 정정"), BusinessType.INDIVIDUAL, DisplayName("${p}최초저장2"), BusinessProfile.EMPTY)))
            page(p).getValue(id.value).let {
                it.createdAt shouldBe Instant.parse("2026-11-20T01:00:00.123Z")
                it.updatedAt shouldBe Instant.parse("2026-11-21T02:00:00.000Z")
            }
        }
    }

    Given("ADMIN-BIZ-UI-FB-001 B2 '계약 상태' column (contract status at the MASTER clock, else the latest intake status, else NONE)") {
        Then("no contract: none / consulting / document received / rejected intake; contract: ACTIVE, NOT_YET_EFFECTIVE, SUSPENDED, TERMINATED; an open change intake keeps the contract status") {
            val p = prefix()
            clock.set(Instant.parse("2026-11-26T01:00:00Z")) // 2026-11-26 10:00 KST
            val none = business("${p}없음")
            val consulting = business("${p}상담").also { open(it) }
            val received = business("${p}접수").also { open(it); move(it, 1, 0, ContractIntakeStatus.DOCUMENT_RECEIVED) }
            val rejected = business("${p}불가").also { open(it); move(it, 1, 0, ContractIntakeStatus.REJECTED, reason) }
            // 리뷰 m-2: 계약 불가(#1) 뒤 새 접수(#2 상담 중 — D-GOV-014 ①: 열린 건만 막는다) → 최신(접수 순번 최대) #2를 보인다.
            val reopened = business("${p}재접수").also { open(it); move(it, 1, 0, ContractIntakeStatus.REJECTED, reason); open(it) }
            val active = business("${p}유효").also { contracted(it) }
            val later = business("${p}효력전").also { contracted(it, start = LocalDate.parse("2026-11-29")) }
            val suspended = business("${p}정지").also { contracted(it); ok(contracts.suspend(BusinessContractEventCommand(request(), it, 1, 0, reason, null))) }
            val terminated = business("${p}해지").also { contracted(it); ok(contracts.terminate(BusinessContractEventCommand(request(), it, 1, 0, reason, null))) }
            val changing = business("${p}변경접수").also { contracted(it); open(it, ContractIntakeKind.CHANGE) }
            val items = page(p)
            fun of(id: BusinessId) = items.getValue(id.value).contractSummary
            of(none) shouldBe BusinessContractSummary.NONE
            of(consulting) shouldBe summary(BusinessContractSummary.Kind.INTAKE, "CONSULTING")
            of(received) shouldBe summary(BusinessContractSummary.Kind.INTAKE, "DOCUMENT_RECEIVED")
            of(rejected) shouldBe summary(BusinessContractSummary.Kind.INTAKE, "REJECTED")
            of(reopened) shouldBe summary(BusinessContractSummary.Kind.INTAKE, "CONSULTING")
            of(active) shouldBe summary(BusinessContractSummary.Kind.CONTRACT, "ACTIVE")
            of(later) shouldBe summary(BusinessContractSummary.Kind.CONTRACT, "NOT_YET_EFFECTIVE")
            of(suspended) shouldBe summary(BusinessContractSummary.Kind.CONTRACT, "SUSPENDED")
            of(terminated) shouldBe summary(BusinessContractSummary.Kind.CONTRACT, "TERMINATED")
            of(changing) shouldBe summary(BusinessContractSummary.Kind.CONTRACT, "ACTIVE")
        }

        Then("the status follows the MASTER clock (domain calculation, nothing stored): NOT_YET_EFFECTIVE → ACTIVE at the start, ACTIVE → EXPIRED after the end date; the latest of two contracts wins") {
            val p = prefix()
            clock.set(Instant.parse("2026-11-26T01:00:00Z")) // 2026-11-26 10:00 KST
            val later = business("${p}시작").also { contracted(it, start = LocalDate.parse("2026-11-27")) }
            val ending = business("${p}만료").also { contracted(it, start = LocalDate.parse("2026-11-26"), end = LocalDate.parse("2026-11-26")) }
            // 해지된 계약 #1 뒤 신규 접수 → 계약 #2(유효): 최신 계약(#2)의 상태를 보인다.
            val second = business("${p}둘째").also {
                contracted(it)
                ok(contracts.terminate(BusinessContractEventCommand(request(), it, 1, 0, reason, null)))
                open(it)
                move(it, 2, 0, ContractIntakeStatus.DOCUMENT_RECEIVED)
                complete(it, 2, 1, today())
            }
            page(p).let { items ->
                items.getValue(later.value).contractSummary.status shouldBe "NOT_YET_EFFECTIVE"
                items.getValue(ending.value).contractSummary.status shouldBe "ACTIVE"
                items.getValue(second.value).contractSummary shouldBe summary(BusinessContractSummary.Kind.CONTRACT, "ACTIVE")
            }
            clock.set(Instant.parse("2026-11-26T15:00:00Z")) // 2026-11-27 00:00 KST
            page(p).let { items ->
                items.getValue(later.value).contractSummary.status shouldBe "ACTIVE"
                items.getValue(ending.value).contractSummary.status shouldBe "EXPIRED"
            }
        }

        Then("batched reads: a 1-item page and a 6-item page run the same number of statements (no per-row query) and no SQL builds a status string") {
            val p = prefix()
            clock.set(Instant.parse("2026-11-26T01:00:00Z"))
            // 모두 계약 + 일부는 변경 접수 열림(어느 쪽이 첫 쪽이 되어도 계약·접수 건 일괄 조회가 모두 돈다).
            (1..6).forEach { i -> business("${p}일괄$i").also { contracted(it); if (i % 2 == 0) open(it, ContractIntakeKind.CHANGE) } }
            fun statements(limit: Int): List<String> {
                recorder.statements.clear()
                recorder.observations.clear()
                recorder.recording = true
                try {
                    query.search(BusinessSearchFilter(displayNamePrefix = DisplayName(p), limit = limit)).items.size shouldBe limit
                } finally {
                    recorder.recording = false
                }
                return recorder.statements.toList()
            }
            val one = statements(1)
            val six = statements(6)
            withClue(six.joinToString("\n")) {
                six.size shouldBe one.size
                // 최신 사업자 계약 머리·버전·범위·닫기·사건 + 최신 접수 건 상태 + 목록 = 고정 수(쪽 크기와 무관).
                six.size shouldBe 7
                six.forEach { s ->
                    listOf("'ACTIVE'", "'SUSPENDED'", "'NOT_YET_EFFECTIVE'", "'EXPIRED'", "'TERMINATED'").forEach { literal -> s shouldNotContain literal }
                    // 사건·버전 '사유 및 비고' 원문은 목록에서 읽지 않는다.
                    s shouldNotContain "`reason`"
                }
                // 읽기 전용 REPEATABLE READ 한 TX(목록·계약·접수 건이 같은 시점).
                recorder.observations.all { it.inTransaction && it.readOnly } shouldBe true
            }
        }
    }
})
