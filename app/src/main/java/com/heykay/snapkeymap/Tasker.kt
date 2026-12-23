package com.heykay.snapkeymap

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.PermissionInfo
import android.net.Uri
import androidx.annotation.StringRes
import kotlin.random.Random

// Tasker documents these names for apps that run its tasks:
// https://tasker.joaoapps.com/invoketasks.html and https://tasker.joaoapps.com/contentprovider.html

/** Every Tasker edition uses this prefix, whatever its package name is. */
private const val TASKER = "net.dinglisch.android.tasker"
internal const val RUN_TASKS_PERMISSION = "$TASKER.PERMISSION_RUN_TASKS"
internal const val PICK_TASK_ACTION = "$TASKER.ACTION_TASK_SELECT"

/** The Play Store edition, which is also the trial on Tasker's website, then the older direct-purchase one. */
private val TASKER_PACKAGES = listOf("net.dinglisch.android.taskerm", "net.dinglisch.android.tasker")

/** How long a press waits for Tasker's answers, which can include starting Tasker. */
internal const val TASKER_ANSWER_MS = 5_000L

/** Whether Tasker would run a task, and if not, what the user has to change. */
internal enum class TaskerStatus(@StringRes private val message: Int) {
    NOT_INSTALLED(R.string.tasker_not_installed),
    NOT_ALLOWED(R.string.tasker_not_allowed),
    TURNED_OFF(R.string.tasker_turned_off),
    EXTERNAL_ACCESS_OFF(R.string.tasker_external_access_off),
    NOT_LISTENING(R.string.tasker_not_listening),
    TASK_MISSING(R.string.tasker_task_missing),
    NO_ANSWER(R.string.tasker_no_answer),
    /** The task can be sent. Tasker doesn't say whether it then runs. */
    READY(R.string.tasker_sent);

    fun message(texts: Texts, task: String): String = texts.get(message, task)
}

/** What SnapKey Map can find out about Tasker. Null means that Tasker didn't answer. */
internal interface TaskerApp {
    val installed: Boolean
    val allowsSnapKeyMap: Boolean
    val turnedOn: Boolean?
    val externalAccess: Boolean?
    val listening: Boolean
    val taskNames: List<String>?
}

/** Checks in the order Tasker documents, so the message names the first thing to change. */
internal fun taskerStatus(tasker: TaskerApp, task: String): TaskerStatus {
    if (!tasker.installed) return TaskerStatus.NOT_INSTALLED
    if (!tasker.allowsSnapKeyMap) return TaskerStatus.NOT_ALLOWED
    if (!(tasker.turnedOn ?: return TaskerStatus.NO_ANSWER)) return TaskerStatus.TURNED_OFF
    if (!(tasker.externalAccess ?: return TaskerStatus.NO_ANSWER)) return TaskerStatus.EXTERNAL_ACCESS_OFF
    if (!tasker.listening) return TaskerStatus.NOT_LISTENING
    // An empty list may mean that Tasker didn't share its tasks, so only a list without this one counts.
    val names = tasker.taskNames.orEmpty()
    return if (names.isNotEmpty() && task !in names) TaskerStatus.TASK_MISSING else TaskerStatus.READY
}

/** The broadcast that asks Tasker to run [task]. [packageName] keeps the task's name from every other app. */
internal class TaskerRequest(val packageName: String, task: String, id: Long = Random.nextLong()) {
    val action = "$TASKER.ACTION_TASK"
    val data = "id:$id"
    val extras = mapOf("version_number" to "1.1", "task_name" to task)

    fun toIntent(): Intent = Intent(action, Uri.parse(data)).setPackage(packageName)
        .also { intent -> extras.forEach { (name, value) -> intent.putExtra(name, value) } }
}

internal fun Context.taskerPackage(): String? = TASKER_PACKAGES.firstOrNull {
    try {
        packageManager.getPackageInfo(it, 0)
        true
    } catch (_: PackageManager.NameNotFoundException) {
        false
    }
}

internal fun Context.canRunTaskerTasks(): Boolean =
    checkSelfPermission(RUN_TASKS_PERMISSION) == PackageManager.PERMISSION_GRANTED

/**
 * Since Tasker 6.1 the user grants the permission in a prompt. Older versions declare it as one that Android gives
 * only while it installs or updates SnapKey Map, so it is missing if Tasker was installed later.
 */
internal fun Context.canAskForTaskerPermission(): Boolean = try {
    packageManager.getPermissionInfo(RUN_TASKS_PERMISSION, 0).protection == PermissionInfo.PROTECTION_DANGEROUS
} catch (_: PackageManager.NameNotFoundException) {
    false
}

/** Tasker on this phone. Its answers come from Tasker's process and can be slow, so read them off the main thread. */
internal class InstalledTasker(private val context: Context) : TaskerApp {
    private val packageName = context.taskerPackage()

    override val installed get() = packageName != null
    override val allowsSnapKeyMap get() = context.canRunTaskerTasks()
    override val turnedOn get() = setting("enabled")
    override val externalAccess get() = setting("ext_access")
    override val listening get() = packageName != null &&
        context.packageManager.queryBroadcastReceivers(TaskerRequest(packageName, "").toIntent(), 0).isNotEmpty()
    override val taskNames get() = query("tasks", "name")

    fun send(task: String) {
        context.sendBroadcast(TaskerRequest(checkNotNull(packageName), task).toIntent())
    }

    private fun setting(name: String): Boolean? = query("prefs", name)?.firstOrNull()?.toBoolean()

    private fun query(table: String, column: String): List<String>? = runCatching {
        context.contentResolver.query(Uri.parse("content://$TASKER/$table"), arrayOf(column), null, null, null)?.use {
            // The only column asked for, so it is the first one if Tasker doesn't name it.
            val index = it.getColumnIndex(column).coerceAtLeast(0)
            buildList { while (it.moveToNext()) it.getString(index)?.let { value -> add(value) } }
        }
    }.getOrNull()
}
