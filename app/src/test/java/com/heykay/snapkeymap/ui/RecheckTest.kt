package com.heykay.snapkeymap.ui

import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.consumeAsFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.Assert.assertEquals
import org.junit.Test

class RecheckTest {
    private val signals = Channel<Unit>(Channel.UNLIMITED)
    private var granted = false
    private var reads = 0

    private fun checks(pollMs: Long, needsPoll: (Boolean) -> Boolean) =
        recheck(signals.consumeAsFlow(), pollMs, { reads++; granted }, needsPoll)

    @Test fun findsAnUnannouncedGrantAndThenStopsReading() = runBlocking<Unit> {
        withTimeoutOrNull(300) {
            checks(pollMs = 1, needsPoll = { !it }).collect {
                if (reads == 3) granted = true
            }
        }
        assertEquals(4, reads)
    }

    @Test fun readsOnceWhenNothingIsMissingAndNothingChanges() = runBlocking<Unit> {
        withTimeoutOrNull(100) { checks(pollMs = 1, needsPoll = { false }).collect {} }
        assertEquals(1, reads)
    }

    @Test fun aSignalShowsAChangeWithoutPolling() = runBlocking {
        val seen = withTimeout(5_000) {
            checks(pollMs = 60_000, needsPoll = { false }).onEach {
                granted = true
                signals.trySend(Unit)
            }.take(2).toList()
        }
        assertEquals(listOf(false, true), seen)
    }

    @Test fun aSignalDoesNotWaitForTheNextPoll() = runBlocking {
        signals.trySend(Unit)
        val seen = withTimeout(5_000) {
            checks(pollMs = 60_000, needsPoll = { true }).take(2).toList()
        }
        assertEquals(2, seen.size)
    }

    @Test fun aChangeAnnouncedDuringAReadIsReadAgain() = runBlocking {
        val seen = withTimeout(5_000) {
            recheck(
                signals.consumeAsFlow(), 60_000,
                read = {
                    val before = granted
                    if (!before) {
                        granted = true
                        signals.trySend(Unit)
                        delay(20)
                    }
                    before
                },
                needsPoll = { false },
            ).first { it }
        }
        assertEquals(true, seen)
    }
}
