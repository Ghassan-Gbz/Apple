# Architecture

Single-module Android app, MVVM with unidirectional state (`StateFlow` → Compose), manual dependency injection.

```
com.gbz.os
├─ GbzApp / AppContainer         process-wide graph (lazy), app scope, one-shot message bus
├─ core
│  ├─ designsystem               tokens, 9 palettes, theme, motion/haptics locals, components, wallpaper layer
│  ├─ navigation                 Routes
│  ├─ database                   Room: entities, DAOs, GbzDatabase (explicit migrations list, no destructive fallback)
│  ├─ datastore                  SettingsRepository (Preferences DataStore) + typed GbzSettings, backup (de)serialisation
│  └─ platform                   AppRepository (LauncherApps + icon LRU), SystemActions, DeviceInfoProvider,
│                                NotificationHelper, structured ActionResult, permission interpretation
├─ launcher                      LauncherActivity (HOME/LAUNCHER), GbzRoot (nav + transitions), onboarding,
│  ├─ home / drawer / search / shortcuts   screens, ViewModels, ShortcutRepository, pure LocalSearch
├─ assistant
│  ├─ commands                   CommandParser (classifier) → PermissionEvaluator → CommandExecutor → CommandResult; AppMatcher; CommandCatalog
│  └─ speech                     SpeechController (recognition) / SpeechOutput (TTS)
├─ controlcenter, dashboard, privacy, backup, developer, personalization, widgets
└─ productivity                  notes, reminders (WorkManager), focus
```

## Key decisions
* **Separation in GBZ AI** – speech → text → `CommandParser` (pure Kotlin, unit-tested) → `PermissionEvaluator` → `CommandExecutor` → structured `CommandResult` → conversation UI. Nothing returns "success" unless the platform call succeeded.
* **Package visibility** – `LauncherApps.getActivityList` + `LauncherApps.Callback` for live updates; `<queries>` limited to HOME, DIAL, SMS, browser, camera and speech service intents.
* **Persistence** – Room for structured data (favorites/dock, hidden, folders, notes, reminders, assistant history, search history, focus sessions, launch counts, backup log); DataStore for preferences (theme, gestures, wallpaper, layout…). Home pages/theme/gesture settings live in DataStore instead of separate entities to avoid duplicated state.
* **Scheduling** – WorkManager one-time work with initial delay for reminders and focus completion: battery-friendly, survives reboot, no exact-alarm permission.
* **Performance** – icons decoded once into a byte-bounded `LruCache`; lazy grids/lists; minute-aligned clock; battery receiver only registered while UI observes it; debounce on package events.
* **Failure isolation** – repositories wrap platform calls and return results; ViewModels catch exceptions and publish messages; flows `catch` to safe defaults; corrupt DataStore falls back to defaults and values are clamped.
* **Extensibility** – new assistant commands = add a `GbzCommand`, a parser rule, an executor branch and a catalog entry; future modules (widget host, notification listener) plug in as separate packages (`widgets.host`, `notifications`) without touching the launcher core.

## Deliberate scope limits
Not implemented in v1.0: AppWidgetHost, NotificationListenerService, floating overlay, drag-and-drop, calendar widget, weather, cloud/LLM providers. The `package` layout leaves room for them; nothing in the UI pretends they exist.
