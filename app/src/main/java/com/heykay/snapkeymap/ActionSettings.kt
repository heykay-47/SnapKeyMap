package com.heykay.snapkeymap

import org.json.JSONArray
import org.json.JSONObject

internal const val DEFAULT_PROFILE_ID = "default"
internal const val DEFAULT_PROFILE_NAME = "Default"
internal const val MAX_PROFILES = 20
internal const val MAX_PROFILE_NAME_LENGTH = 40
internal const val MAX_APP_RULES = 1000
private const val MAX_PROFILE_ID_LENGTH = 64
private const val MAX_PACKAGE_NAME_LENGTH = 255
private val MINUTES_OF_DAY = 0 until 24 * 60

/** The Gestures version 1.3 had. Its saved settings and format-1 backups contain no others. */
internal val VERSION_1_3_GESTURES = Gesture.entries - Gesture.TRIPLE

/** A named set of Actions. A Gesture without an entry does nothing, and [withValidProfiles] keeps a schedule to that. */
data class Profile(val id: String, val name: String, val actions: Map<Gesture, SnapAction>) {
    init {
        require(id.isNotBlank() && id.length <= MAX_PROFILE_ID_LENGTH) { "A Profile has a missing or too long id." }
    }
}

/**
 * The time of day when a Profile is used instead of the active one. [endMinute] is the first minute it no longer
 * applies. It can come before [startMinute], to cross midnight. Equal minutes mean the whole day. While it isn't
 * [enabled], it only remembers what the user chose.
 */
data class ProfileSchedule(
    val profileId: String, val startMinute: Int, val endMinute: Int, val enabled: Boolean = true,
) {
    init {
        require(startMinute in MINUTES_OF_DAY && endMinute in MINUTES_OF_DAY) {
            "A Profile schedule has a time outside the day."
        }
    }

    fun includes(minuteOfDay: Int): Boolean =
        if (startMinute < endMinute) minuteOfDay in startMinute until endMinute
        else minuteOfDay >= startMinute || minuteOfDay < endMinute
}

sealed interface AppRule {
    /** SnapKey Map does nothing in the app, and the app receives the key. */
    data object Pause : AppRule

    /** A Gesture without an entry keeps the Action it has in other apps. Without any entry it isn't a rule. */
    data class Use(val actions: Map<Gesture, SnapAction>) : AppRule
}

/** Control characters could fake extra lines in the Restore dialog, so names never contain them. */
internal fun withoutControls(name: String): String = name.filterNot(Char::isISOControl).trim()

internal fun cleanProfileName(name: String): String =
    withoutControls(name).take(MAX_PROFILE_NAME_LENGTH)
        .dropLastWhile(Char::isHighSurrogate).trimEnd().ifEmpty { "Profile" }

private val PACKAGE_NAME = Regex("[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z][A-Za-z0-9_]*)+")

internal fun isPackageName(name: String): Boolean =
    name.length <= MAX_PACKAGE_NAME_LENGTH && PACKAGE_NAME.matches(name)

/** Version 1.3 settings in the current model. Only when unlocked is a Lock-screen action that does nothing. */
internal fun version13ActionSettings(
    actions: Map<Gesture, SnapAction>,
    unlockedOnly: Set<Gesture>,
    pausedApps: Set<String>,
) = Config(
    profiles = listOf(Profile(DEFAULT_PROFILE_ID, DEFAULT_PROFILE_NAME, actions)),
    lockScreenActions = unlockedOnly.associateWith { SnapAction.NoAction },
    appRules = pausedApps.associateWith { AppRule.Pause },
)

/**
 * Makes sure there is a Profile, the active one exists, a schedule points at one of several, and a backup would accept
 * them all. Drops App rules that change nothing.
 *
 * [resolve] skips a Gesture without an entry, so a scheduled Profile would run the active one's Action for it. The app
 * shows such a Gesture as Do nothing, so here the scheduled Profile gets that as an entry.
 */
internal fun Config.withValidProfiles(): Config {
    val kept = profiles.distinctBy { it.id }.take(MAX_PROFILES)
        .map { it.copy(name = cleanProfileName(it.name)) }
        .ifEmpty { Config().profiles }
    fun exists(id: String) = kept.any { it.id == id }
    val keptSchedule = schedule?.takeIf { exists(it.profileId) && kept.size > 1 }
    val nothing = Gesture.entries.associateWith { SnapAction.NoAction }
    return copy(
        profiles = kept.map { if (it.id == keptSchedule?.profileId) it.copy(actions = nothing + it.actions) else it },
        activeProfileId = activeProfileId.takeIf(::exists) ?: kept.first().id,
        schedule = keptSchedule,
        appRules = appRules.entries.filter { it.value != AppRule.Use(emptyMap()) }
            .take(MAX_APP_RULES).associate { it.key to it.value },
    )
}

internal fun Config.scheduledProfile(minuteOfDay: Int): Profile? =
    schedule?.takeIf { it.enabled && it.includes(minuteOfDay) }?.let { on -> profiles.firstOrNull { it.id == on.profileId } }

/** Sets the Actions of the active Profile, or of the one with [profileId]. */
internal fun Config.withActions(actions: Map<Gesture, SnapAction>, profileId: String = activeProfileId): Config =
    copy(profiles = profiles.map { if (it.id == profileId) it.copy(actions = actions) else it })

/** Where the user can set a Gesture's Action. [actionAt] reads a place and [withAction] writes to it. */
internal sealed interface ActionPlace {
    /** One Profile, by id. Its Actions run while it is in use, unless another place has one that applies. */
    data class InProfile(val id: String) : ActionPlace

    data object LockScreen : ActionPlace

    data object ScreenOff : ActionPlace

    /** The App rule of one app. */
    data class App(val packageName: String) : ActionPlace
}

private fun Config.profileActions(id: String): Map<Gesture, SnapAction> =
    profiles.firstOrNull { it.id == id }?.actions.orEmpty()

private fun Config.appActions(packageName: String): Map<Gesture, SnapAction> =
    (appRules[packageName] as? AppRule.Use)?.actions.orEmpty()

/** The Action set for [gesture] in [place], or null if that place leaves the Gesture to the others. */
internal fun Config.actionAt(gesture: Gesture, place: ActionPlace): SnapAction? = when (place) {
    is ActionPlace.InProfile -> profileActions(place.id)[gesture] ?: SnapAction.NoAction
    ActionPlace.LockScreen -> lockScreenActions[gesture]
    ActionPlace.ScreenOff -> screenOffActions[gesture]
    is ActionPlace.App -> appActions(place.packageName)[gesture]
}

/**
 * Sets [gesture]'s Action in [place] and nowhere else. Null clears it there, which in a Profile means Do nothing. An App
 * rule goes away with its last Action. An Action for a paused app ends the pause.
 */
internal fun Config.withAction(
    gesture: Gesture, action: SnapAction?, place: ActionPlace = ActionPlace.InProfile(activeProfileId),
): Config {
    fun Map<Gesture, SnapAction>.changed() = if (action == null) this - gesture else this + (gesture to action)
    return when (place) {
        is ActionPlace.InProfile -> withActions(profileActions(place.id).changed(), place.id)
        ActionPlace.LockScreen -> copy(lockScreenActions = lockScreenActions.changed())
        ActionPlace.ScreenOff -> copy(screenOffActions = screenOffActions.changed())
        is ActionPlace.App -> {
            val changed = appActions(place.packageName).changed()
            when {
                changed.isNotEmpty() -> copy(appRules = appRules + (place.packageName to AppRule.Use(changed)))
                appRules[place.packageName] == AppRule.Pause -> this
                else -> withoutAppRule(place.packageName)
            }
        }
    }
}

/** What [gesture] does on the lock screen, or null if that is the same as its normal Action. */
internal fun Config.differentLockScreenAction(gesture: Gesture): SnapAction? =
    actionAt(gesture, ActionPlace.LockScreen)?.takeIf { it != action(gesture) }

/**
 * What [gesture] does with the screen off, or null if that is the same as its normal Action and its Lock-screen action,
 * which it would otherwise run.
 */
internal fun Config.differentScreenOffAction(gesture: Gesture): SnapAction? = actionAt(gesture, ActionPlace.ScreenOff)
    ?.takeIf { it != action(gesture) || differentLockScreenAction(gesture) != null }

/** Every Action the user can set for [gesture], in any [ActionPlace], without repeats. Its Vibration applies to all of them. */
internal fun Config.actionsOf(gesture: Gesture): List<SnapAction> =
    (profiles.map { ActionPlace.InProfile(it.id) } + ActionPlace.LockScreen + ActionPlace.ScreenOff +
        appRules.keys.map(ActionPlace::App))
        .mapNotNull { actionAt(gesture, it) }.distinct() - SnapAction.NoAction

/** Pausing replaces the app's own Actions, so ask before calling this for an app that has some. */
internal fun Config.withPaused(packageName: String, paused: Boolean): Config = when {
    paused -> copy(appRules = appRules + (packageName to AppRule.Pause))
    appRules[packageName] == AppRule.Pause -> withoutAppRule(packageName)
    else -> this
}

internal fun Config.withoutAppRule(packageName: String): Config = copy(appRules = appRules - packageName)

/** Changes every Action in the settings. A new place for Actions belongs here and in [allActions]. */
internal fun Config.mapActions(change: (SnapAction) -> SnapAction): Config {
    fun Map<Gesture, SnapAction>.changed() = mapValues { change(it.value) }
    return copy(
        profiles = profiles.map { it.copy(actions = it.actions.changed()) },
        lockScreenActions = lockScreenActions.changed(),
        screenOffActions = screenOffActions.changed(),
        appRules = appRules.mapValues { (_, rule) ->
            when (rule) {
                AppRule.Pause -> rule
                is AppRule.Use -> AppRule.Use(rule.actions.changed())
            }
        },
    )
}

internal fun Config.allActions(): List<SnapAction> = profiles.flatMap { it.actions.values } +
    lockScreenActions.values + screenOffActions.values +
    appRules.values.filterIsInstance<AppRule.Use>().flatMap { it.actions.values }

internal fun Config.usedRingerPresets(): Set<List<RingerMode>> =
    allActions().filterIsInstance<SnapAction.Ringer>().map { it.modes }.toSet()

internal fun actionsToJson(actions: Map<Gesture, SnapAction>): JSONObject = JSONObject().apply {
    actions.forEach { (gesture, action) -> put(gesture.name, JSONObject(action.toJson())) }
}

internal fun profilesToJson(profiles: List<Profile>): JSONArray = JSONArray().apply {
    profiles.forEach {
        put(JSONObject().put("id", it.id).put("name", it.name).put("actions", actionsToJson(it.actions)))
    }
}

internal fun scheduleToJson(schedule: ProfileSchedule): JSONObject = JSONObject()
    .put("profile", schedule.profileId)
    .put("startMinute", schedule.startMinute)
    .put("endMinute", schedule.endMinute)
    .put("enabled", schedule.enabled)

internal fun appRulesToJson(rules: Map<String, AppRule>): JSONObject = JSONObject().apply {
    rules.forEach { (packageName, rule) ->
        put(packageName, when (rule) {
            AppRule.Pause -> JSONObject().put("type", "pause")
            is AppRule.Use -> JSONObject().put("type", "use").put("actions", actionsToJson(rule.actions))
        })
    }
}

// The load functions read this phone's own saved settings, so they keep what they can. A backup is checked strictly.

private fun jsonObject(text: String?): JSONObject = runCatching { JSONObject(text ?: "{}") }.getOrNull() ?: JSONObject()

/** An unreadable Action loads as Do nothing, so an override never falls through to an Action it was hiding. */
internal fun loadActions(json: JSONObject?): Map<Gesture, SnapAction> =
    if (json == null) emptyMap() else Gesture.entries.filter { json.has(it.name) }.associateWith {
        SnapAction.fromJson(json.optJSONObject(it.name)?.toString()) ?: SnapAction.NoAction
    }

internal fun loadActions(text: String?): Map<Gesture, SnapAction> = loadActions(jsonObject(text))

internal fun loadProfiles(text: String?): List<Profile> {
    val array = runCatching { JSONArray(text ?: "[]") }.getOrNull() ?: return emptyList()
    return (0 until array.length()).mapNotNull { index ->
        runCatching {
            val json = array.getJSONObject(index)
            Profile(json.getString("id"), json.getString("name"), loadActions(json.optJSONObject("actions")))
        }.getOrNull()
    }
}

internal fun loadSchedule(text: String?): ProfileSchedule? = text?.let {
    runCatching {
        val json = JSONObject(it)
        ProfileSchedule(
            json.getString("profile"), json.getInt("startMinute"), json.getInt("endMinute"), json.optBoolean("enabled", true),
        )
    }.getOrNull()
}

internal fun loadAppRules(text: String?): Map<String, AppRule> {
    val json = jsonObject(text)
    return json.keys().asSequence().mapNotNull { packageName ->
        val rule = json.optJSONObject(packageName)
        when (rule?.optString("type")) {
            "pause" -> packageName to AppRule.Pause
            "use" -> packageName to AppRule.Use(loadActions(rule.optJSONObject("actions")))
            else -> null
        }
    }.toMap()
}
