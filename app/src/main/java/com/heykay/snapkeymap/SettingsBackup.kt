package com.heykay.snapkeymap

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import org.json.JSONTokener
import java.net.URLDecoder

const val BACKUP_FORMAT = 2

data class SettingsBackup(
    val profiles: List<Profile>,
    val activeProfileId: String,
    val schedule: ProfileSchedule?,
    val lockScreenActions: Map<Gesture, SnapAction>,
    val screenOffActions: Map<Gesture, SnapAction>,
    val appRules: Map<String, AppRule>,
    val ringerPresets: List<List<RingerMode>>,
    val gestureVibrations: Map<Gesture, VibrationChoice>,
    val ringerVibrations: Map<RingerMode, VibrationChoice>,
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
        profiles = profiles,
        activeProfileId = activeProfileId,
        schedule = schedule,
        lockScreenActions = lockScreenActions,
        screenOffActions = screenOffActions,
        appRules = appRules,
        ringerPresets = ringerPresets,
        gestureVibrations = gestureVibrations,
        ringerVibrations = ringerVibrations,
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

/** The backup with each flashlight brightness changed to one this phone has. */
internal fun SettingsBackup.withBrightnessFor(levels: TorchLevels?): SettingsBackup {
    val config = applyTo(Config()).withBrightnessFor(levels)
    return copy(
        profiles = config.profiles,
        lockScreenActions = config.lockScreenActions,
        screenOffActions = config.screenOffActions,
        appRules = config.appRules,
    )
}

sealed interface BackupResult {
    data class Ok(val backup: SettingsBackup) : BackupResult
    data class Error(val message: String) : BackupResult
}

fun backupToJson(config: Config): String = JSONObject().apply {
    put("format", BACKUP_FORMAT)
    put("profiles", profilesToJson(config.profiles))
    put("activeProfile", config.activeProfileId)
    put("schedule", config.schedule?.let(::scheduleToJson) ?: JSONObject.NULL)
    put("lockScreenActions", actionsToJson(config.lockScreenActions))
    put("screenOffActions", actionsToJson(config.screenOffActions))
    put("appRules", appRulesToJson(config.appRules))
    put("ringerPresets", JSONArray(ringerPresetsToJson(config.ringerPresets)))
    put("gestureVibrations", JSONObject().apply {
        Gesture.entries.forEach { put(it.name, JSONObject(config.vibration(it).toJson())) }
    })
    put("ringerVibrations", JSONObject().apply {
        RingerMode.entries.forEach { put(it.name, JSONObject(config.vibration(it).toJson())) }
    })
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
    require(version >= 1) { "This backup format is not supported." }

    val actionSettings = if (version == 1L) json.format1ActionSettings() else json.format2ActionSettings()
    val presetsJson = json.getJSONArray("ringerPresets")
    val presets = List(presetsJson.length()) { backupRingerModes(presetsJson.getJSONArray(it)) }
    val key = json.getJSONObject("key")
    val keyEvent = key.backupNullableObject("keyEvent")?.let {
        LearnedKey(it.backupInt("keyCode"), it.backupInt("scanCode"))
    }
    require(keyEvent == null || keyEvent.keyCode >= 0) { "The learned key in the backup is not a valid key." }
    val signature = key.backupNullableObject("logSignature")?.let {
        KeySignature(
            it.backupString("tag").also(::checkKeyText),
            it.backupString("message").also(::checkKeyText),
            it.backupNullableString("uid")?.also(::checkKeyText)?.let(::normalizeLogUid),
        )
    }
    BackupResult.Ok(SettingsBackup(
        profiles = actionSettings.profiles,
        activeProfileId = actionSettings.activeProfileId,
        schedule = actionSettings.schedule,
        lockScreenActions = actionSettings.lockScreenActions,
        screenOffActions = actionSettings.screenOffActions,
        appRules = actionSettings.appRules,
        ringerPresets = loadRingerPresets(ringerPresetsToJson(presets), actionSettings.allActions()),
        gestureVibrations = DEFAULT_GESTURE_VIBRATIONS + json.backupVibrations<Gesture>("gestureVibrations", "gesture"),
        ringerVibrations = DEFAULT_RINGER_VIBRATIONS + json.backupVibrations<RingerMode>("ringerVibrations", "ringer mode"),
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
        inputKey = key.backupNullableString("inputKey")?.also(::checkKeyText)?.let(::InputKey),
        logSignature = signature,
        logKeyCode = key.backupNullableString("logKeyCode")?.also(::checkKeyText),
        holdRepeats = key.backupBoolean("holdRepeats"),
        releaseGapMs = key.backupLong("releaseGapMs").coerceIn(RELEASE_GAP_RANGE_MS),
    ))
} catch (_: JSONException) {
    BackupResult.Error("This file isn't a valid SnapKey Map backup. A required field is missing or malformed.")
} catch (error: IllegalArgumentException) {
    BackupResult.Error(error.message ?: "This file isn't a valid SnapKey Map backup.")
}

/**
 * Every Action the backup assigns with what it opens, so the user can check a backup before restoring it. The active
 * Profile comes first, with the Gestures that do nothing. App rules also list Do nothing and the paused apps. Elsewhere
 * only Gestures that do something are listed.
 */
fun SettingsBackup.actionSummary(texts: Texts): List<Pair<String, String>> {
    val config = applyTo(Config())
    fun rows(actions: Map<Gesture, SnapAction>, place: String, withNothing: Boolean = false) = Gesture.entries.mapNotNull { gesture ->
        actions[gesture]?.takeIf { withNothing || it != SnapAction.NoAction }?.let { "${texts.get(gesture.title)}$place" to it.withTarget(texts) }
    }
    return Gesture.entries.map { texts.get(it.title) to config.action(it).withTarget(texts) } +
        rows(config.lockScreenActions, ON_LOCK_SCREEN) +
        rows(config.screenOffActions, WITH_SCREEN_OFF) +
        config.appRules.flatMap { (packageName, rule) ->
            if (rule is AppRule.Use) rows(rule.actions, inApp(packageName), withNothing = true) else emptyList()
        } +
        listOf(texts.get(R.string.restore_paused_in) to config.pausedApps.sorted().joinToString("\n"))
            .filter { config.pausedApps.isNotEmpty() } +
        config.profiles.filter { it.id != config.activeProfileId }.flatMap { rows(it.actions, inProfile(it.name)) }
}

/** Which Profile is active and when another takes over. Empty for a backup with one Profile. */
fun SettingsBackup.profileSummary(texts: Texts, time: (Int) -> String): List<Pair<String, String>> {
    val config = applyTo(Config()).withValidProfiles()
    if (config.profiles.size == 1) return emptyList()
    return listOf(
        texts.get(R.string.active_profile) to config.activeProfile.name,
        texts.get(R.string.profile_schedule) to config.scheduleSummary(texts, time),
    )
}

private fun SnapAction.withTarget(texts: Texts): String = when (this) {
    is SnapAction.OpenApp -> "${label(texts)} ($packageName)"
    is SnapAction.OpenShortcut -> "$name (${shortcutTarget(intentUri) ?: intentUri})"
    is SnapAction.CallContact -> "${label(texts)} ($number)"
    is SnapAction.SendBroadcast -> label(texts) + app?.let { " (${it.packageName})" }.orEmpty()
    else -> label(texts)
}

private const val ON_LOCK_SCREEN = " on the lock screen"
private const val WITH_SCREEN_OFF = " with the screen off"
private fun inApp(packageName: String) = " in $packageName"
private fun inProfile(name: String) = " in the $name Profile"

/** Format 1, which version 1.3 wrote. */
private fun JSONObject.format1ActionSettings(): Config = version13ActionSettings(
    actions = getJSONObject("actions").backupActions(place = "", VERSION_1_3_GESTURES),
    unlockedOnly = getJSONArray("unlockedOnly").backupStrings()
        .map { backupGesture(it, VERSION_1_3_GESTURES) }.toSet(),
    pausedApps = getJSONArray("pausedApps").backupStrings().onEach(::checkPackageName).toSet()
        .also { checkAppRuleCount(it.size) },
)

/** Reads the Actions and where they apply. Every other setting keeps its default. */
private fun JSONObject.format2ActionSettings(): Config {
    val profilesJson = getJSONArray("profiles")
    require(profilesJson.length() in 1..MAX_PROFILES) { "The backup must have between 1 and $MAX_PROFILES Profiles." }
    val profiles = List(profilesJson.length()) { index ->
        val profile = profilesJson.getJSONObject(index)
        val name = profile.backupString("name")
        require(name == cleanProfileName(name)) { "A Profile has a missing, too long or invalid name." }
        Profile(profile.backupString("id"), name, profile.getJSONObject("actions").backupActions(inProfile(name)))
    }
    fun checkProfile(id: String) = require(profiles.any { it.id == id }) { "The backup uses a Profile it doesn't contain." }
    require(profiles.distinctBy { it.id }.size == profiles.size) { "Two Profiles in the backup have the same id." }
    val rulesJson = getJSONObject("appRules")
    checkAppRuleCount(rulesJson.length())
    return Config(
        profiles = profiles,
        activeProfileId = backupString("activeProfile").also(::checkProfile),
        schedule = backupNullableObject("schedule")?.let {
            ProfileSchedule(
                it.backupString("profile"), it.backupInt("startMinute"), it.backupInt("endMinute"), it.backupBoolean("enabled"),
            )
        }?.also { checkProfile(it.profileId) },
        lockScreenActions = getJSONObject("lockScreenActions").backupActions(ON_LOCK_SCREEN),
        screenOffActions = getJSONObject("screenOffActions").backupActions(WITH_SCREEN_OFF),
        appRules = rulesJson.keys().asSequence().associateWith { packageName ->
            checkPackageName(packageName)
            val rule = rulesJson.getJSONObject(packageName)
            when (rule.backupString("type")) {
                "pause" -> AppRule.Pause
                "use" -> AppRule.Use(rule.getJSONObject("actions").backupActions(inApp(packageName)))
                else -> throw IllegalArgumentException("Unknown App rule for $packageName.")
            }
        },
    )
}

private fun checkPackageName(name: String) =
    require(isPackageName(name)) { "The backup contains an invalid app package name." }

private fun checkAppRuleCount(count: Int) =
    require(count <= MAX_APP_RULES) { "The backup has App rules for more than $MAX_APP_RULES apps." }

private fun backupGesture(name: String, allowed: List<Gesture>): Gesture =
    backupEnum<Gesture>(name, "gesture").also { require(it in allowed) { "Unknown gesture: $name." } }

/** Every Action in a backup is read here. [place] ends an error message, such as " on the lock screen". */
private fun JSONObject.backupActions(place: String, allowed: List<Gesture> = Gesture.entries): Map<Gesture, SnapAction> =
    keys().asSequence().associate { name ->
        val gesture = backupGesture(name, allowed)
        val text = getJSONObject(name).toString()
        require(text.length <= MAX_ACTION_LENGTH) { "The ${gesture.englishName} action$place is too long." }
        val action = requireNotNull(SnapAction.fromJson(text)) { "Invalid action for ${gesture.englishName}$place." }
        require(action !is SnapAction.OpenApp || isPackageName(action.packageName)) {
            "The ${gesture.englishName} action$place opens an app with an invalid package name."
        }
        require(action !is SnapAction.OpenShortcut || !opensOwnPackage(action.intentUri)) {
            "The ${gesture.englishName} action$place is a shortcut into SnapKey Map itself, which a backup can't assign."
        }
        val unsafeLink = (action as? SnapAction.OpenLink)?.url?.takeIf(::isUnsafeLink)
        require(unsafeLink == null) {
            "The ${gesture.englishName} action$place opens an unsafe type of link (Open ${unsafeLink?.take(55)}), which a backup can't assign."
        }
        gesture to action
    }

/** Far longer than any real shortcut. */
private const val MAX_ACTION_LENGTH = 32_000

/** Longer than a line Android's log can hold. */
private const val MAX_KEY_TEXT_LENGTH = 5_000

private fun checkKeyText(text: String) =
    require(text.length <= MAX_KEY_TEXT_LENGTH) { "The learned key in the backup is too long." }

private const val OWN_PACKAGE = "com.heykay.snapkeymap"

/** SnapKey Map, or a build of it with another application ID. */
internal fun isOwnPackage(packageName: String): Boolean =
    packageName == OWN_PACKAGE || packageName.startsWith("$OWN_PACKAGE.")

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

/**
 * A shortcut into SnapKey Map could reach its own screens with a label that hides it. It could also turn SnapKey Map
 * off, and then no press can turn it on again. So neither the picker nor a backup can assign one. The class name
 * gives it away in a build with another application ID.
 */
internal fun opensOwnPackage(intentUri: String): Boolean = intentFields(intentUri).any { (key, value) ->
    (key == "component" || key == "package") && value.substringBefore('/') == OWN_PACKAGE ||
        key == "component" && value.substringAfter('/').startsWith("$OWN_PACKAGE.")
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
