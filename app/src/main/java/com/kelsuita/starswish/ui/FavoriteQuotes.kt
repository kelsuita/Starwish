package com.kelsuita.starswish.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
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
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.DropdownArrowEndAction
import top.yukonga.miuix.kmp.basic.DropdownEntry
import top.yukonga.miuix.kmp.basic.DropdownItem
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.glass.GlassBottomSheet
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
    onCopy: (FavoriteQuote) -> Unit,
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
                            DropdownItem(tr("favorite.copy"), onClick = { onCopy(favorite) }),
                            DropdownItem(tr("favorite.set_current"), onClick = { onSetCurrent(favorite) }),
                            DropdownItem(tr("favorite.delete"), onClick = { onDelete(favorite) }),
                        ))),
                    )
                },
            )
        }
    }
}

/**
 * The sheet shown after long-pressing a quote. The copy entry expands into the three scopes that
 * the Miuix demo's "view more" rows use instead of opening another dialog.
 */
@Composable
internal fun QuoteActionSheet(
    show: Boolean,
    quote: SentenceQuote?,
    saved: Boolean,
    copyExpanded: Boolean,
    backdrop: Backdrop?,
    onCopyExpandedChange: (Boolean) -> Unit,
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
        insideMargin = DpSize(0.dp, 0.dp),
    ) { innerPadding ->
        Column(Modifier.fillMaxWidth().padding(innerPadding).navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Card(Modifier.fillMaxWidth()) {
                val target = quote
                BasicComponent(
                    title = if (saved) tr("favorite.remove") else tr("favorite.add"),
                    onClick = if (target == null) null else ({ onToggleFavorite(target) }),
                )
                BasicComponent(
                    title = tr("favorite.copy"),
                    summary = if (copyExpanded) null else tr("favorite.copy_summary"),
                    endActions = { DropdownArrowEndAction(actionColor = MiuixTheme.colorScheme.onSurfaceVariantActions) },
                    onClick = { onCopyExpandedChange(!copyExpanded) },
                )
            }
            CopyScopeCard(
                visible = copyExpanded,
                onPick = { scope -> quote?.let { onCopy(it, scope) } },
            )
        }
    }
}

/** The per-item sheet on the saved-sentences page. */
@Composable
internal fun FavoriteItemSheet(
    show: Boolean,
    favorite: FavoriteQuote?,
    copyExpanded: Boolean,
    backdrop: Backdrop?,
    onCopyExpandedChange: (Boolean) -> Unit,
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
        insideMargin = DpSize(0.dp, 0.dp),
    ) { innerPadding ->
        Column(Modifier.fillMaxWidth().padding(innerPadding).navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Card(Modifier.fillMaxWidth()) {
                BasicComponent(
                    title = tr("favorite.copy"),
                    summary = if (copyExpanded) null else tr("favorite.copy_summary"),
                    endActions = { DropdownArrowEndAction(actionColor = MiuixTheme.colorScheme.onSurfaceVariantActions) },
                    onClick = { onCopyExpandedChange(!copyExpanded) },
                )
                BasicComponent(
                    title = tr("favorite.set_current"),
                    onClick = favorite?.let { target -> { onSetCurrent(target) } },
                )
                BasicComponent(
                    title = tr("favorite.delete"),
                    onClick = favorite?.let { target -> { onDelete(target) } },
                )
            }
            CopyScopeCard(
                visible = copyExpanded,
                onPick = { scope -> favorite?.let { onCopy(it, scope) } },
            )
        }
    }
}

@Composable
private fun CopyScopeCard(visible: Boolean, onPick: (FavoriteCopyScope) -> Unit) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn() + expandVertically(expandFrom = androidx.compose.ui.Alignment.Top),
        exit = fadeOut() + shrinkVertically(shrinkTowards = androidx.compose.ui.Alignment.Top),
    ) {
        Card(Modifier.fillMaxWidth()) {
            BasicComponent(title = tr("favorite.copy_body"), onClick = { onPick(FavoriteCopyScope.BODY) })
            BasicComponent(
                title = tr("favorite.copy_body_translation"),
                onClick = { onPick(FavoriteCopyScope.BODY_TRANSLATION) },
            )
            BasicComponent(title = tr("favorite.copy_full"), onClick = { onPick(FavoriteCopyScope.FULL) })
        }
    }
}

@Composable
private fun SheetCloseButton(onClick: () -> Unit) {
    GlassIconButton(onClick = onClick) {
        Icon(iconClose, contentDescription = tr("common.cancel"))
    }
}