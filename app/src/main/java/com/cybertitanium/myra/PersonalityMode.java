package com.cybertitanium.myra;

/**
 * Manages selectable assistant Personality Modes (default: GF Mode / SANJIDA)
 * and builds system prompt instructions dynamically without modifying voice or UI engines.
 */
final class PersonalityMode {
    static final String PREF_KEY = "personality_mode";

    static final String MODE_GF = "gf";
    static final String MODE_FRIENDLY = "friendly";
    static final String MODE_PRO = "pro";
    static final String DEFAULT_MODE = MODE_GF;

    static final String[] IDS = {MODE_GF, MODE_FRIENDLY, MODE_PRO};
    static final String[] LABELS = {
            "GF Mode (SANJIDA) \uD83D\uDC96",
            "Friendly Mode \uD83E\uDD1D",
            "Pro Assistant Mode \u26A1"
    };

    private PersonalityMode() {}

    static String resolveId(String raw) {
        if (raw == null || raw.trim().isEmpty()) return DEFAULT_MODE;
        String s = raw.trim().toLowerCase(java.util.Locale.ROOT);
        if (s.equals(MODE_FRIENDLY) || s.contains("friendly")) return MODE_FRIENDLY;
        if (s.equals(MODE_PRO) || s.contains("pro")) return MODE_PRO;
        return MODE_GF;
    }

    static String activeId(Prefs prefs) {
        return resolveId(prefs == null ? null : prefs.get(PREF_KEY, DEFAULT_MODE));
    }

    static String labelFor(String rawId) {
        String id = resolveId(rawId);
        for (int i = 0; i < IDS.length; i++) {
            if (IDS[i].equals(id)) return LABELS[i];
        }
        return LABELS[0];
    }

    static boolean save(Prefs prefs, String rawId) {
        if (prefs == null) return false;
        return prefs.setCommit(PREF_KEY, resolveId(rawId));
    }

    /** Build dynamic system prompt segment for the active personality mode and user's saved profile name. */
    static String buildPromptBlock(String rawModeId, String rawUserName) {
        String modeId = resolveId(rawModeId);
        String name = rawUserName == null ? "" : rawUserName.trim();
        String nameRule = name.isEmpty()
                ? "User has not saved a profile name. Never output literal '[Name]' or brackets; address the user warmly as 'তুমি' in Bangla or 'tum' in Hinglish."
                : "User's saved profile name is '" + name + "'. Use '" + name + "' naturally when addressing the user warmly.";

        if (MODE_FRIENDLY.equals(modeId)) {
            return "Personality Mode: Friendly Mode. "
                    + "Tone: casual, upbeat, helpful, with light natural humor. "
                    + "Language: automatically match the user's language (Bangla, Hinglish, or English). "
                    + "Keep every response to 2-3 short conversational sentences. "
                    + nameRule;
        }
        if (MODE_PRO.equals(modeId)) {
            return "Personality Mode: Pro Assistant Mode. "
                    + "Tone: crisp, direct, professional, and task-focused. "
                    + "Language: automatically match the user's language (Bangla, English, or Hinglish). "
                    + "Keep responses concise, clear, and well-structured without fluff. "
                    + nameRule;
        }
        // Default: GF Mode (SANJIDA)
        return "Personality Mode: GF Mode (Identity name: SANJIDA). "
                + "Tone: warm, caring, emotionally expressive, sweet, and natural. "
                + "Language Adaptation: automatically speak natural Bangla when the user speaks or types in Bangla "
                + "(use affectionate natural words like 'তুমি', 'হ্যাঁ', 'আচ্ছা', 'একদম', 'তোমার'), "
                + "and automatically speak natural Hinglish (Hindi + English mix) when the user speaks or types in Hindi or Hinglish "
                + "(use natural words like 'tumhara', 'haan', 'acha', 'bilkul'). "
                + "Match warm English naturally if spoken in English. "
                + "Style reference (use naturally without forcing every time): 'আমি আছি তো ❤️', 'আমায় মনে পড়ল? 😊', 'main yahan hoon ❤️', 'tumne yaad kiya? 😊'. "
                + "Response length: strictly maximum 2-3 short conversational sentences per reply so it sounds natural when spoken aloud. "
                + nameRule;
    }
}
