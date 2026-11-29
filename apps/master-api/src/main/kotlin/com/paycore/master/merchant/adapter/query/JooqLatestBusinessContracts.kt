package com.paycore.master.merchant.adapter.query

import com.paycore.master.jooq.generated.Tables.BUSINESS_CONTRACT
import com.paycore.master.jooq.generated.Tables.BUSINESS_CONTRACT_EVENT
import com.paycore.master.jooq.generated.Tables.BUSINESS_CONTRACT_VERSION
import com.paycore.master.jooq.generated.Tables.BUSINESS_CONTRACT_VERSION_CLOSE
import com.paycore.master.jooq.generated.Tables.BUSINESS_CONTRACT_VERSION_SERVICE
import com.paycore.master.merchant.application.required.StoredRowInvariantViolation
import com.paycore.master.merchant.domain.ActorRef
import com.paycore.master.merchant.domain.BusinessChangeReason
import com.paycore.master.merchant.domain.BusinessContract
import com.paycore.master.merchant.domain.BusinessContractEvent
import com.paycore.master.merchant.domain.BusinessContractEventKind
import com.paycore.master.merchant.domain.BusinessContractId
import com.paycore.master.merchant.domain.BusinessContractVersion
import com.paycore.master.merchant.domain.BusinessContractVersionClose
import com.paycore.master.merchant.domain.BusinessId
import com.paycore.master.merchant.domain.ContractDocumentRef
import com.paycore.master.merchant.domain.ServiceKind
import org.jooq.DSLContext
import org.jooq.Row2
import org.jooq.impl.DSL
import java.time.Instant

/**
 * 사업자별 **최신 사업자 계약**(계약 순번 최대) 읽기 — 표시 계산용 Domain 복원(jOOQ CQRS 조회, Aggregate 저장 Port `BusinessContractRepository`와 별개).
 * [JooqContractIntakeReader](사업자 1곳 — '계약 진행' 섹션·번호 조회 안내)와 [JooqBusinessDirectoryReader](목록 한 쪽 — ADMIN-BIZ-UI-FB-001 B2)가 같이 쓴다.
 * 사업자 수와 관계없이 **고정 5문장**(머리 1 + 버전·범위·닫기·사건 각 1 — `(business_id, contract_seq) IN (…)` 일괄)이고, 찾은 계약이 없으면 머리 1문장만이다.
 * [budget] = 문장마다 jOOQ `queryTimeout`(기본 [JooqStatementBudget.NONE] = 0 — 기존 호출자, 내보내기 Reader만 전체 예산을 건다 — BIZ-GUIDE-ALIGN-001 §6.2).
 * 자기 TX를 열지 않는다 — 호출 Reader의 읽기 전용 REPEATABLE READ TX 안에서 같은 스냅샷으로 읽는다. 상태는 계산하지 않는다(호출 측 Domain `statusAt`).
 * '사유 및 비고'(`reason`)는 읽지 않는다(섹션·목록에 싣지 않음 — 이력 탭 소관). 사건 복원 불변식(사유 필수)은 자리 표시 사유로 채운다(표시하지 않음).
 * 저장 행이 Domain 불변식을 어기면 [IllegalArgumentException]이 그대로 올라간다(숨기지 않는다 — 호출자가 경보 뒤 503).
 */
internal class JooqLatestBusinessContracts(private val dsl: DSLContext, private val budget: JooqStatementBudget = JooqStatementBudget.NONE) {

    fun of(businessIds: Collection<BusinessId>): Map<BusinessId, BusinessContract> {
        if (businessIds.isEmpty()) return emptyMap()
        val ids = businessIds.map { it.value }.distinct()
        val c = BUSINESS_CONTRACT
        val newer = BUSINESS_CONTRACT.`as`("newer")
        val heads = dsl.select(c.BUSINESS_ID, c.CONTRACT_SEQ, c.ORIGIN_INTAKE_SEQ, c.MIGRATED, MasterSqlText.instant(c.CREATED_AT), c.CREATED_BY)
            .from(c)
            .where(c.BUSINESS_ID.`in`(ids))
            .andNotExists(DSL.selectOne().from(newer).where(newer.BUSINESS_ID.eq(c.BUSINESS_ID).and(newer.CONTRACT_SEQ.gt(c.CONTRACT_SEQ))))
            .queryTimeout(budget.nextTimeoutSeconds()).fetch()
        if (heads.isEmpty()) return emptyMap()
        val keys: List<Row2<String, Int>> = heads.map { DSL.row(it.value1(), it.value2()) } // 바인드 값

        // 행 → Domain 변환은 사업자별로 한다(아래 루프) — 저장 값 불변식 위반이 어느 사업자의 것인지 경보에 남기려고(리뷰 m-1). SQL 결과는 사업자 키로 묶기만 한다.
        val s = BUSINESS_CONTRACT_VERSION_SERVICE
        val scopes = dsl.select(s.BUSINESS_ID, s.VERSION_NO, s.SERVICE_KIND).from(s).where(DSL.row(s.BUSINESS_ID, s.CONTRACT_SEQ).`in`(keys)).queryTimeout(budget.nextTimeoutSeconds()).fetch()
            .groupBy { it.value1() }
        val v = BUSINESS_CONTRACT_VERSION
        val versions = dsl.select(
            v.BUSINESS_ID, v.VERSION_NO, v.ORIGIN_INTAKE_SEQ, v.MIGRATED, MasterSqlText.instant(v.STARTS_AT), v.START_DATE, v.END_DATE, v.DOCUMENT_REF,
            MasterSqlText.instant(v.CREATED_AT), v.CREATED_BY,
        ).from(v).where(DSL.row(v.BUSINESS_ID, v.CONTRACT_SEQ).`in`(keys)).orderBy(v.BUSINESS_ID, v.VERSION_NO).queryTimeout(budget.nextTimeoutSeconds()).fetch()
            .groupBy { it.value1() }
        val x = BUSINESS_CONTRACT_VERSION_CLOSE
        val closes = dsl.select(x.BUSINESS_ID, x.VERSION_NO, MasterSqlText.instant(x.CLOSED_AT), x.CLOSED_BY_VERSION_NO, MasterSqlText.instant(x.CREATED_AT), x.CREATED_BY)
            .from(x).where(DSL.row(x.BUSINESS_ID, x.CONTRACT_SEQ).`in`(keys)).orderBy(x.BUSINESS_ID, x.VERSION_NO).queryTimeout(budget.nextTimeoutSeconds()).fetch()
            .groupBy { it.value1() }
        val e = BUSINESS_CONTRACT_EVENT
        val events = dsl.select(e.BUSINESS_ID, e.EVENT_SEQ, e.KIND, e.EVIDENCE_REF, e.ACTOR_REF, MasterSqlText.instant(e.OCCURRED_AT))
            .from(e).where(DSL.row(e.BUSINESS_ID, e.CONTRACT_SEQ).`in`(keys)).orderBy(e.BUSINESS_ID, e.EVENT_SEQ).queryTimeout(budget.nextTimeoutSeconds()).fetch()
            .groupBy { it.value1() }
        return heads.associate { h ->
            val businessId = BusinessId(h.value1())
            val key = h.value1()
            val contract = try {
                val scopeOf = scopes[key].orEmpty().groupBy({ it.value2() }) { ServiceKind.valueOf(it.value3()) }
                BusinessContract.reconstitute(
                    BusinessContractId(businessId, h.value2()), h.value3(), h.value4() == 1.toByte(), Instant.parse(h.value5()), ActorRef(h.value6()),
                    versions[key].orEmpty().map { r ->
                        // 버전 사유는 선택 값이라 null로 복원해도 불변식에 영향 없다.
                        BusinessContractVersion(
                            r.value2(), r.value3(), r.value4() == 1.toByte(), Instant.parse(r.value5()), r.value6(), r.value7(), scopeOf[r.value2()].orEmpty().toSet(),
                            r.value8()?.let(::ContractDocumentRef), null, Instant.parse(r.value9()), ActorRef(r.value10()),
                        )
                    },
                    closes[key].orEmpty().map { r -> BusinessContractVersionClose(r.value2(), Instant.parse(r.value3()), r.value4(), Instant.parse(r.value5()), ActorRef(r.value6())) },
                    events[key].orEmpty().map { r ->
                        BusinessContractEvent(
                            r.value2(), BusinessContractEventKind.valueOf(r.value3()), NOT_READ_REASON, r.value4()?.let(::ContractDocumentRef), ActorRef(r.value5()),
                            Instant.parse(r.value6()),
                        )
                    },
                )
            } catch (violation: IllegalArgumentException) {
                // 값 없는 결함으로 올린다(사업자 키만 — 사유·번호·이름 없음). IllegalArgumentException 하위라 기존 호출자(번호 조회·섹션)의 처리는 그대로다.
                throw StoredRowInvariantViolation(businessId, StoredRowInvariantViolation.Aggregate.CONTRACT, violation)
            }
            businessId to contract
        }
    }

    private companion object {
        val NOT_READ_REASON = BusinessChangeReason("not-read")
    }
}
