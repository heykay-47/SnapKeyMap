package com.heykay.snapkeymap

import org.junit.Assert.assertEquals
import org.junit.Test

class EnglishTextsTest {
    @Test
    fun labelsMatchTheNamesInBugReports() {
        val labels = Gesture.entries.map { it.englishName to it.title } +
            DeviceAction.entries.map { it.englishName to it.label } +
            RingerMode.entries.map { it.englishName to it.label } +
            VibrationPattern.entries.map { it.englishName to it.label }

        labels.forEach { (englishName, label) -> assertEquals(englishName, EnglishTexts.get(label)) }
    }

    @Test
    fun sectionsKeepTheirWording() {
        assertEquals(
            listOf("Phone", "Connections & settings", "Screen & navigation", "Music & video", "Open"),
            Section.entries.map { EnglishTexts.get(it.title) },
        )
    }

    @Test
    fun messagesKeepTheirWording() {
        mapOf(
            EnglishTexts.get(R.string.app_not_installed_any_more, "Maps") to "Maps isn't installed any more",
            EnglishTexts.get(R.string.no_app_can_do, "Camera") to "No app can do that: Camera",
            EnglishTexts.get(R.string.direct_dial_unsupported) to
                "Direct-dial shortcuts aren't supported. Use the dialer instead.",
            EnglishTexts.get(R.string.circle_to_search_unavailable) to
                "Circle to Search isn't available. Set Google as your digital assistant app.",
            EnglishTexts.get(R.string.service_needed) to "Turn on the SnapKey Map service first",
            EnglishTexts.get(R.string.flashlight_on) to "Flashlight on",
            EnglishTexts.get(R.string.flashlight_off) to "Flashlight off",
            EnglishTexts.get(R.string.flashlight_missing) to "This phone has no flashlight",
            EnglishTexts.get(R.string.flashlight_in_use) to "Flashlight isn't available while the camera is in use",
            EnglishTexts.get(R.string.switch_in_call) to "Not changed, because it could cut your call",
            EnglishTexts.get(R.string.switch_unlock, EnglishTexts.get(R.string.switch_shizuku_not_running)) to
                "Shizuku isn't running, so this opens settings instead. Unlock the phone to see them.",
            EnglishTexts.get(R.string.dnd_on) to "Do Not Disturb on",
            EnglishTexts.get(R.string.dnd_off) to "Do Not Disturb off",
            EnglishTexts.get(R.string.dnd_not_ours) to
                "SnapKey Map can't turn off Do Not Disturb that something else turned on",
            EnglishTexts.get(R.string.dnd_access_to_change) to "Allow SnapKey Map to change Do Not Disturb",
            EnglishTexts.get(R.string.dnd_access_to_use_silent) to "Allow Do Not Disturb access to use Silent",
            EnglishTexts.get(R.string.dnd_access_to_leave_silent) to "Allow Do Not Disturb access to leave Silent",
            EnglishTexts.get(R.string.ringer_silent_with_dnd) to "Silent · Do Not Disturb on",
            EnglishTexts.get(R.string.failure_camera_in_use, "Couldn't run Camera") to
                "Couldn't run Camera. The camera is in use or turned off.",
            EnglishTexts.get(R.string.notification_channel_name) to "Snap Key status",
            EnglishTexts.get(R.string.notification_channel_description) to
                "Tells you when the Snap Key needs to be turned back on, for example after a restart.",
            EnglishTexts.get(R.string.notification_paused_title) to "Snap Key is paused",
            EnglishTexts.get(R.string.notification_paused_text) to "Tap to turn it back on.",
        ).forEach { (actual, expected) -> assertEquals(expected, actual) }
    }
}
