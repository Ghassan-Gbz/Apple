# Release notes

## 1.0.0 (channel: stable-preview)

First release of GBZ OS by Ghassan Bin Zia.

### Included
Launcher registration & onboarding · home pages, dock, folders · advanced app drawer with live package updates · 9 themes + custom accent · wallpaper studio · animation/haptics controls · configurable gestures · offline GBZ AI (text + voice) · control center · device dashboard · notes · reminders · focus timer · unified local search · privacy center · JSON backup/restore with optional encryption · about + diagnostics · English strings with an Urdu localisation scaffold and RTL support · unit tests · GitHub Actions debug (and optional signed release) builds.

### Postponed, with reasons
| Feature | Reason | Plan |
|---|---|---|
| Third-party widgets (AppWidgetHost) | Needs on-device binding/configuration/resizing validation across OEMs that was not possible in the build environment; shipping an unverified host would risk fake/broken widgets | v1.1 as separate `widgets.host` module |
| Notification listener & summaries | Requires explicit special access and privacy filters; kept out so nothing can read notifications | v1.2 (opt-in, disabled by default) |
| Floating assistant bubble | Requires `SYSTEM_ALERT_WINDOW`; the product rule is to add it only with full safeguards | v1.2 |
| Drag-and-drop icon moving | Needs device testing of gesture conflicts with the pager; replaced by *Move earlier/later* and menus | v1.1 |
| Calendar widget, weather card | Calendar needs a permission; weather needs internet (the app has none) | Later, optional modules |
| Optional AI provider / on-device model | No model is bundled; no cloud AI is claimed | P3 |
| Complete Urdu translation | Scaffold + core strings only (needs native review) | Ongoing |
| Work-profile apps, widget calendar summary | Out of scope for v1.0 | – |

### Known limitations
* Many UI strings are English-only; only the core set is in `strings.xml`.
* Debug APKs from CI are signed with an ephemeral debug key (see INSTALLATION_GUIDE.md).
* WorkManager reminders are *inexact* (may be delayed by Doze) because exact-alarm permission is intentionally not requested.
* Verified on a headless build machine only – see TESTING_REPORT.md for what was not run on a device.
