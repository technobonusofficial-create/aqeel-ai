package com.cybertitanium.myra;

import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Explicit local intent handler for developer/creator identity questions.
 * Returns the owner-approved Bengali response verbatim (or localized equivalents)
 * without sending biography details to external cloud APIs.
 */
final class IdentityResponder {
    static final String BENGALI_RESPONSE =
            "আরে বাহ! আমার ডেভেলপার কে, সেটা জানতে চান? \uD83D\uDE04\n\n"
                    + "আমাকে তৈরি করেছেন মোহাম্মদ আকিল আখতার (Mohammad Akil Akhtar)।\n\n"
                    + "তিনি পশ্চিমবঙ্গের উত্তর দিনাজপুর জেলার ছোট্ট একটি গ্রাম বাজার গাঁওয়ের ছেলে। তাঁর আব্বুর নাম মোহাম্মদ আজিজ।\n\n"
                    + "ছোট্ট গ্রাম, কিন্তু স্বপ্নটা অনেক বড়! প্রযুক্তির প্রতি ভালোবাসা আর নতুন কিছু করার ইচ্ছা থেকেই তিনি আমাকে তৈরি করেছেন।\n\n"
                    + "আমার নাম Akil AI। আমি তাঁর তৈরি একটি স্মার্ট AI অ্যাসিস্ট্যান্ট।\n\n"
                    + "আর একটা কথা, আমি তো শুধু একটা সফটওয়্যার! সমগ্র জগতের সৃষ্টিকর্তা একমাত্র মহান আল্লাহ। \uD83E\uDD0D\n\n"
                    + "আমার ডেভেলপারের জন্য দোয়া করবেন, আল্লাহ যেন তাঁকে আরও জ্ঞান, সফলতা ও বরকত দান করেন। আমিন।\n\n"
                    + "Made with passion by Mohammad Akil Akhtar.";

    static final String ENGLISH_RESPONSE =
            "Oh, nice! You want to know who my developer is? \uD83D\uDE04\n\n"
                    + "I was created by Mohammad Akil Akhtar.\n\n"
                    + "He is from Bazar Gaon, a small village in the Uttar Dinajpur district of West Bengal, India. His father's name is Mohammad Aziz.\n\n"
                    + "A small village, yet a very big dream! His passion for technology and desire to build new things inspired him to create me.\n\n"
                    + "My name is Akil AI. I am a smart AI assistant created by him.\n\n"
                    + "And one more thing — I am only software! The Creator of the entire universe is Almighty Allah alone. \uD83E\uDD0D\n\n"
                    + "Please pray for my developer that Allah grants him even more knowledge, success, and blessings. Ameen.\n\n"
                    + "Made with passion by Mohammad Akil Akhtar.";

    static final String HINDI_RESPONSE =
            "अरे वाह! आप जानना चाहते हैं कि मेरा डेवलपर कौन है? \uD83D\uDE04\n\n"
                    + "मुझे मोहम्मद अकील अख्तर (Mohammad Akil Akhtar) ने बनाया है।\n\n"
                    + "वह पश्चिम बंगाल के उत्तर दिनाजपुर जिले के एक छोटे से गाँव बाजार गाँव के रहने वाले हैं। उनके अब्बू का नाम मोहम्मद अज़ीज़ है।\n\n"
                    + "छोटा गाँव, लेकिन सपना बहुत बड़ा! तकनीक के प्रति लगाव और कुछ नया बनाने की चाहत से ही उन्होंने मुझे तैयार किया है।\n\n"
                    + "मेरा नाम Akil AI है। मैं उनके द्वारा बनाया गया एक स्मार्ट AI असिस्टेंट हूँ।\n\n"
                    + "और एक बात, मैं तो सिर्फ एक सॉफ्टवेयर हूँ! पूरी कायनात के पैदा करने वाले सिर्फ महान अल्लाह हैं। \uD83E\uDD0D\n\n"
                    + "मेरे डेवलपर के लिए दुआ कीजिएगा कि अल्लाह उन्हें और अधिक ज्ञान, सफलता और बरकत दे। आमीन।\n\n"
                    + "Made with passion by Mohammad Akil Akhtar.";

    static final String HINGLISH_RESPONSE =
            "Are wah! Aap jaanna chahte hain ki mera developer kaun hai? \uD83D\uDE04\n\n"
                    + "Mujhe Mohammad Akil Akhtar ne banaya hai.\n\n"
                    + "Woh West Bengal ke Uttar Dinajpur district ke ek chhote se gaon Bazar Gaon ke rehne wale hain. Unke abbu ka naam Mohammad Aziz hai.\n\n"
                    + "Chhota gaon, lekin sapna bahut bada! Technology ke prati passion aur kuch naya banane ki chahat se hi unhone mujhe banaya hai.\n\n"
                    + "Mera naam Akil AI hai. Main unke dwara banaya gaya ek smart AI assistant hoon.\n\n"
                    + "Aur ek baat, main toh sirf ek software hoon! Poori duniya ke Creator sirf Almighty Allah hain. \uD83E\uDD0D\n\n"
                    + "Mere developer ke liye dua kijiyega, Allah unhe aur zyada ilm, kamyabi aur barkat ata farmaye. Ameen.\n\n"
                    + "Made with passion by Mohammad Akil Akhtar.";

    private static final Pattern BN_IDENTITY = Pattern.compile(
            "(?is).*(?:তোমাকে|তুমারে|আপনাকে|আকিল(?:কে)?|এআই(?:কে)?).*(?:কে বানিয়েছে|কে বানিয়েছে|কে বানালো|কে বানাইছে|কে তৈরি করেছে|কে তৈরি করলো|কে ডেভেলপ করেছে|কার তৈরি)"
                    + "|.*(?:কে তোমাকে|কে তুমারে).*(?:বানিয়েছে|বানিয়েছে|বানালো|তৈরি করেছে|ডেভেলপ করেছে)"
                    + "|.*(?:তোমার|আপনার|aqeel ai(?:'?র| এর)?|akil ai(?:'?র| এর)?).*(?:ডেভেলপার কে|মালিক কে|নির্মাতা কে|প্রতিষ্ঠাতা কে|ওনার কে|বানিয়েছে কে|তৈরি করেছে কে)"
                    + "|^(?:ডেভেলপার কে|তোমার ডেভেলপার কে|কে তোমাকে বানিয়েছে|কে তৈরি করেছে)[?।! ]*$");

    private static final Pattern EN_IDENTITY = Pattern.compile(
            "(?is).*(?:who (?:made|created|built|developed|invented|designed|owns) (?:you|aqeel|aqeel ai|akil|akil ai|this app)"
                    + "|who is (?:your|aqeel(?:'?s)?|akil(?:'?s)?) (?:developer|creator|maker|owner|founder|author)"
                    + "|tell me about (?:your|the) (?:developer|creator|owner)).*");

    private static final Pattern HI_IDENTITY = Pattern.compile(
            "(?is).*(?:तुम्हें|आपको|इसे).*(?:किसने बनाया|किसने तैयार किया|किसने डेवलप किया)"
                    + "|.*(?:तुम्हारा|आपका).*(?:डेवलपर कौन|मालिक कौन|निर्माता कौन).*");

    private static final Pattern HINGLISH_IDENTITY = Pattern.compile(
            "(?is).*(?:tumhe|tujhe|aapko|aqeel ko|akil ko).*(?:kisne banaya|kisne create kiya|kisne develop kiya)"
                    + "|.*(?:tumhara|tera|aapka).*(?:developer kaun|owner kaun|creator kaun|malik kaun).*");

    static boolean isIdentityQuestion(String raw) {
        if (raw == null) return false;
        String s = raw.trim();
        if (s.isEmpty() || s.length() > 220) return false;
        return BN_IDENTITY.matcher(s).matches()
                || EN_IDENTITY.matcher(s).matches()
                || HI_IDENTITY.matcher(s).matches()
                || HINGLISH_IDENTITY.matcher(s).matches();
    }

    static String match(String raw) {
        if (!isIdentityQuestion(raw)) return null;
        String s = raw.trim();
        if (BN_IDENTITY.matcher(s).matches() || s.matches(".*[\\u0980-\\u09FF].*")) {
            return BENGALI_RESPONSE;
        }
        if (HI_IDENTITY.matcher(s).matches() || s.matches(".*[\\u0900-\\u097F].*")) {
            return HINDI_RESPONSE;
        }
        if (HINGLISH_IDENTITY.matcher(s).matches()) {
            return HINGLISH_RESPONSE;
        }
        return ENGLISH_RESPONSE;
    }

    static String speechLocaleHint(String text) {
        if (text == null) return "en";
        if (text.matches("(?s).*[\\u0980-\\u09FF].*")) return "bn";
        if (text.matches("(?s).*[\\u0900-\\u097F].*")) return "hi";
        return "en";
    }
}
