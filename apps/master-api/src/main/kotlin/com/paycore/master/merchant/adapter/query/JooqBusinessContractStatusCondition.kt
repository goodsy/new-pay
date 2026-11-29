package com.paycore.master.merchant.adapter.query

import com.paycore.master.jooq.generated.Tables.BUSINESS
import com.paycore.master.jooq.generated.Tables.BUSINESS_CONTRACT
import com.paycore.master.jooq.generated.Tables.BUSINESS_CONTRACT_EVENT
import com.paycore.master.jooq.generated.Tables.BUSINESS_CONTRACT_VERSION
import com.paycore.master.jooq.generated.Tables.CONTRACT_INTAKE
import com.paycore.master.merchant.application.provided.BusinessListContractStatus
import com.paycore.master.merchant.domain.BusinessContractEventKind
import org.jooq.Condition
import org.jooq.Field
import org.jooq.impl.DSL
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime

/**
 * BIZ-GUIDE-ALIGN-001 §4.4(제안 BR-BIZ-446 — Reviewer 중점): 목록 '계약 상태' 검색 조건의 **SQL 판정**. 칸 값은 Domain([com.paycore.master.merchant.application.provided.BusinessContractSummary.of]
 * — `BusinessContract.statusAt`)이 계산하고, 조건은 같은 판정을 SQL로 재현한다(keyset 쪽 크기를 지키려고 — §4.4 (b)·(c) 비채택). 동일성은 대조 시험(`BusinessDirectoryFilterSortSpec` T2-06)이 고정한다 —
 * Domain 판정 규칙이 바뀌면 여기도 바꿔야 한다(시험이 RED로 알린다, 명세 §12 #6).
 *
 * 판정(사업자 행 `business`에 상관된 하위 질의 — 저장 열 없음):
 * - 최신 사업자 계약(계약 순번 최대)이 있으면, `judged = GREATEST(:at, 마지막 사건 시각)`(Domain `judgedAt` — 판정 시각보다 늦게 기록된 사건도 센다)로 앞이 이긴다:
 *   ① 해지 사건 있음 → TERMINATED ② 마지막 버전 종료일이 있고 `judged ≥ (종료일 + 1일) 00:00 KST` → EXPIRED ③ 해지 외 마지막 사건이 정지 → SUSPENDED
 *   ④ `judged < 버전 1 시작` → NOT_YET_EFFECTIVE ⑤ 그 밖 ACTIVE.
 * - 계약이 없으면 최신 접수 건(접수 순번 최대)의 상태, 둘 다 없으면 NONE.
 * - 만료 순간은 **고정 +09:00** 식 `TIMESTAMP(end_date + INTERVAL 1 DAY) - INTERVAL 9 HOUR`(저장 UTC — V21 `ck_bcv_shape` 선례). `CONVERT_TZ`를 쓰지 않는다(서버 시간대표·세션 시간대 무관).
 * - 판정 시각 `:at`은 UTC 벽시계 리터럴([MasterSqlText.utcLiteral] — JVM·세션 시간대 변환 없음).
 * - 모든 판정 조각은 `EXISTS`/`COALESCE`로 참·거짓만 낸다(NULL이 `NOT`을 지나 행을 잃지 않게). 상태 문자열을 SQL로 만들지 않는다(조건만).
 * 비용: 쪽마다 상관 하위 질의 — Demo 규모는 문제 없고, LIVE Gate에서 EXPLAIN·지연을 기록한다(L-11 선례 — 운영 준비 완료 아님).
 */
internal object JooqBusinessContractStatusCondition {

    fun of(status: BusinessListContractStatus, at: Instant): Condition {
        val judgedAt = MasterSqlText.utcLiteral(at)
        return when (status) {
            BusinessListContractStatus.NONE -> noContract().andNotExists(DSL.selectOne().from(CONTRACT_INTAKE).where(CONTRACT_INTAKE.BUSINESS_ID.eq(BUSINESS.BUSINESS_ID)))
            BusinessListContractStatus.INTAKE_CONSULTING,
            BusinessListContractStatus.INTAKE_DOCUMENT_RECEIVED,
            BusinessListContractStatus.INTAKE_COMPLETED,
            BusinessListContractStatus.INTAKE_REJECTED,
            -> noContract().and(latestIntakeIs(requireNotNull(status.status)))
            BusinessListContractStatus.CONTRACT_TERMINATED -> latestContract { it.terminated }
            BusinessListContractStatus.CONTRACT_EXPIRED -> latestContract { DSL.not(it.terminated).and(it.expired(judgedAt)) }
            BusinessListContractStatus.CONTRACT_SUSPENDED -> latestContract { DSL.not(it.terminated).and(DSL.not(it.expired(judgedAt))).and(it.suspended) }
            BusinessListContractStatus.CONTRACT_NOT_YET_EFFECTIVE ->
                latestContract { DSL.not(it.terminated).and(DSL.not(it.expired(judgedAt))).and(DSL.not(it.suspended)).and(it.notYetEffective(judgedAt)) }
            BusinessListContractStatus.CONTRACT_ACTIVE ->
                latestContract { DSL.not(it.terminated).and(DSL.not(it.expired(judgedAt))).and(DSL.not(it.suspended)).and(DSL.not(it.notYetEffective(judgedAt))) }
        }
    }

    private fun noContract(): Condition = DSL.notExists(DSL.selectOne().from(BUSINESS_CONTRACT).where(BUSINESS_CONTRACT.BUSINESS_ID.eq(BUSINESS.BUSINESS_ID)))

    private fun latestIntakeIs(status: String): Condition {
        val i = CONTRACT_INTAKE.`as`("li")
        val newer = CONTRACT_INTAKE.`as`("li_newer")
        return DSL.exists(
            DSL.selectOne().from(i)
                .where(i.BUSINESS_ID.eq(BUSINESS.BUSINESS_ID))
                .andNotExists(DSL.selectOne().from(newer).where(newer.BUSINESS_ID.eq(i.BUSINESS_ID).and(newer.INTAKE_SEQ.gt(i.INTAKE_SEQ))))
                .and(i.STATUS.eq(status)),
        )
    }

    private fun latestContract(predicate: (LatestContract) -> Condition): Condition {
        val c = BUSINESS_CONTRACT.`as`("lc")
        val newer = BUSINESS_CONTRACT.`as`("lc_newer")
        return DSL.exists(
            DSL.selectOne().from(c)
                .where(c.BUSINESS_ID.eq(BUSINESS.BUSINESS_ID))
                .andNotExists(DSL.selectOne().from(newer).where(newer.BUSINESS_ID.eq(c.BUSINESS_ID).and(newer.CONTRACT_SEQ.gt(c.CONTRACT_SEQ))))
                .and(predicate(LatestContract(c.BUSINESS_ID, c.CONTRACT_SEQ))),
        )
    }

    /** 최신 계약 한 건(상관 키 = 바깥 `lc` 행)에 대한 판정 조각들. */
    private class LatestContract(private val businessId: Field<String?>, private val contractSeq: Field<Int?>) {
        private fun eventsOf(e: com.paycore.master.jooq.generated.tables.BusinessContractEvent): Condition =
            e.BUSINESS_ID.eq(businessId).and(e.CONTRACT_SEQ.eq(contractSeq))

        /** Domain `judgedAt(at)` = max(at, 마지막 사건 시각) — 사건 시각은 뒤로 가지 않으므로(Domain 불변식) 마지막 = 최댓값. */
        fun judged(at: Field<LocalDateTime?>): Field<LocalDateTime?> {
            val e = BUSINESS_CONTRACT_EVENT.`as`("lce_at")
            val lastEventAt = DSL.field(DSL.select(DSL.max(e.OCCURRED_AT)).from(e).where(eventsOf(e)))
            return DSL.greatest(at, DSL.coalesce(lastEventAt, at))
        }

        val terminated: Condition
            get() {
                val e = BUSINESS_CONTRACT_EVENT.`as`("lce_term")
                return DSL.exists(DSL.selectOne().from(e).where(eventsOf(e)).and(e.KIND.eq(BusinessContractEventKind.TERMINATE.name)))
            }

        /** 해지 외 마지막 사건(사건 순번 최대)이 정지. 사건이 없으면 거짓(`COALESCE` — NULL 없음). */
        val suspended: Condition
            get() {
                val e = BUSINESS_CONTRACT_EVENT.`as`("lce_last")
                val lastKind = DSL.field(
                    DSL.select(e.KIND).from(e).where(eventsOf(e)).and(e.KIND.ne(BusinessContractEventKind.TERMINATE.name)).orderBy(e.EVENT_SEQ.desc()).limit(1),
                )
                return DSL.coalesce(lastKind, DSL.inline("")).eq(BusinessContractEventKind.SUSPEND.name)
            }

        /** 마지막 버전(버전 번호 최대)에 종료일이 있고 판정 시각 ≥ 종료일 다음 날 00:00 KST(고정 +09:00). */
        fun expired(at: Field<LocalDateTime?>): Condition {
            val v = BUSINESS_CONTRACT_VERSION.`as`("lcv_last")
            val later = BUSINESS_CONTRACT_VERSION.`as`("lcv_later")
            return DSL.exists(
                DSL.selectOne().from(v)
                    .where(v.BUSINESS_ID.eq(businessId).and(v.CONTRACT_SEQ.eq(contractSeq)))
                    .andNotExists(
                        DSL.selectOne().from(later).where(later.BUSINESS_ID.eq(v.BUSINESS_ID).and(later.CONTRACT_SEQ.eq(v.CONTRACT_SEQ)).and(later.VERSION_NO.gt(v.VERSION_NO))),
                    )
                    .and(v.END_DATE.isNotNull)
                    .and(judged(at).ge(expiresAt(v.END_DATE))),
            )
        }

        /** 판정 시각 < 버전 1 시작(효력 전). */
        fun notYetEffective(at: Field<LocalDateTime?>): Condition {
            val v = BUSINESS_CONTRACT_VERSION.`as`("lcv_first")
            return DSL.exists(
                DSL.selectOne().from(v).where(v.BUSINESS_ID.eq(businessId).and(v.CONTRACT_SEQ.eq(contractSeq)).and(v.VERSION_NO.eq(1))).and(judged(at).lt(v.STARTS_AT)),
            )
        }
    }

    /** Domain `BusinessContractVersion.expiresAt` = (종료일 + 1일) 00:00 KST를 저장 UTC 벽시계로 — **고정 +09:00**(`CONVERT_TZ` 금지). */
    private fun expiresAt(endDate: Field<LocalDate?>): Field<LocalDateTime?> =
        DSL.field("(TIMESTAMP({0} + INTERVAL 1 DAY) - INTERVAL 9 HOUR)", LocalDateTime::class.java, endDate)
}
