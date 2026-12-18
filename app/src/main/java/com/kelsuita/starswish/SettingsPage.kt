package com.kelsuita.starswish

import android.os.Build
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.CapturedAnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.kelsuita.starswish.data.AppLanguage
import com.kelsuita.starswish.data.Appearance
import com.kelsuita.starswish.data.withMonet
import com.kelsuita.starswish.data.HitokotoSentenceTypes
import com.kelsuita.starswish.data.KEY_COLOR_COUNT
import com.kelsuita.starswish.data.KEY_COLOR_LABELS
import com.kelsuita.starswish.data.Languages
import com.kelsuita.starswish.data.QuoteInteraction
import com.kelsuita.starswish.data.QuoteLanguage
import com.kelsuita.starswish.data.QuotePlacement
import com.kelsuita.starswish.data.QuoteSentenceTypes
import com.kelsuita.starswish.data.QuoteService
import com.kelsuita.starswish.data.QuoteServiceSelection
import com.kelsuita.starswish.data.QuoteStyle
import com.kelsuita.starswish.data.SavingGoal
import com.kelsuita.starswish.data.SentenceQuote
import com.kelsuita.starswish.data.tr
import com.kelsuita.starswish.ui.AboutEntryIcon
import com.kelsuita.starswish.ui.AppCardRadius
import com.kelsuita.starswish.ui.BackupSyncEntryIcon
import com.kelsuita.starswish.ui.CardSection
import com.kelsuita.starswish.ui.ChoiceDropdownPreference
import com.kelsuita.starswish.ui.DeveloperEntryIcon
import com.kelsuita.starswish.ui.DropdownChoice
import com.kelsuita.starswish.ui.FontPreference
import com.kelsuita.starswish.ui.FontPreviewCard
import com.kelsuita.starswish.ui.GlassMenuChoice
import com.kelsuita.starswish.ui.GroupedChoiceDropdownPreference
import com.kelsuita.starswish.ui.ImportExportEntryIcon
import com.kelsuita.starswish.ui.fontChoiceName
import com.kelsuita.starswish.ui.LocalModalBackdrop
import com.kelsuita.starswish.ui.NotificationsEntryIcon
import com.kelsuita.starswish.ui.QuoteEntryIcon
import com.kelsuita.starswish.ui.SecurityPrivacyEntryIcon
import com.kelsuita.starswish.ui.SettingsEntryRow
import com.kelsuita.starswish.ui.ThemeEntryIcon
import com.kelsuita.starswish.ui.ThemeModePicker
import com.kelsuita.starswish.ui.preferenceFlashTarget
import com.kelsuita.starswish.ui.iconClose
import com.kelsuita.starswish.ui.iconOk
import com.kyant.backdrop.backdrops.layerBackdrop as liquidLayerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop as rememberLiquidLayerBackdrop
import kotlin.math.abs
import kotlin.math.roundToInt
import java.util.Locale
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Slider
import top.yukonga.miuix.kmp.basic.SliderDefaults
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassBottomSheet
import top.yukonga.miuix.kmp.glass.GlassCard
import top.yukonga.miuix.kmp.glass.GlassDropdownPreference
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.ThemeColorSpec
import top.yukonga.miuix.kmp.theme.ThemePaletteStyle

private val Spec2025SupportedPaletteStyles = setOf(
    ThemePaletteStyle.TonalSpot,
    ThemePaletteStyle.Neutral,
    ThemePaletteStyle.Vibrant,
    ThemePaletteStyle.Expressive,
)

@Composable
internal fun SettingsPage(
    versionName: String,
    quoteEnabled: Boolean,
    quoteText: String?,
    quoteLoading: Boolean,
    quoteError: Boolean,
    quoteBold: Boolean,
    quoteStyle: QuoteStyle,
    quoteInteraction: QuoteInteraction,
    quotePlacement: QuotePlacement,
    quoteAuthor: String?,
    quoteSource: String?,
    quoteTranslation: String?,
    blurEnabled: Boolean,
    notificationsEnabled: Boolean,
    appLockEnabled: Boolean,
    appLockSummary: String?,
    onRefreshQuote: () -> Unit,
    onQuoteLongClick: ((SentenceQuote) -> Unit)?,
    developerMode: Boolean,
    selectedRoute: Int? = null,
    onOpenQuote: () -> Unit,
    onOpenTheme: () -> Unit,
    onOpenBackup: () -> Unit,
    onOpenBackupSync: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenAbout: () -> Unit,
    onOpenDeveloperOptions: () -> Unit,
    onOpenAppLock: () -> Unit,
) {
    Column(Modifier.fillMaxWidth()) {
        AnimatedVisibility(
            visible = quoteEnabled && quotePlacement.showOnSettingsTop,
            enter = fadeIn() + expandVertically(expandFrom = Alignment.Top),
            exit = fadeOut() + shrinkVertically(shrinkTowards = Alignment.Top),
        ) {
            Column(Modifier.fillMaxWidth()) {
                QuoteCard(
                    quote = quoteText,
                    loading = quoteLoading,
                    error = quoteError,
                    onRefresh = onRefreshQuote,
                    interactive = quoteInteraction.tapToRefresh,
                    bold = quoteBold,
                    style = quoteStyle,
                    author = quoteAuthor,
                    source = quoteSource,
                    translation = quoteTranslation,
                    blurEnabled = blurEnabled,
                    onLongClick = if (quoteText != null && !quoteLoading && !quoteError && onQuoteLongClick != null) {
                        { onQuoteLongClick(SentenceQuote(quoteText, quoteAuthor, quoteSource, quoteTranslation)) }
                    } else null,
                )
                Spacer(Modifier.height(12.dp))
            }
        }
        Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius) {
            SettingsEntryRow(
                title = tr("theme.title"),
                icon = { ThemeEntryIcon() },
                selected = selectedRoute == 4 || selectedRoute == 11 || selectedRoute == 12,
                onClick = onOpenTheme,
            )
            SettingsEntryRow(
                title = tr("settings.quote"),
                icon = { QuoteEntryIcon() },
                endText = if (quoteEnabled) tr("settings.quote_state_on") else tr("settings.quote_state_off"),
                selected = selectedRoute == 13 || selectedRoute == 15,
                onClick = onOpenQuote,
            )
        }
    }
    Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius) {
        SettingsEntryRow(
            title = tr("settings.import_export"),
            icon = { ImportExportEntryIcon() },
            selected = selectedRoute == 5,
            onClick = onOpenBackup,
        )
        SettingsEntryRow(
            title = tr("settings.backup_sync"),
            icon = { BackupSyncEntryIcon() },
            selected = selectedRoute == 22 || selectedRoute == 19 || selectedRoute == 23,
            onClick = onOpenBackupSync,
        )
    }
    Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius) {
        SettingsEntryRow(
            title = tr("notify.title"),
            icon = { NotificationsEntryIcon() },
            endText = if (notificationsEnabled) tr("settings.quote_state_on") else tr("settings.quote_state_off"),
            selected = selectedRoute == 17,
            onClick = onOpenNotifications,
        )
        SettingsEntryRow(
            title = tr("settings.security_privacy"),
            icon = { SecurityPrivacyEntryIcon() },
            summary = appLockSummary,
            endText = if (appLockEnabled) tr("settings.quote_state_on") else tr("settings.quote_state_off"),
            selected = selectedRoute == 21,
            onClick = onOpenAppLock,
        )
    }
    Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius) {
        SettingsEntryRow(
            title = tr("about.title"),
            icon = { AboutEntryIcon() },
            endText = versionName.takeIf { it.isNotBlank() },
            selected = selectedRoute == 16 || selectedRoute == 14,
            onClick = onOpenAbout,
        )
        AnimatedVisibility(
            visible = developerMode,
            enter = fadeIn() + expandVertically(expandFrom = Alignment.Top),
            exit = fadeOut() + shrinkVertically(shrinkTowards = Alignment.Top),
        ) {
            SettingsEntryRow(
                title = tr("settings.developer_options"),
                icon = { DeveloperEntryIcon() },
                selected = selectedRoute == 8,
                onClick = onOpenDeveloperOptions,
            )
        }
    }
}

@Composable
internal fun ColumnScope.QuoteSettingsPage(
    quoteEnabled: Boolean,
    quoteText: String?,
    quoteLoading: Boolean,
    quoteError: Boolean,
    quoteBold: Boolean,
    quoteStyle: QuoteStyle,
    quoteInteraction: QuoteInteraction,
    quotePlacement: QuotePlacement,
    quoteServices: QuoteServiceSelection,
    quoteLanguage: QuoteLanguage,
    quoteSentenceTypes: QuoteSentenceTypes,
    quoteAuthor: String?,
    quoteSource: String?,
    quoteTranslation: String?,
    blurEnabled: Boolean,
    onRefreshQuote: () -> Unit,
    onQuoteLongClick: ((SentenceQuote) -> Unit)?,
    favoriteCount: Int,
    onOpenFavorites: () -> Unit,
    onQuoteServicesChange: (QuoteServiceSelection) -> Unit,
    onQuoteLanguageChange: (QuoteLanguage) -> Unit,
    onQuoteSentenceTypesChange: (QuoteSentenceTypes) -> Unit,
    onQuoteEnabledChange: (Boolean) -> Unit,
    onQuoteBoldChange: (Boolean) -> Unit,
    onQuoteStyleChange: (QuoteStyle) -> Unit,
    onQuoteInteractionChange: (QuoteInteraction) -> Unit,
    onQuotePlacementChange: (QuotePlacement) -> Unit,
) {
    // A live specimen of the home quote card. When the switch is off it stays in place with a
    // placeholder in the same typography, but does not react to taps or fetch anything.
    val modalBackdrop = LocalModalBackdrop.current
    QuoteCard(
        quote = if (quoteEnabled) quoteText else tr("settings.quote_off_placeholder"),
        loading = quoteEnabled && quoteLoading,
        error = quoteEnabled && quoteError,
        onRefresh = onRefreshQuote,
        interactive = quoteEnabled && quoteInteraction.tapToRefresh,
        bold = quoteBold,
        style = quoteStyle,
        author = if (quoteEnabled) quoteAuthor else null,
        source = if (quoteEnabled) quoteSource else null,
        translation = if (quoteEnabled) quoteTranslation else null,
        blurEnabled = blurEnabled,
        onLongClick = if (quoteEnabled && quoteText != null && !quoteLoading && !quoteError && onQuoteLongClick != null) {
            { onQuoteLongClick(SentenceQuote(quoteText, quoteAuthor, quoteSource, quoteTranslation)) }
        } else null,
    )
    Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius) {
        SwitchPreference(
            title = tr("settings.quote_enable"),
            modifier = Modifier.preferenceFlashTarget(tr("settings.quote_enable")),
            summary = tr("settings.quote_summary"),
            checked = quoteEnabled,
            onCheckedChange = onQuoteEnabledChange,
        )
        ArrowPreference(
            title = tr("settings.favorite_quotes"),
            modifier = Modifier.preferenceFlashTarget(tr("settings.favorite_quotes")),
            summary = tr("settings.favorite_quotes_summary", favoriteCount),
            onClick = onOpenFavorites,
        )
    }
    AnimatedVisibility(
        visible = quoteEnabled,
        enter = fadeIn() + expandVertically(expandFrom = Alignment.Top),
        exit = fadeOut() + shrinkVertically(shrinkTowards = Alignment.Top),
    ) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius) {
                val services = quoteServices.normalized()
                GroupedChoiceDropdownPreference(
                    title = tr("settings.quote_service"),
                    modifier = Modifier.preferenceFlashTarget(tr("settings.quote_service")),
                    valueText = if (services.all) {
                        tr("settings.quote_services_all")
                    } else {
                        tr("settings.quote_services_selected", services.selected.size)
                    },
                    summary = tr("settings.quote_services_summary"),
                    groups = listOf(
                        listOf(
                            GlassMenuChoice(
                                text = tr("settings.quote_services_all"),
                                selected = services.all,
                                onClick = { onQuoteServicesChange(services.toggledAll()) },
                            ),
                        ),
                        QuoteService.entries.map { service ->
                            GlassMenuChoice(
                                text = quoteServiceName(service),
                                summary = quoteServiceLanguages(service),
                                selected = services.isSelected(service),
                                onClick = { onQuoteServicesChange(services.toggled(service)) },
                            )
                        },
                    ),
                    backdrop = modalBackdrop,
                )
                val showHitokotoTypes =
                    services.all || services.isSelected(QuoteService.HITOKOTO)
                val showQuoteLanguage =
                    services.all || services.isSelected(QuoteService.BEHIND_THE_QUOTES)
                AnimatedVisibility(
                    visible = showHitokotoTypes,
                    enter = fadeIn() + expandVertically(expandFrom = Alignment.Top),
                    exit = fadeOut() + shrinkVertically(shrinkTowards = Alignment.Top),
                ) {
                    val sentenceTypes = quoteSentenceTypes.normalized()
                    GroupedChoiceDropdownPreference(
                        title = tr("settings.quote_types"),
                        modifier = Modifier.preferenceFlashTarget(tr("settings.quote_types")),
                        valueText = if (sentenceTypes.all) {
                            tr("settings.quote_types_all")
                        } else {
                            tr("settings.quote_types_selected", sentenceTypes.selected.size)
                        },
                        groups = listOf(
                            listOf(
                                GlassMenuChoice(
                                    text = tr("settings.quote_types_all"),
                                    selected = sentenceTypes.all,
                                    onClick = { onQuoteSentenceTypesChange(sentenceTypes.toggledAll()) },
                                ),
                            ),
                            HitokotoSentenceTypes.map { type ->
                                GlassMenuChoice(
                                    text = tr(type.labelKey),
                                    selected = sentenceTypes.isSelected(type.code),
                                    onClick = { onQuoteSentenceTypesChange(sentenceTypes.toggled(type.code)) },
                                )
                            },
                        ),
                        backdrop = modalBackdrop,
                    )
                }
                AnimatedVisibility(
                    visible = showQuoteLanguage,
                    enter = fadeIn() + expandVertically(expandFrom = Alignment.Top),
                    exit = fadeOut() + shrinkVertically(shrinkTowards = Alignment.Top),
                ) {
                    ChoiceDropdownPreference(
                        title = tr("settings.quote_language"),
                        modifier = Modifier.preferenceFlashTarget(tr("settings.quote_language")),
                        choices = QuoteLanguage.entries.map { language ->
                            DropdownChoice(language.nativeName)
                        },
                        selectedIndex = QuoteLanguage.entries.indexOf(quoteLanguage),
                        onSelectedIndexChange = { index ->
                            onQuoteLanguageChange(QuoteLanguage.entries[index])
                        },
                        backdrop = modalBackdrop,
                    )
                }
            }
            CardSection(title = tr("settings.quote_style")) {
                Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius) {
                    QuoteStyleSliderPreference(
                        title = tr("settings.quote_style_font_size"),
                        summary = tr("settings.quote_style_font_size_summary"),
                        valueText = tr("settings.quote_style_font_size_value", quoteStyle.fontSizeSp.roundToInt()),
                        value = quoteStyle.fontSizeSp,
                        valueRange = QuoteStyle.MIN_FONT_SIZE_SP..QuoteStyle.MAX_FONT_SIZE_SP,
                        steps = (QuoteStyle.MAX_FONT_SIZE_SP - QuoteStyle.MIN_FONT_SIZE_SP).toInt() - 1,
                        defaultValue = QuoteStyle.DEFAULT_FONT_SIZE_SP,
                        rangeHint = tr("settings.quote_style_range_hint",
                            quoteSp(QuoteStyle.DEFAULT_FONT_SIZE_SP),
                            quoteSp(QuoteStyle.MIN_FONT_SIZE_SP),
                            quoteSp(QuoteStyle.MAX_FONT_SIZE_SP)),
                        decimals = 0,
                        allowNegative = false,
                        onValueChange = { value ->
                            onQuoteStyleChange(quoteStyle.copy(fontSizeSp = value.roundToInt().toFloat()))
                        },
                    )
                    SwitchPreference(
                        title = tr("settings.quote_style_bold"),
                        modifier = Modifier.preferenceFlashTarget(tr("settings.quote_style_bold")),
                        summary = tr("settings.quote_style_bold_summary"),
                        checked = quoteBold,
                        onCheckedChange = onQuoteBoldChange,
                    )
                    QuoteStyleSliderPreference(
                        title = tr("settings.quote_style_letter_spacing"),
                        summary = tr("settings.quote_style_letter_spacing_summary"),
                        valueText = tr("settings.quote_style_letter_spacing_value",
                            quoteDecimal(quoteStyle.letterSpacingSp)),
                        value = quoteStyle.letterSpacingSp,
                        valueRange = QuoteStyle.MIN_LETTER_SPACING_SP..QuoteStyle.MAX_LETTER_SPACING_SP,
                        steps = ((QuoteStyle.MAX_LETTER_SPACING_SP - QuoteStyle.MIN_LETTER_SPACING_SP) * 10f).roundToInt() - 1,
                        defaultValue = QuoteStyle.DEFAULT_LETTER_SPACING_SP,
                        rangeHint = tr("settings.quote_style_range_hint",
                            quoteSp(QuoteStyle.DEFAULT_LETTER_SPACING_SP),
                            quoteSp(QuoteStyle.MIN_LETTER_SPACING_SP),
                            quoteSp(QuoteStyle.MAX_LETTER_SPACING_SP)),
                        decimals = 1,
                        allowNegative = true,
                        onValueChange = { value ->
                            val spacing = (value * 10f).roundToInt() / 10f
                            onQuoteStyleChange(quoteStyle.copy(letterSpacingSp = spacing))
                        },
                    )
                    QuoteStyleSliderPreference(
                        title = tr("settings.quote_style_line_height"),
                        summary = tr("settings.quote_style_line_height_summary"),
                        valueText = tr("settings.quote_style_line_height_value",
                            quoteDecimal(quoteStyle.lineHeightScale)),
                        value = quoteStyle.lineHeightScale,
                        valueRange = QuoteStyle.MIN_LINE_HEIGHT_SCALE..QuoteStyle.MAX_LINE_HEIGHT_SCALE,
                        steps = ((QuoteStyle.MAX_LINE_HEIGHT_SCALE - QuoteStyle.MIN_LINE_HEIGHT_SCALE) * 10f).roundToInt() - 1,
                        defaultValue = QuoteStyle.DEFAULT_LINE_HEIGHT_SCALE,
                        rangeHint = tr("settings.quote_style_range_hint",
                            quoteScale(QuoteStyle.DEFAULT_LINE_HEIGHT_SCALE),
                            quoteScale(QuoteStyle.MIN_LINE_HEIGHT_SCALE),
                            quoteScale(QuoteStyle.MAX_LINE_HEIGHT_SCALE)),
                        decimals = 1,
                        allowNegative = false,
                        onValueChange = { value ->
                            val scale = (value * 10f).roundToInt() / 10f
                            onQuoteStyleChange(quoteStyle.copy(lineHeightScale = scale))
                        },
                    )
                    SwitchPreference(
                        title = tr("settings.quote_style_indent"),
                        modifier = Modifier.preferenceFlashTarget(tr("settings.quote_style_indent")),
                        summary = tr("settings.quote_style_indent_summary"),
                        checked = quoteStyle.indentFirstLine,
                        onCheckedChange = { onQuoteStyleChange(quoteStyle.copy(indentFirstLine = it)) },
                    )
                }
            }
            CardSection(title = tr("settings.quote_signature")) {
                Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius) {
                    val signatureParts = buildList {
                        if (quoteStyle.showAuthor) add(tr("settings.quote_signature_author"))
                        if (quoteStyle.showSource) add(tr("settings.quote_signature_source"))
                    }
                    val allSignature = quoteStyle.allAttribution
                    GroupedChoiceDropdownPreference(
                        title = tr("settings.quote_signature_content"),
                        modifier = Modifier.preferenceFlashTarget(tr("settings.quote_signature_content")),
                        summary = tr("settings.quote_signature_content_summary"),
                        valueText = when {
                            allSignature -> tr("settings.quote_signature_all")
                            signatureParts.isEmpty() -> tr("settings.quote_signature_none")
                            else -> signatureParts.joinToString(" · ")
                        },
                        groups = listOf(
                            listOf(
                                GlassMenuChoice(
                                    text = tr("settings.quote_signature_all"),
                                    selected = allSignature,
                                    onClick = { onQuoteStyleChange(quoteStyle.toggledAllAttribution()) },
                                ),
                            ),
                            listOf(
                                GlassMenuChoice(
                                    text = tr("settings.quote_signature_author"),
                                    selected = quoteStyle.showAuthor,
                                    onClick = { onQuoteStyleChange(quoteStyle.toggledAttributionAuthor()) },
                                ),
                                GlassMenuChoice(
                                    text = tr("settings.quote_signature_source"),
                                    selected = quoteStyle.showSource,
                                    onClick = { onQuoteStyleChange(quoteStyle.toggledAttributionSource()) },
                                ),
                            ),
                        ),
                        backdrop = modalBackdrop,
                    )
                    QuoteStyleSliderPreference(
                        title = tr("settings.quote_style_attribution_size"),
                        summary = tr("settings.quote_style_attribution_size_summary"),
                        valueText = tr("settings.quote_style_font_size_value",
                            quoteStyle.attributionFontSizeSp.roundToInt()),
                        value = quoteStyle.attributionFontSizeSp,
                        valueRange = QuoteStyle.MIN_ATTRIBUTION_FONT_SIZE_SP..QuoteStyle.MAX_ATTRIBUTION_FONT_SIZE_SP,
                        steps = (QuoteStyle.MAX_ATTRIBUTION_FONT_SIZE_SP -
                            QuoteStyle.MIN_ATTRIBUTION_FONT_SIZE_SP).toInt() - 1,
                        defaultValue = QuoteStyle.defaultAttributionFontSize(quoteStyle.fontSizeSp),
                        rangeHint = tr("settings.quote_style_range_hint",
                            tr("settings.quote_style_attribution_default",
                                quoteSp(QuoteStyle.defaultAttributionFontSize(quoteStyle.fontSizeSp))),
                            quoteSp(QuoteStyle.MIN_ATTRIBUTION_FONT_SIZE_SP),
                            quoteSp(QuoteStyle.MAX_ATTRIBUTION_FONT_SIZE_SP)),
                        decimals = 0,
                        allowNegative = false,
                        onValueChange = { value ->
                            onQuoteStyleChange(quoteStyle.copy(attributionFontSizeSp = value.roundToInt().toFloat()))
                        },
                    )
                    SwitchPreference(
                        title = tr("settings.quote_style_italic"),
                        modifier = Modifier.preferenceFlashTarget(tr("settings.quote_style_italic")),
                        summary = tr("settings.quote_style_italic_summary"),
                        checked = quoteStyle.italicAttribution,
                        onCheckedChange = { onQuoteStyleChange(quoteStyle.copy(italicAttribution = it)) },
                    )
                }
            }
            CardSection(title = tr("settings.quote_interaction")) {
                Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius) {
                    // The official multi-select menu keeps its own `selected` flags per item, so both
                    // spots can be on at once. The last remaining spot cannot be switched off.
                    val placement = quotePlacement.normalized()
                    val placementSummary = buildList {
                        if (placement.showOnHome) add(tr("settings.quote_placement_home"))
                        if (placement.showOnSettingsTop) add(tr("settings.quote_placement_settings"))
                    }.joinToString(" · ")
                    val allPlacement = placement.all
                    GroupedChoiceDropdownPreference(
                        title = tr("settings.quote_placement"),
                        modifier = Modifier.preferenceFlashTarget(tr("settings.quote_placement")),
                        valueText = if (allPlacement) {
                            tr("settings.quote_placement_all")
                        } else {
                            placementSummary
                        },
                        groups = listOf(
                            listOf(
                                GlassMenuChoice(
                                    text = tr("settings.quote_placement_all"),
                                    selected = allPlacement,
                                    onClick = { onQuotePlacementChange(placement.toggledAll()) },
                                ),
                            ),
                            listOf(
                                GlassMenuChoice(
                                    text = tr("settings.quote_placement_home"),
                                    selected = placement.showOnHome,
                                    onClick = { onQuotePlacementChange(placement.toggledHome()) },
                                ),
                                GlassMenuChoice(
                                    text = tr("settings.quote_placement_settings"),
                                    selected = placement.showOnSettingsTop,
                                    onClick = { onQuotePlacementChange(placement.toggledSettings()) },
                                ),
                            ),
                        ),
                        backdrop = modalBackdrop,
                    )
                    SwitchPreference(
                        title = tr("settings.quote_refresh_on_launch"),
                        modifier = Modifier.preferenceFlashTarget(tr("settings.quote_refresh_on_launch")),
                        summary = tr("settings.quote_refresh_on_launch_summary"),
                        checked = quoteInteraction.refreshOnLaunch,
                        onCheckedChange = { onQuoteInteractionChange(quoteInteraction.copy(refreshOnLaunch = it)) },
                    )
                    SwitchPreference(
                        title = tr("settings.quote_tap_to_refresh"),
                        modifier = Modifier.preferenceFlashTarget(tr("settings.quote_tap_to_refresh")),
                        summary = tr("settings.quote_tap_to_refresh_summary"),
                        checked = quoteInteraction.tapToRefresh,
                        onCheckedChange = { onQuoteInteractionChange(quoteInteraction.copy(tapToRefresh = it)) },
                    )
                }
            }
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
    onOpenFont: () -> Unit,
    onOpenNavigation: () -> Unit,
    onNotice: (String) -> Unit,
) {
    val modalBackdrop = LocalModalBackdrop.current
    val hapticFeedback = LocalHapticFeedback.current
    val activity = LocalActivity.current
    // A disabled switch must not read as on. The stored choice is kept, only the rendering is
    // pulled down to off where the platform cannot run predictive back at all.
    val predictiveBackAvailable = Build.VERSION.SDK_INT >= 33
    ThemeModePicker(
        wide = wideLayout,
        dark = dark,
        followSystem = appearance.themeMode == 0,
        onSelectMode = { value -> onUpdateAppearance { copy(themeMode = value) } },
    )
    CardSection(title = tr("settings.theme")) {
        Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius) {
            SwitchPreference(
                title = tr("theme.monet"),
                modifier = Modifier.preferenceFlashTarget(tr("theme.monet")),
                summary = if (monetAvailable) tr("theme.monet_switch_summary") else tr("theme.custom_seed_only"),
                checked = appearance.monetEnabled,
                onCheckedChange = { value -> onUpdateAppearance { withMonet(value, monetAvailable) } },
            )
            AnimatedVisibility(
                visible = appearance.monetEnabled,
                enter = expandVertically(expandFrom = Alignment.Top) + fadeIn(),
                exit = shrinkVertically(shrinkTowards = Alignment.Top) + fadeOut(),
            ) {
                Column {
                    val effectiveKeyColor = appearance.withMonet(appearance.monetEnabled, monetAvailable).keyColorIndex
                    GlassDropdownPreference(
                        backdrop = modalBackdrop,
                        title = tr("theme.key_color"),
                        modifier = Modifier.preferenceFlashTarget(tr("theme.key_color")),
                        items = (if (monetAvailable) listOf(tr("theme.palette_default")) else emptyList()) + KEY_COLOR_LABELS.map { tr(it) },
                        selectedIndex = (effectiveKeyColor - if (monetAvailable) 0 else 1).coerceAtLeast(0),
                        onSelectedIndexChange = { value -> onUpdateAppearance { copy(keyColorIndex = if (monetAvailable) value else value + 1) } },
                    )
                    SwitchPreference(title = tr("theme.pure_black"), summary = tr("theme.pure_black_summary"),
                        modifier = Modifier.preferenceFlashTarget(tr("theme.pure_black")),
                        checked = appearance.pureBlackBackground,
                        onCheckedChange = { value -> onUpdateAppearance { copy(pureBlackBackground = value) } })
                    AnimatedVisibility(
                        visible = effectiveKeyColor != 0,
                        enter = expandVertically(expandFrom = Alignment.Top) + fadeIn(),
                        exit = shrinkVertically(shrinkTowards = Alignment.Top) + fadeOut(),
                    ) {
                        Column {
                            GlassDropdownPreference(backdrop = modalBackdrop, title = tr("theme.palette_style"), summary = tr("theme.monet_summary"),
                                modifier = Modifier.preferenceFlashTarget(tr("theme.palette_style")),
                                items = ThemePaletteStyle.entries.map { it.name }, selectedIndex = appearance.paletteStyle,
                                onSelectedIndexChange = { value -> onUpdateAppearance { copy(paletteStyle = value) } })
                            val currentStyle = ThemePaletteStyle.entries.getOrNull(appearance.paletteStyle)
                                ?: ThemePaletteStyle.TonalSpot
                            val isCmf = currentStyle == ThemePaletteStyle.Cmf
                            val isSpec2025Supported = currentStyle in Spec2025SupportedPaletteStyles
                            val (colorSpecItems, colorSpecIndex, colorSpecEnabled) = when {
                                isCmf -> Triple(listOf("Spec2026"), 0, false)
                                !isSpec2025Supported -> Triple(listOf(ThemeColorSpec.Spec2021.name), 0, false)
                                else -> Triple(ThemeColorSpec.entries.map { it.name }, appearance.colorSpec, true)
                            }
                            GlassDropdownPreference(backdrop = modalBackdrop, title = tr("theme.color_spec"), summary = tr("theme.material3_palette"),
                                modifier = Modifier.preferenceFlashTarget(tr("theme.color_spec")),
                                enabled = colorSpecEnabled,
                                items = colorSpecItems, selectedIndex = colorSpecIndex,
                                onSelectedIndexChange = { value -> onUpdateAppearance { copy(colorSpec = value) } })
                        }
                    }
                }
            }
            SwitchPreference(title = tr("theme.blur"), summary = if (Build.VERSION.SDK_INT >= 33) tr("settings.blur_summary") else tr("theme.needs_android13"),
                modifier = Modifier.preferenceFlashTarget(tr("theme.blur")),
                enabled = Build.VERSION.SDK_INT >= 33,
                checked = appearance.blurEnabled,
                onCheckedChange = { value -> onUpdateAppearance { copy(blurEnabled = value) } })
            ArrowPreference(
                title = tr("theme.font"),
                modifier = Modifier.preferenceFlashTarget(tr("theme.font")),
                summary = fontChoiceName(appearance.fontChoice),
                onClick = onOpenFont,
            )
        }
    }
    CardSection(title = tr("settings.interaction")) {
        Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius) {
            ArrowPreference(
                title = tr("settings.navigation"),
                modifier = Modifier.preferenceFlashTarget(tr("settings.navigation")),
                summary = tr("settings.navigation_summary"),
                onClick = onOpenNavigation,
            )
            SwitchPreference(title = tr("settings.predictive_back"),
                modifier = Modifier.preferenceFlashTarget(tr("settings.predictive_back")),
                summary = if (predictiveBackAvailable) tr("settings.predictive_back_summary") else tr("theme.needs_android13"),
                enabled = predictiveBackAvailable,
                checked = predictiveBackAvailable && appearance.predictiveBackEnabled,
                onCheckedChange = { value ->
                    onUpdateAppearance { copy(predictiveBackEnabled = value) }
                    // Android 14+ mirrors KernelSU: flip the application-level flag, then recreate
                    // so the next Activity uses the new back dispatch path.
                    if (Build.VERSION.SDK_INT >= 34) activity?.let {
                        if (PredictiveBack.apply(it.applicationInfo, value)) it.recreate()
                    }
                })
            CapturedAnimatedVisibility(
                visible = appearance.predictiveBackEnabled && Build.VERSION.SDK_INT >= 34,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically(),
            ) {
                SwitchPreference(title = tr("settings.predictive_back_fix"), summary = tr("settings.predictive_back_fix_summary"),
                    modifier = Modifier.preferenceFlashTarget(tr("settings.predictive_back_fix")),
                    checked = appearance.predictiveBackFix,
                    onCheckedChange = { value -> onUpdateAppearance { copy(predictiveBackFix = value) } })
            }
            SwitchPreference(title = tr("settings.swipe_back"), summary = tr("settings.swipe_back_summary"),
                modifier = Modifier.preferenceFlashTarget(tr("settings.swipe_back")),
                checked = appearance.swipeBackEnabled,
                onCheckedChange = { value -> onUpdateAppearance { copy(swipeBackEnabled = value) } })
            GlassDropdownPreference(backdrop = modalBackdrop, title = tr("settings.pager_gesture"),
                modifier = Modifier.preferenceFlashTarget(tr("settings.pager_gesture")),
                summary = tr("settings.pager_gesture_summary"),
                items = listOf(tr("settings.pager_gesture_native"), tr("settings.pager_gesture_cross_axis")),
                selectedIndex = appearance.pagerInterceptionMode.coerceIn(0, 1),
                onSelectedIndexChange = { value -> onUpdateAppearance { copy(pagerInterceptionMode = value) } })
            PageScalePreference(scale = appearance.uiScale,
                onScaleChange = { value -> onUpdateAppearance { copy(uiScale = value) } })
        }
    }
    CardSection(title = tr("nav.home")) {
        Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius) {
            ArrowPreference(title = tr("settings.banner_decimals"),
                modifier = Modifier.preferenceFlashTarget(tr("settings.banner_decimals")),
                summary = tr("settings.banner_decimals_summary", appearance.bannerDecimals),
                onClick = onOpenBannerDecimals)
            // Keep the entry visible while the aggregate is on even if every wish was
            // deleted; otherwise the user would have no way back to 自动选择.
            AnimatedVisibility(
                visible = goals.any { !it.archived } || appearance.bannerAllGoals,
                enter = fadeIn() + expandVertically(expandFrom = Alignment.Top),
                exit = fadeOut() + shrinkVertically(shrinkTowards = Alignment.Top),
            ) {
                // One filtered list feeds the options, the selection and the write-back; indexing
                // the unfiltered goals here would pick the wrong wish once any wish is archived.
                val bannerGoals = goals.filter { !it.archived }
                GlassDropdownPreference(backdrop = modalBackdrop, title = tr("home.banner_goal"),
                    modifier = Modifier.preferenceFlashTarget(tr("home.banner_goal")),
                    items = listOf(tr("theme.auto"), tr("theme.all_goals")) + bannerGoals.map { it.title },
                    selectedIndex = when {
                        appearance.bannerAllGoals -> 1
                        else -> bannerGoals.indexOfFirst { it.id == appearance.featuredGoalId }
                            .let { if (it < 0) 0 else it + 2 }
                    },
                    onSelectedIndexChange = { value ->
                        onUpdateAppearance {
                            copy(
                                bannerAllGoals = value == 1,
                                featuredGoalId = if (value >= 2) bannerGoals[value - 2].id else "",
                            )
                        }
                    })
            }
            SwitchPreference(title = tr("settings.collapse_card_actions"), summary = tr("settings.collapse_card_actions_summary"),
                modifier = Modifier.preferenceFlashTarget(tr("settings.collapse_card_actions")),
                checked = appearance.collapseCardActions,
                onCheckedChange = { value -> onUpdateAppearance { copy(collapseCardActions = value) } })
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
        insideMargin = DpSize(12.dp, 0.dp),
    ) { innerPadding ->
        Box(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(innerPadding)
            .navigationBarsPadding().padding(bottom = 16.dp)) {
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
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                                waitForUpOrCancellation(pass = PointerEventPass.Initial) ?: return@awaitEachGesture
                                // Read the size per gesture: a rotation or UI-scale change must
                                // not leave the tap mapping on a stale width.
                                val sliderSize = size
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
internal fun FontSettingsPage(
    appearance: Appearance,
    onUpdateAppearance: (Appearance.() -> Appearance) -> Unit,
    onNotice: (String) -> Unit,
) {
    FontPreviewCard()
    Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius) {
        FontPreference(appearance, onUpdateAppearance, onNotice)
    }
}

@Composable
internal fun NavigationSettingsPage(
    appearance: Appearance,
    navItems: List<Pair<String, ImageVector>>,
    navBadges: List<(@Composable () -> Unit)?>,
    navSelectedColor: Color,
    pageBackground: Color,
    blurActive: Boolean,
    dark: Boolean,
    liquidBarBlurRadius: Int,
    onPreviewInteractingChange: (Boolean) -> Unit = {},
    onUpdateAppearance: (Appearance.() -> Appearance) -> Unit,
) {
    DisposableEffect(Unit) {
        onDispose { onPreviewInteractingChange(false) }
    }
    NavigationPreviewCard(
        appearance = appearance,
        navItems = navItems,
        navBadges = navBadges,
        navSelectedColor = navSelectedColor,
        pageBackground = pageBackground,
        blurActive = blurActive,
        dark = dark,
        liquidBarBlurRadius = liquidBarBlurRadius,
        onInteractingChange = onPreviewInteractingChange,
    )
    val modalBackdrop = LocalModalBackdrop.current
    Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius) {
        SwitchPreference(title = tr("settings.floating_bar_enabled"), summary = tr("settings.floating_bar_summary"),
            modifier = Modifier.preferenceFlashTarget(tr("settings.floating_bar_enabled")),
            checked = appearance.floatingNavBar,
            onCheckedChange = { value -> onUpdateAppearance { copy(floatingNavBar = value) } })
        AnimatedVisibility(visible = appearance.floatingNavBar) {
            Column {
                GlassDropdownPreference(backdrop = modalBackdrop, title = tr("settings.floating_bar_style"),
                    modifier = Modifier.preferenceFlashTarget(tr("settings.floating_bar_style")),
                    items = listOf(tr("theme.nav_style_miuix"), tr("theme.nav_style_glass"), tr("theme.nav_style_liquid_glass")),
                    selectedIndex = appearance.floatingNavBarStyle,
                    onSelectedIndexChange = { value -> onUpdateAppearance { copy(floatingNavBarStyle = value) } })
            }
        }
        SwitchPreference(title = tr("settings.status_bar_badge"), summary = tr("settings.status_bar_badge_summary"),
            modifier = Modifier.preferenceFlashTarget(tr("settings.status_bar_badge")),
            checked = appearance.navBadgeEnabled,
            onCheckedChange = { value -> onUpdateAppearance { copy(navBadgeEnabled = value) } })
    }
}

/**
 * A live specimen of the real bottom bar. Taps only move the preview selection; they never
 * navigate, so the page stays put while the user compares styles.
 */
@Composable
private fun NavigationPreviewCard(
    appearance: Appearance,
    navItems: List<Pair<String, ImageVector>>,
    navBadges: List<(@Composable () -> Unit)?>,
    navSelectedColor: Color,
    pageBackground: Color,
    blurActive: Boolean,
    dark: Boolean,
    liquidBarBlurRadius: Int,
    onInteractingChange: (Boolean) -> Unit,
) {
    var previewIndex by remember { mutableIntStateOf(3) }
    val useLiquidPreview = appearance.floatingNavBar && appearance.floatingNavBarStyle == 2
    val previewBackdrop = if (blurActive && !useLiquidPreview) {
        rememberLayerBackdrop(backgroundColor = pageBackground)
    } else null
    val previewLiquidBackdrop = if (blurActive && useLiquidPreview) {
        rememberLiquidLayerBackdrop {
            drawRect(pageBackground)
            drawContent()
        }
    } else null
    Card(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = AppCardRadius,
        insideMargin = PaddingValues(12.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(160.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(pageBackground),
        ) {
            // Record only the page colour behind the bar, never the bar itself.
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .then(if (previewBackdrop != null) Modifier.layerBackdrop(previewBackdrop) else Modifier)
                    .then(
                        if (previewLiquidBackdrop != null) {
                            Modifier.liquidLayerBackdrop(previewLiquidBackdrop)
                        } else {
                            Modifier
                        },
                    ),
            )
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .lockBarGestures(onInteractingChange),
            ) {
                StarwishNavigationBar(
                    items = navItems,
                    badges = navBadges,
                    selectedIndex = previewIndex,
                    onSelect = { previewIndex = it },
                    floating = appearance.floatingNavBar,
                    style = appearance.floatingNavBarStyle,
                    selectedColor = navSelectedColor,
                    background = pageBackground,
                    backdrop = previewBackdrop,
                    liquidBackdrop = previewLiquidBackdrop,
                    isDark = dark,
                    liquidBarBlurRadiusPx = liquidBarBlurRadius.toFloat(),
                    defaultWindowInsetsPadding = false,
                )
            }
        }
    }
}

@Composable
internal fun DeveloperOptionsPage(
    developerMode: Boolean,
    liquidBarBlurEnabled: Boolean,
    liquidBarBlurRadius: Int,
    onDeveloperModeChange: (Boolean) -> Unit,
    onLiquidBarBlurRadiusChange: (Int) -> Unit,
    onLiquidBarBlurRadiusChangeFinished: () -> Unit,
) {
    Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius) {
        SwitchPreference(title = tr("settings.developer_options"),
            modifier = Modifier.preferenceFlashTarget(tr("settings.developer_options")),
            summary = tr("settings.developer_options_summary"),
            checked = developerMode,
            onCheckedChange = onDeveloperModeChange)
    }
    AnimatedVisibility(
        visible = developerMode,
        enter = fadeIn() + expandVertically(expandFrom = Alignment.Top),
        exit = fadeOut() + shrinkVertically(shrinkTowards = Alignment.Top),
    ) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            CardSection(title = tr("settings.developer_interface")) {
                LiquidBarBlurPreference(
                    enabled = liquidBarBlurEnabled,
                    radius = liquidBarBlurRadius,
                    onRadiusChange = onLiquidBarBlurRadiusChange,
                    onRadiusChangeFinished = onLiquidBarBlurRadiusChangeFinished,
                )
            }
            CardSection(title = tr("settings.developer_more_info")) {
                Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius) {
                    // Informational only: which branch and commit this copy was built from, and when.
                    BasicComponent(
                        title = tr("settings.developer_branch"),
                        modifier = Modifier.preferenceFlashTarget(tr("settings.developer_branch")),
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
                    BasicComponent(
                        title = tr("settings.developer_build_time"),
                        endActions = {
                            Text(BuildConfig.BUILD_TIME, style = MiuixTheme.textStyles.body2,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                        },
                    )
                    BasicComponent(
                        title = "Version code",
                        endActions = {
                            Text(BuildConfig.VERSION_CODE.toString(), style = MiuixTheme.textStyles.body2,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                        },
                    )
                }
            }
        }
    }
}

private fun quoteServiceName(service: QuoteService): String = when (service) {
    QuoteService.HITOKOTO -> tr("settings.quote_service_hitokoto")
    QuoteService.INBOX_CARD -> tr("settings.quote_service_inbox_card")
    QuoteService.ICIBA_DAILY -> tr("settings.quote_service_iciba")
    QuoteService.BEHIND_THE_QUOTES -> tr("settings.quote_service_behind_the_quotes")
}

/** The languages each service can actually return, shown under its row in the menu. */
private fun quoteServiceLanguages(service: QuoteService): String = when (service) {
    QuoteService.HITOKOTO -> tr("settings.quote_service_hitokoto_languages")
    QuoteService.INBOX_CARD -> tr("settings.quote_service_inbox_card_languages")
    QuoteService.ICIBA_DAILY -> tr("settings.quote_service_iciba_languages")
    QuoteService.BEHIND_THE_QUOTES -> tr("settings.quote_service_behind_the_quotes_languages")
}

private fun quoteDecimal(value: Float): String =
    if (value == value.toInt().toFloat()) value.toInt().toString()
    else String.format(Locale.ROOT, "%.1f", value)

private fun quoteSp(value: Float): String = "${quoteDecimal(value)}sp"

private fun quoteScale(value: Float): String = "${quoteDecimal(value)}×"
