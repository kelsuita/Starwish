package com.kelsuita.starswish.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.kelsuita.starswish.data.tr
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.squircle.squircleBorder
import top.yukonga.miuix.kmp.squircle.squircleClip
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
internal fun isMiuixWideWindow(): Boolean {
    val windowSize = LocalWindowInfo.current.containerSize
    val windowWidth = with(LocalDensity.current) { windowSize.width.toDp() }
    // Match the Miuix demo's shouldShowSplitPane window breakpoints.
    return windowWidth >= 840.dp ||
        (windowWidth >= 600.dp && windowSize.height < windowSize.width * 1.2f)
}

@Composable
internal fun ThemeModePicker(dark: Boolean, followSystem: Boolean, wide: Boolean, onSelectMode: (Int) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            ThemeModePreview(tr("theme.light"), dark = false, wide = wide, isSelected = !dark,
                onClick = { onSelectMode(1) }, modifier = Modifier.weight(1f))
            ThemeModePreview(tr("theme.dark"), dark = true, wide = wide, isSelected = dark,
                onClick = { onSelectMode(2) }, modifier = Modifier.weight(1f))
        }
        Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius) {
            SwitchPreference(
                title = tr("settings.follow_system"),
                modifier = Modifier.preferenceFlashTarget(tr("settings.follow_system")),
                checked = followSystem,
                onCheckedChange = { follow -> onSelectMode(if (follow) 0 else if (dark) 2 else 1) },
            )
        }
    }
}

@Composable
private fun ThemeModePreview(
    title: String,
    dark: Boolean,
    wide: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier,
) {
    val colors = MiuixTheme.colorScheme
    Card(
        modifier = modifier.semantics(mergeDescendants = true) {
            role = Role.RadioButton
            selected = isSelected
        },
        cornerRadius = 26.dp,
        insideMargin = PaddingValues(vertical = 6.dp),
        colors = CardDefaults.defaultColors(color = Color.Transparent),
        onClick = onClick,
    ) {
        Canvas(
            Modifier.fillMaxWidth()
                .squircleBorder(3.dp, if (isSelected) colors.primary else Color.Transparent, 26.dp)
                .padding(6.dp)
                .aspectRatio(if (wide) 2f else 1f)
                .squircleClip(20.dp),
        ) {
            drawRect(ThemePreviewGradient)
            val panelColor = if (dark) Color.Black.copy(alpha = 0.2f) else Color.White.copy(alpha = 0.2f)
            val lineColor = if (dark) Color.White.copy(alpha = 0.35f) else Color(0x99285ABC)
            val illustrationWidth = size.width * if (wide) 0.7f else 1f
            val start = (size.width - illustrationWidth) / 2f
            val unitX = illustrationWidth / 680f
            val unitY = size.height / 680f
            val cornerUnit = minOf(unitX, unitY)
            val lineX = start + 112f * unitX
            for (row in 0..1) {
                val top = (148f + 208f * row) * unitY
                drawRoundRect(panelColor, Offset(start + 48f * unitX, top),
                    Size(584f * unitX, 176f * unitY), CornerRadius(44f * cornerUnit))
                drawRoundRect(lineColor, Offset(lineX, top + 52f * unitY),
                    Size(460f * unitX, 24f * unitY), CornerRadius(12f * cornerUnit))
                drawRoundRect(lineColor, Offset(lineX, top + 100f * unitY),
                    Size(312f * unitX, 24f * unitY), CornerRadius(12f * cornerUnit))
            }
        }
        Text(
            text = title,
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            color = if (isSelected) colors.primary else colors.onSurfaceSecondary,
            style = MiuixTheme.textStyles.body2,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center,
        )
    }
}

// Preview palette from the Miuix theme settings demo (Apache-2.0).
private val ThemePreviewGradient = Brush.verticalGradient(listOf(Color(0xFF406EFF), Color(0xFF55B9FA)))
