package com.kelsuita.starswish.data

import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

enum class StatsPeriod(val days: Int) {
    WEEK(7),
    MONTH(30),
    QUARTER(90),
    YEAR(365),
}

data class StatsBalancePoint(val at: Long, val total: Long)

data class StatsAccountDelta(
    val id: String,
    val name: String,
    val currency: String,
    val before: Long,
    val after: Long,
) {
    val change: Long get() = after - before
}

data class StatsGoalDelta(
    val id: String,
    val title: String,
    val currency: String,
    val target: Long,
    val savedBefore: Long?,
    val savedAfter: Long?,
    val progressBefore: Double,
    val progressAfter: Double,
) {
    val savedChange: Long? get() = if (savedBefore != null && savedAfter != null) savedAfter - savedBefore else null
    /** Percentage points, not a relative percentage. */
    val progressChange: Double get() = (progressAfter - progressBefore) * 100.0
}

data class StatsReport(
    val period: StatsPeriod,
    val startAt: Long,
    val endAt: Long,
    val monthStartAt: Long,
    val currentTotal: Long,
    val rangeBefore: Long,
    val monthBefore: Long,
    val points: List<StatsBalancePoint>,
    val accounts: List<StatsAccountDelta>,
    val goals: List<StatsGoalDelta>,
    val rateMissing: Boolean,
) {
    val rangeChange: Long get() = currentTotal - rangeBefore
    val monthChange: Long get() = currentTotal - monthBefore
}

/** Per-wish trend used by the wish detail page. */
data class GoalStatsReport(
    val period: StatsPeriod,
    val startAt: Long,
    val endAt: Long,
    val points: List<StatsBalancePoint>,
    val rateMissing: Boolean,
)

/** One account's native-currency balance trend, used by the account detail page. */
data class AccountStatsReport(
    val period: StatsPeriod,
    val startAt: Long,
    val endAt: Long,
    val points: List<StatsBalancePoint>,
    val currency: String,
    val currentBalance: Long,
    val rangeStartBalance: Long,
) {
    val change: Long get() = currentBalance - rangeStartBalance
}

/**
 * Builds the statistics page model. All totals are CNY minor units; each account's native
 * balance is converted with the same rates the home banner uses. Accounts without a usable rate
 * are left out of totals and the report flags it instead of showing a silently wrong number.
 *
 * Historical goal progress is computed from the account balances at each instant, and a growth
 * goal's snapshot only starts contributing after its own [GoalAccountLink.baselineAt].
 */
object SavingsStats {

    fun report(
        accounts: List<BankAccount>,
        goals: List<SavingGoal>,
        rates: ExchangeRates,
        period: StatsPeriod,
        now: Long = System.currentTimeMillis(),
        zone: ZoneId = ZoneId.systemDefault(),
    ): StatsReport {
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        val startDay = today.minusDays((period.days - 1).toLong())
        val startAt = AccountHistory.startOfDay(startDay, zone)
        val monthStartAt = AccountHistory.startOfDay(today.withDayOfMonth(1), zone)
        var rateMissing = false

        fun totalAt(at: Long): Long {
            var sum = BigDecimal.ZERO
            accounts.forEach { account ->
                val converted = rates.convert(AccountHistory.balanceAt(account, at), account.currency, CNY)
                if (converted == null) rateMissing = true else sum += converted
            }
            return sum.roundMinorUnits()
        }

        val currentTotal = totalAt(now)
        val rangeBefore = totalAt(startAt)
        val monthBefore = totalAt(monthStartAt)
        val points = buildList {
            for (offset in 0 until period.days) {
                val day = startDay.plusDays(offset.toLong())
                val at = if (day == today) now else AccountHistory.endOfDay(day, zone)
                add(StatsBalancePoint(at, totalAt(at)))
            }
        }

        val accountDeltas = accounts.map { account ->
            StatsAccountDelta(
                id = account.id,
                name = account.name,
                currency = account.currency,
                before = AccountHistory.balanceAt(account, startAt),
                after = AccountHistory.balanceAt(account, now),
            )
        }

        val goalDeltas = goals
            .filter { !it.archived && it.target > 0L && it.accountIds.isNotEmpty() }
            .map { goal ->
                val before = savedAt(goal, accounts, rates, startAt)
                val after = savedAt(goal, accounts, rates, now)
                if (before == null || after == null) rateMissing = true
                StatsGoalDelta(
                    id = goal.id,
                    title = goal.title,
                    currency = goal.currency,
                    target = goal.target,
                    savedBefore = before,
                    savedAfter = after,
                    progressBefore = progress(before, goal.target),
                    progressAfter = progress(after, goal.target),
                )
            }

        return StatsReport(
            period = period,
            startAt = startAt,
            endAt = now,
            monthStartAt = monthStartAt,
            currentTotal = currentTotal,
            rangeBefore = rangeBefore,
            monthBefore = monthBefore,
            points = points,
            accounts = accountDeltas,
            goals = goalDeltas,
            rateMissing = rateMissing,
        )
    }

    /**
     * Daily saved amount for one wish. Archived wishes stop at the archive instant instead of
     * following account balances that changed after they left the list.
     */
    fun goalReport(
        goal: SavingGoal,
        accounts: List<BankAccount>,
        rates: ExchangeRates,
        period: StatsPeriod,
        now: Long = System.currentTimeMillis(),
        zone: ZoneId = ZoneId.systemDefault(),
    ): GoalStatsReport {
        val endAt = if (goal.archived && goal.archivedAt > 0L) goal.archivedAt else now
        val endDay = Instant.ofEpochMilli(endAt).atZone(zone).toLocalDate()
        val startDay = endDay.minusDays((period.days - 1).toLong())
        val frozen = goal.archivedTrend
        if (goal.archived && frozen.isNotEmpty()) {
            // The curve was recorded when the wish entered the vault. Keep replaying that
            // snapshot even after its accounts were deleted or their histories were edited.
            val points = buildList {
                for (offset in 0 until period.days) {
                    val day = startDay.plusDays(offset.toLong())
                    val at = if (day == endDay) endAt else AccountHistory.endOfDay(day, zone)
                    val value = frozen.lastOrNull { it.at <= at }?.balance ?: 0L
                    add(StatsBalancePoint(at, value))
                }
            }
            return GoalStatsReport(
                period = period,
                startAt = AccountHistory.startOfDay(startDay, zone),
                endAt = endAt,
                points = points,
                rateMissing = false,
            )
        }
        var rateMissing = false
        val points = buildList {
            for (offset in 0 until period.days) {
                val day = startDay.plusDays(offset.toLong())
                val at = if (day == endDay) endAt else AccountHistory.endOfDay(day, zone)
                val value = savedAt(goal, accounts, rates, at)
                if (value == null) rateMissing = true
                add(StatsBalancePoint(at, value ?: 0L))
            }
        }
        return GoalStatsReport(
            period = period,
            startAt = AccountHistory.startOfDay(startDay, zone),
            endAt = endAt,
            points = points,
            rateMissing = rateMissing,
        )
    }

    /**
     * Daily balance of a single account, in its own currency. No exchange rate is involved: the
     * account detail page always reads the account's native number, matching its card.
     */
    fun accountReport(
        account: BankAccount,
        period: StatsPeriod,
        now: Long = System.currentTimeMillis(),
        zone: ZoneId = ZoneId.systemDefault(),
    ): AccountStatsReport {
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        val startDay = today.minusDays((period.days - 1).toLong())
        val points = buildList {
            for (offset in 0 until period.days) {
                val day = startDay.plusDays(offset.toLong())
                val at = if (day == today) now else AccountHistory.endOfDay(day, zone)
                add(StatsBalancePoint(at, AccountHistory.balanceAt(account, at)))
            }
        }
        val startAt = AccountHistory.startOfDay(startDay, zone)
        return AccountStatsReport(
            period = period,
            startAt = startAt,
            endAt = now,
            points = points,
            currency = account.currency,
            currentBalance = AccountHistory.balanceAt(account, now),
            rangeStartBalance = AccountHistory.balanceAt(account, startAt),
        )
    }

    /**
     * Freezes the saved-amount curve of [goal] at [archivedAt]. Later account deletions or
     * balance edits must not rewrite a wish that already left the active list, so call this
     * before setting [SavingGoal.archived].
     *
     * Only days whose value changed are stored (plus the exact archive instant); the chart
     * replays the curve by carrying the last sample forward. Returns null when a linked
     * currency has no rate, in which case the wish falls back to live history.
     */
    fun snapshotGoalTrend(
        goal: SavingGoal,
        accounts: List<BankAccount>,
        rates: ExchangeRates,
        archivedAt: Long = System.currentTimeMillis(),
        zone: ZoneId = ZoneId.systemDefault(),
    ): List<BalancePoint>? {
        val endDay = Instant.ofEpochMilli(archivedAt).atZone(zone).toLocalDate()
        val startDay = endDay.minusDays((StatsPeriod.YEAR.days - 1).toLong())
        val frozen = ArrayList<BalancePoint>()
        for (offset in 0 until StatsPeriod.YEAR.days) {
            val day = startDay.plusDays(offset.toLong())
            val at = if (day == endDay) archivedAt else AccountHistory.endOfDay(day, zone)
            val value = savedAt(goal, accounts, rates, at) ?: return null
            val last = frozen.lastOrNull()
            if (last == null || last.balance != value || day == endDay) {
                frozen += BalancePoint(at, value)
            }
        }
        return frozen
    }

    private fun progress(saved: Long?, target: Long): Double =
        if (saved == null || target <= 0L) 0.0 else saved.toDouble() / target

    /**
     * The same contribution rules as [SavingGoal.convertedSaved], but evaluated against balances
     * at [at]. A growth link that did not exist yet contributes no growth, not a negative or a
     * retroactive jump.
     *
     * Accepted convention (confirmed): for un-migrated legacy GROWTH wishes the live native path
     * ([SavingGoal.saved]) clamps the aggregate once while this historical path clamps per
     * account. Startup migration completes the links, after which both agree; the per-account
     * clamp stays here so a historical dip cannot zero out the whole wish retroactively.
     */
    private fun savedAt(
        goal: SavingGoal,
        accounts: List<BankAccount>,
        rates: ExchangeRates,
        at: Long,
    ): Long? {
        val linked = accounts.filter { it.id in goal.accountIds }
        if (linked.isEmpty()) return 0L
        var sum = BigDecimal.ZERO
        for (account in linked) {
            val balance = AccountHistory.balanceAt(account, at)
            val contribution = when (goal.mode) {
                GoalMode.BALANCE -> balance
                GoalMode.GROWTH -> {
                    val link = goal.links.firstOrNull { it.accountId == account.id }
                    val baseline = when {
                        link == null -> BannerAggregate.startsFor(goal, linked)[account.id] ?: balance
                        link.baselineAt > 0L && at < link.baselineAt -> balance
                        else -> link.baseline
                    }
                    (balance - baseline).coerceAtLeast(0L)
                }
            }
            sum += rates.convert(contribution, account.currency, goal.currency) ?: return null
        }
        return sum.roundMinorUnits().coerceAtLeast(0L)
    }
}
