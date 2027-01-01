package com.cybertitanium.myra;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Daily Night Silence boundary receiver activating/restoring DND window (23:00-07:00). */
public final class NightSilenceReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        if (context == null) return;
        TriggerEngine.handleNightAlarm(context.getApplicationContext(), intent != null ? intent.getAction() : null);
    }
}
