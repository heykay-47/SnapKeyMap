package com.heykay.snapkeymap

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import org.json.JSONTokener
import java.net.URLDecoder

const val BACKUP_FORMAT = 1

data class SettingsBackup(
    val actions: Map<Gesture, SnapAction>,
    val ringerPresets: List<List<RingerMode>>,
    val gestureVibrations: Map<Gesture, VibrationChoice>,
    val ringerVibrations: Map<RingerMode, VibrationChoice>,
    val unlockedOnly: Set<Gesture>,
    val pausedApps: Set<String>,
    val doublePressWindowMs: Long,
    val holdMs: Long,
    val theme: ThemeMode,
    val themeColors: ThemeColors,
    val pureBlack: Boolean,
    val showConfirmations: Boolean,
    val keyEvent: LearnedKey?,
    val inputKey: InputKey?,
    val logSignature: KeySignature?,
    val logKeyCode: String?,
    val holdRepeats: Boolean,
    val releaseGapMs: Long,
) {
    fun applyTo(current: Config): Config = current.copy(
        actions = actions,
        ringerPresets = ringerPresets,
        gestureVibrations = gestureVibrations,
        ringerVibrations = ringerVibrations,
        unlockedOnly = unlockedOnly,
        pausedApps = pausedApps,
        doublePressWindowMs = doublePressWindowMs,
        holdMs = holdMs,
        theme = theme,
        themeColors = themeColors,
        pureBlack = pureBlack,
        showConfirmations = showConfirmations,
        keyEvent = keyEvent,
        inputKey = inputKey,
        logSignature = logSignature,
        logKeyCode = logKeyCode,
        holdRepeats = holdRepeats,
        releaseGapMs = releaseGapMs,
    )
}

sealed interface BackupResult {
    data class Ok(val backup: SettingsBackup) : BackupResult
    data class Error(val message: String) : BackupResult
}

fun backupToJson(config: Config): String = JSONObject().apply {
    put("format", BACKUP_FORMAT)
    put("actions", JSONObject().apply {
        config.actions.forEach { (gesture, action) -> put(gesture.name, JSONObject(action.toJson())) }
    })
    put("ringerPresets", JSONArray(ringerPresetsToJson(config.ringerPresets)))
    put("gestureVibrations", JSONObject().apply {
        Gesture.entries.forEach { put(it.name, JSONObject(config.vibration(it).toJson())) }
    })
    put("ringerVibrations", JSONObject().apply {
        RingerMode.entries.forEach { put(it.name, JSONObject(config.vibration(it).toJson())) }
    })
    put("unlockedOnly", JSONArray(config.unlockedOnly.map { it.name }))
    put("pausedApps", JSONArray(config.pausedApps.toList()))
    put("doublePressWindowMs", config.doublePressWindowMs)
    put("holdMs", config.holdMs)
    put("theme", config.theme.name)
    put("themeColors", config.themeColors.name)
    put("pureBlack", config.pureBlack)
    put("showConfirmations", config.showConfirmations)
    put("key", JSONObject().apply {
        put("keyEvent", config.keyEvent?.let {
            JSONObject().put("keyCode", it.keyCode).put("scanCode", it.scanCode)
        } ?: JSONObject.NULL)
        put("inputKey", config.inputKey?.code ?: JSONObject.NULL)
        put("logSignature", config.logSignature?.let {
            JSONObject().put("tag", it.tag).put("message", it.message)
                .put("uid", it.uid?.let(::normalizeLogUid) ?: JSONObject.NULL)
        } ?: JSONObject.NULL)
        put("logKeyCode", config.logKeyCode ?: JSONObject.NULL)
        put("holdRepeats", config.holdRepeats)
        put("releaseGapMs", config.releaseGapMs)
    })
}.toString(2)

fun parseBackup(text: String): BackupResult = try {
    val tokener = JSONTokener(text)
    val json = JSONObject(tokener)
    require(tokener.nextClean() == '\u0000') { "The backup has unexpected text after the JSON." }
    val format = json.opt("format")
    require(format is Int || format is Long) { "The backup must have an integer format version." }
    val version = (format as Number).toLong()
    require(version <= BACKUP_FORMAT) { "This backup is from a newer SnapKey Map. Update the app first." }
    require(version == BACKUP_FORMAT.toLong()) { "This backup format is not supported." }

    val actionJson = json.getJSONObject("actions")
    val actions = actionJson.keys().asSequence().associate { name ->
        val gesture = backupEnum<Gesture>(name, "gesture")
        val action = requireNotNull(SnapAction.fromJson(actionJson.getJSONObject(name).toString())) { "Invalid action for $name." }
        require(action !is SnapAction.OpenShortcut || !opensOwnPackage(action.intentUri)) {
            "The ${gesture.title} action is a shortcut into SnapKey Map itself, which a backup can't assign."
        }
        require(action !is SnapAction.OpenLink || !isUnsafeLink(action.url)) {
            "The ${gesture.title} action opens an unsafe type of link (${action.label.take(60)}), which a backup can't assign."
        }
        gesture to action
    }
    val presetsJson = json.getJSONArray("ringerPresets")
    val presets = List(presetsJson.length()) { backupRingerModes(presetsJson.getJSONArray(it)) }
    val key = json.getJSONObject("key")
    val keyEvent = key.backupNullableObject("keyEvent")?.let {
        LearnedKey(it.backupInt("keyCode"), it.backupInt("scanCode"))
    }
    val signature = key.backupNullableObject("logSignature")?.let {
        KeySignature(
            it.backupString("tag"),
            it.backupString("message"),
            it.backupNullableString("uid")?.let(::normalizeLogUid),
        )
    }
    BackupResult.Ok(SettingsBackup(
        actions = actions,
        ringerPresets = loadRingerPresets(ringerPresetsToJson(presets), actions.values),
        gestureVibrations = DEFAULT_GESTURE_VIBRATIONS + json.backupVibrations<Gesture>("gestureVibrations", "gesture"),
        ringerVibrations = DEFAULT_RINGER_VIBRATIONS + json.backupVibrations<RingerMode>("ringerVibrations", "ringer mode"),
        unlockedOnly = json.getJSONArray("unlockedOnly").backupStrings().map { backupEnum<Gesture>(it, "gesture") }.toSet(),
        pausedApps = json.getJSONArray("pausedApps").backupStrings().toSet(),
        doublePressWindowMs = json.backupLong("doublePressWindowMs"),
        holdMs = json.backupLong("holdMs"),
        theme = backupEnum<ThemeMode>(json.backupString("theme"), "theme"),
        // Older backups have no theme colours, and an unknown preset falls back to Wallpaper. Other types are rejected.
        themeColors = if (json.has("themeColors")) {
            val name = json.backupString("themeColors")
            ThemeColors.entries.firstOrNull { it.name == name } ?: ThemeColors.WALLPAPER
        } else ThemeColors.WALLPAPER,
        pureBlack = if (json.has("pureBlack")) json.backupBoolean("pureBlack") else false,
        showConfirmations = json.backupBoolean("showConfirmations"),
        keyEvent = keyEvent,
        inputKey = key.backupNullableString("inputKey")?.let(::InputKey),
        logSignature = signature,
        logKeyCode = key.backupNullableString("logKeyCode"),
        holdRepeats = key.backupBoolean("holdRepeats"),
        releaseGapMs = key.backupLong("releaseGapMs").coerceIn(RELEASE_GAP_RANGE_MS),
    ))
} catch (_: JSONException) {
    BackupResult.Error("This file isn't a valid SnapKey Map backup. A required field is missing or malformed.")
} catch (error: IllegalArgumentException) {
    BackupResult.Error(error.message ?: "This file isn't a valid SnapKey Map backup.")
}

/** Each Gesture's restored Action with what it opens, so the user can check a backup before restoring it. */
fun SettingsBackup.actionSummary(): List<Pair<Gesture, String>> = Gesture.entries.map { gesture ->
    gesture to when (val action = actions[gesture] ?: SnapAction.NoAction) {
        is SnapAction.OpenApp -> "${action.label} (${action.packageName})"
        is SnapAction.OpenShortcut -> "${action.name} (${shortcutTarget(action.intentUri) ?: action.intentUri})"
        is SnapAction.CallContact -> "${action.label} (${action.number})"
        else -> action.label
    }
}

private const val OWN_PACKAGE = "com.heykay.snapkeymap"

/** The `key=value` fields of an `intent:` URI's `#Intent;...;end` part, decoded. */
private fun intentFields(intentUri: String): List<Pair<String, String>> =
    intentUri.substringAfter("#Intent;", "").split(';').mapNotNull { field ->
        field.split('=', limit = 2).takeIf { it.size == 2 }?.let { (key, value) ->
            key to (runCatching { URLDecoder.decode(value.replace("+", "%2B"), "UTF-8") }.getOrNull() ?: value)
        }
    }

/** The component, or else the package, a shortcut's intent names. */
private fun shortcutTarget(intentUri: String): String? {
    val fields = intentFields(intentUri)
    fun field(key: String) = fields.firstOrNull { it.first == key }?.second?.takeIf { it.isNotBlank() }
    return field("component") ?: field("package")
}

/** A shortcut into SnapKey Map could reach its own screens with a label that hides it, so a backup can't assign one. */
private fun opensOwnPackage(intentUri: String): Boolean = intentFields(intentUri).any { (key, value) ->
    (key == "component" || key == "package") && value.substringBefore('/') == OWN_PACKAGE
}

/** Schemes that run a script, open a local file or carry another intent, instead of opening a page or an app. */
private val UNSAFE_LINK_SCHEMES = setOf("javascript", "data", "file", "intent", "android-app")

private fun isUnsafeLink(url: String): Boolean = url.substringBefore(':').trim().lowercase() in UNSAFE_LINK_SCHEMES

private inline fun <reified T : Enum<T>> backupEnum(name: String, field: String): T =
    enumValues<T>().firstOrNull { it.name == name }
        ?: throw IllegalArgumentException("Unknown $field: $name.")

/** Older backups have no vibrations, and an unknown vibration keeps its default. Other types are rejected. */
private inline fun <reified T : Enum<T>> JSONObject.backupVibrations(name: String, field: String): Map<T, VibrationChoice> {
    if (!has(name)) return emptyMap()
    val vibrations = getJSONObject(name)
    return vibrations.keys().asSequence().mapNotNull { key ->
        val target = backupEnum<T>(key, field)
        val vibration = vibrations.getJSONObject(key)
        vibration.backupString("type")
        VibrationChoice.fromJson(vibration.toString())?.let { target to it }
    }.toMap()
}

private fun backupRingerModes(array: JSONArray): List<RingerMode> {
    val modes = array.backupStrings().map { backupEnum<RingerMode>(it, "ringer mode") }
    return requireNotNull(runCatching { SnapAction.Ringer(modes) }.getOrNull()) {
        "A ringer preset must contain two or three different ringer modes."
    }.modes
}

private fun JSONArray.backupStrings(): List<String> = List(length()) {
    requireNotNull(get(it) as? String) { "The backup contains a list entry that is not text." }
}

private fun JSONObject.backupString(name: String): String =
    requireNotNull(get(name) as? String) { "The backup field $name must be text." }

private fun JSONObject.backupNullableString(name: String): String? =
    if (get(name) == JSONObject.NULL) null else backupString(name)

private fun JSONObject.backupNullableObject(name: String): JSONObject? =
    if (get(name) == JSONObject.NULL) null else getJSONObject(name)

private fun JSONObject.backupBoolean(name: String): Boolean =
    requireNotNull(get(name) as? Boolean) { "The backup field $name must be true or false." }

private fun JSONObject.backupLong(name: String): Long {
    val value = get(name)
    require(value is Int || value is Long) { "The backup field $name must be an integer." }
    return (value as Number).toLong()
}

private fun JSONObject.backupInt(name: String): Int {
    val value = backupLong(name)
    require(value in Int.MIN_VALUE.toLong()..Int.MAX_VALUE.toLong()) { "The backup field $name is out of range." }
    return value.toInt()
}
