package com.cybertitanium.myra;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.os.Build;

/** Optional boot re-arm. Never attempts prohibited background microphone start on newer OS versions. */
public final class WakeBootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent intent) {
        if (intent == null || !Intent.ACTION_BOOT_COMPLETED.equals(intent.getAction())) return;
        Prefs p = new Prefs(c);
        if (!p.flag("boot_wake") || !p.flag("auto_wake") || p.flag("manual_pause") || !WakeModel.ready(c)
                || c.checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) return;
        if (Build.VERSION.SDK_INT <= 29) {
            try {
                c.startForegroundService(new Intent(c, MyraService.class).setAction(MyraService.ARM));
                return;
            } catch (Exception ignored) {}
        }
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        if (nm == null) return;
        nm.createNotificationChannel(new NotificationChannel("myra_rearm", "AQEEL wake activation", NotificationManager.IMPORTANCE_DEFAULT));
        PendingIntent open = PendingIntent.getActivity(c, 41,
                new Intent(c, MainActivity.class).putExtra("assistant_invocation", true).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        nm.notify(41, new Notification.Builder(c, "myra_rearm")
                .setSmallIcon(R.drawable.ic_myra)
                .setContentTitle("AQEEL AI wake word")
                .setContentText("Tap once to reactivate listening after restart.")
                .setContentIntent(open)
                .setAutoCancel(true)
                .build());
    }
}
