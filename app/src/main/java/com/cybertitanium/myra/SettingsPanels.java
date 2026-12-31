package com.cybertitanium.myra;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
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
import android.text.InputType;
import android.view.*;
import android.widget.*;
import java.util.*;

/**
 * Compact Settings Hub with dedicated subpages:
 * Voice & Speech, AI & API, Wake Word, Phone Control, Automation,
 * Privacy & Memory, Appearance, About (Akil Akhtar), and Advanced diagnostics.
 */
final class SettingsPanels {
    static final int HUB = 0, VOICE = 1, API = 2, WAKE = 3, PHONE = 4, AUTO = 5, PRIVACY = 6, APPEAR = 7, ABOUT = 8, ADVANCED = 9, LEGAL = 10;

    interface Host {
        void onThemeChanged();
        void onOrbChanged();
        void onTriggersChanged();
        void onChatCleared();
        void onOpenCustomTriggers();
        void onPickProfilePhoto();
        void onRequestPermissions(String[] perms, int code);
        void onToast(String msg);
    }

    private final Activity activity;
    private final Ui ui;
    private final Prefs prefs;
    private final Host host;
    private final Handler handler = new Handler(Looper.getMainLooper());

    int currentSubpage = HUB;
    private ScrollView container;
    private LinearLayout root;

    // Live references updated on refresh tick
    private OrbView previewOrb;
    private TextView apiResultTv, wakeStatusTv, wakeBtnTv, wakeTestTv, shakeStatusTv, controlTv, assistTv, busyTv, ttsLabelTv, diagTv;
    private ProgressBar wakeBar;
    private LiveClient apiProbe;
    private WakeEngine wakeTestEngine;
    private List<VoiceStudio.TtsVoiceInfo> discoveredTts = new ArrayList<>();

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
        container.setPadding(0, dp(4), 0, dp(16));
        root = ui.vertical();
        container.addView(root, new ScrollView.LayoutParams(-1, -2));
        render();
        return container;
    }

    boolean handleBack() {
        if (currentSubpage != HUB) {
            open(HUB);
            return true;
        }
        return false;
    }

    void open(int subpage) {
        currentSubpage = subpage;
        render();
        if (container != null) container.post(() -> container.scrollTo(0, 0));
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
            previewOrb.setStyle(prefs.get("orb_style", "Aura"));
            previewOrb.setSizeScale(orbScale());
            previewOrb.setMotionEnabled(prefs.flag("motion_enabled"));
            previewOrb.update(OrbView.State.IDLE, 0f, null);
        }
        if (wakeStatusTv != null && wakeBar != null && wakeBtnTv != null) {
            boolean ready = WakeModel.ready(activity), running = WakeModel.installing();
            String st = WakeModel.status(activity);
            wakeStatusTv.setText(st);
            wakeStatusTv.setTextColor(ready ? t.accentGreen : st.startsWith("Install failed") ? 0xFFFFB4A5 : t.accentBlue);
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
            MyraService svc = MyraService.instance;
            TouchService ts = TouchService.instance;
            diagTv.setText("Service: " + (svc == null ? "Stopped" : svc.state)
                    + "\nWake model: " + (WakeModel.ready(activity) ? "Ready" : "Not installed")
                    + "\nAccessibility: " + (ts == null ? "Disconnected" : "Connected · " + ts.latestWindowPackage)
                    + "\nLast API error: " + (prefs.get("last_api_error", "").isEmpty() ? "None" : prefs.get("last_api_error", "")));
        }
    }

    private int dp(float n) { return ui.dp(n); }

    private float orbScale() {
        try { return Float.parseFloat(prefs.get("orb_size", "1.0")); }
        catch (Exception e) { return 1.0f; }
    }

    void render() {
        if (root == null) return;
        root.removeAllViews();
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
        ttsLabelTv = null;
        diagTv = null;

        switch (currentSubpage) {
            case VOICE: renderVoice(); break;
            case API: renderApi(); break;
            case WAKE: renderWake(); break;
            case PHONE: renderPhone(); break;
            case AUTO: renderAutomation(); break;
            case PRIVACY: renderPrivacy(); break;
            case APPEAR: renderAppearance(); break;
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
        TextView title = ui.text("Settings", 26, t.textPrimary);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        root.addView(title);
        ui.gap(root, 10);

        // Compact user profile card (Android Photo Picker + editable name + initials fallback)
        LinearLayout profileCard = ui.row();
        profileCard.setPadding(dp(14), dp(14), dp(14), dp(14));
        profileCard.setBackground(ui.glassCard(22));

        FrameLayout avatarWrap = new FrameLayout(activity);
        avatarWrap.setClickable(true);
        avatarWrap.setFocusable(true);
        avatarWrap.setContentDescription("Change profile photo");
        avatarWrap.setOnClickListener(v -> showProfilePhotoMenu());

        android.graphics.Bitmap avatarBmp = ProfileStore.loadAvatar(activity);
        if (avatarBmp != null) {
            ImageView iv = new ImageView(activity);
            iv.setImageBitmap(makeCircularBitmap(avatarBmp));
            iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            avatarWrap.addView(iv, new FrameLayout.LayoutParams(dp(52), dp(52)));
        } else {
            TextView initTv = ui.text(ProfileStore.initials(activity), 18, 0xFFFFFFFF);
            initTv.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            initTv.setGravity(Gravity.CENTER);
            GradientDrawable avBg = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                    new int[]{0xFF3E64FF, 0xFFFF3B30});
            avBg.setShape(GradientDrawable.OVAL);
            avBg.setStroke(dp(1), 0x88FFFFFF);
            initTv.setBackground(avBg);
            avatarWrap.addView(initTv, new FrameLayout.LayoutParams(dp(52), dp(52)));
        }
        profileCard.addView(avatarWrap, new LinearLayout.LayoutParams(dp(52), dp(52)));

        LinearLayout pWords = ui.vertical();
        pWords.setPadding(dp(12), 0, dp(8), 0);
        TextView pName = ui.text(ProfileStore.displayName(activity), 16.5f, t.textPrimary);
        pName.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        pName.setMaxLines(1);
        pName.setEllipsize(android.text.TextUtils.TruncateAt.END);
        pWords.addView(pName);
        ui.gap(pWords, 3);
        TextView pSub = ui.text("AQEEL AI Voice Assistant", 12, t.accentBlue);
        pWords.addView(pSub);
        profileCard.addView(pWords, new LinearLayout.LayoutParams(0, -2, 1f));

        TextView editProfileBtn = ui.text("Edit", 12, t.textPrimary);
        editProfileBtn.setPadding(dp(12), dp(8), dp(12), dp(8));
        editProfileBtn.setMinimumHeight(dp(40));
        editProfileBtn.setGravity(Gravity.CENTER);
        editProfileBtn.setBackground(ui.glassCard(16));
        editProfileBtn.setOnClickListener(v -> showProfileEditorDialog());
        profileCard.addView(editProfileBtn);

        root.addView(profileCard, new LinearLayout.LayoutParams(-1, -2));
        ui.gap(root, 12);

        String apiSub = prefs.secret("gemini").isEmpty() ? "No API key · offline commands active" : prefs.get("model", "gemini-live-1") + " · key saved";
        WakeWords.Config wCfg = WakeWords.buildConfig(activity);
        String wakeSub = (prefs.flag("auto_wake") ? "On · " : "Off · ") + wCfg.displaySummary();
        String phoneSub = AutomationState.ready(activity) ? "Accessibility connected" : "Permissions & Accessibility";
        String autoSub = (TriggerEngine.activeCount(activity) + CustomTriggerStore.enabledCount(activity)) + " active automations";

        LinearLayout hubBox = ui.vertical();
        hubBox.setBackground(ui.glassCard(24));
        hubBox.setPadding(dp(10), dp(10), dp(10), dp(10));

        hubRow(hubBox, "speaker", "Voice & Speech", prefs.get("voice", "Aoede") + " · " + prefs.get("language", "en") + " · speed & pitch", VOICE);
        hubRow(hubBox, "key", "AI & API", apiSub, API);
        hubRow(hubBox, "wave", "Wake Word", wakeSub, WAKE);
        hubRow(hubBox, "shield", "Phone Control", phoneSub, PHONE);
        hubRow(hubBox, "bolt", "Automation", autoSub, AUTO);
        hubRow(hubBox, "lock", "Privacy & Memory", "Memory, identity bio & data controls", PRIVACY);
        hubRow(hubBox, "palette", "Appearance", prefs.get("ui_theme", ThemeTokens.DUSK) + " · " + prefs.get("orb_style", "Aura") + " orb", APPEAR);
        hubRow(hubBox, "cpu", "Advanced", "Diagnostics, live state & control check", ADVANCED);
        hubRow(hubBox, "info", "About", "Mohammad Akil Akhtar · AQEEL AI", ABOUT);

        root.addView(hubBox, new LinearLayout.LayoutParams(-1, -2));
        ui.gap(root, 12);
        TextView sig = ui.text("Developed by Mohammad Akil Akhtar", 11.5f, t.textMuted);
        sig.setGravity(Gravity.CENTER);
        root.addView(sig, new LinearLayout.LayoutParams(-1, -2));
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
        boolean hasPhoto = ProfileStore.hasAvatar(activity);
        String[] opts = hasPhoto ? new String[]{"Choose photo", "Remove photo"} : new String[]{"Choose photo"};
        new AlertDialog.Builder(activity)
                .setTitle("Profile Photo")
                .setItems(opts, (d, i) -> {
                    if (i == 0) host.onPickProfilePhoto();
                    else {
                        ProfileStore.removeAvatar(activity);
                        render();
                        host.onToast("Profile photo removed.");
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void showProfileEditorDialog() {
        LinearLayout box = ui.vertical();
        box.setPadding(dp(18), dp(10), dp(18), dp(6));
        EditText nameEt = new EditText(activity);
        nameEt.setSingleLine(true);
        nameEt.setHint("Your display name");
        nameEt.setText(ProfileStore.displayName(activity));
        box.addView(nameEt);

        new AlertDialog.Builder(activity)
                .setTitle("Edit Profile")
                .setView(box)
                .setPositiveButton("Save", (d, w) -> {
                    ProfileStore.setDisplayName(activity, nameEt.getText().toString());
                    render();
                })
                .setNeutralButton("Change Photo", (d, w) -> host.onPickProfilePhoto())
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void hubRow(LinearLayout parent, String icon, String title, String sub, int target) {
        ThemeTokens t = ui.theme;
        LinearLayout row = ui.row();
        row.setMinimumHeight(dp(56));
        row.setPadding(dp(12), dp(10), dp(10), dp(10));
        row.setBackground(ui.glassCard(18));
        row.setClickable(true);
        row.setFocusable(true);
        row.setOnClickListener(v -> open(target));

        Ui.Icon ic = new Ui.Icon(activity, icon, t.textPrimary);
        row.addView(ic, new LinearLayout.LayoutParams(dp(24), dp(24)));

        LinearLayout words = ui.vertical();
        words.setPadding(dp(12), 0, dp(8), 0);
        TextView tvT = ui.text(title, 15, t.textPrimary);
        tvT.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        words.addView(tvT);
        ui.gap(words, 2);
        TextView tvS = ui.text(sub, 12, t.textSecondary);
        tvS.setMaxLines(1);
        tvS.setEllipsize(android.text.TextUtils.TruncateAt.END);
        words.addView(tvS);
        row.addView(words, new LinearLayout.LayoutParams(0, -2, 1f));

        Ui.Icon chev = new Ui.Icon(activity, "chevron", t.textMuted);
        row.addView(chev, new LinearLayout.LayoutParams(dp(18), dp(18)));

        parent.addView(row, new LinearLayout.LayoutParams(-1, -2));
        ui.gap(parent, 7);
    }

    private void subHeader(String titleText) {
        ThemeTokens t = ui.theme;
        LinearLayout bar = ui.row();
        Ui.Icon back = ui.glyph("back", t.textPrimary, () -> open(HUB));
        back.setBackground(ui.glassCard(20));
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

        // Live circular orb preview (transparent container, zero square edge)
        LinearLayout previewBox = ui.vertical();
        previewBox.setGravity(Gravity.CENTER);
        previewBox.setClipChildren(false);
        previewBox.setClipToPadding(false);
        previewOrb = new OrbView(activity);
        previewBox.addView(previewOrb, new LinearLayout.LayoutParams(dp(124), dp(124)));
        root.addView(previewBox, new LinearLayout.LayoutParams(-1, -2));
        ui.gap(root, 8);

        LinearLayout themesCard = card("Themes", null);
        LinearLayout themeRow = ui.row();
        String activeTheme = prefs.get("ui_theme", ThemeTokens.DUSK);
        String[] themeNames = {ThemeTokens.DUSK, ThemeTokens.PEARL, ThemeTokens.CRIMSON};
        int[][] previews = {{0xFF152238, 0xFFB88864}, {0xFFE4ECF7, 0xFFF3E2D4}, {0xFF3A0D19, 0xFF9C202F}};
        for (int i = 0; i < themeNames.length; i++) {
            final String name = themeNames[i];
            boolean sel = name.equalsIgnoreCase(activeTheme);
            TextView chip = ui.text(name, 14, i == 1 ? 0xFF141D2E : 0xFFFFFFFF);
            chip.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            chip.setGravity(Gravity.CENTER);
            chip.setPadding(dp(10), dp(13), dp(10), dp(13));
            GradientDrawable bg = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, previews[i]);
            bg.setCornerRadius(dp(16));
            bg.setStroke(dp(sel ? 2 : 1), sel ? 0xFFFFFFFF : 0x55FFFFFF);
            chip.setBackground(bg);
            chip.setOnClickListener(v -> {
                prefs.set("ui_theme", name);
                host.onThemeChanged();
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1f);
            if (i > 0) lp.leftMargin = dp(8);
            themeRow.addView(chip, lp);
        }
        themesCard.addView(themeRow);

        LinearLayout orbCard = card("Orb Style & Size", null);
        String activeOrb = prefs.get("orb_style", "Aura");
        for (int r = 0; r < 2; r++) {
            LinearLayout orbRow = ui.row();
            for (int c = 0; c < 3; c++) {
                final String styleName = OrbView.STYLES[r * 3 + c];
                boolean sel = styleName.equalsIgnoreCase(activeOrb);
                TextView chip = ui.text(styleName, 13.5f, sel ? t.chipSelectedText : t.textPrimary);
                chip.setGravity(Gravity.CENTER);
                chip.setPadding(dp(8), dp(11), dp(8), dp(11));
                chip.setBackground(ui.shape(sel ? t.chipSelectedFill : t.chipFill, 20, sel ? 0 : t.glassBorderBottom));
                chip.setOnClickListener(v -> {
                    prefs.set("orb_style", styleName);
                    host.onOrbChanged();
                    render();
                });
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1f);
                if (c > 0) lp.leftMargin = dp(8);
                orbRow.addView(chip, lp);
            }
            orbCard.addView(orbRow);
            ui.gap(orbCard, 8);
        }

        LinearLayout sizeRow = ui.row();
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

        LinearLayout fxCard = card("Effects", null);
        toggleRow(fxCard, "Sound", "UI & assistant speech output", "sound_enabled", true, on -> { if (!on) VoiceStudio.stop(); });
        toggleRow(fxCard, "Motion", "Continuous orb & glow animation", "motion_enabled", true, on -> { host.onOrbChanged(); refreshLive(); });
    }

    // ---- 2. VOICE & SPEECH ----
    private void renderVoice() {
        subHeader("Voice & Speech");
        ThemeTokens t = ui.theme;

        LinearLayout cloudCard = card("Cloud Voice (Gemini Live)", "Select natural adult female or male Gemini voices.");
        String curVoice = prefs.get("voice", "Aoede");
        LinearLayout r1 = ui.row(), r2 = ui.row();
        for (int i = 0; i < VoiceStudio.GEMINI_VOICES.length; i++) {
            final VoiceStudio.GeminiVoice gv = VoiceStudio.GEMINI_VOICES[i];
            boolean sel = gv.name.equalsIgnoreCase(curVoice);
            TextView chip = ui.text(gv.female ? gv.name + " ♀" : gv.name, 12.5f, sel ? t.chipSelectedText : t.textPrimary);
            chip.setGravity(Gravity.CENTER);
            chip.setPadding(dp(6), dp(10), dp(6), dp(10));
            chip.setBackground(ui.shape(sel ? t.chipSelectedFill : t.chipFill, 16, sel ? 0 : t.glassBorderBottom));
            chip.setOnClickListener(v -> {
                prefs.set("voice", gv.name);
                host.onToast(gv.name + " (" + gv.role + ")");
                render();
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1f);
            if (i % 4 > 0) lp.leftMargin = dp(6);
            (i < 4 ? r1 : r2).addView(chip, lp);
        }
        cloudCard.addView(r1);
        ui.gap(cloudCard, 6);
        cloudCard.addView(r2);
        ui.gap(cloudCard, 10);

        LinearLayout langRow = ui.row();
        String[][] langs = {{"English", "en"}, {"বাংলা", "bn"}, {"Hindi", "hi"}, {"Hinglish", "hi-Latn"}};
        String curLang = prefs.get("language", "en");
        for (int i = 0; i < langs.length; i++) {
            final String code = langs[i][1];
            boolean sel = curLang.equalsIgnoreCase(code);
            TextView chip = ui.text(langs[i][0], 12.5f, sel ? t.chipSelectedText : t.textPrimary);
            chip.setGravity(Gravity.CENTER);
            chip.setPadding(dp(6), dp(9), dp(6), dp(9));
            chip.setBackground(ui.shape(sel ? t.chipSelectedFill : t.chipFill, 14, sel ? 0 : t.glassBorderBottom));
            chip.setOnClickListener(v -> {
                prefs.set("language", code);
                render();
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1f);
            if (i > 0) lp.leftMargin = dp(6);
            langRow.addView(chip, lp);
        }
        cloudCard.addView(langRow);

        LinearLayout ttsCard = card("Offline / Local TTS Engine", "Speed and pitch adjust the selected engine voice; they do not synthesize a new voice.");
        ttsLabelTv = ui.text("Scanning installed Android TTS voices…", 12, t.textSecondary);
        ttsCard.addView(ttsLabelTv);
        ui.gap(ttsCard, 8);
        ttsCard.addView(ui.pill("Choose Local / Cloud TTS Voice", this::showTtsPicker));
        ui.gap(ttsCard, 10);

        addSlider(ttsCard, "Speed", 50, 200, Math.round(VoiceStudio.speed(prefs) * 100f),
                v -> String.format(Locale.US, "%.2fx", v / 100f),
                v -> prefs.set("tts_speed", String.format(Locale.US, "%.2f", v / 100f)));
        addSlider(ttsCard, "Pitch", 60, 150, Math.round(VoiceStudio.pitch(prefs) * 100f),
                v -> String.format(Locale.US, "%.2fx", v / 100f),
                v -> prefs.set("tts_pitch", String.format(Locale.US, "%.2f", v / 100f)));
        addSlider(ttsCard, "Volume", 0, 100, Math.round(VoiceStudio.volume(prefs) * 100f),
                v -> v + "%",
                v -> prefs.set("tts_volume", String.format(Locale.US, "%.2f", v / 100f)));

        ui.gap(ttsCard, 8);
        LinearLayout btnRow = ui.row();
        TextView prev = ui.pill("Preview Voice", () -> { host.onToast("Playing voice preview…"); VoiceStudio.preview(activity, null); });
        TextView stop = ui.pill("Stop Speech", VoiceStudio::stop);
        LinearLayout.LayoutParams b1 = new LinearLayout.LayoutParams(0, -2, 1f); b1.rightMargin = dp(6);
        LinearLayout.LayoutParams b2 = new LinearLayout.LayoutParams(0, -2, 1f); b2.leftMargin = dp(6);
        btnRow.addView(prev, b1);
        btnRow.addView(stop, b2);
        ttsCard.addView(btnRow);

        discoverTts();
    }

    private void discoverTts() {
        VoiceStudio.discoverTtsVoices(activity, prefs.get("language", "en"), (voices, msg) -> {
            discoveredTts = voices;
            if (ttsLabelTv != null) {
                String saved = prefs.get("tts_voice", "");
                ttsLabelTv.setText(saved.isEmpty() ? msg : "Active TTS voice: " + saved + " (" + voices.size() + " found)");
            }
        });
    }

    private void showTtsPicker() {
        if (discoveredTts.isEmpty()) {
            host.onToast("Still scanning device TTS voices…");
            discoverTts();
            return;
        }
        String[] labels = new String[discoveredTts.size()];
        for (int i = 0; i < discoveredTts.size(); i++) labels[i] = discoveredTts.get(i).label;
        new AlertDialog.Builder(activity)
                .setTitle("Installed Android TTS Voices")
                .setItems(labels, (d, i) -> {
                    VoiceStudio.TtsVoiceInfo info = discoveredTts.get(i);
                    prefs.set("tts_voice", info.id);
                    if (ttsLabelTv != null) ttsLabelTv.setText("Active TTS voice: " + info.label);
                    VoiceStudio.preview(activity, null);
                })
                .setNegativeButton("Close", null)
                .show();
    }

    // ---- 3. AI & API ----
    private void renderApi() {
        subHeader("AI & API");
        ThemeTokens t = ui.theme;

        LinearLayout apiCard = card("Gemini Configuration", "Stored encrypted via Android Keystore. Cloud AI requires network access and your API key.");
        EditText keyEt = field(apiCard, "GEMINI API KEY", prefs.secret("gemini"), "Paste Google AI Studio key", true);
        apiCard.addView(ui.pill("Get API Key ↗", () -> openUrl("https://aistudio.google.com/apikey")));
        ui.gap(apiCard, 10);

        EditText liveModelEt = field(apiCard, "LIVE AUDIO MODEL", prefs.get("model", "gemini-live-1"), "gemini-live-1", false);
        EditText textModelEt = field(apiCard, "TEXT / CHAT MODEL", prefs.get("project_model", "gemini-2.5-flash"), "gemini-2.5-flash", false);
        toggleRow(apiCard, "Live online search", "Uses Gemini Google Search; quota applies.", "online_search", true, null);

        apiResultTv = ui.text(prefs.get("last_api_error", "Test connection & native audio response."), 12.5f, t.accentBlue);
        apiCard.addView(apiResultTv);
        ui.gap(apiCard, 8);

        apiCard.addView(ui.pill("Save AI & API Settings", () -> {
            String lm = liveModelEt.getText().toString().trim().replaceFirst("^models/", "");
            String tm = textModelEt.getText().toString().trim().replaceFirst("^models/", "");
            String k = keyEt.getText().toString().trim();
            if (!lm.matches("[a-zA-Z0-9._-]{3,100}") || !tm.matches("[a-zA-Z0-9._-]{3,100}")) {
                host.onToast("Check Live/Text model names.");
                return;
            }
            try { if (!k.isEmpty()) prefs.secret("gemini", k); }
            catch (Exception e) { host.onToast("Could not encrypt API key."); return; }
            prefs.set("model", lm);
            prefs.set("project_model", tm);
            host.onToast("AI & API settings saved.");
        }));
        ui.gap(apiCard, 8);
        apiCard.addView(ui.pill("Test Connection & Native Audio", () -> testApi(keyEt, liveModelEt)));
        ui.gap(apiCard, 8);
        apiCard.addView(ui.pill("Reset Stored API Key", () -> {
            try { prefs.secret("gemini", ""); } catch (Exception ignored) {}
            keyEt.setText("");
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

    // ---- 4. WAKE WORD ----
    private void renderWake() {
        subHeader("Wake Word");
        ThemeTokens t = ui.theme;
        WakeWords.Config cfg = WakeWords.buildConfig(activity);

        LinearLayout customCard = card("Custom Wake Word & Presets",
                "Uses the offline English Vosk keyword model (~40 MB). Words outside the English dictionary cannot trigger offline.");
        toggleRow(customCard, "Enable Wake Word Listening", "Opt-in foreground wake detection (visible mic indicator)", "auto_wake", true, null);

        EditText phraseEt = field(customCard, "CUSTOM WAKE PHRASE", cfg.customPhrase, "Hey Akil", false);
        customCard.addView(ui.pill("Save Wake Phrase", () -> {
            String raw = phraseEt.getText().toString().trim();
            if (raw.length() < 2 || raw.length() > 40) {
                host.onToast("Enter a wake phrase between 2 and 40 characters.");
                return;
            }
            WakeWords.setCustomPhrase(prefs, raw);
            WakeWords.Config next = WakeWords.buildConfig(activity);
            if (!next.unsupportedWords.isEmpty()) {
                host.onToast("Saved. Warning: " + next.unsupportedWords + " not in offline English Vosk dictionary.");
            } else {
                host.onToast("Wake phrase saved: " + next.customPhrase);
            }
            render();
        }));
        ui.gap(customCard, 10);

        if (!cfg.unsupportedWords.isEmpty()) {
            TextView warn = ui.text("⚠ Not in offline English Vosk model: " + cfg.unsupportedWords + " (may not trigger offline).", 12, 0xFFFFB4A5);
            customCard.addView(warn);
            ui.gap(customCard, 8);
        }

        toggleRow(customCard, "Optional preset: “Hey Baby”", "Off by default; adds “Hey Baby” to local wake grammar", WakeWords.KEY_PRESET_BABY, false, on -> render());

        // Sensitivity chips
        customCard.addView(ui.text("WAKE SENSITIVITY", 10.5f, t.textMuted));
        ui.gap(customCard, 6);
        String curSens = WakeWords.sensitivity(prefs);
        LinearLayout sRow = ui.row();
        String[] sensOpts = {"low", "medium", "high"};
        String[] sensLbls = {"Low (Strict)", "Medium", "High (Fast)"};
        for (int i = 0; i < sensOpts.length; i++) {
            final String sVal = sensOpts[i];
            boolean sel = sVal.equals(curSens);
            TextView chip = ui.text(sensLbls[i], 12.5f, sel ? t.chipSelectedText : t.textPrimary);
            chip.setGravity(Gravity.CENTER);
            chip.setPadding(dp(8), dp(10), dp(8), dp(10));
            chip.setBackground(ui.shape(sel ? t.chipSelectedFill : t.chipFill, 16, sel ? 0 : t.glassBorderBottom));
            chip.setOnClickListener(v -> { prefs.set(WakeWords.KEY_SENSITIVITY, sVal); render(); });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1f);
            if (i > 0) lp.leftMargin = dp(6);
            sRow.addView(chip, lp);
        }
        customCard.addView(sRow);
        ui.gap(customCard, 10);

        wakeTestTv = ui.text("Test mic idle · tap below to preview local wake recognition.", 12, t.textSecondary);
        customCard.addView(wakeTestTv);
        ui.gap(customCard, 8);

        LinearLayout testRow = ui.row();
        TextView startTest = ui.pill("Test / Preview Wake Word", () -> startWakeTest(cfg));
        TextView stopTest = ui.pill("Stop Test", () -> {
            stopWakeTest();
            if (wakeTestTv != null) wakeTestTv.setText("Wake mic test stopped.");
        });
        LinearLayout.LayoutParams tr1 = new LinearLayout.LayoutParams(0, -2, 1f); tr1.rightMargin = dp(6);
        LinearLayout.LayoutParams tr2 = new LinearLayout.LayoutParams(0, -2, 1f); tr2.leftMargin = dp(6);
        testRow.addView(startTest, tr1);
        testRow.addView(stopTest, tr2);
        customCard.addView(testRow);

        LinearLayout wakeCard = card("Proactive & Greeting Options", "Background listening requires visible foreground notification and respects Night silence.");
        toggleRow(wakeCard, "Speak when AQEEL opens", "Auto-start session when visible & permitted", "auto_start", true, null);
        toggleRow(wakeCard, "Greet when unlocked", "Respects Night silence hours", "greet_unlock", true, null);
        toggleRow(wakeCard, "Speak first when armed", "Greets when wake mode starts", "greet_on_arm", true, null);
        toggleRow(wakeCard, "Proactive check-ins", "Periodic brief check-ins while armed", "checkin", true, null);
        toggleRow(wakeCard, "Re-arm after phone restart", "Posts tap-to-activate notice on Android 11+", "boot_wake", false, null);

        EditText minEt = field(wakeCard, "CHECK-IN INTERVAL (MINUTES)", prefs.get("checkin_minutes", "5"), "5–60", false);
        minEt.setInputType(InputType.TYPE_CLASS_NUMBER);
        wakeCard.addView(ui.pill("Save Interval", () -> {
            try {
                int mins = Math.max(5, Math.min(60, Integer.parseInt(minEt.getText().toString().trim())));
                prefs.set("checkin_minutes", String.valueOf(mins));
                minEt.setText(String.valueOf(mins));
                host.onToast("Check-in interval saved (" + mins + " min).");
            } catch (Exception e) { host.onToast("Enter 5–60 minutes."); }
        }));

        LinearLayout modelCard = card("Offline Wake Model (Vosk)", "English small model (vosk-model-small-en-us-0.15). Does not support arbitrary non-English offline phrases.");
        wakeStatusTv = ui.text(WakeModel.status(activity), 12.5f, t.accentBlue);
        modelCard.addView(wakeStatusTv);
        ui.gap(modelCard, 8);
        wakeBar = new ProgressBar(activity, null, android.R.attr.progressBarStyleHorizontal);
        wakeBar.setMax(100);
        wakeBar.setProgressTintList(ColorStateList.valueOf(t.accentRed));
        modelCard.addView(wakeBar, new LinearLayout.LayoutParams(-1, dp(7)));
        ui.gap(modelCard, 10);
        wakeBtnTv = ui.pill("Install / verify offline wake model", () -> {
            if (WakeModel.ready(activity)) host.onToast("Offline wake model verified.");
            else if (WakeModel.installing()) host.onToast(WakeModel.status(activity));
            else WakeModel.begin(activity);
            refreshLive();
        });
        modelCard.addView(wakeBtnTv);
        ui.gap(modelCard, 8);
        modelCard.addView(ui.pill("Android Battery Optimization", () -> {
            try { activity.startActivity(new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)); }
            catch (Exception e) { activity.startActivity(new Intent(Settings.ACTION_SETTINGS)); }
        }));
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
        if (wakeTestTv != null) wakeTestTv.setText("● Mic active · say “" + cfg.customPhrase + "”…");
        wakeTestEngine = WakeEngine.startTest(activity, new WakeEngine.TestListener() {
            @Override public void onHeard(String phrase, boolean matched) {
                if (wakeTestTv == null) return;
                wakeTestTv.setText(matched ? "✓ Matched wake word: “" + phrase + "”" : "Heard: “" + phrase + "”");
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

        LinearLayout roleCard = card("System Roles & Accessibility", "Android requires explicit user activation for Accessibility and Default Assistant.");
        assistTv = ui.text("", 12.5f, t.accentBlue);
        roleCard.addView(assistTv);
        ui.gap(roleCard, 6);
        controlTv = ui.text("", 12.5f, t.accentBlue);
        roleCard.addView(controlTv);
        ui.gap(roleCard, 10);
        roleCard.addView(ui.pill("Choose AQEEL as Default Assistant", this::chooseDefaultAssistant));
        ui.gap(roleCard, 8);
        roleCard.addView(ui.pill("Enable Android Accessibility", () -> AutomationState.open(activity)));

        LinearLayout permCard = card("App & Screen Commands", "Consequential actions (calls, SMS, messaging sends) require explicit confirmation.");
        toggleRow(permCard, "Direct app commands", "Launch apps, search, torch, volume, timers, alarms", "phone_actions", true, null);
        toggleRow(permCard, "Direct screen commands", "Scroll, navigation & safe text fields", "direct_touch", true, null);
        toggleRow(permCard, "Direct phone calls", "Explicit contact or phone number", "direct_call", false, null);
        toggleRow(permCard, "Explicit chat voice send", "Direct SMS & verified Send in supported chats", "voice_send", false, null);
        permCard.addView(ui.pill("Installed Apps & Voice Aliases", this::showInstalledAppsDialog));
        ui.gap(permCard, 8);
        permCard.addView(ui.pill("App Access Center", () -> activity.startActivity(new Intent(activity, AppAccessActivity.class))));
        ui.gap(permCard, 8);
        permCard.addView(ui.pill("AQEEL Voice Keyboard Settings", () -> {
            try { activity.startActivity(new Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)); }
            catch (Exception ignored) {}
        }));
        ui.gap(permCard, 8);
        permCard.addView(ui.pill("Grant Mic & Notification Permissions", () -> {
            ArrayList<String> l = new ArrayList<>();
            l.add(Manifest.permission.RECORD_AUDIO);
            if (Build.VERSION.SDK_INT >= 33) l.add(Manifest.permission.POST_NOTIFICATIONS);
            host.onRequestPermissions(l.toArray(new String[0]), MainActivity.PERMISSIONS);
        }));
        ui.gap(permCard, 8);
        permCard.addView(ui.pill("Grant Contacts, Calls & SMS", () -> host.onRequestPermissions(new String[]{
                Manifest.permission.READ_CONTACTS, Manifest.permission.CALL_PHONE,
                Manifest.permission.READ_PHONE_STATE, Manifest.permission.ANSWER_PHONE_CALLS,
                Manifest.permission.SEND_SMS
        }, MainActivity.CONTACT_CALL)));

        LinearLayout callCard = card("Call Assistant & Busy Mode", "Silences non-allowlisted calls while busy. Android does not permit AI speech inside SIM calls.");
        busyTv = ui.text(BusyMode.summary(activity), 12.5f, t.accentBlue);
        callCard.addView(busyTv);
        ui.gap(callCard, 8);
        callCard.addView(ui.pill("Choose AQEEL as Call Screening App", this::chooseCallRole));
        ui.gap(callCard, 8);
        EditText replyEt = field(callCard, "BUSY SMS DRAFT", prefs.get("busy_reply", BusyMode.DEFAULT_REPLY), "Reply draft", false);
        EditText allowEt = field(callCard, "ALLOWLIST NUMBERS", prefs.get("busy_allow", ""), "Comma-separated numbers", false);
        LinearLayout row = ui.row();
        TextView b30 = ui.pill("Busy 30m", () -> { saveBusy(replyEt, allowEt); host.onToast(BusyMode.enable(activity, 30)); refreshLive(); });
        TextView b60 = ui.pill("Busy 60m", () -> { saveBusy(replyEt, allowEt); host.onToast(BusyMode.enable(activity, 60)); refreshLive(); });
        TextView bOff = ui.pill("Off", () -> { host.onToast(BusyMode.disable(activity)); refreshLive(); });
        LinearLayout.LayoutParams p1 = new LinearLayout.LayoutParams(0, -2, 1f); p1.rightMargin = dp(5);
        LinearLayout.LayoutParams p2 = new LinearLayout.LayoutParams(0, -2, 1f); p2.rightMargin = dp(5);
        LinearLayout.LayoutParams p3 = new LinearLayout.LayoutParams(0, -2, 1f);
        row.addView(b30, p1); row.addView(b60, p2); row.addView(bOff, p3);
        callCard.addView(row);
    }

    private void saveBusy(EditText replyEt, EditText allowEt) {
        String r = replyEt.getText().toString().trim();
        prefs.set("busy_reply", r.isEmpty() ? BusyMode.DEFAULT_REPLY : r.substring(0, Math.min(500, r.length())));
        prefs.set("busy_allow", allowEt.getText().toString().trim());
    }

    // ---- 6. AUTOMATION ----
    private void renderAutomation() {
        subHeader("Automation");
        ThemeTokens t = ui.theme;

        LinearLayout trigCard = card("Built-in Triggers", "Sensors & microphone triggers run only when explicitly enabled.");
        toggleRow(trigCard, "Clap to wake", "Condition: 2 claps → Action: Open listening", TriggerEngine.KEY_CLAP, true, on -> host.onTriggersChanged());
        toggleRow(trigCard, "Night silence", "Condition: 23:00–06:00 → Action: Mute unsolicited voice", TriggerEngine.KEY_NIGHT, true, on -> host.onTriggersChanged());
        trigCard.addView(ui.pill("Manage Custom Voice Triggers (" + CustomTriggerStore.list(activity).size() + ")", host::onOpenCustomTriggers));

        LinearLayout shakeCard = card("Shake for Torch (Offline)",
                "Uses foreground service + accelerometer when enabled. Some devices pause sensors when asleep or under Battery Saver.");
        toggleRow(shakeCard, "Enable Shake for Torch", "Double-shake toggles flashlight offline", TriggerEngine.KEY_SHAKE, false, on -> {
            host.onTriggersChanged();
            refreshLive();
        });
        shakeStatusTv = ui.text(ShakeTorchService.statusSummary(activity), 12, t.accentBlue);
        shakeCard.addView(shakeStatusTv);
        ui.gap(shakeCard, 8);

        shakeCard.addView(ui.text("SHAKE SENSITIVITY", 10.5f, t.textMuted));
        ui.gap(shakeCard, 6);
        String curShake = prefs.get(ShakeTorchService.KEY_SENSITIVITY, "medium");
        LinearLayout shRow = ui.row();
        String[] shOpts = {"low", "medium", "high"};
        String[] shLbls = {"Low", "Medium", "High"};
        for (int i = 0; i < shOpts.length; i++) {
            final String v = shOpts[i];
            boolean sel = v.equals(curShake);
            TextView chip = ui.text(shLbls[i], 12.5f, sel ? t.chipSelectedText : t.textPrimary);
            chip.setGravity(Gravity.CENTER);
            chip.setPadding(dp(8), dp(9), dp(8), dp(9));
            chip.setBackground(ui.shape(sel ? t.chipSelectedFill : t.chipFill, 16, sel ? 0 : t.glassBorderBottom));
            chip.setOnClickListener(view -> { prefs.set(ShakeTorchService.KEY_SENSITIVITY, v); render(); });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1f);
            if (i > 0) lp.leftMargin = dp(6);
            shRow.addView(chip, lp);
        }
        shakeCard.addView(shRow);
        ui.gap(shakeCard, 8);

        int curCool = 1800;
        try { curCool = Integer.parseInt(prefs.get(ShakeTorchService.KEY_COOLDOWN_MS, "1800")); } catch (Exception ignored) {}
        addSlider(shakeCard, "Cooldown", 1000, 5000, curCool,
                v -> String.format(Locale.US, "%.1fs", v / 1000f),
                v -> prefs.set(ShakeTorchService.KEY_COOLDOWN_MS, String.valueOf(v)));
        toggleRow(shakeCard, "Re-arm after reboot (opt-in)", "Shows notification on Android 11+ after restart", ShakeTorchService.KEY_BOOT, false, null);
        shakeCard.addView(ui.pill("Test Shake Torch Toggle", () -> {
            try {
                activity.startService(new Intent(activity, ShakeTorchService.class).setAction(ShakeTorchService.ACTION_TEST_TOGGLE));
            } catch (Exception e) {
                host.onToast("Torch test failed: " + e.getClass().getSimpleName());
            }
            handler.postDelayed(this::refreshLive, 250);
        }));

        LinearLayout bgCard = card("Notifications & Background Access", "Opt-in per-app active notification previews and scheduled Gemini API text jobs.");
        bgCard.addView(ui.pill("Background Access & Projects", () -> activity.startActivity(new Intent(activity, BackgroundCenter.class))));
        ui.gap(bgCard, 8);
        bgCard.addView(ui.pill("Notification & Media Access", () -> activity.startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))));
    }

    // ---- 7. PRIVACY & MEMORY ----
    private void renderPrivacy() {
        subHeader("Privacy & Memory");
        ThemeTokens t = ui.theme;

        LinearLayout idPrefCard = card("Assistant Identity Response",
                "Controls local creator identity answers (never sent to external cloud services).");
        toggleRow(idPrefCard, "Enable Developer Identity Bio", "Answer “Who made you?” with Mohammad Akil Akhtar identity", IdentityResponder.KEY_ENABLED, true, null);
        toggleRow(idPrefCard, "Speak Personal Bio Details", "When off, spoken replies use the short summary", IdentityResponder.KEY_SPEAK_BIO, true, null);

        String curMode = prefs.get(IdentityResponder.KEY_MODE, "full");
        LinearLayout mRowId = ui.row();
        String[] modes = {"full", "short"};
        String[] modeLabels = {"Full Response (Default)", "Short Response"};
        for (int i = 0; i < 2; i++) {
            final String md = modes[i];
            boolean sel = md.equals(curMode);
            TextView chip = ui.text(modeLabels[i], 12.5f, sel ? t.chipSelectedText : t.textPrimary);
            chip.setGravity(Gravity.CENTER);
            chip.setPadding(dp(8), dp(10), dp(8), dp(10));
            chip.setBackground(ui.shape(sel ? t.chipSelectedFill : t.chipFill, 16, sel ? 0 : t.glassBorderBottom));
            chip.setOnClickListener(v -> { prefs.set(IdentityResponder.KEY_MODE, md); render(); });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1f);
            if (i > 0) lp.leftMargin = dp(8);
            mRowId.addView(chip, lp);
        }
        idPrefCard.addView(mRowId);
        ui.gap(idPrefCard, 8);
        idPrefCard.addView(ui.pill("Edit / Reset Custom Identity Script", () -> {
            EditText bioEt = new EditText(activity);
            bioEt.setMinLines(4);
            String curBio = prefs.get(IdentityResponder.KEY_CUSTOM_BIO, "");
            bioEt.setText(curBio.isEmpty() ? IdentityResponder.BENGALI_RESPONSE : curBio);
            new AlertDialog.Builder(activity)
                    .setTitle("Edit Identity Response")
                    .setView(bioEt)
                    .setPositiveButton("Save", (d, w) -> {
                        prefs.set(IdentityResponder.KEY_CUSTOM_BIO, bioEt.getText().toString().trim());
                        host.onToast("Custom identity text saved.");
                    })
                    .setNeutralButton("Reset Default", (d, w) -> {
                        prefs.set(IdentityResponder.KEY_CUSTOM_BIO, "");
                        host.onToast("Restored default scripted response.");
                    })
                    .setNegativeButton("Cancel", null)
                    .show();
        }));
        LinearLayout memCard = card("Personal Memory", "Opt-in local preferences only. Do not store passwords, OTPs, or secrets here.");
        EditText memEt = field(memCard, "ABOUT YOU", prefs.get("memory", ""), "Work preferences, name, style", false);
        memEt.setSingleLine(false);
        memEt.setMinLines(3);
        LinearLayout mRow = ui.row();
        TextView saveM = ui.pill("Save Memory", () -> { prefs.set("memory", memEt.getText().toString().trim()); host.onToast("Memory saved locally."); });
        TextView clrM = ui.pill("Clear Memory", () -> { memEt.setText(""); prefs.set("memory", ""); host.onToast("Memory cleared."); });
        LinearLayout.LayoutParams m1 = new LinearLayout.LayoutParams(0, -2, 1f); m1.rightMargin = dp(6);
        LinearLayout.LayoutParams m2 = new LinearLayout.LayoutParams(0, -2, 1f); m2.leftMargin = dp(6);
        mRow.addView(saveM, m1);
        mRow.addView(clrM, m2);
        memCard.addView(mRow);

        LinearLayout dataCard = card("Data & Key Controls", "You control all local data deletion. Camera, screen, and mic require explicit action.");
        dataCard.addView(ui.pill("Delete Chat History", () -> { ChatStore.clear(activity); host.onChatCleared(); host.onToast("Chat history deleted."); }));
        ui.gap(dataCard, 8);
        dataCard.addView(ui.pill("Clear Notification Previews", () -> { NoticeHub.clear(); host.onToast("Notification previews cleared."); }));
        ui.gap(dataCard, 8);
        dataCard.addView(ui.pill("Reset Stored API Key", () -> {
            try { prefs.secret("gemini", ""); } catch (Exception ignored) {}
            host.onToast("API key removed from Android Keystore.");
        }));
        ui.gap(dataCard, 8);
        dataCard.addView(ui.pill("Legal & Open-Source Notices", () -> open(LEGAL)));
        ui.gap(dataCard, 8);
        dataCard.addView(ui.pill("Clear All Local Preferences & Data", () -> new AlertDialog.Builder(activity)
                .setTitle("Reset all AQEEL AI data?")
                .setMessage("This deletes chat history, memory, custom triggers, API key, and preferences.")
                .setPositiveButton("Reset All", (d, w) -> {
                    prefs.p.edit().clear().apply();
                    ChatStore.clear(activity);
                    NoticeHub.clear();
                    host.onChatCleared();
                    host.onThemeChanged();
                    host.onToast("All local AQEEL AI data cleared.");
                })
                .setNegativeButton("Cancel", null)
                .show()));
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

        // Prominent developer identity section near top
        LinearLayout idCard = ui.vertical();
        idCard.setPadding(dp(18), dp(18), dp(18), dp(18));
        idCard.setBackground(ui.glassCard(24));
        root.addView(idCard, new LinearLayout.LayoutParams(-1, -2));
        ui.gap(root, 12);

        TextView devName = ui.text("Mohammad Akil Akhtar", 22, t.textPrimary);
        devName.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        idCard.addView(devName);
        ui.gap(idCard, 4);

        TextView roleTv = ui.text("Owner & Developer of AQEEL AI", 13.5f, t.accentBlue);
        roleTv.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        idCard.addView(roleTv);
        ui.gap(idCard, 12);

        TextView bioTv = ui.text(
                "Mohammad Akil Akhtar is from Bazar Gaon, a small village in Uttar Dinajpur district, West Bengal, India. "
                        + "His father is Mohammad Aziz. His passion for technology and creating new things inspired him to build AQEEL AI.",
                13.5f, t.textSecondary);
        bioTv.setLineSpacing(dp(3), 1.12f);
        idCard.addView(bioTv);
        ui.gap(idCard, 12);

        TextView metaTv = ui.text("AQEEL AI · Version " + ver, 12, t.textMuted);
        idCard.addView(metaTv);

        // Contact Developer — balanced 2-column grid with equal optical 24dp brand icons
        LinearLayout contactCard = card("Contact Developer", "Reach Mohammad Akil Akhtar");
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
                tile.setBackground(ui.glassCard(18));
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

        // Compact legal & signature footer (no large attribution card on About)
        TextView legalLink = ui.text("Legal & third-party open-source notices ›", 12, t.textSecondary);
        legalLink.setGravity(Gravity.CENTER);
        legalLink.setPadding(dp(10), dp(8), dp(10), dp(8));
        legalLink.setMinimumHeight(dp(44));
        legalLink.setClickable(true);
        legalLink.setFocusable(true);
        legalLink.setOnClickListener(v -> open(LEGAL));
        root.addView(legalLink, new LinearLayout.LayoutParams(-1, -2));

        TextView sig = ui.text("Made with passion by Mohammad Akil Akhtar", 11.5f, t.textMuted);
        sig.setGravity(Gravity.CENTER);
        root.addView(sig, new LinearLayout.LayoutParams(-1, -2));
    }

    // ---- 10. LEGAL & OPEN-SOURCE NOTICES (SEPARATE LOCATION) ----
    private void renderLegal() {
        subHeader("Legal & Notices");
        ThemeTokens t = ui.theme;
        LinearLayout own = card("Ownership & Rights", "AQEEL AI — Owner & Developer: Mohammad Akil Akhtar");
        own.addView(ui.text("App ownership applies to AQEEL AI branding and original contributions only and does not transfer third-party rights or imply vendor endorsement.", 12.5f, t.textSecondary));
        ui.gap(own, 8);
        own.addView(ui.text("Privacy: API keys are encrypted locally with Android Keystore. Personal biography details are stored only for About and local identity answers and are never sent to external cloud APIs.", 12.5f, t.textSecondary));

        LinearLayout oss = card("Open-Source Attributions", "Upstream notices preserved as required by their licenses.");
        oss.addView(ui.text("• Functional baseline: MYRA Android Assistant Builder Skill (Copyright © 2026 Cyber Titanium Army, MIT / Apache-2.0)\n"
                + "• Vosk Android 0.3.75 & vosk-model-small-en-us-0.15 (Apache 2.0)\n"
                + "• OkHttp 4.12.0 & Okio (Apache 2.0)\n"
                + "• JNA 5.18.1 (Apache 2.0 / LGPL 2.1)\n"
                + "• JUnit 4.13.2 (EPL 1.0)\n"
                + "• Gemini Developer API (Google API terms apply)", 12.5f, t.textSecondary));
    }

    // ---- 9. ADVANCED DIAGNOSTICS ----
    private void renderAdvanced() {
        subHeader("Advanced");
        ThemeTokens t = ui.theme;
        LinearLayout diagCard = card("Runtime Diagnostics", "Live service, accessibility, wake model, and API state.");
        diagTv = ui.text("", 12.5f, t.textSecondary);
        diagTv.setTextIsSelectable(true);
        diagCard.addView(diagTv);
        ui.gap(diagCard, 10);
        diagCard.addView(ui.pill("Run Real Control Check", () -> activity.startActivity(new Intent(activity, AutomationTestActivity.class))));
        ui.gap(diagCard, 8);
        diagCard.addView(ui.pill("Refresh Diagnostics", this::refreshLive));
    }

    // ---- UI BUILDER HELPERS ----
    private LinearLayout card(String title, String sub) {
        ThemeTokens t = ui.theme;
        LinearLayout c = ui.vertical();
        c.setPadding(dp(16), dp(14), dp(16), dp(14));
        c.setBackground(ui.glassCard(22));
        root.addView(c, new LinearLayout.LayoutParams(-1, -2));
        ui.gap(root, 11);

        TextView h = ui.text(title, 16.5f, t.textPrimary);
        h.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        c.addView(h);
        if (sub != null && !sub.isEmpty()) {
            ui.gap(c, 3);
            c.addView(ui.text(sub, 12, t.textSecondary));
        }
        ui.gap(c, 10);
        return c;
    }

    private EditText field(LinearLayout p, String label, String val, String hint, boolean secret) {
        ThemeTokens t = ui.theme;
        TextView lbl = ui.text(label, 10.5f, t.textMuted);
        lbl.setLetterSpacing(0.08f);
        p.addView(lbl);
        ui.gap(p, 4);
        EditText e = new EditText(activity);
        e.setSingleLine(true);
        e.setTextSize(14);
        e.setTextColor(t.textPrimary);
        e.setHintTextColor(t.textMuted);
        e.setHint(hint);
        e.setPadding(dp(12), dp(10), dp(12), dp(10));
        e.setBackground(ui.shape(t.light ? 0x55FFFFFF : 0x33050810, 14, t.glassBorderBottom));
        e.setInputType(secret ? InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD : InputType.TYPE_CLASS_TEXT);
        e.setText(val);
        p.addView(e, new LinearLayout.LayoutParams(-1, -2));
        ui.gap(p, 10);
        return e;
    }

    interface ToggleCb { void onChange(boolean on); }

    private void toggleRow(LinearLayout p, String title, String desc, String key, boolean def, ToggleCb cb) {
        ThemeTokens t = ui.theme;
        LinearLayout r = ui.row();
        r.setMinimumHeight(dp(48));
        LinearLayout words = ui.vertical();
        words.addView(ui.text(title, 14, t.textPrimary));
        if (desc != null && !desc.isEmpty()) {
            ui.gap(words, 2);
            words.addView(ui.text(desc, 11.5f, t.textMuted));
        }
        r.addView(words, new LinearLayout.LayoutParams(0, -2, 1f));
        Ui.GlassSwitch sw = new Ui.GlassSwitch(activity, t, prefs.p.getBoolean(key, def));
        sw.setOnToggleListener(on -> {
            prefs.set(key, on);
            if (cb != null) cb.onChange(on);
        });
        r.addView(sw);
        p.addView(r);
        ui.gap(p, 10);
    }

    interface IntFmt { String fmt(int v); }
    interface IntSave { void save(int v); }

    private void addSlider(LinearLayout p, String label, int min, int max, int cur, IntFmt fmt, IntSave save) {
        ThemeTokens t = ui.theme;
        LinearLayout r = ui.row();
        r.addView(ui.text(label, 13, t.textPrimary), new LinearLayout.LayoutParams(dp(58), -2));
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
        p.addView(r);
        ui.gap(p, 6);
    }

    private SeekBar slider(int min, int max, int cur) {
        SeekBar sb = new SeekBar(activity);
        sb.setMax(max - min);
        sb.setProgress(cur);
        sb.setProgressTintList(ColorStateList.valueOf(ui.theme.accentRed));
        sb.setThumbTintList(ColorStateList.valueOf(ui.theme.accentRed));
        sb.setProgressBackgroundTintList(ColorStateList.valueOf(ui.theme.switchOff));
        return sb;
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
        new AlertDialog.Builder(activity)
                .setTitle("Installed apps · " + labels.length)
                .setItems(labels, (d, i) -> {
                    String pkg = listed.get(labels[i]);
                    EditText alias = new EditText(activity);
                    alias.setSingleLine(true);
                    alias.setHint("Voice alias (English / বাংলা)");
                    alias.setText(prefs.get("app_alias:" + pkg, ""));
                    new AlertDialog.Builder(activity)
                            .setTitle("Voice alias")
                            .setMessage(labels[i])
                            .setView(alias)
                            .setPositiveButton("Save", (dg, w) -> {
                                prefs.set("app_alias:" + pkg, alias.getText().toString().trim());
                                host.onToast("Voice alias saved.");
                            })
                            .setNegativeButton("Cancel", null)
                            .show();
                })
                .setNegativeButton("Close", null)
                .show();
    }

    private void openUrl(String url) {
        try { activity.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url))); }
        catch (Exception e) { host.onToast("No browser available."); }
    }
}
