# MYRA 6.0.0 — Voice, video ও app-control update

## ইনস্টল ও setup
- নতুন APK-টি আলাদা debug key দিয়ে সাইন করা হয়েছে। Android update না নিলে পুরোনো API key এবং প্রয়োজনীয় সেটিংস সংরক্ষণ করে V5 আনইনস্টল করে V6 ইনস্টল করুন। আনইনস্টলে স্থানীয় সেটিংস ও tasks মুছে যায়।
- MYRA খুলে Phone control → Accessibility → MYRA Direct Commands চালু করুন। Connected status দেখুন। Control check-এ Test scroll, Test search, Test video tap আছে। এগুলো আপনার ফোনেই বাস্তব UI movement, text submission এবং test video click যাচাই করবে।
- Settings-এ আপনার Gemini Live API key ও আগে কার্যকর model/voice রাখুন। Microphone, notification, contact/call (প্রয়োজন হলে) এবং default-assistant permission নিজে দিন।
- Listen for “Myra” চালু রাখুন। Vosk model APK-তে আছে; প্রথমবার local extraction হতে সময় লাগতে পারে। অ্যাপ খুলে একবার foreground listening service চালু করুন। পরে অন্য অ্যাপে থেকেও Myra + command একসঙ্গে বলুন। স্বল্প pre-roll (সর্বোচ্চ প্রায় 1.4s) ও wake-এর পরের audio (সর্বোচ্চ 8s) RAM-এ ধরে Gemini Live-এ পাঠানো হয়। অডিও ফাইলে রাখা হয় না। মাইক ব্যবহারের Android notification থাকবে। ফোন লক থাকলে wake বন্ধ। OS force-stop, battery optimization বা অন্য app-এর microphone ব্যবহারে service বন্ধ হতে পারে।
- Settings → Re-arm after phone restart চালু করলে Android 8–10-এ boot-এর পরে service re-arm চেষ্টা করবে; নতুন Android-এ notification ট্যাপ করে পুনরায় চালু করতে হবে। OPPO/ColorOS battery settings থেকে MYRA-র background activity/auto-launch অনুমতি থাকলে চালু করুন।

## সার্চ
“মাইরা, তুমি ইউটিউবে গিয়ে বাংলা গান লিখে সার্চ করো, ঠিক আছে”
শুধু “বাংলা গান” query হিসেবে ব্যবহারের নতুন boundary cleanup রয়েছে। নির্দিষ্ট query উদ্ধৃত করে বললে সেটি অক্ষুণ্ণ রাখা হয়। অস্পষ্ট বা একাধিক কথায় ভুল query অনুমান করার বদলে আবার নির্দিষ্ট করে বলুন।

## ভিডিও
- প্রথম ভিডিওটা প্লে করো।
- দ্বিতীয় ভিডিওতে ক্লিক করো।
- [ভিডিও শিরোনাম] ভিডিওটা চালাও।
- ভিডিও পজ করো / ভিডিওটা প্লে করো।
- ভিডিও শেষ হলে পরের ভিডিও চালাও।
- প্রতি ৩০ সেকেন্ডে পরের ভিডিও চালাও।
- অটো স্ক্রল বন্ধ করো।

শেষ-ভিত্তিক Auto next-এর জন্য Settings → Media playback access → Android Notification access-এ MYRA Allow করতে হবে। Android-এর এই grant notification access-ও দিতে পারে; MYRA notification text পড়ে/সংরক্ষণ/পাঠায় না, কেবল active playback-এর তথ্য ব্যবহার করে। এটি YouTube Shorts, Reels, TikTok-এর সমর্থিত অ্যাপে best effort। অনেক অ্যাপ video duration/position প্রকাশ করে না; তখন end mode কাজ করবে না। নির্দিষ্ট সময়ের mode শেষ হওয়া শনাক্ত করে না, শুধু ঘোষিত interval-এ একটি swipe করে।
Auto next সর্বোচ্চ 20 swipe বা 15 মিনিট। অন্য app/window-তে গেলে, ফোন lock হলে, permission বন্ধ হলে, অন্য device command বা stop command এলে বন্ধ হয়। একই video loop/near-end pause signal থেকে boundary বোঝার চেষ্টা হয়; প্রতিটি অ্যাপের playback আচরণ এক নয়।

## অ্যাপ ও দৃশ্যমান বাটন
- “ক্যাপকাট”, “ChatGPT”, “Spotify” বা installed app-এর সঠিক display name।
- “ক্যাপকাট ওপেন করে New project চাপো”।
- “Text বাটনে ক্লিক করো”, “Effects চাপো”।
Exact visible label বা unique matching video node দরকার। একাধিক মিল থাকলে নির্দিষ্ট করে বলুন। সুরক্ষিত screen, payment, permission, account changes, password বা অনুমতি bypass সমর্থিত নয়। সম্পূর্ণ autonomous CapCut edit, সব app-এর inaccessible canvas বা অস্পষ্ট coordinate click সমর্থিত নয়।

## ChatGPT/Gemini prompt
“ChatGPT-তে ছবি বানাও: একটি নীল রোবট”
“Gemini-তে প্রম্পট পাঠাও: তোমার নির্দিষ্ট prompt”
সংশ্লিষ্ট app install ও login থাকতে হবে। শুধু সেই app-এর unique composer শনাক্ত করা গেলে prompt বসিয়ে exact text verify করে Send চাপবে। পুরোনো draft overwrite করবে না। Image generation সেই third-party app-এর capability, quota এবং UI-এর ওপর নির্ভরশীল। Send নিশ্চিত না হলে prompt প্রস্তুত থাকবে; নিজে Send চাপুন।

## মানবসদৃশ কথোপকথন
MYRA-র পরিচয়: আমাকে তৈরি করেছে সাইবার টাইটানিয়াম আর্মি। স্বাভাবিক বাংলাদেশি বাংলা, আবেগপূর্ণ voice, humor, proactive greet ও check-in বহাল। MYRA বাস্তব মানুষ নয়, ভুয়া খাবার বা শারীরিক অবস্থান দাবি করে না। API/voice provider settings-এ স্পষ্ট থাকে।

## Build
JDK 17, Gradle 8.9, AGP 8.7.3, compile/target SDK 35 min SDK 26।
bash tools/verify-core.sh; gradle --no-daemon testDebugUnitTest assembleDebug --stacktrace।
V5-এর সংশোধিত SDK workflow ও Vosk model bundled আছে।
