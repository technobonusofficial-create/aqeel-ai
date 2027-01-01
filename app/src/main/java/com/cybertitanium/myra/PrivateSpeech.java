package com.cybertitanium.myra;

import android.content.Context;

/** Backward-compatible speech wrapper delegating exclusively to Cloud VoiceStudio. */
final class PrivateSpeech {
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
