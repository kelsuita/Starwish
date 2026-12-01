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
internal fun ThemeModePicker(dark: Boolean, followSystem: Boolean, onSelectMode: (Int) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            ThemeModePreview(tr("theme.light"), dark = false, isSelected = !dark,
                onClick = { onSelectMode(1) }, modifier = Modifier.weight(1f))
            ThemeModePreview(tr("theme.dark"), dark = true, isSelected = dark,
                onClick = { onSelectMode(2) }, modifier = Modifier.weight(1f))
        }
        Card(Modifier.fillMaxWidth()) {
            SwitchPreference(
                title = tr("settings.follow_system"),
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
                .aspectRatio(2f)
                .squircleClip(20.dp),
        ) {
            drawRect(ThemePreviewGradient)
            val panelColor = if (dark) Color.Black.copy(alpha = 0.2f) else Color.White.copy(alpha = 0.2f)
            val lineColor = if (dark) Color.White.copy(alpha = 0.35f) else Color(0x99285ABC)
            for (row in 0..1) {
                val top = size.height * (0.218f + 0.306f * row)
                drawRoundRect(panelColor, Offset(size.width * 0.2f, top),
                    Size(size.width * 0.6f, size.height * 0.26f), CornerRadius(size.height * 0.065f))
                drawRoundRect(lineColor, Offset(size.width * 0.265f, top + size.height * 0.077f),
                    Size(size.width * 0.473f, size.height * 0.035f), CornerRadius(size.height * 0.018f))
                drawRoundRect(lineColor, Offset(size.width * 0.265f, top + size.height * 0.147f),
                    Size(size.width * 0.321f, size.height * 0.035f), CornerRadius(size.height * 0.018f))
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
