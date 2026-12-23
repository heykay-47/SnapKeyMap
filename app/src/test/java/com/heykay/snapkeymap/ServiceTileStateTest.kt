package com.heykay.snapkeymap

import android.service.quicksettings.Tile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class ServiceTileStateTest {
    @Test
    fun onlyARunningServiceIsActive() {
        for (change in ServiceChange.entries) {
            assertEquals(Tile.STATE_INACTIVE, serviceTileState(change, running = false).state)
            assertEquals(Tile.STATE_ACTIVE, serviceTileState(change, running = true).state)
        }
    }

    @Test
    fun changeMadeInSettingsWinsOverAnEarlierFailure() {
        assertEquals(ServiceTileState.FAILED, serviceTileState(ServiceChange.FAILED, running = false))
        assertEquals(ServiceTileState.ON, serviceTileState(ServiceChange.FAILED, running = true))
    }

    @Test
    fun changeInProgressShowsUntilTheServiceFollows() {
        assertEquals(ServiceTileState.TURNING_ON, serviceTileState(ServiceChange.TURNING_ON, running = false))
        assertEquals(ServiceTileState.ON, serviceTileState(ServiceChange.TURNING_ON, running = true))
        assertEquals(ServiceTileState.TURNING_OFF, serviceTileState(ServiceChange.TURNING_OFF, running = true))
        assertEquals(ServiceTileState.OFF, serviceTileState(ServiceChange.TURNING_OFF, running = false))
    }

    @Test
    fun tapsDuringAChangeAreIgnored() {
        for (change in listOf(ServiceChange.TURNING_ON, ServiceChange.TURNING_OFF)) {
            for (running in listOf(false, true)) {
                for (shizuku in listOf(false, true)) {
                    assertEquals(ServiceTileTap.IGNORE, serviceTileTap(change, running, shizuku))
                }
            }
        }
    }

    @Test
    fun runningServiceTurnsOffWithoutShizuku() {
        assertEquals(ServiceTileTap.TURN_OFF, serviceTileTap(ServiceChange.NONE, running = true, shizukuReady = false))
    }

    @Test
    fun turningOnNeedsShizukuAndOtherwiseOpensSettings() {
        assertEquals(ServiceTileTap.TURN_ON, serviceTileTap(ServiceChange.NONE, running = false, shizukuReady = true))
        assertEquals(ServiceTileTap.OPEN_SETTINGS, serviceTileTap(ServiceChange.NONE, running = false, shizukuReady = false))
    }

    @Test
    fun tapAfterAFailureOpensSettings() {
        assertNotEquals(ServiceTileTap.TURN_ON, serviceTileTap(ServiceChange.FAILED, running = false, shizukuReady = true))
        assertEquals(ServiceTileTap.OPEN_SETTINGS, serviceTileTap(ServiceChange.FAILED, running = false, shizukuReady = true))
    }
}
