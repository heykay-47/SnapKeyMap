package com.heykay.snapkeymap

import java.io.IOException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Test

class ShizukuReconnectTest {
    private val connected = CompletableDeferred<String>()
    private var binds = 0
    private var disconnects = 0

    private fun command(timeoutMs: Long = 5_000, bind: () -> Unit = {}): String = runBlocking {
        awaitOrBind(connected, timeoutMs, bind = { binds++; bind() }, disconnect = { disconnects++ })
    }

    private fun commandThatTimesOut() {
        assertThrows(IOException::class.java) { command(timeoutMs = 20) }
    }

    @Test
    fun aCommandBindsAgainAfterABindThatNeverAnswered() {
        commandThatTimesOut()
        assertEquals("helper", command { connected.complete("helper") })
        assertEquals(2, binds)
        assertEquals(0, disconnects)
    }

    @Test
    fun theNextCommandUsesASlowStart() {
        commandThatTimesOut()
        connected.complete("helper")
        assertEquals("helper", command())
        assertEquals(1, binds)
        assertEquals(0, disconnects)
    }

    @Test
    fun aBindThatThrowsDisconnects() {
        val stopped = IllegalStateException("binder haven't been received")
        assertSame(stopped, assertThrows(IllegalStateException::class.java) { command { throw stopped } })
        assertEquals(1, disconnects)
    }

    @Test
    fun aSecondBindThatThrowsDisconnects() {
        commandThatTimesOut()
        assertThrows(IllegalStateException::class.java) { command { error("Shizuku stopped") } }
        assertEquals(1, disconnects)
    }
}
