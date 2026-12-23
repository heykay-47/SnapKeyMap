package com.heykay.snapkeymap

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TaskerTest {
    private class FakeTasker(
        override val installed: Boolean = true,
        override val allowsSnapKeyMap: Boolean = true,
        override val turnedOn: Boolean? = true,
        override val externalAccess: Boolean? = true,
        override val listening: Boolean = true,
        override val taskNames: List<String>? = listOf("Lights off", "Lights on"),
    ) : TaskerApp

    private fun status(tasker: TaskerApp) = taskerStatus(tasker, "Lights on")

    @Test
    fun namesTheFirstProblemInTaskersOrder() {
        // Each phone has every later problem too, so only the order decides.
        val noTask = listOf("Lights off")
        assertEquals(TaskerStatus.NOT_INSTALLED, status(FakeTasker(false, false, false, false, false, noTask)))
        assertEquals(TaskerStatus.NOT_ALLOWED, status(FakeTasker(true, false, false, false, false, noTask)))
        assertEquals(TaskerStatus.TURNED_OFF, status(FakeTasker(true, true, false, false, false, noTask)))
        assertEquals(TaskerStatus.EXTERNAL_ACCESS_OFF, status(FakeTasker(true, true, true, false, false, noTask)))
        assertEquals(TaskerStatus.NOT_LISTENING, status(FakeTasker(true, true, true, true, false, noTask)))
        assertEquals(TaskerStatus.TASK_MISSING, status(FakeTasker(true, true, true, true, true, noTask)))
        assertEquals(TaskerStatus.READY, status(FakeTasker()))
    }

    @Test
    fun aSettingTaskerDoesNotAnswerIsNotReportedAsOff() {
        assertEquals(TaskerStatus.NO_ANSWER, status(FakeTasker(turnedOn = null)))
        assertEquals(TaskerStatus.NO_ANSWER, status(FakeTasker(externalAccess = null)))
    }

    @Test
    fun aTaskIsMissingOnlyWhenTaskerListsOthers() {
        assertEquals(TaskerStatus.READY, status(FakeTasker(taskNames = null)))
        assertEquals(TaskerStatus.READY, status(FakeTasker(taskNames = emptyList())))
        assertEquals(TaskerStatus.TASK_MISSING, status(FakeTasker(taskNames = listOf("lights on", "Lights on "))))
    }

    @Test
    fun everyProblemSaysWhatToChange() {
        val messages = TaskerStatus.entries.associateWith { it.message(EnglishTexts, "Lights on") }
        assertEquals(
            mapOf(
                TaskerStatus.NOT_INSTALLED to "Tasker isn't installed. Install it first, or choose another action.",
                TaskerStatus.NOT_ALLOWED to "SnapKey Map isn't allowed to run Tasker tasks. " +
                    "Open SnapKey Map, choose the task again and tap Allow.",
                TaskerStatus.TURNED_OFF to "Tasker is turned off. Open Tasker and turn it on.",
                TaskerStatus.EXTERNAL_ACCESS_OFF to "Tasker blocks other apps. " +
                    "Turn on Allow External Access in Tasker › Preferences › Misc.",
                TaskerStatus.NOT_LISTENING to "Tasker isn't listening for tasks from other apps. Update Tasker, then try again.",
                TaskerStatus.TASK_MISSING to "Tasker has no task named “Lights on”. " +
                    "It may be renamed or deleted. Choose it again in SnapKey Map.",
                TaskerStatus.NO_ANSWER to "Tasker didn't answer, so nothing was sent. Open Tasker, then try again.",
                TaskerStatus.READY to "Sent to Tasker: Lights on",
            ),
            messages,
        )
        assertFalse(messages.values.any { it.contains(Regex("\\bran\\b")) })
    }

    @Test
    fun pressHistoryNamesTheTaskAndTheProblemButNeverSaysItRan() {
        val task = SnapAction.TaskerTask("Lights on")
        fun lines(result: ActionResult) = PressOutcome.Ran(task, ActionSource.ACTIVE_PROFILE, result).lines(EnglishTexts) { null }
        val problem = TaskerStatus.EXTERNAL_ACCESS_OFF.message(EnglishTexts, task.task)
        assertEquals(
            listOf("Tasker: Lights on", EnglishTexts.get(R.string.press_not_run), problem),
            lines(ActionResult.NotRun(problem)),
        )
        assertEquals(listOf("Tasker: Lights on", EnglishTexts.get(R.string.press_started)), lines(ActionResult.Started()))
    }

    @Test
    fun theRequestGoesOnlyToTaskerWithTheExactName() {
        listOf("net.dinglisch.android.taskerm", "net.dinglisch.android.tasker").forEach { installed ->
            val request = TaskerRequest(installed, " Lights on 100% ", id = -42)
            assertEquals(installed, request.packageName)
            assertEquals("net.dinglisch.android.tasker.ACTION_TASK", request.action)
            assertEquals("id:-42", request.data)
            assertEquals(mapOf("version_number" to "1.1", "task_name" to " Lights on 100% "), request.extras)
        }
    }

    @Test
    fun asksForThePermissionThatTheManifestDeclares() {
        val manifest = File("src/main/AndroidManifest.xml").readText()
        assertEquals("net.dinglisch.android.tasker.PERMISSION_RUN_TASKS", RUN_TASKS_PERMISSION)
        assertTrue(manifest.contains("<uses-permission android:name=\"$RUN_TASKS_PERMISSION\" />"))
    }
}
