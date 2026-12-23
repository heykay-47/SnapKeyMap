package com.heykay.snapkeymap

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Handler
import android.os.Looper
import android.widget.RemoteViews
import androidx.core.content.ContextCompat
import androidx.core.os.bundleOf
import com.heykay.snapkeymap.ui.PageRequest
import com.heykay.snapkeymap.ui.ShortcutActivity
import com.heykay.snapkeymap.ui.phoneTime
import java.time.Duration
import java.time.ZonedDateTime
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** Android delivers the alarm within this time once the phone is awake. It allows no shorter window. */
private const val ALARM_WINDOW_MS = 10 * 60_000L

internal enum class WidgetTap { SWITCH, OPEN_HOME, OPEN_PROFILES }

/** All that the widget shows and says. Two equal ones look the same, so the second needs no update. */
internal data class WidgetContent(val name: String, val note: String, val description: String, val tap: WidgetTap)

/** While the schedule applies, another active Profile wouldn't change what a press does, so a tap explains that instead. */
internal fun Config.widgetTap(minuteOfDay: Int): WidgetTap = when {
    profiles.size == 1 -> WidgetTap.OPEN_PROFILES
    scheduledProfile(minuteOfDay) != null -> WidgetTap.OPEN_HOME
    else -> WidgetTap.SWITCH
}

/** Decides again at the time of the tap, because the widget can show an older state. */
internal fun Config.afterWidgetTap(minuteOfDay: Int): Config =
    if (widgetTap(minuteOfDay) == WidgetTap.SWITCH) withActiveProfile(nextProfile().id) else this

/** When [widgetContent] changes by itself. The tap changes with the schedule even if the Profile in use doesn't. */
internal fun Config.nextWidgetChange(now: ZonedDateTime): ZonedDateTime? =
    schedule?.takeIf { it.enabled }?.nextChange(now)

/** [time] formats a minute of the day the way the phone does. */
internal fun Config.widgetContent(now: ZonedDateTime, texts: Texts, time: (Int) -> String): WidgetContent {
    val inUse = profileInUse(now.minuteOfDay)
    val until = nextProfileChange(now)?.let { time(it.minuteOfDay) }
    // The end also shows before a schedule starts, so a late update leaves a time that has passed, not a wrong name.
    val note = when {
        !enabled && until != null -> texts.get(R.string.widget_off_until, until)
        !enabled -> texts.get(R.string.widget_off)
        until != null -> texts.get(R.string.widget_until, until)
        inUse.id != activeProfileId -> texts.get(R.string.widget_all_day)
        else -> texts.get(R.string.active_profile)
    }
    val tap = widgetTap(now.minuteOfDay)
    val tapText = when (tap) {
        WidgetTap.SWITCH -> texts.get(R.string.widget_tap_switch, nextProfile().name)
        WidgetTap.OPEN_HOME -> texts.get(R.string.widget_tap_home)
        WidgetTap.OPEN_PROFILES -> texts.get(R.string.widget_tap_profiles)
    }
    return WidgetContent(inUse.name, note, texts.get(R.string.widget_description, inUse.name, note, tapText), tap)
}

/**
 * Keeps every Profile widget up to date, on the main thread. While there is none, it does nothing. While there is one,
 * it runs only when the settings change, at the time of [nextWidgetChange], and when the screen turns on before that.
 * An alarm does the same if Android ended the app.
 */
internal object ProfileWidgets {
    private val main = Handler(Looper.getMainLooper())
    private var settings: Job? = null
    private var screenOn: BroadcastReceiver? = null
    private var drawn: WidgetContent? = null
    private var alarmAt: ZonedDateTime? = null

    /** The process is new, so it doesn't know what the widgets show. */
    fun start(app: Context) {
        if (widgetIds(app).isNotEmpty()) follow(app)
    }

    /** Draws again even if nothing changed, because Android asks for it when a widget is new. */
    fun redraw(app: Context) {
        drawn = null
        if (widgetIds(app).isEmpty()) stop(app) else follow(app)
    }

    /** The time, the time zone or the language may have changed. */
    fun refresh(app: Context) {
        if (widgetIds(app).isEmpty()) stop(app) else follow(app)
    }

    fun stop(app: Context) {
        settings?.cancel()
        settings = null
        drawn = null
        planNextChange(app, null)
        setClockReceiver(app, PackageManager.COMPONENT_ENABLED_STATE_DEFAULT)
    }

    fun canRequestAdd(context: Context): Boolean =
        AppWidgetManager.getInstance(context)?.isRequestPinAppWidgetSupported == true

    /** The launcher asks the user, and shows the widget as it looks now. */
    fun requestAdd(app: Context) {
        val preview = views(app, content(app, ZonedDateTime.now()))
        AppWidgetManager.getInstance(app)?.requestPinAppWidget(
            ComponentName(app, ProfileWidget::class.java),
            bundleOf(AppWidgetManager.EXTRA_APPWIDGET_PREVIEW to preview),
            null,
        )
    }

    private fun follow(app: Context) {
        if (settings?.isActive == true) {
            draw(app)
            return
        }
        setClockReceiver(app, PackageManager.COMPONENT_ENABLED_STATE_ENABLED)
        // The settings flow emits at once, so this also draws.
        settings = CoroutineScope(Dispatchers.Main.immediate).launch {
            SnapEngine.store.config.collect { draw(app) }
        }
    }

    private fun draw(app: Context) {
        val now = ZonedDateTime.now()
        val content = content(app, now)
        if (content != drawn) {
            AppWidgetManager.getInstance(app)?.updateAppWidget(ComponentName(app, ProfileWidget::class.java), views(app, content))
            drawn = content
        }
        planNextChange(app, SnapEngine.store.config.value.nextWidgetChange(now), now)
    }

    private fun content(app: Context, now: ZonedDateTime) =
        SnapEngine.store.config.value.widgetContent(now, app.texts, app::phoneTime)

    private fun views(app: Context, content: WidgetContent) =
        RemoteViews(app.packageName, R.layout.widget_profile).apply {
            setTextViewText(R.id.widget_name, content.name)
            setTextViewText(R.id.widget_note, content.note)
            setContentDescription(android.R.id.background, content.description)
            setOnClickPendingIntent(android.R.id.background, tapIntent(app, content.tap))
        }

    private fun tapIntent(app: Context, tap: WidgetTap): PendingIntent = when (tap) {
        WidgetTap.SWITCH -> PendingIntent.getBroadcast(
            app, 0,
            Intent(app, ProfileSwitchReceiver::class.java).addFlags(Intent.FLAG_RECEIVER_FOREGROUND),
            PendingIntent.FLAG_IMMUTABLE,
        )
        WidgetTap.OPEN_HOME -> openIntent(app, PageRequest.HOME)
        WidgetTap.OPEN_PROFILES -> openIntent(app, PageRequest.PROFILES)
    }

    private fun openIntent(app: Context, page: PageRequest): PendingIntent = PendingIntent.getActivity(
        app, 0,
        Intent(app, ShortcutActivity::class.java).setAction(page.id).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        PendingIntent.FLAG_IMMUTABLE,
    )

    private fun planNextChange(app: Context, next: ZonedDateTime?, now: ZonedDateTime = ZonedDateTime.now()) {
        main.removeCallbacksAndMessages(null)
        // The timer stands still while the phone sleeps, so the time is also checked when the screen turns on.
        if (next != null) main.postDelayed({ refresh(app) }, Duration.between(now, next).toMillis() + 1)
        listenForScreenOn(app, next != null)

        if (next == alarmAt) return
        alarmAt = next
        val alarms = app.getSystemService(AlarmManager::class.java)
        val intent = PendingIntent.getBroadcast(
            app, 0,
            Intent(app, WidgetClockReceiver::class.java).setAction(WidgetClockReceiver.ACTION_NEXT_CHANGE),
            PendingIntent.FLAG_IMMUTABLE,
        )
        // RTC doesn't wake the phone. Nobody sees the widget while it sleeps.
        if (next == null) alarms.cancel(intent)
        else alarms.setWindow(AlarmManager.RTC, next.toInstant().toEpochMilli(), ALARM_WINDOW_MS, intent)
    }

    private fun listenForScreenOn(app: Context, listen: Boolean) {
        if (listen == (screenOn != null)) return
        screenOn?.let(app::unregisterReceiver)
        screenOn = if (!listen) null else object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) = draw(app)
        }.also {
            ContextCompat.registerReceiver(
                app, it, IntentFilter(Intent.ACTION_SCREEN_ON), ContextCompat.RECEIVER_NOT_EXPORTED,
            )
        }
    }

    /** It is off in the manifest, so without a widget Android never starts the app for a clock change. */
    private fun setClockReceiver(app: Context, state: Int) {
        val receiver = ComponentName(app, WidgetClockReceiver::class.java)
        if (app.packageManager.getComponentEnabledSetting(receiver) != state) {
            app.packageManager.setComponentEnabledSetting(receiver, state, PackageManager.DONT_KILL_APP)
        }
    }

    private fun widgetIds(app: Context): IntArray =
        AppWidgetManager.getInstance(app)?.getAppWidgetIds(ComponentName(app, ProfileWidget::class.java)) ?: IntArray(0)
}

/** Android calls this when a widget is added or removed, after a restart and after an app update. It never switches. */
class ProfileWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) =
        ProfileWidgets.redraw(context.applicationContext)

    override fun onDisabled(context: Context) = ProfileWidgets.stop(context.applicationContext)
}

/** A tap on the widget. Only the widget's own PendingIntent reaches it. */
class ProfileSwitchReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        SnapEngine.store.update { it.afterWidgetTap(ZonedDateTime.now().minuteOfDay) }
        ProfileWidgets.refresh(context.applicationContext)
    }
}

/** The alarm at the next change, and Android's own news that the clock, its format, the time zone or the language changed. */
class WidgetClockReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            ACTION_NEXT_CHANGE, Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED, Intent.ACTION_LOCALE_CHANGED ->
                ProfileWidgets.refresh(context.applicationContext)
        }
    }

    companion object {
        /** The alarm's own action. It isn't in the manifest, so only an Intent that names this receiver brings it. */
        const val ACTION_NEXT_CHANGE = "com.heykay.snapkeymap.WIDGET_NEXT_CHANGE"
    }
}
