# MYRA V11.0.0 — App Access & Control
CYBER TITANIUM ARMY | com.cybertitanium.myra | Android 8.0+ | versionCode 12

## আপডেটের আগে
V10-এর স্ক্রল ইঞ্জিন বজায় রাখা হয়েছে। V11 APK নতুন development signing key দিয়ে সাইন করা হয়েছে, কারণ পুরনো private signing key এই workspace-এ নেই এবং পুরনো APK থেকে সেটি বের করা সম্ভব নয়। একই package ID-তে ভিন্ন signature থাকলে Android পুরনো install-এর ওপর update গ্রহণ করবে না। আগে নিজের API key ও প্রয়োজনীয় settings নিরাপদে রাখুন। জরুরি data backup ছাড়া পুরনো অ্যাপ uninstall করবেন না। আপনার নিজের আগের signing key থাকলে source সেই key দিয়ে build করে update করতে পারবেন। নতুন V11 development key আলাদা private file; public repository বা source ZIP-তে দেবেন না। Development key production release-এর জন্য ব্যবহার করবেন না।

## একবার সেটআপ
1. MYRA খুলে Settings → Connect Android Accessibility → MYRA Direct Commands enable করুন। Android restricted settings দেখালে নিজে app info থেকে Android-এর অনুমোদিত flow ব্যবহার করুন।
2. Settings → Background access & projects → All installed apps · Access center। 
3. Android Accessibility ও Android Notification Access বাটন দিয়ে প্রকৃত OS অনুমতিগুলো দেখুন। দুই ধরনের অনুমতি এক নয়।
4. Control toggle = ব্যবহারকারীর স্পষ্ট নির্দেশে সামনে দৃশ্যমান UI-তে কাজ করার MYRA policy। Alerts toggle = ঐ app-এর সক্রিয় notification preview স্থানীয়ভাবে পড়ার opt-in। Enable eligible control বা Select eligible alerts চাপলে নির্বাচিত অবস্থাগুলো আলাদা করে Save and verify access চাপুন। Saved & verified সংখ্যা এবং OS connection state যাচাই করুন। তালিকায় protected app দেখা যেতে পারে কিন্তু তার policy enable করা যাবে না।
5. Settings → Explicit chat voice send চালু করলে নির্দিষ্ট user-requested message/post-এর verified Send action করা যাবে। Contacts/Call/SMS আলাদা runtime permission।
6. Settings → Run real control check: Scroll down, Scroll up, Search, Video tap, launch। MYRA voice model test আগের মতো। Gemini Live-এর জন্য আপনার বৈধ API key ও quota দরকার।
7. Android 10-এ Search/typing-এর জন্য প্রয়োজন হলে MYRA Voice Keyboard manually enable/select করুন।

## নতুন নাম ধরে ট্যাপ
"মাইরা, সেটিংস আইকনে ট্যাপ করো"
"মাইরা, চ্যাটস এ ট্যাপ করো"
"মাইরা, রিলস বাটনে ক্লিক করো"
"মাইরা, Messenger খুলে Chats এ ট্যাপ করো"
"মাইরা, Messenger খুলে Chats এ ট্যাপ করো তারপর Search এ ট্যাপ করো তারপর রহিম লিখো"
Bangla/English aliases, visible node text, description/hint, Android resource ID, token boundary, unique candidate এবং clickable/physical action fallback। বর্তমানে app সামনে থাকলে আবার launch করে screen reset করা হয় না। Multiple equally plausible targets হলে কাজ বন্ধ। Canvas, custom-drawn label, secure screen বা inaccessible UI-তে name match নাও হতে পারে; তখন "উপরে ডানে ট্যাপ করো" এর মতো নির্দিষ্ট screen position ব্যবহার করুন।

## নির্দিষ্ট মেসেজ/পোস্ট
"মাইরা, মেসেঞ্জারে রহিমকে মেসেজ পাঠাও: হ্যালো, কেমন আছো?"
"মাইরা, টেলিগ্রামের আমার খবর চ্যানেলে পোস্ট করো: নতুন আপডেট!"
"মাইরা, এই চ্যানেলে পোস্ট করো: আজকের নতুন ভিডিও প্রকাশ হয়েছে।"
Messenger/Telegram-এর installed, supported visible UI দরকার। নামটি unique search result হতে হবে; তারপর একই recipient/chat header এবং exact message composer verify করা হয়। Telegram channel-এর ক্ষেত্রে broadcast editor শনাক্ত করা প্রয়োজন। @username screen-এ দেখা না গেলে automatic send নাও হতে পারে; সঠিক channel সামনে খুলে current channel command দিন। অন্য draft overwrite হয় না। স্পষ্ট Send/Post action accepted হলে notification, delivery guaranteed নয়। অ্যাপ বদলালে বা ফোন lock হলে কাজ বন্ধ। App workflows model-generated arbitrary actions নয়; user-stated 2–6 explicit tap/type/scroll steps। Payment, security permissions, passwords, purchases, destructive or ambiguous actions করা হয় না।

## App status ও প্রকৃত background
"মাইরা, সব অ্যাপের আপডেট বলো" — opted-in সক্রিয় notification-এর count; Play Store update inventory বা সমস্ত hidden app data নয়।
"মাইরা, ChatGPT অ্যাপে এখন কী চলছে" — সামনে থাকলে visible controls ও installed version; background থাকলে opted-in notification status।
"মাইরা, ChatGPT দিয়ে একটা গেম প্রজেক্ট তৈরি করো" — app সামনে খুলে generated prompt Send করার চেষ্টা, observed response evidence পেলে status।
"মাইরা, Gemini দিয়ে একটা গেম প্রজেক্ট তৈরি করো" — Gemini app সামনে খুলে prompt send; response complete automatic যাচাই নয়।
"মাইরা, Gemini API দিয়ে ব্যাকগ্রাউন্ডে একটা গেম প্রজেক্ট তৈরি করো" — Android JobScheduler + configured Gemini text API key; app সামনে আনার দরকার নেই। API result ready হলে notification; Background access -> Project workspace থেকে output।
"মাইরা, project status" — task inventory। UI workflow-এর ধাপ accepted, Send accepted, API response ready আলাদা status।

Android app sandbox অন্য অ্যাপের নিজস্ব private storage/permissions/hide করা screen পড়তে দেয় না। Accessibility কেবল বর্তমান interactable windows-এ কাজ করে। App-এর ভেতরের UI কাজ করতে হলে target app দৃশ্যমান হতে হবে; MYRA assistant service শুরু করতে পারে, তবে ফোন অন্য কাজে ব্যবহার করলে workflow বন্ধ হতে পারে। API-supported jobs আসল background-এ চলতে পারে (network, API quota, system scheduler restrictions সাপেক্ষে)। কোনো blanket permission bypass বা root প্রয়োজন নয়।

## Privacy
App notification previews local RAM-এ সীমিত; sensitive-looking তথ্য বাদ যায়। User-এর explicit app status local speech/display-এ; private content Gemini tool output-এ পাঠানো হয় না। App access toggle বন্ধ করলে সেই app-এর UI automation / notification collection বন্ধ। ব্যবহারকারী Android settings থেকে অনুমতি revoke করতে পারেন। No hidden screen monitoring.

## Verification
Host Java source compilation, SDK35 resource link/D8, ZIP alignment and APK signing যাচাই। 171 core checks, 40 existing JUnit test cases. বাস্তব handset বা emulator উপলব্ধ ছিল না; Messenger/Telegram/ChatGPT/Gemini-এর live UI, ASR, notification listener, posting ও background API job হাতে পরীক্ষা বাকি। ফলাফল পেতে সঠিক app UI version, login, device settings, internet এবং user permissions প্রয়োজন।
