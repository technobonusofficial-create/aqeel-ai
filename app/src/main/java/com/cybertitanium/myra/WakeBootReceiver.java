package com.cybertitanium.myra;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.os.Build;

/** Optional boot re-arm for wake word and shake torch (only when explicitly opted in). */
public final class WakeBootReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent intent) {
        if (intent == null || !Intent.ACTION_BOOT_COMPLETED.equals(intent.getAction())) return;
        Prefs p = new Prefs(c);
        TriggerEngine.initDefaults(p);

        if (p.flag(TriggerEngine.KEY_NIGHT)) {
            TriggerEngine.scheduleNightSilence(c);
        }

        // Optional shake-for-torch boot re-arm (off by default)
        if (p.flag(ShakeTorchService.KEY_BOOT) && p.flag(TriggerEngine.KEY_SHAKE)) {
            if (Build.VERSION.SDK_INT <= 29) {
                try { c.startForegroundService(new Intent(c, ShakeTorchService.class).setAction(ShakeTorchService.ACTION_START)); }
                catch (Exception ignored) {}
            } else {
                notifyTapToReactivate(c, 42, "AQEEL Shake Torch", "Tap once to re-enable offline shake torch after restart.");
            }
        }

        if (!p.flag("boot_wake") || !p.flag("auto_wake") || p.flag("manual_pause") || !WakeModel.ready(c)
                || c.checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) return;
        if (Build.VERSION.SDK_INT <= 29) {
            try {
                c.startForegroundService(new Intent(c, MyraService.class).setAction(MyraService.ARM));
                return;
            } catch (Exception ignored) {}
        }
        notifyTapToReactivate(c, 41, "AQEEL AI wake word", "Tap once to reactivate listening after restart.");
    }

    private void notifyTapToReactivate(Context c, int id, String title, String text) {
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        if (nm == null) return;
        nm.createNotificationChannel(new NotificationChannel("myra_rearm", "AQEEL wake activation", NotificationManager.IMPORTANCE_DEFAULT));
        PendingIntent open = PendingIntent.getActivity(c, id,
                new Intent(c, MainActivity.class).putExtra("assistant_invocation", true).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        nm.notify(id, new Notification.Builder(c, "myra_rearm")
                .setSmallIcon(R.drawable.ic_myra)
                .setContentTitle(title)
                .setContentText(text)
                .setContentIntent(open)
                .setAutoCancel(true)
                .build());
    }
}
