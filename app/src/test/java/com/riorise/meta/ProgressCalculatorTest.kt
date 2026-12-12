package com.riorise.meta

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ProgressCalculatorTest {
    @Test fun partialDepositsAccumulateTowardOneDay() {
        val p = ProgressCalculator.calculate(200_000L)
        assertEquals(0L, p.completedDays)
        assertEquals(200_000L, p.remainingCents)
        assertEquals(1L, ProgressCalculator.calculate(400_000L).completedDays)
    }

    @Test fun oneDepositCanCompleteMultipleDays() {
        assertEquals(3L, ProgressCalculator.calculate(1_200_000L).completedDays)
    }

    @Test fun counterContinuesAfterNinetyDays() {
        val p = ProgressCalculator.calculate(40_000_000L)
        assertEquals(100L, p.completedDays)
        assertTrue(p.isInitialGoalComplete)
    }

    @Test fun leftoverCarriesIntoNextDay() {
        val p = ProgressCalculator.calculate(1_050_000L)
        assertEquals(2L, p.completedDays)
        assertEquals(250_000L, p.remainingCents)
    }
}
