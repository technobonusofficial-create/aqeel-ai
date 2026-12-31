# AQEEL AI — Feature Parity, Permissions & Build Guide

## Project Location
`/data/user/0/ai.antigem/files/home/.gemini/antigravity-cli/scratch/aqeel-ai`

## Visual & UI Changes (from Video Reference)
- **Glassmorphism Shell (`MainActivity`, `Ui`, `ThemeTokens`)**:
  - Soft multicolor atmospheric backdrop with 3 live-selectable themes: **Dusk**, **Pearl**, and **Crimson**.
  - **AQEEL AI** geometric wordmark (`Ui.AqeelBrandView`) + notification bell button (`AQEEL Control & Alerts` sheet).
  - **Animated Procedural AI Orb (`OrbView`)**: Custom 60fps Canvas orb with additive luminous ribbons and 6 styles (`Aura`, `Glass`, `Boond`, `Aqeel`, `Rings`, `Chrome`), live `Size` scaling (`0.65x–1.35x`), `Motion` toggle, and smooth transitions across `IDLE`, `LISTENING`, `THINKING`, and `SPEAKING` states.
  - **Home Tab**: Animated orb, greeting, live automation/service status pill, 2x2 glass cards (`Voice Mode`, `Neural Lens`, `Triggers` live active count, `Chat` latest snippet), message composer (`+`, `Type a message...`, Send button), and bottom navigation dock.
  - **Chat Tab**: Glass conversation container (`ChatStore`), user/assistant bubbles, tap-to-speak playback (`VoiceStudio`), clear history control, deterministic local `DirectCommand` execution, live voice transcript sync, and async Gemini REST chat (`GeminiTextClient`).
  - **Triggers Tab (`TriggerEngine`)**: Glass rows with animated red/white toggles for:
    - `Clap to wake`: Acoustic double-clap impulse listener (opt-in, pauses when mic is busy or Night silence active).
    - `Shake for torch`: Accelerometer double-shake flashlight toggle via `CameraManager.setTorchMode` (sensor registered only while enabled and active).
    - `Night silence`: Suppresses unsolicited audio/greetings/chimes between 23:00 and 06:00.
  - **Listening State**: Enlarged orb with concentric pulse rings, screen-edge iridescent aura, live status/transcript card, mute mic button, and white `Stop` pill, plus pulsing red Microphone/Stop button in bottom navigation.
  - **Settings Tab & Voice Studio (`VoiceStudio`)**:
    - Themes (`Dusk`, `Pearl`, `Crimson`), Orb styles + Size slider, Sound toggle, Motion toggle.
    - Gemini Live voices including adult female options (`Aoede`, `Kore`, `Zephyr`, `Leda`) + `Puck`, `Charon`, `Fenrir`, `Orus`, and configurable language (`en`, `bn`, `hi`, `hi-Latn`).
    - Real Android `TextToSpeech` voice discovery (highlighting natural adult female voices when installed on device), `Speed` (`0.5x–2.0x`), `Pitch` (`0.6x–1.5x`), `Volume` (`0%–100%`), and `Preview Voice Sample`.
    - Preserved MYRA settings: Android Keystore-encrypted Gemini API key, API native audio probe, bundled Vosk offline wake model installer, battery optimization link, Accessibility / Control Check, App Access Center, Background Center, Voice Keyboard, Call Assistant / Busy Mode, and history/key deletion.

## Feature Parity Checklist
| Feature | Status | Notes |
| --- | --- | --- |
| Glassmorphism UI & 4-Tab Nav | Implemented (static-checked) | Native Android Views (`MainActivity`, `Ui`, `ThemeTokens`); needs Android SDK build & device UI check |
| Procedural Animated Orb (6 styles, 4 states) | Implemented (static-checked) | `OrbView` Canvas + additive shaders; needs GPU/device frame check |
| Gemini Live Native Audio (16kHz/24kHz) | Preserved | `LiveClient`, `MyraService`; requires user Gemini API key & device test |
| Offline Wake Word (Vosk) | Preserved + updated | `WakeEngine`, `WakeModel`; added `aqeel`/`akil` alongside `myra`/`mira` |
| Natural Adult Female Voices + Preview/Speed/Pitch/Volume | Implemented | `VoiceStudio` + Gemini Live voice presets + Android TTS discovery |
| Clap to wake / Shake for torch / Night silence | Implemented | `TriggerEngine`; requires `RECORD_AUDIO` / accelerometer / flash hardware on device |
| Local Direct Commands (Scroll, Tap, Search, App Launch) | Preserved | `DirectCommand`, `CommandRunner`, `TouchService`; requires Accessibility grant |
| Phone Calls, SMS, WhatsApp/Telegram Drafts, Busy Mode | Preserved | `PhoneActions`, `SmsSender`, `MyraCallScreening`, `BusyMode`; requires runtime permissions/roles |
| Camera Vision (Neural Lens) & Screen Share | Preserved | `CameraVision`, `ScreenShare`; requires `CAMERA` / `MediaProjection` consent |
| Notification Summaries & Background API Projects | Preserved | `MediaAccess`, `NoticeHub`, `BackgroundCenter`, `ProjectJobs`, `ProjectWorker` |

## Permissions Required
- `RECORD_AUDIO`, `FOREGROUND_SERVICE_MICROPHONE`: Voice Mode, Vosk wake, Clap to wake.
- `CAMERA`: Neural Lens (and flashlight hardware access for Shake for torch).
- `POST_NOTIFICATIONS`: Foreground assistant status & background project alerts (Android 13+).
- `BIND_ACCESSIBILITY_SERVICE`: User-enabled in Android Accessibility for `AQEEL Direct Commands`.
- `BIND_NOTIFICATION_LISTENER_SERVICE`: User-enabled for media playback & opted-in notification summaries.
- `READ_CONTACTS`, `CALL_PHONE`, `READ_PHONE_STATE`, `ANSWER_PHONE_CALLS`, `SEND_SMS`: Optional runtime grants for explicit user-directed calls/SMS.
- `MediaProjection`: Per-session user consent for Screen Share.

## Build & Verification Instructions
No JDK, Gradle, or Android SDK 35 is installed in this Termux environment, so Gradle compilation, unit tests, and APK packaging have **not** been executed here.
To build on Android Studio or a machine with JDK 17 + Android SDK 35 (`platforms;android-35`, `build-tools;35.0.0`) + Gradle 8.9:
```bash
cd /data/user/0/ai.antigem/files/home/.gemini/antigravity-cli/scratch/aqeel-ai
bash tools/verify-core.sh
gradle --no-daemon testDebugUnitTest assembleDebug --stacktrace
```
Expected APK output path when built: `app/build/outputs/apk/debug/app-debug.apk`.
