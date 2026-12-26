package com.kelsuita.starswish

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.kelsuita.starswish.data.Languages
import com.kelsuita.starswish.data.tr
import com.kelsuita.starswish.ui.AboutEntryIcon
import com.kelsuita.starswish.ui.AppCardRadius
import com.kelsuita.starswish.ui.BackupSyncEntryIcon
import com.kelsuita.starswish.ui.DeveloperEntryIcon
import com.kelsuita.starswish.ui.ImportExportEntryIcon
import com.kelsuita.starswish.ui.NotificationsEntryIcon
import com.kelsuita.starswish.ui.Panel
import com.kelsuita.starswish.ui.QuoteEntryIcon
import com.kelsuita.starswish.ui.SecurityPrivacyEntryIcon
import com.kelsuita.starswish.ui.ThemeEntryIcon
import com.kelsuita.starswish.ui.iconClose
import com.kelsuita.starswish.ui.iconSearch
import com.kelsuita.starswish.ui.statusChipBackground
import com.kelsuita.starswish.ui.statusChipContent
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.glass.GlassSearchOverlay
import top.yukonga.miuix.kmp.glass.GlassSearchOverlayDefaults
import top.yukonga.miuix.kmp.squircle.squircleSurface
import top.yukonga.miuix.kmp.theme.MiuixTheme

internal enum class SettingsSearchGroup(val labelKey: String) {
    Theme("theme.title"),
    Quote("settings.quote"),
    ImportExport("settings.import_export"),
    BackupSync("settings.backup_sync"),
    Notifications("notify.title"),
    SecurityPrivacy("settings.security_privacy"),
    About("about.title"),
    Developer("settings.developer_options"),
}

internal data class SettingsSearchEntry(
    val group: SettingsSearchGroup,
    val title: String,
    val summary: String?,
    val ancestors: List<String>,
    val targetPage: Int,
    val flashKey: String = title,
) {
    val breadcrumb: String get() = (ancestors + title).joinToString(" / ")
}

internal data class SettingsSearchScope(
    val monetEnabled: Boolean = false,
    val monetAvailable: Boolean = true,
    val effectiveKeyColor: Int = 0,
    val sdkInt: Int = 34,
    val floatingNavBar: Boolean = false,
    val predictiveBackEnabled: Boolean = true,
    val hasBannerGoals: Boolean = true,
    val fontSelected: Boolean = false,
    val quoteEnabled: Boolean = true,
    val showHitokotoTypes: Boolean = true,
    val showQuoteLanguage: Boolean = true,
    val readerAppEnabled: Boolean = false,
    val webDavReadMode: Boolean = false,
    val starroadReaderMode: Boolean = false,
    val monthlyReminder: Boolean = false,
    val appLockEnabled: Boolean = false,
    val persistUnlocked: Boolean = false,
    val biometricEnabled: Boolean = false,
    val developerMode: Boolean = false,
    val liquidBarBlurAvailable: Boolean = false,
)

internal fun settingsSearchIndex(
    scope: SettingsSearchScope,
    label: (String) -> String = ::tr,
): List<SettingsSearchEntry> = buildList {
    fun entry(
        group: SettingsSearchGroup,
        title: String,
        targetPage: Int,
        summary: String? = null,
        section: String? = null,
        flashKey: String = title,
    ) = add(
        SettingsSearchEntry(
            group = group,
            title = title,
            summary = summary,
            ancestors = listOfNotNull(label(group.labelKey), section),
            targetPage = targetPage,
            flashKey = flashKey,
        ),
    )

    // Theme settings (route 4, plus sub-routes 11 & 12)
    val theme = SettingsSearchGroup.Theme
    val themeModeTitle = "${label("theme.light")} / ${label("theme.dark")} / ${label("settings.follow_system")}"
    entry(theme, themeModeTitle, 4, flashKey = label("settings.follow_system"))
    entry(
        theme,
        label("theme.monet"),
        4,
        summary = if (scope.monetAvailable) label("theme.monet_switch_summary") else label("theme.custom_seed_only"),
        section = label("settings.theme"),
    )
    if (scope.monetEnabled) {
        entry(theme, label("theme.key_color"), 4, section = label("settings.theme"))
        entry(theme, label("theme.pure_black"), 4, summary = label("theme.pure_black_summary"), section = label("settings.theme"))
        if (scope.effectiveKeyColor != 0) {
            entry(theme, label("theme.palette_style"), 4, summary = label("theme.monet_summary"), section = label("settings.theme"))
            entry(theme, label("theme.color_spec"), 4, summary = label("theme.material3_palette"), section = label("settings.theme"))
        }
    }
    entry(theme, label("theme.blur"), 4, section = label("settings.theme"))
    val fontSection = label("theme.font")
    entry(theme, label("theme.font"), 4)
    entry(theme, label("theme.font_select"), 11, section = fontSection)
    if (scope.fontSelected) {
        entry(theme, label("theme.font_scope"), 11, section = fontSection)
        entry(theme, label("theme.font_weight"), 11, section = fontSection)
    }
    val interactionSection = label("settings.interaction")
    val navSection = label("settings.navigation")
    entry(theme, navSection, 4, summary = label("settings.navigation_summary"), section = interactionSection)
    entry(theme, label("settings.floating_bar_enabled"), 12, section = navSection)
    if (scope.floatingNavBar) {
        entry(theme, label("settings.floating_bar_style"), 12, section = navSection)
    }
    entry(theme, label("settings.status_bar_badge"), 12, section = navSection)
    if (scope.sdkInt >= 33) {
        entry(theme, label("settings.predictive_back"), 4, summary = label("settings.predictive_back_summary"), section = interactionSection)
        if (scope.predictiveBackEnabled && scope.sdkInt >= 34) {
            entry(theme, label("settings.predictive_back_fix"), 4, section = interactionSection)
        }
    }
    entry(theme, label("settings.swipe_back"), 4, summary = label("settings.swipe_back_summary"), section = interactionSection)
    entry(theme, label("settings.pager_gesture"), 4, summary = label("settings.pager_gesture_summary"), section = interactionSection)
    entry(theme, label("settings.page_scale"), 4, summary = label("settings.page_scale_summary"), section = interactionSection)
    val homeSection = label("nav.home")
    entry(theme, label("settings.banner_decimals"), 4, section = homeSection)
    if (scope.hasBannerGoals) {
        entry(theme, label("home.banner_goal"), 4, section = homeSection)
    }
    entry(theme, label("settings.collapse_card_actions"), 4, section = homeSection)

    // Quote settings (route 13, sub-route 15)
    val quote = SettingsSearchGroup.Quote
    entry(quote, label("settings.quote_enable"), 13, summary = label("settings.quote_summary"))
    entry(quote, label("settings.favorite_quotes"), 15)
    if (scope.quoteEnabled) {
        entry(quote, label("settings.quote_service"), 13, summary = label("settings.quote_services_summary"))
        if (scope.showHitokotoTypes) entry(quote, label("settings.quote_types"), 13)
        if (scope.showQuoteLanguage) entry(quote, label("settings.quote_language"), 13)
        val styleSection = label("settings.quote_style")
        entry(quote, label("settings.quote_style_font_size"), 13, section = styleSection)
        entry(quote, label("settings.quote_style_bold"), 13, section = styleSection)
        entry(quote, label("settings.quote_style_letter_spacing"), 13, section = styleSection)
        entry(quote, label("settings.quote_style_line_height"), 13, section = styleSection)
        entry(quote, label("settings.quote_style_indent"), 13, section = styleSection)
        val sigSection = label("settings.quote_signature")
        entry(quote, label("settings.quote_signature_content"), 13, section = sigSection)
        entry(quote, label("settings.quote_style_attribution_size"), 13, section = sigSection)
        entry(quote, label("settings.quote_style_italic"), 13, section = sigSection)
        val quoteIntSection = label("settings.quote_interaction")
        entry(quote, label("settings.quote_placement"), 13, section = quoteIntSection)
        entry(quote, label("settings.quote_refresh_on_launch"), 13, section = quoteIntSection)
        entry(quote, label("settings.quote_tap_to_refresh"), 13, section = quoteIntSection)
    }

    // Import & export (route 5)
    val importExport = SettingsSearchGroup.ImportExport
    entry(importExport, label("backup.export"), 5, summary = label("backup.export_summary"))
    entry(importExport, label("backup.import"), 5, summary = label("settings.import_export_summary_short"))

    // Backup & sync (route 22, sub-routes 19 & 23)
    val sync = SettingsSearchGroup.BackupSync
    entry(sync, label("settings.read_app"), 22, summary = label("settings.read_app_xiaoxing_summary"))
    if (scope.readerAppEnabled) {
        entry(
            sync,
            label("settings.account_read_mode"),
            22,
            summary = if (scope.starroadReaderMode) label("settings.account_read_mode_starroad_summary")
            else label("settings.account_read_mode_summary"),
        )
        if (scope.webDavReadMode) {
            entry(sync, label("settings.webdav_read_config"), 22, summary = label("settings.webdav_read_config_summary"))
        }
        if (scope.starroadReaderMode) {
            entry(sync, label("settings.starroad_auto_sync"), 22, summary = label("settings.starroad_auto_sync_summary"))
        }
    }
    val webDavSection = label("backup.webdav_title")
    entry(sync, label("backup.webdav_title"), 19)
    entry(sync, label("backup.webdav_backup_now"), 19, section = webDavSection)
    entry(sync, label("backup.webdav_restore"), 19, section = webDavSection)
    entry(sync, label("backup.webdav_auto_switch"), 19, section = webDavSection)
    entry(sync, label("backup.auto_interval_title"), 19, summary = label("backup.webdav_auto_title"), section = webDavSection, flashKey = "webdav:${label("backup.auto_interval_title")}")
    entry(sync, label("backup.auto_retention_title"), 19, summary = label("backup.webdav_auto_title"), section = webDavSection, flashKey = "webdav:${label("backup.auto_retention_title")}")
    entry(sync, label("backup.auto_wifi_only"), 19, summary = label("backup.webdav_auto_wifi_only_summary"), section = webDavSection, flashKey = "webdav:${label("backup.auto_wifi_only")}")
    entry(sync, label("backup.quick_sync_switch"), 19, section = webDavSection)
    entry(sync, label("backup.webdav_settings"), 19, section = webDavSection)
    val localSection = label("backup.local_title")
    entry(sync, label("backup.local_title"), 23)
    entry(sync, label("backup.local_folder"), 23, section = localSection)
    entry(sync, label("backup.local_backup_now"), 23, section = localSection)
    entry(sync, label("backup.local_restore"), 23, section = localSection)
    entry(sync, label("backup.local_auto_switch"), 23, section = localSection)
    entry(sync, label("backup.auto_interval_title"), 23, summary = label("backup.local_title"), section = localSection, flashKey = "local:${label("backup.auto_interval_title")}")
    entry(sync, label("backup.auto_retention_title"), 23, summary = label("backup.local_title"), section = localSection, flashKey = "local:${label("backup.auto_retention_title")}")
    entry(sync, label("backup.auto_wifi_only"), 23, summary = label("backup.local_auto_wifi_only_summary"), section = localSection, flashKey = "local:${label("backup.auto_wifi_only")}")

    // Notifications (route 17)
    val notifications = SettingsSearchGroup.Notifications
    entry(notifications, label("notify.goal_title"), 17, summary = label("notify.goal_summary"))
    entry(notifications, label("notify.monthly_title"), 17, summary = label("notify.monthly_summary"))
    if (scope.monthlyReminder) {
        entry(notifications, label("notify.monthly_day"), 17)
    }
    entry(notifications, label("notify.update_title"), 17, summary = label("notify.update_summary"))

    // Security & privacy (route 21)
    val security = SettingsSearchGroup.SecurityPrivacy
    entry(security, label("app_lock.title"), 21, summary = label("app_lock.summary"))
    if (scope.appLockEnabled) {
        entry(security, label("app_lock.lock_now"), 21, summary = label("app_lock.lock_now_summary"))
        entry(security, label("app_lock.screen_off"), 21, summary = label("app_lock.screen_off_summary"))
        entry(security, label("app_lock.persist"), 21, summary = label("app_lock.persist_summary"))
        if (scope.persistUnlocked) {
            entry(security, label("app_lock.lock_after_reboot"), 21, summary = label("app_lock.lock_after_reboot_summary"))
        }
        entry(security, label("app_lock.section_auto"), 21, summary = label("app_lock.auto_summary"))
    }
    entry(security, label("app_lock.allow_screenshots"), 21, summary = label("app_lock.allow_screenshots_summary"), section = label("app_lock.section_privacy"))
    if (scope.appLockEnabled) {
        val bioSection = label("app_lock.section_biometric")
        entry(security, label("app_lock.biometric"), 21, summary = label("app_lock.biometric_summary"), section = bioSection)
        if (scope.biometricEnabled) {
            entry(security, label("app_lock.biometric_confirm"), 21, section = bioSection)
            entry(security, label("app_lock.auto_biometric"), 21, section = bioSection)
            entry(security, label("app_lock.biometric_timeout"), 21, section = bioSection)
        }
        val pwSection = label("app_lock.section_password")
        entry(security, label("app_lock.password_change"), 21, section = pwSection)
        entry(security, label("app_lock.forgot_password_title"), 21, section = pwSection)
    }

    // About (route 16, sub-route 14)
    val about = SettingsSearchGroup.About
    entry(about, label("about.check_update"), 16)
    entry(about, label("settings.language"), 16)
    entry(about, label("about.github_link"), 16)
    entry(about, label("about.gitee_link"), 16)
    entry(about, label("about.donate"), 16)
    entry(about, label("about.contributors"), 24)
    entry(about, label("about.credits"), 14, summary = label("about.credits_summary"))

    // Developer options (route 8)
    if (scope.developerMode) {
        val dev = SettingsSearchGroup.Developer
        entry(dev, label("settings.developer_options"), 8, summary = label("settings.developer_options_summary"))
        if (scope.liquidBarBlurAvailable) {
            entry(dev, label("settings.liquid_bar_blur"), 8, summary = label("settings.liquid_bar_blur_summary"))
        }
        entry(dev, label("settings.developer_branch"), 8)
    }
}

internal fun searchSettings(
    query: String,
    index: List<SettingsSearchEntry>,
): List<Pair<SettingsSearchGroup, List<SettingsSearchEntry>>> {
    val q = query.trim()
    if (q.isEmpty()) return emptyList()
    return index
        .filter {
            it.title.contains(q, ignoreCase = true) ||
                it.summary?.contains(q, ignoreCase = true) == true ||
                it.breadcrumb.contains(q, ignoreCase = true)
        }
        .sortedBy { if (it.title.contains(q, ignoreCase = true)) 0 else 1 }
        .groupBy { it.group }
        .toList()
}

/**
 * Full-screen Miuix 0.9.5 `GlassSearchOverlay` matching the Icons demo search experience,
 * triggered from the Settings TopAppBar search action button.
 */
@Composable
internal fun SettingsSearchOverlay(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    scope: SettingsSearchScope,
    blurEnabled: Boolean,
    wideLayout: Boolean,
    onEntryClick: (SettingsSearchEntry) -> Unit,
    modifier: Modifier = Modifier,
) {
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val layoutDirection = LocalLayoutDirection.current
    val listState = rememberLazyListState()
    val index = remember(scope, Languages.current) { settingsSearchIndex(scope) }

    LaunchedEffect(expanded) {
        if (expanded) listState.scrollToItem(0)
    }

    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val cutout = WindowInsets.displayCutout.asPaddingValues()
    val baseSide = if (wideLayout) 32.dp else 12.dp
    val sideStart = maxOf(baseSide, cutout.calculateStartPadding(layoutDirection))
    val sideEnd = maxOf(baseSide, cutout.calculateEndPadding(layoutDirection))
    val headerReserve = statusTop +
        GlassSearchOverlayDefaults.BarHeight +
        GlassSearchOverlayDefaults.VerticalPadding * 2 +
        8.dp

    GlassSearchOverlay(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        modifier = modifier,
        label = tr("settings.search_placeholder"),
        scrollOffset = {
            if (listState.firstVisibleItemIndex > 0) 100f
            else listState.firstVisibleItemScrollOffset.toFloat()
        },
        blurEnabled = blurEnabled,
        searchIcon = iconSearch,
        closeIcon = iconClose,
    ) { query ->
        LaunchedEffect(query) {
            listState.scrollToItem(0)
        }
        val groups = remember(query, index) { searchSettings(query, index) }
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = sideStart,
                end = sideEnd,
                top = headerReserve,
                bottom = navBottom + 16.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (query.isNotBlank() && groups.isEmpty()) {
                item(key = "settings_search_empty") {
                    SearchResultWidthSlot(wideLayout = wideLayout) {
                        Panel {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 18.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .squircleSurface(color = statusChipBackground(), cornerRadius = 15.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = iconSearch,
                                        contentDescription = null,
                                        modifier = Modifier.size(22.dp),
                                        tint = statusChipContent(),
                                    )
                                }
                                Text(
                                    text = tr("settings.search_empty_title"),
                                    style = MiuixTheme.textStyles.title4,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = tr("settings.search_empty_body"),
                                    style = MiuixTheme.textStyles.body2,
                                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                )
                            }
                        }
                    }
                }
            }
            groups.forEach { (group, entries) ->
                item(key = "search_${group.name}") {
                    SearchResultWidthSlot(wideLayout = wideLayout) {
                        Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius) {
                            Column(Modifier.fillMaxWidth()) {
                                entries.forEachIndexed { entryIndex, entry ->
                                    SettingsSearchResultRow(
                                        entry = entry,
                                        query = query,
                                        showIcon = entryIndex == 0,
                                        onClick = {
                                            focusManager.clearFocus()
                                            keyboardController?.hide()
                                            onEntryClick(entry)
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchResultWidthSlot(
    wideLayout: Boolean,
    content: @Composable () -> Unit,
) {
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
        Box(
            Modifier
                .then(if (wideLayout) Modifier.widthIn(max = 880.dp) else Modifier)
                .fillMaxWidth(),
        ) {
            content()
        }
    }
}

@Composable
private fun SettingsSearchResultRow(
    entry: SettingsSearchEntry,
    query: String,
    showIcon: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (showIcon) {
            SettingsSearchGroupIcon(entry.group)
            Spacer(Modifier.width(14.dp))
        } else {
            Spacer(Modifier.width(42.dp))
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = highlightedMatch(entry.title, query),
                style = MiuixTheme.textStyles.headline1,
                fontWeight = FontWeight.Medium,
                color = MiuixTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = entry.breadcrumb,
                style = MiuixTheme.textStyles.body2,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun SettingsSearchGroupIcon(group: SettingsSearchGroup) {
    when (group) {
        SettingsSearchGroup.Theme -> ThemeEntryIcon()
        SettingsSearchGroup.Quote -> QuoteEntryIcon()
        SettingsSearchGroup.ImportExport -> ImportExportEntryIcon()
        SettingsSearchGroup.BackupSync -> BackupSyncEntryIcon()
        SettingsSearchGroup.Notifications -> NotificationsEntryIcon()
        SettingsSearchGroup.SecurityPrivacy -> SecurityPrivacyEntryIcon()
        SettingsSearchGroup.About -> AboutEntryIcon()
        SettingsSearchGroup.Developer -> DeveloperEntryIcon()
    }
}

@Composable
private fun highlightedMatch(title: String, query: String): AnnotatedString {
    val q = query.trim()
    val accent = MiuixTheme.colorScheme.primary
    return remember(title, q, accent) {
        if (q.isEmpty()) {
            AnnotatedString(title)
        } else {
            buildAnnotatedString {
                var cursor = 0
                while (true) {
                    val idx = title.indexOf(q, startIndex = cursor, ignoreCase = true)
                    if (idx < 0) {
                        append(title.substring(cursor))
                        break
                    }
                    append(title.substring(cursor, idx))
                    withStyle(SpanStyle(color = accent)) {
                        append(title.substring(idx, idx + q.length))
                    }
                    cursor = idx + q.length
                }
            }
        }
    }
}
