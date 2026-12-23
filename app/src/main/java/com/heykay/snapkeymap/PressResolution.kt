package com.heykay.snapkeymap

/** What decides which Action a press runs, besides the settings. */
data class PressContext(
    val screenOn: Boolean,
    val locked: Boolean,
    val foregroundApp: String?,
    val minuteOfDay: Int,
)

/** The setting an Action came from. */
enum class ActionSource { SCREEN_OFF, LOCK_SCREEN, APP_RULE, SCHEDULED_PROFILE, ACTIVE_PROFILE }

sealed interface Resolution {
    data class Run(val action: SnapAction, val source: ActionSource) : Resolution

    /** The app in front has an App rule that pauses. */
    data object Paused : Resolution
}

private val Resolution.runsSomething get() = this is Resolution.Run && action != SnapAction.NoAction

/** Every setting that applies to [gesture] in [context], first choice first. ADR 0001 explains the order. */
private fun Config.candidates(gesture: Gesture, context: PressContext): List<Resolution> = listOfNotNull(
    screenOffActions[gesture]?.takeIf { !context.screenOn }?.let { Resolution.Run(it, ActionSource.SCREEN_OFF) },
    lockScreenActions[gesture]?.takeIf { context.locked }?.let { Resolution.Run(it, ActionSource.LOCK_SCREEN) },
    when (val rule = context.foregroundApp?.let { appRules[it] }) {
        AppRule.Pause -> Resolution.Paused
        is AppRule.Use -> rule.actions[gesture]?.let { Resolution.Run(it, ActionSource.APP_RULE) }
        null -> null
    },
    scheduledProfile(context.minuteOfDay)?.actions?.get(gesture)
        ?.let { Resolution.Run(it, ActionSource.SCHEDULED_PROFILE) }
        ?: Resolution.Run(action(gesture), ActionSource.ACTIVE_PROFILE),
)

fun Config.resolve(gesture: Gesture, context: PressContext): Resolution = candidates(gesture, context).first()

/**
 * Whether the detector has to tell [gesture] apart from a Press in [context].
 *
 * A Gesture that is paused or set to Do nothing here still counts while a setting it overrides has an Action for it.
 * Otherwise a Double press that should do nothing on the lock screen would run Press twice.
 */
fun Config.listensFor(gesture: Gesture, context: PressContext): Boolean =
    candidates(gesture, context).any { it.runsSomething }

/** A paused app receives the key itself, unless the lock screen or the screen being off gives a Gesture an Action. */
fun Config.leavesKeyToApp(context: PressContext): Boolean =
    context.foregroundApp in pausedApps && Gesture.entries.none { resolve(it, context).runsSomething }

/**
 * [now], with the screen as it was when the key first went down. Lifting the phone can wake the screen before a Double
 * press or a hold ends.
 */
internal fun GestureDetector.sinceStart(now: PressContext): PressContext = now.copy(screenOn = startedWithScreenOn)

/**
 * Makes the detector wait only for what the Gesture needs, and returns its context as [sinceStart] does. Call it before
 * each key edge with the context [now]. Without [canDetectHold] it never waits for a hold, and without
 * [canDetectTriple] never for a third press.
 */
internal fun GestureDetector.listenFor(
    config: Config, now: PressContext, canDetectHold: Boolean = true, canDetectTriple: Boolean = true,
): PressContext {
    if (!isFollowingPress) startedWithScreenOn = now.screenOn
    val context = sinceStart(now)
    wantsDouble = config.listensFor(Gesture.DOUBLE, context)
    wantsTriple = canDetectTriple && config.listensFor(Gesture.TRIPLE, context)
    wantsLong = canDetectHold && config.listensFor(Gesture.LONG, context)
    wantsTapHold = canDetectHold && config.listensFor(Gesture.TAP_HOLD, context)
    return context
}
