package com.kelsuita.starswish

import com.kelsuita.starswish.data.AccountHistory
import com.kelsuita.starswish.data.BalancePoint
import com.kelsuita.starswish.data.BankAccount
import com.kelsuita.starswish.data.SavingsStats
import com.kelsuita.starswish.data.StatsPeriod
import java.time.LocalDate
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AccountReportTest {
    private val zone = ZoneOffset.UTC
    private fun at(month: Int, day: Int): Long =
        LocalDate.of(2026, month, day).atStartOfDay(zone).toInstant().toEpochMilli()

    private val account = BankAccount(
        id = "a",
        name = "储蓄",
        balance = 500_00,
        updatedAt = at(12, 12),
        createdAt = at(11, 1),
        history = listOf(
            BalancePoint(at(11, 1), 100_00),
            BalancePoint(at(12, 1), 300_00),
            BalancePoint(at(12, 10), 400_00),
            BalancePoint(at(12, 12), 500_00),
        ),
    )

    private val now = at(12, 12) + 12 * 60 * 60 * 1000L

    @Test
    fun `one point per day in the selected period`() {
        for (period in StatsPeriod.entries) {
            val report = SavingsStats.accountReport(account, period, now, zone)
            assertEquals(period.days, report.points.size)
            assertEquals(account.currency, report.currency)
            assertTrue(report.points.zipWithNext().all { (a, b) -> a.at < b.at })
        }
    }

    @Test
    fun `points follow the account history in native currency`() {
        val week = SavingsStats.accountReport(account, StatsPeriod.WEEK, now, zone)
        assertEquals(account, account)
        // A week before 12-12 is 12-06..12-12; only the 12-10 and 12-12 samples fall inside it.
        assertEquals(300_00L, week.points.first().total)
        assertEquals(500_00L, week.points.last().total)
        assertEquals(500_00L, week.currentBalance)
        assertEquals(300_00L, week.rangeStartBalance)
        assertEquals(200_00L, week.change)
    }

    @Test
    fun `a month before the first sample starts at that sample`() {
        val month = SavingsStats.accountReport(account, StatsPeriod.MONTH, now, zone)
        assertEquals(AccountHistory.balanceAt(account, month.startAt), month.points.first().total)
        assertEquals(500_00L, month.points.last().total)
    }
}
