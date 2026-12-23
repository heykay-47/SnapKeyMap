package com.heykay.snapkeymap.ui

import android.app.UiModeManager
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import com.heykay.snapkeymap.Config
import com.heykay.snapkeymap.ThemeColors
import com.heykay.snapkeymap.ThemeMode

val ThemeMode.label: String
    get() = when (this) {
        ThemeMode.SYSTEM -> "System default"
        ThemeMode.LIGHT -> "Light"
        ThemeMode.DARK -> "Dark"
    }

val ThemeMode.icon: ImageVector
    get() = when (this) {
        ThemeMode.SYSTEM -> Icons.Rounded.BrightnessAuto
        ThemeMode.LIGHT -> Icons.Rounded.LightMode
        ThemeMode.DARK -> Icons.Rounded.DarkMode
    }

val ThemeColors.label: String
    get() = when (this) {
        ThemeColors.WALLPAPER -> "Wallpaper"
        ThemeColors.BLUE -> "Blue"
        ThemeColors.GREEN -> "Green"
        ThemeColors.AMBER -> "Amber"
        ThemeColors.MONO -> "Monochrome"
    }

val availableThemeColors: List<ThemeColors> =
    ThemeColors.entries.filter { shownThemeColors(it, Build.VERSION.SDK_INT) == it }

internal fun isDark(mode: ThemeMode, systemDark: Boolean): Boolean = when (mode) {
    ThemeMode.SYSTEM -> systemDark
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
}

@Composable
fun resolveDark(mode: ThemeMode): Boolean = isDark(mode, isSystemInDarkTheme())

// UiModeManager.MODE_NIGHT_AUTO set for an app follows the phone's dark theme setting.
internal val ThemeMode.appNightMode: Int
    get() = when (this) {
        ThemeMode.SYSTEM -> UiModeManager.MODE_NIGHT_AUTO
        ThemeMode.LIGHT -> UiModeManager.MODE_NIGHT_NO
        ThemeMode.DARK -> UiModeManager.MODE_NIGHT_YES
    }

@Composable
fun themeColorScheme(colors: ThemeColors, dark: Boolean, pureBlack: Boolean): ColorScheme {
    val context = LocalContext.current
    val shown = shownThemeColors(colors, Build.VERSION.SDK_INT)
    val scheme = if (shown == ThemeColors.WALLPAPER && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else {
        presetScheme(shown, dark)
    }
    return if (dark && pureBlack) {
        scheme.copy(
            background = Color.Black,
            surface = Color.Black,
            surfaceDim = Color.Black,
            surfaceContainerLowest = Color.Black,
        )
    } else {
        scheme
    }
}

@Composable
fun SnapTheme(config: Config, content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = themeColorScheme(config.themeColors, resolveDark(config.theme), config.pureBlack),
        content = content,
    )
}

private fun presetScheme(colors: ThemeColors, dark: Boolean): ColorScheme = when (colors) {
    ThemeColors.WALLPAPER, ThemeColors.BLUE -> if (dark) {
        darkColorScheme(
            primary = Color(0xFFB5C4FF), onPrimary = Color(0xFF00297A), primaryContainer = Color(0xFF0657EA),
            onPrimaryContainer = Color(0xFFDBE1FF), inversePrimary = Color(0xFF0051DF), secondary = Color(0xFFB5C4FF),
            onSecondary = Color(0xFF152C69), secondaryContainer = Color(0xFF2F4381), onSecondaryContainer = Color(0xFF9FB3F8),
            tertiary = Color(0xFFF0B0FF), onTertiary = Color(0xFF54006D), tertiaryContainer = Color(0xFF9A33BB),
            onTertiaryContainer = Color(0xFFFBD7FF), background = Color(0xFF11131B), onBackground = Color(0xFFE1E1EE),
            surface = Color(0xFF11131B), onSurface = Color(0xFFE1E1EE), surfaceVariant = Color(0xFF434655),
            onSurfaceVariant = Color(0xFFC3C5D8), surfaceTint = Color(0xFFB5C4FF), inverseSurface = Color(0xFFE1E1EE),
            inverseOnSurface = Color(0xFF2E3039), error = Color(0xFFFFB4AB), onError = Color(0xFF690005),
            errorContainer = Color(0xFF93000A), onErrorContainer = Color(0xFFFFDAD6), outline = Color(0xFF8D90A1),
            outlineVariant = Color(0xFF434655), scrim = Color(0xFF000000), surfaceBright = Color(0xFF373942),
            surfaceContainer = Color(0xFF1D1F28), surfaceContainerHigh = Color(0xFF282A33), surfaceContainerHighest = Color(0xFF32343E),
            surfaceContainerLow = Color(0xFF191B24), surfaceContainerLowest = Color(0xFF0C0E16), surfaceDim = Color(0xFF11131B),
        )
    } else {
        lightColorScheme(
            primary = Color(0xFF0042B7), onPrimary = Color(0xFFFFFFFF), primaryContainer = Color(0xFF0657EA),
            onPrimaryContainer = Color(0xFFDBE1FF), inversePrimary = Color(0xFFB5C4FF), secondary = Color(0xFF475B9B),
            onSecondary = Color(0xFFFFFFFF), secondaryContainer = Color(0xFFA5B9FF), onSecondaryContainer = Color(0xFF334886),
            tertiary = Color(0xFF7E0DA0), onTertiary = Color(0xFFFFFFFF), tertiaryContainer = Color(0xFF9A33BB),
            onTertiaryContainer = Color(0xFFFBD7FF), background = Color(0xFFFAF8FF), onBackground = Color(0xFF191B24),
            surface = Color(0xFFFAF8FF), onSurface = Color(0xFF191B24), surfaceVariant = Color(0xFFDFE1F4),
            onSurfaceVariant = Color(0xFF434655), surfaceTint = Color(0xFF0051DF), inverseSurface = Color(0xFF2E3039),
            inverseOnSurface = Color(0xFFF0F0FC), error = Color(0xFFBA1A1A), onError = Color(0xFFFFFFFF),
            errorContainer = Color(0xFFFFDAD6), onErrorContainer = Color(0xFF93000A), outline = Color(0xFF737687),
            outlineVariant = Color(0xFFC3C5D8), scrim = Color(0xFF000000), surfaceBright = Color(0xFFFAF8FF),
            surfaceContainer = Color(0xFFEDEDF9), surfaceContainerHigh = Color(0xFFE7E7F3), surfaceContainerHighest = Color(0xFFE1E1EE),
            surfaceContainerLow = Color(0xFFF3F3FF), surfaceContainerLowest = Color(0xFFFFFFFF), surfaceDim = Color(0xFFD9D9E5),
        )
    }
    ThemeColors.GREEN -> if (dark) {
        darkColorScheme(
            primary = Color(0xFFA1D39A), onPrimary = Color(0xFF0A390F), primaryContainer = Color(0xFF245024),
            onPrimaryContainer = Color(0xFFBCF0B4), inversePrimary = Color(0xFF3C6939), secondary = Color(0xFFBACCB3),
            onSecondary = Color(0xFF253423), secondaryContainer = Color(0xFF3B4B38), onSecondaryContainer = Color(0xFFD6E8CE),
            tertiary = Color(0xFFA0CFD4), onTertiary = Color(0xFF00363B), tertiaryContainer = Color(0xFF1F4D52),
            onTertiaryContainer = Color(0xFFBCEBF0), background = Color(0xFF10140F), onBackground = Color(0xFFE0E4DB),
            surface = Color(0xFF10140F), onSurface = Color(0xFFE0E4DB), surfaceVariant = Color(0xFF424940),
            onSurfaceVariant = Color(0xFFC2C9BD), surfaceTint = Color(0xFFA1D39A), inverseSurface = Color(0xFFE0E4DB),
            inverseOnSurface = Color(0xFF2D322C), error = Color(0xFFFFB4AB), onError = Color(0xFF690005),
            errorContainer = Color(0xFF93000A), onErrorContainer = Color(0xFFFFDAD6), outline = Color(0xFF8C9388),
            outlineVariant = Color(0xFF424940), scrim = Color(0xFF000000), surfaceBright = Color(0xFF363A34),
            surfaceContainer = Color(0xFF1D211B), surfaceContainerHigh = Color(0xFF272B25), surfaceContainerHighest = Color(0xFF323630),
            surfaceContainerLow = Color(0xFF191D17), surfaceContainerLowest = Color(0xFF0B0F0A), surfaceDim = Color(0xFF10140F),
        )
    } else {
        lightColorScheme(
            primary = Color(0xFF3C6939), onPrimary = Color(0xFFFFFFFF), primaryContainer = Color(0xFFBCF0B4),
            onPrimaryContainer = Color(0xFF245024), inversePrimary = Color(0xFFA1D39A), secondary = Color(0xFF52634F),
            onSecondary = Color(0xFFFFFFFF), secondaryContainer = Color(0xFFD6E8CE), onSecondaryContainer = Color(0xFF3B4B38),
            tertiary = Color(0xFF38656A), onTertiary = Color(0xFFFFFFFF), tertiaryContainer = Color(0xFFBCEBF0),
            onTertiaryContainer = Color(0xFF1F4D52), background = Color(0xFFF7FBF1), onBackground = Color(0xFF191D17),
            surface = Color(0xFFF7FBF1), onSurface = Color(0xFF191D17), surfaceVariant = Color(0xFFDEE5D8),
            onSurfaceVariant = Color(0xFF424940), surfaceTint = Color(0xFF3C6939), inverseSurface = Color(0xFF2D322C),
            inverseOnSurface = Color(0xFFEFF2E9), error = Color(0xFFBA1A1A), onError = Color(0xFFFFFFFF),
            errorContainer = Color(0xFFFFDAD6), onErrorContainer = Color(0xFF93000A), outline = Color(0xFF72796F),
            outlineVariant = Color(0xFFC2C9BD), scrim = Color(0xFF000000), surfaceBright = Color(0xFFF7FBF1),
            surfaceContainer = Color(0xFFECEFE6), surfaceContainerHigh = Color(0xFFE6E9E0), surfaceContainerHighest = Color(0xFFE0E4DB),
            surfaceContainerLow = Color(0xFFF1F5EB), surfaceContainerLowest = Color(0xFFFFFFFF), surfaceDim = Color(0xFFD8DBD2),
        )
    }
    ThemeColors.AMBER -> if (dark) {
        darkColorScheme(
            primary = Color(0xFFF9BA72), onPrimary = Color(0xFF482A00), primaryContainer = Color(0xFF663D00),
            onPrimaryContainer = Color(0xFFFFDDBA), inversePrimary = Color(0xFF835414), secondary = Color(0xFFE0C1A3),
            onSecondary = Color(0xFF3F2D17), secondaryContainer = Color(0xFF58432B), onSecondaryContainer = Color(0xFFFDDDBD),
            tertiary = Color(0xFFBDCD9D), onTertiary = Color(0xFF283412), tertiaryContainer = Color(0xFF3E4B26),
            onTertiaryContainer = Color(0xFFD8E9B7), background = Color(0xFF18120C), onBackground = Color(0xFFEEE0D5),
            surface = Color(0xFF18120C), onSurface = Color(0xFFEEE0D5), surfaceVariant = Color(0xFF50453A),
            onSurfaceVariant = Color(0xFFD4C4B5), surfaceTint = Color(0xFFF9BA72), inverseSurface = Color(0xFFEEE0D5),
            inverseOnSurface = Color(0xFF372F27), error = Color(0xFFFFB4AB), onError = Color(0xFF690005),
            errorContainer = Color(0xFF93000A), onErrorContainer = Color(0xFFFFDAD6), outline = Color(0xFF9D8E81),
            outlineVariant = Color(0xFF50453A), scrim = Color(0xFF000000), surfaceBright = Color(0xFF403830),
            surfaceContainer = Color(0xFF251E17), surfaceContainerHigh = Color(0xFF302921), surfaceContainerHighest = Color(0xFF3B332C),
            surfaceContainerLow = Color(0xFF211A13), surfaceContainerLowest = Color(0xFF130D07), surfaceDim = Color(0xFF18120C),
        )
    } else {
        lightColorScheme(
            primary = Color(0xFF835414), onPrimary = Color(0xFFFFFFFF), primaryContainer = Color(0xFFFFDDBA),
            onPrimaryContainer = Color(0xFF663D00), inversePrimary = Color(0xFFF9BA72), secondary = Color(0xFF715A41),
            onSecondary = Color(0xFFFFFFFF), secondaryContainer = Color(0xFFFDDDBD), onSecondaryContainer = Color(0xFF58432B),
            tertiary = Color(0xFF55633C), onTertiary = Color(0xFFFFFFFF), tertiaryContainer = Color(0xFFD8E9B7),
            onTertiaryContainer = Color(0xFF3E4B26), background = Color(0xFFFFF8F4), onBackground = Color(0xFF211A13),
            surface = Color(0xFFFFF8F4), onSurface = Color(0xFF211A13), surfaceVariant = Color(0xFFF1E0D0),
            onSurfaceVariant = Color(0xFF50453A), surfaceTint = Color(0xFF835414), inverseSurface = Color(0xFF372F27),
            inverseOnSurface = Color(0xFFFDEEE3), error = Color(0xFFBA1A1A), onError = Color(0xFFFFFFFF),
            errorContainer = Color(0xFFFFDAD6), onErrorContainer = Color(0xFF93000A), outline = Color(0xFF827568),
            outlineVariant = Color(0xFFD4C4B5), scrim = Color(0xFF000000), surfaceBright = Color(0xFFFFF8F4),
            surfaceContainer = Color(0xFFFAEBE0), surfaceContainerHigh = Color(0xFFF4E6DA), surfaceContainerHighest = Color(0xFFEEE0D5),
            surfaceContainerLow = Color(0xFFFFF1E6), surfaceContainerLowest = Color(0xFFFFFFFF), surfaceDim = Color(0xFFE5D8CC),
        )
    }
    ThemeColors.MONO -> if (dark) {
        darkColorScheme(
            primary = Color(0xFFFFFFFF), onPrimary = Color(0xFF1B1B1B), primaryContainer = Color(0xFFD4D4D4),
            onPrimaryContainer = Color(0xFF000000), inversePrimary = Color(0xFF5E5E5E), secondary = Color(0xFFC6C6C6),
            onSecondary = Color(0xFF1B1B1B), secondaryContainer = Color(0xFF474747), onSecondaryContainer = Color(0xFFE2E2E2),
            tertiary = Color(0xFFE2E2E2), onTertiary = Color(0xFF1B1B1B), tertiaryContainer = Color(0xFF919191),
            onTertiaryContainer = Color(0xFF000000), background = Color(0xFF131313), onBackground = Color(0xFFE2E2E2),
            surface = Color(0xFF131313), onSurface = Color(0xFFE2E2E2), surfaceVariant = Color(0xFF474747),
            onSurfaceVariant = Color(0xFFC6C6C6), surfaceTint = Color(0xFFFFFFFF), inverseSurface = Color(0xFFE2E2E2),
            inverseOnSurface = Color(0xFF303030), error = Color(0xFFFFB4AB), onError = Color(0xFF690005),
            errorContainer = Color(0xFF93000A), onErrorContainer = Color(0xFFFFDAD6), outline = Color(0xFF919191),
            outlineVariant = Color(0xFF474747), scrim = Color(0xFF000000), surfaceBright = Color(0xFF393939),
            surfaceContainer = Color(0xFF1F1F1F), surfaceContainerHigh = Color(0xFF2A2A2A), surfaceContainerHighest = Color(0xFF353535),
            surfaceContainerLow = Color(0xFF1B1B1B), surfaceContainerLowest = Color(0xFF0E0E0E), surfaceDim = Color(0xFF131313),
        )
    } else {
        lightColorScheme(
            primary = Color(0xFF000000), onPrimary = Color(0xFFE2E2E2), primaryContainer = Color(0xFF3B3B3B),
            onPrimaryContainer = Color(0xFFFFFFFF), inversePrimary = Color(0xFFC6C6C6), secondary = Color(0xFF5E5E5E),
            onSecondary = Color(0xFFFFFFFF), secondaryContainer = Color(0xFFD4D4D4), onSecondaryContainer = Color(0xFF1B1B1B),
            tertiary = Color(0xFF3B3B3B), onTertiary = Color(0xFFE2E2E2), tertiaryContainer = Color(0xFF747474),
            onTertiaryContainer = Color(0xFFFFFFFF), background = Color(0xFFF9F9F9), onBackground = Color(0xFF1B1B1B),
            surface = Color(0xFFF9F9F9), onSurface = Color(0xFF1B1B1B), surfaceVariant = Color(0xFFE2E2E2),
            onSurfaceVariant = Color(0xFF474747), surfaceTint = Color(0xFF000000), inverseSurface = Color(0xFF303030),
            inverseOnSurface = Color(0xFFF1F1F1), error = Color(0xFFBA1A1A), onError = Color(0xFFFFFFFF),
            errorContainer = Color(0xFFFFDAD6), onErrorContainer = Color(0xFF410002), outline = Color(0xFF777777),
            outlineVariant = Color(0xFFC6C6C6), scrim = Color(0xFF000000), surfaceBright = Color(0xFFF9F9F9),
            surfaceContainer = Color(0xFFEEEEEE), surfaceContainerHigh = Color(0xFFE8E8E8), surfaceContainerHighest = Color(0xFFE2E2E2),
            surfaceContainerLow = Color(0xFFF3F3F3), surfaceContainerLowest = Color(0xFFFFFFFF), surfaceDim = Color(0xFFDADADA),
        )
    }
}
