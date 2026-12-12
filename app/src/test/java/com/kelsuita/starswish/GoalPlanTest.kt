package com.kelsuita.starswish

import com.kelsuita.starswish.data.GoalPlanCalculator
import com.kelsuita.starswish.data.GoalPlanStatus
import java.time.LocalDate
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GoalPlanTest {
    private val today = LocalDate.of(2026, 12, 12)
    private val zone = ZoneOffset.UTC

    @Test fun dailyShareRoundsUpAndMonthlyShareUsesThirtyDays() {
        val plan = GoalPlanCalculator.compute(
            target = 100,
            saved = 0,
            deadline = today.plusDays(3),
            createdAt = 0,
            today = today,
            zone = zone,
        )!!
        assertEquals(3L, plan.daysLeft)
        assertEquals(34L, plan.perDay)
        assertEquals(10_20L, plan.perMonth)
        assertNull(plan.status)
    }

    @Test fun overduePlanDropsTheDailyShareAndKeepsTheShortfall() {
        val plan = GoalPlanCalculator.compute(
            target = 100_00,
            saved = 40_00,
            deadline = today.minusDays(3),
            createdAt = 0,
            today = today,
            zone = zone,
        )!!
        assertEquals(3L, plan.overdueDays)
        assertEquals(60_00L, plan.remaining)
        assertNull(plan.perDay)
        assertEquals(GoalPlanStatus.OVERDUE, plan.status)
    }

    @Test fun reachedTargetIsAchievedEvenBeforeTheDeadline() {
        val plan = GoalPlanCalculator.compute(
            target = 100_00,
            saved = 120_00,
            deadline = today.plusDays(10),
            createdAt = 0,
            today = today,
            zone = zone,
        )!!
        assertEquals(0L, plan.remaining)
        assertEquals(GoalPlanStatus.ACHIEVED, plan.status)
    }

    @Test fun legacyCreationStampHasNoPaceVerdict() {
        val plan = GoalPlanCalculator.compute(
            target = 100_00,
            saved = 10_00,
            deadline = today.plusDays(10),
            createdAt = 0,
            today = today,
            zone = zone,
        )!!
        assertNull(plan.status)
    }

    @Test fun paceComparesSavedWithTheLineFromCreationToDeadline() {
        val createdAt = today.minusDays(20).atStartOfDay(zone).toInstant().toEpochMilli()
        val plan = GoalPlanCalculator.compute(
            target = 100_00,
            saved = 50_00,
            deadline = today.plusDays(10),
            createdAt = createdAt,
            today = today,
            zone = zone,
        )!!
        // 20 of 30 days elapsed means the line expects about 66.67; 50.00 is a full day's
        // share (5.00) or more behind.
        assertEquals(5_00L, plan.perDay)
        assertEquals(GoalPlanStatus.BEHIND, plan.status)
    }

    @Test fun targetlessWishHasNoPlan() {
        assertNull(
            GoalPlanCalculator.compute(
                target = 0,
                saved = 0,
                deadline = today,
                createdAt = 0,
                today = today,
                zone = zone,
            ),
        )
    }
}