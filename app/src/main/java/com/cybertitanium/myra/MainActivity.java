package com.cybertitanium.myra;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.media.projection.MediaProjectionManager;
import android.os.*;
import android.text.*;
import android.view.*;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;
import java.util.*;

/**
 * AQEEL AI primary glassmorphism interface matching the reference video across
 * Home, Chat, Triggers, Settings Hub + Subpages, and Listening states.
 * Developed and owned by Akil Akhtar.
 */
public final class MainActivity extends Activity {
    static volatile boolean visible;
    static volatile MainActivity current;
    private static boolean splashShown = false;

    static final int MIC = 10, CAM = 11, PROJECTION = 12, MIC_CLAP = 13, PERMISSIONS = 20, CONTACT_CALL = 21, PICK_PHOTO = 31, CAPTURE_PHOTO = 32, CAPTURE_CAM_PERM = 33;
    static final int TAB_HOME = 0, TAB_CHAT = 1, TAB_TRIGGERS = 2, TAB_SETTINGS = 3;

    final Handler main = new Handler(Looper.getMainLooper());
    Prefs prefs;
    Ui ui;
    TriggerEngine triggers;
    SettingsPanels settingsPanels;

    // Root & chrome
    FrameLayout rootFrame, rootPage, stageHost;
    Ui.BackdropView backdrop;
    LinearLayout headerWrap, headerBar, bottomWrap, composerDock;
    Ui.DynamicMorphingNavDock navDock;
    Ui.AqeelBrandView brandView;
    TextView headerSubtitleTv;
    FrameLayout bellBtn;
    Ui.Icon bellIcon;
    View bellDot;

    // Tab views & Listening overlay
    LinearLayout homeView, chatView, triggersView, listeningView;
    ScrollView triggersScroll;
    View settingsView;
    LinearLayout customTriggersList;

    // Home widgets
    OrbView homeOrb, listenOrb;
    TextView homeGreeting, homeSubtitle, homeStatusPill;
    TextView cardVoiceSub, cardLensSub, cardTriggersSub, cardChatSub;
    TextureView homeCameraPreview, listenCameraPreview;
    FrameLayout homeCameraCard, listenCameraCard;
    TextView homeLensStatus, listenLensStatus;
    Ui.Icon homeLensTorchIcon, listenLensTorchIcon;

    // Listening widgets
    TextView listenTitle, listenSub, listenMuteBtn, listenStopBtn;

    // Chat widgets
    ScrollView chatScroll;
    LinearLayout chatList, chatSearchBox;
    EditText composerInput, chatSearchInput;
    FrameLayout sendBtn, settingsHdrBtn;
    Ui.Icon plusIcon, sendIcon, settingsHdrIcon;
    boolean chatThinking, chatSearchOpen;
    int lastChatCount = -1;
    String lastChatQuery = "";

    // Triggers widgets
    Ui.GlassSwitch swClap, swShake, swNight;
    TextView shakeSubText;

    // Runtime state
    int currentTab = TAB_HOME;
    boolean listeningOverlay = false;
    boolean requestingMic, assistantInvocation, resumed, pendingNightEnable;
    volatile CameraVision camera;
    long lastControlRefresh;

    final Runnable tick = new Runnable() {
        @Override public void run() {
            if (resumed) {
                refresh();
                main.postDelayed(this, 120);
            }
        }
    };

    int dp(float n) { return ui.dp(n); }

    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        prefs = new Prefs(this);
        ui = new Ui(this);
        for (String k : new String[]{"auto_start", "auto_wake", "phone_actions", "direct_touch", "online_search", "sound_enabled", "motion_enabled"}) {
            if (!prefs.p.contains(k)) prefs.set(k, true);
        }
        ProfileStore.migrate(this);
        WakeWords.migrate(this);
        TriggerEngine.initDefaults(prefs);
        AutomationState.initialize(this);
        assistantInvocation = isAssistant(getIntent());

        triggers = new TriggerEngine(this, new TriggerEngine.Listener() {
            @Override public void onClapWake() {
                if (!resumed) return;
                toast("Clap detected · waking AQEEL AI");
                startListeningFlow();
            }
            @Override public void onTorchChanged(boolean on, String message) {
                if (shakeSubText != null) shakeSubText.setText(on ? "Torch ON · shake twice to turn off" : "Condition: 2 shakes → Action: Toggle flashlight");
                toast(message);
            }
        });

        settingsPanels = new SettingsPanels(this, ui, prefs, new SettingsPanels.Host() {
            @Override public void onThemeChanged() { rebuildForTheme(); }
            @Override public void onOrbChanged() {
                applyOrbPreferences(homeOrb);
                applyOrbPreferences(listenOrb);
                onOrbPrefsSync();
            }
            @Override public void onProfileChanged() {
                updateGreeting();
                syncHeaderSubtitle();
            }
            @Override public void onTriggersChanged() {
                triggers.sync(resumed);
                syncTriggerSwitches();
                updateTriggerSummary();
            }
            @Override public void onToggleBuiltInTrigger(String key, boolean enable) {
                toggleBuiltInTrigger(key, enable);
            }
            @Override public void onChatCleared() {
                lastChatCount = -1;
                renderChatMessages();
            }
            @Override public void onOpenCustomTriggers() {
                showTab(TAB_TRIGGERS, true);
            }
            @Override public void onPickProfilePhoto() {
                pickProfilePhoto();
            }
            @Override public void onCaptureProfilePhoto() {
                captureProfilePhoto();
            }
            @Override public void onRequestPermissions(String[] perms, int code) {
                requestPermissions(perms, code);
            }
            @Override public void onToast(String msg) { toast(msg); }
        });

        getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        buildUi();
        applyThemeChrome();
        onOrbPrefsSync();
        if (saved == null) showPearlSplashIfNeeded();
        installBundledWake();
    }

    private void onOrbPrefsSync() {
        if (backdrop != null) {
            backdrop.setMotion(prefs.flag("motion_enabled"));
            backdrop.setBlurRadius(SettingsPanels.blurRadius(prefs));
        }
    }

    private boolean isAssistant(Intent i) {
        return i != null && (Intent.ACTION_ASSIST.equals(i.getAction()) || i.getBooleanExtra("assistant_invocation", false));
    }

    @Override
    protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        setIntent(i);
        if (isAssistant(i)) {
            assistantInvocation = true;
            main.postDelayed(this::startListeningFlow, 150);
        }
    }

    @Override
    public void onBackPressed() {
        if (listeningOverlay) {
            stopListeningFlow();
            return;
        }
        if (currentTab == TAB_SETTINGS && settingsPanels != null && settingsPanels.handleBack()) {
            return;
        }
        if (currentTab != TAB_HOME) {
            showTab(TAB_HOME, true);
            return;
        }
        super.onBackPressed();
    }

    private void applyThemeChrome() {
        ui.refreshTheme();
        Ui.applyEdgeToEdge(this, ui.theme);
        if (backdrop != null) {
            backdrop.setTheme(ui.theme);
            backdrop.setMotion(prefs.flag("motion_enabled"));
            backdrop.setBlurRadius(SettingsPanels.blurRadius(prefs));
        }
    }

    private void buildUi() {
        rootFrame = new FrameLayout(this);
        if (Build.VERSION.SDK_INT >= 29) rootFrame.setForceDarkAllowed(false);
        backdrop = ui.backdrop();
        rootFrame.addView(backdrop, new FrameLayout.LayoutParams(-1, -1));

        rootPage = new FrameLayout(this);
        rootPage.setClipChildren(false);
        rootPage.setClipToPadding(false);
        rootFrame.addView(rootPage, new FrameLayout.LayoutParams(-1, -1));
        setContentView(rootFrame);

        rootPage.setOnApplyWindowInsetsListener((v, insets) -> {
            int left = 0, top = 0, right = 0, bottom = 0;
            boolean imeOpen = false;
            if (Build.VERSION.SDK_INT >= 30) {
                Insets bars = insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                Insets ime = insets.getInsets(WindowInsets.Type.ime());
                imeOpen = ime.bottom > bars.bottom + dp(64);
                left = bars.left;
                top = bars.top;
                right = bars.right;
                bottom = Math.max(bars.bottom, ime.bottom);
            } else {
                left = insets.getSystemWindowInsetLeft();
                top = insets.getSystemWindowInsetTop();
                right = insets.getSystemWindowInsetRight();
                bottom = insets.getSystemWindowInsetBottom();
            }
            v.setPadding(left, 0, right, bottom);
            if (headerWrap != null) {
                headerWrap.setPadding(dp(14), dp(8) + top, dp(14), dp(6));
            }
            if (navDock != null) navDock.setVisibility(imeOpen ? View.GONE : View.VISIBLE);
            if (bottomWrap != null) bottomWrap.setVisibility(imeOpen ? View.GONE : View.VISIBLE);
            if (composerDock != null && composerDock.getLayoutParams() instanceof FrameLayout.LayoutParams) {
                FrameLayout.LayoutParams clp = (FrameLayout.LayoutParams) composerDock.getLayoutParams();
                int nextBottom = dp(imeOpen ? 8 : 126);
                if (clp.bottomMargin != nextBottom) {
                    clp.bottomMargin = nextBottom;
                    composerDock.setLayoutParams(clp);
                }
            }
            if (chatView != null) chatView.setPadding(dp(14), dp(8), dp(14), dp(imeOpen ? 70 : 186));
            return insets;
        });
        rootPage.requestApplyInsets();

        // Strictly clipped below sticky header so scrolled cards NEVER bleed behind status bar or header
        stageHost = new FrameLayout(this);
        stageHost.setClipChildren(true);
        stageHost.setClipToPadding(true);
        FrameLayout.LayoutParams stageLp = new FrameLayout.LayoutParams(-1, -1);
        stageLp.topMargin = dp(68);
        rootPage.addView(stageHost, stageLp);

        homeView = buildHomeView();
        chatView = buildChatView();
        triggersScroll = buildTriggersView();
        settingsView = settingsPanels.buildView();
        listeningView = buildListeningView();

        stageHost.addView(homeView, new FrameLayout.LayoutParams(-1, -1));
        stageHost.addView(chatView, new FrameLayout.LayoutParams(-1, -1));
        stageHost.addView(triggersScroll, new FrameLayout.LayoutParams(-1, -1));
        stageHost.addView(settingsView, new FrameLayout.LayoutParams(-1, -1));
        stageHost.addView(listeningView, new FrameLayout.LayoutParams(-1, -1));

        headerWrap = ui.glassStageVertical();
        headerWrap.setBackground(null);
        Ui.clearShadow(headerWrap);
        headerWrap.setPadding(dp(14), dp(8), dp(14), dp(6));
        headerBar = buildHeader();
        headerWrap.addView(headerBar, new LinearLayout.LayoutParams(-1, -2));
        headerWrap.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or_, ob) -> {
            int hh = v.getHeight();
            if (hh > 0 && stageHost != null && stageHost.getLayoutParams() instanceof FrameLayout.LayoutParams) {
                FrameLayout.LayoutParams slp = (FrameLayout.LayoutParams) stageHost.getLayoutParams();
                if (slp.topMargin != hh) {
                    slp.topMargin = hh;
                    stageHost.setLayoutParams(slp);
                }
            }
        });
        rootPage.addView(headerWrap, new FrameLayout.LayoutParams(-1, -2, Gravity.TOP));

        bottomWrap = ui.vertical();
        bottomWrap.setClipChildren(false);
        bottomWrap.setClipToPadding(false);
        bottomWrap.setBackground(null);
        bottomWrap.setPadding(dp(12), dp(2), dp(12), dp(8));

        navDock = buildBottomNav();
        bottomWrap.addView(navDock, new LinearLayout.LayoutParams(-1, -2));
        rootPage.addView(bottomWrap, new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM));

        composerDock = buildComposer();
        Ui.clearShadow(composerDock);
        FrameLayout.LayoutParams compLp = new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM);
        compLp.leftMargin = dp(14);
        compLp.rightMargin = dp(14);
        compLp.bottomMargin = dp(126);
        rootPage.addView(composerDock, compLp);

        showTab(currentTab, false);
    }

    /** Design #04 Translucent Squircle Dock top header bar. */
    private LinearLayout buildHeader() {
        ThemeTokens t = ui.theme;
        LinearLayout dock = ui.row();
        dock.setBackground(ui.waterDropDrawable(ui.headerSquircleDockDrawable(), 22));
        ui.applyLiquidShadow(dock, 22);
        dock.setPadding(dp(14), dp(10), dp(14), dp(10));

        // Left: 36dp squircle white logo badge (12dp radius)
        FrameLayout logoBadge = new FrameLayout(this);
        GradientDrawable badgeBg = new GradientDrawable();
        badgeBg.setColor(0xFFFFFFFF);
        badgeBg.setCornerRadius(dp(12));
        badgeBg.setStroke(Math.max(1, dp(0.75f)), 0x1E0F172A);
        logoBadge.setBackground(badgeBg);
        logoBadge.setPadding(dp(5), dp(5), dp(5), dp(5));

        ImageView brandLogo = new ImageView(this);
        brandLogo.setImageResource(R.drawable.aqeel_brand_logo);
        brandLogo.setScaleType(ImageView.ScaleType.FIT_CENTER);
        brandLogo.setBackground(null);
        brandLogo.setContentDescription("AQEEL AI Logo");
        logoBadge.addView(brandLogo, new FrameLayout.LayoutParams(-1, -1));
        dock.addView(logoBadge, new LinearLayout.LayoutParams(dp(36), dp(36)));

        View logoGap = new View(this);
        dock.addView(logoGap, new LinearLayout.LayoutParams(dp(10), 1));

        // Left Title Stack: AQEEL AI + active subtitle
        LinearLayout titleStack = ui.vertical();
        TextView titleTv = ui.text("AQEEL AI", 15f, t.textPrimary);
        titleTv.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        titleTv.setLetterSpacing(-0.02f);
        titleTv.setMaxLines(1);
        titleStack.addView(titleTv);

        headerSubtitleTv = ui.text(headerSubtitleText(), 10.5f, t.textSecondary);
        headerSubtitleTv.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        headerSubtitleTv.setMaxLines(1);
        headerSubtitleTv.setVisibility(headerSubtitleText().isEmpty() ? View.GONE : View.VISIBLE);
        titleStack.addView(headerSubtitleTv);
        dock.addView(titleStack, new LinearLayout.LayoutParams(0, -2, 1f));

        int btnBgColor = "obsidian".equals(t.id)
                ? 0x24FFFFFF
                : ThemeTokens.withAlpha(t.primaryAccent, t.light ? 0x1F : 0x28);
        int btnIconColor = t.light ? t.accentBlue : ("obsidian".equals(t.id) ? 0xFFFFFFFF : t.primaryAccent);

        bellBtn = new FrameLayout(this);
        bellBtn.setBackground(ui.waterDropDrawable(ui.shape(btnBgColor, 12, 0), 12));
        Ui.clearShadow(bellBtn);
        Ui.attachPressEffect(bellBtn, prefs.flag("motion_enabled"), 0.94f);
        bellBtn.setClickable(true);
        bellBtn.setFocusable(true);
        bellBtn.setContentDescription("Notifications and Control Center");
        bellBtn.setOnClickListener(v -> showControlNotificationSheet());

        bellIcon = new Ui.Icon(this, "bell", btnIconColor);
        bellBtn.addView(bellIcon, new FrameLayout.LayoutParams(dp(19), dp(19), Gravity.CENTER));

        bellDot = new View(this);
        bellDot.setBackground(ui.shape(t.primaryAccent, 4, 0));
        FrameLayout.LayoutParams dotLp = new FrameLayout.LayoutParams(dp(6), dp(6), Gravity.TOP | Gravity.END);
        dotLp.topMargin = dp(7);
        dotLp.rightMargin = dp(7);
        bellDot.setVisibility(View.GONE);
        bellBtn.addView(bellDot, dotLp);

        dock.addView(bellBtn, new LinearLayout.LayoutParams(dp(36), dp(36)));

        View hdrGap = new View(this);
        dock.addView(hdrGap, new LinearLayout.LayoutParams(dp(8), 1));

        settingsHdrBtn = new FrameLayout(this);
        settingsHdrBtn.setBackground(ui.waterDropDrawable(ui.shape(btnBgColor, 12, 0), 12));
        Ui.clearShadow(settingsHdrBtn);
        Ui.attachPressEffect(settingsHdrBtn, prefs.flag("motion_enabled"), 0.94f);
        settingsHdrBtn.setClickable(true);
        settingsHdrBtn.setFocusable(true);
        settingsHdrBtn.setContentDescription("Open Settings");
        settingsHdrBtn.setOnClickListener(v -> {
            if (currentTab == TAB_SETTINGS && settingsPanels != null) {
                settingsPanels.confirmLeaveIfDirty(() -> settingsPanels.open(SettingsPanels.HUB));
            } else {
                showTab(TAB_SETTINGS, prefs.flag("motion_enabled"));
            }
        });
        settingsHdrIcon = new Ui.Icon(this, "sliders", btnIconColor);
        settingsHdrBtn.addView(settingsHdrIcon, new FrameLayout.LayoutParams(dp(19), dp(19), Gravity.CENTER));
        dock.addView(settingsHdrBtn, new LinearLayout.LayoutParams(dp(36), dp(36)));

        return dock;
    }

    private String headerSubtitleText() {
        String nick = prefs.get("profile_nickname", "").trim();
        String prof = !nick.isEmpty() ? nick : ProfileStore.rawDisplayName(this);
        return prof == null ? "" : prof.trim();
    }

    private void syncHeaderSubtitle() {
        if (headerSubtitleTv == null) return;
        String sub = headerSubtitleText();
        headerSubtitleTv.setText(sub);
        headerSubtitleTv.setVisibility(sub.isEmpty() ? View.GONE : View.VISIBLE);
    }

    private LinearLayout buildHomeView() {
        ThemeTokens t = ui.theme;
        // Locked non-scrolling full-height Home screen fitting cleanly inside one viewport
        LinearLayout container = ui.glassStageVertical();
        container.setGravity(Gravity.CENTER_HORIZONTAL);
        container.setPadding(dp(16), dp(8), dp(16), dp(110));

        View topSpacer = new View(this);
        container.addView(topSpacer, new LinearLayout.LayoutParams(1, 0, 1.0f));

        // Unclipped 188dp-200dp Original Ribbon Orb balanced inside locked non-scrolling Home
        int screenH = getResources().getDisplayMetrics().heightPixels;
        int screenW = getResources().getDisplayMetrics().widthPixels;
        int maxFit = Math.round(screenH * 0.25f);
        int orbBox = Math.max(dp(188), Math.min(dp(200), Math.min(Math.round(screenW * 0.50f), Math.max(dp(188), maxFit))));
        if (screenH < dp(720)) orbBox = Math.max(dp(168), Math.min(orbBox, maxFit));
        homeOrb = new OrbView(this);
        applyOrbPreferences(homeOrb);
        homeOrb.setOnClickListener(v -> startListeningFlow());
        container.addView(homeOrb, new LinearLayout.LayoutParams(orbBox, orbBox));

        homeGreeting = ui.text(ProfileStore.hasDisplayName(this) ? "Hello, " + ProfileStore.displayName(this) + "!" : "Hello!", 24, t.textPrimary);
        homeGreeting.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        homeGreeting.setGravity(Gravity.CENTER);
        container.addView(homeGreeting);

        ui.gap(container, 3);
        homeSubtitle = ui.text("How can I help you today?", 13.5f, t.textSecondary);
        homeSubtitle.setGravity(Gravity.CENTER);
        container.addView(homeSubtitle);

        ui.gap(container, 8);
        homeStatusPill = ui.text(AutomationState.status(this), 11.5f, t.accentBlue);
        homeStatusPill.setGravity(Gravity.CENTER);
        homeStatusPill.setPadding(dp(14), dp(6), dp(14), dp(6));
        homeStatusPill.setMinimumHeight(dp(32));
        homeStatusPill.setBackground(ui.waterDropCard(16));
        ui.applyLiquidShadow(homeStatusPill, 16);
        Ui.attachPressEffect(homeStatusPill, prefs.flag("motion_enabled"));
        homeStatusPill.setClickable(true);
        homeStatusPill.setFocusable(true);
        homeStatusPill.setOnClickListener(v -> controlSetup());
        container.addView(homeStatusPill, new LinearLayout.LayoutParams(-2, -2));

        homeCameraPreview = new TextureView(this);
        homeLensStatus = ui.text("Back Camera · Live", 10.5f, 0xFFFFFFFF);
        homeLensTorchIcon = new Ui.Icon(this, "bolt", 0xFFFFFFFF);
        homeCameraCard = buildNeuralLensFrame(homeCameraPreview, homeLensStatus, homeLensTorchIcon);
        homeCameraCard.setVisibility(View.GONE);
        LinearLayout.LayoutParams camLp = new LinearLayout.LayoutParams(dp(230), dp(144));
        camLp.topMargin = dp(8);
        container.addView(homeCameraCard, camLp);

        View midSpacer = new View(this);
        container.addView(midSpacer, new LinearLayout.LayoutParams(1, 0, 1.0f));

        LinearLayout row1 = ui.row();
        LinearLayout cardVoice = makeFeatureCard("mic", "Voice Mode", "Talk hands free", v -> startListeningFlow());
        cardVoiceSub = (TextView) cardVoice.getTag(R.id.tag_sub);

        LinearLayout cardLens = makeFeatureCard("lens", "Neural Lens", "Object scan", v -> toggleCamera());
        cardLensSub = (TextView) cardLens.getTag(R.id.tag_sub);

        LinearLayout.LayoutParams c1Lp = new LinearLayout.LayoutParams(0, -2, 1f);
        c1Lp.rightMargin = dp(6);
        LinearLayout.LayoutParams c2Lp = new LinearLayout.LayoutParams(0, -2, 1f);
        c2Lp.leftMargin = dp(6);
        row1.addView(cardVoice, c1Lp);
        row1.addView(cardLens, c2Lp);
        container.addView(row1, new LinearLayout.LayoutParams(-1, -2));

        ui.gap(container, 10);

        LinearLayout row2 = ui.row();
        LinearLayout cardTrig = makeFeatureCard("bolt", "Triggers", totalActiveTriggers() + " on", v -> showTab(TAB_TRIGGERS, true));
        cardTriggersSub = (TextView) cardTrig.getTag(R.id.tag_sub);

        LinearLayout cardChat = makeFeatureCard("chat", "Chat", ChatStore.lastSnippet(this), v -> showTab(TAB_CHAT, true));
        cardChatSub = (TextView) cardChat.getTag(R.id.tag_sub);

        LinearLayout.LayoutParams c3Lp = new LinearLayout.LayoutParams(0, -2, 1f);
        c3Lp.rightMargin = dp(6);
        LinearLayout.LayoutParams c4Lp = new LinearLayout.LayoutParams(0, -2, 1f);
        c4Lp.leftMargin = dp(6);
        row2.addView(cardTrig, c3Lp);
        row2.addView(cardChat, c4Lp);
        container.addView(row2, new LinearLayout.LayoutParams(-1, -2));

        View bottomSpacer = new View(this);
        container.addView(bottomSpacer, new LinearLayout.LayoutParams(1, 0, 1.0f));

        return container;
    }

    private LinearLayout makeFeatureCard(String iconType, String title, String sub, View.OnClickListener onClick) {
        ThemeTokens t = ui.theme;
        LinearLayout card = ui.vertical();
        card.setPadding(dp(16), dp(15), dp(15), dp(15));
        ui.applyHomeGlassCard(card, 24);
        Ui.attachPressEffect(card, prefs.flag("motion_enabled"));
        card.setMinimumHeight(dp(86));
        card.setClickable(true);
        card.setFocusable(true);
        card.setOnClickListener(onClick);

        int wellColor = "obsidian".equals(t.id)
                ? 0x22FFFFFF
                : ThemeTokens.withAlpha(t.primaryAccent, t.light ? 0x18 : 0x26);
        int wellRim = t.light ? 0xB8FFFFFF : 0x38FFFFFF;
        Ui.Icon ic = new Ui.Icon(this, iconType, t.textPrimary);
        FrameLayout iconWell = new FrameLayout(this);
        GradientDrawable wellBg = new GradientDrawable();
        wellBg.setShape(GradientDrawable.OVAL);
        wellBg.setColor(wellColor);
        wellBg.setStroke(Math.max(1, dp(0.8f)), wellRim);
        iconWell.setBackground(wellBg);
        iconWell.addView(ic, new FrameLayout.LayoutParams(dp(22), dp(22), Gravity.CENTER));
        card.addView(iconWell, new LinearLayout.LayoutParams(dp(40), dp(40)));
        ui.gap(card, 9);

        TextView tvTitle = ui.text(title, 15.5f, t.textPrimary);
        tvTitle.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        tvTitle.setMaxLines(1);
        tvTitle.setEllipsize(TextUtils.TruncateAt.END);
        card.addView(tvTitle);

        ui.gap(card, 3);
        TextView tvSub = ui.text(sub, 12.5f, t.textSecondary);
        tvSub.setMaxLines(1);
        tvSub.setEllipsize(TextUtils.TruncateAt.END);
        card.addView(tvSub);

        card.setTag(R.id.tag_title, tvTitle);
        card.setTag(R.id.tag_sub, tvSub);
        card.setTag(R.id.tag_icon, ic);
        return card;
    }

    private LinearLayout buildChatView() {
        ThemeTokens t = ui.theme;
        LinearLayout page = ui.glassStageVertical();
        page.setPadding(dp(14), dp(8), dp(14), dp(186));

        LinearLayout titleRow = ui.row();
        TextView title = ui.text("Chat", 25, t.textPrimary);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        titleRow.addView(title, new LinearLayout.LayoutParams(0, -2, 1f));

        FrameLayout searchToggle = new FrameLayout(this);
        ui.applyLiquidCard(searchToggle, 14, true);
        searchToggle.setClickable(true);
        searchToggle.setFocusable(true);
        searchToggle.setContentDescription("Search chat history");
        searchToggle.addView(new Ui.Icon(this, "search", t.textPrimary), new FrameLayout.LayoutParams(dp(20), dp(20), Gravity.CENTER));
        searchToggle.setOnClickListener(v -> {
            chatSearchOpen = !chatSearchOpen;
            if (chatSearchBox != null) chatSearchBox.setVisibility(chatSearchOpen ? View.VISIBLE : View.GONE);
            if (!chatSearchOpen && chatSearchInput != null) {
                chatSearchInput.setText("");
                lastChatQuery = "";
                lastChatCount = -1;
                renderChatMessages();
            }
        });
        titleRow.addView(searchToggle, new LinearLayout.LayoutParams(dp(44), dp(44)));

        View sp0 = new View(this);
        titleRow.addView(sp0, new LinearLayout.LayoutParams(dp(6), 1));

        TextView stopSpeak = ui.text("Stop Audio", 12, t.textPrimary);
        stopSpeak.setGravity(Gravity.CENTER);
        stopSpeak.setMinimumHeight(dp(44));
        stopSpeak.setPadding(dp(12), dp(8), dp(12), dp(8));
        ui.applyLiquidCard(stopSpeak, 14, true);
        stopSpeak.setOnClickListener(v -> VoiceStudio.stop());
        titleRow.addView(stopSpeak);

        View sp = new View(this);
        titleRow.addView(sp, new LinearLayout.LayoutParams(dp(6), 1));

        TextView clearBtn = ui.text("Clear", 12, t.textSecondary);
        clearBtn.setGravity(Gravity.CENTER);
        clearBtn.setMinimumHeight(dp(44));
        clearBtn.setPadding(dp(12), dp(8), dp(12), dp(8));
        ui.applyLiquidCard(clearBtn, 14, true);
        clearBtn.setOnClickListener(v -> ui.showGlassConfirm(
                "Clear chat history?",
                "Removes all saved local chat messages.",
                "Clear", "Cancel",
                () -> {
                    ChatStore.clear(this);
                    lastChatCount = -1;
                    renderChatMessages();
                    toast("Chat history cleared");
                }, null));
        titleRow.addView(clearBtn);
        page.addView(titleRow);

        chatSearchBox = ui.row();
        chatSearchBox.setBackground(ui.glassDetailRow(14));
        chatSearchBox.setPadding(dp(12), dp(4), dp(12), dp(4));
        chatSearchBox.setVisibility(chatSearchOpen ? View.VISIBLE : View.GONE);
        chatSearchInput = new EditText(this);
        chatSearchInput.setBackgroundColor(Color.TRANSPARENT);
        chatSearchInput.setHint("Search conversation history…");
        chatSearchInput.setHintTextColor(t.textMuted);
        chatSearchInput.setTextColor(t.textPrimary);
        chatSearchInput.setTextSize(14);
        chatSearchInput.setSingleLine(true);
        chatSearchInput.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable s) {
                lastChatCount = -1;
                renderChatMessages();
            }
        });
        chatSearchBox.addView(chatSearchInput, new LinearLayout.LayoutParams(0, dp(40), 1f));
        LinearLayout.LayoutParams sbLp = new LinearLayout.LayoutParams(-1, -2);
        sbLp.topMargin = dp(8);
        page.addView(chatSearchBox, sbLp);
        ui.gap(page, 10);

        LinearLayout glassContainer = new LinearLayout(this);
        glassContainer.setOrientation(LinearLayout.VERTICAL);
        ui.applyLiquidCard(glassContainer, 24, false);
        glassContainer.setClipChildren(true);
        glassContainer.setClipToPadding(true);
        final int chatRadiusPx = dp(24);
        glassContainer.setOutlineProvider(new ViewOutlineProvider() {
            @Override public void getOutline(View view, Outline outline) {
                outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), chatRadiusPx);
            }
        });
        glassContainer.setClipToOutline(true);
        glassContainer.setPadding(dp(14), dp(12), dp(14), dp(12));

        chatScroll = new ScrollView(this);
        chatScroll.setVerticalScrollBarEnabled(false);
        chatScroll.setVerticalFadingEdgeEnabled(false);
        chatScroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        chatScroll.setClipChildren(true);
        chatScroll.setClipToPadding(true);
        chatScroll.setPadding(0, dp(2), 0, dp(6));
        chatList = ui.vertical();
        chatList.setClipChildren(true);
        chatList.setClipToPadding(true);
        chatScroll.addView(chatList, new ScrollView.LayoutParams(-1, -2));
        glassContainer.addView(chatScroll, new LinearLayout.LayoutParams(-1, 0, 1f));

        // Quick Suggestion Pills pinned directly above the Chat input bar
        HorizontalScrollView chipScroll = new HorizontalScrollView(this);
        chipScroll.setHorizontalScrollBarEnabled(false);
        chipScroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        LinearLayout chipRow = ui.row();
        String[][] quickPrompts = {
                {"Summarize my day", "Summarize my day"},
                {"Orb styles", "Show Ribbon Orb styles"},
                {"Active triggers", "Check active triggers"}
        };
        for (int i = 0; i < quickPrompts.length; i++) {
            final String prompt = quickPrompts[i][1];
            TextView chip = ui.text(quickPrompts[i][0], 12, t.textPrimary);
            chip.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            chip.setGravity(Gravity.CENTER);
            chip.setPadding(dp(12), dp(7), dp(12), dp(7));
            chip.setMinimumHeight(dp(34));
            chip.setBackground(ui.waterDropDrawable(ui.shape(t.light ? 0x100F172A : 0x16FFFFFF, 999, t.border), 999));
            chip.setClickable(true);
            chip.setFocusable(true);
            Ui.attachPressEffect(chip, prefs.flag("motion_enabled"));
            chip.setOnClickListener(v -> {
                composerInput.setText(prompt);
                sendComposerMessage();
            });
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(-2, -2);
            if (i > 0) clp.leftMargin = dp(8);
            chipRow.addView(chip, clp);
        }
        chipScroll.addView(chipRow);
        LinearLayout.LayoutParams csLp = new LinearLayout.LayoutParams(-1, -2);
        csLp.topMargin = dp(10);
        glassContainer.addView(chipScroll, csLp);

        page.addView(glassContainer, new LinearLayout.LayoutParams(-1, 0, 1f));
        lastChatCount = -1;
        renderChatMessages();
        return page;
    }

    private void renderChatMessages() {
        if (chatList == null) return;
        ThemeTokens t = ui.theme;
        String query = chatSearchInput == null ? "" : chatSearchInput.getText().toString().trim().toLowerCase(Locale.ROOT);
        List<ChatStore.Entry> all = ChatStore.list(this);
        if (all.size() == lastChatCount && query.equals(lastChatQuery) && !chatThinking) return;
        lastChatCount = all.size();
        lastChatQuery = query;
        chatList.removeAllViews();

        java.text.SimpleDateFormat tf = new java.text.SimpleDateFormat("HH:mm", Locale.getDefault());
        int shown = 0;
        for (ChatStore.Entry e : all) {
            if (!query.isEmpty() && !e.text.toLowerCase(Locale.ROOT).contains(query) && !e.tag.toLowerCase(Locale.ROOT).contains(query)) {
                continue;
            }
            shown++;
            LinearLayout row = ui.row();
            row.setGravity(e.fromUser ? Gravity.END : Gravity.START);

            LinearLayout bubble = ui.vertical();
            bubble.setPadding(dp(14), dp(10), dp(14), dp(10));
            bubble.setBackground(e.fromUser ? ui.colorfulGlassCard(18, 1) : ui.glassDetailRow(18));

            TextView msg = ui.text(e.text, 14.5f, t.textPrimary);
            msg.setLineSpacing(dp(2), 1.08f);
            msg.setTextIsSelectable(true);
            bubble.addView(msg);

            String timeStr = e.time > 0 ? tf.format(new Date(e.time)) : "";
            LinearLayout metaRow = ui.row();
            metaRow.setPadding(0, dp(5), 0, 0);
            String labelTxt = e.fromUser ? (timeStr.isEmpty() ? "You" : "You · " + timeStr)
                    : (e.tag.isEmpty() ? "AQEEL" : e.tag) + (timeStr.isEmpty() ? "" : " · " + timeStr);
            TextView tag = ui.text(labelTxt, 10.5f, t.textMuted);
            metaRow.addView(tag, new LinearLayout.LayoutParams(0, -2, 1f));
            if (!e.fromUser) {
                Ui.Icon spk = ui.glyph("speaker", t.textSecondary, () -> VoiceStudio.speak(this, e.text, null));
                metaRow.addView(spk, new LinearLayout.LayoutParams(dp(24), dp(24)));
            }
            bubble.addView(metaRow);

            LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(-2, -2);
            bp.bottomMargin = dp(8);
            msg.setMaxWidth(Math.round(getResources().getDisplayMetrics().widthPixels * 0.74f));
            row.addView(bubble, bp);
            chatList.addView(row, new LinearLayout.LayoutParams(-1, -2));
        }

        if (shown == 0) {
            TextView empty = ui.text(query.isEmpty() ? "Start a conversation by typing or tapping the microphone." : "No messages match “" + query + "”.",
                    13.5f, t.textSecondary);
            empty.setGravity(Gravity.CENTER);
            empty.setPadding(dp(16), dp(24), dp(16), dp(24));
            chatList.addView(empty, new LinearLayout.LayoutParams(-1, -2));
        }

        if (chatThinking) {
            TextView thinking = ui.text("AQEEL is thinking…", 13, t.textSecondary);
            thinking.setPadding(dp(14), dp(9), dp(14), dp(9));
            thinking.setBackground(ui.glassDetailRow(16));
            chatList.addView(thinking, new LinearLayout.LayoutParams(-2, -2));
        }

        if (cardChatSub != null) cardChatSub.setText(ChatStore.lastSnippet(this));
        chatScroll.post(() -> chatScroll.fullScroll(View.FOCUS_DOWN));
    }

    private ScrollView buildTriggersView() {
        ThemeTokens t = ui.theme;
        ScrollView sv = new ScrollView(this);
        sv.setVerticalScrollBarEnabled(false);
        sv.setVerticalFadingEdgeEnabled(false);
        sv.setOverScrollMode(View.OVER_SCROLL_NEVER);
        sv.setClipToPadding(false);
        sv.setClipChildren(false);
        sv.setPadding(0, 0, 0, 0);

        triggersView = ui.glassStageVertical();
        triggersView.setPadding(dp(16), dp(14), dp(16), dp(120));
        sv.addView(triggersView, new ScrollView.LayoutParams(-1, -2));

        LinearLayout titleRow = ui.row();
        TextView title = ui.text("Triggers", 26, t.textPrimary);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        titleRow.addView(title, new LinearLayout.LayoutParams(0, -2, 1f));

        TextView addBtn = ui.text("+ New", 13, t.textPrimary);
        addBtn.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        addBtn.setPadding(dp(16), dp(10), dp(16), dp(10));
        addBtn.setMinimumHeight(dp(44));
        addBtn.setGravity(Gravity.CENTER);
        ui.applyLiquidCard(addBtn, 22, true);
        Ui.attachPressEffect(addBtn, prefs.flag("motion_enabled"));
        addBtn.setOnClickListener(v -> showTriggerEditor(null));
        titleRow.addView(addBtn);
        triggersView.addView(titleRow);
        ui.gap(triggersView, 14);

        // Standalone single frosted glass cards (NO outer nested container border)
        swClap = new Ui.GlassSwitch(this, t, prefs.flag(TriggerEngine.KEY_CLAP));
        triggersView.addView(buildTriggerRow("Clap to wake", null, swClap, v ->
                toggleBuiltInTrigger(TriggerEngine.KEY_CLAP, swClap.isChecked())),
                new LinearLayout.LayoutParams(-1, -2));
        ui.gap(triggersView, 12);

        swShake = new Ui.GlassSwitch(this, t, prefs.flag(TriggerEngine.KEY_SHAKE));
        LinearLayout shakeRow = buildTriggerRow("Shake for torch", null, swShake, v ->
                toggleBuiltInTrigger(TriggerEngine.KEY_SHAKE, swShake.isChecked()));
        shakeSubText = null;
        triggersView.addView(shakeRow, new LinearLayout.LayoutParams(-1, -2));
        ui.gap(triggersView, 12);

        swNight = new Ui.GlassSwitch(this, t, prefs.flag(TriggerEngine.KEY_NIGHT));
        triggersView.addView(buildTriggerRow("Night silence", null, swNight, v ->
                toggleBuiltInTrigger(TriggerEngine.KEY_NIGHT, swNight.isChecked())),
                new LinearLayout.LayoutParams(-1, -2));
        ui.gap(triggersView, 12);

        // Custom Triggers rendered directly as standalone single glass cards (zero double borders)
        customTriggersList = ui.vertical();
        triggersView.addView(customTriggersList, new LinearLayout.LayoutParams(-1, -2));
        renderCustomTriggers();

        return sv;
    }

    private void toggleBuiltInTrigger(String key, boolean enable) {
        prefs.set(TriggerEngine.KEY_USER_TOUCHED, true);
        if (TriggerEngine.KEY_CLAP.equals(key)) {
            if (enable && checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                prefs.set(TriggerEngine.KEY_CLAP, false);
                syncTriggerSwitches();
                updateTriggerSummary();
                requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, MIC_CLAP);
                return;
            }
            prefs.set(TriggerEngine.KEY_CLAP, enable);
            triggers.sync(resumed);
            syncTriggerSwitches();
            updateTriggerSummary();
            toast(enable ? "Clap to wake enabled" : "Clap to wake disabled");
            return;
        }
        if (TriggerEngine.KEY_SHAKE.equals(key)) {
            if (enable && !TriggerEngine.hasFlashHardware(this)) {
                prefs.set(TriggerEngine.KEY_SHAKE, false);
                syncTriggerSwitches();
                updateTriggerSummary();
                toast("Flashlight hardware unavailable on this device");
                return;
            }
            prefs.set(TriggerEngine.KEY_SHAKE, enable);
            triggers.sync(resumed);
            syncTriggerSwitches();
            updateTriggerSummary();
            toast(enable ? "Shake for torch enabled" : "Shake for torch disabled");
            return;
        }
        if (TriggerEngine.KEY_NIGHT.equals(key)) {
            if (enable && !TriggerEngine.hasNightPolicyAccess(this)) {
                prefs.set(TriggerEngine.KEY_NIGHT, false);
                syncTriggerSwitches();
                updateTriggerSummary();
                ui.showGlassConfirm(
                        "Do Not Disturb Access Needed",
                        "Allow AQEEL AI to manage Do Not Disturb so Night silence can mute notifications from 11:00 PM to 7:00 AM.",
                        "Grant Access", "Cancel",
                        () -> {
                            pendingNightEnable = true;
                            try {
                                startActivity(new Intent(android.provider.Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS));
                            } catch (Exception e) {
                                pendingNightEnable = false;
                                toast("Open Do Not Disturb access in Android Settings.");
                            }
                        }, null);
                return;
            }
            prefs.set(TriggerEngine.KEY_NIGHT, enable);
            if (enable) TriggerEngine.scheduleNightSilence(this);
            else TriggerEngine.cancelNightSilence(this);
            syncTriggerSwitches();
            updateTriggerSummary();
            toast(enable ? "Night silence enabled" : "Night silence disabled");
        }
    }

    private void syncTriggerSwitches() {
        if (swClap != null) {
            swClap.setTheme(ui.theme);
            swClap.setChecked(prefs.flag(TriggerEngine.KEY_CLAP), false);
        }
        if (swShake != null) {
            swShake.setTheme(ui.theme);
            swShake.setChecked(prefs.flag(TriggerEngine.KEY_SHAKE), false);
        }
        if (swNight != null) {
            swNight.setTheme(ui.theme);
            swNight.setChecked(prefs.flag(TriggerEngine.KEY_NIGHT), false);
        }
    }

    private void renderCustomTriggers() {
        if (customTriggersList == null) return;
        ThemeTokens t = ui.theme;
        customTriggersList.removeAllViews();

        LinearLayout hdr = ui.row();
        hdr.setPadding(dp(4), 0, dp(4), 0);
        hdr.addView(ui.text("Custom Automations", 15, t.textPrimary), new LinearLayout.LayoutParams(0, -2, 1f));
        customTriggersList.addView(hdr);
        ui.gap(customTriggersList, 10);

        List<CustomTriggerStore.Rule> rules = CustomTriggerStore.list(this);
        if (rules.isEmpty()) {
            LinearLayout createBtn = ui.row();
            createBtn.setGravity(Gravity.CENTER);
            createBtn.setMinimumHeight(dp(54));
            createBtn.setPadding(dp(20), dp(14), dp(20), dp(14));
            createBtn.setClickable(true);
            createBtn.setFocusable(true);

            int startCol = "obsidian".equals(t.id) ? 0xFF2B3544 : t.saveGradStart;
            int endCol = "obsidian".equals(t.id) ? 0xFF1C2430 : t.saveGradEnd;
            int btnTextColor = "obsidian".equals(t.id) ? 0xFFFFFFFF : t.saveText;
            ui.applyAccentGlassButton(createBtn, 20, startCol, endCol);
            Ui.attachPressEffect(createBtn, prefs.flag("motion_enabled"));
            createBtn.setOnClickListener(v -> showTriggerEditor(null));

            Ui.Icon addIc = new Ui.Icon(this, "plus", btnTextColor);
            LinearLayout.LayoutParams icLp = new LinearLayout.LayoutParams(dp(18), dp(18));
            icLp.rightMargin = dp(8);
            createBtn.addView(addIc, icLp);

            TextView btnTv = ui.text("Create Custom Trigger", 15, btnTextColor);
            btnTv.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
            createBtn.addView(btnTv);

            customTriggersList.addView(createBtn, new LinearLayout.LayoutParams(-1, -2));
            return;
        }

        for (CustomTriggerStore.Rule rule : rules) {
            LinearLayout card = ui.vertical();
            ui.applyLiquidCard(card, 22, true);
            card.setPadding(dp(18), dp(18), dp(18), dp(18));
            Ui.attachPressEffect(card, prefs.flag("motion_enabled"));

            LinearLayout top = ui.row();
            LinearLayout words = ui.vertical();
            TextView tvN = ui.text(rule.name.isEmpty() ? rule.phrase : rule.name, 15.5f, t.textPrimary);
            tvN.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            words.addView(tvN);
            ui.gap(words, 3);
            TextView tvRuleSub = ui.text(rule.summary(), 11, t.textMuted);
            tvRuleSub.setAlpha(0.45f);
            tvRuleSub.setSingleLine(true);
            tvRuleSub.setEllipsize(TextUtils.TruncateAt.END);
            words.addView(tvRuleSub);
            top.addView(words, new LinearLayout.LayoutParams(0, -2, 1f));

            Ui.GlassSwitch sw = new Ui.GlassSwitch(this, t, rule.enabled);
            sw.setOnToggleListener(on -> {
                CustomTriggerStore.setEnabled(this, rule.id, on);
                updateTriggerSummary();
            });
            top.addView(sw);
            card.addView(top);
            ui.gap(card, 10);

            LinearLayout actions = ui.row();
            TextView runB = ui.pill("Run", () -> executeCustomRule(rule));
            TextView editB = ui.pill("Edit", () -> showTriggerEditor(rule));
            TextView delB = ui.pill("Delete", () -> {
                CustomTriggerStore.delete(this, rule.id);
                renderCustomTriggers();
                updateTriggerSummary();
            });
            LinearLayout.LayoutParams a1 = new LinearLayout.LayoutParams(0, -2, 1f); a1.rightMargin = dp(6);
            LinearLayout.LayoutParams a2 = new LinearLayout.LayoutParams(0, -2, 1f); a2.rightMargin = dp(6);
            LinearLayout.LayoutParams a3 = new LinearLayout.LayoutParams(0, -2, 1f);
            actions.addView(runB, a1);
            actions.addView(editB, a2);
            actions.addView(delB, a3);
            card.addView(actions);

            customTriggersList.addView(card, new LinearLayout.LayoutParams(-1, -2));
            ui.gap(customTriggersList, 12);
        }
    }

    private void showTriggerEditor(CustomTriggerStore.Rule existing) {
        ThemeTokens t = ui.theme;
        LinearLayout form = ui.vertical();

        EditText nameEt = new EditText(this);
        nameEt.setHint("Trigger name (e.g., Morning News)");
        nameEt.setTextColor(t.textPrimary);
        nameEt.setHintTextColor(t.textMuted);
        nameEt.setTextSize(14);
        nameEt.setPadding(dp(12), dp(10), dp(12), dp(10));
        nameEt.setBackground(ui.glassDetailRow(14));
        nameEt.setText(existing == null ? "" : existing.name);
        form.addView(nameEt);
        ui.gap(form, 8);

        EditText phraseEt = new EditText(this);
        phraseEt.setHint("Condition phrase (e.g., morning news)");
        phraseEt.setTextColor(t.textPrimary);
        phraseEt.setHintTextColor(t.textMuted);
        phraseEt.setTextSize(14);
        phraseEt.setPadding(dp(12), dp(10), dp(12), dp(10));
        phraseEt.setBackground(ui.glassDetailRow(14));
        phraseEt.setText(existing == null ? "" : existing.phrase);
        form.addView(phraseEt);
        ui.gap(form, 8);

        Spinner typeSp = new Spinner(this);
        String[] typeNames = new String[CustomTriggerStore.TYPES.length];
        int selIdx = 0;
        for (int i = 0; i < CustomTriggerStore.TYPES.length; i++) {
            typeNames[i] = CustomTriggerStore.typeLabel(CustomTriggerStore.TYPES[i]);
            if (existing != null && CustomTriggerStore.TYPES[i].equals(existing.actionType)) selIdx = i;
        }
        typeSp.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, typeNames));
        typeSp.setSelection(selIdx);
        form.addView(typeSp);
        ui.gap(form, 8);

        EditText targetEt = new EditText(this);
        targetEt.setHint("Target app, command, or message");
        targetEt.setTextColor(t.textPrimary);
        targetEt.setHintTextColor(t.textMuted);
        targetEt.setTextSize(14);
        targetEt.setPadding(dp(12), dp(10), dp(12), dp(10));
        targetEt.setBackground(ui.glassDetailRow(14));
        targetEt.setText(existing == null ? "" : existing.target);
        form.addView(targetEt);
        ui.gap(form, 8);

        CheckBox confirmCb = new CheckBox(this);
        confirmCb.setText("Require confirmation before running");
        confirmCb.setTextColor(t.textPrimary);
        confirmCb.setChecked(existing == null || existing.requireConfirm);
        form.addView(confirmCb);

        ui.showGlassCustomDialog(
                existing == null ? "New Custom Trigger" : "Edit Trigger",
                null,
                form,
                "Save", d -> {
                    String phrase = phraseEt.getText().toString().trim();
                    String target = targetEt.getText().toString().trim();
                    String type = CustomTriggerStore.TYPES[typeSp.getSelectedItemPosition()];
                    if (phrase.isEmpty()) {
                        toast("Enter a condition phrase.");
                        return false;
                    }
                    if (!CustomTriggerStore.TYPE_TORCH.equals(type) && !CustomTriggerStore.TYPE_BUSY.equals(type) && target.isEmpty()) {
                        toast("Enter a target for this action.");
                        return false;
                    }
                    String id = existing == null ? String.valueOf(System.currentTimeMillis()) : existing.id;
                    String name = nameEt.getText().toString().trim();
                    CustomTriggerStore.upsert(this, new CustomTriggerStore.Rule(
                            id, name.isEmpty() ? phrase : name, phrase, type, target,
                            existing == null || existing.enabled, confirmCb.isChecked()));
                    renderCustomTriggers();
                    updateTriggerSummary();
                    toast("Trigger saved.");
                    return true;
                },
                "Cancel", null);
    }

    private void executeCustomRule(CustomTriggerStore.Rule rule) {
        Runnable run = () -> {
            switch (rule.actionType) {
                case CustomTriggerStore.TYPE_TORCH:
                    triggers.toggleTorch();
                    break;
                case CustomTriggerStore.TYPE_BUSY:
                    toast(BusyMode.enable(this, 30));
                    break;
                case CustomTriggerStore.TYPE_SPEAK:
                    ChatStore.add(this, false, rule.target, "Trigger");
                    renderChatMessages();
                    VoiceStudio.speak(this, rule.target, null);
                    break;
                case CustomTriggerStore.TYPE_OPEN_APP:
                    runDirectWithOptionalConfirm(new DirectCommand("open_app", rule.target), rule.target);
                    break;
                case CustomTriggerStore.TYPE_ASK_AI:
                    composerInput.setText(rule.target);
                    sendComposerMessage();
                    break;
                default:
                    DirectCommand cmd = DirectCommand.parse(rule.target);
                    if (cmd == null) cmd = PhoneActions.bareApp(this, rule.target);
                    if (cmd != null) runDirectWithOptionalConfirm(cmd, rule.target);
                    else toast("Unsupported trigger command: " + rule.target);
                    break;
            }
        };

        if (rule.sensitive()) {
            ui.showGlassConfirm(
                    "Confirm Trigger Action",
                    rule.summary(),
                    "Run", "Cancel",
                    run, null);
        } else {
            run.run();
        }
    }

    private LinearLayout buildTriggerRow(String title, String sub, Ui.GlassSwitch sw, View.OnClickListener afterToggle) {
        ThemeTokens t = ui.theme;
        LinearLayout row = ui.row();
        row.setPadding(dp(18), dp(15), dp(18), dp(15));
        ui.applyLiquidCard(row, 22, true);
        Ui.attachPressEffect(row, prefs.flag("motion_enabled"));
        row.setMinimumHeight(dp(58));
        row.setClickable(true);
        row.setFocusable(true);
        row.setOnClickListener(v -> sw.setChecked(!sw.isChecked(), true));

        TextView tvTitle = ui.text(title, 15.5f, t.textPrimary);
        tvTitle.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        row.addView(tvTitle, new LinearLayout.LayoutParams(0, -2, 1f));

        sw.setOnToggleListener(checked -> afterToggle.onClick(sw));
        row.addView(sw);
        return row;
    }

    private int totalActiveTriggers() {
        return TriggerEngine.activeCount(this) + CustomTriggerStore.enabledCount(this);
    }

    private void updateTriggerSummary() {
        if (cardTriggersSub != null) cardTriggersSub.setText(totalActiveTriggers() + " on");
    }

    private LinearLayout buildListeningView() {
        ThemeTokens t = ui.theme;
        LinearLayout page = ui.glassStageVertical();
        page.setGravity(Gravity.CENTER_HORIZONTAL);
        page.setPadding(dp(16), dp(8), dp(16), dp(8));

        // Centered middle host fills available space so the Orb sits dead-center vertically
        LinearLayout middleHost = ui.vertical();
        middleHost.setGravity(Gravity.CENTER);

        int screenH = getResources().getDisplayMetrics().heightPixels;
        int screenW = getResources().getDisplayMetrics().widthPixels;
        int bigSize = Math.max(dp(176), Math.min(dp(224), Math.min(Math.round(screenW * 0.56f), Math.round(screenH * 0.30f))));
        listenOrb = new OrbView(this);
        applyOrbPreferences(listenOrb);
        middleHost.addView(listenOrb, new LinearLayout.LayoutParams(bigSize, bigSize));

        listenCameraPreview = new TextureView(this);
        listenLensStatus = ui.text("Back Camera · Live", 10.5f, 0xFFFFFFFF);
        listenLensTorchIcon = new Ui.Icon(this, "bolt", 0xFFFFFFFF);
        listenCameraCard = buildNeuralLensFrame(listenCameraPreview, listenLensStatus, listenLensTorchIcon);
        listenCameraCard.setVisibility(View.GONE);
        LinearLayout.LayoutParams camLp = new LinearLayout.LayoutParams(-1, Math.min(dp(188), Math.round(screenH * 0.23f)));
        camLp.leftMargin = dp(12);
        camLp.rightMargin = dp(12);
        camLp.topMargin = dp(10);
        middleHost.addView(listenCameraCard, camLp);

        page.addView(middleHost, new LinearLayout.LayoutParams(-1, 0, 1f));

        LinearLayout card = ui.row();
        card.setPadding(dp(18), dp(16), dp(16), dp(16));
        card.setBackground(ui.glassCard(26));

        LinearLayout words = ui.vertical();
        listenTitle = ui.text("Listening...", 18, t.textPrimary);
        listenTitle.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        words.addView(listenTitle);
        ui.gap(words, 4);
        listenSub = ui.text("Speak naturally or say a command", 13, t.textSecondary);
        listenSub.setMaxLines(3);
        listenSub.setEllipsize(TextUtils.TruncateAt.END);
        words.addView(listenSub);

        ui.gap(words, 8);
        listenMuteBtn = ui.text("Mute Mic", 11.5f, t.textPrimary);
        listenMuteBtn.setPadding(dp(12), dp(7), dp(12), dp(7));
        listenMuteBtn.setBackground(ui.waterDropCard(14));
        Ui.attachPressEffect(listenMuteBtn, prefs.flag("motion_enabled"));
        listenMuteBtn.setVisibility(View.GONE);
        listenMuteBtn.setOnClickListener(v -> {
            MyraService s = MyraService.instance;
            if (s != null && s.live != null) {
                boolean next = !s.live.muted();
                s.live.setMuted(next);
                listenMuteBtn.setText(next ? "Unmute Mic" : "Mute Mic");
            }
        });
        words.addView(listenMuteBtn, new LinearLayout.LayoutParams(-2, -2));

        card.addView(words, new LinearLayout.LayoutParams(0, -2, 1f));

        listenStopBtn = ui.text("Stop", 15, t.chipSelectedText);
        listenStopBtn.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        listenStopBtn.setGravity(Gravity.CENTER);
        listenStopBtn.setMinimumHeight(dp(48));
        listenStopBtn.setPadding(dp(22), dp(12), dp(22), dp(12));
        listenStopBtn.setBackground(ui.waterDropDrawable(ui.shape(t.chipSelectedFill, 24, t.border), 24));
        Ui.attachPressEffect(listenStopBtn, prefs.flag("motion_enabled"));
        listenStopBtn.setClickable(true);
        listenStopBtn.setFocusable(true);
        listenStopBtn.setOnClickListener(v -> stopListeningFlow());
        LinearLayout.LayoutParams stopLp = new LinearLayout.LayoutParams(-2, -2);
        stopLp.leftMargin = dp(12);
        card.addView(listenStopBtn, stopLp);

        LinearLayout.LayoutParams cardLp = new LinearLayout.LayoutParams(-1, -2);
        cardLp.bottomMargin = dp(112);
        page.addView(card, cardLp);

        return page;
    }

    private LinearLayout buildComposer() {
        ThemeTokens t = ui.theme;
        LinearLayout bar = ui.row();
        bar.setBackground(ui.glassComposer(999));
        bar.setPadding(dp(8), dp(4), dp(5), dp(4));

        plusIcon = ui.glyph("plus", t.textPrimary, this::showQuickCommandsSheet);
        bar.addView(plusIcon, new LinearLayout.LayoutParams(dp(40), dp(42)));

        composerInput = new EditText(this);
        composerInput.setBackgroundColor(Color.TRANSPARENT);
        composerInput.setHint("Type a message...");
        composerInput.setHintTextColor(t.textMuted);
        composerInput.setTextColor(t.textPrimary);
        composerInput.setTextSize(14.5f);
        composerInput.setSingleLine(true);
        composerInput.setPadding(dp(4), 0, dp(6), 0);
        composerInput.setImeOptions(EditorInfo.IME_ACTION_SEND);
        composerInput.setOnEditorActionListener((v, id, event) -> {
            if (id == EditorInfo.IME_ACTION_SEND) {
                sendComposerMessage();
                return true;
            }
            return false;
        });
        bar.addView(composerInput, new LinearLayout.LayoutParams(0, dp(42), 1f));

        sendBtn = new FrameLayout(this);
        sendBtn.setBackground(ui.waterDropDrawable(ui.shape(t.sendCircleBg, 19, 0), 19));
        Ui.attachPressEffect(sendBtn, prefs.flag("motion_enabled"));
        sendBtn.setClickable(true);
        sendBtn.setFocusable(true);
        sendBtn.setContentDescription("Send message");
        sendBtn.setOnClickListener(v -> sendComposerMessage());
        sendIcon = new Ui.Icon(this, "send", t.sendCircleIcon);
        sendBtn.addView(sendIcon, new FrameLayout.LayoutParams(dp(20), dp(20), Gravity.CENTER));
        bar.addView(sendBtn, new LinearLayout.LayoutParams(dp(38), dp(38)));

        return bar;
    }

    private Ui.DynamicMorphingNavDock buildBottomNav() {
        return new Ui.DynamicMorphingNavDock(this, ui, prefs.flag("motion_enabled"), activeDockIndex(), dockIdx -> {
            Runnable perform = () -> {
                if (dockIdx == 0) showTab(TAB_HOME, true);
                else if (dockIdx == 1) showTab(TAB_CHAT, true);
                else if (dockIdx == 2) {
                    if (listeningOverlay) stopListeningFlow();
                    else startListeningFlow();
                } else if (dockIdx == 3) showTab(TAB_TRIGGERS, true);
                else if (dockIdx == 4) showTab(TAB_SETTINGS, true);
            };
            if (currentTab == TAB_SETTINGS && dockIdx != 4 && settingsPanels != null) {
                settingsPanels.confirmLeaveIfDirty(perform);
            } else {
                perform.run();
            }
        });
    }

    private int activeDockIndex() {
        if (listeningOverlay) return 2;
        if (currentTab == TAB_HOME) return 0;
        if (currentTab == TAB_CHAT) return 1;
        if (currentTab == TAB_TRIGGERS) return 3;
        if (currentTab == TAB_SETTINGS) return 4;
        return 0;
    }

    private void showTab(int tab, boolean animate) {
        currentTab = tab;
        listeningOverlay = false;
        if (backdrop != null) backdrop.setListening(false);
        if (navDock != null) navDock.setVoiceActive(false);

        boolean useMotion = animate && prefs.flag("motion_enabled");
        View[] panels = {homeView, chatView, triggersScroll, settingsView, listeningView};
        for (int i = 0; i < panels.length; i++) {
            View p = panels[i];
            p.animate().cancel();
            boolean show = (i == tab);
            if (useMotion) {
                if (show) {
                    p.setVisibility(View.VISIBLE);
                    Ui.springEnter(p, true);
                } else if (p.getVisibility() == View.VISIBLE) {
                    p.animate().alpha(0f).setDuration(150).withEndAction(() -> p.setVisibility(View.GONE)).start();
                }
            } else {
                p.setVisibility(show ? View.VISIBLE : View.GONE);
                p.setAlpha(show ? 1f : 0f);
                p.setTranslationY(0f);
                p.setScaleX(1f);
                p.setScaleY(1f);
            }
        }

        composerDock.setVisibility(tab == TAB_CHAT ? View.VISIBLE : View.GONE);
        if (composerInput != null) {
            composerInput.setHint("Message AQEEL AI...");
        }
        syncHeaderSubtitle();
        if (camera != null) camera.attachTextureView(homeCameraPreview);
        if (tab == TAB_CHAT) renderChatMessages();
        if (tab == TAB_TRIGGERS) {
            syncTriggerSwitches();
            renderCustomTriggers();
        }
        if (tab == TAB_SETTINGS && settingsPanels != null) settingsPanels.render();
        updateNavHighlights(animate);
    }

    private void enterListeningView() {
        listeningOverlay = true;
        if (backdrop != null) backdrop.setListening(true);
        if (navDock != null) navDock.setVoiceActive(true);
        composerDock.setVisibility(View.GONE);

        View[] tabs = {homeView, chatView, triggersScroll, settingsView};
        for (View v : tabs) {
            v.animate().cancel();
            if (v.getVisibility() == View.VISIBLE) {
                v.animate().alpha(0f).setDuration(140).withEndAction(() -> v.setVisibility(View.GONE)).start();
            }
        }
        listeningView.setVisibility(View.VISIBLE);
        Ui.springEnter(listeningView, prefs.flag("motion_enabled"));
        if (camera != null) camera.attachTextureView(listenCameraPreview);
        updateNavHighlights(true);
    }

    private void updateNavHighlights() {
        updateNavHighlights(prefs.flag("motion_enabled"));
    }

    private void updateNavHighlights(boolean animate) {
        if (navDock != null) {
            navDock.setActiveTab(activeDockIndex(), animate);
        }
    }

    private void startListeningFlow() {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            if (!requestingMic) {
                requestingMic = true;
                requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, MIC);
            }
            return;
        }
        prefs.set("manual_pause", false);
        enterListeningView();
        triggers.sync(false);
        try {
            startForegroundService(new Intent(this, MyraService.class).setAction(MyraService.START));
        } catch (Exception e) {
            toast("AQEEL AI voice service could not start; keep app open.");
        }
    }

    private void stopListeningFlow() {
        prefs.set("manual_pause", true);
        stopCamera();
        VoiceStudio.stop();
        MyraService s = MyraService.instance;
        if (s != null) s.stopAll();
        showTab(currentTab, true);
        triggers.sync(resumed);
    }

    private void sendComposerMessage() {
        String text = composerInput.getText().toString().trim();
        if (text.isEmpty()) return;
        composerInput.setText("");
        InputMethodManager imm = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
        if (imm != null) imm.hideSoftInputFromWindow(composerInput.getWindowToken(), 0);

        ChatStore.add(this, true, text, "Typed");
        if (currentTab == TAB_HOME) showTab(TAB_CHAT, true);
        else renderChatMessages();

        // -1) Explicit local developer identity intent (never forwarded to cloud services)
        String identityReply = IdentityResponder.match(this, text);
        if (identityReply != null) {
            String badge = (PersonalityMode.MODE_GF.equals(PersonalityMode.activeId(prefs))
                    && !IdentityResponder.isDeveloperQuestion(text))
                    ? PersonalityMode.gfName(prefs) : "Akil AI";
            ChatStore.add(this, false, identityReply, badge);
            renderChatMessages();
            String spokenOut = IdentityResponder.speechReply(this, text);
            if (spokenOut != null && prefs.flag("sound_enabled") && !TriggerEngine.isNightQuietNow(this)) {
                VoiceStudio.speak(this, spokenOut, null);
            }
            return;
        }

        // 0) Check custom triggers first
        CustomTriggerStore.Rule customRule = CustomTriggerStore.match(this, text);
        if (customRule != null) {
            executeCustomRule(customRule);
            return;
        }

        // 1) Local deterministic DirectCommand
        DirectCommand cmd = DirectCommand.parse(text);
        if (cmd == null) cmd = PhoneActions.bareApp(this, text);
        if (cmd != null) {
            runDirectWithOptionalConfirm(cmd, text);
            return;
        }

        // 2) Active Live voice session
        MyraService s = MyraService.instance;
        if (s != null && !s.stopping && s.live != null && s.live.ready()) {
            s.submit(text);
            return;
        }

        // 3) Async Gemini REST text chat
        chatThinking = true;
        renderChatMessages();
        GeminiTextClient.ask(this, text, new GeminiTextClient.Callback() {
            @Override public void onReply(String reply) {
                chatThinking = false;
                String senderLabel = PersonalityMode.MODE_GF.equals(PersonalityMode.activeId(prefs))
                        ? PersonalityMode.gfName(prefs) : "AQEEL";
                ChatStore.add(MainActivity.this, false, reply, senderLabel);
                renderChatMessages();
                if (prefs.flag("sound_enabled") && !TriggerEngine.isNightQuietNow(MainActivity.this)) {
                    VoiceStudio.speak(MainActivity.this, reply, null);
                }
            }
            @Override public void onError(String friendly) {
                chatThinking = false;
                ChatStore.add(MainActivity.this, false, friendly, "Status");
                renderChatMessages();
            }
        });
    }

    private boolean isConsequential(DirectCommand cmd) {
        return cmd != null && Arrays.asList("call", "sms_send", "whatsapp_send", "telegram_send", "messenger_send", "telegram_post", "current_channel_post").contains(cmd.action);
    }

    private void runDirectWithOptionalConfirm(DirectCommand cmd, String rawText) {
        Runnable execute = () -> {
            MyraService s = MyraService.instance;
            if (s != null && !s.stopping) s.submit(rawText);
            chatThinking = true;
            renderChatMessages();
            ControlLane.submit(this, cmd, result -> {
                TouchService.lastResult = result;
                chatThinking = false;
                ChatStore.add(this, false, result, "Action");
                renderChatMessages();
                if (prefs.flag("sound_enabled") && !TriggerEngine.isNightQuietNow(this)
                        && (s == null || s.live == null)) {
                    VoiceStudio.speak(this, result, null);
                }
            });
        };

        if (isConsequential(cmd)) {
            ui.showGlassConfirm(
                    "Confirm Action",
                    "Run " + cmd.action + " for \"" + cmd.label + "\"" + (cmd.message.isEmpty() ? "?" : ": " + cmd.message),
                    "Confirm", "Cancel",
                    execute,
                    () -> {
                        ChatStore.add(this, false, "Action canceled.", "Safety");
                        renderChatMessages();
                    });
        } else {
            execute.run();
        }
    }

    private void refresh() {
        MyraService s = MyraService.instance;
        syncHeaderSubtitle();
        boolean live = s != null && s.live != null;
        boolean ready = live && s.live.ready();
        boolean wake = s != null && s.armed;
        boolean sharing = s != null && s.sharing;
        float micLvl = ready ? s.live.level : 0f;
        float ttsLvl = VoiceStudio.ttsEnergy();

        OrbView.State orbState = OrbView.State.IDLE;
        LiveClient.VoiceTurnState turnState = ready ? s.live.turnState() : LiveClient.VoiceTurnState.IDLE;
        if (chatThinking || (live && !ready) || turnState == LiveClient.VoiceTurnState.THINKING) orbState = OrbView.State.THINKING;
        else if (ttsLvl > 0.05f || turnState == LiveClient.VoiceTurnState.SPEAKING || (s != null && s.state != null && s.state.toLowerCase(Locale.ROOT).contains("speak"))) orbState = OrbView.State.SPEAKING;
        else if (listeningOverlay || ready) orbState = OrbView.State.LISTENING;

        if (homeOrb != null) {
            homeOrb.setTtsEnergy(ttsLvl);
            homeOrb.update(orbState, micLvl, ready ? s.live : null);
        }
        if (listenOrb != null) {
            listenOrb.setTtsEnergy(ttsLvl);
            listenOrb.update(orbState, micLvl, ready ? s.live : null);
        }

        boolean activeVoiceUi = listeningOverlay || ready || orbState == OrbView.State.SPEAKING;
        if (navDock != null) {
            navDock.setVoiceActive(activeVoiceUi);
        }

        if (listeningOverlay && listenTitle != null && listenSub != null) {
            listenTitle.setText(live && !ready ? "Connecting..."
                    : orbState == OrbView.State.THINKING ? "Thinking..."
                    : orbState == OrbView.State.SPEAKING ? "Speaking..." : "Listening...");
            String detail;
            if (s != null && !s.caption.trim().isEmpty()) detail = s.caption.trim();
            else if (s != null && !s.userCaption.trim().isEmpty()) detail = "“" + s.userCaption.trim() + "”";
            else if (s != null && s.state != null && !s.state.isEmpty()) detail = s.state;
            else if (prefs.secret("gemini").isEmpty()) detail = "Local command mode · add Gemini key in Settings for cloud voice";
            else detail = "Speak naturally or tap Stop";
            listenSub.setText(detail);
            if (listenMuteBtn != null) {
                listenMuteBtn.setVisibility(ready ? View.VISIBLE : View.GONE);
                if (ready) listenMuteBtn.setText(s.live.muted() ? "Unmute Mic" : "Mute Mic");
            }
        }

        if (SystemClock.elapsedRealtime() - lastControlRefresh > 950) {
            lastControlRefresh = SystemClock.elapsedRealtime();
            updateGreeting();
            if (homeStatusPill != null) {
                String st = s != null && s.state != null ? s.state : AutomationState.status(this);
                homeStatusPill.setText(st);
                homeStatusPill.setTextColor(AutomationState.ready(this) ? ui.theme.accentGreen : ui.theme.accentBlue);
            }
            if (bellDot != null) {
                bellDot.setVisibility(!ProjectJobs.list(this).isEmpty() || NoticeHub.connected ? View.VISIBLE : View.GONE);
            }
            if (currentTab == TAB_SETTINGS && settingsPanels != null) settingsPanels.refreshLive();
            if (shakeSubText != null) shakeSubText.setText(ShakeTorchService.statusSummary(this));
            updateTriggerSummary();
            renderChatMessages();
        }

        if (cardVoiceSub != null) cardVoiceSub.setText(ready ? "Live active" : wake ? "Wake armed" : "Talk hands free");
        if (cardLensSub != null) cardLensSub.setText(camera != null ? "Lens active · tap to stop" : "Object scan");

        if ((!ready || sharing || (s != null && s.stopCameraRequested)) && camera != null && !listeningOverlay) {
            stopCamera();
        }
    }

    private void toggleCamera() {
        if (camera != null) { stopCamera(); return; }
        MyraService s = MyraService.instance;
        if (s != null && s.sharing) { toast("Stop Screen Share first."); return; }
        ui.showGlassConfirm(
                "Neural Lens (Camera Vision)",
                "Enabling Neural Lens captures camera frames (~1/sec) and sends them to Gemini Live while active. Camera closes when you leave the app.",
                "Enable", "Cancel",
                () -> {
                    if (checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
                        requestPermissions(new String[]{Manifest.permission.CAMERA}, CAM);
                    } else startCamera();
                }, null);
    }

    private FrameLayout buildNeuralLensFrame(TextureView tv, TextView statusTv, Ui.Icon torchIcon) {
        ThemeTokens t = ui.theme;
        FrameLayout card = new FrameLayout(this);
        final int rad = dp(26);
        GradientDrawable frameBg = new GradientDrawable();
        frameBg.setColor(0xFF101828);
        frameBg.setCornerRadius(rad);
        card.setBackground(frameBg);
        card.setClipChildren(true);
        card.setClipToPadding(true);
        card.setOutlineProvider(new ViewOutlineProvider() {
            @Override public void getOutline(View view, Outline outline) {
                outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), rad);
            }
        });
        card.setClipToOutline(true);

        card.addView(tv, new FrameLayout.LayoutParams(-1, -1));
        card.addView(new Ui.LensReticleOverlay(this, t), new FrameLayout.LayoutParams(-1, -1));

        // 1.5dp specular liquid-glass border overlay
        View rimOverlay = new View(this);
        GradientDrawable rim = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{0xD9FFFFFF, ThemeTokens.withAlpha(t.primaryAccent, 0x8C), 0xBFFFFFFF});
        rim.setColor(Color.TRANSPARENT);
        rim.setCornerRadius(rad);
        rim.setStroke(Math.max(2, dp(1.5f)), 0xD8FFFFFF);
        rimOverlay.setBackground(rim);
        card.addView(rimOverlay, new FrameLayout.LayoutParams(-1, -1));

        // Top-left "LIVE LENS" frosted badge
        LinearLayout livePill = ui.row();
        livePill.setPadding(dp(10), dp(5), dp(10), dp(5));
        livePill.setBackground(ui.shape(0x8A0F172A, 999, 0x4DFFFFFF));
        View greenDot = new View(this);
        greenDot.setBackground(ui.shape(0xFF22C55E, 99, 0));
        LinearLayout.LayoutParams dotLp = new LinearLayout.LayoutParams(dp(7), dp(7));
        dotLp.rightMargin = dp(6);
        livePill.addView(greenDot, dotLp);
        TextView liveTxt = ui.text("LIVE LENS", 10f, 0xFFFFFFFF);
        liveTxt.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        liveTxt.setLetterSpacing(0.06f);
        livePill.addView(liveTxt);
        FrameLayout.LayoutParams lpLive = new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.START);
        lpLive.leftMargin = dp(12);
        lpLive.topMargin = dp(12);
        card.addView(livePill, lpLive);

        // Top-right Flip, Torch & Close circular glass controls
        LinearLayout ctrlRow = ui.row();
        ctrlRow.setGravity(Gravity.CENTER_VERTICAL);

        FrameLayout flipBtn = new FrameLayout(this);
        flipBtn.setBackground(ui.shape(0x8A0F172A, 999, 0x4DFFFFFF));
        flipBtn.setClickable(true);
        flipBtn.setFocusable(true);
        flipBtn.setContentDescription("Flip Camera");
        flipBtn.addView(new Ui.Icon(this, "flip", 0xFFFFFFFF), new FrameLayout.LayoutParams(dp(17), dp(17), Gravity.CENTER));
        flipBtn.setOnClickListener(v -> {
            if (camera != null) camera.flipCamera();
        });
        ctrlRow.addView(flipBtn, new LinearLayout.LayoutParams(dp(34), dp(34)));

        View g1 = new View(this);
        ctrlRow.addView(g1, new LinearLayout.LayoutParams(dp(6), 1));

        FrameLayout torchBtn = new FrameLayout(this);
        torchBtn.setBackground(ui.shape(0x8A0F172A, 999, 0x4DFFFFFF));
        torchBtn.setClickable(true);
        torchBtn.setFocusable(true);
        torchBtn.setContentDescription("Toggle Flashlight");
        torchBtn.addView(torchIcon, new FrameLayout.LayoutParams(dp(17), dp(17), Gravity.CENTER));
        torchBtn.setOnClickListener(v -> {
            if (camera != null) camera.toggleTorch();
        });
        ctrlRow.addView(torchBtn, new LinearLayout.LayoutParams(dp(34), dp(34)));

        View g2 = new View(this);
        ctrlRow.addView(g2, new LinearLayout.LayoutParams(dp(6), 1));

        FrameLayout closeBtn = new FrameLayout(this);
        closeBtn.setBackground(ui.shape(0x8A0F172A, 999, 0x4DFFFFFF));
        closeBtn.setClickable(true);
        closeBtn.setFocusable(true);
        closeBtn.setContentDescription("Close Neural Lens");
        closeBtn.addView(new Ui.Icon(this, "close", 0xFFFFFFFF), new FrameLayout.LayoutParams(dp(15), dp(15), Gravity.CENTER));
        closeBtn.setOnClickListener(v -> stopCamera());
        ctrlRow.addView(closeBtn, new LinearLayout.LayoutParams(dp(34), dp(34)));

        FrameLayout.LayoutParams lpCtrl = new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.END);
        lpCtrl.rightMargin = dp(12);
        lpCtrl.topMargin = dp(12);
        card.addView(ctrlRow, lpCtrl);

        // Bottom-center scan status pill
        statusTv.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        statusTv.setPadding(dp(12), dp(5), dp(12), dp(5));
        statusTv.setBackground(ui.shape(0x8A0F172A, 999, 0x4DFFFFFF));
        FrameLayout.LayoutParams lpStat = new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        lpStat.bottomMargin = dp(10);
        card.addView(statusTv, lpStat);

        return card;
    }

    private void startCamera() {
        if (!resumed || camera != null) return;
        if (checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.CAMERA}, CAM);
            return;
        }
        MyraService s = MyraService.instance;
        if (s == null || s.live == null || !s.live.ready()) {
            if (!prefs.secret("gemini").isEmpty()) startListeningFlow();
            else toast("Neural Lens live analysis requires a Gemini API key in Settings → AI & API.");
        }
        if (s != null) s.stopCameraRequested = false;
        if (homeCameraCard != null) homeCameraCard.setVisibility(View.VISIBLE);
        if (listenCameraCard != null) listenCameraCard.setVisibility(View.VISIBLE);
        TextureView activeTv = listeningOverlay ? listenCameraPreview : homeCameraPreview;
        camera = new CameraVision(this, activeTv, new CameraVision.Listener() {
            @Override public void frame(byte[] bytes) {
                MyraService sv = MyraService.instance;
                if (camera != null && sv != null && resumed) {
                    sv.frame(bytes);
                }
            }
            @Override public void onCameraStateChanged(boolean frontFacing, boolean torchOn) {
                main.post(() -> {
                    String label = (frontFacing ? "Front Camera · Live" : "Back Camera · Live") + (torchOn ? " · Torch" : "");
                    if (homeLensStatus != null) homeLensStatus.setText(label);
                    if (listenLensStatus != null) listenLensStatus.setText(label);
                    int tc = torchOn ? 0xFFFACC15 : 0xFFFFFFFF;
                    if (homeLensTorchIcon != null) homeLensTorchIcon.setTint(tc);
                    if (listenLensTorchIcon != null) listenLensTorchIcon.setTint(tc);
                });
            }
            @Override public void error() { main.post(() -> { stopCamera(); toast("Camera could not start."); }); }
        });
    }

    private void stopCamera() {
        CameraVision c = camera;
        camera = null;
        if (c != null) c.close();
        if (homeCameraCard != null) homeCameraCard.setVisibility(View.GONE);
        if (listenCameraCard != null) listenCameraCard.setVisibility(View.GONE);
    }

    private void toggleScreenShare() {
        MyraService s = MyraService.instance;
        if (s == null || s.live == null || !s.live.ready()) { toast("Start Voice Mode first to share screen."); return; }
        if (s.sharing) { s.stopScreen(); return; }
        stopCamera();
        ui.showGlassConfirm(
                "Share Screen",
                "Screen frames will be streamed to Gemini for up to 5 minutes. Avoid banking or password screens.",
                "Continue", "Cancel",
                () -> startActivityForResult(getSystemService(MediaProjectionManager.class).createScreenCaptureIntent(), PROJECTION),
                null);
    }

    private void showControlNotificationSheet() {
        MyraService s = MyraService.instance;
        boolean sharing = s != null && s.sharing;
        boolean muted = s != null && s.live != null && s.live.muted();
        String[] items = {
                (camera != null ? "● Neural Lens ON (tap to stop)" : "○ Neural Lens (Camera Vision)"),
                (sharing ? "● Screen Sharing ON (tap to stop)" : "○ Screen Sharing"),
                (muted ? "○ Microphone Muted (tap to unmute)" : "● Microphone Active (toggle mute)"),
                "Phone Control: " + AutomationState.status(this),
                "Read Opted-in Gmail Notifications",
                "Read All Active Notification Summaries",
                "Background Projects & Workspace",
                "App Access Center",
                "Stop All Listening"
        };
        ui.showGlassMenu("AQEEL Control & Alerts", items, which -> {
            switch (which) {
                case 0: toggleCamera(); break;
                case 1: toggleScreenShare(); break;
                case 2:
                    if (s != null && s.live != null) s.live.setMuted(!s.live.muted());
                    else toast("Start Voice Mode to mute/unmute Live mic.");
                    break;
                case 3: controlSetup(); break;
                case 4: showTextDialog("Gmail Alerts", NoticeHub.summary(this, NoticeHub.GMAIL, true)); break;
                case 5: showTextDialog("Active Notifications", NoticeHub.allSummary(this)); break;
                case 6: startActivity(new Intent(this, BackgroundCenter.class)); break;
                case 7: startActivity(new Intent(this, AppAccessActivity.class)); break;
                case 8: stopListeningFlow(); break;
            }
        }, "Close");
    }

    private void showQuickCommandsSheet() {
        String[] options = {
                "Neural Lens (Object Scan)",
                "Share Screen",
                "New Background Gemini Project",
                "Quick Command: Scroll Down",
                "Quick Command: Open YouTube",
                "Quick Command: Timer 5 minutes",
                "Control Check Test Screen"
        };
        ui.showGlassMenu("Quick Actions & Tools", options, i -> {
            switch (i) {
                case 0: toggleCamera(); break;
                case 1: toggleScreenShare(); break;
                case 2: startActivity(new Intent(this, BackgroundCenter.class)); break;
                case 3: composerInput.setText("scroll down"); sendComposerMessage(); break;
                case 4: composerInput.setText("open YouTube"); sendComposerMessage(); break;
                case 5: composerInput.setText("set a timer for 5 minutes"); sendComposerMessage(); break;
                case 6: startActivity(new Intent(this, AutomationTestActivity.class)); break;
            }
        }, "Cancel");
    }

    private void showTextDialog(String title, String msg) {
        ui.showGlassMessage(title, msg, "Close");
    }

    private void controlSetup() {
        if (AutomationState.ready(this)) {
            startActivity(new Intent(this, AutomationTestActivity.class));
            return;
        }
        ui.showGlassConfirm(
                "Connect Phone Control",
                "Enable AQEEL Direct Commands in Android Accessibility settings for voice/typed scrolling, search, and safe taps in supported apps.",
                "Open Android Settings", "Later",
                () -> {
                    prefs.set("phone_actions", true);
                    prefs.set("direct_touch", true);
                    try { AutomationState.open(this); }
                    catch (Exception e) { toast("Open Accessibility in Android Settings."); }
                }, null);
    }

    private void updateGreeting() {
        String nick = prefs.get("profile_nickname", "").trim();
        String callName = !nick.isEmpty() ? nick : (ProfileStore.hasDisplayName(this) ? ProfileStore.displayName(this) : "");
        if (homeGreeting != null) {
            homeGreeting.setText(!callName.isEmpty() ? "Hello, " + callName + "!" : "Hello!");
        }
        if (brandView != null) {
            brandView.setUserName(callName);
        }
    }

    private void applyOrbPreferences(OrbView orb) {
        if (orb == null) return;
        orb.setTheme(ui.theme);
        orb.setStyle(prefs.orbStyle());
        orb.setSizeScale(getOrbScale());
        orb.setMotionEnabled(prefs.flag("motion_enabled"));
    }

    private float getOrbScale() {
        try { return Float.parseFloat(prefs.get("orb_size", "1.0")); }
        catch (Exception e) { return 1.0f; }
    }

    private void rebuildForTheme() {
        applyThemeChrome();
        int savedTab = currentTab;
        int savedSub = settingsPanels != null ? settingsPanels.currentSubpage : SettingsPanels.HUB;
        buildUi();
        if (settingsPanels != null && savedTab == TAB_SETTINGS) settingsPanels.open(savedSub);
        showTab(savedTab, false);
    }

    /** Displays the Pearl Infinity Loop launch splash once on cold start without delaying assistant invocations. */
    private void showPearlSplashIfNeeded() {
        if (splashShown || assistantInvocation || rootFrame == null) return;
        splashShown = true;

        FrameLayout splash = new FrameLayout(this);
        splash.setClickable(true);
        splash.setFocusable(true);
        GradientDrawable pearlBg = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                new int[]{0xFFF6F8FC, 0xFFEDF2F7}
        );
        splash.setBackground(pearlBg);

        LinearLayout center = new LinearLayout(this);
        center.setOrientation(LinearLayout.VERTICAL);
        center.setGravity(Gravity.CENTER_HORIZONTAL);

        ImageView logo = new ImageView(this);
        logo.setImageResource(R.drawable.aqeel_brand_logo);
        logo.setScaleType(ImageView.ScaleType.FIT_CENTER);
        logo.setContentDescription("AQEEL AI");
        logo.setScaleX(0.92f);
        logo.setScaleY(0.92f);
        center.addView(logo, new LinearLayout.LayoutParams(dp(108), dp(108)));

        TextView title = new TextView(this);
        title.setText("AQEEL AI");
        title.setTextSize(19f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setLetterSpacing(0.14f);
        title.setTextColor(0xFF0F172A);
        LinearLayout.LayoutParams titleLp = new LinearLayout.LayoutParams(-2, -2);
        titleLp.topMargin = dp(16);
        center.addView(title, titleLp);

        splash.addView(center, new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));
        rootFrame.addView(splash, new FrameLayout.LayoutParams(-1, -1));

        logo.animate().scaleX(1f).scaleY(1f).setDuration(320)
                .setInterpolator(new android.view.animation.OvershootInterpolator(1.05f)).start();

        main.postDelayed(() -> splash.animate()
                .alpha(0f)
                .setDuration(280)
                .setInterpolator(new android.view.animation.AccelerateDecelerateInterpolator())
                .withEndAction(() -> {
                    if (rootFrame != null && splash.getParent() == rootFrame) {
                        rootFrame.removeView(splash);
                    }
                })
                .start(), 620);
    }

    private void installBundledWake() {
        if (!prefs.flag("auto_wake")) return;
        if (!WakeModel.ready(this)) WakeModel.begin(this);
    }

    private void toast(String text) { Toast.makeText(this, text, Toast.LENGTH_LONG).show(); }

    private void pickProfilePhoto() {
        try {
            Intent pick;
            if (Build.VERSION.SDK_INT >= 33) {
                pick = new Intent(android.provider.MediaStore.ACTION_PICK_IMAGES);
                pick.setType("image/*");
            } else {
                pick = new Intent(Intent.ACTION_GET_CONTENT).setType("image/*").addCategory(Intent.CATEGORY_OPENABLE);
            }
            startActivityForResult(pick, PICK_PHOTO);
        } catch (Exception e) {
            toast("No photo picker available on this device.");
        }
    }

    private void captureProfilePhoto() {
        if (checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.CAMERA}, CAPTURE_CAM_PERM);
            return;
        }
        try {
            Intent cap = new Intent(android.provider.MediaStore.ACTION_IMAGE_CAPTURE);
            startActivityForResult(cap, CAPTURE_PHOTO);
        } catch (Exception e) {
            toast("No camera app available on this device.");
        }
    }

    @Override
    protected void onActivityResult(int req, int result, Intent data) {
        super.onActivityResult(req, result, data);
        if (req == PICK_PHOTO && result == RESULT_OK && data != null && data.getData() != null) {
            if (ProfileStore.saveAvatarFromUri(this, data.getData())) {
                if (settingsPanels != null) settingsPanels.render();
                toast("Profile photo updated.");
            } else {
                toast("Could not load selected image.");
            }
            return;
        }
        if (req == CAPTURE_PHOTO && result == RESULT_OK && data != null) {
            boolean saved = false;
            if (data.getData() != null) {
                saved = ProfileStore.saveAvatarFromUri(this, data.getData());
            } else if (data.getExtras() != null && data.getExtras().get("data") instanceof Bitmap) {
                Bitmap raw = (Bitmap) data.getExtras().get("data");
                try (java.io.FileOutputStream out = new java.io.FileOutputStream(ProfileStore.avatarFile(this))) {
                    raw.compress(Bitmap.CompressFormat.JPEG, 90, out);
                    saved = true;
                } catch (Exception ignored) {}
            }
            if (saved) {
                if (settingsPanels != null) settingsPanels.render();
                toast("Profile photo updated.");
            } else {
                toast("Could not save captured photo.");
            }
            return;
        }
        if (req == PROJECTION && result == RESULT_OK && data != null) {
            try {
                startForegroundService(new Intent(this, MyraService.class)
                        .setAction(MyraService.SHARE)
                        .putExtra("result", result)
                        .putExtra("data", data));
            } catch (Exception e) { toast("Screen sharing failed"); }
        }
    }

    @Override
    public void onRequestPermissionsResult(int req, String[] names, int[] results) {
        super.onRequestPermissionsResult(req, names, results);
        if (req == MIC) requestingMic = false;
        boolean granted = results.length > 0 && results[0] == PackageManager.PERMISSION_GRANTED;
        if (req == MIC_CLAP) {
            if (granted) {
                prefs.set(TriggerEngine.KEY_USER_TOUCHED, true);
                prefs.set(TriggerEngine.KEY_CLAP, true);
                triggers.sync(resumed);
                toast("Clap to wake enabled");
            } else {
                prefs.set(TriggerEngine.KEY_CLAP, false);
                toast("Microphone permission required for Clap to wake");
            }
            syncTriggerSwitches();
            updateTriggerSummary();
            if (settingsPanels != null && currentTab == TAB_SETTINGS) settingsPanels.render();
            return;
        }
        if (!granted) {
            if (req == CAM) {
                ui.showGlassConfirm(
                        "Grant Camera Permission",
                        "Neural Lens requires camera access to display the live rounded viewfinder.",
                        "Grant Camera Permission", "Cancel",
                        () -> {
                            try {
                                Intent i = new Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                        android.net.Uri.fromParts("package", getPackageName(), null));
                                startActivity(i);
                            } catch (Exception e) {
                                toast("Enable Camera permission in App Settings.");
                            }
                        }, null);
                return;
            }
            toast("Permission is needed for this feature.");
            return;
        }
        if (req == MIC) main.postDelayed(this::startListeningFlow, 250);
        if (req == CAM) main.postDelayed(this::startCamera, 250);
        if (req == CAPTURE_CAM_PERM) main.postDelayed(this::captureProfilePhoto, 200);
    }

    @Override
    protected void onResume() {
        super.onResume();
        resumed = true;
        visible = true;
        current = this;
        if (pendingNightEnable) {
            pendingNightEnable = false;
            if (TriggerEngine.hasNightPolicyAccess(this)) {
                prefs.set(TriggerEngine.KEY_USER_TOUCHED, true);
                prefs.set(TriggerEngine.KEY_NIGHT, true);
                TriggerEngine.scheduleNightSilence(this);
                toast("Night silence enabled");
            } else {
                prefs.set(TriggerEngine.KEY_NIGHT, false);
                toast("Do Not Disturb access not granted");
            }
        } else if (prefs.flag(TriggerEngine.KEY_NIGHT) && TriggerEngine.hasNightPolicyAccess(this)) {
            TriggerEngine.applyNightSilenceNow(this);
        }
        AppCatalog.warm(this);
        installBundledWake();
        triggers.sync(true);
        syncTriggerSwitches();
        syncHeaderSubtitle();
        updateTriggerSummary();
        if (settingsPanels != null && currentTab == TAB_SETTINGS) settingsPanels.render();
        main.removeCallbacks(tick);
        main.post(tick);
        if (assistantInvocation) {
            assistantInvocation = false;
            main.postDelayed(this::startListeningFlow, 350);
        }
    }

    void triggerClapWakeFromService() {
        if (!resumed) return;
        toast("Clap detected · waking AQEEL AI");
        startListeningFlow();
    }

    @Override
    protected void onPause() {
        visible = false;
        resumed = false;
        if (current == this) current = null;
        main.removeCallbacks(tick);
        triggers.stopAll();
        stopCamera();
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        main.removeCallbacksAndMessages(null);
        triggers.stopAll();
        if (settingsPanels != null) settingsPanels.destroy();
        stopCamera();
        super.onDestroy();
    }
}
