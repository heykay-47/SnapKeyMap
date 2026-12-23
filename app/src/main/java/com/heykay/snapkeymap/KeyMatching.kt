package com.heykay.snapkeymap

internal sealed interface KeyBinding {
    data class Direct(val key: LearnedKey) : KeyBinding
    data class Logged(
        val signature: KeySignature?,
        val logKeyCode: String?,
        val inputKey: InputKey?,
    ) : KeyBinding
}

internal fun Config.keyBinding(): KeyBinding = keyEvent?.let { KeyBinding.Direct(it) }
    ?: KeyBinding.Logged(logSignature, logKeyCode, inputKey)

internal sealed interface KeySample {
    data class Accessibility(val code: Int, val scan: Int, val down: Boolean, val repeat: Int = 0) : KeySample
    data class Input(val event: InputKeyEvent) : KeySample
    data class Log(
        val uid: String, val tag: String, val message: String, val threadKey: String?, val threadId: String = "",
        /** Whether a known Oppo line is a press (true) or a release (false), or null if the log doesn't say. */
        val down: Boolean? = null,
    ) : KeySample
}

internal object KeyMatching {
    fun matches(binding: KeyBinding, sample: KeySample): Boolean = when {
        binding is KeyBinding.Direct && sample is KeySample.Accessibility ->
            sample.code == binding.key.keyCode && (sample.code != 0 || sample.scan == binding.key.scanCode)
        binding is KeyBinding.Logged && sample is KeySample.Input ->
            binding.inputKey != null && sample.event.key == binding.inputKey
        binding is KeyBinding.Logged && sample is KeySample.Log ->
            acceptsKeyLog(binding.signature, sample.uid, sample.tag, sample.message) &&
                (!isKnownOplusKeyLine(sample.uid, sample.tag, sample.message) ||
                    acceptsLoggedKey(binding.logKeyCode, sample.threadKey))
        else -> false
    }
}

/**
 * A known Oppo line names neither its key nor its direction. ColorOS writes a line with both on the same thread just
 * before it. [SAME_EDGE_MS] keeps an older one from lending its direction when that line is missing.
 */
internal class LoggedKeyContext {
    private class LoggedKey(val code: String, val down: Boolean?, val timestamp: String?)

    private val keys = mutableMapOf<String, LoggedKey>()
    private var boundary: Pair<Int, Long>? = null

    /** Without a [timestamp], the sample has no direction. */
    fun sample(
        generation: Int, epoch: Long, uid: String, tid: String, tag: String, message: String, timestamp: String? = null,
    ): KeySample.Log {
        val next = generation to epoch
        if (boundary != next) {
            keys.clear()
            boundary = next
        }
        loggedKeyCode(uid, tag, message)?.let { keys[tid] = LoggedKey(it, loggedKeyDown(message), timestamp) }
        val key = keys[tid]
        val down = key?.down?.takeIf {
            isKnownOplusKeyLine(uid, tag, message) && logTimesWithin(key.timestamp, timestamp, SAME_EDGE_MS)
        }
        return KeySample.Log(uid, tag, message, key?.code, tid, down)
    }
}
