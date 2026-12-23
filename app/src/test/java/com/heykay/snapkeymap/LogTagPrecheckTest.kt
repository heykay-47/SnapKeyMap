package com.heykay.snapkeymap

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Skipping lines without the learned tags before parsing must not change what reaches the gesture logic. */
class LogTagPrecheckTest {
    private val oplusTag = "KEYLOG_OplusKeyEventUtil"
    private val oplusMessage = "should not notify undefined keys in restrict listen mode"
    private val combinationTag = "KEYLOG_KeyCombinationManager"
    private val contextTag = "KEYLOG_PhoneWindowManagerExtImpl"
    private val snapCode = "KEYCODE_ACTION_BUTTON_CLICK"
    private val snapThread = "2666"
    private val keyboardThread = "2607"

    private fun line(time: String, tid: String, tag: String, message: String, uid: String = "1000", pid: String = "1873") =
        "10-18 $time ${uid.padStart(5)} ${pid.padStart(5)} ${tid.padStart(5)} I ${tag.padEnd(8)}: $message"

    private fun combinationMessage(down: Boolean, downTime: Long, eventTime: Long) =
        "down $down downTime $downTime action ${if (down) 0 else 1} count 0 " +
            "isDefaultDisplayInteractive true eventTime $eventTime mDownTimes: " +
            if (down) "{}" else "{780=$downTime}"

    private fun context(time: String, tid: String, code: String, down: Boolean) = line(time, tid, contextTag,
        "overrideInterceptKeyBeforeQueueing:KeyEvent { action=${if (down) "ACTION_DOWN" else "ACTION_UP"}, keyCode=$code, scanCode=0 }")

    private fun noise(time: String) = listOf(
        line(time, "3011", "ActivityManager", "Start proc 4242:com.example/u0a201 for service", uid = "system", pid = "1501"),
        line(time, "912", "SurfaceFlinger", "Display 0 refresh rate 120Hz", pid = "912"),
        line(time, "5120", "KEYLOG_InputDispatcher", "dispatch key to window", pid = "1501"),
        "--------- beginning of system",
    )

    /** The recorded Find X9 double press from KeyLearningReplayTest, as logcat writes it, with a keyboard on another thread. */
    private fun recordedDoublePress(): List<String> {
        fun edge(time: String, down: Boolean, downTime: Long, eventTime: Long, copiesAt: String) = listOf(
            context(time, snapThread, snapCode, down),
            line(time, snapThread, combinationTag, combinationMessage(down, downTime, eventTime)),
            line(copiesAt, snapThread, oplusTag, oplusMessage),
            line(copiesAt, snapThread, oplusTag, oplusMessage),
        ) + noise(copiesAt)
        fun keyboard(time: String, down: Boolean) = listOf(
            context(time, keyboardThread, "KEYCODE_A", down),
            line(time, keyboardThread, oplusTag, oplusMessage),
        )
        return noise("12:07:40.700") +
            edge("12:07:40.755", true, 42401336, 42401336, "12:07:40.756") +
            keyboard("12:07:40.800", true) +
            edge("12:07:40.845", false, 42401336, 42401430, "12:07:40.846") +
            keyboard("12:07:40.870", false) +
            edge("12:07:40.907", true, 42401492, 42401492, "12:07:40.907") +
            edge("12:07:41.017", false, 42401492, 42401601, "12:07:41.017") +
            noise("12:07:41.100")
    }

    /** Mirrors SnapEngine.onLogLine outside Teaching: what the gesture logic receives, in order. */
    private fun replay(binding: KeyBinding.Logged, lines: List<String>, precheck: Boolean): List<String> {
        val keys = LoggedKeyContext()
        val received = mutableListOf<String>()
        var timestamp = ""
        val edges = OplusKeyEdges(onDown = { received += "down $timestamp" }, onUp = { received += "up $timestamp" })
        for (raw in lines) {
            if (precheck && !mayCarryKeyLog(binding.signature, raw)) continue
            val parsed = parseLogLine(raw) ?: continue
            val sample = keys.sample(1, 0, parsed.uid, parsed.tid, parsed.tag, parsed.message, parsed.timestamp)
            if (!KeyMatching.matches(binding, sample)) continue
            timestamp = parsed.timestamp
            if (isKnownOplusKeyLine(parsed.uid, parsed.tag, parsed.message)) edges.accept(timestamp, sample.down)
            else received += "line $timestamp"
        }
        return received
    }

    @Test
    fun learnedOplusSignatureGivesTheSameEdgesWithThePrecheck() {
        val binding = KeyBinding.Logged(KeySignature(oplusTag, oplusMessage, "1000"), snapCode, null)
        val lines = recordedDoublePress()

        val withoutPrecheck = replay(binding, lines, precheck = false)

        assertEquals(
            listOf("down 10-18 12:07:40.756", "up 10-18 12:07:40.846", "down 10-18 12:07:40.907", "up 10-18 12:07:41.017"),
            withoutPrecheck,
        )
        assertEquals(withoutPrecheck, replay(binding, lines, precheck = true))
        assertTrue(lines.count { !mayCarryKeyLog(binding.signature, it) } >= lines.size / 2)
    }

    @Test
    fun learnedGenericSignatureGivesTheSameLinesWithThePrecheck() {
        val message = normalizeLogMessage(combinationMessage(true, 42401336, 42401336))
        val binding = KeyBinding.Logged(KeySignature(combinationTag, message, "1000"), null, null)
        val lines = recordedDoublePress()

        val withoutPrecheck = replay(binding, lines, precheck = false)

        assertEquals(listOf("line 10-18 12:07:40.755", "line 10-18 12:07:40.907"), withoutPrecheck)
        assertEquals(withoutPrecheck, replay(binding, lines, precheck = true))
    }

    @Test
    fun withoutALearnedSignatureNoLineIsSkipped() {
        assertTrue(recordedDoublePress().all { mayCarryKeyLog(null, it) })
    }
}
