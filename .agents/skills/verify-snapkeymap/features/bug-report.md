# Bug report

Details on the status card contains Copy report and Report a bug. The first writes a plain-text report to the clipboard. The second opens GitHub's bug form with setup fields prefilled. Help & feedback opens the same form.

## Sub-features

- `report-copy`: the report includes app, phone and OS versions, grant and detection state, learned-key data, timing, action kinds and the last 20 detections. Clearing [Press history](./press-history.md) clears those detections too.
- `report-privacy`: configured contacts, URLs and app targets are reduced to action kinds. What a press did, as Press history shows it, is never included. The report still contains device and setup information; inspect it before sharing.
- `report-form`: opens the repository's `issues/new?template=bug_report.yml` URL with version, device, access, teach and action fields prefilled.

## How to get to it (user POV)

- Home, Details on the status card. Both buttons appear below the detection details.
- Home → `More options` → `Help & feedback` → the `Report a bug` card at the bottom → `Open the bug form`. No status card shifts this button, so `sk tap` works.

## Driving it with sk

Preconditions:

- Starting settings: any.
- Baseline from the README. Ask before replacing the clipboard or opening the browser.
- Stop before submitting anything to GitHub or entering credentials.

1. Expand Details. If the helper blocks the tap because the card resizes, ask the user to expand it. Record `sk ui details` and a screenshot.
2. Tap Copy report once, then immediately run `sk shot copied`. On this Android 17 phone, the system clipboard preview shows `SnapKey Map <versionName> (<versionCode>)`, matching `sk doctor`, and the phone heading. No app toast is expected on Android 13 or later. A system toast that a "…Services" app pasted from the clipboard can follow; it isn't from SnapKey Map.
   The transient warning usually blocks `sk tap` on Copy report and Report a bug, and scrolling far enough to clear it moves both buttons behind the app bar. Instead, take a fresh `sk shot`, read the button centre from it (the PNG is at screen resolution), and tap with `sk sh "input tap <x> <y>"`. Record the tap in `actions.log`. Don't use dump coordinates here; they are about 70 px off while the warning shows.
3. The preview proves a copy occurred, not the complete report's privacy. Full-content proof requires an agreed temporary paste destination and cleanup. Otherwise report that limitation.
4. Tap Report a bug only when its bounds are stable. Use `sk ui --all bugform` in the browser to check Create new issue and Bug report. Capture only the needed form area.
5. Leave the title blank and never tap Submit. The form opens in the default browser (Brave on 2026-12-09). Its address bar shows the prefilled query: `app-version`, `device`, `log-access`, `teach` and `actions`. Back out of the newly opened form tab and verify SnapKey Map returns. One Back was enough. Restore the Details panel to its initial state. While it is open, its toggle reads `Hide details`.

## Gotchas

- Do not infer clipboard contents from a toast or claim that adb can read the full clipboard without testing it.
- The system preview can include report contents. Keep that screenshot local unless the user approves sharing it.
- Opening the form was proven on the installed 1.2.0 build. If a sign-in gate prevents checking prefilled fields, report the gate instead of signing in.
- A copied report replaces the previous clipboard. That previous value is not restored by returning to Home.
