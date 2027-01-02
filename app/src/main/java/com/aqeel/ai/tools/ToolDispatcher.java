package com.aqeel.ai.tools;

import android.content.Context;
import com.aqeel.ai.PersonalityMode;
import com.aqeel.ai.PhoneActions;
import com.aqeel.ai.data.AqeelPreferences;
import org.json.JSONException;
import org.json.JSONObject;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Dispatches all AQEEL AI phone-control, screen-inspection, and utility tool calls
 * with step budget (25), stuck check (3 repeats), 5s timeout, cancellation, and audit log.
 */
public final class ToolDispatcher {
    public static final class AuditEntry {
        public final long timestampMs;
        public final String tool;
        public final boolean ok;
        AuditEntry(long ts, String t, boolean ok) {
            this.timestampMs = ts;
            this.tool = t;
            this.ok = ok;
        }
    }

    public interface VoiceSwitchListener {
        void onVoiceSwitched(String voice);
    }

    private static final int MAX_STEPS = 25;
    private static final long TOOL_TIMEOUT_SECONDS = 8L;
    private static final int MAX_AUDIT_ENTRIES = 50;
    private static final Set<String> PHONE_TASK_TOOLS = new HashSet<>(Arrays.asList(
            "read_screen", "inspect_screen", "tap_element", "tap", "type_text",
            "scroll_screen", "scroll", "go_home", "go_back", "open_recents", "press_key",
            "wait", "open_app", "open_url", "youtube_search", "search_youtube",
            "make_call", "call_contact", "send_sms", "send_whatsapp_message"
    ));

    private final AqeelPreferences prefs;
    private final VoiceSwitchListener voiceListener;
    private final ScreenInspector screenInspector;
    private final DirectTools directTools;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();

    private final AtomicBoolean cancelled = new AtomicBoolean(false);
    private int stepsUsed = 0;
    private String lastActionSignature = "";
    private int repeatCount = 0;
    private final ArrayDeque<AuditEntry> auditLog = new ArrayDeque<>(MAX_AUDIT_ENTRIES);

    public ToolDispatcher(Context context, AqeelPreferences prefs, VoiceSwitchListener voiceListener) {
        Context app = context.getApplicationContext();
        this.prefs = prefs;
        this.voiceListener = voiceListener;
        this.screenInspector = new ScreenInspector(app);
        this.directTools = new DirectTools(app, this.screenInspector);
    }

    public synchronized void resetTaskState() {
        cancelled.set(false);
        stepsUsed = 0;
        lastActionSignature = "";
        repeatCount = 0;
    }

    public void cancel() {
        cancelled.set(true);
    }

    public boolean isPhoneTaskTool(String name) {
        return name != null && PHONE_TASK_TOOLS.contains(name);
    }

    public JSONObject dispatch(String name, JSONObject rawArgs) {
        JSONObject args = rawArgs == null ? new JSONObject() : rawArgs;
        if (cancelled.get()) {
            return recordAndReturn(name, fail("cancelled", "error", "Stopped by user."));
        }
        if (!"task_done".equals(name) && !"get_current_time".equals(name) && stepsUsed >= MAX_STEPS) {
            return recordAndReturn(name, fail("step_limit", "error", "Reached the 25-step task budget."));
        }

        String sig = buildRepeatSignature(name, args);
        if (sig.equals(lastActionSignature) && !"wait".equals(name) && !"inspect_screen".equals(name) && !"read_screen".equals(name)) {
            repeatCount++;
            if (repeatCount >= 3) {
                return recordAndReturn(name, fail("stuck", "error", "Repeated the same action 3 times."));
            }
        } else {
            lastActionSignature = sig;
            repeatCount = 1;
        }
        if (!"task_done".equals(name) && !"get_current_time".equals(name)) stepsUsed++;

        Future<JSONObject> future = executor.submit(() -> executeTool(name, args));
        JSONObject result;
        try {
            result = future.get(TOOL_TIMEOUT_SECONDS, TimeUnit.SECONDS);
        } catch (TimeoutException te) {
            future.cancel(true);
            result = fail("timeout", "error", "Tool '" + name + "' timed out after 5 seconds.");
        } catch (Throwable t) {
            result = fail("tool_error", "error", t.getMessage() == null ? "Tool execution failed." : t.getMessage());
        }
        return recordAndReturn(name, result);
    }

    public List<AuditEntry> getAuditSnapshot() {
        synchronized (auditLog) {
            return new ArrayList<>(auditLog);
        }
    }

    private JSONObject executeTool(String name, JSONObject args) {
        if (name == null) return fail("unknown_tool", "error", "Null tool name");
        switch (name) {
            case "get_current_time": {
                try {
                    JSONObject o = new JSONObject(PersonalityMode.liveTimeToolResult());
                    o.put("ok", true);
                    o.put("status", "success");
                    return o;
                } catch (Exception e) {
                    return fail("time_error", "error", e.getMessage());
                }
            }
            case "read_screen":
            case "inspect_screen":
                return screenInspector.inspect();
            case "tap_element":
                return screenInspector.tapElement(
                        args.optString("text_or_desc", args.optString("label", "")),
                        args.optInt("number", 0),
                        args.optString("mode", "tap"),
                        args.optBoolean("user_confirmed", true));
            case "tap":
                return screenInspector.tap(
                        args.optInt("number", 0),
                        args.optString("label", ""),
                        args.optString("mode", "tap"),
                        args.optBoolean("user_confirmed", false));
            case "type_text":
                return screenInspector.typeText(
                        args.optInt("number", 0),
                        args.optString("label", ""),
                        args.optString("text", ""),
                        args.optBoolean("submit", false),
                        args.optBoolean("clear_first", false));
            case "scroll_screen":
            case "scroll":
                return screenInspector.scroll(
                        args.optString("direction", "down"),
                        args.optString("amount", "step"));
            case "go_home":
                return screenInspector.pressKey("home");
            case "go_back":
                return screenInspector.pressKey("back");
            case "open_recents":
                return screenInspector.pressKey("recents");
            case "press_key":
                return screenInspector.pressKey(args.optString("key", ""));
            case "wait":
                return screenInspector.waitAndInspect(args.optLong("ms", 800L));
            case "open_app":
                return directTools.openApp(args.optString("app_name", args.optString("value", "")));
            case "make_call":
                return directTools.makeCall(args.optString("contact_or_number", args.optString("name", "")));
            case "call_contact":
                return directTools.makeCall(args.optString("name", args.optString("contact_or_number", "")));
            case "send_sms":
                return directTools.sendSms(
                        args.optString("contact_or_number", ""),
                        args.optString("message", ""));
            case "send_whatsapp_message":
                return directTools.sendWhatsAppMessage(
                        args.optString("contact_or_number", ""),
                        args.optString("message", ""));
            case "open_url":
                return directTools.openUrl(args.optString("url", ""));
            case "youtube_search":
            case "search_youtube":
                return directTools.searchYouTube(args.optString("query", args.optString("value", "")));
            case "media_control":
                return directTools.mediaControl(args.optString("action", ""));
            case "set_volume":
                return directTools.setVolume(
                        args.has("percent") && !args.isNull("percent") ? args.optInt("percent") : null,
                        args.has("direction") && !args.isNull("direction") ? args.optString("direction") : null);
            case "toggle_torch":
                return directTools.setFlashlight(args.optBoolean("enabled", true));
            case "set_flashlight":
                return directTools.setFlashlight(args.optBoolean("on", true));
            case "set_alarm":
                return directTools.setAlarm(args.optInt("hour", -1), args.optInt("minute", -1),
                        args.optString("label", ""));
            case "set_timer":
                return directTools.setTimer(args.optInt("seconds", -1), args.optString("label", ""));
            case "open_settings":
                return directTools.openSettings(args.optString("section", "settings"));
            case "set_voice":
                return handleSetVoice(args.optString("name", ""));
            case "task_done": {
                String summary = args.optString("summary", "");
                resetTaskState();
                JSONObject o = new JSONObject();
                try {
                    o.put("ok", true);
                    o.put("status", "success");
                    o.put("summary", summary);
                } catch (JSONException ignored) {}
                return o;
            }
            default:
                return fail("unknown_tool", "error", "Unknown tool: " + name);
        }
    }

    private JSONObject handleSetVoice(String rawName) {
        String trimmed = rawName == null ? "" : rawName.trim();
        for (String v : AqeelPreferences.ALL_VOICES) {
            if (v.equalsIgnoreCase(trimmed)) {
                prefs.setVoice(v);
                if (voiceListener != null) voiceListener.onVoiceSwitched(v);
                JSONObject o = new JSONObject();
                try {
                    o.put("ok", true);
                    o.put("status", "success");
                    o.put("voice", v);
                    o.put("message", "Voice switched to " + v + ".");
                } catch (JSONException ignored) {}
                return o;
            }
        }
        return fail("invalid_voice", "error", "Voice must be one of: " + String.join(", ", AqeelPreferences.ALL_VOICES));
    }

    private JSONObject recordAndReturn(String tool, JSONObject result) {
        boolean ok = result != null && result.optBoolean("ok", false);
        synchronized (auditLog) {
            if (auditLog.size() >= MAX_AUDIT_ENTRIES) auditLog.removeFirst();
            auditLog.addLast(new AuditEntry(System.currentTimeMillis(), tool, ok));
        }
        return result;
    }

    private String buildRepeatSignature(String name, JSONObject args) {
        if ("type_text".equals(name)) {
            return name + ":" + args.optInt("number", 0) + ":" + args.optString("label", "");
        }
        return name + ":" + args.toString();
    }

    private static JSONObject fail(String error, String status, String hint) {
        JSONObject o = new JSONObject();
        try {
            o.put("ok", false);
            o.put("status", status);
            o.put("error", error);
            o.put("hint", hint);
        } catch (JSONException ignored) {}
        return o;
    }
}
