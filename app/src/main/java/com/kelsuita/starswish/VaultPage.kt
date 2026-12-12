package com.kelsuita.starswish

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.kelsuita.starswish.data.*
import top.yukonga.miuix.kmp.basic.*
import com.kelsuita.starswish.ui.GoalCard

internal fun LazyGridScope.vaultPageItems(
    goals: List<SavingGoal>,
    accounts: List<BankAccount>,
    appearance: Appearance,
    onOpen: (SavingGoal) -> Unit,
    onRestore: (SavingGoal) -> Unit,
    onDelete: (SavingGoal) -> Unit,
) {
    val vaultGoals = goals.filter { it.archived }
    // While the vault is empty the caption sits under the large title (it is
    // drawn by the top bar); the body then stays blank.
    if (vaultGoals.isNotEmpty()) {
        val vaultCard: @Composable (SavingGoal) -> Unit = { goal ->
            GoalCard(goal, accounts,
                onOpen = { onOpen(goal) },
                onEdit = { onRestore(goal) },
                onDelete = { onDelete(goal) },
                onSync = {},
                onArchive = {},
                collapseActions = appearance.collapseCardActions,
                decimals = appearance.bannerDecimals)
        }
        items(vaultGoals, key = { it.id }) { goal ->
            Box(Modifier.fillMaxWidth().animateItem()) { vaultCard(goal) }
        }
    }
}
