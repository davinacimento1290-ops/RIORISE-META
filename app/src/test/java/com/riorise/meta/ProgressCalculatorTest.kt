package com.riorise.meta

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class ProgressCalculatorTest {
    @Test fun dayCounterStartsAtOneOnGoalStartDate() {
        val zone = ZoneId.systemDefault()
        val start = LocalDate.now(zone).atStartOfDay(zone).toInstant().toEpochMilli()
        val p = ProgressCalculator.calculate(200_000L, startAt = start)
        assertEquals(1L, p.completedDays)
        assertEquals(200_000L, p.remainingCents)
    }

    @Test fun depositsAboveDailyTargetDoNotSkipCalendarDays() {
        val zone = ZoneId.systemDefault()
        val start = LocalDate.now(zone).atStartOfDay(zone).toInstant().toEpochMilli()
        val p = ProgressCalculator.calculate(1_200_000L, startAt = start)
        assertEquals(1L, p.completedDays)
        assertEquals(0L, p.remainingCents)
    }

    @Test fun dayCounterAdvancesWithCalendarDate() {
        val zone = ZoneId.systemDefault()
        val yesterday = LocalDate.now(zone).minusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        val p = ProgressCalculator.calculate(40_000_000L, startAt = yesterday)
        assertEquals(2L, p.completedDays)
    }

    @Test fun noStartDateMeansChallengeHasNotStarted() {
        val p = ProgressCalculator.calculate(1_050_000L)
        assertEquals(0L, p.completedDays)
        assertEquals(250_000L, p.remainingCents)
        assertTrue(!p.isInitialGoalComplete)
    }
}
