package com.kelsuita.starswish.data

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.NumberFormat
import java.util.Locale
import kotlinx.serialization.Serializable

object Money {
    const val MAX_CENTS = 99_999_999_999_999L
    private val PATTERN = Regex("[+-]?\\d{1,14}(\\.\\d{1,3})?")
    // NumberFormat is mutable and not thread-safe, so each thread formats through its own
    // instance instead of building a new one per call: format() runs for every visible row.
    private val FORMAT = ThreadLocal.withInitial { NumberFormat.getNumberInstance(Locale.CHINA) }
    fun parse(text: String, currency: String = CNY): Long? {
        val bare = text.trim().replace(",", "").replace("，", "")
        val clean = if (currency == CNY) bare.replace("￥", "").replace("¥", "").removeSuffix("元").trim() else bare
        if (!PATTERN.matches(clean)) return null
        val digits = currencyDigits(currency)
        if (clean.substringAfter('.', "").length > digits) return null
        return runCatching {
            BigDecimal(clean).movePointRight(digits).setScale(0, RoundingMode.UNNECESSARY)
                .longValueExact().takeIf { it in -MAX_CENTS..MAX_CENTS }
        }.getOrNull()
    }
    fun input(amount: Long, currency: String = CNY): String = BigDecimal.valueOf(amount, currencyDigits(currency)).toPlainString()
    fun format(amount: Long, currency: String = CNY): String {
        val digits = currencyDigits(currency)
        return FORMAT.get().apply {
            maximumFractionDigits = digits
            minimumFractionDigits = digits
        }.format(BigDecimal.valueOf(amount, digits))
    }
    fun display(amount: Long, currency: String): String = "${if (currency == CNY) "¥" else currency} ${format(amount, currency)}"
}

@Serializable
data class BankAccount(
    val id: String,
    val name: String,
    val balance: Long,
    val updatedAt: Long,
    val source: String = "account.source_manual",
    val createdAt: Long = 0L,
    val currency: String = CNY,
    /** Free-form note shown under the balance; empty for accounts written before it existed. */
    val note: String = "",
    /** Balance samples, oldest first. One per local day, at most [AccountHistory.MAX_POINTS]. */
    val history: List<BalancePoint> = emptyList(),
    /**
     * Card-face image URL (http/https). Empty keeps the generic bank tile. The image is cached in
     * app-private storage so the card still shows it offline.
     */
    val cardImageUrl: String = "",
    /**
     * Free-form labels used by the account and statistics filters. Independent from wish tags;
     * empty for accounts written before tags existed. [AccountTags.normalize] keeps storage canonical.
     */
    val tags: List<String> = emptyList(),
)

/**
 * One balance change. [at] is epoch milliseconds and [balance] is in the account's native minor
 * units, so history stays meaningful when the account currency is converted for the overview.
 */
@Serializable
data class BalancePoint(
    val at: Long,
    val balance: Long,
)

@Serializable
enum class GoalMode { BALANCE, GROWTH }

/**
 * Per wish-account start snapshot. A goal keeps one link per linked account so several wishes
 * that share an account can still be de-duplicated when their progress is merged.
 */
@Serializable
data class GoalAccountLink(
    val accountId: String,
    val mode: GoalMode,
    /** Balance of [accountId] when "start from now" was switched on (0 for current-balance goals). */
    val baseline: Long,
    val baselineAt: Long,
)

@Serializable
data class SavingGoal(
    val id: String,
    val title: String,
    val target: Long,
    val accountIds: Set<String>,
    val mode: GoalMode = GoalMode.BALANCE,
    val baseline: Long = 0L,
    val deadline: String = "",
    val colorIndex: Int = 0,
    val createdAt: Long = 0L,
    /** Account-level snapshots; empty for goals written before this field existed. */
    val links: List<GoalAccountLink> = emptyList(),
    /** Set once the wish moved into 珍藏馆; it leaves the active list and stops counting toward
     *  the banner, and its card can only be taken back out of the vault. */
    val archived: Boolean = false,
    /** When the wish entered 珍藏馆; 0 for wishes that never left the active list. */
    val archivedAt: Long = 0L,
    /** Display names of accounts detached by deletion while this wish was in the vault. */
    val deletedLinkedAccounts: Map<String, String> = emptyMap(),
    val currency: String = CNY,
    /** Free-form note shown under the progress bar; empty for wishes written before it existed. */
    val note: String = "",
    /**
     * Saved-amount samples frozen when the wish entered the vault, oldest first. Only days whose
     * value changed are kept; [SavingsStats.goalReport] carries the last value forward. Empty for
     * older archives, which keep reading live account history until the next account deletion.
     */
    val archivedTrend: List<BalancePoint> = emptyList(),
    /**
     * Free-form labels used by the home and vault filters. Empty for wishes written before tags
     * existed; [GoalTags.normalize] keeps storage canonical.
     */
    val tags: List<String> = emptyList(),
    /** When true, this wish is omitted from the home banner's "All wishes" aggregate total. */
    val excludeFromTotal: Boolean = false,
) {
    /** Growth snapshots stay in the linked account's native minor units. */
    fun convertedSaved(accounts: List<BankAccount>, rates: ExchangeRates): Long? {
        val linked = accounts.filter { it.id in accountIds }
        if (linked.all { it.currency == currency }) return saved(accounts)
        val starts = if (mode == GoalMode.GROWTH) BannerAggregate.startsFor(this, accounts) else emptyMap()
        var sum = BigDecimal.ZERO
        for (account in linked) {
            val contribution = if (mode == GoalMode.GROWTH)
                (account.balance - (starts[account.id] ?: account.balance)).coerceAtLeast(0L)
            else account.balance
            sum += rates.convert(contribution, account.currency, currency) ?: return null
        }
        return sum.roundMinorUnits().coerceAtLeast(0L)
    }

    fun saved(accounts: List<BankAccount>): Long {
        val linked = accounts.filter { it.id in accountIds }
        // With per-account snapshots each account contributes only what it gained, so one
        // account that fell below its own start snapshot no longer drags down the others.
        if (mode == GoalMode.GROWTH && links.size == accountIds.size) {
            val starts = links.associate { it.accountId to it.baseline }
            return linked.sumOf { account ->
                val start = starts[account.id] ?: account.balance
                (account.balance - start).coerceAtLeast(0L)
            }.coerceAtLeast(0L)
        }
        return (linked.sumOf { it.balance } - if (mode == GoalMode.GROWTH) baseline else 0L)
            .coerceAtLeast(0L)
    }
    fun progress(accounts: List<BankAccount>): Float =
        if (target <= 0) 0f else (saved(accounts).toDouble() / target).toFloat().coerceIn(0f, 1f)
    fun remaining(accounts: List<BankAccount>): Long = (target - saved(accounts)).coerceAtLeast(0L)
}

data class BalanceCandidate(val accountId: String, val balance: Long, val capturedAt: Long, val currency: String = CNY)
data class CaptureRequest(val accountId: String, val expiresAt: Long, val currency: String = CNY)
