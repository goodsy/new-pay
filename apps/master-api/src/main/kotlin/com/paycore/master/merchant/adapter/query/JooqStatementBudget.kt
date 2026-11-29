package com.paycore.master.merchant.adapter.query

import java.util.function.LongSupplier

/**
 * 한 읽기의 **전체 시간 예산**을 문장별 jOOQ `queryTimeout`(초)으로 나눠 주는 도우미(BIZ-GUIDE-ALIGN-001 §6.2 — 리뷰 MINOR-2). 문장마다 **남은 시간**(올림, 최소 1초)을 건다:
 * 한 문장이 남은 시간을 넘기면 JDBC가 끊고, 넘기지 않아도 올림 오차는 1초 미만이라 다음 문장 시작 때 남은 시간이 0 이하면 [Exhausted]로 멈춘다 — 전체 ≤ 예산 + 1초.
 * [NONE]은 시간 상한을 걸지 않는다(`queryTimeout(0)` — 목록 등 기존 경로). 읽기 한 번마다 새로 만든다(시작 시각 고정).
 */
internal class JooqStatementBudget private constructor(private val deadlineNanos: Long?, private val nanos: LongSupplier) {

    /** 다음 문장의 `queryTimeout` 초. [NONE]이면 0. */
    fun nextTimeoutSeconds(): Int {
        val deadline = deadlineNanos ?: return 0
        val remaining = deadline - nanos.asLong
        if (remaining <= 0) throw Exhausted()
        return ((remaining + NANOS_PER_SECOND - 1) / NANOS_PER_SECOND).toInt().coerceAtLeast(1)
    }

    /** 예산 소진(값 없는 예외 — 호출자 503). */
    class Exhausted : RuntimeException("read time budget exhausted")

    companion object {
        private const val NANOS_PER_SECOND = 1_000_000_000L
        val NONE = JooqStatementBudget(null) { 0L }

        fun startingNow(totalMillis: Long, nanos: LongSupplier = LongSupplier(System::nanoTime)): JooqStatementBudget {
            require(totalMillis > 0) { "budget must be positive" }
            return JooqStatementBudget(nanos.asLong + totalMillis * 1_000_000L, nanos)
        }
    }
}
