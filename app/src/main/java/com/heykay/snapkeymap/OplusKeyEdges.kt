package com.heykay.snapkeymap

import kotlin.math.abs

/** Real edges are at least ~60 ms apart, so log lines closer than this can belong to the same one. */
internal const val SAME_EDGE_MS = 50L

/**
 * Find X9's OplusKeyEventUtil logs each down and up two or three times, a fraction of a millisecond apart.
 * The copies can land on either side of a millisecond, so they are matched by time, not by
 * identical timestamps.
 * Unlike a repeating-key log, a held key is silent between its down and up.
 * Deduplicate using the source timestamp, not delivery time: logcat can buffer events.
 * Edges without a direction alternate, so one lost edge swaps every press and release after it until one has a direction.
 */
class OplusKeyEdges(
    private val onDown: () -> Unit,
    private val onUp: () -> Unit,
    /** Called before [onDown] when the previous press never logged its release. */
    private val onReleaseLost: () -> Unit = {},
) {
    private var lastEdgeMs: Long? = null
    private var pressed = false

    /** [down] is the direction the log gives this edge, or null if it gives none. */
    fun accept(timestamp: String, down: Boolean? = null) {
        val wasPressed = pressed
        if (!advance(timestamp, down)) return
        if (wasPressed && pressed) onReleaseLost()
        if (pressed) onDown() else onUp()
    }

    fun observe(timestamp: String, down: Boolean? = null) {
        advance(timestamp, down)
    }

    /** Returns false for a copy of the last edge, and for a release whose press was never seen. */
    private fun advance(timestamp: String, down: Boolean?): Boolean {
        val time = logTimeOfDayMs(timestamp) ?: return false
        val copyWindowMs = when (down) {
            null -> DUPLICATE_WINDOW_MS
            pressed -> SAME_EDGE_MS
            else -> null // The opposite direction is a new edge, whatever the clock says.
        }
        val last = lastEdgeMs
        if (copyWindowMs != null && last != null && timesApart(time, last) <= copyWindowMs) return false
        lastEdgeMs = time
        if (down == false && !pressed) return false
        pressed = down ?: !pressed
        return true
    }

    fun reset(pressed: Boolean = false) {
        lastEdgeMs = null
        this.pressed = pressed
    }

    internal fun resetFrom(other: OplusKeyEdges) {
        lastEdgeMs = other.lastEdgeMs
        pressed = other.pressed
    }

    private companion object {
        const val DUPLICATE_WINDOW_MS = 3L
    }
}

internal class TeachingLogEdges {
    private val byCode = mutableMapOf<String?, OplusKeyEdges>()
    private val contextFree = OplusKeyEdges({}, {})

    fun deliver(
        delivery: TeachingDelivery,
        receipt: TeachingDelivery.Stamp,
        timestamp: String,
        sample: KeySample.Log,
        runtimeBinding: KeyBinding,
        runtimeEdges: OplusKeyEdges,
        action: () -> Unit,
    ) {
        val explicitEdges = isKnownOplusKeyLine(sample.uid, sample.tag, sample.message)
        delivery.deliver(receipt, onStale = {
            if (explicitEdges) {
                if (delivery.stamp.handle != null) observe(timestamp, sample)
                else if (KeyMatching.matches(runtimeBinding, sample)) runtimeEdges.observe(timestamp, sample.down)
            }
        }) {
            if (receipt.handle != null && explicitEdges) observe(timestamp, sample)
            action()
        }
    }

    fun begin(code: String?, source: OplusKeyEdges) {
        byCode.clear()
        contextFree.reset()
        byCode[null] = OplusKeyEdges({}, {}).apply { resetFrom(source) }
        if (code != null) byCode[code] = OplusKeyEdges({}, {}).apply { resetFrom(source) }
    }

    fun observe(timestamp: String, sample: KeySample.Log) {
        byCode.getOrPut(null) { OplusKeyEdges({}, {}) }
        sample.threadKey?.let {
            byCode.getOrPut(it) { OplusKeyEdges({}, {}).apply { resetFrom(contextFree) } }
        }
        if (sample.threadKey == null && KeyMatching.matches(KeyBinding.Logged(null, null, null), sample)) {
            contextFree.observe(timestamp)
        }
        byCode.forEach { (code, edges) ->
            if (KeyMatching.matches(KeyBinding.Logged(null, code, null), sample)) edges.observe(timestamp, sample.down)
        }
    }

    fun reset() {
        contextFree.reset()
        byCode.values.forEach { it.reset() }
    }

    fun restore(code: String?, target: OplusKeyEdges) {
        val source = byCode[code] ?: contextFree
        target.resetFrom(source)
    }
}

private val LOG_TIME = Regex("""^\d\d-\d\d\s+(\d\d):(\d\d):(\d\d)(?:\.(\d+))?$""")

/** Reads the time of day from a logcat "MM-DD HH:MM:SS.mmm" timestamp, in milliseconds. */
internal fun logTimeOfDayMs(timestamp: String): Long? {
    val match = LOG_TIME.matchEntire(timestamp.trim()) ?: return null
    val (hour, minute, second, fraction) = match.destructured
    val seconds = (hour.toLong() * 60 + minute.toLong()) * 60 + second.toLong()
    return seconds * 1000 + (fraction + "000").take(3).toLong()
}

private const val DAY_MS = 24 * 60 * 60 * 1000L

/** Milliseconds between two times of day, across midnight if that is shorter. */
private fun timesApart(a: Long, b: Long): Long {
    val apart = abs(a - b)
    return minOf(apart, DAY_MS - apart)
}

/** False if either timestamp is missing or unreadable. */
internal fun logTimesWithin(a: String?, b: String?, ms: Long): Boolean {
    val first = a?.let(::logTimeOfDayMs) ?: return false
    val second = b?.let(::logTimeOfDayMs) ?: return false
    return timesApart(first, second) <= ms
}
