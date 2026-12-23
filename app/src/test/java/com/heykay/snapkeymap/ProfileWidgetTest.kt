package com.heykay.snapkeymap

import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ProfileWidgetTest {
    private val nights = ProfileSchedule("night", 22 * 60, 7 * 60)
    private val config = Config(
        profiles = listOf("work" to "Work", "night" to "Night", "home" to "Home").map { (id, name) -> Profile(id, name, emptyMap()) },
        schedule = nights,
    )
    private val unscheduled = config.withScheduleOn(false)
    private val allDay = config.copy(schedule = nights.copy(startMinute = 60, endMinute = 60))

    private fun at(time: String) = ZonedDateTime.parse("2026-12-23T$time:00+05:30[Asia/Kolkata]")
    private fun content(config: Config, time: String) =
        config.widgetContent(at(time), EnglishTexts) { "%02d:%02d".format(it / 60, it % 60) }
    private fun check(name: String, note: String, tap: WidgetTap, config: Config, time: String) {
        val content = content(config, time)
        assertEquals(Triple(name, note, tap), Triple(content.name, content.note, content.tap))
    }

    @Test
    fun withoutAScheduleATapGoesThroughTheProfiles() {
        check("Work", "Active Profile", WidgetTap.SWITCH, unscheduled, "23:00")
        val taps = generateSequence(unscheduled) { it.afterWidgetTap(0) }.take(4).map { content(it, "23:00").name }
        assertEquals(listOf("Work", "Night", "Home", "Work"), taps.toList())
    }

    @Test
    fun theScheduledProfileShowsWithItsEndOverMidnight() {
        check("Work", "Until 22:00", WidgetTap.SWITCH, config, "21:59")
        for (time in listOf("22:00", "00:00", "06:59")) check("Night", "Until 07:00", WidgetTap.OPEN_HOME, config, time)
        check("Work", "Until 22:00", WidgetTap.SWITCH, config, "07:00")
        check("Night", "All day", WidgetTap.OPEN_HOME, allDay, "12:00")
    }

    @Test
    fun aTapWhileAScheduleAppliesChangesNothing() {
        assertEquals(config, config.afterWidgetTap(23 * 60))
        assertEquals("Also when the widget still shows the time before", config, config.afterWidgetTap(22 * 60))
        assertEquals("night", config.afterWidgetTap(12 * 60).activeProfileId)
    }

    @Test
    fun aScheduleForTheActiveProfileStillDecidesWhatATapDoes() {
        val same = config.withActiveProfile("night")
        check("Night", "Active Profile", WidgetTap.OPEN_HOME, same, "23:00")
        check("Night", "Active Profile", WidgetTap.SWITCH, same, "12:00")
        assertNull(same.nextProfileChange(at("12:00")))
        assertEquals(at("22:00"), same.nextWidgetChange(at("12:00")))
    }

    @Test
    fun oneProfileOpensTheProfilesPage() {
        check("Default", "Active Profile", WidgetTap.OPEN_PROFILES, Config(), "12:00")
        assertEquals(Config(), Config().afterWidgetTap(0))
    }

    @Test
    fun turnedOffShowsAndATapStillSwitchesOnlyTheProfile() {
        check("Work", "Turned off", WidgetTap.SWITCH, unscheduled.copy(enabled = false), "12:00")
        check("Night", "Turned off · until 07:00", WidgetTap.OPEN_HOME, config.copy(enabled = false), "23:00")
        assertEquals(
            unscheduled.copy(enabled = false, activeProfileId = "night"), unscheduled.copy(enabled = false).afterWidgetTap(0),
        )
    }

    @Test
    fun renamingAndDeletingShowAtOnce() {
        check("Office", "Active Profile", WidgetTap.SWITCH, unscheduled.withProfileName("work", "Office"), "12:00")
        check("Night", "Active Profile", WidgetTap.SWITCH, unscheduled.withoutProfile("work"), "12:00")
        check("Work", "Active Profile", WidgetTap.SWITCH, config.withoutProfile("night"), "23:00")
        assertNotEquals(
            "TalkBack names the next one", content(unscheduled, "12:00"),
            content(unscheduled.withProfileName("night", "Sleep"), "12:00"),
        )
    }

    @Test
    fun otherSettingsAndMinutesNeedNoUpdate() {
        assertEquals(content(config, "12:00"), content(config.copy(holdMs = 900), "12:01"))
    }

    @Test
    fun theNextChangeIsNullWithoutAScheduleThatStartsOrEnds() {
        for (settings in listOf(Config(), unscheduled, allDay)) assertNull(settings.nextWidgetChange(at("12:00")))
        assertEquals(at("22:00"), config.nextWidgetChange(at("12:00")))
    }

    @Test
    fun talkBackHearsTheProfileAndWhatATapDoes() {
        assertEquals(
            "SnapKey Map Profile: Work. Until 22:00. Tap to switch to Night.", content(config, "12:00").description,
        )
        assertEquals(
            "SnapKey Map Profile: Night. Until 07:00. Set by the schedule. Tap to open SnapKey Map.",
            content(config, "23:00").description,
        )
        assertEquals(
            "SnapKey Map Profile: Default. Active Profile. Tap to open Profiles, where you can add another.",
            content(Config(), "12:00").description,
        )
    }
}
