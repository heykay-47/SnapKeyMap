# Press history

A page in Help & feedback that lists the last 50 presses, newest first. Each entry shows the gesture, the time and what happened, so a user can see whether SnapKey Map noticed a press and why nothing ran.

## Sub-features

- `history-ran`: the action's label as Home shows it, then its result. A Lock-screen action starts with `Lock screen: `, a Screen-off action with `Screen off: ` and an action from an App rule with `App rule for <app>: `. While a schedule applies, an action from it starts with `Scheduled Profile <name>: `. `Started. SnapKey Map can't tell if it worked.` is for actions whose result Android doesn't report. Flashlight, Ringer, Do Not Disturb, Stopwatch and the phone switches say what changed, such as `Flashlight on`.
- `history-not-run`: the action's label, `Didn't run` and the message the app showed, such as `Turn on the SnapKey Map service first`. `<app> was still opening or closing` and `Android refused this action` appear only here. A phone switch that opened settings instead says why, such as `Shizuku isn't running, so this opens settings instead.`
- `history-nothing`: `Nothing ran` and the reason, such as `This gesture had no action`, `This gesture was set to do nothing while the phone is locked` or `SnapKey Map was paused in <app>`.
- `history-unfinished`: `Snap Key press` in place of a gesture, when the press ended before it became one. The reason says that SnapKey Map was turned off, the release was never reported, or detection stopped or restarted.
- `history-clear`: `Clear` empties the list. It also empties the detections in the bug report and the status card's `Last:`.
- `history-empty`: `No presses yet`, and what to do next.
- `history-not-listening`: a `Not listening now` card while the Snap Key can't be detected.

## How to get to it (user POV)

- Home → `More options` (⋮) → `Help & feedback` → `Press history`.

## Driving it with sk

Preconditions:

- Starting settings: the main switch is on, no schedule applies now or starts before the end, and the app in front has no App rule.
- Baseline from the README. The status card reads `Ready`, and the user is there to press the key.
- `Press` runs a harmless action such as Flashlight. Record the torch state.
- App names in the list are private. Keep dumps and screenshots local.

- **Open it.** Run `sk tap "More options" --expect "Help & feedback"`, `sk tap "Help & feedback" --expect "Press history"`, `sk tap "Press history" --expect Back`, then `sk ui history`. Each press is one node, such as `Press. 14:32:10. Flashlight on / off. Flashlight on`.
- **A press.** With the page open, ask for one press. The new entry is on top. Compare it with `sk state`, then ask for a second press to restore the torch.
- **On the lock screen.** Record Press's Lock-screen action. Set it to `Do nothing` ([Gesture actions](./gesture-actions.md)), ask for one press on the lock screen, unlock and read the entry. Set it to another harmless action and repeat: the entry starts with `Lock screen: `. Restore the action you recorded.
- **Clear.** Ask first, because it also clears the detections in the bug report. Run `sk tap Clear`, then `sk wait "No presses yet"`.

## Gotchas

- An update, a force stop or a phone restart empties the list. An empty list after one isn't a bug.
- With log or precise detection, SnapKey Map doesn't see presses while it is turned off, so they aren't listed. `SnapKey Map was turned off` can appear only when the key arrives as a key event.
- `sk ui` suspends the service for a moment. With key event detection that can show `Not listening now` in the dump. Use `sk shot`.
