package com.riorise.meta

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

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

    fun calculate(totalCents: Long, goalDays: Long = INITIAL_GOAL_DAYS, startAt: Long? = null): Progress {
        val total = totalCents.coerceAtLeast(0L)
        val calendarDay = startAt?.takeIf { it > 0L }?.let { startedAt ->
            val zone = ZoneId.systemDefault()
            val startDate = Instant.ofEpochMilli(startedAt).atZone(zone).toLocalDate()
            val today = LocalDate.now(zone)
            (ChronoUnit.DAYS.between(startDate, today) + 1L).coerceAtLeast(1L)
        } ?: 0L
        return Progress(calendarDay, total % CENTS_PER_DAY, total, goalDays.coerceAtLeast(1L))
    }
}
