package com.heykay.snapkeymap

import androidx.annotation.StringRes
import org.json.JSONArray
import org.json.JSONObject

/** [englishName] is the fixed English name, for bug reports and backup errors. Screens show [title]. */
enum class Gesture(val englishName: String, @StringRes val title: Int) {
    SINGLE("Press", R.string.gesture_single),
    DOUBLE("Double press", R.string.gesture_double),
    TRIPLE("Triple press", R.string.gesture_triple),
    LONG("Press & hold", R.string.gesture_long),
    TAP_HOLD("Tap, then hold", R.string.gesture_tap_hold),
}

enum class Section(@StringRes val title: Int) {
    PHONE(R.string.section_phone),
    SWITCHES(R.string.section_switches),
    SCREEN(R.string.section_screen),
    MEDIA(R.string.section_media),
    OPEN(R.string.section_open),
}

/**
 * Built-in things the key can do. [needsService] actions go through the accessibility service.
 * [englishName] is the fixed English name for bug reports. Screens show [label]. [search] holds other words that find it.
 */
enum class DeviceAction(
    val englishName: String,
    @StringRes val label: Int,
    val section: Section,
    val needsService: Boolean = false,
    @StringRes val search: Int? = null,
) {
    FLASHLIGHT("Flashlight on / off", R.string.action_flashlight, Section.PHONE),
    DO_NOT_DISTURB("Do Not Disturb on / off", R.string.action_do_not_disturb, Section.PHONE),
    STOPWATCH("Stopwatch start / stop", R.string.action_stopwatch, Section.PHONE),
    WIFI("Wi-Fi on / off", R.string.action_wifi, Section.SWITCHES, search = R.string.search_wifi),
    BLUETOOTH("Bluetooth on / off", R.string.action_bluetooth, Section.SWITCHES),
    MOBILE_DATA("Mobile data on / off", R.string.action_mobile_data, Section.SWITCHES, search = R.string.search_mobile_data),
    AUTO_ROTATE("Auto-rotate on / off", R.string.action_auto_rotate, Section.SWITCHES, search = R.string.search_auto_rotate),
    LOCATION("Location on / off", R.string.action_location, Section.SWITCHES, search = R.string.search_location),
    AIRPLANE_MODE("Airplane mode on / off", R.string.action_airplane_mode, Section.SWITCHES, search = R.string.search_airplane_mode),
    SCREENSHOT("Take a screenshot", R.string.action_screenshot, Section.SCREEN, needsService = true),
    CIRCLE_TO_SEARCH("Circle to Search", R.string.action_circle_to_search, Section.SCREEN),
    LOCK_SCREEN("Lock the screen", R.string.action_lock_screen, Section.SCREEN, needsService = true),
    NOTIFICATIONS("Show notifications", R.string.action_notifications, Section.SCREEN, needsService = true),
    QUICK_SETTINGS("Show quick settings", R.string.action_quick_settings, Section.SCREEN, needsService = true),
    RECENT_APPS("Recent apps", R.string.action_recent_apps, Section.SCREEN, needsService = true),
    HOME("Go to home screen", R.string.action_home, Section.SCREEN, needsService = true),
    BACK("Go back", R.string.action_back, Section.SCREEN, needsService = true),
    POWER_MENU("Power menu", R.string.action_power_menu, Section.SCREEN, needsService = true),
    PLAY_PAUSE("Play / pause", R.string.action_play_pause, Section.MEDIA),
    NEXT_TRACK("Next track", R.string.action_next_track, Section.MEDIA),
    PREVIOUS_TRACK("Previous track", R.string.action_previous_track, Section.MEDIA),
    MEDIA_VOLUME_UP("Media volume up", R.string.action_media_volume_up, Section.MEDIA),
    MEDIA_VOLUME_DOWN("Media volume down", R.string.action_media_volume_down, Section.MEDIA),
    MEDIA_MUTE("Mute / unmute media", R.string.action_media_mute, Section.MEDIA),
    VOLUME_PANEL("Show volume slider", R.string.action_volume_panel, Section.MEDIA),
    CAMERA("Camera", R.string.action_camera, Section.OPEN),
    VIDEO_CAMERA("Video camera", R.string.action_video_camera, Section.OPEN),
    ASSISTANT("Voice assistant", R.string.action_assistant, Section.OPEN),
    WIFI_PANEL("Wi-Fi panel", R.string.action_wifi_panel, Section.OPEN, search = R.string.search_wifi),
    BLUETOOTH_SETTINGS("Bluetooth settings", R.string.action_bluetooth_settings, Section.OPEN),
    NFC_PANEL("NFC panel", R.string.action_nfc_panel, Section.OPEN),
    INTERNET_PANEL("Internet / mobile data panel", R.string.action_internet_panel, Section.OPEN, search = R.string.search_mobile_data);

    /** Whether the picker's search for [query] lists it. */
    fun isFoundBy(query: String, texts: Texts): Boolean =
        listOfNotNull(label, search).any { texts.get(it).contains(query, ignoreCase = true) }
}

/** [englishName] is the fixed English name for bug reports. Screens show [label]. */
enum class RingerMode(val englishName: String, @StringRes val label: Int) {
    RING("Ring", R.string.ringer_ring),
    VIBRATE("Vibrate", R.string.ringer_vibrate),
    SILENT("Silent", R.string.ringer_silent),
}

/** What AlarmClock.EXTRA_LENGTH accepts: up to 24 hours. */
internal val TIMER_SECONDS = 1..24 * 60 * 60

/** The length typed into the timer dialog, or null if a timer can't have it. An empty field counts as zero. */
internal fun timerSeconds(hours: String, minutes: String, seconds: String): Int? {
    val (h, m, s) = listOf(hours, minutes, seconds).map { if (it.isEmpty()) 0 else it.toIntOrNull() ?: return null }
    return (h * 3600L + m * 60L + s).takeIf { it in 1L..TIMER_SECONDS.last }?.toInt()
}

/** Such as "1 hour 30 minutes". */
internal fun durationText(texts: Texts, seconds: Int): String = listOf(
    R.plurals.duration_hours to seconds / 3600,
    R.plurals.duration_minutes to seconds / 60 % 60,
    R.plurals.duration_seconds to seconds % 60,
).filter { it.second > 0 }.map { (unit, count) -> texts.count(unit, count) }
    .reduce { duration, part -> texts.get(R.string.duration_join, duration, part) }

/** Far longer than a real task name, and short enough to show. */
private const val MAX_TASKER_NAME_LENGTH = 200

/** The same limit for a broadcast's action and the name of its app. Real ones are far shorter. */
private const val MAX_BROADCAST_TEXT_LENGTH = 200

/** Control characters, line breaks and invisible ones, which could make the Restore dialog show something else. */
private val HIDDEN_CHARACTERS = Regex("""[\p{Cc}\p{Cf}\p{Zl}\p{Zp}]""")

private fun isBroadcastText(text: String): Boolean =
    text.length in 1..MAX_BROADCAST_TEXT_LENGTH && text == text.trim() && !HIDDEN_CHARACTERS.containsMatchIn(text)

sealed interface SnapAction {
    data object NoAction : SnapAction
    /** With [leaveWhenInFront], it goes to the home screen instead when the app is already in front. */
    data class OpenApp(
        val packageName: String,
        val appName: String,
        val leaveWhenInFront: Boolean = false,
    ) : SnapAction
    /** An app shortcut (a Maps route, a chat...) stored as an intent URI. */
    data class OpenShortcut(val intentUri: String, val name: String) : SnapAction
    data class OpenLink(val url: String) : SnapAction {
        companion object {
            private val link = Regex("""^[a-zA-Z][a-zA-Z0-9+.-]*:(//)?[^/\s].*""")

            /** A scheme and something after it, so the `https://` placeholder alone doesn't count. */
            fun isLink(text: String): Boolean = link.matches(text.trim())
        }
    }
    data class CallContact(val number: String, val name: String) : SnapAction
    /** A countdown in the phone's clock app. */
    data class Timer(val seconds: Int) : SnapAction {
        init {
            require(seconds in TIMER_SECONDS)
        }
    }
    /** A task in the Tasker app, by its exact name there. */
    data class TaskerTask(val task: String) : SnapAction {
        init {
            require(task.isNotBlank() && task.length <= MAX_TASKER_NAME_LENGTH && task.none(Char::isISOControl))
        }

        companion object {
            /** Null if a task can't have this name. */
            fun named(name: String?): TaskerTask? = name?.let { runCatching { TaskerTask(it) }.getOrNull() }
        }
    }
    /**
     * A broadcast without extras, for an app that listens for [intentAction]. Without [app], any app can receive it, but
     * Android usually delivers it only to apps that are already running.
     */
    data class SendBroadcast(val intentAction: String, val app: App? = null) : SnapAction {
        init {
            require(isBroadcastText(intentAction))
        }

        /** Never SnapKey Map itself, because Android would let it reach even its own receivers that aren't exported. */
        data class App(val packageName: String, val name: String) {
            init {
                require(isPackageName(packageName) && !isOwnPackage(packageName) && isBroadcastText(name))
            }

            companion object {
                /** [label] is the app's own name, which can contain invisible characters. Null if it can't be chosen. */
                fun of(packageName: String, label: String): App? {
                    val name = label.replace(HIDDEN_CHARACTERS, "").trim().take(MAX_BROADCAST_TEXT_LENGTH)
                        .dropLastWhile(Char::isHighSurrogate).trimEnd().ifEmpty { packageName }
                    return runCatching { App(packageName, name) }.getOrNull()
                }
            }
        }

        companion object {
            /** Null if [text] can't be a broadcast's action. */
            fun typed(text: String, app: App?): SendBroadcast? = runCatching { SendBroadcast(text.trim(), app) }.getOrNull()
        }
    }
    data class Device(val action: DeviceAction) : SnapAction
    /** The flashlight at a brightness the user chose. [DeviceAction.FLASHLIGHT] uses the phone's default instead. */
    data class Flashlight(val percent: Int) : SnapAction {
        init {
            require(percent in BRIGHTNESS_PERCENT)
        }
    }
    data class Ringer(val modes: List<RingerMode>) : SnapAction {
        init {
            require(modes.size in 2..3 && modes.distinct().size == modes.size)
        }

        fun nextMode(current: RingerMode?, allowSilent: Boolean = true): RingerMode {
            val index = (modes.indexOf(current) + 1) % modes.size
            val next = modes[index]
            return if (next == RingerMode.SILENT && !allowSilent) modes[(index + 1) % modes.size] else next
        }

        internal fun modeSequence(texts: Texts, @StringRes then: Int): String =
            modes.map { texts.get(it.label) }.reduce { sequence, mode -> texts.get(then, sequence, mode) }
    }

    fun label(texts: Texts): String = when (this) {
        NoAction -> texts.get(R.string.action_do_nothing)
        is OpenApp -> texts.get(if (leaveWhenInFront) R.string.action_open_or_leave else R.string.action_open, appName)
        is OpenShortcut -> name
        is OpenLink -> texts.get(R.string.action_open, url)
        is CallContact -> texts.get(R.string.action_call, name)
        is Timer -> texts.get(R.string.action_timer, durationText(texts, seconds))
        is TaskerTask -> texts.get(R.string.action_tasker, task)
        is SendBroadcast ->
            if (app == null) texts.get(R.string.action_broadcast, intentAction)
            else texts.get(R.string.action_broadcast_to, app.name, intentAction)
        is Device -> texts.get(action.label)
        is Flashlight -> texts.get(R.string.action_flashlight_at, percent)
        is Ringer -> modeSequence(texts, R.string.ringer_then)
    }

    /** [label] for TalkBack, which reads "→" aloud as "right arrow". */
    fun spokenLabel(texts: Texts): String =
        if (this is Ringer) modeSequence(texts, R.string.ringer_then_spoken) else label(texts)

    fun toJson(): String {
        val json = JSONObject()
        when (this) {
            NoAction -> json.put("type", "none")
            is OpenApp -> {
                json.put("type", "app").put("package", packageName).put("name", appName)
                if (leaveWhenInFront) json.put("leaveWhenInFront", true)
            }
            is OpenShortcut -> json.put("type", "shortcut").put("uri", intentUri).put("name", name)
            is OpenLink -> json.put("type", "link").put("url", url)
            is CallContact -> json.put("type", "contact").put("number", number).put("name", name)
            is Timer -> json.put("type", "timer").put("seconds", seconds)
            is TaskerTask -> json.put("type", "tasker").put("task", task)
            is SendBroadcast -> {
                json.put("type", "broadcast").put("action", intentAction)
                if (app != null) json.put("package", app.packageName).put("name", app.name)
            }
            is Device -> json.put("type", "device").put("action", action.name)
            is Flashlight -> json.put("type", "flashlight").put("percent", percent)
            is Ringer -> json.put("type", "ringer").put("modes", JSONArray(modes.map { it.name }))
        }
        return json.toString()
    }

    companion object {
        fun fromJson(text: String?): SnapAction? {
            if (text == null) return null
            return runCatching {
                val json = JSONObject(text)
                when (json.getString("type")) {
                    "none" -> NoAction
                    "app" -> OpenApp(
                        json.getString("package"),
                        json.getString("name"),
                        json.has("leaveWhenInFront") && json.get("leaveWhenInFront") as Boolean,
                    )
                    "shortcut" -> OpenShortcut(json.getString("uri"), json.getString("name"))
                    "link" -> OpenLink(json.getString("url"))
                    "contact" -> CallContact(json.getString("number"), json.getString("name"))
                    "timer" -> Timer(json.get("seconds") as Int)
                    "tasker" -> TaskerTask(json.get("task") as String)
                    "broadcast" -> SendBroadcast(
                        json.get("action") as String,
                        if (json.has("package")) SendBroadcast.App(json.get("package") as String, json.get("name") as String)
                        else null,
                    )
                    "device" -> when (val name = json.getString("action")) {
                        "RINGER_CYCLE" -> Ringer(RingerMode.entries.toList())
                        // Android 13+ ignores the split screen global action, so the action was removed.
                        "SPLIT_SCREEN" -> NoAction
                        else -> Device(DeviceAction.valueOf(name))
                    }
                    "flashlight" -> Flashlight(json.get("percent") as Int)
                    "ringer" -> {
                        val modes = json.getJSONArray("modes")
                        Ringer(List(modes.length()) { RingerMode.valueOf(modes.getString(it)) })
                    }
                    else -> null
                }
            }.getOrNull()
        }
    }
}
