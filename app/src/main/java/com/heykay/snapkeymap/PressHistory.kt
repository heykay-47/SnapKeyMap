package com.heykay.snapkeymap

import androidx.annotation.StringRes
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

internal const val PRESS_HISTORY_SIZE = 50
internal const val DETECTION_HISTORY_SIZE = 20

/** What an Action reported about itself. The texts are the messages the app shows when the Action runs. */
sealed interface ActionResult {
    /** Android was asked to do it, and doesn't say whether it worked. [reminder] is access the Action still asked for. */
    data class Started(val reminder: String? = null) : ActionResult

    /** It worked. [message] says what changed, even when confirmations are hidden. */
    data class Done(val message: String, val reminder: String? = null) : ActionResult

    data class NotRun(val reason: String) : ActionResult
}

/** Why a press ended before it became a Gesture. */
internal enum class NoGesture(@StringRes val reason: Int) {
    TURNED_OFF(R.string.press_turned_off),
    RELEASE_LOST(R.string.press_release_lost),
    INTERRUPTED(R.string.press_interrupted),
}

/** What a press led to, recorded when it was decided. Later changes to the settings don't change it. */
internal sealed interface PressOutcome {
    data class NotAGesture(val why: NoGesture) : PressOutcome

    /** [app] is the package name of the paused app. */
    data class Paused(val app: String?) : PressOutcome

    /**
     * The Gesture was set to Do nothing, or had no Action, in [source]. [app] is set when that is an App rule, and
     * [profile], a name, when it is the scheduled Profile.
     */
    data class DoNothing(val source: ActionSource, val app: String?, val profile: String? = null) : PressOutcome

    /** [source] is the setting that [action] came from. [app] and [profile] are set as in [DoNothing]. */
    data class Ran(
        val action: SnapAction, val source: ActionSource, val result: ActionResult, val app: String? = null,
        val profile: String? = null,
    ) : PressOutcome
}

/** [scheduledProfile] is the name of the Profile whose schedule applied. */
internal fun Resolution.outcome(foregroundApp: String?, scheduledProfile: String?): PressOutcome = when (this) {
    Resolution.Paused -> PressOutcome.Paused(foregroundApp)
    is Resolution.Run -> {
        val app = foregroundApp.takeIf { source == ActionSource.APP_RULE }
        val profile = scheduledProfile.takeIf { source == ActionSource.SCHEDULED_PROFILE }
        if (action == SnapAction.NoAction) PressOutcome.DoNothing(source, app, profile)
        else PressOutcome.Ran(action, source, ActionResult.Started(), app, profile)
    }
}

/** One press of the Snap Key. [atMs] counts from boot. [gesture] is null for a press that didn't become one. */
internal data class Press(
    val id: Long,
    val gesture: Gesture?,
    val atMs: Long,
    val source: DetectionSource,
    val outcome: PressOutcome,
)

/** The presses to list, newest first. */
internal fun List<Press>.newestFirst(): List<Press> = takeLast(PRESS_HISTORY_SIZE).asReversed()

/** What a bug report may contain. It leaves out the outcome, which can name apps and contacts. */
internal fun List<Press>.detections(): List<SnapEngine.Detected> =
    mapNotNull { press -> press.gesture?.let { SnapEngine.Detected(it, press.atMs, press.source) } }
        .takeLast(DETECTION_HISTORY_SIZE)

/**
 * The latest presses, oldest first. They stay in memory: never save, log or report a [PressOutcome].
 * Main thread only.
 */
internal class PressHistory {
    private val state = MutableStateFlow<List<Press>>(emptyList())
    val presses: StateFlow<List<Press>> = state.asStateFlow()
    private var nextId = 0L

    /** Returns the id to [report] the Action's result with. */
    fun add(gesture: Gesture?, atMs: Long, source: DetectionSource, outcome: PressOutcome): Long {
        val id = nextId++
        state.value = trimmed(state.value + Press(id, gesture, atMs, source, outcome))
        return id
    }

    /** Does nothing if the press was cleared or is too old to be listed. */
    fun report(id: Long, result: ActionResult) {
        state.value = state.value.map { press ->
            if (press.id == id && press.outcome is PressOutcome.Ran) press.copy(outcome = press.outcome.copy(result = result))
            else press
        }
    }

    fun clear() {
        state.value = emptyList()
    }

    /** Presses that didn't become a Gesture never push a Gesture out of the bug report. */
    private fun trimmed(all: List<Press>): List<Press> {
        val listed = all.takeLast(PRESS_HISTORY_SIZE)
        val missing = DETECTION_HISTORY_SIZE - listed.count { it.gesture != null }
        return all.dropLast(PRESS_HISTORY_SIZE).filter { it.gesture != null }.takeLast(missing.coerceAtLeast(0)) + listed
    }
}

/** What happened, one line each. [appName] returns null for an app that is gone. */
internal fun PressOutcome.lines(texts: Texts, spoken: Boolean = false, appName: (String) -> String?): List<String> {
    fun nothingRan(reason: String) = listOf(texts.get(R.string.press_nothing_ran), reason)
    return when (this) {
        is PressOutcome.NotAGesture -> nothingRan(texts.get(why.reason))
        is PressOutcome.Paused -> nothingRan(
            app?.let(appName)?.let { texts.get(R.string.press_paused_in, it) } ?: texts.get(R.string.press_paused),
        )
        is PressOutcome.DoNothing -> nothingRan(
            when (source) {
                ActionSource.SCREEN_OFF -> texts.get(R.string.press_nothing_screen_off)
                ActionSource.LOCK_SCREEN -> texts.get(R.string.press_nothing_locked)
                ActionSource.APP_RULE -> app?.let(appName)?.let { texts.get(R.string.press_nothing_in, it) }
                    ?: texts.get(R.string.press_nothing_in_app)
                ActionSource.SCHEDULED_PROFILE -> texts.get(R.string.press_nothing_scheduled, profile.orEmpty())
                ActionSource.ACTIVE_PROFILE -> texts.get(R.string.press_no_action)
            },
        )
        is PressOutcome.Ran -> {
            val label = if (spoken) action.spokenLabel(texts) else action.label(texts)
            // Says why something other than the normal Action ran. The first two have the same words as on Home.
            val ran = when (source) {
                ActionSource.SCREEN_OFF -> texts.get(R.string.screen_off_line, label)
                ActionSource.LOCK_SCREEN -> texts.get(R.string.lock_screen_line, label)
                ActionSource.APP_RULE -> app?.let(appName)?.let { texts.get(R.string.press_app_rule_in, it, label) }
                    ?: texts.get(R.string.press_app_rule, label)
                ActionSource.SCHEDULED_PROFILE -> texts.get(R.string.press_scheduled, profile.orEmpty(), label)
                ActionSource.ACTIVE_PROFILE -> label
            }
            listOf(ran) + when (result) {
                is ActionResult.Started -> listOfNotNull(texts.get(R.string.press_started), result.reminder)
                is ActionResult.Done -> listOfNotNull(result.message, result.reminder)
                is ActionResult.NotRun -> listOf(texts.get(R.string.press_not_run), result.reason)
            }
        }
    }
}
