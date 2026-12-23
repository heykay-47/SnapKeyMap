package com.heykay.snapkeymap.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.heykay.snapkeymap.SnapEngine
import com.heykay.snapkeymap.TeachingHandle
import com.heykay.snapkeymap.TeachingSession
import com.heykay.snapkeymap.TeachingState
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

internal data class LearnPrompt(val prompt: String, val detail: String)

private val HANDS_OFF = LearnPrompt("Hands off", "Don't touch the phone for a moment…")
private val DIFFERENT_KEY = LearnPrompt(
    "Press a different key once, then release it",
    "A volume key is recommended. Do not touch the Snap Key.",
)
private val SETTLING = LearnPrompt("Hands off", "Checking the last events…")

/** True while leaving the app would throw away something the user did. A failed run has nothing left to lose. */
internal val TeachingState?.losesProgressOnLeave: Boolean
    get() = when (this) {
        null, TeachingState.Closed, is TeachingState.Failed -> false
        TeachingState.Capturing, is TeachingState.Candidate, is TeachingState.Checking,
        is TeachingState.Ready, is TeachingState.SaveFailed -> true
    }

/** The timed steps of teaching. It outlives the activity's recreation, so rotating the phone doesn't stop a run. */
internal class TeachingRun : ViewModel() {
    var handle by mutableStateOf<TeachingHandle?>(null)
        private set
    var prompt by mutableStateOf(HANDS_OFF)
        private set
    // Written every 50 ms but read only when the bar draws, so the screen recomposes only when the text changes.
    var progress by mutableFloatStateOf(0f)
        private set
    private var steps: Job? = null

    fun start() {
        prompt = HANDS_OFF
        progress = 0f
        val owner = SnapEngine.beginTeaching()
        handle = owner
        steps?.cancel()
        steps = viewModelScope.launch { capture(owner) }
    }

    fun checkDifferentKey() {
        val owner = handle ?: return
        prompt = DIFFERENT_KEY
        progress = 0f
        SnapEngine.checkDifferentKey(owner)
        val checking = SnapEngine.teaching.value as? TeachingState.Checking ?: return
        steps?.cancel()
        steps = viewModelScope.launch { check(owner, checking.startedAtMs) }
    }

    fun save(): Boolean = handle?.let(SnapEngine::saveTeaching) == true

    fun cancel() {
        steps?.cancel()
        handle?.let(SnapEngine::cancelTeaching)
        handle = null
    }

    private suspend fun capture(owner: TeachingHandle) {
        val baseline = phase(HANDS_OFF, 5000)
        SnapEngine.markKeyReleased(owner)
        val taps = (1..3).map { round ->
            val window = phase(LearnPrompt("Press the Snap Key once", "Press $round of 3"), 3000)
            phase(LearnPrompt("Let go", "Get ready for the next one…"), 1000)
            window
        }
        val hold = phase(LearnPrompt("Now press and hold it", "Keep holding until the bar is full"), 3500)
        SnapEngine.captureTeaching(owner, baseline, taps, hold)
    }

    private suspend fun phase(shown: LearnPrompt, millis: Long): LongRange {
        val start = SnapEngine.now()
        while (true) {
            val elapsed = SnapEngine.now() - start
            if (elapsed >= millis) break
            prompt = shown
            progress = elapsed / millis.toFloat()
            delay(50)
        }
        return start..SnapEngine.now()
    }

    private suspend fun check(owner: TeachingHandle, start: Long) {
        val duration = TeachingSession.CHECK_MS + TeachingSession.SETTLE_MS
        while (true) {
            val elapsed = SnapEngine.now() - start
            if (elapsed >= duration) break
            prompt = if (elapsed < TeachingSession.CHECK_MS) DIFFERENT_KEY else SETTLING
            progress = (elapsed / duration.toFloat()).coerceIn(0f, 1f)
            delay(50)
        }
        SnapEngine.finishDifferentKeyCheck(owner)
    }
}
