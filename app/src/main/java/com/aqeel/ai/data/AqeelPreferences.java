package com.aqeel.ai.data;

import android.content.Context;
import com.aqeel.ai.Prefs;

/** AQEEL AI preferences wrapper backed by encrypted/private `aqeel_prefs` storage. */
public final class AqeelPreferences {
    public static final String[] ALL_VOICES = {
            "Aoede", "Kore", "Zephyr", "Leda", "Puck", "Charon", "Fenrir", "Orus"
    };

    private final Prefs prefs;

    public AqeelPreferences(Context context) {
        this.prefs = new Prefs(context.getApplicationContext());
    }

    public Prefs raw() {
        return prefs;
    }

    public String getVoice() {
        return prefs.get("voice", "Aoede");
    }

    public void setVoice(String voice) {
        prefs.setCommit("voice", voice);
    }

    public String getApiKey() {
        return prefs.secret("gemini");
    }

    public boolean isPhoneActionsEnabled() {
        return prefs.flag("phone_actions");
    }

    public boolean isDirectTouchEnabled() {
        return prefs.flag("direct_touch");
    }

    public boolean isExplicitVoiceSendEnabled() {
        return prefs.flag("voice_send");
    }

    public boolean isDirectCallEnabled() {
        return prefs.flag("direct_call");
    }
}
