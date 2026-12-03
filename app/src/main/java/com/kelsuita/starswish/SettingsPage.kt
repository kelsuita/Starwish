package com.kelsuita.starswish

import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.CapturedAnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableIntState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.kelsuita.starswish.data.AppLanguage
import com.kelsuita.starswish.data.Appearance
import com.kelsuita.starswish.data.Languages
import com.kelsuita.starswish.data.SavingGoal
import com.kelsuita.starswish.data.tr
import com.kelsuita.starswish.ui.LocalModalBackdrop
import com.kelsuita.starswish.ui.SectionTitlePadding
import com.kelsuita.starswish.ui.ThemeModePicker
import com.kelsuita.starswish.ui.iconClose
import com.kelsuita.starswish.ui.iconOk
import kotlin.math.roundToInt
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Slider
import top.yukonga.miuix.kmp.basic.SliderDefaults
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.glass.GlassBottomSheet
import top.yukonga.miuix.kmp.glass.GlassCard
import top.yukonga.miuix.kmp.glass.GlassDropdownPreference
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.ThemePaletteStyle
import top.yukonga.miuix.kmp.utils.PressFeedbackType

@Composable
internal fun SettingsPage(
    quoteShown: Boolean,
    quoteEnabled: Boolean,
    hitokoto: String?,
    quoteLoading: Boolean,
    quoteError: Boolean,
    developerMode: Boolean,
    onRefreshQuote: () -> Unit,
    onLanguageChange: (Int) -> Unit,
    onQuoteEnabledChange: (Boolean) -> Unit,
    onOpenTheme: () -> Unit,
    onOpenBackup: () -> Unit,
    onOpenAbout: () -> Unit,
    onOpenDeveloperOptions: () -> Unit,
) {
    val modalBackdrop = LocalModalBackdrop.current
    if (quoteShown) {
        // Tapping refreshes the quote, so the card carries Miuix's own press
        // feedback (Card defaults to none) and says what it is doing: the
        // sentence being read stays put while the new one loads, and a failed
        // refresh is reported instead of looking like the tap did nothing.
        Card(
            Modifier.fillMaxWidth(),
            cornerRadius = 20.dp,
            insideMargin = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            pressFeedbackType = PressFeedbackType.Sink,
            showIndication = true,
            onClick = if (quoteLoading) null else onRefreshQuote,
        ) {
            Text(
                text = hitokoto ?: tr("settings.quote_loading"),
                modifier = Modifier.fillMaxWidth(),
                style = MiuixTheme.textStyles.body2,
                color = MiuixTheme.colorScheme.onSurfaceContainer,
            )
            if (quoteLoading || quoteError) {
                Text(
                    text = if (quoteLoading) tr("settings.quote_refreshing")
                        else tr("settings.quote_failed"),
                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                    style = MiuixTheme.textStyles.footnote2,
                    color = if (quoteLoading) MiuixTheme.colorScheme.onSurfaceVariantSummary
                        else MiuixTheme.colorScheme.error,
                )
            }
        }
    }
    SmallTitle(text = tr("settings.language"), insideMargin = SectionTitlePadding)
    Card(Modifier.fillMaxWidth(), cornerRadius = 20.dp) {
        GlassDropdownPreference(backdrop = modalBackdrop, title = tr("settings.language"),
            summary = if (Languages.choice == AppLanguage.FollowSystem)
                tr("settings.follow_system_language", Languages.current.nativeName)
            else tr("settings.choose_language"),
            items = AppLanguage.entries.map {
                if (it == AppLanguage.FollowSystem) tr("settings.follow_system") else it.nativeName
            },
            selectedIndex = Languages.choice.ordinal,
            onSelectedIndexChange = onLanguageChange)
    }
    SmallTitle(text = tr("settings.appearance"), insideMargin = SectionTitlePadding)
    Card(Modifier.fillMaxWidth(), cornerRadius = 20.dp) {
        ArrowPreference(title = tr("theme.title"), summary = tr("settings.theme_summary"), onClick = onOpenTheme)
        if (Languages.current.isChinese) {
            SwitchPreference(title = tr("settings.quote_enable"), summary = tr("settings.quote_summary"),
                checked = quoteEnabled,
                onCheckedChange = onQuoteEnabledChange)
        }
    }
    SmallTitle(text = tr("settings.backup"), insideMargin = SectionTitlePadding)
    Card(Modifier.fillMaxWidth(), cornerRadius = 20.dp) {
        ArrowPreference(title = tr("settings.import_export"), summary = tr("settings.import_export_summary"), onClick = onOpenBackup)
    }
    SmallTitle(text = tr("settings.app"), insideMargin = SectionTitlePadding)
    Card(Modifier.fillMaxWidth(), cornerRadius = 20.dp) {
        ArrowPreference(title = tr("about.title"), summary = tr("about.help_and_privacy"), onClick = onOpenAbout)
        if (developerMode) {
            ArrowPreference(title = tr("settings.developer_options"),
                summary = tr("settings.developer_options_summary"), onClick = onOpenDeveloperOptions)
        }
    }
}

@Composable
internal fun ColumnScope.ThemeSettingsPage(
    appearance: Appearance,
    goals: List<SavingGoal>,
    wideLayout: Boolean,
    dark: Boolean,
    monetAvailable: Boolean,
    bannerDecimalsVisible: Boolean,
    draft: MutableIntState,
    onUpdateAppearance: (Appearance.() -> Appearance) -> Unit,
    onOpenBannerDecimals: () -> Unit,
    onDismissBannerDecimals: () -> Unit,
    onConfirmBannerDecimals: (Int) -> Unit,
) {
    val modalBackdrop = LocalModalBackdrop.current
    val hapticFeedback = LocalHapticFeedback.current
    ThemeModePicker(
        wide = wideLayout,
        dark = dark,
        followSystem = appearance.themeMode == 0,
        onSelectMode = { value -> onUpdateAppearance { copy(themeMode = value) } },
    )
    SmallTitle(text = tr("settings.theme"), insideMargin = SectionTitlePadding)
    Card(Modifier.fillMaxWidth(), cornerRadius = 20.dp) {
        SwitchPreference(title = tr("theme.pure_black"), summary = tr("theme.pure_black_summary"),
            checked = appearance.pureBlackBackground,
            onCheckedChange = { value -> onUpdateAppearance { copy(pureBlackBackground = value) } })
        SwitchPreference(title = tr("theme.blur"), summary = if (Build.VERSION.SDK_INT >= 33) tr("settings.blur_summary") else tr("theme.needs_android13"),
            enabled = Build.VERSION.SDK_INT >= 33,
            checked = appearance.blurEnabled,
            onCheckedChange = { value -> onUpdateAppearance { copy(blurEnabled = value) } })
        GlassDropdownPreference(backdrop = modalBackdrop, title = tr("theme.accent"), summary = tr("theme.choose_accent"),
            items = listOf(tr("theme.palette_default"), tr("theme.monet"), tr("theme.color_blue"), tr("theme.color_green"), tr("theme.color_orange"), tr("theme.color_purple")),
            selectedIndex = appearance.accentIndex,
            onSelectedIndexChange = { value -> onUpdateAppearance { copy(accentIndex = value) } })
        AnimatedVisibility(
            visible = appearance.accentIndex != 0,
            enter = expandVertically(expandFrom = Alignment.Top) + fadeIn(),
            exit = shrinkVertically(shrinkTowards = Alignment.Top) + fadeOut(),
        ) {
            Column {
                GlassDropdownPreference(backdrop = modalBackdrop, title = tr("theme.palette_style"), summary = tr("theme.monet_summary"),
                    enabled = appearance.accentIndex >= 2 || (appearance.accentIndex == 1 && monetAvailable),
                    items = ThemePaletteStyle.entries.map { it.name }, selectedIndex = appearance.paletteStyle,
                    onSelectedIndexChange = { value -> onUpdateAppearance { copy(paletteStyle = value) } })
                GlassDropdownPreference(backdrop = modalBackdrop, title = tr("theme.color_spec"), summary = tr("theme.material3_palette"),
                    enabled = appearance.accentIndex >= 2 || (appearance.accentIndex == 1 && monetAvailable),
                    items = listOf("2021", "2025"), selectedIndex = appearance.colorSpec,
                    onSelectedIndexChange = { value -> onUpdateAppearance { copy(colorSpec = value) } })
            }
        }
        SwitchPreference(title = tr("settings.floating_bar_enabled"), summary = tr("settings.floating_bar_summary"),
            checked = appearance.floatingNavBar,
            onCheckedChange = { value -> onUpdateAppearance { copy(floatingNavBar = value) } })
        AnimatedVisibility(visible = appearance.floatingNavBar) {
            Column {
                GlassDropdownPreference(backdrop = modalBackdrop, title = tr("settings.floating_bar_style"),
                    items = listOf(tr("theme.nav_style_miuix"), tr("theme.nav_style_glass"), tr("theme.nav_style_ios")),
                    selectedIndex = appearance.floatingNavBarStyle,
                    onSelectedIndexChange = { value -> onUpdateAppearance { copy(floatingNavBarStyle = value) } })
            }
        }
    }
    SmallTitle(text = tr("nav.home"), insideMargin = SectionTitlePadding)
    Card(Modifier.fillMaxWidth(), cornerRadius = 20.dp) {
        GlassDropdownPreference(backdrop = modalBackdrop, title = tr("home.banner"), items = listOf(tr("theme.light"), tr("theme.dark")),
            selectedIndex = appearance.bannerStyle,
            onSelectedIndexChange = { value -> onUpdateAppearance { copy(bannerStyle = value) } })
        ArrowPreference(title = tr("settings.banner_decimals"),
            summary = tr("settings.banner_decimals_summary", appearance.bannerDecimals),
            onClick = onOpenBannerDecimals)
        // Keep the entry visible while the aggregate is on even if every wish was
        // deleted; otherwise the user would have no way back to 自动选择.
        if (goals.any { !it.archived } || appearance.bannerAllGoals) GlassDropdownPreference(backdrop = modalBackdrop, title = tr("home.banner_goal"),
            items = listOf(tr("theme.auto"), tr("theme.all_goals")) + goals.filter { !it.archived }.map { it.title },
            selectedIndex = when {
                appearance.bannerAllGoals -> 1
                else -> goals.filter { !it.archived }.indexOfFirst { it.id == appearance.featuredGoalId }
                    .let { if (it < 0) 0 else it + 2 }
            },
            onSelectedIndexChange = { value ->
                onUpdateAppearance {
                    copy(
                        bannerAllGoals = value == 1,
                        featuredGoalId = if (value >= 2) goals[value - 2].id else "",
                    )
                }
            })
        SwitchPreference(title = tr("settings.collapse_card_actions"), summary = tr("settings.collapse_card_actions_summary"),
            checked = appearance.collapseCardActions,
            onCheckedChange = { value -> onUpdateAppearance { copy(collapseCardActions = value) } })
        SwitchPreference(title = tr("settings.predictive_back"), summary = tr("settings.predictive_back_summary"),
            checked = appearance.predictiveBackEnabled,
            onCheckedChange = { value -> onUpdateAppearance { copy(predictiveBackEnabled = value) } })
        CapturedAnimatedVisibility(
            visible = appearance.predictiveBackEnabled && Build.VERSION.SDK_INT >= 34,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically(),
        ) {
            SwitchPreference(title = tr("settings.predictive_back_fix"), summary = tr("settings.predictive_back_fix_summary"),
                checked = appearance.predictiveBackFix,
                onCheckedChange = { value -> onUpdateAppearance { copy(predictiveBackFix = value) } })
        }
    }
    GlassBottomSheet(
        backdrop = modalBackdrop,
        progressiveBlur = true,
        show = bannerDecimalsVisible,
        title = tr("settings.banner_decimals"),
        startAction = {
            GlassIconButton(onClick = onDismissBannerDecimals) {
                Icon(iconClose, contentDescription = tr("common.cancel"),
                    tint = MiuixTheme.colorScheme.onBackground)
            }
        },
        endAction = {
            GlassIconButton(onClick = { onConfirmBannerDecimals(draft.intValue) }) {
                Icon(iconOk, contentDescription = tr("common.confirm"),
                    tint = MiuixTheme.colorScheme.onBackground)
            }
        },
        onDismissRequest = onDismissBannerDecimals,
        insideMargin = DpSize(24.dp, 48.dp),
    ) { innerPadding ->
        Box(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(innerPadding)) {
            GlassCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically) {
                        Text(tr("settings.banner_decimals_hint"), modifier = Modifier.weight(1f),
                            style = MiuixTheme.textStyles.footnote1,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                        Text(tr("settings.banner_decimals_value", draft.intValue),
                            style = MiuixTheme.textStyles.title3, fontWeight = FontWeight.Bold)
                    }
                    Slider(
                        value = draft.intValue.toFloat(),
                        onValueChange = { raw ->
                            val next = raw.roundToInt().coerceIn(0, 5)
                            if (next != draft.intValue) {
                                hapticFeedback.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                draft.intValue = next
                            }
                        },
                        modifier = Modifier.pointerInput(Unit) {
                            val sliderSize = size
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                                waitForUpOrCancellation(pass = PointerEventPass.Initial) ?: return@awaitEachGesture
                                val thumbRadius = sliderSize.height / 2f
                                val available = (sliderSize.width - 2f * thumbRadius).coerceAtLeast(1f)
                                val fraction = ((down.position.x - thumbRadius) / available).coerceIn(0f, 1f)
                                val next = (fraction * 5f).roundToInt().coerceIn(0, 5)
                                if (next != draft.intValue) {
                                    hapticFeedback.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                    draft.intValue = next
                                }
                            }
                        },
                        valueRange = 0f..5f,
                        steps = 4,
                        showKeyPoints = true,
                        keyPoints = listOf(0f, 1f, 2f, 3f, 4f, 5f),
                        hapticEffect = SliderDefaults.SliderHapticEffect.None,
                    )
                }
            }
        }
    }
}

@Composable
internal fun DeveloperOptionsPage(
    developerMode: Boolean,
    webDavMode: Boolean,
    iosBarBlurEnabled: Boolean,
    iosBarBlurRadius: Int,
    onDeveloperModeChange: (Boolean) -> Unit,
    onWebDavModeChange: (Boolean) -> Unit,
    onIosBarBlurRadiusChange: (Int) -> Unit,
    onIosBarBlurRadiusChangeFinished: () -> Unit,
) {
    Card(Modifier.fillMaxWidth(), cornerRadius = 20.dp) {
        SwitchPreference(title = tr("settings.developer_options"),
            summary = tr("settings.developer_options_summary"),
            checked = developerMode,
            onCheckedChange = onDeveloperModeChange)
    }
    if (developerMode) {
        SmallTitle(text = tr("settings.developer_accounts"), insideMargin = SectionTitlePadding)
        Card(Modifier.fillMaxWidth(), cornerRadius = 20.dp) {
            SwitchPreference(title = tr("settings.webdav_balance"),
                summary = tr("settings.webdav_balance_summary"),
                checked = webDavMode,
                onCheckedChange = onWebDavModeChange)
        }
        SmallTitle(text = tr("settings.developer_interface"), insideMargin = SectionTitlePadding)
        IosBarBlurPreference(
            enabled = iosBarBlurEnabled,
            radius = iosBarBlurRadius,
            onRadiusChange = onIosBarBlurRadiusChange,
            onRadiusChangeFinished = onIosBarBlurRadiusChangeFinished,
        )
        SmallTitle(text = tr("settings.developer_more_info"), insideMargin = SectionTitlePadding)
        Card(Modifier.fillMaxWidth(), cornerRadius = 20.dp) {
            // Informational only: which branch and commit this copy was built from.
            BasicComponent(
                title = tr("settings.developer_branch"),
                endActions = {
                    Text(BuildConfig.BUILD_CHANNEL, style = MiuixTheme.textStyles.body2,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                },
            )
            BasicComponent(
                title = tr("settings.developer_commit"),
                endActions = {
                    Text(BuildConfig.BUILD_COMMIT, style = MiuixTheme.textStyles.body2,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                },
            )
        }
    }
}
