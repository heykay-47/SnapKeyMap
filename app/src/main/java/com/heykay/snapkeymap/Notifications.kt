package com.heykay.snapkeymap

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.widget.RemoteViews
import androidx.core.app.NotificationCompat
import com.heykay.snapkeymap.ui.MainActivity

object Notifications {
    private const val CHANNEL = "status"
    private const val STOPWATCH_CHANNEL = "stopwatch"
    private const val PAUSED_ID = 1
    private const val STOPWATCH_ID = 2

    fun createChannels(context: Context) {
        val channel = NotificationChannel(
            CHANNEL,
            context.getString(R.string.notification_channel_name),
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = context.getString(R.string.notification_channel_description)
        }
        val stopwatch = NotificationChannel(
            STOPWATCH_CHANNEL,
            context.getString(R.string.stopwatch_channel_name),
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = context.getString(R.string.stopwatch_channel_description)
        }
        context.getSystemService(NotificationManager::class.java).createNotificationChannels(listOf(channel, stopwatch))
    }

    fun showPaused(context: Context) {
        val notification = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_snap)
            .setContentTitle(context.getString(R.string.notification_paused_title))
            .setContentText(context.getString(R.string.notification_paused_text))
            .setContentIntent(openApp(context))
            .setAutoCancel(true)
            .build()
        post(context, PAUSED_ID, notification)
    }

    fun cancelPaused(context: Context) {
        context.getSystemService(NotificationManager::class.java).cancel(PAUSED_ID)
    }

    /**
     * Counts up from [startedAtMs] in SystemClock.elapsedRealtime. Android's own notification stopwatch counts from a
     * date and time instead, and shows a wrong time if the clock changes and Android then redraws the notification.
     */
    fun showStopwatchRunning(context: Context, startedAtMs: Long) {
        val time = RemoteViews(context.packageName, R.layout.notification_stopwatch)
        time.setChronometer(R.id.stopwatch_time, startedAtMs, null, true)
        val stop = PendingIntent.getBroadcast(
            context,
            0,
            Intent(context, StopwatchStopReceiver::class.java),
            PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = stopwatch(context, context.getString(R.string.stopwatch_running))
            .setStyle(NotificationCompat.DecoratedCustomViewStyle())
            .setCustomContentView(time)
            .setOngoing(true)
            .addAction(0, context.getString(R.string.stopwatch_stop), stop)
            .build()
        post(context, STOPWATCH_ID, notification)
    }

    /** Replaces the running stopwatch, and stays until it is dismissed or the next one starts. */
    fun showStopwatchResult(context: Context, result: String) =
        post(context, STOPWATCH_ID, stopwatch(context, result).setAutoCancel(true).build())

    private fun stopwatch(context: Context, title: String) = NotificationCompat.Builder(context, STOPWATCH_CHANNEL)
        .setSmallIcon(R.drawable.ic_stat_snap)
        .setContentTitle(title)
        .setContentIntent(openApp(context))
        .setCategory(NotificationCompat.CATEGORY_STOPWATCH)
        .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
        .setShowWhen(false)

    private fun openApp(context: Context) = PendingIntent.getActivity(
        context,
        0,
        Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        PendingIntent.FLAG_IMMUTABLE,
    )

    private fun post(context: Context, id: Int, notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        context.getSystemService(NotificationManager::class.java).notify(id, notification)
    }
}
