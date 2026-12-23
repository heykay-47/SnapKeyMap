package com.heykay.snapkeymap.ui

import com.heykay.snapkeymap.EnglishTexts
import com.heykay.snapkeymap.LogSource
import org.junit.Assert.assertEquals
import org.junit.Test

class WaitingForLogsTest {
    @Test fun onlyTheLocalReaderAsksTheUserToTapAllow() {
        assertEquals("Connecting through Shizuku…", EnglishTexts.get(waitingForLogsText(LogSource.SHIZUKU)))
        assertEquals("Tap \"Allow\" on the pop-up.", EnglishTexts.get(waitingForLogsText(LogSource.LOCAL)))
    }
}
