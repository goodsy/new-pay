package com.paycore.master.merchant.adapter.query

import com.paycore.master.jooq.generated.Tables.BUSINESS
import com.paycore.master.jooq.generated.Tables.BUSINESS_REPRESENTATIVE
import com.paycore.master.jooq.generated.Tables.BUSINESS_SALES_MANAGER
import com.paycore.master.jooq.generated.Tables.CONTRACT_INTAKE
import com.paycore.master.merchant.application.provided.BusinessListCursor
import com.paycore.master.merchant.application.provided.BusinessListSort
import com.paycore.master.merchant.application.provided.BusinessListSortDirection
import com.paycore.master.merchant.application.provided.BusinessSearchFilter
import com.paycore.master.merchant.application.required.BusinessDirectoryReader
import com.paycore.master.merchant.application.required.BusinessDirectoryRow
import com.paycore.master.merchant.application.required.BusinessDirectorySnapshot
import com.paycore.master.merchant.application.required.StoredRowInvariantViolation
import com.paycore.master.merchant.domain.BusinessId
import com.paycore.master.merchant.domain.ContractIntakeStatus
import org.jooq.Condition
import org.jooq.DSLContext
import org.jooq.Field
import org.jooq.SortField
import org.jooq.impl.DSL
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Isolation
import org.springframework.transaction.annotation.Transactional
import java.time.Instant
import java.time.LocalDateTime

/**
 * 사업자 목록(BUSINESS-PROFILE-001 §6.2, jOOQ 읽기 전용 — CQRS). `business`에서 출발하므로 **가맹점 0개 사업자도 나온다**(D-BIZ-004 — 가맹점 검색의 `JOIN business`와 다름).
 * BIZ-GUIDE-ALIGN-001 S2(§4.1·§4.2 — 제안 BR-BIZ-444·445): 정렬 = `(정렬 열, business_id)` 같은 방향(유일·안정 — 기본 `(created_at, business_id) DESC`), keyset = 값 커서(앞 쪽 마지막 행의
 * 정렬 값·사업자 키 — DESC `k < :k OR (k = :k AND business_id < :id)`, ASC는 반대; 행 값 비교 대신 풀어 쓴 OR), `limit + 1`행으로 다음 쪽 판정(C-28). 상호 정렬은 `utf8mb4_0900_bin` 문자 코드 순.
 * 조건: 수정일 기간(`updated_at`), 영업 담당자(현재 배정 `current_key` = 사업자 키 — V29 생성 열, V31 색인 `(manager_ref, current_key)`), 계약 상태([JooqBusinessContractStatusCondition] —
 * Domain 판정과 같은 SQL, 판정 시각 = 호출자가 조회 전에 정한 `at`).
 *
 * SELECT 목록(시험이 SQL로 고정): 번호는 원문(BRN-UNMASK-001 — D-BIZ-007: 조회 응답 원문 10자리, 응답 필드 `registrationNumber`), 대표자는 현재 첫 순서 이름 **원문**·현재 수만
 * (ADMIN-BIZ-UI-FB-001 B3 — D-GOV-028 ①: 목록 대표자 원문, 역할별 마스킹·목록 조회 감사는 ADMIN이 한다 — MASTER는 ADMIN 역할을 검증할 수 없다, D-ADMIN-005), 가맹점 수.
 * **연락처·주소·법인등록번호는 SELECT하지 않는다**(§9). 대표자 원문은 로그·`toString`에 남기지 않는다(BR-BIZ-043 — [BusinessDirectoryRow.toString]).
 * 상호 앞부분 일치는 `LIKE ? ESCAPE '!'`(`%`·`_`·`!`를 `!`로 이스케이프 — 입력이 와일드카드가 되지 않는다, C-5 — [MasterSqlText.likePrefix], 가맹점명 검색과 공유). 조건과 정렬 열이 다른 색인을
 * 쓰면 범위를 읽은 뒤 다시 정렬한다(filesort — L-11, LIVE Gate에서 EXPLAIN 기록).
 *
 * ADMIN-BIZ-UI-FB-001 B2: 행에 `created_at`('최초 저장일' — D-GOV-008 ②). 같은 TX에서 그 쪽 사업자들의 최신 사업자 계약([JooqLatestBusinessContracts] — 머리 1 + 하위 표 4)·최신 접수 건
 * 상태(1)를 `IN (…)` 일괄로 읽는다 — 쪽 크기와 무관한 고정 문장 수(행마다 조회 없음). '계약 상태' **칸 값**은 Query Service가 Domain으로 계산하고, **검색 조건**은 같은 판정의 SQL
 * ([JooqBusinessContractStatusCondition] — 대조 시험 고정, BIZ-GUIDE-ALIGN-001 §4.4)이다. 사유 원문은 읽지 않는다.
 */
@Component
class JooqBusinessDirectoryReader(private val dsl: DSLContext) : BusinessDirectoryReader {

    private val latestContracts = JooqLatestBusinessContracts(dsl)

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    override fun search(filter: BusinessSearchFilter, at: Instant): BusinessDirectorySnapshot {
        val conditions = mutableListOf<Condition>()
        filter.displayNamePrefix?.let { conditions += BUSINESS.DISPLAY_NAME.like(MasterSqlText.likePrefix(it.value), MasterSqlText.ESCAPE) }
        filter.businessType?.let { conditions += BUSINESS.BUSINESS_TYPE.eq(it.name) }
        filter.registrationStatus?.let { conditions += BUSINESS.REGISTRATION_STATUS.eq(it.name) }
        filter.createdAtFrom?.let { conditions += BUSINESS.CREATED_AT.ge(MasterSqlText.utcLiteral(it)) }
        filter.createdAtBefore?.let { conditions += BUSINESS.CREATED_AT.lt(MasterSqlText.utcLiteral(it)) }
        filter.updatedAtFrom?.let { conditions += BUSINESS.UPDATED_AT.ge(MasterSqlText.utcLiteral(it)) }
        filter.updatedAtBefore?.let { conditions += BUSINESS.UPDATED_AT.lt(MasterSqlText.utcLiteral(it)) }
        filter.salesManager?.let { manager ->
            // 현재 배정만(종료 배정 제외): current_key = IF(effective_to IS NULL, business_id, NULL) — V29 생성 열.
            val bsm = BUSINESS_SALES_MANAGER
            conditions += DSL.exists(DSL.selectOne().from(bsm).where(bsm.MANAGER_REF.eq(manager.value).and(bsm.CURRENT_KEY.eq(BUSINESS.BUSINESS_ID))))
        }
        filter.contractStatus?.let { conditions += JooqBusinessContractStatusCondition.of(it, at) }
        filter.after?.let { conditions += keyset(it) }

        val rep = BUSINESS_REPRESENTATIVE
        val currentRep = rep.BUSINESS_ID.eq(BUSINESS.BUSINESS_ID).and(rep.EFFECTIVE_TO.isNull)
        val firstRepresentative = DSL.field(
            DSL.select(rep.NAME).from(rep).where(currentRep).orderBy(rep.DISPLAY_ORDER).limit(1),
        )
        val representativeCount = DSL.field(DSL.selectCount().from(rep).where(currentRep))
        val merchantCount = MasterSqlText.merchantCount()

        val rows = dsl.select(
            BUSINESS.BUSINESS_ID, BUSINESS.DISPLAY_NAME, MasterSqlText.registrationNumber(), BUSINESS.BUSINESS_TYPE, BUSINESS.REGISTRATION_STATUS,
            BUSINESS.VERIFICATION_STATUS, firstRepresentative, representativeCount, merchantCount, MasterSqlText.instant(BUSINESS.CREATED_AT),
            MasterSqlText.instant(BUSINESS.UPDATED_AT),
        )
            .from(BUSINESS)
            .where(conditions)
            .orderBy(order(filter.sort, filter.direction))
            .limit(filter.limit + 1)
            .fetch { r ->
                BusinessDirectoryRow(
                    businessId = r.value1(), businessName = r.value2(), registrationNumber = r.value3(), businessType = r.value4(),
                    registrationStatus = r.value5(), verificationStatus = r.value6(), representativeName = r.value7(),
                    representativeCount = r.value8().toLong(), merchantCount = r.value9().toLong(), createdAt = Instant.parse(r.value10()),
                    updatedAt = Instant.parse(r.value11()),
                )
            }
        val page = rows.take(filter.limit)
        val ids = page.map { BusinessId(it.businessId) }
        return BusinessDirectorySnapshot(
            rows = page,
            next = if (rows.size > filter.limit) cursorAt(page.last(), filter) else null,
            latestContracts = latestContracts.of(ids),
            latestIntakeStatuses = latestIntakeStatuses(ids),
        )
    }

    /** 정렬 열 + 사업자 키, 같은 방향. */
    private fun order(sort: BusinessListSort, direction: BusinessListSortDirection): List<SortField<*>> {
        fun <T> by(field: Field<T>): SortField<T> = if (direction == BusinessListSortDirection.DESC) field.desc() else field.asc()
        val column: Field<*> = when (sort) {
            BusinessListSort.CREATED_AT -> BUSINESS.CREATED_AT
            BusinessListSort.UPDATED_AT -> BUSINESS.UPDATED_AT
            BusinessListSort.DISPLAY_NAME -> BUSINESS.DISPLAY_NAME
        }
        return listOf(by(column), by(BUSINESS.BUSINESS_ID))
    }

    /** 값 커서 다음 자리: DESC `k < :k OR (k = :k AND id < :id)`, ASC는 부등호 반대. 시각은 UTC 벽시계 리터럴, 상호는 바인드 값(열 collation `utf8mb4_0900_bin` 비교). */
    private fun keyset(cursor: BusinessListCursor): Condition {
        val desc = cursor.direction == BusinessListSortDirection.DESC
        val id = cursor.businessId.value
        val tie = if (desc) BUSINESS.BUSINESS_ID.lt(id) else BUSINESS.BUSINESS_ID.gt(id)
        fun <T> after(column: Field<T>, value: Field<T>): Condition = (if (desc) column.lt(value) else column.gt(value)).or(column.eq(value).and(tie))
        return when (val key = cursor.key) {
            is BusinessListCursor.Key.At -> {
                val column: Field<LocalDateTime?> = if (cursor.sort == BusinessListSort.CREATED_AT) BUSINESS.CREATED_AT else BUSINESS.UPDATED_AT
                after(column, MasterSqlText.utcLiteral(key.at))
            }
            is BusinessListCursor.Key.Name -> after(BUSINESS.DISPLAY_NAME, DSL.`val`(key.value))
        }
    }

    private fun cursorAt(row: BusinessDirectoryRow, filter: BusinessSearchFilter): BusinessListCursor = BusinessListCursor(
        BusinessId(row.businessId), filter.sort, filter.direction,
        when (filter.sort) {
            BusinessListSort.CREATED_AT -> BusinessListCursor.Key.At(row.createdAt)
            BusinessListSort.UPDATED_AT -> BusinessListCursor.Key.At(row.updatedAt)
            BusinessListSort.DISPLAY_NAME -> BusinessListCursor.Key.Name(row.businessName)
        },
    )

    /** ADMIN-BIZ-UI-FB-001 B2: 쪽 사업자들의 최신 접수 건(접수 순번 최대) 상태 — 한 문장 일괄. 상태 문자열은 Domain 열거로 읽는다(모르는 값 = 불변식 위반 → 위로). */
    private fun latestIntakeStatuses(ids: List<BusinessId>): Map<BusinessId, ContractIntakeStatus> {
        if (ids.isEmpty()) return emptyMap()
        val i = CONTRACT_INTAKE
        val newer = CONTRACT_INTAKE.`as`("newer")
        return dsl.select(i.BUSINESS_ID, i.STATUS)
            .from(i)
            .where(i.BUSINESS_ID.`in`(ids.map { it.value }))
            .andNotExists(DSL.selectOne().from(newer).where(newer.BUSINESS_ID.eq(i.BUSINESS_ID).and(newer.INTAKE_SEQ.gt(i.INTAKE_SEQ))))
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
