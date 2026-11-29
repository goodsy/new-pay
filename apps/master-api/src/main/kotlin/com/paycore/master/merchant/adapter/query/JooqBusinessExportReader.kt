package com.paycore.master.merchant.adapter.query

import com.paycore.master.merchant.application.provided.BusinessExportFilter
import com.paycore.master.merchant.application.required.BusinessExportReader
import com.paycore.master.merchant.application.required.BusinessExportSnapshot
import com.paycore.master.merchant.domain.BusinessId
import org.jooq.DSLContext
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Isolation
import org.springframework.transaction.annotation.Transactional
import java.time.Instant

/**
 * 사업자 목록 내보내기 읽기(BIZ-GUIDE-ALIGN-001 §6.2 안 (b) — jOOQ 읽기 전용, CQRS 조회, 제안 BR-BIZ-461).
 * - **한 읽기 TX**(REPEATABLE READ, read-only) + 호출자가 정한 **한 판정 시각** `at`: 목록 Reader와 같은 조건·정렬·행 SELECT([JooqBusinessListQuery] — 같은 함수)로 커서 없이 `limit + 1`행.
 *   쪽을 반복해 읽지 않으므로 파일 안에 쪽 사이 변경으로 인한 건너뜀·반복이 생기지 않는다(§6.2 (a) 비채택 근거).
 * - `limit`을 넘으면 계약·접수 건을 읽지 않고 [BusinessExportSnapshot.OVER_LIMIT](행 없음 — 부분 데이터를 보내지 않음, E-2).
 * - 아니면 그 행들의 최신 사업자 계약·최신 접수 건 상태를 같은 TX에서 고정 수 문장으로 일괄 읽는다(행마다 조회 없음).
 * - 시간 상한(리뷰 MINOR-2): 읽기 한 번 **전체 예산** [READ_BUDGET_MILLIS]를 문장(최대 7개 — 행 1 + 계약 5 + 접수 1)마다 남은 시간으로 jOOQ `queryTimeout`에 건다
 *   ([JooqStatementBudget] — 전체 ≤ 예산 + 1초 < ADMIN 내보내기 read timeout 15s Demo, §6.2). 상수(Demo 값 — 운영값 아님) — LIVE Gate EXPLAIN·지연 기록과 함께 ADMIN timeout과 같이 다시 정한다.
 */
@Component
class JooqBusinessExportReader(private val dsl: DSLContext) : BusinessExportReader {

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    override fun read(filter: BusinessExportFilter, at: Instant): BusinessExportSnapshot {
        val budget = JooqStatementBudget.startingNow(READ_BUDGET_MILLIS)
        val list = JooqBusinessListQuery(dsl, budget)
        val latestContracts = JooqLatestBusinessContracts(dsl, budget)
        val criteria = filter.criteria
        val rows = list.rows(list.conditions(criteria, at), list.order(criteria.sort, criteria.direction), filter.limit + 1)
        if (rows.size > filter.limit) return BusinessExportSnapshot.OVER_LIMIT
        val ids = rows.map { BusinessId(it.businessId) }
        return BusinessExportSnapshot(rows, more = false, latestContracts = latestContracts.of(ids), latestIntakeStatuses = list.latestIntakeStatuses(ids))
    }

    companion object {
        /** 내보내기 읽기 한 번의 전체 시간 예산(ms — Demo 값, 운영값 아님). 예산 + 1초(올림)가 ADMIN 내보내기 read timeout(Demo 15s)보다 작아야 한다(시험 고정). */
        const val READ_BUDGET_MILLIS = 12_000L

        /** 한 읽기의 최대 문장 수(행 1 + 최신 계약 5 + 접수 건 1) — 예산 관계 시험용 기록. */
        const val MAX_STATEMENTS = 7
    }
}
