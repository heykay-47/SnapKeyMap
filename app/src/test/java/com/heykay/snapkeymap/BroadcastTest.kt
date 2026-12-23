package com.heykay.snapkeymap

import com.heykay.snapkeymap.SnapAction.SendBroadcast
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element

class BroadcastTest {
    private val macroDroid = SendBroadcast.App("com.arlosoft.macrodroid", "MacroDroid")
    private val toAnyApp = SendBroadcast("com.example.LIGHTS_ON")
    private val toMacroDroid = SendBroadcast("com.example.LIGHTS_ON", macroDroid)

    private class FakePhone(val state: AppState = AppState.ACTIVE, val refuses: Boolean = false) : BroadcastPhone {
        val sent = mutableListOf<Pair<String, String?>>()

        override fun appState(packageName: String) = state

        override fun send(intentAction: String, packageName: String?) {
            if (refuses) throw SecurityException("Permission Denial: not allowed to send broadcast $intentAction")
            sent += intentAction to packageName
        }
    }

    @Test
    fun goesToTheChosenAppOrToAnyApp() {
        val phone = FakePhone()
        assertEquals(BroadcastStatus.SENT, sendBroadcast(toMacroDroid, phone))
        assertEquals(BroadcastStatus.SENT, sendBroadcast(toAnyApp, phone))
        assertEquals(
            listOf("com.example.LIGHTS_ON" to "com.arlosoft.macrodroid", "com.example.LIGHTS_ON" to null), phone.sent,
        )
    }

    @Test
    fun nothingIsSentToAnAppThatCannotReceiveIt() {
        mapOf(
            AppState.NOT_FOUND to BroadcastStatus.APP_NOT_FOUND,
            AppState.TURNED_OFF to BroadcastStatus.APP_TURNED_OFF,
            AppState.STOPPED to BroadcastStatus.APP_STOPPED,
        ).forEach { (state, status) ->
            val phone = FakePhone(state)
            assertEquals(status, sendBroadcast(toMacroDroid, phone))
            assertEquals(emptyList<Pair<String, String?>>(), phone.sent)
        }
    }

    @Test
    fun aBroadcastOnlyTheSystemMaySendIsRefused() {
        assertEquals(BroadcastStatus.REFUSED, sendBroadcast(toAnyApp, FakePhone(refuses = true)))
        assertEquals(BroadcastStatus.REFUSED, sendBroadcast(toMacroDroid, FakePhone(refuses = true)))
    }

    @Test
    fun everyResultSaysWhatHappenedAndNeverThatAnAppReceivedIt() {
        val messages = BroadcastStatus.entries.associateWith { it.message(EnglishTexts, toMacroDroid) }
        assertEquals(
            mapOf(
                BroadcastStatus.APP_NOT_FOUND to
                    "SnapKey Map can't find MacroDroid, so nothing was sent. Install it, or choose another app.",
                BroadcastStatus.APP_TURNED_OFF to "MacroDroid is turned off in your phone's settings, so nothing was sent.",
                BroadcastStatus.APP_STOPPED to
                    "MacroDroid was force-stopped or never opened, so nothing was sent. Open it, then try again.",
                BroadcastStatus.REFUSED to
                    "Android doesn't let apps send com.example.LIGHTS_ON, so nothing was sent. Use another action.",
                BroadcastStatus.SENT to "Broadcast sent to MacroDroid",
            ),
            messages,
        )
        assertEquals("Broadcast sent", BroadcastStatus.SENT.message(EnglishTexts, toAnyApp))
        assertFalse(messages.values.any { it.contains(Regex("received|delivered|\\bran\\b")) })
    }

    @Test
    fun pressHistoryNamesTheBroadcastAndTheProblem() {
        fun lines(result: ActionResult) =
            PressOutcome.Ran(toMacroDroid, ActionSource.ACTIVE_PROFILE, result).lines(EnglishTexts) { null }
        val label = "Broadcast to MacroDroid: com.example.LIGHTS_ON"
        val problem = BroadcastStatus.APP_STOPPED.message(EnglishTexts, toMacroDroid)
        assertEquals(listOf(label, EnglishTexts.get(R.string.press_started)), lines(ActionResult.Started()))
        assertEquals(listOf(label, EnglishTexts.get(R.string.press_not_run), problem), lines(ActionResult.NotRun(problem)))
    }

    @Test
    fun aTypedActionIsTrimmedAndCheckedForWhatCannotBeShown() {
        listOf("a", "com.example.LIGHTS_ON", "lights on", "Größe ☀ 100% %s", "a".repeat(200)).forEach { text ->
            assertEquals(SendBroadcast(text), SendBroadcast.typed("  $text\n", null))
        }
        listOf("", "   ", "a\nb", "a\tb", "a\u0000b", "a\u202Eb", "a\u200Bb", "a\u2028b", "a".repeat(201)).forEach { text ->
            assertNull(text, SendBroadcast.typed(text, null))
        }
    }

    @Test
    fun anAppIsChosenByAnyNameButNeverSnapKeyMapItself() {
        fun name(label: String) = SendBroadcast.App.of("com.example.app", label)?.name
        assertEquals("WhatsApp", name("\u200EWhatsApp "))
        assertEquals("com.example.app", name("\u200E"))
        assertEquals("a".repeat(200), name("a".repeat(300)))
        assertEquals("a".repeat(199), name("a".repeat(199) + "😀"))

        listOf("com.heykay.snapkeymap", "com.heykay.snapkeymap.debug", "notapackage", "").forEach {
            assertNull(it, SendBroadcast.App.of(it, "Name"))
        }
        assertEquals("com.heykay.snapkeymapper", SendBroadcast.App.of("com.heykay.snapkeymapper", "Other")?.packageName)
    }

    @Test
    fun survivesStorageAndRefusesDamagedData() {
        listOf(toAnyApp, toMacroDroid, SendBroadcast("Größe \"x\" 100%", macroDroid)).forEach {
            assertEquals(it, SnapAction.fromJson(it.toJson()))
        }
        listOf(
            """{"type":"broadcast"}""",
            """{"type":"broadcast","action":5}""",
            """{"type":"broadcast","action":null}""",
            """{"type":"broadcast","action":" padded "}""",
            """{"type":"broadcast","action":"a","package":null}""",
            """{"type":"broadcast","action":"a","package":"com.example.app"}""",
            """{"type":"broadcast","action":"a","package":"not a package","name":"App"}""",
            """{"type":"broadcast","action":"a","package":"com.example.app","name":""}""",
            """{"type":"broadcast","action":"a","package":"com.example.app","name":"A\nB"}""",
            """{"type":"broadcast","action":"a","package":"com.heykay.snapkeymap","name":"Lights"}""",
        ).forEach { assertNull(it, SnapAction.fromJson(it)) }
    }

    @Test
    fun labelsPutTheAppBeforeAnActionThatMayBeCutOff() {
        listOf<(SnapAction) -> String>({ it.label(EnglishTexts) }, { it.spokenLabel(EnglishTexts) }).forEach { label ->
            assertEquals("Broadcast: com.example.LIGHTS_ON", label(toAnyApp))
            assertEquals("Broadcast to MacroDroid: com.example.LIGHTS_ON", label(toMacroDroid))
        }
    }

    /**
     * A broadcast to any app can also reach SnapKey Map's own receivers, whether or not they are exported. So they may
     * only listen for actions that Android refuses to send for an app. APPWIDGET_UPDATE is the exception: an app can send
     * it to itself, which only draws the widget again.
     */
    @Test
    fun receiversInTheManifestListenOnlyForWhatAndroidSends() {
        val onlyFromAndroid = setOf(
            "android.appwidget.action.APPWIDGET_UPDATE", "android.intent.action.TIME_SET",
            "android.intent.action.TIMEZONE_CHANGED", "android.intent.action.LOCALE_CHANGED",
        )
        val receivers = DocumentBuilderFactory.newInstance().newDocumentBuilder()
            .parse(File("src/main/AndroidManifest.xml")).getElementsByTagName("receiver")
        assertTrue(receivers.length > 0)
        (0 until receivers.length).map { receivers.item(it) as Element }.forEach {
            assertEquals("false", it.getAttribute("android:exported"))
            val actions = it.getElementsByTagName("action")
            val names = (0 until actions.length).map { i -> (actions.item(i) as Element).getAttribute("android:name") }
            assertEquals(emptySet<String>(), names.toSet() - onlyFromAndroid)
            if (it.getAttribute("android:name") == ".ProfileSwitchReceiver") assertEquals(emptyList<String>(), names)
        }
    }
}
