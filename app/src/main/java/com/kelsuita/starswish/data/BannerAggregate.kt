package com.kelsuita.starswish.data

import java.math.BigInteger

/**
 * Progress for the "add everything up" banner option.
 *
 * Every wish contributes an interval of an account's balance: current-balance wishes cover
 * the signed current balance, while "start from now" wishes cover `[start, balance]`.
 * Intervals of the same account are merged. Negative current balances are deducted once per
 * account, independently of any positive growth since its snapshot.
 */
object BannerAggregate {

    data class Result(val saved: Long, val target: Long, val progress: Float)

    fun target(goals: List<SavingGoal>): Long = goals.filter { !it.excludeFromTotal && it.target > 0L }.sumOf { it.target }

    fun saved(goals: List<SavingGoal>, accounts: List<BankAccount>): Long = result(goals, accounts).saved

    private fun contributions(goals: List<SavingGoal>, accounts: List<BankAccount>): Map<BankAccount, Long> {
        val balances = accounts.associate { it.id to it.balance }
        val perAccount = HashMap<String, MutableList<LongArray>>()
        val overdrawn = mutableSetOf<String>()
        goals.forEach { goal ->
            val starts = if (goal.mode == GoalMode.GROWTH) startsFor(goal, accounts) else emptyMap()
            goal.accountIds.forEach account@{ accountId ->
                val balance = balances[accountId] ?: return@account
                if (goal.mode == GoalMode.BALANCE && balance < 0L) overdrawn.add(accountId)
                val from = if (goal.mode == GoalMode.GROWTH) starts[accountId] ?: balance else 0L
                if (balance > from) {
                    perAccount.getOrPut(accountId) { ArrayList() }.add(longArrayOf(from, balance))
                }
            }
        }
        return accounts.associateWith { account ->
            mergedLength(perAccount[account.id].orEmpty()) + if (account.id in overdrawn) account.balance else 0L
        }
    }

    fun result(goals: List<SavingGoal>, accounts: List<BankAccount>): Result {
        return requireNotNull(convertedResult(goals, accounts, ExchangeRates()))
    }

    /** The combined banner is reported in CNY. Merge overlapping contributions before conversion. */
    fun convertedResult(goals: List<SavingGoal>, accounts: List<BankAccount>, rates: ExchangeRates): Result? {
        // Wishes without a target or marked exclude-from-total are omitted from the combined banner
        // so they cannot skew the aggregate percentage or total.
        val targeted = goals.filter { !it.excludeFromTotal && it.target > 0L }
        var target = java.math.BigDecimal.ZERO
        for (goal in targeted) target += rates.convert(goal.target, goal.currency, CNY) ?: return null
        var sum = java.math.BigDecimal.ZERO
        for ((account, amount) in contributions(targeted, accounts)) {
            sum += rates.convert(amount, account.currency, CNY) ?: return null
        }
        val total = target.roundMinorUnits()
        val saved = sum.roundMinorUnits().coerceIn(0L, total)
        return Result(saved, total, if (total <= 0L) 0f else
            (saved.toDouble() / total).toFloat().coerceIn(0f, 1f))
    }

    /** Start snapshot of [accountId] for a "start from now" wish. */
    fun startFor(goal: SavingGoal, accountId: String, accounts: List<BankAccount>): Long? {
        val balances = accounts.associate { it.id to it.balance }
        val balance = balances[accountId] ?: return null
        if (goal.mode != GoalMode.GROWTH) return 0L
        return startsFor(goal, accounts)[accountId] ?: balance
    }

    /**
     * Splits a legacy goal-wide baseline across its linked accounts in proportion to their current
     * balances, so the wish keeps exactly the progress it showed before the upgrade while every
     * account gets its own snapshot. Largest-remainder rounding keeps the sum exact.
     */
    fun splitBaseline(baseline: Long, accounts: List<BankAccount>, at: Long): List<GoalAccountLink> {
        if (accounts.isEmpty()) return emptyList()
        val limit = accounts.size * Money.MAX_CENTS
        val usable = baseline.coerceIn(-limit, limit)
        val current = accounts.sumOf { it.balance }
        if (usable == current) return accounts.map { GoalAccountLink(it.id, GoalMode.GROWTH, it.balance, at) }

        // The usual case splits the baseline itself. With negative balances or a baseline outside
        // the current total, split the net difference in one direction so clamping each account's
        // growth at zero still preserves the old goal's displayed progress.
        val proportional = accounts.all { it.balance >= 0L } && usable in 0L..current
        val increase = usable > current
        val weights = accounts.map {
            when {
                proportional -> it.balance
                increase -> Money.MAX_CENTS - it.balance
                else -> it.balance + Money.MAX_CENTS
            }
        }
        val total = weights.sum()
        val amount = if (proportional) usable else if (increase) usable - current else current - usable
        val bigTotal = BigInteger.valueOf(total)
        val bigAmount = BigInteger.valueOf(amount)
        val shares = weights.map { weight ->
            bigAmount.multiply(BigInteger.valueOf(weight)).divide(bigTotal)
        }.toMutableList()
        var deficit = bigAmount.subtract(shares.fold(BigInteger.ZERO, BigInteger::add))
        // Only positive weights may receive the rounding remainder: a zero-weight account already
        // sits at its bound (balance == ±MAX in the increase/decrease branches), and one extra
        // cent there would leave the snapshot outside the per-account limit that backup
        // validation enforces, making the stored data impossible to export ever again.
        val order = accounts.indices.filter { weights[it] > 0L }.sortedWith(
            compareByDescending<Int> { bigAmount.multiply(BigInteger.valueOf(weights[it])).mod(bigTotal) }
                .thenBy { it })
        var cursor = 0
        while (deficit.signum() > 0 && order.isNotEmpty()) {
            val index = order[cursor % order.size]
            shares[index] = shares[index].add(BigInteger.ONE)
            deficit = deficit.subtract(BigInteger.ONE)
            cursor++
        }
        return accounts.mapIndexed { index, account ->
            val share = shares[index].toLong()
            val start = when {
                proportional -> share
                increase -> account.balance + share
                else -> account.balance - share
            }
            GoalAccountLink(account.id, GoalMode.GROWTH, start, at)
        }
    }

    /**
     * Fills missing account-level snapshots. Idempotent: goals that already carry a complete set
     * of links are returned untouched, which also makes an interrupted migration safe to retry.
     */
    fun migrate(goals: List<SavingGoal>, accounts: List<BankAccount>, now: Long): List<SavingGoal> =
        goals.map { goal ->
            if (goal.mode != GoalMode.GROWTH || goal.links.size == goal.accountIds.size) goal
            else {
                val linked = accounts.filter { it.id in goal.accountIds }
                val links = splitBaseline(goal.baseline, linked, now)
                goal.copy(links = links, baseline = links.sumOf { it.baseline })
            }
        }

    internal fun startsFor(goal: SavingGoal, accounts: List<BankAccount>): Map<String, Long> {
        if (goal.links.size == goal.accountIds.size) return goal.links.associate { it.accountId to it.baseline }
        // Un-migrated data still renders correctly by splitting the goal-wide baseline on the fly.
        val linked = accounts.filter { it.id in goal.accountIds }
        return splitBaseline(goal.baseline, linked, goal.createdAt).associate { it.accountId to it.baseline }
    }

    private fun mergedLength(intervals: List<LongArray>): Long {
        if (intervals.isEmpty()) return 0L
        val sorted = intervals.sortedBy { it[0] }
        var total = 0L
        var start = sorted.first()[0]
        var end = sorted.first()[1]
        sorted.drop(1).forEach { interval ->
            if (interval[0] > end) {
                total += end - start
                start = interval[0]
                end = interval[1]
            } else if (interval[1] > end) {
                end = interval[1]
            }
        }
        return total + (end - start)
    }
}
