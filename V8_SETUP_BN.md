# MYRA 8.0.0 — CYBER TITANIUM ARMY
## ইনস্টল
- দেওয়া APK আগের V6/V7-এর একই debug certificate ও package ID দিয়ে sign করা। আগে ওই APK ইনস্টল থাকলে সাধারণত update করা যাবে; ভিন্ন certificate হলে Android update প্রত্যাখ্যান করবে।
- Settings → Voice intelligence-এ ব্যক্তিগত Gemini API key দিন। **Test API & native voice** চাপুন। এটি মাইক ব্যবহার করে না; সত্যিই Gemini থেকে PCM audio আসলে verified status দেখায়। যে কার্যকর model সেটিংসে দেখায়, Save করুন। 401/403 হলে key ও project access, 429 হলে quota, 1008 হলে provider setup rejection-এর বিস্তারিত দেখুন। API key অন্য কাউকে পাঠাবেন না।
- Live native audio-তে unsupported language/proactivity fields বাদ; automatic language detection, Bengali system instructions। optional Google Search ছাড়া retry এবং উপলব্ধ Live model পরীক্ষা করে। Free quota সীমিত; মডেলের availability নিশ্চিত নয়।
- API ব্যর্থ হলে backup speech একবার command শোনে (একটি system speech provider থাকতে হবে; সেটির internet ব্যবহার হতে পারে)। বাংলা বুঝতে না পারলে টাইপ করা native commands চালান; backup পূর্ণ AI conversation নয়।
- Phone control connected নিশ্চিত করুন। Android Settings → Accessibility → MYRA Direct Commands চালু করতে হবে। Battery restriction থাকলে MYRA-কে background-এ চলতে অনুমতি দিন। Offline wake model APK-তে অন্তর্ভুক্ত। Settings থেকে unpack/verify করুন এবং auto wake চালু করুন। Android screen locked থাকলে wake paused থাকে।
- Settings → Direct phone calls ও Explicit chat voice send চালু করে Grant contacts, calls & SMS permission দিন; Save। SMS অপারেটরের চার্জ হতে পারে, কিছু Android installer SEND_SMS grant সীমিত করতে পারে। জরুরি কল ডায়ালারে নিজে করুন।
## কমান্ড উদাহরণ
- মাইরা, ক্যাপকাট ওপেন করো; MT Manager ওপেন করো; ZIP To APK BUILD ওপেন করো — ফোনে থাকা launcher app label থেকে মিল খুঁজে।
- মাইরা, স্ক্রল ডাউন করো; এডিট অপশনে ক্লিক করে ওপেন করো; প্রথম ভিডিওটা প্লে করো; Robot tutorial নামের ভিডিওতে ক্লিক করো।
- মাইরা, সার্চ বক্সে বাংলা গান লিখে সার্চ করো।
- মাইরা, রবিকে মেসেজ পাঠাও: আমি আসছি — SMS, একটিমাত্র matching contact; Android sent ফলাফল (delivery receipt নয়)। ভুল বা অস্পষ্ট প্রাপক হলে পাঠাবে না।
- মাইরা, হোয়াটসঅ্যাপে রবিকে মেসেজ পাঠাও: আমি আসছি — matching contact number দিয়ে chat launch; chat header ও exact draft মিললে Send tap। UI-তে প্রাপক যাচাই করা না গেলে কিছু পাঠায় না।
- মাইরা, টেলিগ্রামে @exampleuser কে মেসেজ পাঠাও: হ্যালো — @username প্রকাশিত থাকলে যাচাই করে; না থাকলে নিরাপদভাবে থামবে। খোলা সমর্থিত চ্যাটে: এই চ্যাটে আমি আসছি লিখে পাঠাও।
- মাইরা, রবিকে কল দাও; মাইরা, কল রিসিভ করো — Android অনুমতি ও মোবাইল নেটওয়ার্কের উপর নির্ভর করে। SIM call চলাকালীন MYRA-এর মাইক pause; AI caller-এর সঙ্গে নিজে কথা বলতে পারবে না।
## সীমা
- Android Accessibility root/visible controls না দিলে (custom rendered canvas, protected screens, OEM restrictions), কোনো অ্যাপের কাজ শতভাগ সম্ভব নয়। নাম/শিরোনাম/প্রাপক অনিশ্চিত হলে জিজ্ঞেস বা থামে। Generic tap cannot bypass protected controls.
- Gemini native audio quality, real-time wake and background stability phone/OEM/network/model quota dependent. 30-minute optional proactive check-ins and unlock greeting থাকছে। বন্ধ স্ক্রিন/লক অবস্থায় wake স্থগিত। Permission মঞ্জুরি নিজে করতে হবে।
- SIM call audio injection বা অপর প্রান্তের audio capture সাধারণ অ্যাপের জন্য অনুমোদিত নয়। AI call conversation requires a dedicated VoIP/telephony service; included নয়।
## টেস্ট
Core parser checks, JUnit, Android SDK compile, APK signature verified। Actual third-party UI, Android SMS/calls, real Gemini account, wake word and physical handset integration test করা হয়নি। আগে Settings API audio test ও Control check করুন। Error হলে exact code/স্ক্রিনশট (API key ঢেকে) পাঠান।
