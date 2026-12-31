# MYRA V11 — বর্তমান সেটআপ

নতুন নির্দেশিকা: [V11_SETUP_BN.md](V11_SETUP_BN.md)। নিচের আগের সংস্করণগুলোর তথ্য ঐতিহাসিক।

# MYRA V10 — নতুন নির্দেশিকা

বর্তমান সংস্করণের সেটআপ ও সীমাবদ্ধতা: [V10_SETUP_BN.md](V10_SETUP_BN.md)। নিচের পুরনো সংস্করণের তথ্য ঐতিহাসিক।

# MYRA V9 আপডেট

প্রথমে V9_SETUP_BN.md অনুসরণ করুন। নিচের নির্দেশিকা আগের সংস্করণের জন্য।

# MYRA V6 আপডেট

প্রথমে V6_SETUP_BN.md অনুসরণ করুন। নিচের আগের নির্দেশিকা ঐতিহাসিক।

# MYRA V5 আপডেট

প্রথমে V5_SETUP_BN.md অনুসরণ করুন। নিচের পুরোনো V4 নির্দেশিকা ঐতিহাসিক; V5 Control check, নতুন কমান্ড ও bundled wake model-এর জন্য V5 গাইডটি প্রধান।

# MYRA 4.0.1 — CYBER TITANIUM ARMY

## V4.0.1 বিল্ড ফিক্স
নতুন workflow ও লোগোর নির্দেশনা: BUILD_FIX_BN.md।

## V4 নতুন সেটআপ (আগের V3 সেটআপও প্রযোজ্য)
**অ্যানিমেটেড অ্যাভাটার:** আগের ছবির উপর 72×80 deformable mesh, মুখ ও ঠোঁটের আকার, চোখের পলক ও দৃষ্টি, মাথার হালকা tilt, চুলের sway। MYRA-এর নিজের Gemini PCM playback অনুযায়ী মুখ নড়ে; microphone level দিয়ে lip-sync নয়। এটি 2.5D motion rig, full 3D model নয়; phoneme-perfect sync দাবি করা হচ্ছে না।

**Voice Keyboard (ঐচ্ছিক, Android 10 সহ):**
১. Settings → Search & typing → Enable MYRA Voice Keyboard।
২. Select keyboard → MYRA Voice Keyboard নির্বাচন। আপনার usual keyboard-এ ফিরে যেতে ⌨ চাপুন।
৩. অন্য অ্যাপের সার্চ আইকন অথবা সার্চ ফিল্ডে যান এবং বলুন “সার্চ বারে বাংলা গান লিখে সার্চ করো”। MYRA searchable editor-এ query বসাবে; Search/Go action সমর্থিত থাকলে submit করবে। অন্য app-এর IME implementation অনুযায়ী ফলাফল ভিন্ন হতে পারে।
৪. “পুরো নিচে স্ক্রল করে দাও” সর্বোচ্চ চারটি swipe করে, screen/window বদলালে বন্ধ হয়; এটি অসীম স্ক্রল বা একেবারে শেষের নিশ্চয়তা নয়। “swipe left”, “swipe right” একবার gesture করে।

**Call Assistant (Android 10+):**
১. Settings → Call Assistant → Choose MYRA as call screening app। Android role অনুমোদন দিন; এটি default voice assistant-এর থেকে পৃথক। Contacts permission থাকলে পরিচিত contacts-এর incoming calls-ও screening-এ আসতে পারে।
২. Busy SMS draft-এ নিজের উত্তর দিন এবং গুরুত্বপূর্ণ নম্বরগুলো পূর্ণ country code সহ exceptions-এ দিন।
৩. Enable Busy Mode 30/60 min অথবা voice: “বিজি মোড চালু করো”, “৬০ মিনিটের জন্য বিজি মোড চালু করো”, “বিজি মোড বন্ধ করো”। নির্বাচিত role/notification না থাকলে চালু হবে না। সময় শেষ হলে স্বাভাবিক।
৪. অনুমোদিত Busy Mode-তে incoming SIM call silently rings। Private notification-এ Call back বা SMS draft চাপলে dialer বা prefilled SMS খুলবে। নিজে Send চাপবেন। Private/invalid, emergency, exception নম্বর ও তিন মিনিটের মধ্যে পুনরায় কল স্বাভাবিকভাবে বাজবে (যতক্ষণ process repeat-call memory ধরে রাখে)। Notification বন্ধ থাকলে call silence করা হবে না।
৫. MYRA কল রিসিভ করে অপর প্রান্তে voice শোনাতে পারে না — Android public Call Screening API এই কাজ করে না। SMS স্বয়ংক্রিয় পাঠানোও হয় না। SIM কলের জন্য সত্যিকারের voice answering চাইলে operator voicemail বা আলাদা authorized VoIP/telephony service দরকার। 

## প্রথমবার চালু করা
১. আগের V2 যদি একই signing key দিয়ে build করা হয়ে থাকে, update install করুন। ভিন্ন হলে পুরোনো app সরানোর আগে Gemini key/নিজস্ব preferences সংরক্ষণ করুন।
২. MYRA খুলে Settings আইকনে যান। আপনার পুরোনো Gemini API key থাকলে সেটি রেখে দিন; নতুন key চাইলে https://aistudio.google.com/apikey থেকে নিন। এখানে Picovoice, company email বা PPN ফাইলের প্রয়োজন নেই।
৩. **Always available → Install offline wake model** চাপুন। একবার প্রায় 40 MB model লাগবে (CI build-এ bundled থাকলে ডাউনলোড লাগে না; install করা লাগে)। মডেলটি English wake phrase চেনার জন্য; “Myra”, “Mira”, “Hello Myra” ইংরেজি উচ্চারণে চেষ্টা করুন। Settings-এ installed দেখালে পরের ধাপে যান।
৪. Listen for “Myra”, Speak when MYRA opens, Direct app commands, Direct screen commands চালু রাখুন। Proactive work check-ins / Greet when you unlock আপনার পছন্দ অনুযায়ী চালু করুন।
৫. Grant microphone and notification; Android dialog-এ অনুমতি দিন। Enable Android Accessibility → MYRA Direct Commands → ON। Android 13+ sideload করলে system কখনও App info → Allow restricted settings দেখায়; অনুমতি ব্যবহারকারী নিজেই দেবেন।
৬. Choose MYRA as default assistant → Android system dialog থেকে MYRA নির্বাচন করুন। আপনার ফোনে অপশন না থাকলে system assistant role সমর্থন নাও করতে পারে।
৭. ফোন কলের জন্য Grant contacts and call permission এবং Direct phone calls অন করুন। সমর্থিত চ্যাটে voice send চাইলে আলাদা Explicit chat voice send চালু করুন।
৮. Android battery optimization settings থেকে আপনার ফোনের Settings-এ MYRA-কে background operation অনুমতি দিন (যদি ফোনে অপশন থাকে)। Power saving/force stop/mic privacy toggle wake service থামাতে পারে।
৯. Save & activate MYRA। একটি foreground notification থাকবে। সাধারণ session শেষ হলে offline wake engine তৈরি হবে। “Say Myra or Hello Myra” দেখলে YouTube/অন্য app খুলে ডাকুন। MYRA আগে একটি ছোট greeting দিয়ে শুনতে থাকবে। একসঙ্গে দীর্ঘ wake phrase ও command বলার পরিবর্তে greeting শেষ হলে command বলুন।
১০. থামাতে notification-এর Stop all বা “শোনা বন্ধ করো” বলুন। Camera / Screen share আলাদা opt-in, কখনও Android permission bypass হবে না।

## বাস্তব পরীক্ষা করার কমান্ড
| বলুন | প্রত্যাশিত কাজ |
|---|---|
| মাইরা, স্ক্রল ডাউন করে দাও | Android scroll action অথবা swipe |
| উপরে স্ক্রল করো | বিপরীত scroll action |
| পরের রিল দেখাও | vertical scroll |
| ইউটিউব ওপেন করো | installed app launch |
| ইউটিউবে বাংলা গান সার্চ করো | YouTube search URL |
| গুগলে আজকের খবর সার্চ করো | Google search URL |
| সার্চ করো প্রযুক্তি | সক্রিয় app-এর search field খুঁজে query বসানো |
| টেলিগ্রামে coding brother সার্চ করো | Telegram launch → visible search; package/layout মিললে |
| এখানে লিখো হ্যালো | focused বা একটি অনন্য, non-sensitive editable field |
| হোমে যাও | global Home action |
| রবিকে কল দাও | একটিমাত্র matching contact থাকলে কল (permission/option on) |
| WhatsApp 017XXXXXXXX: হ্যালো | WhatsApp draft (বাস্তব নম্বর ব্যবহার করুন) |
| Telegram @username: হ্যালো | Telegram draft link (app support প্রয়োজন) |
| মেসেজ পাঠাও | দৃশ্যমান সমর্থিত chat draft-এ Send; explicit voice send option চালু থাকতে হবে |
| তোমাকে কে তৈরি করেছে? | CYBER TITANIUM ARMY; AI voice Gemini powered |

Search field সাবমিশন: Android 11+ এ IME Enter supported field-এ চেষ্টা করা হয়। Android 10-এ visible Search button না থাকলে query বসবে, কিছু app-এ live results দেখা যাবে, অন্য app-এ Search নিজে চাপতে হতে পারে। App-এর accessibility tree না থাকলে typing/search সম্ভব নাও হতে পারে। Swipe accepted হলেও app নিজে সাড়া না দিলে scroll সম্পন্ন হওয়া নিশ্চিত নয়। Status text দেখুন।
বস সম্বোধন, আসসালামু আলাইকুম greeting, task-based check-in এবং natural voice prompt অন্তর্ভুক্ত। Gemini Live API-তে user নিজের key, available model ও voice নির্বাচন করবেন; এই key premium unlimited voice নিশ্চয়তা দেয় না। Model list/quotas সময়ে পরিবর্তন হয়।
   
## Build
Android Studio → Open → extracted folder containing settings.gradle. Sync Gradle. SDK 35 ও JDK 17 লাগবে। Gradle 8.9। অথবা GitHub Actions workflow দিয়ে build:
- সম্পূর্ণ project root (settings.gradle, app/, .github/) repository-তে push করুন।
- Actions → Build MYRA Android → Run workflow → artifact MYRA-debug।
- ZIP archive থেকে app-debug.apk বের করুন।
- স্থানীয় Gradle command: gradle --no-daemon testDebugUnitTest assembleDebug
- APK location: app/build/outputs/apk/debug/app-debug.apk

## প্রযুক্তিগত সীমা
Vosk offline wake detector cloud API বা account ব্যবহার করে না; শুধুমাত্র Gemini voice session-এ microphone audio Gemini-কে পাঠায়। Google API usage quota/mic privacy and OEM battery restriction প্রযোজ্য। Android secure, lock, banking, password, permission screens-এ control করা যাবে না। সব third-party UI, OS version, accent, device-এ শতভাগ compatibility দাবি করা হচ্ছে না। MYRA-এর avatar original rendered 3D-style image, audio-driven 2.5D deformation ও animated status HUD; full rigged 3D character নয়। এই source-এ runtime status আছে, কিন্তু APK/device build এই পরিবেশে test করা হয়নি। প্রথমে docs/TEST_PLAN.md অনুযায়ী device test করুন।
