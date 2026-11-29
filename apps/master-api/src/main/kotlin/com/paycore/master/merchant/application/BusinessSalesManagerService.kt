package com.paycore.master.merchant.application

import com.paycore.master.merchant.application.provided.AdminCommandResult
import com.paycore.master.merchant.application.provided.AdminOperation
import com.paycore.master.merchant.application.provided.AssignBusinessSalesManagerCommand
import com.paycore.master.merchant.application.provided.BusinessSalesManagerCommandUseCase
import com.paycore.master.merchant.application.required.AdminRequestStore
import com.paycore.master.merchant.application.required.BusinessRepository
import com.paycore.master.merchant.application.required.BusinessSalesManagerStore
import com.paycore.master.merchant.application.required.MasterChangeLog
import com.paycore.master.merchant.application.required.MasterClock
import com.paycore.master.merchant.application.required.MasterIdGenerator
import com.paycore.master.merchant.application.required.MasterOperationalMetrics
import com.paycore.master.merchant.application.required.RequestFingerprintDigester
import com.paycore.master.merchant.domain.MasterRejection
import com.paycore.master.merchant.domain.MasterRuleViolation
import org.springframework.stereotype.Service
import org.springframework.transaction.PlatformTransactionManager

/**
 * 영업 담당자 지정·변경·해제 Use Case(ADMIN-BIZ-UI-FB-001 B4 — 명세 rev 0.3a §4.5). [AdminCommandExecutor] **이력 전용 모드**(Outbox·Snapshot 발행기 없음 — 사업자 계약 명령 선례,
 * 소비자 없는 이벤트를 만들지 않는다). 한 로컬 TX: `admin_request` 예약 → 사업자 행 `PESSIMISTIC_WRITE`(`BusinessRepository.lock` — version 증가 없음, 없으면 `BUSINESS_NOT_FOUND`)
 * → `lockedNow` → 배정 상태 읽기 → Domain 판정([com.paycore.master.merchant.domain.Business.assignSalesManager] — 거절 표 2~6) → 종료 → flush → 새 행 → 이력 → `admin_request` 결과.
 * 잠금 순서: admin_request → business → business_sales_manager(같은 사업자 범위). 같은 사업자 동시 배정은 사업자 행 잠금으로 줄을 서고, 뒤쪽은 커밋된 최신 순번을 보고
 * `BUSINESS_SALES_MANAGER_CHANGED`로 거절된다(`uk_bsm_current`는 이중 방어). 로그에 계정 참조·사유 원문 없음(실행기 공통 — 연산·상관 ID만).
 */
@Service
class BusinessSalesManagerService(
    transactionManager: PlatformTransactionManager,
    requests: AdminRequestStore,
    changeLog: MasterChangeLog,
    ids: MasterIdGenerator,
    clock: MasterClock,
    metrics: MasterOperationalMetrics,
    fingerprints: RequestFingerprintDigester,
    private val businesses: BusinessRepository,
    private val salesManagers: BusinessSalesManagerStore,
) : BusinessSalesManagerCommandUseCase {

    private val executor = AdminCommandExecutor(transactionManager, requests, changeLog, null, ids, clock, metrics, null, fingerprints)

    override fun assign(command: AssignBusinessSalesManagerCommand): AdminCommandResult =
        executor.execute(AdminOperation.ASSIGN_BUSINESS_SALES_MANAGER, command.request, fingerprint(command)) { work ->
            BusinessSalesManagerRefs.requireWritable(command.manager, command.request.actor)
            val business = businesses.lock(command.businessId) ?: throw MasterRuleViolation(MasterRejection.BUSINESS_NOT_FOUND)
            work.lockedNow()
            val state = salesManagers.state(command.businessId)
            val change = business.assignSalesManager(state, command.expectedCurrent, command.manager, work.now, command.request.actor)
            work.beginWrites()
            salesManagers.apply(change)
            work.recordHistory(
                AGG_BUSINESS, command.businessId.value, BusinessHistoryEntries.SALES_MANAGER_ASSIGNED,
                BusinessHistoryEntries.salesManagerDetail(change, business.version, command.reason),
            )
            command.businessId.value
        }

    /** 멱등 지문 필드(공통 제외 — 대상·담당자(해제 null `~`)·기대 순번·사유). 저장 값은 `h1:` HMAC(SEC-BIZ-001). */
    private fun fingerprint(c: AssignBusinessSalesManagerCommand): List<String?> =
        listOf(c.businessId.value, c.manager?.value, c.expectedCurrent.toString(), c.reason?.value)

    private companion object {
        const val AGG_BUSINESS = "Business"
    }
}
