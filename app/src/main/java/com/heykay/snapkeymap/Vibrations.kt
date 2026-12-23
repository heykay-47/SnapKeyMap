package com.heykay.snapkeymap

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import androidx.annotation.StringRes
import org.json.JSONObject

/** [englishName] is the fixed English name for bug reports. Screens show [label]. */
enum class VibrationPattern(val englishName: String, @StringRes val label: Int) {
    TICK("Tick", R.string.vibration_tick),
    CLICK("Click", R.string.vibration_click),
    HEAVY_CLICK("Heavy click", R.string.vibration_heavy_click),
    DOUBLE_CLICK("Double click", R.string.vibration_double_click),
    LONG_BUZZ("Long buzz", R.string.vibration_long_buzz),
    /** Only offered where it is the default, for Vibrate: it is hard to tell apart from a double click. */
    TRIPLE_CLICK("Triple click", R.string.vibration_triple_click),
}

/** The vibration played before a gesture's action or after a ringer mode change. */
sealed interface VibrationChoice {
    data object Off : VibrationChoice
    data class Preset(val pattern: VibrationPattern) : VibrationChoice

    @get:StringRes
    val label: Int
        get() = when (this) {
            Off -> R.string.vibration_off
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
        fun fromJson(text: String?): VibrationChoice? {
            if (text == null) return null
            return runCatching {
                val json = JSONObject(text)
                when (json.getString("type")) {
                    "off" -> Off
                    "preset" -> Preset(VibrationPattern.valueOf(json.getString("pattern")))
                    else -> null
                }
            }.getOrNull()
        }
    }
}

internal val DEFAULT_GESTURE_VIBRATION: VibrationChoice = VibrationChoice.Preset(VibrationPattern.TICK)

/** #73 settled these; keep them unchanged. */
internal val RingerMode.defaultVibrationChoice: VibrationChoice
    get() = VibrationChoice.Preset(
        when (this) {
            RingerMode.RING -> VibrationPattern.LONG_BUZZ
            RingerMode.VIBRATE -> VibrationPattern.TRIPLE_CLICK
            RingerMode.SILENT -> VibrationPattern.HEAVY_CLICK
        },
    )

internal val DEFAULT_GESTURE_VIBRATIONS: Map<Gesture, VibrationChoice> = Gesture.entries.associateWith { DEFAULT_GESTURE_VIBRATION }
internal val DEFAULT_RINGER_VIBRATIONS: Map<RingerMode, VibrationChoice> = RingerMode.entries.associateWith { it.defaultVibrationChoice }

private val COMMON_VIBRATIONS: List<VibrationChoice> = listOf(VibrationChoice.Off) + listOf(
    VibrationPattern.TICK,
    VibrationPattern.CLICK,
    VibrationPattern.HEAVY_CLICK,
    VibrationPattern.DOUBLE_CLICK,
    VibrationPattern.LONG_BUZZ,
).map(VibrationChoice::Preset)

/** The choices offered in the picker. The default and current choice are always included so they stay selectable. */
internal fun vibrationChoices(default: VibrationChoice, current: VibrationChoice): List<VibrationChoice> = (COMMON_VIBRATIONS + default + current).distinct()

internal fun vibrate(context: Context, vibration: VibrationChoice) {
    val vibrator = context.getSystemService(Vibrator::class.java) ?: return
    vibrator.vibrate(vibration.effect(vibrator) ?: return)
}

private fun VibrationChoice.effect(vibrator: Vibrator): VibrationEffect? = when (this) {
    VibrationChoice.Off -> null
    is VibrationChoice.Preset -> pattern.effect(vibrator)
}

private fun VibrationPattern.effect(vibrator: Vibrator): VibrationEffect = when (this) {
    VibrationPattern.TICK -> VibrationEffect.createPredefined(VibrationEffect.EFFECT_TICK)
    VibrationPattern.CLICK -> VibrationEffect.createPredefined(VibrationEffect.EFFECT_CLICK)
    VibrationPattern.HEAVY_CLICK -> VibrationEffect.createPredefined(VibrationEffect.EFFECT_HEAVY_CLICK)
    VibrationPattern.DOUBLE_CLICK -> VibrationEffect.createPredefined(VibrationEffect.EFFECT_DOUBLE_CLICK)
    VibrationPattern.LONG_BUZZ -> VibrationEffect.createOneShot(400L, VibrationEffect.DEFAULT_AMPLITUDE)
    VibrationPattern.TRIPLE_CLICK ->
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
