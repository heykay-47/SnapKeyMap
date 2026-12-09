package com.heykay.snapkeymap.ui

import com.heykay.snapkeymap.ThemeColors

/** Android 12 (API 31) is the first version with wallpaper colours. */
private const val WALLPAPER_COLORS_SDK = 31

/** The colours the app shows for [chosen]. Wallpaper falls back to Blue below Android 12. */
internal fun shownThemeColors(chosen: ThemeColors, sdk: Int): ThemeColors =
    if (chosen == ThemeColors.WALLPAPER && sdk < WALLPAPER_COLORS_SDK) ThemeColors.BLUE else chosen
