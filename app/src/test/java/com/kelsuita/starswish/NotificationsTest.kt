package com.kelsuita.starswish

import com.kelsuita.starswish.data.GoalMilestones
import com.kelsuita.starswish.data.NotificationReminders
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class NotificationsTest {
    private val zone = ZoneId.of("Asia/Shanghai")

    @Test
    fun firstObservationOnlyRecordsTheCurrentMilestone() {
        val (flags, event) = GoalMilestones.advance(null, 0.8f)
        assertEquals(GoalMilestones.Flags(half = true, done = false), flags)
        assertNull(event)

        val (doneFlags, doneEvent) = GoalMilestones.advance(null, 1f)
        assertEquals(GoalMilestones.Flags(half = true, done = true), doneFlags)
        assertNull(doneEvent)
    }

    @Test
    fun crossingHalfThenFullReportsEachOnce() {
        var flags = GoalMilestones.Flags()
        val half = GoalMilestones.advance(flags, 0.5f)
        assertEquals(50, half.second)
        flags = half.first

        val full = GoalMilestones.advance(flags, 1f)
        assertEquals(100, full.second)
        flags = full.first

        assertNull(GoalMilestones.advance(flags, 1f).second)
        assertNull(GoalMilestones.advance(flags, 0.4f).second)
    }

    @Test
    fun crossingStraightToDoneDoesNotDuplicateHalf() {
        val (flags, event) = GoalMilestones.advance(GoalMilestones.Flags(), 1.2f)
        assertEquals(100, event)
        assertTrue(flags.done)
    }

    @Test
    fun monthlyTriggerClampsShortMonths() {
        val now = ZonedDateTime.of(2026, 2, 10, 8, 0, 0, 0, zone)
        assertEquals(
            ZonedDateTime.of(2026, 2, 28, 9, 0, 0, 0, zone),
            NotificationReminders.nextTrigger(31, now),
        )
        val leap = ZonedDateTime.of(2028, 2, 10, 8, 0, 0, 0, zone)
        assertEquals(
            ZonedDateTime.of(2028, 2, 29, 9, 0, 0, 0, zone),
            NotificationReminders.nextTrigger(31, leap),
        )
    }

    @Test
    fun monthlyTriggerRollsToNextMonthAfterTodaysNine() {
        val now = ZonedDateTime.of(2026, 2, 28, 10, 0, 0, 0, zone)
        assertEquals(
            ZonedDateTime.of(2026, 3, 31, 9, 0, 0, 0, zone),
            NotificationReminders.nextTrigger(31, now),
        )
    }

    @Test
    fun monthlyDayKeepsTheStoredRange() {
        assertEquals(1, com.kelsuita.starswish.data.NotificationSettings(monthlyDay = 1).normalized().monthlyDay)
        assertEquals(31, com.kelsuita.starswish.data.NotificationSettings(monthlyDay = 31).monthlyDay)
    }
}