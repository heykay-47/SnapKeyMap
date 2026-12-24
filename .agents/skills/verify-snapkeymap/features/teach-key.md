# Teach the Snap Key

The teach wizard learns how the phone reports the Snap Key. That's either a normal key event or a line in the system log, plus the precise input device when Shizuku is running. It asks the user to press the key a few times, then to press a different key, and saves the key only when the user taps `Save key`.

## Sub-features

- `teach-preflight`: before `Start`, cards warn `First: set Oppo's Snap Key action to None`, `Turn on the SnapKey Map service first`, `No log access yet` or `Connect to the system log`, as needed.
- `teach-run`: `Hands off` for 5 seconds, then three 3-second `Press the Snap Key once` windows, each followed by 1 second of `Let go`, then 3.5 seconds of `Now press and hold it`. `Cancel` leaves the teach screen without saving a key, back to where the user came from (Settings when opened from Settings, Home when opened with Fix), not to the intro.
- `teach-candidate`: `Key found. Not saved yet.`, the matched input key or log line, and `Check a different key before saving. Your previous key is still unchanged.` Buttons are `Check a different key`, `Teach it again` and `Cancel`. On the Find X9 the match reads `Matched log line: KEYLOG_OplusKeyEventUtil: should not notify undefined keys in restrict listen mode`. That's the known Oplus key line, so it isn't a wrong match.
- `teach-check`: `Check a different key` shows `Press a different key once, then release it` (a volume key is recommended), then `Hands off` with `Checking the last events…`. A pass shows `Different-key check passed`, `This check covers the key you pressed, not every possible key. Save this key?`, and replaces the first button with `Save key`. `Save key` stores the key and returns to where the user came from.
- `teach-failure`: every failure says `Nothing was saved. Your previous key is unchanged.`, with `Try again` and `Back`. Titles are `Couldn't find your Snap Key`, `Your key was seen during the check` (the Snap Key was pressed, or another key looks the same), `Couldn't observe a different key` and `The check was interrupted` (access was lost).
- `teach-seen-again`: pressing the Snap Key after the check passes but before `Save key` shows `Check a different key again`. The learned key is kept and `Save key` is replaced by `Check a different key`.
- `teach-rotation`: rotating the phone keeps the run going at the same step.
- `teach-stopped`: leaving the app or turning the screen off stops an unsaved run. The intro then shows a `Teaching stopped` card until Start or Back.
- `teach-save-failure`: `Couldn't save your key`, with `Retry save` and `Cancel`. The previous key is unchanged.

## How to get to it (user POV)

- Home → `Settings` → `Teach the Snap Key again`.
- Home status card → `Fix` when it reads `Teach the Snap Key again so it can be detected.`
- Setup → the teach page.
- Launcher → long-press the app's icon → `Teach the Snap Key again`. See [App icon shortcuts](./app-shortcuts.md).

## Driving it with sk

Preconditions:

- Starting settings: any for the intro. For a full run, the main switch is on and one gesture runs a harmless action.
- Baseline from the README.
- For a full run, the user agrees to re-teach and is there to press the key. Only `Save key` replaces the stored key. Cancellation and every failure keep it. A maintenance pass can inspect the intro and leave without starting.
- `sk doctor` shows the accessibility service on and READ_LOGS granted, unless you're testing the preflight cards.

- **Open.** Run `sk tap Settings --expect Timing`, then `sk tap "Teach the Snap Key again" --expect "Teach your Snap Key"`. Capture `sk ui teach-intro` and `sk shot teach-intro`. The dump can contain a false service-warning card, which moves Start before a tap lands.
- **Start.** Only during an approved teaching run, ask the user to tap Start if the helper blocks it. Follow the screen's prompts without dumping or driving while they press.
- **Result.** After the user completes the prompts, capture `sk ui teach-result` and `sk shot teach-result`. Record `Key found. Not saved yet.` and the matched-key information, or the failure title. Do not report success from the phase timer alone.
- **Check.** The check window is too short for a chat round trip. Ask the user to tap `Check a different key` themselves, then press and release a volume key once without touching the Snap Key. Capture `sk ui teach-check` and `sk shot teach-check`. Expect `Different-key check passed` and a `Save key` button.
- **Finish.** Only if the user agreed to replace the key, run `sk tap "Save key" --expect Timing`. Otherwise run `sk tap Cancel` and report the save as not run. After a save, prove detection with a gesture whose action is harmless, such as a Flashlight double press done twice. The card should read `Last: <gesture> · <n>s ago`, and `sk state` should show the torch on and off for the app's PID.
- **Cancel path.** Ask the user to tap Start, then tap Cancel during Hands off, before any key presses (5 s is too short for the user to report back first). Confirm with `sk shot` that Settings returns. Do not report this path tested if you inspected only the intro.

## Gotchas

- Injected key events aren't a valid stand-in. They skip `getevent`, and Oppo's log writes each edge two or three times within microseconds. Only real presses prove learning.
- Leaving the app while learning, for example to check something in Settings, stops the run and shows `Teaching stopped`. It can also cost the log-access consent (cached for only 60 s), so the intro may ask to connect again.
- If Oppo's own action is still on, pressing the key also runs it (Mind Space, the camera, and so on), which takes the app out of the foreground. Check `First: set Oppo's Snap Key action to None` first.
- For bug reports, ask the reporter first what the wizard showed: the matched line, or the failure title.
- Start requires the accessibility service and, when READ_LOGS is granted, FULL log access. Use doctor and a screenshot before diagnosing a disabled Start from XML alone.
