package com.heykay.snapkeymap

import android.Manifest
import android.content.Context
import android.content.SharedPreferences
import android.content.pm.PackageManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.json.JSONArray

enum class ThemeMode { SYSTEM, LIGHT, DARK }
enum class ThemeColors { WALLPAPER, BLUE, GREEN, AMBER, MONO, PURPLE, ROSE, RED, TEAL }
enum class GrantMethod { SHIZUKU, ADB }
enum class SetupPage { METHOD, LOG_ACCESS, ACCESSIBILITY, BATTERY, NOTIFICATIONS, TEACH, ACTIONS }

data class Config(
    val enabled: Boolean = true,
    val showConfirmations: Boolean = true,
    /** Never empty, with unique ids. [ConfigStore] and backups keep it valid. */
    val profiles: List<Profile> = listOf(Profile(
        DEFAULT_PROFILE_ID, DEFAULT_PROFILE_NAME, mapOf(Gesture.SINGLE to SnapAction.Device(DeviceAction.FLASHLIGHT)),
    )),
    val activeProfileId: String = profiles.first().id,
    val schedule: ProfileSchedule? = null,
    /** A Gesture without an entry keeps its other Action. So do [screenOffActions]. */
    val lockScreenActions: Map<Gesture, SnapAction> = emptyMap(),
    val screenOffActions: Map<Gesture, SnapAction> = emptyMap(),
    /** Keyed by package name. */
    val appRules: Map<String, AppRule> = emptyMap(),
    val ringerPresets: List<List<RingerMode>> = DEFAULT_RINGER_PRESETS,
    val gestureVibrations: Map<Gesture, VibrationChoice> = DEFAULT_GESTURE_VIBRATIONS,
    /** Shared by every Ringer action; played for the mode it switches to. */
    val ringerVibrations: Map<RingerMode, VibrationChoice> = DEFAULT_RINGER_VIBRATIONS,
    /** Set when Android hands the Snap Key to apps as a normal key. Then no log access is needed. */
    val keyEvent: LearnedKey? = null,
    val inputKey: InputKey? = null,
    /** Set when the Snap Key can only be seen in the system log. */
    val logSignature: KeySignature? = null,
    val logKeyCode: String? = null,
    val holdRepeats: Boolean = true,
    val releaseGapMs: Long = DEFAULT_RELEASE_GAP_MS,
    val doublePressWindowMs: Long = 350L,
    val holdMs: Long = 650L,
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val themeColors: ThemeColors = ThemeColors.WALLPAPER,
    val pureBlack: Boolean = false,
    val setupComplete: Boolean = false,
    val introSeen: Boolean = false,
    /** Local to this phone, so backups leave it out. */
    val playFeeAskSeen: Boolean = false,
    /**
     * The user says that Oppo's own Snap Key action is None. The app can't check it. It is about this phone's
     * settings, so backups leave it out.
     */
    val oppoActionMarkedDone: Boolean = false,
    /** Local to this phone, so backups leave it out. */
    val whatsNewSeenVersionCode: Int = 0,
    /**
     * The user had used version 1.3's lock next to a Gesture, and hasn't been told yet where it went. Local to this
     * phone, so backups leave it out.
     */
    val lockNoteDue: Boolean = false,
    /** Null until the user confirms a method, so an interrupted first run starts with the choice. */
    val grantMethod: GrantMethod? = null,
    val setupSkipped: Set<SetupPage> = emptySet(),
    val dontAskAccess: Set<AccessNeed> = emptySet(),
) {
    val needsLogAccess get() = keyEvent == null
    val isTaught get() = keyEvent != null || logSignature?.isUsable == true
    /** A hold needs either explicit down/up edges or log lines that repeat while held. */
    val canDetectHold get() = keyEvent != null || inputKey != null || logSignature?.hasExplicitKeyEdges == true || holdRepeats
    /** Without explicit edges a release is known only [releaseGapMs] later, so three quick presses look like one. */
    val canDetectTriple get() =
        keyEvent != null || inputKey != null || logSignature == null || logSignature.hasExplicitKeyEdges

    val activeProfile get() = profiles.first { it.id == activeProfileId }
    val actions get() = activeProfile.actions
    val pausedApps get() = appRules.filterValues { it == AppRule.Pause }.keys

    /** The active Profile's Action. [resolve] says what a press runs. */
    fun action(gesture: Gesture): SnapAction = actions[gesture] ?: SnapAction.NoAction
    fun vibration(gesture: Gesture): VibrationChoice = gestureVibrations[gesture] ?: DEFAULT_GESTURE_VIBRATION
    fun vibration(mode: RingerMode): VibrationChoice = ringerVibrations[mode] ?: mode.defaultVibrationChoice
}

internal val DEFAULT_RINGER_PRESETS = listOf(RingerMode.entries.toList())

internal fun ringerPresetsToJson(presets: List<List<RingerMode>>): String =
    JSONArray(presets.map { modes -> JSONArray(modes.map { it.name }) }).toString()

internal fun loadRingerPresets(text: String?, actions: Collection<SnapAction>): List<List<RingerMode>> {
    val array = runCatching { JSONArray(text ?: "[]") }.getOrNull()
    val presets = (0 until (array?.length() ?: 0)).mapNotNull { index ->
        runCatching {
            val modes = array!!.getJSONArray(index)
            SnapAction.Ringer(List(modes.length()) { RingerMode.valueOf(modes.getString(it)) }).modes
        }.getOrNull()
    }.distinct().ifEmpty { DEFAULT_RINGER_PRESETS }
    return (presets + actions.filterIsInstance<SnapAction.Ringer>().map { it.modes }).distinct()
}

internal fun Config.editRingerPreset(oldModes: List<RingerMode>, newModes: List<RingerMode>): Config {
    val replacement = SnapAction.Ringer(newModes)
    require(newModes == oldModes || newModes !in ringerPresets)
    require(oldModes in ringerPresets)
    return copy(
        ringerPresets = ringerPresets.map { if (it == oldModes) newModes else it },
    ).mapActions { if (it == SnapAction.Ringer(oldModes)) replacement else it }
}

class ConfigStore internal constructor(
    private val prefs: SharedPreferences,
    private val installedVersionCode: Int = 0,
    private val hasLogPermission: () -> Boolean,
) {
    constructor(context: Context) : this(
        context.getSharedPreferences("snapkey", Context.MODE_PRIVATE),
        context.packageManager.getPackageInfo(context.packageName, 0).longVersionCode.toInt(),
        { context.checkSelfPermission(Manifest.permission.READ_LOGS) == PackageManager.PERMISSION_GRANTED },
    )

    private val state = MutableStateFlow(load())
    val config: StateFlow<Config> = state.asStateFlow()

    @Synchronized
    fun update(change: (Config) -> Config) {
        state.update { current ->
            bounded(change(current))
        }
        save(state.value)
    }

    @Synchronized
    internal fun updateConfirmed(change: (Config) -> Config): Boolean {
        val changed = bounded(change(state.value))
        val previous = prefs.all.mapValues { (_, value) -> if (value is Set<*>) value.toSet() else value }
        val saved = runCatching { edit(changed).commit() }.getOrDefault(false)
        if (!saved) {
            // commit can change SharedPreferences memory even when its disk write fails.
            runCatching {
                prefs.edit().apply {
                    clear()
                    previous.forEach { (key, value) ->
                        when (value) {
                            is Boolean -> putBoolean(key, value)
                            is Int -> putInt(key, value)
                            is Long -> putLong(key, value)
                            is Float -> putFloat(key, value)
                            is String -> putString(key, value)
                            is Set<*> -> putStringSet(key, value.filterIsInstance<String>().toSet())
                            else -> Unit
                        }
                    }
                }.commit()
            }
            return false
        }
        state.value = changed
        return true
    }

    private fun bounded(config: Config) = config.withValidProfiles().copy(
        doublePressWindowMs = config.doublePressWindowMs.coerceIn(200L, 600L),
        holdMs = config.holdMs.coerceIn(300L, 1200L),
        releaseGapMs = config.releaseGapMs.coerceIn(RELEASE_GAP_RANGE_MS),
    )

    /**
     * The Actions and where they apply, with every other setting at its default. Version 1.3 kept them under other
     * keys. Those are read until the first save, which replaces them in one write, so stopping early loses nothing.
     */
    private fun loadActionSettings(): Config {
        if (prefs.contains("profiles")) {
            return Config(
                profiles = loadProfiles(prefs.getString("profiles", null)),
                activeProfileId = prefs.getString("active_profile", null).orEmpty(),
                schedule = loadSchedule(prefs.getString("schedule", null)),
                lockScreenActions = loadActions(prefs.getString("lock_screen_actions", null)),
                screenOffActions = loadActions(prefs.getString("screen_off_actions", null)),
                appRules = loadAppRules(prefs.getString("app_rules", null)),
            )
        }
        val defaults = Config()
        val unlockedOnly = prefs.getStringSet("unlocked_only", emptySet()).orEmpty()
        return version13ActionSettings(
            actions = VERSION_1_3_GESTURES.associateWith { gesture ->
                SnapAction.fromJson(prefs.getString("action_${gesture.name}", null)) ?: defaults.action(gesture)
            },
            unlockedOnly = VERSION_1_3_GESTURES.filter { it.name in unlockedOnly }.toSet(),
            pausedApps = prefs.getStringSet("paused_apps", emptySet()).orEmpty().toSet(),
        )
    }

    private fun load(): Config {
        val defaults = Config()
        val actionSettings = loadActionSettings()
        val keyCode = prefs.getInt("key_code", -1)
        val tag = prefs.getString("log_tag", null)
        val message = prefs.getString("log_message", null)
        val theme = prefs.getString("theme", null)
        val themeColors = prefs.getString("theme_colors", null)
        val config = bounded(actionSettings.copy(
            enabled = prefs.getBoolean("enabled", true),
            showConfirmations = prefs.getBoolean("show_confirmations", true),
            ringerPresets = loadRingerPresets(prefs.getString("ringer_presets", null), actionSettings.allActions()),
            gestureVibrations = Gesture.entries.associateWith {
                VibrationChoice.fromJson(prefs.getString("vibration_${it.name}", null)) ?: defaults.vibration(it)
            },
            ringerVibrations = RingerMode.entries.associateWith {
                VibrationChoice.fromJson(prefs.getString("ringer_vibration_${it.name}", null)) ?: defaults.vibration(it)
            },
            keyEvent = if (keyCode >= 0) LearnedKey(keyCode, prefs.getInt("scan_code", 0)) else null,
            inputKey = prefs.getString("input_code", null)?.let(::InputKey),
            logKeyCode = prefs.getString("log_key_code", null),
            logSignature = if (tag != null && message != null) {
                KeySignature(tag, message, prefs.getString("log_uid", null)?.let(::normalizeLogUid))
            } else null,
            holdRepeats = prefs.getBoolean("hold_repeats", true),
            releaseGapMs = prefs.getLong("release_gap", DEFAULT_RELEASE_GAP_MS),
            doublePressWindowMs = prefs.getLong("double_press_window", 350L),
            holdMs = prefs.getLong("hold_ms", 650L),
            theme = ThemeMode.entries.firstOrNull { it.name == theme } ?: ThemeMode.SYSTEM,
            themeColors = ThemeColors.entries.firstOrNull { it.name == themeColors } ?: ThemeColors.WALLPAPER,
            pureBlack = prefs.getBoolean("pure_black", false),
            setupComplete = prefs.getBoolean("setup_complete", false),
            // Older versions persist setup_complete on first open, even before any step is finished.
            introSeen = prefs.getBoolean("intro_seen", prefs.contains("setup_complete") ||
                prefs.getString("grant_method", null) != null ||
                prefs.getStringSet("setup_skipped", emptySet()).orEmpty().isNotEmpty() ||
                keyCode >= 0 || prefs.getString("input_code", null) != null || tag != null || message != null ||
                prefs.getString("log_key_code", null) != null),
            playFeeAskSeen = prefs.getBoolean("play_fee_ask_seen", false),
            oppoActionMarkedDone = prefs.getBoolean("oppo_action_marked_done", false),
            // A fresh install has nothing new to show. Older versions always persist setup_complete.
            whatsNewSeenVersionCode = prefs.getInt(
                "whats_new_seen_version_code",
                if (prefs.contains("setup_complete")) 0 else installedVersionCode,
            ),
            // Version 1.3 set unlock_hint_shown once the lock had been used. A lock can also come from a restored backup.
            lockNoteDue = prefs.getBoolean(
                "lock_note_due",
                prefs.getBoolean("unlock_hint_shown", false) ||
                    prefs.getStringSet("unlocked_only", emptySet()).orEmpty().isNotEmpty(),
            ),
            grantMethod = GrantMethod.entries.firstOrNull { it.name == prefs.getString("grant_method", null) },
            setupSkipped = setOf(SetupPage.BATTERY, SetupPage.NOTIFICATIONS).filter {
                it.name in prefs.getStringSet("setup_skipped", emptySet()).orEmpty()
            }.toSet(),
            dontAskAccess = AccessNeed.entries.filter {
                it.name in prefs.getStringSet("dont_ask_access", emptySet()).orEmpty()
            }.toSet(),
        ))
        if (!prefs.contains("setup_complete")) {
            val migrated = config.copy(
                setupComplete = config.isTaught && hasLogPermission(),
            )
            save(migrated)
            return migrated
        }
        return config
    }

    private fun save(config: Config) {
        edit(config).apply()
    }

    private fun edit(config: Config): SharedPreferences.Editor =
        prefs.edit().apply {
            putBoolean("enabled", config.enabled)
            putBoolean("show_confirmations", config.showConfirmations)
            putString("theme", config.theme.name)
            putString("theme_colors", config.themeColors.name)
            putBoolean("pure_black", config.pureBlack)
            putBoolean("setup_complete", config.setupComplete)
            putBoolean("intro_seen", config.introSeen)
            putBoolean("play_fee_ask_seen", config.playFeeAskSeen)
            putBoolean("oppo_action_marked_done", config.oppoActionMarkedDone)
            putInt("whats_new_seen_version_code", config.whatsNewSeenVersionCode)
            putBoolean("lock_note_due", config.lockNoteDue)
            remove("unlock_hint_shown")
            putString("grant_method", config.grantMethod?.name)
            putStringSet("setup_skipped", config.setupSkipped.map { it.name }.toSet())
            putStringSet("dont_ask_access", config.dontAskAccess.map { it.name }.toSet())
            putString("profiles", profilesToJson(config.profiles).toString())
            putString("active_profile", config.activeProfileId)
            putString("schedule", config.schedule?.let { scheduleToJson(it).toString() })
            putString("lock_screen_actions", actionsToJson(config.lockScreenActions).toString())
            putString("screen_off_actions", actionsToJson(config.screenOffActions).toString())
            putString("app_rules", appRulesToJson(config.appRules).toString())
            VERSION_1_3_GESTURES.forEach { remove("action_${it.name}") }
            remove("unlocked_only")
            remove("paused_apps")
            putString("ringer_presets", ringerPresetsToJson(config.ringerPresets))
            Gesture.entries.forEach { putString("vibration_${it.name}", config.vibration(it).toJson()) }
            RingerMode.entries.forEach { putString("ringer_vibration_${it.name}", config.vibration(it).toJson()) }
            putInt("key_code", config.keyEvent?.keyCode ?: -1)
            putInt("scan_code", config.keyEvent?.scanCode ?: 0)
            putString("input_code", config.inputKey?.code)
            putString("log_key_code", config.logKeyCode)
            if (config.logSignature != null) {
                putString("log_tag", config.logSignature.tag)
                putString("log_message", config.logSignature.message)
                putString("log_uid", config.logSignature.uid?.let(::normalizeLogUid))
            } else {
                remove("log_tag")
                remove("log_message")
                remove("log_uid")
            }
            putBoolean("hold_repeats", config.holdRepeats)
            putLong("release_gap", config.releaseGapMs)
            putLong("double_press_window", config.doublePressWindowMs)
            putLong("hold_ms", config.holdMs)
        }
}
