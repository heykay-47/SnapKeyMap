package com.heykay.snapkeymap

/** What an [SnapAction.OpenApp] that can leave its app does on a press. */
internal enum class AppStep { OPEN, LEAVE, WAIT }

/** What a window event says about the app in front. */
internal sealed interface SeenWindow {
    data class AppInFront(val packageName: String) : SeenWindow

    /** Probably an activity, but of an app Android hides from SnapKey Map. */
    data object UnknownApp : SeenWindow

    /** A keyboard, dialog, notification shade or other window over the app in front. */
    data object OverApp : SeenWindow
}

/** [activityPackage] is null when Android finds no such activity, which is also the case for every app it hides. */
internal fun seenWindow(className: String, activityPackage: String?, packageVisible: Boolean): SeenWindow = when {
    activityPackage != null -> SeenWindow.AppInFront(activityPackage)
    packageVisible || className.startsWith("android.") -> SeenWindow.OverApp
    else -> SeenWindow.UnknownApp
}

/** Long enough for most apps to start. Opening an app that is still starting only brings it to the front again. */
internal const val APP_STEP_MS = 1500L

/**
 * Decides whether a press opens or leaves an app. It leaves only an app that the SnapKey Map service has seen in front
 * since the last step, so a doubtful case opens the app. Main thread only.
 */
internal class OpenOrLeave {
    private data class UnderWay(val step: AppStep, val packageName: String, val untilMs: Long)

    private var inFront: String? = null
    private var underWay: UnderWay? = null

    fun onWindow(window: SeenWindow) {
        val seen = when (window) {
            is SeenWindow.AppInFront -> window.packageName
            SeenWindow.UnknownApp -> null
            SeenWindow.OverApp -> return
        }
        inFront = seen
        val current = underWay ?: return
        if ((seen == current.packageName) == (current.step == AppStep.OPEN)) underWay = null
    }

    fun reset() {
        inFront = null
        underWay = null
    }

    /** [inUse] is false while the phone is locked or its screen is off, when the user can't see the app. */
    fun next(packageName: String, inUse: Boolean, nowMs: Long): AppStep {
        val current = underWay?.takeIf { nowMs < it.untilMs }
        if (current?.packageName == packageName) return AppStep.WAIT
        val step = if (current == null && inUse && inFront == packageName) AppStep.LEAVE else AppStep.OPEN
        inFront = null
        underWay = UnderWay(step, packageName, nowMs + APP_STEP_MS)
        return step
    }
}
