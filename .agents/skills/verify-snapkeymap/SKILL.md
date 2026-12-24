---
name: verify-snapkeymap
description: Drive the real SnapKey Map Android app on the user's Oppo Find X9 over adb (screens, taps, screenshots, ringer/torch/vibration side effects) and keep the evidence. Use to prove a SnapKey Map change works on the device, to reproduce a bug report on the phone, or to check what the installed build actually does.
---

# Verify SnapKey Map

SnapKey Map is an Android app. The only surface a user touches is its UI on the phone, plus the actions a Snap Key gesture triggers (flashlight, ringer, apps, Circle to Search, and so on). The project also has a website in `docs/` (GitHub Pages). This skill does not cover it.

There is **one** instance: the app on the user's own Find X9 (CPH2797, ColorOS 17, Android 17), with their real configuration. No emulator can produce the Snap Key, and no second copy can be installed next to it. Treat every run as driving someone's daily phone.

All commands run from the repo root. The helper is `.agents/skills/verify-snapkeymap/scripts/sk`; `.claude/skills/verify-snapkeymap` is a symlink to this skill. Set `SK_ADB` to override the adb path. Below, `sk` means the helper; use its full path or set `alias sk=.agents/skills/verify-snapkeymap/scripts/sk`.

## Rules for this phone

- **No local builds.** The user builds only on GitHub Actions. Never run `./gradlew` locally.
- **Check before installing.** The user installs and tests builds by hand. Run `sk doctor` first: the build you need may already be installed.
- **Keep the installed app intact.** Never `pm clear`, uninstall, or force-stop it. Clear and uninstall erase the taught key, actions and setup; force-stop interrupts detection. Re-granting READ_LOGS needs Shizuku or the user's help under ColorOS permission monitoring. Report fresh-install journeys as not run.
- **Restore what you change.** Record settings with `sk ui` and `sk shot`, then restore them before `sk finish`. Ask before dismissing a one-time hint or replacing the clipboard; these changes cannot be restored by toggling a setting back.
- **Take over only with consent.** If another app is in front or focus is unknown, stop. After the user's approval, `sk launch --take-over` permits the launch. Use `--all` for system windows only when that window is part of the agreed journey. Screenshots and logcat can include private data; capture only what the journey needs.
- **One command at a time.** `sk` refuses to run while another `sk` drives the phone.
- **Stop at the first miss.** After a tap that found nothing, the phone shows another screen than you think. In a script for `sk sh -`, exit there. Never type or press keys after it.
- **Run harmless actions only.** Prefer Flashlight and restore its starting state. Never Try Airplane mode, Mobile data, Lock the screen, Power menu, Call a contact or Open a link during this pass.
- **The user switches the app off between tests.** Read the `Use SnapKey Map` bar at the top of Home before you conclude anything about detection.
- **A person has to press the Snap Key.** `sendevent` is denied, and injected key events skip precise (`getevent`) detection. When a journey needs real presses, ask the user to press, and say exactly which gesture and how many times.
- **Public replies need approval.** Never post device results to an issue or PR without showing the user the exact wording first.

## Launch

The app is already installed. Launch means: make sure the right build is on the phone, then bring it to the front.

1. `sk doctor` (add `--expect-version 1.2.0` to require a version). It exits non-zero and prints `BLOCKED:` when the phone shouldn't be driven.
2. If a different build is needed, get a **release-signed** APK from CI. PR builds use a throwaway debug key and will not install over the user's release build.
   ```bash
   gh workflow run build.yml --ref <branch>
   gh run list --workflow build.yml --branch <branch> --limit 1      # note the run id
   gh run watch <run-id> --exit-status
   gh run download <run-id> -n SnapKeyMap -D /mnt/c/Users/heykay47/Downloads/snapkeymap-<branch>
   /mnt/c/platform-tools/adb.exe install -r 'C:\Users\heykay47\Downloads\snapkeymap-<branch>\SnapKeyMap-<version>.apk'
   ```
   `adb.exe` is a Windows binary, so give it the Windows path. Over USB, ColorOS holds the install on a "Continue installation" prompt. Run `sk ui --all` to find the button, then `sk tap --all "<label>"` to accept it. Ask the user before you install over their build.
3. `sk run <label>` creates the evidence folder and records a doctor snapshot. Every later `sk ui`, `sk shot` and `sk state` saves into it.
4. `sk launch` runs `am start` and waits until a known app screen title shows. It prints `ready: <title>`. "Ready" means the UI can be driven. It does not mean detection is live: read the status card for that.

The app opens on Home (`SnapKey Map` title) once setup is done, on the setup flow if it isn't, and on the intro only after a data wipe.

## Doctor

`sk doctor` is read-only. Run it first, and again whenever something looks off. It reports:

- the device model and Android version. It blocks unless exactly one device is attached (or `SK_SERIAL` is set) and it is the CPH2797.
- the installed `versionName (versionCode)`. It blocks if the app isn't installed or `--expect-version` doesn't match.
- whether READ_LOGS is granted for the main user, and whether the SnapKey Map accessibility service is enabled.
- whether the app process is running.
- whether the screen is awake and unlocked. It blocks when the phone is asleep or locked; ask the user to unlock it.
- the foreground window. If it's an app other than the launcher or SnapKey Map, the user may be using the phone. Ask before taking over the screen.
- `zen_mode` and `mode_ringer`.

## Drive

The UI is Jetpack Compose with no test tags, so the handles are visible text and content descriptions. `sk ui` lists them with their bounds, and `sk tap` finds an element by its exact label.

| Command | What it does |
|---|---|
| `sk ui [name]` | Lists and saves app-owned nodes only, including in mixed-window dumps. `--all` explicitly includes system dialogs and other apps. |
| `sk tap "<label>"` | Taps an app-owned label. Use `--all` for an agreed system window, `--contains` for a substring, and `--index N` for duplicates. Invalid bounds, disabled targets, known shifting layouts and app targets scrolled behind the app bar are blocked. `--expect "<label>"` checks the result and may retry once; omit it for non-idempotent actions such as Try and toggles. |
| `sk wait "<label>" [--timeout S]` | Waits until the label is on screen. |
| `sk scroll down` / `sk scroll up` | Swipes the list. `--px 700` makes a slower drag of about 700 pixels. Scroll Home's status card offscreen before tapping rows below it. |
| `sk back` | Presses the system Back key. |
| `sk sh "<command>"` | Runs a shell command on the phone and passes its exit code on. Refuses unsafe commands. |
| `sk shot <name>` | Saves a PNG screenshot. |
| `sk state <name>` | Saves the side effects outside the app: ringer and DND, camera-service events (each torch on/off with its PID), recent vibrations, accessibility and permission state. |
| `sk logcat start` / `sk logcat stop` | Captures `logcat -v threadtime,uid` into the run folder. Only the process this run started gets stopped. |

Stable handles in the app (see `features/` for each journey):

- Home toolbar: `Settings` (the gear) and `More options` (⋮), both content descriptions. `More options` opens a menu with `Help & feedback`.
- Main switch bar at the top of Home: `Use SnapKey Map`. `sk ui` lists the bar itself, marked `checked` when on, and its text. `sk tap "Use SnapKey Map"` taps the bar.
- Status card: title `Ready`, `Turned off`, `Paused`, `Waiting for Shizuku` or `Needs attention`, followed by the body text. Also `Details`/`Hide details`, `Fix`, `Open Shizuku` and `Connect`.
- Checklist in the status card, under `Left to set up`: `Set Oppo's own Snap Key action to None` (`Open phone settings`, `Mark as done`), `Allow SnapKey Map in Shizuku` (`Use Shizuku`), `Allow notifications` (`Open settings`) and `Let it run in the background` (`Allow`, `App info`). Only unfinished items show. With none left, the heading is gone too.
- Gesture rows: `Press`, `Double press`, `Triple press`, `Press & hold`, `Tap, then hold`, each followed by its current action's label. A second line, `Lock screen: <action>`, shows only when the gesture does something different on the lock screen. Tapping a row opens its picker, where `On the lock screen` opens the page that sets it.
- Try buttons: `Try Press`, `Try Double press`, `Try Triple press`, `Try Press & hold`, `Try Tap, then hold`, when the gesture is available and has an action.
- Settings rows: `Teach the Snap Key again`, `Timing`, `Show confirmations`, `Profiles`, `App rules`, `SnapKey Map service`, `Log access`, `Do Not Disturb access`, `Notifications`, `Background operation`, `Theme`, `Back up settings`, `Restore settings`, `About SnapKey Map`.
- With two or more Profiles, Home has a card with `Active Profile` and its name above the gestures. It opens a menu with every Profile and `Manage Profiles`. See [Profiles](features/profiles.md).
- Bug reports: `Copy report` and `Report a bug` in Home's Details, and `Open the bug form` in Help & feedback. See [Bug report](features/bug-report.md) before using the clipboard or browser.
- Press history, in Help & feedback: each press is one node whose content description holds the gesture, the time and what happened. `Clear` empties the list.
- Back arrow on every inner screen: `Back`.

For anything else on the phone, use `sk sh "<command>"`, or `sk sh - < script.sh` for several commands at once. Never call `adb shell` yourself. `sk sh` refuses commands that move the clock, lock or restart the phone, turn auto-rotate on, erase an app's data, stop SnapKey Map, replace the list of accessibility services or show private notifications. If the user agreed to one, pass their words with `--user-agreed`.

## Evidence

Each run writes to `~/snapkeymap-verify/<UTC timestamp>-<label>/`, which is outside the repo and survives cleanup and worktree removal. It holds `00-doctor.txt`, numbered `NN-<name>.xml`/`.txt`/`.png`/state files in the order they were taken, `actions.log` (every launch, tap, back and wait, with times), `logcat.txt` if captured, and `99-doctor-after.txt`.

Proof standards:

- Drive the real user path: taps on the screens a user sees. Never edit preferences or call internals. The release build isn't debuggable, so `run-as` can't read preferences anyway.
- Capture the action and the result: an `sk ui` or `sk shot` before the tap, and another after it.
- Check side effects, not just the screen. Flashlight: compare `sk state` before and after. On this phone, camera events read `Torch for camera id 0 turned on for client PID <pid>` and `turned off`, verified on 1.2.0 on 2026-10-30. Match the app's current PID, not a historical number. Ringer: compare `mode_ringer` and `zen_mode`. Vibration: use `dumpsys vibrator_manager`.
- A setting change is proven by leaving the screen and coming back (or relaunching the app), then showing the value again with `sk ui`.
- Gesture detection is proven by a screenshot of the status card together with the action's side effect, after the user presses the key. A Try tap proves the action, not detection.

## Cleanup

`sk finish` stops the logcat capture this run started (by its PID, never by name), removes the helper's temporary file on the phone (`/sdcard/sk-ui.xml`), writes `99-doctor-after.txt`, and lists the evidence it kept. It doesn't close the app or change any setting. Restore settings yourself before running it, and compare `99-doctor-after.txt` with `00-doctor.txt`. Run `sk finish` after a failed run too.

## Gotchas

- `uiautomator` briefly suspends other accessibility services. Settings can then list `SnapKey Map service` as `Off` in a dump; use `sk shot`. Home's warning card then grows in the dump and shrinks before a tap lands. `sk tap` blocks targets below that transient warning. Scroll the card completely offscreen with `sk scroll down --px 700`, inspect a fresh dump and screenshot, then retry. Use `sk shot`, not `sk ui`, to prove Ready, Paused or Turned off.
- The teach intro also grows a transient service-warning card. If Start is blocked, ask the user to tap it during an explicitly approved teaching run. Do not substitute coordinates from the stale dump.
- Taps right after a screen change can be dropped. Pass `--expect` to `sk tap`, or follow each tap with `sk wait`.
- A slow phone can make `sk launch` time out before the first frame. Run it again rather than force-stopping the app.
- Android shows the log-access consent dialog only while the app is in the foreground, and remembers approval for just 60 s. A detection journey that relies on logs (not Shizuku) may need the user to tap Allow.
- Two machines, two paths: `adb.exe` runs on Windows. `exec-out` piping works from WSL, but `adb pull`/`install` need Windows paths.

For changes to the helper, run `python3 .agents/skills/verify-snapkeymap/scripts/test_sk.py`, then re-drive each affected command on an agreed screen. These tests use fake adb responses and do not touch the phone.

## Feature map

`features/README.md` lists the journeys. Each one says how a user reaches the feature, how to drive it with `sk`, and what proves it works. A proof that drives only one entry point is incomplete when the map lists others.
