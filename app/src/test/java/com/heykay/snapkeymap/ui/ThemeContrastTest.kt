package com.heykay.snapkeymap.ui

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.colorspace.ColorSpaces
import androidx.compose.ui.graphics.luminance
import com.heykay.snapkeymap.ThemeColors
import kotlin.math.sqrt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeContrastTest {
    private val presets = ThemeColors.entries - ThemeColors.WALLPAPER

    @Test
    fun textIsReadableInEveryPresetAndMode() {
        val failures = presets.flatMap { preset ->
            modes(preset).flatMap { (mode, scheme) ->
                textPairs(scheme).mapNotNull { (name, text, background) ->
                    val ratio = contrast(text, background)
                    if (ratio < 4.5) "$preset $mode $name %.2f".format(ratio) else null
                }
            }
        }
        assertEquals(emptyList<String>(), failures)
    }

    @Test
    fun roseRedAndErrorLookDifferent() {
        listOf(false, true).forEach { dark ->
            val rose = presetScheme(ThemeColors.ROSE, dark)
            val red = presetScheme(ThemeColors.RED, dark)
            val accents = mapOf(
                "Rose and Red" to distance(rose.primary, red.primary),
                "Rose and error" to distance(rose.primary, rose.error),
                "Red and error" to distance(red.primary, red.error),
            )
            val containers = mapOf(
                "Rose and Red" to distance(rose.primaryContainer, red.primaryContainer),
                "Rose and error" to distance(rose.primaryContainer, rose.errorContainer),
                "Red and error" to distance(red.primaryContainer, red.errorContainer),
            )
            // A difference of about 0.02 is just visible. Pale containers have less room to differ than accents.
            accents.forEach { (pair, value) -> assertTrue("dark=$dark accents, $pair: $value", value >= 0.06) }
            containers.forEach { (pair, value) -> assertTrue("dark=$dark containers, $pair: $value", value >= 0.04) }
        }
    }

    private fun modes(preset: ThemeColors): Map<String, ColorScheme> {
        val dark = presetScheme(preset, dark = true)
        return mapOf(
            "light" to presetScheme(preset, dark = false),
            "dark" to dark,
            "pure black" to dark.withPureBlack(),
        )
    }

    private fun textPairs(scheme: ColorScheme): List<Triple<String, Color, Color>> = with(scheme) {
        val surfaces = mapOf(
            "background" to background,
            "surface" to surface,
            "surfaceDim" to surfaceDim,
            "surfaceBright" to surfaceBright,
            "surfaceContainerLowest" to surfaceContainerLowest,
            "surfaceContainerLow" to surfaceContainerLow,
            "surfaceContainer" to surfaceContainer,
            "surfaceContainerHigh" to surfaceContainerHigh,
            "surfaceContainerHighest" to surfaceContainerHighest,
        )
        val onSurfaces = mapOf(
            "onSurface" to onSurface,
            "onSurfaceVariant" to onSurfaceVariant,
            "primary" to primary,
            "secondary" to secondary,
            "tertiary" to tertiary,
            "error" to error,
        )
        listOf(
            Triple("onPrimary", onPrimary, primary),
            Triple("onPrimaryContainer", onPrimaryContainer, primaryContainer),
            Triple("onSecondary", onSecondary, secondary),
            Triple("onSecondaryContainer", onSecondaryContainer, secondaryContainer),
            Triple("onTertiary", onTertiary, tertiary),
            Triple("onTertiaryContainer", onTertiaryContainer, tertiaryContainer),
            Triple("onError", onError, error),
            Triple("onErrorContainer", onErrorContainer, errorContainer),
            Triple("onBackground", onBackground, background),
            Triple("onSurfaceVariant on surfaceVariant", onSurfaceVariant, surfaceVariant),
            Triple("inverseOnSurface", inverseOnSurface, inverseSurface),
            Triple("inversePrimary", inversePrimary, inverseSurface),
            // Warning cards have a text button.
            Triple("primary on errorContainer", primary, errorContainer),
        ) + onSurfaces.flatMap { (textName, text) ->
            surfaces.map { (surfaceName, background) -> Triple("$textName on $surfaceName", text, background) }
        }
    }

    /** WCAG 2 contrast ratio. */
    private fun contrast(a: Color, b: Color): Float {
        val (darker, lighter) = listOf(a.luminance(), b.luminance()).sorted()
        return (lighter + 0.05f) / (darker + 0.05f)
    }

    /** Distance in Oklab, where equal steps look about equally different. */
    private fun distance(a: Color, b: Color): Float {
        val first = a.convert(ColorSpaces.Oklab)
        val second = b.convert(ColorSpaces.Oklab)
        val lightness = first.red - second.red
        val greenRed = first.green - second.green
        val blueYellow = first.blue - second.blue
        return sqrt(lightness * lightness + greenRed * greenRed + blueYellow * blueYellow)
    }
}
