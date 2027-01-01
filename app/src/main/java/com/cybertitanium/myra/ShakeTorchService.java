package com.cybertitanium.myra;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.content.pm.ServiceInfo;
import android.hardware.*;
import android.hardware.camera2.*;
import android.media.AudioManager;
import android.os.*;

/**
 * Optional offline shake-to-toggle flashlight foreground service.
 * Runs locally without internet, supports background/screen-off operation where device
 * sensors permit, avoids pocket/call/camera triggers, and exposes clear status & stop controls.
 */
public final class ShakeTorchService extends Service {
    static final String ACTION_START = "shake_start";
    static final String ACTION_STOP = "shake_stop";
    static final String ACTION_TORCH_OFF = "shake_torch_off";
    static final String ACTION_TEST_TOGGLE = "shake_test_toggle";

    private static final String CHANNEL_ID = "aqeel_shake_torch";
    private static final int NOTIFY_ID = 43;

    static final String KEY_SENSITIVITY = "shake_sensitivity";
    static final String KEY_COOLDOWN_MS = "shake_cooldown_ms";
    static final String KEY_BOOT = "boot_shake_torch";

    static volatile ShakeTorchService instance;
    static volatile boolean torchOn;
    static volatile boolean cameraBusy;
    static volatile String lastStatus = "Disabled";

    private SensorManager sensorManager;
    private Sensor accel, proximity;
    private CameraManager cameraManager;
    private String flashCameraId;
    private boolean registered, nearPocket;
    private long firstShakeAt, lastTriggerAt;

    private final CameraManager.TorchCallback torchCallback = new CameraManager.TorchCallback() {
        @Override public void onTorchModeChanged(String cameraId, boolean enabled) {
            if (cameraId != null && cameraId.equals(flashCameraId)) {
                torchOn = enabled;
                updateNotification();
            }
        }
        @Override public void onTorchModeUnavailable(String cameraId) {
            if (cameraId != null && cameraId.equals(flashCameraId)) {
                cameraBusy = true;
                lastStatus = "Camera in use · torch paused";
                updateNotification();
            }
        }
    };

    private final CameraManager.AvailabilityCallback availCallback = new CameraManager.AvailabilityCallback() {
        @Override public void onCameraAvailable(String cameraId) {
            if (cameraId != null && cameraId.equals(flashCameraId)) {
                cameraBusy = false;
                if (registered) lastStatus = "Armed · shake twice for torch";
                updateNotification();
            }
        }
        @Override public void onCameraUnavailable(String cameraId) {
            if (cameraId != null && cameraId.equals(flashCameraId)) {
                cameraBusy = true;
                lastStatus = "Camera in use · torch paused";
                updateNotification();
            }
        }
    };

    private final SensorEventListener sensorListener = new SensorEventListener() {
        @Override public void onSensorChanged(SensorEvent e) {
            if (e == null || e.values == null) return;
            if (e.sensor.getType() == Sensor.TYPE_PROXIMITY) {
                nearPocket = e.values[0] < Math.min(2.5f, e.sensor.getMaximumRange());
                return;
            }
            if (e.sensor.getType() != Sensor.TYPE_ACCELEROMETER || e.values.length < 3) return;
            if (nearPocket || cameraBusy || inCall()) return;

            float x = e.values[0], y = e.values[1], z = e.values[2];
            double mag = Math.sqrt(x * x + y * y + z * z);
            double gForce = mag / SensorManager.GRAVITY_EARTH;
            double delta = Math.abs(mag - SensorManager.GRAVITY_EARTH);
            boolean strongSingle = gForce > 2.7;
            if (!strongSingle && delta < shakeThreshold()) return;

            long now = SystemClock.elapsedRealtime();
            if (now - lastTriggerAt < cooldownMs()) return;
            if (strongSingle) {
                firstShakeAt = 0;
                lastTriggerAt = now;
                toggleTorch();
                return;
            }
            if (firstShakeAt == 0 || now - firstShakeAt > 900) {
                firstShakeAt = now;
                return;
            }
            if (now - firstShakeAt >= 180) {
                firstShakeAt = 0;
                lastTriggerAt = now;
                toggleTorch();
            }
        }
        @Override public void onAccuracyChanged(Sensor sensor, int accuracy) {}
    };

    @Override
    public void onCreate() {
        super.onCreate();
        instance = this;
        cameraManager = (CameraManager) getSystemService(CAMERA_SERVICE);
        sensorManager = (SensorManager) getSystemService(SENSOR_SERVICE);
        flashCameraId = findFlashCamera();
        if (cameraManager != null) {
            try {
                cameraManager.registerTorchCallback(torchCallback, new Handler(Looper.getMainLooper()));
                cameraManager.registerAvailabilityCallback(availCallback, new Handler(Looper.getMainLooper()));
            } catch (Exception ignored) {}
        }
        NotificationManager nm = getSystemService(NotificationManager.class);
        if (nm != null) {
            nm.createNotificationChannel(new NotificationChannel(CHANNEL_ID, "AQEEL Shake Torch", NotificationManager.IMPORTANCE_LOW));
        }
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        String action = intent == null ? ACTION_START : intent.getAction();
        if (ACTION_STOP.equals(action)) {
            new Prefs(this).set(TriggerEngine.KEY_SHAKE, false);
            setTorch(false);
            lastStatus = "Stopped by user";
            stopSelf();
            return START_NOT_STICKY;
        }
        if (ACTION_TORCH_OFF.equals(action)) {
            setTorch(false);
            updateNotification();
            return START_STICKY;
        }
        if (ACTION_TEST_TOGGLE.equals(action)) {
            toggleTorch();
            return new Prefs(this).flag(TriggerEngine.KEY_SHAKE) ? START_STICKY : START_NOT_STICKY;
        }

        if (!new Prefs(this).flag(TriggerEngine.KEY_SHAKE)) {
            stopSelf();
            return START_NOT_STICKY;
        }

        promoteForeground();
        if (flashCameraId == null) {
            new Prefs(this).set(TriggerEngine.KEY_SHAKE, false);
            lastStatus = "No flashlight hardware found";
            stopSelf();
            return START_NOT_STICKY;
        }
        if (sensorManager == null || (accel = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)) == null) {
            lastStatus = "Accelerometer sensor unavailable";
            updateNotification();
            return START_NOT_STICKY;
        }
        if (!registered) {
            registered = sensorManager.registerListener(sensorListener, accel, SensorManager.SENSOR_DELAY_GAME);
            proximity = sensorManager.getDefaultSensor(Sensor.TYPE_PROXIMITY);
            if (proximity != null) {
                sensorManager.registerListener(sensorListener, proximity, SensorManager.SENSOR_DELAY_NORMAL);
            }
        }
        PowerManager pm = getSystemService(PowerManager.class);
        boolean powerSave = pm != null && pm.isPowerSaveMode();
        lastStatus = !registered ? "Sensor listener blocked by OS"
                : powerSave ? "Armed (Battery Saver active; screen-off events may pause)"
                : "Armed · shake twice for torch";
        updateNotification();
        return START_STICKY;
    }

    private void promoteForeground() {
        Notification n = buildNotification();
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(NOTIFY_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        } else {
            startForeground(NOTIFY_ID, n);
        }
    }

    private Notification buildNotification() {
        Intent open = new Intent(this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP);
        PendingIntent pi = PendingIntent.getActivity(this, 61, open, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        PendingIntent stopPi = PendingIntent.getService(this, 62, new Intent(this, ShakeTorchService.class).setAction(ACTION_STOP),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Notification.Builder b = new Notification.Builder(this, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_myra)
                .setContentTitle("AQEEL Shake Torch")
                .setContentText(lastStatus + (torchOn ? " · Torch ON" : ""))
                .setOngoing(true)
                .setContentIntent(pi)
                .addAction(new Notification.Action.Builder(null, "Stop", stopPi).build());
        if (torchOn) {
            PendingIntent offPi = PendingIntent.getService(this, 63, new Intent(this, ShakeTorchService.class).setAction(ACTION_TORCH_OFF),
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            b.addAction(new Notification.Action.Builder(null, "Torch Off", offPi).build());
        }
        return b.build();
    }

    private void updateNotification() {
        NotificationManager nm = getSystemService(NotificationManager.class);
        if (nm != null && registered) nm.notify(NOTIFY_ID, buildNotification());
    }

    private double shakeThreshold() {
        String s = new Prefs(this).get(KEY_SENSITIVITY, "medium");
        if ("high".equals(s)) return 10.5;
        if ("low".equals(s)) return 17.0;
        return 13.5;
    }

    private long cooldownMs() {
        try {
            return Math.max(800L, Math.min(5000L, Long.parseLong(new Prefs(this).get(KEY_COOLDOWN_MS, "1200"))));
        } catch (Exception e) {
            return 1200L;
        }
    }

    private boolean inCall() {
        if (MyraService.instance != null && MyraService.instance.callPaused) return true;
        AudioManager am = getSystemService(AudioManager.class);
        if (am != null && (am.getMode() == AudioManager.MODE_IN_CALL || am.getMode() == AudioManager.MODE_RINGTONE)) return true;
        if (checkSelfPermission(Manifest.permission.READ_PHONE_STATE) == PackageManager.PERMISSION_GRANTED) {
            try {
                android.telecom.TelecomManager tm = getSystemService(android.telecom.TelecomManager.class);
                if (tm != null && tm.isInCall()) return true;
            } catch (Exception ignored) {}
        }
        return false;
    }

    private String findFlashCamera() {
        if (cameraManager == null) return null;
        try {
            String fallback = null;
            for (String id : cameraManager.getCameraIdList()) {
                CameraCharacteristics ch = cameraManager.getCameraCharacteristics(id);
                Boolean hasFlash = ch.get(CameraCharacteristics.FLASH_INFO_AVAILABLE);
                Integer facing = ch.get(CameraCharacteristics.LENS_FACING);
                if (Boolean.TRUE.equals(hasFlash)) {
                    fallback = id;
                    if (facing != null && facing == CameraCharacteristics.LENS_FACING_BACK) return id;
                }
            }
            return fallback;
        } catch (Exception e) {
            return null;
        }
    }

    synchronized boolean toggleTorch() {
        return setTorch(!torchOn);
    }

    synchronized boolean setTorch(boolean enable) {
        if (cameraManager == null || flashCameraId == null) {
            lastStatus = "No flashlight hardware available";
            return false;
        }
        if (cameraBusy && enable) {
            lastStatus = "Camera in use · cannot turn torch on";
            return false;
        }
        try {
            cameraManager.setTorchMode(flashCameraId, enable);
            torchOn = enable;
            lastStatus = enable ? "Torch ON (shake twice to turn off)" : "Armed · shake twice for torch";
            updateNotification();
            return true;
        } catch (CameraAccessException e) {
            lastStatus = "Torch unavailable: camera busy";
            updateNotification();
            return false;
        } catch (Exception e) {
            lastStatus = "Torch error: " + e.getClass().getSimpleName();
            updateNotification();
            return false;
        }
    }

    static String statusSummary(Context c) {
        Prefs p = new Prefs(c);
        if (!p.flag(TriggerEngine.KEY_SHAKE)) return "Off · tap toggle to enable offline shake torch";
        if (instance == null) return "Enabled · waiting for background service start";
        return lastStatus + (torchOn ? " (Torch ON)" : "");
    }

    @Override public IBinder onBind(Intent intent) { return null; }

    @Override
    public void onDestroy() {
        if (registered && sensorManager != null) {
            sensorManager.unregisterListener(sensorListener);
        }
        registered = false;
        setTorch(false);
        if (cameraManager != null) {
            try {
                cameraManager.unregisterTorchCallback(torchCallback);
                cameraManager.unregisterAvailabilityCallback(availCallback);
            } catch (Exception ignored) {}
        }
        stopForeground(STOP_FOREGROUND_REMOVE);
        if (instance == this) instance = null;
        lastStatus = "Stopped";
        super.onDestroy();
    }
}
