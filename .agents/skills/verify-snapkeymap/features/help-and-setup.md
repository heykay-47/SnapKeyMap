# Help and setup

Help & feedback has four groups: Getting started, Troubleshooting, Questions and Contact. It links to the full help on the website, the Telegram group and the bug form, and can restart the setup flow, which walks through the grant method, log access, the accessibility service, battery, notifications, teaching the key, and choosing actions.

## Sub-features

- `help-read`: the `Help & feedback` screen. `Getting started` has `Run setup again` and `Setup steps`. `Troubleshooting` has the [`Press history`](./press-history.md) row and five questions, from `Paused after a restart?` to `Grant refused with GRANT_RUNTIME_PERMISSIONS?`. `Questions` has `Why does Silent turn on Do Not Disturb?`, `Is it safe?` and `Full help on the website`. `Contact` has `Telegram support group` (its `Join the group` button opens t.me in the browser or Telegram; don't tap it during a read-only pass) and `Report a bug`.
- `setup-rerun`: `Run setup` resets setup completion, skipped steps, the grant method and the current page. It opens setup at the method choice. Actions and the taught key are kept. `Skip` and `Next` (`Finish` on the last page) sit in a bar pinned to the bottom, under the reason Next is disabled. Back is only the toolbar arrow or system back.
- `intro`: the first-run intro with `Get started` and `Skip`, controlled by the stored `introSeen` flag. An update from a build that already finished setup skips it.

## How to get to it (user POV)

- Home → `More options` (⋮) → `Help & feedback`.
- Help & feedback → `Run setup`.
- A fresh install opens the intro, then setup.

## Driving it with sk

Preconditions:

- Starting settings: any.
- Baseline from the README.
- For `setup-rerun`: the user has agreed. The run clears `setupComplete` and the stored grant method, so Home stays hidden until setup is finished again.

- **Read Help & feedback.** Run `sk tap "More options" --expect "Help & feedback"`, `sk tap "Help & feedback" --expect "Run setup again"`, then `sk ui help`. Every question starts closed, with state `Collapsed`. Tap one to open its answer below it; the state becomes `Expanded`. An open `Is it safe?` adds a `Source code` button that opens the browser; don't tap it. Close the answers you opened before leaving. Leave with `sk back`; do not tap Run setup during a read-only pass.
- **Website link.** Run `sk tap "Full help on the website"`, then `sk ui --all web`. The browser opens the project's help page. Come back with `sk back`.
- **Re-run setup (consent needed).** Run `sk tap "Run setup"`, then `sk ui setup-method`. The setup flow opens at the method choice (Shizuku or ADB). Finish every page with the user's existing choices so that Home returns. The run isn't complete until `sk launch` prints `ready: SnapKey Map` again.

## Gotchas

- The intro can't be reached on the user's phone without `pm clear`, which is forbidden. Report `intro` as unverified unless a spare device or a fresh install has been agreed.
- Leaving the setup flow halfway leaves the app on setup at the next launch. That's correct behaviour, not a crash, but the user's Home is gone until setup is finished.
- ColorOS 16+ with permission monitoring blocks `pm grant` from adb. The ADB grant page can't be completed from the shell; use the Shizuku route or the user's help.
