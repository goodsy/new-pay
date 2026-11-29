package com.paycore.master.merchant.adapter.query

import com.paycore.master.jooq.generated.Tables.BUSINESS
import com.paycore.master.jooq.generated.Tables.BUSINESS_REPRESENTATIVE
import com.paycore.master.jooq.generated.Tables.BUSINESS_SALES_MANAGER
import com.paycore.master.jooq.generated.Tables.CONTRACT_INTAKE
import com.paycore.master.merchant.application.provided.BusinessListCriteria
import com.paycore.master.merchant.application.provided.BusinessListSort
import com.paycore.master.merchant.application.provided.BusinessListSortDirection
import com.paycore.master.merchant.application.required.BusinessDirectoryRow
import com.paycore.master.merchant.application.required.StoredRowInvariantViolation
import com.paycore.master.merchant.domain.BusinessId
import com.paycore.master.merchant.domain.ContractIntakeStatus
import org.jooq.Condition
import org.jooq.DSLContext
import org.jooq.Field
import org.jooq.SortField
import org.jooq.impl.DSL
import java.time.Instant

/**
 * 사업자 목록 SQL 조각의 **한 곳**(BIZ-GUIDE-ALIGN-001 §6.2 — 목록 [JooqBusinessDirectoryReader]와 내보내기 [JooqBusinessExportReader]가 같은 조건·정렬·행 SELECT를 쓴다, 조건 규칙 한 곳).
 * [budget] = 문장마다 jOOQ `queryTimeout`([JooqStatementBudget] — 기본 [JooqStatementBudget.NONE] = 0, 목록 기존 동작; 내보내기만 전체 예산을 건다).
 * 자기 TX를 열지 않는다 — 호출 Reader의 읽기 전용 REPEATABLE READ TX 안에서 같은 스냅샷으로 읽는다. 조건·정렬·SELECT 목록의 의미는 [JooqBusinessDirectoryReader] KDoc.
 */
internal class JooqBusinessListQuery(private val dsl: DSLContext, private val budget: JooqStatementBudget = JooqStatementBudget.NONE) {

    /** 조건(커서 제외): 상호 앞부분·구분·등록 상태·최초 저장일·수정일 기간·영업 담당자 현재 배정·계약 상태(판정 시각 [at] — [JooqBusinessContractStatusCondition]). */
    fun conditions(criteria: BusinessListCriteria, at: Instant): List<Condition> = buildList {
        criteria.displayNamePrefix?.let { add(BUSINESS.DISPLAY_NAME.like(MasterSqlText.likePrefix(it.value), MasterSqlText.ESCAPE)) }
        criteria.businessType?.let { add(BUSINESS.BUSINESS_TYPE.eq(it.name)) }
        criteria.registrationStatus?.let { add(BUSINESS.REGISTRATION_STATUS.eq(it.name)) }
        criteria.createdAtFrom?.let { add(BUSINESS.CREATED_AT.ge(MasterSqlText.utcLiteral(it))) }
        criteria.createdAtBefore?.let { add(BUSINESS.CREATED_AT.lt(MasterSqlText.utcLiteral(it))) }
        criteria.updatedAtFrom?.let { add(BUSINESS.UPDATED_AT.ge(MasterSqlText.utcLiteral(it))) }
        criteria.updatedAtBefore?.let { add(BUSINESS.UPDATED_AT.lt(MasterSqlText.utcLiteral(it))) }
        criteria.salesManager?.let { manager ->
            // 현재 배정만(종료 배정 제외): current_key = IF(effective_to IS NULL, business_id, NULL) — V29 생성 열.
            val bsm = BUSINESS_SALES_MANAGER
            add(DSL.exists(DSL.selectOne().from(bsm).where(bsm.MANAGER_REF.eq(manager.value).and(bsm.CURRENT_KEY.eq(BUSINESS.BUSINESS_ID)))))
        }
        criteria.contractStatus?.let { add(JooqBusinessContractStatusCondition.of(it, at)) }
    }

    /** 정렬 열 + 사업자 키, 같은 방향(유일·안정). */
    fun order(sort: BusinessListSort, direction: BusinessListSortDirection): List<SortField<*>> {
        fun <T> by(field: Field<T>): SortField<T> = if (direction == BusinessListSortDirection.DESC) field.desc() else field.asc()
        val column: Field<*> = when (sort) {
            BusinessListSort.CREATED_AT -> BUSINESS.CREATED_AT
            BusinessListSort.UPDATED_AT -> BUSINESS.UPDATED_AT
            BusinessListSort.DISPLAY_NAME -> BUSINESS.DISPLAY_NAME
        }
        return listOf(by(column), by(BUSINESS.BUSINESS_ID))
    }

    /** 목록 행 SELECT(번호·대표자 원문 — 연락처·주소·법인등록번호 없음) — [fetchLimit]행까지. */
    fun rows(conditions: List<Condition>, order: List<SortField<*>>, fetchLimit: Int): List<BusinessDirectoryRow> {
        val rep = BUSINESS_REPRESENTATIVE
        val currentRep = rep.BUSINESS_ID.eq(BUSINESS.BUSINESS_ID).and(rep.EFFECTIVE_TO.isNull)
        val firstRepresentative = DSL.field(
            DSL.select(rep.NAME).from(rep).where(currentRep).orderBy(rep.DISPLAY_ORDER).limit(1),
        )
        val representativeCount = DSL.field(DSL.selectCount().from(rep).where(currentRep))
        val merchantCount = MasterSqlText.merchantCount()
        return dsl.select(
            BUSINESS.BUSINESS_ID, BUSINESS.DISPLAY_NAME, MasterSqlText.registrationNumber(), BUSINESS.BUSINESS_TYPE, BUSINESS.REGISTRATION_STATUS,
            BUSINESS.VERIFICATION_STATUS, firstRepresentative, representativeCount, merchantCount, MasterSqlText.instant(BUSINESS.CREATED_AT),
            MasterSqlText.instant(BUSINESS.UPDATED_AT),
        )
            .from(BUSINESS)
            .where(conditions)
            .orderBy(order)
            .limit(fetchLimit)
            .queryTimeout(budget.nextTimeoutSeconds())
            .fetch { r ->
                BusinessDirectoryRow(
                    businessId = r.value1(), businessName = r.value2(), registrationNumber = r.value3(), businessType = r.value4(),
                    registrationStatus = r.value5(), verificationStatus = r.value6(), representativeName = r.value7(),
                    representativeCount = r.value8().toLong(), merchantCount = r.value9().toLong(), createdAt = Instant.parse(r.value10()),
                    updatedAt = Instant.parse(r.value11()),
                )
            }
    }

    /** ADMIN-BIZ-UI-FB-001 B2: 사업자들의 최신 접수 건(접수 순번 최대) 상태 — 한 문장 일괄. 상태 문자열은 Domain 열거로 읽는다(모르는 값 = 불변식 위반 → 위로). */
    fun latestIntakeStatuses(ids: List<BusinessId>): Map<BusinessId, ContractIntakeStatus> {
        if (ids.isEmpty()) return emptyMap()
        val i = CONTRACT_INTAKE
        val newer = CONTRACT_INTAKE.`as`("newer")
        return dsl.select(i.BUSINESS_ID, i.STATUS)
            .from(i)
            .where(i.BUSINESS_ID.`in`(ids.map { it.value }))
            .andNotExists(DSL.selectOne().from(newer).where(newer.BUSINESS_ID.eq(i.BUSINESS_ID).and(newer.INTAKE_SEQ.gt(i.INTAKE_SEQ))))
            .queryTimeout(budget.nextTimeoutSeconds())
            .fetch()
            .associate { r ->
                val id = BusinessId(r.value1())
                val status = try {
                    ContractIntakeStatus.valueOf(r.value2())
                } catch (violation: IllegalArgumentException) {
                    throw StoredRowInvariantViolation(id, StoredRowInvariantViolation.Aggregate.INTAKE, violation)
                }
                id to status
            }
    }
}
