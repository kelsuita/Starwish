package com.kelsuita.starswish.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.kelsuita.starswish.InterceptBack
import com.kelsuita.starswish.data.AppFonts
import com.kelsuita.starswish.data.Appearance
import com.kelsuita.starswish.data.tr
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.DropdownArrowEndAction
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.LinearProgressIndicator
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.glass.GlassDropdownPopup
import top.yukonga.miuix.kmp.glass.GlassPopupDefaults
import top.yukonga.miuix.kmp.glass.GlassPopupItem
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.TextStyles
import top.yukonga.miuix.kmp.utils.MiuixPopupUtils.Companion.PopupLayout

/** The family picked under 设置 → 主题设置 → 首页; null keeps every style's own family. */
val LocalBannerFont = staticCompositionLocalOf<FontFamily?> { null }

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

/** The family name, never translated. */
private const val NotoSerifName = "Noto Serif CJK"

/**
 * 自定义字体: one row opening a two-group dropdown — the font source, then the scope. Noto Serif
 * CJK is downloaded the first time it is picked; a custom file is copied into the app before it
 * becomes the selection, so the row only ever shows a font the UI can actually load.
 */
@Composable
internal fun FontPreference(
    appearance: Appearance,
    onUpdateAppearance: (Appearance.() -> Appearance) -> Unit,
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
    var notoReady by remember { mutableStateOf(AppFonts.notoDownloaded(context)) }
    var downloading by remember { mutableStateOf(false) }
    var progress by remember { mutableStateOf(0f) }
    var downloadFailed by remember { mutableStateOf(false) }
    var downloadJob by remember { mutableStateOf<Job?>(null) }
    var importError by remember { mutableStateOf<String?>(null) }
    val choice = appearance.fontChoice
    val scopeAll = appearance.fontScope == AppFonts.SCOPE_ALL

    val notoFamily = remember(notoReady, fontVersion) {
        if (notoReady) AppFonts.load(context, AppFonts.NOTO_SERIF) else null
    }
    val customFamily = remember(choice, fontVersion) {
        if (choice == AppFonts.CUSTOM) AppFonts.load(context, AppFonts.CUSTOM) else null
    }

    fun startDownload() {
        if (downloading) return
        downloading = true
        downloadFailed = false
        progress = 0f
        downloadJob = scope.launch {
            try {
                AppFonts.downloadNoto(context) { value -> progress = value }
                notoReady = true
                fontVersion++
                // Re-persist the choice now that the files exist, so appearance() reports it.
                onUpdateAppearance { copy(fontChoice = AppFonts.NOTO_SERIF) }
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                downloadFailed = true
            } finally {
                downloading = false
            }
        }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            try {
                AppFonts.importCustom(context, uri)
                fontVersion++
                onUpdateAppearance { copy(fontChoice = AppFonts.CUSTOM) }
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
            AppFonts.NOTO_SERIF -> {
                onUpdateAppearance { copy(fontChoice = AppFonts.NOTO_SERIF) }
                // The download dialog takes the screen, so the menu gets out of its way.
                if (!AppFonts.notoDownloaded(context)) {
                    expanded = false
                    startDownload()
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
            scopeAll -> tr("theme.font_scope_all")
            else -> tr("theme.font_scope_banner")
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
                    when (choice) {
                        AppFonts.NOTO_SERIF -> NotoSerifName
                        AppFonts.CUSTOM -> tr("theme.font_custom")
                        else -> tr("theme.font_system")
                    },
                    fontSize = MiuixTheme.textStyles.body2.fontSize,
                    color = actionColor,
                    textAlign = TextAlign.End,
                )
                DropdownArrowEndAction(actionColor = actionColor)
            }
        },
    )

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
                    val notoStyles = notoFamily?.let { family -> MiuixTheme.textStyles.withFontFamily(family) }
                    if (notoStyles != null) {
                        MiuixTheme(colors = MiuixTheme.colorScheme, textStyles = notoStyles) {
                            FontOption(
                                text = NotoSerifName,
                                selected = choice == AppFonts.NOTO_SERIF,
                                onClick = { select(AppFonts.NOTO_SERIF) },
                            )
                        }
                    } else {
                        FontOption(
                            text = NotoSerifName,
                            selected = choice == AppFonts.NOTO_SERIF,
                            summary = tr("theme.font_download_hint", AppFonts.NOTO_DOWNLOAD_MB),
                            onClick = { select(AppFonts.NOTO_SERIF) },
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
                    HorizontalDivider(
                        Modifier.padding(horizontal = GlassPopupDefaults.DividerPaddingHorizontal),
                        color = MiuixTheme.colorScheme.dividerLine,
                    )
                    FontOption(
                        text = tr("theme.font_scope_all"),
                        selected = scopeAll,
                        onClick = { onUpdateAppearance { copy(fontScope = AppFonts.SCOPE_ALL) } },
                    )
                    FontOption(
                        text = tr("theme.font_scope_banner"),
                        selected = !scopeAll,
                        onClick = { onUpdateAppearance { copy(fontScope = AppFonts.SCOPE_BANNER) } },
                    )
                }
            }
        }
    }

    DialogHost(downloading || downloadFailed) { finished ->
        AppDialog(
            show = downloading || downloadFailed,
            title = if (downloadFailed) tr("theme.font_download_failed") else tr("theme.font_downloading"),
            onDismiss = { if (downloadFailed) downloadFailed = false },
            onDismissFinished = finished,
        ) {
            Text(
                if (downloadFailed) tr("theme.font_download_failed_summary")
                else tr("theme.font_download_progress", (progress * 100).toInt()),
                style = MiuixTheme.textStyles.body2,
                color = MiuixTheme.colorScheme.onSurfaceContainerVariant,
            )
            if (!downloadFailed) {
                LinearProgressIndicator(
                    progress = { progress.coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (downloadFailed) {
                    DialogAction(
                        text = tr("common.not_now"),
                        modifier = Modifier.weight(1f),
                        onClick = {
                            downloadFailed = false
                            onUpdateAppearance { copy(fontChoice = AppFonts.FOLLOW_SYSTEM) }
                        },
                    )
                    DialogAction(
                        text = tr("common.retry"),
                        modifier = Modifier.weight(1f),
                        role = GlassDialogButtonRole.Primary,
                        onClick = { startDownload() },
                    )
                } else {
                    DialogAction(
                        text = tr("common.cancel"),
                        modifier = Modifier.weight(1f),
                        onClick = {
                            downloadJob?.cancel()
                            downloading = false
                            onUpdateAppearance { copy(fontChoice = AppFonts.FOLLOW_SYSTEM) }
                        },
                    )
                }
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
}

/** A popup row that keeps the two groups readable but never shows a tick on group titles. */
@Composable
private fun FontOption(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    summary: String? = null,
    enabled: Boolean = true,
) = GlassPopupItem(
    text = text,
    summary = summary,
    selected = selected,
    enabled = enabled,
    onClick = onClick,
)
