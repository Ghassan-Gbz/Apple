# Permissions & privacy

GBZ OS is offline-first. **There is no `INTERNET` permission**, no analytics, no ads, no account, no remote server.

| Permission | Why | When requested | If denied |
|---|---|---|---|
| `RECORD_AUDIO` | Voice commands in GBZ AI | Only when you tap the mic | Typed commands keep working |
| `POST_NOTIFICATIONS` (Android 13+) | Reminder and focus alerts | Onboarding (optional) / Reminders / Privacy center | Items are still saved; the app tells you alerts can't show |
| `WRITE_SETTINGS` (special) | Brightness slider | Only if you press *Grant* in Control center | Slider hidden behind an explanation; other tiles unaffected |
| `ACCESS_NETWORK_STATE`, `ACCESS_WIFI_STATE` | Read-only connectivity status for the dashboard/control center | Install-time (normal) | – |
| `REQUEST_DELETE_PACKAGES` | Lets GBZ OS open **Android's own** uninstall confirmation | Install-time (normal) | – |

**Not requested:** `QUERY_ALL_PACKAGES` (apps are listed through `LauncherApps` plus a few narrow `<queries>`), `SYSTEM_ALERT_WINDOW`, notification-listener access, usage access, camera, location, contacts, storage, device admin, accessibility.

Other facts
* Cloud backup (`allowBackup`) is **disabled**. Backups are made only by you, to a file you pick through Android's file picker, optionally AES-256-GCM encrypted with a password (PBKDF2-HMAC-SHA256, 120 000 iterations). The password is never stored; a lost password cannot be recovered.
* "Recent apps" counts launches made *through GBZ OS* only. It does not read system usage statistics.
* The flashlight uses `CameraManager.setTorchMode`, which needs no camera permission.
* Speech recognition uses Android's `SpeechRecognizer`. When the device offers on-device recognition GBZ OS uses it; otherwise the system speech service is used, **which may send audio to its provider and may need internet** – the assistant screen says which mode applies.
* Logs contain no personal data and no logging of notes, commands or searches is performed.
* What Android does *not* allow and GBZ OS therefore does not do: toggling Wi-Fi/Bluetooth/airplane mode/mobile data directly, blocking other apps, force-stopping apps ("RAM cleaning"), silently setting itself as the default launcher.
