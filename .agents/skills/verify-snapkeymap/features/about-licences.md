# About and licences

About shows the app's name, version and author, links to the source code and to sponsorship, and opens a screen of open-source licences. Those licence texts are bundled in the app and can be read offline.

## Sub-features

- `about-version`: About shows `Version <versionName> · By Krithik (heykay-47)`.
- `about-links`: `Source code`, `Author’s GitHub`, `Telegram support group`, `Buy Me a Tea` and `Sponsor on GitHub` open the browser or Telegram.
- `about-updates`: the `Get updates` card has `Open in F-Droid` (opens F-Droid's page for the app) and `Add to Obtainium` (opens Obtainium's add dialog, or its download page when Obtainium isn't installed). Inspect them; don't add the app to Obtainium during a pass.
- `licences-index`: `Open-source licences` lists the libraries, then `Complete attribution notices`, then `Licence texts`.
- `licences-detail`: tapping a library shows its name, versions, `Project website`, `Read complete attribution notices` and the full licence text.

## How to get to it (user POV)

- Home → `Settings` (the gear) → `About SnapKey Map` at the bottom.
- The one-time `What's new` dialog → `Get updates`. Back then returns to Home.
- About → `Open-source licences` at the bottom.
- Licences → any library row, such as `Shizuku`.

## Driving it with sk

Preconditions:

- Starting settings: any.
- Baseline from the README. Nothing is changed, so nothing needs restoring.

- **Open About.** Run `sk tap Settings --expect Timing`, scroll down, then `sk tap "About SnapKey Map" --expect "Open-source licences"`, then `sk ui about`. The text shows `Version <versionName> · By Krithik (heykay-47)`, matching `sk doctor`.
- **Open licences.** Run `sk tap "Open-source licences" --expect Libraries`, then `sk ui licences`. The title is `Open-source licences`, and the rows include `Shizuku` / `MIT (Shizuku)` and `Hidden API Bypass` / `Apache-2.0`.
- **Read one licence.** Run `sk tap Shizuku --expect "Project website"`, `sk ui shizuku`, then `sk shot shizuku`. The detail shows the library's full name and version (`Shizuku API, provider, aidl and shared 13.1.5` in 1.1.0), the `Project website` and `Read complete attribution notices` buttons, the heading `MIT (Shizuku)`, and licence text starting `MIT License` / `Copyright (c) 2021 RikkaW`.
- **Back out.** Run `sk back` four times, then `sk wait "What the Snap Key does"`. Back goes detail → index → About → Settings → Home.
- **Links (optional).** `sk tap "Source code"` opens the browser on github.com/heykay-47/SnapKeyMap. Check it with `sk ui --all` (the foreground package is the browser), then use `sk back` to return.

## Gotchas

- `Licence texts` sits below the fold on a 2760 px screen. Run `sk scroll down` before you wait for it.
- On 2026-10-28 the first `sk tap Shizuku` was dropped without error: the screen stayed on the index. Always pass `--expect`.
- Back from the licence detail returns to the index, not to About. Count your `sk back` presses.
