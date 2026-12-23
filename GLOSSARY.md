# SnapKey Map

SnapKey Map maps the Oppo Find X9's Snap Key to apps and actions. These terms are the words the app, the docs and issue replies use.

## The key and its gestures

**Snap Key**:
The programmable hardware key on the Oppo Find X9. Its own system action is set to None while SnapKey Map handles it. OnePlus calls the same kind of key the **Plus Key**. Say Plus Key only when talking about OnePlus phones.
_Avoid_: quick key, shortcut button

**Gesture**:
One of five ways to use the **Snap Key**: Press, Double press, Triple press, Press & hold, and Tap, then hold. Each gesture has one **Action** in each **Profile**, and can have a **Lock-screen action** and a **Screen-off action**.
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
Running a **Gesture**'s **Action** from Home without pressing the **Snap Key**. A **Lock-screen action** or **Screen-off action** has no Try, because Try runs with the phone in use.
_Avoid_: Test, preview

**Confirmation**:
The short message after an **Action** runs, such as "Vibrate". The user can hide confirmations. Errors and permission reminders still show.
_Avoid_: Toast, pop-up

**Flashlight brightness**:
How bright a Flashlight **Action** turns the light on, as a percentage of the phone's brightest level, or the phone default. Each Flashlight **Action** has its own. Only phones that can change the brightness offer it.
_Avoid_: Torch strength, light level, intensity

**Stopwatch**:
The **Action** that starts counting on one press and shows the time on the next. All **Gestures** share one stopwatch, which a restart of the phone clears.
_Avoid_: Timer, chronometer

**Timer**:
The **Action** that starts a countdown of a chosen length in the phone's clock app. SnapKey Map doesn't run the countdown itself.
_Avoid_: Alarm, stopwatch

**Tasker task**:
The **Action** that asks the Tasker app to run one of the user's tasks. SnapKey Map sends the request and doesn't know whether the task ran.
_Avoid_: Tasker action, Tasker shortcut, macro

**Broadcast**:
The **Action** that sends a message other apps can wait for, such as an automation app. Its action string must match the one the other app waits for. It goes to one chosen app or to any app. SnapKey Map doesn't know whether an app received it.
_Avoid_: Intent, event, signal

**Phone switch**:
An **Action** that turns Wi-Fi, Bluetooth, mobile data, auto-rotate, location or airplane mode on or off. It needs Shizuku. Without it, the Action opens the matching settings instead.
_Avoid_: Direct toggle, quick toggle, panel

**Lock-screen action**:
What a **Gesture** does while the phone is locked: the same **Action**, nothing, or a different **Action**.
_Avoid_: Locked action, only when unlocked

**Screen-off action**:
What a **Gesture** does while the screen is off, if it should differ from what it does otherwise. The screen counts as it was at the first press.
_Avoid_: Sleep action, always-on action

**App rule**:
A choice for one app that applies while it is in front: either pause, so **Actions** don't run and the **Snap Key** keeps its normal behaviour, or use different **Actions**. A **Gesture** without an **Action** in the rule does what it normally does. A rule that changes nothing isn't kept.
_Avoid_: Paused app, excluded app, per-app profile

**Profile**:
A named set of **Actions**, one per **Gesture**. The active Profile is the one the user chose, and its Actions run unless something more specific applies. A new Profile starts as a copy of the active one. A Profile has a page of its own, whether or not it is active.
_Avoid_: Mode, preset, scene

**Profile in use**:
The **Profile** whose **Actions** run now: the scheduled one while a **Profile schedule** applies, otherwise the active one.
_Avoid_: Current Profile

**Profile schedule**:
The time of day when one **Profile** is used instead of the active one. It can cross midnight, and equal start and end times mean all day. It doesn't change which Profile is active. Turning it off keeps its Profile and times.
_Avoid_: Automation, timer, routine

**Vibration**:
The pattern the phone plays when a **Gesture**'s **Action** runs or a **Ringer mode** changes, or Off.
_Avoid_: Haptic, haptic feedback, buzz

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
Being able to read the device logs. It comes from the `READ_LOGS` permission, granted once over ADB or with Shizuku, or from Shizuku itself while it runs and SnapKey Map is allowed in it. **Log detection** needs it.
_Avoid_: ADB permission, log grant

**Log detection**:
Finding **Snap Key** presses in the device logs. It is the fallback when **Precise input** isn't available.
_Avoid_: Logcat mode

**Precise input**:
Reading the **Snap Key**'s press and release events directly, through Shizuku.
_Avoid_: Getevent mode, input mode

**Press history**:
The page that lists the last 50 presses of the **Snap Key**, with the **Gesture**, the time and what happened. It shows the **Action** that ran or the reason nothing ran. It exists only in memory. **Try** and **Teaching** aren't listed.
_Avoid_: Activity log, event log

**SnapKey Map service**:
The app's accessibility service. Key detection and screen **Actions** such as Lock the screen run inside it. Its Quick Settings tile is called SnapKey service, because the full name gets cut off there.
_Avoid_: Accessibility, background service
