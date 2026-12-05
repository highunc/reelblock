# Contributing

## Reporting a problem

Open an issue with:

- your Android version and phone model,
- your Instagram version (Settings → Apps → Instagram → App details),
- which screen is not blocked (Reels tab, reel from a chat, home feed, stories) or what is blocked by mistake.

If you can, include the view IDs of the screen. With USB debugging on:

```sh
adb shell uiautomator dump /sdcard/w.xml && adb pull /sdcard/w.xml
grep -o 'resource-id="com.instagram.android:id/[^"]*"' w.xml | sort -u
```

Only post the `resource-id` list, never the whole dump: it contains text from your screen (names, messages).

## Pull requests

1. Fork the repo and branch off `main`.
2. Keep the project's rules:
   - **No new permissions** in `AndroidManifest.xml`, especially not `INTERNET`.
   - **No new dependencies.** Android framework and plain Java only.
   - **Read nothing personal.** The service may use view IDs, selection, visibility, bounds and scroll positions. Do not call `getText()`, `getContentDescription()`, take screenshots, or log anything about the screen.
   - Store nothing beyond settings and daily counts.
3. If you change Instagram view IDs, update `mockig/` to match and add a check to `testing/emulator_test.sh`.
4. Run the emulator test (see the README) and test on a real phone with Instagram. Say in the PR which Instagram version you tested.
5. Follow the existing style: small focused changes, short comments only where the code is not obvious.

PRs that add network access, analytics, ads or third-party libraries will not be merged.
