package com.kelsuita.starswish

import com.kelsuita.starswish.data.BankAccount
import com.kelsuita.starswish.data.BalancePoint
import com.kelsuita.starswish.data.ExchangeRates
import com.kelsuita.starswish.data.GoalAccountLink
import com.kelsuita.starswish.data.GoalMode
import com.kelsuita.starswish.data.SavingGoal
import com.kelsuita.starswish.data.SavingsStats
import com.kelsuita.starswish.data.StatsPeriod
import java.math.BigDecimal
import java.time.LocalDate
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SavingsStatsTest {
    private val zone = ZoneOffset.UTC
    private fun at(month: Int, day: Int, hour: Int = 0): Long =
        LocalDate.of(2026, month, day).atTime(hour, 0).atZone(zone).toInstant().toEpochMilli()
    private val now = at(12, 12, 12)

    private fun cnyAccount() = BankAccount(
        id = "cny",
        name = "储蓄",
        balance = 200_00,
        updatedAt = now,
        createdAt = at(11, 1),
        history = listOf(
            BalancePoint(at(11, 1), 100_00),
            BalancePoint(at(12, 1), 150_00),
            BalancePoint(at(12, 10), 200_00),
        ),
    )

    private val noRates = ExchangeRates()

    @Test fun rangeAndNaturalMonthTotalsComeFromHistory() {
        val report = SavingsStats.report(listOf(cnyAccount()), emptyList(), noRates, StatsPeriod.WEEK, now, zone)
        assertEquals(at(12, 6), report.startAt)
        assertEquals(at(12, 1), report.monthStartAt)
        assertEquals(200_00L, report.currentTotal)
        assertEquals(150_00L, report.rangeBefore)
        assertEquals(150_00L, report.monthBefore)
        assertEquals(50_00L, report.rangeChange)
        assertEquals(50_00L, report.monthChange)
        assertEquals(7, report.points.size)
        assertEquals(report.currentTotal, report.points.last().total)
        assertFalse(report.rateMissing)
    }

    @Test fun foreignAccountsAreConvertedWithTheSameRatesAsTheBanner() {
        val usd = BankAccount(
            id = "usd",
            name = "美元",
            balance = 10_00,
            updatedAt = now,
            createdAt = at(11, 1),
            currency = "USD",
            history = listOf(BalancePoint(at(11, 1), 10_00)),
        )
        val rates = ExchangeRates(mapOf("USD" to BigDecimal("1"), "CNY" to BigDecimal("7")))
        val report = SavingsStats.report(listOf(cnyAccount(), usd), emptyList(), rates, StatsPeriod.WEEK, now, zone)
        assertEquals(270_00L, report.currentTotal)
        assertFalse(report.rateMissing)
    }

    @Test fun anAccountWithoutARateIsLeftOutAndFlagged() {
        val eur = BankAccount(
            id = "eur",
            name = "欧元",
            balance = 10_00,
            updatedAt = now,
            createdAt = at(11, 1),
            currency = "EUR",
            history = listOf(BalancePoint(at(11, 1), 10_00)),
        )
        val report = SavingsStats.report(listOf(cnyAccount(), eur), emptyList(), noRates, StatsPeriod.WEEK, now, zone)
        assertEquals(200_00L, report.currentTotal)
        assertTrue(report.rateMissing)
    }

    @Test fun balanceGoalProgressUsesBalancesAtEachEndOfThePeriod() {
        val goal = SavingGoal(
            id = "goal",
            title = "旅行",
            target = 200_00,
            accountIds = setOf("cny"),
            mode = GoalMode.BALANCE,
        )
        val delta = SavingsStats.report(listOf(cnyAccount()), listOf(goal), noRates, StatsPeriod.WEEK, now, zone)
            .goals.single()
        assertEquals(150_00L, delta.savedBefore)
        assertEquals(200_00L, delta.savedAfter)
        assertEquals(50_00L, delta.savedChange)
        assertEquals(0.75, delta.progressBefore, 0.0001)
        assertEquals(1.0, delta.progressAfter, 0.0001)
        assertEquals(25.0, delta.progressChange, 0.0001)
    }

    @Test fun growthGoalOnlyCountsGrowthAfterItsOwnStartSnapshot() {
        val goal = SavingGoal(
            id = "goal",
            title = "旅行",
            target = 200_00,
            accountIds = setOf("cny"),
            mode = GoalMode.GROWTH,
            links = listOf(GoalAccountLink("cny", GoalMode.GROWTH, 150_00, at(12, 1))),
        )
        val delta = SavingsStats.report(listOf(cnyAccount()), listOf(goal), noRates, StatsPeriod.WEEK, now, zone)
            .goals.single()
        assertEquals(0L, delta.savedBefore)
        assertEquals(50_00L, delta.savedAfter)
        assertEquals(25.0, delta.progressChange, 0.0001)
    }

    @Test fun goalTrendFollowsTheWishContributionAndStopsAtTheArchiveInstant() {
        val goal = SavingGoal(
            id = "goal",
            title = "旅行",
            target = 200_00,
            accountIds = setOf("cny"),
            mode = GoalMode.BALANCE,
        )
        val live = SavingsStats.goalReport(goal, listOf(cnyAccount()), noRates, StatsPeriod.WEEK, now, zone)
        assertEquals(at(12, 6), live.startAt)
        assertEquals(7, live.points.size)
        assertEquals(150_00L, live.points.first().total)
        assertEquals(200_00L, live.points.last().total)
        assertFalse(live.rateMissing)

        val archivedAt = at(12, 8, 12)
        val archived = SavingsStats.goalReport(
            goal.copy(archived = true, archivedAt = archivedAt),
            listOf(cnyAccount()),
            noRates,
            StatsPeriod.WEEK,
            now,
            zone,
        )
        assertEquals(archivedAt, archived.endAt)
        assertEquals(150_00L, archived.points.last().total)
    }

    @Test fun archivedTrendSurvivesDeletingItsOnlyAccount() {
        val goal = SavingGoal(
            id = "goal",
            title = "旅行",
            target = 200_00,
            accountIds = setOf("cny"),
            mode = GoalMode.BALANCE,
        )
        val archivedAt = at(12, 8, 12)
        val snapshot = SavingsStats.snapshotGoalTrend(
            goal, listOf(cnyAccount()), noRates, archivedAt, zone,
        )!!
        // Plateaus are collapsed: zero before creation, then the two balance changes and the
        // exact archive instant. A year of daily samples would be needlessly large in a backup.
        assertTrue(snapshot.size < 10)

        val archived = goal.copy(archived = true, archivedAt = archivedAt, archivedTrend = snapshot)
        val frozen = SavingsStats.goalReport(archived, emptyList(), noRates, StatsPeriod.WEEK, now, zone)
        assertEquals(archivedAt, frozen.endAt)
        assertEquals(7, frozen.points.size)
        assertEquals(150_00L, frozen.points.last().total)
        assertFalse(frozen.rateMissing)

        val stillLive = SavingsStats.goalReport(archived, listOf(cnyAccount()), noRates, StatsPeriod.WEEK, now, zone)
        assertEquals(frozen.points, stillLive.points)
    }

    @Test fun archivedTargetlessAndUnlinkedGoalsAreNotListed() {
        val linked = SavingGoal("a", "有效", 200_00, setOf("cny"))
        val goals = listOf(
            linked.copy(id = "archived", archived = true),
            linked.copy(id = "no-target", target = 0),
            linked.copy(id = "unlinked", accountIds = emptySet()),
            linked,
        )
        val report = SavingsStats.report(listOf(cnyAccount()), goals, noRates, StatsPeriod.WEEK, now, zone)
        assertEquals(listOf("a"), report.goals.map { it.id })
    }
}