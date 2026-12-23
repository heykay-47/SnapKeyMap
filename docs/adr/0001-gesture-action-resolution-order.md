# Choose a gesture's action: screen off, lock screen, App rule, scheduled Profile, then the active Profile

Version 1.4.0 adds a **Screen-off action** and a **Lock-screen action** for each **Gesture**, turns Paused apps into **App rules**, and puts the normal **Actions** in **Profiles**, so one press can match more than one setting. SnapKey Map picks the action in this order:

1. While the screen is off, it uses the gesture's **Screen-off action**.
2. While the phone is locked, it uses the gesture's **Lock-screen action**.
3. If the app in front has an **App rule**, it pauses or uses the rule's action.
4. While a **Profile schedule** applies, it uses the scheduled **Profile**'s action.
5. Otherwise, it uses the active **Profile**'s action.

A setting that has nothing for the gesture is skipped. Do nothing is a choice, so it isn't skipped.

The screen being off comes before the lock screen because the phone is usually locked by then, and a Lock-screen action would otherwise hide every Screen-off action. The lock screen comes before App rules because the app "in front" is unreliable while the phone is locked, and because what someone wants on the lock screen, such as the flashlight, doesn't depend on the app they last used. A gesture with no Lock-screen action still follows the App rule of the last-used app there, as Paused apps did in version 1.3. An App rule comes before Profiles because it is about one app, while a Profile is about all of them.

Whether the screen was off is decided when the key first goes down, because lifting the phone can wake the screen before a Double press or a hold ends. Everything else is read when the gesture is complete.

A press waits for another press or a hold only when a setting that applies at that moment has an action for it. A Double press set for one app doesn't slow down Press in other apps. A gesture that is paused or set to Do nothing in one place, but has an action in a setting below it, is still recognised there. Otherwise a Double press that should do nothing on the lock screen would run Press twice.

A scheduled Profile has an entry for every gesture, so it never falls through to the active Profile. The app fills in Do nothing when it saves the schedule. Otherwise a gesture that the Profile's page shows as Do nothing would run the active Profile's action at night.

The active Profile isn't a setting below the scheduled one, because one replaces the other. A press then waits only for what the scheduled Profile needs, just as if it were the active one. If it has nothing on Double press, two quick presses run its Press action twice, even if the active Profile has a Double press.

The active Profile's actions are the normal actions. They are stored only in the Profile.

Existing settings move to the new model without changing behaviour. The normal actions become one Profile. A gesture marked Only when unlocked gets the Lock-screen action Do nothing. Each Paused app becomes an App rule that pauses. This changes the saved data, so the backup format moves from 1 to 2. Version 1.4.0 restores both formats. Version 1.3 refuses a format-2 backup and asks to update the app first.

## Considered Options

- **App rule first.** Rejected, because a rule for the last-used app would then decide what the key does on the lock screen.
- **Keep Paused apps and add per-app actions separately.** Rejected, because there would be two lists of apps with overlapping meanings.
- **Copy a Profile's actions into the normal actions when it is chosen.** Rejected, because the two copies could differ after an edit.
- **Make a schedule change the active Profile.** Rejected, because the app would have to run at the start and end time, and to remember which Profile to go back to.
- **Keep backup format 1 and add fields.** Rejected, because version 1.3 would restore such a file and silently drop the App rules and Lock-screen actions.
