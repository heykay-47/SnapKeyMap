# Roadmap

Have an idea? [Request a feature](https://github.com/heykay-47/SnapKeyMap/issues/new?template=feature_request.yml).

## Published on F-Droid

[F-Droid added SnapKey Map v1.2.0](https://f-droid.org/en/packages/com.heykay.snapkeymap/) on 30 November 2026. F-Droid reproduces the build from source and distributes the same developer-signed APK as GitHub Releases. You can switch download sources when you update without losing your mappings or log permission.

## Delivered in v1.4.0

More control over what each gesture does and when. Behaviour on other firmware may differ.

- [x] **Triple press.** A fifth gesture. When it has an action, a press or double press waits a split second to see if another press follows. It needs a phone that reports when you let go of the key.
- [x] **Lock-screen and Screen-off actions.** Choose what a gesture does while the phone is locked or the screen is off: the same action, nothing, or a different one. This replaces the lock next to each gesture. Gestures you had locked still do nothing on the lock screen. Actions that open something usually leave the screen dark, and not every phone reports the key with the screen off.
- [x] **App rules.** Pause SnapKey Map in one app, or give gestures different actions there. Apps you had paused stay paused.
- [x] **Profiles.** Keep several sets of actions and switch between them on Home or with a home screen widget. A schedule can use another Profile at the same time every day.
- [x] **Open or leave.** The press that opens an app can also go back to the home screen when that app is already in front.
- [x] **Stopwatch and Timer.** All gestures share one stopwatch. Timer starts a countdown in your clock app.
- [x] **Tasker tasks and broadcasts.** Run a Tasker task, or send a broadcast to an automation app such as MacroDroid or Automate. Running Tasker tasks was not tested on a phone.
- [x] **Phone switches.** Turn Wi-Fi, Bluetooth, mobile data, auto-rotate, location or airplane mode on or off with Shizuku. Without it, a press opens the matching settings.
- [x] **Flashlight brightness.** Set it for each Flashlight action, on phones with Android 13 or later that can change it.
- [x] **Vibration.** Choose the vibration for each gesture and each ringer mode, or turn it off. ([#81](https://github.com/heykay-47/SnapKeyMap/issues/81))
- [x] **Home, Settings, and Help & feedback.** Home has a main switch and lists what is left to set up. Settings and Help & feedback now have their own pages.
- [x] **Press history.** See what each of the last 50 presses did, or why nothing ran. The list is kept only in memory.
- [x] **SnapKey service tile.** Turn the accessibility service off before you open an app that refuses to work with it, then on again. Turning it on from the tile needs Shizuku. Without it, the tile opens Accessibility settings. ([#79](https://github.com/heykay-47/SnapKeyMap/issues/79))
- [x] **App icon shortcuts.** Long-press the app's icon to turn SnapKey Map on or off, or to teach the key again.
- [x] **Setup without the log permission.** If the phone refuses the permission, SnapKey Map can read the log through Shizuku instead. Gestures then work only while Shizuku runs. ([#78](https://github.com/heykay-47/SnapKeyMap/issues/78))
- [x] **More palettes.** Purple, Rose, Red and Teal.
- [x] **Camera on the lock screen.** When several apps offer a lock-screen camera and none is the default, Camera now opens your default camera or the phone's own. Before, Android opened its app chooser behind the lock screen, where nobody could see it.
- [x] **Accessibility.** TalkBack reads confirmations, page names and errors, and large text fits in more places.

## Delivered in v1.3.0

More ways to customise the app, clearer prompts and better accessibility.

- [x] **Themes.** Pick your phone's system colours (Android 12 and later) or a Blue, Green, Amber or Monochrome palette, choose light, dark or system, and turn on pure black for dark mode.
- [x] **Access prompts.** While the phone is unlocked, actions that need Do Not Disturb access can open a dialog with a way to grant it. Trying an action that needs the accessibility service can open Settings from a similar prompt. **Don't ask again** isn't included in backups.
- [x] **Silent explained.** Without Shizuku, Silent turns on Do Not Disturb. The preset editor, Help and the [troubleshooting guide](docs/troubleshooting.md#why-does-silent-turn-on-do-not-disturb) say why.
- [x] **Consistent dialogs.** Shorter prompts and clearer button labels across settings and access dialogs. The Play Store fee prompt stacks its three choices.
- [x] **Accessibility.** Improved status-card contrast, clearer TalkBack labels and teaching announcements, and more room for large text.
- [x] **Updates and support.** About has a **Get updates** card for F-Droid and Obtainium. Help and About link the Telegram support group. **What's new** shows once after an update with release notes, and a one-time note asks for help with the Play Store fee.

## Delivered in v1.2.0

Quality-of-life additions for everyday use. Behaviour on other firmware may differ.

- [x] **Try a gesture.** Tap ▶ next to an assigned gesture on Home to run its action at once. Try always shows its confirmation, even with Show confirmations off.
- [x] **Quick Settings tile.** Add the **Snap Key** tile to turn the mapping on or off without opening the app. Long-press the tile to open the app.
- [x] **Back up and restore.** Save gesture actions, ringer presets, paused apps, timing, theme and the learned key to a file you choose, and restore them later. A gesture mapped to an app that is no longer installed shows "App not installed".
- [x] **Bug reports.** **Details** on the status card can copy a report with your versions, setup and last 20 detections, or open the bug form with its fields filled in. Reports name only the kind of each action, never contact numbers, links or app names.
- [x] **Safer teaching.** After teaching, press a different key, such as volume. The app keeps the learned key only if that press doesn't match it, and saves it only when you tap Save. Cancelling or a failed check keeps your previous settings.
- [x] **Clearer accessibility disclosure.** The service description, store listing and privacy page say that Android passes every hardware key press to the service and tells it which app is in front. The app acts only on the key you taught it.

## Delivered in v1.1.0

This release replaces v1.0.18 and includes its changes. It combines a review against Android's Compose, lifecycle and accessibility guidance with feedback from the [launch post](https://www.reddit.com/r/Oppo/comments/1xaze1m/i_built_an_app_to_remap_the_oppo_find_x9s_snap_key/). It was tested manually on a Find X9 running ColorOS 17. Behaviour on other firmware may differ.

- [x] **First-open introduction.** A new install shows an animated logo before setup. Existing users skip it. With animations turned off, the finished logo appears.
- [x] **Less background work.** Status checks stop when you leave the app. Touch events no longer reach the app with Shizuku, and log lines are not parsed while precise input handles the key.
- [x] **Reader recovery.** A log stream that keeps dropping waits longer between retries. Log detection stays available if precise input fails.
- [x] **Flashlight state.** The first press turns the flashlight off if it was already on, including from Quick Settings.
- [x] **Ringer feedback.** Vibrate uses two distinct buzzes and Ring uses one longer buzz, so they feel different on ColorOS. ([#29](https://github.com/heykay-47/SnapKeyMap/issues/29))
- [x] **Picker and keyboard.** Search results stay above the keyboard, the current action is listed first, app icons are sharper, and TalkBack reads which row is selected.
- [x] **Preset editing.** An unfinished ringer preset survives rotation. The link dialog scrolls in landscape.
- [x] **Setup, Home and Help.** Setup explains why Next is disabled and animates between steps. The Home header shows the logo, Teach again sits under the status card, and a Details button holds the diagnostics. Help cards show a one-line summary.
- [x] **Open-source licences.** About links to a list of libraries with their full licence texts, readable offline.
- [x] **Circle to Search.** Open Google's Circle to Search over the current screen. It needs Google as your digital assistant app, on firmware where Circle to Search is available.
- [x] **Split screen removed.** Android 13 and later ignore this action, so it did nothing. A gesture that used it now does nothing until you choose another action.
- [x] **Build checks.** CI uses the checksum-pinned Gradle wrapper and validates it, uploads advisory Android Lint reports, and cancels superseded branch builds.

## Delivered in v1.0.17

This release was tested on a Find X9. Behaviour on other firmware may differ.

- [x] **Tap, then hold.** Press once, then press again and hold to run a fourth action. A short second press still counts as a double press. ([#24](https://github.com/heykay-47/SnapKeyMap/issues/24))
- [x] **Only when unlocked.** Tap the lock next to a gesture so its action doesn't run while the phone is locked. ([#25](https://github.com/heykay-47/SnapKeyMap/issues/25))
- [x] **Keyboard input no longer triggers actions.** Keys typed on a keyboard, including from a PC while casting, are ignored. Teach the Snap Key again once after updating. ([#27](https://github.com/heykay-47/SnapKeyMap/issues/27))
- [x] **Ringer cycle with Do Not Disturb on.** With Shizuku, Ring, Vibrate and Silent cycle normally while Do Not Disturb is on. ([#23](https://github.com/heykay-47/SnapKeyMap/issues/23))

## Delivered in v1.0.16

This release was tested on a Find X9. Behaviour on other firmware may differ.

- [x] **Hide confirmation pop-ups.** Turn off Show confirmations to hide ringer and Do Not Disturb messages. Errors and permission reminders still show.
- [x] **Consistent background messages.** Confirmation messages also appear while SnapKey Map is in the background.
- [x] **Feel the ringer mode.** Ring uses one long buzz, Vibrate uses three short pulses, and Silent uses a tick. v1.1.0 changes the Vibrate pattern to two longer buzzes.
- [x] **Pause in chosen apps.** Pause mapped actions while a chosen app, such as the camera, is in front.
- [x] **App icons and Clear all.** The paused-app picker shows app icons and has a **Clear all** button to remove all selections.
- [x] **Settings and link tips.** Open phone Settings as a fresh task on ColorOS. The link dialog shows how to fill in a message with an `sms:` link.

## Delivered in v1.0.14

Delivered in v1.0.14 from feedback on the [launch post](https://www.reddit.com/r/Oppo/comments/1xaze1m/i_built_an_app_to_remap_the_oppo_find_x9s_snap_key/). The release was tested manually on a Find X9. Behaviour on other phones and firmware may differ.

- [x] **Oppo's native Silent mode with Shizuku.** Ringer presets use native Silent on Android 15 or later while Shizuku is running. Without Shizuku, Silent needs Do Not Disturb access and may turn on Do Not Disturb.
- [x] **Choose your ringer modes.** Create and edit presets with two or three modes in your chosen order. Editing a preset updates the gestures that use it.
- [x] **Grant Do Not Disturb access with Shizuku.** Request access from the app when your phone's Settings switch is unavailable.
- [x] **More precise key detection with Shizuku.** Teach the key again to use explicit press and release events instead of inferred log edges. Log detection remains the fallback.
- [x] **Adjustable timing.** Set the double-press window from 200 to 600 ms and the hold threshold from 300 to 1200 ms.
- [x] **Mute media toggle.** Mute and unmute media with one press.
