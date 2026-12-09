# SnapKey Map

SnapKey Map maps the Oppo Find X9's Snap Key to apps and actions. These terms are the words the app, the docs and issue replies use.

## The key and its gestures

**Snap Key**:
The programmable hardware key on the Oppo Find X9. Its own system action is set to None while SnapKey Map handles it. OnePlus calls the same kind of key the **Plus Key**. Say Plus Key only when talking about OnePlus phones.
_Avoid_: quick key, shortcut button

**Gesture**:
One of four ways to use the **Snap Key**: Press, Double press, Press & hold, and Tap, then hold. Each gesture has at most one **Action**.
_Avoid_: Trigger, click type

**Learned key**:
The key event or system log line that SnapKey Map recognises as the **Snap Key**, saved after **Teaching**.
_Avoid_: Taught key, key binding

**Teaching**:
The setup step where the user presses the **Snap Key** so the app records the **Learned key**, then presses a different key to check it.
_Avoid_: Calibration, pairing

## Actions

**Action**:
What runs when a **Gesture** happens, such as opening an app, taking a screenshot or cycling a **Ringer preset**.
_Avoid_: Shortcut, command, mapping

**Try**:
Running a **Gesture**'s **Action** from Home without pressing the **Snap Key**.
_Avoid_: Test, preview

**Confirmation**:
The short message after an **Action** runs, such as "Vibrate". The user can hide confirmations. Errors and permission reminders still show.
_Avoid_: Toast, pop-up

**Paused app**:
An app chosen by the user. While it is in front, **Actions** don't run and the **Snap Key** keeps its normal behaviour.
_Avoid_: Excluded app, blocked app

## Ringer

**Ringer preset**:
An ordered list of two or three **Ringer modes** that one **Action** cycles through.
_Avoid_: Ringer profile, sound mode set

**Ringer mode**:
One of Ring, Vibrate and Silent.
_Avoid_: Sound profile, volume mode

**Native Silent**:
Silent set the way the system sets it, with Do Not Disturb left off. It needs Shizuku running on Android 15 or later.
_Avoid_: Real Silent, pure Silent

**Do Not Disturb Silent**:
Silent reached without Shizuku. Android turns on Do Not Disturb with it, and the app needs Do Not Disturb access.
_Avoid_: Fake Silent, DND mode

## Detection

**Log access**:
Permission to read device logs (`READ_LOGS`), granted once over ADB or with Shizuku. **Log detection** needs it.
_Avoid_: ADB permission, log grant

**Log detection**:
Finding **Snap Key** presses in the device logs. It is the fallback when **Precise input** isn't available.
_Avoid_: Logcat mode

**Precise input**:
Reading the **Snap Key**'s press and release events directly, through Shizuku.
_Avoid_: Getevent mode, input mode

**SnapKey Map service**:
The app's accessibility service. Key detection and screen **Actions** such as Lock the screen run inside it.
_Avoid_: Accessibility, background service
