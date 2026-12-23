package com.heykay.snapkeymap

import rikka.shizuku.Shizuku

internal data class ShizukuAccess(val running: Boolean, val allowed: Boolean) {
    val usable get() = running && allowed

    /** Shizuku tells us about an answered request, but not when the user allows us in its own app. */
    val needsPoll get() = running && !allowed
}

internal fun readShizukuAccess() = ShizukuAccess(
    running = runCatching { Shizuku.pingBinder() }.getOrDefault(false),
    allowed = canUseShizuku(),
)

/** What the user has to do before the app can read the system log. */
internal enum class LogAccessNeed { NONE, GRANT, START_SHIZUKU, ALLOW_SHIZUKU }

/**
 * READ_LOGS or a usable Shizuku is enough. Without either, only someone who set up with Shizuku is sent back to it.
 */
internal fun logAccessNeed(hasLogPermission: Boolean, shizuku: ShizukuAccess, method: GrantMethod?): LogAccessNeed = when {
    hasLogPermission || shizuku.usable -> LogAccessNeed.NONE
    method != GrantMethod.SHIZUKU -> LogAccessNeed.GRANT
    shizuku.running -> LogAccessNeed.ALLOW_SHIZUKU
    else -> LogAccessNeed.START_SHIZUKU
}

/**
 * Where the next log session reads from, or null when nothing can be read. [localTurn] is set after a Shizuku session
 * ended by itself. Without READ_LOGS a local reader sees only our own lines, so Shizuku is tried again instead.
 */
internal fun nextLogSource(hasLogPermission: Boolean, shizukuUsable: Boolean, localTurn: Boolean): LogSource? = when {
    shizukuUsable && !(localTurn && hasLogPermission) -> LogSource.SHIZUKU
    hasLogPermission -> LogSource.LOCAL
    else -> null
}
