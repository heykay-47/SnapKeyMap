package com.heykay.snapkeymap

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager

/** Whether an app could receive a broadcast. */
internal enum class AppState {
    /** Not installed, or without an app icon, so Android hides it from SnapKey Map. */
    NOT_FOUND,
    TURNED_OFF,
    /** Force-stopped, or never opened. Android keeps broadcasts from the app until something opens it. */
    STOPPED,
    ACTIVE,
}

internal enum class BroadcastStatus {
    APP_NOT_FOUND,
    APP_TURNED_OFF,
    APP_STOPPED,
    /** Android lets only the system send this action. */
    REFUSED,
    /** Android took it. It doesn't say whether an app was listening. */
    SENT;

    fun message(texts: Texts, broadcast: SnapAction.SendBroadcast): String {
        val app = broadcast.app?.name.orEmpty()
        return when (this) {
            APP_NOT_FOUND -> texts.get(R.string.broadcast_app_not_found, app)
            APP_TURNED_OFF -> texts.get(R.string.broadcast_app_turned_off, app)
            APP_STOPPED -> texts.get(R.string.broadcast_app_stopped, app)
            REFUSED -> texts.get(R.string.broadcast_refused, broadcast.intentAction)
            SENT -> if (broadcast.app == null) texts.get(R.string.broadcast_sent) else texts.get(R.string.broadcast_sent_to, app)
        }
    }
}

/** What sending a broadcast needs from the phone. */
internal interface BroadcastPhone {
    fun appState(packageName: String): AppState

    /** Throws a SecurityException if Android refuses. With a null [packageName], any app can receive it. */
    fun send(intentAction: String, packageName: String?)
}

/** Sends nothing if the chosen app can't receive it. An app that isn't listening can't be told apart from one that is. */
internal fun sendBroadcast(broadcast: SnapAction.SendBroadcast, phone: BroadcastPhone): BroadcastStatus {
    when (broadcast.app?.let { phone.appState(it.packageName) }) {
        AppState.NOT_FOUND -> return BroadcastStatus.APP_NOT_FOUND
        AppState.TURNED_OFF -> return BroadcastStatus.APP_TURNED_OFF
        AppState.STOPPED -> return BroadcastStatus.APP_STOPPED
        AppState.ACTIVE, null -> Unit
    }
    return try {
        phone.send(broadcast.intentAction, broadcast.app?.packageName)
        BroadcastStatus.SENT
    } catch (_: SecurityException) {
        BroadcastStatus.REFUSED
    }
}

internal class AndroidBroadcastPhone(private val context: Context) : BroadcastPhone {
    override fun appState(packageName: String): AppState {
        val app = try {
            context.packageManager.getApplicationInfo(packageName, 0)
        } catch (_: PackageManager.NameNotFoundException) {
            return AppState.NOT_FOUND
        }
        return when {
            !app.enabled -> AppState.TURNED_OFF
            app.flags and ApplicationInfo.FLAG_STOPPED != 0 -> AppState.STOPPED
            else -> AppState.ACTIVE
        }
    }

    override fun send(intentAction: String, packageName: String?) {
        context.sendBroadcast(Intent(intentAction).setPackage(packageName))
    }
}
