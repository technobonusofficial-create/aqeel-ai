# MYRA V11 — App access and verified foreground actions

Current release guide: [V11_SETUP_BN.md](V11_SETUP_BN.md). Historical V10 and earlier notes follow. V11 preserves the scroll engine, adds normalized target matching, opt-in per-app access, explicit Messenger/Telegram routes, and bounded foreground workflows. Hidden UI control is not supported. A new local development signing key was used.

# MYRA V10 — Background control and project workspace

See [V10_SETUP_BN.md](V10_SETUP_BN.md) for current release instructions. Older version notes below describe historical features; V10 uses opt-in local notification access and a real Gemini API JobScheduler queue. ChatGPT app handoff is foreground-only and completion is conditional.

# MYRA 9.0.0 — Personal AI Assistant
Native Android Studio project by CYBER TITANIUM ARMY. Start with V9_SETUP_BN.md.

## Build
See BUILD_FIX_BN.md for the obsolete SDK tools package fix and new launcher branding.
JDK 17, Android SDK 35, Gradle 8.9, Android Gradle Plugin 8.7.3.
Run `gradle --no-daemon testDebugUnitTest assembleDebug` or the GitHub Actions workflow.
Generate a Gradle wrapper with `gradle wrapper --gradle-version 8.9` if needed.
APK: app/build/outputs/apk/debug/app-debug.apk. Same application ID as V2; Android requires the same signing key to install it as an update.

## V9 changes
- Removed the external anime/wallpaper overlay completely. In-app avatar remains.
- Added serial native control worker and cached launcher index, separate from UI and Live callbacks. Visible-activity launch with one bounded LauncherApps retry, and actual foreground package verification.
- Explicit app icon tap, app-then-search/action, visible bounds gesture taps and physical scroll. Explicit relative screen position on ordinary app content only.
- Faster bounded window/node processing; no source-tree traversal on the main UI for commands. Android 10 optional IME operations bridge onto its main looper.
- Local completed navigation fallback from stable voice transcript + microphone quiet. Calls and message sends require completed utterances. Actual launch/scroll/search/video tests available in Control check.
- Configurable activation greeting and proactive interval, default five minutes, while enabled and armed/unlocked.
- SDK compilation and tests are recorded in docs. Actual handset/cloud/third-party integration still require user-device verification.

## V8 changes
- Live connection uses native audio with automatic speech-language detection, removes unsupported optional setup fields, retries optional search-free setup, and enumerates compatible models when setup fails. Authentication and quota errors stop retrying.
- Actual audio-packet test in Settings (no microphone), redacted provider diagnostics, persisted last error, bounded quiet window, and separate one-command system speech fallback.
- Exact-recipient direct SMS with Android sent-result reporting; WhatsApp/Telegram direct-send attempts require an exposed matching recipient and exact draft, otherwise no send. Current visible chat still supports explicit Send.
- Explicit incoming call answer and direct outgoing call commands with grants; pause MYRA microphone during SIM calls. Ordinary apps cannot implement duplex AI conversation on the SIM call.
- Video/title tap bounded by visible nodes and verified gesture completion; expanded native label/resource matching and installed-app launcher resolution.
- SDK-35 compilation, signed APK, 121 pure-Java checks and JUnit tests. Real Android and Gemini account integration remain to be verified.
  
## V7 changes
- Transparent blue animated wake portrait through the existing user-enabled AccessibilityService: no additional overlay permission, no touch interception, no overlay on MYRA screens, automatically removed.
- Reworked independent transcript/turn/tool coordination, fallback missing-space transcript and silent successful native commands. No synthetic result prompt after local execution.
- More Bengali command variants, installed label and application label matching, cross-script phonetic matching, local voice aliases for installed apps and launch foreground verification.
- Vertical accessibility-node scroll with bounded swipe fallback; search/icon and video selection retry improvements; optional Android 10 keyboard fallback.
- Single bundled wake installation worker, validated model files, download/install percentage, retry and verified ready status; settings control center redesigned.
- Builds use same debug certificate as supplied V6 APK; source builders have their own signing key and cannot update a different certificate.
- See V7_SETUP_BN.md for setup and limits. 108 core checks, 26 JUnit tests and SDK compilation verified; physical phone and Gemini integration still require testing.

## V6 changes
- More fluent scrolling, exact-query boundary cleanup and quoted-query preservation. Dynamic local launcher labels, common Bengali app-name aliases, conservative matching, exact bare app-name launch.
- Explicit visible label taps, named video / numbered visible video candidates, Play/Pause via app UI or optional active media session. New local measured video-tap check.
- Optional end-based Auto next on supported video feed apps that expose media position/duration. Separate explicitly timed mode, 20-swipe / 15-minute bound; stop on lock, target change, permission loss, another device command or voice stop. No guarantee for apps that do not publish media states.
- Explicit app + one named control (e.g. CapCut open then New project). Supported ChatGPT/Gemini app composer prompt handoff if unique editable field and exact Send control are exposed. No general autonomous editor or guarantee of third-party generation success.
- Offline wake detection retains a short RAM-only pre-roll and command tail; the captured wake utterance is sent to the configured Live API, not lost while connecting. Optional restart re-arm on Android 8–10; newer releases use notification activation due to platform rules.
- Natural Bengali persona with creator credit, conversational playfulness and truthful answers. Existing avatar, API settings, phone and task controls preserved.

See V6_SETUP_BN.md before installation.

## V5 changes
- Android Accessibility grant and bound service are now reported independently of preferences. The home status and Settings connection section lead to a local-only measured Control check. The screen test verifies actual ScrollView displacement and exact Search action, independent of API or microphone.
- Commands handle colloquial Bangla/English, ASR spelling variants, named app search, validated tool fallback and final/delayed transcript routing. Typed native commands work without Gemini.
- Screen gestures first, fresh application-window selection when IME is focused, ranked visible Search controls, bounded field/focus retries and delayed exact-query submit. YouTube public search URI fallback.
- Explicit chat send (opt-in), including a single "এই চ্যাটে ... লিখে পাঠাও" request on a visible supported chat. For a named contact, open the draft and issue "মেসেজ পাঠাও" after verifying the recipient. No automatic sending to guessed recipients.
- Default-assistant invocation starts the voice service without covering the current app after initial setup. Expressive language prompt improved.
- No guarantee every app exposes accessible UI, voice activation or background service on every OEM. See V5_SETUP_BN.md.

## V4 changes
- Original portrait now has a 72×80 deformable 2.5D mesh: blink, eye gaze, jaw and lip animation, head tilt and hair sway. Approximate mouth shapes follow actual PCM playback position rather than mic level. It is not a full rigged 3D mesh, phoneme-accurate lip sync or a photoreal talking-head video.
- Optional MYRA Voice Keyboard (user enables/selects it) supports text commit and the editor's Search/Go action on Android 10+. No editor contents are read, logged or sent. For voice commands only non-sensitive focused fields in the current app are eligible. Basic manual QWERTY keyboard and keyboard picker included.
- Improved search control, focus fallback after clicking search, delayed submit, full-screen feed swipe, bounded four-swipe series, left/right swipe and cancellation when the app/window changes.
- New Android 10+ Call Screening role and user-activated 5–120 minute Busy Mode. The app silences incoming numbers, except hidden/invalid numbers, emergency numbers, listed exceptions and rapid repeat callers. It posts a private notification with dial-back and prefilled SMS draft. It does not answer, send audio into SIM calls, record calls, or automatically send a message. Caller-specific voicemail or a carrier/VoIP hosted voice bot is a different system.
- Model/API, offline wake, optional visual sharing and direct actions carried forward.

## V3 foundation
- Original 3D-rendered anime-style female avatar, animated floating pose, thin status instrument and live microphone visualization. V4 animates this original rendered image as described above.
- No Picovoice account, access key, company email or PPN file. Vosk offline keyword recognition uses the Apache-2.0 small English model, installed once under Settings. The CI workflow attempts to bundle the official ZIP; otherwise the app downloads it directly on request. English pronunciation of Myra/Mira/Hello Myra is supported on a best-effort basis; test the actual accent and ambient noise.
- Visible foreground microphone service, offline wake state after idle or connection failure, retry after temporary mic errors, optional greeting on unlock and 30-minute work check-ins. No guarantee while locked, force-stopped, rebooted or restricted by the OS/OEM. No hidden monitoring.
- Direct local Bangla/English command parser for scroll, search, app open, text, call, safe tap and explicit send. The router executes user instructions rather than depending only on AI explanations. Gemini Live still supplies the voice and transcript. Screen control uses Android Accessibility and explicit permissions; protected and ambiguous actions are refused.
- Current-app search finds labelled editable search fields, opens labelled Search controls and enters the query. Android 11+ may invoke IME Enter; Android 10 uses visible Search buttons or the app's live filtering and may require pressing Search manually. Search in YouTube/Google also uses documented public URL intents. Named app search supports these apps and other exact installed display names followed by অ্যাপে (best effort; app-specific layouts vary).
- WhatsApp/Telegram draft via supported links, and explicit chat Send in recognized message fields. No guessed recipients, autonomous mass messaging or bypasses.
- Gemini native audio and adjustable model/voice; BYOK, key encrypted with Android Keystore. Model/access quota depends on Google's current offerings. No API key included.
- Optional camera/screen streaming with explicit permissions and visible stop controls; no indefinite recording. No background camera.
- Default Android assistant integration, with system-controlled user selection.
- Android minimum API 26. V6 source compiled against Android SDK API 35 and packaged as a signed debug APK. Physical-device and Gemini live testing still required.

## Wake model
Official model: https://alphacephei.com/vosk/models
Download: https://alphacephei.com/vosk/models/vosk-model-small-en-us-0.15.zip
Vosk API: https://github.com/alphacep/vosk-api (Apache-2.0).
Gemini: https://aistudio.google.com/apikey and https://ai.google.dev/gemini-api/docs/live
See docs/TEST_PLAN.md before deployment.
