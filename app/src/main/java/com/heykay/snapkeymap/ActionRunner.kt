package com.heykay.snapkeymap

import android.accessibilityservice.AccessibilityService
import android.app.KeyguardManager
import android.app.NotificationManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraAccessException
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.AlarmClock
import android.provider.MediaStore
import android.provider.Settings
import android.view.KeyEvent
import android.widget.Toast
import androidx.annotation.RequiresApi
import androidx.annotation.StringRes
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/** Runs a [SnapAction]. Called on the main thread. */
object ActionRunner {
    private val torchState = MutableStateFlow<Torch?>(null)
    /** Null until the app has found the flashlight, and on a phone without one. */
    internal val torch: StateFlow<Torch?> = torchState.asStateFlow()
    private var torchSearch: Job? = null
    private var torchOn: Boolean? = null
    private var torchUnavailable = false
    private val torchLevel = TorchLevelHold()
    private class TorchToggle(val action: SnapAction, val alwaysConfirm: Boolean, val onResult: (ActionResult) -> Unit)
    /** A toggle that waits for Android to say whether the flashlight is on. */
    private var pendingTorchToggle: TorchToggle? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val ringerMutex = Mutex()
    /** Why a switch opened a settings page, as already told since a switch last worked. */
    private val toldProblems = mutableSetOf<SwitchProblem>()

    fun init(context: Context) {
        watchTorch(context)
    }

    /** Vibrates for [gesture], then runs [action]. A Ringer action vibrates for its new mode instead. */
    fun runGesture(
        context: Context,
        config: Config,
        gesture: Gesture,
        action: SnapAction,
        alwaysConfirm: Boolean = false,
        onResult: (ActionResult) -> Unit = {},
    ) {
        if (action == SnapAction.NoAction) return
        if (action !is SnapAction.Ringer) vibrate(context, config.vibration(gesture))
        run(context, action, alwaysConfirm, onResult)
    }

    /**
     * Every branch returns its [ActionResult]. An action that finishes later returns [ActionResult.Started] and passes
     * the real result to [onResult] itself, after this function has returned.
     */
    fun run(context: Context, action: SnapAction, alwaysConfirm: Boolean = false, onResult: (ActionResult) -> Unit = {}) {
        val result = try {
            when (action) {
                SnapAction.NoAction -> return
                is SnapAction.OpenApp -> openApp(context, action)
                is SnapAction.OpenShortcut -> {
                    val intent = Intent.parseUri(action.intentUri, Intent.URI_INTENT_SCHEME).apply {
                        selector = null
                        removeFlags(
                            Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION or
                                Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION or Intent.FLAG_GRANT_PREFIX_URI_PERMISSION,
                        )
                    }
                    if (intent.action == Intent.ACTION_CALL) {
                        notRun(context, R.string.direct_dial_unsupported)
                    } else start(context, intent)
                }
                is SnapAction.OpenLink -> start(
                    context,
                    Intent(Intent.ACTION_VIEW, Uri.parse(action.url)).addCategory(Intent.CATEGORY_BROWSABLE),
                )
                is SnapAction.CallContact -> start(
                    context,
                    Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + Uri.encode(action.number))),
                )
                is SnapAction.Timer -> startTimer(context, action, alwaysConfirm)
                is SnapAction.TaskerTask -> runTaskerTask(context, action, alwaysConfirm, onResult)
                is SnapAction.SendBroadcast -> runBroadcast(context, action, alwaysConfirm)
                is SnapAction.Device -> runDevice(context, action.action, alwaysConfirm, onResult)
                is SnapAction.Flashlight -> toggleTorch(context, action.percent, alwaysConfirm, onResult)
                is SnapAction.Ringer -> cycleRinger(context, action, alwaysConfirm, onResult)
            }
        } catch (e: ActivityNotFoundException) {
            notRun(context, R.string.no_app_can_do, action.label(context.texts))
        } catch (e: Exception) {
            val texts = context.texts
            notRun(context, failureMessage(texts, texts.get(R.string.run_action_failed, action.label(texts)), e))
        }
        onResult(result)
    }

    private fun openApp(context: Context, action: SnapAction.OpenApp): ActionResult {
        val intent = context.packageManager.getLaunchIntentForPackage(action.packageName)
            ?: return notRun(context, R.string.app_not_installed_any_more, action.appName)
        intent.addFlags(Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        if (!action.leaveWhenInFront) return start(context, intent)
        if (SnapAccessibilityService.instance == null) {
            start(context, intent)
            return ActionResult.Started(needAccess(context, AccessNeed.SERVICE, R.string.service_needed_to_leave))
        }
        return when (SnapEngine.openOrLeave(action.packageName)) {
            AppStep.OPEN -> start(context, intent)
            AppStep.LEAVE -> global(context, AccessibilityService.GLOBAL_ACTION_HOME)
            AppStep.WAIT -> ActionResult.NotRun(context.texts.get(R.string.app_still_moving, action.appName))
        }
    }

    private fun runDevice(
        context: Context, action: DeviceAction, alwaysConfirm: Boolean, onResult: (ActionResult) -> Unit,
    ): ActionResult {
        return when (action) {
            DeviceAction.FLASHLIGHT -> toggleTorch(context, percent = null, alwaysConfirm, onResult)
            DeviceAction.DO_NOT_DISTURB -> toggleDoNotDisturb(context, alwaysConfirm)
            DeviceAction.STOPWATCH -> stopStopwatch(context) ?: startStopwatch(context, alwaysConfirm)
            DeviceAction.WIFI -> toggleSwitch(context, PhoneSwitch.WIFI, alwaysConfirm, onResult)
            DeviceAction.BLUETOOTH -> toggleSwitch(context, PhoneSwitch.BLUETOOTH, alwaysConfirm, onResult)
            DeviceAction.MOBILE_DATA -> toggleSwitch(context, PhoneSwitch.MOBILE_DATA, alwaysConfirm, onResult)
            DeviceAction.AUTO_ROTATE -> toggleSwitch(context, PhoneSwitch.AUTO_ROTATE, alwaysConfirm, onResult)
            DeviceAction.LOCATION -> toggleSwitch(context, PhoneSwitch.LOCATION, alwaysConfirm, onResult)
            DeviceAction.AIRPLANE_MODE -> toggleSwitch(context, PhoneSwitch.AIRPLANE_MODE, alwaysConfirm, onResult)
            DeviceAction.SCREENSHOT -> global(context, AccessibilityService.GLOBAL_ACTION_TAKE_SCREENSHOT)
            DeviceAction.CIRCLE_TO_SEARCH -> if (CircleToSearch.start()) ActionResult.Started() else {
                notRun(context, R.string.circle_to_search_unavailable)
            }
            DeviceAction.LOCK_SCREEN -> global(context, AccessibilityService.GLOBAL_ACTION_LOCK_SCREEN)
            DeviceAction.NOTIFICATIONS -> global(context, AccessibilityService.GLOBAL_ACTION_NOTIFICATIONS)
            DeviceAction.QUICK_SETTINGS -> global(context, AccessibilityService.GLOBAL_ACTION_QUICK_SETTINGS)
            DeviceAction.RECENT_APPS -> global(context, AccessibilityService.GLOBAL_ACTION_RECENTS)
            DeviceAction.HOME -> global(context, AccessibilityService.GLOBAL_ACTION_HOME)
            DeviceAction.BACK -> global(context, AccessibilityService.GLOBAL_ACTION_BACK)
            DeviceAction.POWER_MENU -> global(context, AccessibilityService.GLOBAL_ACTION_POWER_DIALOG)
            DeviceAction.PLAY_PAUSE -> mediaKey(context, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
            DeviceAction.NEXT_TRACK -> mediaKey(context, KeyEvent.KEYCODE_MEDIA_NEXT)
            DeviceAction.PREVIOUS_TRACK -> mediaKey(context, KeyEvent.KEYCODE_MEDIA_PREVIOUS)
            DeviceAction.MEDIA_VOLUME_UP -> mediaVolume(context, AudioManager.ADJUST_RAISE)
            DeviceAction.MEDIA_VOLUME_DOWN -> mediaVolume(context, AudioManager.ADJUST_LOWER)
            DeviceAction.MEDIA_MUTE -> mediaVolume(context, AudioManager.ADJUST_TOGGLE_MUTE)
            DeviceAction.VOLUME_PANEL -> mediaVolume(context, AudioManager.ADJUST_SAME)
            DeviceAction.CAMERA -> {
                val locked = context.getSystemService(KeyguardManager::class.java).isKeyguardLocked
                start(
                    context,
                    Intent(
                        if (locked) MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA_SECURE
                        else MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA,
                    ),
                )
            }
            DeviceAction.VIDEO_CAMERA -> start(context, Intent(MediaStore.INTENT_ACTION_VIDEO_CAMERA))
            DeviceAction.ASSISTANT -> try {
                start(context, Intent(Intent.ACTION_VOICE_COMMAND))
            } catch (e: ActivityNotFoundException) {
                start(context, Intent(Intent.ACTION_ASSIST))
            }
            DeviceAction.WIFI_PANEL -> start(context, Intent(Settings.Panel.ACTION_WIFI))
            DeviceAction.BLUETOOTH_SETTINGS -> start(context, Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
            DeviceAction.NFC_PANEL -> start(context, Intent(Settings.Panel.ACTION_NFC))
            DeviceAction.INTERNET_PANEL -> start(context, Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY))
        }
    }

    /** Passes the real result to [onResult] once the switch was read again. */
    private fun toggleSwitch(
        context: Context, switch: PhoneSwitch, alwaysConfirm: Boolean, onResult: (ActionResult) -> Unit,
    ): ActionResult {
        scope.launch {
            val result = try {
                when (val outcome = toggle(switch, AndroidSwitchPhone(context.applicationContext))) {
                    is SwitchResult.Changed -> {
                        toldProblems.clear()
                        confirm(context, if (outcome.on) switch.onText else switch.offText, alwaysConfirm)
                    }
                    SwitchResult.Unconfirmed -> ActionResult.Started()
                    SwitchResult.InCall -> notRun(context, R.string.switch_in_call)
                    is SwitchResult.NeedsUser -> openSwitchPage(context, switch, outcome.why, alwaysConfirm)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                notRun(context, R.string.switch_failed)
            }
            onResult(result)
        }
        return ActionResult.Started()
    }

    /** Says why only once, because the page already shows that something else happened. While locked it isn't visible yet. */
    private fun openSwitchPage(
        context: Context, switch: PhoneSwitch, why: SwitchProblem, alwaysConfirm: Boolean,
    ): ActionResult {
        // Not every phone has every page.
        (switch.pages.toList() + Settings.ACTION_SETTINGS).first { page ->
            try {
                start(context, Intent(page))
                true
            } catch (_: ActivityNotFoundException) {
                false
            }
        }
        val texts = context.texts
        val locked = context.getSystemService(KeyguardManager::class.java).isKeyguardLocked
        val message = texts.get(why.message).let { if (locked) texts.get(R.string.switch_unlock, it) else it }
        // With the screen off nobody reads it, so the next press says it again.
        val firstTime = context.isScreenOn && toldProblems.add(why)
        if (firstTime || locked || alwaysConfirm) toast(context, message, long = true)
        return ActionResult.NotRun(message)
    }

    private fun startTimer(context: Context, action: SnapAction.Timer, alwaysConfirm: Boolean): ActionResult {
        val started = start(
            context,
            Intent(AlarmClock.ACTION_SET_TIMER)
                .putExtra(AlarmClock.EXTRA_LENGTH, action.seconds)
                .putExtra(AlarmClock.EXTRA_SKIP_UI, true),
        )
        // Without the service, Android can block the clock app from opening and not say so. Try runs from an open screen.
        if (alwaysConfirm || SnapAccessibilityService.instance != null) {
            val texts = context.texts
            confirm(context, texts.get(R.string.timer_sent, durationText(texts, action.seconds)), alwaysConfirm)
        }
        return started
    }

    /** Passes the real result to [onResult] once Tasker has answered. */
    private fun runTaskerTask(
        context: Context, action: SnapAction.TaskerTask, alwaysConfirm: Boolean, onResult: (ActionResult) -> Unit,
    ): ActionResult {
        val app = context.applicationContext
        val texts = app.texts
        scope.launch {
            val result = try {
                val tasker = InstalledTasker(app)
                // A question to a stuck Tasker can't be interrupted, so it runs apart from the wait for its answer.
                val check = scope.async(Dispatchers.IO) { taskerStatus(tasker, action.task) }
                val status = withTimeoutOrNull(TASKER_ANSWER_MS) { check.await() } ?: TaskerStatus.NO_ANSWER
                val message = status.message(texts, action.task)
                if (status == TaskerStatus.READY) {
                    tasker.send(action.task)
                    confirm(app, message, alwaysConfirm)
                    // Sent, but Tasker doesn't say whether the task ran.
                    ActionResult.Started()
                } else if (status == TaskerStatus.NOT_ALLOWED && AccessPrompts.ask(app, AccessNeed.TASKER)) {
                    ActionResult.NotRun(message)
                } else {
                    notRun(app, message, long = true)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                notRun(app, failureMessage(texts, texts.get(R.string.run_action_failed, action.label(texts)), e))
            }
            onResult(result)
        }
        return ActionResult.Started()
    }

    private fun runBroadcast(context: Context, action: SnapAction.SendBroadcast, alwaysConfirm: Boolean): ActionResult {
        val status = sendBroadcast(action, AndroidBroadcastPhone(context))
        val message = status.message(context.texts, action)
        if (status != BroadcastStatus.SENT) return notRun(context, message, long = true)
        confirm(context, message, alwaysConfirm)
        return ActionResult.Started()
    }

    private fun startStopwatch(context: Context, alwaysConfirm: Boolean): ActionResult {
        val now = SystemClock.elapsedRealtime()
        Stopwatch(context).start(now, bootCount(context))
        Notifications.showStopwatchRunning(context, now)
        return confirm(context, R.string.stopwatch_started, alwaysConfirm)
    }

    /** Shows the time even with confirmations off, since it is the point of the action. Null if none was running. */
    internal fun stopStopwatch(context: Context): ActionResult? {
        val ms = Stopwatch(context).stop(SystemClock.elapsedRealtime(), bootCount(context)) ?: return null
        val texts = context.texts
        val result = texts.get(R.string.stopwatch_result, stopwatchTime(texts, ms))
        Notifications.showStopwatchResult(context, result)
        toast(context, result, long = true)
        return ActionResult.Done(result)
    }

    /** Android raises it at every start, before other apps run. Without it a reboot can't be told, so this throws. */
    private fun bootCount(context: Context): Int =
        Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT)

    /** Android can block an app from opening and not say so. */
    private fun start(context: Context, intent: Intent): ActionResult {
        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        return ActionResult.Started()
    }

    private fun global(context: Context, id: Int): ActionResult {
        val service = SnapAccessibilityService.instance
            ?: return ActionResult.NotRun(needAccess(context, AccessNeed.SERVICE, R.string.service_needed))
        return if (service.performGlobalAction(id)) ActionResult.Started()
        else ActionResult.NotRun(context.texts.get(R.string.android_refused))
    }

    private fun mediaVolume(context: Context, direction: Int): ActionResult {
        context.getSystemService(AudioManager::class.java)
            .adjustStreamVolume(AudioManager.STREAM_MUSIC, direction, AudioManager.FLAG_SHOW_UI)
        return ActionResult.Started()
    }

    private fun mediaKey(context: Context, keyCode: Int): ActionResult {
        val audio = context.getSystemService(AudioManager::class.java)
        audio.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, keyCode))
        audio.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, keyCode))
        return ActionResult.Started()
    }

    /** Finds the flashlight and starts to follow it. The first answer from Android runs the waiting toggle. */
    private fun watchTorch(context: Context) {
        if (torch.value != null || torchSearch?.isActive == true) return
        val app = context.applicationContext
        torchSearch = scope.launch {
            try {
                val cameras = app.getSystemService(CameraManager::class.java)
                val found = withContext(Dispatchers.IO) { findTorch(cameras) }
                if (found == null) {
                    refusePendingTorchToggle(app) { app.texts.get(R.string.flashlight_missing) }
                } else {
                    followTorch(app, cameras, found.cameraId)
                    torchState.value = found
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                refusePendingTorchToggle(app) { action ->
                    failureMessage(app.texts, app.texts.get(R.string.run_action_failed, action.label(app.texts)), e)
                }
            }
        }
    }

    private fun followTorch(app: Context, cameras: CameraManager, id: String) {
        cameras.registerTorchCallback(object : CameraManager.TorchCallback() {
            override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
                if (cameraId != id) return
                torchUnavailable = false
                torchOn = enabled
                if (!enabled) torchLevel.stop()
                pendingTorchToggle?.let { pending ->
                    pendingTorchToggle = null
                    run(app, pending.action, pending.alwaysConfirm, pending.onResult)
                }
            }

            @RequiresApi(Build.VERSION_CODES.TIRAMISU)
            override fun onTorchStrengthLevelChanged(cameraId: String, newStrengthLevel: Int) {
                if (cameraId != id) return
                val level = torchLevel.repair(newStrengthLevel, SystemClock.elapsedRealtime()) ?: return
                runCatching { cameras.turnOnTorchWithStrengthLevel(id, level) }
            }

            override fun onTorchModeUnavailable(cameraId: String) {
                if (cameraId != id) return
                torchLevel.stop()
                torchUnavailable = true
                torchOn = null
                refusePendingTorchToggle(app) { app.texts.get(R.string.flashlight_in_use) }
            }
        }, Handler(Looper.getMainLooper()))
    }

    private fun refusePendingTorchToggle(context: Context, reason: (SnapAction) -> String) {
        val pending = pendingTorchToggle ?: return
        pendingTorchToggle = null
        pending.onResult(notRun(context, reason(pending.action)))
    }

    /** [percent] is null for the phone's default brightness. */
    private fun toggleTorch(
        context: Context, percent: Int?, alwaysConfirm: Boolean, onResult: (ActionResult) -> Unit,
    ): ActionResult {
        if (torchUnavailable) return notRun(context, R.string.flashlight_in_use)
        val torch = torch.value
        val current = torchOn
        if (torch == null || current == null) {
            // Registration delivers the real initial state asynchronously, including Quick Settings changes.
            val pending = pendingTorchToggle
            if (pending == null) {
                val action = percent?.let(SnapAction::Flashlight) ?: SnapAction.Device(DeviceAction.FLASHLIGHT)
                pendingTorchToggle = TorchToggle(action, alwaysConfirm, onResult)
                watchTorch(context)
                return ActionResult.Started()
            }
            pendingTorchToggle = null
            val cancelled = ActionResult.NotRun(context.texts.get(R.string.flashlight_cancelled))
            pending.onResult(cancelled)
            return cancelled
        }
        when (val step = torchStep(current, percent, torch.levels)) {
            TorchStep.TurnOff -> darkenTorch(context, torch.cameraId)
            is TorchStep.TurnOn -> lightTorch(context, torch.cameraId, step.level)
        }
        torchOn = !current
        val text = if (current) R.string.flashlight_off else R.string.flashlight_on
        return if (alwaysConfirm) confirm(context, text, alwaysConfirm) else ActionResult.Done(context.texts.get(text))
    }

    private fun darkenTorch(context: Context, id: String) {
        torchLevel.stop()
        context.getSystemService(CameraManager::class.java).setTorchMode(id, false)
    }

    private fun lightTorch(context: Context, id: String, level: Int?) {
        val cameras = context.getSystemService(CameraManager::class.java)
        torchLevel.stop()
        turnTorchOn(
            level,
            atLevel = {
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) error("Brightness levels need Android 13")
                cameras.turnOnTorchWithStrengthLevel(id, it)
                torchLevel.start(it, SystemClock.elapsedRealtime())
            },
            atDefault = { cameras.setTorchMode(id, true) },
        )
    }

    /**
     * Lights the flashlight as a press would, so the user sees [percent], or the phone's default for null. False if it
     * can't. End it with [endTorchPreview].
     */
    internal fun previewTorch(context: Context, percent: Int?): Boolean {
        val torch = torch.value ?: return false
        val lit = runCatching {
            // The phone picks its default only when the light comes on, so a light that is on goes off first.
            if (percent == null) darkenTorch(context, torch.cameraId)
            lightTorch(context, torch.cameraId, percent?.let { torch.levels?.level(it) })
        }
        if (lit.isFailure) return false
        if (torchOn != null) torchOn = true
        return true
    }

    /** Turns the light off. An error isn't shown, because a camera in use has already turned the light off itself. */
    internal fun endTorchPreview(context: Context) {
        val torch = torch.value ?: return
        runCatching { darkenTorch(context, torch.cameraId) }
        if (torchOn != null) torchOn = false
    }

    private fun cycleRinger(
        context: Context, action: SnapAction.Ringer, alwaysConfirm: Boolean, onResult: (ActionResult) -> Unit,
    ): ActionResult {
        val app = context.applicationContext
        scope.launch {
            ringerMutex.withLock {
                val result = try {
                    changeRinger(app, action, alwaysConfirm)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    notRun(app, failureMessage(app.texts, app.getString(R.string.change_ringer_failed), e))
                }
                onResult(result)
            }
        }
        return ActionResult.Started()
    }

    private suspend fun changeRinger(context: Context, action: SnapAction.Ringer, alwaysConfirm: Boolean): ActionResult {
        val audio = context.getSystemService(AudioManager::class.java)
        val externalMode = audio.ringerMode
        if (canUseNativeSilent()) {
            // DND can mask the internal mode as Silent through AudioManager's public getter.
            val internalMode = runCatching {
                Settings.Global.getInt(context.contentResolver, Settings.Global.MODE_RINGER, externalMode)
            }.getOrDefault(externalMode)
            val next = action.nextMode(ringerMode(internalMode))
            val result = try {
                setRingerWithShizuku(context, next.audioMode)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }
            if (result?.exitCode == 0) {
                vibrateRinger(context, next)
                return confirm(context, next.label, alwaysConfirm)
            }
        }
        val canSilence = context.getSystemService(NotificationManager::class.java).isNotificationPolicyAccessGranted
        return when (val step = fallbackRinger(action, ringerMode(externalMode), canSilence)) {
            FallbackRinger.NeedsAccess ->
                ActionResult.NotRun(needAccess(context, AccessNeed.DO_NOT_DISTURB, R.string.dnd_access_to_leave_silent))
            is FallbackRinger.Change -> {
                audio.ringerMode = step.mode.audioMode
                vibrateRinger(context, step.mode)
                if (step.skippedSilent) ActionResult.Done(
                    context.texts.get(step.mode.label),
                    needAccess(context, AccessNeed.DO_NOT_DISTURB, R.string.dnd_access_to_use_silent),
                ) else confirm(context, if (step.mode == RingerMode.SILENT) R.string.ringer_silent_with_dnd else step.mode.label, alwaysConfirm)
            }
        }
    }

    private fun ringerMode(mode: Int): RingerMode? = when (mode) {
        AudioManager.RINGER_MODE_NORMAL -> RingerMode.RING
        AudioManager.RINGER_MODE_VIBRATE -> RingerMode.VIBRATE
        AudioManager.RINGER_MODE_SILENT -> RingerMode.SILENT
        else -> null
    }

    private fun vibrateRinger(context: Context, mode: RingerMode) {
        vibrate(context, SnapEngine.store.config.value.vibration(mode))
    }

    private val RingerMode.audioMode: Int
        get() = when (this) {
            RingerMode.RING -> AudioManager.RINGER_MODE_NORMAL
            RingerMode.VIBRATE -> AudioManager.RINGER_MODE_VIBRATE
            RingerMode.SILENT -> AudioManager.RINGER_MODE_SILENT
        }

    private fun toggleDoNotDisturb(context: Context, alwaysConfirm: Boolean): ActionResult {
        val notifications = context.getSystemService(NotificationManager::class.java)
        if (!notifications.isNotificationPolicyAccessGranted) {
            return ActionResult.NotRun(needAccess(context, AccessNeed.DO_NOT_DISTURB, R.string.dnd_access_to_change))
        }
        val turnOn = notifications.currentInterruptionFilter == NotificationManager.INTERRUPTION_FILTER_ALL
        notifications.setInterruptionFilter(
            if (turnOn) NotificationManager.INTERRUPTION_FILTER_PRIORITY else NotificationManager.INTERRUPTION_FILTER_ALL,
        )
        // Android 15 doesn't let an app clear Do Not Disturb that the user or a schedule turned on.
        if (!turnOn && notifications.currentInterruptionFilter != NotificationManager.INTERRUPTION_FILTER_ALL) {
            val result = notRun(context, R.string.dnd_not_ours)
            try {
                start(context, Intent(ZEN_MODE_SETTINGS))
            } catch (_: ActivityNotFoundException) {
                start(context, Intent(Settings.ACTION_SOUND_SETTINGS))
            }
            return result
        }
        val done = confirm(context, if (turnOn) R.string.dnd_on else R.string.dnd_off, alwaysConfirm)
        // Android keeps Do Not Disturb off without an error if the user turned off SnapKey Map's own mode.
        val stillOff = turnOn && notifications.currentInterruptionFilter == NotificationManager.INTERRUPTION_FILTER_ALL
        return if (stillOff) ActionResult.Started() else done
    }

    private fun confirm(context: Context, @StringRes text: Int, alwaysConfirm: Boolean): ActionResult =
        confirm(context, context.texts.get(text), alwaysConfirm)

    private fun confirm(context: Context, text: String, alwaysConfirm: Boolean): ActionResult {
        if (alwaysConfirm || SnapEngine.store.config.value.showConfirmations) toast(context, text)
        return ActionResult.Done(text)
    }

    /** Asks for the access in a dialog or a message, and returns the message. */
    private fun needAccess(context: Context, need: AccessNeed, @StringRes text: Int): String {
        val message = context.texts.get(text)
        if (!AccessPrompts.ask(context, need)) toast(context, message)
        return message
    }

    private fun notRun(context: Context, @StringRes text: Int, vararg args: Any): ActionResult =
        notRun(context, context.texts.get(text, *args))

    private fun notRun(context: Context, message: String, long: Boolean = false): ActionResult {
        toast(context, message, long)
        return ActionResult.NotRun(message)
    }

    private fun toast(context: Context, text: String, long: Boolean = false) {
        val service = SnapAccessibilityService.instance
        if (service != null) service.showMessage(text, if (long) 5000 else 2000)
        else Toast.makeText(context, text, if (long) Toast.LENGTH_LONG else Toast.LENGTH_SHORT).show()
    }
}

// Settings.ACTION_ZEN_MODE_SETTINGS is hidden from the SDK.
private const val ZEN_MODE_SETTINGS = "android.settings.ZEN_MODE_SETTINGS"

/** Before Android 15, `cmd audio` has no set-ringer-mode yet still exits 0, so success can't be trusted. */
internal fun nativeSilentAvailable(sdk: Int, shizukuReady: Boolean): Boolean =
    sdk >= Build.VERSION_CODES.VANILLA_ICE_CREAM && shizukuReady

internal fun canUseNativeSilent(): Boolean = nativeSilentAvailable(Build.VERSION.SDK_INT, canUseShizuku())

/** A ringer change through AudioManager, which needs Do Not Disturb access to enter or leave Silent. */
internal sealed interface FallbackRinger {
    data object NeedsAccess : FallbackRinger
    data class Change(val mode: RingerMode, val skippedSilent: Boolean) : FallbackRinger
}

internal fun fallbackRinger(action: SnapAction.Ringer, current: RingerMode?, canSilence: Boolean): FallbackRinger = when {
    canSilence -> FallbackRinger.Change(action.nextMode(current), skippedSilent = false)
    current == RingerMode.SILENT -> FallbackRinger.NeedsAccess
    else -> FallbackRinger.Change(
        action.nextMode(current, allowSilent = false),
        skippedSilent = action.nextMode(current) == RingerMode.SILENT,
    )
}

/** [failure] says what failed, without a full stop. */
internal fun failureMessage(texts: Texts, failure: String, error: Exception): String = when (error) {
    is SecurityException -> texts.get(R.string.failure_not_allowed, failure)
    is CameraAccessException -> texts.get(R.string.failure_camera_in_use, failure)
    else -> failure
}
