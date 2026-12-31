package com.cybertitanium.myra;

import android.content.Context;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.List;

/** Bounded local chat transcript storage with user-controlled deletion. */
final class ChatStore {
    static final class Entry {
        final boolean fromUser;
        final String text, tag;
        final long time;
        Entry(boolean fromUser, String text, String tag, long time) {
            this.fromUser = fromUser;
            this.text = text;
            this.tag = tag;
            this.time = time;
        }
    }

    private static final String KEY = "chat_history_v1";
    private static final String GREETING = "Hi! What can I do for you?";

    static List<Entry> list(Context c) {
        List<Entry> out = new ArrayList<>();
        try {
            JSONArray arr = new JSONArray(new Prefs(c).get(KEY, "[]"));
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                out.add(new Entry(o.optBoolean("u"), o.optString("t"), o.optString("g"), o.optLong("ts")));
            }
        } catch (Exception ignored) {}
        if (out.isEmpty()) {
            out.add(new Entry(false, GREETING, "AQEEL", System.currentTimeMillis()));
        }
        return out;
    }

    static void add(Context c, boolean fromUser, String text, String tag) {
        if (text == null || text.trim().isEmpty()) return;
        try {
            Prefs prefs = new Prefs(c);
            JSONArray arr = new JSONArray(prefs.get(KEY, "[]"));
            if (arr.length() == 0) {
                arr.put(new JSONObject().put("u", false).put("t", GREETING).put("g", "AQEEL").put("ts", System.currentTimeMillis()));
            }
            arr.put(new JSONObject().put("u", fromUser).put("t", text.trim()).put("g", tag == null ? "" : tag).put("ts", System.currentTimeMillis()));
            JSONArray bounded = new JSONArray();
            int start = Math.max(0, arr.length() - 100);
            for (int i = start; i < arr.length(); i++) bounded.put(arr.get(i));
            prefs.set(KEY, bounded.toString());
        } catch (Exception ignored) {}
    }

    static String lastSnippet(Context c) {
        List<Entry> all = list(c);
        if (all.isEmpty()) return GREETING;
        String last = all.get(all.size() - 1).text.replace('\n', ' ').trim();
        return last.length() > 28 ? last.substring(0, 26) + "..." : last;
    }

    static void clear(Context c) {
        new Prefs(c).set(KEY, "[]");
    }
}
