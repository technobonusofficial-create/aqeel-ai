package com.aqeel.ai.ui.settings;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import com.aqeel.ai.AutomationState;
import com.aqeel.ai.Prefs;

/**
 * OriginOS 7 Liquid-Glass explainer modal for enabling AQEEL AI Phone Control Accessibility access.
 */
public final class AccessibilityExplainerView {
    private AccessibilityExplainerView() {}

    public static void show(Activity activity) {
        if (activity == null || activity.isFinishing()) return;
        android.app.Dialog dlg = new android.app.Dialog(activity);
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dlg.setCanceledOnTouchOutside(true);

        float d = activity.getResources().getDisplayMetrics().density;
        FrameLayout overlay = new FrameLayout(activity);
        overlay.setBackgroundColor(0x550F172A);
        overlay.setOnClickListener(v -> dlg.dismiss());

        LinearLayout card = new LinearLayout(activity);
        card.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xEBFFFFFF);
        bg.setCornerRadius(28 * d);
        bg.setStroke(Math.max(1, Math.round(d)), 0x99FFFFFF);
        card.setBackground(bg);
        int p = Math.round(22 * d);
        card.setPadding(p, p, p, p);
        card.setClickable(true);

        TextView title = new TextView(activity);
        title.setText("AQEEL AI Phone Control");
        title.setTextSize(18f);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        title.setTextColor(0xFF0F172A);
        card.addView(title);

        TextView body = new TextView(activity);
        body.setText("Enable \"AQEEL AI Phone Control\" in Android Accessibility Settings so AQEEL AI can open apps, scroll, tap buttons, read screen text, and send dictated WhatsApp messages safely at your explicit command.\n\nNo passwords, banking apps, or autonomous background actions are ever accessed.");
        body.setTextSize(13.5f);
        body.setTextColor(0xFF475569);
        body.setLineSpacing(2 * d, 1.15f);
        LinearLayout.LayoutParams bodyLp = new LinearLayout.LayoutParams(-1, -2);
        bodyLp.topMargin = Math.round(10 * d);
        bodyLp.bottomMargin = Math.round(18 * d);
        card.addView(body, bodyLp);

        LinearLayout row = new LinearLayout(activity);
        row.setOrientation(LinearLayout.HORIZONTAL);

        TextView cancel = new TextView(activity);
        cancel.setText("Later");
        cancel.setTextSize(14f);
        cancel.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        cancel.setTextColor(0xFF0F172A);
        cancel.setGravity(Gravity.CENTER);
        GradientDrawable cBg = new GradientDrawable();
        cBg.setColor(0x140F172A);
        cBg.setCornerRadius(999 * d);
        cancel.setBackground(cBg);
        cancel.setOnClickListener(v -> dlg.dismiss());
        LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(0, Math.round(46 * d), 1f);
        cLp.rightMargin = Math.round(8 * d);
        row.addView(cancel, cLp);

        TextView enable = new TextView(activity);
        enable.setText("Open Settings");
        enable.setTextSize(14f);
        enable.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        enable.setTextColor(0xFFFFFFFF);
        enable.setGravity(Gravity.CENTER);
        GradientDrawable eBg = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{0xFF007AFF, 0xFF0056D2});
        eBg.setCornerRadius(999 * d);
        enable.setBackground(eBg);
        enable.setOnClickListener(v -> {
            Prefs pr = new Prefs(activity);
            pr.set("phone_actions", true);
            pr.set("direct_touch", true);
            dlg.dismiss();
            try { AutomationState.open(activity); } catch (Exception ignored) {}
        });
        row.addView(enable, new LinearLayout.LayoutParams(0, Math.round(46 * d), 1f));
        card.addView(row, new LinearLayout.LayoutParams(-1, -2));

        int wPx = Math.min(activity.getResources().getDisplayMetrics().widthPixels - Math.round(40 * d), Math.round(360 * d));
        overlay.addView(card, new FrameLayout.LayoutParams(wPx, -2, Gravity.CENTER));
        dlg.setContentView(overlay);

        Window win = dlg.getWindow();
        if (win != null) {
            win.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
            win.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
            win.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            win.setDimAmount(0.25f);
        }
        dlg.show();
    }
}
