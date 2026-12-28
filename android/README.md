# GBZ OS — *Your phone. Reimagined.*

**Developed by Ghassan Bin Zia** · Application ID `com.gbz.os` · Native Android (Kotlin + Jetpack Compose)

GBZ OS is an **Android launcher and intelligent device companion**. It runs *on top of* Android: it is **not** a custom firmware, kernel or independent operating system, and it needs **no root access**. It is offline-first and privacy-first – the app declares **no internet permission**.

> Read [TESTING_REPORT.md](TESTING_REPORT.md) for exactly what was and was not verified, and [RELEASE_NOTES.md](RELEASE_NOTES.md) for what is postponed.

## What is implemented in v1.0.0

| Area | What you get |
|---|---|
| Launcher | HOME + DEFAULT + LAUNCHER registration, onboarding that opens Android's real "default home app" chooser (never claims to switch silently), Back/Home handling |
| Home | Swipeable pages (1–3), live clock/date/battery, greeting, search bar, favorites, suggested (recent) apps, folders page, widgets page, custom dock, page indicator, long-press home editor |
| App drawer | Real installed apps via `LauncherApps` (no `QUERY_ALL_PACKAGES`), grid/list, A–Z sections, search by name/package, favorites, recent, folders, hidden apps, long-press menu (favorite, dock, move, folder, hide, app info, **uninstall via Android's confirmation**), live refresh on install/remove/update, icon LRU cache |
| Design system | Tokens (colour, type, spacing, radius, elevation, motion), 9 themes + custom accent hue, glass panels, press feedback, focus rings, animated theme changes |
| Personalization | Appearance, home, icons, widgets, wallpaper (gradients, Photo Picker image with zoom/position/dim/blur, animated aurora), animations (off/reduced/full, haptics), clock, gestures, search, assistant, reset to defaults |
| Gestures | Swipe up/down, double-tap, long-press – each configurable; horizontal swipe switches pages. Only inside GBZ OS |
| GBZ AI | Offline rule-based command engine (see [COMMANDS.md](COMMANDS.md)), typo tolerance, aliases, structured results (success / permission / unsupported / not found / ambiguous / restricted / failed), confirmations, local history, voice input via `SpeechRecognizer` (on-device when available) and optional TTS |
| Control center | Real brightness (needs *Modify system settings*), media volume, flashlight, live Wi-Fi/Bluetooth/airplane/DND/rotation state; tiles open the correct Android panel where Android forbids direct toggling; reorder/hide/compact layout |
| Dashboard | Device, battery (level, status, source, temperature, reported health), storage, system memory, connectivity |
| Productivity | Notes (create/edit/pin/search/delete), reminders (WorkManager, notification permission handling), focus timer with history |
| Search | Instant local search over apps, GBZ settings, commands, notes, reminders; history + clear |
| Privacy center | Live permission status with plain-language explanations and shortcuts to Android settings |
| Backup | Versioned JSON via Storage Access Framework, validation, preview, confirmation, duplicate-safe merge, optional AES-256-GCM password encryption |
| About / Diagnostics | Version, build, licenses, credits, live diagnostics |

**Postponed (documented honestly, not faked):** third-party AppWidgetHost widgets, notification listener, floating assistant bubble, calendar widget, weather card (needs network), optional downloadable AI models, drag-and-drop (reordering uses Move earlier/later). See RELEASE_NOTES.md.

## Quick start (no computer needed)

1. Create a GitHub repository and upload **the contents of this folder** (see [GITHUB_APK_GUIDE.md](GITHUB_APK_GUIDE.md)).
2. Open the **Actions** tab → **Build GBZ OS APK** → **Run workflow**.
3. When it turns green, open the run and download the **app-debug-apk** artifact.
4. Install `app-debug.apk` ([INSTALLATION_GUIDE.md](INSTALLATION_GUIDE.md)) and open GBZ OS. The onboarding asks you to choose it as your home app.

## Build on a computer

```bash
./gradlew testDebugUnitTest assembleDebug     # APK: app/build/outputs/apk/debug/app-debug.apk
```
Requires JDK 17 and the Android SDK (platform 35). Details: [BUILD_INSTRUCTIONS.md](BUILD_INSTRUCTIONS.md).

## Troubleshooting

* **"App not installed"** – uninstall any older copy signed with a different key, then install again. Allow *Install unknown apps* for your browser/file manager.
* **GBZ OS isn't offered as a home app** – Settings → Apps → Default apps → Home app. If still missing, reinstall; check `Diagnostics → Default launcher`.
* **Apps missing from the drawer** – hidden apps are under *All apps → Hidden*. Work-profile apps are not shown in v1.0.
* **No reminder alerts** – allow notifications (Privacy center). Reminders use WorkManager, so delivery can be delayed a few minutes by battery optimization; GBZ OS deliberately does not request exact-alarm permission.
* **Voice doesn't work** – the device may lack a speech service; type commands instead.
* **Release build fails in Actions** – one of the four signing secrets is missing; the log names it.

Docs: [BUILD_INSTRUCTIONS](BUILD_INSTRUCTIONS.md) · [INSTALLATION_GUIDE](INSTALLATION_GUIDE.md) · [GITHUB_APK_GUIDE](GITHUB_APK_GUIDE.md) · [PERMISSIONS_AND_PRIVACY](PERMISSIONS_AND_PRIVACY.md) · [ARCHITECTURE](ARCHITECTURE.md) · [COMMANDS](COMMANDS.md) · [TESTING_REPORT](TESTING_REPORT.md) · [RELEASE_NOTES](RELEASE_NOTES.md) · [LICENSES](LICENSES.md)
