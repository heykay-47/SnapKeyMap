# Gesture actions

For each gesture (`Press`, `Double press`, `Triple press`, `Press & hold`, `Tap, then hold`) the user picks an action from a searchable list. When the Snap Key is pressed that way, the action runs.

## Sub-features

- `pick-device`: built-in actions grouped under `Phone`, `Connections & settings`, `Screen & navigation`, `Music & video` and `Open`. Examples: `Flashlight on / off`, `Do Not Disturb on / off`, `Take a screenshot`, `Circle to Search`, `Play / pause`, `Camera`.
- `pick-flashlight`: on a phone that can change the brightness, `Flashlight on / off` opens a `Flashlight` dialog with a slider (`Flashlight brightness`), `Use phone default`, `Cancel` and `Save`. The light turns on at the first change and off when the dialog closes, the app is left or the phone locks. The row on Home then reads `Flashlight on / off, 50%`, or `Flashlight on / off` for the phone's default. Other phones have no dialog, and a tap assigns the action at once. The Find X9 reports 4 levels with default 2, so its slider has 25, 50, 75 and 100%.
- `pick-ringer`: `Ringer mode` opens a preset sheet, with `New preset` and `Edit <modes>`. The editor offers Preview, Save, Cancel and Delete. With Silent in the preset and no Shizuku, `Why?` expands the explanation inline and turns into `Hide`; no dialog opens over the sheet. Selecting a preset assigns its cycle, such as `Ring → Vibrate → Silent`.
- `pick-stopwatch`: `Stopwatch start / stop` under `Phone`. One press starts it, the next stops it and shows the time. All gestures share one stopwatch.
- `pick-timer`: `Timer…` under `Phone` opens a dialog with quick lengths (`1 minute` to `1 hour`), `Hours`, `Minutes` and `Seconds` fields, and `Save`. The row on Home then reads `Timer for 5 minutes`.
- `pick-switch`: `Wi-Fi on / off`, `Bluetooth on / off`, `Mobile data on / off`, `Auto-rotate on / off`, `Location on / off` and `Airplane mode on / off` under `Connections & settings`. They need Shizuku. `Wi-Fi panel`, `Bluetooth settings` and `Internet / mobile data panel` stay under `Open`.
- `pick-app`: launcher apps, found with `Search actions and apps`.
- `pick-open-or-leave`: the `Open or leave` switch under the `Open an app` header. It applies to the current app at once, or else to the app picked next. The row on Home then reads `Open or leave <app>`.
- `pick-more`: under the `More` header, `Call a contact…` (the system contact picker), `Open a link…` (a dialog with a `Link` field and `Save`), `Run a Tasker task…`, `Send a broadcast…`, `App shortcut…`.
- `pick-tasker`: `Run a Tasker task…` opens Tasker's own task picker, and the row on Home then reads `Tasker: <task>`. Without Tasker it shows `Tasker isn't installed…`. The first pick opens `Allow SnapKey Map to run Tasker tasks?`, and `Allow` opens Android's prompt.
- `pick-broadcast`: `Send a broadcast…` opens a dialog with an `Action` field, an `App: Any app` button, `Cancel` and `Save`. The button opens `Choose an app`, a page with `Any app`, a search and the launcher apps. A choice there, or Back, returns to the dialog with the typed text. The row on Home then reads `Broadcast: <action>` or `Broadcast to <app>: <action>`.
- `pick-nothing`: `Do nothing`, at the top outside the sections.
- `pick-lock-screen`: near the top, the `On the lock screen` row shows `Same action`, `Do nothing` or another action. It opens a page titled `On the lock screen` with the same list plus `Same action`, and without `Vibration` and the `Open or leave` switch. A choice returns to the gesture's picker, not to Home. Home's row then adds `Lock screen: <action>` if it differs from the normal action.
- `pick-vibration`: near the top, the `Vibration` row opens a sheet of choices: `Off`, `Tick`, `Click`, `Heavy click`, `Double click` and `Long buzz`, with the default marked `Default` and a `Preview <pattern>` button on each. Picking one saves it at once and plays it. For a Ringer action the sheet lists each of its modes instead (Vibrate also offers its default, `Triple click`). All Ringer actions share these. One choice covers the actions in every Profile, the Lock-screen action and App rules. If only some of them are Ringer actions, the sheet shows both parts. The row is hidden while the gesture does nothing in all of these places.
- `pick-in-app`: the same list for one app, opened from its App rule. See [Timing and settings](./timing-and-settings.md).
- `run-action`: a real key press runs the chosen action.
- `try-action`: [Try a gesture](./try-gesture.md) runs an assigned action without proving key detection.

## How to get to it (user POV)

- Home → a gesture row (`Press`, `Double press`, `Triple press`, `Press & hold`, `Tap, then hold`). The picker's title is the gesture's name.
- During setup, the last page offers the same picker.

## Driving it with sk

Preconditions:

- Baseline from the README.
- Write down the current action under each gesture row from `sk ui home`. Scroll the status card offscreen before tapping a gesture row.
- For `run-action`: the status card reads `Ready`, no schedule applies now (Home would say that another Profile is in use), and the user is there to press the key.

- **Open the picker.** Run `sk tap Press --expect "Search actions and apps"`, then `sk ui picker`. `Current` shows the existing action when one is set (not for Do nothing), and the selected row has the `Selected` check.
- **Choose an action.** Run `sk tap "Flashlight on / off" --expect "Use phone default"`, then `sk tap Save --expect "What the Snap Key does"`. Choosing an action returns to Home, and the `Press` row now reads `Flashlight on / off`. Save `sk ui after-pick`.
- **Confirm it persists.** Run `sk tap Settings --expect Back`, then `sk back`, then `sk ui persisted`. The row still reads `Flashlight on / off`.
- **Choose a vibration.** Open `Press` again, then `sk tap Vibration --expect Default` and `sk ui vibration`. Record the selected choice, tap another one, and capture `sk state after-vibration`; `dumpsys vibrator_manager` should show the new pattern. Leave with `sk back` twice, reopen, and show the choice persisted. Restore the recorded choice.
- **Run it.** Run `sk state before-press`, then ask the user for one single press. Run `sk state after-press` and `sk shot after-press`. Proof requires torch lines with the app's PID and a recent `Last: press` on the card. Ask for a second press and verify the torch returns to its starting state.
- **Flashlight brightness.** Start with the light off and `sk logcat start`. Open the dialog, move the slider and check that the light follows. Android logs `Torch strength for camera id 0 changed to <level> for client PID <pid>` for each change. On ColorOS, SystemUI's PID sets its own level right after the light comes on, so the last line must be the app's PID with the chosen level. `dumpsys media.camera` may not list it. Leave in each way (Cancel, Save, back, home, lock the phone) and check after each that the light is off. Save 25%, press, press again, and repeat with 100%. The user confirms the difference by eye.
- **Open or leave.** Turn on `Open or leave`, pick a harmless app that has no App rule, and start from the home screen. Ask for one press: the app opens. Ask for another once it shows: the home screen returns. `sk doctor` prints the foreground window after each press.
- **Stopwatch.** Make sure none is running, then ask for one press. With notifications allowed, `Stopwatch running` counts up in the shade with a `Stop` button. Ask for a second press: `Stopwatch: <time>` shows for about 5 s, even with Show confirmations off, and stays as a notification. Never leave one running.
- **Timer.** Ask before you start one, because it rings in the user's clock app. Pick a length with time to spare, check it in the clock app and cancel it there.
- **Phone switches.** Ask before each one, record the state first and put it back. With Shizuku running and allowed, one press shows, for example, `Bluetooth off` and a second press `Bluetooth on`. Prove each with a read-only check before and after:
  - Wi-Fi: `cmd wifi status`. Bluetooth: `settings get global bluetooth_on`. Location: `cmd location is-location-enabled`.
  - Mobile data: `settings get global mobile_data<id>`, where `<id>` is `settings get global multi_sim_data_call`.
  - Auto-rotate: `settings get system accelerometer_rotation`. Airplane mode: `cmd connectivity airplane-mode`.
  - Don't turn off Wi-Fi or turn on airplane mode while adb runs over Wi-Fi. Either can also stop Shizuku.
  - Without Shizuku, a press opens the matching settings page. The first press says why, and later ones only open the page.
- **Lock-screen action.** Record the row's `Lock screen:` line, if any. Run `sk tap Press --expect "On the lock screen"`, then `sk tap "On the lock screen" --expect "Same action"`, `sk tap "Flashlight on / off" --expect "Use phone default"` and `sk tap Save --expect Vibration`. Go back and save `sk ui lock-line`. `sk` refuses to drive a locked phone, so ask the user to lock it, wake the screen and press once, and compare `sk state` before and after. Unlock, ask for another press and show that the normal action ran.
- **Tasker task.** Needs Tasker and a harmless task that the user names, such as one that only shows a message. Ask before you change any Tasker setting, and put it back afterwards. A press shows `Sent to Tasker: <task>`, which is not proof: check that the task's own effect happened. Then turn off Allow External Access, turn Tasker off, and rename the task, one at a time. Each press must name that one problem and the task must not run.
- **Broadcast, without another app.** These checks use only adb and apps already on the phone. Restore the recorded action afterwards.
  - Refused: save the action `android.intent.action.BOOT_COMPLETED` with `Any app` and run it. `Android doesn't let apps send …` shows, and Press history says `Didn't run`. Android refuses it before any app sees it. This proves the error path.
  - Sent: save a made-up action such as `com.example.SNAPKEY_<time>` with `Any app` and run it. `Broadcast sent` shows. Then `adb shell dumpsys activity broadcast-stats | grep -A 3 SNAPKEY_<time>` should list the action with `com.heykay.snapkeymap` as its sender. This proves that Android took the broadcast from SnapKey Map, not that an app received it. The command comes from Android's source and hasn't been tried on this phone.
  - Not sent: with the user's agreement, choose an app they don't need running, force-stop it with `adb shell am force-stop <package>`, and run the action. The message says it was force-stopped. Open that app again afterwards.
- **Broadcast, received.** Only an app that listens can prove this, such as a MacroDroid macro with an Intent Received trigger that shows a message. Choose MacroDroid as the app, run it and check for the macro's own message. Ask the user before you install one.
- **Restore.** Open `Press` again, set `Open or leave` back to what it was, set the Lock-screen action back to what it was, and choose the action you recorded (search it with `/mnt/c/platform-tools/adb.exe shell input text`, or scroll to it). Show the row with its original value in `sk ui restored`.

## Gotchas

- `Open or leave` ignores a press for up to 1.5 s while the app is still opening or closing. `uiautomator` suspends the service, so after `sk ui` switch to another app and back before you test leaving. Otherwise the press may open the app again.
- Actions marked as needing the service (`Take a screenshot`, `Lock the screen`, `Go back`, …) do nothing while `accessibility service: off`.
- With `Double press` or `Tap, then hold` set, a single press waits for the double-press window before it runs. Wait about 1 s before `sk state after-press`.
- With `Triple press` set, `Double press` waits for the same window after its release, and two presses with no `Double press` action only change `Last:` to `double press`. Three presses run `Triple press` on the third press.
- `Triple press` shows `Your phone doesn't report when you let go of the key…` and can't be tapped when the taught log line doesn't report releases.
- `Press & hold` and `Tap, then hold` show `Your phone doesn't report holding the key…` and can't be tapped when the taught key can't detect holds.
- Choosing `Do Not Disturb on / off`, or `Ringer mode` with Silent and no Shizuku, opens an `Allow Do Not Disturb access?` dialog instead of returning Home. Its buttons are `Not now` (`Done` once access is granted) and one confirm: `Allow with Shizuku` when Shizuku is available and hasn't failed, otherwise `Open settings`. It returns Home by itself once access is granted.
- Running `Do Not Disturb on / off` (or Silent without Shizuku) while unlocked and without DND access opens one `Allow Do Not Disturb access?` dialog over the current app, with a `Don't ask again` checkbox and two buttons, `Not now` and one confirm: `Allow with Shizuku` when Shizuku is available and hasn't failed, otherwise `Open settings`. The checkbox is saved as soon as it is ticked, so it also holds after `Open settings`. Granting the access clears it. It closes by itself once access is granted. An action that needs the SnapKey Map service while it's off opens `Turn on the SnapKey Map service?` with the same checkbox, `Not now` and `Open settings`. While locked, the action shows a toast instead. Granting access changes phone settings, so ask the user before you tap a grant button.
- Injected key events (`input keyevent`) skip precise `getevent` detection and arrive about 2 ms apart, inside the 3 ms dedupe window. They are not proof of a real press. Use the real key.
- Oppo's own Snap Key action must be `None` (the phone's Settings › Snap Key), or Oppo's action runs as well and muddies the side-effect proof.
