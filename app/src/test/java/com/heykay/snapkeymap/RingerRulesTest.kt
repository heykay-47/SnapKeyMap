package com.heykay.snapkeymap

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RingerRulesTest {
    private val ringVibrateSilent = SnapAction.Ringer(RingerMode.entries.toList())
    private val ringVibrate = SnapAction.Ringer(listOf(RingerMode.RING, RingerMode.VIBRATE))

    @Test
    fun nativeSilentNeedsShizukuAndAndroid15() {
        assertTrue(nativeSilentAvailable(sdk = 35, shizukuReady = true))
        assertTrue(nativeSilentAvailable(sdk = 36, shizukuReady = true))
        assertFalse(nativeSilentAvailable(sdk = 34, shizukuReady = true))
        assertFalse(nativeSilentAvailable(sdk = 35, shizukuReady = false))
    }

    @Test
    fun leavingSilentWithoutDndAccessAsksForAccess() {
        assertEquals(FallbackRinger.NeedsAccess, fallbackRinger(ringVibrateSilent, RingerMode.SILENT, canSilence = false))
        assertEquals(FallbackRinger.NeedsAccess, fallbackRinger(ringVibrate, RingerMode.SILENT, canSilence = false))
    }

    @Test
    fun leavingSilentWithDndAccessMovesOn() {
        assertEquals(
            FallbackRinger.Change(RingerMode.RING, skippedSilent = false),
            fallbackRinger(ringVibrateSilent, RingerMode.SILENT, canSilence = true),
        )
    }

    @Test
    fun enteringSilentWithoutDndAccessSkipsIt() {
        assertEquals(
            FallbackRinger.Change(RingerMode.RING, skippedSilent = true),
            fallbackRinger(ringVibrateSilent, RingerMode.VIBRATE, canSilence = false),
        )
        assertEquals(
            FallbackRinger.Change(RingerMode.SILENT, skippedSilent = false),
            fallbackRinger(ringVibrateSilent, RingerMode.VIBRATE, canSilence = true),
        )
    }

    @Test
    fun failureMessagesNameTheActionWithoutRawExceptionText() {
        assertEquals(
            "Couldn't run Flashlight on / off. Android didn't allow it.",
            failureMessage(EnglishTexts, EnglishTexts.get(R.string.run_action_failed, "Flashlight on / off"), SecurityException("uid 10234 lacks android.permission.X")),
        )
        assertEquals(
            "Couldn't change the ringer mode",
            failureMessage(EnglishTexts, EnglishTexts.get(R.string.change_ringer_failed), IllegalStateException("java.io.IOException: binder died")),
        )
    }
}
