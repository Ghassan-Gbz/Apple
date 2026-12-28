# GBZ AI – supported commands

GBZ AI is an **offline rule-based command assistant** (not a language model). It accepts different word orders, simple conversational phrasing and small spelling mistakes. Ambiguous commands trigger a question instead of a guess; deleting data asks for confirmation. Say **help** in the app for a short list.


## Applications

| Say / type | What happens |
|---|---|
| `Open YouTube` | Opens an installed app by name or alias (YT, WhatsApp, camera, phone…) |
| `Search apps maps` | Lists installed apps that match |
| `Show installed applications` | Opens the app drawer |
| `Show favorites` | Lists your favorite apps |
| `Open last app` | Reopens the last app launched through GBZ OS |

## Device

| Say / type | What happens |
|---|---|
| `Show battery` | Battery level, charging state, temperature, health |
| `Show storage` | Internal storage used / free |
| `Show memory` | System-wide memory reported by Android |
| `Android version` | Android release and SDK level |
| `Show device details` | Brand, model, build and screen |
| `Screen size` | Display resolution and density |
| `Tell me the time` | Current time |
| `Show today's date` | Current date |
| `Turn on flashlight` | Switches the camera torch if the hardware allows |

## System settings

| Say / type | What happens |
|---|---|
| `Open Wi-Fi settings` | Opens the Android Wi-Fi page (apps cannot toggle Wi-Fi) |
| `Open Bluetooth settings` | Opens the Android Bluetooth page |
| `Open display settings` | Brightness and display |
| `Open sound settings` | Volume and sound |
| `Open battery settings` | Battery saver |
| `Open privacy settings` | Android privacy and permissions |
| `Open settings` | Android settings |

## Productivity

| Say / type | What happens |
|---|---|
| `Remind me to call Ali in 30 minutes` | Creates a local reminder (also: tomorrow, at 5 pm) |
| `Show my reminders` | Lists upcoming reminders |
| `Delete reminder call Ali` | Deletes a reminder after confirmation |
| `Save note buy milk` | Saves a local note |
| `Search notes milk` | Searches your notes |
| `Start focus 25 minutes` | Starts the GBZ focus timer |
| `Show recent activity` | Your latest GBZ AI commands |

## GBZ

| Say / type | What happens |
|---|---|
| `Change theme to emerald` | Applies a built-in theme |
| `Open theme studio` | Personalization → Appearance |
| `Change clock style` | Personalization → Clock |
| `Open gesture settings` | Personalization → Gestures |
| `Open wallpaper settings` | Personalization → Wallpaper |
| `Open GBZ settings` | Personalization |

## Result states

Every command returns exactly one of: **Success**, **Permission required**, **Unsupported**, **Application not found**, **Ambiguous** (asks which one), **Device restriction**, **Execution failed**, or **Needs confirmation**.

## Honest limits

* "Turn on Wi-Fi/Bluetooth/airplane mode" opens the matching Android settings page – Android does not let apps toggle them.
* The flashlight command fails with an explanation if the device has no torch or the camera is busy.
* Questions outside this list are answered with *Unsupported*, never with invented answers.
