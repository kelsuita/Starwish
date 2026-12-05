package com.kelsuita.starswish

import androidx.compose.foundation.Image
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kelsuita.starswish.data.tr
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.glass.GlassCard
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * Port of the Miuix 0.9.5 demo's settings About page: an 88dp app icon on a 24dp squircle,
 * a 35sp bold app name and the centred version, all three fading out as the page scrolls, then
 * one glass card of link rows. The demo's OS3 background is drawn behind the page by SavingsApp
 * and the settings sheet is deliberately not ported; tapping the icon keeps the ten-tap
 * developer-mode entry.
 */
@Composable
internal fun AboutPage(
    versionName: String,
    scrollState: ScrollState,
    viewportHeight: Float,
    onHeaderHeightChange: (Int) -> Unit,
    onIconClick: () -> Unit,
) {
    val uriHandler = LocalUriHandler.current
    val density = LocalDensity.current
    val headerHeight = remember { mutableIntStateOf(0) }
    // The demo drives its header fade with the height of the logo spacer it puts above the
    // link card (the header plus the 126dp gap). Matching that distance keeps the fade pace
    // identical instead of burning through the header in the first 90dp of scroll.
    val fadeDistance = headerHeight.intValue + with(density) { 126.dp.roundToPx() }
    // The demo fades the version first, then the name, then the icon, each over 15% of the
    // spacer's height. Reading the scroll state inside graphicsLayer keeps this off the
    // recomposition path, so only the layer is invalidated while scrolling.
    fun fade(start: Float, end: Float): Float {
        if (fadeDistance <= 0) return 0f
        val progress = scrollState.value.toFloat() / fadeDistance
        return ((progress - start) / (end - start)).coerceIn(0f, 1f)
    }

    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Column(
            modifier = Modifier.fillMaxWidth()
                // The demo keeps the logo column out of the scrolling list so it dissolves in
                // place while the cards slide over it. This page scrolls as one column, so the
                // header cancels the scroll offset to stay visually pinned and fades instead.
                .graphicsLayer { translationY = scrollState.value.toFloat() }
                .onSizeChanged {
                    headerHeight.intValue = it.height
                    onHeaderHeightChange(it.height)
                }
                .padding(top = 40.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier.size(88.dp)
                    .graphicsLayer {
                        val progress = fade(0.35f, 0.50f)
                        clip = true
                        shape = RoundedCornerShape(24.dp)
                        alpha = 1f - progress
                        scaleX = 1f - progress * 0.05f
                        scaleY = 1f - progress * 0.05f
                    }
                    .clickable { if (fade(0.35f, 0.50f) < 1f) onIconClick() },
                contentAlignment = Alignment.Center,
            ) {
                Image(painterResource(R.drawable.ic_launcher_background), contentDescription = null,
                    modifier = Modifier.requiredSize(132.dp))
                Image(painterResource(R.drawable.ic_launcher_foreground), contentDescription = null,
                    modifier = Modifier.requiredSize(132.dp))
            }
            Text(
                text = tr("app.name_full"),
                modifier = Modifier.padding(top = 12.dp, bottom = 5.dp)
                    .graphicsLayer {
                        val progress = fade(0.20f, 0.35f)
                        alpha = 1f - progress
                        scaleX = 1f - progress * 0.05f
                        scaleY = 1f - progress * 0.05f
                    },
                color = MiuixTheme.colorScheme.onBackground,
                fontWeight = FontWeight.Bold,
                fontSize = 35.sp,
            )
            Text(
                text = versionName,
                modifier = Modifier.fillMaxWidth()
                    .graphicsLayer {
                        val progress = fade(0.05f, 0.20f)
                        alpha = 1f - progress
                        scaleX = 1f - progress * 0.05f
                        scaleY = 1f - progress * 0.05f
                    },
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                fontSize = 14.sp,
                textAlign = TextAlign.Center,
            )
        }
        // The demo opens a 126dp gap below the header so the link card scrolls up under the
        // fading logo instead of sitting immediately beneath it.
        Spacer(Modifier.height(126.dp))
        GlassCard(Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
            ArrowPreference(
                title = tr("about.github_link"),
                endActions = { EndLabel("GitHub") },
                onClick = { uriHandler.openUri("https://github.com/kelsuita/Starwish") },
            )
            ArrowPreference(
                title = tr("about.donate"),
                endActions = { EndLabel("Afdian") },
                onClick = { uriHandler.openUri("https://afdian.com/a/kelsuita") },
            )
        }
        Spacer(Modifier.height(12.dp))
        // The demo puts a full-viewport spacer after the card so the page always has a
        // screenful of scroll travel and the header animation can actually play.
        Spacer(Modifier.height(with(density) { viewportHeight.toDp() }))
    }
}

@Composable
private fun EndLabel(text: String) {
    Text(
        text = text,
        color = MiuixTheme.colorScheme.onSurfaceVariantActions,
        fontSize = MiuixTheme.textStyles.body2.fontSize,
    )
}
