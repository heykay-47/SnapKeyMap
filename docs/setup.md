# Setup guide

This guide covers installing and updating SnapKey Map, the setup wizard, log access, and the accessibility permission. For problems, see [Troubleshooting](troubleshooting.md).

## Installation

Install [SnapKey Map from F-Droid](https://f-droid.org/en/packages/com.heykay.snapkeymap/) using the F-Droid app to get update notifications.

To install manually, download `SnapKeyMap-*.apk` from [GitHub Releases](https://github.com/heykay-47/SnapKeyMap/releases/latest) on your phone and open it. Allow your browser or file manager to install apps when Android asks. You do not need a GitHub account.

## Updates

Use the F-Droid app when it offers an update, or install the latest APK from GitHub Releases over the existing app. Both sources use the same developer signing key, so you can switch when the other source offers a newer version. Do not uninstall first. An in-place update keeps your mappings and the granted log permission.

With Shizuku running and allowed, run **Teach the Snap Key again** in SnapKey Map's Settings after updating to enable precise press and release detection. Your mappings stay unchanged. Without Shizuku, the app keeps using the system log.

> [!IMPORTANT]
> After updating from v1.0.3 or earlier, run **Teach the Snap Key again** in SnapKey Map's Settings once before you test your mappings. Older calibration can pick a log line that matches only key-down events and merges double presses. Your action assignments stay unchanged.

## Setup wizard

On a new installation, the introduction appears before setup. Tap **Get started** or **Skip** to continue. Existing installations go straight to their current screen.

Open SnapKey Map. The wizard has seven steps. It saves your progress and resumes at the first unfinished step.

1. **Choose a method.** Shizuku works without a computer. Computer (ADB) uses a USB cable.
2. **Give log access.** Follow the [steps for your method](#log-access-shizuku--adb).
3. **Turn on accessibility.** See [below](#how-to-grant-the-accessibility-permission).
4. **Background operation (optional).** Allow the battery-optimisation exemption to reduce ColorOS interruptions, or tap **Skip**. Background reliability is not guaranteed.
5. **Notifications (optional).** Allow notifications to see when detection pauses and to see a running stopwatch, or tap **Skip**. Actions run without them.
6. **Teach the key.** Open your phone's **Settings › Snap Key** and set Oppo's own action to **None**. Then follow the prompts: press three times and hold once.
7. **Choose actions.** Tap **Press**, **Double press**, **Triple press**, **Press & hold**, or **Tap, then hold**. Assign at least one action, then tap **Finish**.

The home screen lists anything unfinished under **Left to set up**. SnapKey Map can't check Oppo's own action, so tap **Mark as done** after you set it to None.

Test each gesture and check **Last:** in the Ready card. You can change actions on the home screen at any time. To repeat setup without clearing your mappings, choose **Run setup again** in Help & feedback. To teach the key again later, long-press the app's icon and choose **Teach the Snap Key again**, or use SnapKey Map's Settings.

To keep several sets of actions, open **Settings > Profiles** and tap **Add a Profile**. It starts as a copy of the active one. To use one at the same time every day, open **Schedule** on that page. The schedule doesn't change which Profile is active. To switch from your phone's home screen, tap **Add widget** on the same page. Lock-screen actions, Screen-off actions, App rules and vibrations are the same in every Profile.

To make a gesture do something else, or nothing, on the lock screen or with the screen off, tap it and then **On the lock screen** or **With the screen off**.

## Log access (Shizuku & ADB)

ColorOS does not pass the Snap Key to apps. SnapKey Map detects it from the system log, so it needs the `READ_LOGS` permission once. If your phone refuses that permission, the app can read the log through Shizuku instead.

### Shizuku (no computer)

1. Install and start [Shizuku](https://shizuku.rikka.app/guide/setup/) with wireless debugging (Android 11+).
2. In the wizard's log-access step, tap **Grant with Shizuku** and allow the permission request. The button is enabled while Shizuku is running.

Keep Shizuku running. The app then reads logs through Shizuku and Android's device-logs prompt never appears. Shizuku may need starting again after a phone restart. If Shizuku stops, the app pauses until you allow Android's one-time device-log prompt or start Shizuku again. True Silent in ringer presets also needs Shizuku, and so do the on / off actions for Wi-Fi, Bluetooth, mobile data, auto-rotate, location and airplane mode.

If ColorOS blocks the grant, the app shows the error and uses Shizuku instead, so you can tap **Next**. Gestures then work only while Shizuku runs, and the app shows **Waiting for Shizuku** when it has stopped. To get the permission itself, see [ADB or Shizuku refuses to grant log access](troubleshooting.md#adb-or-shizuku-refuses-to-grant-log-access).

### ADB (with a computer)

1. Download Google's free [SDK Platform-Tools](https://developer.android.com/tools/releases/platform-tools) and unzip them.
2. On the phone, open **Settings → About device → Version**. Tap the build or version number seven times to enable Developer options.
3. In Developer options, turn on **USB debugging**.
4. Connect the phone with a USB cable and accept the USB debugging prompt.
5. Open a terminal in the unzipped `platform-tools` folder and run:

```shell
adb shell pm grant com.heykay.snapkeymap android.permission.READ_LOGS
```

In Windows PowerShell, use `.\adb` in place of `adb` if the command is not on your PATH. Success returns to the prompt without a message.

The ADB grant survives restarts and app updates. Without Shizuku, Android asks for one-time device-log access after each app or phone restart, and may ask again when the reader reconnects. The accessibility service tries to show that prompt for you. If ColorOS blocks it, reopen SnapKey Map and choose **Allow**.

## How to grant the accessibility permission

1. In the wizard, tap **Open accessibility settings**.
2. Find **SnapKey Map** and turn it on.
3. If Android blocks the switch, open **App info** for SnapKey Map, tap the three-dot menu, choose **Allow restricted settings**, and try again.

The service runs accessibility actions such as screenshot and lock, opens apps and the device-logs prompt from the background, receives supported key events, and helps keep the app running. It also sees which app is in front by package name only. The app uses it for your App rules, to leave an app it opened, and to name the app in Press history. It keeps package names only in memory. It cannot read screen content.
