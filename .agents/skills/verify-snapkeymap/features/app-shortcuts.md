# App icon shortcuts

Long-pressing SnapKey Map's icon in the launcher offers two shortcuts. `Use SnapKey Map: on / off` flips the same value as Home's bar and the Snap Key tile, and `Teach the Snap Key again` opens the teach screen. A launcher that shows short labels reads `On / off` and `Teach key`.

## Sub-features

- `shortcut-on-off`: a toast says `SnapKey Map is on`, `SnapKey Map is off` or `SnapKey Map is on, but its service is off`. The launcher stays in front.
- `shortcut-not-ready`: nothing changes, the app opens and a toast says why: `Set up SnapKey Map first`, `SnapKey Map is waiting for Shizuku` or `Turn on the SnapKey Map service first`.
- `shortcut-teach`: the teach screen opens over the page that was showing, and Back returns to that page with its state. If teaching was already open, it stays, with its `Teaching stopped` card if a run was stopped.
- `shortcut-private`: other apps can't start `ShortcutActivity`.

## How to get to it (user POV)

- Launcher → long-press the SnapKey Map icon → tap a shortcut. Dragging a shortcut out of the menu puts it on the home screen.

## Driving it with sk

Preconditions:

- Starting settings: any.
- Baseline from the README. Record Home's bar. The app must have run once since it was installed.
- The launcher isn't part of SnapKey Map, so ask before driving it, or ask the user to tap.

1. `sk sh "dumpsys shortcut com.heykay.snapkeymap"` lists `on_off` and `teach` with their labels.
2. Go to the launcher, long-press the icon and capture `sk shot shortcut-menu`. Check both icons and labels in light and dark.
3. Tap on / off and capture the toast with `sk shot` at once. Compare the tile and Home's bar, then tap it again to restore the starting state.
4. Open a page such as Settings → Theme, go to the launcher and use teach. Expect `Teach your Snap Key`. `sk back` returns to Themes. Don't tap Start.
5. `sk sh "am start -n com.heykay.snapkeymap/.ui.ShortcutActivity -a on_off"` must fail with `Permission Denial` and leave the bar unchanged.

## Gotchas

- The labels don't follow the state on purpose. Only the toast names it.
- Don't manufacture a not-ready state by clearing the learned key or revoking access.
- Turning SnapKey Map on can raise Android's device-logs dialog, as it does from the tile. Let the user answer it.
