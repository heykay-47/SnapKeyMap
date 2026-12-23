package com.heykay.snapkeymap.ui

import com.heykay.snapkeymap.ThemeMode
import org.junit.Assert.assertEquals
import org.junit.Test

class StartupThemeTest {
    @Test
    fun appThemeOverridesThePhone() {
        listOf(false, true).forEach { systemDark ->
            assertEquals(true, isDark(ThemeMode.DARK, systemDark))
            assertEquals(false, isDark(ThemeMode.LIGHT, systemDark))
            assertEquals(systemDark, isDark(ThemeMode.SYSTEM, systemDark))
        }
    }

    @Test
    fun startingWindowUsesTheAppNightMode() {
        // UiModeManager: MODE_NIGHT_AUTO = 0, MODE_NIGHT_NO = 1, MODE_NIGHT_YES = 2.
        assertEquals(0, ThemeMode.SYSTEM.appNightMode)
        assertEquals(1, ThemeMode.LIGHT.appNightMode)
        assertEquals(2, ThemeMode.DARK.appNightMode)
    }
}
