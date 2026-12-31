# Device validation checklist
Build in Android Studio or CI (SDK 35, JDK 17, Gradle 8.9).
1. Fresh install; grant microphone, notification, accessibility. Install official wake model. Confirm model ready with no Picovoice prompt.
2. Set Gemini key and working model/voice; validate first greeting and natural speech. Check errors for invalid API key / no network / quota.
3. Leave MYRA while live, wait >90 seconds; observe notification wake state. Say "Myra" or "Hello Myra" in a quiet environment. Repeat from Chrome, YouTube, Facebook, Telegram. Test microphone busy, Bluetooth, battery optimization, app switch, lock/unlock, notification stop. After force-stop user must reopen app.
4. Exercise Bangla/English parser commands in README_BN. For scrolling check both a scrollable native list and a full-screen reels view; verify movement manually.
5. Verify search field and actual results in YouTube URL, Chrome web, Telegram, Facebook, Instagram, WhatsApp. Try Android 10 vs 11+; verify fallback status where search submission fails. Confirm no action on wrong app if screen changes.
6. Test text fields, one unique field and multiple field ambiguity; protected passwords should be refused. Test app launch exact and duplicate names.
7. Test a contact only with consent, use your own test number for call. Open test-chat draft with WhatsApp or Telegram link; verify correct recipient and content, then say explicit Send. Confirm no unintended send and no send on unsupported or uncertain chat.
8. Verify default assistant role, unlock greeting, optional 30-minute check-in, stop microphone, camera explicit permission and screen capture stop.
9. On Android 13+ install via sideload and verify any restricted-settings UX. Confirm Android 14+ foreground service handling. Inspect portrait layout on small phones, keyboard open and rotation.
10. Confirm generated APK is signed with correct key for upgrade.
No claim of actual device results is made by this source package.

## V4 additions
- Observe portrait while muted and while speaking in Gemini; check lip movement tracks *output* PCM, no movement from silent playback, blinking, hair sway, no visible tears/deform artifacts, adequate performance on low-end phones.
- Enable optional MYRA Voice Keyboard, verify standard manual QWERTY, explicit Type and Search in Android 10 (especially app search bar with IME Search/Go), then switch back. Test protected editors and screen transitions; no password typing by automation.
- Test "পুরো নিচে স্ক্রল করে দাও" on a benign page, cancel by saying Home or switching app. Four-swipe cap should never loop indefinitely.
- Android 10+: grant call screening role with your test SIM, allow notifications, enable 30 min Busy Mode, call from another consented test number. Confirm ringtone is silenced and phone still receives call; verify SMS draft and callback notification. Test exceptions, repeat caller, hidden number, expired/off mode, notification disabled. No auto-answer/speech into SIM calls.
