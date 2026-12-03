package com.kelsuita.starswish

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.kelsuita.starswish.data.*
import top.yukonga.miuix.kmp.basic.*
import com.kelsuita.starswish.ui.GoalCard

internal fun LazyListScope.vaultPageItems(
    goals: List<SavingGoal>,
    accounts: List<BankAccount>,
    appearance: Appearance,
    goalGrid: Boolean,
    onRestore: (SavingGoal) -> Unit,
    onDelete: (SavingGoal) -> Unit,
) {
    val vaultGoals = goals.filter { it.archived }
    // While the vault is empty the caption sits under the large title (it is
    // drawn by the top bar); the body then stays blank.
    if (vaultGoals.isNotEmpty()) {
        val vaultCard: @Composable (SavingGoal) -> Unit = { goal ->
            GoalCard(goal, accounts,
                onEdit = { onRestore(goal) },
                onDelete = { onDelete(goal) },
                onSync = {},
                onArchive = {},
                collapseActions = appearance.collapseCardActions,
                decimals = appearance.bannerDecimals)
        }
        if (goalGrid) {
            items(vaultGoals.chunked(2), key = { pair -> pair.first().id }) { pair ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    pair.forEach { goal -> Box(Modifier.weight(1f)) { vaultCard(goal) } }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        } else {
            items(vaultGoals, key = { it.id }) { goal -> vaultCard(goal) }
        }
    }
}
