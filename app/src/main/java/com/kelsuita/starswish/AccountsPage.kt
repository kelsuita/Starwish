package com.kelsuita.starswish

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kelsuita.starswish.ui.CardSection
import com.kelsuita.starswish.ui.MoreMenu
import com.kelsuita.starswish.data.*
import com.kelsuita.starswish.ui.primaryButtonColors
import com.kelsuita.starswish.ui.primaryTextButtonColors
import top.yukonga.miuix.kmp.basic.*
import top.yukonga.miuix.kmp.theme.MiuixTheme
import com.kelsuita.starswish.ui.EmptyCard
import com.kelsuita.starswish.ui.IconTile
import com.kelsuita.starswish.ui.XiaoxingIconTile
import com.kelsuita.starswish.ui.Note
import com.kelsuita.starswish.ui.Panel
import com.kelsuita.starswish.ui.SectionTitlePadding
import com.kelsuita.starswish.ui.StatusPill
import com.kelsuita.starswish.ui.timeLabel

internal fun LazyListScope.accountPageItems(
    accounts: List<BankAccount>,
    collapseCardActions: Boolean,
    accountGrid: Boolean,
    captureStatusShown: Boolean,
    captureStatus: @Composable () -> Unit,
    readerEnabled: Boolean,
    webDavActive: Boolean,
    webDavConnected: Boolean,
    webDavBusy: Boolean,
    onReadBalance: (BankAccount) -> Unit,
    onReaderSettings: () -> Unit,
    onConnectWebDav: () -> Unit,
    onRereadWebDav: () -> Unit,
    onOpenSort: () -> Unit,
    onAdd: () -> Unit,
    onEdit: (BankAccount) -> Unit,
    onDelete: (BankAccount) -> Unit,
) {
    val accountCard: @Composable (BankAccount) -> Unit = { account ->
        // 读取小星余额 / 编辑 / 删除 live here in both layouts; the corner menu only
        // decides whether they are rendered inline or folded away.
        val readBalance = { onReadBalance(account) }
        Panel(topPadding = 12.dp) {
            BasicComponent(
                startAction = { IconTile("bank") },
                endActions = if (collapseCardActions) {
                    {
                        MoreMenu(
                            description = tr("account.menu"),
                            entries = listOf(DropdownEntry(listOf(
                                DropdownItem(tr("accessibility.read_balance"), onClick = readBalance),
                                DropdownItem(tr("common.edit"), onClick = { onEdit(account) }),
                                DropdownItem(tr("common.delete"), onClick = { onDelete(account) }),
                            ))),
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
            if (!collapseCardActions) {
                // The read action names the source page, so it is longer than the other
                // two in every language: give it a full row and share the second row.
                TextButton(text = tr("accessibility.read_balance"), onClick = readBalance,
                    modifier = Modifier.fillMaxWidth(), colors = primaryTextButtonColors())
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    TextButton(text = tr("common.edit"), onClick = { onEdit(account) },
                        modifier = Modifier.weight(1f))
                    TextButton(text = tr("common.delete"), onClick = { onDelete(account) },
                        modifier = Modifier.weight(1f))
                }
            }
        }
    }
    if (captureStatusShown) item { captureStatus() }
    item {
        Panel(topPadding = 12.dp) {
            BasicComponent(
                startAction = { XiaoxingIconTile() },
                endActions = {
                    StatusPill(when {
                        webDavActive -> if (webDavConnected) tr("account.webdav_connected")
                            else tr("account.webdav_not_connected")
                        readerEnabled -> tr("accessibility.granted")
                        else -> tr("accessibility.not_granted")
                    })
                },
                insideMargin = PaddingValues(0.dp),
            ) {
                Text(tr("app.xiaoxing"), style = MiuixTheme.textStyles.title4, fontWeight = FontWeight.Bold)
                Text(when {
                    webDavActive -> tr("account.webdav_read_summary")
                    readerEnabled -> tr("accessibility.read_enabled")
                    else -> tr("accessibility.enable_read_summary")
                }, style = MiuixTheme.textStyles.footnote2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
            }
            if (!webDavActive) {
                Note(tr("accessibility.no_public_api_note"))
                Button(onClick = onReaderSettings, modifier = Modifier.fillMaxWidth(),
                    colors = if (readerEnabled) primaryButtonColors()
                    else ButtonDefaults.buttonColors()) {
                    Text(if (readerEnabled) tr("accessibility.disable_service") else tr("accessibility.set_up_permission"))
                }
            } else {
                Button(onClick = onConnectWebDav, modifier = Modifier.fillMaxWidth(),
                    colors = primaryButtonColors(), enabled = !webDavBusy) {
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
    val accountRow: @Composable (List<BankAccount>) -> Unit = { pair ->
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            pair.forEach { account -> Box(Modifier.weight(1f)) { accountCard(account) } }
            if (pair.size == 1) Spacer(Modifier.weight(1f))
        }
    }
    if (accounts.isEmpty()) {
        item {
            CardSection(header = accountHeader) {
                EmptyCard("bank", tr("goal.connect_first"), tr("account.empty_intro"), tr("account.add_first_account")) {
                    onAdd()
                }
            }
        }
    } else if (accountGrid) {
        val rows = accounts.chunked(2)
        item(key = "account_list_header") {
            CardSection(header = accountHeader) { accountRow(rows.first()) }
        }
        items(rows.drop(1), key = { pair -> pair.first().id }) { pair -> accountRow(pair) }
    } else {
        item(key = "account_list_header") {
            CardSection(header = accountHeader) { accountCard(accounts.first()) }
        }
        items(accounts.drop(1), key = { it.id }) { account -> accountCard(account) }
    }
}
