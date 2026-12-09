package com.kelsuita.starswish.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kelsuita.starswish.InterceptBack
import com.kelsuita.starswish.data.AppFonts
import com.kelsuita.starswish.data.AppLanguage
import com.kelsuita.starswish.data.Appearance
import com.kelsuita.starswish.data.FontDownloads
import com.kelsuita.starswish.data.Languages
import com.kelsuita.starswish.data.tr
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.DropdownArrowEndAction
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.LinearProgressIndicator
import top.yukonga.miuix.kmp.basic.SliderDefaults
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.glass.GlassDialog
import top.yukonga.miuix.kmp.glass.GlassTextField
import top.yukonga.miuix.kmp.glass.GlassDropdownPopup
import top.yukonga.miuix.kmp.glass.GlassPopupDefaults
import top.yukonga.miuix.kmp.glass.GlassPopupItem
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Ok
import top.yukonga.miuix.kmp.preference.SliderPreference
import top.yukonga.miuix.kmp.symbol.SymbolWeights
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.TextStyles
import top.yukonga.miuix.kmp.utils.MiuixIndication
import top.yukonga.miuix.kmp.utils.MiuixPopupUtils.Companion.PopupLayout

/** The family that 横幅标题生效 gives the home banner title; null keeps the style's own family. */
val LocalBannerFont = staticCompositionLocalOf<FontFamily?> { null }

/** The family that 一言生效 gives the home 一言 card; null keeps the style's own family. */
val LocalQuoteFont = staticCompositionLocalOf<FontFamily?> { null }

/**
 * The stock Miuix styles with no font override. The 跟随系统 option renders through these even when
 * 全体生效 has already replaced every style with the chosen family.
 */
val LocalBaseTextStyles = staticCompositionLocalOf<TextStyles?> { null }

/** The Miuix styles with [family] everywhere, so 全体生效 also reaches text that names no style. */
internal fun TextStyles.withFontFamily(family: FontFamily): TextStyles = TextStyles(
    main = main.copy(fontFamily = family),
    paragraph = paragraph.copy(fontFamily = family),
    body1 = body1.copy(fontFamily = family),
    body2 = body2.copy(fontFamily = family),
    button = button.copy(fontFamily = family),
    footnote1 = footnote1.copy(fontFamily = family),
    footnote2 = footnote2.copy(fontFamily = family),
    headline1 = headline1.copy(fontFamily = family),
    headline2 = headline2.copy(fontFamily = family),
    subtitle = subtitle.copy(fontFamily = family),
    title1 = title1.copy(fontFamily = family),
    title2 = title2.copy(fontFamily = family),
    title3 = title3.copy(fontFamily = family),
    title4 = title4.copy(fontFamily = family),
)

/** The font's own family name, in the UI language; Japanese has no localised name in the file. */
private fun serifName(): String = when (Languages.current) {
    AppLanguage.SimplifiedChinese -> "梦源宋体 Full VF"
    AppLanguage.TraditionalChinese -> "夢源明體 Full VF"
    else -> "Dream Han Serif Full VF"
}

/** The label for the current font source, shared by the row and the settings entry. */
internal fun fontChoiceName(choice: Int): String = when (choice) {
    AppFonts.DOWNLOADED_SERIF -> serifName()
    AppFonts.CUSTOM -> tr("theme.font_custom")
    else -> tr("theme.font_system")
}

/**
 * 自定义字体: one row opening a two-group dropdown — the font source, then the scope. Dream Han
 * Serif is downloaded the first time it is picked; a custom file is copied into the app before it
 * becomes the selection, so the row only ever shows a font the UI can actually load.
 */
@Composable
internal fun FontPreference(
    appearance: Appearance,
    onUpdateAppearance: (Appearance.() -> Appearance) -> Unit,
    onNotice: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val backdrop = LocalModalBackdrop.current
    var expanded by remember { mutableStateOf(false) }
    val mounted = remember { mutableStateOf(false) }
    // The popup places itself from the row's window bounds.
    var rowBounds by remember { mutableStateOf(Rect.Zero) }
    // Frozen when the popup opens: selection changes re-lay the page out, and following the row
    // would make the open panel jump under the user's finger.
    var anchorBounds by remember { mutableStateOf(Rect.Zero) }

    // Bumped after a download or an import so the cached family and this row reload.
    var fontVersion by remember { mutableStateOf(0) }

    // The download belongs to a foreground service, so this page only observes it; the dialog
    // disappears for the rest of the session once the user chooses 后台下载.
    val download by FontDownloads.state.collectAsState()
    val downloadHidden by FontDownloads.dialogHidden.collectAsState()
    val downloading = download is FontDownloads.State.Running
    val downloadProgress = (download as? FontDownloads.State.Running)?.progress ?: 0f
    val downloadMirror = (download as? FontDownloads.State.Running)?.mirror
    val selectingRoute = (download as? FontDownloads.State.Running)?.selectingRoute == true
    val downloadFailed = download is FontDownloads.State.Failed
    // Read from the files themselves rather than from the download state: a download that ends
    // while this page is closed still has to light the row up when it is opened again.
    val serifReady = remember(download, fontVersion) { AppFonts.serifDownloaded(context) }
    var importError by remember { mutableStateOf<String?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }
    var confirmSerifDownload by remember { mutableStateOf(false) }
    var serifDownloadMb by remember { mutableStateOf(AppFonts.SERIF_DOWNLOAD_MB) }
    val choice = appearance.fontChoice
    // The quote scope is offered in every language: the quote card itself is available everywhere,
// so its font scope needs no fallback.
    val fontScope = appearance.fontScope

    // A cancel from the notification arrives while the theme page can still be composed behind the
    // shade: the service has already put the stored choice back to the system font, and this drops
    // the in-memory copy the page is drawing so the row stops naming a font that never arrived.
    // A cancel inside the dialog resets the choice itself, so there this only clears the state.
    LaunchedEffect(download) {
        if (download != FontDownloads.State.Cancelled) return@LaunchedEffect
        if (!AppFonts.serifDownloaded(context) && choice == AppFonts.DOWNLOADED_SERIF) {
            onUpdateAppearance { copy(fontChoice = AppFonts.FOLLOW_SYSTEM) }
        }
        FontDownloads.reset()
    }

    val serifFamily = remember(serifReady, fontVersion, appearance.fontWeight) {
        if (serifReady) AppFonts.load(context, AppFonts.DOWNLOADED_SERIF, appearance.fontWeight) else null
    }
    val customFamily = remember(choice, fontVersion, appearance.fontWeight) {
        if (choice == AppFonts.CUSTOM) AppFonts.load(context, AppFonts.CUSTOM, appearance.fontWeight) else null
    }
    // Offer continuous weights inside what the chosen font can draw: the serif VF starts at 250, and
    // a custom file uses its raw wght range. A single-face file has no range, so the slider stays
    // disabled and says why instead of writing a value nobody can see.
    val weightRange = remember(choice, fontVersion) {
        AppFonts.weightRange(context, choice)
    }
    val weightEnabled = weightRange != null
    val sliderRange = weightRange ?: (AppFonts.MIN_WEIGHT..AppFonts.MAX_WEIGHT)
    val sliderWeight = appearance.fontWeight.coerceIn(sliderRange)
    val defaultWeight = AppFonts.DEFAULT_WEIGHT.coerceIn(sliderRange)
    // The custom font's own named instances drive both the magnets and the right-hand label. The
    // key includes the language because the name table is localised and the label follows the UI.
    val weightInstances = remember(choice, fontVersion, weightRange, Languages.current) {
        if (choice == AppFonts.CUSTOM) AppFonts.customWeightInstances(AppFonts.customFile(context)) else emptyList()
    }
    var weightDraft by remember { mutableFloatStateOf(sliderWeight.toFloat()) }
    var weightDragging by remember { mutableStateOf(false) }
    LaunchedEffect(sliderWeight, weightDragging) {
        if (!weightDragging) weightDraft = sliderWeight.toFloat()
    }
    val draftWeight = weightDraft.roundToInt().coerceIn(sliderRange)
    val weightKeyPoints = remember(choice, weightRange, weightInstances) {
        when {
            choice == AppFonts.DOWNLOADED_SERIF -> listOf(400f, 500f, 700f, 900f)
            weightRange == null -> emptyList()
            // Snap to the font's own axis values (its named instances) plus the two axis ends. A
            // font with no instances keeps the generic 100-step ladder.
            weightInstances.isNotEmpty() -> (weightInstances.map { it.weight } +
                listOf(weightRange.first, weightRange.last)).distinct().sorted().map { it.toFloat() }
            else -> (listOf(weightRange.first) + (100..900 step 100).filter { it in weightRange } +
                listOf(weightRange.last)).distinct().sorted().map { it.toFloat() }
        }
    }
    val weightDescription = when {
        !weightEnabled -> null
        choice == AppFonts.CUSTOM -> AppFonts.weightInstanceName(weightInstances, draftWeight)
            ?: tr("theme.font_weight_${AppFonts.nearestStandardWeight(choice, draftWeight)}")
        else -> tr("theme.font_weight_${AppFonts.nearestStandardWeight(choice, draftWeight)}")
    }
    var weightDialog by rememberSaveable { mutableStateOf(false) }
    var weightHoldDown by rememberSaveable { mutableStateOf(false) }
    val weightInput = rememberTextFieldState()

    // The permission is requested when the dialog is moved to the background, not at download
    // start: the dialog shows the progress anyway, and a denied request still downloads — the
    // notification is simply absent.
    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    fun requestNotificationPermission() {
        if (Build.VERSION.SDK_INT < 33) return
        if (context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) return
        notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            try {
                AppFonts.importCustom(context, uri)
                fontVersion++
                // A one-face file only has one outline, so the weight slider is disabled; say that
                // plainly instead of leaving the user to wonder why the control stopped moving.
                val imported = AppFonts.customFile(context)
                val single = AppFonts.isSingleWeight(imported)
                onUpdateAppearance {
                    copy(
                        fontChoice = AppFonts.CUSTOM,
                        fontWeight = if (single) AppFonts.DEFAULT_WEIGHT else fontWeight,
                    )
                }
                if (single) {
                    onNotice(tr("theme.font_weight_single"))
                } else if (AppFonts.lacksUiWeights(imported, appearance.fontWeight)) {
                    onNotice(tr("theme.font_missing_weights"))
                }
            } catch (_: AppFonts.FontTooLarge) {
                importError = tr("theme.font_file_too_large")
            } catch (_: Exception) {
                importError = tr("theme.font_file_invalid")
            }
        }
    }

    fun select(index: Int) {
        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
        when (index) {
            AppFonts.DOWNLOADED_SERIF -> {
                // Keep the menu open: the scope groups only appear once a real font is picked, and
                // they have to be choosable from the same menu. The one exception is the data-cost
                // confirmation below: the menu lives in its own window, which would sit above the
                // dialog and hide its buttons, so the menu steps aside for it.
                when {
                    AppFonts.serifDownloaded(context) ->
                        onUpdateAppearance { copy(fontChoice = AppFonts.DOWNLOADED_SERIF) }
                    // A run already in flight owns the download; picking the option should not
                    // interrupt it with a second confirmation.
                    downloading -> onUpdateAppearance { copy(fontChoice = AppFonts.DOWNLOADED_SERIF) }
                    else -> {
                        // The serif VF is ~60 MB; say what the pick costs before using data.
                        expanded = false
                        serifDownloadMb = AppFonts.serifDownloadMb(context)
                        confirmSerifDownload = true
                    }
                }
            }
            AppFonts.CUSTOM -> picker.launch(
                // Document providers disagree about font MIME types (many report .otf as
                // application/octet-stream, others only list */*), so filter nothing here and let
                // the import validate the bytes instead.
                arrayOf("*/*"),
            )
            else -> onUpdateAppearance { copy(fontChoice = AppFonts.FOLLOW_SYSTEM) }
        }
    }

    // 全部生效 is its own single choice; the partial rows act as checkboxes and both can be
    // ticked. Clearing the last one is refused: a picked font must never end up applying to
    // nothing, so 全部生效 has to be chosen first.
    fun toggleQuote() {
        when (fontScope) {
            AppFonts.SCOPE_QUOTE -> Unit
            AppFonts.SCOPE_BANNER -> onUpdateAppearance { copy(fontScope = AppFonts.SCOPE_BANNER_AND_QUOTE) }
            AppFonts.SCOPE_BANNER_AND_QUOTE -> onUpdateAppearance { copy(fontScope = AppFonts.SCOPE_BANNER) }
            else -> onUpdateAppearance { copy(fontScope = AppFonts.SCOPE_QUOTE) }
        }
    }

    fun toggleBanner() {
        when (fontScope) {
            AppFonts.SCOPE_BANNER -> Unit
            AppFonts.SCOPE_QUOTE -> onUpdateAppearance { copy(fontScope = AppFonts.SCOPE_BANNER_AND_QUOTE) }
            AppFonts.SCOPE_BANNER_AND_QUOTE -> onUpdateAppearance { copy(fontScope = AppFonts.SCOPE_QUOTE) }
            else -> onUpdateAppearance { copy(fontScope = AppFonts.SCOPE_BANNER) }
        }
    }

    // Keep the popup host composed through its exit animation, then drop it: a composed host is a
    // full-screen window, and leaving it up would swallow taps on the rest of the settings page.
    LaunchedEffect(expanded) {
        if (!expanded) {
            delay(500)
            if (!expanded) mounted.value = false
        }
    }

    // The popup host closes itself on a back gesture; keep the menu state in step so the next tap
    // on the row opens it instead of toggling a menu that is already gone.
    LaunchedEffect(mounted.value) {
        if (!mounted.value) expanded = false
    }

    // Back closes the menu instead of leaving the page. The app routes every back press through the
    // shell, so this registers with that coordinator rather than a plain BackHandler.
    InterceptBack(enabled = expanded) { expanded = false }

    val actionColor = MiuixTheme.colorScheme.onSurfaceVariantActions
    BasicComponent(
        title = tr("theme.font"),
        summary = when {
            choice == AppFonts.FOLLOW_SYSTEM -> null
            fontScope == AppFonts.SCOPE_QUOTE -> tr("theme.font_scope_quote")
            fontScope == AppFonts.SCOPE_BANNER -> tr("theme.font_scope_banner")
            fontScope == AppFonts.SCOPE_BANNER_AND_QUOTE -> tr("theme.font_scope_quote_banner")
            else -> tr("theme.font_scope_all")
        },
        modifier = Modifier.fillMaxWidth(),
        holdDownState = mounted.value,
        onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.ContextClick)
            if (expanded) {
                expanded = false
            } else {
                anchorBounds = rowBounds
                expanded = true
                mounted.value = true
            }
        },
        role = Role.DropdownList,
        endActions = {
            Row(
                modifier = Modifier.onGloballyPositioned { rowBounds = it.boundsInWindow() },
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    fontChoiceName(choice),
                    fontSize = MiuixTheme.textStyles.body2.fontSize,
                    color = actionColor,
                    textAlign = TextAlign.End,
                )
                DropdownArrowEndAction(actionColor = actionColor)
            }
        },
    )
    SliderPreference(
        value = weightDraft.coerceIn(sliderRange.first.toFloat(), sliderRange.last.toFloat()),
        onValueChange = { value ->
            weightDragging = true
            val weight = value.roundToInt().coerceIn(sliderRange)
            weightDraft = weight.toFloat()
            if (weight != appearance.fontWeight) onUpdateAppearance { copy(fontWeight = weight) }
        },
        title = tr("theme.font_weight"),
        summary = when {
            choice == AppFonts.FOLLOW_SYSTEM -> tr("theme.font_weight_unavailable")
            !weightEnabled -> tr("theme.font_weight_single")
            else -> tr("theme.font_weight_summary")
        },
        valueText = if (!weightEnabled || weightDescription == null) null else tr(
            "theme.font_weight_value",
            draftWeight,
            weightDescription,
        ),
        onClick = if (weightEnabled) {
            {
                weightInput.setTextAndPlaceCursorAtEnd(draftWeight.toString())
                weightHoldDown = true
                weightDialog = true
            }
        } else {
            null
        },
        holdDownState = weightHoldDown,
        enabled = weightEnabled,
        valueRange = sliderRange.first.toFloat()..sliderRange.last.toFloat(),
        onValueChangeFinished = { weightDragging = false },
        steps = 0,
        showKeyPoints = weightEnabled,
        keyPoints = weightKeyPoints,
        magnetThreshold = 0.01f,
        hapticEffect = SliderDefaults.SliderHapticEffect.Step,
    )
    GlassDialog(
        backdrop = backdrop,
        show = weightEnabled && weightDialog,
        title = tr("theme.font_weight"),
        summary = tr(
            "theme.font_weight_range",
            defaultWeight,
            AppFonts.weightInstanceName(weightInstances, defaultWeight)
                ?: tr("theme.font_weight_${AppFonts.nearestStandardWeight(choice, defaultWeight)}"),
            sliderRange.first,
            sliderRange.last,
            1,
        ),
        onDismissRequest = { weightDialog = false },
        onDismissFinished = { weightHoldDown = false },
    ) {
        GlassTextField(
            state = weightInput,
            inputTransformation = InputTransformation {
                val text = asCharSequence()
                if (text.length > 3 || !text.all { it.isDigit() }) revertAllChanges()
            },
            modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
            label = tr("theme.font_weight"),
            lineLimits = TextFieldLineLimits.SingleLine,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        )
        Row(horizontalArrangement = Arrangement.SpaceBetween) {
            TextButton(
                text = tr("common.cancel"),
                onClick = { weightDialog = false },
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(20.dp))
            TextButton(
                text = tr("common.confirm"),
                onClick = {
                    val weight = AppFonts.normalizeWeight(
                        weightInput.text.toString().toIntOrNull() ?: AppFonts.DEFAULT_WEIGHT,
                    ).coerceIn(sliderRange)
                    weightDraft = weight.toFloat()
                    if (weight != appearance.fontWeight) onUpdateAppearance { copy(fontWeight = weight) }
                    weightDialog = false
                },
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.textButtonColorsPrimary(),
            )
        }
    }
    if (mounted.value && anchorBounds != Rect.Zero) {
        PopupLayout(
            visible = mounted,
            enableWindowDim = false,
            enableBackHandler = false,
            enterTransition = EnterTransition.None,
            exitTransition = ExitTransition.None,
        ) {
            Box(Modifier.fillMaxSize()) {
                GlassDropdownPopup(
                    show = expanded,
                    onDismissRequest = { expanded = false },
                    anchorBounds = anchorBounds,
                    backdrop = backdrop,
                ) {
                    // 跟随系统 must read in the system face even when 全体生效 already swapped every
                    // style over to the picked family, so it draws through the stock styles.
                    val systemStyles = LocalBaseTextStyles.current
                    if (systemStyles != null) {
                        MiuixTheme(colors = MiuixTheme.colorScheme, textStyles = systemStyles) {
                            FontOption(
                                text = tr("theme.font_system"),
                                selected = choice == AppFonts.FOLLOW_SYSTEM,
                                onClick = { select(AppFonts.FOLLOW_SYSTEM) },
                            )
                        }
                    } else {
                        FontOption(
                            text = tr("theme.font_system"),
                            selected = choice == AppFonts.FOLLOW_SYSTEM,
                            onClick = { select(AppFonts.FOLLOW_SYSTEM) },
                        )
                    }
                    // The preview font draws the option itself once the files exist; before that
                    // the row reads in the system font and carries the download hint instead.
                    val serifStyles = serifFamily?.let { family -> MiuixTheme.textStyles.withFontFamily(family) }
                    if (serifStyles != null) {
                        MiuixTheme(colors = MiuixTheme.colorScheme, textStyles = serifStyles) {
                            FontOption(
                                text = serifName(),
                                selected = choice == AppFonts.DOWNLOADED_SERIF,
                                // Once the files are on the device the row offers their removal;
                                // before that the hint below is the useful line instead.
                                summary = tr("theme.font_serif_long_press"),
                                onClick = { select(AppFonts.DOWNLOADED_SERIF) },
                                onLongClick = {
                                    // combinedClickable performs the long-press haptic itself.
                                    expanded = false
                                    confirmDelete = true
                                },
                            )
                        }
                    } else {
                        FontOption(
                            text = serifName(),
                            selected = choice == AppFonts.DOWNLOADED_SERIF,
                            // While a background download runs this line is the in-app progress;
                            // a download the process never finished offers to pick it up; otherwise
                            // it is the size the first pick will cost.
                            summary = when {
                                downloading -> tr("theme.font_download_progress", (downloadProgress * 100).toInt())
                                choice == AppFonts.DOWNLOADED_SERIF -> tr("theme.font_serif_resume")
                                else -> tr("theme.font_download_hint", AppFonts.serifDownloadMb(context))
                            },
                            onClick = { select(AppFonts.DOWNLOADED_SERIF) },
                        )
                    }
                    val customStyles = customFamily?.let { family -> MiuixTheme.textStyles.withFontFamily(family) }
                    if (customStyles != null) {
                        MiuixTheme(colors = MiuixTheme.colorScheme, textStyles = customStyles) {
                            FontOption(
                                text = tr("theme.font_custom"),
                                selected = choice == AppFonts.CUSTOM,
                                onClick = { select(AppFonts.CUSTOM) },
                            )
                        }
                    } else {
                        FontOption(
                            text = tr("theme.font_custom"),
                            selected = choice == AppFonts.CUSTOM,
                            onClick = { select(AppFonts.CUSTOM) },
                        )
                    }
                    // The scope only means something once a font is actually applied: with 跟随系统
                    // the group would be a choice between identical system faces.
                    if (choice != AppFonts.FOLLOW_SYSTEM) {
                        // 全部生效 stands as its own group; the partial scopes form the third group
                        // and can be ticked together. 一言生效 targets the quote card, which is
                        // available in every language.
                        HorizontalDivider(
                            Modifier.padding(horizontal = GlassPopupDefaults.DividerPaddingHorizontal),
                            color = MiuixTheme.colorScheme.dividerLine,
                        )
                        FontOption(
                            text = tr("theme.font_scope_all"),
                            selected = fontScope == AppFonts.SCOPE_ALL,
                            onClick = { onUpdateAppearance { copy(fontScope = AppFonts.SCOPE_ALL) } },
                        )
                        HorizontalDivider(
                            Modifier.padding(horizontal = GlassPopupDefaults.DividerPaddingHorizontal),
                            color = MiuixTheme.colorScheme.dividerLine,
                        )
                        FontOption(
                            text = tr("theme.font_scope_quote"),
                            selected = AppFonts.quoteScoped(fontScope),
                            onClick = { toggleQuote() },
                        )
                        FontOption(
                            text = tr("theme.font_scope_banner"),
                            selected = AppFonts.bannerScoped(fontScope),
                            onClick = { toggleBanner() },
                        )
                    }
                }
            }
        }
    }

    DialogHost((downloading || downloadFailed) && !downloadHidden) { finished ->
        AppDialog(
            show = (downloading || downloadFailed) && !downloadHidden,
            title = if (downloadFailed) tr("theme.font_download_failed") else tr("theme.font_downloading"),
            onDismiss = { if (downloadFailed) FontDownloads.reset() },
            onDismissFinished = finished,
        ) {
            Text(
                when {
                    downloadFailed -> tr("theme.font_download_failed_summary")
                    selectingRoute -> tr("theme.font_selecting_route")
                    downloadMirror != null -> tr(
                        "theme.font_download_progress_mirror",
                        downloadMirror,
                        (downloadProgress * 100).toInt(),
                    )
                    else -> tr("theme.font_download_progress", (downloadProgress * 100).toInt())
                },
                style = MiuixTheme.textStyles.body2,
                color = MiuixTheme.colorScheme.onSurfaceContainerVariant,
            )
            if (!downloadFailed) {
                LinearProgressIndicator(
                    progress = { downloadProgress.coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (downloadFailed) {
                    DialogAction(
                        text = tr("common.not_now"),
                        modifier = Modifier.weight(1f),
                        onClick = {
                            FontDownloads.reset()
                            onUpdateAppearance { copy(fontChoice = AppFonts.FOLLOW_SYSTEM) }
                        },
                    )
                    DialogAction(
                        text = tr("common.retry"),
                        modifier = Modifier.weight(1f),
                        role = GlassDialogButtonRole.Primary,
                        onClick = { FontDownloads.start(context) },
                    )
                } else {
                    DialogAction(
                        text = tr("common.cancel"),
                        modifier = Modifier.weight(1f),
                        onClick = {
                            FontDownloads.cancel(context)
                            onUpdateAppearance { copy(fontChoice = AppFonts.FOLLOW_SYSTEM) }
                        },
                    )
                    DialogAction(
                        text = tr("theme.font_background_download"),
                        modifier = Modifier.weight(1f),
                        role = GlassDialogButtonRole.Primary,
                        onClick = {
                            requestNotificationPermission()
                            // The service keeps running; only this dialog steps aside, and the
                            // notification takes over as the progress surface.
                            FontDownloads.hideDialog()
                            onNotice(tr("theme.font_background_started"))
                        },
                    )
                }
            }
        }
    }

    // Downloading the serif is a one-off ~60 MB, so the pick asks first instead of silently spending
    // the user's data.
    DialogHost(confirmSerifDownload) { finished ->
        AppDialog(
            show = confirmSerifDownload,
            title = serifName(),
            onDismiss = { confirmSerifDownload = false },
            onDismissFinished = finished,
        ) {
            Note(tr("theme.font_download_confirm", serifDownloadMb))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                DialogAction(
                    text = tr("common.cancel"),
                    modifier = Modifier.weight(1f),
                    onClick = { confirmSerifDownload = false },
                )
                DialogAction(
                    text = tr("theme.font_download_start"),
                    modifier = Modifier.weight(1f),
                    role = GlassDialogButtonRole.Primary,
                    onClick = {
                        confirmSerifDownload = false
                        onUpdateAppearance { copy(fontChoice = AppFonts.DOWNLOADED_SERIF) }
                        FontDownloads.start(context)
                    },
                )
            }
        }
    }

    if (importError != null) {
        DialogHost(true) { finished ->
            AppDialog(show = true, title = tr("theme.font"), onDismiss = { importError = null },
                onDismissFinished = finished) {
                Text(importError.orEmpty(), style = MiuixTheme.textStyles.body2,
                    color = MiuixTheme.colorScheme.onSurfaceContainerVariant)
                DialogAction(text = tr("common.confirm"), onClick = { importError = null })
            }
        }
    }

    // Long-pressing the downloaded serif row offers to free its ~60 MB; the file comes back with a
    // fresh download because selecting the option checks the device before using it.
    DialogHost(confirmDelete) { finished ->
        AppDialog(
            show = confirmDelete,
            title = tr("theme.font_delete_title"),
            onDismiss = { confirmDelete = false },
            onDismissFinished = finished,
        ) {
            Note(tr("theme.font_delete_message", AppFonts.SERIF_DOWNLOAD_MB))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                DialogAction(
                    text = tr("common.cancel"),
                    modifier = Modifier.weight(1f),
                    onClick = { confirmDelete = false },
                )
                DialogAction(
                    text = tr("common.delete"),
                    modifier = Modifier.weight(1f),
                    role = GlassDialogButtonRole.Destructive,
                    onClick = {
                        AppFonts.deleteSerif(context)
                        fontVersion++
                        // The row would otherwise keep claiming the serif while the system face renders.
                        if (choice == AppFonts.DOWNLOADED_SERIF) {
                            onUpdateAppearance { copy(fontChoice = AppFonts.FOLLOW_SYSTEM) }
                        }
                        confirmDelete = false
                    },
                )
            }
        }
    }
}

/**
 * A popup row that keeps the two groups readable but never shows a tick on group titles.
 *
 * A row with [onLongClick] is drawn locally: Miuix's `GlassPopupItem` is selectable-only, so it
 * cannot report a hold. The local copy mirrors the Miuix layout values (paddings, pressed
 * indication, tick) so the menu still looks like one component.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FontOption(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    summary: String? = null,
    enabled: Boolean = true,
    onLongClick: (() -> Unit)? = null,
) {
    if (onLongClick == null) {
        GlassPopupItem(
            text = text,
            summary = summary,
            selected = selected,
            enabled = enabled,
            onClick = onClick,
        )
        return
    }
    val onSurface = MiuixTheme.colorScheme.onSurfaceContainer
    val variant = MiuixTheme.colorScheme.onSurfaceContainerVariant
    val accent = MiuixTheme.colorScheme.primary
    val pressedColor = GlassPopupDefaults.itemPressedColor()
    val interactionSource = remember { MutableInteractionSource() }
    val shape = remember { RoundedCornerShape(GlassPopupDefaults.ItemPressRadius) }
    val indication = remember(pressedColor) {
        MiuixIndication(color = pressedColor.copy(alpha = 1f), pressAlpha = pressedColor.alpha)
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = GlassPopupDefaults.ItemMinHeight)
            .padding(horizontal = GlassPopupDefaults.ItemPressInset)
            .clip(shape)
            .combinedClickable(
                enabled = enabled,
                onClick = onClick,
                onLongClick = onLongClick,
                indication = indication,
                interactionSource = interactionSource,
            )
            .padding(
                horizontal = GlassPopupDefaults.ItemPaddingHorizontal - GlassPopupDefaults.ItemPressInset,
                vertical = GlassPopupDefaults.ItemPaddingVertical,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = text,
                fontSize = MiuixTheme.textStyles.body1.fontSize,
                fontWeight = FontWeight.Medium,
                color = if (selected) accent else onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (summary != null) {
                Text(
                    text = summary,
                    style = MiuixTheme.textStyles.body2,
                    color = variant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Icon(
            painter = rememberSymbolPainter(MiuixIcons.Symbol.Ok, weight = SymbolWeights.Max),
            contentDescription = null,
            modifier = Modifier
                .padding(start = GlassPopupDefaults.ItemIconGap)
                .size(GlassPopupDefaults.ItemTickSize),
            tint = if (selected) accent else Color.Transparent,
        )
    }
}

private const val SAMPLE_TEXT_CN = "睡起觉微寒 梅花鬓上残"
private const val SAMPLE_TEXT_EN = "The Quick Brown Fox Jumps"
private const val SAMPLE_TEXT_NUM = "0123456789 !@#$%&"

/**
 * The demo's three-line 24sp specimen. 全部生效 replaces the Miuix styles themselves, while the
 * partial scopes only hand the family to the banner or quote, so the specimen borrows those
 * locals to keep every line on the picked face either way.
 */
@Composable
internal fun FontPreviewCard() {
    val scopedFamily = LocalBannerFont.current ?: LocalQuoteFont.current
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.defaultColors(color = MiuixTheme.colorScheme.surfaceContainer),
        cornerRadius = AppCardRadius,
        insideMargin = PaddingValues(horizontal = 16.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = SAMPLE_TEXT_CN,
                style = MiuixTheme.textStyles.title2,
                color = MiuixTheme.colorScheme.onSurface,
                fontFamily = scopedFamily,
            )
            Text(
                text = SAMPLE_TEXT_EN,
                style = MiuixTheme.textStyles.title2,
                color = MiuixTheme.colorScheme.onSurface,
                fontFamily = scopedFamily,
            )
            Text(
                text = SAMPLE_TEXT_NUM,
                style = MiuixTheme.textStyles.title2,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                fontFamily = scopedFamily,
            )
        }
    }
}
