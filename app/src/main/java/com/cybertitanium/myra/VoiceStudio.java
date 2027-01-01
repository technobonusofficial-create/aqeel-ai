package com.cybertitanium.myra;

import android.content.Context;
import android.os.Bundle;
import android.speech.tts.*;
import java.util.*;

/**
 * Manages Gemini Live voice options (including natural adult female voices) and real
 * Android TextToSpeech offline/local voice discovery, preview, speed, pitch, and volume.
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

    static final class TtsVoiceInfo {
        final String id, label, locale;
        final boolean likelyFemale, offline;
        TtsVoiceInfo(String id, String label, String locale, boolean likelyFemale, boolean offline) {
            this.id = id;
            this.label = label;
            this.locale = locale;
            this.likelyFemale = likelyFemale;
            this.offline = offline;
        }
    }

    interface DiscoveryListener {
        void onVoices(List<TtsVoiceInfo> voices, String status);
    }

    private static volatile TextToSpeech activeTts;
    private static volatile int epoch;
    private static volatile float currentEnergy;
    private static volatile long speakStartedAt;

    static boolean isSpeaking() { return activeTts != null; }

    static float ttsEnergy() {
        if (currentEnergy <= 0f) return 0f;
        float t = (android.os.SystemClock.elapsedRealtime() - speakStartedAt) / 1000f;
        return 0.45f + 0.35f * (float) Math.abs(Math.sin(t * 7.5f));
    }

    /** Strip emojis and variation selectors so TTS never reads emoji names aloud. */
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

    static float speed(Prefs p) { return clamp(parseFloat(p.get("tts_speed", "1.0"), 1.0f), 0.5f, 2.0f); }
    static float pitch(Prefs p) { return clamp(parseFloat(p.get("tts_pitch", "1.0"), 1.0f), 0.6f, 1.5f); }
    static float volume(Prefs p) { return clamp(parseFloat(p.get("tts_volume", "1.0"), 1.0f), 0.0f, 1.0f); }

    private static float parseFloat(String s, float def) {
        try { return Float.parseFloat(s); } catch (Exception e) { return def; }
    }

    private static float clamp(float v, float min, float max) {
        return Math.max(min, Math.min(max, v));
    }

    static boolean isLikelyFemaleVoice(Voice v) {
        if (v == null) return false;
        String name = v.getName() == null ? "" : v.getName().toLowerCase(Locale.ROOT);
        Set<String> features = v.getFeatures();
        String feat = features == null ? "" : features.toString().toLowerCase(Locale.ROOT);
        if (feat.contains("female") || name.contains("female") || name.contains("woman")) return true;
        // Known Google TTS female voice suffixes across English, Bengali, and Hindi
        return name.matches(".*-(?:sfg|tpf|tpc|iom|iol|iob|ban|hia|hif|en-us-x-sfg|en-gb-x-gba|bn-bd-x-ban|hi-in-x-hia).*");
    }

    static void discoverTtsVoices(Context c, String langPref, DiscoveryListener listener) {
        final TextToSpeech[] holder = new TextToSpeech[1];
        holder[0] = new TextToSpeech(c.getApplicationContext(), status -> {
            List<TtsVoiceInfo> list = new ArrayList<>();
            String msg;
            if (status != TextToSpeech.SUCCESS || holder[0] == null) {
                msg = "Android TTS engine unavailable on this device.";
            } else {
                try {
                    Set<Voice> voices = holder[0].getVoices();
                    String langPrefix = normalizeLangPrefix(langPref);
                    if (voices != null) {
                        for (Voice v : voices) {
                            if (v == null || v.getLocale() == null) continue;
                            String loc = v.getLocale().toLanguageTag();
                            String l = v.getLocale().getLanguage();
                            if (!langPrefix.isEmpty() && !l.equalsIgnoreCase(langPrefix) && !l.equalsIgnoreCase("en")) {
                                continue;
                            }
                            boolean female = isLikelyFemaleVoice(v);
                            boolean offline = !v.isNetworkConnectionRequired();
                            String friendly = v.getLocale().getDisplayName() + (female ? " · Adult Female" : "")
                                    + (offline ? " (Offline)" : " (Network)") + " · " + v.getName();
                            list.add(new TtsVoiceInfo(v.getName(), friendly, loc, female, offline));
                        }
                    }
                    list.sort((a, b) -> {
                        int f = Boolean.compare(b.likelyFemale, a.likelyFemale);
                        if (f != 0) return f;
                        int o = Boolean.compare(b.offline, a.offline);
                        if (o != 0) return o;
                        return a.label.compareToIgnoreCase(b.label);
                    });
                    msg = list.isEmpty()
                            ? "No matching Android TTS voices installed. Install Google Speech Services voices in system settings."
                            : list.size() + " system TTS voices found.";
                } catch (Exception e) {
                    msg = "Could not query device TTS voices.";
                }
            }
            final String finalMsg = msg;
            if (holder[0] != null) {
                try { holder[0].shutdown(); } catch (Exception ignored) {}
            }
            ControlLane.ui.post(() -> listener.onVoices(list, finalMsg));
        });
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
        String name = (assistantName == null || assistantName.trim().isEmpty())
                ? ProfileStore.DEFAULT_ASSISTANT_NAME : assistantName.trim();
        String p = normalizeLangPrefix(lang);
        if ("bn".equals(p)) return "আসসালামু আলাইকুম। আমি " + name + ", AQEEL AI ভয়েস অ্যাসিস্ট্যান্ট। কীভাবে সাহায্য করতে পারি?";
        if ("hi".equals(p)) return "नमस्ते। मैं " + name + " हूँ, AQEEL AI वॉइस असिस्टेंट। मैं आपकी क्या मदद कर सकती हूँ?";
        return "Hello! I am " + name + ", your AQEEL AI assistant. How can I help you today?";
    }

    static void preview(Context c, Runnable finished) {
        Prefs p = new Prefs(c);
        speakInternal(c, sampleTextForLanguage(p.get("language", "en"), ProfileStore.assistantName(c)), true, finished);
    }

    static void speak(Context c, String text, Runnable finished) {
        speakInternal(c, text, false, finished);
    }

    private static void speakInternal(Context c, String text, boolean isPreview, Runnable finished) {
        stop();
        MyraService svc = MyraService.instance;
        if (svc != null) svc.stopWake();
        Prefs p = new Prefs(c);
        if (!isPreview && (!p.p.getBoolean("sound_enabled", true) || TriggerEngine.isNightQuietNow(c))) {
            if (finished != null) ControlLane.ui.post(finished);
            return;
        }
        final int token = epoch;
        final float rate = speed(p);
        final float pit = pitch(p);
        final float vol = volume(p);
        final String savedVoice = p.get("tts_voice", "");
        final String textLang = IdentityResponder.speechLocaleHint(text);
        final String lang = (!isPreview && ("bn".equals(textLang) || "hi".equals(textLang)))
                ? textLang : p.get("language", "en");
        final String spokenText = cleanForSpeech(text);
        if (spokenText.isEmpty()) {
            if (finished != null) ControlLane.ui.post(finished);
            return;
        }

        activeTts = new TextToSpeech(c.getApplicationContext(), status -> ControlLane.ui.post(() -> {
            if (token != epoch || activeTts == null) return;
            if (status != TextToSpeech.SUCCESS) {
                stop();
                if (finished != null) finished.run();
                return;
            }
            Voice picked = pickVoice(activeTts, savedVoice, lang);
            if (picked != null) {
                activeTts.setVoice(picked);
            } else {
                String prefix = normalizeLangPrefix(lang);
                Locale loc = "bn".equals(prefix) ? new Locale("bn", "BD")
                        : "hi".equals(prefix) ? new Locale("hi", "IN") : Locale.US;
                int res = activeTts.setLanguage(loc);
                if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
                    if (!isPreview && "bn".equals(prefix)) {
                        android.widget.Toast.makeText(c, "Offline Bengali TTS not installed. Read the result in AQEEL.", android.widget.Toast.LENGTH_LONG).show();
                        stop();
                        if (finished != null) finished.run();
                        return;
                    }
                    activeTts.setLanguage(Locale.US);
                }
            }
            activeTts.setSpeechRate(rate);
            activeTts.setPitch(pit);
            activeTts.setOnUtteranceProgressListener(new UtteranceProgressListener() {
                @Override public void onStart(String id) { speakStartedAt = android.os.SystemClock.elapsedRealtime(); currentEnergy = 0.72f; }
                @Override public void onDone(String id) { complete(); }
                @Override public void onError(String id) { complete(); }
                void complete() {
                    currentEnergy = 0f;
                    ControlLane.ui.post(() -> {
                        if (token == epoch) {
                            stop();
                            if (finished != null) finished.run();
                        }
                    });
                }
            });
            Bundle params = new Bundle();
            params.putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, vol);
            if (activeTts.speak(spokenText, TextToSpeech.QUEUE_FLUSH, params, "aqeel-tts") == TextToSpeech.ERROR) {
                stop();
                if (finished != null) finished.run();
            }
        }));
        ControlLane.ui.postDelayed(() -> {
            if (token == epoch) {
                stop();
                if (finished != null) finished.run();
            }
        }, 90_000);
    }

    private static Voice pickVoice(TextToSpeech tts, String savedId, String lang) {
        try {
            Set<Voice> voices = tts.getVoices();
            if (voices == null) return null;
            String prefix = normalizeLangPrefix(lang);
            if (!savedId.isEmpty()) {
                for (Voice v : voices) {
                    if (v != null && savedId.equals(v.getName())) {
                        if (prefix.isEmpty() || v.getLocale() == null || v.getLocale().getLanguage().equalsIgnoreCase(prefix)) {
                            return v;
                        }
                    }
                }
            }
            Voice fallback = null;
            for (Voice v : voices) {
                if (v == null || v.getLocale() == null) continue;
                if (!prefix.isEmpty() && !v.getLocale().getLanguage().equalsIgnoreCase(prefix)) continue;
                if (isLikelyFemaleVoice(v) && !v.isNetworkConnectionRequired()) return v;
                if (fallback == null && !v.isNetworkConnectionRequired()) fallback = v;
            }
            if (fallback != null) return fallback;
            for (Voice v : voices) {
                if (v != null && v.getLocale() != null && (prefix.isEmpty() || v.getLocale().getLanguage().equalsIgnoreCase(prefix))) {
                    return v;
                }
            }
            return null;
        } catch (Exception ignored) {
            return null;
        }
    }

    static void stop() {
        epoch++;
        currentEnergy = 0f;
        if (activeTts != null) {
            try { activeTts.stop(); } catch (Exception ignored) {}
            try { activeTts.shutdown(); } catch (Exception ignored) {}
            activeTts = null;
        }
    }
}
