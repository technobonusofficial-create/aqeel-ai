package com.aqeel.ai.service;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.os.Handler;
import android.os.HandlerThread;
import android.provider.Settings;
import android.view.accessibility.AccessibilityEvent;
import com.aqeel.ai.TouchService;

/**
 * Primary AQEEL AI Accessibility Service backing ScreenInspector, DirectCommand automation,
 * WhatsApp/SMS assisted actions, and feed controls on a dedicated HandlerThread.
 */
public final class AqeelAccessibilityService extends TouchService {
    public static volatile AqeelAccessibilityService instance;

    private HandlerThread handlerThread;
    private Handler serviceHandler;

    @Override
    protected void onServiceConnected() {
        super.onServiceConnected();
        HandlerThread thread = new HandlerThread("AqeelAccessibilityThread");
        thread.start();
        handlerThread = thread;
        serviceHandler = new Handler(thread.getLooper());
        instance = this;
        AqeelController.getInstance(this).bindAccessibility(this);
    }

    @Override
    public boolean onUnbind(Intent intent) {
        if (instance == this) instance = null;
        AqeelController.getInstance(this).bindAccessibility(null);
        return super.onUnbind(intent);
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
        super.onAccessibilityEvent(event);
    }

    @Override
    public void onDestroy() {
        if (instance == this) instance = null;
        AqeelController.getInstance(this).bindAccessibility(null);
        if (handlerThread != null) {
            handlerThread.quitSafely();
            handlerThread = null;
        }
        serviceHandler = null;
        super.onDestroy();
    }

    public Handler getInspectorHandler() {
        return serviceHandler;
    }

    public static boolean isEnabled(Context context) {
        if (instance != null) return true;
        try {
            String expected = new ComponentName(context, AqeelAccessibilityService.class).flattenToString();
            String enabledServices = Settings.Secure.getString(
                    context.getContentResolver(),
                    Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            );
            if (enabledServices == null) return false;
            for (String item : enabledServices.split(":")) {
                if (expected.equalsIgnoreCase(item.trim())) return true;
            }
        } catch (Exception ignored) {}
        return false;
    }
}
