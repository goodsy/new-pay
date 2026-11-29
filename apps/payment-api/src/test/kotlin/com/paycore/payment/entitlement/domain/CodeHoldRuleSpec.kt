package com.paycore.payment.entitlement.domain

import com.paycore.payment.entitlement.domain.CodeHold.Kind
import com.paycore.payment.entitlement.domain.CodeHold.Type
import com.paycore.payment.entitlement.domain.CodeHoldFixture.CODE_A
import com.paycore.payment.entitlement.domain.CodeHoldFixture.CODE_B
import com.paycore.payment.entitlement.domain.CodeHoldFixture.CODE_C
import com.paycore.payment.entitlement.domain.CodeHoldFixture.case
import com.paycore.payment.entitlement.domain.CodeHoldFixture.longer
import com.paycore.payment.entitlement.domain.CodeHoldTransition.CONTINUED
import com.paycore.payment.entitlement.domain.CodeHoldTransition.KIND_CHANGED
import com.paycore.payment.entitlement.domain.CodeHoldTransition.NONE
import com.paycore.payment.entitlement.domain.CodeHoldTransition.OPENED
import com.paycore.payment.entitlement.domain.CodeHoldTransition.RESOLVED
import com.paycore.payment.entitlement.domain.PriorCodeState.CodeEvidence
import com.paycore.payment.entitlement.domain.SnapshotFixture.incoming
import com.paycore.payment.entitlement.domain.SnapshotFixture.unsupported
import io.kotest.assertions.throwables.shouldNotThrowAny
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.assertions.withClue
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe

/**
 * MCODE-SNAPSHOT-GUARD-001 §4.1 Domain 판정표(D-GOV-019 ③ 기존 코드 유지 + Hold, D-GOV-027 ①자동 해소·③① 소속 변경 fail-closed·③② 코드 단독 변경 lease 연장 + Hold).
 * H = head가 지키는 코드(A). 시험 ID는 명세 §4.1과 같다. 코드 값은 로그·지표에 나가지 않으므로 [CodeHold]에도 없다.
 */
class CodeHoldRuleSpec : FunSpec({

    fun ApplicationDecision.summary() = Triple(outcome, codeHold, holdAfter)

    test("guard: a head with a merchant code is never decided without its prior code state; the prior must be the head revision's stored content") {
        val c = case()
        val normal = c.normal()
        shouldThrow<IllegalArgumentException> { SnapshotApplicationRule.decide(normal.head, incoming(c.v4(4))) }
        shouldThrow<IllegalArgumentException> { SnapshotApplicationRule.decide(normal.head, incoming(c.v4(4)), normal.prior.copy(appliedContent = c.v4(2))) }
    }

    test("T-01·T-02 (G-3): a higher revision with another code or no code applies the rights but keeps code A — APPLIED_CODE_HELD, OPENED") {
        val c = case()
        val normal = c.normal()
        val replaced = normal.decide(incoming(c.v4(4, CODE_B), longer()))
        replaced.summary() shouldBe Triple(InboxOutcome.APPLIED_CODE_HELD, OPENED, CodeHold(Type.APPLIED, Kind.REPLACED))
        val head = checkNotNull(replaced.newHead)
        listOf(head.revision, head.contentHash, head.lease, head.merchantCode, head.blocked) shouldBe listOf(4L, c.v4(4, CODE_B).contentHash, longer(), CODE_A, null)
        replaced.appliedContent shouldBe c.v4(4, CODE_B) // 저장 내용은 받은 그대로(MASTER가 보낸 코드의 증거)
        val removed = normal.decide(incoming(c.v3(4)))
        removed.summary() shouldBe Triple(InboxOutcome.APPLIED_CODE_HELD, OPENED, CodeHold(Type.APPLIED, Kind.REMOVED))
        removed.newHead!!.merchantCode shouldBe CODE_A
        removed.newHead.schemaVersion shouldBe CHANNEL_SNAPSHOT_SCHEMA_VERSION
    }

    test("T-03·T-03b: an applied hold stays one hold across higher revisions (CONTINUED, no new alert); a REPLACED↔REMOVED change is KIND_CHANGED") {
        val c = case()
        val held = c.appliedHeld(c.v4(4, CODE_B))
        held.decide(incoming(c.v4(5, CODE_B))).summary() shouldBe Triple(InboxOutcome.APPLIED_CODE_HELD, CONTINUED, CodeHold(Type.APPLIED, Kind.REPLACED))
        held.decide(incoming(c.v4(5, CODE_C))).codeHold shouldBe CONTINUED
        held.decide(incoming(c.v3(5))).summary() shouldBe Triple(InboxOutcome.APPLIED_CODE_HELD, KIND_CHANGED, CodeHold(Type.APPLIED, Kind.REMOVED))
    }

    test("T-03c (MAJOR-2): a newer unsupported version during an applied hold blocks the head but the hold CONTINUES (the applied condition ignores the block)") {
        val c = case()
        val held = c.appliedHeld(c.v4(4, CODE_B))
        val d = held.decide(unsupported(c.ids.merchantId, 5))
        d.summary() shouldBe Triple(InboxOutcome.UNSUPPORTED, CONTINUED, CodeHold(Type.APPLIED, Kind.REPLACED))
        d.newHead!!.let { listOf(it.blocked, it.revision, it.merchantCode) } shouldBe listOf(HeadBlock.VERSION_UNSUPPORTED, 4L, CODE_A)
    }

    test("T-03d·T-03e (MAJOR-2): reprocessing the blocked unsupported revision is N — another code is APPLIED_CODE_HELD with code A, another business is G-4") {
        val c = case()
        val blocked = c.versionBlocked(c.normal(3), 4)
        val reprocessed = blocked.decide(incoming(c.v4(4, CODE_B)))
        reprocessed.summary() shouldBe Triple(InboxOutcome.APPLIED_CODE_HELD, OPENED, CodeHold(Type.APPLIED, Kind.REPLACED))
        reprocessed.newHead!!.let { listOf(it.revision, it.blocked, it.merchantCode) } shouldBe listOf(4L, null, CODE_A)
        val identity = blocked.decide(incoming(c.otherBusiness(4)))
        identity.summary() shouldBe Triple(InboxOutcome.INTEGRITY_CONFLICT, OPENED, CodeHold(Type.BLOCKED, Kind.IDENTITY))
        identity.newHead!!.let { listOf(it.blocked, it.blockedRevision, it.revision) } shouldBe listOf(HeadBlock.INTEGRITY_CONFLICT, 4L, 3L)
    }

    test("T-04: the same code at a higher revision resolves an applied hold (APPLIED, RESOLVED)") {
        val c = case()
        val d = c.appliedHeld(c.v4(4, CODE_B)).decide(incoming(c.v4(5)))
        d.summary() shouldBe Triple(InboxOutcome.APPLIED, RESOLVED, null)
        d.newHead!!.merchantCode shouldBe CODE_A
    }

    test("T-05 (G-4, D-GOV-027 ③①): another businessId at a higher revision blocks the head (code B or code A), content·code·lease unchanged, OPENED") {
        val c = case()
        val normal = c.normal()
        listOf(CODE_B, CODE_A).forEach { code ->
            withClue(code) {
                val d = normal.decide(incoming(c.otherBusiness(4, code), longer()))
                d.summary() shouldBe Triple(InboxOutcome.INTEGRITY_CONFLICT, OPENED, CodeHold(Type.BLOCKED, Kind.IDENTITY))
                d.newHead shouldBe normal.head.copy(blocked = HeadBlock.INTEGRITY_CONFLICT, blockedRevision = 4)
                d.appliedContent.shouldBeNull()
            }
        }
    }

    test("T-05b·T-05c·T-05d: a blocked hold continues on another business, becomes an applied hold on code B (KIND_CHANGED), resolves on code A") {
        val c = case()
        val blocked = c.blockedHeld()
        blocked.decide(incoming(c.otherBusiness(5))).summary() shouldBe Triple(InboxOutcome.INTEGRITY_CONFLICT, CONTINUED, CodeHold(Type.BLOCKED, Kind.IDENTITY))
        val toApplied = blocked.decide(incoming(c.v4(5, CODE_B)))
        toApplied.summary() shouldBe Triple(InboxOutcome.APPLIED_CODE_HELD, KIND_CHANGED, CodeHold(Type.APPLIED, Kind.REPLACED))
        toApplied.newHead!!.blocked.shouldBeNull()
        val resolved = blocked.decide(incoming(c.v4(5)))
        resolved.summary() shouldBe Triple(InboxOutcome.APPLIED, RESOLVED, null)
        resolved.newHead!!.blocked.shouldBeNull()
    }

    test("T-05e: a blocked hold whose block is overwritten by a newer unsupported version is NOT resolved (block reason ignored)") {
        val c = case()
        val d = c.blockedHeld().decide(unsupported(c.ids.merchantId, 5))
        d.summary() shouldBe Triple(InboxOutcome.UNSUPPORTED, CONTINUED, CodeHold(Type.BLOCKED, Kind.IDENTITY))
        d.newHead!!.blocked shouldBe HeadBlock.VERSION_UNSUPPORTED
    }

    test("T-06 (G-1): a code-less head that gets its first code is a normal APPLIED (no hold)") {
        val c = case()
        val v3Head = SnapshotFixture.headOf(c.v3(3))
        val d = SnapshotApplicationRule.decide(v3Head, incoming(c.v4(4)))
        d.summary() shouldBe Triple(InboxOutcome.APPLIED, NONE, null)
        d.newHead!!.merchantCode shouldBe CODE_A
    }

    test("T-07·T-07b (G-5, m-1): a same-hash lease renewal keeps a G-3 hold (stored code B) but resolves a G-6 hold (stored code A)") {
        val c = case()
        val g3 = c.appliedHeld(c.v4(4, CODE_B))
        val kept = g3.decide(incoming(c.v4(4, CODE_B), longer()))
        kept.summary() shouldBe Triple(InboxOutcome.LEASE_EXTENDED_CODE_HELD, CONTINUED, CodeHold(Type.APPLIED, Kind.REPLACED))
        kept.newHead!!.merchantCode shouldBe CODE_A
        val g6 = c.driftHeld()
        val resolved = g6.decide(incoming(c.v4(3), longer()))
        resolved.summary() shouldBe Triple(InboxOutcome.LEASE_EXTENDED, RESOLVED, null)
        resolved.newHead!!.lease shouldBe longer()
    }

    test("T-08: an older revision never resolves a hold (STALE, head unchanged)") {
        val c = case()
        val d = c.appliedHeld(c.v4(4, CODE_B)).decide(incoming(c.v4(3)))
        d.summary() shouldBe Triple(InboxOutcome.STALE, CONTINUED, CodeHold(Type.APPLIED, Kind.REPLACED))
        d.newHead.shouldBeNull()
    }

    test("T-09 (G-6, D-GOV-027 ③②): the same revision with only another code extends the lease only — content·revision·hash·code A kept, not blocked, OPENED") {
        val c = case()
        val normal = c.normal()
        val event = incoming(c.v4(3, CODE_B), longer())
        val d = normal.decide(event)
        d.summary() shouldBe Triple(InboxOutcome.LEASE_EXTENDED_CODE_HELD, OPENED, CodeHold(Type.APPLIED, Kind.REPLACED))
        d.newHead shouldBe normal.head.copy(lease = longer(), sourceEventId = event.eventId)
        d.appliedContent.shouldBeNull()
    }

    test("T-09a (G-6′): a code-only change without a longer lease is STALE — no hold opened when normal, the hold kept when held") {
        val c = case()
        c.normal().decide(incoming(c.v4(3, CODE_B))).summary() shouldBe Triple(InboxOutcome.STALE, NONE, null)
        c.appliedHeld(c.v4(3, CODE_B)).decide(incoming(c.v4(3, CODE_C))).summary() shouldBe Triple(InboxOutcome.STALE, CONTINUED, CodeHold(Type.APPLIED, Kind.REPLACED))
        c.driftHeld().decide(incoming(c.v4(3, CODE_C))).let { it.outcome to it.codeHold } shouldBe (InboxOutcome.STALE to CONTINUED)
    }

    test("T-09b·T-09b′ (G-7b·G-7a): same revision with other rights changed — code A is a plain integrity block (no code hold), code B or another business is a blocked hold") {
        val c = case()
        val normal = c.normal()
        normal.decide(incoming(c.otherRights(c.v4(3)))).summary() shouldBe Triple(InboxOutcome.INTEGRITY_CONFLICT, NONE, null)
        val codeB = normal.decide(incoming(c.otherRights(c.v4(3, CODE_B))))
        codeB.summary() shouldBe Triple(InboxOutcome.INTEGRITY_CONFLICT, OPENED, CodeHold(Type.BLOCKED, Kind.REPLACED))
        codeB.newHead!!.let { it.blocked to it.blockedRevision } shouldBe (HeadBlock.INTEGRITY_CONFLICT to 3L)
        val otherBusiness = c.otherBusiness(3)
        val identity = normal.decide(incoming(otherBusiness))
        identity.summary() shouldBe Triple(InboxOutcome.INTEGRITY_CONFLICT, OPENED, CodeHold(Type.BLOCKED, Kind.IDENTITY))
        // 같은 입력 재수신(다른 eventId): 막힌 head의 같은 revision → STALE, CONTINUED(경보 없음) — 코드(REPLACED)·소속(IDENTITY) 두 경우 모두.
        val blocked = CodeHoldFixture.State(codeB.newHead, normal.prior.copy(block = PriorCodeState.BlockEvidence(CODE_B, normal.prior.appliedContent.businessId)))
        blocked.decide(incoming(c.otherRights(c.v4(3, CODE_B)))).summary() shouldBe Triple(InboxOutcome.STALE, CONTINUED, CodeHold(Type.BLOCKED, Kind.REPLACED))
        val blockedIdentity = CodeHoldFixture.State(identity.newHead!!, normal.prior.copy(block = PriorCodeState.BlockEvidence(CODE_A, otherBusiness.businessId)))
        blockedIdentity.decide(incoming(otherBusiness)).summary() shouldBe Triple(InboxOutcome.STALE, CONTINUED, CodeHold(Type.BLOCKED, Kind.IDENTITY))
    }

    test("T-09c: a v3 head re-issued as v4 at the same revision stays INTEGRITY_CONFLICT (schemaVersion differs — not code-only)") {
        val c = case()
        val v3Head = SnapshotFixture.headOf(c.v3(1))
        SnapshotApplicationRule.decide(v3Head, incoming(c.v4(1), longer())).outcome shouldBe InboxOutcome.INTEGRITY_CONFLICT
    }

    test("T-09d (§3.3 ⓑ): after a G-3 hold (stored code B) a same-revision drift back to code A is LEASE_EXTENDED_CODE_HELD and CONTINUES — not a resolution") {
        val c = case()
        val d = c.appliedHeld(c.v4(4, CODE_B)).decide(incoming(c.v4(4, CODE_A), longer()))
        d.summary() shouldBe Triple(InboxOutcome.LEASE_EXTENDED_CODE_HELD, CONTINUED, CodeHold(Type.APPLIED, Kind.REPLACED))
        d.newHead!!.let { listOf(it.revision, it.contentHash, it.merchantCode, it.blocked) } shouldBe listOf(4L, c.v4(4, CODE_B).contentHash, CODE_A, null)
    }

    test("T-09e (G-7b): during a G-3 hold, same revision code A with other rights changed blocks the head and the applied hold CONTINUES") {
        val c = case()
        val d = c.appliedHeld(c.v4(4, CODE_B)).decide(incoming(c.otherRights(c.v4(4, CODE_A))))
        d.summary() shouldBe Triple(InboxOutcome.INTEGRITY_CONFLICT, CONTINUED, CodeHold(Type.APPLIED, Kind.REPLACED))
        d.newHead!!.blocked shouldBe HeadBlock.INTEGRITY_CONFLICT
    }

    test("T-09f (MINOR-4): G-6 needs H ≠ null and the same schemaVersion; the stored-code copy cannot violate the contract when the versions match") {
        val c = case()
        // ① 코드 없는 head(G-1): 같은 revision·다른 hash는 현행 INTEGRITY_CONFLICT.
        SnapshotApplicationRule.decide(SnapshotFixture.headOf(c.v3(3)), incoming(c.otherRights(c.v3(3)))).summary() shouldBe Triple(InboxOutcome.INTEGRITY_CONFLICT, NONE, null)
        // ② 다른 schemaVersion(v4 head·저장 내용에 v3 내용): G-6 아님 → 수신 코드 null ≠ H → G-7a.
        c.normal().decide(incoming(c.v3(3), longer())).summary() shouldBe Triple(InboxOutcome.INTEGRITY_CONFLICT, OPENED, CodeHold(Type.BLOCKED, Kind.REMOVED))
        // ③ 도달 불가 단언: 같은 schemaVersion이면 저장 코드를 넣은 copy는 계약을 어기지 않는다(코드 유무는 schemaVersion만으로 정해진다 — EntitlementSnapshot.kt:242-245 init: 코드 ⇔ schemaVersion ≥ 4, 형식 검사는 저장 때 이미 통과한 저장 코드에만 적용).
        listOf(c.v4(3) to c.v4(3, CODE_B), c.v3(3) to c.otherRights(c.v3(3))).forEach { (stored, received) ->
            shouldNotThrowAny { received.copy(merchantCode = stored.merchantCode).contentHash }
        }
    }

    test("T-10·T-10′ (MINOR-5·MAJOR-A): a missing source event is an EVIDENCE_MISSING hold; a same-hash renewal resolves it when the stored code is A and keeps it (ⓑ) when the stored code is B") {
        val c = case()
        val missing = c.evidenceMissing(c.normal())
        val renewal = missing.decide(incoming(c.v4(3), longer()))
        renewal.summary() shouldBe Triple(InboxOutcome.LEASE_EXTENDED, RESOLVED, null)
        missing.decide(incoming(c.v4(4))).summary() shouldBe Triple(InboxOutcome.APPLIED, RESOLVED, null)
        val storedB = c.evidenceMissing(c.appliedHeld(c.v4(3, CODE_B)))
        storedB.decide(incoming(c.v4(3, CODE_B), longer())).summary() shouldBe
            Triple(InboxOutcome.LEASE_EXTENDED_CODE_HELD, KIND_CHANGED, CodeHold(Type.APPLIED, Kind.REPLACED))
        // 직전 상태는 EVIDENCE_MISSING Hold다(근거가 없으면 정상으로 보지 않는다 — fail-safe).
        missing.decide(incoming(c.v4(2))).summary() shouldBe Triple(InboxOutcome.STALE, CONTINUED, CodeHold(Type.APPLIED, Kind.EVIDENCE_MISSING))
    }

    test("the base outcome sent to MASTER keeps the six known values") {
        InboxOutcome.APPLIED_CODE_HELD.base shouldBe InboxOutcome.APPLIED
        InboxOutcome.LEASE_EXTENDED_CODE_HELD.base shouldBe InboxOutcome.LEASE_EXTENDED
        InboxOutcome.entries.filterNot { it.isCodeHeld }.forEach { withClue(it) { it.base shouldBe it } }
        CodeEvidence.Known(null) shouldBe CodeEvidence.Known(null)
    }
})
