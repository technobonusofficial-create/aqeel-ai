package com.cybertitanium.myra;

import android.content.Context;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.*;

/**
 * User-editable custom voice/text automation triggers with explicit conditions,
 * supported actions, enable/disable state, and consent gating for sensitive steps.
 */
final class CustomTriggerStore {
    static final String TYPE_OPEN_APP = "open_app";
    static final String TYPE_COMMAND = "direct_command";
    static final String TYPE_SPEAK = "speak_note";
    static final String TYPE_TORCH = "toggle_torch";
    static final String TYPE_BUSY = "busy_mode";
    static final String TYPE_ASK_AI = "ask_ai";

    static final String[] TYPES = {
            TYPE_OPEN_APP, TYPE_COMMAND, TYPE_SPEAK, TYPE_TORCH, TYPE_BUSY, TYPE_ASK_AI
    };

    static String typeLabel(String type) {
        switch (type == null ? "" : type) {
            case TYPE_OPEN_APP: return "Open App";
            case TYPE_COMMAND: return "Device Command";
            case TYPE_SPEAK: return "Speak Note";
            case TYPE_TORCH: return "Toggle Flashlight";
            case TYPE_BUSY: return "Busy Mode (30m)";
            case TYPE_ASK_AI: return "Ask AQEEL AI";
            default: return "Action";
        }
    }

    static final class Rule {
        final String id, name, phrase, actionType, target;
        final boolean enabled, requireConfirm;

        Rule(String id, String name, String phrase, String actionType, String target, boolean enabled, boolean requireConfirm) {
            this.id = id;
            this.name = name;
            this.phrase = phrase;
            this.actionType = actionType;
            this.target = target;
            this.enabled = enabled;
            this.requireConfirm = requireConfirm;
        }

        boolean sensitive() {
            if (requireConfirm || TYPE_BUSY.equals(actionType)) return true;
            String t = target == null ? "" : target.toLowerCase(Locale.ROOT);
            return t.contains("call") || t.contains("sms") || t.contains("send") || t.contains("কল") || t.contains("মেসেজ");
        }

        String summary() {
            return "When you say/type \"" + phrase + "\" → " + typeLabel(actionType)
                    + (target.isEmpty() ? "" : ": " + target)
                    + (sensitive() ? " (Requires confirmation)" : "");
        }
    }

    private static final String KEY = "custom_triggers_v1";

    static List<Rule> list(Context c) {
        List<Rule> out = new ArrayList<>();
        try {
            JSONArray arr = new JSONArray(new Prefs(c).get(KEY, "[]"));
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                out.add(new Rule(
                        o.optString("id"),
                        o.optString("name"),
                        o.optString("phrase"),
                        o.optString("type", TYPE_COMMAND),
                        o.optString("target"),
                        o.optBoolean("enabled", true),
                        o.optBoolean("confirm", false)
                ));
            }
        } catch (Exception ignored) {}
        return out;
    }

    static void saveAll(Context c, List<Rule> rules) {
        JSONArray arr = new JSONArray();
        for (Rule r : rules) {
            try {
                arr.put(new JSONObject()
                        .put("id", r.id)
                        .put("name", r.name)
                        .put("phrase", r.phrase)
                        .put("type", r.actionType)
                        .put("target", r.target)
                        .put("enabled", r.enabled)
                        .put("confirm", r.requireConfirm));
            } catch (Exception ignored) {}
        }
        new Prefs(c).set(KEY, arr.toString());
    }

    static void upsert(Context c, Rule rule) {
        List<Rule> all = list(c);
        boolean replaced = false;
        for (int i = 0; i < all.size(); i++) {
            if (all.get(i).id.equals(rule.id)) {
                all.set(i, rule);
                replaced = true;
                break;
            }
        }
        if (!replaced) all.add(rule);
        saveAll(c, all);
    }

    static void setEnabled(Context c, String id, boolean enabled) {
        List<Rule> all = list(c);
        for (int i = 0; i < all.size(); i++) {
            Rule r = all.get(i);
            if (r.id.equals(id)) {
                all.set(i, new Rule(r.id, r.name, r.phrase, r.actionType, r.target, enabled, r.requireConfirm));
                break;
            }
        }
        saveAll(c, all);
    }

    static void delete(Context c, String id) {
        List<Rule> all = list(c);
        all.removeIf(r -> r.id.equals(id));
        saveAll(c, all);
    }

    static Rule match(Context c, String input) {
        if (input == null || input.trim().isEmpty()) return null;
        String norm = QueryText.commandPrefix(input.trim()).toLowerCase(Locale.ROOT);
        for (Rule r : list(c)) {
            if (!r.enabled || r.phrase.trim().isEmpty()) continue;
            if (norm.equals(r.phrase.trim().toLowerCase(Locale.ROOT))) return r;
        }
        return null;
    }

    static int enabledCount(Context c) {
        int n = 0;
        for (Rule r : list(c)) if (r.enabled) n++;
        return n;
    }
}
