# Contributing to SnapKey Map

Thanks for helping. This guide covers reporting problems, the code layout, Find X9 device notes, and how to build, sign, and release the app.

## Report a problem

Use the [bug report form](https://github.com/heykay-47/SnapKeyMap/issues/new?template=bug_report.yml). Include your app version, phone model, ColorOS version, log-access method, what the teach step showed, your assigned actions, and the text under **Last:**. Do not attach an unfiltered system log. Device logs can contain sensitive information.

For ideas, use the [feature request form](https://github.com/heykay-47/SnapKeyMap/issues/new?template=feature_request.yml).

## Pull requests

- Keep each pull request to one change.
- Run the unit tests. Passing tests do not replace testing on a phone, so say whether and where you tested on a device.
- If the change needs a new Android permission, update [`app/expected-permissions.txt`](app/expected-permissions.txt) in the same pull request and explain why.

## Develop the app

The app uses Kotlin, Jetpack Compose, and Material 3. The package name is `com.heykay.snapkeymap`. The minimum Android version is 10, API 29, and the compile and target SDK are 36.

### Find the relevant code

Paths below are relative to [`app/src/main/java/com/heykay/snapkeymap`](app/src/main/java/com/heykay/snapkeymap).

- `ui/` contains the screens and shared UI components. `MainActivity.kt` shows the last of the open pages, and `AppPages.kt` opens and closes them. Home holds only the main switch, the status, what is left to set up and the gestures. `HomeStatus.kt` decides which warning and which checklist items show. Every setting goes in a group in `SettingsScreen.kt`, and help or contact goes in `HelpScreen.kt`.
- `SnapEngine.kt` connects key detection to the configured actions.
- `LogReader.kt` reads logcat and reports log-access status.
- `LogAccessNeed.kt` decides whether the app has log access through `READ_LOGS` or Shizuku, and what is missing if not.
- `InputReader.kt` reads shell input through Shizuku; `InputKey.kt` parses explicit `getevent -lt` edges.
- `KeyLearning.kt` identifies the key during setup.
- `OplusKeyEdges.kt` removes duplicate log events and separates presses from releases.
- `HoldTiming.kt` keeps the hold time long enough for log lines that don't report the release.
- `GestureDetector.kt` tells the gestures apart. It waits for another press or a hold only when a gesture that needs the wait has an action, and `GestureTimingTest.kt` fixes the time of each gesture for every combination.
- `SnapAction.kt` defines the actions. `ActionRunner.kt` executes them.
- `PhoneSwitch.kt` turns Wi-Fi, Bluetooth, mobile data, auto-rotate, location and airplane mode on and off through Shizuku. The app sends only two numbers, and the Shizuku process picks a fixed command for them. Never pass it text. The app reads the state itself before and after, so it can confirm a change even if turning off Wi-Fi stops Shizuku.
- `Flashlight.kt` finds the camera with the flashlight and turns a brightness into one of the phone's levels. Settings store a percentage, because phones count levels differently. `ActionRunner.kt` turns the light on and off and follows changes made by other apps. ColorOS sets its own last level a few milliseconds after any app turns the light on, so `TorchLevelHold` sets the chosen level once more. The preview in `ui/FlashlightDialog.kt` must turn the light off when its page pauses.
- `ShizukuLogService.kt` runs in the Shizuku process. If you change its command transactions or the order of `PhoneSwitch`, raise the version in `ShizukuCommands`. Otherwise a process from before an update can keep running the old code.
- `Stopwatch.kt` keeps the start time of the one stopwatch that every Stopwatch action shares. It is not a setting, so backups leave it out. `Notifications.kt` shows it.
- `Tasker.kt` checks whether Tasker would run a task, in the order [Tasker documents](https://tasker.joaoapps.com/invoketasks.html), and sends the request. Tasker doesn't report whether the task ran, so no message may say it did. `ui/TaskerPicker.kt` opens Tasker's task picker and asks for its permission.
- `Broadcast.kt` sends a broadcast and says why it couldn't. Android doesn't report whether an app received it, so no message may say it did. Never add extras: a restored backup could then make SnapKey Map command other apps with its own permissions. A broadcast can reach the app's own receivers, so a receiver in the manifest may only listen for actions that other apps can't send to it, and must stay harmless if SnapKey Map sends one itself. `ui/BroadcastDialog.kt` holds the dialog and its list of apps.
- `OpenOrLeave.kt` decides whether a press opens an app or leaves it, from the window events the SnapKey Map service receives.
- `Texts.kt` looks up [`strings.xml`](app/src/main/res/values/strings.xml) outside Compose. Labels, messages and notification text go in that file. `englishName` is for bug reports and backup errors, which stay in English.
- `AccessNeed.kt` decides whether a missing permission gets a toast or the `ui/AccessActivity.kt` dialog.
- `ActionSettings.kt` defines Profiles, App rules and the other places an action can live. Use `mapActions` and `allActions` to reach all of them. `ActionPlace` names one place, and only `withAction` writes an action to it. `ui/ActionPickerScreen.kt` edits the place it is given, so a new place needs an `ActionPlace`, a route in `ui/AppPages.kt` and a row that opens it.
- `Profiles.kt` adds, renames, deletes and switches Profiles and works out the schedule. `profileInUse` says which Profile's actions run, `nextProfile` which one a switch goes to, and `nextProfileChange` when the schedule next changes the answer. A press reads the clock itself, so nothing runs when a schedule starts or ends. `ui/PhoneClock.kt` updates an open screen at each new minute.
- `ProfileWidget.kt` holds the home screen widget. `widgetContent` decides what it shows and `widgetTap` what a tap does. `ProfileWidgets` redraws it only when that changes: after a settings change, at the next start or end of the schedule, and when the clock, time zone or language changes. An inexact alarm covers a process that Android ended. Don't use minute ticks or exact alarms, which cost battery or need a permission.
- `ui/ProfilesScreen.kt` holds Home's Profile card, the Profiles list and the page of one Profile, and `ui/ScheduleScreen.kt` the schedule. Home shows nothing about Profiles while there is only one. An action is edited in the Profile whose page is open, never in "the one in use now". Text about an action in every Profile uses `sameInEveryProfile`.
- `ui/AppRulesScreen.kt` holds the App rules list, the page that adds an app and the page of one rule. App rules need the SnapKey Map service, because only its window events say which app is in front. An App rule without actions is never saved.
- `PressResolution.kt` decides which action a press runs. [ADR 0001](docs/adr/0001-gesture-action-resolution-order.md) explains the order.
- `PressHistory.kt` keeps the last presses in memory for the Press history page. Record why nothing ran where the code decides it, not in the UI. A new action returns an `ActionResult`: `Done` only when the app knows that it worked, otherwise `Started`. A bug report gets only `detections()`, never an outcome.
- `ConfigStore.kt` saves all settings in SharedPreferences and reads the ones version 1.3 saved.
- `SettingsBackup.kt` writes backup files and checks every field of a file before it is restored.
- `SnapTileService.kt` is the mapping tile and `ServiceTileService.kt` is the SnapKey Map service tile. `EnabledServices.kt` edits Android's list of enabled accessibility services through Shizuku.
- `AppShortcuts.kt` publishes the shortcuts on the app's icon, and `ui/ShortcutActivity.kt` runs them. It also opens the page for a tap on the widget. Keep that activity unexported, so other apps can't use it.
- `SnapAccessibilityService.kt` receives key events and provides accessibility actions.

The [unit tests](app/src/test/java/com/heykay/snapkeymap) cover key learning and gesture detection. They include a replay of recorded Find X9 event timings. Passing tests do not replace testing on a phone.

### Find X9 device notes

These facts were checked on a Find X9 with ColorOS 16 (`CPH2797_16.0.10.600`). They may change with firmware updates.

- The Snap Key writes `KEYLOG_OplusKeyEventUtil: should not notify undefined keys in restrict listen mode` on every press and every release. Each edge appears two or three times within the same millisecond or the next. Real edges are at least 60 ms apart.
- The line comes from UID 1000 (system). Run `adb logcat -v threadtime,uid -s KEYLOG_OplusKeyEventUtil` to see it.
- That line names neither the key nor the direction. At most 2 ms before it, the same thread writes `KEYLOG_PhoneWindowManagerExtImpl: overrideInterceptKeyBeforeQueueing:KeyEvent { action=ACTION_DOWN, keyCode=KEYCODE_ACTION_BUTTON_CLICK, ... }`, or `ACTION_UP` for a release. This held for all 58 Snap Key edges in the captures from October and November 2026. The app reads the direction from it and counts edges only when it is missing.
- The shell can also read the Snap Key on `/dev/input/event0` as `BTN_TRIGGER_HAPPY32` with `adb shell getevent -lt`. Normal apps cannot read these devices. The app learns the input code alongside the log signature through Shizuku, without pinning the device path. Confirm this on other firmware before relying on it.
- The home status says **Precise input via Shizuku** only after the input reader has received a valid key edge and a key was learned. **Logs via Shizuku** or **System logs** means log fallback is in use. Stopping Shizuku resets gestures and reconnects the local log reader; Android may require device-log consent again.
- With **Permission monitoring** on, ColorOS blocks `pm grant` and `pm revoke` from the shell, for both ADB and Shizuku. Turning on **Disable permission monitoring** takes effect only after a restart.
- The shell cannot revoke `READ_LOGS`, so you can't reset the grant to test a first-time grant. Reinstalling the app resets it.
- To count actions exactly, check `adb shell dumpsys media.camera`. Its event log records each flashlight on and off.

### Build with GitHub Actions

The [Build APK workflow](.github/workflows/build.yml) runs tests and builds an APK on pushes to `main`, pull requests, version tags, and manual runs.

To start a manual build, open the repository's Actions tab, select Build APK, and choose Run workflow. After a successful run, download the `SnapKeyMap` artifact and extract the APK. The `test-results` artifact contains the unit test reports.

Pull request builds get no signing secrets and use a temporary debug key. Other builds use the release key when configured. Version-tag builds fail if the keystore secret is missing; non-tag builds may fall back to a temporary debug key.

After the build, the workflow compares the APK's permissions with [`app/expected-permissions.txt`](app/expected-permissions.txt) and fails on any difference. If a change needs a new permission, update that file in the same change and explain why.

The workflow uses JDK 17, the Gradle 8.14.3 wrapper, and Android SDK Build Tools 35.0.0, the default for AGP 8.13.2. It validates the wrapper JAR before it runs:

```shell
./gradlew --no-daemon testReleaseUnitTest assembleRelease
```

Android Lint runs separately as an advisory check. The workflow summary reports whether lint passed, found errors, or could not produce its reports. The `lint-reports` artifact contains the HTML and XML reports. A successful APK build does not by itself mean that lint passed.

The workflow also checks the bundled licence texts and uploads the resolved `releaseRuntimeClasspath` report as `runtime-dependencies`. Use that report and the APK's packaged notices to review dependency changes against [the notice sources](docs/third-party-notices.md).

A separate `reproducibility` job checks out the same source commit in a different directory and rebuilds with a fresh Gradle home and no build cache. Both jobs use the pull request head commit, not GitHub's merge commit. The verifier uses F-Droid's `fdroidserver==2.4.5` signing removal and builds without signing secrets. It copies the original APK's signature with `apksigcopier==1.1.1`, verifies the copied APK with `apksigner`, and requires byte-for-byte equality with `cmp`. The `reproducibility` artifact contains the source commit, literal versions, signing-removal diff, certificate reports, SHA-256 hashes, unsigned APK, and signature-copied APK when those files are available, including on failure. This checks independent GitHub-runner builds, not parity with F-Droid's build environment.

### Build locally

Install JDK 17, Android SDK Platform 36, and Android SDK Build Tools 35.0.0. Set `ANDROID_HOME` to your SDK directory, or set `sdk.dir` in an untracked `local.properties` file.

Run the wrapper from the repository root. It downloads the Gradle version pinned in `gradle/wrapper/gradle-wrapper.properties` and verifies the distribution checksum. On Windows, use `gradlew.bat` instead of `./gradlew`.

```shell
./gradlew testReleaseUnitTest
./gradlew assembleRelease
```

The APK is written to `app/build/outputs/apk/release/app-release.apk`. Local builds use the debug signing key unless you provide the signing environment variables defined in `app/build.gradle.kts`.

F-Droid builds unsigned APKs by running its own signing removal before Gradle. This removes both `signingConfigs` and the debug-key fallback in `signingConfig`; no extra Gradle property is needed. With `fdroidserver==2.4.5` installed in an isolated environment, run this on a clean disposable checkout before `./gradlew assembleRelease`:

```shell
python -c 'from fdroidserver.common import remove_signing_keys; remove_signing_keys(".")'
```

The unsigned output is `app/build/outputs/apk/release/app-release-unsigned.apk`.

### Sign builds and publish releases

Configure these repository secrets for a consistent release signing key:

- `SIGNING_KEYSTORE_BASE64` holds the base64-encoded PKCS12 keystore.
- `SIGNING_STORE_PASSWORD` holds the keystore password.
- `SIGNING_KEY_ALIAS` identifies the signing key.
- `SIGNING_KEY_PASSWORD` holds the key password.

`scripts/check-apk-certificate` pins the developer certificate's SHA-256 digest in `RELEASE_CERTIFICATE_SHA256`. Tag verification and `scripts/phone-build` fail if the APK uses a different certificate. Pull request debug certificates are not compared with this pin. The verifier also runs F-Droid's binary scanner for known non-free classes.

Back up the keystore and passwords outside Git. Non-tag builds without signing secrets use a temporary debug key. That APK may not install over an earlier build. Never commit signing keys or passwords.

To publish a release:

1. In [`app/build.gradle.kts`](app/build.gradle.kts), set `versionName` to the new version and `versionCode` to major × 10000 + minor × 100 + patch. For example, `1.0.15` is `10015`. The build fails if the two disagree.
2. Write the release notes, at most 500 characters, in `fastlane/metadata/android/en-US/changelogs/<versionCode>.txt`. F-Droid shows this file.
3. Commit the release changes and merge a PR to `main`.
4. Check that the tests and build pass.
5. Run `scripts/release-check` on the release commit. It checks the version code, F-Droid changelog, and `## Delivered in v<version>` heading in `ROADMAP.md`. Fix any failures before tagging. Tag builds run it again and fail on any failure.
6. Create and push a matching version tag. For example, for `1.0.15`, run:

```shell
git tag v1.0.15
git push origin v1.0.15
```

The tag starts another build and publishes the APK on GitHub Releases only after both `build` and `reproducibility` pass. The workflow rejects a tag that does not match `versionName` or has no changelog file. The release tag, APK filename, and app version share that version.

The [F-Droid build recipe](https://gitlab.com/fdroid/fdroiddata/-/blob/master/metadata/com.heykay.snapkeymap.yml) tracks version tags and uses the signed GitHub APK to verify its own build. The [F-Droid listing](https://f-droid.org/en/packages/com.heykay.snapkeymap/) can update later than GitHub Releases. F-Droid reads the listing content from [`fastlane/metadata/android/en-US`](fastlane/metadata/android/en-US) in the latest release it knows about.

Keep `versionName` and `versionCode` as plain literals in `app/build.gradle.kts` so F-Droid can read them. Releases up to v1.0.14 used the CI run number as `versionCode`, which never went above 67, so the new scheme installs over them.
