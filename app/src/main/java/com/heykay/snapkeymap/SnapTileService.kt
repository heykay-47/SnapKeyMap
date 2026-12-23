package com.heykay.snapkeymap

import android.content.Intent
import android.service.quicksettings.Tile
import com.heykay.snapkeymap.ui.MainActivity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

/** Not-ready states stay Inactive, not Unavailable: SystemUI drops taps on unavailable tiles. */
internal enum class TileState(val state: Int, val subtitle: Int, val opensApp: Boolean) {
    ON(Tile.STATE_ACTIVE, R.string.snap_tile_on, opensApp = false),
    /** Log detection can go on without the service, but some actions can't run. */
    ON_SERVICE_OFF(Tile.STATE_ACTIVE, R.string.snap_tile_on_service_off, opensApp = false),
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
    !config.enabled -> TileState.OFF
    serviceRunning -> TileState.ON
    else -> TileState.ON_SERVICE_OFF
}

internal fun currentTileState(): TileState = tileState(
    SnapEngine.store.config.value,
    SnapEngine.logAccessNeed(),
    SnapAccessibilityService.running.value,
)

/** Turns SnapKey Map on or off, unless it isn't ready. Returns the state after that. */
internal fun toggleMapping(): TileState {
    val before = currentTileState()
    if (before.opensApp) return before
    SnapEngine.store.update { it.copy(enabled = !it.enabled) }
    return currentTileState()
}

class SnapTileService : LiveTileService() {
    override fun changes(): Flow<Unit> =
        combine(
            SnapEngine.store.config, SnapAccessibilityService.running, SnapEngine.logAccess,
        ) { _, _, _ -> }

    override fun onUnlockedClick() {
        if (toggleMapping().opensApp) openAndCollapse(Intent(this, MainActivity::class.java)) else render()
    }

    override fun render() {
        val state = currentTileState()
        show(state.state, R.string.snap_tile_label, state.subtitle)
    }
}
