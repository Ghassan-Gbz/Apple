# Testing report

Honest record of what was executed in the build environment (a headless Linux sandbox with 2 GB RAM, JDK 17, Gradle 8.9, Android SDK 35, **no emulator and no physical device**) and what was not. Nothing below is claimed unless it was run.

## Executed and passed

| Check | Command | Result |
|---|---|---|
| Kotlin compilation of all sources | `./gradlew compileDebugKotlin` | ✅ success |
| JVM unit tests | `./gradlew testDebugUnitTest` | ✅ **44 tests, 0 failures, 0 skipped** |
| Debug APK | `./gradlew assembleDebug` | ✅ `app/build/outputs/apk/debug/app-debug.apk` (≈18.7 MB) |
| APK manifest inspection | `aapt2 dump badging / xmltree` | ✅ package `com.gbz.os`, versionName `1.0.0-debug`, targetSdk 35, `MAIN+HOME+DEFAULT` and `MAIN+LAUNCHER` filters present, narrow `<queries>`, no `INTERNET`, no `QUERY_ALL_PACKAGES` |
| Instrumented test sources compile | `./gradlew compileDebugAndroidTestKotlin` | ✅ compiles (**not run**, see below) |

### Unit-test suites (all executed)
* `CommandParserTest` (14) – app opening, settings targets, device info, word-order variants, misspellings, time/date, flashlight ambiguity, reminders, notes, GBZ customisation, focus, app search, unknown input, app-name matching/aliases/ambiguity, Levenshtein.
* `ReminderTimeTest` (8) – relative times, tomorrow/tonight defaults, am/pm/24 h, roll-over to next day, missing time, empty title.
* `LocalSearchTest` (6) – prefix/word/keyword matching, multi-token AND, typo tolerance, grouping and limits.
* `BackupCodecTest` (8) – round trip, optional notes, garbage/wrong-format/future-schema/invalid-entry/truncated files, AES-GCM round trip, wrong password, tampering.
* `CoreLogicTest` (8) – nine themes, custom accent, settings round trip (theme persistence logic), default/clamp protection for corrupt values, gesture configuration, permission interpretation, byte formatting, storage maths.

## Attempted but NOT completed
* **Release build** – `assembleRelease` was attempted twice on the 2 GB sandbox (R8-minified, then un-minified). Both times the Gradle daemon was killed by the operating system (out of memory) during R8 / dex merging. Release minification is therefore **disabled** (`isMinifyEnabled = false`) and the release build is **unverified**. The debug build is the verified artifact. GitHub's runners (7 GB) are expected to build it, but this has not been observed.

## Not executed (requires hardware or GitHub)
* Instrumented tests (`DatabaseInstrumentedTest`, `DesignSystemUiTest`) – need an emulator/device.
* UI tests for first launch / onboarding / home / drawer / search / settings / backup flow, package discovery, app launching, permission flows, reminder delivery – **not written as automated tests and not run**; use the manual checklist below.
* Android Lint, accessibility scanner, TalkBack and RTL (Urdu) manual passes.
* Performance profiling, low-RAM behaviour, battery impact.
* `.github/workflows/build.yml` on github.com – the YAML parses and every path/task it uses exists in this project, but the workflow has never been run on GitHub.
* Signed release (needs your keystore secrets).

## Release-gate status

| Gate | Status |
|---|---|
| Home activity registered correctly | ✅ verified in built APK |
| Android offers GBZ OS as a home option / can be selected | ⏳ needs a device (uses the standard HOME filter and `RoleManager` request) |
| Installed apps discovered, icons, launching, uninstall confirmation | ⏳ implemented with `LauncherApps`; needs a device |
| Search / themes / settings persistence logic | ✅ unit-tested logic; ⏳ UI on device |
| Offline commands | ✅ parser unit-tested; ⏳ execution on device |
| Device info real data | ⏳ reads real Android APIs; needs a device |
| Debug APK generated | ✅ |
| Gradle compiles / tests execute | ✅ |
| APK artifact upload | ⏳ GitHub only |

## Manual acceptance checklist (about 10 minutes on a phone)
1. Install the APK; open GBZ OS; finish onboarding; choose it as the default home app; press Home.
2. Home shows clock, favorites area, dock; swipe left/right changes pages; swipe up opens All apps; swipe down opens Search.
3. All apps lists your real apps with icons; tap opens one; long-press → Add to favorites → appears on Home.
4. Hide an app → disappears → *Hidden* chip → show again. Install/uninstall an app and watch the list refresh.
5. Personalization → switch themes, custom accent, wallpaper photo, animations *Off*; restart the phone → settings persist.
6. GBZ AI: “show battery”, “open settings”, “turn on flashlight”, “remind me to test in 2 minutes”, “change theme to emerald”, gibberish (must say unsupported).
7. Control center: flashlight, volume, grant + use brightness, tiles open the right system pages.
8. Notes/Reminders/Focus; deny notification permission and confirm the warning appears.
9. Backup → export → change a theme → restore → confirm preview and overwrite dialog.
10. Diagnostics screen shows “GBZ OS is the default home app”.
