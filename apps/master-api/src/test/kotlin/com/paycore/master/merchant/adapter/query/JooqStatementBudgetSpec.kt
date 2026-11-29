package com.paycore.master.merchant.adapter.query

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.longs.shouldBeLessThan
import io.kotest.matchers.shouldBe
import java.util.function.LongSupplier

/**
 * BIZ-GUIDE-ALIGN-001 §6.2(리뷰 MINOR-2 — 순수 시험): 내보내기 읽기의 문장별 `queryTimeout`은 **전체 예산의 남은 시간**(올림, 최소 1초)이고, 예산이 다 되면 다음 문장 전에 멈춘다.
 * 관계 고정: 예산 + 올림 오차 1초 < ADMIN 내보내기 read timeout(Demo 15s — 명세 §6.2, ADMIN 설정 S4-3). 값은 Demo 값이다(운영값 아님 — LIVE Gate).
 */
class JooqStatementBudgetSpec : BehaviorSpec({

    class FakeNanos(var now: Long) : LongSupplier {
        override fun getAsLong(): Long = now
    }

    Given("the statement budget") {
        Then("NONE never sets a timeout (list path: queryTimeout 0)") {
            repeat(10) { JooqStatementBudget.NONE.nextTimeoutSeconds() shouldBe 0 }
        }
        Then("each statement gets the remaining time rounded up (at least 1 s); after the deadline the next statement is refused") {
            val clock = FakeNanos(1_000L)
            val budget = JooqStatementBudget.startingNow(12_000, clock)
            budget.nextTimeoutSeconds() shouldBe 12
            clock.now += 4_500_000_000L
            budget.nextTimeoutSeconds() shouldBe 8 // 7.5 s 남음 → 8
            clock.now += 7_499_000_000L
            budget.nextTimeoutSeconds() shouldBe 1 // 1 ms 남음 → 1
            clock.now += 1_000_000L
            shouldThrow<JooqStatementBudget.Exhausted> { budget.nextTimeoutSeconds() }.message shouldBe "read time budget exhausted"
        }
        Then("the export budget plus the 1 s rounding stays below the ADMIN export read timeout (Demo 15 s) for up to MAX_STATEMENTS statements") {
            JooqBusinessExportReader.MAX_STATEMENTS shouldBe 7
            (JooqBusinessExportReader.READ_BUDGET_MILLIS + 1_000L) shouldBeLessThan ADMIN_EXPORT_READ_TIMEOUT_MILLIS
        }
    }
}) {
    companion object {
        /** 명세 §6.2 ADMIN gateway 내보내기 전용 read timeout(Demo 15s). ADMIN 설정(S4-3)을 바꾸면 이 관계를 다시 본다. */
        const val ADMIN_EXPORT_READ_TIMEOUT_MILLIS = 15_000L
    }
}
