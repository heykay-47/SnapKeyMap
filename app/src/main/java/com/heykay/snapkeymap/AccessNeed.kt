package com.heykay.snapkeymap

import android.app.KeyguardManager
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.os.PowerManager
import com.heykay.snapkeymap.ui.AccessActivity

/** Access an action needs and can't get by itself. */
enum class AccessNeed {
    DO_NOT_DISTURB,
    SERVICE,
    TASKER;

    fun isGranted(context: Context): Boolean = when (this) {
        DO_NOT_DISTURB -> context.getSystemService(NotificationManager::class.java).isNotificationPolicyAccessGranted
        SERVICE -> SnapAccessibilityService.instance != null
        TASKER -> context.canRunTaskerTasks()
    }
}

internal val Context.isScreenOn: Boolean get() = getSystemService(PowerManager::class.java).isInteractive

/** Nobody sees a dialog while the phone is locked or its screen is off. */
internal fun asksForAccess(
    need: AccessNeed,
    locked: Boolean,
    screenOn: Boolean,
    notNow: Set<AccessNeed>,
    dontAsk: Set<AccessNeed>,
): Boolean = !locked && screenOn && need !in notNow && need !in dontAsk

/** Main thread only. */
object AccessPrompts {
    private val notNow = mutableSetOf<AccessNeed>()

    /** Returns false when the caller should show its toast instead. */
    fun ask(context: Context, need: AccessNeed): Boolean {
        val locked = context.getSystemService(KeyguardManager::class.java).isKeyguardLocked
        if (!asksForAccess(need, locked, context.isScreenOn, notNow, SnapEngine.store.config.value.dontAskAccess)) return false
        val launcher = SnapAccessibilityService.instance ?: context
        return try {
            launcher.startActivity(AccessActivity.intent(launcher, need))
            notNow += need
            true
        } catch (_: Exception) {
            false
        }
    }

    fun setDontAskAgain(need: AccessNeed, dontAsk: Boolean) {
        if (dontAsk) SnapEngine.store.update { it.copy(dontAskAccess = it.dontAskAccess + need) } else askAgain(need)
    }

    fun askAgain(need: AccessNeed) {
        if (need in SnapEngine.store.config.value.dontAskAccess) {
            SnapEngine.store.update { it.copy(dontAskAccess = it.dontAskAccess - need) }
        }
    }

    fun onAppOpened(context: Context) {
        notNow.clear()
        forgetGranted(context)
    }

    fun forgetGranted(context: Context) {
        AccessNeed.entries.filter { it.isGranted(context) }.forEach(::askAgain)
    }
}
