package com.aqeel.ai.service;

import android.content.Context;
import com.aqeel.ai.AqeelService;
import com.aqeel.ai.data.AqeelPreferences;
import com.aqeel.ai.tools.ToolDispatcher;
import org.json.JSONObject;

/**
 * Central coordinator binding AqeelAccessibilityService, AqeelPreferences, and ToolDispatcher
 * across Chat and Live Voice phone-control sessions.
 */
public final class AqeelController {
    private static volatile AqeelController instance;

    private final Context appContext;
    public final AqeelPreferences prefs;
    public final ToolDispatcher toolDispatcher;
    private volatile AqeelAccessibilityService boundAccessibility;

    private AqeelController(Context context) {
        this.appContext = context.getApplicationContext();
        this.prefs = new AqeelPreferences(appContext);
        this.toolDispatcher = new ToolDispatcher(appContext, prefs, voice -> {
            AqeelService.notifyPersonalityChanged(appContext);
        });
    }

    public static AqeelController getInstance(Context context) {
        if (instance == null) {
            synchronized (AqeelController.class) {
                if (instance == null) {
                    instance = new AqeelController(context);
                }
            }
        }
        return instance;
    }

    public void bindAccessibility(AqeelAccessibilityService service) {
        this.boundAccessibility = service;
    }

    public AqeelAccessibilityService accessibility() {
        return boundAccessibility != null ? boundAccessibility : AqeelAccessibilityService.instance;
    }

    public JSONObject dispatch(String name, JSONObject args) {
        return toolDispatcher.dispatch(name, args);
    }

    public void cancelActiveTask() {
        toolDispatcher.cancel();
    }
}
