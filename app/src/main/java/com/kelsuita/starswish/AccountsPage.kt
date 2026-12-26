package com.kelsuita.starswish

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kelsuita.starswish.ui.MoreMenu
import com.kelsuita.starswish.data.*
import com.kelsuita.starswish.ui.primaryButtonColors
import com.kelsuita.starswish.ui.primaryTextButtonColors
import top.yukonga.miuix.kmp.basic.*
import top.yukonga.miuix.kmp.theme.MiuixTheme
import com.kelsuita.starswish.ui.EmptyCard
import com.kelsuita.starswish.ui.AccountIconTile
import com.kelsuita.starswish.ui.IconTile
import com.kelsuita.starswish.ui.StarroadIconTile
import com.kelsuita.starswish.ui.XiaoxingIconTile
import com.kelsuita.starswish.ui.Note
import com.kelsuita.starswish.ui.Panel
import com.kelsuita.starswish.ui.SectionCardItem
import com.kelsuita.starswish.ui.tightenSectionGap
import com.kelsuita.starswish.ui.SectionTitlePadding
import com.kelsuita.starswish.ui.StandaloneCardItem
import com.kelsuita.starswish.ui.StatusPill
import com.kelsuita.starswish.ui.TagLabelsRow
import com.kelsuita.starswish.ui.TagFilterRow
import com.kelsuita.starswish.ui.fullWidthItem
import com.kelsuita.starswish.ui.timeLabel

internal fun LazyGridScope.accountPageItems(
    accounts: List<BankAccount>,
    collapseCardActions: Boolean,
    captureStatusShown: Boolean,
    captureStatus: @Composable () -> Unit,
    readerCard: (@Composable () -> Unit)?,
    onReadBalance: ((BankAccount) -> Unit)?,
    readBalanceLabel: String = tr("accessibility.read_balance"),
    onOpenSort: () -> Unit,
    onAdd: () -> Unit,
    onOpen: (BankAccount) -> Unit,
    onEdit: (BankAccount) -> Unit,
    onDelete: (BankAccount) -> Unit,
    allTags: List<String>,
    selectedTag: String?,
    onSelectTag: (String?) -> Unit,
) {
    val accountCard: @Composable (BankAccount) -> Unit = { account ->
        // 读取余额 / 编辑 / 删除 live here in both layouts; the corner menu only
        // decides whether they are rendered inline or folded away.
        val readBalance = onReadBalance?.let { callback -> { callback(account) } }
        Panel(
            topPadding = 12.dp,
            onClick = { onOpen(account) },
        ) {
            BasicComponent(
                startAction = { AccountIconTile(account) },
                endActions = if (collapseCardActions) {
                    {
                        val menuItems = buildList {
                            if (readBalance != null) {
                                add(DropdownItem(readBalanceLabel, onClick = readBalance))
                            }
                            add(DropdownItem(tr("common.edit"), onClick = { onEdit(account) }))
                            add(DropdownItem(tr("common.delete"), onClick = { onDelete(account) }))
                        }
                        MoreMenu(
                            description = tr("account.menu"),
                            entries = listOf(DropdownEntry(menuItems)),
                        )
                    }
                } else null,
                insideMargin = PaddingValues(0.dp),
            ) {
                Text(account.name, style = MiuixTheme.textStyles.title4, fontWeight = FontWeight.Bold, maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                Text(tr(account.source), style = MiuixTheme.textStyles.footnote2, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
            }
            Text(Money.display(account.balance, account.currency), style = MiuixTheme.textStyles.title2, fontWeight = FontWeight.Bold)
            Text(tr("account.updated_at", timeLabel(account.updatedAt)), style = MiuixTheme.textStyles.footnote1,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
            if (account.tags.isNotEmpty()) TagLabelsRow(account.tags, max = 3)
            if (account.note.isNotBlank()) Note(account.note)
            if (!collapseCardActions) {
                // The read action names the source page, so it is longer than the other
                // two in every language: give it a full row and share the second row.
                if (readBalance != null) {
                    TextButton(text = readBalanceLabel, onClick = readBalance,
                        modifier = Modifier.fillMaxWidth(), colors = primaryTextButtonColors())
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    TextButton(text = tr("common.edit"), onClick = { onEdit(account) },
                        modifier = Modifier.weight(1f))
                    TextButton(text = tr("common.delete"), onClick = { onDelete(account) },
                        modifier = Modifier.weight(1f))
                }
            }
        }
    }
    if (captureStatusShown) {
        fullWidthItem(key = "accounts_capture_status") {
            StandaloneCardItem { captureStatus() }
        }
    }
    if (readerCard != null) {
        fullWidthItem(key = "accounts_reader") {
            StandaloneCardItem { readerCard() }
        }
    }
    val accountHeader: @Composable () -> Unit = {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically) {
            SmallTitle(tr("account.my_accounts"), insideMargin = SectionTitlePadding)
            MoreMenu(description = tr("account.menu"), entries = listOf(DropdownEntry(listOf(
                DropdownItem(tr("account.add"), onClick = { onAdd() }),
                DropdownItem(tr("sort.title"), onClick = onOpenSort),
            ))))
        }
    }
    val shownAccounts = accounts.filter { AccountTags.matches(it, selectedTag) }
    fullWidthItem(key = "account_list_header") {
        // The chips belong to the header, like the home wish filter. The 8dp bottom inset keeps the
        // net chip-to-card gap at 8dp once the grid's 12dp spacing meets tightenSectionGap's -12dp.
        Column(Modifier.tightenSectionGap()) {
            accountHeader()
            // TagFilterRow draws nothing for an empty list; hold the last chips so the exit
            // shrinks the real row instead of collapsing in one frame.
            var lastFilterTags by remember { mutableStateOf(allTags) }
            if (allTags.isNotEmpty()) lastFilterTags = allTags
            AnimatedVisibility(
                visible = allTags.isNotEmpty(),
                enter = fadeIn() + expandVertically(expandFrom = Alignment.Top),
                exit = fadeOut() + shrinkVertically(shrinkTowards = Alignment.Top),
            ) {
                TagFilterRow(tags = lastFilterTags, selected = selectedTag, onSelect = onSelectTag,
                    modifier = Modifier.padding(bottom = 8.dp))
            }
        }
    }
    if (accounts.isEmpty()) {
        fullWidthItem(key = "account_list_empty") {
            SectionCardItem {
                EmptyCard("bank", tr("goal.connect_first"), tr("account.empty_intro"), tr("account.add_first_account")) {
                    onAdd()
                }
            }
        }
    } else if (shownAccounts.isEmpty()) {
        // A filter that matches nothing must not look like an empty app: keep the filter row on
        // screen and explain how to get back to every account.
        fullWidthItem(key = "account_list_filtered_empty") {
            SectionCardItem { Panel { Note(tr("account.tag_filter_empty", selectedTag.orEmpty())) } }
        }
    } else {
        // The grid and the single-column list share this branch: each card is one
        // lazy item, so deleting it animates in place in either layout.
        items(shownAccounts, key = { it.id }) { account -> SectionCardItem { accountCard(account) } }
    }
}

@Composable
internal fun XiaoxingReaderCard(
    readerEnabled: Boolean,
    webDavActive: Boolean,
    webDavConnected: Boolean,
    webDavBusy: Boolean,
    onReaderSettings: () -> Unit,
    onConnectWebDav: () -> Unit,
    onRereadWebDav: () -> Unit,
) {
    Panel(topPadding = 12.dp) {
        BasicComponent(
            startAction = { XiaoxingIconTile() },
            endActions = {
                StatusPill(
                    when {
                        webDavActive -> if (webDavConnected) tr("account.webdav_connected")
                        else tr("account.webdav_not_connected")
                        readerEnabled -> tr("accessibility.granted")
                        else -> tr("accessibility.not_granted")
                    },
                )
            },
            insideMargin = PaddingValues(0.dp),
        ) {
            Text(tr("app.xiaoxing"), style = MiuixTheme.textStyles.title4, fontWeight = FontWeight.Bold)
            Text(
                when {
                    webDavActive -> tr("account.webdav_read_summary")
                    readerEnabled -> tr("accessibility.read_enabled")
                    else -> tr("accessibility.enable_read_summary")
                },
                style = MiuixTheme.textStyles.footnote2,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
        }
        if (!webDavActive) {
            Note(tr("accessibility.no_public_api_note"))
            Button(
                onClick = onReaderSettings,
                modifier = Modifier.fillMaxWidth(),
                colors = if (readerEnabled) primaryButtonColors() else ButtonDefaults.buttonColors(),
            ) {
                Text(if (readerEnabled) tr("accessibility.disable_service") else tr("accessibility.set_up_permission"))
            }
        } else {
            Button(
                onClick = onConnectWebDav,
                modifier = Modifier.fillMaxWidth(),
                colors = primaryButtonColors(),
                enabled = !webDavBusy,
            ) {
                Text(tr("webdav.button"))
            }
            if (webDavConnected) {
                Button(onClick = onRereadWebDav, modifier = Modifier.fillMaxWidth(), enabled = !webDavBusy) {
                    Text(tr("webdav.reread"))
                }
            }
        }
    }
}

@Composable
internal fun StarroadReaderCard(
    installed: Boolean,
    busy: Boolean,
    hasLocalAccounts: Boolean,
    onImportAccounts: () -> Unit,
    onRefreshMatched: () -> Unit,
) {
    Panel(topPadding = 12.dp) {
        BasicComponent(
            startAction = { StarroadIconTile() },
            endActions = {
                StatusPill(
                    if (installed) tr("starroad.status_ready") else tr("starroad.status_not_installed"),
                )
            },
            insideMargin = PaddingValues(0.dp),
        ) {
            Text(tr("app.starroad"), style = MiuixTheme.textStyles.title4, fontWeight = FontWeight.Bold)
            Text(
                if (installed) tr("starroad.card_summary") else tr("starroad.card_not_installed_summary"),
                style = MiuixTheme.textStyles.footnote2,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
        }
        Note(tr("starroad.card_note"))
        Button(
            onClick = onImportAccounts,
            modifier = Modifier.fillMaxWidth(),
            colors = primaryButtonColors(),
            enabled = !busy,
        ) {
            Text(tr("starroad.import_button"))
        }
        if (hasLocalAccounts) {
            Button(
                onClick = onRefreshMatched,
                modifier = Modifier.fillMaxWidth(),
                enabled = !busy,
            ) {
                Text(tr("starroad.refresh_button"))
            }
        }
    }
}
