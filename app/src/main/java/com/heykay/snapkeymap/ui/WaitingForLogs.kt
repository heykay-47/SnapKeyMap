package com.heykay.snapkeymap.ui

import androidx.annotation.StringRes
import com.heykay.snapkeymap.LogSource
import com.heykay.snapkeymap.R

/** Only a local reader makes Android show its device-logs pop-up. */
@StringRes
internal fun waitingForLogsText(source: LogSource?): Int =
    if (source == LogSource.SHIZUKU) R.string.waiting_for_shizuku_logs else R.string.waiting_for_log_consent
