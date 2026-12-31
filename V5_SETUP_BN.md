# MYRA 5.0.0 — Control update (CYBER TITANIUM ARMY)

## আগে Control check করুন
1. APK ইনস্টল করে MYRA খুলুন। আগের APK অন্য সাইনিং কী দিয়ে হলে Android update নেবে না। API key মনে রেখে আগের অ্যাপ আনইনস্টল করে ইনস্টল করুন। আনইনস্টল করলে আগের লোকাল সেটিংস ও মডেল মুছে যাবে।
2. হোমের Phone control স্ট্যাটাস ট্যাপ করুন → Open Android settings → Accessibility-তে MYRA Direct Commands → Allow/On। OPPO/ColorOS-এ Accessibility Additional settings-এর মধ্যে থাকতে পারে। এটি Android-এর একবারের অনুমতি, Gemini API key নয়।
3. MYRA-তে ফিরলে ● Phone control connected দেখুন। অনুমতি আছে কিন্তু সংযোগ না থাকলে Android Accessibility-তে MYRA বন্ধ করে আবার চালু করুন। Battery settings-এ MYRA-কে background activity/auto launch অনুমতি দিন (ফোনে থাকলে)।
4. Connected স্ট্যাটাস বা Settings → Run real control check খুলুন। Test scroll ও Test search চাপুন। প্রথমটির বাস্তব ScrollView position বদলালে Scroll verified, দ্বিতীয়টির লেখা ও Search action হলে Search verified দেখাবে। এটি Gemini ছাড়াই চলে। যদি একটিও ব্যর্থ হয়, ওই check-এর স্ক্রিনশট নিন।
5. Settings-এ Gemini API key, আগে ব্যবহার করা কাজের Live model ও voice দিন। Microphone permission, default assistant, Wake model, Save & activate। এই APK-তে official offline wake model যুক্ত আছে; প্রথমবার অ্যাপ local extraction করবে। সম্পন্ন না হলে Install offline wake model চাপুন।
6. Android 10-এ ইনপুট ফিল্ড লেখা গেলেও Search action না হলে Settings → Enable MYRA Voice Keyboard → Select keyboard → MYRA Voice Keyboard নির্বাচন করুন। পরে নিজস্ব কিবোর্ডে ফিরে যেতে পারবেন।
7. YouTube বা অন্য অ্যাপ খুলুন। MYRA-র foreground service চালু থাকতে হবে; wake mode-এ হলে “Myra” বলে একবার অপেক্ষা করে সংযুক্ত হলে কমান্ড দিন। অ্যাপের হোম স্ক্রিনে বসে অন্য অ্যাপের স্ক্রল সম্ভব নয়; ওই অ্যাপ খুলতে হবে।

## কমান্ড
- মাইরা, একটু স্ক্রল ডাউন করে দাও।
- আরও স্ক্রোল আপ করে দাও।
- ফুল স্ক্রল ডাউন করো। (সর্বোচ্চ চারটি swipe)
- ইউটিউবে গিয়ে বাংলা গান লিখে সার্চ দাও।
- এই অ্যাপের মধ্যে প্রযুক্তি সার্চ করে দাও।
- Spotify অ্যাপে jazz লিখে সার্চ দাও।
- সার্চ বার খুলে দাও।
- এখানে Hello লিখে দাও।
- টেলিগ্রাম ওপেন করো।
- রবিকে কল দাও। (সঠিক ও একটিমাত্র contact/number; Direct calls ও Android permission লাগতে পারে)
- হোয়াটসঅ্যাপে রবিকে মেসেজ পাঠাও: আমি আসছি। (নাম একটিমাত্র contact-এর সঙ্গে মেলাতে হবে; নম্বর ব্যবহার করা যায়। খোলা draft-এ প্রাপক যাচাই করুন; তারপর বলুন মেসেজ পাঠাও।)
- টেলিগ্রাম @username: হ্যালো। (সঠিক Telegram username, তারপর draft এবং send)
- এই চ্যাটে আমি আসছি লিখে পাঠাও। (সমর্থিত খোলা চ্যাটে এক নির্দেশে লেখা ও Send; Settings → Explicit chat voice send আগে চালু করবেন। পাঠানোর আগে ঠিক চ্যাটটি খুলুন।)

## সীমা
Android নিজে Accessibility, microphone, default assistant, contacts, call, optional keyboard নির্বাচন ইত্যাদি নিয়ন্ত্রণ করে। স্বয়ংক্রিয়ভাবে অনুমতি চালু বা সুরক্ষিত স্ক্রিন নিয়ন্ত্রণ করা সম্ভব নয়। তৃতীয় পক্ষের অ্যাপ UI ও keyboard ভিন্ন হওয়ায় search/typing/send সব অ্যাপে নিশ্চিত নয়। Gesture callback মানে gesture delivery, নির্দিষ্ট feed scroll হওয়ার নিশ্চয়তা নয়। Control check নিজের টেস্ট স্ক্রিনে প্রকৃত অবস্থান ও submission যাচাই করে। Screen share/Camera অনুমতি আলাদা। ফোন লক বা force-stop, battery restrictions, অন্য অ্যাপের mic ব্যবহার wake বন্ধ করতে পারে। Gemini Live voice-এর মান, latency, availability ও quota provider-এর ওপর নির্ভরশীল। Avatar 2.5D animated original image, প্রকৃত মানুষের অনুভূতি নয়।

## Build
JDK 17, Android SDK 35, Gradle 8.9, AGP 8.7.3। GitHub Actions workflow পুরোনো sdkmanager tools ইনস্টল করে না।
bash tools/verify-core.sh এবং gradle --no-daemon testDebugUnitTest assembleDebug --stacktrace।
নতুন signed debug APK-এর signing key পুরোনো APK-এর মতো না হলে reinstall করতে হবে। Release distribution নিজের স্থায়ী keystore দিয়ে সাইন করুন।
