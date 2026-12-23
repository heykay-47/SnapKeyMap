package com.heykay.snapkeymap.ui

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.text.format.DateFormat
import android.widget.Toast
import com.heykay.snapkeymap.Config
import com.heykay.snapkeymap.R
import com.heykay.snapkeymap.SnapEngine
import com.heykay.snapkeymap.bugReportUrl
import com.heykay.snapkeymap.buildReport
import com.heykay.snapkeymap.detections
import com.heykay.snapkeymap.gatherReportInfo
import java.util.Date

internal fun Context.copyBugReport(config: Config, precise: Boolean) {
    val info = gatherReportInfo(this, config, precise)
    val clockNow = System.currentTimeMillis()
    val sinceBootNow = SnapEngine.now()
    val secondsFormat = java.text.DateFormat.getTimeInstance(java.text.DateFormat.MEDIUM)
    val report = buildReport(info, config, SnapEngine.presses.value.detections()) {
        secondsFormat.format(Date(pressClockTime(it, clockNow, sinceBootNow)))
    }
    getSystemService(ClipboardManager::class.java)
        .setPrimaryClip(ClipData.newPlainText(getString(R.string.report_clip_label), report))
    if (Build.VERSION.SDK_INT < 33) Toast.makeText(this, R.string.report_copied, Toast.LENGTH_SHORT).show()
}

internal fun Context.openBugForm(config: Config, precise: Boolean) {
    val info = gatherReportInfo(this, config, precise)
    val clockNow = System.currentTimeMillis()
    val sinceBootNow = SnapEngine.now()
    val timeFormat = DateFormat.getTimeFormat(this)
    val url = bugReportUrl(info, config, SnapEngine.presses.value.detections().lastOrNull()) {
        timeFormat.format(Date(pressClockTime(it, clockNow, sinceBootNow)))
    }
    try {
        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(this, R.string.no_browser_for_bug_form, Toast.LENGTH_SHORT).show()
    }
}
