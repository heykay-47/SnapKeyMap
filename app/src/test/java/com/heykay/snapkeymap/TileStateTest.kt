package com.heykay.snapkeymap

import android.service.quicksettings.Tile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TileStateTest {
    private val logKey = Config(logSignature = KeySignature("tag", "message", "1000"))
    private val keyEventKey = Config(keyEvent = LearnedKey(100, 0))

    @Test
    fun untaughtKeyIsSetUpRegardlessOfPermissionServiceOrEnabled() {
        for (config in listOf(Config(), Config(logSignature = KeySignature("tag", "message")))) {
            for (permission in listOf(false, true)) {
                for (running in listOf(false, true)) {
                    for (enabled in listOf(false, true)) {
                        assertEquals(
                            "config=$config permission=$permission running=$running enabled=$enabled",
                            TileState.SET_UP,
                            tileState(config.copy(enabled = enabled), permission, running),
                        )
                    }
                }
            }
        }
    }

    @Test
    fun notReadyTileIsInactiveAndOpensTheApp() {
        for (state in listOf(TileState.SET_UP, TileState.SERVICE_OFF)) {
            assertEquals(Tile.STATE_INACTIVE, state.state)
            assertTrue(state.opensApp)
        }
    }

    @Test
    fun taughtLogKeyRequiresLogAccessEvenWhenDisabled() {
        for (enabled in listOf(false, true)) {
            assertEquals(TileState.SET_UP, tileState(logKey.copy(enabled = enabled), false, true))
        }
    }

    @Test
    fun taughtLogKeyStillTogglesWhileTheServiceIsOffAndSaysSo() {
        assertEquals(TileState.ON_SERVICE_OFF, tileState(logKey.copy(enabled = true), true, false))
        assertEquals(Tile.STATE_ACTIVE, TileState.ON_SERVICE_OFF.state)
        assertFalse(TileState.ON_SERVICE_OFF.opensApp)
        assertEquals(TileState.OFF, tileState(logKey.copy(enabled = false), true, false))
    }

    @Test
    fun keyEventKeyIsNotOnWhileTheServiceIsOff() {
        for (permission in listOf(false, true)) {
            for (enabled in listOf(false, true)) {
                val state = tileState(keyEventKey.copy(enabled = enabled), permission, false)
                assertEquals(TileState.SERVICE_OFF, state)
                assertNotEquals(Tile.STATE_ACTIVE, state.state)
            }
        }
    }

    @Test
    fun readyTileMirrorsEnabledAndToggles() {
        for (permission in listOf(false, true)) {
            assertEquals(TileState.ON, tileState(keyEventKey.copy(enabled = true), permission, true))
            assertEquals(TileState.OFF, tileState(keyEventKey.copy(enabled = false), permission, true))
        }
        assertEquals(TileState.ON, tileState(logKey.copy(enabled = true), true, true))
        assertEquals(TileState.OFF, tileState(logKey.copy(enabled = false), true, true))
        assertEquals(Tile.STATE_ACTIVE, TileState.ON.state)
        assertEquals(Tile.STATE_INACTIVE, TileState.OFF.state)
        assertFalse(TileState.ON.opensApp)
        assertFalse(TileState.OFF.opensApp)
    }
}
