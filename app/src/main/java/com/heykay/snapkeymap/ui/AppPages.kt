package com.heykay.snapkeymap.ui

import com.heykay.snapkeymap.ActionPlace
import com.heykay.snapkeymap.GESTURE_PLACES
import com.heykay.snapkeymap.Gesture

private const val PICK = "pick:"

/** The route of the page that sets [gesture]'s Action in [place]. */
internal fun pickRoute(gesture: Gesture, place: ActionPlace): String = PICK + gesture.name + when (place) {
    ActionPlace.Normal -> ""
    ActionPlace.LockScreen -> ":lock-screen"
}

/** What a [pickRoute] sets, or null for the route of any other page. */
internal fun pickedIn(route: String): Pair<Gesture, ActionPlace>? {
    if (!route.startsWith(PICK)) return null
    val gesture = Gesture.valueOf(route.removePrefix(PICK).substringBefore(':'))
    return gesture to GESTURE_PLACES.first { pickRoute(gesture, it) == route }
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

/** Back from [page] returns to the page that opened it. The first page never closes. */
internal fun List<String>.closed(page: String): List<String> = if (size > 1 && last() == page) dropLast(1) else this
