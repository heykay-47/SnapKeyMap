package com.heykay.snapkeymap.ui

import com.heykay.snapkeymap.LogSource

/** Only a local reader makes Android show its device-logs pop-up. */
internal fun waitingForLogsText(source: LogSource?): String =
    if (source == LogSource.SHIZUKU) "Connecting through Shizuku…" else "Tap \"Allow\" on the pop-up."
