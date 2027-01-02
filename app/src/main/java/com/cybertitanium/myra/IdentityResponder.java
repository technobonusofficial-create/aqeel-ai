package com.cybertitanium.myra;

import android.content.Context;
import java.util.regex.Pattern;

/**
 * Explicit local intent handler for:
 * 1) User's own saved profile name ("আমার নাম কী?", "What is my name?", etc.)
 * 2) Assistant's own name (using separated persistent assistantName, default "Akil")
 * 3) Developer/creator identity ("তোমাকে কে তৈরি করেছে?", "Who made you?", etc.)
 * Runs purely locally and never exposes profile/biography details to external cloud APIs.
 */
final class IdentityResponder {
    static final String KEY_ENABLED = "identity_enabled";
    static final String KEY_MODE = "identity_mode"; // "full" or "short"
    static final String KEY_SPEAK_BIO = "identity_speak_bio";
    static final String KEY_CUSTOM_BIO = "identity_custom_bio";

    static final String BENGALI_RESPONSE =
            "আরে বাহ! আমার ডেভেলপার কে, সেটা জানতে চান? \uD83D\uDE04\n\n"
                    + "আমাকে তৈরি করেছেন মোহাম্মদ আকিল আখতার (Mohammad Akil Akhtar)।\n\n"
                    + "তিনি পশ্চিমবঙ্গের উত্তর দিনাজপুর জেলার ছোট্ট একটি গ্রাম বাজার গাঁওয়ের ছেলে। তাঁর আব্বুর নাম মোহাম্মদ আজিজ।\n\n"
                    + "ছোট্ট গ্রাম, কিন্তু স্বপ্নটা অনেক বড়! প্রযুক্তির প্রতি ভালোবাসা আর নতুন কিছু করার ইচ্ছা থেকেই তিনি আমাকে তৈরি করেছেন।\n\n"
                    + "আমার নাম Akil AI। আমি তাঁর তৈরি একটি স্মার্ট AI অ্যাসিস্ট্যান্ট।\n\n"
                    + "আর একটা কথা, আমি তো শুধু একটা সফটওয়্যার! সমগ্র জগতের সৃষ্টিকর্তা একমাত্র মহান আল্লাহ। \uD83E\uDD0D\n\n"
                    + "আমার ডেভেলপারের জন্য দোয়া করবেন, আল্লাহ যেন তাঁকে আরও জ্ঞান, সফলতা ও বরকত দান করেন। আমিন।\n\n"
                    + "Made with passion by Mohammad Akil Akhtar.";

    static final String BENGALI_SHORT =
            "আমাকে তৈরি করেছেন মোহাম্মদ আকিল আখতার (Mohammad Akil Akhtar)। আমার নাম Akil AI — AQEEL AI ভয়েস অ্যাসিস্ট্যান্ট। Made with passion by Mohammad Akil Akhtar.";

    static final String ENGLISH_RESPONSE =
            "Oh, nice! You want to know who my developer is? \uD83D\uDE04\n\n"
                    + "I was created by Mohammad Akil Akhtar.\n\n"
                    + "He is from Bazar Gaon, a small village in the Uttar Dinajpur district of West Bengal, India. His father's name is Mohammad Aziz.\n\n"
                    + "A small village, yet a very big dream! His passion for technology and desire to build new things inspired him to create me.\n\n"
                    + "My name is Akil AI. I am a smart AI assistant created by him.\n\n"
                    + "And one more thing — I am only software! The Creator of the entire universe is Almighty Allah alone. \uD83E\uDD0D\n\n"
                    + "Please pray for my developer that Allah grants him even more knowledge, success, and blessings. Ameen.\n\n"
                    + "Made with passion by Mohammad Akil Akhtar.";

    static final String ENGLISH_SHORT =
            "I was created by Mohammad Akil Akhtar. I am Akil AI (AQEEL AI), a smart voice assistant built with passion by Mohammad Akil Akhtar.";

    static final String HINDI_RESPONSE =
            "अरे वाह! आप जानना चाहते हैं कि मेरा डेवलपर कौन है? \uD83D\uDE04\n\n"
                    + "मुझे मोहम्मद अकील अख्तर (Mohammad Akil Akhtar) ने बनाया है।\n\n"
                    + "वह पश्चिम बंगाल के उत्तर दिनाजपुर जिले के एक छोटे से गाँव बाजार गाँव के रहने वाले हैं। उनके अब्बू का नाम मोहम्मद अज़ीज़ है।\n\n"
                    + "छोटा गाँव, लेकिन सपना बहुत बड़ा! तकनीक के प्रति लगाव और कुछ नया बनाने की चाहत से ही उन्होंने मुझे तैयार किया है।\n\n"
                    + "मेरा नाम Akil AI है। मैं उनके द्वारा बनाया गया एक स्मार्ट AI असिस्टेंट हूँ।\n\n"
                    + "और एक बात, मैं तो सिर्फ एक सॉफ्टवेयर हूँ! पूरी कायनात के पैदा करने वाले सिर्फ महान अल्लाह हैं। \uD83E\uDD0D\n\n"
                    + "मेरे डेवलपर के लिए दुआ कीजिएगा कि अल्लाह उन्हें और अधिक ज्ञान, सफलता और बरकत दे। आमीन।\n\n"
                    + "Made with passion by Mohammad Akil Akhtar.";

    static final String HINDI_SHORT =
            "मुझे मोहम्मद अकील अख्तर (Mohammad Akil Akhtar) ने बनाया है। मेरा नाम Akil AI (AQEEL AI) है।";

    static final String HINGLISH_RESPONSE =
            "Are wah! Aap jaanna chahte hain ki mera developer kaun hai? \uD83D\uDE04\n\n"
                    + "Mujhe Mohammad Akil Akhtar ne banaya hai.\n\n"
                    + "Woh West Bengal ke Uttar Dinajpur district ke ek chhote se gaon Bazar Gaon ke rehne wale hain. Unke abbu ka naam Mohammad Aziz hai.\n\n"
                    + "Chhota gaon, lekin sapna bahut bada! Technology ke prati passion aur kuch naya banane ki chahat se hi unhone mujhe banaya hai.\n\n"
                    + "Mera naam Akil AI hai. Main unke dwara banaya gaya ek smart AI assistant hoon.\n\n"
                    + "Aur ek baat, main toh sirf ek software hoon! Poori duniya ke Creator sirf Almighty Allah hain. \uD83E\uDD0D\n\n"
                    + "Mere developer ke liye dua kijiyega, Allah unhe aur zyada ilm, kamyabi aur barkat ata farmaye. Ameen.\n\n"
                    + "Made with passion by Mohammad Akil Akhtar.";

    static final String HINGLISH_SHORT =
            "Mujhe Mohammad Akil Akhtar ne banaya hai. Mera naam Akil AI (AQEEL AI) hai.";

    private static final Pattern USER_NAME_BN = Pattern.compile(
            "(?is)^(?:(?:hey|hello|হ্যালো|হেলো)\\s+)?(?:(?:aqeel|akil|আকিল)[,، ]+)?(?:আমার নাম (?:কী|কি|টা কী|টা কি)|আমাকে কি নামে চেনো|আমি কে)[?।! ]*$");
    private static final Pattern USER_NAME_EN = Pattern.compile(
            "(?is)^(?:(?:hey|hello)\\s+)?(?:(?:aqeel|akil)[, ]+)?(?:what(?:'?s| is) my name|tell me my name|do you know my name|who am i)[?!. ]*$");
    private static final Pattern USER_NAME_HI = Pattern.compile(
            "(?is)^(?:मेरा नाम क्या है|मैं कौन हूँ)[?।! ]*$");
    private static final Pattern USER_NAME_HINGLISH = Pattern.compile(
            "(?is)^(?:(?:hey|hello)\\s+)?(?:(?:aqeel|akil)[, ]+)?(?:mera naam kya hai|main kaun hoon|mera naam batao)[?!. ]*$");

    private static final Pattern ASSIST_NAME_BN = Pattern.compile(
            "(?is)^(?:(?:hey|hello|হ্যালো|হেলো)\\s+)?(?:(?:aqeel|akil|আকিল)[,، ]+)?(?:তোমার নাম (?:কী|কি)|আপনার নাম (?:কী|কি)|তুমি কে|আপনি কে)[?।! ]*$");
    private static final Pattern ASSIST_NAME_BN_LATIN = Pattern.compile(
            "(?is)^(?:(?:hey|hello)\\s+)?(?:(?:aqeel|akil)[, ]+)?(?:tumi ke|tomar naam ki|tumar nam ki|tumi k)[?!. ]*$");
    private static final Pattern ASSIST_NAME_EN = Pattern.compile(
            "(?is)^(?:(?:hey|hello)\\s+)?(?:(?:aqeel|akil)[, ]+)?(?:what(?:'?s| is) your name|who are you|tell me your name)[?!. ]*$");
    private static final Pattern ASSIST_NAME_HI = Pattern.compile(
            "(?is)^(?:तुम्हारा नाम क्या है|आपका नाम क्या है|तुम कौन हो)[?।! ]*$");
    private static final Pattern ASSIST_NAME_HINGLISH = Pattern.compile(
            "(?is)^(?:(?:hey|hello)\\s+)?(?:(?:aqeel|akil)[, ]+)?(?:tumhara naam kya hai|aapka naam kya hai|tum kaun ho)[?!. ]*$");

    private static final Pattern BN_IDENTITY = Pattern.compile(
            "(?is)(?:তোমাকে|তুমারে|আপনাকে|আকিল(?:কে)?|এআই(?:কে)?).*?(?:কে বানিয়েছে|কে বানিয়েছে|কে বানালো|কে বানাইছে|কে তৈরি করেছে|কে তৈরি করলো|কে ডেভেলপ করেছে|কার তৈরি)"
                    + "|(?:কে তোমাকে|কে তুমারে).*?(?:বানিয়েছে|বানিয়েছে|বানালো|তৈরি করেছে|ডেভেলপ করেছে)"
                    + "|(?:তোমার|আপনার|aqeel ai(?:'?র| এর)?|akil ai(?:'?র| এর)?).*?(?:ডেভেলপার কে|মালিক কে|নির্মাতা কে|প্রতিষ্ঠাতা কে|ওনার কে|বানিয়েছে কে|তৈরি করেছে কে)"
                    + "|^(?:ডেভেলপার কে|তোমার ডেভেলপার কে|কে তোমাকে বানিয়েছে|কে তৈরি করেছে)[?।! ]*$");

    private static final Pattern EN_IDENTITY = Pattern.compile(
            "(?is)(?:who (?:made|created|built|developed|invented|designed|owns) (?:you|aqeel|aqeel ai|akil|akil ai|this app)"
                    + "|who is (?:your|aqeel(?:'?s)?|akil(?:'?s)?) (?:developer|creator|maker|owner|founder|author)"
                    + "|tell me about (?:your|the) (?:developer|creator|owner))");

    private static final Pattern HI_IDENTITY = Pattern.compile(
            "(?is)(?:तुम्हें|आपको|इसे).*?(?:किसने बनाया|किसने तैयार किया|किसने डेवलप किया)"
                    + "|(?:तुम्हारा|आपका).*?(?:डेवलपर कौन|मालिक कौन|निर्माता कौन)");

    private static final Pattern HINGLISH_IDENTITY = Pattern.compile(
            "(?is)(?:tumhe|tujhe|aapko|aqeel ko|akil ko).*?(?:kisne banaya|kisne create kiya|kisne develop kiya)"
                    + "|(?:tumhara|tera|aapka).*?(?:developer kaun|owner kaun|creator kaun|malik kaun)");

    static boolean isUserNameQuestion(String raw) {
        if (raw == null) return false;
        String s = raw.trim();
        if (s.isEmpty() || s.length() > 140) return false;
        return USER_NAME_BN.matcher(s).find()
                || USER_NAME_EN.matcher(s).find()
                || USER_NAME_HI.matcher(s).find()
                || USER_NAME_HINGLISH.matcher(s).find();
    }

    static boolean isAssistantNameQuestion(String raw) {
        if (raw == null) return false;
        String s = raw.trim();
        if (s.isEmpty() || s.length() > 140) return false;
        return ASSIST_NAME_BN.matcher(s).find()
                || ASSIST_NAME_BN_LATIN.matcher(s).find()
                || ASSIST_NAME_EN.matcher(s).find()
                || ASSIST_NAME_HI.matcher(s).find()
                || ASSIST_NAME_HINGLISH.matcher(s).find();
    }

    static boolean isIdentityQuestion(String raw) {
        if (raw == null) return false;
        String s = raw.trim();
        if (s.isEmpty() || s.length() > 220) return false;
        return isUserNameQuestion(s)
                || isAssistantNameQuestion(s)
                || isDeveloperQuestion(s);
    }

    static boolean isDeveloperQuestion(String raw) {
        if (raw == null) return false;
        String s = raw.trim();
        if (s.isEmpty() || s.length() > 220) return false;
        return BN_IDENTITY.matcher(s).find()
                || EN_IDENTITY.matcher(s).find()
                || HI_IDENTITY.matcher(s).find()
                || HINGLISH_IDENTITY.matcher(s).find();
    }

    static String match(String raw) {
        return match(null, raw, false, "", ProfileStore.DEFAULT_ASSISTANT_NAME, PersonalityMode.MODE_PRO, PersonalityMode.DEFAULT_GF_NAME);
    }

    static String match(Context c, String raw) {
        Prefs p = c == null ? null : new Prefs(c);
        String prof = c == null ? "" : ProfileStore.rawDisplayName(c);
        String asst = c == null ? ProfileStore.DEFAULT_ASSISTANT_NAME : ProfileStore.assistantName(c);
        String mode = p == null ? PersonalityMode.MODE_PRO : PersonalityMode.activeId(p);
        String gf = p == null ? PersonalityMode.DEFAULT_GF_NAME : PersonalityMode.gfName(p);
        return match(c, raw, false, prof, asst, mode, gf);
    }

    static String speechReply(Context c, String raw) {
        Prefs p = c == null ? null : new Prefs(c);
        String prof = c == null ? "" : ProfileStore.rawDisplayName(c);
        String asst = c == null ? ProfileStore.DEFAULT_ASSISTANT_NAME : ProfileStore.assistantName(c);
        String mode = p == null ? PersonalityMode.MODE_PRO : PersonalityMode.activeId(p);
        String gf = p == null ? PersonalityMode.DEFAULT_GF_NAME : PersonalityMode.gfName(p);
        return match(c, raw, true, prof, asst, mode, gf);
    }

    /** Pure JVM overload for deterministic unit tests without Android Context. */
    static String matchWithProfiles(String raw, String profileName, String assistantName) {
        return match(null, raw, false,
                profileName == null ? "" : profileName.trim(),
                (assistantName == null || assistantName.trim().isEmpty())
                        ? ProfileStore.DEFAULT_ASSISTANT_NAME : assistantName.trim(),
                PersonalityMode.MODE_PRO,
                PersonalityMode.DEFAULT_GF_NAME);
    }

    static String matchWithProfilesAndMode(String raw, String profileName, String assistantName, String modeId) {
        return matchWithProfilesAndMode(raw, profileName, assistantName, modeId, PersonalityMode.DEFAULT_GF_NAME);
    }

    static String matchWithProfilesAndMode(String raw, String profileName, String assistantName, String modeId, String customGfName) {
        return match(null, raw, false,
                profileName == null ? "" : profileName.trim(),
                (assistantName == null || assistantName.trim().isEmpty())
                        ? ProfileStore.DEFAULT_ASSISTANT_NAME : assistantName.trim(),
                PersonalityMode.resolveId(modeId),
                PersonalityMode.sanitizeGfName(customGfName));
    }

    private static String match(Context c, String raw, boolean forSpeech, String profileName, String assistantName, String modeId, String customGfName) {
        if (raw == null) return null;
        String s = raw.trim();
        if (s.isEmpty()) return null;

        if (isUserNameQuestion(s)) {
            return answerUserName(s, profileName);
        }
        if (isAssistantNameQuestion(s)) {
            return answerAssistantName(s, assistantName, modeId, customGfName);
        }
        if (!isDeveloperQuestion(s)) return null;

        boolean enabled = true, shortMode = false, speakBio = true;
        String custom = "";
        if (c != null) {
            Prefs p = new Prefs(c);
            enabled = p.p.getBoolean(KEY_ENABLED, true);
            if (!enabled) return null;
            shortMode = "short".equals(p.get(KEY_MODE, "full"));
            speakBio = p.p.getBoolean(KEY_SPEAK_BIO, true);
            custom = p.get(KEY_CUSTOM_BIO, "").trim();
        }
        if (forSpeech && !speakBio) shortMode = true;

        if (!custom.isEmpty() && !shortMode) return applyAssistantName(custom, assistantName);
        if (BN_IDENTITY.matcher(s).find() || s.matches("(?s).*[\\u0980-\\u09FF].*")) {
            if (c != null && !shortMode) return PersonalityMode.CREATOR_INTRO_BN;
            return applyAssistantName(shortMode ? BENGALI_SHORT : BENGALI_RESPONSE, assistantName);
        }
        if (HI_IDENTITY.matcher(s).find() || s.matches("(?s).*[\\u0900-\\u097F].*")) {
            return applyAssistantName(shortMode ? HINDI_SHORT : HINDI_RESPONSE, assistantName);
        }
        if (HINGLISH_IDENTITY.matcher(s).find()) {
            return applyAssistantName(shortMode ? HINGLISH_SHORT : HINGLISH_RESPONSE, assistantName);
        }
        return applyAssistantName(shortMode ? ENGLISH_SHORT : ENGLISH_RESPONSE, assistantName);
    }

    private static String answerUserName(String s, String profileName) {
        boolean hasName = profileName != null && !profileName.isEmpty();
        if (USER_NAME_BN.matcher(s).find() || s.matches("(?s).*[\\u0980-\\u09FF].*")) {
            return hasName
                    ? "আপনার নাম " + profileName + "।"
                    : "আপনার নাম এখনো সেট করা হয়নি। আপনার নাম কী বলুন, অথবা Settings → প্রোফাইলে গিয়ে সেভ করুন।";
        }
        if (USER_NAME_HI.matcher(s).find() || s.matches("(?s).*[\\u0900-\\u097F].*")) {
            return hasName
                    ? "आपका नाम " + profileName + " है।"
                    : "आपका नाम अभी सेट नहीं है। कृपया Settings में प्रोफ़ाइल खोलकर अपना नाम सेव करें।";
        }
        if (USER_NAME_HINGLISH.matcher(s).find()) {
            return hasName
                    ? "Aapka naam " + profileName + " hai."
                    : "Aapka naam abhi set nahi hai. Kripya Settings me Profile kholkar apna naam save karein.";
        }
        return hasName
                ? "Your name is " + profileName + "."
                : "Your profile name isn't set yet. What should I call you, or you can save it in Settings → Profile?";
    }

    private static String answerAssistantName(String s, String assistantName, String modeId, String customGfName) {
        if (PersonalityMode.MODE_GF.equals(modeId)) {
            String gf = PersonalityMode.sanitizeGfName(customGfName);
            if (ASSIST_NAME_BN.matcher(s).find() || ASSIST_NAME_BN_LATIN.matcher(s).find()
                    || s.matches("(?s).*[\\u0980-\\u09FF].*")) {
                return "আমার নাম " + gf + "! তুমি ভুলে গেলে নাকি? ❤️";
            }
            if (ASSIST_NAME_HI.matcher(s).find() || s.matches("(?s).*[\\u0900-\\u097F].*")) {
                return "मेरा नाम " + gf + " है! भूल गए क्या? ❤️";
            }
            if (ASSIST_NAME_HINGLISH.matcher(s).find()) {
                return "Mera naam " + gf + " hai! Bhool gaye kya? ❤️";
            }
            return "My name is " + gf + "! Right here for you ❤️";
        }
        String name = (assistantName == null || assistantName.isEmpty())
                ? ProfileStore.DEFAULT_ASSISTANT_NAME : assistantName;
        if (ASSIST_NAME_BN.matcher(s).find() || ASSIST_NAME_BN_LATIN.matcher(s).find()
                || s.matches("(?s).*[\\u0980-\\u09FF].*")) {
            return "আমার নাম " + name + " — AQEEL AI ভয়েস অ্যাসিস্ট্যান্ট। আমাকে তৈরি করেছেন মোহাম্মদ আকিল আখতার।";
        }
        if (ASSIST_NAME_HI.matcher(s).find() || s.matches("(?s).*[\\u0900-\\u097F].*")) {
            return "मेरा नाम " + name + " है — AQEEL AI वॉइस असिस्टेंट। मुझे मोहम्मद अकील अख्तर ने बनाया है।";
        }
        if (ASSIST_NAME_HINGLISH.matcher(s).find()) {
            return "Mera naam " + name + " hai — AQEEL AI voice assistant. Mujhe Mohammad Akil Akhtar ne banaya hai.";
        }
        return "My name is " + name + ", your AQEEL AI voice assistant created by Mohammad Akil Akhtar.";
    }

    private static String applyAssistantName(String text, String assistantName) {
        if (assistantName == null || assistantName.isEmpty() || ProfileStore.DEFAULT_ASSISTANT_NAME.equals(assistantName)) {
            return text;
        }
        return text.replace("Akil AI", assistantName + " AI");
    }

    static String speechLocaleHint(String text) {
        if (text == null) return "en";
        if (text.matches("(?s).*[\\u0980-\\u09FF].*")) return "bn";
        if (text.matches("(?s).*[\\u0900-\\u097F].*")) return "hi";
        return "en";
    }
}
