# Choose a gesture's action: lock screen, then App rule, then the normal action

Version 1.4.0 adds a **Lock-screen action** for each **Gesture** and turns Paused apps into **App rules**, so one press can match more than one setting. SnapKey Map picks the action in this order:

1. While the lock screen is showing, it uses the gesture's **Lock-screen action**.
2. Otherwise, if the app in front has an **App rule**, it pauses or uses the rule's action.
3. Otherwise, it uses the gesture's normal **Action**.

The lock screen comes first because the app "in front" is unreliable while the phone is locked, and because what someone wants on the lock screen, such as the flashlight, doesn't depend on the app they last used.

Existing settings move to the new model without changing behaviour. A gesture marked Only when unlocked gets the Lock-screen action Do nothing. Each Paused app becomes an App rule that pauses. This changes the saved data, so the backup format moves from 1 to 2. Version 1.4.0 restores both formats. Version 1.3 refuses a format-2 backup and asks to update the app first.

## Considered Options

- **App rule first.** Rejected, because a rule for the last-used app would then decide what the key does on the lock screen.
- **Keep Paused apps and add per-app actions separately.** Rejected, because there would be two lists of apps with overlapping meanings.
- **Keep backup format 1 and add fields.** Rejected, because version 1.3 would restore such a file and silently drop the App rules and Lock-screen actions.
