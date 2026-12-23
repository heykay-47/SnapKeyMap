package com.heykay.snapkeymap.ui

import com.heykay.snapkeymap.ActionPlace
import com.heykay.snapkeymap.Gesture

private const val PICK = "pick:"
private const val PICK_LOCK_SCREEN = "lock-screen"
private const val PICK_SCREEN_OFF = "screen-off"
private const val PICK_APP = "app:"
private const val APP_RULE = "app-rule:"
private const val PROFILE = "profile:"

/** The route of the page that sets one app's App rule. */
internal fun appRuleRoute(packageName: String): String = APP_RULE + packageName

/** The app of an [appRuleRoute], or null for the route of any other page. */
internal fun appRuleIn(route: String): String? = if (route.startsWith(APP_RULE)) route.removePrefix(APP_RULE) else null

/** The route of the page of one Profile. */
internal fun profileRoute(id: String): String = PROFILE + id

/** The id of a [profileRoute]'s Profile, or null for the route of any other page. */
internal fun profileIn(route: String): String? = if (route.startsWith(PROFILE)) route.removePrefix(PROFILE) else null

/** The route of the page that sets [gesture]'s Action in [place]. */
internal fun pickRoute(gesture: Gesture, place: ActionPlace): String = PICK + gesture.name + ":" + when (place) {
    is ActionPlace.InProfile -> PROFILE + place.id
    ActionPlace.LockScreen -> PICK_LOCK_SCREEN
    ActionPlace.ScreenOff -> PICK_SCREEN_OFF
    is ActionPlace.App -> PICK_APP + place.packageName
}

/** What a [pickRoute] sets, or null for the route of any other page. */
internal fun pickedIn(route: String): Pair<Gesture, ActionPlace>? {
    if (!route.startsWith(PICK)) return null
    val picked = route.removePrefix(PICK)
    val place = picked.substringAfter(':', "")
    return Gesture.valueOf(picked.substringBefore(':')) to when {
        place.startsWith(PROFILE) -> ActionPlace.InProfile(place.removePrefix(PROFILE))
        place == PICK_LOCK_SCREEN -> ActionPlace.LockScreen
        place == PICK_SCREEN_OFF -> ActionPlace.ScreenOff
        place.startsWith(PICK_APP) -> ActionPlace.App(place.removePrefix(PICK_APP))
        // Version 1.3 named no place, and Android can bring its open pages back after an update.
        else -> return null
    }
}

internal fun initialAppRoute(introSeen: Boolean): String = if (introSeen) "home" else "intro"

/**
 * The open pages as routes, the one on screen last. [from] is the page that asked, so a second tap that arrives
 * after its page was already left does nothing.
 */
internal fun List<String>.opened(from: String, page: String): List<String> = if (last() == from) this + page else this

/**
 * Teaching opens over whatever page is on screen, so Back returns there with everything as it was. Teaching that is
 * already open stays, with its run or its notice.
 */
internal fun List<String>.teaching(): List<String> = if (last() == "learn") this else this + "learn"

/** A page that the widget opens. The [id] is the action of its Intent, which can outlive an app update. */
internal enum class PageRequest(val id: String) { HOME("widget_home"), PROFILES("widget_profiles") }

/** Replaces the open pages with [request], so Back goes the way there from Home. The introduction comes first. */
internal fun List<String>.showing(request: PageRequest): List<String> = when {
    first() == initialAppRoute(introSeen = false) -> this
    request == PageRequest.HOME -> listOf("home")
    else -> listOf("home", "settings", "profiles")
}

/** Back from [page] returns to the page that opened it. The first page never closes. */
internal fun List<String>.closed(page: String): List<String> = if (size > 1 && last() == page) dropLast(1) else this
