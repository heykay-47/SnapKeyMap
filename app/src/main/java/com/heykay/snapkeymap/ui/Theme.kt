package com.heykay.snapkeymap.ui

import android.app.UiModeManager
import android.os.Build
import androidx.annotation.StringRes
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
import com.heykay.snapkeymap.R
import com.heykay.snapkeymap.ThemeColors
import com.heykay.snapkeymap.ThemeMode

@get:StringRes
val ThemeMode.label: Int
    get() = when (this) {
        ThemeMode.SYSTEM -> R.string.theme_system
        ThemeMode.LIGHT -> R.string.theme_light
        ThemeMode.DARK -> R.string.theme_dark
    }

val ThemeMode.icon: ImageVector
    get() = when (this) {
        ThemeMode.SYSTEM -> Icons.Rounded.BrightnessAuto
        ThemeMode.LIGHT -> Icons.Rounded.LightMode
        ThemeMode.DARK -> Icons.Rounded.DarkMode
    }

@get:StringRes
val ThemeColors.label: Int
    get() = when (this) {
        ThemeColors.WALLPAPER -> R.string.theme_wallpaper
        ThemeColors.BLUE -> R.string.theme_blue
        ThemeColors.GREEN -> R.string.theme_green
        ThemeColors.AMBER -> R.string.theme_amber
        ThemeColors.MONO -> R.string.theme_monochrome
        ThemeColors.PURPLE -> R.string.theme_purple
        ThemeColors.ROSE -> R.string.theme_rose
        ThemeColors.RED -> R.string.theme_red
        ThemeColors.TEAL -> R.string.theme_teal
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
    return if (dark && pureBlack) scheme.withPureBlack() else scheme
}

internal fun ColorScheme.withPureBlack(): ColorScheme = copy(
    background = Color.Black,
    surface = Color.Black,
    surfaceDim = Color.Black,
    surfaceContainerLowest = Color.Black,
)

@Composable
fun SnapTheme(config: Config, content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = themeColorScheme(config.themeColors, resolveDark(config.theme), config.pureBlack),
        content = content,
    )
}

internal fun presetScheme(colors: ThemeColors, dark: Boolean): ColorScheme = when (colors) {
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
    ThemeColors.PURPLE -> if (dark) {
        darkColorScheme(
            primary = Color(0xFFD0BCFF), onPrimary = Color(0xFF381E72), primaryContainer = Color(0xFF4F378B),
            onPrimaryContainer = Color(0xFFEADDFF), inversePrimary = Color(0xFF6750A4), secondary = Color(0xFFCCC2DC),
            onSecondary = Color(0xFF332D41), secondaryContainer = Color(0xFF4A4458), onSecondaryContainer = Color(0xFFE8DEF8),
            tertiary = Color(0xFFEFB8C8), onTertiary = Color(0xFF492532), tertiaryContainer = Color(0xFF633B48),
            onTertiaryContainer = Color(0xFFFFD8E4), background = Color(0xFF141218), onBackground = Color(0xFFE6E0E9),
            surface = Color(0xFF141218), onSurface = Color(0xFFE6E0E9), surfaceVariant = Color(0xFF49454F),
            onSurfaceVariant = Color(0xFFCAC4D0), surfaceTint = Color(0xFFD0BCFF), inverseSurface = Color(0xFFE6E0E9),
            inverseOnSurface = Color(0xFF322F35), error = Color(0xFFFFB4AB), onError = Color(0xFF690005),
            errorContainer = Color(0xFF93000A), onErrorContainer = Color(0xFFFFDAD6), outline = Color(0xFF938F99),
            outlineVariant = Color(0xFF49454F), scrim = Color(0xFF000000), surfaceBright = Color(0xFF3B383E),
            surfaceContainer = Color(0xFF211F26), surfaceContainerHigh = Color(0xFF2B2930), surfaceContainerHighest = Color(0xFF36343B),
            surfaceContainerLow = Color(0xFF1D1B20), surfaceContainerLowest = Color(0xFF0F0D13), surfaceDim = Color(0xFF141218),
        )
    } else {
        lightColorScheme(
            primary = Color(0xFF6750A4), onPrimary = Color(0xFFFFFFFF), primaryContainer = Color(0xFFEADDFF),
            onPrimaryContainer = Color(0xFF4F378B), inversePrimary = Color(0xFFD0BCFF), secondary = Color(0xFF625B71),
            onSecondary = Color(0xFFFFFFFF), secondaryContainer = Color(0xFFE8DEF8), onSecondaryContainer = Color(0xFF4A4458),
            tertiary = Color(0xFF7D5260), onTertiary = Color(0xFFFFFFFF), tertiaryContainer = Color(0xFFFFD8E4),
            onTertiaryContainer = Color(0xFF633B48), background = Color(0xFFFEF7FF), onBackground = Color(0xFF1D1B20),
            surface = Color(0xFFFEF7FF), onSurface = Color(0xFF1D1B20), surfaceVariant = Color(0xFFE7E0EC),
            onSurfaceVariant = Color(0xFF49454F), surfaceTint = Color(0xFF6750A4), inverseSurface = Color(0xFF322F35),
            inverseOnSurface = Color(0xFFF5EFF7), error = Color(0xFFBA1A1A), onError = Color(0xFFFFFFFF),
            errorContainer = Color(0xFFFFDAD6), onErrorContainer = Color(0xFF93000A), outline = Color(0xFF79747E),
            outlineVariant = Color(0xFFCAC4D0), scrim = Color(0xFF000000), surfaceBright = Color(0xFFFEF7FF),
            surfaceContainer = Color(0xFFF3EDF7), surfaceContainerHigh = Color(0xFFECE6F0), surfaceContainerHighest = Color(0xFFE6E0E9),
            surfaceContainerLow = Color(0xFFF7F2FA), surfaceContainerLowest = Color(0xFFFFFFFF), surfaceDim = Color(0xFFDED8E1),
        )
    }
    ThemeColors.ROSE -> if (dark) {
        darkColorScheme(
            primary = Color(0xFFFFAAD0), onPrimary = Color(0xFF61033A), primaryContainer = Color(0xFF7D214F),
            onPrimaryContainer = Color(0xFFFFD9E0), inversePrimary = Color(0xFF983D66), secondary = Color(0xFFDEBEC4),
            onSecondary = Color(0xFF402930), secondaryContainer = Color(0xFF584047), onSecondaryContainer = Color(0xFFFADAE0),
            tertiary = Color(0xFFF0BCA9), onTertiary = Color(0xFF4A271B), tertiaryContainer = Color(0xFF643E30),
            onTertiaryContainer = Color(0xFFFFDBCF), background = Color(0xFF181113), onBackground = Color(0xFFECDFDF),
            surface = Color(0xFF181113), onSurface = Color(0xFFECDFDF), surfaceVariant = Color(0xFF504346),
            onSurfaceVariant = Color(0xFFD2C2C4), surfaceTint = Color(0xFFFFAAD0), inverseSurface = Color(0xFFECDFDF),
            inverseOnSurface = Color(0xFF362E2F), error = Color(0xFFFFB4AB), onError = Color(0xFF690005),
            errorContainer = Color(0xFF93000A), onErrorContainer = Color(0xFFFFDAD6), outline = Color(0xFF9A8D90),
            outlineVariant = Color(0xFF504346), scrim = Color(0xFF000000), surfaceBright = Color(0xFF3F3738),
            surfaceContainer = Color(0xFF261E20), surfaceContainerHigh = Color(0xFF30282A), surfaceContainerHighest = Color(0xFF3B3335),
            surfaceContainerLow = Color(0xFF201A1B), surfaceContainerLowest = Color(0xFF130C0E), surfaceDim = Color(0xFF181113),
        )
    } else {
        lightColorScheme(
            primary = Color(0xFF983D66), onPrimary = Color(0xFFFFFFFF), primaryContainer = Color(0xFFFFCCE0),
            onPrimaryContainer = Color(0xFF7D214F), inversePrimary = Color(0xFFFFAAD0), secondary = Color(0xFF71575E),
            onSecondary = Color(0xFFFFFFFF), secondaryContainer = Color(0xFFFADAE0), onSecondaryContainer = Color(0xFF584047),
            tertiary = Color(0xFF7E5546), onTertiary = Color(0xFFFFFFFF), tertiaryContainer = Color(0xFFFFDBCF),
            onTertiaryContainer = Color(0xFF643E30), background = Color(0xFFFFF8F7), onBackground = Color(0xFF201A1B),
            surface = Color(0xFFFFF8F7), onSurface = Color(0xFF201A1B), surfaceVariant = Color(0xFFEFDFE0),
            onSurfaceVariant = Color(0xFF504346), surfaceTint = Color(0xFF983D66), inverseSurface = Color(0xFF362E2F),
            inverseOnSurface = Color(0xFFFAEEEE), error = Color(0xFFBA1A1A), onError = Color(0xFFFFFFFF),
            errorContainer = Color(0xFFFFDAD6), onErrorContainer = Color(0xFF93000A), outline = Color(0xFF807374),
            outlineVariant = Color(0xFFD2C2C4), scrim = Color(0xFF000000), surfaceBright = Color(0xFFFFF8F7),
            surfaceContainer = Color(0xFFF9ECED), surfaceContainerHigh = Color(0xFFF2E5E6), surfaceContainerHighest = Color(0xFFECDFDF),
            surfaceContainerLow = Color(0xFFFCF1F2), surfaceContainerLowest = Color(0xFFFFFFFF), surfaceDim = Color(0xFFE4D7D7),
        )
    }
    ThemeColors.RED -> if (dark) {
        darkColorScheme(
            primary = Color(0xFFFF8A80), onPrimary = Color(0xFF5C0008), primaryContainer = Color(0xFF501613),
            onPrimaryContainer = Color(0xFFFFDBD1), inversePrimary = Color(0xFF8A1016), secondary = Color(0xFFDEC0B7),
            onSecondary = Color(0xFF412A26), secondaryContainer = Color(0xFF59413C), onSecondaryContainer = Color(0xFFFADCD3),
            tertiary = Color(0xFFE3C499), onTertiary = Color(0xFF432D0C), tertiaryContainer = Color(0xFF5B4422),
            onTertiaryContainer = Color(0xFFF7E0C3), background = Color(0xFF181110), onBackground = Color(0xFFEBE0DB),
            surface = Color(0xFF181110), onSurface = Color(0xFFEBE0DB), surfaceVariant = Color(0xFF504441),
            onSurfaceVariant = Color(0xFFD2C3BE), surfaceTint = Color(0xFFFF8A80), inverseSurface = Color(0xFFEBE0DB),
            inverseOnSurface = Color(0xFF362F2C), error = Color(0xFFFFB4AB), onError = Color(0xFF690005),
            errorContainer = Color(0xFF850009), onErrorContainer = Color(0xFFFFDAD6), outline = Color(0xFF9A8E8B),
            outlineVariant = Color(0xFF504441), scrim = Color(0xFF000000), surfaceBright = Color(0xFF3F3835),
            surfaceContainer = Color(0xFF261E1C), surfaceContainerHigh = Color(0xFF302826), surfaceContainerHighest = Color(0xFF3B3331),
            surfaceContainerLow = Color(0xFF201B19), surfaceContainerLowest = Color(0xFF130C0B), surfaceDim = Color(0xFF181110),
        )
    } else {
        lightColorScheme(
            primary = Color(0xFF8A1016), onPrimary = Color(0xFFFFFFFF), primaryContainer = Color(0xFFFFB4AB),
            onPrimaryContainer = Color(0xFF6E0A10), inversePrimary = Color(0xFFFF8A80), secondary = Color(0xFF725852),
            onSecondary = Color(0xFFFFFFFF), secondaryContainer = Color(0xFFFADCD3), onSecondaryContainer = Color(0xFF59413C),
            tertiary = Color(0xFF735A36), onTertiary = Color(0xFFFFFFFF), tertiaryContainer = Color(0xFFF7E0C3),
            onTertiaryContainer = Color(0xFF5B4422), background = Color(0xFFFFF8F4), onBackground = Color(0xFF201B19),
            surface = Color(0xFFFFF8F4), onSurface = Color(0xFF201B19), surfaceVariant = Color(0xFFEEE0DA),
            onSurfaceVariant = Color(0xFF504441), surfaceTint = Color(0xFF8A1016), inverseSurface = Color(0xFF362F2C),
            inverseOnSurface = Color(0xFFF9EFEA), error = Color(0xFFBA1A1A), onError = Color(0xFFFFFFFF),
            errorContainer = Color(0xFFFFDAD6), onErrorContainer = Color(0xFF93000A), outline = Color(0xFF7F736F),
            outlineVariant = Color(0xFFD2C3BE), scrim = Color(0xFF000000), surfaceBright = Color(0xFFFFF8F4),
            surfaceContainer = Color(0xFFF9EDE8), surfaceContainerHigh = Color(0xFFF2E6E1), surfaceContainerHighest = Color(0xFFEBE0DB),
            surfaceContainerLow = Color(0xFFFBF2EE), surfaceContainerLowest = Color(0xFFFFFFFF), surfaceDim = Color(0xFFE3D8D3),
        )
    }
    ThemeColors.TEAL -> if (dark) {
        darkColorScheme(
            primary = Color(0xFF78DDDB), onPrimary = Color(0xFF013D39), primaryContainer = Color(0xFF025652),
            onPrimaryContainer = Color(0xFFC0EEF0), inversePrimary = Color(0xFF006A66), secondary = Color(0xFFACCFD1),
            onSecondary = Color(0xFF193736), secondaryContainer = Color(0xFF314E4D), onSecondaryContainer = Color(0xFFC8EBED),
            tertiary = Color(0xFFAACDF4), onTertiary = Color(0xFF19344E), tertiaryContainer = Color(0xFF304B68),
            onTertiaryContainer = Color(0xFFD0E7FF), background = Color(0xFF0D1515), onBackground = Color(0xFFD9E5E8),
            surface = Color(0xFF0D1515), onSurface = Color(0xFFD9E5E8), surfaceVariant = Color(0xFF3D4A4B),
            onSurfaceVariant = Color(0xFFBACACC), surfaceTint = Color(0xFF78DDDB), inverseSurface = Color(0xFFD9E5E8),
            inverseOnSurface = Color(0xFF2A3233), error = Color(0xFFFFB4AB), onError = Color(0xFF690005),
            errorContainer = Color(0xFF93000A), onErrorContainer = Color(0xFFFFDAD6), outline = Color(0xFF879495),
            outlineVariant = Color(0xFF3D4A4B), scrim = Color(0xFF000000), surfaceBright = Color(0xFF333B3C),
            surfaceContainer = Color(0xFF192222), surfaceContainerHigh = Color(0xFF232C2C), surfaceContainerHighest = Color(0xFF2E3737),
            surfaceContainerLow = Color(0xFF171E1E), surfaceContainerLowest = Color(0xFF081010), surfaceDim = Color(0xFF0D1515),
        )
    } else {
        lightColorScheme(
            primary = Color(0xFF006A66), onPrimary = Color(0xFFFFFFFF), primaryContainer = Color(0xFFC0EEF0),
            onPrimaryContainer = Color(0xFF025652), inversePrimary = Color(0xFF78DDDB), secondary = Color(0xFF456464),
            onSecondary = Color(0xFFFFFFFF), secondaryContainer = Color(0xFFC8EBED), onSecondaryContainer = Color(0xFF314E4D),
            tertiary = Color(0xFF45617F), onTertiary = Color(0xFFFFFFFF), tertiaryContainer = Color(0xFFD0E7FF),
            onTertiaryContainer = Color(0xFF304B68), background = Color(0xFFF2FCFF), onBackground = Color(0xFF171E1E),
            surface = Color(0xFFF2FCFF), onSurface = Color(0xFF171E1E), surfaceVariant = Color(0xFFD6E7E9),
            onSurfaceVariant = Color(0xFF3D4A4B), surfaceTint = Color(0xFF006A66), inverseSurface = Color(0xFF2A3233),
            inverseOnSurface = Color(0xFFE9F4F7), error = Color(0xFFBA1A1A), onError = Color(0xFFFFFFFF),
            errorContainer = Color(0xFFFFDAD6), onErrorContainer = Color(0xFF93000A), outline = Color(0xFF6C797B),
            outlineVariant = Color(0xFFBACACC), scrim = Color(0xFF000000), surfaceBright = Color(0xFFF2FCFF),
            surfaceContainer = Color(0xFFE5F3F5), surfaceContainerHigh = Color(0xFFDEECEE), surfaceContainerHighest = Color(0xFFD9E5E8),
            surfaceContainerLow = Color(0xFFECF7F9), surfaceContainerLowest = Color(0xFFFFFFFF), surfaceDim = Color(0xFFD1DDE0),
        )
    }
}
