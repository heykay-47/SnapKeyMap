# Home status

The `Use SnapKey Map` bar at the top of Home turns SnapKey Map on and off. Off hands the key back to Oppo. The status card below it tells the user whether the Snap Key is being detected. It shows `Ready`, `Turned off`, `Paused`, `Waiting for Shizuku` or `Needs attention` with a one-line reason, offers a fix or a reconnect, and lists what is left to set up.

## Sub-features

- `main-switch`: the `Use SnapKey Map` bar. The whole bar is the touch target. It shows the same value as the [Quick Settings tile](./quick-settings-tile.md).
- `checklist`: `Left to set up` in the card, with one entry for each unfinished item. Notifications and background operation leave when they are allowed. `Mark as done` removes the Oppo item, because the app can't read that setting. The mark has no undo in the app, and a backup doesn't contain it.
- `status-ready`: `Ready`, with `Press the Snap Key to try it.` or `Last: <gesture> · just now` / `· Ns ago`. Clearing [Press history](./press-history.md) brings back the first text.
- `status-attention`: `Needs attention`, with `The SnapKey Map service is off. …` (the rest depends on how the key is detected), `Log access is missing. Grant it again to detect the key.`, or `Teach the Snap Key again so it can be detected.`, plus a `Fix` button.
- `status-shizuku-waiting`: `Waiting for Shizuku`, with an `Open Shizuku` button, when the app can read the log only through Shizuku and Shizuku has stopped. `Fix` also covers `Allow SnapKey Map in Shizuku to detect the key.`
- `status-paused`: `Paused`. WAITING says `Tap "Allow" on the pop-up.`, or `Connecting through Shizuku…` when Shizuku reads the logs; declined access says `Log access was declined. Wait a minute, then tap Connect and choose Allow.` Otherwise it says `Tap Connect to start listening for the Snap Key again.` Connect appears only when the switch is on, no warning shows and the app isn't waiting for consent.
- `status-off`: with the bar off, the title is always `Turned off` / `The Snap Key does what Oppo set it to.` A warning keeps its text and its button below that. The checklist is hidden.
- `status-details`: `Details` shows `Listening since <time> · <source>` (`Precise input via Shizuku`, `Logs via Shizuku` or `System logs`) and `Last key press <time>` or `No key press yet`.
- `status-report`: Details also holds `Copy report` and `Report a bug`; follow [Bug report](./bug-report.md) before using them.
- `status-shizuku-hint`: the checklist item `Allow SnapKey Map in Shizuku` with `Use Shizuku`, when Shizuku runs but hasn't granted SnapKey Map.

## How to get to it (user POV)

- Open the app. Home is the first screen once setup is done.
- `Fix` opens accessibility settings, the log-access screen, or the teach wizard, depending on the warning. Back from the last two returns to Home.

## Driving it with sk

Preconditions:

- Starting settings: any, except for **Live detection**: the main switch is on, no schedule applies now or starts before the end, and `Press` runs a harmless action.
- Baseline from the README.
- Record the bar's state from a screenshot before you touch it. A warning title appears only while the bar is on.

- **Read the status.** Run `sk doctor`, `sk launch` and `sk shot status`. Read the real title and body from the screenshot. A dump can show a false accessibility warning even when doctor reports the service on.
- **Details.** If `sk tap Details` is blocked by the transient warning, ask the user to expand it. Then `sk ui details` names the log source and the last key press. Collapse it after the check.
- **Main switch.** `sk ui` marks the `Use SnapKey Map` bar `checked` when on. It sits above the card, so the transient warning doesn't block it. Flip it twice with `sk tap "Use SnapKey Map"` or the [Quick Settings tile](./quick-settings-tile.md). Capture the actual card with `sk shot` after each flip. With System logs, consent may need renewal; do not finish until the starting switch and listening state are restored.
- **Checklist.** Read it from `sk shot checklist`. Its buttons sit below the transient warning, so `sk tap` blocks them; ask the user to tap. After the user allows notifications and comes back, the item is gone without another tap. Ask before anyone taps `Mark as done`: it can't be undone.
- **Fix.** Only with the user's agreement: `sk tap Fix` leaves the app (accessibility settings or another screen). Check where it went with `sk ui --all`, then `sk back`.
- **Live detection.** Ask the user for one Snap Key press, then run `sk shot pressed`. A working setup shows `Last: press` and a recent age. Check the assigned action's side effect with `sk state`, then undo that effect.

## Gotchas

- `sk ui`, `tap` and `wait` run uiautomator, which suspends other accessibility services for a moment. The card can briefly read `The SnapKey Map service is off` even when the service is on. Trust `sk doctor`.
- The card updates every second, so the "Ns ago" text changes between dumps. Match it with `--contains "Last: press"`.
- The user leaves the app off between tests. `Turned off` at the start isn't a bug.
- `Paused` after a reboot is expected without Shizuku: Android asks for log access only while the app is in front.
- After an update, Home shows the `Help bring SnapKey Map to the Play Store` dialog once. Its buttons are stacked, top to bottom: `Buy Me a Tea`, `Sponsor on GitHub`, `Not now`. Tap `Not now` to close it; it does not come back.
- After an update that has release notes, Home shows `What's new in <version>` once, after the Play Store dialog if both are due. Tap `OK` to close it; a fresh install never shows it.
