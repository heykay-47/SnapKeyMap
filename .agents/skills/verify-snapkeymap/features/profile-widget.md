# Profile widget

The home screen widget shows the Profile in use and a short note below it. A tap switches to the next Profile, or opens the app when a switch would change nothing.

## Sub-features

- `widget-switch`: with no schedule in force, the note is `Active Profile`, or `Until <time>` if a schedule starts later. A tap makes the next Profile active and the app stays closed.
- `widget-scheduled`: while the schedule applies, the widget shows its Profile with `Until <time>` or `All day`. If that Profile is also the active one, the note is `Active Profile`. A tap opens Home.
- `widget-one-profile`: with one Profile, a tap opens Settings › Profiles.
- `widget-off`: with the main switch off, the note is `Turned off`, also during a schedule. A tap still switches the Profile, never the main switch.
- `widget-private`: other apps can't switch the Profile.

## How to get to it (user POV)

- Launcher → long-press the home screen → `Widgets` → `SnapKey Map` → `Profile`.
- Home → `Settings` → `Profiles` → `Add widget`, with two or more Profiles.

## Driving it with sk

Preconditions:

- Starting settings: at least two Profiles, with the schedule off. If a Profile is missing, add one and delete it at the end.
- Baseline from the README. Record the active Profile, the schedule and the main switch.
- The launcher isn't part of SnapKey Map, so ask before driving it, or ask the user to add the widget and tap it.
- Profile names are private, so keep screenshots local.

1. Tap the widget once and capture `sk shot widget`. Open the app and check that Home's `Active Profile` is the same.
2. Set a schedule that starts two minutes ahead and ends two minutes later. Go to the launcher and capture before the start, during it and after the end. The name changes without a tap.
3. During the schedule, tap the widget. Home opens, and the active Profile is unchanged.
4. `sk sh "am broadcast -n com.heykay.snapkeymap/.ProfileSwitchReceiver"` must fail or leave the active Profile unchanged.
5. `sk sh "dumpsys alarm"` lists at most one alarm for `WidgetClockReceiver`, with a window of 10 minutes.
6. Put back the active Profile and the schedule, and ask the user to remove the widget.

## Gotchas

- On Android 15 and later, `am force-stop` disables the widget until the app is opened again. That is Android's behaviour.
- Don't change the phone's clock, time zone or language without the user's agreement.
