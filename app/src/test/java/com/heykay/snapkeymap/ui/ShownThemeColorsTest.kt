package com.heykay.snapkeymap.ui

import com.heykay.snapkeymap.ThemeColors
import org.junit.Assert.assertEquals
import org.junit.Test

class ShownThemeColorsTest {
    private val presets = listOf(ThemeColors.BLUE, ThemeColors.GREEN, ThemeColors.AMBER, ThemeColors.MONO)

    @Test
    fun wallpaperFallsBackToBlueBelowAndroid12() {
        listOf(29, 30).forEach { sdk ->
            assertEquals("API $sdk", ThemeColors.BLUE, shownThemeColors(ThemeColors.WALLPAPER, sdk))
        }
    }

    @Test
    fun wallpaperStaysWallpaperFromAndroid12() {
        listOf(31, 36).forEach { sdk ->
            assertEquals("API $sdk", ThemeColors.WALLPAPER, shownThemeColors(ThemeColors.WALLPAPER, sdk))
        }
    }

    @Test
    fun presetsAreShownAsChosenOnEveryVersion() {
        listOf(29, 30, 31, 36).forEach { sdk ->
            presets.forEach { colors ->
                assertEquals("$colors on API $sdk", colors, shownThemeColors(colors, sdk))
            }
        }
    }
}
