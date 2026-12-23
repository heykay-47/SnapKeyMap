package com.heykay.snapkeymap.ui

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
