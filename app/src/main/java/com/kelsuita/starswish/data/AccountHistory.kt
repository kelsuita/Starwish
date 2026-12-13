package com.kelsuita.starswish.data

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * Balance-history rules shared by storage, backups and the statistics page.
 *
 * A point is kept per local calendar day, so two updates on the same day collapse to the latest
 * value. Older points are pruned by age first, then by count, so an account that is read often
 * cannot grow the preference JSON without bound.
 */
object AccountHistory {
    const val MAX_POINTS = 400
    const val RETENTION_DAYS = 730L
    private const val DAY_MS = 24L * 60L * 60L * 1000L

    fun normalize(
        points: List<BalancePoint>,
        now: Long,
        zone: ZoneId = ZoneId.systemDefault(),
    ): List<BalancePoint> {
        if (points.isEmpty()) return emptyList()
        val cutoff = now - RETENTION_DAYS * DAY_MS
        val byDay = LinkedHashMap<LocalDate, BalancePoint>()
        points.asSequence()
            .filter { it.at >= 0 && it.balance in -Money.MAX_CENTS..Money.MAX_CENTS }
            .sortedBy { it.at }
            .forEach { point ->
                // Sorted ascending: a later sample on the same day replaces the earlier one.
                byDay[localDate(point.at, zone)] = point
            }
        return byDay.values
            .filter { it.at >= cutoff }
            .takeLast(MAX_POINTS)
    }

    /** Adds one sample, replacing an existing sample from the same local day. */
    fun append(
        history: List<BalancePoint>,
        at: Long,
        balance: Long,
        now: Long = System.currentTimeMillis(),
        zone: ZoneId = ZoneId.systemDefault(),
    ): List<BalancePoint> {
        val clean = normalize(history, now, zone)
        val point = BalancePoint(if (at > 0L) at else now, balance)
        val last = clean.lastOrNull()
        val updated = if (last != null && localDate(last.at, zone) == localDate(point.at, zone)) {
            clean.dropLast(1) + point
        } else {
            clean + point
        }
        return normalize(updated, now, zone)
    }

    /** Gives a legacy account one starting point so its chart is not blank before the first edit. */
    fun seed(
        account: BankAccount,
        now: Long = System.currentTimeMillis(),
        zone: ZoneId = ZoneId.systemDefault(),
    ): List<BalancePoint> {
        val cutoff = now - RETENTION_DAYS * DAY_MS
        val at = when {
            account.updatedAt in cutoff..now -> account.updatedAt
            account.createdAt in cutoff..now -> account.createdAt
            else -> now
        }
        return listOf(BalancePoint(at, account.balance))
    }

    /**
     * Reconciles a write with the stored account. Editor screens build a fresh [BankAccount] with
     * an empty history, so the stored points are the base; a changed balance adds today's sample.
     * WebDAV and capture imports use the same path.
     */
    fun reconcile(
        previous: BankAccount?,
        incoming: BankAccount,
        now: Long = System.currentTimeMillis(),
        zone: ZoneId = ZoneId.systemDefault(),
    ): List<BalancePoint> {
        val base = when {
            incoming.history.isNotEmpty() -> incoming.history
            previous != null -> previous.history
            else -> emptyList()
        }
        var history = normalize(base, now, zone)
        if (history.isEmpty()) {
            history = seed(previous ?: incoming, now, zone)
        }
        val last = history.lastOrNull()
        if (last == null || last.balance != incoming.balance) {
            history = append(history, incoming.updatedAt.takeIf { it > 0L } ?: now, incoming.balance, now, zone)
        }
        return history
    }

    /**
     * Balance in native minor units at [at]. Before the account existed the contribution is 0.
     * Between creation and the oldest retained sample the earliest known balance is carried
     * backwards on purpose: retention pruning must not fabricate a giant gain for an old account
     * by pretending its balance was zero before the first surviving point.
     */
    fun balanceAt(account: BankAccount, at: Long): Long {
        val created = account.createdAt.takeIf { it > 0L }
        if (created != null && created > at) return 0L
        if (account.history.isEmpty()) return account.balance
        val point = account.history.lastOrNull { it.at <= at } ?: account.history.first()
        return point.balance
    }

    fun startOfDay(day: LocalDate, zone: ZoneId = ZoneId.systemDefault()): Long =
        day.atStartOfDay(zone).toInstant().toEpochMilli()

    fun endOfDay(day: LocalDate, zone: ZoneId = ZoneId.systemDefault()): Long =
        day.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli() - 1L

    private fun localDate(at: Long, zone: ZoneId): LocalDate =
        Instant.ofEpochMilli(at).atZone(zone).toLocalDate()
}
