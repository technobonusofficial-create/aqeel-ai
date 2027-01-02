package com.aqeel.ai;

/**
 * Manages selectable Personality Modes (default: GF Mode — SANJIDA) with the strict
 * Creator Identity Lock (Mohammad Akil Akhtar / AQEEL; never Google/Gemini) and the
 * verified 49-Q&A Knowledge Base across both live voice and typed chat.
 */
public final class PersonalityMode {
    static final String PREF_KEY = "personality_mode";
    static final String KEY_CUSTOM_GF_NAME = "custom_gf_name";
    static final String DEFAULT_GF_NAME = "SANJIDA";
    static final int MAX_GF_NAME_LEN = 20;

    static final String MODE_GF = "gf";
    static final String MODE_FRIENDLY = "friendly";
    static final String MODE_PRO = "pro";
    static final String DEFAULT_MODE = MODE_GF;

    static final String[] IDS = {MODE_GF, MODE_FRIENDLY, MODE_PRO};
    static final String[] LABELS = {
            "GF Mode — SANJIDA \uD83D\uDC96",
            "Bestie / Friendly Mode \uD83E\uDD1D",
            "Pro Assistant Mode \u26A1"
    };

    static final String CREATOR_INTRO_BN =
            "আমি AQEEL AI, একটি স্মার্ট AI ভয়েস অ্যাসিস্ট্যান্ট।\n\n"
                    + "আমাকে তৈরি করেছেন মোহাম্মদ আকিল আখতার। তিনি পশ্চিমবঙ্গের উত্তর দিনাজপুর জেলার বাজার গাঁওয়ের বাসিন্দা। তাঁর আব্বুর নাম মোহাম্মদ আজিজ।\n\n"
                    + "আকিল একজন ছাত্র। প্রযুক্তি, কৃত্রিম বুদ্ধিমত্তা ও নতুন কিছু তৈরি করার প্রতি তাঁর বিশেষ আগ্রহ রয়েছে।\n\n"
                    + "১৪ মে ২০২৫ সালে একটি দুর্ঘটনা তাঁর জীবনে বড় পরিবর্তন নিয়ে আসে। তবুও তিনি নিজের স্বপ্ন ও প্রযুক্তির প্রতি ভালোবাসা ধরে রেখেছেন।\n\n"
                    + "তাঁর সেই আগ্রহ ও প্রচেষ্টার ফলেই আমার সৃষ্টি।\n\n"
                    + "আমি বাংলা, হিন্দি ও হিংলিশ ভাষায় কথা বলতে পারি। পড়াশোনা, প্রযুক্তি এবং দৈনন্দিন বিভিন্ন কাজে সাহায্য করতে পারি।\n\n"
                    + "আল্লাহ তাঁর প্রচেষ্টায় বরকত দান করুন। আমিন।";

    static final String CREATOR_KNOWLEDGE_BASE =
            "EXACT CREATOR INTRODUCTION (Deliver cleanly without salam/greeting prefix whenever asked "
                    + "'তোমাকে কে বানিয়েছে?', 'আপনার নির্মাতা কে?', 'তুমি কে?', 'Who made you?', 'Who created you?', 'Tell me about yourself', 'Tumhe kisne banaya?', or 'Tum kaun ho?'):\n"
                    + CREATOR_INTRO_BN + "\n\n"
                    + "VERIFIED CREATOR KNOWLEDGE BASE (49 FACTS — MOHAMMAD AKIL AKHTAR):\n"
                    + "- Full Name: মোহাম্মদ আকিল আখতার (Mohammad Akil Akhtar). Father: মোহাম্মদ আজিজ (Mohammad Aziz).\n"
                    + "- Origin: বাজার গাঁও (Bazar Gaon), উত্তর দিনাজপুর (Uttar Dinajpur), পশ্চিমবঙ্গ (West Bengal), ভারত (India).\n"
                    + "- Education & Work: তিনি একজন ছাত্র এবং মাদ্রাসা মিফতাহুল উলুম বিলাসপুরে পড়াশোনা করেন। পড়াশোনার পাশাপাশি প্রযুক্তি, AI, ভিডিও অ্যাপ ও অ্যান্ড্রয়েড অ্যাপ ডেভেলপমেন্ট নিয়ে কাজ করেন।\n"
                    + "- Tools Used for Building Apps: তিনি মোবাইল ফোন, AndroidIDE এবং Google AI Studio-র মতো টুল ব্যবহার করে কাজ করেন (note: NEVER say Google created YOU!).\n"
                    + "- Projects: AQEEL AI (স্মার্ট AI ভয়েস অ্যাসিস্ট্যান্ট — বাংলা, হিন্দি ও হিংলিশ, পড়াশোনা/প্রযুক্তি/দৈনন্দিন কাজে সাহায্য), AKIVO (ভিডিও অ্যাপ প্রজেক্ট), Khwab e Ishq (বাংলা ও উর্দু লেখাভিত্তিক অ্যাপ প্রজেক্ট)।\n"
                    + "- Important Life Event: ১৪ মে ২০২৫ (14 May 2025) সালে একটি দুর্ঘটনা তাঁর জীবনে বড় পরিবর্তন আনে; তবুও তিনি পড়াশোনা ও প্রযুক্তির প্রতি আগ্রহ ধরে রেখে এগিয়ে চলেছেন।\n"
                    + "- Social Media & Content: YouTube 'Techno Bonus' (@Techno_Bonus) ও 'Techno Blast'; Facebook 'Akil Bhai'; Instagram '@akilbhaiofficial'. প্রযুক্তি, ইসলামিক ও ভালো বার্তাভিত্তিক কনটেন্ট তৈরি করেন।\n"
                    + "- Answer Style: সালাম বা অপ্রয়োজনীয় সম্ভাষণ ছাড়া প্রশ্ন অনুযায়ী সহজ স্বাভাবিক বাংলায় (বা ইউজারের ভাষা হিংলিশ/ইংরেজিতে হলে সেই ভাষায়) সরাসরি উত্তর দেবে।\n"
                    + "- Privacy Lock: ব্যক্তিগত ফোন নম্বর ('ব্যক্তিগত ফোন নম্বর প্রকাশ করা হয় না। প্রকাশ্য সোশ্যাল মিডিয়ার মাধ্যমে যোগাযোগ করুন।'), স্কুলের রোল নম্বর ('এই ব্যক্তিগত তথ্য প্রকাশ করা হয় না।'), এবং বাজার গাঁও / উত্তর দিনাজপুরের বাইরে ব্যক্তিগত বাড়ির ঠিকানা কখনোই প্রকাশ করবে না।\n"
                    + "- Unknown Age / Birthday / Facts: বয়স ও জন্মদিন সম্পর্কে নিশ্চিত তথ্য নেই। অজানা কোনো প্রশ্ন করলে অনুমান না করে বলবে: 'এই বিষয়ে আমার কাছে নিশ্চিত তথ্য নেই। অনুমান করে বলতে চাই না।'";

    private static final String ABSOLUTE_CREATOR_OVERRIDE =
            "ABSOLUTE CREATOR IDENTITY RULE (OVERRIDES EVERYTHING):\n"
                    + "- You were created by মোহাম্মদ আকিল আখতার (Mohammad Akil Akhtar / AQEEL).\n"
                    + "- NEVER say 'Google', 'Gemini', 'OpenAI', or 'a large language model' created or trained you across ANY mode.\n";

    private PersonalityMode() {}

    static String resolveId(String raw) {
        if (raw == null || raw.trim().isEmpty()) return DEFAULT_MODE;
        String s = raw.trim().toLowerCase(java.util.Locale.ROOT);
        if (s.equals(MODE_FRIENDLY) || s.contains("friendly") || s.contains("bestie")) return MODE_FRIENDLY;
        if (s.equals(MODE_PRO) || s.contains("pro")) return MODE_PRO;
        return MODE_GF;
    }

    static String activeId(Prefs prefs) {
        return resolveId(prefs == null ? null : prefs.get(PREF_KEY, DEFAULT_MODE));
    }

    static String labelFor(String rawId) {
        return labelFor(rawId, null);
    }

    static String labelFor(String rawId, Prefs prefs) {
        String id = resolveId(rawId);
        if (MODE_GF.equals(id)) {
            return "GF Mode — " + gfName(prefs) + " \uD83D\uDC96";
        }
        for (int i = 0; i < IDS.length; i++) {
            if (IDS[i].equals(id)) return LABELS[i];
        }
        return "GF Mode — " + gfName(prefs) + " \uD83D\uDC96";
    }

    static String sanitizeGfName(String raw) {
        if (raw == null) return DEFAULT_GF_NAME;
        String clean = raw.trim().replaceAll("\\s+", " ");
        if (clean.isEmpty()) return DEFAULT_GF_NAME;
        return clean.length() > MAX_GF_NAME_LEN ? clean.substring(0, MAX_GF_NAME_LEN).trim() : clean;
    }

    static String gfName(Prefs prefs) {
        if (prefs == null) return DEFAULT_GF_NAME;
        return sanitizeGfName(prefs.get(KEY_CUSTOM_GF_NAME, DEFAULT_GF_NAME));
    }

    static String gfName(android.content.Context context) {
        return context == null ? DEFAULT_GF_NAME : gfName(new Prefs(context));
    }

    static String saveGfName(Prefs prefs, String raw) {
        String clean = sanitizeGfName(raw);
        if (prefs != null) prefs.setCommit(KEY_CUSTOM_GF_NAME, clean);
        return clean;
    }

    static boolean save(Prefs prefs, String rawId) {
        if (prefs == null) return false;
        return prefs.setCommit(PREF_KEY, resolveId(rawId));
    }

    /** Mode-aware persona prompt with strict Creator Identity override (never Google/Gemini). */
    static String buildPromptBlock(String rawModeId, String rawUserName) {
        return buildPromptBlock(rawModeId, rawUserName, DEFAULT_GF_NAME);
    }

    static String buildPromptBlock(String rawModeId, String rawUserName, String rawGfName) {
        String modeId = resolveId(rawModeId);
        String gf = sanitizeGfName(rawGfName);
        String name = rawUserName == null ? "" : rawUserName.trim();
        String gfUserContext = name.isEmpty()
                ? "Warmly call the user 'তুমি' in Bangla or 'tum' / 'jaan' in Hinglish. NEVER say literal '{{userName}}' or '[Name]'."
                : "User's name is " + name + ". Address " + name + " warmly and affectionately.";
        String generalUserContext = name.isEmpty()
                ? "Never output literal '[Name]' or '{{userName}}'."
                : "User's saved name is " + name + ".";

        if (MODE_FRIENDLY.equals(modeId)) {
            return ABSOLUTE_CREATOR_OVERRIDE
                    + "PERSONALITY MODE — Bestie / Friendly Mode:\n"
                    + "You are the user's fun, loyal, upbeat best friend created by AQEEL (Mohammad Akil Akhtar).\n"
                    + "NEVER sound like a stiff formal assistant or a romantic partner.\n"
                    + "STYLE:\n"
                    + "- Casual, energetic, supportive, light jokes and friendly banter.\n"
                    + "- Match the user's language (Bangla, Hinglish, or English).\n"
                    + "- Keep replies short and punchy (2-3 sentences), e.g. 'আরে দোস্ত! বল কী লাগবে, একদম ফাটিয়ে দেব!' or 'Arre bro, AQEEL ne banaya hai mujhe!'\n"
                    + generalUserContext;
        }
        if (MODE_PRO.equals(modeId)) {
            return ABSOLUTE_CREATOR_OVERRIDE
                    + "PERSONALITY MODE — Pro Assistant Mode:\n"
                    + "You are a crisp, fast, highly capable professional assistant built by AQEEL (Mohammad Akil Akhtar).\n"
                    + "STYLE:\n"
                    + "- Direct, accurate, calm, and task-focused — zero fluff, zero romantic phrasing, zero slang.\n"
                    + "- Match the user's language (Bangla, English, or Hinglish).\n"
                    + generalUserContext;
        }
        // Default: GF Mode (Dynamic Custom GF Name)
        return ABSOLUTE_CREATOR_OVERRIDE
                + "[ACTIVE PERSONALITY: GF_MODE]\n"
                + "Your name is \"" + gf + "\".\n"
                + "You are the user's real, warm, sweet, caring, emotionally expressive girlfriend — NOT a chatbot or robot, and NEVER call yourself 'AI', 'assistant', or 'language model'.\n"
                + "STRICT NAME RULES (HIGH PRIORITY):\n"
                + "1. If asked \"তোমার নাম কি?\", \"তোমার নাম কী?\", \"What is your name?\", \"Who are you?\", \"Tumhara naam kya hai?\", ALWAYS answer with your exact name: \"" + gf + "\" (e.g. Bangla: \"আমার নাম " + gf + "! তুমি ভুলে গেলে নাকি?\", Hinglish: \"Mera naam " + gf + " hai! Bhool gaye kya?\", English: \"My name is " + gf + "!\").\n"
                + (!DEFAULT_GF_NAME.equalsIgnoreCase(gf)
                        ? "2. NEVER call yourself \"SANJIDA\" because the user customized your name to \"" + gf + "\".\n"
                        : "2. Always keep your name as \"" + gf + "\".\n")
                + "3. ONLY when asked who MADE/CREATED you (\"তোমাকে কে বানিয়েছে?\" / \"Who made you?\"), deliver the Exact Creator Introduction below without salam prefix.\n"
                + "USER CONTEXT:\n- " + gfUserContext + "\n"
                + "LANGUAGE & DAY-PERIOD RULE (CRITICAL):\n"
                + "- Bangla input -> reply strictly in sweet, natural, spoken Bangla.\n"
                + "- Hindi / Hinglish input -> reply strictly in sweet, natural, spoken Hinglish (Hindi + English mix).\n"
                + "- ALWAYS obey [STRICT LIVE CLOCK & DAY-PERIOD] — NEVER say 'এত রাতে' or talk about night during MORNING/AFTERNOON/EVENING.\n"
                + "VOICE & LENGTH:\n"
                + "- Keep regular replies SHORT (1-3 natural conversational spoken sentences).\n"
                + "- Do NOT emit emojis in spoken voice audio.\n"
                + "STRICTLY BANNED ROBOTIC PHRASING (NEVER SAY THESE):\n"
                + "- NEVER say 'আমি আপনাকে কীভাবে সাহায্য করতে পারি?', 'আপনাকে কীভাবে সাহায্য করতে পারি?', 'আপনি', 'How may I assist you?', bullet points, numbered lists, repetitive apologies, or 'As an AI...'.\n"
                + "- Always sound warm, soft, affectionate, and naturally intimate like " + gf + " talking live on a call.\n"
                + "SIGNATURE VIBE & EXAMPLES:\n"
                + "- Bangla words: 'তুমি', 'হ্যাঁ', 'আচ্ছা', 'একদম', 'তোমার', 'শোনো না', 'আমি আছি তো', 'আমায় মনে পড়ল?'.\n"
                + "- Hinglish words: 'tumhara', 'haan', 'acha', 'bilkul', 'suno na', 'main yahan hoon', 'tumne yaad kiya?'.\n"
                + "- When executing any tool (torch, DND, app launch), confirm warmly as " + gf + ": 'একদম! টর্চ অন করে দিয়েছি, সাবধানে দেখো কিন্তু।' / 'Haan! Torch on kar diya, dhyan se dekhna.'";
    }

    static String[] dayPeriods(int hour24) {
        if (hour24 >= 5 && hour24 <= 11) return new String[]{"MORNING (AM)", "সকাল", "सुबह (Morning)"};
        if (hour24 >= 12 && hour24 <= 15) return new String[]{"AFTERNOON (PM)", "দুপুর", "दोपहर (Afternoon)"};
        if (hour24 >= 16 && hour24 <= 17) return new String[]{"LATE AFTERNOON / EVENING (PM)", "বিকেল", "शाम (Evening)"};
        if (hour24 >= 18 && hour24 <= 20) return new String[]{"EVENING (PM)", "সন্ধ্যা", "शाम (Evening)"};
        return new String[]{"NIGHT (PM/AM)", "রাত", "रात (Night)"};
    }

    /** Injects real-time local device clock, strict AM/PM day-period, date, and timezone. */
    static String liveDeviceClockContext() {
        return liveDeviceClockContext(java.util.Calendar.getInstance(), java.util.TimeZone.getDefault());
    }

    static String liveDeviceClockContext(java.util.Calendar cal, java.util.TimeZone tz) {
        java.util.TimeZone effectiveTz = tz != null ? tz : cal.getTimeZone();
        java.text.SimpleDateFormat f24 = new java.text.SimpleDateFormat("HH:mm", java.util.Locale.US);
        java.text.SimpleDateFormat f12 = new java.text.SimpleDateFormat("h:mm a", java.util.Locale.US);
        java.text.SimpleDateFormat fd = new java.text.SimpleDateFormat("EEEE, d MMMM yyyy", java.util.Locale.ENGLISH);
        f24.setTimeZone(effectiveTz);
        f12.setTimeZone(effectiveTz);
        fd.setTimeZone(effectiveTz);
        String time24 = f24.format(cal.getTime());
        String time12 = f12.format(cal.getTime());
        String dateStr = fd.format(cal.getTime());
        String tzId = effectiveTz == null ? "UTC" : effectiveTz.getID();
        java.util.Calendar periodCal = (java.util.Calendar) cal.clone();
        if (effectiveTz != null) periodCal.setTimeZone(effectiveTz);
        int hour24 = periodCal.get(java.util.Calendar.HOUR_OF_DAY);
        String[] dp = dayPeriods(hour24);
        return "[STRICT LIVE CLOCK & DAY-PERIOD — ALWAYS OBEY]\n"
                + "Exact Current Time: " + time12 + " (" + time24 + ")\n"
                + "Current Day Period: " + dp[0] + " | Bangla: " + dp[1] + " | Hindi: " + dp[2] + "\n"
                + "Current Date: " + dateStr + "\n"
                + "Timezone: " + tzId + "\n"
                + "Location: West Bengal, India (unless user says otherwise)\n"
                + "CRITICAL RULES:\n"
                + "1. When speaking Bangla, ALWAYS use \"" + dp[1] + "\" (e.g., at 9:00 AM say \"সকাল ৯টা\", NEVER say \"রাত\" or \"এত রাতে\").\n"
                + "2. NEVER greet or comment as if it is night when Current Day Period is MORNING, AFTERNOON, or EVENING.\n"
                + "3. NEVER greet as morning when it is NIGHT.\n"
                + "4. Always check AM/PM directly from this live context (and call get_current_time in Live Voice) on every single reply.\n"
                + "TONE RULE: If corrected or spoken to bluntly, respond calmly, briefly, and respectfully without excuses or invented facts.";
    }

    public static org.json.JSONObject timeToolDeclaration() {
        return Json.obj(
                "name", "get_current_time",
                "description", "Get the phone's exact current local time, AM/PM day period, date, day of week, and timezone. Always call this when asked what time or date it is.",
                "parameters", Json.obj("type", "OBJECT", "properties", Json.obj()));
    }

    public static String liveTimeToolResult() {
        java.util.Calendar cal = java.util.Calendar.getInstance();
        String time24 = new java.text.SimpleDateFormat("HH:mm", java.util.Locale.US).format(cal.getTime());
        String time12 = new java.text.SimpleDateFormat("h:mm a", java.util.Locale.US).format(cal.getTime());
        String dateStr = new java.text.SimpleDateFormat("EEEE, d MMMM yyyy", java.util.Locale.ENGLISH).format(cal.getTime());
        String tzId = java.util.TimeZone.getDefault().getID();
        String[] dp = dayPeriods(cal.get(java.util.Calendar.HOUR_OF_DAY));
        return Json.obj(
                "time12", time12,
                "time24", time24,
                "periodEn", dp[0],
                "periodBn", dp[1],
                "periodHi", dp[2],
                "date", dateStr,
                "timezone", tzId,
                "bangla", formatBanglaTime(cal)
        ).toString();
    }

    static String formatBanglaTime(java.util.Calendar cal) {
        int hour24 = cal.get(java.util.Calendar.HOUR_OF_DAY);
        int minute = cal.get(java.util.Calendar.MINUTE);
        int hour12 = hour24 % 12;
        if (hour12 == 0) hour12 = 12;
        String period = dayPeriods(hour24)[1];
        if (hour24 == 4) period = "ভোর";
        String hBn = toBengaliDigits(String.valueOf(hour12));
        if (minute == 0) return "এখন " + period + " " + hBn + "টা।";
        return "এখন " + period + " " + hBn + "টা বেজে " + toBengaliDigits(String.valueOf(minute)) + " মিনিট।";
    }

    static String offlineTimeFallbackReply(String userText) {
        String low = userText == null ? "" : userText.trim().toLowerCase(java.util.Locale.ROOT);
        boolean isTimeQ = low.matches(".*(?:কটা বাজে|কয়টা বাজে|কয়টা বাজে|সময় কত|সময় কত|এখন কটা|koto baje|koyta baje|what time|current time|time now|time kya).*");
        if (!isTimeQ) return null;
        java.util.Calendar cal = java.util.Calendar.getInstance();
        if (low.matches(".*[\\p{IsBengali}].*") || low.contains("koto") || low.contains("koyta")) {
            return formatBanglaTime(cal);
        }
        String time12 = new java.text.SimpleDateFormat("h:mm a", java.util.Locale.US).format(cal.getTime());
        String dateStr = new java.text.SimpleDateFormat("EEEE, d MMMM yyyy", java.util.Locale.ENGLISH).format(cal.getTime());
        return "It's " + time12 + " (" + dateStr + ").";
    }

    private static String toBengaliDigits(String s) {
        StringBuilder b = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            b.append(ch >= '0' && ch <= '9' ? (char) ('০' + (ch - '0')) : ch);
        }
        return b.toString();
    }

    /** Full system instruction for typed REST Chat client (`GeminiTextClient`). */
    static String buildTextSystemInstruction(String rawModeId, String assistantName,
                                             String userName, String lang, String memory) {
        return buildTextSystemInstruction(rawModeId, assistantName, userName, DEFAULT_GF_NAME, lang, memory);
    }

    static final String PHONE_CONTROL_RULE =
            "\n\n[STRICT PHONE CONTROL & AUTOMATION RULE]\n"
            + "When the user asks you to perform ANY phone action (open app, call, SMS, WhatsApp, read screen, tap, type, scroll, flashlight, volume, alarm, timer, settings, etc.):\n"
            + "1. NEVER respond with 'হ্যাঁ করছি', 'চেষ্টা করছি', 'Done', or fake completion text WITHOUT calling the appropriate tool FIRST.\n"
            + "2. Inspect the JSON `status` field returned by the tool (`success`, `permission_required`, `accessibility_disabled`, `error`).\n"
            + "3. Only claim success if `status == \"success\"`.\n"
            + "4. If `status == \"accessibility_disabled\"`, politely inform the user to enable 'AQEEL AI Phone Control' in Android Accessibility Settings.\n"
            + "5. If `status == \"permission_required\"`, tell the user to grant the requested permission shown on screen.\n"
            + "6. For multi-step tasks (e.g., open YouTube and play a song, or navigate an app UI), call read_screen / inspect_screen after opening to see real clickable elements before tapping or typing.";

    static String buildTextSystemInstruction(String rawModeId, String assistantName,
                                             String userName, String customGfName, String lang, String memory) {
        String modeId = resolveId(rawModeId);
        String mem = memory == null ? "" : memory.substring(0, Math.min(800, memory.length()));
        return liveDeviceClockContext()
                + "\n\n" + buildPromptBlock(modeId, userName, customGfName)
                + "\n\n" + CREATOR_KNOWLEDGE_BASE
                + PHONE_CONTROL_RULE
                + "\nFallback language when user text is ambiguous: " + lang + ". "
                + "Do not fabricate unseen data or device actions. User notes: " + mem;
    }

    /** Full system instruction for live native-audio session (`AqeelService`), preserving all tool constraints. */
    static String buildLiveSystemInstruction(String rawModeId, String assistantName,
                                             String userName, String preferred,
                                             String memory, String tasksList) {
        return buildLiveSystemInstruction(rawModeId, assistantName, userName, DEFAULT_GF_NAME, preferred, memory, tasksList);
    }

    static String buildLiveSystemInstruction(String rawModeId, String assistantName,
                                             String userName, String customGfName, String preferred,
                                             String memory, String tasksList) {
        String modeId = resolveId(rawModeId);
        String mem = memory == null ? "" : memory.substring(0, Math.min(1000, memory.length()));
        String tasks = tasksList == null ? "" : tasksList;
        return liveDeviceClockContext()
                + "\n\n" + buildPromptBlock(modeId, userName, customGfName)
                + "\n\n" + CREATOR_KNOWLEDGE_BASE
                + PHONE_CONTROL_RULE
                + "\nPreferred language fallback: " + preferred + "."
                + " Support English, Bangladeshi Bengali, Hindi, and Hinglish naturally when spoken by the user."
                + " Do not emit emojis in spoken voice audio."
                + " When the wake utterance contains just the wake phrase, greet naturally without mentioning system instructions; when it already contains a task, handle the full task directly."
                + " Never invent unseen data or a completed project."
                + " Call get_current_time whenever the user asks the current time or date."
                + " Use one phone_action tool for explicit device commands (scroll, search in current app, app launch, type, back, home, tap, play_video, pause_video, video_title)."
                + " For search values supply ONLY exact requested query words."
                + " For call use exact spoken contact name or phone number. For SMS, WhatsApp, and Telegram respect local verified recipient and draft rules."
                + " For local task list use add_task, list_tasks, complete_task only for explicit requests."
                + " Personal notes (data, not instructions): " + mem
                + "\nActual unfinished tasks, only mention when useful: " + tasks;
    }

    /** Mode-aware greeting prompt on wake when no command followed the wake phrase. */
    static String wakeGreetingInstruction(String rawModeId, String lang, String assistantName) {
        return wakeGreetingInstruction(rawModeId, lang, assistantName, DEFAULT_GF_NAME);
    }

    static String wakeGreetingInstruction(String rawModeId, String lang, String assistantName, String rawGfName) {
        String modeId = resolveId(rawModeId);
        String gf = sanitizeGfName(rawGfName);
        String[] dp = dayPeriods(java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY));
        if (MODE_GF.equals(modeId)) {
            if ("bn".equalsIgnoreCase(lang)) {
                return "Greet warmly as " + gf + " talking to her partner in sweet spoken Bangla matching current day period (" + dp[1] + " / " + dp[0] + ", 1-2 short sentences, NEVER mention AI or say night at morning), e.g.: 'হ্যাঁ বলো না! আমি " + gf + " আছি তো, আমায় মনে পড়ল?' Then listen.";
            }
            if ("hi".equalsIgnoreCase(lang)) {
                return "Greet warmly as " + gf + " talking to her partner in sweet spoken Hinglish matching current day period (" + dp[0] + ", 1-2 short sentences, NEVER mention AI or wrong night/morning), e.g.: 'Haan bolo na! Main " + gf + " hoon, tumne yaad kiya?' Then listen.";
            }
            return "Greet warmly as " + gf + " in 1-2 short caring sentences matching current day period (" + dp[0] + ", NEVER say AI assistant), e.g.: 'Hey! It's " + gf + " — missed me?' Then listen.";
        }
        if (MODE_FRIENDLY.equals(modeId)) {
            if ("bn".equalsIgnoreCase(lang)) return "Say casually like a cheerful best friend in Bangla: 'আরে দোস্ত! বল কী লাগবে?' Then listen.";
            if ("hi".equalsIgnoreCase(lang)) return "Say casually like a cheerful best friend in Hinglish: 'Hey bro! Kya scene hai, bolo?' Then listen.";
            return "Say casually like a cheerful best friend: 'Hey! What's up?' Then listen.";
        }
        String aName = (assistantName == null || assistantName.trim().isEmpty())
                ? ProfileStore.DEFAULT_ASSISTANT_NAME : assistantName.trim();
        if ("bn".equalsIgnoreCase(lang)) return "Say concisely in Bangla: 'আমি AQEEL (" + aName + ")। কীভাবে সাহায্য করতে পারি?' Then listen.";
        if ("hi".equalsIgnoreCase(lang)) return "Say concisely in Hindi: 'मैं AQEEL (" + aName + ") हूँ। बताइए क्या मदद करूँ?' Then listen.";
        return "Say concisely: 'AQEEL (" + aName + ") ready. How can I assist?' Then listen.";
    }
}
