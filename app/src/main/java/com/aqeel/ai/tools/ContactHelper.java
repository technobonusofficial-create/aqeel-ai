package com.aqeel.ai.tools;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.provider.ContactsContract;
import com.aqeel.ai.PhoneActions;
import java.text.Normalizer;
import java.util.*;

/**
 * Phonetic Bangla/Hinglish-to-English contact resolution helper.
 * Enables spoken queries like "বাবা", "আব্বু", "রাহুল", "সানি", or "ভাই"
 * to match English-saved phonebook contacts cleanly.
 */
public final class ContactHelper {
    public static final class Match {
        public final String displayName;
        public final String number;
        public final int score;

        public Match(String displayName, String number, int score) {
            this.displayName = displayName;
            this.number = number;
            this.score = score;
        }
    }

    private static final String[][] ALIAS_GROUPS = {
            {"আব্বু", "আব্বা", "বাবা", "বাপ", "abbu", "abba", "baba", "dad", "daddy", "father", "papa", "pa"},
            {"আম্মু", "আম্মা", "মা", "মাম্মি", "ammu", "amma", "ma", "maa", "mom", "mommy", "mother", "mummy"},
            {"ভাই", "ভাইয়া", "ভাইয়া", "দাদা", "ভাইজান", "bhai", "bhaiya", "dada", "bro", "brother"},
            {"বোন", "আপু", "দিদি", "আপা", "bon", "apu", "didi", "apa", "sis", "sister"},
            {"আকিল", "আকীল", "আকিল ভাই", "aqeel", "akil"},
            {"বস", "boss"},
            {"রাহুল", "rahul"},
            {"রবি", "robi", "rabi", "roby"},
            {"সানি", "sani", "sunny"},
            {"আবির", "abir"},
            {"রহিম", "rahim", "rohim"},
            {"করিম", "karim", "korim"},
            {"সাকিব", "sakib", "shakib"},
            {"তামিম", "tamim"},
            {"তানভীর", "তানভির", "tanvir", "tanveer"},
            {"আরিফ", "arif"},
            {"সোহেল", "sohel"},
            {"সুমন", "sumon", "suman"},
            {"ইমরান", "imran"},
            {"ফাহিম", "fahim"},
            {"নাদিম", "nadim", "nadeem"},
            {"হাসান", "hasan", "hassan"},
            {"সাগর", "sagor", "sagar"},
            {"নাজমুল", "najmul", "nazmul"},
            {"রাকিব", "rakib", "raqib"}
    };

    private static final Map<String, List<String>> ALIAS_MAP = buildAliasMap();

    private ContactHelper() {}

    private static Map<String, List<String>> buildAliasMap() {
        Map<String, List<String>> map = new HashMap<>();
        for (String[] group : ALIAS_GROUPS) {
            List<String> normalized = new ArrayList<>(group.length);
            for (String item : group) {
                normalized.add(item.toLowerCase(Locale.ROOT).trim());
            }
            for (String key : normalized) {
                map.put(key, normalized);
            }
        }
        return map;
    }

    public static Match findBestMatch(Context context, String rawQuery) {
        if (context == null || rawQuery == null) return null;
        if (context.checkSelfPermission(Manifest.permission.READ_CONTACTS) != PackageManager.PERMISSION_GRANTED) {
            return null;
        }
        String cleaned = cleanQuery(rawQuery);
        if (cleaned.isEmpty()) return null;

        Match best = null;
        try (Cursor cursor = context.getContentResolver().query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                new String[]{
                        ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                        ContactsContract.CommonDataKinds.Phone.NUMBER
                },
                null, null, null)) {
            if (cursor == null) return null;
            while (cursor.moveToNext()) {
                String name = cursor.getString(0);
                String num = cursor.getString(1);
                if (name == null || num == null) continue;
                String cleanNum = PhoneActions.asciiDigits(num).replaceAll("[^+0-9]", "");
                if (cleanNum.replaceAll("[^0-9]", "").length() < 3) continue;

                int score = scoreNameMatch(cleaned, name);
                if (score >= 65 && (best == null || score > best.score)) {
                    best = new Match(name.trim(), cleanNum, score);
                    if (score == 100) break;
                }
            }
        } catch (Exception ignored) {}
        return best;
    }

    public static String cleanQuery(String raw) {
        if (raw == null) return "";
        String s = PhoneActions.asciiDigits(raw).trim()
                .replaceFirst("(?i)\\s+(?:নম্বরে|নাম্বারে|কে|এর কাছে|number)$", "")
                .trim();
        if (s.length() > 3 && (s.endsWith("কে") || s.endsWith("ের"))) {
            String stripped = s.substring(0, s.length() - 2).trim();
            if (!stripped.isEmpty()) s = stripped;
        } else if (s.length() > 3 && s.endsWith("র") && hasBangla(s)) {
            // Avoid stripping essential ending 'র' like আবির/সাগর unless alias matches original first
            if (ALIAS_MAP.containsKey(s.toLowerCase(Locale.ROOT))) return s;
        }
        return s;
    }

    public static List<String> expandPhoneticVariants(String rawQuery) {
        String cleaned = cleanQuery(rawQuery);
        LinkedHashSet<String> variants = new LinkedHashSet<>();
        if (cleaned.isEmpty()) return Collections.emptyList();

        String low = cleaned.toLowerCase(Locale.ROOT);
        variants.add(low);

        List<String> directAlias = ALIAS_MAP.get(low);
        if (directAlias != null) variants.addAll(directAlias);

        // Split multi-word queries (e.g. "আবির ভাই" -> "abir bhai" + token aliases)
        String[] words = low.split("\\s+");
        if (words.length > 1) {
            StringBuilder rebuilt = new StringBuilder();
            for (String w : words) {
                List<String> a = ALIAS_MAP.get(w);
                String rep = (a != null && !a.isEmpty()) ? pickLatin(a, transliterateBangla(w)) : transliterateBangla(w);
                if (rebuilt.length() > 0) rebuilt.append(' ');
                rebuilt.append(rep);
            }
            variants.add(rebuilt.toString());
        }

        if (hasBangla(low)) {
            String latin = transliterateBangla(low);
            if (!latin.isEmpty()) {
                variants.add(latin);
                variants.add(latin.replace("ph", "f").replace("sh", "s").replace("bh", "b").replace("v", "b"));
            }
        }
        return new ArrayList<>(variants);
    }

    private static String pickLatin(List<String> group, String fallback) {
        for (String s : group) {
            if (!hasBangla(s)) return s;
        }
        return fallback;
    }

    public static int scoreNameMatch(String rawQuery, String contactDisplayName) {
        if (rawQuery == null || contactDisplayName == null) return 0;
        String targetRaw = contactDisplayName.trim().toLowerCase(Locale.ROOT);
        if (targetRaw.isEmpty()) return 0;
        String targetNorm = stripNonAlnum(transliterateBangla(targetRaw));
        String targetSkel = phoneticSkeleton(targetRaw);
        String[] targetTokens = targetRaw.split("[\\s._-]+");

        int best = 0;
        for (String variant : expandPhoneticVariants(rawQuery)) {
            if (variant.equalsIgnoreCase(targetRaw)) return 100;
            String vNorm = stripNonAlnum(hasBangla(variant) ? transliterateBangla(variant) : variant);
            if (vNorm.isEmpty()) continue;

            if (vNorm.equals(targetNorm)) best = Math.max(best, 98);

            // Word/token match (e.g. "রাহুল" -> "Rahul Das" or "বাবা" -> "Dad Home")
            for (String tok : targetTokens) {
                String tokNorm = stripNonAlnum(hasBangla(tok) ? transliterateBangla(tok) : tok);
                if (tokNorm.isEmpty()) continue;
                if (vNorm.equals(tokNorm)) {
                    best = Math.max(best, 92);
                } else if (tokNorm.startsWith(vNorm) && vNorm.length() >= 3) {
                    best = Math.max(best, 84);
                } else {
                    String vSkel = phoneticSkeleton(variant);
                    String tSkel = phoneticSkeleton(tok);
                    if (!vSkel.isEmpty() && vSkel.equals(tSkel) && vSkel.length() >= 2) {
                        best = Math.max(best, 82);
                    } else if (vNorm.length() >= 4 && tokNorm.length() >= 4) {
                        int d = editDistance(vNorm, tokNorm);
                        if (d <= 1) best = Math.max(best, 78);
                        else if (vNorm.length() >= 6 && d == 2) best = Math.max(best, 68);
                    }
                    if (!vSkel.isEmpty() && !tSkel.isEmpty() && vSkel.length() >= 3 && tSkel.length() >= 3) {
                        int sd = editDistance(vSkel, tSkel);
                        if (sd <= 1) best = Math.max(best, 72);
                    }
                }
            }

            if (targetNorm.contains(vNorm) && vNorm.length() >= 3) {
                best = Math.max(best, 80);
            } else if (!targetSkel.isEmpty() && targetSkel.equals(phoneticSkeleton(variant)) && targetSkel.length() >= 2) {
                best = Math.max(best, 76);
            }
        }
        return best;
    }

    /** General Bangla-to-Latin phonetic transliteration for arbitrary spoken names. */
    public static String transliterateBangla(String input) {
        if (input == null || input.isEmpty()) return "";
        if (!hasBangla(input)) return input.toLowerCase(Locale.ROOT);
        String nfc = Normalizer.normalize(input, Normalizer.Form.NFC);

        StringBuilder out = new StringBuilder(nfc.length() * 2);
        int len = nfc.length();
        for (int i = 0; i < len; i++) {
            char ch = nfc.charAt(i);
            char next = (i + 1 < len) ? nfc.charAt(i + 1) : '\0';
            if (ch == ' ') {
                out.append(' ');
                continue;
            }
            if (ch == '\u09CD' || ch == '\u09BC') { // Hasant / Nukta
                continue;
            }
            String mapped = mapBanglaChar(ch);
            if (mapped == null) {
                if (Character.isLetterOrDigit(ch)) out.append(Character.toLowerCase(ch));
                continue;
            }
            out.append(mapped);
            // Insert inherent vowel 'a' between consonants if next is another consonant and not final
            if (isBanglaConsonant(ch) && i + 1 < len && isBanglaConsonant(next)) {
                out.append('a');
            }
        }
        return out.toString();
    }

    private static String phoneticSkeleton(String raw) {
        String lat = hasBangla(raw) ? transliterateBangla(raw) : raw.toLowerCase(Locale.ROOT);
        String norm = lat
                .replace("ph", "f")
                .replace("bh", "b")
                .replace("v", "b")
                .replace("sh", "s")
                .replace("ch", "c")
                .replace("kh", "k")
                .replace("gh", "g")
                .replace("th", "t")
                .replace("dh", "d")
                .replace("ee", "i")
                .replace("oo", "u")
                .replace("ou", "o")
                .replace("w", "o")
                .replace("z", "j")
                .replace("q", "k")
                .replaceAll("[^a-z0-9]", "");
        if (norm.isEmpty()) return "";
        StringBuilder sb = new StringBuilder();
        char prev = '\0';
        for (int i = 0; i < norm.length(); i++) {
            char c = norm.charAt(i);
            if (c == prev) continue;
            prev = c;
            if (i == 0 || "aeiou".indexOf(c) < 0) sb.append(c);
        }
        return sb.toString();
    }

    private static String mapBanglaChar(char c) {
        switch (c) {
            case 'অ': return "o";
            case 'আ': case 'া': return "a";
            case 'ই': case 'ঈ': case 'ি': case 'ী': return "i";
            case 'উ': case 'ঊ': case 'ু': case 'ূ': return "u";
            case 'এ': case 'ে': return "e";
            case 'ঐ': case 'ৈ': return "oi";
            case 'ও': case 'ো': return "o";
            case 'ঔ': case 'ৌ': return "ou";
            case 'ঋ': case 'ৃ': return "ri";
            case 'ক': return "k";
            case 'খ': return "kh";
            case 'গ': return "g";
            case 'ঘ': return "gh";
            case 'ঙ': case 'ং': return "ng";
            case 'চ': return "ch";
            case 'ছ': return "ch";
            case 'জ': case 'য': return "j";
            case 'ঝ': return "jh";
            case 'ঞ': return "n";
            case 'ট': case 'ত': case 'ৎ': return "t";
            case 'ঠ': case 'থ': return "th";
            case 'ড': case 'দ': return "d";
            case 'ঢ': case 'ধ': return "dh";
            case 'ণ': case 'ন': return "n";
            case 'প': return "p";
            case 'ফ': return "f";
            case 'ব': return "b";
            case 'ভ': return "bh";
            case 'ম': return "m";
            case 'র': case '\u09DC': case '\u09DD': return "r";
            case 'ল': return "l";
            case 'শ': case 'ষ': return "sh";
            case 'স': return "s";
            case 'হ': return "h";
            case '\u09DF': return "y";
            default: return null;
        }
    }

    private static boolean isBanglaConsonant(char c) {
        return (c >= 'ক' && c <= 'হ') || c == '\u09DC' || c == '\u09DD' || c == '\u09DF';
    }

    private static boolean hasBangla(String s) {
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c >= '\u0980' && c <= '\u09FF') return true;
        }
        return false;
    }

    private static String stripNonAlnum(String s) {
        return s == null ? "" : s.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9\\p{IsBengali}]", "");
    }

    private static int editDistance(String a, String b) {
        int m = a.length(), n = b.length();
        int[] prev = new int[n + 1], cur = new int[n + 1];
        for (int j = 0; j <= n; j++) prev[j] = j;
        for (int i = 1; i <= m; i++) {
            cur[0] = i;
            for (int j = 1; j <= n; j++) {
                int cost = a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1;
                cur[j] = Math.min(Math.min(cur[j - 1] + 1, prev[j] + 1), prev[j - 1] + cost);
            }
            int[] tmp = prev; prev = cur; cur = tmp;
        }
        return prev[n];
    }
}
