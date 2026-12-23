package com.heykay.snapkeymap

import android.content.Context
import android.os.Build
import java.net.URLEncoder
import java.time.LocalTime
import rikka.shizuku.Shizuku

data class ReportInfo(
    val versionName: String,
    val versionCode: Long,
    val phoneModel: String,
    val colorOsVersion: String,
    val androidRelease: String,
    val sdk: Int,
    val shizukuState: String,
    val detectionMode: String,
    val hasLogPermission: Boolean,
    val shizukuUsable: Boolean,
    /** Whether a press uses the scheduled Profile at the moment. */
    val scheduleApplies: Boolean = false,
)

fun gatherReportInfo(context: Context, config: Config, precise: Boolean): ReportInfo {
    val version = context.packageManager.getPackageInfo(context.packageName, 0)
    val colorOs = runCatching {
        Class.forName("android.os.SystemProperties")
            .getMethod("get", String::class.java)
            .invoke(null, "ro.build.version.oplusrom") as String
    }.getOrNull()?.takeIf { it.isNotBlank() } ?: "unknown"
    val shizuku = runCatching {
        when {
            !Shizuku.pingBinder() -> "Not running"
            canUseShizuku() -> "Running and allowed"
            else -> "Running, not allowed"
        }
    }.getOrDefault("Unavailable")
    return ReportInfo(
        versionName = version.versionName ?: "unknown",
        versionCode = version.longVersionCode,
        phoneModel = Build.MODEL,
        colorOsVersion = colorOs,
        androidRelease = Build.VERSION.RELEASE,
        sdk = Build.VERSION.SDK_INT,
        shizukuState = shizuku,
        detectionMode = when {
            !config.needsLogAccess -> "Accessibility key events"
            precise -> "Precise input via Shizuku"
            else -> "System logs"
        },
        hasLogPermission = SnapEngine.hasLogPermission(),
        shizukuUsable = canUseShizuku(),
        scheduleApplies = config.scheduledProfile(LocalTime.now().minuteOfDay) != null,
    )
}

internal fun learnedKeySummary(config: Config): String = listOf(
    config.keyEvent?.let { "keyEvent: code=${it.keyCode}, scan=${it.scanCode}" } ?: "keyEvent: not set",
    config.inputKey?.let { "inputKey: ${it.code}" } ?: "inputKey: not set",
    config.logSignature?.let { "logSignature: tag=${it.tag}" } ?: "logSignature: not set",
    config.logKeyCode?.let { "logKeyCode: $it" } ?: "logKeyCode: not set",
).joinToString("\n")

private fun actionKind(action: SnapAction): String = when (action) {
    SnapAction.NoAction -> "Do nothing"
    is SnapAction.OpenApp -> if (action.leaveWhenInFront) "Open or leave an app" else "Open an app"
    is SnapAction.OpenShortcut -> "Open a shortcut"
    is SnapAction.OpenLink -> "Open a link"
    is SnapAction.CallContact -> "Call a contact"
    is SnapAction.Timer -> "Start a timer"
    is SnapAction.TaskerTask -> "Run a Tasker task"
    is SnapAction.SendBroadcast -> "Send a broadcast"
    is SnapAction.Device -> action.action.englishName
    is SnapAction.Flashlight -> "${DeviceAction.FLASHLIGHT.englishName}, chosen brightness"
    is SnapAction.Ringer -> "Ringer: ${action.modes.joinToString(" → ") { it.englishName }}"
}

private fun vibrationName(vibration: VibrationChoice): String = when (vibration) {
    VibrationChoice.Off -> "Off"
    is VibrationChoice.Preset -> vibration.pattern.englishName
}

private fun vibrationSummary(config: Config, gesture: Gesture): String = when (val action = config.action(gesture)) {
    is SnapAction.Ringer -> action.modes.joinToString(", ") { "${it.englishName} ${vibrationName(config.vibration(it))}" }
    else -> vibrationName(config.vibration(gesture))
}

/** How many of [sets] do what for each Gesture, by kind. */
private fun kindCounts(sets: List<Map<Gesture, SnapAction>>): List<String> = Gesture.entries.mapNotNull { gesture ->
    sets.mapNotNull { it[gesture] }.groupingBy(::actionKind).eachCount().takeIf { it.isNotEmpty() }
        ?.let { counts -> "${gesture.englishName}: " + counts.entries.joinToString(", ") { "${it.key} (${it.value})" } }
}

/** Counts and kinds only, because a name someone gave a Profile is private. Null with one Profile. */
private fun profilesSummary(config: Config, scheduleApplies: Boolean): String? {
    if (config.profiles.size == 1) return null
    val schedule = config.schedule
    val scheduleText = when {
        schedule == null || !schedule.enabled -> "off"
        else -> "for ${if (schedule.profileId == config.activeProfileId) "the active" else "another"} Profile, " +
            if (scheduleApplies) "in use now" else "not in use now"
    }
    val others = config.profiles.filter { it.id != config.activeProfileId }.map { it.actions }
    return (listOf("Profiles: ${config.profiles.size}, the active one is above", "schedule: $scheduleText") +
        kindCounts(others).joinToString("; ", prefix = "others: ")).joinToString("; ")
}

/** Counts and kinds only, because which apps someone uses is private. */
private fun appRulesSummary(config: Config): String {
    if (config.appRules.isEmpty()) return "App rules: none"
    val used = config.appRules.values.filterIsInstance<AppRule.Use>().map { it.actions }
    return (listOf("App rules: ${config.pausedApps.size} paused, ${used.size} with own actions") + kindCounts(used)).joinToString("; ")
}

private fun actionsSummary(config: Config, scheduleApplies: Boolean): String = Gesture.entries.joinToString("\n") { gesture ->
    "${gesture.englishName}: ${actionKind(config.action(gesture))}; vibration: ${vibrationSummary(config, gesture)}; " +
        "lock screen: ${config.differentLockScreenAction(gesture)?.let(::actionKind) ?: "same"}" +
        config.differentScreenOffAction(gesture)?.let { "; screen off: ${actionKind(it)}" }.orEmpty()
} + "\n" + listOfNotNull(profilesSummary(config, scheduleApplies), appRulesSummary(config)).joinToString("\n")

private fun detectionText(detected: SnapEngine.Detected, timeFormat: (Long) -> String): String =
    "${detected.gesture.englishName} at ${timeFormat(detected.atMs)} [${detected.source}]"

/** The maintainer reads reports, so their text is fixed English and never comes from string resources. */
fun buildReport(
    info: ReportInfo,
    config: Config,
    detections: List<SnapEngine.Detected>,
    timeFormat: (Long) -> String,
): String = buildString {
    appendLine("SnapKey Map ${info.versionName} (${info.versionCode})")
    appendLine("Phone: ${info.phoneModel}")
    appendLine("ColorOS: ${info.colorOsVersion}")
    appendLine("Android: ${info.androidRelease} (SDK ${info.sdk})")
    appendLine("Grant method: ${grantMethodText(config.grantMethod)}")
    appendLine("Log permission: ${if (info.hasLogPermission) "granted" else "not granted"}")
    appendLine("Shizuku: ${info.shizukuState}")
    appendLine("Detection mode: ${info.detectionMode}")
    appendLine(learnedKeySummary(config))
    appendLine("Double-press window: ${config.doublePressWindowMs} ms")
    appendLine("Hold threshold: ${config.shownHoldMs} ms")
    appendLine()
    appendLine(actionsSummary(config, info.scheduleApplies))
    appendLine()
    appendLine("Last $DETECTION_HISTORY_SIZE detections:")
    if (detections.isEmpty()) appendLine("None yet")
    else detections.takeLast(DETECTION_HISTORY_SIZE).forEach { appendLine(detectionText(it, timeFormat)) }
}.trimEnd()

private fun grantMethodText(method: GrantMethod?): String = when (method) {
    GrantMethod.SHIZUKU -> "Shizuku"
    GrantMethod.ADB -> "Computer (ADB)"
    null -> "Not granted yet"
}

fun bugReportUrl(
    info: ReportInfo,
    config: Config,
    last: SnapEngine.Detected?,
    timeFormat: (Long) -> String,
): String {
    val logAccess = when {
        !config.needsLogAccess || info.hasLogPermission -> grantMethodText(config.grantMethod)
        info.shizukuUsable -> grantMethodText(GrantMethod.SHIZUKU)
        else -> grantMethodText(null)
    }
    val fields = listOf(
        "app-version" to encodeReportField("${info.versionName} (${info.versionCode})", 100),
        "device" to encodeReportField("${info.phoneModel}, ColorOS ${info.colorOsVersion}, Android ${info.androidRelease} (SDK ${info.sdk})", 300),
        "log-access" to encodeReportField(logAccess, 100),
        "teach" to encodeReportField(learnedKeySummary(config), 400),
        // Last comes first, because a field that is too long loses its end.
        "actions" to encodeReportField("Last: " + (last?.let { detectionText(it, timeFormat) } ?: "None yet") + "\n" +
            actionsSummary(config, info.scheduleApplies), 800),
    )
    return "https://github.com/heykay-47/SnapKeyMap/issues/new?template=bug_report.yml&" +
        fields.joinToString("&") { (key, value) -> "$key=$value" }
}

private fun encodeReportField(value: String, maxLength: Int): String {
    var text = value.take(maxLength)
    var encoded = URLEncoder.encode(text, "UTF-8").replace("+", "%20")
    while (encoded.length > maxLength) {
        text = text.dropLast(1)
        encoded = URLEncoder.encode(text, "UTF-8").replace("+", "%20")
    }
    return encoded
}
