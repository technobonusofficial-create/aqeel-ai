package com.cybertitanium.myra;

import android.content.Context;
import android.graphics.*;
import android.net.Uri;
import java.io.*;

/** Local user profile storage (display name and Photo Picker avatar) distinct from developer identity. */
final class ProfileStore {
    private static final String KEY_NAME = "profile_display_name";
    private static final String AVATAR_FILE = "profile_avatar.jpg";

    static String displayName(Context c) {
        String s = new Prefs(c).get(KEY_NAME, "").trim();
        return s.isEmpty() ? "User" : s;
    }

    static void setDisplayName(Context c, String name) {
        String clean = name == null ? "" : name.trim();
        if (clean.length() > 40) clean = clean.substring(0, 40);
        new Prefs(c).set(KEY_NAME, clean);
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
