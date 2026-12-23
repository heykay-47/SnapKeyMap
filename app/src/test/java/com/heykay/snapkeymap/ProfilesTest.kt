package com.heykay.snapkeymap

import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProfilesTest {
    private val flashlight = SnapAction.Device(DeviceAction.FLASHLIGHT)
    private val camera = SnapAction.Device(DeviceAction.CAMERA)
    private val work = Profile("work", "Work", mapOf(Gesture.SINGLE to camera, Gesture.DOUBLE to flashlight))
    private val night = Profile("night", "Night", mapOf(Gesture.SINGLE to flashlight))
    private val home = Profile("home", "Home", emptyMap())
    private val nights = ProfileSchedule("night", 22 * 60, 7 * 60)
    private val config = Config(profiles = listOf(work, night, home), schedule = nights)

    private fun at(time: String, zone: String = "Asia/Kolkata") =
        ZonedDateTime.parse("$time[$zone]", java.time.format.DateTimeFormatter.ISO_ZONED_DATE_TIME)

    private fun india(time: String) = at("2026-12-23T$time+05:30")

    private fun stored(change: (Config) -> Config): Config {
        val prefs = FakePreferences()
        val store = ConfigStore(prefs) { false }
        store.update(change)
        assertEquals(store.config.value, ConfigStore(prefs) { false }.config.value)
        return store.config.value
    }

    @Test
    fun aNewProfileIsACopyOfTheActiveOneAndChangesNothingElse() {
        val added = stored { config.withNewProfile("new", "  Gym ") }
        assertEquals(Profile("new", "Gym", work.actions), added.profiles.last())
        assertEquals("work", added.activeProfileId)
        assertEquals(nights, added.schedule)

        val edited = added.withAction(Gesture.SINGLE, null, ActionPlace.InProfile("new"))
        assertEquals(camera, edited.action(Gesture.SINGLE))
        assertEquals(SnapAction.NoAction, edited.actionAt(Gesture.SINGLE, ActionPlace.InProfile("new")))
    }

    @Test
    fun thereAreAtMostTwentyProfiles() {
        val full = (1..30).fold(Config()) { all, n -> all.withNewProfile("p$n", "Profile $n") }
        assertEquals(20, full.profiles.size)
        assertEquals("Profile 19", full.profiles.last().name)
        assertEquals(full.profiles, stored { full }.profiles)
        assertEquals(19, full.withoutProfile("p1").profiles.size)
    }

    @Test
    fun aNameHasAtMostFortyCharactersAndIsUsedOnce() {
        assertNull(config.profileNameError("a".repeat(40)))
        assertNull(config.profileNameError(" " + "a".repeat(40) + " "))
        assertEquals(R.string.profile_name_too_long, config.profileNameError("a".repeat(41)))
        assertEquals(R.string.profile_name_taken, config.profileNameError(" night "))
        assertEquals("Only invisible characters count as empty", "", withoutControls(" \u0001\n"))
        assertNull("Its own name", config.profileNameError("NIGHT", "night"))
        assertEquals(R.string.profile_name_taken, config.profileNameError("Work", "night"))
    }

    @Test
    fun renamingChangesOnlyTheName() {
        val renamed = stored { config.withProfileName("night", "Sleep\n") }
        assertEquals(listOf("Work", "Sleep", "Home"), renamed.profiles.map { it.name })
        assertEquals(nights, renamed.schedule)
    }

    @Test
    fun deletingLeavesAValidActiveProfileAndSchedule() {
        val withoutHome = stored { config.withoutProfile("home") }
        assertEquals("work" to nights, withoutHome.activeProfileId to withoutHome.schedule)

        val withoutActive = stored { config.withoutProfile("work") }
        assertEquals("night", withoutActive.activeProfileId)
        assertEquals("night", config.activeAfterDeleting("work")?.id)
        assertEquals(nights, withoutActive.schedule)

        val withoutScheduled = stored { config.withoutProfile("night") }
        assertEquals("work" to null, withoutScheduled.activeProfileId to withoutScheduled.schedule)
        assertEquals("work", config.activeAfterDeleting("night")?.id)
    }

    @Test
    fun theLastProfileStaysAndHasNoSchedule() {
        val last = stored { config.withoutProfile("home").withoutProfile("work") }
        assertEquals(listOf("night"), last.profiles.map { it.id })
        assertNull("It would have nothing to take over from", last.schedule)
        assertEquals(last, last.withoutProfile("night"))
        assertNull(last.activeAfterDeleting("night"))
    }

    @Test
    fun switchingGoesThroughEveryProfileAndIgnoresAMissingOne() {
        assertEquals(listOf("night", "home", "work"), generateSequence(config) { it.withActiveProfile(it.nextProfile().id) }
            .drop(1).take(3).map { it.activeProfileId }.toList())
        assertEquals("work", config.withActiveProfile("gone").activeProfileId)
        assertEquals(Config().activeProfile, Config().nextProfile())
    }

    @Test
    fun aScheduledProfileNeverRunsTheActiveOnesAction() {
        val context = PressContext(screenOn = true, locked = false, foregroundApp = null, minuteOfDay = 0)
        val saved = stored { config }
        assertEquals(
            Resolution.Run(SnapAction.NoAction, ActionSource.SCHEDULED_PROFILE), saved.resolve(Gesture.DOUBLE, context),
        )
        assertEquals(Resolution.Run(flashlight, ActionSource.SCHEDULED_PROFILE), saved.resolve(Gesture.SINGLE, context))
        assertTrue("A press doesn't wait for the other Profile's Double press", !saved.listensFor(Gesture.DOUBLE, context))
        val off = stored { config.withScheduleOn(false) }
        assertEquals(Resolution.Run(flashlight, ActionSource.ACTIVE_PROFILE), off.resolve(Gesture.DOUBLE, context))
    }

    @Test
    fun flashlightBrightnessAndBroadcastsWorkInEveryProfile() {
        val bright = SnapAction.Flashlight(50)
        val broadcast = SnapAction.SendBroadcast(
            "com.example.LIGHTS_ON", SnapAction.SendBroadcast.App("com.example.automation", "Automation"),
        )
        val everywhere = config.profiles.fold(config) { all, profile ->
            val place = ActionPlace.InProfile(profile.id)
            all.withAction(Gesture.SINGLE, bright, place).withAction(Gesture.DOUBLE, broadcast, place)
        }
        val saved = stored { everywhere }
        val restored = (parseBackup(backupToJson(saved)) as BackupResult.Ok).backup.applyTo(Config())
        for (settings in listOf(saved, restored)) for (profile in settings.profiles) {
            val active = settings.withActiveProfile(profile.id)
            // Noon is outside the schedule. At midnight, Night is in use whichever Profile is active.
            listOf(12 * 60 to ActionSource.ACTIVE_PROFILE, 0 to ActionSource.SCHEDULED_PROFILE).forEach { (minute, source) ->
                val context = PressContext(screenOn = true, locked = false, foregroundApp = null, minuteOfDay = minute)
                assertEquals(profile.id, Resolution.Run(bright, source), active.resolve(Gesture.SINGLE, context))
                assertEquals(profile.id, Resolution.Run(broadcast, source), active.resolve(Gesture.DOUBLE, context))
            }
        }
        assertEquals(bright, saved.sameInEveryProfile(Gesture.SINGLE))
        val dimmer = saved.withAction(Gesture.SINGLE, SnapAction.Flashlight(20), ActionPlace.InProfile("home"))
        assertNull("Another brightness is another Action", dimmer.sameInEveryProfile(Gesture.SINGLE))
        val copy = saved.withNewProfile("copy", "Copy").profiles.last()
        assertEquals(listOf(bright, broadcast), listOf(copy.actions[Gesture.SINGLE], copy.actions[Gesture.DOUBLE]))
    }

    @Test
    fun turningTheScheduleOffKeepsItsProfileAndTimes() {
        val early = config.copy(schedule = nights.copy(profileId = "home", startMinute = 60))
        val off = stored { early.withScheduleOn(false) }
        assertEquals("work", off.profileInUse(120).id)
        assertEquals(early.schedule, off.withScheduleOn(true).schedule)
        assertEquals(nights, config.copy(schedule = null).withScheduleOn(true).schedule)
    }

    @Test
    fun theProfileInUseFollowsTheScheduleAndNotTheSwitch() {
        assertEquals("night", config.profileInUse(23 * 60).id)
        assertEquals("night", config.withActiveProfile("home").profileInUse(23 * 60).id)
        assertEquals("home", config.withActiveProfile("home").profileInUse(7 * 60).id)
    }

    @Test
    fun theNextChangeIsTheNextStartOrEnd() {
        listOf(
            "21:59:59" to "2026-12-23T22:00",
            "22:00:00" to "2026-12-24T07:00",
            "22:00:30" to "2026-12-24T07:00",
            "00:00:00" to "2026-12-23T07:00",
            "06:59:59" to "2026-12-23T07:00",
            "07:00:00" to "2026-12-23T22:00",
        ).forEach { (now, change) ->
            assertEquals(now, at("$change:00+05:30"), config.nextProfileChange(india(now)))
        }
    }

    @Test
    fun nothingChangesWithoutAnotherProfileToSwitchTo() {
        val now = india("12:00:00")
        listOf(
            "no schedule" to config.copy(schedule = null),
            "off" to config.withScheduleOn(false),
            "all day" to config.copy(schedule = nights.copy(startMinute = 60, endMinute = 60)),
            "already active" to config.withActiveProfile("night"),
        ).forEach { (name, settings) -> assertNull(name, settings.nextProfileChange(now)) }
        assertEquals("night", config.copy(schedule = nights.copy(startMinute = 60, endMinute = 60)).profileInUse(60).id)
    }

    @Test
    fun theNextChangeAgreesWithThePressWhenTheClockShifts() {
        fun berlin(time: String) = at(time, "Europe/Berlin")
        fun change(start: Int, end: Int, now: String) =
            config.copy(schedule = ProfileSchedule("night", start, end)).nextProfileChange(berlin(now))

        // 29 March 2026: 02:00 becomes 03:00. A start at 02:30 comes at 03:00, and a short schedule is skipped that day.
        val spring = "2026-03-29T01:00:00+01:00"
        assertEquals(berlin("2026-03-29T03:00:00+02:00"), change(150, 420, spring))
        assertEquals(berlin("2026-03-30T02:15:00+02:00"), change(135, 165, spring))
        assertEquals("The night is an hour shorter", berlin("2026-03-29T07:00:00+02:00"), change(1320, 420, spring))
        // 25 October 2026: 03:00 becomes 02:00, so 02:30 comes twice.
        assertEquals(berlin("2026-10-25T02:30:00+02:00"), change(1320, 150, "2026-10-25T01:00:00+02:00"))
        assertEquals(berlin("2026-10-25T02:00:00+01:00"), change(1320, 150, "2026-10-25T02:40:00+02:00"))
        assertEquals(berlin("2026-10-25T02:30:00+01:00"), change(1320, 150, "2026-10-25T02:00:00+01:00"))
    }

    @Test
    fun theNextChangeFollowsTheTimeZone() {
        val now = india("23:00:00")
        assertEquals(at("2026-12-24T07:00:00+05:30"), config.nextProfileChange(now))
        // 23:00 in India is 17:30 in London.
        val london = now.withZoneSameInstant(ZoneId.of("Europe/London"))
        assertEquals("work", config.profileInUse(london.minuteOfDay).id)
        assertEquals(at("2026-12-23T22:00:00Z", "Europe/London"), config.nextProfileChange(london))
    }

    @Test
    fun theNoteSaysWhichProfileIsInUseAndUntilWhen() {
        fun note(settings: Config, time: String) =
            settings.scheduleNote(india(time), EnglishTexts) { "%02d:%02d".format(it / 60, it % 60) }

        assertEquals("Night takes over at 22:00.", note(config, "21:59:00"))
        assertEquals("Night is in use until 07:00 because of its schedule. After that, Work is used.", note(config, "22:00:00"))
        assertEquals(
            "Night is in use until 07:00 because of its schedule. After that, Home is used.",
            note(config.withActiveProfile("home"), "06:59:00"),
        )
        assertEquals("Night takes over at 22:00.", note(config, "07:00:00"))
        val same = config.withActiveProfile("night")
        assertEquals("Night is also the active Profile, so it stays in use when its schedule ends at 07:00.", note(same, "23:00:00"))
        assertNull(note(same, "12:00:00"))
        val allDay = config.copy(schedule = nights.copy(startMinute = 0, endMinute = 0))
        assertEquals(
            "Night is in use all day because of its schedule. Work is used only while the schedule is off.",
            note(allDay, "12:00:00"),
        )
        assertNull(note(allDay.withActiveProfile("night"), "12:00:00"))
        assertNull(note(config.withScheduleOn(false), "23:00:00"))
        assertNull(note(Config(), "23:00:00"))
    }

    @Test
    fun theSummaryNamesTheScheduledProfileAndItsTimes() {
        fun summary(settings: Config) = settings.scheduleSummary(EnglishTexts) { "$it" }
        assertEquals("Night, 1320 to 420", summary(config))
        assertEquals("Night, all day", summary(config.copy(schedule = nights.copy(endMinute = 1320))))
        assertEquals("Off", summary(config.withScheduleOn(false)))
        assertEquals("Off", summary(Config()))
    }

    @Test
    fun theSameActionIsNamedOnlyWhenEveryProfileHasIt() {
        assertNull(config.sameInEveryProfile(Gesture.SINGLE))
        assertEquals(SnapAction.NoAction, config.sameInEveryProfile(Gesture.TRIPLE))
        assertEquals(flashlight, Config().withNewProfile("b", "B").sameInEveryProfile(Gesture.SINGLE))
    }

    @Test
    fun version13SettingsBecomeOneProfileNamedDefault() {
        val migrated = ConfigStore(FakePreferences(mapOf(
            "setup_complete" to true, "action_SINGLE" to camera.toJson(), "action_DOUBLE" to flashlight.toJson(),
        ))) { false }.config.value
        assertEquals("Default", migrated.profiles.single().name)
        assertEquals(migrated.profiles.single(), migrated.activeProfile)
        assertEquals(camera, migrated.action(Gesture.SINGLE))
        assertNull(migrated.schedule)
        assertNull(migrated.scheduleNote(india("23:00:00"), EnglishTexts) { "$it" })
    }
}
