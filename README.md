# ReelBlock

Android app that stops you from doom-scrolling Instagram. Reels and the endless home feed are blocked; messages keep working, and stories are your choice.

| Where | What happens |
| --- | --- |
| Reels tab | You are sent to Messages straight away. |
| Reel a friend sent in a chat (or one opened from the feed) | It plays. Swiping to the next reel closes it, and it closes after 5 minutes. A switch blocks these too. |
| Home feed | Scrolling down sends you to Messages. The stories row still scrolls. Switchable. |
| Opening Instagram | Lands on Messages instead of the home feed. Switchable. |
| Stories | Allowed by default. Switchable. |

A stats screen shows how many attempts were blocked per day in each category, with 7 / 14 / 30 / 90 day views and a comparison with the period before.

## Privacy and security

- **No permissions at all.** No internet, storage, overlay or notification access, so nothing can leave the phone.
- **No dependencies.** Plain Java on the Android framework. The Gradle wrapper download is pinned by SHA-256.
- **Narrow accessibility use.** The service receives events from `com.instagram.android` only. It looks at view IDs, which bottom tab is selected, and the size and scroll distance of the scrolled list. Outside Instagram it checks only the package name of the foreground window, to notice when you leave. It never reads text, messages or media, and logs nothing.
- **Minimal storage.** Only the five switches and daily per-category counts (kept 200 days) are stored, in app-private storage that is excluded from backups and device transfer.

See [SECURITY.md](SECURITY.md) to report a problem.

## Install

Requires Android 8.0 or newer and the main Instagram app (not Instagram Lite).

1. Download the APK from the repo's Releases page, or [build it yourself](#build), and open it to install. Allow installing from your browser or file manager if Android asks.
2. On Android 13 and newer, Android blocks accessibility for sideloaded apps at first: Settings → Apps → ReelBlock → ⋮ → **Allow restricted settings**.
3. Open ReelBlock → **Open accessibility settings** → ReelBlock → turn it on.
4. Back in ReelBlock the status should read **Blocking is on**. Choose what to block with the switches.

To stop blocking, turn ReelBlock off in accessibility settings or uninstall it.

## Troubleshooting

| Problem | Fix |
| --- | --- |
| The accessibility switch is greyed out / "Restricted setting" | Do step 2 of Install. |
| Status says "Blocking is off" after a while | Some phones kill background services. Settings → Apps → ReelBlock → Battery → Unrestricted, then turn the service back on. |
| Reels or the feed are no longer blocked after an Instagram update | Instagram probably renamed a view ID. Open an issue with your Instagram version (see [Contributing](#contributing)). |
| Installing an update fails with "App not installed" | The new APK was signed with a different key. Uninstall the old one first (settings and stats are lost). |

## Build

Needs JDK 17 or newer and the Android SDK (platform 35, build-tools 35). Put the SDK path in `local.properties` (`sdk.dir=/path/to/Android/Sdk`) or set `ANDROID_HOME`.

```sh
./gradlew :app:assembleDebug          # app/build/outputs/apk/debug/app-debug.apk
```

Signed release build, with your own keystore:

```sh
keytool -genkeypair -keystore release.jks -alias reelblock -keyalg RSA -keysize 4096 -validity 20000
REELBLOCK_KEYSTORE=/path/release.jks REELBLOCK_KEYSTORE_PASSWORD=... ./gradlew :app:assembleRelease
```

Never commit the keystore or its password; `.gitignore` already excludes `*.jks`.

## Test

`mockig/` is a fake app that uses Instagram's package name and view IDs, so the blocking can be tested on an emulator without Instagram. With an emulator running (`adb root` works on Google APIs images without Play Store):

```sh
./gradlew :app:assembleRelease :mockig:assembleDebug
adb install -r app/build/outputs/apk/release/app-release.apk   # or the debug APK
adb install -r mockig/build/outputs/apk/debug/mockig-debug.apk
adb shell settings put secure enabled_accessibility_services app.reelblock/.ReelBlockService
testing/emulator_test.sh
```

The script prints `PASS`/`FAIL` per check and exits non-zero on any failure. Because it uses a mock, check real Instagram on a phone too.

## Project layout

```
app/src/main/java/app/reelblock/
  ReelBlockService.java   accessibility service: detection and blocking (Instagram view IDs at the top)
  MainActivity.java       settings screen
  StatsActivity.java      stats screen and chart
  Stats.java              per-day counts
  Prefs.java              setting keys
app/src/main/res/         layouts, strings, light/dark themes
mockig/                   fake Instagram for tests
testing/emulator_test.sh  end-to-end emulator test
```

## Contributing

Issues and pull requests are welcome; see [CONTRIBUTING.md](CONTRIBUTING.md). The most useful contribution is a report when an Instagram update breaks detection.

## License

[MIT](LICENSE)
