package com.heykay.snapkeymap

private const val COLOROS_GRANT_HINT = "On ColorOS, turn on Disable permission monitoring in Developer options, " +
    "read the warning, restart the phone, start Shizuku again and retry. Or choose the computer method."

private const val MAX_REASON_CHARS = 200

/**
 * The one line of shell output that says why a command failed: the first line naming an exception,
 * else the first non-blank line. `pm` prints "Exception occurred while executing …" before the real cause.
 */
internal fun shellReason(output: String): String? {
    val lines = output.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toList()
    val line = lines.firstOrNull { "Exception:" in it } ?: lines.firstOrNull() ?: return null
    return line.take(MAX_REASON_CHARS)
}

/** Why `pm grant` was refused, for the user and their bug report. Null when it worked or never ran. */
internal fun grantRefusal(result: ShizukuGrantResult): String? =
    if (result.exitCode > 0) shellReason(result.output) ?: "pm grant failed (exit ${result.exitCode})." else null

/**
 * What to tell the user after "Grant with Shizuku". A negative exit code means `pm grant` didn't run
 * or didn't finish, and [ShizukuGrantResult.output] holds the reason. [granted] is the app's own
 * READ_LOGS check, made after the command returned.
 */
internal fun logGrantMessage(result: ShizukuGrantResult, granted: Boolean): String = when {
    result.exitCode == 0 && granted ->
        "Log access granted. While Shizuku is running and SnapKey Map is allowed in it, no device-logs prompt is needed."
    result.exitCode == 0 ->
        "Shizuku ran the grant, but Android still reports no log access. Try again, or choose the computer method."
    else -> listOfNotNull(
        "Couldn't grant log access.",
        shellReason(result.output) ?: "pm grant failed (exit ${result.exitCode}).",
        COLOROS_GRANT_HINT.takeIf { result.exitCode > 0 },
    ).joinToString("\n")
}

/** What to tell the user when "Allow with Shizuku" didn't give Do Not Disturb access. */
internal fun dndGrantError(result: ShizukuGrantResult): String = listOfNotNull(
    "Shizuku couldn't allow Do Not Disturb access. Try Open settings.",
    shellReason(result.output),
).joinToString("\n")
