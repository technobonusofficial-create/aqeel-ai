# MYRA V7 · Background Companion
CYBER TITANIUM ARMY — Android 8+ (min API 26; target 35)

## ১. আপডেট ও একবার সেটআপ
- সরবরাহ করা V6 APK-এর একই package এবং একই development signing certificate দিয়ে V7 APK তৈরি। V6-এর ওপর V7 ইনস্টল করুন। নিজে অন্য key দিয়ে V6 build করে থাকলে Android আপডেট প্রত্যাখ্যান করতে পারে; API key ও গুরুত্বপূর্ণ তথ্য আগে সংরক্ষণ না করে uninstall করবেন না।
- আপডেটের পরে MYRA একবার খুলুন। Settings → Voice intelligence-এ আগের Gemini API key, model, voice রেখে দিন।
- Settings → Connect Android Accessibility → MYRA Direct Commands একবার Android-এ Allow করুন। হোমে Phone control connected সবুজ দেখাবে।
- Settings → Listen for “Myra” এবং Animated MYRA overlay চালু করুন। Save & activate চাপুন। মাইক্রোফোন অনুমতি দিন।
- Android default assistant settings-এ MYRA বেছে নিন (ঐচ্ছিক fallback invocation)।
- Android ব্যাটারি সেটিংসে MYRA-র background activity অনুমোদিত রাখুন। OPPO/ColorOS-এ Battery / App battery management / Auto launch নামগুলো সংস্করণ অনুযায়ী আলাদা হতে পারে। Force stop করবেন না।
- Settings-এ API credential সম্পাদনার সময় voice session বন্ধ থাকে; Save & activate করে হোমে ফিরলে আবার চালু হয়।

## ২. অফলাইন মডেল
এই APK-তেই অফিসিয়াল Vosk small English model ZIP আছে (একবার unpack ~68 MB; নিরাপদ installation-এর জন্য অন্তত 100 MB ফাঁকা internal storage)। Settings-এর Install / retry offline wake model চাপলে শতাংশ দেখা যাবে। Ready হলে বাটন Verify installed offline model হবে। আবার ডাউনলোডের প্রয়োজন নেই। Source থেকে asset বাদ দিয়ে build করলে official HTTPS URL fallback ব্যবহৃত হয়।
এটি শুধু wake word শনাক্ত করে (Myra/Mira/Hello Myra)। পূর্ণ বাংলা কথোপকথন বা সব কথার offline recognition model নয়; Gemini Live-এর জন্য internet, API key ও quota প্রয়োজন। Picovoice বা company email প্রয়োজন নেই।

## ৩. হোম স্ক্রিন overlay
MYRA-র service notification/armed status চালু থাকলে অন্য অ্যাপ বা launcher-এ “মাইরা” বলুন। Existing original rendered anime portrait transparent blue glow নিয়ে সাময়িকভাবে ভেসে ওঠে। একই 2.5D mesh-এ hair sway, blink, head move ও actual played audio amplitude-চালিত mouth animation। এটি পূর্ণ rigged 3D model বা phoneme-accurate lip sync নয়। Overlay touch আটকায় না; app control শুরু হলে বা 7–12 সেকেন্ডের মধ্যে hide হয়। MYRA-র নিজের main/settings screen-এ overlay দেখানো হয় না। ফোন locked হলে বন্ধ হয়।
উচ্চারণ, ঘরের আওয়াজ এবং OEM background limits-এর কারণে wake word সব সময় শনাক্ত হবে এমন নিশ্চয়তা নেই। ফোনের Home Assistant gesture দিয়ে default MYRA সহায়ক হিসেবেও ডাকতে পারেন।

## ৪. টেস্ট ও সমস্যা বের করা
- Settings / ⋯ → Phone control check। Test scroll, Test search, Test video tap চালান। Scroll-এর actual pixels, Search-এর exact field ও submission, video card selection check হয়। এগুলো Gemini ছাড়াই স্থানীয় Android engine পরীক্ষা করে।
- Voice status line-এ “Voice · ...” বা “Voice tool · ...” route দেখুন। Phone control check-এ voice active থাকলে বলুন “মাইরা, প্রথম ভিডিওটা প্লে করো”।
- Voice work না করলে কিন্তু local test pass করলে সমস্যা voice transcription/session/command recognition দিকে। দুইটিই fail হলে Android Accessibility/keyboard permission/service পরীক্ষা করুন।
- Android 10-এ কিছু অ্যাপ/keyboard-এর Search/Enter action exposed নয়। Settings → Enable MYRA Voice Keyboard, Select keyboard; এরপর search test আবার দিন। আপনার পূর্বের keyboard-এ ফিরে যেতে keyboard picker ব্যবহার করুন। MYRA keyboard typed contents সংগ্রহ করে না।
- Settings → Installed apps & voice aliases। যেকোনো launchable installed app-র তালিকা থেকে অ্যাপ বেছে নিজের বাংলা voice alias লিখে Save করতে পারবেন। যেমন ZIP To APK BUILD = “জিপ বিল্ড”; BONGORA TV = “বঙ্গোরা টিভি”। একই alias দুই অ্যাপে ব্যবহার করবেন না।
- Chrome home-screen link/shortcut, work-profile apps, duplicates/cloned apps সবসময় normal launchable package হিসাবে দৃশ্যমান নাও হতে পারে।

## ৫. উদাহরণ
- মাইরা, জিপ টু এপিকে বিল্ড ওপেন করো।
- মাইরা, টেলিবট ক্রিয়েটর ওপেন করো।
- মাইরা, স্ক্রল করে নিচে যাও।
- মাইরা, স্ক্রলটা উপরে করো।
- মাইরা, সার্চ আইকনে ক্লিক করো।
- মাইরা, সার্চ অপশনে ক্লিক করে বাংলা গান লিখে সার্চ করো।
- মাইরা, Robot tutorial নামের ভিডিওতে ক্লিক করো।
- মাইরা, প্রথম ভিডিওটা প্লে করো।
- মাইরা, ভিডিওটা প্লে করে দাও।
- মাইরা, ভিডিও শেষ হলে পরের ভিডিও চালাও। (সমর্থিত media session থাকলে)
- মাইরা, প্রতি ৩০ সেকেন্ডে পরের ভিডিও চালাও।
- মাইরা, অটো স্ক্রল বন্ধ করো।
সফল native command-এ “অনুমোদন বাটন/অনুরোধ পাঠানো হয়েছে” বলে নতুন AI turn পাঠানোর ব্যবস্থা বাদ। ব্যর্থ কাজের বাস্তব status অ্যাপ বা assistant notification-এ দেখানো হয়।

## ৬. সীমা ও যাচাই
ভিডিও ও search-এ অ্যাপের visible UI nodes/সমর্থিত media session দরকার। কোনো raw screenshot থেকে অসীম সম্ভাব্য সব apps-এর controls অনুমান করা হয় না। Password, payment, protected screen, permission grant এবং ফোন unlock স্বয়ংক্রিয়ভাবে করা হয় না। Camera/screen sharing-এর নিজস্ব system permission অপরিবর্তিত। Wake detection ফোন lock/force stop/OS mic restriction/OEM battery restrictions-এ থামতে পারে। V7 actual OPPO handset বা ব্যক্তিগত Gemini key দিয়ে end-to-end পরীক্ষা করা হয়নি।

APK: SDK API35 AAPT2 → ECJ Java compile → D8 → zipalign → APK Signature v2/v3 সহ build এবং package যাচাই। সরবরাহ করা V6 APK-এর certificate একই। Source-এ Gradle configuration ও GitHub Actions workflow রয়েছে; এই পরিবেশে পূর্ণ Gradle workflow চালানো হয়নি। 108 core regression checks (docs/V7_CORE_TESTS.txt) pure Java parser, transcript fallback, alias, media tracker, mesh movement, mouth meter।
