package com.aqeel.ai.live;

import com.aqeel.ai.data.AqeelPreferences;
import com.aqeel.ai.PersonalityMode;
import com.aqeel.ai.PhoneActions;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import java.util.*;

/**
 * Builds unified Gemini Live & REST Chat functionDeclarations covering all AQEEL AI
 * phone-control, accessibility automation, and live clock tools.
 */
public final class ToolDeclarations {
    private ToolDeclarations() {}

    public static JSONArray buildFunctionDeclarations() {
        JSONArray arr = new JSONArray();
        try {
            // Core Phone Control & Automation Tools
            arr.put(decl("open_app", "Open an installed app by display name (e.g., YouTube, WhatsApp, Chrome, Settings).",
                    map("app_name", prop("string", "Display name of the installed app", null)),
                    Arrays.asList("app_name")));

            arr.put(decl("youtube_search", "Search YouTube directly for videos, songs, channels, or tutorials.",
                    map("query", prop("string", "Exact YouTube search query", null)),
                    Arrays.asList("query")));

            arr.put(decl("make_call", "Place a real phone call to a contact name or phone number.",
                    map("contact_or_number", prop("string", "Contact name or phone number", null)),
                    Arrays.asList("contact_or_number")));

            arr.put(decl("call_contact", "Place a call to a contact by name or phone number.",
                    map("name", prop("string", "Contact name or phone number", null),
                        "user_confirmed", prop("boolean", "Optional confirmation flag", null)),
                    Arrays.asList("name")));

            arr.put(decl("send_sms", "Send a real SMS text message to a contact name or phone number.",
                    map("contact_or_number", prop("string", "Contact name or phone number", null),
                        "message", prop("string", "Exact SMS message text", null)),
                    Arrays.asList("contact_or_number", "message")));

            arr.put(decl("send_whatsapp_message", "Open WhatsApp for a contact/number and send the dictated message.",
                    map("contact_or_number", prop("string", "Contact name or phone number", null),
                        "message", prop("string", "Exact WhatsApp message text", null)),
                    Arrays.asList("contact_or_number", "message")));

            arr.put(decl("read_screen", "Read visible text and interactive elements on the current phone screen.",
                    null, null));

            arr.put(decl("inspect_screen", "Inspect numbered interactive elements on the current screen before tapping or typing.",
                    null, null));

            arr.put(decl("tap_element", "Tap a visible element on screen by its text/description or element number.",
                    map("text_or_desc", prop("string", "Visible button/link text or content description", null),
                        "number", prop("integer", "Optional 1-based index from inspect_screen", null),
                        "mode", prop("string", "tap or long_press", Arrays.asList("tap", "long_press"))),
                    null));

            arr.put(decl("tap", "Tap or long-press an element from inspect_screen.",
                    map("number", prop("integer", "1-based element number from inspect_screen", null),
                        "label", prop("string", "Exact element label from inspect_screen", null),
                        "mode", prop("string", "tap or long_press", Arrays.asList("tap", "long_press")),
                        "user_confirmed", prop("boolean", "True after user confirmation for risky taps", null)),
                    Arrays.asList("number", "label")));

            arr.put(decl("type_text", "Type text into a focused or numbered editable input field on screen.",
                    map("text", prop("string", "Text to type", null),
                        "number", prop("integer", "Optional 1-based element number", null),
                        "label", prop("string", "Optional exact element label", null),
                        "submit", prop("boolean", "Submit/enter after typing", null),
                        "clear_first", prop("boolean", "Clear existing text first", null)),
                    Arrays.asList("text")));

            arr.put(decl("scroll_screen", "Scroll the current screen in the given direction.",
                    map("direction", prop("string", "Scroll direction", Arrays.asList("down", "up", "left", "right")),
                        "amount", prop("string", "step or page", Arrays.asList("step", "page"))),
                    Arrays.asList("direction")));

            arr.put(decl("scroll", "Scroll the current screen.",
                    map("direction", prop("string", "Scroll direction", Arrays.asList("down", "up", "left", "right")),
                        "amount", prop("string", "step or page", Arrays.asList("step", "page"))),
                    Arrays.asList("direction")));

            arr.put(decl("go_home", "Navigate to the phone home screen.", null, null));
            arr.put(decl("go_back", "Navigate back one screen.", null, null));
            arr.put(decl("open_recents", "Open the recent apps switcher.", null, null));

            arr.put(decl("press_key", "Press a global navigation or IME key.",
                    map("key", prop("string", "Key name", Arrays.asList("back", "home", "recents", "notifications", "enter"))),
                    Arrays.asList("key")));

            arr.put(decl("toggle_torch", "Turn the device flashlight on or off.",
                    map("enabled", prop("boolean", "True for ON, false for OFF", null)),
                    Arrays.asList("enabled")));

            arr.put(decl("set_flashlight", "Turn the device flashlight on or off.",
                    map("on", prop("boolean", "True for ON, false for OFF", null)),
                    Arrays.asList("on")));

            arr.put(decl("set_volume", "Set or adjust device media volume.",
                    map("percent", prop("integer", "Target volume 0..100", null),
                        "direction", prop("string", "up, down, mute, or unmute", Arrays.asList("up", "down", "mute", "unmute"))),
                    null));

            arr.put(decl("open_settings", "Open Android device settings or a specific settings section.",
                    map("section", prop("string", "Settings section", Arrays.asList("settings", "wifi", "bluetooth", "display", "sound", "accessibility", "notifications"))),
                    Arrays.asList("section")));

            arr.put(decl("open_url", "Open an HTTP/HTTPS URL.",
                    map("url", prop("string", "URL to open", null)),
                    Arrays.asList("url")));

            arr.put(decl("media_control", "Control active media playback.",
                    map("action", prop("string", "Media action", Arrays.asList("play", "pause", "play_pause", "next", "previous", "stop"))),
                    Arrays.asList("action")));

            arr.put(decl("set_alarm", "Set an alarm using the Clock app.",
                    map("hour", prop("integer", "Hour 0..23", null),
                        "minute", prop("integer", "Minute 0..59", null),
                        "label", prop("string", "Optional alarm label", null)),
                    Arrays.asList("hour", "minute")));

            arr.put(decl("set_timer", "Start a countdown timer.",
                    map("seconds", prop("integer", "Duration in seconds", null),
                        "label", prop("string", "Optional timer label", null)),
                    Arrays.asList("seconds")));

            arr.put(decl("set_voice", "Switch AQEEL AI's voice to one of the 8 official cloud voices.",
                    map("name", prop("string", "Cloud voice name", Arrays.asList(AqeelPreferences.ALL_VOICES))),
                    Arrays.asList("name")));

            arr.put(decl("wait", "Wait briefly for a loading screen to settle and re-inspect it.",
                    map("ms", prop("integer", "Milliseconds 200..2500", null)),
                    Arrays.asList("ms")));

            arr.put(decl("task_done", "Complete a multi-step automation task and reset step budget.",
                    map("summary", prop("string", "Short plain-language summary", null)),
                    Arrays.asList("summary")));

            arr.put(PersonalityMode.timeToolDeclaration());
            arr.put(PhoneActions.declaration());
        } catch (JSONException ignored) {}
        return arr;
    }

    private static Map<String, JSONObject> map(Object... items) {
        Map<String, JSONObject> m = new LinkedHashMap<>();
        for (int i = 0; i < items.length; i += 2) {
            m.put((String) items[i], (JSONObject) items[i + 1]);
        }
        return m;
    }

    private static JSONObject decl(String name, String description, Map<String, JSONObject> props, List<String> required) throws JSONException {
        JSONObject obj = new JSONObject();
        obj.put("name", name);
        obj.put("description", description);
        if (props != null && !props.isEmpty()) {
            JSONObject params = new JSONObject();
            params.put("type", "OBJECT");
            JSONObject propObj = new JSONObject();
            for (Map.Entry<String, JSONObject> e : props.entrySet()) {
                propObj.put(e.getKey(), e.getValue());
            }
            params.put("properties", propObj);
            if (required != null && !required.isEmpty()) {
                JSONArray req = new JSONArray();
                for (String r : required) req.put(r);
                params.put("required", req);
            }
            obj.put("parameters", params);
        }
        return obj;
    }

    private static JSONObject prop(String type, String description, List<String> enumValues) throws JSONException {
        JSONObject p = new JSONObject();
        p.put("type", type.toUpperCase(Locale.ROOT));
        p.put("description", description);
        if (enumValues != null && !enumValues.isEmpty()) {
            JSONArray a = new JSONArray();
            for (String v : enumValues) a.put(v);
            p.put("enum", a);
        }
        return p;
    }
}
