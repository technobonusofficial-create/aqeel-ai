package com.cybertitanium.myra;

import android.Manifest;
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
import android.os.SystemClock;
import java.util.Calendar;

/**
 * Functional trigger engine for:
 * 1) Clap to wake (opt-in double-clap audio impulse detection when mic isn't busy)
 * 2) Shake for torch (opt-in accelerometer double-shake toggling device flashlight)
 * 3) Night silence (suppresses unsolicited audio/greetings between 23:00 and 06:00)
 */
final class TriggerEngine {
    static final String KEY_CLAP = "trigger_clap_wake";
    static final String KEY_SHAKE = "trigger_shake_torch";
    static final String KEY_NIGHT = "trigger_night_silence";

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
        if (!prefs.p.contains(KEY_CLAP)) prefs.set(KEY_CLAP, true);
        if (!prefs.p.contains(KEY_SHAKE)) prefs.set(KEY_SHAKE, false);
        if (!prefs.p.contains(KEY_NIGHT)) prefs.set(KEY_NIGHT, true);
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
        int hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        return hour >= 23 || hour < 6;
    }

    boolean isTorchOn() { return torchOn; }

    void sync(boolean activityVisible) {
        initDefaults(prefs);
        // Shake for torch: run dedicated offline ShakeTorchService when enabled (supports background/screen-off where OS permits)
        if (prefs.flag(KEY_SHAKE)) {
            if (activityVisible && ShakeTorchService.instance == null) {
                try {
                    app.startForegroundService(new Intent(app, ShakeTorchService.class).setAction(ShakeTorchService.ACTION_START));
                } catch (Exception ignored) {
                    startShake();
                }
            }
        } else {
            stopShake();
            if (ShakeTorchService.instance != null) {
                try {
                    app.startService(new Intent(app, ShakeTorchService.class).setAction(ShakeTorchService.ACTION_STOP));
                } catch (Exception ignored) {}
            }
        }

        // Clap to wake: only listen when enabled, permission granted, and neither WakeEngine nor LiveClient holds the mic
        MyraService svc = MyraService.instance;
        boolean micBusy = svc != null && (svc.live != null || svc.wake != null || svc.callPaused);
        boolean micGranted = app.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED;
        if (prefs.flag(KEY_CLAP) && activityVisible && micGranted && !micBusy) {
            startClap();
        } else {
            stopClap();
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
            double g = Math.sqrt(x * x + y * y + z * z) - SensorManager.GRAVITY_EARTH;
            if (Math.abs(g) < 13.5) return;
            long now = SystemClock.elapsedRealtime();
            if (now - lastTorchAt < 1400) return;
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
                    if (rms < 1600) waitQuiet = false;
                    continue;
                }
                boolean impulse = peak > 18500 && rms > 2600;
                if (impulse) {
                    waitQuiet = true;
                    if (firstClapAt == 0 || now - firstClapAt > 850) {
                        firstClapAt = now;
                    } else if (now - firstClapAt >= 160) {
                        firstClapAt = 0;
                        if (!isNightQuietNow(app) && listener != null) {
                            clapRunning = false;
                            ControlLane.ui.post(listener::onClapWake);
                            break;
                        }
                    }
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
}
