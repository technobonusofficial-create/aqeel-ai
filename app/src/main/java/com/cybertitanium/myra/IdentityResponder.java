package com.cybertitanium.myra;

import android.content.Context;
import java.util.regex.Pattern;

/**
 * Explicit local intent handler for developer/creator identity questions.
 * Supports full scripted response, short mode, editable custom bio, and opt-out/speech toggle
 * without sending biography details to external cloud services.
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

    static boolean isIdentityQuestion(String raw) {
        if (raw == null) return false;
        String s = raw.trim();
        if (s.isEmpty() || s.length() > 220) return false;
        return BN_IDENTITY.matcher(s).find()
                || EN_IDENTITY.matcher(s).find()
                || HI_IDENTITY.matcher(s).find()
                || HINGLISH_IDENTITY.matcher(s).find();
    }

    static String match(String raw) {
        return match(null, raw, false);
    }

    static String match(Context c, String raw) {
        return match(c, raw, false);
    }

    static String speechReply(Context c, String raw) {
        return match(c, raw, true);
    }

    private static String match(Context c, String raw, boolean forSpeech) {
        if (!isIdentityQuestion(raw)) return null;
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

        String s = raw.trim();
        if (!custom.isEmpty() && !shortMode) return custom;
        if (BN_IDENTITY.matcher(s).find() || s.matches("(?s).*[\\u0980-\\u09FF].*")) {
            return shortMode ? BENGALI_SHORT : BENGALI_RESPONSE;
        }
        if (HI_IDENTITY.matcher(s).find() || s.matches("(?s).*[\\u0900-\\u097F].*")) {
            return shortMode ? HINDI_SHORT : HINDI_RESPONSE;
        }
        if (HINGLISH_IDENTITY.matcher(s).find()) {
            return shortMode ? HINGLISH_SHORT : HINGLISH_RESPONSE;
        }
        return shortMode ? ENGLISH_SHORT : ENGLISH_RESPONSE;
    }

    static String speechLocaleHint(String text) {
        if (text == null) return "en";
        if (text.matches("(?s).*[\\u0980-\\u09FF].*")) return "bn";
        if (text.matches("(?s).*[\\u0900-\\u097F].*")) return "hi";
        return "en";
    }
}
