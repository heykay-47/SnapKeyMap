package com.heykay.snapkeymap

import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.heykay.snapkeymap.ui.MainActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/** Not-ready states stay Inactive, not Unavailable: SystemUI drops taps on unavailable tiles. */
internal enum class TileState(val state: Int, val subtitle: Int, val opensApp: Boolean) {
    ON(Tile.STATE_ACTIVE, R.string.snap_tile_on, opensApp = false),
    OFF(Tile.STATE_INACTIVE, R.string.snap_tile_off, opensApp = false),
    SET_UP(Tile.STATE_INACTIVE, R.string.snap_tile_setup, opensApp = true),
    WAITING_FOR_SHIZUKU(Tile.STATE_INACTIVE, R.string.shizuku_waiting_title, opensApp = true),
    SERVICE_OFF(Tile.STATE_INACTIVE, R.string.snap_tile_service_off, opensApp = true),
}

internal fun tileState(config: Config, logNeed: LogAccessNeed, serviceRunning: Boolean): TileState = when {
    !config.isTaught -> TileState.SET_UP
    config.needsLogAccess && logNeed == LogAccessNeed.START_SHIZUKU -> TileState.WAITING_FOR_SHIZUKU
    config.needsLogAccess && logNeed != LogAccessNeed.NONE -> TileState.SET_UP
    !config.needsLogAccess && !serviceRunning -> TileState.SERVICE_OFF
    config.enabled -> TileState.ON
    else -> TileState.OFF
}

class SnapTileService : TileService() {
    private var listeningScope: CoroutineScope? = null

    override fun onStartListening() {
        super.onStartListening()
        listeningScope?.cancel()
        render()
        listeningScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate).also { scope ->
            scope.launch {
                combine(
                    SnapEngine.store.config, SnapAccessibilityService.running, SnapEngine.logAccess,
                ) { _, _, _ -> }.collect { render() }
            }
        }
    }

    override fun onStopListening() {
        listeningScope?.cancel()
        listeningScope = null
        super.onStopListening()
    }

    override fun onDestroy() {
        listeningScope?.cancel()
        super.onDestroy()
    }

    override fun onClick() {
        super.onClick()
        if (isLocked) unlockAndRun { handleClick() }
        else handleClick()
    }

    private fun handleClick() {
        if (currentState().opensApp) {
            openApp()
        } else {
            SnapEngine.store.update { it.copy(enabled = !it.enabled) }
            render()
        }
    }

    private fun currentState() = tileState(
        SnapEngine.store.config.value,
        SnapEngine.logAccessNeed(),
        SnapAccessibilityService.running.value,
    )

    private fun render() {
        val tile = qsTile ?: return
        val state = currentState()
        tile.state = state.state
        tile.label = getString(R.string.snap_tile_label)
        tile.subtitle = getString(state.subtitle)
        tile.updateTile()
    }

    @Suppress("DEPRECATION")
    private fun openApp() {
        val intent = Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (Build.VERSION.SDK_INT >= 34) {
            startActivityAndCollapse(PendingIntent.getActivity(this, 0, intent, PendingIntent.FLAG_IMMUTABLE))
        } else {
            startActivityAndCollapse(intent)
        }
    }
}
