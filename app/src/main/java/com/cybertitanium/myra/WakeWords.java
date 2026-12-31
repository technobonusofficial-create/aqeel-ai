package com.cybertitanium.myra;

import android.content.Context;
import org.json.JSONArray;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/**
 * Custom offline wake-word configuration, sensitivity, preset ("Hey Baby" off by default),
 * and honest vocabulary validation against the bundled English Vosk model.
 */
final class WakeWords {
    static final String KEY_PHRASE = "wake_custom_phrase";
    static final String KEY_PRESET_BABY = "wake_preset_baby";
    static final String KEY_SENSITIVITY = "wake_sensitivity";

    static final String DEFAULT_PHRASE = "Hey Akil";

    static final class Config {
        final String customPhrase;
        final boolean presetBaby;
        final int requiredStable;
        final List<String> activePhrases;
        final List<String> unsupportedWords;
        final String grammarJson;

        Config(String customPhrase, boolean presetBaby, int requiredStable,
               List<String> activePhrases, List<String> unsupportedWords, String grammarJson) {
            this.customPhrase = customPhrase;
            this.presetBaby = presetBaby;
            this.requiredStable = requiredStable;
            this.activePhrases = activePhrases;
            this.unsupportedWords = unsupportedWords;
            this.grammarJson = grammarJson;
        }

        String displaySummary() {
            StringBuilder sb = new StringBuilder();
            sb.append(customPhrase);
            if (presetBaby) sb.append(", Hey Baby");
            return sb.toString();
        }
    }

    static String customPhrase(Prefs p) {
        String raw = p.get(KEY_PHRASE, DEFAULT_PHRASE).trim();
        return raw.isEmpty() ? DEFAULT_PHRASE : raw;
    }

    static void setCustomPhrase(Prefs p, String phrase) {
        String clean = phrase == null ? "" : phrase.trim().replaceAll("\\s+", " ");
        p.set(KEY_PHRASE, clean.isEmpty() ? DEFAULT_PHRASE : clean);
    }

    static String sensitivity(Prefs p) {
        String s = p.get(KEY_SENSITIVITY, "medium");
        return ("low".equals(s) || "high".equals(s)) ? s : "medium";
    }

    static int stableThreshold(String sensitivity) {
        if ("high".equals(sensitivity)) return 1;
        if ("low".equals(sensitivity)) return 3;
        return 2;
    }

    static Config buildConfig(Context c) {
        Prefs p = new Prefs(c);
        String custom = customPhrase(p);
        boolean baby = p.flag(KEY_PRESET_BABY);
        int stable = stableThreshold(sensitivity(p));

        LinkedHashSet<String> phrases = new LinkedHashSet<>();
        addPhraseVariants(phrases, custom);
        // Retain core AQEEL / Akil wake variants
        phrases.add("hey akil");
        phrases.add("akil");
        phrases.add("aqeel");
        phrases.add("hey aqeel");
        phrases.add("a keel");
        phrases.add("hey a keel");
        if (baby) {
            phrases.add("hey baby");
            phrases.add("baby");
        }

        List<String> unsupported = validateAgainstVoskGraph(c, phrases);
        JSONArray arr = new JSONArray();
        for (String ph : phrases) arr.put(ph);
        arr.put("[unk]");

        return new Config(custom, baby, stable, new ArrayList<>(phrases), unsupported, arr.toString());
    }

    private static void addPhraseVariants(Set<String> out, String raw) {
        String norm = raw.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9\\s]", " ").replaceAll("\\s+", " ").trim();
        if (norm.isEmpty()) return;
        out.add(norm);
        if (!norm.startsWith("hey ") && !norm.startsWith("hello ")) {
            out.add("hey " + norm);
            out.add("hello " + norm);
        }
    }

    /** Checks unpacked Vosk Gr.fst binary for ASCII token presence; honest limitation reporting. */
    static List<String> validateAgainstVoskGraph(Context c, Collection<String> phrases) {
        List<String> missing = new ArrayList<>();
        if (c == null || !WakeModel.ready(c)) return missing;
        File fst = new File(WakeModel.path(c), "graph/Gr.fst");
        if (!fst.isFile() || fst.length() > 16_000_000L) return missing;

        byte[] data;
        try (FileInputStream in = new FileInputStream(fst)) {
            data = new byte[(int) fst.length()];
            int off = 0, n;
            while (off < data.length && (n = in.read(data, off, data.length - off)) != -1) off += n;
        } catch (Exception e) {
            return missing;
        }
        String latinBlob = new String(data, StandardCharsets.ISO_8859_1).toLowerCase(Locale.ROOT);
        LinkedHashSet<String> checked = new LinkedHashSet<>();
        for (String ph : phrases) {
            for (String w : ph.split("\\s+")) {
                if (w.isEmpty() || !checked.add(w)) continue;
                if (!latinBlob.contains(w)) missing.add(w);
            }
        }
        return missing;
    }

    static boolean matches(String recognizedPhrase, Config cfg) {
        if (recognizedPhrase == null || recognizedPhrase.trim().isEmpty()) return false;
        String p = recognizedPhrase.trim().toLowerCase(Locale.ROOT);
        for (String target : cfg.activePhrases) {
            if (p.equals(target) || p.startsWith(target + " ")) return true;
        }
        return false;
    }
}
