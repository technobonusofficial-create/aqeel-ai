package com.cybertitanium.myra;

import android.content.Context;
import android.graphics.*;
import android.net.Uri;
import java.io.*;

/**
 * Local user profile & assistant identity storage.
 * Keeps profileName (user's name), assistantName (default "Akil"), and photo separate from wakePhrase.
 */
final class ProfileStore {
    static final String KEY_NAME = "profile_display_name";
    static final String KEY_ASSISTANT_NAME = "assistant_name";
    static final String DEFAULT_ASSISTANT_NAME = "Akil";
    private static final String AVATAR_FILE = "profile_avatar.jpg";
    private static final String KEY_MIGRATED = "profile_v7_migrated";

    static void migrate(Context c) {
        if (c == null) return;
        Prefs p = new Prefs(c);
        if (p.flag(KEY_MIGRATED)) return;
        // Preserve any existing user name or custom wake phrase without overwriting
        if (!p.p.contains(KEY_ASSISTANT_NAME)) {
            p.set(KEY_ASSISTANT_NAME, DEFAULT_ASSISTANT_NAME);
        }
        p.set(KEY_MIGRATED, true);
    }

    static String rawDisplayName(Context c) {
        if (c == null) return "";
        return new Prefs(c).get(KEY_NAME, "").trim();
    }

    static boolean hasDisplayName(Context c) {
        return !rawDisplayName(c).isEmpty();
    }

    static String displayName(Context c) {
        String s = rawDisplayName(c);
        return s.isEmpty() ? "User" : s;
    }

    static boolean saveDisplayName(Context c, String name) {
        if (c == null) return false;
        String clean = sanitizeName(name, 40);
        return new Prefs(c).setCommit(KEY_NAME, clean);
    }

    static void setDisplayName(Context c, String name) {
        saveDisplayName(c, name);
    }

    static String assistantName(Context c) {
        if (c == null) return DEFAULT_ASSISTANT_NAME;
        String s = new Prefs(c).get(KEY_ASSISTANT_NAME, DEFAULT_ASSISTANT_NAME).trim();
        return s.isEmpty() ? DEFAULT_ASSISTANT_NAME : s;
    }

    static boolean saveAssistantName(Context c, String name) {
        if (c == null) return false;
        String clean = sanitizeName(name, 30);
        if (clean.length() < 2) return false;
        return new Prefs(c).setCommit(KEY_ASSISTANT_NAME, clean);
    }

    static String sanitizeName(String raw, int maxLen) {
        String clean = raw == null ? "" : raw.trim().replaceAll("\\s+", " ");
        if (clean.length() > maxLen) clean = clean.substring(0, maxLen).trim();
        return clean;
    }

    static String initials(Context c) {
        String name = displayName(c);
        String[] parts = name.trim().split("\\s+");
        if (parts.length >= 2 && !parts[0].isEmpty() && !parts[1].isEmpty()) {
            return ("" + Character.toUpperCase(parts[0].charAt(0)) + Character.toUpperCase(parts[1].charAt(0)));
        }
        return name.isEmpty() ? "U" : String.valueOf(Character.toUpperCase(name.charAt(0)));
    }

    static File avatarFile(Context c) {
        return new File(c.getFilesDir(), AVATAR_FILE);
    }

    static boolean hasAvatar(Context c) {
        File f = avatarFile(c);
        return f.isFile() && f.length() > 0;
    }

    static Bitmap loadAvatar(Context c) {
        File f = avatarFile(c);
        if (!f.isFile()) return null;
        try { return BitmapFactory.decodeFile(f.getAbsolutePath()); }
        catch (Exception e) { return null; }
    }

    static boolean saveAvatarFromUri(Context c, Uri uri) {
        if (uri == null) return false;
        try (InputStream in = c.getContentResolver().openInputStream(uri)) {
            if (in == null) return false;
            Bitmap decoded = BitmapFactory.decodeStream(in);
            if (decoded == null) return false;
            int w = decoded.getWidth(), h = decoded.getHeight();
            int max = 512;
            Bitmap scaled = decoded;
            if (w > max || h > max) {
                float r = Math.min(max / (float) w, max / (float) h);
                scaled = Bitmap.createScaledBitmap(decoded, Math.max(1, Math.round(w * r)), Math.max(1, Math.round(h * r)), true);
            }
            try (FileOutputStream out = new FileOutputStream(avatarFile(c))) {
                scaled.compress(Bitmap.CompressFormat.JPEG, 88, out);
            }
            if (scaled != decoded) scaled.recycle();
            decoded.recycle();
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    static void removeAvatar(Context c) {
        File f = avatarFile(c);
        if (f.exists()) f.delete();
    }
}
