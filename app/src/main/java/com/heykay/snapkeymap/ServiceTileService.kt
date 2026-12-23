package com.heykay.snapkeymap

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.service.quicksettings.Tile
import android.widget.Toast
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

private const val SERVICE_CHANGE_TIMEOUT_MS = 5_000L

/** What the tile last asked for. [FAILED] means it couldn't turn the service on. */
internal enum class ServiceChange { NONE, TURNING_ON, TURNING_OFF, FAILED }

internal enum class ServiceTileState(val state: Int, val subtitle: Int) {
    ON(Tile.STATE_ACTIVE, R.string.service_tile_on),
    OFF(Tile.STATE_INACTIVE, R.string.service_tile_off),
    TURNING_ON(Tile.STATE_INACTIVE, R.string.service_tile_turning_on),
    TURNING_OFF(Tile.STATE_ACTIVE, R.string.service_tile_turning_off),
    FAILED(Tile.STATE_INACTIVE, R.string.service_tile_failed),
}

/** [running] always wins, so the tile never shows On for a service that isn't running. */
internal fun serviceTileState(change: ServiceChange, running: Boolean): ServiceTileState = when {
    running -> if (change == ServiceChange.TURNING_OFF) ServiceTileState.TURNING_OFF else ServiceTileState.ON
    change == ServiceChange.TURNING_ON -> ServiceTileState.TURNING_ON
    change == ServiceChange.FAILED -> ServiceTileState.FAILED
    else -> ServiceTileState.OFF
}

internal enum class ServiceTileTap { IGNORE, TURN_OFF, TURN_ON, OPEN_SETTINGS }

/** After a failure, the next tap opens settings instead of failing the same way again. */
internal fun serviceTileTap(change: ServiceChange, running: Boolean, shizukuReady: Boolean): ServiceTileTap = when {
    change == ServiceChange.TURNING_ON || change == ServiceChange.TURNING_OFF -> ServiceTileTap.IGNORE
    running -> ServiceTileTap.TURN_OFF
    change == ServiceChange.FAILED || !shizukuReady -> ServiceTileTap.OPEN_SETTINGS
    else -> ServiceTileTap.TURN_ON
}

/** Turns the SnapKey Map service on and off, one change at a time. It outlives the tile. Main thread only. */
internal object ServiceSwitch {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val changeState = MutableStateFlow(ServiceChange.NONE)
    val change: StateFlow<ServiceChange> = changeState.asStateFlow()

    init {
        scope.launch {
            SnapAccessibilityService.running.collect { if (it) forgetFailure() }
        }
    }

    fun forgetFailure() {
        if (changeState.value == ServiceChange.FAILED) changeState.value = ServiceChange.NONE
    }

    fun turnOff() {
        val service = SnapAccessibilityService.instance ?: return
        changeState.value = ServiceChange.TURNING_OFF
        scope.launch {
            service.disableSelf()
            awaitRunning(false)
            changeState.value = ServiceChange.NONE
        }
    }

    fun turnOn(context: Context) {
        val app = context.applicationContext
        changeState.value = ServiceChange.TURNING_ON
        scope.launch {
            val problem = try {
                val result = enableServiceWithShizuku(app)
                if (result.exitCode == 0) awaitRunning(true)
                shellReason(result.output)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                e.message
            }
            if (SnapAccessibilityService.running.value) {
                changeState.value = ServiceChange.NONE
            } else {
                changeState.value = ServiceChange.FAILED
                val message = listOfNotNull(app.getString(R.string.service_tile_failed_message), problem)
                Toast.makeText(app, message.joinToString("\n"), Toast.LENGTH_LONG).show()
            }
        }
    }

    private suspend fun awaitRunning(running: Boolean) {
        withTimeoutOrNull(SERVICE_CHANGE_TIMEOUT_MS) { SnapAccessibilityService.running.first { it == running } }
    }
}

class ServiceTileService : LiveTileService() {
    override fun changes(): Flow<Unit> =
        combine(ServiceSwitch.change, SnapAccessibilityService.running) { _, _ -> }

    override fun onUnlockedClick() {
        val tap = serviceTileTap(ServiceSwitch.change.value, SnapAccessibilityService.running.value, canUseShizuku())
        when (tap) {
            ServiceTileTap.IGNORE -> Unit
            ServiceTileTap.TURN_OFF -> ServiceSwitch.turnOff()
            ServiceTileTap.TURN_ON -> ServiceSwitch.turnOn(this)
            ServiceTileTap.OPEN_SETTINGS -> {
                ServiceSwitch.forgetFailure()
                openAndCollapse(serviceSettingsIntent())
            }
        }
        render()
    }

    override fun render() {
        val state = serviceTileState(ServiceSwitch.change.value, SnapAccessibilityService.running.value)
        show(state.state, R.string.service_tile_label, state.subtitle)
    }
}

/**
 * Android reserves the page for a single service to system apps. AOSP Settings reads these extras to
 * scroll the Accessibility list to our entry and highlight it. Other Settings apps can ignore them.
 */
private fun serviceSettingsIntent(): Intent {
    val key = ":settings:fragment_args_key"
    return Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
        .putExtra(key, SERVICE_COMPONENT)
        .putExtra(":settings:show_fragment_args", Bundle().apply { putString(key, SERVICE_COMPONENT) })
}
