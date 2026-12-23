package com.heykay.snapkeymap

import java.io.IOException

private const val PACKAGE = "com.heykay.snapkeymap"
private const val CLASS = ".SnapAccessibilityService"
internal const val SERVICE_COMPONENT = "$PACKAGE/$PACKAGE$CLASS"
private const val SHORT_SERVICE_COMPONENT = "$PACKAGE/$CLASS"

private const val ENABLED_SERVICES = "enabled_accessibility_services"
private const val ACCESSIBILITY_ENABLED = "accessibility_enabled"

/** Whether [value], Android's colon-separated list of enabled accessibility services, has ours. */
internal fun listsOurService(value: String): Boolean =
    value.split(':').any { it == SERVICE_COMPONENT || it == SHORT_SERVICE_COMPONENT }

/** Adds our service to the list and leaves every other character as it is. `settings get` prints "null" for no value. */
internal fun withOurService(value: String): String = when {
    listsOurService(value) -> value
    value.isEmpty() || value == "null" -> SERVICE_COMPONENT
    value.endsWith(':') -> value + SERVICE_COMPONENT
    else -> "$value:$SERVICE_COMPONENT"
}

/**
 * Turns our service on through [settings], which runs Android's `settings` command for the current user.
 * It runs in the Shizuku process, so nothing can pause the app between the read and the write.
 */
internal fun enableOurService(settings: (List<String>) -> ShizukuGrantResult): ShizukuGrantResult {
    fun run(vararg args: String): String {
        val result = settings(args.toList())
        if (result.exitCode != 0) {
            throw IOException(shellReason(result.output) ?: "settings failed (exit ${result.exitCode})")
        }
        return result.output
    }

    // `settings get` always ends its answer with a line break. Without one, the list is unknown and must not be replaced.
    fun read(key: String): String {
        val output = run("get", "secure", key)
        if (!output.endsWith('\n')) throw IOException("Android didn't report $key")
        return output.dropLast(1)
    }

    return try {
        val services = read(ENABLED_SERVICES)
        val wanted = withOurService(services)
        if (wanted != services) run("put", "secure", ENABLED_SERVICES, wanted)
        if (read(ACCESSIBILITY_ENABLED) != "1") run("put", "secure", ACCESSIBILITY_ENABLED, "1")
        // Android rewrites accessibility_enabled itself while the service starts, so only the list proves the write.
        if (!listsOurService(read(ENABLED_SERVICES))) throw IOException("Android didn't keep the change")
        ShizukuGrantResult(0, "")
    } catch (e: IOException) {
        ShizukuGrantResult(-1, e.message.orEmpty())
    }
}
