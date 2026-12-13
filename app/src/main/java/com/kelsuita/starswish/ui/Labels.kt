package com.kelsuita.starswish.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kelsuita.starswish.data.tr
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.squircle.squircleSurface
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.PressFeedbackType

/**
 * Tag presentation shared by wish cards, the wish editor and the filter rows.
 *
 * Miuix 0.9.5 has no chip component, so these sit on the same squircle surface as [StatusPill] and
 * [IconTile] and only use theme roles: the selected chip takes the accent pair, an unselected one
 * the light container wash with summary content.
 *
 * Every compact tag here and in [StatusPill] shares one metric set — 10.dp horizontal / 6.dp
 * vertical inner padding, a 16.dp icon with a 4.dp icon-text gap when one is present — so a label
 * reads at the same size whether it sits on a card, in the editor or in a filter row. Press
 * feedback is attached only to the interactive chips.
 */

/** The soft label printed on a wish card. Never clickable, so it stays small and quiet. */
@Composable
internal fun TagLabel(text: String) {
    Row(
        modifier = Modifier
            .squircleSurface(color = MiuixTheme.colorScheme.surfaceContainerHigh, cornerRadius = 7.dp)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = text,
            style = MiuixTheme.textStyles.footnote2,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** A removable label chosen in the wish editor. */
@Composable
internal fun EditableTagChip(text: String, onRemove: () -> Unit) {
    Card(
        onClick = onRemove,
        cornerRadius = 14.dp,
        insideMargin = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
        colors = CardDefaults.defaultColors(color = statusChipBackground()),
        pressFeedbackType = PressFeedbackType.Sink,
        showIndication = true,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = text,
                style = MiuixTheme.textStyles.footnote1,
                color = statusChipContent(),
                fontWeight = FontWeight.Medium,
                maxLines = 1,
            )
            Text(
                text = "×",
                style = MiuixTheme.textStyles.footnote1,
                color = statusChipContent().copy(alpha = 0.7f),
                fontWeight = FontWeight.Bold,
                maxLines = 1,
            )
        }
    }
}

/** A filter chip: the accent pair when selected, the light container wash otherwise. */
@Composable
internal fun TagChip(text: String, selected: Boolean, onClick: () -> Unit) {
    val background = if (selected) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.surfaceContainerHigh
    val content = if (selected) MiuixTheme.colorScheme.onPrimary else MiuixTheme.colorScheme.onSurfaceVariantSummary
    Card(
        onClick = onClick,
        cornerRadius = 14.dp,
        insideMargin = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
        colors = CardDefaults.defaultColors(color = background),
        pressFeedbackType = PressFeedbackType.Sink,
        showIndication = true,
    ) {
        Text(
            text = text,
            style = MiuixTheme.textStyles.footnote1,
            color = content,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1,
        )
    }
}

/**
 * The horizontal filter row above a wish list. The first chip clears the filter, so a list with
 * tags always offers a way back to "everything"; the row scrolls instead of wrapping, which keeps
 * its height fixed while a card list scrolls underneath.
 */
@Composable
internal fun TagFilterRow(
    tags: List<String>,
    selected: String?,
    onSelect: (String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (tags.isEmpty()) return
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TagChip(text = tr("tag.filter_all"), selected = selected == null) { onSelect(null) }
        tags.forEach { tag ->
            TagChip(text = tag, selected = tag == selected) { onSelect(tag) }
        }
    }
}

/** The read-only label row on a wish card: at most [max] labels plus a count for the rest. */
@Composable
internal fun TagLabelsRow(tags: List<String>, max: Int = 3, modifier: Modifier = Modifier) {
    if (tags.isEmpty()) return
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        tags.take(max).forEach { tag -> TagLabel(tag) }
        if (tags.size > max) TagLabel("+${tags.size - max}")
    }
}
