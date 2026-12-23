package com.heykay.snapkeymap

import android.content.Context
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.Build
import kotlin.math.roundToInt

/** The brightness of a [SnapAction.Flashlight], as a percentage of the brightest level the phone allows. */
internal val BRIGHTNESS_PERCENT = 1..100

/**
 * The brightness levels of a phone's flashlight, from 1 to [max]. Phones count them differently, so settings keep a
 * percentage and only this class turns it into a level.
 */
internal class TorchLevels private constructor(private val max: Int, private val default: Int) {
    /** How many choices the slider has. With more than 100 levels, each percent is one choice. */
    val choices: Int = max.coerceAtMost(BRIGHTNESS_PERCENT.last)

    val defaultChoice: Int get() = nearestChoice(default * 100.0 / max)

    fun percent(choice: Int): Int = (choice * 100.0 / choices).roundToInt().coerceIn(BRIGHTNESS_PERCENT)

    fun choice(percent: Int): Int = nearestChoice(percent.toDouble())

    fun level(percent: Int): Int = (percent * max / 100.0).roundToInt().coerceIn(1, max)

    private fun nearestChoice(percent: Double): Int = (percent * choices / 100).roundToInt().coerceIn(1, choices)

    companion object {
        /** Null if the brightness can't be changed. Both values can be missing. */
        fun of(max: Int?, default: Int?): TorchLevels? =
            if (max == null || max <= 1) null else TorchLevels(max, (default ?: max).coerceIn(1, max))
    }
}

/** The camera whose flash is the flashlight. [levels] is null if its brightness can't be changed. */
internal class Torch(val cameraId: String, val levels: TorchLevels?)

/** Asks the camera service about each camera, so call it off the main thread. Null if the phone has no flashlight. */
internal fun findTorch(cameras: CameraManager): Torch? = cameras.cameraIdList.firstNotNullOfOrNull { id ->
    val about = cameras.getCameraCharacteristics(id)
    if (about.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) != true) return@firstNotNullOfOrNull null
    val levels = if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) null else TorchLevels.of(
        about.get(CameraCharacteristics.FLASH_INFO_STRENGTH_MAXIMUM_LEVEL),
        about.get(CameraCharacteristics.FLASH_INFO_STRENGTH_DEFAULT_LEVEL),
    )
    Torch(id, levels)
}

/**
 * The backup with every flashlight brightness changed to one this phone has. It stays the same if the camera service
 * doesn't answer, because a press still finds the nearest level. Call it off the main thread.
 */
internal fun SettingsBackup.fittedToThisPhone(context: Context): SettingsBackup =
    runCatching { findTorch(context.getSystemService(CameraManager::class.java)) }
        .fold({ withBrightnessFor(it?.levels) }, { this })

internal sealed interface TorchStep {
    data object TurnOff : TorchStep

    /** [level] is null for the phone's default brightness. */
    data class TurnOn(val level: Int?) : TorchStep
}

/**
 * What a press does. A light that is on always goes off, whoever turned it on and however bright it is, so the second
 * press never leaves the user with a light they wanted off.
 */
internal fun torchStep(isOn: Boolean, percent: Int?, levels: TorchLevels?): TorchStep =
    if (isOn) TorchStep.TurnOff else TorchStep.TurnOn(percent?.let { levels?.level(it) })

/**
 * Turns the light on through [atLevel] if there is a [level]. Some phones report levels and then refuse them, so the
 * light comes on through [atDefault] instead. Only that second failure is thrown.
 */
internal fun turnTorchOn(level: Int?, atLevel: (Int) -> Unit, atDefault: () -> Unit) {
    if (level == null || runCatching { atLevel(level) }.isFailure) atDefault()
}

/** How long after turning on, and how often, the phone may change the brightness before the change is left alone. */
private const val HOLD_LEVEL_MS = 1_000L
private const val MAX_LEVEL_REPAIRS = 3

/**
 * Keeps the chosen brightness while the light comes on. ColorOS sets its own last level a few milliseconds after any app
 * turns the light on, and leaves later changes alone, so setting the level again makes it stay. It ends soon and after
 * a few repairs, because the user can change the brightness in quick settings.
 */
internal class TorchLevelHold {
    private var level: Int? = null
    private var until = 0L
    private var repairs = 0

    fun start(level: Int, nowMs: Long) {
        this.level = level
        until = nowMs + HOLD_LEVEL_MS
        repairs = 0
    }

    /** Call it before the light goes off, or a repair would turn it on again. */
    fun stop() {
        level = null
    }

    /** The level to set again after the phone reports that it is now [reported], or null to leave it. */
    fun repair(reported: Int, nowMs: Long): Int? {
        val wanted = level ?: return null
        if (reported == wanted || nowMs > until || repairs == MAX_LEVEL_REPAIRS) return null
        repairs++
        return wanted
    }
}

/** The settings with each flashlight brightness changed to one this phone has, so every screen names the real one. */
internal fun Config.withBrightnessFor(levels: TorchLevels?): Config = mapActions { action ->
    when {
        action !is SnapAction.Flashlight -> action
        levels == null -> SnapAction.Device(DeviceAction.FLASHLIGHT)
        else -> SnapAction.Flashlight(levels.percent(levels.choice(action.percent)))
    }
}
