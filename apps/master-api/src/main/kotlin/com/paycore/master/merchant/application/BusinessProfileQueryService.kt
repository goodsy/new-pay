package com.paycore.master.merchant.application

import com.paycore.master.merchant.application.provided.BusinessContractSummary
import com.paycore.master.merchant.application.provided.BusinessDetailView
import com.paycore.master.merchant.application.provided.BusinessDirectoryPage
import com.paycore.master.merchant.application.provided.BusinessExportFilter
import com.paycore.master.merchant.application.provided.BusinessExportPage
import com.paycore.master.merchant.application.provided.BusinessListContractStatus
import com.paycore.master.merchant.application.provided.BusinessHistoryPage
import com.paycore.master.merchant.application.provided.BusinessProfileQueryUseCase
import com.paycore.master.merchant.application.provided.BusinessSearchFilter
import com.paycore.master.merchant.application.provided.BusinessSummary
import com.paycore.master.merchant.application.provided.ContractIntakeSectionView
import com.paycore.master.merchant.application.required.BusinessDetailReader
import com.paycore.master.merchant.application.required.BusinessDirectoryReader
import com.paycore.master.merchant.application.required.BusinessExportReader
import com.paycore.master.merchant.application.required.BusinessHistoryReader
import com.paycore.master.merchant.application.required.BusinessLookupReader
import com.paycore.master.merchant.application.required.ContractIntakeReader
import com.paycore.master.merchant.application.required.MasterClock
import com.paycore.master.merchant.application.required.MasterOperationalMetrics
import com.paycore.master.merchant.application.required.StoredRowInvariantViolation
import com.paycore.master.merchant.domain.BusinessContract
import java.time.Instant
import java.time.temporal.ChronoUnit
import com.paycore.master.merchant.domain.BusinessId
import com.paycore.master.merchant.domain.BusinessRegistrationNumber
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service

/**
 * [BusinessProfileQueryUseCase](BUSINESS-PROFILE-001 BIZ-2 — Application Query Service): jOOQ 읽기 Port에 위임한다. 쓰기·잠금·Aggregate 로드 없음(CQRS — 명령 측
 * `BusinessRepository`를 쓰지 않는다). 중복 거절 요약([existingSummary])도 같은 상세 읽기 Port로 TX 밖(명령 commit 뒤)에서 읽는다(m-1 — 실패는 호출자가 503).
 */
@Service
class BusinessProfileQueryService(
    private val directory: BusinessDirectoryReader,
    private val exports: BusinessExportReader,
    private val lookups: BusinessLookupReader,
    private val details: BusinessDetailReader,
    private val histories: BusinessHistoryReader,
    private val contractIntakes: ContractIntakeReader,
    private val clock: MasterClock,
    private val metrics: MasterOperationalMetrics,
) : BusinessProfileQueryUseCase {

    /**
     * ADMIN-BIZ-UI-FB-001 B2: 목록 한 쪽 + 항목마다 '계약 상태'([BusinessContractSummary] — 최신 계약이 있으면 판정 시각(MASTER 시계, ms)에 Domain `statusAt`, 없으면 최신 접수 건 상태,
     * 둘 다 없으면 NONE). 계약·접수 건은 Reader가 같은 스냅샷에서 쪽 단위 일괄로 읽는다. 저장 행 불변식 위반은 숨기지 않는다 — 값 없는 ERROR 경보 뒤 결함(호출자 503, 번호 조회 MINOR-3와 같은 규칙).
     *
     * BIZ-GUIDE-ALIGN-001 §4.4: 판정 시각 `at`은 **조회 전에** 정해 Reader(계약 상태 조건의 SQL 판정)와 칸 계산에 같이 쓴다 — 같은 스냅샷이면 칸 = 조건(`judgedAt`도 둘 다 같은 식).
     * 어긋남 방어: 계약 상태 조건으로 나온 행의 Domain 칸 값이 조건과 다르면 행은 그대로 돌려주고(표시 진실은 Domain) 값 없는 WARN + 지표
     * [MasterOperationalMetrics.businessListContractFilterDrift](label 없음)를 남긴다. 결제·정산 효과 없음(BR-BIZ-313 — 표시용).
     */
    override fun search(filter: BusinessSearchFilter): BusinessDirectoryPage {
        val at = clock.now().truncatedTo(ChronoUnit.MILLIS)
        val snapshot = loading("businessList") { directory.search(filter, at) }
        val items = snapshot.rows.map { row ->
            val id = BusinessId(row.businessId)
            row.toItem(BusinessContractSummary.of(snapshot.latestContracts[id], snapshot.latestIntakeStatuses[id], at))
        }
        detectDrift(filter.contractStatus, items.map { it.contractSummary })
        return BusinessDirectoryPage(items, snapshot.next)
    }

    /**
     * BIZ-GUIDE-ALIGN-001 §6.2(제안 BR-BIZ-461): 판정 시각 `at`을 **조회 전에** 한 번 정하고 한 읽기 TX에서 `limit + 1`행 — 넘으면 항목 없이 `more = true`. 칸 값은 목록과 같은 Domain 계산
     * ([BusinessContractSummary.of] — 파일 전체가 한 시각 기준), 마스킹은 여기서(MASTER — 원문이 ADMIN으로 나가지 않음, 제안 BR-BIZ-460). 불변식 위반·어긋남 처리는 목록과 같다.
     */
    override fun export(filter: BusinessExportFilter): BusinessExportPage {
        val at = clock.now().truncatedTo(ChronoUnit.MILLIS)
        val snapshot = loading("businessExport") { exports.read(filter, at) }
        if (snapshot.more) return BusinessExportPage(emptyList(), more = true, evaluatedAt = at)
        val items = snapshot.rows.map { row ->
            val id = BusinessId(row.businessId)
            row.toExportItem(BusinessContractSummary.of(snapshot.latestContracts[id], snapshot.latestIntakeStatuses[id], at))
        }
        detectDrift(filter.criteria.contractStatus, items.map { it.contractSummary })
        return BusinessExportPage(items, more = false, evaluatedAt = at)
    }

    private fun <T> loading(scope: String, read: () -> T): T = try {
        read()
    } catch (e: StoredRowInvariantViolation) {
        // 리뷰 m-1: 어느 사업자(내부 키)·어느 묶음(contract|intake)인지 — 값·사유·번호·이름 없음.
        log.error(
            "stored rows violate a domain invariant alert=BUSINESS_CONTRACT_LOAD_INVARIANT scope={} businessId={} aggregate={}",
            scope, e.businessId.value, e.aggregate.label,
        )
        throw e
    } catch (e: IllegalArgumentException) {
        // 리뷰 n-1: 계약·접수 건 복원 밖(행 키 형식 등)은 묶음을 단정하지 않는다.
        log.error("stored rows violate a domain invariant alert=BUSINESS_DIRECTORY_LOAD_INVARIANT scope={} aggregate=unknown", scope)
        throw e
    }

    /** 계약 상태 조건으로 나온 행의 Domain 칸 값이 조건과 다르면 행은 그대로 두고 값 없는 WARN + 지표(label 없음). */
    private fun detectDrift(wanted: BusinessListContractStatus?, summaries: List<BusinessContractSummary>) {
        wanted ?: return
        val drifted = summaries.count { !wanted.matches(it) }
        if (drifted > 0) {
            log.warn("business list contract filter drift alert=BUSINESS_LIST_CONTRACT_FILTER_DRIFT rows={}", drifted)
            repeat(drifted) { metrics.businessListContractFilterDrift() }
        }
    }

    override fun lookup(number: BusinessRegistrationNumber): List<BusinessSummary> = listOfNotNull(lookups.lookup(number))

    /**
     * 저장 행 불변식 위반(데이터 손상 신호)은 null로 숨기지 않는다 — 명령 경로(2b·2c·FLOW-3)와 같은 값 없는 ERROR 경보 뒤 결함으로 올린다(리뷰 MINOR-3 — 호출자 503).
     */
    override fun businessContractStatus(businessId: BusinessId): String? {
        val contract = try {
            contractIntakes.latestContract(businessId)
        } catch (e: IllegalArgumentException) {
            log.error("stored rows violate a domain invariant alert=BUSINESS_CONTRACT_LOAD_INVARIANT businessId={} aggregate=contract", businessId.value)
            throw e
        }
        return contract?.statusAt(clock.now().truncatedTo(ChronoUnit.MILLIS))?.name
    }

    private val log = LoggerFactory.getLogger(BusinessProfileQueryService::class.java)

    override fun detail(businessId: BusinessId): BusinessDetailView? = details.read(businessId)

    override fun history(businessId: BusinessId, afterSeq: Long): BusinessHistoryPage? {
        require(afterSeq >= 0) { "afterSeq must not be negative" }
        return histories.page(businessId, afterSeq)
    }

    override fun existingSummary(businessId: BusinessId): BusinessSummary? = details.summary(businessId)

    /** FLOW-2b(§4B.11 1): 사업자 계약 칸 = 최신 계약의 상태·적용 중/예정 버전을 조회 시각(MASTER 시계, ms)에 Domain이 계산(표시용 — 판정 아님). */
    override fun contractIntakes(businessId: BusinessId): ContractIntakeSectionView? = contractIntakes.section(businessId)?.let { section ->
        val at = clock.now().truncatedTo(ChronoUnit.MILLIS)
        section.view.copy(judgedAt = at, businessContract = section.contract?.let { contractView(it, section.linkedMerchantCount, at) })
    }

    private fun contractView(c: BusinessContract, linked: Int, at: Instant) = ContractIntakeSectionView.BusinessContractView(
        contractSeq = c.id.contractSeq, migrated = c.migrated, status = c.statusAt(at).name, applyingVersionNo = c.applyingVersionAt(at)?.versionNo,
        scheduledVersionNo = c.scheduledVersionAt(at)?.versionNo, linkedMerchantCount = linked, createdAt = c.createdAt, createdBy = c.createdBy.value,
        versions = c.versions.map { v ->
            ContractIntakeSectionView.Version(
                versionNo = v.versionNo, migrated = v.migrated, originIntakeSeq = v.originIntakeSeq, startsAt = v.startsAt, startDate = v.startDate, endDate = v.endDate,
                services = v.services.map { it.name }.sorted(), documentRef = v.document?.value, closedAt = c.closes.firstOrNull { it.versionNo == v.versionNo }?.closedAt,
                createdAt = v.createdAt, createdBy = v.createdBy.value,
            )
        },
        events = c.events.map { ContractIntakeSectionView.Event(it.eventSeq, it.kind.name, it.evidence?.value, it.actor.value, it.occurredAt) },
    )
}
