package com.cybertitanium.myra;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.content.pm.ServiceInfo;
import android.media.*;
import android.os.*;

/**
 * Lightweight microphone foreground service for opt-in Clap to Wake (double-clap detection).
 * Stops immediately when disabled or when MyraService voice/wake owns the microphone.
 */
public final class ClapWakeService extends Service {
    static final String ACTION_START = "clap_start";
    static final String ACTION_STOP = "clap_stop";

    private static final String CHANNEL_ID = "aqeel_clap_wake";
    private static final int NOTIFY_ID = 44;

    static volatile ClapWakeService instance;

    private Thread thread;
    private volatile boolean running;
    private volatile AudioRecord recorder;

    @Override
    public void onCreate() {
        super.onCreate();
        instance = this;
        NotificationManager nm = getSystemService(NotificationManager.class);
        if (nm != null) {
            nm.createNotificationChannel(new NotificationChannel(CHANNEL_ID, "AQEEL Clap to Wake", NotificationManager.IMPORTANCE_LOW));
        }
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        String action = intent == null ? ACTION_START : intent.getAction();
        if (ACTION_STOP.equals(action)) {
            stopDetector();
            stopSelf();
            return START_NOT_STICKY;
        }
        if (!new Prefs(this).flag(TriggerEngine.KEY_CLAP)
                || checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            stopDetector();
            stopSelf();
            return START_NOT_STICKY;
        }
        promoteForeground();
        startDetector();
        return START_STICKY;
    }

    private void promoteForeground() {
        Intent open = new Intent(this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP);
        PendingIntent pi = PendingIntent.getActivity(this, 64, open, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        PendingIntent stopPi = PendingIntent.getService(this, 65, new Intent(this, ClapWakeService.class).setAction(ACTION_STOP),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Notification n = new Notification.Builder(this, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_myra)
                .setContentTitle("AQEEL Clap to Wake")
                .setContentText("Listening for double-clap wake")
                .setOngoing(true)
                .setContentIntent(pi)
                .addAction(new Notification.Action.Builder(null, "Stop", stopPi).build())
                .build();
        if (Build.VERSION.SDK_INT >= 30) {
            startForeground(NOTIFY_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE);
        } else {
            startForeground(NOTIFY_ID, n);
        }
    }

    private synchronized void startDetector() {
        if (running) return;
        running = true;
        thread = new Thread(this::clapLoop, "aqeel-clap-fgs");
        thread.start();
    }

    private synchronized void stopDetector() {
        running = false;
        AudioRecord r = recorder;
        recorder = null;
        if (r != null) {
            try { r.stop(); } catch (Exception ignored) {}
            try { r.release(); } catch (Exception ignored) {}
        }
    }

    private void clapLoop() {
        AudioRecord rec = null;
        try {
            int min = AudioRecord.getMinBufferSize(16000, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT);
            rec = new AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION, 16000,
                    AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, Math.max(3200, min));
            if (rec.getState() != AudioRecord.STATE_INITIALIZED) return;
            recorder = rec;
            rec.startRecording();
            byte[] buf = new byte[1280];
            long firstClapAt = 0;
            boolean waitQuiet = false;
            double noiseFloor = 550.0;
            while (running) {
                if (!new Prefs(this).flag(TriggerEngine.KEY_CLAP)) break;
                MyraService svc = MyraService.instance;
                if (svc != null && (svc.live != null || svc.wake != null || svc.callPaused)) {
                    break;
                }
                int n = rec.read(buf, 0, buf.length);
                if (n <= 0) continue;
                int peak = 0;
                double sum = 0;
                for (int i = 0; i + 1 < n; i += 2) {
                    int s = Math.abs((short) ((buf[i] & 0xFF) | (buf[i + 1] << 8)));
                    if (s > peak) peak = s;
                    sum += (double) s * s;
                }
                double rms = Math.sqrt(sum / Math.max(1, n / 2));
                long now = SystemClock.elapsedRealtime();

                if (waitQuiet) {
                    if (rms < Math.max(1500.0, noiseFloor * 1.8)) waitQuiet = false;
                    continue;
                }
                boolean impulse = peak > Math.max(14500.0, noiseFloor * 4.5) && rms > Math.max(2000.0, noiseFloor * 2.4);
                if (impulse) {
                    waitQuiet = true;
                    if (firstClapAt == 0 || now - firstClapAt > 900) {
                        firstClapAt = now;
                    } else if (now - firstClapAt >= 220) {
                        firstClapAt = 0;
                        running = false;
                        stopDetector();
                        wakeAndOpenVoice();
                        break;
                    }
                } else {
                    noiseFloor = noiseFloor * 0.94 + Math.min(rms, 1800.0) * 0.06;
                }
            }
        } catch (Throwable ignored) {
        } finally {
            running = false;
            if (recorder == rec) recorder = null;
            if (rec != null) {
                try { rec.stop(); } catch (Exception ignored) {}
                try { rec.release(); } catch (Exception ignored) {}
            }
        }
    }

    @SuppressWarnings("deprecation")
    private void wakeAndOpenVoice() {
        try {
            PowerManager pm = getSystemService(PowerManager.class);
            if (pm != null && !pm.isInteractive()) {
                PowerManager.WakeLock wl = pm.newWakeLock(
                        PowerManager.SCREEN_BRIGHT_WAKE_LOCK | PowerManager.ACQUIRE_CAUSES_WAKEUP,
                        "aqeel:clap_wake_fgs");
                wl.setReferenceCounted(false);
                wl.acquire(3500L);
            }
        } catch (Exception ignored) {}

        ControlLane.ui.post(() -> {
            MainActivity act = MainActivity.current;
            if (act != null && MainActivity.visible) {
                act.triggerClapWakeFromService();
            } else {
                try {
                    Intent i = new Intent(this, MainActivity.class)
                            .putExtra("assistant_invocation", true)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
                    startActivity(i);
                } catch (Exception ignored) {}
            }
        });
        stopSelf();
    }

    @Override public IBinder onBind(Intent intent) { return null; }

    @Override
    public void onDestroy() {
        stopDetector();
        stopForeground(STOP_FOREGROUND_REMOVE);
        if (instance == this) instance = null;
        super.onDestroy();
    }
}
