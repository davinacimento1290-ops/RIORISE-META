package com.riorise.meta

object ProgressCalculator {
    const val CENTS_PER_DAY = 400_000L
    const val INITIAL_GOAL_DAYS = 90L

    data class Progress(
        val completedDays: Long,
        val remainingCents: Long,
        val totalCents: Long,
        val goalDays: Long = INITIAL_GOAL_DAYS
    ) {
        val goalProgress: Float
            get() = (completedDays.toDouble() / goalDays.coerceAtLeast(1L).toDouble()).coerceIn(0.0, 1.0).toFloat()
        val isInitialGoalComplete: Boolean get() = completedDays >= goalDays
    }

    fun calculate(totalCents: Long, goalDays: Long = INITIAL_GOAL_DAYS): Progress {
        val total = totalCents.coerceAtLeast(0L)
        return Progress(total / CENTS_PER_DAY, total % CENTS_PER_DAY, total, goalDays.coerceAtLeast(1L))
    }
}
