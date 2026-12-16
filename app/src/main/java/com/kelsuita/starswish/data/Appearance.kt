package com.kelsuita.starswish.data

import kotlinx.serialization.Serializable

/**
 * Highest valid [ThemePaletteStyle] ordinal (0..9, including Cmf).
 * Keep in sync with Miuix's `ThemePaletteStyle.entries.lastIndex`.
 */
const val PALETTE_STYLE_MAX = 9

/** Demo key colours: Default plus seven seeded colours (index 1..7). */
const val KEY_COLOR_COUNT = 7
val KEY_COLOR_VALUES = listOf(
    0xFF3482FF,
    0xFF36D167,
    0xFF7C4DFF,
    0xFFFFB21D,
    0xFFFF5722,
    0xFFE91E63,
    0xFF00BCD4,
)
val KEY_COLOR_LABELS = listOf(
    "theme.color_blue",
    "theme.color_green",
    "theme.color_purple",
    "theme.color_yellow",
    "theme.color_orange",
    "theme.color_pink",
    "theme.color_teal",
)

/**
 * Maps the old single accent choice (0 default, 1 Monet, 2 blue, 3 green, 4 orange, 5 purple)
 * onto the demo-style (Monet switch, key colour index) pair.
 */
fun migrateLegacyAccent(index: Int): Pair<Boolean, Int> = when (index) {
    0 -> false to 0
    1 -> true to 0
    2 -> true to 1
    3 -> true to 2
    4 -> true to 5
    5 -> true to 3
    else -> false to 0
}

/** Converts an old backup's legacy accent field once, without touching new selections. */
fun Appearance.migratedAccent(): Appearance {
    if (monetEnabled || keyColorIndex != 0 || accentIndex == 0) {
        return if (accentIndex != 0) copy(accentIndex = 0) else this
    }
    val (monet, key) = migrateLegacyAccent(accentIndex)
    return copy(monetEnabled = monet, keyColorIndex = key, accentIndex = 0)
}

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
    /** 0 is Miuix, 1 is Miuix Glass, 2 is Liquid Glass. */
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
    /** 0 follows the system font, 1 is the downloaded Dream Han Serif, 2 is the user's own file. */
    val fontChoice: Int = AppFonts.FOLLOW_SYSTEM,
    /** 0 applies the chosen font to the whole app, 1 only to the home banner title. */
    val fontScope: Int = AppFonts.SCOPE_ALL,
    /** Base weight of a custom or downloaded font; 400 is the stock regular. 100..900 in steps of 100. */
    val fontWeight: Int = AppFonts.DEFAULT_WEIGHT,
    /** Bold the quote body. The legacy field name is kept so existing backups still restore it. */
    val boldSingleWeightQuote: Boolean = false,
    /** Let an edge swipe dismiss the current route, independent of system predictive back. */
    val swipeBackEnabled: Boolean = true,
    /** 0 lets the pager use Compose's native gestures, 1 uses Miuix's cross-axis interception. */
    val pagerInterceptionMode: Int = 1,
    /** Density multiplier for the whole app, 0.8..1.1, 1 is the system scale. */
    val uiScale: Float = UI_SCALE_DEFAULT,
    /** Show wish/account counts as badges on the navigation items. */
    val navBadgeEnabled: Boolean = true,
    /** Demo-style Monet dynamic colour switch. */
    val monetEnabled: Boolean = false,
    /** 0 is Default (wallpaper), 1..7 are the demo Key Colors. */
    val keyColorIndex: Int = 0,
)

/** The quote body is bolded on request; the setting is shared by the home and settings cards. */
val Appearance.boldQuote: Boolean
    get() = boldSingleWeightQuote

/** Devices without a wallpaper palette can still generate a scheme from a fixed seed. */
internal fun Appearance.withMonet(enabled: Boolean, wallpaperAvailable: Boolean): Appearance = copy(
    monetEnabled = enabled,
    keyColorIndex = if (enabled && !wallpaperAvailable && keyColorIndex == 0) 1 else keyColorIndex,
)
