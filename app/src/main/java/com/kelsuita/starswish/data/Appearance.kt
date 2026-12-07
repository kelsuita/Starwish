package com.kelsuita.starswish.data

import kotlinx.serialization.Serializable

/**
 * Highest valid [ThemePaletteStyle] ordinal (0..9, including Cmf).
 * Keep in sync with Miuix's `ThemePaletteStyle.entries.lastIndex`.
 */
const val PALETTE_STYLE_MAX = 9

const val UI_SCALE_MIN = 0.8f
const val UI_SCALE_MAX = 1.1f
const val UI_SCALE_DEFAULT = 1f

fun normalizeUiScale(value: Float): Float =
    if (value.isFinite()) value.coerceIn(UI_SCALE_MIN, UI_SCALE_MAX) else UI_SCALE_DEFAULT

/** Theme 0 follows system. */
@Serializable
data class Appearance(
    val themeMode: Int = 0,
    val accentIndex: Int = 0,
    val featuredGoalId: String = "",
    val paletteStyle: Int = 0,
    val colorSpec: Int = 1,
    /**
     * On by default. Devices without runtime-shader support read this back as false;
     * [SavingsStore] only honours the stored value where blur can actually run.
     */
    val blurEnabled: Boolean = true,
    val pureBlackBackground: Boolean = false,
    val floatingNavBar: Boolean = false,
    /** 0 is the Miuix floating bar, 1 is the iOS-like floating bar. */
    val floatingNavBarStyle: Int = 0,
    /** Use the platform predictive-back animation for system back gestures. */
    val predictiveBackEnabled: Boolean = true,
    /** Decimal places shown on the home banner progress, 0 means a whole percent. */
    val bannerDecimals: Int = 0,
    /** Home banner shows every wish added up instead of one featured wish. */
    val bannerAllGoals: Boolean = false,
    /** Goal cards fold 更新余额 / 编辑 / 删除 into a corner menu instead of showing them inline. */
    val collapseCardActions: Boolean = false,
    val predictiveBackFix: Boolean = false,
    /** 0 follows the system font, 1 is the downloaded Noto Serif CJK, 2 is the user's own file. */
    val fontChoice: Int = AppFonts.FOLLOW_SYSTEM,
    /** 0 applies the chosen font to the whole app, 1 only to the home banner title. */
    val fontScope: Int = AppFonts.SCOPE_ALL,
    /** Base weight of a custom/Noto font; 400 is the stock regular. 100..900 in steps of 100. */
    val fontWeight: Int = AppFonts.DEFAULT_WEIGHT,
    /** A single-weight custom font can only fake bold, so the quote body is bolded synthetically. */
    val boldSingleWeightQuote: Boolean = false,
    /** Let an edge swipe dismiss the current route, independent of system predictive back. */
    val swipeBackEnabled: Boolean = true,
    /** 0 lets the pager use Compose's native gestures, 1 uses Miuix's cross-axis interception. */
    val pagerInterceptionMode: Int = 1,
    /** Density multiplier for the whole app, 0.8..1.1, 1 is the system scale. */
    val uiScale: Float = UI_SCALE_DEFAULT,
    /** Show wish/account counts as badges on the navigation items. */
    val navBadgeEnabled: Boolean = true,
)

/**
 * A single-weight font can only fake bold, so the quote opts into synthetic bold explicitly.
 * Scope rules match the quote card: the whole-app scope covers it, and so do the quote-only scopes.
 */
val Appearance.boldQuote: Boolean
    get() = boldSingleWeightQuote &&
        (fontScope == AppFonts.SCOPE_ALL || AppFonts.quoteScoped(fontScope))
