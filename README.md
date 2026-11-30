# SaneLink

Clean links before you share them. SaneLink strips tracking parameters, unwraps redirect links and can open sites on privacy-friendly frontends, all on your device.

- **No internet permission.** Everything runs offline. No analytics, no telemetry.
- **Kotlin + Jetpack Compose**, Material 3 Expressive. Android 8.0+.

## Features

- **Auto-clean on copy.** Copy a link anywhere and the clean version is on your clipboard before you paste.
- **Share & text selection.** Share a link to SaneLink, or select text and tap *Clean Link*.
- **Quick Settings tile.** One tap cleans whatever is on the clipboard.
- **200+ built-in rules** from [ClearURLs](https://github.com/ClearURLs/Rules), plus SaneLink's own patches.
- **Your own rules, no regex needed.** Type a website, the parameters to remove and, optionally, a site to open instead (e.g. `reddit.com` → `redlib.catsarch.com`). Regex is still there under *Advanced*.
- **Patch built-in rules** to keep or strip extra parameters, or switch a site's frontend, with a live preview.

## Two builds: SaneLink and SaneLink Lite

Every release has two APKs, built from the same code. They are the same app, so either installs over the other and keeps your rules.

- **SaneLink** catches copies with an accessibility service.
- **SaneLink Lite** has no accessibility service at all. Play Protect blocks sideloaded apps that declare one in some countries, and many banking apps refuse to open while one is installed. Lite catches copies with Shizuku, or with device logs when Shizuku is off.

## Background auto-clean setup

Android 10+ only lets the app on screen read the clipboard, so SaneLink needs a little help. Open **Settings → Auto-Sanitize** in the app; it shows the live status.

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
