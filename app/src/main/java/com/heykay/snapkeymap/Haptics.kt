package com.heykay.snapkeymap

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import org.json.JSONObject

enum class HapticPattern(val label: String) {
    TICK("Tick"),
    CLICK("Click"),
    HEAVY_CLICK("Heavy click"),
    DOUBLE_CLICK("Double click"),
    LONG_BUZZ("Long buzz"),
    /** Only offered where it is the default, for Vibrate: it is hard to tell apart from a double click. */
    TRIPLE_CLICK("Triple click"),
}

/** The vibration played before a gesture's action or after a ringer mode change. */
sealed interface Haptic {
    data object Off : Haptic
    data class Preset(val pattern: HapticPattern) : Haptic

    val label: String
        get() = when (this) {
            Off -> "Off"
            is Preset -> pattern.label
        }

    fun toJson(): String {
        val json = JSONObject()
        when (this) {
            Off -> json.put("type", "off")
            is Preset -> json.put("type", "preset").put("pattern", pattern.name)
        }
        return json.toString()
    }

    companion object {
        fun fromJson(text: String?): Haptic? {
            if (text == null) return null
            return runCatching {
                val json = JSONObject(text)
                when (json.getString("type")) {
                    "off" -> Off
                    "preset" -> Preset(HapticPattern.valueOf(json.getString("pattern")))
                    else -> null
                }
            }.getOrNull()
        }
    }
}

internal val DEFAULT_GESTURE_HAPTIC: Haptic = Haptic.Preset(HapticPattern.TICK)

/** #73 settled these; keep them unchanged. */
internal val RingerMode.defaultHaptic: Haptic
    get() = Haptic.Preset(
        when (this) {
            RingerMode.RING -> HapticPattern.LONG_BUZZ
            RingerMode.VIBRATE -> HapticPattern.TRIPLE_CLICK
            RingerMode.SILENT -> HapticPattern.HEAVY_CLICK
        },
    )

internal val DEFAULT_GESTURE_HAPTICS: Map<Gesture, Haptic> = Gesture.entries.associateWith { DEFAULT_GESTURE_HAPTIC }
internal val DEFAULT_RINGER_HAPTICS: Map<RingerMode, Haptic> = RingerMode.entries.associateWith { it.defaultHaptic }

private val COMMON_HAPTICS: List<Haptic> = listOf(Haptic.Off) + listOf(
    HapticPattern.TICK,
    HapticPattern.CLICK,
    HapticPattern.HEAVY_CLICK,
    HapticPattern.DOUBLE_CLICK,
    HapticPattern.LONG_BUZZ,
).map(Haptic::Preset)

/** The choices offered in the picker. The default and current choice are always included so they stay selectable. */
internal fun hapticChoices(default: Haptic, current: Haptic): List<Haptic> = (COMMON_HAPTICS + default + current).distinct()

internal fun vibrate(context: Context, haptic: Haptic) {
    val vibrator = context.getSystemService(Vibrator::class.java) ?: return
    vibrator.vibrate(haptic.effect(vibrator) ?: return)
}

private fun Haptic.effect(vibrator: Vibrator): VibrationEffect? = when (this) {
    Haptic.Off -> null
    is Haptic.Preset -> pattern.effect(vibrator)
}

private fun HapticPattern.effect(vibrator: Vibrator): VibrationEffect = when (this) {
    HapticPattern.TICK -> VibrationEffect.createPredefined(VibrationEffect.EFFECT_TICK)
    HapticPattern.CLICK -> VibrationEffect.createPredefined(VibrationEffect.EFFECT_CLICK)
    HapticPattern.HEAVY_CLICK -> VibrationEffect.createPredefined(VibrationEffect.EFFECT_HEAVY_CLICK)
    HapticPattern.DOUBLE_CLICK -> VibrationEffect.createPredefined(VibrationEffect.EFFECT_DOUBLE_CLICK)
    HapticPattern.LONG_BUZZ -> VibrationEffect.createOneShot(400L, VibrationEffect.DEFAULT_AMPLITUDE)
    HapticPattern.TRIPLE_CLICK ->
        // Unsupported primitives silence the whole composition; use the waveform on those phones.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
            vibrator.areAllPrimitivesSupported(VibrationEffect.Composition.PRIMITIVE_CLICK)
        ) {
            VibrationEffect.startComposition()
                .addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 1.0f)
                .addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 1.0f, 70)
                .addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 1.0f, 70)
                .compose()
        } else {
            VibrationEffect.createWaveform(longArrayOf(0, 40, 90, 40, 90, 40), -1)
        }
}
