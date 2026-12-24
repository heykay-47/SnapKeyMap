# Profiles

A Profile is a set of actions, one for each gesture. The user can keep up to 20, choose the active one, and let one take over at the same time every day. With one Profile, Home shows nothing about them.

## Sub-features

- `profiles-list`: the `Profiles` row in Settings opens the `Profiles` page, with `Add a Profile` and every Profile. With two or more, each has a radio button (`Make <name> the active Profile`) and a `Schedule` row shows. With 20, a sentence replaces `Add a Profile`.
- `profile-add`: a dialog with `Name`. `Add` is disabled for an empty name, more than 40 characters or a name in use. The new Profile is a copy of the active one, its page opens, and the active one stays active.
- `widget-add`: with two or more Profiles, `Add widget` asks the launcher to add the [Profile widget](./profile-widget.md). It is missing if the launcher can't.
- `profile-page`: `Profile` shows the name, `Make active` or `This is the active Profile.`, `Rename`, the five gestures with Try, and `Delete Profile`. The only Profile can't be deleted.
- `profile-delete`: the dialog names the Profile that becomes active, says if the schedule goes too, and lists the actions that would be deleted.
- `profile-switch`: Home's card shows `Active Profile` and opens a menu to switch. The gestures heading names that Profile, and the rows edit it.
- `profile-schedule`: `Use a schedule`, `Starts at`, `Ends at` and `Profile to use`. An end before the start shows `<time> the next day`. Equal times last all day. Turning it off keeps the choices.
- `schedule-on-home`: `<name> takes over at <time>.` before the start. While it applies: `<name> is in use until <time> because of its schedule. After that, <active> is used.`, with `Edit <name>` and `Schedule`.

## How to get to it (user POV)

- Home → `Settings` → `Profiles`.
- Home → the `Active Profile` card → `Manage Profiles`, with two or more Profiles.

## Driving it with sk

Preconditions:

- Starting settings: the main switch is on, the schedule is off, there are fewer than 20 Profiles, none is called `Test`, and `Press` and `Double press` run harmless actions.
- Baseline from the README. Record the Profiles, the active one, the schedule and `sk ui` of each Profile's gestures.
- Profile names are private, so keep dumps local. Use new Profiles for the journey and delete them at the end.

- **Add and edit.** Run `sk tap Settings --expect Timing`, `sk tap Profiles --expect "Add a Profile"`, then `sk tap "Add a Profile" --expect Name`. Tap the field, type with `sk sh "input text Test"`, and `sk tap Add --expect Rename`. Tap `Double press` and choose `Do nothing`, if that differs from the active Profile. On Home, `Double press` still shows the old action.
- **Switch.** On Home, tap the active Profile's name, then `Test`. The heading and the rows change. Ask the user for one press and compare `sk state`.
- **Schedule.** Make the original Profile active again. Open `Schedule`, turn on `Use a schedule`, and choose `Test` with a start two minutes ahead and an end two minutes later. Stay on Home. `sk shot` before the start, during it and after the end: the sentence changes without a tap. Ask for one press in each, and check Press history for `Scheduled Profile Test: `.
- **Delete.** Open the Profile's page, tap `Delete Profile`, read the dialog, and tap `Delete`. With one Profile left, Home's card is gone.

## Gotchas

- Home's rows and Try use the active Profile, also while a scheduled one is in use. Only a real press follows the schedule.
- Don't change the phone's clock, time zone or 12/24-hour setting without the user's agreement. Put it back afterwards.
- The Profile card sits below the status card, so the transient service warning in a dump can block taps on it. Scroll the status card offscreen first.
