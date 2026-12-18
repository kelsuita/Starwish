package com.kelsuita.starswish.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.squircle.squircleSurface
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** Fixed vibrant tile accents used on Settings entries when the default stock palette is active. */
internal object SettingsAccents {
    val Blue = Color(0xFF3482FF)
    val Green = Color(0xFF1DCD3A)
    val Purple = Color(0xFF7767F9)
    val Red = Color(0xFFFA382E)
    val Orange = Color(0xFFFF8A00)
    val Gray = Color(0xFF8C9DB0)
}

/**
 * Resolves icon-tile colors for Settings entries: any Monet / non-default key color unifies all
 * tiles onto theme `primary` / `onPrimary`, while the stock palette keeps per-module colors.
 */
@Stable
internal class SettingsAccentResolver(
    private val unifiedAccent: Boolean,
    private val primary: Color,
    private val onPrimary: Color,
) {
    fun background(accent: Color): Color = if (unifiedAccent) primary else accent

    fun foreground(): Color = if (unifiedAccent) onPrimary else Color.White
}

@Composable
internal fun rememberSettingsAccentResolver(): SettingsAccentResolver {
    val unified = !LocalStockPalette.current
    val scheme = MiuixTheme.colorScheme
    return remember(unified, scheme.primary, scheme.onPrimary) {
        SettingsAccentResolver(
            unifiedAccent = unified,
            primary = scheme.primary,
            onPrimary = scheme.onPrimary,
        )
    }
}

@Composable
internal fun SettingsEntryIcon(
    accent: Color,
    icon: ImageVector,
) {
    val resolver = rememberSettingsAccentResolver()
    Box(
        modifier = Modifier
            .size(28.dp)
            .squircleSurface(color = resolver.background(accent), cornerRadius = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
            tint = resolver.foreground(),
        )
    }
}

@Composable
internal fun ThemeEntryIcon() = SettingsEntryIcon(SettingsAccents.Purple, iconEntryTheme)

@Composable
internal fun QuoteEntryIcon() = SettingsEntryIcon(SettingsAccents.Orange, iconEntryQuote)

@Composable
internal fun ImportExportEntryIcon() = SettingsEntryIcon(SettingsAccents.Orange, iconEntryImportExport)

@Composable
internal fun BackupSyncEntryIcon() = SettingsEntryIcon(SettingsAccents.Blue, iconEntryBackupSync)

@Composable
internal fun NotificationsEntryIcon() = SettingsEntryIcon(SettingsAccents.Red, iconEntryNotifications)

@Composable
internal fun SecurityPrivacyEntryIcon() = SettingsEntryIcon(SettingsAccents.Green, iconEntrySecurity)

@Composable
internal fun AboutEntryIcon() = SettingsEntryIcon(SettingsAccents.Gray, iconEntryAbout)

@Composable
internal fun DeveloperEntryIcon() = SettingsEntryIcon(SettingsAccents.Blue, iconEntryDeveloper)

/** Compact Nexio-style Settings directory row backed by Miuix [ArrowPreference]. */
@Composable
internal fun SettingsEntryRow(
    title: String,
    icon: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    summary: String? = null,
    endText: String? = null,
    selected: Boolean = false,
    onClick: () -> Unit,
) {
    ArrowPreference(
        title = title,
        modifier = modifier,
        summary = summary,
        startAction = {
            Box(Modifier.padding(end = 4.dp)) {
                icon()
            }
        },
        endActions = {
            if (endText != null) {
                Text(
                    text = endText,
                    fontSize = MiuixTheme.textStyles.body2.fontSize,
                    color = MiuixTheme.colorScheme.onSurfaceVariantActions,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        },
        holdDownState = selected,
        onClick = onClick,
    )
}
