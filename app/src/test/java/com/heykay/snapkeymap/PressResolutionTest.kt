package com.heykay.snapkeymap

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PressResolutionTest {
    private fun link(name: String) = SnapAction.OpenLink("https://example.com/$name")
    private fun only(gesture: Gesture, name: String) = mapOf<Gesture, SnapAction>(gesture to link(name))

    private val camera = "com.example.camera"
    private val paused = "com.example.paused"
    private val noon = 12 * 60
    private val midnight = 0
    private val everything = Config(
        profiles = listOf(
            Profile("default", "Default", only(Gesture.SINGLE, "active")),
            Profile("night", "Night", only(Gesture.SINGLE, "scheduled")),
        ),
        schedule = ProfileSchedule("night", 22 * 60, 7 * 60),
        lockScreenActions = only(Gesture.SINGLE, "lock"),
        screenOffActions = only(Gesture.SINGLE, "off"),
        appRules = mapOf(camera to AppRule.Use(only(Gesture.SINGLE, "app")), paused to AppRule.Pause),
    )
    private val inUse = PressContext(screenOn = true, locked = false, foregroundApp = null, minuteOfDay = noon)

    private fun run(name: String, source: ActionSource) = Resolution.Run(link(name), source)

    @Test
    fun theFirstSettingThatAppliesDecides() {
        listOf(
            inUse.copy(screenOn = false, locked = true, foregroundApp = camera, minuteOfDay = midnight) to
                run("off", ActionSource.SCREEN_OFF),
            inUse.copy(screenOn = false, foregroundApp = paused) to run("off", ActionSource.SCREEN_OFF),
            inUse.copy(locked = true, foregroundApp = camera, minuteOfDay = midnight) to run("lock", ActionSource.LOCK_SCREEN),
            inUse.copy(locked = true, foregroundApp = paused) to run("lock", ActionSource.LOCK_SCREEN),
            inUse.copy(foregroundApp = camera, minuteOfDay = midnight) to run("app", ActionSource.APP_RULE),
            inUse.copy(foregroundApp = paused, minuteOfDay = midnight) to Resolution.Paused,
            inUse.copy(foregroundApp = "com.example.other", minuteOfDay = midnight) to
                run("scheduled", ActionSource.SCHEDULED_PROFILE),
            inUse to run("active", ActionSource.ACTIVE_PROFILE),
        ).forEach { (context, expected) ->
            assertEquals("$context", expected, everything.resolve(Gesture.SINGLE, context))
        }
    }

    @Test
    fun aGestureWithoutAnEntryFallsThroughToTheNextSetting() {
        val everywhere = inUse.copy(screenOn = false, locked = true, foregroundApp = camera, minuteOfDay = midnight)
        val steps = listOf<Pair<(Config) -> Config, Resolution>>(
            { it: Config -> it.copy(screenOffActions = emptyMap()) } to run("lock", ActionSource.LOCK_SCREEN),
            { it: Config -> it.copy(lockScreenActions = emptyMap()) } to run("app", ActionSource.APP_RULE),
            { it: Config -> it.copy(appRules = mapOf(camera to AppRule.Use(emptyMap()))) } to
                run("scheduled", ActionSource.SCHEDULED_PROFILE),
            { it: Config -> it.copy(profiles = it.profiles.map { p -> if (p.id == "night") p.copy(actions = emptyMap()) else p }) } to
                run("active", ActionSource.ACTIVE_PROFILE),
            { it: Config -> it.withActions(emptyMap()) } to Resolution.Run(SnapAction.NoAction, ActionSource.ACTIVE_PROFILE),
        )
        steps.fold(everything) { config, (remove, expected) ->
            remove(config).also { assertEquals(expected, it.resolve(Gesture.SINGLE, everywhere)) }
        }
    }

    @Test
    fun doNothingIsAnEntryAndDoesNotFallThrough() {
        val config = everything.copy(lockScreenActions = mapOf(Gesture.SINGLE to SnapAction.NoAction))
        assertEquals(
            Resolution.Run(SnapAction.NoAction, ActionSource.LOCK_SCREEN),
            config.resolve(Gesture.SINGLE, inUse.copy(locked = true)),
        )
    }

    @Test
    fun aLockScreenActionRunsOnlyWhileLockedAndClearingItBringsTheOthersBack() {
        val locked = inUse.copy(locked = true)
        val config = Config().withActions(only(Gesture.SINGLE, "active"))
            .withAction(Gesture.SINGLE, link("lock"), ActionPlace.LockScreen)
        assertEquals(run("lock", ActionSource.LOCK_SCREEN), config.resolve(Gesture.SINGLE, locked))
        assertEquals(run("active", ActionSource.ACTIVE_PROFILE), config.resolve(Gesture.SINGLE, inUse))

        val same = config.withAction(Gesture.SINGLE, null, ActionPlace.LockScreen)
        assertEquals(run("active", ActionSource.ACTIVE_PROFILE), same.resolve(Gesture.SINGLE, locked))
        val rule = same.copy(appRules = mapOf(camera to AppRule.Use(only(Gesture.SINGLE, "app"))))
        assertEquals(run("app", ActionSource.APP_RULE), rule.resolve(Gesture.SINGLE, locked.copy(foregroundApp = camera)))
    }

    @Test
    fun aScreenOffActionRunsLockedOrNotAndClearingItBringsTheOthersBack() {
        val locked = inUse.copy(locked = true)
        val config = Config().withActions(only(Gesture.SINGLE, "active"))
            .withAction(Gesture.SINGLE, link("lock"), ActionPlace.LockScreen)
            .withAction(Gesture.SINGLE, link("off"), ActionPlace.ScreenOff)
        for (context in listOf(locked, inUse)) {
            assertEquals(run("off", ActionSource.SCREEN_OFF), config.resolve(Gesture.SINGLE, context.copy(screenOn = false)))
        }
        assertEquals(run("lock", ActionSource.LOCK_SCREEN), config.resolve(Gesture.SINGLE, locked))
        assertEquals(run("active", ActionSource.ACTIVE_PROFILE), config.resolve(Gesture.SINGLE, inUse))

        val same = config.withAction(Gesture.SINGLE, null, ActionPlace.ScreenOff)
        assertEquals(run("lock", ActionSource.LOCK_SCREEN), same.resolve(Gesture.SINGLE, locked.copy(screenOn = false)))
        assertEquals(run("active", ActionSource.ACTIVE_PROFILE), same.resolve(Gesture.SINGLE, inUse.copy(screenOn = false)))
    }

    /**
     * Plays key edges, as times with true for a press, while the screen changes to [endsOn] at [changesAt]. Returns what
     * each reported Gesture runs, as SnapEngine works it out.
     */
    private fun played(
        config: Config, endsOn: Boolean, changesAt: Long, vararg edges: Pair<Long, Boolean>,
    ): List<Pair<Gesture, Resolution>> {
        val clock = Clock()
        val ran = mutableListOf<Pair<Gesture, Resolution>>()
        fun now() = inUse.copy(screenOn = if (clock.now < changesAt) !endsOn else endsOn, locked = true)
        lateinit var detector: GestureDetector
        detector = GestureDetector(clock::schedule, clock::cancel, { 650L }, {
            ran += it to config.resolve(it, detector.sinceStart(now()))
        })
        for ((time, down) in edges) {
            clock.advanceTo(time)
            detector.listenFor(config, now())
            if (down) detector.down() else detector.up()
        }
        clock.advanceTo(edges.last().first + 5000)
        return ran
    }

    @Test
    fun theScreenCountsAsItWasAtTheFirstPress() {
        val config = Config(
            lockScreenActions = Gesture.entries.associateWith { link("lock") },
            screenOffActions = Gesture.entries.associateWith { link("off") },
        )
        for ((wakes, expected) in listOf(
            true to run("off", ActionSource.SCREEN_OFF), false to run("lock", ActionSource.LOCK_SCREEN),
        )) {
            val double = arrayOf(0L to true, 50L to false, 200L to true, 250L to false)
            assertEquals(listOf(Gesture.DOUBLE to expected), played(config, wakes, 100, *double))
            assertEquals(listOf(Gesture.LONG to expected), played(config, wakes, 100, 0L to true, 900L to false))
            assertEquals(listOf(Gesture.SINGLE to expected), played(config, wakes, 100, 0L to true, 50L to false))
        }
    }

    @Test
    fun theWaitFollowsTheScreenAtTheFirstPressAndTheNextGestureLooksAgain() {
        val config = Config(screenOffActions = only(Gesture.DOUBLE, "off double"))
            .withActions(only(Gesture.SINGLE, "press"))
        val press = run("press", ActionSource.ACTIVE_PROFILE)
        val double = arrayOf(0L to true, 50L to false, 200L to true, 250L to false)
        assertEquals(
            listOf(Gesture.DOUBLE to run("off double", ActionSource.SCREEN_OFF)), played(config, true, 100, *double),
        )
        // The first press ran at once, so the second one starts a Gesture of its own with the screen off.
        assertEquals(listOf(Gesture.SINGLE to press, Gesture.SINGLE to press), played(config, false, 100, *double))
        val later = played(config, true, 100, *double, 3000L to true, 3050L to false)
        assertEquals(Gesture.SINGLE to press, later.last())
    }

    @Test
    fun anAppRuleChangesOnlyItsGesturesInItsApp() {
        val normal = only(Gesture.SINGLE, "press") + only(Gesture.DOUBLE, "double")
        val config = Config().withActions(normal)
            .withAction(Gesture.SINGLE, link("app"), ActionPlace.App(camera))
            .withAction(Gesture.DOUBLE, link("lock"), ActionPlace.LockScreen)
        val inCamera = inUse.copy(foregroundApp = camera)
        assertEquals(run("app", ActionSource.APP_RULE), config.resolve(Gesture.SINGLE, inCamera))
        assertEquals(run("double", ActionSource.ACTIVE_PROFILE), config.resolve(Gesture.DOUBLE, inCamera))
        assertEquals(run("press", ActionSource.ACTIVE_PROFILE), config.resolve(Gesture.SINGLE, inUse.copy(foregroundApp = "com.example.other")))
        assertEquals("The service is off", run("press", ActionSource.ACTIVE_PROFILE), config.resolve(Gesture.SINGLE, inUse))
        assertEquals(run("lock", ActionSource.LOCK_SCREEN), config.resolve(Gesture.DOUBLE, inCamera.copy(locked = true)))
        assertEquals(run("app", ActionSource.APP_RULE), config.resolve(Gesture.SINGLE, inCamera.copy(locked = true)))

        val nothing = config.withAction(Gesture.SINGLE, SnapAction.NoAction, ActionPlace.App(camera))
        assertEquals(Resolution.Run(SnapAction.NoAction, ActionSource.APP_RULE), nothing.resolve(Gesture.SINGLE, inCamera))
        val same = config.withAction(Gesture.SINGLE, null, ActionPlace.App(camera))
        assertEquals(run("press", ActionSource.ACTIVE_PROFILE), same.resolve(Gesture.SINGLE, inCamera))
    }

    @Test
    fun pausingAnAppStopsAPressFromLeavingIt() {
        val openOrLeave = SnapAction.OpenApp(paused, "Paused", leaveWhenInFront = true)
        val config = everything.withActions(mapOf(Gesture.SINGLE to openOrLeave))
        assertEquals(Resolution.Run(openOrLeave, ActionSource.ACTIVE_PROFILE), config.resolve(Gesture.SINGLE, inUse))
        assertEquals(Resolution.Paused, config.resolve(Gesture.SINGLE, inUse.copy(foregroundApp = paused)))
    }

    @Test
    fun schedulesCanCrossMidnightAndEndBeforeTheirLastMinute() {
        val night = ProfileSchedule("night", 22 * 60, 7 * 60)
        listOf(22 * 60, 23 * 60 + 59, 0, 7 * 60 - 1).forEach { assertTrue("$it", night.includes(it)) }
        listOf(22 * 60 - 1, 7 * 60, noon).forEach { assertFalse("$it", night.includes(it)) }

        val work = ProfileSchedule("work", 9 * 60, 17 * 60)
        listOf(9 * 60, noon, 17 * 60 - 1).forEach { assertTrue("$it", work.includes(it)) }
        listOf(9 * 60 - 1, 17 * 60, 0, 1439).forEach { assertFalse("$it", work.includes(it)) }

        val wholeDay = ProfileSchedule("day", 60, 60)
        listOf(0, 59, 60, 1439).forEach { assertTrue("$it", wholeDay.includes(it)) }
    }

    private fun doublePress(config: Config, context: PressContext) = quickPresses(2, config, context)

    /** Plays [count] quick presses, 100 ms apart, and returns each reported Gesture with its time. */
    private fun quickPresses(
        count: Int, config: Config, context: PressContext, canDetectTriple: Boolean = true,
    ): List<Pair<Gesture, Long>> {
        val clock = Clock()
        val reported = mutableListOf<Pair<Gesture, Long>>()
        val detector = GestureDetector(clock::schedule, clock::cancel, { 650L }, { reported += it to clock.now })
        List(count) { it * 100L }.forEach { start ->
            clock.advanceTo(start)
            detector.listenFor(config, context, canDetectTriple = canDetectTriple)
            detector.down()
            clock.advanceTo(start + 50)
            detector.listenFor(config, context, canDetectTriple = canDetectTriple)
            detector.up()
        }
        clock.advanceTo(5000)
        return reported
    }

    private class Clock {
        var now = 0L
        private val tasks = mutableMapOf<Runnable, Long>()

        fun schedule(task: Runnable, delay: Long) { tasks[task] = now + delay }
        fun cancel(task: Runnable) { tasks.remove(task) }
        fun advanceTo(time: Long) {
            while (true) {
                val next = tasks.entries.minByOrNull { it.value }?.takeIf { it.value <= time } ?: break
                now = next.value
                tasks.remove(next.key)
                next.key.run()
            }
            now = time
        }
    }

    private val twoPresses = listOf(Gesture.SINGLE to 0L, Gesture.SINGLE to 100L)
    private val oneDoublePress = listOf(Gesture.DOUBLE to 100L)

    @Test
    fun aDoublePressSetForOnePlaceDelaysPressOnlyThere() {
        val press = Config().withActions(only(Gesture.SINGLE, "press"))
        val double = only(Gesture.DOUBLE, "double")
        mapOf(
            press.copy(appRules = mapOf(camera to AppRule.Use(double))) to inUse.copy(foregroundApp = camera),
            press.copy(lockScreenActions = double) to inUse.copy(locked = true),
            press.copy(screenOffActions = double) to inUse.copy(screenOn = false),
            press.copy(
                profiles = press.profiles + Profile("night", "Night", double),
                schedule = ProfileSchedule("night", 22 * 60, 7 * 60),
            ) to inUse.copy(minuteOfDay = midnight),
        ).forEach { (config, there) ->
            assertEquals("$there", oneDoublePress, doublePress(config, there))
            assertEquals(twoPresses, doublePress(config, inUse))
            assertEquals(twoPresses, doublePress(config, inUse.copy(foregroundApp = "com.example.other")))
        }
    }

    @Test
    fun aDoublePressThatDoesNothingInOnePlaceIsNotTwoPresses() {
        val config = Config(
            lockScreenActions = mapOf(Gesture.DOUBLE to SnapAction.NoAction),
            appRules = mapOf(paused to AppRule.Pause),
        ).withActions(only(Gesture.SINGLE, "press") + only(Gesture.DOUBLE, "double"))
        assertEquals(oneDoublePress, doublePress(config, inUse))
        assertEquals(oneDoublePress, doublePress(config, inUse.copy(locked = true)))
        assertEquals(oneDoublePress, doublePress(config, inUse.copy(foregroundApp = paused)))
    }

    @Test
    fun aScheduledProfileWithoutADoublePressDoesNotWaitForOne() {
        val config = Config(schedule = ProfileSchedule("night", 22 * 60, 7 * 60))
            .withActions(only(Gesture.SINGLE, "press") + only(Gesture.DOUBLE, "double"))
            .let { it.copy(profiles = it.profiles + Profile("night", "Night", mapOf(Gesture.DOUBLE to SnapAction.NoAction))) }
        assertEquals(oneDoublePress, doublePress(config, inUse))
        assertEquals(twoPresses, doublePress(config, inUse.copy(minuteOfDay = midnight)))
    }

    @Test
    fun aTriplePressSetForOnePlaceDelaysTheOthersOnlyThere() {
        val pressAndDouble = Config().withActions(only(Gesture.SINGLE, "press") + only(Gesture.DOUBLE, "double"))
        val triple = only(Gesture.TRIPLE, "triple")
        mapOf(
            pressAndDouble.withAction(Gesture.TRIPLE, link("triple")) to inUse,
            pressAndDouble.copy(appRules = mapOf(camera to AppRule.Use(triple))) to inUse.copy(foregroundApp = camera),
            pressAndDouble.copy(lockScreenActions = triple) to inUse.copy(locked = true),
            pressAndDouble.copy(screenOffActions = triple) to inUse.copy(screenOn = false),
        ).forEach { (config, there) ->
            assertEquals("$there", listOf(Gesture.TRIPLE to 200L), quickPresses(3, config, there))
            assertEquals("$there", listOf(Gesture.DOUBLE to 500L), doublePress(config, there))
            if (there != inUse) assertEquals("Not $there", oneDoublePress, doublePress(config, inUse))
        }
    }

    @Test
    fun aTriplePressThatDoesNothingInOnePlaceIsNotADoublePressThere() {
        val config = Config().withActions(only(Gesture.DOUBLE, "double") + only(Gesture.TRIPLE, "triple"))
            .withAction(Gesture.TRIPLE, SnapAction.NoAction, ActionPlace.LockScreen)
        assertEquals(listOf(Gesture.TRIPLE to 200L), quickPresses(3, config, inUse.copy(locked = true)))
    }

    @Test
    fun aTriplePressIsIgnoredWhenTheLogDoesNotReportReleases() {
        val config = Config().withActions(only(Gesture.DOUBLE, "double") + only(Gesture.TRIPLE, "triple"))
        assertEquals(oneDoublePress, quickPresses(2, config, inUse, canDetectTriple = false))
    }

    @Test
    fun holdsAreIgnoredWhenThePhoneCannotReportThem() {
        val config = Config().withActions(only(Gesture.LONG, "hold") + only(Gesture.TAP_HOLD, "tap"))
        val detector = GestureDetector({ _, _ -> }, {}, { 650L }, {})
        detector.listenFor(config, inUse, canDetectHold = false)
        assertFalse(detector.wantsLong || detector.wantsTapHold)
        detector.listenFor(config, inUse)
        assertTrue(detector.wantsLong && detector.wantsTapHold)
    }

    @Test
    fun aPausedAppGetsTheKeyUnlessAnotherSettingUsesIt() {
        val config = Config(
            lockScreenActions = mapOf(Gesture.DOUBLE to SnapAction.NoAction),
            appRules = mapOf(paused to AppRule.Pause, camera to AppRule.Use(emptyMap())),
        )
        assertTrue(config.leavesKeyToApp(inUse.copy(foregroundApp = paused)))
        assertTrue(config.leavesKeyToApp(inUse.copy(foregroundApp = paused, locked = true)))
        assertFalse(config.leavesKeyToApp(inUse.copy(foregroundApp = camera)))
        assertFalse(config.leavesKeyToApp(inUse))

        val lockScreen = config.copy(lockScreenActions = only(Gesture.SINGLE, "lock"))
        assertFalse(lockScreen.leavesKeyToApp(inUse.copy(foregroundApp = paused, locked = true)))
        assertTrue(lockScreen.leavesKeyToApp(inUse.copy(foregroundApp = paused)))

        val screenOff = config.withAction(Gesture.SINGLE, link("off"), ActionPlace.ScreenOff)
        val there = inUse.copy(foregroundApp = paused, screenOn = false)
        assertFalse(screenOff.leavesKeyToApp(there))
        assertEquals(run("off", ActionSource.SCREEN_OFF), screenOff.resolve(Gesture.SINGLE, there))
        assertEquals(Resolution.Paused, screenOff.resolve(Gesture.LONG, there))
        assertTrue(screenOff.leavesKeyToApp(there.copy(screenOn = true)))
    }
}
