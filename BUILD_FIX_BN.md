# MYRA V4.0.1 — Build Fix & Premium Logo

## আগের এররের কারণ
লগে `android-actions/setup-android@v3` যখন `sdkmanager tools` চালায়, Google-এর অপসারিত "tools" প্যাকেজ না পাওয়ার কারণে exit code 1 আসে। Java compilation তখনও শুরু হয়নি। SDK license acceptance সফল ছিল এবং post-cleanup "BUILD SUCCESSFUL" আসল APK build নয়।

## নতুন GitHub Actions / CTA APK BUILD সেটআপ
1. এই নতুন ZIP-টি CTA APK BUILD-এ Import ZIP করুন, তারপর নতুন build দিন।
2. `.github/workflows/android.yml`-এ পুরোনো setup-android action বাদ দেওয়া হয়েছে এবং `tools/ensure-android-sdk.sh` যোগ হয়েছে। GitHub Ubuntu runner-এ SDK platform 35 ও build-tools 35.0.0 ইনস্টল থাকলে আর ডাউনলোড করবে না। অনুপস্থিত হলে শুধুমাত্র প্রয়োজনীয় দুটি package install করবে; পুরোনো tools package নয়।
3. নতুন লগে **Verify or install required Android SDK packages** দেখা উচিত। "Android platform 35 and build-tools 35.0.0 ready." দেখলে SDK setup সফল।
4. এরপর **Test and compile Android app** ও MYRA-debug artifact ধাপ চলবে।
5. যদি নতুন ZIP দেওয়ার পরও পুরোনো `Run android-actions/setup-android@v3` দেখা যায়, builder পুরোনো/নিজের workflow ব্যবহার করছে। সংশ্লিষ্ট GitHub repo-তে পুরোনো `.github/workflows/android.yml` প্রতিস্থাপন করে নতুন ফাইল এবং `tools/ensure-android-sdk.sh` push করুন, এরপর Actions → Build MYRA Android → Run workflow।
6. নতুন Titanum-Blue M লোগো launcher, adaptive icon, round icon এবং MYRA home header-এ আছে। 512px ব্যবহারযোগ্য লোগো docs/branding-এ আছে।

## পরীক্ষা
Original bug reproduces before app compile. Corrected SDK check was tested with both installed and missing-package paths (mock manager) and the official Android 35 SDK. All app Java source was compiled against actual Android 35 android.jar and real Vosk, JNA, OkHttp and Okio dependencies. AAPT2 compiled/linked Android resources; D8 created dex; zipalign and APK signature verification succeeded for a separately created debug APK. Full GitHub Actions pipeline was not run in your repository, and physical Android device runtime testing was not performed. The separate debug APK is signed with a newly generated test key: it may require uninstalling an older differently signed APK; save API key/preferences before uninstalling. Its offline Vosk model is not bundled and can be downloaded once in Settings. The GitHub build workflow attempts to bundle the model.
