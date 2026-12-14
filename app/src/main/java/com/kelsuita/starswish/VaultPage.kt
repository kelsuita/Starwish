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
import com.kelsuita.starswish.ui.Note
import com.kelsuita.starswish.ui.Panel
import com.kelsuita.starswish.ui.TagFilterRow
import com.kelsuita.starswish.ui.fullWidthItem

internal fun LazyGridScope.vaultPageItems(
    goals: List<SavingGoal>,
    accounts: List<BankAccount>,
    appearance: Appearance,
    allTags: List<String>,
    selectedTag: String?,
    onSelectTag: (String?) -> Unit,
    onOpen: (SavingGoal) -> Unit,
    onRestore: (SavingGoal) -> Unit,
    onDelete: (SavingGoal) -> Unit,
) {
    val vaultGoals = goals.filter { it.archived }
    // Only the finished wishes are filtered here; the home list keeps its own filter so the two
    // pages never fight over one selection.
    val shownGoals = vaultGoals.filter { GoalTags.matches(it, selectedTag) }
    // While the vault is empty the caption sits under the large title (it is
    // drawn by the top bar); the body then stays blank.
    if (vaultGoals.isNotEmpty()) {
        if (allTags.isNotEmpty()) {
            // The row owns its lazy item; animateItem fades it and settles the cards below.
            fullWidthItem(key = "vault_tags_filter") {
                Box(Modifier.fillMaxWidth().animateItem()) {
                    TagFilterRow(tags = allTags, selected = selectedTag, onSelect = onSelectTag)
                }
            }
        }
        if (shownGoals.isEmpty()) {
            fullWidthItem(key = "vault_filtered_empty") {
                Panel { Note(tr("tag.filter_empty", selectedTag.orEmpty())) }
            }
        }
        val vaultCard: @Composable (SavingGoal) -> Unit = { goal ->
            GoalCard(goal, accounts,
                onOpen = { onOpen(goal) },
                onEdit = { onRestore(goal) },
                onDelete = { onDelete(goal) },
                onSync = {},
                onArchive = {},
                collapseActions = appearance.collapseCardActions,
                decimals = appearance.bannerDecimals,
                // The vault card's "edit" slot actually restores the wish, so it must say so.
                editLabel = tr("vault.remove_title"))
        }
        items(shownGoals, key = { it.id }) { goal ->
            Box(Modifier.fillMaxWidth().animateItem()) { vaultCard(goal) }
        }
    }
}
