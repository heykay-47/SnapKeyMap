package com.heykay.snapkeymap

import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.IntentFilter
import android.location.LocationManager
import android.media.AudioManager
import android.net.wifi.WifiManager
import android.os.Build
import android.provider.Settings
import android.telephony.SubscriptionManager
import android.telephony.TelephonyManager
import androidx.annotation.StringRes
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull

/** Wi-Fi and Bluetooth can take a few seconds to turn on. */
private const val SWITCH_WAIT_MS = 4_000L
private const val REFUSED_WAIT_MS = 500L
private const val SWITCH_CHECK_MS = 100L

/**
 * Something Android lets only the shell turn on and off, so it needs Shizuku.
 * [pages] are the screens where the user can do it by hand, best first.
 */
internal enum class PhoneSwitch(@StringRes val onText: Int, @StringRes val offText: Int, vararg val pages: String) {
    WIFI(R.string.wifi_on, R.string.wifi_off, Settings.Panel.ACTION_WIFI),
    BLUETOOTH(R.string.bluetooth_on, R.string.bluetooth_off, Settings.ACTION_BLUETOOTH_SETTINGS),
    MOBILE_DATA(R.string.mobile_data_on, R.string.mobile_data_off, Settings.Panel.ACTION_INTERNET_CONNECTIVITY),
    AUTO_ROTATE(
        R.string.auto_rotate_on, R.string.auto_rotate_off,
        Settings.ACTION_AUTO_ROTATE_SETTINGS, Settings.ACTION_DISPLAY_SETTINGS,
    ),
    LOCATION(R.string.location_on, R.string.location_off, Settings.ACTION_LOCATION_SOURCE_SETTINGS),
    AIRPLANE_MODE(R.string.airplane_mode_on, R.string.airplane_mode_off, Settings.ACTION_AIRPLANE_MODE_SETTINGS);

    /** The whole shell command. Nothing in it comes from a setting, a backup or another app. */
    fun command(on: Boolean, sdk: Int): List<String> {
        val enable = if (on) "enable" else "disable"
        return when (this) {
            WIFI ->
                if (sdk >= Build.VERSION_CODES.R) listOf("cmd", "wifi", "set-wifi-enabled", if (on) "enabled" else "disabled")
                else listOf("svc", "wifi", enable)
            BLUETOOTH -> listOf("svc", "bluetooth", enable)
            MOBILE_DATA -> listOf("svc", "data", enable)
            // Like Quick Settings, this locks the screen the way it is turned now. The plain setting turns it upright.
            AUTO_ROTATE ->
                if (sdk >= Build.VERSION_CODES.S) listOf("cmd", "window", "user-rotation", if (on) "free" else "lock")
                else putSetting("system", "accelerometer_rotation", if (on) "1" else "0")
            LOCATION ->
                if (sdk >= Build.VERSION_CODES.R) listOf("cmd", "location", "set-location-enabled", on.toString())
                else putSetting("secure", "location_mode", if (on) "3" else "0")
            AIRPLANE_MODE -> listOf("cmd", "connectivity", "airplane-mode", enable)
        }
    }

    /** A call can run over any of these connections, and Android doesn't tell the app which one. */
    fun canCutCall(turnOn: Boolean): Boolean = when (this) {
        WIFI, MOBILE_DATA -> !turnOn
        AIRPLANE_MODE -> turnOn
        BLUETOOTH, AUTO_ROTATE, LOCATION -> false
    }
}

private fun putSetting(table: String, key: String, value: String): List<String> =
    listOf("settings", "--user", "current", "put", table, key, value)

/** The command for the numbers that [setSwitchWithShizuku] sends to the Shizuku process. */
internal fun switchCommand(switch: Int, on: Int, sdk: Int): List<String> {
    require(switch in PhoneSwitch.entries.indices && on in 0..1) { "Invalid switch" }
    return PhoneSwitch.entries[switch].command(on == 1, sdk)
}

/** While Android is still changing it, [on] is where it is heading. */
internal enum class SwitchState(val on: Boolean, val settled: Boolean) {
    ON(true, true),
    OFF(false, true),
    TURNING_ON(true, false),
    TURNING_OFF(false, false),
}

/** Null for a value Android doesn't document. */
internal fun settingState(value: Int?): SwitchState? = when (value) {
    1 -> SwitchState.ON
    0 -> SwitchState.OFF
    else -> null
}

/**
 * [setting] is what was last asked for: 2 is on during airplane mode, and 3 is off because of it. [radio] is what the
 * Wi-Fi radio last reported, or null if it never did.
 */
internal fun wifiState(setting: Int?, radio: Int?): SwitchState? = when (setting) {
    1, 2 -> if (radio == null || radio == WifiManager.WIFI_STATE_ENABLED) SwitchState.ON else SwitchState.TURNING_ON
    0, 3 -> if (radio == null || radio == WifiManager.WIFI_STATE_DISABLED) SwitchState.OFF else SwitchState.TURNING_OFF
    else -> null
}

internal fun bluetoothState(adapter: Int?): SwitchState? = when (adapter) {
    BluetoothAdapter.STATE_ON -> SwitchState.ON
    BluetoothAdapter.STATE_OFF -> SwitchState.OFF
    BluetoothAdapter.STATE_TURNING_ON -> SwitchState.TURNING_ON
    BluetoothAdapter.STATE_TURNING_OFF -> SwitchState.TURNING_OFF
    else -> null
}

/** The saved Bluetooth setting. 2 means that airplane mode turned it off. */
internal fun bluetoothSettingState(value: Int?): SwitchState? = settingState(if (value == 2) 0 else value)

internal sealed interface SwitchResult {
    /** Read again after the change, and it is [on]. */
    data class Changed(val on: Boolean) : SwitchResult

    /** Android accepted the change, but hadn't finished it or didn't say so in time. */
    data object Unconfirmed : SwitchResult

    /** Left alone, because the change could cut the call. */
    data object InCall : SwitchResult

    /** The app couldn't change it, so the user has to. */
    data class NeedsUser(val why: SwitchProblem) : SwitchResult
}

internal enum class SwitchProblem(@StringRes val message: Int) {
    SHIZUKU_NOT_RUNNING(R.string.switch_shizuku_not_running),
    SHIZUKU_NOT_ALLOWED(R.string.switch_shizuku_not_allowed),
    REFUSED(R.string.switch_refused),
}

/** What [toggle] needs from the phone. */
internal interface SwitchPhone {
    fun shizuku(): ShizukuAccess
    fun inCall(): Boolean

    /** Null when Android doesn't say. */
    fun read(switch: PhoneSwitch): SwitchState?

    /** Returns false if the command failed. */
    suspend fun set(switch: PhoneSwitch, on: Boolean): Boolean
}

// One for all switches, because airplane mode changes the others too.
private val switchMutex = Mutex()

/** Turns [switch] to the opposite of what it is now. A second press waits for the first one and then turns it back. */
internal suspend fun toggle(switch: PhoneSwitch, phone: SwitchPhone, waitMs: Long = SWITCH_WAIT_MS): SwitchResult =
    switchMutex.withLock {
        val shizuku = phone.shizuku()
        if (!shizuku.running) return SwitchResult.NeedsUser(SwitchProblem.SHIZUKU_NOT_RUNNING)
        if (!shizuku.allowed) return SwitchResult.NeedsUser(SwitchProblem.SHIZUKU_NOT_ALLOWED)
        val before = phone.read(switch) ?: return SwitchResult.NeedsUser(SwitchProblem.REFUSED)
        val turnOn = !before.on
        if (switch.canCutCall(turnOn) && phone.inCall()) return SwitchResult.InCall
        // Turning Wi-Fi off can end Shizuku before it answers, so even a failed command gets a second look.
        val limit = if (phone.set(switch, turnOn)) waitMs else minOf(waitMs, REFUSED_WAIT_MS)
        val after = phone.awaitState(switch, turnOn, limit)
        when {
            after == null -> SwitchResult.Unconfirmed
            after.on != turnOn -> SwitchResult.NeedsUser(SwitchProblem.REFUSED)
            after.settled -> SwitchResult.Changed(turnOn)
            else -> SwitchResult.Unconfirmed
        }
    }

/** Waits until [switch] has finished turning, and returns the last state it read. */
private suspend fun SwitchPhone.awaitState(switch: PhoneSwitch, on: Boolean, limitMs: Long): SwitchState? {
    var state = read(switch)
    withTimeoutOrNull(limitMs) {
        while (state?.on != on || state?.settled != true) {
            delay(SWITCH_CHECK_MS)
            state = read(switch)
        }
    }
    return state
}

/** Reads through public settings and calls that need no permission, so it still works when Shizuku stops. */
internal class AndroidSwitchPhone(private val context: Context) : SwitchPhone {
    private val resolver = context.contentResolver

    override fun shizuku() = readShizukuAccess()

    override fun inCall(): Boolean = when (context.getSystemService(AudioManager::class.java).mode) {
        AudioManager.MODE_RINGTONE, AudioManager.MODE_IN_CALL, AudioManager.MODE_IN_COMMUNICATION,
        AudioManager.MODE_CALL_SCREENING -> true
        else -> false
    }

    override fun read(switch: PhoneSwitch): SwitchState? = runCatching {
        when (switch) {
            PhoneSwitch.WIFI -> wifiState(global(Settings.Global.WIFI_ON), wifiRadio())
            // Before Android 12, only apps with the Bluetooth permission can ask the adapter.
            PhoneSwitch.BLUETOOTH ->
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    bluetoothState(context.getSystemService(BluetoothManager::class.java).adapter?.state)
                } else bluetoothSettingState(global(Settings.Global.BLUETOOTH_ON))
            PhoneSwitch.MOBILE_DATA -> settingState(mobileData())
            PhoneSwitch.AUTO_ROTATE -> settingState(Settings.System.getInt(resolver, Settings.System.ACCELEROMETER_ROTATION))
            PhoneSwitch.LOCATION ->
                if (context.getSystemService(LocationManager::class.java).isLocationEnabled) SwitchState.ON else SwitchState.OFF
            PhoneSwitch.AIRPLANE_MODE -> settingState(global(Settings.Global.AIRPLANE_MODE_ON))
        }
    }.getOrNull()

    override suspend fun set(switch: PhoneSwitch, on: Boolean): Boolean = try {
        setSwitchWithShizuku(context, switch, on).exitCode == 0
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        false
    }

    private fun global(name: String): Int = Settings.Global.getInt(resolver, name)

    /** Android keeps the last Wi-Fi state broadcast, and reading it registers nothing. */
    private fun wifiRadio(): Int? =
        context.registerReceiver(null, IntentFilter(WifiManager.WIFI_STATE_CHANGED_ACTION))
            ?.getIntExtra(WifiManager.EXTRA_WIFI_STATE, WifiManager.WIFI_STATE_UNKNOWN)

    /** Android keeps one value per SIM on a phone with two slots, and counts a missing value as on. */
    @Suppress("DEPRECATION")
    private fun mobileData(): Int {
        val sim = SubscriptionManager.getDefaultDataSubscriptionId()
        val perSim = context.getSystemService(TelephonyManager::class.java).phoneCount > 1 &&
            sim != SubscriptionManager.INVALID_SUBSCRIPTION_ID
        return Settings.Global.getInt(resolver, if (perSim) "mobile_data$sim" else "mobile_data", 1)
    }
}
