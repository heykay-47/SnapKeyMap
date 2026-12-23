package com.heykay.snapkeymap

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EnabledServicesTest {
    private val full = "com.heykay.snapkeymap/com.heykay.snapkeymap.SnapAccessibilityService"
    private val short = "com.heykay.snapkeymap/.SnapAccessibilityService"
    private val reader = "com.example.reader/com.example.reader.ReaderService"
    private val gestures = "com.example.gestures/.GestureService"

    @Test
    fun componentNamesTheRealService() {
        assertEquals("com.heykay.snapkeymap/" + SnapAccessibilityService::class.java.name, SERVICE_COMPONENT)
    }

    @Test
    fun noValueBecomesOnlyOurs() {
        for (value in listOf("", "null")) assertEquals(full, withOurService(value))
    }

    @Test
    fun otherServicesKeepTheirTextAndOrder() {
        assertEquals("$reader:$full", withOurService(reader))
        assertEquals("$gestures:$reader:$full", withOurService("$gestures:$reader"))
    }

    @Test
    fun oursInEitherFormIsNotAddedTwice() {
        for (ours in listOf(full, short)) {
            for (value in listOf(ours, "$ours:$reader", "$reader:$ours", "$reader:$ours:$gestures", ":$ours:")) {
                assertTrue(value, listsOurService(value))
                assertEquals(value, withOurService(value))
            }
        }
    }

    @Test
    fun oddSeparatorsStayAsTheyAre() {
        assertEquals("$reader:$full", withOurService("$reader:"))
        assertEquals(":$reader:$full", withOurService(":$reader"))
        assertEquals("$reader::$gestures:$full", withOurService("$reader::$gestures"))
        assertEquals(":$full", withOurService(":"))
    }

    @Test
    fun similarNamesAreNotOurs() {
        for (other in listOf("$full.Extra", "$full/x", "com.heykay.snapkeymap.debug/$PACKAGE_CLASS", "com.heykay.snapkeymap")) {
            assertFalse(other, listsOurService(other))
            assertEquals("$other:$full", withOurService(other))
        }
    }

    @Test
    fun enablingAddsOursAndTurnsAccessibilityOn() {
        val phone = FakeSettings(services = "$reader:$gestures", enabled = "0")
        assertEquals(0, enableOurService(phone::run).exitCode)
        assertEquals("$reader:$gestures:$full", phone.services)
        assertEquals("1", phone.enabled)
    }

    @Test
    fun enablingWithNoSavedValuesWorks() {
        val phone = FakeSettings(services = null, enabled = null)
        assertEquals(0, enableOurService(phone::run).exitCode)
        assertEquals(full, phone.services)
        assertEquals("1", phone.enabled)
    }

    @Test
    fun enablingTwiceWritesNothingTheSecondTime() {
        val phone = FakeSettings(services = reader, enabled = "1")
        enableOurService(phone::run)
        phone.writes = 0
        assertEquals(0, enableOurService(phone::run).exitCode)
        assertEquals("$reader:$full", phone.services)
        assertEquals(0, phone.writes)
    }

    @Test
    fun unreadableListIsNeverReplaced() {
        for (answer in listOf(ShizukuGrantResult(255, "Security exception"), ShizukuGrantResult(0, ""), ShizukuGrantResult(0, reader))) {
            val phone = FakeSettings(services = reader, enabled = "1", readAnswer = answer)
            assertNotEquals(0, enableOurService(phone::run).exitCode)
            assertEquals(0, phone.writes)
        }
    }

    @Test
    fun refusedWriteReportsTheReason() {
        val phone = FakeSettings(
            services = reader, enabled = "1", writeAnswer = ShizukuGrantResult(255, "SecurityException: not allowed"),
        )
        val result = enableOurService(phone::run)
        assertNotEquals(0, result.exitCode)
        assertEquals("SecurityException: not allowed", result.output)
        assertEquals(reader, phone.services)
    }

    @Test
    fun writeThatDoesNotStickIsAFailure() {
        val phone = FakeSettings(services = reader, enabled = "1", writeAnswer = ShizukuGrantResult(0, ""))
        assertNotEquals(0, enableOurService(phone::run).exitCode)
        assertEquals(reader, phone.services)
    }

    /** Answers like Android's `settings` command. [readAnswer] and [writeAnswer] replace the real work. */
    private class FakeSettings(
        var services: String?,
        var enabled: String?,
        private val readAnswer: ShizukuGrantResult? = null,
        private val writeAnswer: ShizukuGrantResult? = null,
    ) {
        var writes = 0

        fun run(args: List<String>): ShizukuGrantResult {
            assertEquals("secure", args[1])
            if (args[0] == "get") {
                val value = if (args[2] == "enabled_accessibility_services") services else enabled
                return readAnswer ?: ShizukuGrantResult(0, "$value\n")
            }
            assertEquals("put", args[0])
            writes++
            if (writeAnswer != null) return writeAnswer
            if (args[2] == "enabled_accessibility_services") services = args[3] else enabled = args[3]
            return ShizukuGrantResult(0, "")
        }
    }

    private companion object {
        const val PACKAGE_CLASS = "com.heykay.snapkeymap.SnapAccessibilityService"
    }
}
