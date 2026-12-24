package com.heykay.snapkeymap

import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.MediaStore

internal fun cameraIntent(context: Context): Intent {
    val normal = Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)
    if (!context.getSystemService(KeyguardManager::class.java).isKeyguardLocked) return normal

    val secure = Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA_SECURE)
    val pm = context.packageManager
    fun appsFor(intent: Intent, flags: Int = 0) =
        pm.queryIntentActivities(intent, PackageManager.MATCH_DEFAULT_ONLY or flags).map { it.activityInfo.packageName }
    fun defaultFor(intent: Intent) =
        pm.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo?.packageName
    return secure.setPackage(
        lockedCameraApp(
            apps = appsFor(secure),
            secureDefault = defaultFor(secure),
            normalDefault = defaultFor(normal),
            phoneCamera = appsFor(secure, PackageManager.MATCH_SYSTEM_ONLY).firstOrNull(),
        ),
    )
}

/**
 * Which of [apps] opens as the camera on the lock screen. With several and no default, Android opens its app chooser
 * instead, behind the lock screen where nobody sees it. A default is then the chooser's own package, not one of [apps].
 * Null leaves the choice to Android.
 */
internal fun lockedCameraApp(
    apps: List<String>, secureDefault: String?, normalDefault: String?, phoneCamera: String?,
): String? = listOf(secureDefault, normalDefault, phoneCamera).firstOrNull { it in apps }
