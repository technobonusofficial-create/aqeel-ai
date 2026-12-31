package com.cybertitanium.myra;

import android.content.Context;
import android.speech.tts.TextToSpeech;

/** Backward-compatible local speech wrapper delegating to VoiceStudio controls. */
final class PrivateSpeech {
    static TextToSpeech speech;

    static boolean isSpeaking() {
        return VoiceStudio.isSpeaking();
    }

    static void speak(Context c, String text, Runnable finished) {
        VoiceStudio.speak(c, text, finished);
    }

    static void stop() {
        VoiceStudio.stop();
    }
}
