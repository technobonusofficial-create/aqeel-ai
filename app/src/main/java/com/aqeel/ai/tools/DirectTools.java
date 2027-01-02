package com.aqeel.ai.tools;

import android.Manifest;
import android.app.SearchManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraManager;
import android.media.AudioManager;
import android.net.Uri;
import android.os.Build;
import android.os.SystemClock;
import android.provider.AlarmClock;
import android.provider.Settings;
import android.telephony.PhoneNumberUtils;
import android.view.KeyEvent;
import android.widget.Toast;
import com.aqeel.ai.AqeelService;
import com.aqeel.ai.ControlLane;
import com.aqeel.ai.PhoneActions;
import com.aqeel.ai.SmsSender;
import com.aqeel.ai.service.AqeelAccessibilityService;
import org.json.JSONException;
import org.json.JSONObject;
import java.util.*;

/**
 * Direct Android phone-control & automation tools (open_app, make_call, send_sms,
 * send_whatsapp_message, toggle_torch, set_volume, open_settings, alarm, timer, media).
 */
public final class DirectTools {
    private final Context context;
    private final ScreenInspector screenInspector;

    public DirectTools(Context context) {
        this(context, new ScreenInspector(context.getApplicationContext()));
    }

    public DirectTools(Context context, ScreenInspector screenInspector) {
        this.context = context.getApplicationContext();
        this.screenInspector = screenInspector;
    }

    public JSONObject openApp(String appName) {
        String query = appName == null ? "" : appName.trim();
        if (query.isEmpty()) return fail("invalid_arg", "error", "app_name is required.");
        if (BlockedApps.isBlockedAppOrPackage(null, query)) {
            return fail("blocked_app", "error", "Opening banking, payment, wallet, or password apps is blocked.");
        }

        // First check multilingual / Bangla alias + cached catalog intent
        Intent intent = PhoneActions.appIntent(context, query, true);
        String resolvedPkg = intent != null && intent.getComponent() != null
                ? intent.getComponent().getPackageName()
                : (intent != null ? intent.getPackage() : null);

        if (intent == null) {
            PackageManager pm = context.getPackageManager();
            Intent main = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
            List<ResolveInfo> candidates = pm.queryIntentActivities(main, PackageManager.MATCH_ALL);
            ResolveInfo matched = null;
            for (ResolveInfo ri : candidates) {
                CharSequence lbl = ri.loadLabel(pm);
                if (lbl != null && lbl.toString().equalsIgnoreCase(query)) {
                    matched = ri;
                    break;
                }
            }
            if (matched == null) {
                String low = query.toLowerCase(Locale.ROOT);
                for (ResolveInfo ri : candidates) {
                    CharSequence lbl = ri.loadLabel(pm);
                    if (lbl != null && lbl.toString().toLowerCase(Locale.ROOT).contains(low)) {
                        matched = ri;
                        break;
                    }
                }
            }
            if (matched != null) {
                resolvedPkg = matched.activityInfo.packageName;
                String lbl = String.valueOf(matched.loadLabel(pm));
                if (BlockedApps.isBlockedAppOrPackage(resolvedPkg, lbl)) {
                    return fail("blocked_app", "error", "Sensitive financial or credential app is blocked.");
                }
                intent = pm.getLaunchIntentForPackage(resolvedPkg);
            }
        }

        if (intent == null) {
            return fail("app_not_found", "error", "No installed launcher app matching '" + query + "'.");
        }
        if (BlockedApps.isBlockedAppOrPackage(resolvedPkg, query)) {
            return fail("blocked_app", "error", "Sensitive financial or credential app is blocked.");
        }
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            PhoneActions.launchIntent(context, intent);
            return ok("Opened " + query, Collections.singletonMap("package", resolvedPkg == null ? "" : resolvedPkg));
        } catch (Exception e) {
            return fail("launch_failed", "error", "Failed to launch app: " + e.getMessage());
        }
    }

    public JSONObject makeCall(String contactOrNumber) {
        String query = contactOrNumber == null ? "" : PhoneActions.asciiDigits(contactOrNumber).trim();
        if (query.isEmpty()) return fail("invalid_arg", "error", "Contact name or number is required.");

        boolean looksLikeNumber = query.replaceAll("[^0-9]", "").length() >= 7;
        String[] required = looksLikeNumber
                ? new String[]{Manifest.permission.CALL_PHONE}
                : new String[]{Manifest.permission.READ_CONTACTS, Manifest.permission.CALL_PHONE};
        String[] missing = PermissionProxyActivity.missingPermissions(context, required);
        if (missing.length > 0) {
            PermissionProxyActivity.requestNonBlocking(context, missing);
            return fail("permission_required", "permission_required",
                    "Requested runtime permission. Ask the user to tap Allow on the permission popup.");
        }

        ContactHelper.Match match = looksLikeNumber ? null : ContactHelper.findBestMatch(context, query);
        String number = looksLikeNumber ? query.replaceAll("[^+0-9]", "") : (match != null ? match.number : null);
        String resolvedName = match != null ? match.displayName : query;
        if (number == null || number.replaceAll("[^0-9]", "").length() < 3) {
            return fail("contact_not_found", "not_found", "No contact found matching '" + query + "'.");
        }
        if (PhoneNumberUtils.isEmergencyNumber(number)) {
            return fail("emergency_number", "error", "Please dial emergency numbers manually.");
        }
        try {
            Intent intent = new Intent(Intent.ACTION_CALL, Uri.parse("tel:" + number));
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            PhoneActions.launchIntent(context, intent);
            AqeelService svc = AqeelService.instance;
            if (svc != null) svc.pauseForCall();
            Map<String, String> extras = new HashMap<>();
            extras.put("number", number);
            extras.put("contact", resolvedName);
            return ok("Calling " + resolvedName, extras);
        } catch (Exception e) {
            return fail("call_failed", "error", "Could not place call: " + e.getMessage());
        }
    }

    public JSONObject sendSms(String contactOrNumber, String message) {
        String query = contactOrNumber == null ? "" : PhoneActions.asciiDigits(contactOrNumber).trim();
        String msg = message == null ? "" : message.trim();
        if (query.isEmpty() || msg.isEmpty()) {
            return fail("invalid_arg", "error", "Both recipient and message are required.");
        }
        boolean looksLikeNumber = query.replaceAll("[^0-9]", "").length() >= 7;
        if (!looksLikeNumber && context.checkSelfPermission(Manifest.permission.READ_CONTACTS) != PackageManager.PERMISSION_GRANTED) {
            String[] missing = PermissionProxyActivity.missingPermissions(context, new String[]{Manifest.permission.READ_CONTACTS});
            if (missing.length > 0) {
                PermissionProxyActivity.requestNonBlocking(context, missing);
                return fail("permission_required", "permission_required",
                        "Requested Contacts permission to look up SMS recipient. Tap Allow on the popup.");
            }
        }
        ContactHelper.Match match = looksLikeNumber ? null : ContactHelper.findBestMatch(context, query);
        String number = looksLikeNumber ? query.replaceAll("[^+0-9]", "") : (match != null ? match.number : null);
        if (number == null || number.replaceAll("[^0-9]", "").length() < 7) {
            return fail("contact_not_found", "not_found", "No valid phone number found for '" + query + "'.");
        }
        if (context.checkSelfPermission(Manifest.permission.SEND_SMS) == PackageManager.PERMISSION_GRANTED) {
            String res = SmsSender.send(context, number, msg);
            return ok(res, Collections.singletonMap("number", number));
        }
        // Modern Android compliant SMS intent fallback (opens default SMS app pre-filled without forcing SEND_SMS)
        Intent smsIntent = new Intent(Intent.ACTION_VIEW, Uri.parse("smsto:" + number))
                .putExtra("sms_body", msg)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        PhoneActions.launchIntent(context, smsIntent);
        return ok("Opened Messages for " + query + " with your text ready to send.", Collections.singletonMap("number", number));
    }

    public JSONObject sendWhatsAppMessage(String contactOrNumber, String message) {
        String query = contactOrNumber == null ? "" : PhoneActions.asciiDigits(contactOrNumber).trim();
        String msg = message == null ? "" : message.trim();
        if (query.isEmpty() || msg.isEmpty()) {
            return fail("invalid_arg", "error", "Both recipient and message are required.");
        }
        boolean looksLikeNumber = query.replaceAll("[^0-9]", "").length() >= 7;
        if (!looksLikeNumber) {
            String[] missing = PermissionProxyActivity.missingPermissions(context, new String[]{Manifest.permission.READ_CONTACTS});
            if (missing.length > 0) {
                PermissionProxyActivity.requestNonBlocking(context, missing);
                return fail("permission_required", "permission_required",
                        "Requested Contacts permission to look up WhatsApp number. Tap Allow on the popup.");
            }
        }
        ContactHelper.Match match = looksLikeNumber ? null : ContactHelper.findBestMatch(context, query);
        String rawNumber = looksLikeNumber ? query.replaceAll("[^+0-9]", "") : (match != null ? match.number : null);
        String resolvedName = match != null ? match.displayName : query;
        if (rawNumber == null || rawNumber.replaceAll("[^0-9]", "").length() < 7) {
            return fail("contact_not_found", "not_found", "No contact number found matching '" + query + "'.");
        }
        String waNum = formatWhatsAppDigits(rawNumber);
        Uri uri = Uri.parse("https://api.whatsapp.com/send?phone=" + waNum + "&text=" + Uri.encode(msg));
        PackageManager pm = context.getPackageManager();
        Intent i = new Intent(Intent.ACTION_VIEW, uri).setPackage("com.whatsapp");
        if (i.resolveActivity(pm) == null) {
            i = new Intent(Intent.ACTION_VIEW, uri).setPackage("com.whatsapp.w4b");
        }
        if (i.resolveActivity(pm) == null) {
            return fail("whatsapp_missing", "error", "WhatsApp is not installed on this device.");
        }
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        String waPkg = i.getPackage();
        PhoneActions.launchIntent(context, i);

        if (AqeelAccessibilityService.instance != null) {
            return screenInspector.autoSendWhatsAppMessage(waPkg, msg);
        }
        ScreenInspector.notifyAccessibilityDisabled(context);
        return fail("accessibility_disabled", "accessibility_disabled",
                "Opened WhatsApp chat for " + resolvedName + " with message filled; turn ON 'AQEEL AI Phone Control' in Accessibility Settings to tap Send automatically.");
    }

    public JSONObject searchYouTube(String query) {
        String q = query == null ? "" : query.trim();
        if (q.isEmpty()) return fail("invalid_arg", "error", "Search query is required.");
        PackageManager pm = context.getPackageManager();
        try {
            // Primary Method: direct YouTube ACTION_SEARCH intent
            Intent searchIntent = new Intent(Intent.ACTION_SEARCH);
            searchIntent.setPackage("com.google.android.youtube");
            searchIntent.putExtra(SearchManager.QUERY, q);
            searchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            if (searchIntent.resolveActivity(pm) != null) {
                PhoneActions.launchIntent(context, searchIntent);
                return ok("Searching YouTube for '" + q + "'", Collections.singletonMap("query", q));
            }
            // Fallback Method: YouTube deep link search URL
            Uri searchUri = Uri.parse("https://www.youtube.com/results?search_query=" + Uri.encode(q));
            Intent viewIntent = new Intent(Intent.ACTION_VIEW, searchUri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            Intent ytView = new Intent(viewIntent).setPackage("com.google.android.youtube");
            Intent chosen = ytView.resolveActivity(pm) != null ? ytView : viewIntent;
            PhoneActions.launchIntent(context, chosen);
            return ok("Searching YouTube for '" + q + "'", Collections.singletonMap("query", q));
        } catch (Exception e) {
            return fail("youtube_search_failed", "error", "Failed to search YouTube: " + e.getMessage());
        }
    }

    public JSONObject openUrl(String url) {
        String trimmed = url == null ? "" : url.trim();
        if (trimmed.isEmpty()) return fail("invalid_arg", "error", "url is required.");
        String normalized = (trimmed.startsWith("http://") || trimmed.startsWith("https://")) ? trimmed : "https://" + trimmed;
        try {
            Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(normalized)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            PhoneActions.launchIntent(context, intent);
            return ok("Opened URL", Collections.singletonMap("url", normalized));
        } catch (Exception e) {
            return fail("open_url_failed", "error", e.getMessage());
        }
    }

    public JSONObject mediaControl(String action) {
        String low = action == null ? "" : action.toLowerCase(Locale.ROOT).trim();
        int keyCode;
        switch (low) {
            case "play": keyCode = KeyEvent.KEYCODE_MEDIA_PLAY; break;
            case "pause": keyCode = KeyEvent.KEYCODE_MEDIA_PAUSE; break;
            case "play_pause": case "toggle": keyCode = KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE; break;
            case "next": case "skip": keyCode = KeyEvent.KEYCODE_MEDIA_NEXT; break;
            case "previous": case "prev": case "back": keyCode = KeyEvent.KEYCODE_MEDIA_PREVIOUS; break;
            case "stop": keyCode = KeyEvent.KEYCODE_MEDIA_STOP; break;
            default: return fail("invalid_action", "error", "Unknown media action: " + action);
        }
        AudioManager am = (AudioManager) context.getSystemService(Context.AUDIO_SERVICE);
        if (am == null) return fail("audio_unavailable", "error", "Audio service unavailable.");
        long t = SystemClock.uptimeMillis();
        am.dispatchMediaKeyEvent(new KeyEvent(t, t, KeyEvent.ACTION_DOWN, keyCode, 0));
        am.dispatchMediaKeyEvent(new KeyEvent(t, t, KeyEvent.ACTION_UP, keyCode, 0));
        return ok("Media " + low + " sent", null);
    }

    public JSONObject setVolume(Integer percent, String direction) {
        AudioManager am = (AudioManager) context.getSystemService(Context.AUDIO_SERVICE);
        if (am == null) return fail("audio_unavailable", "error", "Audio service unavailable.");
        int stream = AudioManager.STREAM_MUSIC;
        int max = Math.max(1, am.getStreamMaxVolume(stream));
        if (percent != null) {
            int clamped = Math.max(0, Math.min(100, percent));
            int target = Math.max(0, Math.min(max, Math.round((clamped / 100f) * max)));
            am.setStreamVolume(stream, target, AudioManager.FLAG_SHOW_UI);
        } else if ("up".equalsIgnoreCase(direction)) {
            am.adjustStreamVolume(stream, AudioManager.ADJUST_RAISE, AudioManager.FLAG_SHOW_UI);
        } else if ("down".equalsIgnoreCase(direction)) {
            am.adjustStreamVolume(stream, AudioManager.ADJUST_LOWER, AudioManager.FLAG_SHOW_UI);
        } else if ("mute".equalsIgnoreCase(direction)) {
            am.adjustStreamVolume(stream, AudioManager.ADJUST_MUTE, AudioManager.FLAG_SHOW_UI);
        } else if ("unmute".equalsIgnoreCase(direction)) {
            am.adjustStreamVolume(stream, AudioManager.ADJUST_UNMUTE, AudioManager.FLAG_SHOW_UI);
        } else {
            return fail("invalid_arg", "error", "Provide percent or direction.");
        }
        int pct = Math.round((am.getStreamVolume(stream) / (float) max) * 100f);
        return ok("Media volume is " + pct + "%", Collections.singletonMap("percent", String.valueOf(pct)));
    }

    public JSONObject setFlashlight(boolean on) {
        CameraManager cm = (CameraManager) context.getSystemService(Context.CAMERA_SERVICE);
        if (cm == null) return fail("no_flash", "error", "Camera service unavailable.");
        try {
            for (String id : cm.getCameraIdList()) {
                Boolean hasFlash = cm.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE);
                if (Boolean.TRUE.equals(hasFlash)) {
                    cm.setTorchMode(id, on);
                    return ok(on ? "Flashlight turned ON" : "Flashlight turned OFF", null);
                }
            }
            return fail("no_flash", "error", "No flashlight hardware available.");
        } catch (Exception e) {
            return fail("flashlight_failed", "error", e.getMessage());
        }
    }

    public JSONObject setAlarm(int hour, int minute, String label) {
        if (hour < 0 || hour > 23 || minute < 0 || minute > 59) {
            return fail("invalid_time", "error", "Hour must be 0..23 and minute 0..59.");
        }
        try {
            Intent i = new Intent(AlarmClock.ACTION_SET_ALARM)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    .putExtra(AlarmClock.EXTRA_HOUR, hour)
                    .putExtra(AlarmClock.EXTRA_MINUTES, minute)
                    .putExtra(AlarmClock.EXTRA_SKIP_UI, false);
            if (label != null && !label.trim().isEmpty()) i.putExtra(AlarmClock.EXTRA_MESSAGE, label.trim());
            PhoneActions.launchIntent(context, i);
            return ok(String.format(Locale.US, "Alarm set for %02d:%02d", hour, minute), null);
        } catch (Exception e) {
            return fail("alarm_failed", "error", e.getMessage());
        }
    }

    public JSONObject setTimer(int seconds, String label) {
        if (seconds <= 0) return fail("invalid_duration", "error", "Timer seconds must be positive.");
        try {
            Intent i = new Intent(AlarmClock.ACTION_SET_TIMER)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    .putExtra(AlarmClock.EXTRA_LENGTH, seconds)
                    .putExtra(AlarmClock.EXTRA_SKIP_UI, false);
            if (label != null && !label.trim().isEmpty()) i.putExtra(AlarmClock.EXTRA_MESSAGE, label.trim());
            PhoneActions.launchIntent(context, i);
            return ok("Timer started for " + seconds + " seconds", null);
        } catch (Exception e) {
            return fail("timer_failed", "error", e.getMessage());
        }
    }

    public JSONObject openSettings(String section) {
        String s = section == null ? "settings" : section.toLowerCase(Locale.ROOT).trim();
        String action;
        switch (s) {
            case "wifi":
                action = (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q)
                        ? Settings.Panel.ACTION_WIFI
                        : Settings.ACTION_WIFI_SETTINGS;
                break;
            case "bluetooth": action = Settings.ACTION_BLUETOOTH_SETTINGS; break;
            case "display": action = Settings.ACTION_DISPLAY_SETTINGS; break;
            case "sound": action = Settings.ACTION_SOUND_SETTINGS; break;
            case "accessibility": action = Settings.ACTION_ACCESSIBILITY_SETTINGS; break;
            case "notifications": action = Settings.ACTION_APP_NOTIFICATION_SETTINGS; break;
            default: action = Settings.ACTION_SETTINGS; break;
        }
        try {
            Intent i = new Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            if (Settings.Panel.ACTION_WIFI.equals(action) && i.resolveActivity(context.getPackageManager()) == null) {
                i = new Intent(Settings.ACTION_WIFI_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            }
            if (Settings.ACTION_APP_NOTIFICATION_SETTINGS.equals(action)) {
                i.putExtra(Settings.EXTRA_APP_PACKAGE, context.getPackageName());
            }
            PhoneActions.launchIntent(context, i);
            return ok("Opened " + s + " settings", null);
        } catch (Exception e) {
            return fail("settings_failed", "error", e.getMessage());
        }
    }

    private String resolveContactPhone(String query) {
        ContactHelper.Match match = ContactHelper.findBestMatch(context, query);
        return match != null ? match.number : null;
    }

    private static String formatWhatsAppDigits(String raw) {
        String num = raw.replaceAll("[^+0-9]", "");
        if (num.startsWith("+")) return num.substring(1);
        if (num.startsWith("01") && num.length() == 11) return "880" + num.substring(1);
        if (num.length() == 10) return "91" + num;
        return num;
    }

    private static JSONObject ok(String message, Map<String, String> extras) {
        JSONObject o = new JSONObject();
        try {
            o.put("ok", true);
            o.put("status", "success");
            o.put("message", message);
            if (extras != null) {
                for (Map.Entry<String, String> e : extras.entrySet()) o.put(e.getKey(), e.getValue());
            }
        } catch (JSONException ignored) {}
        return o;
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
