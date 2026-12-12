package com.kelsuita.starswish

import com.kelsuita.starswish.data.AccountHistory
import com.kelsuita.starswish.data.BankAccount
import com.kelsuita.starswish.data.BalancePoint
import java.time.LocalDate
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AccountHistoryTest {
    private val zone = ZoneOffset.UTC
    private fun at(day: Int, hour: Int = 0): Long =
        LocalDate.of(2026, 12, day).atTime(hour, 0).atZone(zone).toInstant().toEpochMilli()
    private val now = at(12, 12)

    @Test fun normalizeKeepsOnePointPerLocalDayAndTheLatestValue() {
        val points = AccountHistory.normalize(
            listOf(BalancePoint(at(10), 100_00), BalancePoint(at(10, 9), 120_00)),
            now,
            zone,
        )
        assertEquals(listOf(BalancePoint(at(10, 9), 120_00)), points)
    }

    @Test fun appendReplacesTheSameDayAndKeepsEarlierDays() {
        val history = AccountHistory.append(
            listOf(BalancePoint(at(11), 100_00)),
            at(12, 8),
            150_00,
            now,
            zone,
        )
        assertEquals(listOf(BalancePoint(at(11), 100_00), BalancePoint(at(12, 8), 150_00)), history)
    }

    @Test fun reconcileSeedsALegacyAccountBeforeRecordingAChange() {
        val legacy = BankAccount("account", "储蓄", 100_00, at(1), createdAt = at(1))
        val seeded = AccountHistory.reconcile(legacy, legacy, now, zone)
        assertEquals(listOf(BalancePoint(at(1), 100_00)), seeded)

        val edited = legacy.copy(balance = 180_00, updatedAt = now)
        val updated = AccountHistory.reconcile(legacy, edited, now, zone)
        assertEquals(listOf(BalancePoint(at(1), 100_00), BalancePoint(now, 180_00)), updated)
    }

    @Test fun reconcileKeepsStoredHistoryWhenTheEditorSendsAnEmptyOne() {
        val previous = BankAccount("account", "储蓄", 180_00, now, createdAt = at(1),
            history = listOf(BalancePoint(at(1), 100_00), BalancePoint(now, 180_00)))
        val incoming = previous.copy(history = emptyList())
        assertEquals(previous.history, AccountHistory.reconcile(previous, incoming, now, zone))
    }

    @Test fun balanceAtIsZeroBeforeTheAccountExisted() {
        val account = BankAccount("account", "储蓄", 180_00, now, createdAt = at(5),
            history = listOf(BalancePoint(at(5), 180_00)))
        assertEquals(0L, AccountHistory.balanceAt(account, at(4)))
        assertEquals(180_00L, AccountHistory.balanceAt(account, at(5)))
    }

    @Test fun balanceAtIgnoresAnAccountCreatedAfterThePointEvenWithoutHistory() {
        val account = BankAccount("account", "Account", 180_00, now, createdAt = at(5))
        assertEquals(0L, AccountHistory.balanceAt(account, at(4)))
        assertEquals(180_00L, AccountHistory.balanceAt(account, at(5)))
    }

    @Test fun normalizeDropsPointsOlderThanTheRetentionWindowAndCapsTheCount() {
        val many = (0 until AccountHistory.MAX_POINTS + 20).map { index ->
            BalancePoint(at(12) - (AccountHistory.MAX_POINTS + 20 - index) * 86_400_000L, index.toLong())
        }
        val kept = AccountHistory.normalize(many, now, zone)
        assertTrue(kept.size <= AccountHistory.MAX_POINTS)
        assertTrue(kept.zipWithNext().all { (a, b) -> a.at < b.at })
    }
}