package com.cybertitanium.myra;

import android.Manifest;
import android.app.AlarmManager;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraManager;
import android.media.AudioFormat;
import android.media.AudioRecord;
import android.media.MediaRecorder;
import android.os.PowerManager;
import android.os.SystemClock;
import java.util.Calendar;

/**
 * Functional trigger engine for:
 * 1) Clap to wake (opt-in double-clap audio impulse detection with screen wakeup)
 * 2) Shake for torch (opt-in accelerometer gForce/double-shake toggling flashlight)
 * 3) Night silence (opt-in DND policy & audio suppression from 23:00 to 07:00)
 */
final class TriggerEngine {
    static final String KEY_CLAP = "trigger_clap_wake";
    static final String KEY_SHAKE = "trigger_shake_torch";
    static final String KEY_NIGHT = "trigger_night_silence";
    static final boolean DEFAULT_CLAP = false;
    static final boolean DEFAULT_SHAKE = false;
    static final boolean DEFAULT_NIGHT = false;
    static final String KEY_DEFAULTS_V2 = "triggers_defaults_v2_fixed";
    static final String KEY_USER_TOUCHED = "triggers_user_touched";
    static final String ACTION_NIGHT_START = "com.cybertitanium.myra.NIGHT_SILENCE_START";
    static final String ACTION_NIGHT_END = "com.cybertitanium.myra.NIGHT_SILENCE_END";
    private static final int NIGHT_REQ_START = 701;
    private static final int NIGHT_REQ_END = 702;

    interface Listener {
        void onClapWake();
        void onTorchChanged(boolean on, String message);
    }

    private final Context app;
    private final Prefs prefs;
    private final Listener listener;

    private SensorManager sensorManager;
    private Sensor accel;
    private boolean shakeRegistered;
    private long firstShakeAt, lastTorchAt;
    private boolean torchOn;

    private Thread clapThread;
    private volatile boolean clapRunning;
    private volatile AudioRecord clapRecorder;

    TriggerEngine(Context context, Listener listener) {
        this.app = context.getApplicationContext();
        this.prefs = new Prefs(app);
        this.listener = listener;
        initDefaults(prefs);
    }

    static void initDefaults(Prefs prefs) {
        if (!prefs.flag(KEY_DEFAULTS_V2)) {
            if (!prefs.flag(KEY_USER_TOUCHED)) {
                prefs.set(KEY_CLAP, DEFAULT_CLAP);
                prefs.set(KEY_SHAKE, DEFAULT_SHAKE);
                prefs.set(KEY_NIGHT, DEFAULT_NIGHT);
            }
            prefs.set(KEY_DEFAULTS_V2, true);
        }
        if (!prefs.p.contains(KEY_CLAP)) prefs.set(KEY_CLAP, DEFAULT_CLAP);
        if (!prefs.p.contains(KEY_SHAKE)) prefs.set(KEY_SHAKE, DEFAULT_SHAKE);
        if (!prefs.p.contains(KEY_NIGHT)) prefs.set(KEY_NIGHT, DEFAULT_NIGHT);
    }

    static boolean isNightWindowHour(int hourOfDay) {
        return hourOfDay >= 23 || hourOfDay < 7;
    }

    static boolean hasFlashHardware(Context c) {
        try {
            PackageManager pm = c.getPackageManager();
            if (pm != null && !pm.hasSystemFeature(PackageManager.FEATURE_CAMERA_FLASH)) return false;
            CameraManager cm = (CameraManager) c.getSystemService(Context.CAMERA_SERVICE);
            if (cm == null) return false;
            for (String id : cm.getCameraIdList()) {
                CameraCharacteristics ch = cm.getCameraCharacteristics(id);
                if (Boolean.TRUE.equals(ch.get(CameraCharacteristics.FLASH_INFO_AVAILABLE))) return true;
            }
        } catch (Exception ignored) {}
        return false;
    }

    static boolean hasNightPolicyAccess(Context c) {
        try {
            NotificationManager nm = c.getSystemService(NotificationManager.class);
            return nm != null && nm.isNotificationPolicyAccessGranted();
        } catch (Exception e) {
            return false;
        }
    }

    static int activeCount(Context c) {
        Prefs p = new Prefs(c);
        initDefaults(p);
        int count = 0;
        if (p.flag(KEY_CLAP)) count++;
        if (p.flag(KEY_SHAKE)) count++;
        if (p.flag(KEY_NIGHT)) count++;
        return count;
    }

    static boolean isNightQuietNow(Context c) {
        Prefs p = new Prefs(c);
        initDefaults(p);
        if (!p.flag(KEY_NIGHT)) return false;
        return isNightWindowHour(Calendar.getInstance().get(Calendar.HOUR_OF_DAY));
    }

    static void scheduleNightSilence(Context c) {
        Prefs p = new Prefs(c);
        if (!p.flag(KEY_NIGHT)) return;
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        if (am != null) {
            long now = System.currentTimeMillis();
            scheduleDailyAlarm(am, nextBoundaryMillis(23, 0, now), nightPendingIntent(c, ACTION_NIGHT_START, NIGHT_REQ_START));
            scheduleDailyAlarm(am, nextBoundaryMillis(7, 0, now), nightPendingIntent(c, ACTION_NIGHT_END, NIGHT_REQ_END));
        }
        applyNightSilenceNow(c);
    }

    static void cancelNightSilence(Context c) {
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        if (am != null) {
            am.cancel(nightPendingIntent(c, ACTION_NIGHT_START, NIGHT_REQ_START));
            am.cancel(nightPendingIntent(c, ACTION_NIGHT_END, NIGHT_REQ_END));
        }
        applyNightSilenceNow(c);
    }

    static void handleNightAlarm(Context c, String action) {
        Prefs p = new Prefs(c);
        initDefaults(p);
        applyNightSilenceNow(c);
        if (!p.flag(KEY_NIGHT)) return;
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        if (am != null) {
            long now = System.currentTimeMillis();
            if (ACTION_NIGHT_START.equals(action)) {
                scheduleDailyAlarm(am, nextBoundaryMillis(23, 0, now + 60_000L), nightPendingIntent(c, ACTION_NIGHT_START, NIGHT_REQ_START));
            } else if (ACTION_NIGHT_END.equals(action)) {
                scheduleDailyAlarm(am, nextBoundaryMillis(7, 0, now + 60_000L), nightPendingIntent(c, ACTION_NIGHT_END, NIGHT_REQ_END));
            } else {
                scheduleNightSilence(c);
            }
        }
    }

    static void applyNightSilenceNow(Context c) {
        Prefs p = new Prefs(c);
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        if (nm == null || !nm.isNotificationPolicyAccessGranted()) {
            if (!p.flag(KEY_NIGHT)) p.set("night_dnd_applied", false);
            return;
        }
        try {
            boolean shouldSilence = p.flag(KEY_NIGHT) && isNightQuietNow(c);
            if (shouldSilence) {
                if (!p.flag("night_dnd_applied")) {
                    p.p.edit().putInt("night_prev_filter", nm.getCurrentInterruptionFilter()).apply();
                    p.set("night_dnd_applied", true);
                }
                if (nm.getCurrentInterruptionFilter() != NotificationManager.INTERRUPTION_FILTER_PRIORITY) {
                    nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_PRIORITY);
                }
            } else if (p.flag("night_dnd_applied")) {
                int prev = p.p.getInt("night_prev_filter", NotificationManager.INTERRUPTION_FILTER_ALL);
                nm.setInterruptionFilter(prev);
                p.set("night_dnd_applied", false);
            }
        } catch (Exception ignored) {}
    }

    private static PendingIntent nightPendingIntent(Context c, String action, int reqCode) {
        Intent i = new Intent(c, NightSilenceReceiver.class).setAction(action);
        return PendingIntent.getBroadcast(c, reqCode, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private static long nextBoundaryMillis(int hour, int minute, long afterMs) {
        Calendar cal = Calendar.getInstance();
        cal.setTimeInMillis(afterMs);
        cal.set(Calendar.HOUR_OF_DAY, hour);
        cal.set(Calendar.MINUTE, minute);
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);
        if (cal.getTimeInMillis() <= afterMs) cal.add(Calendar.DAY_OF_YEAR, 1);
        return cal.getTimeInMillis();
    }

    private static void scheduleDailyAlarm(AlarmManager am, long triggerMs, PendingIntent pi) {
        try {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMs, pi);
        } catch (Exception ignored) {
            am.set(AlarmManager.RTC_WAKEUP, triggerMs, pi);
        }
    }

    boolean isTorchOn() { return torchOn; }

    void sync(boolean activityVisible) {
        initDefaults(prefs);
        // Shake for torch: run dedicated offline ShakeTorchService when enabled (supports background/screen-off where OS permits)
        if (prefs.flag(KEY_SHAKE)) {
            if (!hasFlashHardware(app)) {
                prefs.set(KEY_SHAKE, false);
            } else if (activityVisible && ShakeTorchService.instance == null) {
                try {
                    app.startForegroundService(new Intent(app, ShakeTorchService.class).setAction(ShakeTorchService.ACTION_START));
                } catch (Exception ignored) {
                    startShake();
                }
            }
        } else {
            stopShake();
            try {
                if (ShakeTorchService.instance != null) {
                    app.startService(new Intent(app, ShakeTorchService.class).setAction(ShakeTorchService.ACTION_STOP));
                } else {
                    app.stopService(new Intent(app, ShakeTorchService.class));
                }
            } catch (Exception ignored) {}
        }

        if (prefs.flag(KEY_NIGHT)) {
            applyNightSilenceNow(app);
        }

        // Clap to wake: run lightweight microphone foreground service when enabled & mic isn't busy
        MyraService svc = MyraService.instance;
        boolean micBusy = svc != null && (svc.live != null || svc.wake != null || svc.callPaused);
        boolean micGranted = app.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED;
        if (prefs.flag(KEY_CLAP) && micGranted && !micBusy) {
            if (activityVisible && ClapWakeService.instance == null) {
                try {
                    stopClap();
                    app.startForegroundService(new Intent(app, ClapWakeService.class).setAction(ClapWakeService.ACTION_START));
                } catch (Exception ignored) {
                    startClap();
                }
            }
        } else {
            stopClap();
            if (ClapWakeService.instance != null) {
                try {
                    app.startService(new Intent(app, ClapWakeService.class).setAction(ClapWakeService.ACTION_STOP));
                } catch (Exception ignored) {}
            }
        }
    }

    void stopAll() {
        stopShake();
        stopClap();
    }

    private void startShake() {
        if (shakeRegistered) return;
        sensorManager = (SensorManager) app.getSystemService(Context.SENSOR_SERVICE);
        if (sensorManager == null) return;
        accel = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
        if (accel == null) return;
        shakeRegistered = sensorManager.registerListener(shakeListener, accel, SensorManager.SENSOR_DELAY_UI);
    }

    private void stopShake() {
        if (shakeRegistered && sensorManager != null) {
            sensorManager.unregisterListener(shakeListener);
        }
        shakeRegistered = false;
    }

    private final SensorEventListener shakeListener = new SensorEventListener() {
        @Override
        public void onSensorChanged(SensorEvent event) {
            if (event == null || event.values == null || event.values.length < 3) return;
            float x = event.values[0], y = event.values[1], z = event.values[2];
            double mag = Math.sqrt(x * x + y * y + z * z);
            double gForce = mag / SensorManager.GRAVITY_EARTH;
            double delta = Math.abs(mag - SensorManager.GRAVITY_EARTH);
            boolean strongSingle = gForce > 2.7;
            if (!strongSingle && delta < 13.5) return;
            long now = SystemClock.elapsedRealtime();
            if (now - lastTorchAt < 900) return;
            if (strongSingle) {
                firstShakeAt = 0;
                lastTorchAt = now;
                toggleTorch();
                return;
            }
            if (firstShakeAt == 0 || now - firstShakeAt > 900) {
                firstShakeAt = now;
                return;
            }
            if (now - firstShakeAt >= 180) {
                firstShakeAt = 0;
                lastTorchAt = now;
                toggleTorch();
            }
        }
        @Override public void onAccuracyChanged(Sensor sensor, int accuracy) {}
    };

    void toggleTorch() {
        try {
            CameraManager cm = (CameraManager) app.getSystemService(Context.CAMERA_SERVICE);
            if (cm == null) {
                notifyTorch(false, "Camera service unavailable");
                return;
            }
            String flashCam = null;
            for (String id : cm.getCameraIdList()) {
                CameraCharacteristics ch = cm.getCameraCharacteristics(id);
                Boolean hasFlash = ch.get(CameraCharacteristics.FLASH_INFO_AVAILABLE);
                Integer facing = ch.get(CameraCharacteristics.LENS_FACING);
                if (Boolean.TRUE.equals(hasFlash)) {
                    flashCam = id;
                    if (facing != null && facing == CameraCharacteristics.LENS_FACING_BACK) break;
                }
            }
            if (flashCam == null) {
                notifyTorch(false, "No flashlight hardware found on this device");
                return;
            }
            boolean next = !torchOn;
            cm.setTorchMode(flashCam, next);
            torchOn = next;
            notifyTorch(next, next ? "Flashlight turned ON (shake trigger)" : "Flashlight turned OFF");
        } catch (Exception e) {
            notifyTorch(torchOn, "Could not toggle flashlight: " + e.getClass().getSimpleName());
        }
    }

    private void notifyTorch(boolean on, String msg) {
        if (listener != null) ControlLane.ui.post(() -> listener.onTorchChanged(on, msg));
    }

    private synchronized void startClap() {
        if (clapRunning) return;
        clapRunning = true;
        clapThread = new Thread(this::clapLoop, "aqeel-clap-trigger");
        clapThread.start();
    }

    private synchronized void stopClap() {
        clapRunning = false;
        AudioRecord r = clapRecorder;
        clapRecorder = null;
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
            clapRecorder = rec;
            rec.startRecording();
            byte[] buf = new byte[1280]; // 40ms frames
            long firstClapAt = 0;
            boolean waitQuiet = false;
            double noiseFloor = 550.0;
            while (clapRunning) {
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
                    } else if (now - firstClapAt >= 200) {
                        firstClapAt = 0;
                        clapRunning = false;
                        wakeDeviceScreen();
                        if (listener != null) {
                            ControlLane.ui.post(listener::onClapWake);
                        }
                        break;
                    }
                } else {
                    noiseFloor = noiseFloor * 0.94 + Math.min(rms, 1800.0) * 0.06;
                }
            }
        } catch (Throwable ignored) {
        } finally {
            clapRunning = false;
            if (clapRecorder == rec) clapRecorder = null;
            if (rec != null) {
                try { rec.stop(); } catch (Exception ignored) {}
                try { rec.release(); } catch (Exception ignored) {}
            }
        }
    }

    @SuppressWarnings("deprecation")
    private void wakeDeviceScreen() {
        try {
            PowerManager pm = (PowerManager) app.getSystemService(Context.POWER_SERVICE);
            if (pm != null && !pm.isInteractive()) {
                PowerManager.WakeLock wl = pm.newWakeLock(
                        PowerManager.SCREEN_BRIGHT_WAKE_LOCK | PowerManager.ACQUIRE_CAUSES_WAKEUP,
                        "aqeel:clap_wake");
                wl.setReferenceCounted(false);
                wl.acquire(3500L);
            }
        } catch (Exception ignored) {}
    }
}
