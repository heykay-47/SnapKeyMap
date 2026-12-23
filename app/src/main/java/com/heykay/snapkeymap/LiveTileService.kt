package com.heykay.snapkeymap

import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.service.quicksettings.TileService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

/** A tile that redraws on every change while the panel is open and asks for an unlock before it acts. */
abstract class LiveTileService : TileService() {
    private var listeningScope: CoroutineScope? = null

    protected abstract fun changes(): Flow<Unit>
    protected abstract fun render()
    protected abstract fun onUnlockedClick()

    override fun onStartListening() {
        super.onStartListening()
        listeningScope?.cancel()
        render()
        listeningScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate).also { scope ->
            scope.launch { changes().collect { render() } }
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
        if (isLocked) unlockAndRun { onUnlockedClick() }
        else onUnlockedClick()
    }

    protected fun show(state: Int, label: Int, subtitle: Int) {
        val tile = qsTile ?: return
        tile.state = state
        tile.label = getString(label)
        tile.subtitle = getString(subtitle)
        tile.updateTile()
    }

    @Suppress("DEPRECATION")
    protected fun openAndCollapse(intent: Intent) {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (Build.VERSION.SDK_INT >= 34) {
            startActivityAndCollapse(PendingIntent.getActivity(this, 0, intent, PendingIntent.FLAG_IMMUTABLE))
        } else {
            startActivityAndCollapse(intent)
        }
    }
}
