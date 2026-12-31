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
| Procedural Animated AI Orb | **Changed** | `OrbView`: transparent Canvas with strict 1:1 circular clip and bounded circular outer glow (zero square/rectangular edge artifacts); 6 styles (`Aura`, `Glass`, `Boond`, `Aqeel`, `Rings`, `Chrome`); `IDLE`, `LISTENING`, `THINKING`, `SPEAKING`; reduced-motion & offscreen stop |
| Floating Glass Bottom Navigation | **Changed** | `MainActivity`: 4 equal destination slots (`Home`, `Chat`, `Triggers`, `Settings`) with aligned `24dp` icons & single-line labels, `48dp+` touch targets, and centered pulsing red Microphone/Stop button |
| Settings Hub & Profile Header | **Changed** | `SettingsPanels` + `ProfileStore`: compact profile header (Android Photo Picker photo + change/remove + initials fallback + display name + `AQEEL AI Voice Assistant`), 9 hub categories (`About` last, `Developed by Mohammad Akil Akhtar` at bottom), separate `Legal & Notices` subpage |
| Assistant Identity Intent | **Added** | `IdentityResponder`: explicit Bengali/English/Hindi/Hinglish developer identity response (`full`/`short`, enable/disable, edit/reset bio, speak-bio toggle; emoji-stripped for TTS; never sent to cloud) |
| Offline Shake-for-Torch Service | **Added** | `ShakeTorchService`: dedicated `specialUse` foreground service for offline accelerometer shake torch, proximity pocket guard, camera-busy & in-call guard, sensitivity/cooldown/test controls, notification Stop & Torch Off actions, opt-in boot re-arm |
| Custom Wake Word | **Changed** | `WakeWords` + `WakeEngine`: editable custom wake phrase (`Hey Akil` default), optional `"Hey Baby"` preset (off by default), sensitivity (`Low`/`Medium`/`High`), live mic test/preview, and honest vocabulary check against bundled English `Gr.fst` |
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
