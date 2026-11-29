package com.paycore.payment.entitlement.adapter.persistence

import com.paycore.payment.entitlement.application.required.EntitlementPersistenceFailure
import com.paycore.payment.entitlement.application.required.EntitlementProjectionStore
import com.paycore.payment.entitlement.application.required.InboxCodeEvidence
import com.paycore.payment.entitlement.application.required.InboxRecord
import com.paycore.payment.entitlement.application.required.StoredInbox
import com.paycore.payment.entitlement.domain.EntitlementContent
import com.paycore.payment.entitlement.domain.EntitlementHead
import com.paycore.payment.entitlement.domain.HeadBlock
import com.paycore.payment.entitlement.domain.InboxOutcome
import com.paycore.payment.entitlement.domain.Lease
import com.paycore.payment.entitlement.domain.PriorCodeState
import jakarta.persistence.EntityManager
import jakarta.persistence.LockModeType
import org.hibernate.StaleStateException
import org.springframework.dao.OptimisticLockingFailureException
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Propagation
import org.springframework.transaction.annotation.Transactional
import tools.jackson.databind.json.JsonMapper
import java.sql.SQLException
import java.sql.SQLNonTransientConnectionException
import java.sql.SQLRecoverableException
import java.sql.SQLTransientConnectionException
import java.time.Instant

/**
 * 권리 투영 저장 Port 구현(JPA, payment 모듈 Store와 같은 관례: MANDATORY TX, 쓰기 끝 flush, append-only는 persist만).
 * - head 잠금: `EntityManager.find` 뒤 `refresh(PESSIMISTIC_WRITE)`(= `FOR UPDATE`, Inbox) / `refresh(PESSIMISTIC_READ)`(= MySQL 8 `FOR SHARE`,
 *   CreatePayment 판정 — 진행 중 Inbox 적용과 직렬화). refresh라서 영속성 컨텍스트에 있던 Entity도 최신 커밋 값으로 다시 읽는다.
 * - revision별 내용: 정규 JSON 문자열을 JSON 컬럼에 저장하고, 읽을 때 domain이 구조를 다시 해석하고 contentHash를 다시 계산해 저장 hash와 비교한다
 *   (MySQL JSON 컬럼은 키 순서를 바꿔 저장하므로 문자열이 아니라 내용으로 비교한다).
 */
@Component
@Transactional(propagation = Propagation.MANDATORY)
class JpaEntitlementProjectionStore(
    private val heads: EntitlementHeadJpaRepository,
    private val inbox: InboxEventJpaRepository,
    private val owners: MidOwnerJpaRepository,
    private val entityManager: EntityManager,
) : EntitlementProjectionStore {

    private val mapper: JsonMapper = JsonMapper.builder().build()

    override fun lockHeadForUpdate(merchantId: String): EntitlementHead = translate("entitlement_head") {
        heads.insertEmptyIfAbsent(merchantId)
        val row = checkNotNull(entityManager.find(JpaEntitlementHeadEntity::class.java, merchantId)) { "head must exist after insert-if-absent" }
        entityManager.refresh(row, LockModeType.PESSIMISTIC_WRITE)
        toHead(row)
    }

    override fun lockHeadForShare(merchantId: String): EntitlementHead? = translate("entitlement_head") {
        val row = entityManager.find(JpaEntitlementHeadEntity::class.java, merchantId) ?: return@translate null
        entityManager.refresh(row, LockModeType.PESSIMISTIC_READ)
        toHead(row)
    }

    override fun findInbox(consumer: String, eventId: String): StoredInbox? = translate("inbox_event") {
        inbox.findByEvent(consumer, eventId)?.let { StoredInbox(InboxOutcome.valueOf(it.outcome), it.payloadSha256) }
    }

    override fun insertInbox(record: InboxRecord): Unit = translate("inbox_event") {
        require(record.outcome != InboxOutcome.DUPLICATE) { "a duplicate is answered from the stored record, never stored" }
        entityManager.persist(
            JpaInboxEventEntity.newRow(
                record.consumer, record.eventId, record.eventType, record.schemaVersion, record.aggregateId, record.aggregateVersion,
                record.outcome.name, record.headRevisionAfter, record.payload, record.payloadSha256, record.receivedAt,
            ),
        )
        entityManager.flush()
    }

    /** MCODE-SNAPSHOT-GUARD-001 §3.2 ⓐ: 원문 코드는 Entity 열이 아니라 inbox JSON이라 native 읽기([InboxCodeEvidenceSql]). head X 잠금 아래 비잠금 읽기. */
    override fun findInboxCode(consumer: String, eventId: String): InboxCodeEvidence? = translate("inbox_event") {
        @Suppress("UNCHECKED_CAST")
        val rows = entityManager.createNativeQuery(InboxCodeEvidenceSql.SOURCE_CODE)
            .setParameter(1, consumer).setParameter(2, eventId).resultList as List<Array<Any?>>
        rows.singleOrNull()?.let { InboxCodeEvidence((it[0] as Number).toLong(), it[1] as String?) }
    }

    override fun findFirstCodeBlock(merchantId: String, afterInboxId: Long, fromRevision: Long, heldCode: String, businessId: String): PriorCodeState.BlockEvidence? =
        translate("inbox_event") {
            @Suppress("UNCHECKED_CAST")
            val rows = entityManager.createNativeQuery(InboxCodeEvidenceSql.FIRST_CODE_BLOCK)
                .setParameter(1, merchantId).setParameter(2, fromRevision).setParameter(3, afterInboxId)
                .setParameter(4, heldCode).setParameter(5, businessId)
                .resultList as List<Array<Any?>>
            rows.firstOrNull()?.let { PriorCodeState.BlockEvidence(it[0] as String?, checkNotNull(it[1] as String?) { "an inbox snapshot carries its businessId" }) }
        }

    override fun insertSnapshot(content: EntitlementContent, schemaVersion: Int): Unit = translate("entitlement_snapshot") {
        entityManager.persist(
            JpaEntitlementSnapshotEntity.newRow(SnapshotKey.of(content.merchantId, content.revision), schemaVersion, content.contentHash, content.canonical),
        )
        entityManager.flush()
    }

    override fun findSnapshot(merchantId: String, revision: Long): EntitlementContent? = translate("entitlement_snapshot") {
        val row = entityManager.find(JpaEntitlementSnapshotEntity::class.java, SnapshotKey.of(merchantId, revision)) ?: return@translate null
        val content = EntitlementContent.fromJson(JacksonTree.toJsonValue(mapper.readTree(row.payload)), row.schemaVersion, allowLeaseFields = false)
        check(content.merchantId == merchantId && content.revision == revision) { "stored snapshot must be the requested revision" }
        check(content.contentHash == row.contentHash) { "stored snapshot content does not match its content hash" }
        content
    }

    override fun recordMidOwners(merchantId: String, mids: Collection<String>, at: Instant): Unit = translate("entitlement_mid_owner") {
        mids.distinct().forEach { mid ->
            val existing = owners.findById(mid).orElse(null)
            if (existing == null) {
                entityManager.persist(JpaMidOwnerEntity.newRow(mid, merchantId, at))
            } else {
                check(existing.merchantId == merchantId) { "a MID never moves to another merchant" }
            }
        }
        entityManager.flush()
    }

    override fun findMidOwner(mid: String): String? = translate("entitlement_mid_owner") { owners.findById(mid).orElse(null)?.merchantId }

    /**
     * MC-4 비잠금 head 읽기(`EntityManager.find` — 잠금 없음). 같은 TX 영속성 컨텍스트에 이미 있는 행(예: CreatePayment가 판정에서 `FOR SHARE`로 읽은 head)은 그 값이다.
     * 코드는 계약 승인 뒤 불변이라 오래된 읽기의 위험이 없다(출력 전용 — 판정에 쓰지 않는다).
     */
    override fun findHead(merchantId: String): EntitlementHead? = translate("entitlement_head") {
        entityManager.find(JpaEntitlementHeadEntity::class.java, merchantId)?.let(::toHead)
    }

    override fun updateHead(head: EntitlementHead, appliedAt: Instant): Unit = translate("entitlement_head") {
        val row = checkNotNull(entityManager.find(JpaEntitlementHeadEntity::class.java, head.merchantId)) { "head must be locked first" }
        check(head.revision >= row.revision) { "head revision never decreases" }
        val lease = head.lease
        if (head.revision != row.revision) row.appliedAt = appliedAt
        row.revision = head.revision
        row.contentHash = head.contentHash
        row.schemaVersion = head.schemaVersion
        row.issuedAt = lease?.issuedAt
        row.leaseSeq = lease?.leaseSeq
        row.leaseUntil = lease?.leaseUntil
        row.sourceEventId = head.sourceEventId
        row.blockedReason = head.blocked?.name
        row.blockedRevision = head.blockedRevision
        row.merchantCode = head.merchantCode
        entityManager.flush()
    }

    private fun toHead(row: JpaEntitlementHeadEntity): EntitlementHead = EntitlementHead(
        merchantId = row.merchantId,
        revision = row.revision,
        contentHash = row.contentHash,
        schemaVersion = row.schemaVersion,
        lease = row.issuedAt?.let { Lease(it, checkNotNull(row.leaseSeq), checkNotNull(row.leaseUntil)) },
        sourceEventId = row.sourceEventId,
        blocked = row.blockedReason?.let(HeadBlock::valueOf),
        blockedRevision = row.blockedRevision,
        merchantCode = row.merchantCode,
    )

    /** DB/JPA 예외 → [EntitlementPersistenceFailure](payment 모듈 PersistenceFailures와 같은 규칙: MySQL vendor 코드·SQLState로 판단, 값 없음). */
    private fun <T> translate(entity: String, block: () -> T): T =
        try {
            block()
        } catch (e: EntitlementPersistenceFailure) {
            throw e
        } catch (e: RuntimeException) {
            throw classify(entity, e) ?: e
        }

    private fun classify(entity: String, failure: Throwable): EntitlementPersistenceFailure? {
        val chain = generateSequence(failure) { t -> t.cause?.takeIf { it !== t } }.take(MAX_CAUSE_DEPTH).toList()
        if (chain.any { it is OptimisticLockingFailureException || it is jakarta.persistence.OptimisticLockException || it is StaleStateException }) {
            return EntitlementPersistenceFailure.OptimisticConflict(entity)
        }
        val sql = chain.filterIsInstance<SQLException>().firstOrNull() ?: return null
        return when {
            sql.errorCode == DUPLICATE_KEY -> EntitlementPersistenceFailure.UniqueConflict(KEY_NAME.find(sql.message ?: "")?.groupValues?.get(1) ?: "unknown")
            sql.errorCode == DEADLOCK -> EntitlementPersistenceFailure.Deadlock(failure, sql.errorCode, sql.sqlState)
            sql.errorCode == LOCK_WAIT_TIMEOUT -> EntitlementPersistenceFailure.LockTimeout(failure, sql.errorCode, sql.sqlState)
            sql.sqlState?.startsWith("08") == true || sql is SQLTransientConnectionException || sql is SQLNonTransientConnectionException ||
                sql is SQLRecoverableException || sql.errorCode in CONNECTION_LOST -> EntitlementPersistenceFailure.Unavailable(failure, sql.errorCode, sql.sqlState)
            else -> null
        }
    }

    private companion object {
        const val MAX_CAUSE_DEPTH = 20
        const val DUPLICATE_KEY = 1062
        const val DEADLOCK = 1213
        const val LOCK_WAIT_TIMEOUT = 1205
        val CONNECTION_LOST = setOf(2006, 2013)
        val KEY_NAME = Regex("for key '([^']+)'\\s*$")
    }
}
