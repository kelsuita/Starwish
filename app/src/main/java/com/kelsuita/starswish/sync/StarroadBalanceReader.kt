package com.kelsuita.starswish.sync

import android.content.Context
import android.net.Uri
import com.kelsuita.starswish.data.BankAccount
import com.kelsuita.starswish.data.Money
import com.kelsuita.starswish.data.SavingsCurrencies
import com.kelsuita.starswish.data.tr
import java.text.Collator
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class StarroadAccountBalance(
    val id: Long,
    val name: String,
    val type: Int,
    val currencyCode: String,
    val balanceCents: Long,
    val isInclude: Boolean,
    val isHidden: Boolean,
    val updatedAtMs: Long,
)

sealed class StarroadReadResult {
    data class Success(val accounts: List<StarroadAccountBalance>) : StarroadReadResult()
    data object NotInstalled : StarroadReadResult()
    data object PermissionDenied : StarroadReadResult()
    data class Failed(val message: String?) : StarroadReadResult()
}

/**
 * One Starroad account offered in the import/sync picker.
 * [note] is the i18n key explaining why the row cannot be imported; null means selectable.
 * [creates] marks accounts that have no local same-name counterpart yet.
 */
internal data class StarroadPickerAccount(
    val id: Long,
    val name: String,
    val cents: Long,
    val currency: String?,
    val isInclude: Boolean,
    val isHidden: Boolean,
    val note: String?,
    val creates: Boolean = false,
)

object StarroadBalanceReader {
    const val PACKAGE_NAME = "com.kelsuita.starroad"
    const val AUTHORITY = "com.kelsuita.starroad.provider.accounts"
    const val SOURCE_KEY = "account.source_starroad"

    private val ACCOUNTS_URI: Uri = Uri.parse("content://$AUTHORITY/accounts")

    fun isInstalled(context: Context): Boolean {
        val pm = context.packageManager
        return runCatching {
            pm.resolveContentProvider(AUTHORITY, 0) != null ||
                pm.getLaunchIntentForPackage(PACKAGE_NAME) != null
        }.getOrDefault(false)
    }

    suspend fun readAccounts(context: Context): StarroadReadResult = withContext(Dispatchers.IO) {
        try {
            val cursor = context.contentResolver.query(ACCOUNTS_URI, null, null, null, null)
                ?: return@withContext StarroadReadResult.NotInstalled
            val list = mutableListOf<StarroadAccountBalance>()
            cursor.use { c ->
                val idxId = c.getColumnIndexOrThrow("id")
                val idxName = c.getColumnIndexOrThrow("name")
                val idxType = c.getColumnIndexOrThrow("type")
                val idxCode = c.getColumnIndexOrThrow("currency_code")
                val idxCents = c.getColumnIndexOrThrow("balance_cents")
                val idxInclude = c.getColumnIndexOrThrow("is_include")
                val idxHidden = c.getColumnIndexOrThrow("is_hidden")
                val idxUpdated = c.getColumnIndexOrThrow("updated_at_ms")
                while (c.moveToNext()) {
                    list += StarroadAccountBalance(
                        id = c.getLong(idxId),
                        name = c.getString(idxName).orEmpty(),
                        type = c.getInt(idxType),
                        currencyCode = c.getString(idxCode).orEmpty(),
                        balanceCents = c.getLong(idxCents),
                        isInclude = c.getInt(idxInclude) != 0,
                        isHidden = c.getInt(idxHidden) != 0,
                        updatedAtMs = c.getLong(idxUpdated),
                    )
                }
            }
            StarroadReadResult.Success(list)
        } catch (_: SecurityException) {
            StarroadReadResult.PermissionDenied
        } catch (t: Throwable) {
            StarroadReadResult.Failed(t.message)
        }
    }
}

/**
 * Pure matching, sorting and import planning for Starroad accounts so it can be unit tested
 * without Android ContentProvider scaffolding.
 */
internal object StarroadAccountSelection {
    private const val MAX_NAME_LENGTH = 40

    fun normalizeCurrency(code: String): String? {
        val normalized = code.trim().uppercase(Locale.ROOT)
        return normalized.takeIf { it in SavingsCurrencies }
    }

    /**
     * Shows every Starroad account (including hidden and excluded-from-net-worth accounts).
     * Hidden accounts are placed at the bottom of the list, while excluded-from-net-worth
     * accounts sort alongside normal accounts using locale-aware name collation.
     */
    fun options(
        remoteAccounts: List<StarroadAccountBalance>,
        localAccounts: List<BankAccount>,
    ): List<StarroadPickerAccount> {
        val localsByName = localAccounts.groupBy { it.name }
        val remoteCounts = remoteAccounts.groupingBy { it.name }.eachCount()
        val byName = Collator.getInstance()
        return remoteAccounts
            .sortedWith(
                compareBy<StarroadAccountBalance> { it.isHidden }
                    .thenComparator { left, right -> byName.compare(left.name, right.name) },
            )
            .map { account ->
                val local = localsByName[account.name].orEmpty()
                val currency = normalizeCurrency(account.currencyCode)
                val note = when {
                    account.name.isBlank() || account.name.length > MAX_NAME_LENGTH -> "webdav.picker_name"
                    local.size > 1 || (remoteCounts[account.name] ?: 0) > 1 -> "webdav.picker_duplicate"
                    currency == null -> "webdav.picker_currency"
                    local.any { it.currency != currency } -> "webdav.picker_currency_mismatch"
                    account.balanceCents !in -Money.MAX_CENTS..Money.MAX_CENTS -> "webdav.picker_balance"
                    else -> null
                }
                StarroadPickerAccount(
                    id = account.id,
                    name = account.name,
                    cents = account.balanceCents,
                    currency = currency,
                    isInclude = account.isInclude,
                    isHidden = account.isHidden,
                    note = note,
                    creates = local.isEmpty() && note == null,
                )
            }
    }

    /** Rows ticked by default: existing local accounts only, never new ones. */
    fun defaultSelection(options: List<StarroadPickerAccount>): Set<Long> =
        options.filter { it.note == null && !it.creates }.map { it.id }.toSet()

    fun selectionNote(option: StarroadPickerAccount, selectedIds: Set<Long>, remainingSlots: Int): String? =
        option.note ?: if (option.creates && option.id !in selectedIds && remainingSlots <= 0)
            "webdav.picker_full" else null

    /** Builds an import plan for checked picker rows; unchecked and disabled rows change nothing. */
    fun planFromSelection(
        options: List<StarroadPickerAccount>,
        selectedIds: Set<Long>,
        localAccounts: List<BankAccount>,
    ): WebDavImportPlan {
        val selected = options.filter { it.note == null && it.id in selectedIds }
        val additions = selected.filter { it.creates }
        require(additions.size <= WebDavAccountSelection.newAccountSlots(localAccounts.size)) {
            tr("account.error_max_accounts")
        }
        return WebDavImportPlan(
            changes = selected.filterNot { it.creates }.mapNotNull { option ->
                val account = localAccounts.singleOrNull { it.name == option.name }
                    ?: throw SyncError("webdav.error_match", option.name)
                if (account.currency != option.currency) throw SyncError("webdav.error_currency", account.name)
                if (account.balance == option.cents) null
                else WebDavBalanceChange(account.id, account.name, account.balance, option.cents, account.currency)
            },
            additions = additions.map { WebDavAddition(it.name, it.cents, requireNotNull(it.currency)) },
        )
    }

    /**
     * Builds a balance-update plan for [targetAccountIds] (or all local accounts when empty)
     * matched by exact name against [remoteAccounts].
     */
    fun planForTargets(
        remoteAccounts: List<StarroadAccountBalance>,
        localAccounts: List<BankAccount>,
        targetAccountIds: List<String> = emptyList(),
    ): WebDavImportPlan {
        val targets = if (targetAccountIds.isEmpty()) localAccounts
        else localAccounts.filter { it.id in targetAccountIds }
        if (targets.isEmpty()) return WebDavImportPlan(emptyList(), emptyList())

        val remoteByName = remoteAccounts.groupBy { it.name }
        val localCounts = localAccounts.groupingBy { it.name }.eachCount()
        val explicitTarget = targetAccountIds.isNotEmpty()
        var matchedAny = false

        val changes = targets.mapNotNull { local ->
            if ((localCounts[local.name] ?: 0) > 1) {
                if (explicitTarget) throw SyncError("starroad.error_duplicate", local.name)
                return@mapNotNull null
            }
            val matches = remoteByName[local.name].orEmpty()
            if (matches.isEmpty()) return@mapNotNull null
            if (matches.size > 1) {
                if (explicitTarget) throw SyncError("starroad.error_duplicate", local.name)
                return@mapNotNull null
            }
            val remote = matches.single()
            val currency = normalizeCurrency(remote.currencyCode)
            if (currency == null || currency != local.currency) {
                if (explicitTarget) throw SyncError("webdav.error_currency", local.name)
                return@mapNotNull null
            }
            if (remote.balanceCents !in -Money.MAX_CENTS..Money.MAX_CENTS) {
                if (explicitTarget) throw SyncError("webdav.picker_balance", local.name)
                return@mapNotNull null
            }
            matchedAny = true
            if (local.balance == remote.balanceCents) null
            else WebDavBalanceChange(local.id, local.name, local.balance, remote.balanceCents, local.currency)
        }

        if (explicitTarget && !matchedAny) {
            throw SyncError("starroad.error_not_found", targets.first().name)
        }
        return WebDavImportPlan(changes = changes, additions = emptyList())
    }
}
