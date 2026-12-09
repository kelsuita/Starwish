package com.kelsuita.starswish.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.kelsuita.starswish.QuoteCard
import com.kelsuita.starswish.data.FavoriteCopyScope
import com.kelsuita.starswish.data.FavoriteQuote
import com.kelsuita.starswish.data.QuoteStyle
import com.kelsuita.starswish.data.SentenceQuote
import com.kelsuita.starswish.data.tr
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.DropdownEntry
import top.yukonga.miuix.kmp.basic.DropdownItem
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.glass.GlassBottomSheet
import top.yukonga.miuix.kmp.glass.GlassCard
import top.yukonga.miuix.kmp.glass.GlassDropdownPreference
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.blur.Backdrop

/**
 * Saved sentences keep the same card as the quote they came from. The per-item more menu sits at
 * the card's top end; the card itself is not a refresh target here.
 */
internal fun LazyGridScope.favoriteQuoteItems(
    favorites: List<FavoriteQuote>,
    style: QuoteStyle,
    bold: Boolean,
    onOpenActions: (FavoriteQuote) -> Unit,
    onSetCurrent: (FavoriteQuote) -> Unit,
    onDelete: (FavoriteQuote) -> Unit,
) {
    items(favorites, key = { it.text }) { favorite ->
        StandaloneCardItem {
            QuoteCard(
                quote = favorite.text,
                loading = false,
                error = false,
                onRefresh = {},
                interactive = false,
                bold = bold,
                style = style,
                author = favorite.author,
                source = favorite.source,
                translation = favorite.translation,
                onLongClick = { onOpenActions(favorite) },
                menu = {
                    MoreMenu(
                        description = tr("favorite.menu"),
                        entries = listOf(DropdownEntry(listOf(
                            DropdownItem(tr("favorite.copy"), onClick = { onOpenActions(favorite) }),
                            DropdownItem(tr("favorite.set_current"), onClick = { onSetCurrent(favorite) }),
                            DropdownItem(tr("favorite.delete"), onClick = { onDelete(favorite) }),
                        ))),
                    )
                },
            )
        }
    }
}

/** The sheet shown after long-pressing a quote. */
@Composable
internal fun QuoteActionSheet(
    show: Boolean,
    quote: SentenceQuote?,
    saved: Boolean,
    backdrop: Backdrop?,
    onToggleFavorite: (SentenceQuote) -> Unit,
    onCopy: (SentenceQuote, FavoriteCopyScope) -> Unit,
    onDismissRequest: () -> Unit,
    onDismissFinished: () -> Unit,
) {
    GlassBottomSheet(
        show = show,
        backdrop = backdrop,
        title = tr("favorite.actions_title"),
        startAction = { SheetCloseButton(onDismissRequest) },
        onDismissRequest = onDismissRequest,
        onDismissFinished = onDismissFinished,
        insideMargin = DpSize(12.dp, 0.dp),
        progressiveBlur = true,
    ) { innerPadding ->
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
            .padding(innerPadding).navigationBarsPadding().padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            GlassCard(Modifier.fillMaxWidth()) {
                val target = quote
                BasicComponent(
                    title = if (saved) tr("favorite.remove") else tr("favorite.add"),
                    onClick = if (target == null) null else ({ onToggleFavorite(target) }),
                )
                CopyScopeDropdown(backdrop) { scope -> quote?.let { onCopy(it, scope) } }
            }
        }
    }
}

/** The per-item sheet on the saved-sentences page. */
@Composable
internal fun FavoriteItemSheet(
    show: Boolean,
    favorite: FavoriteQuote?,
    backdrop: Backdrop?,
    onCopy: (FavoriteQuote, FavoriteCopyScope) -> Unit,
    onSetCurrent: (FavoriteQuote) -> Unit,
    onDelete: (FavoriteQuote) -> Unit,
    onDismissRequest: () -> Unit,
    onDismissFinished: () -> Unit,
) {
    GlassBottomSheet(
        show = show,
        backdrop = backdrop,
        title = tr("favorite.actions_title"),
        startAction = { SheetCloseButton(onDismissRequest) },
        onDismissRequest = onDismissRequest,
        onDismissFinished = onDismissFinished,
        insideMargin = DpSize(12.dp, 0.dp),
        progressiveBlur = true,
    ) { innerPadding ->
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
            .padding(innerPadding).navigationBarsPadding().padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            GlassCard(Modifier.fillMaxWidth()) {
                CopyScopeDropdown(backdrop) { scope -> favorite?.let { onCopy(it, scope) } }
                BasicComponent(
                    title = tr("favorite.set_current"),
                    onClick = favorite?.let { target -> { onSetCurrent(target) } },
                )
                BasicComponent(
                    title = tr("favorite.delete"),
                    onClick = favorite?.let { target -> { onDelete(target) } },
                )
            }
        }
    }
}

/** The copy row opens Miuix's glass dropdown from the row's trailing arrow. */
@Composable
private fun CopyScopeDropdown(backdrop: Backdrop?, onPick: (FavoriteCopyScope) -> Unit) {
    GlassDropdownPreference(
        onSelectedIndexChange = { index ->
            FavoriteCopyScope.entries.getOrNull(index)?.let(onPick)
        },
        items = FavoriteCopyScope.entries.map { it.label() },
        selectedIndex = -1,
        title = tr("favorite.copy"),
        summary = tr("favorite.copy_summary"),
        backdrop = backdrop,
        showValue = false,
        modifier = Modifier.fillMaxWidth(),
    )
}

private fun FavoriteCopyScope.label(): String = when (this) {
    FavoriteCopyScope.BODY -> tr("favorite.copy_body")
    FavoriteCopyScope.BODY_TRANSLATION -> tr("favorite.copy_body_translation")
    FavoriteCopyScope.FULL -> tr("favorite.copy_full")
}

@Composable
private fun SheetCloseButton(onClick: () -> Unit) {
    GlassIconButton(onClick = onClick) {
        Icon(iconClose, contentDescription = tr("common.cancel"), tint = MiuixTheme.colorScheme.onSurface)
    }
}
