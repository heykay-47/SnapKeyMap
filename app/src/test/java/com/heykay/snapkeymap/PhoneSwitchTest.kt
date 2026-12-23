package com.heykay.snapkeymap

import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

class PhoneSwitchTest {
    @Test
    fun everySwitchHasOneFixedCommandForEachDirection() {
        fun commands(sdk: Int) = PhoneSwitch.entries.associateWith { switch ->
            listOf(true, false).map { switch.command(it, sdk).joinToString(" ") }
        }
        val android12 = mapOf(
            PhoneSwitch.WIFI to listOf("cmd wifi set-wifi-enabled enabled", "cmd wifi set-wifi-enabled disabled"),
            PhoneSwitch.BLUETOOTH to listOf("svc bluetooth enable", "svc bluetooth disable"),
            PhoneSwitch.MOBILE_DATA to listOf("svc data enable", "svc data disable"),
            PhoneSwitch.AUTO_ROTATE to listOf("cmd window user-rotation free", "cmd window user-rotation lock"),
            PhoneSwitch.LOCATION to listOf("cmd location set-location-enabled true", "cmd location set-location-enabled false"),
            PhoneSwitch.AIRPLANE_MODE to listOf("cmd connectivity airplane-mode enable", "cmd connectivity airplane-mode disable"),
        )
        // The window command came with Android 12, and the Wi-Fi and location commands with Android 11.
        val android11 = android12 + (PhoneSwitch.AUTO_ROTATE to listOf(
            "settings --user current put system accelerometer_rotation 1",
            "settings --user current put system accelerometer_rotation 0",
        ))
        val android10 = android11 + mapOf(
            PhoneSwitch.WIFI to listOf("svc wifi enable", "svc wifi disable"),
            PhoneSwitch.LOCATION to listOf(
                "settings --user current put secure location_mode 3", "settings --user current put secure location_mode 0",
            ),
        )
        assertEquals(android10, commands(29))
        assertEquals(android11, commands(30))
        for (sdk in listOf(31, 36, 37)) assertEquals(android12, commands(sdk))
    }

    @Test
    fun theShizukuProcessAcceptsOnlyKnownSwitchesAndDirections() {
        PhoneSwitch.entries.forEach { switch ->
            assertEquals(switch.command(true, 36), switchCommand(switch.ordinal, 1, 36))
            assertEquals(switch.command(false, 36), switchCommand(switch.ordinal, 0, 36))
        }
        listOf(-1 to 1, PhoneSwitch.entries.size to 1, 0 to 2, 0 to -1).forEach { (switch, on) ->
            assertThrows(IllegalArgumentException::class.java) { switchCommand(switch, on, 36) }
        }
    }

    @Test
    fun settingsAreOnOffOrUnknown() {
        assertEquals(SwitchState.ON, settingState(1))
        assertEquals(SwitchState.OFF, settingState(0))
        listOf(null, -1, 2, 99).forEach { assertNull(settingState(it)) }

        assertEquals(SwitchState.ON, bluetoothSettingState(1))
        assertEquals(SwitchState.OFF, bluetoothSettingState(0))
        assertEquals(SwitchState.OFF, bluetoothSettingState(2))
        listOf(null, -1, 3).forEach { assertNull(bluetoothSettingState(it)) }
    }

    @Test
    fun wifiIsSettledOnlyOnceTheRadioAgrees() {
        // The radio reports 0 turning off, 1 off, 2 turning on, 3 on and 4 unknown.
        for (setting in listOf(1, 2)) {
            assertEquals(SwitchState.ON, wifiState(setting, 3))
            assertEquals(SwitchState.ON, wifiState(setting, null))
            for (radio in listOf(0, 1, 2, 4)) assertEquals(SwitchState.TURNING_ON, wifiState(setting, radio))
        }
        for (setting in listOf(0, 3)) {
            assertEquals(SwitchState.OFF, wifiState(setting, 1))
            assertEquals(SwitchState.OFF, wifiState(setting, null))
            for (radio in listOf(0, 2, 3, 4)) assertEquals(SwitchState.TURNING_OFF, wifiState(setting, radio))
        }
        for (setting in listOf(null, -1, 4)) assertNull(wifiState(setting, 3))
    }

    @Test
    fun bluetoothReportsItsTurningStates() {
        assertEquals(
            listOf(SwitchState.OFF, SwitchState.TURNING_ON, SwitchState.ON, SwitchState.TURNING_OFF),
            (10..13).map(::bluetoothState),
        )
        listOf(null, 0, 14, 15, 16).forEach { assertNull(bluetoothState(it)) }
    }

    @Test
    fun everySwitchTurnsOffAndBackOn() {
        PhoneSwitch.entries.forEach { switch ->
            val phone = FakePhone(SwitchState.ON)
            assertEquals(SwitchResult.Changed(false), run(switch, phone))
            assertEquals(SwitchState.OFF, phone.state)
            assertEquals(SwitchResult.Changed(true), run(switch, phone))
            assertEquals(SwitchState.ON, phone.state)
        }
    }

    @Test
    fun aSlowChangeIsConfirmedOnceItIsDone() {
        val phone = FakePhone(SwitchState.OFF, polls = listOf(SwitchState.OFF, SwitchState.TURNING_ON, SwitchState.ON))
        assertEquals(SwitchResult.Changed(true), run(PhoneSwitch.BLUETOOTH, phone, waitMs = 2_000))
    }

    @Test
    fun aChangeThatDoesNotFinishIsNotCalledDone() {
        assertEquals(
            SwitchResult.Unconfirmed,
            run(PhoneSwitch.WIFI, FakePhone(SwitchState.OFF, polls = listOf(SwitchState.TURNING_ON))),
        )
        assertEquals(SwitchResult.Unconfirmed, run(PhoneSwitch.WIFI, FakePhone(SwitchState.OFF, polls = listOf(null))))
    }

    @Test
    fun aPressDuringASlowChangeTurnsItBack() {
        val phone = FakePhone(SwitchState.TURNING_ON)
        assertEquals(SwitchResult.Changed(false), run(PhoneSwitch.BLUETOOTH, phone))
        assertEquals(listOf(false), phone.requests)
    }

    @Test
    fun twoQuickPressesEndWhereTheyStarted() = runBlocking {
        val phone = FakePhone(SwitchState.ON, commandMs = 50)
        val presses = List(2) { async { toggle(PhoneSwitch.WIFI, phone, waitMs = 300) } }
        assertEquals(listOf(SwitchResult.Changed(false), SwitchResult.Changed(true)), presses.map { it.await() })
        assertEquals(listOf(false, true), phone.requests)
        assertEquals(SwitchState.ON, phone.state)
    }

    @Test
    fun withoutShizukuNothingIsSentAndTheReasonIsNamed() {
        PhoneSwitch.entries.forEach { switch ->
            val stopped = FakePhone(SwitchState.ON, ShizukuAccess(running = false, allowed = false))
            assertEquals(SwitchResult.NeedsUser(SwitchProblem.SHIZUKU_NOT_RUNNING), run(switch, stopped))
            val refused = FakePhone(SwitchState.ON, ShizukuAccess(running = true, allowed = false))
            assertEquals(SwitchResult.NeedsUser(SwitchProblem.SHIZUKU_NOT_ALLOWED), run(switch, refused))
            assertEquals(emptyList<Boolean>(), stopped.requests + refused.requests)
        }
    }

    @Test
    fun aMissingFailedOrIgnoredCommandLeavesItToTheUser() {
        PhoneSwitch.entries.forEach { switch ->
            for (succeeds in listOf(true, false)) {
                val phone = FakePhone(SwitchState.ON, polls = listOf(SwitchState.ON), succeeds = succeeds)
                assertEquals(SwitchResult.NeedsUser(SwitchProblem.REFUSED), run(switch, phone))
            }
        }
    }

    @Test
    fun aLostAnswerStillCountsWhenTheChangeIsVisible() {
        val phone = FakePhone(SwitchState.ON, succeeds = false)
        assertEquals(SwitchResult.Changed(false), run(PhoneSwitch.WIFI, phone))
    }

    @Test
    fun anUnreadableStateIsNeverChanged() {
        val phone = FakePhone(null)
        assertEquals(SwitchResult.NeedsUser(SwitchProblem.REFUSED), run(PhoneSwitch.LOCATION, phone))
        assertEquals(emptyList<Boolean>(), phone.requests)
    }

    @Test
    fun aCallBlocksOnlyTheChangesThatCanCutIt() {
        val blocked = PhoneSwitch.entries.flatMap { switch ->
            listOf(SwitchState.ON, SwitchState.OFF).mapNotNull { before ->
                val phone = FakePhone(before, call = true)
                val result = run(switch, phone)
                if (result == SwitchResult.InCall) {
                    assertEquals(before, phone.state)
                    switch to !before.on
                } else {
                    assertEquals(SwitchResult.Changed(!before.on), result)
                    null
                }
            }
        }
        assertEquals(
            listOf(PhoneSwitch.WIFI to false, PhoneSwitch.MOBILE_DATA to false, PhoneSwitch.AIRPLANE_MODE to true),
            blocked,
        )
    }

    @Test
    fun everySwitchOpensItsOwnPage() {
        assertEquals(
            mapOf(
                PhoneSwitch.WIFI to listOf("android.settings.panel.action.WIFI"),
                PhoneSwitch.BLUETOOTH to listOf("android.settings.BLUETOOTH_SETTINGS"),
                PhoneSwitch.MOBILE_DATA to listOf("android.settings.panel.action.INTERNET_CONNECTIVITY"),
                PhoneSwitch.AUTO_ROTATE to listOf("android.settings.AUTO_ROTATE_SETTINGS", "android.settings.DISPLAY_SETTINGS"),
                PhoneSwitch.LOCATION to listOf("android.settings.LOCATION_SOURCE_SETTINGS"),
                PhoneSwitch.AIRPLANE_MODE to listOf("android.settings.AIRPLANE_MODE_SETTINGS"),
            ),
            PhoneSwitch.entries.associateWith { it.pages.toList() },
        )
    }

    @Test
    fun confirmationsNameTheSwitchAndItsNewState() {
        assertEquals(
            listOf("Wi-Fi", "Bluetooth", "Mobile data", "Auto-rotate", "Location", "Airplane mode")
                .flatMap { listOf("$it on", "$it off") },
            PhoneSwitch.entries.flatMap { listOf(EnglishTexts.get(it.onText), EnglishTexts.get(it.offText)) },
        )
    }

    @Test
    fun theSearchFindsSwitchesByOtherNames() {
        fun found(query: String) = DeviceAction.entries.filter { it.isFoundBy(query, EnglishTexts) }
        assertEquals(listOf(DeviceAction.WIFI, DeviceAction.WIFI_PANEL), found("wifi"))
        assertEquals(listOf(DeviceAction.WIFI, DeviceAction.WIFI_PANEL), found("Wi-Fi"))
        assertEquals(listOf(DeviceAction.BLUETOOTH, DeviceAction.BLUETOOTH_SETTINGS), found("bluetooth"))
        assertEquals(listOf(DeviceAction.MOBILE_DATA, DeviceAction.INTERNET_PANEL), found("mobile data"))
        assertEquals(listOf(DeviceAction.AUTO_ROTATE), found("auto rotate"))
        assertEquals(listOf(DeviceAction.LOCATION), found("gps"))
        assertEquals(listOf(DeviceAction.AIRPLANE_MODE), found("flight mode"))
        assertEquals(DeviceAction.entries, found(""))
    }

    private fun run(switch: PhoneSwitch, phone: SwitchPhone, waitMs: Long = 250): SwitchResult =
        runBlocking { toggle(switch, phone, waitMs) }

    /** After a command it shows [polls] one by one and stays at the last. Without them it shows the new state at once. */
    private class FakePhone(
        var state: SwitchState?,
        private val access: ShizukuAccess = ShizukuAccess(running = true, allowed = true),
        private val call: Boolean = false,
        private val succeeds: Boolean = true,
        private val commandMs: Long = 0,
        private val polls: List<SwitchState?>? = null,
    ) : SwitchPhone {
        val requests = mutableListOf<Boolean>()
        private val pending = ArrayDeque<SwitchState?>()

        override fun shizuku() = access
        override fun inCall() = call

        override fun read(switch: PhoneSwitch): SwitchState? {
            if (pending.isNotEmpty()) state = pending.removeFirst()
            return state
        }

        override suspend fun set(switch: PhoneSwitch, on: Boolean): Boolean {
            requests += on
            delay(commandMs)
            pending += polls ?: listOf(if (on) SwitchState.ON else SwitchState.OFF)
            return succeeds
        }
    }
}
