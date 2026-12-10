package com.heykay.snapkeymap

data class InputKey(val code: String)

data class InputKeyEvent(val key: InputKey, val down: Boolean)

private val INPUT_LINE = Regex(
    """^\s*\[\s*\d+\.\d+\]\s+/dev/input/event\d+:\s+EV_KEY\s+(\w+)\s+(DOWN|UP)\s*$""",
)

/** getevent -lt uses explicit edges; repeats and other event types are not gestures. */
fun parseInputKeyEvent(line: String): InputKeyEvent? {
    val match = INPUT_LINE.matchEntire(line) ?: return null
    return InputKeyEvent(InputKey(match.groupValues[1]), match.groupValues[2] == "DOWN")
}

/**
 * Whether an edge proves precise input can see the Snap Key: the learned key, or during Teaching
 * any key that isn't the touchscreen's.
 */
internal fun provesInputLive(event: InputKeyEvent, learned: InputKey?, teaching: Boolean): Boolean =
    if (teaching) event.key.code != "BTN_TOUCH" && !event.key.code.startsWith("BTN_TOOL_")
    else event.key == learned
