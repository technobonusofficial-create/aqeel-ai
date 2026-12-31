# AQEEL AI — Feature Inventory, Permissions & Build Guide

**Owner & Developer:** Mohammad Akil Akhtar  
**Contact:**
- YouTube: https://www.youtube.com/@Techno_Bonus
- Facebook: https://www.facebook.com/akilbhaiofficial
- Instagram: https://www.instagram.com/akilbhaiofficial/
- WhatsApp: https://wa.me/917561012501

*App ownership does not transfer third-party rights. Upstream MYRA V11 (Copyright © 2026 Cyber Titanium Army) and third-party Apache-2.0 / MIT notices are retained in `LICENSE` and `NOTICE.md`.*

## Feature Inventory (Retained / Changed / Unsupported)
| Capability | Status | Details |
| --- | --- | --- |
| Procedural Animated AI Orb | **Retained** | `OrbView` (untouched per liquid-glass UI scope): transparent Canvas with strict 1:1 circular clip, bounded outer glow, 6 styles, 4 states |
| Liquid Glass UI & 20-Theme Catalog | **Added** | `ThemeTokens` + `Ui`: light-first liquid-glass design system (`Arctic Blue` default, 17 light + 3 dark palettes with specular top-edge highlights, zero pink/neon), dedicated 20-theme preview page with live swatches & default reset, applied consistently across `MainActivity`, `SettingsPanels`, `BackgroundCenter`, `AppAccessActivity`, `AutomationTestActivity`, and `SettingsActivity` |
| Floating Glass Bottom Navigation | **Changed** | `MainActivity`: 4 equal destination slots (`Home`, `Chat`, `Triggers`, `Settings`) with aligned `24dp` icons & single-line labels, `48dp+` touch targets, and centered pulsing red Microphone/Stop button |
| Settings Hub & Profile Header | **Changed** | `SettingsPanels` + `ProfileStore`: compact colorful glass profile card (Android Photo Picker photo + change/remove + initials fallback + persistent user profile name + `AQEEL AI Voice Assistant`), dedicated colorful glass subpages (`Profile`, `Voice & Speech`, `AI & API`, `Wake Word & Identity`, `Phone Control`, `Automation`, `Privacy & Memory`, `Appearance`, `Advanced`, `About` last, `Legal & Notices`), distinct high-contrast `SaveButton` actions with validation, persistence verification & unsaved-edit confirmation |
| Assistant & User Identity | **Added** | `IdentityResponder`: separated `profileName` (user's name for live `"আমার নাম কী?"` / `"What is my name?"` answers or unset prompt), `assistantName` (default `Akil`), and developer identity (`Mohammad Akil Akhtar`, Bengali/English/Hindi/Hinglish full/short/custom scripts, emoji-stripped for TTS, never sent to cloud) |
| Offline Shake-for-Torch Service | **Added** | `ShakeTorchService`: dedicated `specialUse` foreground service for offline accelerometer shake torch, proximity pocket guard, camera-busy & in-call guard, sensitivity/cooldown/test controls, notification Stop & Torch Off actions, opt-in boot re-arm |
| Custom Wake Word | **Changed** | `WakeWords` + `WakeEngine`: editable custom wake phrase (`Hey Akil` default), stops old phrase immediately when changed, optional `"Hey Baby"` preset (off by default), sensitivity (`Low`/`Medium`/`High`), immediate `MyraService.reconfigureWake()`, TTS self-trigger guard, live mic test/preview, restore defaults, and binary OpenFst `Gr.fst` token validation |
| Launcher & Brand Assets | **Changed** | `Ui.AqeelBrandView` orb-emblem + wordmark; `aqeel_launcher_foreground.xml`, `ic_launcher.xml`, and density `ic_launcher.png` icons replacing MYRA launcher assets |
| Voice & Speech Controls | **Changed** | `VoiceStudio`: preserves Gemini Live voices (`Aoede`, `Kore`, `Zephyr`, `Leda`, `Puck`, `Charon`, `Fenrir`, `Orus`) + real device Android TTS voice discovery (`Local` vs `Cloud`, adult female highlighting), preview, speed, pitch, volume |
| Triggers & Custom Automations | **Changed** | `TriggerEngine` + `CustomTriggerStore`: `Clap to wake`, `Shake for torch`, `Night silence`, plus user-created/editable/toggleable phrase→action rules with confirmation for sensitive steps |
| Ownership & Official Contact Icons | **Changed** | `SocialLinks` + `res/drawable/ic_brand_*.xml`: official vector brand icons in `About` for YouTube, Facebook, Instagram, WhatsApp |
| Gemini Live Native Audio (16kHz / 24kHz) | **Retained** | `LiveClient`, `MyraService`, `PlaybackMeter`, `TranscriptBuffer`, `GeminiErrors` |
| Offline Wake Word (Vosk) | **Retained + Extended** | `WakeEngine`, `WakeModel`, `WakeClip`, `WakeBootReceiver` (`Aqeel`/`Akil` + `Myra`/`Mira`) |
| Device Actions & Automation | **Retained + Extended** | `DirectCommand`, `CommandRunner`, `PhoneActions`, `TouchService`, `AppCatalog`, `AppNames`, added `timer` & `brightness` (with `WRITE_SETTINGS` / Display Settings fallback) |
| Call Screening & Busy Mode | **Retained** | `MyraCallScreening`, `BusyMode`, `SmsSender` |
| Notifications, Media & Background Jobs | **Retained** | `MediaAccess`, `NoticeHub`, `BackgroundCenter`, `ProjectJobs`, `ProjectWorker`, `AppAccessActivity` |
| Camera Vision & Screen Share | **Retained** | `CameraVision`, `ScreenShare` (explicit consent & visible indicators) |
| Voice Keyboard & Default Assistant | **Retained** | `MyraKeyboard`, `AssistantService`, `AssistantSessionService`, `AssistantRecognitionService` |
| SIM Call AI Voice Injection | **Unsupported (OS limit)** | Android does not allow apps to inject AI speech into live SIM calls |
| Silent Background App Bypass / Lockscreen Bypass | **Unsupported (OS limit)** | Uses user-authorized Accessibility and Android settings panels only |

## Build & Verification Instructions
```bash
cd /data/user/0/ai.antigem/files/home/.gemini/antigravity-cli/scratch/aqeel-ai
bash tools/verify-core.sh
gradle --no-daemon testDebugUnitTest assembleDebug --stacktrace
```
GitHub Actions workflow: `.github/workflows/android.yml` builds `app/build/outputs/apk/debug/app-debug.apk` and uploads it as artifact `AQEEL-AI-debug`.
