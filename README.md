<p align="center">
  <img src="fastlane/metadata/android/en-US/images/featureGraphic.png" alt="SaneLink: make your links sane. Offline. No trackers." width="640">
</p>

<p align="center">
  <a href="https://github.com/GamerJagdish/sanelink/releases/latest"><img src="https://raw.githubusercontent.com/Kunzisoft/Github-badge/main/get-it-on-github.png" alt="Get it on GitHub" height="80"></a>
  <a href="https://apps.obtainium.imranr.dev/redirect?r=obtainium://add/https://github.com/GamerJagdish/sanelink"><img src="https://raw.githubusercontent.com/ImranR98/Obtainium/main/assets/graphics/badge_obtainium.png" alt="Get it on Obtainium" height="80"></a>
</p>

<p align="center">
  <a href="https://github.com/GamerJagdish/sanelink/releases/latest"><img src="https://img.shields.io/github/v/release/GamerJagdish/sanelink?label=latest&color=3DDC84" alt="Latest release"></a>
  <a href="https://github.com/GamerJagdish/sanelink/releases"><img src="https://img.shields.io/github/downloads/GamerJagdish/sanelink/total?color=3DDC84" alt="Total downloads"></a>
  <img src="https://img.shields.io/badge/Android-8.0%2B-3DDC84?logo=android&logoColor=white" alt="Android 8.0 and up">
  <img src="https://img.shields.io/badge/internet_permission-none-3DDC84" alt="No internet permission">
  <a href="LICENSE"><img src="https://img.shields.io/github/license/GamerJagdish/sanelink?color=3DDC84" alt="MIT license"></a>
</p>

<p align="center">
  <a href="fastlane/metadata/android/en-US/images/phoneScreenshots/1.png"><img src="fastlane/metadata/android/en-US/images/phoneScreenshots/1.png" alt="Onboarding: make your links sane" width="200"></a>
  <a href="fastlane/metadata/android/en-US/images/phoneScreenshots/2.png"><img src="fastlane/metadata/android/en-US/images/phoneScreenshots/2.png" alt="Dashboard with cleaning stats" width="200"></a>
  <a href="fastlane/metadata/android/en-US/images/phoneScreenshots/3.png"><img src="fastlane/metadata/android/en-US/images/phoneScreenshots/3.png" alt="Recent links showing the trackers removed from a link" width="200"></a>
  <a href="fastlane/metadata/android/en-US/images/phoneScreenshots/4.png"><img src="fastlane/metadata/android/en-US/images/phoneScreenshots/4.png" alt="Built-in rules for the sites you use" width="200"></a>
</p>

# SaneLink

Clean links before you share them. SaneLink strips tracking parameters, unwraps redirect links and can open sites on privacy-friendly frontends, all on your device.

- **No internet permission.** SaneLink can't go online, so nothing you copy ever leaves your phone. No analytics, no telemetry.
- **Kotlin + Jetpack Compose**, Material 3 Expressive. Android 8.0+.

## Download

Get the latest APK from [Releases](https://github.com/GamerJagdish/sanelink/releases/latest). Every release has two:

| | **SaneLink** | **SaneLink Lite** |
|---|---|---|
| File | `SaneLink-<version>.apk` | `SaneLink-Lite-<version>.apk` |
| Cleans copied links with | An accessibility service, plus Shizuku or ADB to catch every copy | Shizuku, or device logs when Shizuku is off |
| Background setup | Turn on one switch in Accessibility settings | Shizuku, or one ADB command from a computer |
| Banking apps and Play Protect | Some refuse an app with an accessibility service | Nothing for them to object to |

**Which one should I get?**

- **SaneLink**, if you want the easiest setup. Turn on its accessibility service and links copied with Copy buttons are cleaned right away. Add Shizuku later to catch every copy.
- **SaneLink Lite**, if Play Protect blocks SaneLink, or a banking or payment app won't open while an accessibility service is installed. Lite has none at all, but cleaning in the background needs [Shizuku](https://shizuku.rikka.app/) or one ADB command.
- **Not sure?** Start with SaneLink. Both are the same app, so either installs over the other and keeps your rules, so you can switch any time.

Sharing a link to SaneLink, *Clean Link* in the text selection menu and the Quick Settings tile work the same in both, with no setup.

**Updates.** Add this repository to [Obtainium](https://github.com/ImranR98/Obtainium) to get new versions automatically. When it asks which APK to use, pick the one you installed, or set *Filter APKs by regular expression* to `SaneLink-\d` (SaneLink) or `SaneLink-Lite` (Lite).

**Verify a download.** Release APKs are built and signed by GitHub Actions, with a build provenance attestation. To check that an APK came from this repository's workflow, run this with the file you downloaded:

```
gh attestation verify SaneLink-1.4.0.apk --repo GamerJagdish/sanelink
```

## Features

- **Auto-clean on copy.** Copy a link anywhere and the clean version is on your clipboard before you paste.
- **Share & text selection.** Share a link to SaneLink, or select text and tap *Clean Link*.
- **Quick Settings tile.** One tap cleans whatever is on the clipboard.
- **200+ built-in rules** from [ClearURLs](https://github.com/ClearURLs/Rules), plus SaneLink's own patches.
- **Your own rules, no regex needed.** Type a website, the parameters to remove and, optionally, a site to open instead (e.g. `reddit.com` → `redlib.catsarch.com`). Regex is still there under *Advanced*.
- **Patch built-in rules** to keep or strip extra parameters, or switch a site's frontend, with a live preview.
- **Recent links.** Your last cleaned links, kept only on your phone, to copy the clean or original link again. Set how many to keep, or turn it off.
- **Backup.** Export your custom rules, patches and preferences to a file, and import them on another phone.

## Background auto-clean setup

Android 10+ only lets the app on screen read the clipboard, so SaneLink needs a little help to clean in the background. Open **Settings → Auto-Sanitize** in the app; it walks you through it and shows the live status.

**SaneLink**

| Setup | What gets cleaned |
|---|---|
| Accessibility service only | Links copied with Copy buttons, such as the share sheet's |
| + [Shizuku](https://shizuku.rikka.app/) *(recommended)* | Every copy, in every app |
| + one-time ADB command | Every copy, in every app |

```
adb shell pm grant com.gamerjagdish.sanelink android.permission.READ_LOGS
```

On Android 13+ the ADB route asks once per boot to allow log access. Shizuku doesn't. On Android 8–9 the accessibility service alone catches every copy.

**SaneLink Lite**

| Setup | What gets cleaned |
|---|---|
| [Shizuku](https://shizuku.rikka.app/) | Every copy, in every app. Shizuku's helper cleans it directly. |
| Device logs | Every copy, in every app, while a quiet notification keeps SaneLink running |

Both together work best: once Shizuku stops (after a reboot, or when you turn off USB debugging for a banking app), device logs take over. Tap **Grant with Shizuku** on the Auto-Sanitize page, or run once from a computer:

```
adb shell "pm grant com.gamerjagdish.sanelink android.permission.READ_LOGS; appops set com.gamerjagdish.sanelink SYSTEM_ALERT_WINDOW allow"
```

"Display over other apps" is what lets SaneLink open its invisible reader from the background without an accessibility service; it never draws over other apps. On Android 13+, Android asks you to allow device logs again after each restart, so SaneLink posts a notification to open it. On Android 8–9 Lite needs neither.

## Rules

Rules apply in this order, highest first:

1. **Your custom rules** (*Keep built-in cleaning* lets them stack with the rules below)
2. **Your patches** to built-in rules
3. **SaneLink patches** in [`rules/patches.json`](rules/patches.json)
4. **ClearURLs** in [`rules/rules.json`](rules/rules.json)

Know a tracker we miss? Add it to `rules/patches.json` and open a PR, no Android code needed. See [CONTRIBUTING.md](CONTRIBUTING.md).

## Build

Needs JDK 17+ and the Android SDK.

```bash
./gradlew testFullDebugUnitTest testLiteDebugUnitTest assembleDebug
```

The APKs land in `app/build/outputs/apk/full/debug/` and `app/build/outputs/apk/lite/debug/`. Tagged releases are built and signed by [GitHub Actions](.github/workflows/build-release.yml); see CONTRIBUTING.md for the signing secrets.

## Support

If SaneLink is useful to you, you can support its development at [gamerjagdish.com/donate](https://gamerjagdish.com/donate).

## Credits & license

SaneLink is MIT licensed. See [LICENSE](LICENSE).

It bundles work from others, under their own licenses:

- **Built-in rules** (`rules/rules.json`) come from [ClearURLs](https://github.com/ClearURLs/Rules) by Kevin Roebert and contributors, under the [LGPL-3.0](https://github.com/ClearURLs/Rules/blob/master/LICENSE). Thank you.
- **Google Sans Flex** and **Google Sans Code** fonts, under the SIL Open Font License 1.1. See [licenses/](licenses/).
