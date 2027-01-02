package com.aqeel.ai;

import android.Manifest;
import android.app.Activity;
import android.app.role.RoleManager;
import android.content.*;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.service.voice.VoiceInteractionService;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.*;
import android.widget.*;
import java.util.*;

/**
 * Compact Settings Hub & colorful glass subpages with distinct high-contrast Save actions,
 * live input validation, persistence checks, and unsaved-edit confirmation.
 */
final class SettingsPanels {
    static final int HUB = 0, VOICE = 1, API = 2, WAKE = 3, PHONE = 4, AUTO = 5,
            PRIVACY = 6, APPEAR = 7, ABOUT = 8, ADVANCED = 9, LEGAL = 10, PROFILE = 11, THEMES = 12, PERSONALITY = 13;

    interface Host {
        void onThemeChanged();
        void onOrbChanged();
        void onProfileChanged();
        void onTriggersChanged();
        void onToggleBuiltInTrigger(String key, boolean enable);
        void onChatCleared();
        void onOpenCustomTriggers();
        void onPickProfilePhoto();
        void onCaptureProfilePhoto();
        void onRequestPermissions(String[] perms, int code);
        void onToast(String msg);
    }

    private interface DirtyProbe {
        boolean isDirty();
    }

    private final Activity activity;
    private final Ui ui;
    private final Prefs prefs;
    private final Host host;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final List<DirtyProbe> dirtyProbes = new ArrayList<>();

    int currentSubpage = HUB;
    private ScrollView container;
    private LinearLayout root;

    // Live references updated on refresh tick
    private OrbView previewOrb;
    private android.app.Dialog profileModalDialog;
    private FrameLayout modalAvatarSlot;
    private TextView apiResultTv, wakeStatusTv, wakeBtnTv, wakeTestTv, shakeStatusTv,
            controlTv, assistTv, busyTv, diagTv;
    private ProgressBar wakeBar;
    private LiveClient apiProbe;
    private WakeEngine wakeTestEngine;

    SettingsPanels(Activity activity, Ui ui, Prefs prefs, Host host) {
        this.activity = activity;
        this.ui = ui;
        this.prefs = prefs;
        this.host = host;
    }

    View buildView() {
        container = new ScrollView(activity);
        container.setVerticalScrollBarEnabled(false);
        container.setVerticalFadingEdgeEnabled(false);
        container.setOverScrollMode(View.OVER_SCROLL_NEVER);
        container.setClipToPadding(false);
        container.setClipChildren(false);
        container.setPadding(0, 0, 0, 0);
        root = ui.glassStageVertical();
        root.setPadding(dp(16), dp(14), dp(16), dp(120));
        container.addView(root, new ScrollView.LayoutParams(-1, -2));
        render();
        return container;
    }

    boolean hasUnsavedEdits() {
        for (DirtyProbe probe : dirtyProbes) {
            if (probe.isDirty()) return true;
        }
        return false;
    }

    void confirmLeaveIfDirty(Runnable onProceed) {
        if (!hasUnsavedEdits()) {
            onProceed.run();
            return;
        }
        showThemedConfirm(
                "Unsaved edits",
                "You have unsaved changes on this page. Discard edits and leave, or stay to save?",
                "Discard & Leave",
                "Stay",
                onProceed);
    }

    boolean handleBack() {
        if (currentSubpage != HUB) {
            confirmLeaveIfDirty(() -> open(HUB));
            return true;
        }
        return false;
    }

    void open(int subpage) {
        currentSubpage = subpage;
        render();
        if (container != null) container.post(() -> container.scrollTo(0, 0));
        if (root != null) Ui.springEnter(root, prefs.flag("motion_enabled"));
    }

    void destroy() {
        handler.removeCallbacksAndMessages(null);
        stopWakeTest();
        if (apiProbe != null) {
            apiProbe.close();
            apiProbe = null;
        }
    }

    private void stopWakeTest() {
        if (wakeTestEngine != null) {
            wakeTestEngine.close();
            wakeTestEngine = null;
        }
    }

    void refreshLive() {
        ThemeTokens t = ui.theme;
        if (previewOrb != null) {
            previewOrb.setTheme(t);
            previewOrb.setStyle(prefs.orbStyle());
            previewOrb.setSizeScale(orbScale());
            previewOrb.setMotionEnabled(prefs.flag("motion_enabled"));
            previewOrb.update(OrbView.State.IDLE, 0f, null);
        }
        if (wakeStatusTv != null && wakeBar != null && wakeBtnTv != null) {
            boolean ready = WakeModel.ready(activity), running = WakeModel.installing();
            String st = WakeModel.status(activity);
            wakeStatusTv.setText(st);
            wakeStatusTv.setTextColor(ready ? t.accentGreen : st.startsWith("Install failed") ? t.error : t.accentBlue);
            wakeBtnTv.setText(ready ? "Verify installed offline model" : running ? "Installing… tap for status" : "Install / retry offline wake model");
            wakeBar.setIndeterminate(running && !st.matches(".*[0-9]+%.*"));
            int n = ready ? 100 : 0;
            java.util.regex.Matcher m = java.util.regex.Pattern.compile("([0-9]{1,3})%").matcher(st);
            if (m.find()) n = Integer.parseInt(m.group(1));
            wakeBar.setProgress(n);
        }
        if (controlTv != null) {
            controlTv.setText(AutomationState.status(activity));
            controlTv.setTextColor(AutomationState.ready(activity) ? t.accentGreen : t.accentBlue);
        }
        if (assistTv != null) {
            boolean active = VoiceInteractionService.isActiveService(activity, new ComponentName(activity, AssistantService.class));
            assistTv.setText(active ? "● AQEEL AI is your default assistant" : "○ Select AQEEL AI in Android default assistant settings");
        }
        if (busyTv != null) {
            busyTv.setText(BusyMode.summary(activity));
        }
        if (shakeStatusTv != null) {
            shakeStatusTv.setText(ShakeTorchService.statusSummary(activity));
        }
        if (diagTv != null) {
            AqeelService svc = AqeelService.instance;
            TouchService ts = TouchService.instance;
            WakeWords.Config cfg = WakeWords.buildConfig(activity);
            diagTv.setText("Service: " + (svc == null ? "Stopped" : svc.state)
                    + "\nAssistant Name: " + ProfileStore.assistantName(activity)
                    + "\nWake Phrase: " + cfg.displaySummary()
                    + "\nWake Model: " + (WakeModel.ready(activity) ? "Ready" : "Not installed")
                    + "\nAccessibility: " + (ts == null ? "Disconnected" : "Connected · " + ts.latestWindowPackage)
                    + "\nLast API Error: " + (prefs.get("last_api_error", "").isEmpty() ? "None" : prefs.get("last_api_error", "")));
        }
    }

    private int dp(float n) { return ui.dp(n); }

    private float orbScale() {
        try { return Float.parseFloat(prefs.get("orb_size", "1.0")); }
        catch (Exception e) { return 1.0f; }
    }

    static float blurRadius(Prefs p) {
        if (p == null) return 24f;
        try { return Math.max(0f, Math.min(40f, Float.parseFloat(p.get("glass_blur", "24")))); }
        catch (Exception e) { return 24f; }
    }

    void render() {
        if (root == null) return;
        root.removeAllViews();
        dirtyProbes.clear();
        stopWakeTest();
        previewOrb = null;
        apiResultTv = null;
        wakeStatusTv = null;
        wakeBtnTv = null;
        wakeTestTv = null;
        shakeStatusTv = null;
        wakeBar = null;
        controlTv = null;
        assistTv = null;
        busyTv = null;
        diagTv = null;

        if (profileModalDialog != null && profileModalDialog.isShowing() && modalAvatarSlot != null) {
            refreshModalAvatarView();
        }
        switch (currentSubpage) {
            case PROFILE: renderProfile(); break;
            case PERSONALITY: renderPersonality(); break;
            case VOICE: renderVoice(); break;
            case API: renderApi(); break;
            case WAKE: renderWake(); break;
            case PHONE: renderPhone(); break;
            case AUTO: renderAutomation(); break;
            case PRIVACY: renderPrivacy(); break;
            case APPEAR: renderAppearance(); break;
            case THEMES: renderThemes(); break;
            case ABOUT: renderAbout(); break;
            case ADVANCED: renderAdvanced(); break;
            case LEGAL: renderLegal(); break;
            default: renderHub(); break;
        }
        refreshLive();
    }

    // ---- 0. COMPACT SETTINGS HUB ----
    private void renderHub() {
        ThemeTokens t = ui.theme;
        TextView title = ui.text("Settings", 25, t.textPrimary);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        root.addView(title);
        ui.gap(root, 10);

        // 1. Upgraded Profile Card at top of Settings (68dp premium avatar, bold uppercase title, AQEEL AI badge, squircle Edit box)
        LinearLayout profileCard = ui.row();
        profileCard.setPadding(dp(18), dp(16), dp(16), dp(16));
        ui.applyLiquidCard(profileCard, 22, true);
        Ui.attachPressEffect(profileCard, prefs.flag("motion_enabled"));
        profileCard.setClickable(true);
        profileCard.setFocusable(true);
        profileCard.setOnClickListener(v -> showProfileSetupModal());

        FrameLayout avatarHalo = new FrameLayout(activity);
        avatarHalo.setClipChildren(false);
        avatarHalo.setClipToPadding(false);
        View haloGlow = new View(activity);
        int haloAccent = "obsidian".equals(t.id)
                ? 0x26FFFFFF
                : ThemeTokens.withAlpha(t.primaryAccent, t.light ? 0x24 : 0x36);
        GradientDrawable haloBg = new GradientDrawable();
        haloBg.setShape(GradientDrawable.OVAL);
        haloBg.setGradientType(GradientDrawable.RADIAL_GRADIENT);
        haloBg.setGradientRadius(dp(39));
        haloBg.setColors(new int[]{haloAccent, 0x00000000});
        haloGlow.setBackground(haloBg);
        avatarHalo.addView(haloGlow, new FrameLayout.LayoutParams(dp(78), dp(78), Gravity.CENTER));

        FrameLayout avatarWrap = new FrameLayout(activity);
        GradientDrawable ringBg = new GradientDrawable();
        ringBg.setShape(GradientDrawable.OVAL);
        ringBg.setStroke(dp(2f), t.light ? 0xEBFFFFFF : 0x48FFFFFF);
        ringBg.setColor(0x00000000);
        avatarWrap.setBackground(ringBg);
        avatarWrap.setPadding(dp(2), dp(2), dp(2), dp(2));
        avatarWrap.setClickable(true);
        avatarWrap.setFocusable(true);
        avatarWrap.setContentDescription("Change profile photo");
        avatarWrap.setOnClickListener(v -> showProfilePhotoMenu());
        avatarWrap.addView(buildAvatarView(68), new FrameLayout.LayoutParams(-1, -1));
        avatarHalo.addView(avatarWrap, new FrameLayout.LayoutParams(dp(72), dp(72), Gravity.CENTER));
        profileCard.addView(avatarHalo, new LinearLayout.LayoutParams(dp(74), dp(74)));

        LinearLayout pWords = ui.vertical();
        pWords.setPadding(dp(14), 0, dp(8), 0);
        boolean hasName = ProfileStore.hasDisplayName(activity);
        TextView pName = ui.text(
                hasName ? ProfileStore.displayName(activity).toUpperCase(Locale.ROOT) : "SET YOUR PROFILE NAME",
                14.5f,
                hasName ? t.textPrimary : t.textPrimary);
        pName.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        pName.setLetterSpacing(0.04f);
        pName.setMaxLines(1);
        pName.setEllipsize(android.text.TextUtils.TruncateAt.END);
        pWords.addView(pName);
        ui.gap(pWords, 6);

        LinearLayout badgeRow = ui.row();
        TextView badge = ui.text("AQEEL AI", 10f, t.textPrimary);
        badge.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        badge.setLetterSpacing(0.08f);
        badge.setPadding(dp(9), dp(3), dp(9), dp(3));
        GradientDrawable bBg = new GradientDrawable();
        bBg.setColor(t.light ? 0x160F172A : 0x24FFFFFF);
        bBg.setCornerRadius(dp(999));
        bBg.setStroke(Math.max(1, dp(1)), t.border);
        badge.setBackground(bBg);
        badgeRow.addView(badge, new LinearLayout.LayoutParams(-2, -2));

        String nick = prefs.get("profile_nickname", "").trim();
        if (!nick.isEmpty()) {
            TextView nickTv = ui.text("  Call me: " + nick, 11.5f, t.textSecondary);
            nickTv.setMaxLines(1);
            nickTv.setEllipsize(android.text.TextUtils.TruncateAt.END);
            badgeRow.addView(nickTv, new LinearLayout.LayoutParams(0, -2, 1f));
        }
        pWords.addView(badgeRow, new LinearLayout.LayoutParams(-1, -2));
        profileCard.addView(pWords, new LinearLayout.LayoutParams(0, -2, 1f));

        int editBgCol = "obsidian".equals(t.id)
                ? 0x22FFFFFF
                : ThemeTokens.withAlpha(t.primaryAccent, t.light ? 0x1F : 0x2A);
        int editRimCol = "obsidian".equals(t.id)
                ? t.border
                : ThemeTokens.withAlpha(t.primaryAccent, t.light ? 0x45 : 0x55);
        int editTxtCol = t.light ? t.accentBlue : 0xFFFFFFFF;
        TextView editProfileBtn = ui.text("Edit", 13, editTxtCol);
        editProfileBtn.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        editProfileBtn.setPadding(dp(16), dp(9), dp(16), dp(9));
        editProfileBtn.setMinimumHeight(dp(38));
        editProfileBtn.setGravity(Gravity.CENTER);
        editProfileBtn.setBackground(ui.waterDropDrawable(ui.shape(editBgCol, 14, editRimCol), 14));
        Ui.clearShadow(editProfileBtn);
        Ui.attachPressEffect(editProfileBtn, prefs.flag("motion_enabled"), 0.94f);
        editProfileBtn.setOnClickListener(v -> showProfileSetupModal());
        profileCard.addView(editProfileBtn);

        root.addView(profileCard, new LinearLayout.LayoutParams(-1, -2));
        ui.gap(root, 12);

        // 2. Inline Appearance & Themes directly BELOW Profile Card:
        //    5 circular 44dp theme swatches + 6 AI Orb style pills + borderless Orb Size & Glass Blur sliders
        LinearLayout inlineAppearance = card("Appearance & Themes", t.name + " · " + OrbView.labelForStyle(prefs.orbStyle()), 0);
        LinearLayout swatchRow = ui.row();
        for (int i = 0; i < ThemeTokens.ALL.length; i++) {
            final ThemeTokens item = ThemeTokens.ALL[i];
            boolean sel = item.name.equals(t.name);
            LinearLayout itemCol = ui.vertical();
            itemCol.setGravity(Gravity.CENTER_HORIZONTAL);
            itemCol.setClickable(true);
            itemCol.setFocusable(true);
            itemCol.setContentDescription(item.name + " theme");
            itemCol.setOnClickListener(v -> {
                prefs.setCommit("ui_theme", item.name);
                host.onThemeChanged();
            });
            Ui.attachPressEffect(itemCol, prefs.flag("motion_enabled"));

            FrameLayout ringWrap = new FrameLayout(activity);
            if (sel) {
                GradientDrawable glowRing = new GradientDrawable();
                glowRing.setShape(GradientDrawable.OVAL);
                glowRing.setColor(ThemeTokens.withAlpha(t.primaryAccent, 0x26));
                glowRing.setStroke(dp(2.5f), t.primaryAccent);
                ringWrap.setBackground(glowRing);
            }
            View swatchCircle = new View(activity);
            GradientDrawable circBg = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                    new int[]{item.meshC1, item.background, item.meshC2});
            circBg.setShape(GradientDrawable.OVAL);
            circBg.setStroke(dp(1), t.light ? 0x44101828 : 0x55FFFFFF);
            swatchCircle.setBackground(circBg);
            ringWrap.addView(swatchCircle, new FrameLayout.LayoutParams(dp(44), dp(44), Gravity.CENTER));
            LinearLayout.LayoutParams ringLp = new LinearLayout.LayoutParams(dp(52), dp(52));
            ringLp.gravity = Gravity.CENTER_HORIZONTAL;
            itemCol.addView(ringWrap, ringLp);

            ui.gap(itemCol, 8);
            TextView lbl = ui.text(item.name, 10.5f, sel ? t.textPrimary : t.textSecondary);
            lbl.setTypeface(Typeface.create(sel ? "sans-serif" : "sans-serif-medium", sel ? Typeface.BOLD : Typeface.NORMAL));
            lbl.setGravity(Gravity.CENTER);
            lbl.setTextAlignment(View.TEXT_ALIGNMENT_CENTER);
            lbl.setMaxLines(1);
            lbl.setSingleLine(true);
            itemCol.addView(lbl, new LinearLayout.LayoutParams(-1, -2));

            swatchRow.addView(itemCol, new LinearLayout.LayoutParams(0, -2, 1f));
        }
        inlineAppearance.addView(swatchRow, new LinearLayout.LayoutParams(-1, -2));
        ui.gap(inlineAppearance, 14);

        // Clean 3x2 grid of Orb Style pills (100% inside card padding, zero horizontal overflow)
        TextView orbHdr = ui.text("Orb Style", 13f, t.textPrimary);
        orbHdr.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        inlineAppearance.addView(orbHdr);
        ui.gap(inlineAppearance, 10);
        String activeOrbId = OrbView.resolveStyle(prefs.orbStyle());
        LinearLayout orbGrid = ui.vertical();
        for (int r = 0; r < 2; r++) {
            LinearLayout orbRow = ui.row();
            for (int cIdx = 0; cIdx < 3; cIdx++) {
                int idx = r * 3 + cIdx;
                if (idx >= OrbView.STYLES.length) break;
                final String orbId = OrbView.STYLES[idx];
                boolean sel = orbId.equals(activeOrbId);
                TextView pill = ui.text(OrbView.STYLE_LABELS[idx], 12.5f, sel ? t.chipSelectedText : t.textPrimary);
                pill.setTypeface(Typeface.create("sans-serif-medium", sel ? Typeface.BOLD : Typeface.NORMAL));
                pill.setGravity(Gravity.CENTER);
                pill.setTextAlignment(View.TEXT_ALIGNMENT_CENTER);
                pill.setMinimumHeight(dp(39));
                pill.setMaxLines(1);
                pill.setSingleLine(true);
                pill.setPadding(dp(8), dp(8), dp(8), dp(8));
                pill.setBackground(ui.waterDropDrawable(ui.shape(sel ? t.chipSelectedFill : t.chipFill, 999, sel ? 0 : t.border), 999));
                pill.setClickable(true);
                pill.setFocusable(true);
                Ui.attachPressEffect(pill, prefs.flag("motion_enabled"));
                pill.setOnClickListener(v -> {
                    prefs.setCommit("orb_style", orbId);
                    host.onOrbChanged();
                    render();
                });
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1f);
                if (cIdx > 0) lp.leftMargin = dp(8);
                orbRow.addView(pill, lp);
            }
            orbGrid.addView(orbRow, new LinearLayout.LayoutParams(-1, -2));
            if (r == 0) ui.gap(orbGrid, 8);
        }
        inlineAppearance.addView(orbGrid, new LinearLayout.LayoutParams(-1, -2));
        ui.gap(inlineAppearance, 12);

        // Borderless aligned Orb Size & Glass Blur sliders directly inside outer glass card
        addSlider(inlineAppearance, "Orb Size", 65, 135, Math.round(orbScale() * 100f),
                v -> String.format(Locale.US, "%.2fx", v / 100f),
                v -> {
                    prefs.set("orb_size", String.format(Locale.US, "%.2f", v / 100f));
                    host.onOrbChanged();
                    refreshLive();
                }, false);

        addSlider(inlineAppearance, "Glass Blur", 0, 40, Math.round(blurRadius(prefs)),
                v -> v + "dp",
                v -> {
                    prefs.set("glass_blur", String.valueOf(v));
                    host.onOrbChanged();
                }, false);

        // 3. Headline-only slim standalone frosted glass cards for all remaining Settings categories
        hubRow(root, "heart", "Personality & Mood", null, PERSONALITY, false);
        hubRow(root, "speaker", "Voice & Speech", null, VOICE, false);
        hubRow(root, "key", "AI & API", null, API, false);
        hubRow(root, "wave", "Wake Word & Identity", null, WAKE, false);
        hubRow(root, "shield", "Phone Control", null, PHONE, false);
        hubRow(root, "bolt", "Automation", null, AUTO, false);
        hubRow(root, "lock", "Privacy & Memory", null, PRIVACY, false);
        hubRow(root, "palette", "Orb Preview & Effects", null, APPEAR, false);
        hubRow(root, "cpu", "Advanced", null, ADVANCED, false);
        hubRow(root, "info", "About", null, ABOUT, true);

        ui.gap(root, 12);
        TextView sig = ui.text("Developed by Mohammad Akil Akhtar", 12, t.textMuted);
        sig.setGravity(Gravity.CENTER);
        sig.setPadding(dp(12), dp(10), dp(12), dp(10));
        root.addView(sig, new LinearLayout.LayoutParams(-1, -2));
    }

    private View buildAvatarView(int sizeDp) {
        android.graphics.Bitmap avatarBmp = ProfileStore.loadAvatar(activity);
        if (avatarBmp != null) {
            ImageView iv = new ImageView(activity);
            iv.setImageBitmap(makeCircularBitmap(avatarBmp));
            iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            return iv;
        }
        ThemeTokens t = ui.theme;
        int labelColor = "pearl".equals(t.id) ? t.textPrimary : 0xFFFFFFFF;
        TextView initTv = ui.text(ProfileStore.initials(activity), sizeDp >= 64 ? 24 : (sizeDp > 56 ? 26 : 16), labelColor);
        initTv.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        initTv.setGravity(Gravity.CENTER);
        initTv.setBackground(new Ui.LiquidAvatarDrawable(activity, t));
        return initTv;
    }

    private android.graphics.Bitmap makeCircularBitmap(android.graphics.Bitmap src) {
        int size = Math.min(src.getWidth(), src.getHeight());
        android.graphics.Bitmap out = android.graphics.Bitmap.createBitmap(size, size, android.graphics.Bitmap.Config.ARGB_8888);
        android.graphics.Canvas c = new android.graphics.Canvas(out);
        android.graphics.Paint p = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        p.setShader(new android.graphics.BitmapShader(src, android.graphics.Shader.TileMode.CLAMP, android.graphics.Shader.TileMode.CLAMP));
        c.drawCircle(size / 2f, size / 2f, size / 2f, p);
        return out;
    }

    private void showProfilePhotoMenu() {
        ThemeTokens t = ui.theme;
        boolean hasPhoto = ProfileStore.hasAvatar(activity);
        LinearLayout content = ui.vertical();

        // Top drag handle pill (40dp x 4dp)
        View handle = new View(activity);
        GradientDrawable hBg = new GradientDrawable();
        hBg.setColor(t.light ? 0x260F172A : 0x38FFFFFF);
        hBg.setCornerRadius(dp(2));
        handle.setBackground(hBg);
        LinearLayout.LayoutParams hLp = new LinearLayout.LayoutParams(dp(40), dp(4));
        hLp.gravity = Gravity.CENTER_HORIZONTAL;
        content.addView(handle, hLp);
        ui.gap(content, 14);

        // Header row: bold Profile Photo title + compact close circle icon
        LinearLayout hdr = ui.row();
        TextView hdrTitle = ui.text("Profile Photo", 18.5f, t.textPrimary);
        hdrTitle.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        hdr.addView(hdrTitle, new LinearLayout.LayoutParams(0, -2, 1f));

        FrameLayout closeBtn = new FrameLayout(activity);
        closeBtn.setBackground(ui.waterDropDrawable(
                ui.shape(t.light ? 0x140F172A : 0x1FFFFFFF, 18, 0), 18));
        Ui.clearShadow(closeBtn);
        closeBtn.setClickable(true);
        closeBtn.setFocusable(true);
        closeBtn.setContentDescription("Close");
        Ui.attachPressEffect(closeBtn, prefs.flag("motion_enabled"));
        closeBtn.addView(new Ui.Icon(activity, "close", t.textPrimary),
                new FrameLayout.LayoutParams(dp(16), dp(16), Gravity.CENTER));
        hdr.addView(closeBtn, new LinearLayout.LayoutParams(dp(36), dp(36)));
        content.addView(hdr, new LinearLayout.LayoutParams(-1, -2));
        ui.gap(content, 16);

        final android.app.Dialog[] sheetRef = new android.app.Dialog[1];
        closeBtn.setOnClickListener(v -> { if (sheetRef[0] != null) sheetRef[0].dismiss(); });

        // Two side-by-side icon-action glass cards: Take Photo & Choose from Gallery
        LinearLayout cardsRow = ui.row();
        LinearLayout takeCard = photoSheetActionCard("cam_badge", "Take Photo", () -> {
            if (sheetRef[0] != null) sheetRef[0].dismiss();
            host.onCaptureProfilePhoto();
        });
        LinearLayout galleryCard = photoSheetActionCard("gallery", "Choose from Gallery", () -> {
            if (sheetRef[0] != null) sheetRef[0].dismiss();
            host.onPickProfilePhoto();
        });
        LinearLayout.LayoutParams lp1 = new LinearLayout.LayoutParams(0, -2, 1f);
        lp1.rightMargin = dp(6);
        LinearLayout.LayoutParams lp2 = new LinearLayout.LayoutParams(0, -2, 1f);
        lp2.leftMargin = dp(6);
        cardsRow.addView(takeCard, lp1);
        cardsRow.addView(galleryCard, lp2);
        content.addView(cardsRow, new LinearLayout.LayoutParams(-1, -2));

        // Optional destructive link when a custom photo is set
        if (hasPhoto) {
            ui.gap(content, 14);
            TextView removeBtn = ui.text("Remove Photo", 14.5f, t.error);
            removeBtn.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
            removeBtn.setGravity(Gravity.CENTER);
            removeBtn.setMinimumHeight(dp(44));
            removeBtn.setBackground(ui.waterDropDrawable(
                    ui.shape(t.light ? 0x12C62828 : 0x1EFF8A8A, 22, 0), 22));
            removeBtn.setClickable(true);
            removeBtn.setFocusable(true);
            Ui.attachPressEffect(removeBtn, prefs.flag("motion_enabled"));
            removeBtn.setOnClickListener(v -> {
                if (sheetRef[0] != null) sheetRef[0].dismiss();
                ProfileStore.removeAvatar(activity);
                render();
                host.onToast("Profile photo removed.");
            });
            content.addView(removeBtn, new LinearLayout.LayoutParams(-1, dp(44)));
        }

        sheetRef[0] = ui.showGlassBottomSheet(content);
    }

    private LinearLayout photoSheetActionCard(String iconType, String label, Runnable onClick) {
        ThemeTokens t = ui.theme;
        LinearLayout card = ui.vertical();
        card.setGravity(Gravity.CENTER);
        card.setPadding(dp(12), dp(18), dp(12), dp(16));
        card.setBackground(ui.waterDropCard(20));
        Ui.clearShadow(card);
        card.setClickable(true);
        card.setFocusable(true);
        Ui.attachPressEffect(card, prefs.flag("motion_enabled"));
        card.setOnClickListener(v -> onClick.run());

        FrameLayout badge = new FrameLayout(activity);
        GradientDrawable badgeBg = new GradientDrawable();
        badgeBg.setShape(GradientDrawable.OVAL);
        badgeBg.setColor(ThemeTokens.withAlpha(t.primaryAccent, t.light ? 0x1F : 0x2E));
        badge.setBackground(badgeBg);
        badge.addView(new Ui.Icon(activity, iconType, t.light ? t.primaryAccent : t.textPrimary),
                new FrameLayout.LayoutParams(dp(22), dp(22), Gravity.CENTER));
        card.addView(badge, new LinearLayout.LayoutParams(dp(44), dp(44)));
        ui.gap(card, 10);

        TextView tv = ui.text(label, 13.5f, t.textPrimary);
        tv.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        tv.setGravity(Gravity.CENTER);
        tv.setMaxLines(1);
        tv.setEllipsize(android.text.TextUtils.TruncateAt.END);
        card.addView(tv);
        return card;
    }

    // ---- 11. V5 ULTRA CENTERED LIQUID GLASS PROFILE SETUP MODAL ----
    private void refreshModalAvatarView() {
        if (modalAvatarSlot == null) return;
        modalAvatarSlot.removeAllViews();
        modalAvatarSlot.addView(buildAvatarView(90), new FrameLayout.LayoutParams(-1, -1));
    }

    private FrameLayout buildProfileAvatarAnchor(ThemeTokens t) {
        FrameLayout outer = new FrameLayout(activity);
        outer.setClipChildren(false);
        outer.setClipToPadding(false);

        // Soft theme-matched halo behind 96dp circular avatar (neutral graphite glow on Obsidian, accent on others)
        int haloColor = "obsidian".equals(t.id) ? 0x30FFFFFF : ThemeTokens.withAlpha(t.primaryAccent, 0x42);
        View glow = new View(activity);
        GradientDrawable glowBg = new GradientDrawable();
        glowBg.setShape(GradientDrawable.OVAL);
        glowBg.setGradientType(GradientDrawable.RADIAL_GRADIENT);
        glowBg.setGradientRadius(dp(58));
        glowBg.setColors(new int[]{haloColor, 0x00000000});
        glow.setBackground(glowBg);
        outer.addView(glow, new FrameLayout.LayoutParams(dp(116), dp(116), Gravity.CENTER));

        FrameLayout avatarFrame = new FrameLayout(activity);
        GradientDrawable ringBg = new GradientDrawable();
        ringBg.setShape(GradientDrawable.OVAL);
        ringBg.setColor(0x00000000);
        ringBg.setStroke(dp(3), 0xFFFFFFFF);
        avatarFrame.setBackground(ringBg);
        avatarFrame.setPadding(dp(3), dp(3), dp(3), dp(3));

        modalAvatarSlot = new FrameLayout(activity);
        refreshModalAvatarView();
        avatarFrame.addView(modalAvatarSlot, new FrameLayout.LayoutParams(-1, -1));
        outer.addView(avatarFrame, new FrameLayout.LayoutParams(dp(96), dp(96), Gravity.CENTER));

        // 32dp circular Camera Badge pinned to bottom-right with 2.5dp white border
        FrameLayout camBadge = new FrameLayout(activity);
        GradientDrawable badgeBg = new GradientDrawable();
        badgeBg.setShape(GradientDrawable.OVAL);
        badgeBg.setColor(t.primaryAccent);
        badgeBg.setStroke(dp(2.5f), 0xFFFFFFFF);
        camBadge.setBackground(badgeBg);
        camBadge.addView(new Ui.Icon(activity, "cam_badge", 0xFFFFFFFF),
                new FrameLayout.LayoutParams(dp(15), dp(15), Gravity.CENTER));
        FrameLayout.LayoutParams badgeLp = new FrameLayout.LayoutParams(dp(32), dp(32), Gravity.BOTTOM | Gravity.END);
        badgeLp.rightMargin = dp(8);
        badgeLp.bottomMargin = dp(8);
        outer.addView(camBadge, badgeLp);

        outer.setClickable(true);
        outer.setFocusable(true);
        outer.setContentDescription("Tap avatar to change photo");
        outer.setOnClickListener(v -> showProfilePhotoMenu());
        Ui.attachPressEffect(outer, prefs.flag("motion_enabled"));
        return outer;
    }

    private void showProfileSetupModal() {
        if (profileModalDialog != null && profileModalDialog.isShowing()) {
            profileModalDialog.dismiss();
        }
        ThemeTokens t = ui.theme;
        android.app.Dialog dlg = new android.app.Dialog(activity);
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dlg.setCanceledOnTouchOutside(true);

        // Translucent dimmed overlay that closes modal on tap outside
        FrameLayout overlay = new FrameLayout(activity);
        overlay.setBackgroundColor(t.light ? 0x470F172A : 0x66060910);
        overlay.setOnClickListener(v -> dlg.dismiss());

        int screenW = activity.getResources().getDisplayMetrics().widthPixels;
        int modalW = Math.min(screenW - dp(40), dp(360));

        LinearLayout modal = ui.vertical();
        GradientDrawable modalBg = new GradientDrawable();
        modalBg.setColor(t.light ? 0xE6FFFFFF : 0xE8181C24);
        modalBg.setCornerRadius(dp(28));
        modalBg.setStroke(Math.max(1, dp(1)), t.light ? 0x99FFFFFF : 0x38FFFFFF);
        modal.setBackground(modalBg);
        modal.setElevation(dp(12));
        modal.setPadding(dp(22), dp(22), dp(22), dp(26));
        modal.setClickable(true); // prevent backdrop click-through

        // Header Row: Bold "Profile Setup" (18sp) + 34dp circular "x" close button
        LinearLayout hdr = ui.row();
        TextView hdrTitle = ui.text("Profile Setup", 18, t.textPrimary);
        hdrTitle.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        hdr.addView(hdrTitle, new LinearLayout.LayoutParams(0, -2, 1f));

        FrameLayout closeBtn = new FrameLayout(activity);
        closeBtn.setBackground(ui.waterDropDrawable(
                ui.shape(t.light ? 0x140F172A : 0x1FFFFFFF, 17, 0), 17));
        Ui.clearShadow(closeBtn);
        closeBtn.setClickable(true);
        closeBtn.setFocusable(true);
        closeBtn.setContentDescription("Close Profile Setup");
        Ui.attachPressEffect(closeBtn, prefs.flag("motion_enabled"));
        closeBtn.addView(new Ui.Icon(activity, "close", t.textPrimary),
                new FrameLayout.LayoutParams(dp(15), dp(15), Gravity.CENTER));
        closeBtn.setOnClickListener(v -> dlg.dismiss());
        hdr.addView(closeBtn, new LinearLayout.LayoutParams(dp(34), dp(34)));
        modal.addView(hdr, new LinearLayout.LayoutParams(-1, -2));
        ui.gap(modal, 14);

        // Centered 96dp Avatar + 32dp Camera Badge + subtle hint
        LinearLayout centerWrap = ui.vertical();
        centerWrap.setGravity(Gravity.CENTER_HORIZONTAL);
        centerWrap.setClipChildren(false);
        centerWrap.setClipToPadding(false);
        centerWrap.addView(buildProfileAvatarAnchor(t), new LinearLayout.LayoutParams(dp(116), dp(116)));
        ui.gap(centerWrap, 6);
        centerWrap.addView(ui.text("Tap avatar to change photo", 12.5f, t.textSecondary));
        modal.addView(centerWrap, new LinearLayout.LayoutParams(-1, -2));
        ui.gap(modal, 18);

        final String[] savedFullRef = {ProfileStore.rawDisplayName(activity)};
        final String[] savedNickRef = {prefs.get("profile_nickname", "").trim()};

        EditText nameEt = singleLayerField(modal, "Full Name", savedFullRef[0], "Enter your full name");
        EditText nickEt = singleLayerField(modal, "Call me / Nickname", savedNickRef[0], "Optional preferred name");

        TextView statusTv = ui.text("", 12, t.error);
        statusTv.setVisibility(View.GONE);
        modal.addView(statusTv);

        ui.gap(modal, 8);
        LinearLayout actionRow = ui.row();

        TextView cancelPill = ui.text("Cancel", 14.5f, t.textPrimary);
        cancelPill.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        cancelPill.setGravity(Gravity.CENTER);
        cancelPill.setClickable(true);
        cancelPill.setFocusable(true);
        cancelPill.setBackground(ui.waterDropDrawable(
                ui.shape(t.light ? 0x120F172A : 0x18FFFFFF, 999, t.border), 999));
        Ui.attachPressEffect(cancelPill, prefs.flag("motion_enabled"), 0.94f);
        cancelPill.setOnClickListener(v -> dlg.dismiss());
        LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(0, dp(48), 1f);
        cLp.rightMargin = dp(8);
        actionRow.addView(cancelPill, cLp);

        TextView savePill = ui.text("Save", 14.5f, t.light ? 0xFFFFFFFF : t.saveText);
        savePill.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        savePill.setGravity(Gravity.CENTER);
        savePill.setClickable(true);
        savePill.setFocusable(true);
        GradientDrawable pillBg = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{t.saveGradStart, t.saveGradEnd});
        pillBg.setCornerRadius(dp(999));
        savePill.setBackground(ui.waterDropDrawable(pillBg, 999));
        savePill.setElevation(dp(6));
        Ui.attachPressEffect(savePill, prefs.flag("motion_enabled"), 0.94f);
        savePill.setOnClickListener(v -> {
            String cleanFull = ProfileStore.sanitizeName(nameEt.getText().toString(), 40);
            String cleanNick = ProfileStore.sanitizeName(nickEt.getText().toString(), 24);
            if (cleanFull.isEmpty()) {
                statusTv.setText("Please enter your Full Name.");
                statusTv.setVisibility(View.VISIBLE);
                return;
            }
            if (ProfileStore.saveDisplayName(activity, cleanFull)
                    && prefs.setCommit("profile_nickname", cleanNick)) {
                host.onProfileChanged();
                render();
                host.onToast("Profile saved.");
                dlg.dismiss();
            } else {
                statusTv.setText("Could not save profile. Please try again.");
                statusTv.setVisibility(View.VISIBLE);
            }
        });
        actionRow.addView(savePill, new LinearLayout.LayoutParams(0, dp(48), 1f));
        modal.addView(actionRow, new LinearLayout.LayoutParams(-1, -2));

        FrameLayout.LayoutParams cardLp = new FrameLayout.LayoutParams(modalW, -2, Gravity.CENTER);
        overlay.addView(modal, cardLp);
        dlg.setContentView(overlay);

        Window w = dlg.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT));
            w.setDimAmount(0f);
            w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
            if (Build.VERSION.SDK_INT >= 31) {
                try {
                    w.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND);
                    WindowManager.LayoutParams attrs = w.getAttributes();
                    attrs.setBlurBehindRadius(22);
                    w.setAttributes(attrs);
                } catch (Throwable ignored) {}
            }
        }
        dlg.setOnDismissListener(d -> {
            if (profileModalDialog == dlg) {
                profileModalDialog = null;
                modalAvatarSlot = null;
            }
        });
        profileModalDialog = dlg;
        overlay.setAlpha(0f);
        modal.setScaleX(0.92f);
        modal.setScaleY(0.92f);
        modal.setTranslationY(dp(18));
        modal.setAlpha(0f);
        dlg.show();
        overlay.animate().alpha(1f).setDuration(220).start();
        modal.animate().scaleX(1f).scaleY(1f).translationY(0f).alpha(1f)
                .setDuration(320)
                .setInterpolator(new android.view.animation.OvershootInterpolator(1.05f))
                .start();
    }

    private void renderProfile() {
        subHeader("Profile Setup");
        ThemeTokens t = ui.theme;

        LinearLayout pCard = card("Profile Setup", null, 1);

        LinearLayout centerWrap = ui.vertical();
        centerWrap.setGravity(Gravity.CENTER_HORIZONTAL);
        centerWrap.setClipChildren(false);
        centerWrap.setClipToPadding(false);
        centerWrap.addView(buildProfileAvatarAnchor(t), new LinearLayout.LayoutParams(dp(116), dp(116)));
        ui.gap(centerWrap, 6);
        centerWrap.addView(ui.text("Tap avatar to change photo", 12.5f, t.textSecondary));
        pCard.addView(centerWrap, new LinearLayout.LayoutParams(-1, -2));
        ui.gap(pCard, 18);

        final String[] savedFullRef = {ProfileStore.rawDisplayName(activity)};
        final String[] savedNickRef = {prefs.get("profile_nickname", "").trim()};

        EditText nameEt = singleLayerField(pCard, "Full Name", savedFullRef[0], "Enter your full name");
        EditText nickEt = singleLayerField(pCard, "Call me / Nickname", savedNickRef[0], "Optional preferred name");

        TextView statusTv = ui.text(savedFullRef[0].isEmpty()
                ? "Enter your Full Name and tap Save Profile."
                : "Active profile: " + savedFullRef[0] + (savedNickRef[0].isEmpty() ? "" : " (“" + savedNickRef[0] + "”)"),
                12, t.accentBlue);
        pCard.addView(statusTv);
        ui.gap(pCard, 14);

        final boolean[] saving = {false};
        final TextView[] savePill = new TextView[1];
        Runnable syncState = () -> {
            if (saving[0] || savePill[0] == null) return;
            String curFull = ProfileStore.sanitizeName(nameEt.getText().toString(), 40);
            String curNick = ProfileStore.sanitizeName(nickEt.getText().toString(), 24);
            boolean unchanged = curFull.equals(savedFullRef[0]) && curNick.equals(savedNickRef[0]);
            if (curFull.isEmpty()) {
                statusTv.setText("Enter at least 1 character for Full Name.");
                statusTv.setTextColor(t.textSecondary);
                styleFullSavePill(savePill[0], false, "Save Profile");
            } else if (unchanged) {
                styleFullSavePill(savePill[0], false, "Save Profile");
            } else {
                statusTv.setText("Unsaved changes — tap Save Profile to apply immediately.");
                statusTv.setTextColor(t.accentBlue);
                styleFullSavePill(savePill[0], true, "Save Profile");
            }
        };

        savePill[0] = ui.text("Save Profile", 15, t.saveText);
        savePill[0].setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        savePill[0].setGravity(Gravity.CENTER);
        savePill[0].setClickable(true);
        savePill[0].setFocusable(true);
        savePill[0].setOnClickListener(v -> {
            if (saving[0]) return;
            String cleanFull = ProfileStore.sanitizeName(nameEt.getText().toString(), 40);
            String cleanNick = ProfileStore.sanitizeName(nickEt.getText().toString(), 24);
            if (cleanFull.isEmpty()) {
                statusTv.setText("Enter a valid Full Name before saving.");
                statusTv.setTextColor(t.error);
                return;
            }
            if (cleanFull.equals(savedFullRef[0]) && cleanNick.equals(savedNickRef[0])) return;
            saving[0] = true;
            styleFullSavePill(savePill[0], false, "Saving…");
            boolean ok1 = ProfileStore.saveDisplayName(activity, cleanFull);
            boolean ok2 = prefs.setCommit("profile_nickname", cleanNick);
            saving[0] = false;
            if (ok1 && ok2) {
                savedFullRef[0] = cleanFull;
                savedNickRef[0] = cleanNick;
                nameEt.setText(cleanFull);
                nameEt.setSelection(cleanFull.length());
                nickEt.setText(cleanNick);
                nickEt.setSelection(cleanNick.length());
                statusTv.setText("✓ Saved: " + cleanFull + (cleanNick.isEmpty() ? "" : " (“" + cleanNick + "”)"));
                statusTv.setTextColor(t.accentGreen);
                styleFullSavePill(savePill[0], false, "✓ Profile Saved");
                host.onProfileChanged();
                handler.postDelayed(syncState, 1600);
            } else {
                statusTv.setText("Could not save profile. Tap Save Profile to retry.");
                statusTv.setTextColor(t.error);
                styleFullSavePill(savePill[0], true, "Retry Save Profile");
            }
        });
        styleFullSavePill(savePill[0], false, "Save Profile");
        watchText(nameEt, syncState);
        watchText(nickEt, syncState);
        dirtyProbes.add(() -> !ProfileStore.sanitizeName(nameEt.getText().toString(), 40).equals(savedFullRef[0])
                || !ProfileStore.sanitizeName(nickEt.getText().toString(), 24).equals(savedNickRef[0]));

        pCard.addView(savePill[0], new LinearLayout.LayoutParams(-1, dp(48)));

        if (!savedFullRef[0].isEmpty()) {
            ui.gap(pCard, 10);
            rowAction(pCard, "Clear Saved Name", () -> showThemedConfirm(
                    "Clear profile name?",
                    "AQEEL AI will ask for your name again if asked.",
                    "Clear Name", "Cancel", () -> {
                        ProfileStore.saveDisplayName(activity, "");
                        prefs.setCommit("profile_nickname", "");
                        host.onProfileChanged();
                        render();
                    }));
        }
    }

    private EditText singleLayerField(LinearLayout parent, String label, String val, String hint) {
        ThemeTokens t = ui.theme;
        TextView lbl = ui.text(label, 12.5f, t.textSecondary);
        lbl.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        parent.addView(lbl);
        ui.gap(parent, 6);
        EditText e = new EditText(activity);
        e.setSingleLine(true);
        e.setTextSize(14.5f);
        e.setTextColor(t.textPrimary);
        e.setHintTextColor(t.textMuted);
        e.setHint(hint);
        e.setMinimumHeight(dp(46));
        e.setPadding(dp(14), dp(10), dp(14), dp(10));
        e.setBackground(ui.shape(t.light ? 0x66F1F5F9 : 0x24FFFFFF, 14, t.light ? 0x220F172A : 0x2EFFFFFF));
        e.setText(val);
        parent.addView(e, new LinearLayout.LayoutParams(-1, dp(46)));
        ui.gap(parent, 14);
        return e;
    }

    private void styleFullSavePill(TextView pill, boolean enabled, String text) {
        ThemeTokens t = ui.theme;
        pill.setText(text);
        pill.setEnabled(enabled);
        pill.setClickable(enabled);
        if (enabled) {
            GradientDrawable bg = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                    new int[]{t.saveGradStart, t.saveGradEnd});
            bg.setCornerRadius(dp(25));
            pill.setBackground(bg);
            pill.setTextColor(t.saveText);
            pill.setAlpha(1f);
        } else {
            pill.setBackground(ui.shape(t.saveDisabledBg, 25, 0));
            pill.setTextColor(t.saveDisabledText);
            pill.setAlpha(0.85f);
        }
    }

    private void hubRow(LinearLayout parent, String icon, String title, String sub, int target, boolean isLast) {
        ThemeTokens t = ui.theme;
        LinearLayout row = ui.row();
        row.setMinimumHeight(dp(56));
        row.setPadding(dp(18), dp(15), dp(18), dp(15));
        ui.applyLiquidCard(row, 22, true);
        Ui.attachPressEffect(row, prefs.flag("motion_enabled"));
        row.setClickable(true);
        row.setFocusable(true);
        row.setOnClickListener(v -> open(target));

        Ui.Icon ic = new Ui.Icon(activity, icon, t.textPrimary);
        row.addView(ic, new LinearLayout.LayoutParams(dp(22), dp(22)));

        TextView tvT = ui.text(title, 15.5f, t.textPrimary);
        tvT.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        tvT.setPadding(dp(14), 0, dp(8), 0);
        row.addView(tvT, new LinearLayout.LayoutParams(0, -2, 1f));

        Ui.Icon chev = new Ui.Icon(activity, "chevron", t.textMuted);
        row.addView(chev, new LinearLayout.LayoutParams(dp(17), dp(17)));

        parent.addView(row, new LinearLayout.LayoutParams(-1, -2));
        if (!isLast) ui.gap(parent, 12);
    }

    private void subHeader(String titleText) {
        ThemeTokens t = ui.theme;
        LinearLayout bar = ui.row();
        Ui.Icon back = ui.glyph("back", t.textPrimary, () -> confirmLeaveIfDirty(() -> open(HUB)));
        back.setBackground(ui.colorfulGlassCard(18, 0));
        back.setContentDescription("Back to Settings");
        bar.addView(back, new LinearLayout.LayoutParams(dp(48), dp(48)));

        TextView title = ui.text(titleText, 22, t.textPrimary);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        title.setPadding(dp(12), 0, 0, 0);
        bar.addView(title, new LinearLayout.LayoutParams(0, -2, 1f));
        root.addView(bar);
        ui.gap(root, 12);
    }

    // ---- 1. APPEARANCE ----
    private void renderAppearance() {
        subHeader("Appearance");
        ThemeTokens t = ui.theme;

        // Live circular orb preview (do not modify OrbView itself)
        LinearLayout previewBox = ui.vertical();
        previewBox.setGravity(Gravity.CENTER);
        previewBox.setClipChildren(false);
        previewBox.setClipToPadding(false);
        previewOrb = new OrbView(activity);
        previewBox.addView(previewOrb, new LinearLayout.LayoutParams(dp(124), dp(124)));
        root.addView(previewBox, new LinearLayout.LayoutParams(-1, -2));
        ui.gap(root, 8);

        LinearLayout themesCard = card("Liquid Glass Themes (5)", t.name, 1);
        themesCard.addView(buildThemePreviewTile(t, true, () -> open(THEMES)));
        ui.gap(themesCard, 8);
        rowAction(themesCard, "Choose Theme (Pearl · Blossom · Mint · Crimson · Obsidian) ›", () -> open(THEMES));
        if (!ThemeTokens.DEFAULT_THEME.equals(t.name)) {
            rowAction(themesCard, "Reset to Default (" + ThemeTokens.DEFAULT_THEME + ")", () -> {
                prefs.setCommit("ui_theme", ThemeTokens.DEFAULT_THEME);
                host.onThemeChanged();
            });
        }

        LinearLayout orbCard = card("Orb Style & Size", null, 0);
        String activeOrb = OrbView.resolveStyle(prefs.orbStyle());
        LinearLayout styleGroup = detailColumnBox();
        for (int r = 0; r < 2; r++) {
            LinearLayout orbRow = ui.row();
            for (int c = 0; c < 3; c++) {
                int idx = r * 3 + c;
                final String orbId = OrbView.STYLES[idx];
                boolean sel = orbId.equals(activeOrb);
                TextView chip = ui.text(OrbView.STYLE_LABELS[idx], 12.5f, sel ? t.chipSelectedText : t.textPrimary);
                chip.setGravity(Gravity.CENTER);
                chip.setMinimumHeight(dp(42));
                chip.setMaxLines(1);
                chip.setEllipsize(android.text.TextUtils.TruncateAt.END);
                chip.setPadding(dp(6), dp(10), dp(6), dp(10));
                chip.setBackground(ui.waterDropDrawable(ui.shape(sel ? t.chipSelectedFill : t.chipFill, 14, sel ? 0 : t.glassBorderBottom), 14));
                Ui.attachPressEffect(chip, prefs.flag("motion_enabled"));
                chip.setOnClickListener(v -> {
                    prefs.setCommit("orb_style", orbId);
                    host.onOrbChanged();
                    render();
                });
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1f);
                if (c > 0) lp.leftMargin = dp(8);
                orbRow.addView(chip, lp);
            }
            styleGroup.addView(orbRow);
            if (r == 0) ui.gap(styleGroup, 8);
        }
        orbCard.addView(styleGroup);
        ui.gap(orbCard, 8);

        LinearLayout sizeRow = detailRowBox();
        sizeRow.addView(ui.text("Size", 14, t.textPrimary));
        SeekBar sizeBar = slider(0, 70, Math.round((orbScale() - 0.65f) * 100f));
        sizeBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar sb, int p, boolean user) {
                if (!user) return;
                prefs.set("orb_size", String.format(Locale.US, "%.2f", 0.65f + p / 100f));
                host.onOrbChanged();
                refreshLive();
            }
            @Override public void onStartTrackingTouch(SeekBar sb) {}
            @Override public void onStopTrackingTouch(SeekBar sb) {}
        });
        LinearLayout.LayoutParams sLp = new LinearLayout.LayoutParams(0, -2, 1f);
        sLp.leftMargin = dp(12);
        sizeRow.addView(sizeBar, sLp);
        orbCard.addView(sizeRow);

        LinearLayout fxCard = card("Effects", null, 2);
        toggleRow(fxCard, "Sound", "UI & assistant speech output", "sound_enabled", true, on -> { if (!on) VoiceStudio.stop(); });
        toggleRow(fxCard, "Motion", "Continuous orb & glow animation", "motion_enabled", true, on -> { host.onOrbChanged(); refreshLive(); });
    }

    // ---- 2. VOICE & SPEECH ----
    private void renderVoice() {
        subHeader("Voice & Speech");
        ThemeTokens t = ui.theme;

        LinearLayout cloudCard = card("Cloud Voice & Language", null, 1);
        LinearLayout voicesBox = detailColumnBox();
        String curVoice = prefs.get("voice", "Aoede");
        LinearLayout r1 = ui.row(), r2 = ui.row();
        for (int i = 0; i < VoiceStudio.GEMINI_VOICES.length; i++) {
            final VoiceStudio.GeminiVoice gv = VoiceStudio.GEMINI_VOICES[i];
            boolean sel = gv.name.equalsIgnoreCase(curVoice);
            TextView chip = ui.text(gv.female ? gv.name + " ♀" : gv.name, 12.5f, sel ? t.chipSelectedText : t.textPrimary);
            chip.setGravity(Gravity.CENTER);
            chip.setMinimumHeight(dp(42));
            chip.setPadding(dp(6), dp(9), dp(6), dp(9));
            chip.setBackground(ui.shape(sel ? t.chipSelectedFill : t.chipFill, 14, sel ? 0 : t.glassBorderBottom));
            chip.setOnClickListener(v -> {
                prefs.set("voice", gv.name);
                host.onToast(gv.name + " (" + gv.role + ")");
                render();
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1f);
            if (i % 4 > 0) lp.leftMargin = dp(6);
            (i < 4 ? r1 : r2).addView(chip, lp);
        }
        voicesBox.addView(r1);
        ui.gap(voicesBox, 6);
        voicesBox.addView(r2);
        cloudCard.addView(voicesBox);
        ui.gap(cloudCard, 8);

        LinearLayout langBox = detailRowBox();
        String[][] langs = {{"English", "en"}, {"বাংলা", "bn"}, {"Hindi", "hi"}, {"Hinglish", "hi-Latn"}};
        String curLang = prefs.get("language", "en");
        for (int i = 0; i < langs.length; i++) {
            final String code = langs[i][1];
            boolean sel = curLang.equalsIgnoreCase(code);
            TextView chip = ui.text(langs[i][0], 12.5f, sel ? t.chipSelectedText : t.textPrimary);
            chip.setGravity(Gravity.CENTER);
            chip.setMinimumHeight(dp(40));
            chip.setPadding(dp(6), dp(8), dp(6), dp(8));
            chip.setBackground(ui.shape(sel ? t.chipSelectedFill : t.chipFill, 12, sel ? 0 : t.glassBorderBottom));
            chip.setOnClickListener(v -> {
                prefs.set("language", code);
                render();
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1f);
            if (i > 0) lp.leftMargin = dp(6);
            langBox.addView(chip, lp);
        }
        cloudCard.addView(langBox);
        ui.gap(cloudCard, 10);

        LinearLayout btnRow = detailRowBox();
        TextView prev = ui.pill("Preview Voice", () -> {
            host.onToast("Playing cloud voice preview…");
            VoiceStudio.preview(activity, null);
        });
        TextView stop = ui.pill("Stop Voice", VoiceStudio::stop);
        LinearLayout.LayoutParams b1 = new LinearLayout.LayoutParams(0, -2, 1f); b1.rightMargin = dp(6);
        LinearLayout.LayoutParams b2 = new LinearLayout.LayoutParams(0, -2, 1f); b2.leftMargin = dp(6);
        btnRow.addView(prev, b1);
        btnRow.addView(stop, b2);
        cloudCard.addView(btnRow);
    }

    // ---- DEDICATED PERSONALITY & MOOD TAB ----
    private void renderPersonality() {
        subHeader("Personality & Mood");
        addPersonalityCard();
    }

    // ---- 3. AI & API ----
    private void renderApi() {
        subHeader("AI & API");
        ThemeTokens t = ui.theme;

        LinearLayout apiCard = card("Gemini Configuration", null, 0);
        final String[] savedKeyRef = {prefs.secret("gemini")};
        final String[] savedLiveRef = {prefs.get("model", "gemini-live-1")};
        final String[] savedTextRef = {prefs.get("project_model", "gemini-2.5-flash")};

        EditText keyEt = field(apiCard, "GEMINI API KEY", savedKeyRef[0], "Paste Google AI Studio key", true);
        rowAction(apiCard, "Get Gemini API Key ↗", () -> openUrl("https://aistudio.google.com/apikey"));

        EditText liveModelEt = field(apiCard, "LIVE AUDIO MODEL", savedLiveRef[0], "gemini-live-1", false);
        EditText textModelEt = field(apiCard, "TEXT / CHAT MODEL", savedTextRef[0], "gemini-2.5-flash", false);
        toggleRow(apiCard, "Live online search", "Uses Gemini Google Search; quota applies.", "online_search", true, null);

        apiResultTv = statusLine(prefs.get("last_api_error", "Edit fields above and tap Save AI & API."), t.accentBlue);
        apiCard.addView(apiResultTv);
        ui.gap(apiCard, 8);

        final boolean[] savingApi = {false};
        final Ui.SaveButton[] saveApiBtn = new Ui.SaveButton[1];
        Runnable syncApi = () -> {
            if (savingApi[0] || saveApiBtn[0] == null) return;
            String k = keyEt.getText().toString().trim();
            String lm = liveModelEt.getText().toString().trim().replaceFirst("^models/", "");
            String tm = textModelEt.getText().toString().trim().replaceFirst("^models/", "");
            boolean validModels = lm.matches("[a-zA-Z0-9._-]{3,100}") && tm.matches("[a-zA-Z0-9._-]{3,100}");
            boolean changed = !k.equals(savedKeyRef[0]) || !lm.equals(savedLiveRef[0]) || !tm.equals(savedTextRef[0]);
            if (!validModels) {
                apiResultTv.setText("Model names must be 3–100 valid characters (letters, digits, '.', '_', '-').");
                apiResultTv.setTextColor(t.error);
                saveApiBtn[0].setVisualState(Ui.SaveButton.VisualState.DISABLED, null);
            } else if (!changed) {
                saveApiBtn[0].setVisualState(Ui.SaveButton.VisualState.DISABLED, null);
            } else {
                apiResultTv.setText("Unsaved API/model changes — tap Save AI & API.");
                apiResultTv.setTextColor(t.accentBlue);
                saveApiBtn[0].setVisualState(Ui.SaveButton.VisualState.READY, null);
            }
        };

        saveApiBtn[0] = new Ui.SaveButton(ui, "Save AI & API", () -> {
            if (savingApi[0]) return;
            String k = keyEt.getText().toString().trim();
            String lm = liveModelEt.getText().toString().trim().replaceFirst("^models/", "");
            String tm = textModelEt.getText().toString().trim().replaceFirst("^models/", "");
            if (!lm.matches("[a-zA-Z0-9._-]{3,100}") || !tm.matches("[a-zA-Z0-9._-]{3,100}")) {
                apiResultTv.setText("Invalid Live or Text model name.");
                apiResultTv.setTextColor(t.error);
                saveApiBtn[0].setVisualState(Ui.SaveButton.VisualState.ERROR, "Fix Model Name");
                return;
            }
            savingApi[0] = true;
            saveApiBtn[0].setVisualState(Ui.SaveButton.VisualState.SAVING, "Saving…");
            try {
                if (!k.equals(savedKeyRef[0])) {
                    if (k.isEmpty()) prefs.p.edit().remove("gemini").commit();
                    else prefs.secret("gemini", k);
                }
                boolean ok1 = prefs.setCommit("model", lm);
                boolean ok2 = prefs.setCommit("project_model", tm);
                savingApi[0] = false;
                if (ok1 && ok2) {
                    savedKeyRef[0] = k;
                    savedLiveRef[0] = lm;
                    savedTextRef[0] = tm;
                    apiResultTv.setText("✓ AI & API settings persisted.");
                    apiResultTv.setTextColor(t.accentGreen);
                    saveApiBtn[0].setVisualState(Ui.SaveButton.VisualState.SAVED, "Saved");
                    handler.postDelayed(syncApi, 1600);
                } else {
                    apiResultTv.setText("Failed writing settings. Tap Retry.");
                    apiResultTv.setTextColor(t.error);
                    saveApiBtn[0].setVisualState(Ui.SaveButton.VisualState.ERROR, "Retry Save AI & API");
                }
            } catch (Exception e) {
                savingApi[0] = false;
                apiResultTv.setText("Keystore encryption failed: " + e.getClass().getSimpleName());
                apiResultTv.setTextColor(t.error);
                saveApiBtn[0].setVisualState(Ui.SaveButton.VisualState.ERROR, "Retry Save AI & API");
            }
        });
        watchText(keyEt, syncApi);
        watchText(liveModelEt, syncApi);
        watchText(textModelEt, syncApi);
        dirtyProbes.add(() -> !keyEt.getText().toString().trim().equals(savedKeyRef[0])
                || !liveModelEt.getText().toString().trim().replaceFirst("^models/", "").equals(savedLiveRef[0])
                || !textModelEt.getText().toString().trim().replaceFirst("^models/", "").equals(savedTextRef[0]));

        apiCard.addView(saveApiBtn[0], new LinearLayout.LayoutParams(-1, -2));
        ui.gap(apiCard, 8);
        rowAction(apiCard, "Test Connection & Native Audio", () -> testApi(keyEt, liveModelEt));
        rowAction(apiCard, "Reset Stored API Key", () -> showThemedConfirm(
                "Reset stored API key?",
                "This removes your encrypted Gemini API key from Android Keystore.",
                "Reset Key", "Cancel", () -> {
                    try { prefs.secret("gemini", ""); } catch (Exception ignored) {}
                    savedKeyRef[0] = "";
                    keyEt.setText("");
                    apiResultTv.setText("API key removed from Android Keystore.");
                    host.onToast("API key cleared from Keystore.");
                }));
    }

    private void testApi(EditText keyEt, EditText modelEt) {
        String k = keyEt.getText().toString().trim();
        String m = modelEt.getText().toString().trim();
        String v = prefs.get("voice", "Aoede");
        if (k.isEmpty() || !m.matches("(?:models/)?[a-zA-Z0-9._-]{3,100}")) {
            apiResultTv.setText("Enter a valid Gemini API key and Live model.");
            return;
        }
        if (apiProbe != null) apiProbe.close();
        apiResultTv.setText("Connecting to Gemini Live · waiting for native audio…");
        final LiveClient[] probe = new LiveClient[1];
        probe[0] = new LiveClient(new LiveClient.Listener() {
            boolean active() { return apiProbe == probe[0] && !activity.isFinishing(); }
            @Override public void onReady() { if (active()) { apiResultTv.setText("Connected · testing audio…"); probe[0].text("Say briefly: Aqeel AI ready."); } }
            @Override public void onState(String st) {
                if (!active()) return;
                if ("Audio verified".equals(st)) {
                    String res = "✓ Verified native audio · " + probe[0].effectiveModel();
                    apiResultTv.setText(res);
                    prefs.set("last_api_error", "");
                    modelEt.setText(probe[0].effectiveModel().replaceFirst("^models/", ""));
                    probe[0].close();
                    apiProbe = null;
                } else apiResultTv.setText(st);
            }
            @Override public void onError(String err) { if (active()) { apiResultTv.setText(err); prefs.set("last_api_error", err); apiProbe = null; } }
            @Override public void onInput(String t, boolean f) {}
            @Override public void onOutput(String t) {}
            @Override public void onTurn() {}
            @Override public void onInterrupted() {}
            @Override public void onTool(org.json.JSONObject c) {}
            @Override public void onCancel(org.json.JSONArray a) {}
        });
        apiProbe = probe[0];
        apiProbe.testOnly();
        apiProbe.connect(k, m, v, prefs.get("language", "en"), "Speak naturally.", false, false, null);
        handler.postDelayed(() -> {
            if (apiProbe == probe[0]) {
                apiProbe.close();
                apiProbe = null;
                apiResultTv.setText("Timeout before native audio arrived. Check quota & model access.");
            }
        }, 65000);
    }

    // ---- 4. WAKE WORD & ASSISTANT IDENTITY (V7 + V8) ----
    private void renderWake() {
        subHeader("Wake Word & Identity");
        ThemeTokens t = ui.theme;
        WakeWords.Config cfg = WakeWords.buildConfig(activity);

        // Card 1: Assistant Name (separated from Profile name & Wake Phrase)
        LinearLayout idCard = card("Assistant Name", null, 1);
        final String[] savedAsstRef = {ProfileStore.assistantName(activity)};
        EditText asstEt = field(idCard, "ASSISTANT NAME", savedAsstRef[0], "Akil", false);
        TextView asstStatus = statusLine("Current assistant name: " + savedAsstRef[0], t.accentBlue);
        idCard.addView(asstStatus);
        ui.gap(idCard, 8);

        final boolean[] savingAsst = {false};
        final Ui.SaveButton[] saveAsstBtn = new Ui.SaveButton[1];
        Runnable syncAsst = () -> {
            if (savingAsst[0] || saveAsstBtn[0] == null) return;
            String cur = ProfileStore.sanitizeName(asstEt.getText().toString(), 30);
            if (cur.length() < 2) {
                asstStatus.setText("Enter at least 2 characters for Assistant Name.");
                asstStatus.setTextColor(t.error);
                saveAsstBtn[0].setVisualState(Ui.SaveButton.VisualState.DISABLED, null);
            } else if (cur.equals(savedAsstRef[0])) {
                saveAsstBtn[0].setVisualState(Ui.SaveButton.VisualState.DISABLED, null);
            } else {
                asstStatus.setText("Unsaved change — tap Save Assistant Name.");
                asstStatus.setTextColor(t.accentBlue);
                saveAsstBtn[0].setVisualState(Ui.SaveButton.VisualState.READY, null);
            }
        };
        saveAsstBtn[0] = new Ui.SaveButton(ui, "Save Assistant Name", () -> {
            if (savingAsst[0]) return;
            String cur = ProfileStore.sanitizeName(asstEt.getText().toString(), 30);
            if (cur.length() < 2) return;
            savingAsst[0] = true;
            saveAsstBtn[0].setVisualState(Ui.SaveButton.VisualState.SAVING, "Saving…");
            boolean ok = ProfileStore.saveAssistantName(activity, cur);
            savingAsst[0] = false;
            if (ok) {
                savedAsstRef[0] = cur;
                asstEt.setText(cur);
                asstEt.setSelection(cur.length());
                asstStatus.setText("✓ Saved Assistant Name: " + cur);
                asstStatus.setTextColor(t.accentGreen);
                saveAsstBtn[0].setVisualState(Ui.SaveButton.VisualState.SAVED, "Saved");
                handler.postDelayed(syncAsst, 1600);
            } else {
                asstStatus.setText("Failed saving Assistant Name. Tap Retry.");
                asstStatus.setTextColor(t.error);
                saveAsstBtn[0].setVisualState(Ui.SaveButton.VisualState.ERROR, "Retry Save Assistant Name");
            }
        });
        watchText(asstEt, syncAsst);
        dirtyProbes.add(() -> !ProfileStore.sanitizeName(asstEt.getText().toString(), 30).equals(savedAsstRef[0]));
        idCard.addView(saveAsstBtn[0], new LinearLayout.LayoutParams(-1, -2));

        // Card 2: Custom Wake Word + Reconfigure + Test + Restore Defaults
        LinearLayout customCard = card("Wake Phrase & Recognizer", null, 0);

        LinearLayout activeBox = detailColumnBox();
        activeBox.addView(ui.text("ACTIVE WAKE TRIGGERS", 10.5f, t.textMuted));
        ui.gap(activeBox, 3);
        TextView activePhraseTv = ui.text(cfg.displaySummary(), 14.5f, t.accentGreen);
        activePhraseTv.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        activeBox.addView(activePhraseTv);
        customCard.addView(activeBox);
        ui.gap(customCard, 8);

        toggleRow(customCard, "Enable Wake Word Listening", "Opt-in foreground wake detection (visible mic indicator)", "auto_wake", true, on -> {
            if (!on && AqeelService.instance != null) AqeelService.instance.stopWake();
            else if (on && AqeelService.instance != null) AqeelService.instance.reconfigureWake();
        });

        final String[] savedPhraseRef = {cfg.customPhrase};
        EditText phraseEt = field(customCard, "CUSTOM WAKE PHRASE", savedPhraseRef[0], "Hey Akil", false);
        TextView wakeValidTv = statusLine(cfg.unsupportedWords.isEmpty()
                ? "Supported English phrase active. Old phrase is disabled unless enabled below."
                : "⚠ Active phrase contains words missing from English Vosk dictionary: " + cfg.unsupportedWords,
                cfg.unsupportedWords.isEmpty() ? t.textSecondary : t.error);
        customCard.addView(wakeValidTv);
        ui.gap(customCard, 8);

        final boolean[] savingWake = {false};
        final Ui.SaveButton[] saveWakeBtn = new Ui.SaveButton[1];
        Runnable syncWake = () -> {
            if (savingWake[0] || saveWakeBtn[0] == null) return;
            String raw = phraseEt.getText().toString();
            WakeWords.Validation val = WakeWords.validateInput(activity, raw);
            boolean unchanged = val.normalized.equals(savedPhraseRef[0]);
            if (!val.valid) {
                wakeValidTv.setText("⚠ " + val.error);
                wakeValidTv.setTextColor(t.error);
                saveWakeBtn[0].setVisualState(Ui.SaveButton.VisualState.DISABLED, null);
            } else if (unchanged) {
                wakeValidTv.setText("Active phrase saved: “" + savedPhraseRef[0] + "”");
                wakeValidTv.setTextColor(t.textSecondary);
                saveWakeBtn[0].setVisualState(Ui.SaveButton.VisualState.DISABLED, null);
            } else {
                wakeValidTv.setText("Valid phrase · tap Save Wake Word to switch recognizer immediately.");
                wakeValidTv.setTextColor(t.accentBlue);
                saveWakeBtn[0].setVisualState(Ui.SaveButton.VisualState.READY, null);
            }
        };

        saveWakeBtn[0] = new Ui.SaveButton(ui, "Save Wake Word", () -> {
            if (savingWake[0]) return;
            WakeWords.Validation val = WakeWords.validateInput(activity, phraseEt.getText().toString());
            if (!val.valid) {
                wakeValidTv.setText("⚠ " + val.error);
                wakeValidTv.setTextColor(t.error);
                saveWakeBtn[0].setVisualState(Ui.SaveButton.VisualState.DISABLED, null);
                return;
            }
            savingWake[0] = true;
            saveWakeBtn[0].setVisualState(Ui.SaveButton.VisualState.SAVING, "Applying…");
            boolean ok = WakeWords.saveCustomPhrase(prefs, val.normalized);
            savingWake[0] = false;
            if (ok) {
                savedPhraseRef[0] = val.normalized;
                phraseEt.setText(val.normalized);
                phraseEt.setSelection(val.normalized.length());
                WakeWords.Config nextCfg = WakeWords.buildConfig(activity);
                activePhraseTv.setText(nextCfg.displaySummary());
                if (AqeelService.instance != null) AqeelService.instance.reconfigureWake();
                wakeValidTv.setText("✓ Saved & applied: “" + val.normalized + "”. Old phrase disabled.");
                wakeValidTv.setTextColor(t.accentGreen);
                saveWakeBtn[0].setVisualState(Ui.SaveButton.VisualState.SAVED, "Saved");
                handler.postDelayed(syncWake, 1800);
            } else {
                wakeValidTv.setText("Could not save wake phrase. Tap Retry.");
                wakeValidTv.setTextColor(t.error);
                saveWakeBtn[0].setVisualState(Ui.SaveButton.VisualState.ERROR, "Retry Save Wake Word");
            }
        });
        watchText(phraseEt, syncWake);
        dirtyProbes.add(() -> !WakeWords.sanitizePhrase(phraseEt.getText().toString()).equals(savedPhraseRef[0]));
        customCard.addView(saveWakeBtn[0], new LinearLayout.LayoutParams(-1, -2));
        ui.gap(customCard, 10);

        toggleRow(customCard, "Optional alternate: “Hey Baby”", "Off by default; applies immediately as extra wake trigger", WakeWords.KEY_PRESET_BABY, false, on -> {
            if (AqeelService.instance != null) AqeelService.instance.reconfigureWake();
            render();
        });

        LinearLayout sensBox = detailColumnBox();
        sensBox.addView(ui.text("WAKE SENSITIVITY (APPLIES IMMEDIATELY)", 10.5f, t.textMuted));
        ui.gap(sensBox, 6);
        String curSens = WakeWords.sensitivity(prefs);
        LinearLayout sRow = ui.row();
        String[] sensOpts = {"low", "medium", "high"};
        String[] sensLbls = {"Low (Strict)", "Medium", "High (Fast)"};
        for (int i = 0; i < sensOpts.length; i++) {
            final String sVal = sensOpts[i];
            boolean sel = sVal.equals(curSens);
            TextView chip = ui.text(sensLbls[i], 12.5f, sel ? t.chipSelectedText : t.textPrimary);
            chip.setGravity(Gravity.CENTER);
            chip.setMinimumHeight(dp(40));
            chip.setPadding(dp(8), dp(9), dp(8), dp(9));
            chip.setBackground(ui.shape(sel ? t.chipSelectedFill : t.chipFill, 14, sel ? 0 : t.glassBorderBottom));
            chip.setOnClickListener(v -> {
                prefs.setCommit(WakeWords.KEY_SENSITIVITY, sVal);
                if (AqeelService.instance != null) AqeelService.instance.reconfigureWake();
                render();
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1f);
            if (i > 0) lp.leftMargin = dp(6);
            sRow.addView(chip, lp);
        }
        sensBox.addView(sRow);
        customCard.addView(sensBox);
        ui.gap(customCard, 8);

        LinearLayout testBox = detailColumnBox();
        wakeTestTv = ui.text("Test mic idle · tap below to verify active wake recognition.", 12, t.textSecondary);
        testBox.addView(wakeTestTv);
        ui.gap(testBox, 8);
        LinearLayout testRow = ui.row();
        TextView startTest = ui.pill("Test / Preview Wake Word", () -> startWakeTest(WakeWords.buildConfig(activity)));
        TextView stopTest = ui.pill("Stop Test", () -> {
            stopWakeTest();
            if (wakeTestTv != null) wakeTestTv.setText("Wake mic test stopped.");
        });
        LinearLayout.LayoutParams tr1 = new LinearLayout.LayoutParams(0, -2, 1f); tr1.rightMargin = dp(6);
        LinearLayout.LayoutParams tr2 = new LinearLayout.LayoutParams(0, -2, 1f); tr2.leftMargin = dp(6);
        testRow.addView(startTest, tr1);
        testRow.addView(stopTest, tr2);
        testBox.addView(testRow);
        ui.gap(testBox, 8);
        testBox.addView(ui.pill("Preview Spoken Greeting", () -> VoiceStudio.preview(activity, null)));
        customCard.addView(testBox);
        ui.gap(customCard, 8);

        rowAction(customCard, "Restore Defaults (Akil · Hey Akil)", () -> showThemedConfirm(
                "Restore wake defaults?",
                "Resets Assistant Name to “Akil”, Wake Phrase to “Hey Akil”, turns off “Hey Baby”, and sets sensitivity to Medium.",
                "Restore Defaults", "Cancel", () -> {
                    WakeWords.restoreDefaults(activity);
                    if (AqeelService.instance != null) AqeelService.instance.reconfigureWake();
                    render();
                    host.onToast("Restored default assistant & wake settings.");
                }));

        // Card 3: Proactive & Greeting Options
        LinearLayout wakeCard = card("Proactive & Greeting Options", null, 2);
        toggleRow(wakeCard, "Speak when AQEEL opens", null, "auto_start", true, null);
        toggleRow(wakeCard, "Greet when unlocked", null, "greet_unlock", true, null);
        toggleRow(wakeCard, "Speak first when armed", null, "greet_on_arm", true, null);
        toggleRow(wakeCard, "Proactive check-ins", null, "checkin", true, null);
        toggleRow(wakeCard, "Re-arm after phone restart", null, "boot_wake", false, null);

        final String[] savedMinRef = {prefs.get("checkin_minutes", "5")};
        EditText minEt = field(wakeCard, "CHECK-IN INTERVAL (MINUTES)", savedMinRef[0], "5–60", false);
        minEt.setInputType(InputType.TYPE_CLASS_NUMBER);
        TextView minStatus = statusLine("Valid range: 5 to 60 minutes.", t.textSecondary);
        wakeCard.addView(minStatus);
        ui.gap(wakeCard, 6);

        final Ui.SaveButton[] saveMinBtn = new Ui.SaveButton[1];
        Runnable syncMin = () -> {
            if (saveMinBtn[0] == null) return;
            String raw = minEt.getText().toString().trim();
            int val = -1;
            try { val = Integer.parseInt(raw); } catch (Exception ignored) {}
            if (val < 5 || val > 60) {
                minStatus.setText("Enter a whole number between 5 and 60.");
                minStatus.setTextColor(t.error);
                saveMinBtn[0].setVisualState(Ui.SaveButton.VisualState.DISABLED, null);
            } else if (String.valueOf(val).equals(savedMinRef[0])) {
                minStatus.setText("Current check-in interval: " + savedMinRef[0] + " min.");
                minStatus.setTextColor(t.textSecondary);
                saveMinBtn[0].setVisualState(Ui.SaveButton.VisualState.DISABLED, null);
            } else {
                minStatus.setText("Unsaved change — tap Save Interval.");
                minStatus.setTextColor(t.accentBlue);
                saveMinBtn[0].setVisualState(Ui.SaveButton.VisualState.READY, null);
            }
        };
        saveMinBtn[0] = new Ui.SaveButton(ui, "Save Interval", () -> {
            try {
                int mins = Integer.parseInt(minEt.getText().toString().trim());
                if (mins < 5 || mins > 60) throw new IllegalArgumentException();
                boolean ok = prefs.setCommit("checkin_minutes", String.valueOf(mins));
                if (ok) {
                    savedMinRef[0] = String.valueOf(mins);
                    minEt.setText(savedMinRef[0]);
                    minStatus.setText("✓ Saved interval: " + mins + " min.");
                    minStatus.setTextColor(t.accentGreen);
                    saveMinBtn[0].setVisualState(Ui.SaveButton.VisualState.SAVED, "Saved");
                    handler.postDelayed(syncMin, 1600);
                } else {
                    saveMinBtn[0].setVisualState(Ui.SaveButton.VisualState.ERROR, "Retry Save Interval");
                }
            } catch (Exception e) {
                minStatus.setText("Enter 5–60 minutes.");
                minStatus.setTextColor(t.error);
            }
        });
        watchText(minEt, syncMin);
        dirtyProbes.add(() -> !minEt.getText().toString().trim().equals(savedMinRef[0]));
        wakeCard.addView(saveMinBtn[0], new LinearLayout.LayoutParams(-1, -2));

        // Card 4: Offline Wake Model
        LinearLayout modelCard = card("Offline Wake Model (Vosk)", "English small model", 0);
        LinearLayout mBox = detailColumnBox();
        wakeStatusTv = ui.text(WakeModel.status(activity), 12.5f, t.accentBlue);
        mBox.addView(wakeStatusTv);
        ui.gap(mBox, 8);
        wakeBar = new ProgressBar(activity, null, android.R.attr.progressBarStyleHorizontal);
        wakeBar.setMax(100);
        wakeBar.setProgressTintList(ColorStateList.valueOf(t.accentRed));
        mBox.addView(wakeBar, new LinearLayout.LayoutParams(-1, dp(7)));
        ui.gap(mBox, 8);
        wakeBtnTv = ui.pill("Install / verify offline wake model", () -> {
            if (WakeModel.ready(activity)) host.onToast("Offline wake model verified.");
            else if (WakeModel.installing()) host.onToast(WakeModel.status(activity));
            else WakeModel.begin(activity);
            refreshLive();
        });
        mBox.addView(wakeBtnTv);
        ui.gap(mBox, 8);
        mBox.addView(ui.pill("Android Battery Optimization", () -> {
            try { activity.startActivity(new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)); }
            catch (Exception e) { activity.startActivity(new Intent(Settings.ACTION_SETTINGS)); }
        }));
        modelCard.addView(mBox);
    }

    private void startWakeTest(WakeWords.Config cfg) {
        if (activity.checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            host.onRequestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, MainActivity.MIC);
            return;
        }
        if (!WakeModel.ready(activity)) {
            host.onToast("Install the offline wake model below first.");
            return;
        }
        stopWakeTest();
        if (wakeTestTv != null) wakeTestTv.setText("● Mic active · say “" + cfg.displaySummary() + "”…");
        wakeTestEngine = WakeEngine.startTest(activity, new WakeEngine.TestListener() {
            @Override public void onHeard(String phrase, boolean matched) {
                if (wakeTestTv == null) return;
                wakeTestTv.setText(matched ? "✓ Matched active wake phrase: “" + phrase + "”" : "Heard (no match for current wake): “" + phrase + "”");
            }
            @Override public void onError(String message) {
                if (wakeTestTv != null) wakeTestTv.setText(message);
                stopWakeTest();
            }
        });
    }

    // ---- 5. PHONE CONTROL ----
    private void renderPhone() {
        subHeader("Phone Control");
        ThemeTokens t = ui.theme;

        LinearLayout roleCard = card("System Roles & Accessibility", null, 0);
        LinearLayout statusGroup = detailColumnBox();
        assistTv = ui.text("", 12.5f, t.accentBlue);
        statusGroup.addView(assistTv);
        ui.gap(statusGroup, 6);
        controlTv = ui.text("", 12.5f, t.accentBlue);
        statusGroup.addView(controlTv);
        roleCard.addView(statusGroup);
        ui.gap(roleCard, 8);
        rowAction(roleCard, "Choose AQEEL as Default Assistant", this::chooseDefaultAssistant);
        rowAction(roleCard, "Enable Android Accessibility", () -> AutomationState.open(activity));

        LinearLayout permCard = card("App & Screen Commands", null, 1);
        toggleRow(permCard, "Direct app commands", null, "phone_actions", true, null);
        toggleRow(permCard, "Direct screen commands", null, "direct_touch", true, null);
        toggleRow(permCard, "Direct phone calls", null, "direct_call", false, null);
        toggleRow(permCard, "Explicit chat voice send", null, "voice_send", false, null);
        rowAction(permCard, "Installed Apps & Voice Aliases", this::showInstalledAppsDialog);
        rowAction(permCard, "App Access Center", () -> activity.startActivity(new Intent(activity, AppAccessActivity.class)));
        rowAction(permCard, "AQEEL Voice Keyboard Settings", () -> {
            try { activity.startActivity(new Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)); }
            catch (Exception ignored) {}
        });
        rowAction(permCard, "Grant Mic & Notification Permissions", () -> {
            ArrayList<String> l = new ArrayList<>();
            l.add(Manifest.permission.RECORD_AUDIO);
            if (Build.VERSION.SDK_INT >= 33) l.add(Manifest.permission.POST_NOTIFICATIONS);
            host.onRequestPermissions(l.toArray(new String[0]), MainActivity.PERMISSIONS);
        });
        rowAction(permCard, "Grant Contacts, Calls & SMS", () -> host.onRequestPermissions(new String[]{
                Manifest.permission.READ_CONTACTS, Manifest.permission.CALL_PHONE,
                Manifest.permission.READ_PHONE_STATE, Manifest.permission.ANSWER_PHONE_CALLS,
                Manifest.permission.SEND_SMS
        }, MainActivity.CONTACT_CALL));

        LinearLayout callCard = card("Call Assistant & Busy Mode", null, 2);
        LinearLayout busyInfo = detailColumnBox();
        busyTv = ui.text(BusyMode.summary(activity), 12.5f, t.accentBlue);
        busyInfo.addView(busyTv);
        callCard.addView(busyInfo);
        ui.gap(callCard, 8);
        rowAction(callCard, "Choose AQEEL as Call Screening App", this::chooseCallRole);

        final String[] savedReplyRef = {prefs.get("busy_reply", BusyMode.DEFAULT_REPLY)};
        final String[] savedAllowRef = {prefs.get("busy_allow", "")};
        EditText replyEt = field(callCard, "BUSY SMS DRAFT", savedReplyRef[0], "Reply draft", false);
        EditText allowEt = field(callCard, "ALLOWLIST NUMBERS", savedAllowRef[0], "Comma-separated numbers", false);
        TextView busySaveStatus = statusLine("Edit draft or allowlist, then tap Save Busy Settings.", t.textSecondary);
        callCard.addView(busySaveStatus);
        ui.gap(callCard, 6);

        final Ui.SaveButton[] saveBusyBtn = new Ui.SaveButton[1];
        Runnable syncBusy = () -> {
            if (saveBusyBtn[0] == null) return;
            String r = replyEt.getText().toString().trim();
            String a = allowEt.getText().toString().trim();
            boolean changed = !r.equals(savedReplyRef[0]) || !a.equals(savedAllowRef[0]);
            if (r.isEmpty()) {
                busySaveStatus.setText("Busy reply draft cannot be empty.");
                busySaveStatus.setTextColor(t.error);
                saveBusyBtn[0].setVisualState(Ui.SaveButton.VisualState.DISABLED, null);
            } else if (!changed) {
                saveBusyBtn[0].setVisualState(Ui.SaveButton.VisualState.DISABLED, null);
            } else {
                busySaveStatus.setText("Unsaved changes — tap Save Busy Settings.");
                busySaveStatus.setTextColor(t.accentBlue);
                saveBusyBtn[0].setVisualState(Ui.SaveButton.VisualState.READY, null);
            }
        };
        saveBusyBtn[0] = new Ui.SaveButton(ui, "Save Busy Settings", () -> {
            String r = replyEt.getText().toString().trim();
            if (r.isEmpty()) return;
            r = r.substring(0, Math.min(500, r.length()));
            String a = allowEt.getText().toString().trim();
            if (prefs.setCommit("busy_reply", r) && prefs.setCommit("busy_allow", a)) {
                savedReplyRef[0] = r;
                savedAllowRef[0] = a;
                busySaveStatus.setText("✓ Busy reply & allowlist saved.");
                busySaveStatus.setTextColor(t.accentGreen);
                saveBusyBtn[0].setVisualState(Ui.SaveButton.VisualState.SAVED, "Saved");
                handler.postDelayed(syncBusy, 1600);
            } else {
                saveBusyBtn[0].setVisualState(Ui.SaveButton.VisualState.ERROR, "Retry Save Busy Settings");
            }
        });
        watchText(replyEt, syncBusy);
        watchText(allowEt, syncBusy);
        dirtyProbes.add(() -> !replyEt.getText().toString().trim().equals(savedReplyRef[0])
                || !allowEt.getText().toString().trim().equals(savedAllowRef[0]));
        callCard.addView(saveBusyBtn[0], new LinearLayout.LayoutParams(-1, -2));
        ui.gap(callCard, 8);

        LinearLayout row = detailRowBox();
        TextView b30 = ui.pill("Busy 30m", () -> { saveBusy(replyEt, allowEt); savedReplyRef[0] = prefs.get("busy_reply", ""); savedAllowRef[0] = prefs.get("busy_allow", ""); host.onToast(BusyMode.enable(activity, 30)); refreshLive(); });
        TextView b60 = ui.pill("Busy 60m", () -> { saveBusy(replyEt, allowEt); savedReplyRef[0] = prefs.get("busy_reply", ""); savedAllowRef[0] = prefs.get("busy_allow", ""); host.onToast(BusyMode.enable(activity, 60)); refreshLive(); });
        TextView bOff = ui.pill("Off", () -> { host.onToast(BusyMode.disable(activity)); refreshLive(); });
        LinearLayout.LayoutParams p1 = new LinearLayout.LayoutParams(0, -2, 1f); p1.rightMargin = dp(5);
        LinearLayout.LayoutParams p2 = new LinearLayout.LayoutParams(0, -2, 1f); p2.rightMargin = dp(5);
        LinearLayout.LayoutParams p3 = new LinearLayout.LayoutParams(0, -2, 1f);
        row.addView(b30, p1); row.addView(b60, p2); row.addView(bOff, p3);
        callCard.addView(row);
    }

    private void saveBusy(EditText replyEt, EditText allowEt) {
        String r = replyEt.getText().toString().trim();
        prefs.setCommit("busy_reply", r.isEmpty() ? BusyMode.DEFAULT_REPLY : r.substring(0, Math.min(500, r.length())));
        prefs.setCommit("busy_allow", allowEt.getText().toString().trim());
    }

    // ---- 6. AUTOMATION ----
    private void renderAutomation() {
        subHeader("Automation");
        ThemeTokens t = ui.theme;

        LinearLayout trigCard = card("Built-in Triggers", null, 0);
        toggleRow(trigCard, "Clap to wake", null, TriggerEngine.KEY_CLAP, false, on -> {
            host.onToggleBuiltInTrigger(TriggerEngine.KEY_CLAP, on);
            render();
        });
        toggleRow(trigCard, "Night silence", null, TriggerEngine.KEY_NIGHT, false, on -> {
            host.onToggleBuiltInTrigger(TriggerEngine.KEY_NIGHT, on);
            render();
        });
        rowAction(trigCard, "Manage Custom Voice Triggers (" + CustomTriggerStore.list(activity).size() + ")", host::onOpenCustomTriggers);

        LinearLayout shakeCard = card("Shake for Torch (Offline)", null, 2);
        toggleRow(shakeCard, "Enable Shake for Torch", null, TriggerEngine.KEY_SHAKE, false, on -> {
            host.onToggleBuiltInTrigger(TriggerEngine.KEY_SHAKE, on);
            render();
            refreshLive();
        });
        LinearLayout shStatBox = detailColumnBox();
        shakeStatusTv = ui.text(ShakeTorchService.statusSummary(activity), 12.5f, t.accentBlue);
        shStatBox.addView(shakeStatusTv);
        shakeCard.addView(shStatBox);
        ui.gap(shakeCard, 8);

        LinearLayout sensBox = detailColumnBox();
        sensBox.addView(ui.text("SHAKE SENSITIVITY (APPLIES IMMEDIATELY)", 10.5f, t.textMuted));
        ui.gap(sensBox, 6);
        String curShake = prefs.get(ShakeTorchService.KEY_SENSITIVITY, "medium");
        LinearLayout shRow = ui.row();
        String[] shOpts = {"low", "medium", "high"};
        String[] shLbls = {"Low", "Medium", "High"};
        for (int i = 0; i < shOpts.length; i++) {
            final String v = shOpts[i];
            boolean sel = v.equals(curShake);
            TextView chip = ui.text(shLbls[i], 12.5f, sel ? t.chipSelectedText : t.textPrimary);
            chip.setGravity(Gravity.CENTER);
            chip.setMinimumHeight(dp(40));
            chip.setPadding(dp(8), dp(9), dp(8), dp(9));
            chip.setBackground(ui.shape(sel ? t.chipSelectedFill : t.chipFill, 14, sel ? 0 : t.glassBorderBottom));
            chip.setOnClickListener(view -> { prefs.setCommit(ShakeTorchService.KEY_SENSITIVITY, v); render(); });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1f);
            if (i > 0) lp.leftMargin = dp(6);
            shRow.addView(chip, lp);
        }
        sensBox.addView(shRow);
        shakeCard.addView(sensBox);
        ui.gap(shakeCard, 8);

        int curCool = 1800;
        try { curCool = Integer.parseInt(prefs.get(ShakeTorchService.KEY_COOLDOWN_MS, "1800")); } catch (Exception ignored) {}
        addSlider(shakeCard, "Cooldown", 1000, 5000, curCool,
                v -> String.format(Locale.US, "%.1fs", v / 1000f),
                v -> prefs.set(ShakeTorchService.KEY_COOLDOWN_MS, String.valueOf(v)));
        toggleRow(shakeCard, "Re-arm after reboot (opt-in)", "Shows notification on Android 11+ after restart", ShakeTorchService.KEY_BOOT, false, null);
        rowAction(shakeCard, "Test Shake Torch Toggle", () -> {
            try {
                activity.startService(new Intent(activity, ShakeTorchService.class).setAction(ShakeTorchService.ACTION_TEST_TOGGLE));
            } catch (Exception e) {
                host.onToast("Torch test failed: " + e.getClass().getSimpleName());
            }
            handler.postDelayed(this::refreshLive, 250);
        });

        LinearLayout bgCard = card("Notifications & Background Access", null, 1);
        rowAction(bgCard, "Background Access & Projects", () -> activity.startActivity(new Intent(activity, BackgroundCenter.class)));
        rowAction(bgCard, "Notification & Media Access", () -> activity.startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)));
    }

    // ---- 7. PRIVACY & MEMORY ----
    private void renderPrivacy() {
        subHeader("Privacy & Memory");
        ThemeTokens t = ui.theme;

        LinearLayout idPrefCard = card("Assistant Identity Response", null, 1);
        toggleRow(idPrefCard, "Enable Developer Identity Bio", null, IdentityResponder.KEY_ENABLED, true, null);
        toggleRow(idPrefCard, "Speak Personal Bio Details", null, IdentityResponder.KEY_SPEAK_BIO, true, null);

        LinearLayout modeBox = detailColumnBox();
        modeBox.addView(ui.text("RESPONSE LENGTH", 10.5f, t.textMuted));
        ui.gap(modeBox, 6);
        String curMode = prefs.get(IdentityResponder.KEY_MODE, "full");
        LinearLayout mRowId = ui.row();
        String[] modes = {"full", "short"};
        String[] modeLabels = {"Full Response", "Short Summary"};
        for (int i = 0; i < 2; i++) {
            final String md = modes[i];
            boolean sel = md.equals(curMode);
            TextView chip = ui.text(modeLabels[i], 12.5f, sel ? t.chipSelectedText : t.textPrimary);
            chip.setGravity(Gravity.CENTER);
            chip.setMinimumHeight(dp(40));
            chip.setPadding(dp(8), dp(9), dp(8), dp(9));
            chip.setBackground(ui.shape(sel ? t.chipSelectedFill : t.chipFill, 14, sel ? 0 : t.glassBorderBottom));
            chip.setOnClickListener(v -> { prefs.setCommit(IdentityResponder.KEY_MODE, md); render(); });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1f);
            if (i > 0) lp.leftMargin = dp(8);
            mRowId.addView(chip, lp);
        }
        modeBox.addView(mRowId);
        idPrefCard.addView(modeBox);
        ui.gap(idPrefCard, 8);

        final String[] savedBioRef = {prefs.get(IdentityResponder.KEY_CUSTOM_BIO, "")};
        EditText bioEt = field(idPrefCard, "CUSTOM IDENTITY SCRIPT (OPTIONAL)", savedBioRef[0],
                "Leave blank to use built-in Bengali/English/Hindi/Hinglish owner scripts", false);
        bioEt.setSingleLine(false);
        bioEt.setMinLines(3);
        TextView bioStatus = statusLine(savedBioRef[0].isEmpty() ? "Using built-in owner-approved script." : "Using custom script.", t.textSecondary);
        idPrefCard.addView(bioStatus);
        ui.gap(idPrefCard, 6);

        final Ui.SaveButton[] saveBioBtn = new Ui.SaveButton[1];
        Runnable syncBio = () -> {
            if (saveBioBtn[0] == null) return;
            String cur = bioEt.getText().toString().trim();
            if (cur.equals(savedBioRef[0])) {
                saveBioBtn[0].setVisualState(Ui.SaveButton.VisualState.DISABLED, null);
            } else {
                bioStatus.setText("Unsaved change — tap Save Identity Script.");
                bioStatus.setTextColor(t.accentBlue);
                saveBioBtn[0].setVisualState(Ui.SaveButton.VisualState.READY, null);
            }
        };
        saveBioBtn[0] = new Ui.SaveButton(ui, "Save Identity Script", () -> {
            String cur = bioEt.getText().toString().trim();
            if (prefs.setCommit(IdentityResponder.KEY_CUSTOM_BIO, cur)) {
                savedBioRef[0] = cur;
                bioStatus.setText(cur.isEmpty() ? "✓ Restored built-in script." : "✓ Custom identity script saved.");
                bioStatus.setTextColor(t.accentGreen);
                saveBioBtn[0].setVisualState(Ui.SaveButton.VisualState.SAVED, "Saved");
                handler.postDelayed(syncBio, 1600);
            } else {
                saveBioBtn[0].setVisualState(Ui.SaveButton.VisualState.ERROR, "Retry Save Script");
            }
        });
        watchText(bioEt, syncBio);
        dirtyProbes.add(() -> !bioEt.getText().toString().trim().equals(savedBioRef[0]));
        LinearLayout bioActions = ui.row();
        TextView resetBioBtn = ui.pill("Reset Default", () -> showThemedConfirm(
                "Restore built-in identity script?",
                "Clears any custom identity script and uses the built-in Bengali, English, Hindi & Hinglish responses.",
                "Restore", "Cancel", () -> {
                    prefs.setCommit(IdentityResponder.KEY_CUSTOM_BIO, "");
                    savedBioRef[0] = "";
                    bioEt.setText("");
                    bioStatus.setText("✓ Restored built-in identity script.");
                    bioStatus.setTextColor(t.accentGreen);
                    syncBio.run();
                }));
        LinearLayout.LayoutParams ba1 = new LinearLayout.LayoutParams(0, -2, 1.3f); ba1.rightMargin = dp(6);
        LinearLayout.LayoutParams ba2 = new LinearLayout.LayoutParams(0, -2, 0.7f); ba2.leftMargin = dp(6);
        bioActions.addView(saveBioBtn[0], ba1);
        bioActions.addView(resetBioBtn, ba2);
        idPrefCard.addView(bioActions);

        // Personal Memory Card
        LinearLayout memCard = card("Personal Memory", null, 2);
        final String[] savedMemRef = {prefs.get("memory", "")};
        EditText memEt = field(memCard, "ABOUT YOU", savedMemRef[0], "Work preferences, style, hobbies", false);
        memEt.setSingleLine(false);
        memEt.setMinLines(3);
        TextView memStatus = statusLine(savedMemRef[0].isEmpty() ? "No local memory stored." : "Memory saved locally.", t.textSecondary);
        memCard.addView(memStatus);
        ui.gap(memCard, 6);

        final Ui.SaveButton[] saveMemBtn = new Ui.SaveButton[1];
        Runnable syncMem = () -> {
            if (saveMemBtn[0] == null) return;
            String cur = memEt.getText().toString().trim();
            if (cur.equals(savedMemRef[0])) {
                saveMemBtn[0].setVisualState(Ui.SaveButton.VisualState.DISABLED, null);
            } else {
                memStatus.setText("Unsaved change — tap Save Memory.");
                memStatus.setTextColor(t.accentBlue);
                saveMemBtn[0].setVisualState(Ui.SaveButton.VisualState.READY, null);
            }
        };
        saveMemBtn[0] = new Ui.SaveButton(ui, "Save Memory", () -> {
            String cur = memEt.getText().toString().trim();
            if (prefs.setCommit("memory", cur)) {
                savedMemRef[0] = cur;
                memStatus.setText(cur.isEmpty() ? "✓ Memory cleared." : "✓ Memory saved locally.");
                memStatus.setTextColor(t.accentGreen);
                saveMemBtn[0].setVisualState(Ui.SaveButton.VisualState.SAVED, "Saved");
                handler.postDelayed(syncMem, 1600);
            } else {
                saveMemBtn[0].setVisualState(Ui.SaveButton.VisualState.ERROR, "Retry Save Memory");
            }
        });
        watchText(memEt, syncMem);
        dirtyProbes.add(() -> !memEt.getText().toString().trim().equals(savedMemRef[0]));

        LinearLayout mRow = ui.row();
        TextView clrM = ui.pill("Clear Memory", () -> showThemedConfirm(
                "Clear saved personal memory?",
                "Deletes local preference notes stored on this device.",
                "Clear Memory", "Cancel", () -> {
                    prefs.setCommit("memory", "");
                    savedMemRef[0] = "";
                    memEt.setText("");
                    memStatus.setText("✓ Memory cleared.");
                    syncMem.run();
                }));
        LinearLayout.LayoutParams m1 = new LinearLayout.LayoutParams(0, -2, 1.3f); m1.rightMargin = dp(6);
        LinearLayout.LayoutParams m2 = new LinearLayout.LayoutParams(0, -2, 0.7f); m2.leftMargin = dp(6);
        mRow.addView(saveMemBtn[0], m1);
        mRow.addView(clrM, m2);
        memCard.addView(mRow);

        // Data & Key Controls Card
        LinearLayout dataCard = card("Data & Key Controls", null, 0);
        rowAction(dataCard, "Delete Chat History", () -> showThemedConfirm(
                "Delete chat history?", "Removes all saved local chat messages.", "Delete", "Cancel", () -> {
                    ChatStore.clear(activity);
                    host.onChatCleared();
                    host.onToast("Chat history deleted.");
                }));
        rowAction(dataCard, "Clear Notification Previews", () -> { NoticeHub.clear(); host.onToast("Notification previews cleared."); });
        rowAction(dataCard, "Reset Stored API Key", () -> showThemedConfirm(
                "Reset stored API key?", "Removes your Gemini API key from Android Keystore.", "Reset Key", "Cancel", () -> {
                    try { prefs.secret("gemini", ""); } catch (Exception ignored) {}
                    host.onToast("API key removed from Android Keystore.");
                }));
        rowAction(dataCard, "Legal & Open-Source Notices", () -> open(LEGAL));
        rowAction(dataCard, "Clear All Local Preferences & Data", () -> showThemedConfirm(
                "Reset all AQEEL AI data?",
                "This deletes chat history, profile, memory, custom triggers, API key, and preferences.",
                "Reset All", "Cancel", () -> {
                    prefs.p.edit().clear().commit();
                    ProfileStore.removeAvatar(activity);
                    ChatStore.clear(activity);
                    NoticeHub.clear();
                    host.onChatCleared();
                    host.onProfileChanged();
                    host.onThemeChanged();
                    host.onToast("All local AQEEL AI data cleared.");
                }));
    }

    // ---- 8. ABOUT (MOHAMMAD AKIL AKHTAR + OFFICIAL CONTACT GRID) ----
    private void renderAbout() {
        subHeader("About");
        ThemeTokens t = ui.theme;

        String ver = "Unavailable";
        try {
            PackageInfo pi = activity.getPackageManager().getPackageInfo(activity.getPackageName(), 0);
            ver = pi.versionName + " (" + pi.getLongVersionCode() + ")";
        } catch (Exception ignored) {}

        LinearLayout idCard = card("Mohammad Akil Akhtar", "Owner & Developer", 1);
        LinearLayout bioBox = detailColumnBox();
        TextView bioTv = ui.text(
                "Mohammad Akil Akhtar is from Bazar Gaon, a small village in Uttar Dinajpur district, West Bengal, India. "
                        + "His father is Mohammad Aziz. His passion for technology and creating new things inspired him to build AQEEL AI.",
                13.5f, t.textSecondary);
        bioTv.setLineSpacing(dp(3), 1.12f);
        bioBox.addView(bioTv);
        ui.gap(bioBox, 10);
        bioBox.addView(ui.text("AQEEL AI · Version " + ver, 12, t.textMuted));
        idCard.addView(bioBox);

        LinearLayout contactCard = card("Contact Developer", null, 0);
        float dpWidth = activity.getResources().getDisplayMetrics().widthPixels / activity.getResources().getDisplayMetrics().density;
        int cols = dpWidth < 280 ? 1 : 2;
        for (int r = 0; r < SocialLinks.ALL.length; r += cols) {
            LinearLayout socialRow = ui.row();
            for (int c = 0; c < cols && (r + c) < SocialLinks.ALL.length; c++) {
                final SocialLinks.Item item = SocialLinks.ALL[r + c];
                LinearLayout tile = ui.row();
                tile.setGravity(Gravity.CENTER_VERTICAL);
                tile.setPadding(dp(12), dp(12), dp(10), dp(12));
                tile.setMinimumHeight(dp(58));
                tile.setBackground(ui.glassDetailRow(16));
                tile.setClickable(true);
                tile.setFocusable(true);
                tile.setContentDescription(item.label + " " + item.handle);
                tile.setOnClickListener(v -> SocialLinks.open(activity, item));

                ImageView img = new ImageView(activity);
                img.setImageResource(item.iconRes);
                img.setScaleType(ImageView.ScaleType.FIT_CENTER);
                tile.addView(img, new LinearLayout.LayoutParams(dp(24), dp(24)));

                LinearLayout txt = ui.vertical();
                txt.setPadding(dp(10), 0, 0, 0);
                TextView lbl = ui.text(item.label, 13.5f, t.textPrimary);
                lbl.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
                lbl.setMaxLines(1);
                lbl.setEllipsize(android.text.TextUtils.TruncateAt.END);
                txt.addView(lbl);
                ui.gap(txt, 2);
                TextView hdl = ui.text(item.handle, 11, t.textMuted);
                hdl.setMaxLines(1);
                hdl.setEllipsize(android.text.TextUtils.TruncateAt.END);
                txt.addView(hdl);
                tile.addView(txt, new LinearLayout.LayoutParams(0, -2, 1f));

                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1f);
                if (c > 0) lp.leftMargin = dp(8);
                socialRow.addView(tile, lp);
            }
            contactCard.addView(socialRow);
            if (r + cols < SocialLinks.ALL.length) ui.gap(contactCard, 8);
        }

        LinearLayout footerCard = ui.vertical();
        footerCard.setBackground(ui.glassDetailRow(16));
        footerCard.setPadding(dp(12), dp(10), dp(12), dp(10));
        TextView legalLink = ui.text("Legal & third-party open-source notices ›", 12.5f, t.textSecondary);
        legalLink.setGravity(Gravity.CENTER);
        legalLink.setMinimumHeight(dp(44));
        legalLink.setClickable(true);
        legalLink.setFocusable(true);
        legalLink.setOnClickListener(v -> open(LEGAL));
        footerCard.addView(legalLink, new LinearLayout.LayoutParams(-1, -2));

        TextView sig = ui.text("Made with passion by Mohammad Akil Akhtar", 11.5f, t.textMuted);
        sig.setGravity(Gravity.CENTER);
        footerCard.addView(sig, new LinearLayout.LayoutParams(-1, -2));
        root.addView(footerCard, new LinearLayout.LayoutParams(-1, -2));
    }

    // ---- 10. LEGAL & OPEN-SOURCE NOTICES (SEPARATE LOCATION) ----
    private void renderLegal() {
        subHeader("Legal & Notices");
        ThemeTokens t = ui.theme;
        LinearLayout own = card("Ownership & Rights", null, 1);
        LinearLayout b1 = detailColumnBox();
        b1.addView(ui.text("App ownership applies to AQEEL AI branding and original contributions only and does not transfer third-party rights or imply vendor endorsement.", 12.5f, t.textSecondary));
        ui.gap(b1, 8);
        b1.addView(ui.text("Privacy: API keys are encrypted locally with Android Keystore. Personal profile and biography details are stored locally only and are never sent to external cloud APIs.", 12.5f, t.textSecondary));
        own.addView(b1);

        LinearLayout oss = card("Open-Source Attributions", null, 0);
        LinearLayout b2 = detailColumnBox();
        b2.addView(ui.text("• Functional baseline: AQEEL AI Android Assistant Builder Skill (Copyright © 2026 Cyber Titanium Army, MIT / Apache-2.0)\n"
                + "• Vosk Android 0.3.75 & vosk-model-small-en-us-0.15 (Apache 2.0)\n"
                + "• OkHttp 4.12.0 & Okio (Apache 2.0)\n"
                + "• JNA 5.18.1 (Apache 2.0 / LGPL 2.1)\n"
                + "• JUnit 4.13.2 (EPL 1.0)\n"
                + "• Gemini Developer API (Google API terms apply)", 12.5f, t.textSecondary));
        oss.addView(b2);
    }

    // ---- 9. ADVANCED DIAGNOSTICS ----
    private void renderAdvanced() {
        subHeader("Advanced");
        ThemeTokens t = ui.theme;
        LinearLayout diagCard = card("Runtime Diagnostics", null, 2);
        LinearLayout dBox = detailColumnBox();
        diagTv = ui.text("", 12.5f, t.textSecondary);
        diagTv.setTextIsSelectable(true);
        dBox.addView(diagTv);
        diagCard.addView(dBox);
        ui.gap(diagCard, 8);
        rowAction(diagCard, "Run Real Control Check", () -> activity.startActivity(new Intent(activity, AutomationTestActivity.class)));
        rowAction(diagCard, "Refresh Diagnostics", this::refreshLive);
    }

    // ---- UI BUILDER HELPERS ----
    private LinearLayout card(String title, String sub, int variant) {
        ThemeTokens t = ui.theme;
        LinearLayout c = ui.vertical();
        c.setPadding(dp(18), dp(15), dp(18), dp(15));
        ui.applyLiquidCard(c, 22, false);
        root.addView(c, new LinearLayout.LayoutParams(-1, -2));
        ui.gap(root, 12);

        TextView h = ui.text(title, 16, t.textPrimary);
        h.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        c.addView(h);
        if (sub != null && !sub.isEmpty()) {
            ui.gap(c, 3);
            TextView s = ui.text(sub, 11, t.textMuted);
            s.setAlpha(0.45f);
            s.setMaxLines(1);
            s.setEllipsize(android.text.TextUtils.TruncateAt.END);
            c.addView(s);
        }
        ui.gap(c, 10);
        return c;
    }

    private void addPersonalityCard() {
        ThemeTokens t = ui.theme;
        String activeMode = PersonalityMode.activeId(prefs);
        String activeGf = PersonalityMode.gfName(prefs);
        LinearLayout pCard = card("Personality Mode", null, 0);
        for (int i = 0; i < PersonalityMode.IDS.length; i++) {
            final String modeId = PersonalityMode.IDS[i];
            boolean sel = modeId.equals(activeMode);
            LinearLayout item = ui.row();
            item.setMinimumHeight(dp(48));
            item.setPadding(dp(14), dp(12), dp(14), dp(12));
            item.setBackground(ui.waterDropDrawable(
                    ui.shape(sel ? t.chipSelectedFill : t.chipFill, 16, sel ? 0 : t.border), 16));
            item.setClickable(true);
            item.setFocusable(true);
            Ui.attachPressEffect(item, prefs.flag("motion_enabled"));

            TextView lbl = ui.text(PersonalityMode.labelFor(modeId, prefs), 14, sel ? t.chipSelectedText : t.textPrimary);
            lbl.setTypeface(Typeface.create("sans-serif-medium", sel ? Typeface.BOLD : Typeface.NORMAL));
            item.addView(lbl, new LinearLayout.LayoutParams(0, -2, 1f));

            if (sel) {
                item.addView(new Ui.Icon(activity, "check", t.chipSelectedText),
                        new LinearLayout.LayoutParams(dp(18), dp(18)));
            }
            item.setOnClickListener(v -> {
                PersonalityMode.save(prefs, modeId);
                AqeelService.notifyPersonalityChanged(activity);
                host.onToast("Personality: " + PersonalityMode.labelFor(modeId, prefs));
                render();
            });
            pCard.addView(item, new LinearLayout.LayoutParams(-1, -2));
            if (i < PersonalityMode.IDS.length - 1) ui.gap(pCard, 8);
        }

        // Custom GF Name editor card inside Settings -> Personality & Mood
        LinearLayout gfCard = card("GF Name", null, 1);
        LinearLayout gfRow = ui.row();
        gfRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout gfText = ui.vertical();
        TextView gfTitle = ui.text("Companion Name", 15, t.textPrimary);
        gfTitle.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        gfText.addView(gfTitle);
        ui.gap(gfText, 3);
        TextView gfPreview = ui.text(activeGf + (PersonalityMode.MODE_GF.equals(activeMode) ? " · Active" : " · Applies in GF Mode"),
                12.5f, t.accentBlue);
        gfText.addView(gfPreview);
        gfRow.addView(gfText, new LinearLayout.LayoutParams(0, -2, 1f));

        TextView editBtn = ui.text("Edit", 13.5f, t.accentBlue);
        editBtn.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        editBtn.setGravity(Gravity.CENTER);
        editBtn.setPadding(dp(16), dp(9), dp(16), dp(9));
        GradientDrawable editBg = new GradientDrawable();
        editBg.setColor(t.light ? 0xD8FFFFFF : 0x26FFFFFF);
        editBg.setCornerRadius(dp(14));
        editBg.setStroke(Math.max(1, dp(1)), t.light ? 0x80FFFFFF : 0x44FFFFFF);
        editBtn.setBackground(ui.waterDropDrawable(editBg, 14));
        editBtn.setClickable(true);
        editBtn.setFocusable(true);
        Ui.attachPressEffect(editBtn, prefs.flag("motion_enabled"), 0.94f);
        editBtn.setOnClickListener(v -> showCustomGfNameModal());
        gfRow.addView(editBtn);
        gfCard.addView(gfRow, new LinearLayout.LayoutParams(-1, -2));
    }

    private void showCustomGfNameModal() {
        ThemeTokens t = ui.theme;
        android.app.Dialog dlg = new android.app.Dialog(activity);
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dlg.setCanceledOnTouchOutside(true);

        FrameLayout overlay = new FrameLayout(activity);
        overlay.setBackgroundColor(t.light ? 0x470F172A : 0x66060910);
        overlay.setOnClickListener(v -> dlg.dismiss());

        int screenW = activity.getResources().getDisplayMetrics().widthPixels;
        int modalW = Math.min(screenW - dp(40), dp(360));

        LinearLayout modal = ui.vertical();
        GradientDrawable modalBg = new GradientDrawable();
        modalBg.setColor(t.light ? 0xE6FFFFFF : 0xE8181C24);
        modalBg.setCornerRadius(dp(28));
        modalBg.setStroke(Math.max(1, dp(1)), t.light ? 0x99FFFFFF : 0x38FFFFFF);
        modal.setBackground(modalBg);
        modal.setElevation(dp(12));
        modal.setPadding(dp(22), dp(22), dp(22), dp(22));
        modal.setClickable(true);

        LinearLayout hdr = ui.row();
        TextView hdrTitle = ui.text("Edit GF Name", 18, t.textPrimary);
        hdrTitle.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        hdr.addView(hdrTitle, new LinearLayout.LayoutParams(0, -2, 1f));

        FrameLayout closeBtn = new FrameLayout(activity);
        closeBtn.setBackground(ui.waterDropDrawable(
                ui.shape(t.light ? 0x140F172A : 0x1FFFFFFF, 17, 0), 17));
        Ui.clearShadow(closeBtn);
        closeBtn.setClickable(true);
        closeBtn.setFocusable(true);
        Ui.attachPressEffect(closeBtn, prefs.flag("motion_enabled"));
        closeBtn.addView(new Ui.Icon(activity, "close", t.textPrimary),
                new FrameLayout.LayoutParams(dp(15), dp(15), Gravity.CENTER));
        closeBtn.setOnClickListener(v -> dlg.dismiss());
        hdr.addView(closeBtn, new LinearLayout.LayoutParams(dp(34), dp(34)));
        modal.addView(hdr, new LinearLayout.LayoutParams(-1, -2));
        ui.gap(modal, 14);

        EditText gfEt = singleLayerField(modal, "GF Name", PersonalityMode.gfName(prefs), "Enter custom GF name...");
        gfEt.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(PersonalityMode.MAX_GF_NAME_LEN)});

        TextView resetLink = ui.text("Reset to SANJIDA", 12.5f, t.accentBlue);
        resetLink.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        resetLink.setPadding(dp(4), dp(6), dp(8), dp(6));
        resetLink.setClickable(true);
        resetLink.setFocusable(true);
        resetLink.setOnClickListener(v -> {
            gfEt.setText(PersonalityMode.DEFAULT_GF_NAME);
            gfEt.setSelection(gfEt.getText().length());
        });
        modal.addView(resetLink, new LinearLayout.LayoutParams(-2, -2));
        ui.gap(modal, 10);

        LinearLayout actionRow = ui.row();
        TextView cancelPill = ui.text("Cancel", 14.5f, t.textPrimary);
        cancelPill.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        cancelPill.setGravity(Gravity.CENTER);
        cancelPill.setClickable(true);
        cancelPill.setFocusable(true);
        cancelPill.setBackground(ui.waterDropDrawable(
                ui.shape(t.light ? 0x120F172A : 0x18FFFFFF, 999, t.border), 999));
        Ui.attachPressEffect(cancelPill, prefs.flag("motion_enabled"), 0.94f);
        cancelPill.setOnClickListener(v -> dlg.dismiss());
        LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(0, dp(48), 1f);
        cLp.rightMargin = dp(8);
        actionRow.addView(cancelPill, cLp);

        TextView savePill = ui.text("Save", 14.5f, t.light ? 0xFFFFFFFF : t.saveText);
        savePill.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        savePill.setGravity(Gravity.CENTER);
        savePill.setClickable(true);
        savePill.setFocusable(true);
        GradientDrawable pillBg = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{t.saveGradStart, t.saveGradEnd});
        pillBg.setCornerRadius(dp(999));
        savePill.setBackground(ui.waterDropDrawable(pillBg, 999));
        savePill.setElevation(dp(6));
        Ui.attachPressEffect(savePill, prefs.flag("motion_enabled"), 0.94f);
        savePill.setOnClickListener(v -> {
            String saved = PersonalityMode.saveGfName(prefs, gfEt.getText().toString());
            AqeelService.notifyPersonalityChanged(activity);
            render();
            host.onToast("GF name updated to " + saved);
            dlg.dismiss();
        });
        actionRow.addView(savePill, new LinearLayout.LayoutParams(0, dp(48), 1f));
        modal.addView(actionRow, new LinearLayout.LayoutParams(-1, -2));

        FrameLayout.LayoutParams cardLp = new FrameLayout.LayoutParams(modalW, -2, Gravity.CENTER);
        overlay.addView(modal, cardLp);
        dlg.setContentView(overlay);

        Window w = dlg.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT));
            w.setDimAmount(0f);
            w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
            if (Build.VERSION.SDK_INT >= 31) {
                try {
                    w.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND);
                    WindowManager.LayoutParams attrs = w.getAttributes();
                    attrs.setBlurBehindRadius(22);
                    w.setAttributes(attrs);
                } catch (Throwable ignored) {}
            }
        }
        overlay.setAlpha(0f);
        modal.setScaleX(0.90f);
        modal.setScaleY(0.90f);
        modal.setTranslationY(dp(18));
        modal.setAlpha(0f);
        dlg.show();
        overlay.animate().alpha(1f).setDuration(220).start();
        modal.animate().scaleX(1f).scaleY(1f).translationY(0f).alpha(1f)
                .setDuration(320)
                .setInterpolator(new android.view.animation.OvershootInterpolator(1.05f))
                .start();
    }

    private LinearLayout detailRowBox() {
        LinearLayout box = ui.row();
        box.setPadding(dp(12), dp(10), dp(12), dp(10));
        box.setBackground(ui.glassDetailRow(16));
        Ui.clearShadow(box);
        return box;
    }

    private LinearLayout detailColumnBox() {
        LinearLayout box = ui.vertical();
        box.setPadding(dp(12), dp(10), dp(12), dp(10));
        box.setBackground(ui.glassDetailRow(16));
        Ui.clearShadow(box);
        return box;
    }

    private void rowAction(LinearLayout parent, String label, Runnable action) {
        TextView btn = ui.pill(label, action);
        Ui.attachPressEffect(btn, prefs.flag("motion_enabled"));
        parent.addView(btn, new LinearLayout.LayoutParams(-1, -2));
        ui.gap(parent, 10);
    }

    private TextView statusLine(String text, int color) {
        TextView tv = ui.text(text, 12, color);
        tv.setPadding(dp(10), dp(8), dp(10), dp(8));
        tv.setBackground(ui.glassDetailRow(12));
        return tv;
    }

    private EditText field(LinearLayout p, String label, String val, String hint, boolean secret) {
        ThemeTokens t = ui.theme;
        LinearLayout box = detailColumnBox();
        TextView lbl = ui.text(label, 10.5f, t.textMuted);
        lbl.setLetterSpacing(0.08f);
        box.addView(lbl);
        ui.gap(box, 6);
        EditText e = new EditText(activity);
        e.setSingleLine(true);
        e.setTextSize(14);
        e.setTextColor(t.textPrimary);
        e.setHintTextColor(t.textMuted);
        e.setHint(hint);
        e.setMinimumHeight(dp(44));
        e.setPadding(dp(12), dp(10), dp(12), dp(10));
        e.setBackground(ui.shape(t.light ? 0x66FFFFFF : 0x3A050810, 12, t.rowGlassBorder));
        e.setInputType(secret ? InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD : InputType.TYPE_CLASS_TEXT);
        e.setText(val);
        box.addView(e, new LinearLayout.LayoutParams(-1, -2));
        p.addView(box, new LinearLayout.LayoutParams(-1, -2));
        ui.gap(p, 8);
        return e;
    }

    interface ToggleCb { void onChange(boolean on); }

    private void toggleRow(LinearLayout p, String title, String desc, String key, boolean def, ToggleCb cb) {
        ThemeTokens t = ui.theme;
        LinearLayout r = detailRowBox();
        r.setMinimumHeight(dp(50));
        LinearLayout words = ui.vertical();
        words.setPadding(0, 0, dp(10), 0);
        words.addView(ui.text(title, 14, t.textPrimary));
        r.addView(words, new LinearLayout.LayoutParams(0, -2, 1f));
        Ui.GlassSwitch sw = new Ui.GlassSwitch(activity, t, prefs.p.getBoolean(key, def));
        sw.setOnToggleListener(on -> {
            prefs.setCommit(key, on);
            if (cb != null) cb.onChange(on);
        });
        r.addView(sw);
        p.addView(r, new LinearLayout.LayoutParams(-1, -2));
        ui.gap(p, 8);
    }

    interface IntFmt { String fmt(int v); }
    interface IntSave { void save(int v); }

    private void addSlider(LinearLayout p, String label, int min, int max, int cur, IntFmt fmt, IntSave save) {
        addSlider(p, label, min, max, cur, fmt, save, true);
    }

    private void addSlider(LinearLayout p, String label, int min, int max, int cur, IntFmt fmt, IntSave save, boolean boxed) {
        ThemeTokens t = ui.theme;
        LinearLayout r = boxed ? detailRowBox() : ui.row();
        if (!boxed) r.setPadding(dp(2), dp(6), dp(2), dp(6));
        r.addView(ui.text(label, 13, t.textPrimary), new LinearLayout.LayoutParams(dp(72), -2));
        SeekBar sb = slider(0, max - min, Math.max(0, Math.min(max - min, cur - min)));
        TextView val = ui.text(fmt.fmt(cur), 12, t.textSecondary);
        val.setGravity(Gravity.END);
        sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar s, int prog, boolean user) {
                if (!user) return;
                int v = min + prog;
                val.setText(fmt.fmt(v));
                save.save(v);
            }
            @Override public void onStartTrackingTouch(SeekBar s) {}
            @Override public void onStopTrackingTouch(SeekBar s) {}
        });
        r.addView(sb, new LinearLayout.LayoutParams(0, -2, 1f));
        r.addView(val, new LinearLayout.LayoutParams(dp(46), -2));
        p.addView(r, new LinearLayout.LayoutParams(-1, -2));
        ui.gap(p, boxed ? 8 : 4);
    }

    // ---- 12. DEDICATED THEMES CATALOG (5 OFFICIAL LIQUID GLASS PRESETS) ----
    private void renderThemes() {
        subHeader("Themes");
        ThemeTokens t = ui.theme;

        LinearLayout headerCard = card("Liquid Glass Themes (" + ThemeTokens.ALL.length + ")",
                t.name + " · " + (t.light ? "Light" : "Dark"), 1);
        if (!ThemeTokens.DEFAULT_THEME.equals(t.name)) {
            rowAction(headerCard, "Reset to Default Theme (" + ThemeTokens.DEFAULT_THEME + ")", () -> showThemedConfirm(
                    "Reset theme to default?",
                    "Restores the default " + ThemeTokens.DEFAULT_THEME + " liquid-glass palette.",
                    "Reset Theme", "Cancel", () -> {
                        prefs.setCommit("ui_theme", ThemeTokens.DEFAULT_THEME);
                        host.onThemeChanged();
                    }));
        }

        for (ThemeTokens item : ThemeTokens.ALL) {
            boolean isSel = item.name.equals(t.name);
            View tile = buildThemePreviewTile(item, isSel, () -> {
                prefs.setCommit("ui_theme", item.name);
                host.onThemeChanged();
            });
            root.addView(tile, new LinearLayout.LayoutParams(-1, -2));
            ui.gap(root, 10);
        }
    }

    private LinearLayout buildThemePreviewTile(ThemeTokens item, boolean active, Runnable onPick) {
        LinearLayout tile = ui.vertical();
        tile.setPadding(dp(12), dp(12), dp(12), dp(12));
        GradientDrawable bg = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{item.meshC1, item.background, item.meshC2});
        bg.setCornerRadius(dp(22));
        bg.setStroke(dp(active ? 2 : 1), active ? item.primaryAccent : 0x4DFFFFFF);
        tile.setBackground(bg);
        Ui.clearShadow(tile);
        tile.setClickable(true);
        tile.setFocusable(true);
        tile.setContentDescription(item.name + " theme" + (active ? " selected" : ""));
        tile.setOnClickListener(v -> onPick.run());
        Ui.attachPressEffect(tile, prefs.flag("motion_enabled"));

        LinearLayout miniCard = ui.vertical();
        miniCard.setPadding(dp(10), dp(9), dp(10), dp(9));
        GradientDrawable cardBg = new GradientDrawable();
        cardBg.setColor(item.glassFill);
        cardBg.setCornerRadius(dp(16));
        cardBg.setStroke(Math.max(1, dp(1)), 0x4DFFFFFF);
        miniCard.setBackground(cardBg);

        TextView nameTv = ui.text(item.name, 15, item.textPrimary);
        nameTv.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        miniCard.addView(nameTv);
        ui.gap(miniCard, 6);

        LinearLayout swatches = ui.row();
        TextView btnSwatch = ui.text(active ? "Active" : (item.light ? "Light" : "Dark"), 11, item.saveText);
        btnSwatch.setPadding(dp(10), dp(4), dp(10), dp(4));
        GradientDrawable btnBg = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{item.saveGradStart, item.saveGradEnd});
        btnBg.setCornerRadius(dp(10));
        btnSwatch.setBackground(btnBg);
        swatches.addView(btnSwatch);

        View sp = new View(activity);
        swatches.addView(sp, new LinearLayout.LayoutParams(dp(8), 1));

        for (int swatchColor : new int[]{item.meshC1, item.meshC2, item.meshC3, item.primaryAccent}) {
            View dot = new View(activity);
            GradientDrawable dotBg = new GradientDrawable();
            dotBg.setShape(GradientDrawable.OVAL);
            dotBg.setColor(swatchColor);
            dotBg.setStroke(Math.max(1, dp(1)), 0x66FFFFFF);
            dot.setBackground(dotBg);
            swatches.addView(dot, new LinearLayout.LayoutParams(dp(14), dp(14)));
            View dg = new View(activity);
            swatches.addView(dg, new LinearLayout.LayoutParams(dp(4), 1));
        }

        View sp2 = new View(activity);
        swatches.addView(sp2, new LinearLayout.LayoutParams(0, 1, 1f));

        TextView aaTv = ui.text("Aa", 12, item.textSecondary);
        aaTv.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        swatches.addView(aaTv);

        miniCard.addView(swatches);
        tile.addView(miniCard, new LinearLayout.LayoutParams(-1, -2));
        return tile;
    }

    private SeekBar slider(int min, int max, int cur) {
        SeekBar sb = new SeekBar(activity);
        sb.setMax(max - min);
        sb.setProgress(cur);
        sb.setProgressTintList(ColorStateList.valueOf(ui.theme.primaryAccent));
        sb.setThumbTintList(ColorStateList.valueOf(ui.theme.primaryAccent));
        sb.setProgressBackgroundTintList(ColorStateList.valueOf(ui.theme.switchOff));
        return sb;
    }

    private void watchText(EditText et, Runnable onChange) {
        et.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable s) { onChange.run(); }
        });
    }

    private void showThemedConfirm(String title, String message, String confirmLabel, String cancelLabel, Runnable onConfirm) {
        ui.showGlassConfirm(title, message, confirmLabel, cancelLabel, onConfirm, null);
    }

    private void chooseDefaultAssistant() {
        try { activity.startActivity(new Intent(Settings.ACTION_VOICE_INPUT_SETTINGS)); }
        catch (Exception e) {
            try { activity.startActivity(new Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS)); }
            catch (Exception e2) { activity.startActivity(new Intent(Settings.ACTION_SETTINGS)); }
        }
    }

    private void chooseCallRole() {
        if (Build.VERSION.SDK_INT < 29) { host.onToast("Requires Android 10 or newer."); return; }
        RoleManager rm = activity.getSystemService(RoleManager.class);
        if (rm == null || !rm.isRoleAvailable(RoleManager.ROLE_CALL_SCREENING)) { host.onToast("Call screening unavailable."); return; }
        if (rm.isRoleHeld(RoleManager.ROLE_CALL_SCREENING)) { host.onToast("AQEEL AI is already selected."); return; }
        try { activity.startActivityForResult(rm.createRequestRoleIntent(RoleManager.ROLE_CALL_SCREENING), 23); }
        catch (Exception e) { host.onToast("Could not open role prompt."); }
    }

    private void showInstalledAppsDialog() {
        List<ResolveInfo> apps = activity.getPackageManager().queryIntentActivities(
                new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0);
        TreeMap<String, String> listed = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        for (ResolveInfo r : apps) {
            listed.put(r.loadLabel(activity.getPackageManager()).toString() + "  ·  " + r.activityInfo.packageName, r.activityInfo.packageName);
        }
        if (listed.isEmpty()) { host.onToast("No launchable apps found."); return; }
        String[] labels = listed.keySet().toArray(new String[0]);
        ui.showGlassMenu("Installed apps · " + labels.length, labels, i -> {
            String pkg = listed.get(labels[i]);
            EditText alias = new EditText(activity);
            alias.setSingleLine(true);
            alias.setTextColor(ui.theme.textPrimary);
            alias.setHintTextColor(ui.theme.textMuted);
            alias.setPadding(dp(12), dp(10), dp(12), dp(10));
            alias.setBackground(ui.glassDetailRow(14));
            alias.setHint("Voice alias (English / বাংলা)");
            alias.setText(prefs.get("app_alias:" + pkg, ""));
            ui.showGlassCustomDialog(
                    "Voice alias",
                    labels[i],
                    alias,
                    "Save Alias", d -> {
                        prefs.setCommit("app_alias:" + pkg, alias.getText().toString().trim());
                        host.onToast("Voice alias saved.");
                        return true;
                    },
                    "Cancel", null);
        }, "Close");
    }

    private void openUrl(String url) {
        try { activity.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url))); }
        catch (Exception e) { host.onToast("No browser available."); }
    }
}
