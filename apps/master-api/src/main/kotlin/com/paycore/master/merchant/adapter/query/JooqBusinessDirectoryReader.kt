package com.paycore.master.merchant.adapter.query

import com.paycore.master.jooq.generated.Tables.BUSINESS
import com.paycore.master.jooq.generated.Tables.BUSINESS_REPRESENTATIVE
import com.paycore.master.jooq.generated.Tables.MERCHANT
import com.paycore.master.jooq.generated.Tables.CONTRACT_INTAKE
import com.paycore.master.merchant.application.provided.BusinessSearchFilter
import com.paycore.master.merchant.application.required.BusinessDirectoryReader
import com.paycore.master.merchant.application.required.BusinessDirectoryRow
import com.paycore.master.merchant.application.required.BusinessDirectorySnapshot
import com.paycore.master.merchant.application.required.StoredRowInvariantViolation
import com.paycore.master.merchant.domain.BusinessId
import com.paycore.master.merchant.domain.ContractIntakeStatus
import org.jooq.Condition
import org.jooq.DSLContext
import org.jooq.impl.DSL
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Isolation
import org.springframework.transaction.annotation.Transactional
import java.time.Instant

/**
 * 사업자 목록(BUSINESS-PROFILE-001 §6.2, jOOQ 읽기 전용 — CQRS). `business`에서 출발하므로 **가맹점 0개 사업자도 나온다**(D-BIZ-004 — 가맹점 검색의 `JOIN business`와 다름).
 * 정렬 `business_id` 내림차순(ULID — 최신 먼저, 유일·안정), keyset `business_id < after`, `limit + 1`행으로 다음 쪽 판정(C-28).
 *
 * SELECT 목록(시험이 SQL로 고정): 번호는 원문(BRN-UNMASK-001 — D-BIZ-007: 조회 응답 원문 10자리, 응답 필드 `registrationNumber`), 대표자는 현재 첫 순서 이름 **원문**·현재 수만
 * (ADMIN-BIZ-UI-FB-001 B3 — D-GOV-028 ①: 목록 대표자 원문, 역할별 마스킹·목록 조회 감사는 ADMIN이 한다 — MASTER는 ADMIN 역할을 검증할 수 없다, D-ADMIN-005), 가맹점 수.
 * **연락처·주소·법인등록번호는 SELECT하지 않는다**(§9). 대표자 원문은 로그·`toString`에 남기지 않는다(BR-BIZ-043 — [BusinessDirectoryRow.toString]).
 * 상호 앞부분 일치는 `LIKE ? ESCAPE '!'`(`%`·`_`·`!`를 `!`로 이스케이프 — 입력이 와일드카드가 되지 않는다, C-5 — [MasterSqlText.likePrefix], 가맹점명 검색과 공유). 상호 접두·상태·기간 조건은 색인 범위를 읽은 뒤
 * `business_id` 내림차순으로 다시 정렬한다(filesort — L-11, LIVE Gate에서 EXPLAIN 기록).
 *
 * ADMIN-BIZ-UI-FB-001 B2: 행에 `created_at`('최초 저장일' — D-GOV-008 ②). 같은 TX에서 그 쪽 사업자들의 최신 사업자 계약([JooqLatestBusinessContracts] — 머리 1 + 하위 표 4)·최신 접수 건
 * 상태(1)를 `IN (…)` 일괄로 읽는다 — 쪽 크기와 무관한 고정 문장 수(행마다 조회 없음). 계약 상태는 SQL이 아니라 Query Service가 Domain으로 계산한다. 사유 원문은 읽지 않는다.
 */
@Component
class JooqBusinessDirectoryReader(private val dsl: DSLContext) : BusinessDirectoryReader {

    private val latestContracts = JooqLatestBusinessContracts(dsl)

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    override fun search(filter: BusinessSearchFilter): BusinessDirectorySnapshot {
        val conditions = mutableListOf<Condition>()
        filter.displayNamePrefix?.let { conditions += BUSINESS.DISPLAY_NAME.like(MasterSqlText.likePrefix(it.value), MasterSqlText.ESCAPE) }
        filter.businessType?.let { conditions += BUSINESS.BUSINESS_TYPE.eq(it.name) }
        filter.registrationStatus?.let { conditions += BUSINESS.REGISTRATION_STATUS.eq(it.name) }
        filter.createdAtFrom?.let { conditions += BUSINESS.CREATED_AT.ge(MasterSqlText.utcLiteral(it)) }
        filter.createdAtBefore?.let { conditions += BUSINESS.CREATED_AT.lt(MasterSqlText.utcLiteral(it)) }
        filter.after?.let { conditions += BUSINESS.BUSINESS_ID.lt(it.value) }

        val rep = BUSINESS_REPRESENTATIVE
        val currentRep = rep.BUSINESS_ID.eq(BUSINESS.BUSINESS_ID).and(rep.EFFECTIVE_TO.isNull)
        val firstRepresentative = DSL.field(
            DSL.select(rep.NAME).from(rep).where(currentRep).orderBy(rep.DISPLAY_ORDER).limit(1),
        )
        val representativeCount = DSL.field(DSL.selectCount().from(rep).where(currentRep))
        val merchantCount = DSL.field(DSL.selectCount().from(MERCHANT).where(MERCHANT.BUSINESS_ID.eq(BUSINESS.BUSINESS_ID)))

        val rows = dsl.select(
            BUSINESS.BUSINESS_ID, BUSINESS.DISPLAY_NAME, MasterSqlText.registrationNumber(), BUSINESS.BUSINESS_TYPE, BUSINESS.REGISTRATION_STATUS,
            BUSINESS.VERIFICATION_STATUS, firstRepresentative, representativeCount, merchantCount, MasterSqlText.instant(BUSINESS.CREATED_AT),
            MasterSqlText.instant(BUSINESS.UPDATED_AT),
        )
            .from(BUSINESS)
            .where(conditions)
            .orderBy(BUSINESS.BUSINESS_ID.desc())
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
            next = if (rows.size > filter.limit) page.last().businessId else null,
            latestContracts = latestContracts.of(ids),
            latestIntakeStatuses = latestIntakeStatuses(ids),
        )
    }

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
