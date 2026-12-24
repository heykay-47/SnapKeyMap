# Quick Settings tile

The Snap Key tile flips the same value as the `Use SnapKey Map` bar on Home. It displays On, Off, Set up in app or Service off. Long-press opens SnapKey Map.

## Sub-features

- `tile-toggle`: On is active and Off is inactive. Home's bar follows each change, also while Home is open under the panel.
- `tile-setup`: Set up in app means there is no Learned key or required Log access is missing. The tile is inactive and tapping opens the app.
- `tile-service-off`: Service off means the Learned key is a key event and the SnapKey Map service is off. The tile is inactive, never On, and tapping opens the app.
- `tile-on-service-off`: On, service off means the Learned key uses Log access and the SnapKey Map service is off. The tile stays active and still toggles the mapping.
- `service-tile`: the separate SnapKey service tile (`com.heykay.snapkeymap/.ServiceTileService`) turns the SnapKey Map service off and on. Its nodes also match a search for `SnapKey`, so use the full label. Turning the service off changes the user's setup: ask first and restore it.
- `tile-open`: long-press opens the app. A locked-phone tap requires the user to unlock first.

## How to get to it (user POV)

- Add Snap Key to Quick Settings through the panel's edit screen, then tap it in the panel.

## Driving it with sk

Preconditions:

- Starting settings: the tile shows On or Off. In any other state a tap opens the app, so report the switch steps as not run.
- Baseline from the README. Record the bar, the real card state and tile layout before changing anything.
- The tile must be present. Ask before adding it, and agree whether it stays after the test.
- On this phone, approved temporary addition works with `sk sh "cmd statusbar add-tile com.heykay.snapkeymap/.SnapTileService"`. Removal uses `remove-tile` with the same component. Record `settings get secure sysui_qs_tiles` first; compare the list after removal. Never rewrite the whole list. ColorOS doesn't write the added tile into `sysui_qs_tiles`, so also prove removal with a panel dump that has no `Snap Key` node.

1. Save `sk shot home-before`. Open the panel with `sk sh "cmd statusbar expand-settings"`.
2. Inspect only Snap Key nodes from the hierarchy where possible. A full `sk ui --all` or screenshot can include private notification content.
3. On the checked phone, the clickable tile node has description `Snap Key`, text On or Off, and a checked flag. Use fresh bounds and tap it once with `sk tap --all "Snap Key" --index <clickable-node-index>`. It was index 1 on 2026-12-09: index 0 is the caption.
4. Collapse the panel with `sk sh "cmd statusbar collapse"`. Return to the app and capture `sk shot home-after` to prove the switch changed.
5. Repeat to restore the original switch. With System logs, check the listening state too. Turning the app on from the tile can raise Android's `Allow SnapKey Map to access all device logs?` dialog over Home. Let the user answer it. If Paused asks for consent, let the user reconnect from the foreground; the switch alone is not proof of Ready.
6. For long-press, go to the launcher with `sk sh "input keyevent KEYCODE_HOME"`, open the panel, then long-press the tile's fresh centre with `sk sh "input swipe <x> <y> <x> <y> 1200"`. `dumpsys window | grep mCurrentFocus` should then show SnapKey Map's MainActivity.
7. Remove a tile added only for this test. Compare the stored tile list with the original and leave Home in its starting state.

## Gotchas

- Multiple nodes can say Snap Key; choose the clickable tile, not its caption. Read the current node list rather than assuming an index.
- Do not manufacture Set up in app by clearing the taught key or revoking access.
- A Paused card was observed after toggling from the panel on 1.2.0. Ready was present again on resume. The cause was not established; do not call it a confirmed tile defect.
- Long-press and locked-phone behavior need separate live checks. A tap test does not prove them. Long-press from the launcher was proven on 2026-12-09; the locked-phone tap has not been driven.
