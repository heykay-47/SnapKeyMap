# SnapKey Map agent guide

SnapKey Map is an Android app that maps the Oppo Find X9's Snap Key to apps and actions. It uses Kotlin, Jetpack Compose and Material 3. The minimum SDK is 29 and the target SDK is 36. The package is `com.heykay.snapkeymap`.

Read [CONTRIBUTING.md](CONTRIBUTING.md) before you change code. Its "Find the relevant code" section maps each source file to its job. Its "Find X9 device notes" section records how the phone reports the key.

## Build in CI only

Do not install a JDK or the Android SDK on the host. The [Build APK workflow](.github/workflows/build.yml) runs `./gradlew testReleaseUnitTest assembleRelease`, checks the APK permissions and proves the build is reproducible.

- A pull request build uses a temporary debug key. Its APK does not install over a release build.
- To get a release-signed APK for the phone, push the branch and run `scripts/phone-build`. It runs the workflow on that branch and copies the APK to the maintainer's Downloads folder. It refuses an APK that is not signed with the release certificate.

## Follow these conventions

- Use the terms in [GLOSSARY.md](GLOSSARY.md) in code, UI text, docs and issue replies.
- Give each pull request one change and a Conventional Commit title, such as `fix(engine): ignore duplicate key edges`.
- Put each closed issue on its own `Fixes #n` line.
- Commit as `heykay-47 <krithick008@proton.me>`.
- Change settings through `ConfigStore.update`, as in `SnapEngine.store.update { it.copy(enabled = on) }`.
- Serialize with `org.json`. Do not add a JSON library.
- Do not add the `INTERNET` permission. If a change needs another permission, update `app/expected-permissions.txt` in the same pull request and say why. CI fails on any unlisted permission.

## Know the rules and what enforces them

Run `scripts/check` before you push. CI runs the same command. It needs no Android SDK.

| Rule | Enforced by |
|---|---|
| Let the app's own text wrap. Shorten only a name that the user or another app chose, with `NameText`. | `scripts/check-changes` (`cut-text`) |
| Build a dialog with `SnapDialog`, or `SnapInputDialog` when there is something to type. | `scripts/check-changes` (`raw-dialog`, `typing-in-snap-dialog`) |
| Describe a Shizuku helper process with `shizukuHelper`. | `scripts/check-changes` (`shizuku-helper`) |
| Keep text about unreleased app changes out of `README.md` and the website pages in `docs/`. Put it on the `docs/<version>-release` branch. | `scripts/check-changes` (`live-text`) |
| Run phone commands through `sk`, never raw `adb shell`. | `sk sh` refuses unsafe commands, and `test_sk.py` checks the guide |
| Let only one `sk` drive the phone at a time. | `sk` takes a lock |
| Say what a new action really did. | The compiler: every branch in `ActionRunner` returns an `ActionResult` |
| List every permission in `app/expected-permissions.txt`. | The build workflow compares it with the APK |
| Match `versionCode` to `versionName`. | `app/build.gradle.kts` |
| Write phone guide steps that work from any starting settings, or say which settings they need. | `test_sk.py` requires `Starting settings:` in every guide. Whether it is complete is checked in review |

A line that needs an exception ends with `// allow(<rule>): <reason>; until <YYYY-MM-DD>; approved by <name>`. Ask the maintainer first, and never fill in the approval yourself.

When the maintainer corrects you, fix the mistake and add its rule here. If the rule is already here and nothing enforces it, add a check in the same change. Prefer a design or a type that makes the mistake impossible, then a check. Remove a rule once its mistake can't happen.

## Prepare a release only with the maintainer

- `versionCode` is major × 10000 + minor × 100 + patch. For example, 1.2.0 is `10200`.
- Write the release notes in `fastlane/metadata/android/en-US/changelogs/<versionCode>.txt`, at most 500 characters.
- Add a `## Delivered in v<version>` section to `ROADMAP.md`.
- Run `scripts/release-check`. It checks the three items above.
- Never create or push a version tag. A tag publishes a release, and only the maintainer does that.

## Test on the device honestly

The maintainer has one phone and no emulator. The `verify-snapkeymap` skill in `.agents/skills/` drives that phone over adb and lists the rules that protect its settings. Unit tests do not prove phone behavior. Never say a device test passed unless it ran and you saw the result.
