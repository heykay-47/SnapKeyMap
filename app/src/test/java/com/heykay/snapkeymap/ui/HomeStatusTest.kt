package com.heykay.snapkeymap.ui

import android.service.quicksettings.Tile
import com.heykay.snapkeymap.Config
import com.heykay.snapkeymap.ConfigStore
import com.heykay.snapkeymap.FakePreferences
import com.heykay.snapkeymap.KeySignature
import com.heykay.snapkeymap.LearnedKey
import com.heykay.snapkeymap.LogAccessNeed
import com.heykay.snapkeymap.tileState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeStatusTest {
    private val logKey = Config(logSignature = KeySignature("tag", "message", "1000"), oppoActionMarkedDone = true)
    private val eventKey = Config(keyEvent = LearnedKey(100, 0), oppoActionMarkedDone = true)
    private val untaught = Config(oppoActionMarkedDone = true)
    private val allDone = HomeChecks(
        LogAccessNeed.NONE, notificationsAllowed = true, backgroundAllowed = true, canAskShizuku = false,
    )
    private val nothingDone = HomeChecks(
        LogAccessNeed.NONE, notificationsAllowed = false, backgroundAllowed = false, canAskShizuku = true,
    )

    @Test
    fun withNothingLeftThereIsNoWarningAndNoChecklist() {
        for (config in listOf(logKey, eventKey)) {
            assertEquals(HomeStatus(on = true, warning = null, items = emptyList()), homeStatus(config, true, allDone))
        }
    }

    @Test
    fun everyUnfinishedItemShows() {
        assertEquals(
            listOf(SetupItem.OPPO_ACTION, SetupItem.SHIZUKU, SetupItem.NOTIFICATIONS, SetupItem.BACKGROUND),
            homeStatus(logKey.copy(oppoActionMarkedDone = false), true, nothingDone).items,
        )
    }

    @Test
    fun anItemLeavesWhenItsOwnAccessIsGranted() {
        fun items(checks: HomeChecks) = homeStatus(logKey, true, checks).items
        assertEquals(listOf(SetupItem.NOTIFICATIONS), items(allDone.copy(notificationsAllowed = false)))
        assertEquals(listOf(SetupItem.BACKGROUND), items(allDone.copy(backgroundAllowed = false)))
        assertEquals(listOf(SetupItem.SHIZUKU), items(allDone.copy(canAskShizuku = true)))
        assertEquals(emptyList<SetupItem>(), items(allDone))
    }

    @Test
    fun onlyTheUsersMarkRemovesTheOppoItem() {
        val config = logKey.copy(oppoActionMarkedDone = false)
        assertEquals(listOf(SetupItem.OPPO_ACTION), homeStatus(config, true, allDone).items)
        assertEquals(emptyList<SetupItem>(), homeStatus(config.copy(oppoActionMarkedDone = true), true, allDone).items)
    }

    @Test
    fun theFirstProblemIsTheOnlyWarning() {
        fun warning(config: Config, serviceOn: Boolean, need: LogAccessNeed) =
            homeStatus(config, serviceOn, allDone.copy(logNeed = need)).warning
        for (need in LogAccessNeed.entries) {
            assertEquals(HomeWarning.SERVICE_OFF_LOGS, warning(untaught, false, need))
            assertEquals(HomeWarning.SERVICE_OFF, warning(eventKey, false, need))
            assertNull("A key event needs no log access", warning(eventKey, true, need))
        }
        for (config in listOf(logKey, untaught)) {
            assertEquals(HomeWarning.LOG_ACCESS, warning(config, true, LogAccessNeed.GRANT))
            assertEquals(HomeWarning.SHIZUKU_NOT_ALLOWED, warning(config, true, LogAccessNeed.ALLOW_SHIZUKU))
            assertEquals(HomeWarning.WAITING_FOR_SHIZUKU, warning(config, true, LogAccessNeed.START_SHIZUKU))
        }
        assertEquals(HomeWarning.NOT_TAUGHT, warning(untaught, true, LogAccessNeed.NONE))
    }

    @Test
    fun aWarningKeepsTheOtherItemsButNeverRepeatsShizuku() {
        for (serviceOn in listOf(true, false)) for (need in LogAccessNeed.entries - LogAccessNeed.NONE) {
            val status = homeStatus(logKey, serviceOn, nothingDone.copy(logNeed = need))
            assertNotNull(status.warning)
            assertEquals(listOf(SetupItem.NOTIFICATIONS, SetupItem.BACKGROUND), status.items)
        }
    }

    @Test
    fun turnedOffHidesTheChecklistButKeepsTheWarning() {
        val off = logKey.copy(enabled = false, oppoActionMarkedDone = false)
        assertEquals(HomeStatus(on = false, warning = null, items = emptyList()), homeStatus(off, true, nothingDone))
        assertEquals(
            HomeStatus(on = false, warning = HomeWarning.LOG_ACCESS, items = emptyList()),
            homeStatus(off, true, nothingDone.copy(logNeed = LogAccessNeed.GRANT)),
        )
    }

    @Test
    fun homeLooksForAGrantOnlyWhileItAsksForOne() {
        fun waits(config: Config, serviceOn: Boolean, checks: HomeChecks) = homeStatus(config, serviceOn, checks).waitsForGrant
        val withoutShizuku = nothingDone.copy(canAskShizuku = false)
        assertFalse(waits(logKey.copy(oppoActionMarkedDone = false), true, withoutShizuku))
        assertTrue(waits(logKey, true, allDone.copy(canAskShizuku = true)))
        assertFalse(waits(eventKey, true, allDone.copy(canAskShizuku = true)))
        for (need in LogAccessNeed.entries - LogAccessNeed.NONE) {
            assertTrue(waits(logKey, true, allDone.copy(logNeed = need)))
            assertFalse("Home asks for the service first", waits(logKey, false, allDone.copy(logNeed = need)))
            assertFalse(waits(eventKey, true, allDone.copy(logNeed = need)))
        }
    }

    @Test
    fun theBarAndTheTileShowTheSameSavedValueWhicheverOfThemChangedIt() {
        val store = ConfigStore(FakePreferences()) { true }
        for (on in listOf(false, true, false)) {
            store.update { it.copy(enabled = on) }
            val config = store.config.value
            assertEquals(on, homeStatus(config, true, allDone).on)
            assertEquals(
                if (on) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE,
                tileState(config, LogAccessNeed.NONE, true).state,
            )
        }
    }

    @Test
    fun aTileThatOpensTheAppAlwaysFindsTheReasonOnHome() {
        for (config in listOf(logKey, eventKey, untaught)) for (on in listOf(true, false)) {
            for (serviceOn in listOf(true, false)) for (need in LogAccessNeed.entries) {
                val current = config.copy(enabled = on)
                val tile = tileState(current, need, serviceOn)
                val home = homeStatus(current, serviceOn, allDone.copy(logNeed = need))
                val case = "$tile on=$on serviceOn=$serviceOn need=$need"
                if (tile.opensApp) assertNotNull(case, home.warning)
                else assertEquals(case, tile.state == Tile.STATE_ACTIVE, home.on)
            }
        }
    }
}
