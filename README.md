# Hyoo

Hyoo is a Persian-first Android system assistant. You talk (or type) and it performs
real device actions: toggling hardware, opening apps and screens, calling and
messaging contacts, controlling media, setting timers and alarms, managing files and
navigation, and chaining all of that into routines.

It is not a chatbot. Answers are short status confirmations; the work happens through
Android's public APIs inside the permissions you grant. Where Android forbids an
action (for example flipping Wi-Fi or airplane mode directly on Android 10+), Hyoo
opens the exact system panel or settings page instead of pretending it succeeded.

## What it can do

Over **1,100 commands** are generated from modular catalogs under
`domain/registry/` (device, settings, apps, communication, media, productivity,
web/location, system control). Highlights:

- **Device**: Wi-Fi, Bluetooth, flashlight, brightness, rotation, volume, ringer,
  DND, airplane, hotspot, NFC, location, battery saver, dark theme, screen timeout.
- **Apps**: 100+ popular apps with open / info / uninstall / force-stop / clear data /
  notifications / permissions / store plus direct deep links (Instagram DMs, Telegram
  chat, YouTube search, WhatsApp chat…).
- **Communication**: call a contact, dial a number, SMS/WhatsApp/Telegram drafts,
  read unread messages, open the dialer.
- **Media**: play/pause/skip, per-app media control through notification sessions,
  open camera (photo/video/selfie), gallery, latest photos.
- **Productivity**: alarms, timers, calendar events, reminders, notes, calculator,
  unit conversion, clipboard, screenshots.
- **Web & location**: searches, maps, navigation, directions home/work, weather page.
- **System**: settings pages, recent apps, split screen, screenshot, lock screen,
  power menu, notifications, accessibility, language/input settings.

**Routines** chain commands with ordered, individually switchable steps. Five built-in
routines ship (good night, good morning, leaving home, movie time, focus) and custom
routines use a spoken trigger phrase.

**Interface automation (v1.1).** With the accessibility service enabled, routines can
also act on the real screen: open an app, wait, find an element by its visible text,
content description, resource id or role, tap it, type into a text field, scroll, go
back, wait for a UI state and retry. Steps carry an optional condition (`IF`/`ELSE`)
over battery, charging, Wi-Fi, Bluetooth, VPN, network, the current app, `exists "…"`
and the previous step's result. A **Test** button runs the routine and lists exactly
which step passed, failed or was skipped — no coordinate-based hunting and no fake
success. **Record** turns a manual interaction into a routine, skipping password
fields and typed text.

**Messaging through any accessible app.** “به علی توی ایتا پیام بده: سلام” finds the
app with fuzzy app search, opens it, finds the conversation, locates the editable
field from accessibility metadata, types the text and taps the send control. When the
send control cannot be identified it says so instead of claiming delivery. Nothing is
specific to one messenger.

**VPN and Quick Settings.** Hyoo detects installed VPN clients (public `VpnService`
intent), remembers a preferred one, opens Android's VPN settings for the user-confirmed
parts and can open the app. It also discovers apps publishing a Quick Settings tile and,
with accessibility, can open the panel and tap that tile by its label.

**Smarter search.** App search accepts Persian, English, partial and spoken names,
abbreviations and transliterations (آرمان → Arman). Contact search covers first name,
last name, partial names and numbers, and offers close matches (“منظورت علی رضایی بود؟”)
instead of a bare “not found”.

**Custom phrases** map your own wording onto any command, and the library marks
favorites.

**Optional AI fallback** speaks an OpenAI-compatible endpoint to choose among commands
the local matcher already proposed. It never receives permission to act on its own;
the validated executor always performs the action. The key is stored in a separate,
non-backed-up preferences file.

## Invocation

- Set Hyoo as the **default assistant** (Settings → Apps → Default apps). Assist
  gesture, long-press home and headset assistant button then open the floating panel.
- **Quick Settings tile**, **home-screen widget**, **static shortcut** and the in-app
  microphone.
- **Floating bubble** over other apps (requires "Display over other apps").
- **Lock screen**: available where the OS permits, and confirmations that need
  authentication go through the system keyguard.

Android reserves the physical power-button long press for the system power menu; no
third-party app can remap it, so Hyoo does not claim to.

## Privacy

- Recognition is only active while the microphone is visibly in use; the panel shows a
  listening indicator and the OS shows its own microphone badge.
- History, routines and phrases live in a local Room database; deletion is one tap in
  Privacy settings.
- No analytics, no accounts, no network calls unless you configure the AI layer.
- Accessibility is optional. It performs navigation actions and, only while you ask
  for a routine or a messaging/interface action, reads the visible node tree to find
  elements by their accessible name. It never records passwords or typed text.

## Build

Requirements: JDK 17, Android SDK 34.

```bash
export JAVA_HOME=/path/to/jdk-17
export ANDROID_HOME=/path/to/android-sdk
./gradlew assembleDebug        # app/build/outputs/apk/debug/app-debug.apk
./gradlew testDebugUnitTest    # registry, Persian NLP and automation tests
```

`local.properties` must contain `sdk.dir=/path/to/android-sdk`.

## Architecture

Single `:app` module, packages by responsibility:

```
com.hyoo.assistant
├── domain/        models, command DSL, registry catalogs
├── nlp/           Persian normalisation, date/time parsing, entity extraction, matcher
├── system/        permission manager, controllers, global actions, executor
├── data/          Room database, repositories, DataStore settings
├── speech/        speech recognition, Persian TTS
├── assistant/     context tracking, AI backend, the interpret/execute engine
├── service/       assist launcher, floating bubble, tile, widget, accessibility,
│                  notification listener, voice interaction
└── ui/            Compose home, floating panel, library, routines, settings,
                   permissions, privacy
```

Manual dependency injection through `AppContainer`; no Hilt, no navigation library.
Adding a command means adding a spec in the appropriate catalog — the matcher,
library and routines pick it up automatically.
