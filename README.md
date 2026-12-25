<p align="center">
  <a href="#support"><img width="720" alt="Find SnapKey Map useful? Please support its development." src="docs/snapkeymap-svg/support-banner.svg" /></a>
</p>

<p align="center">
  <img width="128" alt="SnapKey Map icon" src="docs/snapkeymap-svg/snapkeymap-icon.svg" />
</p>

<h1 align="center">SnapKey Map</h1>

<p align="center">
  Map your OPPO Snap Key or OnePlus Plus Key to any app or action.<br>
  A different action for a press, a double press, a triple press, a press and hold, and a tap then hold. No root needed.
</p>

<p align="center">
  <a href="https://f-droid.org/en/packages/com.heykay.snapkeymap/">
    <img src="https://f-droid.org/badge/get-it-on.png" alt="Get it on F-Droid" height="80">
  </a>
  <a href="https://apps.obtainium.imranr.dev/redirect?r=obtainium://app/%7B%22id%22%3A%22com.heykay.snapkeymap%22%2C%22url%22%3A%22https%3A%2F%2Fgithub.com%2Fheykay-47%2FSnapKeyMap%22%2C%22author%22%3A%22heykay-47%22%2C%22name%22%3A%22SnapKey%20Map%22%7D">
    <img src="docs/badges/get-it-on-obtainium.png" alt="Get it on Obtainium" height="54">
  </a>
</p>

<p align="center">
  <a href="https://github.com/heykay-47/SnapKeyMap/releases/latest"><img alt="GitHub downloads" src="https://img.shields.io/github/downloads/heykay-47/SnapKeyMap/total?style=for-the-badge&logo=android&logoColor=%23fff&label=GitHub%20downloads&labelColor=%230657EA&color=%230657EA"></a>
  <a href="https://github.com/heykay-47/SnapKeyMap/releases/latest"><img alt="Latest release" src="https://img.shields.io/github/v/release/heykay-47/SnapKeyMap?style=for-the-badge&logo=github&logoColor=%23fff&label=release&labelColor=%23072C86&color=%23072C86"></a>
  <a href="https://github.com/heykay-47/SnapKeyMap/issues/new?template=bug_report.yml"><img alt="Report a bug" src="https://img.shields.io/github/issues/heykay-47/SnapKeyMap/bug?style=for-the-badge&logo=openbugbounty&logoColor=%23fff&label=bugs&labelColor=%23d73a4a&color=%23d73a4a"></a>
  <a href="https://github.com/heykay-47/SnapKeyMap/issues/new?template=feature_request.yml"><img alt="Request a feature" src="https://img.shields.io/github/issues/heykay-47/SnapKeyMap/enhancement?style=for-the-badge&logo=apachespark&logoColor=%23fff&label=feature%20requests&labelColor=%231499F8&color=%231499F8"></a>
  <a href="https://heykay-47.github.io/SnapKeyMap/"><img alt="Website" src="https://img.shields.io/badge/Website-38BCFB?style=for-the-badge&logo=googlechrome&logoColor=%23072C86"></a>
  <a href="https://github.com/sponsors/heykay-47"><img alt="Sponsor on GitHub" src="https://img.shields.io/badge/Sponsor-EA4AAA?style=for-the-badge&logo=githubsponsors&logoColor=%23fff&labelColor=%23EA4AAA&color=%23EA4AAA"></a>
  <a href="https://buymeatea.in/heykay47"><img alt="Buy Me a Tea" src="https://img.shields.io/badge/Buy%20Me%20a%20Tea-C8811E?style=for-the-badge&logo=buymeacoffee&logoColor=%23fff&labelColor=%23C8811E&color=%23C8811E"></a>
  <a href="https://t.me/snapkeymap"><img alt="Telegram group" src="https://img.shields.io/badge/Telegram-26A5E4?style=for-the-badge&logo=telegram&logoColor=%23fff&labelColor=%2326A5E4&color=%2326A5E4"></a>
</p>

---

## Navigation

- [Screenshots](#screenshots)
- [Features](#features)
- [Supported phones](#supported-phones)
- [Requirements](#requirements)
- [Get started](#get-started)
- [Documentation](#documentation)
- [Roadmap](#roadmap)
- [Contributing](#contributing)
- [License](#license)
- [Support](#support)

# Screenshots

<p align="center">
  <img width="32%" alt="Home screen with the Ready card and four gestures, including Circle to Search on Double press" src="docs/screenshots/snapkeymap_ss1.jpg" />
  <img width="32%" alt="Lower home screen with Timing, Show confirmations, Pause in apps, and tips" src="docs/screenshots/snapkeymap_ss2.jpg" />
  <img width="32%" alt="Action picker with Phone and Screen and navigation actions, including Circle to Search" src="docs/screenshots/snapkeymap_ss3.jpg" />
</p>
<p align="center">
  <img width="32%" alt="Action picker with Open actions and More actions such as Call a contact, Open a link, and App shortcut" src="docs/screenshots/snapkeymap_ss4.jpg" />
  <img width="32%" alt="Timing dialog with the double-press window and press-and-hold sliders" src="docs/screenshots/snapkeymap_ss5.jpg" />
  <img width="32%" alt="Help screen with Run setup again and Getting started" src="docs/screenshots/snapkeymap_ss6.jpg" />
</p>

# Features

Assign one action each to **Press**, **Double press**, **Triple press**, **Press & hold**, and **Tap, then hold**. For the last gesture, tap once, then hold the second press. When it is assigned, a quick double press runs on release instead of on the second press down. When Triple press has an action, a press or double press waits a split second to see if another press follows. Two quick presses then count as a double press, even if Double press does nothing.

To make a gesture do something else, or nothing, on the lock screen or with the screen off, tap it and then **On the lock screen** or **With the screen off**. Not every phone reports the key while the screen is off.

| Category | Actions |
| --- | --- |
| Phone | Flashlight, with its own brightness for each gesture on phones with Android 13 or later that can change it, ringer presets you can create and edit (ring, vibrate, silent), a distinct vibration for each ringer mode, Do Not Disturb, stopwatch, a timer of a length you choose in your clock app |
| Connections & settings | Turn Wi-Fi, Bluetooth, mobile data, auto-rotate, location or airplane mode on or off. These need Shizuku. Without it, a press opens the matching settings |
| Screen & navigation | Screenshot, Circle to Search, lock screen, notifications, quick settings, recent apps, home, back, power menu |
| Music & video | Play / pause, next and previous track, media volume up and down, mute / unmute media, volume slider |
| Open | Camera, video camera, voice assistant, Wi-Fi panel, Bluetooth settings, NFC panel, internet and mobile data panel |
| More | Call a contact (opens the dialer with their number), open a link (including `sms:` and `wa.me` links with a message filled in), run a supported app shortcut, run a Tasker task, send a broadcast to an automation app such as MacroDroid, Automate or Tasker |
| Open an app | Any installed app. Turn on **Open or leave** to go back to the home screen when the app is already in front |

**App rules** let the Snap Key do something else in one app, or nothing. Open **Settings > App rules**, tap **Add an app**, then pause the app or choose an action for a gesture. Gestures you don't change do what they normally do.

**Profiles** let you keep several sets of actions and switch between them on the home screen. Open **Settings > Profiles** and tap **Add a Profile**. It starts as a copy of the active one. With **Schedule**, another Profile takes over at the same time every day, such as at night, without changing which one is active. **Add widget** puts the Profile in use on your phone's home screen, and a tap switches to the next one. While a schedule applies, a tap opens SnapKey Map instead. Lock-screen actions, Screen-off actions, App rules and vibrations are the same in every Profile.

In **Settings** you can also hide confirmation pop-ups. Errors still show.

Tap ▶ next to a gesture to try its action without pressing the key. Turn SnapKey Map on or off with **Use SnapKey Map** at the top of the home screen or with the **Snap Key** Quick Settings tile. You can also long-press the app's icon to turn it on or off or to teach the key again, and drag either shortcut to your home screen. The **SnapKey service** tile turns the accessibility service itself off and on. Back up your settings, including the learned key, to a file and restore them after a reinstall. **Press history** shows what each press did, or why it did nothing. **Details** on the status card can copy a bug report or open a prefilled bug form.

The app follows Material 3. Under **Settings › Theme**, pick System, Light or Dark, wallpaper colours or one of eight palettes, and pure black for dark mode. It declares no internet permission.

# Supported phones

SnapKey Map supports **OPPO phones with a Snap Key** and **OnePlus phones with a Plus Key**. It is not limited to the Find X9. The app calls both buttons **Snap Key** during setup.

**App compatibility:** the maintainer tests on an **OPPO Find X9**. Users have also reported it working on the **Find X9 Pro, Find X9 Ultra, Find X9s, Find X9s Pro, OnePlus 15R, and OnePlus 13s**. Detection, screen-off behaviour, and background reliability can vary with the model and ColorOS / OxygenOS version. Teach the key during setup and test each gesture on your phone.

**Phones with the hardware:** examples found in product pages and reviews include:

- **OPPO:** Find X9, Find X9 Pro, Find X9 Ultra, Find X9s, Find X9s Pro; Find X10 and Find X10 Pro Max. Earlier Find X8s, Find X8s+, and Find X8 Ultra models also have a customisable shortcut button.
- **OnePlus:** OnePlus 15, OnePlus 15R, OnePlus 13s, OnePlus 13T, and OnePlus Nord 5.

This is not an exhaustive list or a claim that every listed model has been tested with SnapKey Map. Having the button alone does not guarantee detection on every firmware. Phones with only the older **Alert Slider**, or without a Snap / Plus Key, are not covered by this support claim. The separate camera **Quick Button** is not the Snap Key.

<details>
<summary>Sources for the phone hardware list (checked 11 November 2026)</summary>

- OPPO product pages: [Find X9](https://www.oppo.com/en/smartphones/series-find-x/find-x9/), [Find X9 Pro](https://www.oppo.com/en/smartphones/series-find-x/find-x9-pro/), [Find X9 Ultra](https://www.oppo.com/en/smartphones/series-find-x/find-x9-ultra/), and [Find X9s](https://www.oppo.com/en/smartphones/series-find-x/find-x9s/) describe the Snap Key. [ZOL's Find X9s Pro review](https://mobile.zol.com.cn/1169/11693710.html) describes its customisable physical shortcut key.
- Find X10 reviews: [Digital Trends — Find X10](https://www.digitaltrends.com/phones/the-oppo-find-x10-is-ridiculously-stacked-and-i-havent-even-got-to-the-cameras-yet/) and [The Hindu — Find X10 Pro Max](https://www.thehindu.com/sci-tech/technology/gadgets/oppo-find-x10-pro-max-review-one-of-this-seasons-best-android-flagships/article71656275.ece) describe the Snap Key on the left side.
- OPPO's Chinese product pages: [Find X8s](https://www.oppo.com/cn/smartphones/series-find-x/find-x8s/), [Find X8s+](https://www.oppo.com/cn/smartphones/series-find-x/find-x8s-plus/), and [Find X8 Ultra](https://www.oppo.com/cn/smartphones/series-find-x/find-x8-ultra/) describe a customisable physical shortcut key.
- OnePlus product pages: [OnePlus 15](https://www.oneplus.com/us/15), [OnePlus 15R](https://www.oneplus.com/global/15r), [OnePlus 13s](https://www.oneplus.in/13s), and [OnePlus Nord 5](https://www.oneplus.com/global/nord-5) describe the Plus Key. [The Verge's coverage of the 13s and 13T](https://www.theverge.com/news/674506/oneplus-13s-ai-plus-mind-key-button-india-availability) confirms the button on both models.

These sources establish the presence of the button, not app compatibility. Availability and naming vary by market.

</details>

# Requirements

- An OPPO phone with a Snap Key or a OnePlus phone with a Plus Key. See [supported phones](#supported-phones) for tested and user-reported models.
- Android 10 or later.
- One of these, for the one-time log permission:
  - [Shizuku](https://shizuku.rikka.app/guide/setup/), running through wireless debugging. No computer needed.
  - A USB cable and a computer with Google's [SDK Platform-Tools](https://developer.android.com/tools/releases/platform-tools).

# Get started

1. Install [SnapKey Map from F-Droid](https://f-droid.org/en/packages/com.heykay.snapkeymap/) for update notifications, [add it to Obtainium](https://apps.obtainium.imranr.dev/redirect?r=obtainium://app/%7B%22id%22%3A%22com.heykay.snapkeymap%22%2C%22url%22%3A%22https%3A%2F%2Fgithub.com%2Fheykay-47%2FSnapKeyMap%22%2C%22author%22%3A%22heykay-47%22%2C%22name%22%3A%22SnapKey%20Map%22%7D) to get updates from GitHub Releases, or download `SnapKeyMap-*.apk` from [GitHub Releases](https://github.com/heykay-47/SnapKeyMap/releases/latest) and install it manually.
2. Set your phone's built-in Snap Key / Plus Key action to **None** or **No action** in Settings. Open SnapKey Map and follow the setup wizard. It gives the app log access through Shizuku or ADB, turns on the accessibility service, and teaches it your key.
3. Assign actions to the gestures and test each one. **Last:** in the Ready card shows what the app detected.

To keep your mappings and log permission, update without uninstalling. You can switch between F-Droid and GitHub Releases because both use the same signing key.

The [setup guide](docs/setup.md) explains each step, including the ADB command.

# Documentation

- [Setup guide](docs/setup.md). Installing and updating, the setup wizard, log access with Shizuku or ADB, and the accessibility permission.
- [Troubleshooting](docs/troubleshooting.md). Refused grants, the key stopping after a restart, and missed double presses.
- [Privacy and limits](docs/privacy.md). What the app reads, what it keeps, and what it cannot do.
- [Roadmap](ROADMAP.md). What comes next and what each release delivered.
- [Help and FAQ](https://heykay-47.github.io/SnapKeyMap/help.html) on the website.

# Roadmap

The [roadmap](ROADMAP.md) records the F-Droid launch and what each release delivered.

Have an idea? [Request a feature](https://github.com/heykay-47/SnapKeyMap/issues/new?template=feature_request.yml).

# Contributing

<a href="https://github.com/heykay-47/SnapKeyMap/graphs/contributors">
  <img alt="Contributors" src="https://contrib.rocks/image?repo=heykay-47/SnapKeyMap" />
</a>

Bug reports, fixes, and device notes from OPPO and OnePlus phones on different ColorOS / OxygenOS versions are welcome. Read [CONTRIBUTING.md](CONTRIBUTING.md) for the code layout, Find X9 device notes, and how to build, sign, and release the app.

# License

SnapKey Map is free software under the [GNU General Public License v3.0 or later](LICENSE).

The third-party GSAP files in [`docs/vendor/gsap`](docs/vendor/gsap/README.md) retain their own license. They are used only by the website and are not part of the Android app.

# Support

For questions and setup help, join the [SnapKey Map Telegram group](https://t.me/snapkeymap). Report bugs on GitHub so they can be tracked.

SnapKey Map is free and has no ads. If it saves you a few taps, you can support its development.

<p align="center">
  <a href="https://github.com/sponsors/heykay-47"><img alt="Sponsor on GitHub" src="https://img.shields.io/badge/Sponsor-EA4AAA?style=for-the-badge&logo=githubsponsors&logoColor=%23fff&labelColor=%23EA4AAA&color=%23EA4AAA"></a>
  <a href="https://buymeatea.in/heykay47"><img alt="Buy Me a Tea" src="https://img.shields.io/badge/Buy%20Me%20a%20Tea-C8811E?style=for-the-badge&logo=buymeacoffee&logoColor=%23fff&labelColor=%23C8811E&color=%23C8811E"></a>
  <a href="https://t.me/snapkeymap"><img alt="Telegram group" src="https://img.shields.io/badge/Telegram-26A5E4?style=for-the-badge&logo=telegram&logoColor=%23fff&labelColor=%2326A5E4&color=%2326A5E4"></a>
</p>

# Thanks

- [SelenStudio/plus-key-remapper](https://github.com/SelenStudio/plus-key-remapper). Its OnePlus 15 Plus Key approach informed the system-log detection.
- [Shizuku](https://github.com/RikkaApps/Shizuku). Log access without a computer.
- [GSAP](https://gsap.com/). Animations on the website.

SnapKey Map is made by Krithik ([@heykay-47](https://github.com/heykay-47)). Open **Settings › About SnapKey Map** for the About page.

# Stars <3

<a href="https://star-history.com/#heykay-47/SnapKeyMap&Date">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="https://api.star-history.com/svg?repos=heykay-47/SnapKeyMap&type=Date&theme=dark" />
    <source media="(prefers-color-scheme: light)" srcset="https://api.star-history.com/svg?repos=heykay-47/SnapKeyMap&type=Date" />
    <img alt="Star history chart" src="https://api.star-history.com/svg?repos=heykay-47/SnapKeyMap&type=Date" />
  </picture>
</a>
