package com.kelsuita.starswish.data

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

enum class GoalPlanStatus { AHEAD, ON_TRACK, BEHIND, OVERDUE, ACHIEVED }

/**
 * The deadline side of a wish, separated from the composable so the rounding and overdue rules
 * stay unit-testable. Amounts are in the wish currency's minor units.
 */
data class GoalPlan(
    val remaining: Long,
    val daysLeft: Long?,
    val perDay: Long?,
    val perMonth: Long?,
    val overdueDays: Long,
    val status: GoalPlanStatus?,
)

object GoalPlanCalculator {
    /** Creation stamps older than this are the 1970 placeholder written by legacy imports. */
    const val KNOWN_CREATION_TIME = 946_684_800_000L

    fun compute(
        target: Long,
        saved: Long,
        deadline: LocalDate?,
        createdAt: Long,
        today: LocalDate,
        zone: ZoneId = ZoneId.systemDefault(),
    ): GoalPlan? {
        if (target <= 0L) return null
        val remaining = (target - saved).coerceAtLeast(0L)
        if (deadline == null) {
            return GoalPlan(remaining, null, null, null, 0L, null)
        }
        val rawDays = ChronoUnit.DAYS.between(today, deadline)
        val overdueDays = if (rawDays < 0L) -rawDays else 0L
        if (remaining == 0L) {
            return GoalPlan(0L, rawDays, null, null, overdueDays, GoalPlanStatus.ACHIEVED)
        }
        if (overdueDays > 0L) {
            // Past the deadline only the shortfall is meaningful; a daily figure would be made up.
            return GoalPlan(remaining, rawDays, null, null, overdueDays, GoalPlanStatus.OVERDUE)
        }
        val days = rawDays.coerceAtLeast(1L)
        val perDay = (remaining + days - 1L) / days
        val perMonth = perDay.saturatingTimes(30L)
        val status = statusFor(target, saved, perDay, createdAt, deadline, today, zone)
        return GoalPlan(remaining, rawDays, perDay, perMonth, 0L, status)
    }

    private fun statusFor(
        target: Long,
        saved: Long,
        perDay: Long,
        createdAt: Long,
        deadline: LocalDate,
        today: LocalDate,
        zone: ZoneId,
    ): GoalPlanStatus? {
        if (createdAt < KNOWN_CREATION_TIME) return null
        val createdDay = Instant.ofEpochMilli(createdAt).atZone(zone).toLocalDate()
        val totalDays = ChronoUnit.DAYS.between(createdDay, deadline)
        if (totalDays <= 0L) return null
        val elapsed = ChronoUnit.DAYS.between(createdDay, minOf(today, deadline)).coerceAtLeast(0L)
        val expected = target.toDouble() * elapsed / totalDays
        return when {
            saved >= expected + perDay -> GoalPlanStatus.AHEAD
            saved >= expected - perDay -> GoalPlanStatus.ON_TRACK
            else -> GoalPlanStatus.BEHIND
        }
    }
}

private fun Long.saturatingTimes(other: Long): Long =
    if (this > Long.MAX_VALUE / other) Long.MAX_VALUE else this * other