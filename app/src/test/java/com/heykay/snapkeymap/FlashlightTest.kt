package com.heykay.snapkeymap

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

class FlashlightTest {
    private fun levels(max: Int, default: Int? = null) = TorchLevels.of(max, default)!!

    /** Every choice on the slider, as the level the light gets once the choice is saved as a percentage. */
    private fun chosenLevels(levels: TorchLevels) = (1..levels.choices).map { levels.level(levels.percent(it)) }

    @Test
    fun aPhoneWithoutLevelsHasNoSlider() {
        listOf(null, 1, 0, -1).forEach { assertNull(TorchLevels.of(it, 1)) }
    }

    @Test
    fun everyLevelCanBeChosenAndSavedOnPhonesWithUpTo100() {
        for (max in 2..100) assertEquals("$max levels", (1..max).toList(), chosenLevels(levels(max)))
    }

    @Test
    fun aSavedBrightnessOpensOnTheChoiceItWasSavedFrom() {
        for (max in listOf(2, 3, 4, 45, 100, 101, 255, 1000)) {
            val levels = levels(max)
            for (choice in 1..levels.choices) assertEquals("$max levels", choice, levels.choice(levels.percent(choice)))
        }
    }

    @Test
    fun fewLevelsReadAsEvenPercentages() {
        fun percentages(max: Int) = levels(max).let { levels -> (1..levels.choices).map(levels::percent) }
        assertEquals(listOf(50, 100), percentages(2))
        assertEquals(listOf(25, 50, 75, 100), percentages(4))
    }

    @Test
    fun manyLevelsHaveOneChoiceForEachPercent() {
        val levels = levels(1000)
        assertEquals(100, levels.choices)
        assertEquals((10..1000 step 10).toList(), chosenLevels(levels))
    }

    @Test
    fun anyPercentageGivesALevelThePhoneHas() {
        val four = levels(4)
        assertEquals(listOf(1, 1, 2, 3, 4, 4), listOf(1, 25, 40, 70, 90, 100).map(four::level))
        assertEquals(listOf(1, 1, 2), listOf(1, 50, 100).map(levels(2)::level))
        assertEquals(listOf(3, 128, 255), listOf(1, 50, 100).map(levels(255)::level))
    }

    @Test
    fun theSliderStartsAtThePhonesDefault() {
        assertEquals(2, levels(4, 2).defaultChoice)
        assertEquals(1, levels(1000, 1).defaultChoice)
        assertEquals(50, levels(1000, 500).defaultChoice)
        assertEquals("A default the phone can't have", 4, levels(4, 9).defaultChoice)
        assertEquals("No default reported", 4, levels(4, null).defaultChoice)
    }

    @Test
    fun aPressTurnsOffALightThatIsOnWhateverItsBrightness() {
        for (percent in listOf(null, 1, 50, 100)) for (levels in listOf(null, levels(4))) {
            assertEquals(TorchStep.TurnOff, torchStep(isOn = true, percent, levels))
        }
    }

    @Test
    fun aPressTurnsTheLightOnAtItsBrightness() {
        assertEquals(TorchStep.TurnOn(1), torchStep(isOn = false, percent = 25, levels(4)))
        assertEquals(TorchStep.TurnOn(4), torchStep(isOn = false, percent = 100, levels(4)))
        assertEquals("Phone default", TorchStep.TurnOn(null), torchStep(isOn = false, percent = null, levels(4)))
        assertEquals("No levels", TorchStep.TurnOn(null), torchStep(isOn = false, percent = 25, levels = null))
    }

    @Test
    fun theLightStillTurnsOnWhenThePhoneRefusesTheLevel() {
        fun lit(level: Int?, refuses: Boolean): List<String> {
            val light = mutableListOf<String>()
            turnTorchOn(
                level,
                atLevel = {
                    check(!refuses)
                    light.add("level $it")
                },
                atDefault = { light.add("default") },
            )
            return light
        }
        assertEquals(listOf("level 3"), lit(3, refuses = false))
        assertEquals(listOf("default"), lit(3, refuses = true))
        assertEquals(listOf("default"), lit(null, refuses = false))
        assertThrows(IllegalStateException::class.java) {
            turnTorchOn(3, { error("refused") }, { error("camera in use") })
        }
    }

    @Test
    fun aChosenBrightnessIsSavedAndNamed() {
        for (percent in listOf(1, 25, 100)) {
            val action = SnapAction.Flashlight(percent)
            assertEquals(action, SnapAction.fromJson(action.toJson()))
            assertEquals("Flashlight on / off, $percent%", action.label(EnglishTexts))
            assertEquals("Flashlight on / off, $percent%", action.spokenLabel(EnglishTexts))
        }
    }

    @Test
    fun aFlashlightSavedByAnOlderVersionKeepsThePhonesDefault() {
        val saved = SnapAction.fromJson("""{"type":"device","action":"FLASHLIGHT"}""")
        assertEquals(SnapAction.Device(DeviceAction.FLASHLIGHT), saved)
        assertEquals("Flashlight on / off", saved!!.label(EnglishTexts))
    }

    @Test
    fun aSavedBrightnessOutOfRangeIsRefused() {
        listOf("0", "-1", "101", "1.5", "\"50\"", "null").forEach { percent ->
            assertNull(percent, SnapAction.fromJson("""{"type":"flashlight","percent":$percent}"""))
        }
        assertNull(SnapAction.fromJson("""{"type":"flashlight"}"""))
    }

    @Test
    fun aBrightnessThePhoneReplacesWhileTurningOnIsSetAgain() {
        val hold = TorchLevelHold()
        hold.start(level = 1, nowMs = 1_000)
        assertNull("its own change", hold.repair(reported = 1, nowMs = 1_005))
        assertEquals(1, hold.repair(reported = 4, nowMs = 1_010))
        assertNull(hold.repair(reported = 1, nowMs = 1_015))
    }

    @Test
    fun aLaterBrightnessChangeIsLeftAlone() {
        val hold = TorchLevelHold()
        assertNull("the phone's default was asked for", hold.repair(reported = 4, nowMs = 0))
        hold.start(level = 1, nowMs = 0)
        assertNull("changed in quick settings", hold.repair(reported = 3, nowMs = 1_001))
    }

    @Test
    fun aLightTurnedOffIsNotTurnedOnAgain() {
        val hold = TorchLevelHold()
        hold.start(level = 1, nowMs = 0)
        hold.stop()
        assertNull(hold.repair(reported = 4, nowMs = 10))
    }

    @Test
    fun aPhoneThatKeepsReplacingTheBrightnessWins() {
        val hold = TorchLevelHold()
        hold.start(level = 1, nowMs = 0)
        assertEquals(listOf(1, 1, 1, null, null), List(5) { hold.repair(reported = 4, nowMs = 10L * it) })
        hold.start(level = 2, nowMs = 100)
        assertEquals(2, hold.repair(reported = 4, nowMs = 110))
    }
}
