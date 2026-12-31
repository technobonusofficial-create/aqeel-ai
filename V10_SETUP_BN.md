# MYRA 10.0.0 — Background Control
CYBER TITANIUM ARMY • package com.cybertitanium.myra • Android 8+ (API 26–35)

## ইনস্টল ও সেটআপ
1. আগের MYRA-এর ওপর একই signing key-তে তৈরি V10 APK ইনস্টল করুন। Android-এর install confirmation স্বাভাবিক; app data মুছবেন না।
2. MYRA → Settings → Connect Android Accessibility → MYRA Direct Commands চালু করুন। ফিরে এসে Phone control connected দেখুন।
3. Android 13+ এ restricted-settings বার্তা থাকলে Android নিজে যে app-info permission flow দেয় সেটি অনুসরণ করুন। সুরক্ষা বাইপাস করবেন না।
4. Settings → Run real control check → Scroll down, Scroll up, Test search, Test video tap ও Test app launch চালিয়ে প্রত্যেকটি যাচাই করুন। এই টেস্টে Gemini API key লাগবে না। Test search-এ Android 10-এর জন্য optional MYRA Voice Keyboard সহায়ক হতে পারে; প্রয়োজনে সেটিং থেকে keyboard নির্বাচন করুন।
5. Gemini API key + native audio model আগের মতো। Voice-এর জন্য API test চালান। Offline wake model APK-তেই অন্তর্ভুক্ত। Assistant চালু/armed করুন; ব্যাটারি সেটিং দেখে নিন।

## নতুন কন্ট্রোল
- Semantic scroll action আগে; app window-এর প্রকৃত bounds-এর ওপর 520 ms swipe fallback। Touch gestures main service handler-এ dispatch এবং callback worker-এ নেওয়া হয়।
- Tap-এর জন্য দৃশ্যমান label, resource ID, clickable node/ancestor এবং bounded physical gesture। একই নামের একাধিক matching button থাকলে নির্দিষ্ট করুন।
- Search exact query ব্যবহার করে। YouTube-এ explicit search URL, generic app-এ visible search field, exact text match, IME/search button fallback। Android 10-এ selected MYRA keyboard সহায়ক হতে পারে।
- Installed app catalog থেকে নাম/alias resolve; Android অনুমতি ও visible launch state যাচাই। নিষিদ্ধ/secure screen বা lock screen নিয়ন্ত্রণ করা হয় না। 
- কোনো anime overlay অন্য অ্যাপের ওপরে বাধা দেয় না।

## Background access
Settings → Background access & projects খুলুন। Android notification access নিজে অনুমোদন করুন, তারপর Gmail বা পছন্দের app-এ individual toggle দিন। অন্য অ্যাপের জন্য Choose other installed apps।
- "মাইরা, গুরুত্বপূর্ণ মেইলগুলো শোনাও": Gmail-এর সক্রিয় notification-এর সর্বোচ্চ ৩টি preview, গুরুত্বপূর্ণ শব্দ/priority আগে, local-only। এটি সম্পূর্ণ Gmail inbox access নয়; notification বন্ধ/লুকানো থাকলে পাওয়া যাবে না। Sensitive-looking code/password বাদ যায়; কখনও বৈধ মেইলও redacted হতে পারে।
- "মাইরা, ChatGPT অ্যাপে এখন কী চলছে": foreground status এবং opted-in active notification। Android অন্য app-এর অদৃশ্য background screen প্রকাশ করে না।
- "মাইরা, project status": MYRA project queue-এর অবস্থা।
- Notification preview RAM-only, opt-out করা যায়। Private উত্তর Gemini tools-এ পাঠানো হয় না; local Bengali TTS-এর offline voice থাকলে পড়ে শোনাবে, না থাকলে MYRA screen/Background access-এ ফলাফল পড়ুন। Private narration-এর সময় Gemini live microphone বন্ধ করা হয়।
- Android notification grant broad; MYRA per-app allowlist ছাড়া previews process করে না। Financial/security app labels filtered; notification access revoke করা যায়।

## Project jobs
- "মাইরা, ChatGPT দিয়ে একটা গেম প্রজেক্ট তৈরি করো": ChatGPT সামনে খুলে একবার exact generated prompt লিখতে ও verified Send চাপতে চেষ্টা করবে। আগে লেখা draft overwrite করে না। Login, subscription, secure screens, disabled Send নিজে সামলাতে হবে।
- Send tapped ≠ completion। Current ChatGPT screen-এ matching prompt এবং generation/response evidence পাওয়া গেলে response ended notification। App অন্য screen-এ গেলে hidden UI-তে click করা হয় না; completion অযাচাইকৃত থাকলে timeout। ChatGPT response ended হলেও project code compiled/tested নয়।
- "মাইরা, Gemini API দিয়ে ব্যাকগ্রাউন্ডে ক্যালকুলেটর অ্যাপ তৈরি করো": Android JobScheduler network job, configured Gemini text API key/model দিয়ে explicit task generate। API response ready হলে notification; Background access → Projects → Open generated result → Copy। APK compiler বা autonomous code execution নয়।
- Model default gemini-2.5-flash; Background access → Project API model থেকে বদলান। API quota, availability, network, job scheduler restrictions প্রযোজ্য। প্রকল্পের prompt এবং API response app-private storage-এ থাকে; API job prompt শুধু Google endpoint-এ যায়। 
- Android system background UI সীমাবদ্ধ করে। MYRA এক অ্যাপের permission ব্যবহার করে অন্য অ্যাপের sandbox/private data access করতে পারে না।

## Call/SMS
বিদ্যমান explicit call/SMS controls আছে। Contacts/Calls/SMS permission এবং Settings-এর respective toggle দিতে হবে। Unique contact/number এবং message নিশ্চিত হলে কাজ করে। Android SIM call-এর ভেতরে generated voice পাঠানো সমর্থিত নয়।

## Build & test
Local native compilation + D8 + aapt2 + zipalign + signing সম্পন্ন হয়েছে। Gradle project ও GitHub Actions workflow অন্তর্ভুক্ত। Core test ও JUnit output docs-এ আছে। বাস্তব Android handset/emulator এই build environment-এ ছিল না; তাই আপনার ফোনে Control check ও app-specific compatibility এখনও যাচাই করতে হবে। Gemini/ChatGPT network calls ব্যক্তিগত API key/account ছাড়া এখানে চালানো হয়নি। 
