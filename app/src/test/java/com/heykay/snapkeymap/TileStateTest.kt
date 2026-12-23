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
            for (need in LogAccessNeed.entries) {
                for (running in listOf(false, true)) {
                    for (enabled in listOf(false, true)) {
                        assertEquals(
                            "config=$config need=$need running=$running enabled=$enabled",
                            TileState.SET_UP,
                            tileState(config.copy(enabled = enabled), need, running),
                        )
                    }
                }
            }
        }
    }

    @Test
    fun notReadyTileIsInactiveAndOpensTheApp() {
        for (state in listOf(TileState.SET_UP, TileState.WAITING_FOR_SHIZUKU, TileState.SERVICE_OFF)) {
            assertEquals(Tile.STATE_INACTIVE, state.state)
            assertTrue(state.opensApp)
        }
    }

    @Test
    fun taughtLogKeyRequiresLogAccessEvenWhenDisabled() {
        for (enabled in listOf(false, true)) {
            for (need in listOf(LogAccessNeed.GRANT, LogAccessNeed.ALLOW_SHIZUKU)) {
                assertEquals(TileState.SET_UP, tileState(logKey.copy(enabled = enabled), need, true))
            }
            assertEquals(
                TileState.WAITING_FOR_SHIZUKU,
                tileState(logKey.copy(enabled = enabled), LogAccessNeed.START_SHIZUKU, true),
            )
        }
    }

    @Test
    fun taughtLogKeyStillTogglesWhileTheServiceIsOffAndSaysSo() {
        assertEquals(TileState.ON_SERVICE_OFF, tileState(logKey.copy(enabled = true), LogAccessNeed.NONE, false))
        assertEquals(Tile.STATE_ACTIVE, TileState.ON_SERVICE_OFF.state)
        assertFalse(TileState.ON_SERVICE_OFF.opensApp)
        assertEquals(TileState.OFF, tileState(logKey.copy(enabled = false), LogAccessNeed.NONE, false))
    }

    @Test
    fun keyEventKeyIsNotOnWhileTheServiceIsOff() {
        for (need in LogAccessNeed.entries) {
            for (enabled in listOf(false, true)) {
                val state = tileState(keyEventKey.copy(enabled = enabled), need, false)
                assertEquals(TileState.SERVICE_OFF, state)
                assertNotEquals(Tile.STATE_ACTIVE, state.state)
            }
        }
    }

    @Test
    fun readyTileMirrorsEnabledAndToggles() {
        for (need in LogAccessNeed.entries) {
            assertEquals(TileState.ON, tileState(keyEventKey.copy(enabled = true), need, true))
            assertEquals(TileState.OFF, tileState(keyEventKey.copy(enabled = false), need, true))
        }
        assertEquals(TileState.ON, tileState(logKey.copy(enabled = true), LogAccessNeed.NONE, true))
        assertEquals(TileState.OFF, tileState(logKey.copy(enabled = false), LogAccessNeed.NONE, true))
        assertEquals(Tile.STATE_ACTIVE, TileState.ON.state)
        assertEquals(Tile.STATE_INACTIVE, TileState.OFF.state)
        assertFalse(TileState.ON.opensApp)
        assertFalse(TileState.OFF.opensApp)
    }
}
