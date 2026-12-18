// Copyright 2026, compose-miuix-ui contributors
// SPDX-License-Identifier: Apache-2.0

package com.kelsuita.starswish.ui

import androidx.compose.ui.graphics.vector.ImageVector
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.BackupData
import top.yukonga.miuix.kmp.icon.symbol.BankCards
import top.yukonga.miuix.kmp.icon.symbol.ChevronBackward
import top.yukonga.miuix.kmp.icon.symbol.ChevronForward
import top.yukonga.miuix.kmp.icon.symbol.Close1
import top.yukonga.miuix.kmp.icon.symbol.CloudFill
import top.yukonga.miuix.kmp.icon.symbol.DigitalStatistics
import top.yukonga.miuix.kmp.icon.symbol.Favorites
import top.yukonga.miuix.kmp.icon.symbol.Hide
import top.yukonga.miuix.kmp.icon.symbol.HomeScreen
import top.yukonga.miuix.kmp.icon.symbol.Info
import top.yukonga.miuix.kmp.icon.symbol.Link
import top.yukonga.miuix.kmp.icon.symbol.More
import top.yukonga.miuix.kmp.icon.symbol.Notifications
import top.yukonga.miuix.kmp.icon.symbol.Ok
import top.yukonga.miuix.kmp.icon.symbol.PrivacySecurity
import top.yukonga.miuix.kmp.icon.symbol.QuotationMarks
import top.yukonga.miuix.kmp.icon.symbol.Refresh
import top.yukonga.miuix.kmp.icon.symbol.Search
import top.yukonga.miuix.kmp.icon.symbol.SearchBoxClear
import top.yukonga.miuix.kmp.icon.symbol.Settings
import top.yukonga.miuix.kmp.icon.symbol.Show
import top.yukonga.miuix.kmp.icon.symbol.SystemPersonalization
import top.yukonga.miuix.kmp.icon.symbol.SystemUpdate
import top.yukonga.miuix.kmp.icon.symbol.Tune
import top.yukonga.miuix.kmp.symbol.toImageVector

// Miuix 0.9.5 moved the icon set to variable symbols; materialise each one once so a
// recomposition does not rebuild the vector outline.
internal val iconBack: ImageVector by lazy { MiuixIcons.Symbol.ChevronBackward.toImageVector() }
internal val iconChevronForward: ImageVector by lazy { MiuixIcons.Symbol.ChevronForward.toImageVector() }
internal val iconBankCards: ImageVector by lazy { MiuixIcons.Symbol.BankCards.toImageVector() }
internal val iconClose: ImageVector by lazy { MiuixIcons.Symbol.Close1.toImageVector() }
internal val iconStats: ImageVector by lazy { MiuixIcons.Symbol.DigitalStatistics.toImageVector() }
internal val iconFavorites: ImageVector by lazy { MiuixIcons.Symbol.Favorites.toImageVector() }
internal val iconHome: ImageVector by lazy { MiuixIcons.Symbol.HomeScreen.toImageVector() }
internal val iconLink: ImageVector by lazy { MiuixIcons.Symbol.Link.toImageVector() }
internal val iconMore: ImageVector by lazy { MiuixIcons.Symbol.More.toImageVector() }
internal val iconOk: ImageVector by lazy { MiuixIcons.Symbol.Ok.toImageVector() }
internal val iconRefresh: ImageVector by lazy { MiuixIcons.Symbol.Refresh.toImageVector() }
internal val iconSettings: ImageVector by lazy { MiuixIcons.Symbol.Settings.toImageVector() }
internal val iconShowPassword: ImageVector by lazy { MiuixIcons.Symbol.Show.toImageVector() }
internal val iconHidePassword: ImageVector by lazy { MiuixIcons.Symbol.Hide.toImageVector() }
internal val iconSystemUpdate: ImageVector by lazy { MiuixIcons.Symbol.SystemUpdate.toImageVector() }
internal val iconSearch: ImageVector by lazy { MiuixIcons.Symbol.Search.toImageVector() }
internal val iconSearchClear: ImageVector by lazy { MiuixIcons.Symbol.SearchBoxClear.toImageVector() }
internal val iconEntryTheme: ImageVector by lazy { MiuixIcons.Symbol.SystemPersonalization.toImageVector() }
internal val iconEntryQuote: ImageVector by lazy { MiuixIcons.Symbol.QuotationMarks.toImageVector() }
internal val iconEntryImportExport: ImageVector by lazy { MiuixIcons.Symbol.BackupData.toImageVector() }
internal val iconEntryBackupSync: ImageVector by lazy { MiuixIcons.Symbol.CloudFill.toImageVector() }
internal val iconEntryNotifications: ImageVector by lazy { MiuixIcons.Symbol.Notifications.toImageVector() }
internal val iconEntrySecurity: ImageVector by lazy { MiuixIcons.Symbol.PrivacySecurity.toImageVector() }
internal val iconEntryAbout: ImageVector by lazy { MiuixIcons.Symbol.Info.toImageVector() }
internal val iconEntryDeveloper: ImageVector by lazy { MiuixIcons.Symbol.Tune.toImageVector() }
