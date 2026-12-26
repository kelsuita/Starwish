package com.kelsuita.starswish

import androidx.compose.foundation.Image
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kelsuita.starswish.data.AppLanguage
import com.kelsuita.starswish.data.AppUpdates
import com.kelsuita.starswish.data.Languages
import com.kelsuita.starswish.data.tr
import com.kelsuita.starswish.ui.IconTile
import com.kelsuita.starswish.ui.LocalModalBackdrop
import com.kelsuita.starswish.ui.StatusPill
import com.kelsuita.starswish.ui.preferenceFlashTarget
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.CircularProgressIndicator
import top.yukonga.miuix.kmp.basic.InfiniteProgressIndicator
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.blur.BlendColorEntry
import top.yukonga.miuix.kmp.blur.BlurBlendMode
import top.yukonga.miuix.kmp.blur.BlurDefaults
import top.yukonga.miuix.kmp.blur.textureBlur
import top.yukonga.miuix.kmp.glass.GlassCard
import top.yukonga.miuix.kmp.glass.GlassCardDefaults
import top.yukonga.miuix.kmp.glass.GlassDropdownPreference
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.PressFeedbackType

/**
 * Port of the Miuix 0.9.5 demo's settings About page: an 88dp app icon on a 24dp squircle,
 * a 35sp bold app name and the centred version, all three fading out as the page scrolls, then
 * a glass card of link rows followed by an acknowledgements card naming the libraries this app is
 * built on. The demo's OS3 background is drawn behind the page by SavingsApp
 * and the settings sheet is deliberately not ported; tapping the icon keeps the ten-tap
 * developer-mode entry.
 *
 * @param titleBackdrop the background layer the demo's headline samples for its chromatic blur,
 *   or null when blur is off and the headline stays plain.
 */
@Composable
internal fun AboutPage(
    versionName: String,
    updateState: AppUpdates.State,
    updateDownload: AppUpdates.Download,
    onCheckUpdate: () -> Unit,
    scrollState: ScrollState,
    viewportHeight: Float,
    titleBackdrop: Backdrop?,
    onHeaderHeightChange: (Int) -> Unit,
    onIconClick: () -> Unit,
    onLanguageChange: (Int) -> Unit,
    onOpenContributors: () -> Unit,
    onOpenCredits: () -> Unit,
) {
    val modalBackdrop = LocalModalBackdrop.current
    val uriHandler = LocalUriHandler.current
    val density = LocalDensity.current
    val scheme = MiuixTheme.colorScheme
    val headerHeight = remember { mutableIntStateOf(0) }
    val cardHeight = remember { mutableIntStateOf(0) }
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

    val isDarkScheme = scheme.background.luminance() < 0.5f
    // The demo paints its headline with the background it sits on, so the OS3 colours show
    // through the glyphs. It blends the blurred backdrop with these stages into a chromatic
    // title; the light set warms the glyphs, the dark set lifts them out of the dark gradient.
    val titleBlend = remember(isDarkScheme) {
        if (isDarkScheme) {
            listOf(
                BlendColorEntry(Color(0xe6a1a1a1), BlurBlendMode.ColorDodge),
                BlendColorEntry(Color(0x4de6e6e6), BlurBlendMode.LinearLight),
                BlendColorEntry(Color(0xff1af500), BlurBlendMode.Lab),
            )
        } else {
            listOf(
                BlendColorEntry(Color(0xcc4a4a4a), BlurBlendMode.ColorBurn),
                BlendColorEntry(Color(0xff4f4f4f), BlurBlendMode.LinearLight),
                BlendColorEntry(Color(0xff1af200), BlurBlendMode.Lab),
            )
        }
    }
    val titleColors = BlurDefaults.blurColors(blendColors = titleBlend)
    // GlassCard's default fill thickens on dynamic-colour themes (62% instead of the demo's 55%)
    // and lerps a secondaryContainer tint into it, which over this gradient reads almost opaque.
    // Use the demo's plain surfaceContainer fill but thinner: the demo sits on a pale pink
    // background, while this gradient is far more saturated, so 55% desaturates it to flat grey.
    // 42% keeps the gradient's colour readable through the card the way the demo's does.
    val glassFill = if (isDarkScheme) {
        scheme.onSurfaceContainer.copy(alpha = 0x14 / 255f)
    } else {
        scheme.surfaceContainer.copy(alpha = 0x6B / 255f)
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
                    }
                    .then(
                        if (titleBackdrop != null) {
                            Modifier.textureBlur(
                                backdrop = titleBackdrop,
                                shape = RoundedCornerShape(16.dp),
                                blurRadius = 100f,
                                colors = titleColors,
                                contentBlendMode = BlendMode.DstIn,
                            )
                        } else {
                            Modifier
                        },
                    ),
                color = scheme.onBackground,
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
                color = scheme.onSurfaceVariantSummary,
                fontSize = 14.sp,
                textAlign = TextAlign.Center,
            )
        }
        // The demo opens a 126dp gap below the header so the link card scrolls up under the
        // fading logo instead of sitting immediately beneath it.
        Spacer(Modifier.height(126.dp))
        Box(Modifier.onSizeChanged { cardHeight.intValue = it.height }) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                // The whole card is the button, with the demo's Sink press animation and its
                // press highlight; the row inside only draws.
                GlassCard(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                    colors = GlassCardDefaults.colors(color = glassFill),
                    pressFeedbackType = PressFeedbackType.Sink,
                    showIndication = true,
                    onClick = onCheckUpdate,
                ) {
                    Box(Modifier.fillMaxWidth().preferenceFlashTarget(tr("about.check_update"))) {
                        UpdateCheckCardRow(
                            state = updateState,
                            download = updateDownload,
                        )
                    }
                }
                GlassCard(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                    colors = GlassCardDefaults.colors(color = glassFill),
                ) {
                    Box(Modifier.fillMaxWidth().preferenceFlashTarget(tr("settings.language"))) {
                        GlassDropdownPreference(
                            backdrop = modalBackdrop,
                            title = tr("settings.language"),
                            summary = if (Languages.choice == AppLanguage.FollowSystem) {
                                tr("settings.follow_system_language", Languages.current.nativeName)
                            } else {
                                tr("settings.choose_language")
                            },
                            items = AppLanguage.selectable.map {
                                if (it == AppLanguage.FollowSystem) tr("settings.follow_system") else it.nativeName
                            },
                            selectedIndex = AppLanguage.selectable.indexOf(Languages.choice).coerceAtLeast(0),
                            onSelectedIndexChange = { index ->
                                AppLanguage.selectable.getOrNull(index)?.let { onLanguageChange(it.ordinal) }
                            },
                        )
                    }
                }
                GlassCard(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                    colors = GlassCardDefaults.colors(color = glassFill),
                ) {
                    ArrowPreference(
                        title = "Kelsuita",
                        summary = "@kelsuita",
                        startAction = {
                            Image(
                                painter = painterResource(R.drawable.avatar_kelsuita),
                                contentDescription = "Kelsuita",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(60.dp)
                                    .clip(CircleShape),
                            )
                        },
                        onClick = { uriHandler.openUri("https://github.com/kelsuita") },
                    )
                    ArrowPreference(
                        title = tr("about.contributors"),
                        modifier = Modifier.preferenceFlashTarget(tr("about.contributors")),
                        onClick = onOpenContributors,
                    )
                }
                GlassCard(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                    colors = GlassCardDefaults.colors(color = glassFill),
                ) {
                    ArrowPreference(
                        title = tr("about.github_link"),
                        modifier = Modifier.preferenceFlashTarget(tr("about.github_link")),
                        endActions = { EndLabel("GitHub") },
                        onClick = { uriHandler.openUri("https://github.com/kelsuita/Starwish") },
                    )
                    ArrowPreference(
                        title = tr("about.gitee_link"),
                        modifier = Modifier.preferenceFlashTarget(tr("about.gitee_link")),
                        endActions = { EndLabel("Gitee") },
                        onClick = { uriHandler.openUri("https://gitee.com/kelsuita/Starwish") },
                    )
                    ArrowPreference(
                        title = tr("about.donate"),
                        modifier = Modifier.preferenceFlashTarget(tr("about.donate")),
                        endActions = { EndLabel("Afdian") },
                        onClick = { uriHandler.openUri("https://afdian.com/a/kelsuita") },
                    )
                }
                // The acknowledgements have their own secondary page; this row only opens it so
                // the About page stays short and the long credit list scrolls on its own.
                GlassCard(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                    colors = GlassCardDefaults.colors(color = glassFill),
                ) {
                    ArrowPreference(
                        title = tr("about.credits"),
                        summary = tr("about.credits_summary"),
                        onClick = onOpenCredits,
                    )
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        // The demo's last item is a full viewport tall, so once the background has faded there is
        // still most of a screen of travel left. That travel is what slides the card under the
        // opaque origin bar; without it the card simply stops flush beneath the bar and there is
        // nothing behind the bar to see, which on a tall portrait window made the bar look like it
        // never appeared. Keep the demo's full-viewport tail rather than stopping the card early.
        // The 48dp covers the four 12dp gaps the page's spacedBy Column puts around these last
        // elements on top of the card's own trailing spacer.
        val tailPx = with(density) { 48.dp.toPx() }
        val travelPx = (viewportHeight - cardHeight.intValue - tailPx)
            .toInt().coerceAtLeast(0)
        Spacer(Modifier.height(with(density) { travelPx.toDp() }))
    }
}

@Composable
private fun UpdateCheckCardRow(
    state: AppUpdates.State,
    download: AppUpdates.Download,
) {
    val summary = when {
        download is AppUpdates.Download.Running ->
            tr("about.update_downloading_summary", (download.progress * 100).toInt())
        download is AppUpdates.Download.Done -> tr("about.update_downloaded_summary")
        download is AppUpdates.Download.Failed -> tr("about.update_download_failed_summary")
        else -> when (state) {
            AppUpdates.State.Idle -> tr("about.update_idle")
            AppUpdates.State.Checking -> tr("about.update_checking")
            is AppUpdates.State.UpToDate -> tr("about.update_latest")
            is AppUpdates.State.Available -> tr("about.update_available_summary", state.release.versionName)
            AppUpdates.State.Failed -> tr("about.update_failed_summary")
        }
    }
    val startTile: @Composable () -> Unit = {
        Box(Modifier.padding(end = 4.dp)) {
            IconTile("update")
        }
    }
    if (download is AppUpdates.Download.Running) {
        // The demo's determinate circular indicator, in its own default colours.
        BasicComponent(
            title = tr("about.check_update"),
            summary = summary,
            startAction = startTile,
            endActions = {
                CircularProgressIndicator(progress = download.progress)
            },
        )
    } else if (state is AppUpdates.State.Checking) {
        // The demo's own indeterminate indicator, left in its default colour.
        BasicComponent(
            title = tr("about.check_update"),
            summary = summary,
            startAction = startTile,
            endActions = {
                InfiniteProgressIndicator()
            },
        )
    } else if (state is AppUpdates.State.Available && download is AppUpdates.Download.Idle) {
        ArrowPreference(
            title = tr("about.check_update"),
            summary = summary,
            startAction = startTile,
            endActions = {
                StatusPill(state.release.tagName)
            },
        )
    } else {
        ArrowPreference(
            title = tr("about.check_update"),
            summary = summary,
            startAction = startTile,
        )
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
