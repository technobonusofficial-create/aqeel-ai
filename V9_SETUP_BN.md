# MYRA V9 — Control Engine
CYBER TITANIUM ARMY

## আপডেট ও API
আগের V6–V8 supplied APK-এর একই package ও debug certificate। V9 APK সরাসরি update করার চেষ্টা করুন। ভিন্ন certificate থাকলে Android update প্রত্যাখ্যান করবে। Key এবং settings আগের install data-তে থাকলে সেগুলো রেখে দেবে। Native Audio-এর জন্য Settings → Voice intelligence → Test API & native voice, তারপর Save। API quota ও provider access প্রয়োজন। Google/Android system speech backup একটি ফোন কমান্ড শোনে, পূর্ণ AI conversation নয়।

## প্রথমে Control check: বাস্তব ফোনে ত্রুটি আলাদা করুন
১. MYRA-এর Phone control → Connected দেখুন। Android Settings → Accessibility → MYRA Direct Commands একবার অনুমোদন করুন। Android-এর অনুমতি MYRA নিজে bypass করতে পারে না।
২. Control check খুলে Test app launch · Settings চাপুন। Android Settings সত্যিই সামনে এলে launcher route কাজ করছে। ফিরে MYRA-তে last window/status দেখুন। এই test Gemini ছাড়াও কাজ করে।
৩. Test scroll চাপুন: actual list movement পরিমাপ হয়।
৪. Test search চাপুন: exact text ও Search submission পরিমাপ হয়।
৫. Test video tap চাপুন: test card সত্যিই selected কি না দেখা হয়।
৬. এই চারটি test কাজ করলে voice route দিয়ে মাইরাকে ডাকুন। Voice route যদি কাজ না করে, API audio test এবং last voice route/status-এর screenshot দিন (key ঢেকে)।

## নতুন নিয়ন্ত্রণ ব্যবস্থা
* অ্যানিমি portrait overlay পুরোপুরি সরানো হয়েছে; অন্য অ্যাপ বা wallpaper-এ MYRA কোনো window তৈরি করবে না। অ্যাপের ভিতরে বিদ্যমান avatar থাকবে।
* আলাদা native command worker UI thread-কে বড় accessibility tree ও package lookup থেকে আলাদা রাখে। একটি serial queue, bounded retry, old command cancellation, local app index।
* সামনে MYRA থাকলে visible Activity থেকে explicit launcher intent, অন্য অ্যাপ থাকলে connected AccessibilityService থেকে launcher. foreground target না এলে একই app-এর জন্য সর্বোচ্চ একটি platform launcher retry, তারপর timeout। user অন্য app-এ গেলে জোর করে টেনে নেওয়া হবে না।
* installed launchable apps-এর নাম ও aliases matching; app না পাওয়া গেলে explicit open command-এ visible Home icon-এর exact label match চেষ্টা হয়। Android hidden shortcuts বা অদৃশ্য app names নিশ্চয়তা নেই।
* actual swipe gesture, visible target-এর bounds-এ tap, explicit relative-position tap. Android event থাকলে scroll verification, না থাকলে gesture completion আলাদা করে জানায়।
* app খুলে একটি search, tap বা scroll/media কাজ পরপর চালানোর route রয়েছে; নির্ভরযোগ্য foreground match ছাড়া পরের কাজ নয়।
* Gemini Live input transcript final event-এর deterministic command route। voice input স্থির এবং microphone-এ নীরবতা থাকলে শুধুমাত্র low-risk explicit navigation-এর bounded fallback. অসম্পূর্ণ transcript থেকে call/send নয়।
* Android 10-এ third-party editor search action exposed না হলে MYRA Voice Keyboard user-select করা যেতে পারে; এটি সরাসরি input field-তে Search action পাঠায়। 
* Proactive: activation/unlock greeting এবং check-in enabled হলে 5–60 মিনিটের interval (default 5 মিনিট), শুধু armed/unlocked অবস্থায়। API quota/network limit প্রযোজ্য। Stop assistant দিয়ে বন্ধ করা যায়।
 
## উদাহরণ
* মাইরা, টেলিগ্রাম অ্যাপটিতে ক্লিক করো।
* মাইরা, MT Manager ওপেন করো।
* মাইরা, ক্যাপকাট ওপেন করে টেমপ্লেট লিখে সার্চ করো।
* মাইরা, ক্যাপকাট ওপেন করে স্ক্রল ডাউন করো।
* মাইরা, প্রথম ভিডিওটা প্লে করো।
* মাইরা, স্ক্রিনের মাঝখানে ট্যাপ করো।
* মাইরা, এডিট অপশনে ক্লিক করো।
* মাইরা, সার্চ বক্সে বাংলা গান লিখে সার্চ করো।
* V8-এর direct call, SMS এবং verified chat send commands বহাল। সংশ্লিষ্ট Android runtime permission এবং explicit voice send/direct call switch দরকার।

## Android সীমাবদ্ধতা
প্রত্যেক অ্যাপের UI Accessibility tree প্রকাশ করে না, custom rendering ও system-protected screens ভিন্ন। Android permissions, keyguard, banking/password/payment এবং OS restrictions bypass করা হয় না। একটি সাধারণ APK সব Android/OEM/অ্যাপের প্রতিটি কাজ নির্ভুলভাবে করতে পারবে এমন নিশ্চয়তা নেই। Direct SIM call audio injection/AI conversation যোগ করা হয়নি; সাধারণ অ্যাপের এই ক্ষমতা নেই। হোমস্ক্রিনে wake support unlocked phone, mic foreground service ও battery/OEM policies-এর উপর নির্ভর করে। 

## যাচাই
140 core checks ও 40 JUnit tests, Android SDK-35 compilation, D8, APK signature এবং source ZIP integrity. Physical handset, Gemini account এবং actual third-party app UI-তে এই environment থেকে পরীক্ষা করা হয়নি। Control check-এর চারটি বাস্তব পরীক্ষার ফল প্রথমে দেখুন।
