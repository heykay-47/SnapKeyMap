# Timing and settings

Settings lets the user tune how gestures are told apart, choose whether confirmation pop-ups show, make the key do something else or nothing in chosen apps, see and change each access, and pick a theme.

## Sub-features

- `timing`: the `Timing` row (`Double <n> ms · Hold <n> ms`) opens a dialog with two sliders, `Double-press window in milliseconds` (200–600 ms) and `Hold time in milliseconds` (300–1200 ms), with the buttons `Reset` (350 / 650) and `Done`. TalkBack reads each slider's value as `<n> milliseconds`.
- `confirmations`: the `Show confirmations` row toggles pop-ups such as Vibrate or Do Not Disturb on. Errors always show.
- `app-rules`: the `App rules` row shows the apps that have a rule, or `None`, and opens the `App rules` page. `Add an app` opens a list of launcher apps with `Search apps`. Below it, each app with a rule shows `Paused` or its own actions, such as `Press: Flashlight on / off`, and `App not installed` if it is gone. With two or more rules, `Remove all rules` asks first. While the SnapKey Map service is off, a card says `App rules aren't working`.
- `app-rule`: an app's `App rule` page has the `Pause in this app` switch and, while that is off, the five gestures. A gesture without its own action shows `Same action: <action>`, or `Same action: Depends on the Profile` when the Profiles differ. Tapping one opens a picker titled `In this app`, with `Same action` and `Do nothing`, and without `Vibration`, the `Open or leave` switch and the app itself. The rule goes away with its last action. `Remove rule`, and pausing an app that has actions, first list the actions that would be deleted.
- `access`: the `Access` group shows each real state. `SnapKey Map service` (`On` or `Off`) opens Accessibility settings. `Log access` opens the One-time log access page. `Notifications` opens the app's notification settings. `Background operation` asks for the battery exemption, or opens App info when it's already allowed. The last three show `Allowed` or `Not allowed`; `Log access` can also show `Through Shizuku`, `Waiting for Shizuku` or `Not needed for your key`. States are read again when the user returns to Settings.
- `dnd-access`: the `Do Not Disturb access` row shows `Allowed` or `Not allowed` and opens `Allow Do Not Disturb access?` with `Not now` (`Done` once access is granted) and one confirm: `Allow with Shizuku` when Shizuku is available and hasn't failed, otherwise `Open settings`. With access already granted it shows `Do Not Disturb access granted.` and stays open. If access is granted while it's open, it closes by itself. Granting access changes phone settings, so ask before you tap a confirm.
- `theme`: the `Theme` row, which shows the mode and colours in use, opens the `Themes` screen. `Mode` has `System default`, `Light` and `Dark`. `Colours` has `Wallpaper` (Android 12 and later only, with `Follows your phone's system colours`), `Blue`, `Green`, `Amber` and `Monochrome`, each with three colour dots. `Pure black (AMOLED)` is a switch that is disabled, with `Only applies in dark mode.`, when the resolved mode is light. Every choice applies at once.

## How to get to it (user POV)

- Home → `Settings` (the gear). Groups, top to bottom: `Snap Key`, `Behaviour`, `Access`, `Appearance`, `Backup & restore`, `About`.

## Driving it with sk

Preconditions:

- Starting settings: any, except for **App rules, change one**: the main switch is on, no schedule applies now or starts before the end, and `Press` runs a harmless action.
- Baseline from the README.
- Record `Double <n> ms · Hold <n> ms`, the confirmations switch and the App rules summary from `sk tap Settings --expect Timing` then `sk ui settings-before`.
- The `Show confirmations` row is a switch, so `sk ui` should mark it `checked` when on. Take a screenshot as well until a phone run confirms that.
- Record the theme mode, colours and pure black state, not just whether the screen is dark. The Themes screen's rows are radio buttons and a switch, so `sk ui` shows which is checked.

- **Timing.** Run `sk tap Timing --expect "Double-press window"`, then `sk ui timing`. The dialog shows `Double-press window: <n> ms` and `Press and hold: <n> ms`, matching the row. Move a slider with `sk sh "input swipe <x1> <y> <x2> <y> 600"` across the slider bounds from `sk ui`, then confirm the label changed in 25 ms steps. Run `sk tap Done`, and check that the row's summary shows the new values. Restore by dragging back to the recorded values; use `Reset` only if they were 350 / 650.
- **Show confirmations.** Run `sk tap "Show confirmations"`, then `sk shot confirmations`. The switch changes visually. Tap again and take a second screenshot to prove restoration.
- **App rules, read only.** Run `sk tap "App rules" --expect "Add an app"`, then `sk ui rules`. The page lists the apps named in the row's summary. App names are private, so keep dumps local.
- **App rules, change one.** Use a harmless app that has no rule. Run `sk tap "Add an app" --expect "Search apps"`, find the app and tap it. Tap `Press`, choose a harmless action that differs from the normal one, or `Do nothing`, and check the row on the `App rule` page. Ask the user to press once in that app and once on the home screen, and compare `sk state`: each press runs its own action. Then turn on `Pause in this app`, confirm with `Pause`, and ask for a press there: nothing runs. Turn the switch off, go back, and show that the app is no longer in the list.
- **Theme.** Scroll Settings down, run `sk tap Theme --expect Themes`, then `sk ui themes`. Tap a mode or colour, take a `sk shot`, and check that the screen recolours without leaving the page. With `Dark` chosen, toggle `Pure black (AMOLED)` and compare screenshots: the background turns black and the cards stay dark grey. Tap the recorded choices again, then `sk back`.

## Gotchas

- `Wallpaper` shows the system's Material You palette, not the wallpaper itself. ColorOS can keep an old palette after a new wallpaper, especially a live one, so the app stays blue. Before calling it an app bug, read `sk sh "settings get secure theme_customization_overlay_packages"` (the `system_palette` seed and `color_source`) and `sk sh "cmd overlay lookup android android:color/system_accent1_500"` (the colour every app gets). If those are blue, the app is right.
- Slider positions come from the slider's bounds, which shift when the dialog scrolls. Read the bounds from a fresh `sk ui` before every swipe.
- Values outside the range are clamped (200–600 and 300–1200), so a long swipe lands on the end of the range. A learned log line without explicit edges raises the hold minimum to the next 25 ms step above its release gap, up to 475. The Find X9's Oppo line keeps 300.
- A swipe moves the thumb to its start point first, so start on the thumb: x = left + (value − min) / (max − min) × width. A swipe that starts elsewhere jumps the value before it drags.
- `Reset to defaults` sets 350 / 650 at once. On 2026-12-09, leaving Home for About and coming back (the 1.3.0 layout) kept a changed value; that proves persistence.
- `sk ui` suspends the SnapKey Map service for a moment, so a dump can show `App rules aren't working`. Use `sk shot`. The service then learns which app is open only from the next window change, so leave the app and open it again before a press.
- `Show confirmations` changes only pop-ups for success. Errors still show, so an error toast doesn't prove the switch is broken.
