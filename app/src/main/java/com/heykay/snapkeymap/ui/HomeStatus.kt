package com.heykay.snapkeymap.ui

import androidx.annotation.StringRes
import com.heykay.snapkeymap.Config
import com.heykay.snapkeymap.LogAccessNeed
import com.heykay.snapkeymap.R

internal data class HomeChecks(
    val logNeed: LogAccessNeed,
    val notificationsAllowed: Boolean,
    val backgroundAllowed: Boolean,
    val canAskShizuku: Boolean,
)

/** A problem that stops the Snap Key or some of its Actions. Home shows only the first one that applies. */
internal enum class HomeWarning(
    @param:StringRes val body: Int,
    @param:StringRes val title: Int = R.string.status_needs_attention,
    @param:StringRes val button: Int = R.string.fix,
) {
    SERVICE_OFF(R.string.service_off_key_event),
    SERVICE_OFF_LOGS(R.string.service_off_logs),
    LOG_ACCESS(R.string.warning_log_access),
    SHIZUKU_NOT_ALLOWED(R.string.shizuku_not_allowed),
    WAITING_FOR_SHIZUKU(R.string.shizuku_waiting_body, R.string.shizuku_waiting_title, R.string.shizuku_open),
    NOT_TAUGHT(R.string.warning_not_taught),
}

/** Something the app works without. It leaves the checklist when it's done. */
internal enum class SetupItem(@param:StringRes val title: Int, @param:StringRes val body: Int) {
    /** The app can't read Oppo's setting, so only the user can mark this as done. */
    OPPO_ACTION(R.string.oppo_action_title, R.string.oppo_action_body),
    SHIZUKU(R.string.shizuku_offer_title, R.string.shizuku_offer),
    NOTIFICATIONS(R.string.allow_notifications_title, R.string.allow_notifications_body),
    BACKGROUND(R.string.background_title, R.string.background_body),
}

/** What the top of Home shows. [on] is the main switch. */
internal data class HomeStatus(val on: Boolean, val warning: HomeWarning?, val items: List<SetupItem>) {
    /** Home is asking for a grant that nobody announces, so [rememberAccessChecks] has to look for it. */
    val waitsForGrant get() = SetupItem.SHIZUKU in items || when (warning) {
        HomeWarning.LOG_ACCESS, HomeWarning.SHIZUKU_NOT_ALLOWED, HomeWarning.WAITING_FOR_SHIZUKU -> true
        HomeWarning.SERVICE_OFF, HomeWarning.SERVICE_OFF_LOGS, HomeWarning.NOT_TAUGHT, null -> false
    }
}

/**
 * While SnapKey Map is off, a warning still shows, because the Snap Key tile reports the same problem and opens Home.
 * The checklist doesn't: the Snap Key is back with Oppo then, and setting Oppo's action to None would leave it doing nothing.
 */
internal fun homeStatus(config: Config, serviceOn: Boolean, checks: HomeChecks): HomeStatus {
    val warning = when {
        !serviceOn -> if (config.needsLogAccess) HomeWarning.SERVICE_OFF_LOGS else HomeWarning.SERVICE_OFF
        config.needsLogAccess && checks.logNeed == LogAccessNeed.GRANT -> HomeWarning.LOG_ACCESS
        config.needsLogAccess && checks.logNeed == LogAccessNeed.ALLOW_SHIZUKU -> HomeWarning.SHIZUKU_NOT_ALLOWED
        config.needsLogAccess && checks.logNeed == LogAccessNeed.START_SHIZUKU -> HomeWarning.WAITING_FOR_SHIZUKU
        !config.isTaught -> HomeWarning.NOT_TAUGHT
        else -> null
    }
    val items = if (!config.enabled) emptyList() else SetupItem.entries.filter { item ->
        when (item) {
            SetupItem.OPPO_ACTION -> !config.oppoActionMarkedDone
            SetupItem.SHIZUKU -> warning == null && config.needsLogAccess && checks.canAskShizuku
            SetupItem.NOTIFICATIONS -> !checks.notificationsAllowed
            SetupItem.BACKGROUND -> !checks.backgroundAllowed
        }
    }
    return HomeStatus(config.enabled, warning, items)
}
