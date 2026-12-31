package com.cybertitanium.myra;

import android.content.Context;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/**
 * Custom offline wake-word configuration, sensitivity, optional "Hey Baby" preset (off by default),
 * honest OpenFst Gr.fst token validation, and old-phrase rejection when changed.
 */
final class WakeWords {
    static final String KEY_PHRASE = "wake_custom_phrase";
    static final String KEY_PRESET_BABY = "wake_preset_baby";
    static final String KEY_SENSITIVITY = "wake_sensitivity";
    private static final String KEY_MIGRATED = "wake_v7_migrated";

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

    static final class Validation {
        final boolean valid;
        final String normalized;
        final String error;
        final List<String> unsupportedWords;

        Validation(boolean valid, String normalized, String error, List<String> unsupportedWords) {
            this.valid = valid;
            this.normalized = normalized;
            this.error = error;
            this.unsupportedWords = unsupportedWords;
        }
    }

    static void migrate(Context c) {
        if (c == null) return;
        Prefs p = new Prefs(c);
        if (p.flag(KEY_MIGRATED)) return;
        if (!p.p.contains(KEY_PHRASE) || p.get(KEY_PHRASE, "").trim().isEmpty()) {
            p.set(KEY_PHRASE, DEFAULT_PHRASE);
        }
        p.set(KEY_MIGRATED, true);
    }

    static String customPhrase(Prefs p) {
        String raw = p.get(KEY_PHRASE, DEFAULT_PHRASE).trim();
        return raw.isEmpty() ? DEFAULT_PHRASE : raw;
    }

    static boolean saveCustomPhrase(Prefs p, String phrase) {
        String clean = sanitizePhrase(phrase);
        if (clean.length() < 2) return false;
        return p.setCommit(KEY_PHRASE, clean);
    }

    static void setCustomPhrase(Prefs p, String phrase) {
        saveCustomPhrase(p, phrase);
    }

    static boolean restoreDefaults(Context c) {
        if (c == null) return false;
        Prefs p = new Prefs(c);
        boolean ok1 = p.setCommit(KEY_PHRASE, DEFAULT_PHRASE);
        boolean ok2 = p.setCommit(KEY_PRESET_BABY, false);
        boolean ok3 = p.setCommit(KEY_SENSITIVITY, "medium");
        boolean ok4 = ProfileStore.saveAssistantName(c, ProfileStore.DEFAULT_ASSISTANT_NAME);
        return ok1 && ok2 && ok3 && ok4;
    }

    static String sanitizePhrase(String phrase) {
        return phrase == null ? "" : phrase.trim().replaceAll("\\s+", " ");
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

    static Validation validateInput(Context c, String raw) {
        String clean = sanitizePhrase(raw);
        if (clean.length() < 2 || clean.length() > 40) {
            return new Validation(false, clean, "Enter a wake phrase between 2 and 40 characters.", Collections.emptyList());
        }
        // Check non-ASCII scripts unsupported by bundled English Vosk model
        for (int i = 0; i < clean.length(); i++) {
            char ch = clean.charAt(i);
            if (ch > 127) {
                return new Validation(false, clean,
                        "Bundled offline wake model (vosk-model-small-en-us-0.15) supports English words only. Use English letters for wake phrase.",
                        Collections.singletonList(clean));
            }
        }
        String norm = normalizeAscii(clean);
        if (norm.length() < 2) {
            return new Validation(false, clean, "Wake phrase must include English letters or numbers.", Collections.emptyList());
        }
        List<String> words = new ArrayList<>();
        for (String w : norm.split("\\s+")) if (!w.isEmpty()) words.add(w);
        List<String> missing = validateAgainstVoskGraph(c, Collections.singletonList(norm));
        if (!missing.isEmpty()) {
            return new Validation(false, clean,
                    "Unsupported by offline English Vosk dictionary: " + missing + ". Try another English phrase (e.g. Hey Akil, Hello Nova).",
                    missing);
        }
        return new Validation(true, clean, "", Collections.emptyList());
    }

    static Config buildConfig(Context c) {
        Prefs p = new Prefs(c);
        return buildConfig(customPhrase(p), p.flag(KEY_PRESET_BABY), sensitivity(p), c);
    }

    /** Pure config builder (testable with null Context for unit tests). */
    static Config buildConfig(String custom, boolean presetBaby, String sensitivity, Context c) {
        int stable = stableThreshold(sensitivity);
        LinkedHashSet<String> phrases = new LinkedHashSet<>();
        addActiveVariants(phrases, custom);
        if (presetBaby) {
            phrases.add("hey baby");
        }
        List<String> unsupported = c == null ? Collections.emptyList() : validateAgainstVoskGraph(c, phrases);
        StringBuilder sb = new StringBuilder("[");
        boolean first = true;
        for (String ph : phrases) {
            if (!first) sb.append(',');
            sb.append('"').append(ph.replace("\\", "\\\\").replace("\"", "\\\"")).append('"');
            first = false;
        }
        if (!first) sb.append(',');
        sb.append("\"[unk]\"]");
        return new Config(custom, presetBaby, stable, new ArrayList<>(phrases), unsupported, sb.toString());
    }

    private static void addActiveVariants(Set<String> out, String raw) {
        String norm = normalizeAscii(raw);
        if (norm.isEmpty()) return;
        out.add(norm);
        // Only add phonetic "a keel" when user's active phrase actually uses "akil" or "aqeel",
        // never when user customized wakePhrase to a different phrase such as "Hello Nova".
        if (norm.contains("akil") || norm.contains("aqeel")) {
            String phonetic = norm.replaceAll("\\b(?:akil|aqeel)\\b", "a keel");
            if (!phonetic.equals(norm)) out.add(phonetic);
        }
    }

    static String normalizeAscii(String raw) {
        if (raw == null) return "";
        return raw.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9'\\s]", " ").replaceAll("\\s+", " ").trim();
    }

    /**
     * Reads the OpenFst symbol table header (first 4 MB of graph/Gr.fst) and checks exact
     * length-prefixed OpenFst symbol entries: [uint32_le length][UTF-8 lowercase token].
     */
    static List<String> validateAgainstVoskGraph(Context c, Collection<String> phrases) {
        if (c == null || !WakeModel.ready(c)) return Collections.emptyList();
        File fst = new File(WakeModel.path(c), "graph/Gr.fst");
        if (!fst.isFile()) return Collections.emptyList();

        int maxRead = (int) Math.min(fst.length(), 4_500_000L);
        byte[] header = new byte[maxRead];
        try (FileInputStream in = new FileInputStream(fst)) {
            int off = 0, n;
            while (off < maxRead && (n = in.read(header, off, maxRead - off)) != -1) off += n;
            if (off < maxRead) header = Arrays.copyOf(header, off);
        } catch (Exception e) {
            return Collections.emptyList();
        }
        return findMissingTokensInFstHeader(header, phrases);
    }

    static List<String> findMissingTokensInFstHeader(byte[] header, Collection<String> phrases) {
        List<String> missing = new ArrayList<>();
        if (header == null || header.length < 8) return missing;
        LinkedHashSet<String> checked = new LinkedHashSet<>();
        for (String ph : phrases) {
            for (String w : ph.split("\\s+")) {
                String token = w.trim().toLowerCase(Locale.ROOT);
                if (token.isEmpty() || !checked.add(token)) continue;
                if (!containsFstSymbol(header, token)) missing.add(token);
            }
        }
        return missing;
    }

    /** Matches OpenFst SymbolTable binary entry: <int32_le length><ascii word bytes>. */
    private static boolean containsFstSymbol(byte[] buf, String token) {
        byte[] word = token.getBytes(StandardCharsets.US_ASCII);
        int len = word.length;
        if (len == 0 || len > 255) return false;
        byte b0 = (byte) (len & 0xFF);
        int limit = buf.length - (4 + len);
        outer:
        for (int i = 0; i <= limit; i++) {
            if (buf[i] == b0 && buf[i + 1] == 0 && buf[i + 2] == 0 && buf[i + 3] == 0) {
                for (int j = 0; j < len; j++) {
                    if (buf[i + 4 + j] != word[j]) continue outer;
                }
                return true;
            }
        }
        return false;
    }

    static boolean matches(String recognizedPhrase, Config cfg) {
        if (recognizedPhrase == null || cfg == null) return false;
        String p = normalizeAscii(recognizedPhrase);
        if (p.isEmpty()) return false;
        for (String target : cfg.activePhrases) {
            if (p.equals(target) || p.startsWith(target + " ")) return true;
        }
        return false;
    }
}
