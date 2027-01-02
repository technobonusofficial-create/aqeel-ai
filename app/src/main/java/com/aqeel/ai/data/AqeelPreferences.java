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

    public static final String KEY_PRIME_CONTACTS = "prime_contacts_json";
    public static final String DEFAULT_PRIME_CONTACTS_JSON =
            "[{\"name\":\"Abbu\",\"number\":\"+919000000000\"},{\"name\":\"Mom\",\"number\":\"+919000000001\"}]";

    public boolean isDirectCallEnabled() {
        return prefs.flag("direct_call");
    }

    public String getPrimeContactsJson() {
        String raw = prefs.get(KEY_PRIME_CONTACTS, "");
        return raw.trim().isEmpty() ? DEFAULT_PRIME_CONTACTS_JSON : raw;
    }

    public void setPrimeContactsJson(String json) {
        if (json != null && !json.trim().isEmpty()) {
            prefs.setCommit(KEY_PRIME_CONTACTS, json.trim());
        }
    }
}
