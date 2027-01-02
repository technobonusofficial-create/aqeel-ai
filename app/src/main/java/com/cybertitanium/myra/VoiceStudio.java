package com.cybertitanium.myra;

import android.content.Context;
import android.widget.Toast;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.Locale;

/**
 * Manages AQEEL AI's 8 official Cloud Voice Models (Aoede, Kore, Zephyr, Leda, Puck, Charon, Fenrir, Orus)
 * and cloud-only Gemini Live audio playback. Zero offline/local Android TextToSpeech fallback is used.
 */
final class VoiceStudio {
    static final class GeminiVoice {
        final String name, role, desc;
        final boolean female;
        GeminiVoice(String name, String role, String desc, boolean female) {
            this.name = name;
            this.role = role;
            this.desc = desc;
            this.female = female;
        }
    }

    static final GeminiVoice[] GEMINI_VOICES = {
            new GeminiVoice("Aoede", "Adult Female · Natural", "Warm, expressive adult female voice", true),
            new GeminiVoice("Kore", "Adult Female · Clear", "Balanced, friendly assistant female voice", true),
            new GeminiVoice("Zephyr", "Adult Female · Bright", "Crisp, energetic conversational female voice", true),
            new GeminiVoice("Leda", "Adult Female · Soft", "Calm, composed mature female voice", true),
            new GeminiVoice("Puck", "Male · Upbeat", "Playful and lively voice", false),
            new GeminiVoice("Charon", "Male · Deep", "Grounded, steady informative voice", false),
            new GeminiVoice("Fenrir", "Male · Dynamic", "Bold, expressive voice", false),
            new GeminiVoice("Orus", "Male · Firm", "Clear, direct voice", false)
    };

    private static volatile LiveClient activeCloudClient;
    private static volatile int epoch;
    private static volatile float currentEnergy;
    private static volatile long speakStartedAt;

    static boolean isSpeaking() {
        LiveClient c = activeCloudClient;
        return c != null && c.isAudioActive();
    }

    static float ttsEnergy() {
        LiveClient c = activeCloudClient;
        if (c != null && c.isAudioActive()) {
            return Math.max(0.42f, Math.min(1.0f, c.mouthPose().open));
        }
        if (currentEnergy <= 0f) return 0f;
        float t = (android.os.SystemClock.elapsedRealtime() - speakStartedAt) / 1000f;
        return 0.45f + 0.35f * (float) Math.abs(Math.sin(t * 7.5f));
    }

    /** Strip emojis and variation selectors so spoken output never reads emoji names aloud. */
    static String cleanForSpeech(String raw) {
        if (raw == null) return "";
        StringBuilder out = new StringBuilder(raw.length());
        for (int i = 0; i < raw.length(); ) {
            int cp = raw.codePointAt(i);
            i += Character.charCount(cp);
            if (cp == 0xFE0F || cp == 0xFE0E || cp == 0x200D || cp == 0x20E3) continue;
            if ((cp >= 0x1F000 && cp <= 0x1FAFF)
                    || (cp >= 0x2600 && cp <= 0x27BF)
                    || (cp >= 0x231A && cp <= 0x23FF)
                    || (cp >= 0x2B00 && cp <= 0x2BFF)) continue;
            out.appendCodePoint(cp);
        }
        return out.toString().replaceAll(" {2,}", " ").trim();
    }

    static String normalizeLangPrefix(String lang) {
        if (lang == null) return "";
        String l = lang.trim().toLowerCase(Locale.ROOT);
        if (l.startsWith("bn")) return "bn";
        if (l.startsWith("hi")) return "hi";
        if (l.startsWith("en")) return "en";
        return "";
    }

    static String sampleTextForLanguage(String lang) {
        return sampleTextForLanguage(lang, ProfileStore.DEFAULT_ASSISTANT_NAME);
    }

    static String sampleTextForLanguage(String lang, String assistantName) {
        String p = normalizeLangPrefix(lang);
        if ("bn".equals(p)) return "আমি আছি তো! বলো তোমার দিনটা কেমন যাচ্ছে?";
        if ("hi".equals(p)) return "Main yahan hoon! Bolo aaj kya baatein karni hai?";
        String name = (assistantName == null || assistantName.trim().isEmpty())
                ? ProfileStore.DEFAULT_ASSISTANT_NAME : assistantName.trim();
        return "Hey! This is AQEEL cloud voice powered by " + name + ". How can I help today?";
    }

    static void preview(Context c, Runnable finished) {
        Prefs p = new Prefs(c);
        speakInternal(c, sampleTextForLanguage(p.get("language", "en"), ProfileStore.assistantName(c)), true, 0, finished);
    }

    static void speak(Context c, String text, Runnable finished) {
        speakInternal(c, text, false, 0, finished);
    }

    private static void speakInternal(Context c, String text, boolean isPreview, int attempt, Runnable finished) {
        stop();
        MyraService svc = MyraService.instance;
        if (svc != null) svc.stopWake();
        Prefs p = new Prefs(c);
        if (!isPreview && (!p.p.getBoolean("sound_enabled", true) || TriggerEngine.isNightQuietNow(c))) {
            if (finished != null) ControlLane.ui.post(finished);
            return;
        }
        final String spokenText = cleanForSpeech(text);
        if (spokenText.isEmpty()) {
            if (finished != null) ControlLane.ui.post(finished);
            return;
        }
        final String key = p.secret("gemini");
        if (key.isEmpty()) {
            if (isPreview) {
                ControlLane.ui.post(() -> Toast.makeText(c, "Add Gemini API key in AI & API to play Cloud Voice.", Toast.LENGTH_SHORT).show());
            }
            if (finished != null) ControlLane.ui.post(finished);
            return;
        }

        final Context appCtx = c.getApplicationContext();
        final int token = epoch;
        final String voice = p.get("voice", "Aoede");
        final String model = p.get("model", "gemini-live-1");
        final String lang = p.get("language", "en");
        final String mode = PersonalityMode.activeId(p);

        final LiveClient[] holder = new LiveClient[1];
        LiveClient client = new LiveClient(new LiveClient.Listener() {
            boolean doneSent = false;

            void completeNow() {
                if (doneSent) return;
                doneSent = true;
                currentEnergy = 0f;
                if (activeCloudClient == holder[0]) activeCloudClient = null;
                holder[0].close();
                if (finished != null) ControlLane.ui.post(finished);
            }

            void awaitAudioDrain(int waitLoops) {
                if (token != epoch || doneSent) return;
                if (holder[0].isAudioActive() && waitLoops < 30) {
                    ControlLane.ui.postDelayed(() -> awaitAudioDrain(waitLoops + 1), 220);
                } else {
                    completeNow();
                }
            }

            @Override public void onReady() {
                if (token != epoch) { completeNow(); return; }
                speakStartedAt = android.os.SystemClock.elapsedRealtime();
                currentEnergy = 0.72f;
                holder[0].text("Read this exact message aloud warmly and naturally with zero extra words or emojis: " + spokenText);
            }

            @Override public void onState(String s) {
                if ("Speaking".equals(s)) currentEnergy = 0.75f;
            }

            @Override public void onInput(String t, boolean fin) {}
            @Override public void onOutput(String t) {}

            @Override public void onTurn() {
                if (token != epoch) { completeNow(); return; }
                ControlLane.ui.postDelayed(() -> awaitAudioDrain(0), 280);
            }

            @Override public void onInterrupted() {}
            @Override public void onTool(JSONObject call) {}
            @Override public void onCancel(JSONArray ids) {}

            @Override public void onError(String friendly) {
                if (token != epoch || doneSent) return;
                doneSent = true;
                currentEnergy = 0f;
                if (activeCloudClient == holder[0]) activeCloudClient = null;
                holder[0].close();
                if (attempt < 1 && !GeminiErrors.terminal(0, friendly)) {
                    ControlLane.ui.post(() -> Toast.makeText(appCtx, "Reconnecting voice...", Toast.LENGTH_SHORT).show());
                    ControlLane.ui.postDelayed(() -> {
                        if (token == epoch) speakInternal(appCtx, text, isPreview, attempt + 1, finished);
                    }, 1000);
                } else {
                    if (isPreview) {
                        ControlLane.ui.post(() -> Toast.makeText(appCtx, "Reconnecting voice...", Toast.LENGTH_SHORT).show());
                    }
                    if (finished != null) ControlLane.ui.post(finished);
                }
            }
        });

        holder[0] = client;
        activeCloudClient = client;
        client.speakOnly();
        String inst = PersonalityMode.buildPromptBlock(mode, ProfileStore.rawDisplayName(appCtx), PersonalityMode.gfName(p))
                + " You are outputting cloud voice audio only; speak the user's requested lines verbatim cleanly with zero emojis.";
        client.connect(key, model, voice, lang, inst, false, false, null);

        ControlLane.ui.postDelayed(() -> {
            if (token == epoch && activeCloudClient == holder[0]) {
                stop();
                if (finished != null) finished.run();
            }
        }, 45_000);
    }

    static void stop() {
        epoch++;
        currentEnergy = 0f;
        LiveClient c = activeCloudClient;
        activeCloudClient = null;
        if (c != null) {
            try { c.close(); } catch (Exception ignored) {}
        }
    }
}
