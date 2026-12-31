package com.cybertitanium.myra;

import android.Manifest;
import android.app.*;
import android.app.role.RoleManager;
import android.content.*;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.media.projection.MediaProjectionManager;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.service.voice.VoiceInteractionService;
import android.text.*;
import android.view.*;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;
import java.util.*;

/**
 * AQEEL AI primary glassmorphism interface matching the video reference across
 * Home, Chat, Triggers, Settings, and Listening states while preserving all
 * MYRA voice, Gemini Live, Vosk wake, device automation, and assistant features.
 */
public final class MainActivity extends Activity {
    static volatile boolean visible;
    static volatile MainActivity current;

    static final int MIC = 10, CAM = 11, PROJECTION = 12, NOTIF = 14, PERMISSIONS = 20, CONTACT_CALL = 21;
    static final int TAB_HOME = 0, TAB_CHAT = 1, TAB_TRIGGERS = 2, TAB_SETTINGS = 3;

    final Handler main = new Handler(Looper.getMainLooper());
    Prefs prefs;
    Ui ui;
    TriggerEngine triggers;

    // Root & chrome
    FrameLayout rootFrame, stageHost;
    Ui.BackdropView backdrop;
    LinearLayout rootPage, headerBar, composerDock, navDock;
    Ui.AqeelBrandView brandView;
    FrameLayout bellBtn;
    Ui.Icon bellIcon;
    View bellDot;

    // Tab views & Listening overlay
    LinearLayout homeView, chatView, triggersView, listeningView;
    ScrollView triggersScroll, settingsScroll;
    LinearLayout triggersExtra, settingsContent;

    // Home widgets
    OrbView homeOrb, listenOrb;
    TextView homeGreeting, homeSubtitle, homeStatusPill;
    TextView cardVoiceTitle, cardVoiceSub, cardLensTitle, cardLensSub, cardTriggersTitle, cardTriggersSub, cardChatTitle, cardChatSub;
    ImageView homeCameraPreview, listenCameraPreview;
    LinearLayout homeCameraCard;

    // Listening widgets
    TextView listenTitle, listenSub, listenMuteBtn, listenStopBtn;

    // Chat widgets
    ScrollView chatScroll;
    LinearLayout chatList;
    EditText composerInput;
    FrameLayout sendBtn;
    Ui.Icon plusIcon, sendIcon;
    boolean chatThinking;
    int lastChatCount = -1;

    // Triggers widgets
    Ui.GlassSwitch swClap, swShake, swNight;
    TextView clapSubText, shakeSubText, nightSubText;

    // Nav bar widgets
    LinearLayout[] navItems = new LinearLayout[4];
    Ui.Icon[] navIcons = new Ui.Icon[4];
    TextView[] navLabels = new TextView[4];
    FrameLayout micFab;
    View micHalo;
    Ui.Icon micFabIcon;

    // Embedded Settings state
    LiveClient apiProbe;
    TextView apiResult, wakeFile, wakeButton, assistStatus, busyStatus, controlStatus, ttsVoiceLabel;
    TextView speedVal, pitchVal, volVal;
    ProgressBar wakeProgress;
    EditText keyInput, modelInput, voiceInput, langInput, memoryInput, busyReplyInput, busyAllowInput, checkinInput;
    Ui.GlassSwitch swSound, swMotion, swOnline, swAutoStart, swAutoWake, swBootWake, swGreetUnlock, swCheckin, swGreetArm, swPhone, swDirect, swCall, swSend;
    List<VoiceStudio.TtsVoiceInfo> discoveredTts = new ArrayList<>();

    // Runtime state
    int currentTab = TAB_HOME;
    boolean listeningOverlay = false;
    boolean requestingMic, assistantInvocation, resumed;
    volatile CameraVision camera;
    long lastControlRefresh;
    float micPulsePhase = 0f;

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
                if (shakeSubText != null) shakeSubText.setText(on ? "Torch ON · shake twice to turn off" : "Shake the phone twice");
                toast(message);
            }
        });

        getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        buildUi();
        applyThemeChrome();
        installBundledWake();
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

    private void applyThemeChrome() {
        ui.refreshTheme();
        ThemeTokens t = ui.theme;
        getWindow().setStatusBarColor(t.statusBar);
        getWindow().setNavigationBarColor(t.navBar);
        if (Build.VERSION.SDK_INT >= 23) {
            int flags = getWindow().getDecorView().getSystemUiVisibility();
            if (t.light) flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
            else flags &= ~View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
            getWindow().getDecorView().setSystemUiVisibility(flags);
        }
        if (backdrop != null) {
            backdrop.setTheme(t);
            backdrop.setMotion(prefs.flag("motion_enabled"));
        }
    }

    private void buildUi() {
        rootFrame = new FrameLayout(this);
        backdrop = ui.backdrop();
        rootFrame.addView(backdrop, new FrameLayout.LayoutParams(-1, -1));

        rootPage = ui.vertical();
        int hPad = dp(18);
        rootPage.setPadding(hPad, dp(10), hPad, dp(10));
        rootFrame.addView(rootPage, new FrameLayout.LayoutParams(-1, -1));
        setContentView(rootFrame);

        if (Build.VERSION.SDK_INT >= 35) {
            rootPage.setOnApplyWindowInsetsListener((v, insets) -> {
                Insets bars = insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                Insets ime = insets.getInsets(WindowInsets.Type.ime());
                v.setPadding(dp(18) + bars.left, dp(10) + bars.top, dp(18) + bars.right, dp(10) + Math.max(bars.bottom, ime.bottom));
                return insets;
            });
        }

        // Top Header: AQEEL wordmark + notification bell
        headerBar = buildHeader();
        rootPage.addView(headerBar, new LinearLayout.LayoutParams(-1, dp(48)));

        // Stage Host (Home, Chat, Triggers, Settings, Listening overlay)
        stageHost = new FrameLayout(this);
        rootPage.addView(stageHost, new LinearLayout.LayoutParams(-1, 0, 1f));

        homeView = buildHomeView();
        chatView = buildChatView();
        triggersScroll = buildTriggersView();
        settingsScroll = buildSettingsView();
        listeningView = buildListeningView();

        stageHost.addView(homeView, new FrameLayout.LayoutParams(-1, -1));
        stageHost.addView(chatView, new FrameLayout.LayoutParams(-1, -1));
        stageHost.addView(triggersScroll, new FrameLayout.LayoutParams(-1, -1));
        stageHost.addView(settingsScroll, new FrameLayout.LayoutParams(-1, -1));
        stageHost.addView(listeningView, new FrameLayout.LayoutParams(-1, -1));

        // Message Composer Dock (shown on Home & Chat)
        composerDock = buildComposer();
        LinearLayout.LayoutParams compLp = new LinearLayout.LayoutParams(-1, -2);
        compLp.topMargin = dp(8);
        rootPage.addView(composerDock, compLp);

        // Bottom Navigation Dock
        navDock = buildBottomNav();
        LinearLayout.LayoutParams navLp = new LinearLayout.LayoutParams(-1, -2);
        navLp.topMargin = dp(10);
        rootPage.addView(navDock, navLp);

        showTab(currentTab, false);
    }

    private LinearLayout buildHeader() {
        ThemeTokens t = ui.theme;
        LinearLayout top = ui.row();
        brandView = new Ui.AqeelBrandView(this, t);
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(0, dp(40), 1f);
        top.addView(brandView, bp);

        bellBtn = new FrameLayout(this);
        bellBtn.setBackground(ui.glassCard(22));
        bellBtn.setClickable(true);
        bellBtn.setFocusable(true);
        bellBtn.setContentDescription("Notifications and Control Center");
        bellBtn.setOnClickListener(v -> showControlNotificationSheet());

        bellIcon = new Ui.Icon(this, "bell", t.textPrimary);
        bellBtn.addView(bellIcon, new FrameLayout.LayoutParams(dp(44), dp(44), Gravity.CENTER));

        bellDot = new View(this);
        bellDot.setBackground(ui.shape(t.accentRed, 4, 0));
        FrameLayout.LayoutParams dotLp = new FrameLayout.LayoutParams(dp(8), dp(8), Gravity.TOP | Gravity.END);
        dotLp.topMargin = dp(9);
        dotLp.rightMargin = dp(9);
        bellDot.setVisibility(View.GONE);
        bellBtn.addView(bellDot, dotLp);

        top.addView(bellBtn, new LinearLayout.LayoutParams(dp(44), dp(44)));
        return top;
    }

    private LinearLayout buildHomeView() {
        ThemeTokens t = ui.theme;
        LinearLayout container = ui.vertical();
        container.setGravity(Gravity.CENTER_HORIZONTAL);

        // Scroll-safe inner layout for smaller screens
        ScrollView sv = new ScrollView(this);
        sv.setVerticalScrollBarEnabled(false);
        sv.setFillViewport(true);
        LinearLayout inner = ui.vertical();
        inner.setGravity(Gravity.CENTER_HORIZONTAL);
        sv.addView(inner, new ScrollView.LayoutParams(-1, -2));
        container.addView(sv, new LinearLayout.LayoutParams(-1, 0, 1f));

        // Responsive orb size based on viewport height
        int screenH = getResources().getDisplayMetrics().heightPixels;
        int orbBox = Math.max(dp(122), Math.min(dp(168), Math.round(screenH * 0.21f)));
        homeOrb = new OrbView(this);
        applyOrbPreferences(homeOrb);
        homeOrb.setOnClickListener(v -> startListeningFlow());
        LinearLayout.LayoutParams orbLp = new LinearLayout.LayoutParams(orbBox, orbBox);
        orbLp.topMargin = dp(2);
        inner.addView(homeOrb, orbLp);

        homeGreeting = ui.text("Hello!", 26, t.textPrimary);
        homeGreeting.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        homeGreeting.setGravity(Gravity.CENTER);
        inner.addView(homeGreeting);

        ui.gap(inner, 4);
        homeSubtitle = ui.text("How can I help you today?", 14, t.textSecondary);
        homeSubtitle.setGravity(Gravity.CENTER);
        inner.addView(homeSubtitle);

        ui.gap(inner, 8);
        homeStatusPill = ui.text(AutomationState.status(this), 11.5f, t.accentBlue);
        homeStatusPill.setGravity(Gravity.CENTER);
        homeStatusPill.setPadding(dp(12), dp(6), dp(12), dp(6));
        homeStatusPill.setBackground(ui.glassCard(16));
        homeStatusPill.setClickable(true);
        homeStatusPill.setFocusable(true);
        homeStatusPill.setOnClickListener(v -> controlSetup());
        inner.addView(homeStatusPill, new LinearLayout.LayoutParams(-2, -2));

        // Optional Neural Lens live camera preview card (hidden unless camera active)
        homeCameraCard = ui.vertical();
        homeCameraCard.setPadding(dp(8), dp(8), dp(8), dp(8));
        homeCameraCard.setBackground(ui.glassCard(18));
        homeCameraCard.setVisibility(View.GONE);
        homeCameraPreview = new ImageView(this);
        homeCameraPreview.setScaleType(ImageView.ScaleType.CENTER_CROP);
        homeCameraCard.addView(homeCameraPreview, new LinearLayout.LayoutParams(dp(150), dp(92)));
        LinearLayout.LayoutParams camLp = new LinearLayout.LayoutParams(-2, -2);
        camLp.topMargin = dp(8);
        inner.addView(homeCameraCard, camLp);

        ui.gap(inner, 14);

        // 2x2 Frosted Glass Cards matching video
        LinearLayout row1 = ui.row();
        LinearLayout cardVoice = makeFeatureCard("mic", "Voice Mode", "Talk hands free", v -> startListeningFlow());
        cardVoiceTitle = (TextView) cardVoice.getTag(R.id.tag_title);
        cardVoiceSub = (TextView) cardVoice.getTag(R.id.tag_sub);

        LinearLayout cardLens = makeFeatureCard("lens", "Neural Lens", "Object scan", v -> toggleCamera());
        cardLensTitle = (TextView) cardLens.getTag(R.id.tag_title);
        cardLensSub = (TextView) cardLens.getTag(R.id.tag_sub);

        LinearLayout.LayoutParams c1Lp = new LinearLayout.LayoutParams(0, -2, 1f);
        c1Lp.rightMargin = dp(6);
        LinearLayout.LayoutParams c2Lp = new LinearLayout.LayoutParams(0, -2, 1f);
        c2Lp.leftMargin = dp(6);
        row1.addView(cardVoice, c1Lp);
        row1.addView(cardLens, c2Lp);
        inner.addView(row1, new LinearLayout.LayoutParams(-1, -2));

        ui.gap(inner, 12);

        LinearLayout row2 = ui.row();
        LinearLayout cardTrig = makeFeatureCard("bolt", "Triggers", TriggerEngine.activeCount(this) + " on", v -> showTab(TAB_TRIGGERS, true));
        cardTriggersTitle = (TextView) cardTrig.getTag(R.id.tag_title);
        cardTriggersSub = (TextView) cardTrig.getTag(R.id.tag_sub);

        LinearLayout cardChat = makeFeatureCard("chat", "Chat", ChatStore.lastSnippet(this), v -> showTab(TAB_CHAT, true));
        cardChatTitle = (TextView) cardChat.getTag(R.id.tag_title);
        cardChatSub = (TextView) cardChat.getTag(R.id.tag_sub);

        LinearLayout.LayoutParams c3Lp = new LinearLayout.LayoutParams(0, -2, 1f);
        c3Lp.rightMargin = dp(6);
        LinearLayout.LayoutParams c4Lp = new LinearLayout.LayoutParams(0, -2, 1f);
        c4Lp.leftMargin = dp(6);
        row2.addView(cardTrig, c3Lp);
        row2.addView(cardChat, c4Lp);
        inner.addView(row2, new LinearLayout.LayoutParams(-1, -2));

        ui.gap(inner, 6);
        return container;
    }

    private LinearLayout makeFeatureCard(String iconType, String title, String sub, View.OnClickListener onClick) {
        ThemeTokens t = ui.theme;
        LinearLayout card = ui.vertical();
        card.setPadding(dp(15), dp(14), dp(14), dp(15));
        card.setBackground(ui.glassCard(22));
        card.setMinimumHeight(dp(92));
        card.setClickable(true);
        card.setFocusable(true);
        card.setOnClickListener(onClick);

        Ui.Icon ic = new Ui.Icon(this, iconType, t.textPrimary);
        card.addView(ic, new LinearLayout.LayoutParams(dp(22), dp(22)));
        ui.gap(card, 10);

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
        LinearLayout page = ui.vertical();

        LinearLayout titleRow = ui.row();
        TextView title = ui.text("Chat", 26, t.textPrimary);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        titleRow.addView(title, new LinearLayout.LayoutParams(0, -2, 1f));

        TextView speakLast = ui.text("Speak", 12, t.textPrimary);
        speakLast.setPadding(dp(12), dp(7), dp(12), dp(7));
        speakLast.setBackground(ui.glassCard(16));
        speakLast.setOnClickListener(v -> speakLastAssistantReply());
        titleRow.addView(speakLast);

        View sp = new View(this);
        titleRow.addView(sp, new LinearLayout.LayoutParams(dp(6), 1));

        TextView clearBtn = ui.text("Clear", 12, t.textSecondary);
        clearBtn.setPadding(dp(12), dp(7), dp(12), dp(7));
        clearBtn.setBackground(ui.glassCard(16));
        clearBtn.setOnClickListener(v -> {
            ChatStore.clear(this);
            lastChatCount = -1;
            renderChatMessages();
            toast("Chat history cleared");
        });
        titleRow.addView(clearBtn);
        page.addView(titleRow);
        ui.gap(page, 12);

        // Large translucent glass message container matching video 00:02
        LinearLayout glassContainer = ui.vertical();
        glassContainer.setBackground(ui.glassCard(24));
        glassContainer.setPadding(dp(12), dp(12), dp(12), dp(12));

        chatScroll = new ScrollView(this);
        chatScroll.setVerticalScrollBarEnabled(false);
        chatList = ui.vertical();
        chatScroll.addView(chatList, new ScrollView.LayoutParams(-1, -2));
        glassContainer.addView(chatScroll, new LinearLayout.LayoutParams(-1, -1));

        page.addView(glassContainer, new LinearLayout.LayoutParams(-1, 0, 1f));
        renderChatMessages();
        return page;
    }

    private void renderChatMessages() {
        if (chatList == null) return;
        ThemeTokens t = ui.theme;
        List<ChatStore.Entry> entries = ChatStore.list(this);
        if (entries.size() == lastChatCount && !chatThinking) return;
        lastChatCount = entries.size();
        chatList.removeAllViews();

        for (ChatStore.Entry e : entries) {
            LinearLayout row = ui.row();
            row.setGravity(e.fromUser ? Gravity.END : Gravity.START);

            LinearLayout bubble = ui.vertical();
            bubble.setPadding(dp(14), dp(10), dp(14), dp(10));
            if (e.fromUser) {
                bubble.setBackground(ui.shape(t.light ? 0x241A253A : 0x38FFFFFF, 18, t.glassBorderBottom));
            } else {
                bubble.setBackground(ui.shape(t.light ? 0x99FFFFFF : 0x220B1220, 18, t.glassBorderTop));
            }

            TextView msg = ui.text(e.text, 14.5f, t.textPrimary);
            msg.setLineSpacing(dp(2), 1.08f);
            msg.setTextIsSelectable(true);
            bubble.addView(msg);

            if (!e.fromUser) {
                LinearLayout metaRow = ui.row();
                metaRow.setPadding(0, dp(5), 0, 0);
                TextView tag = ui.text(e.tag.isEmpty() ? "AQEEL" : e.tag, 10.5f, t.textMuted);
                metaRow.addView(tag, new LinearLayout.LayoutParams(0, -2, 1f));
                Ui.Icon spk = ui.glyph("speaker", t.textSecondary, () -> VoiceStudio.speak(this, e.text, null));
                metaRow.addView(spk, new LinearLayout.LayoutParams(dp(22), dp(22)));
                bubble.addView(metaRow);
            }

            LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(-2, -2);
            bp.bottomMargin = dp(8);
            int maxW = Math.round(getResources().getDisplayMetrics().widthPixels * 0.74f);
            msg.setMaxWidth(maxW);
            row.addView(bubble, bp);
            chatList.addView(row, new LinearLayout.LayoutParams(-1, -2));
        }

        if (chatThinking) {
            TextView thinking = ui.text("AQEEL is thinking…", 13, t.textSecondary);
            thinking.setPadding(dp(14), dp(9), dp(14), dp(9));
            thinking.setBackground(ui.shape(0x220B1220, 16, t.glassBorderBottom));
            chatList.addView(thinking, new LinearLayout.LayoutParams(-2, -2));
        }

        if (cardChatSub != null) cardChatSub.setText(ChatStore.lastSnippet(this));
        chatScroll.post(() -> chatScroll.fullScroll(View.FOCUS_DOWN));
    }

    private ScrollView buildTriggersView() {
        ThemeTokens t = ui.theme;
        ScrollView sv = new ScrollView(this);
        sv.setVerticalScrollBarEnabled(false);

        triggersView = ui.vertical();
        sv.addView(triggersView, new ScrollView.LayoutParams(-1, -2));

        TextView title = ui.text("Triggers", 26, t.textPrimary);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        triggersView.addView(title);
        ui.gap(triggersView, 14);

        // Glass container wrapping the 3 signature trigger rows from the video (00:03, 00:14)
        LinearLayout glassBox = ui.vertical();
        glassBox.setBackground(ui.glassCard(24));
        glassBox.setPadding(dp(14), dp(14), dp(14), dp(14));

        // 1) Clap to wake
        swClap = new Ui.GlassSwitch(this, t, prefs.flag(TriggerEngine.KEY_CLAP));
        LinearLayout clapRow = buildTriggerRow("Clap to wake", "Two claps open Aqeel", swClap, v -> {
            if (swClap.isChecked() && checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                swClap.setChecked(false, false);
                requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, MIC);
                return;
            }
            prefs.set(TriggerEngine.KEY_CLAP, swClap.isChecked());
            triggers.sync(resumed);
            updateTriggerSummary();
        });
        clapSubText = (TextView) clapRow.getTag(R.id.tag_sub);
        glassBox.addView(clapRow);
        ui.gap(glassBox, 10);

        // 2) Shake for torch
        swShake = new Ui.GlassSwitch(this, t, prefs.flag(TriggerEngine.KEY_SHAKE));
        LinearLayout shakeRow = buildTriggerRow("Shake for torch", "Shake the phone twice", swShake, v -> {
            prefs.set(TriggerEngine.KEY_SHAKE, swShake.isChecked());
            triggers.sync(resumed);
            updateTriggerSummary();
        });
        shakeSubText = (TextView) shakeRow.getTag(R.id.tag_sub);
        glassBox.addView(shakeRow);
        ui.gap(glassBox, 10);

        // 3) Night silence
        swNight = new Ui.GlassSwitch(this, t, prefs.flag(TriggerEngine.KEY_NIGHT));
        LinearLayout nightRow = buildTriggerRow("Night silence", "Quiet after 11 pm", swNight, v -> {
            prefs.set(TriggerEngine.KEY_NIGHT, swNight.isChecked());
            updateTriggerSummary();
        });
        nightSubText = (TextView) nightRow.getTag(R.id.tag_sub);
        glassBox.addView(nightRow);

        triggersView.addView(glassBox, new LinearLayout.LayoutParams(-1, -2));
        ui.gap(triggersView, 14);

        // Functional quick automation & torch controls below
        triggersExtra = ui.vertical();
        triggersExtra.setBackground(ui.glassCard(22));
        triggersExtra.setPadding(dp(14), dp(14), dp(14), dp(14));
        triggersExtra.addView(ui.text("Quick Hardware & Assistant Actions", 14, t.textPrimary));
        ui.gap(triggersExtra, 10);

        LinearLayout quickRow = ui.row();
        TextView torchBtn = ui.pill("Toggle Flashlight", () -> triggers.toggleTorch());
        LinearLayout.LayoutParams q1 = new LinearLayout.LayoutParams(0, -2, 1f);
        q1.rightMargin = dp(6);
        TextView accessBtn = ui.pill("App Access Center", () -> startActivity(new Intent(this, AppAccessActivity.class)));
        LinearLayout.LayoutParams q2 = new LinearLayout.LayoutParams(0, -2, 1f);
        q2.leftMargin = dp(6);
        quickRow.addView(torchBtn, q1);
        quickRow.addView(accessBtn, q2);
        triggersExtra.addView(quickRow);
        ui.gap(triggersExtra, 8);
        triggersExtra.addView(ui.pill("Run Phone Control Check", () -> startActivity(new Intent(this, AutomationTestActivity.class))));
        triggersView.addView(triggersExtra, new LinearLayout.LayoutParams(-1, -2));

        return sv;
    }

    private LinearLayout buildTriggerRow(String title, String sub, Ui.GlassSwitch sw, View.OnClickListener afterToggle) {
        ThemeTokens t = ui.theme;
        LinearLayout row = ui.row();
        row.setPadding(dp(16), dp(14), dp(14), dp(14));
        row.setBackground(ui.glassCard(20));

        LinearLayout words = ui.vertical();
        TextView tvTitle = ui.text(title, 16, t.textPrimary);
        tvTitle.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        words.addView(tvTitle);
        ui.gap(words, 3);
        TextView tvSub = ui.text(sub, 12.5f, t.textSecondary);
        words.addView(tvSub);
        row.addView(words, new LinearLayout.LayoutParams(0, -2, 1f));

        sw.setOnToggleListener(checked -> afterToggle.onClick(sw));
        row.addView(sw);
        row.setTag(R.id.tag_sub, tvSub);
        return row;
    }

    private void updateTriggerSummary() {
        if (cardTriggersSub != null) {
            cardTriggersSub.setText(TriggerEngine.activeCount(this) + " on");
        }
    }

    private ScrollView buildSettingsView() {
        ThemeTokens t = ui.theme;
        ScrollView sv = new ScrollView(this);
        sv.setVerticalScrollBarEnabled(false);

        settingsContent = ui.vertical();
        sv.addView(settingsContent, new ScrollView.LayoutParams(-1, -2));

        TextView title = ui.text("Settings", 26, t.textPrimary);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        settingsContent.addView(title);
        ui.gap(settingsContent, 12);

        // 1. Themes card (Dusk, Pearl, Crimson)
        LinearLayout themesCard = glassSection(settingsContent, "Themes", null);
        LinearLayout themeRow = ui.row();
        String activeTheme = prefs.get("ui_theme", ThemeTokens.DUSK);
        String[] themeNames = {ThemeTokens.DUSK, ThemeTokens.PEARL, ThemeTokens.CRIMSON};
        int[][] themePreviews = {
                {0xFF152238, 0xFFB88864},
                {0xFFE4ECF7, 0xFFF3E2D4},
                {0xFF3A0D19, 0xFF9C202F}
        };
        for (int i = 0; i < themeNames.length; i++) {
            final String name = themeNames[i];
            boolean sel = name.equalsIgnoreCase(activeTheme);
            TextView chip = ui.text(name, 14, i == 1 ? 0xFF141D2E : 0xFFFFFFFF);
            chip.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            chip.setPadding(dp(14), dp(14), dp(14), dp(14));
            GradientDrawable bg = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, themePreviews[i]);
            bg.setCornerRadius(dp(16));
            bg.setStroke(dp(sel ? 2 : 1), sel ? 0xFFFFFFFF : 0x55FFFFFF);
            chip.setBackground(bg);
            chip.setOnClickListener(v -> {
                prefs.set("ui_theme", name);
                rebuildForTheme();
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1f);
            if (i > 0) lp.leftMargin = dp(8);
            themeRow.addView(chip, lp);
        }
        themesCard.addView(themeRow);

        // 2. Orb style & Size slider card
        LinearLayout orbCard = glassSection(settingsContent, "Orb", null);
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
                    applyOrbPreferences(homeOrb);
                    applyOrbPreferences(listenOrb);
                    rebuildSettingsChips();
                });
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1f);
                if (c > 0) lp.leftMargin = dp(8);
                orbRow.addView(chip, lp);
            }
            orbCard.addView(orbRow, new LinearLayout.LayoutParams(-1, -2));
            ui.gap(orbCard, 8);
        }

        LinearLayout sizeRow = ui.row();
        sizeRow.addView(ui.text("Size", 14, t.textPrimary));
        SeekBar sizeBar = styledSlider(0, 70, Math.round((getOrbScale() - 0.65f) * 100f));
        sizeBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar sb, int progress, boolean fromUser) {
                if (!fromUser) return;
                float scale = 0.65f + (progress / 100f);
                prefs.set("orb_size", String.format(Locale.US, "%.2f", scale));
                applyOrbPreferences(homeOrb);
                applyOrbPreferences(listenOrb);
            }
            @Override public void onStartTrackingTouch(SeekBar sb) {}
            @Override public void onStopTrackingTouch(SeekBar sb) {}
        });
        LinearLayout.LayoutParams sbLp = new LinearLayout.LayoutParams(0, -2, 1f);
        sbLp.leftMargin = dp(12);
        sizeRow.addView(sizeBar, sbLp);
        orbCard.addView(sizeRow);

        // 3. Sound & Motion toggles
        LinearLayout soundRow = ui.row();
        soundRow.setPadding(dp(16), dp(13), dp(14), dp(13));
        soundRow.setBackground(ui.glassCard(20));
        TextView soundLbl = ui.text("Sound", 16, t.textPrimary);
        soundLbl.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        soundRow.addView(soundLbl, new LinearLayout.LayoutParams(0, -2, 1f));
        swSound = new Ui.GlassSwitch(this, t, prefs.flag("sound_enabled"));
        swSound.setOnToggleListener(on -> {
            prefs.set("sound_enabled", on);
            if (!on) VoiceStudio.stop();
        });
        soundRow.addView(swSound);
        settingsContent.addView(soundRow, new LinearLayout.LayoutParams(-1, -2));
        ui.gap(settingsContent, 10);

        LinearLayout motionRow = ui.row();
        motionRow.setPadding(dp(16), dp(13), dp(14), dp(13));
        motionRow.setBackground(ui.glassCard(20));
        TextView motionLbl = ui.text("Motion", 16, t.textPrimary);
        motionLbl.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        motionRow.addView(motionLbl, new LinearLayout.LayoutParams(0, -2, 1f));
        swMotion = new Ui.GlassSwitch(this, t, prefs.flag("motion_enabled"));
        swMotion.setOnToggleListener(on -> {
            prefs.set("motion_enabled", on);
            if (homeOrb != null) homeOrb.setMotionEnabled(on);
            if (listenOrb != null) listenOrb.setMotionEnabled(on);
            if (backdrop != null) backdrop.setMotion(on);
        });
        motionRow.addView(swMotion);
        settingsContent.addView(motionRow, new LinearLayout.LayoutParams(-1, -2));
        ui.gap(settingsContent, 12);

        // 4. Voice Studio (Natural Adult Female Voices, Preview, Speed, Pitch, Volume)
        LinearLayout voiceCard = glassSection(settingsContent, "Voice Studio", "Natural adult female voices, language, preview, speed, pitch & volume.");
        String currentVoice = prefs.get("voice", "Aoede");
        LinearLayout gvRow1 = ui.row();
        LinearLayout gvRow2 = ui.row();
        for (int i = 0; i < VoiceStudio.GEMINI_VOICES.length; i++) {
            final VoiceStudio.GeminiVoice gv = VoiceStudio.GEMINI_VOICES[i];
            boolean sel = gv.name.equalsIgnoreCase(currentVoice);
            String label = gv.female ? gv.name + " ♀" : gv.name;
            TextView chip = ui.text(label, 12, sel ? t.chipSelectedText : t.textPrimary);
            chip.setGravity(Gravity.CENTER);
            chip.setPadding(dp(6), dp(9), dp(6), dp(9));
            chip.setBackground(ui.shape(sel ? t.chipSelectedFill : t.chipFill, 16, sel ? 0 : t.glassBorderBottom));
            chip.setOnClickListener(v -> {
                prefs.set("voice", gv.name);
                if (voiceInput != null) voiceInput.setText(gv.name);
                toast(gv.name + " (" + gv.role + ")");
                rebuildSettingsChips();
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1f);
            if (i % 4 > 0) lp.leftMargin = dp(6);
            (i < 4 ? gvRow1 : gvRow2).addView(chip, lp);
        }
        voiceCard.addView(gvRow1);
        ui.gap(voiceCard, 6);
        voiceCard.addView(gvRow2);
        ui.gap(voiceCard, 10);

        // Language chips
        LinearLayout langRow = ui.row();
        String[][] langs = {{"English", "en"}, {"বাংলা", "bn"}, {"Hindi", "hi"}, {"Hinglish", "hi-Latn"}};
        String curLang = prefs.get("language", "en");
        for (int i = 0; i < langs.length; i++) {
            final String code = langs[i][1];
            boolean sel = curLang.equalsIgnoreCase(code);
            TextView chip = ui.text(langs[i][0], 12, sel ? t.chipSelectedText : t.textPrimary);
            chip.setGravity(Gravity.CENTER);
            chip.setPadding(dp(6), dp(8), dp(6), dp(8));
            chip.setBackground(ui.shape(sel ? t.chipSelectedFill : t.chipFill, 14, sel ? 0 : t.glassBorderBottom));
            chip.setOnClickListener(v -> {
                prefs.set("language", code);
                if (langInput != null) langInput.setText(code);
                refreshTtsVoiceDiscovery();
                rebuildSettingsChips();
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1f);
            if (i > 0) lp.leftMargin = dp(6);
            langRow.addView(chip, lp);
        }
        voiceCard.addView(langRow);
        ui.gap(voiceCard, 10);

        ttsVoiceLabel = ui.text("Offline TTS voice: scanning device…", 12, t.textSecondary);
        voiceCard.addView(ttsVoiceLabel);
        ui.gap(voiceCard, 6);
        voiceCard.addView(ui.pill("Choose Local / Adult Female TTS Voice", this::showTtsVoicePicker));
        ui.gap(voiceCard, 10);

        // Speed, Pitch, Volume sliders
        speedVal = addVoiceSlider(voiceCard, "Speed", 50, 200, Math.round(VoiceStudio.speed(prefs) * 100f), p -> {
            float v = p / 100f;
            prefs.set("tts_speed", String.format(Locale.US, "%.2f", v));
            speedVal.setText(String.format(Locale.US, "%.2fx", v));
        });
        speedVal.setText(String.format(Locale.US, "%.2fx", VoiceStudio.speed(prefs)));

        pitchVal = addVoiceSlider(voiceCard, "Pitch", 60, 150, Math.round(VoiceStudio.pitch(prefs) * 100f), p -> {
            float v = p / 100f;
            prefs.set("tts_pitch", String.format(Locale.US, "%.2f", v));
            pitchVal.setText(String.format(Locale.US, "%.2fx", v));
        });
        pitchVal.setText(String.format(Locale.US, "%.2fx", VoiceStudio.pitch(prefs)));

        volVal = addVoiceSlider(voiceCard, "Volume", 0, 100, Math.round(VoiceStudio.volume(prefs) * 100f), p -> {
            float v = p / 100f;
            prefs.set("tts_volume", String.format(Locale.US, "%.2f", v));
            volVal.setText(p + "%");
        });
        volVal.setText(Math.round(VoiceStudio.volume(prefs) * 100f) + "%");

        ui.gap(voiceCard, 8);
        voiceCard.addView(ui.pill("Preview Voice Sample", () -> {
            toast("Playing voice preview…");
            VoiceStudio.preview(this, null);
        }));

        // 5. Gemini Live API & Intelligence
        LinearLayout apiCard = glassSection(settingsContent, "Gemini Live & API", "Stored encrypted via Android Keystore. Never embedded in APK.");
        keyInput = glassField(apiCard, "GEMINI API KEY", prefs.secret("gemini"), "Paste your Google AI Studio key", true);
        apiCard.addView(ui.pill("Get API key ↗", () -> openLink("https://aistudio.google.com/apikey")));
        ui.gap(apiCard, 8);
        modelInput = glassField(apiCard, "LIVE MODEL", prefs.get("model", "gemini-live-1"), "gemini-live-1", false);
        voiceInput = glassField(apiCard, "LIVE VOICE NAME", prefs.get("voice", "Aoede"), "Aoede / Kore / Zephyr / Leda", false);
        langInput = glassField(apiCard, "LANGUAGE", prefs.get("language", "en"), "en / bn / hi / hi-Latn", false);
        apiResult = ui.text(prefs.get("last_api_error", "Test connection & native audio response."), 12.5f, t.accentBlue);
        apiCard.addView(apiResult);
        ui.gap(apiCard, 8);
        apiCard.addView(ui.pill("Test API & native voice", this::testApi));
        ui.gap(apiCard, 8);
        swOnline = inlineSwitch(apiCard, "Live online search", "Uses Gemini Google Search; quota applies.", "online_search", true);

        // 6. Offline Wake & Proactive
        LinearLayout wakeCard = glassSection(settingsContent, "Offline Wake & Proactive", "Bundled Vosk English wake model (~40 MB).");
        swAutoStart = inlineSwitch(wakeCard, "Speak when AQEEL opens", "Starts a voice session after permission setup.", "auto_start", true);
        swAutoWake = inlineSwitch(wakeCard, "Listen for “Aqeel” / “Myra”", "Returns to local wake detection.", "auto_wake", true);
        swBootWake = inlineSwitch(wakeCard, "Re-arm after phone restart", "Taps notification on Android 11+.", "boot_wake", false);
        swGreetUnlock = inlineSwitch(wakeCard, "Greet when you unlock", "Respects Night silence.", "greet_unlock", true);
        swCheckin = inlineSwitch(wakeCard, "Proactive work check-ins", "At chosen interval while armed.", "checkin", true);
        swGreetArm = inlineSwitch(wakeCard, "Speak first when activated", "Greets and asks what is needed.", "greet_on_arm", true);
        checkinInput = glassField(wakeCard, "CHECK-IN MINUTES", prefs.get("checkin_minutes", "5"), "5–60", false);
        checkinInput.setInputType(InputType.TYPE_CLASS_NUMBER);

        wakeFile = ui.text(WakeModel.status(this), 12.5f, t.accentBlue);
        wakeCard.addView(wakeFile);
        ui.gap(wakeCard, 6);
        wakeProgress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        wakeProgress.setMax(100);
        wakeProgress.setProgressTintList(ColorStateList.valueOf(t.accentRed));
        wakeCard.addView(wakeProgress, new LinearLayout.LayoutParams(-1, dp(7)));
        ui.gap(wakeCard, 8);
        wakeButton = ui.pill("Install / verify bundled wake model", this::installWakeFromSettings);
        wakeCard.addView(wakeButton);
        ui.gap(wakeCard, 8);
        wakeCard.addView(ui.pill("Android battery optimization settings", () -> {
            try { startActivity(new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)); }
            catch (Exception e) { startActivity(new Intent(Settings.ACTION_SETTINGS)); }
        }));

        // 7. Device Control, Permissions, Calls & Privacy
        LinearLayout deviceCard = glassSection(settingsContent, "Phone Control & Permissions", "Explicit user-authorized actions across apps.");
        controlStatus = ui.text(AutomationState.status(this), 12.5f, t.accentBlue);
        deviceCard.addView(controlStatus);
        ui.gap(deviceCard, 6);
        assistStatus = ui.text("Default assistant", 12.5f, t.accentBlue);
        deviceCard.addView(assistStatus);
        ui.gap(deviceCard, 8);
        swPhone = inlineSwitch(deviceCard, "Direct app commands", "Launch apps, search, volume, torch, alarms.", "phone_actions", true);
        swDirect = inlineSwitch(deviceCard, "Direct screen commands", "Scroll, navigation, safe text fields.", "direct_touch", true);
        swCall = inlineSwitch(deviceCard, "Direct phone calls", "Explicit contact or phone number.", "direct_call", false);
        swSend = inlineSwitch(deviceCard, "Explicit chat voice send", "Verified Send in supported visible chats.", "voice_send", false);

        addPillList(deviceCard, new String[]{
                "Choose AQEEL as default assistant",
                "Enable Android Accessibility",
                "Run real control check",
                "App access center",
                "Background access & projects",
                "Installed apps & voice aliases",
                "Grant Mic & Notification permissions",
                "Grant Contacts, Calls & SMS",
                "Media playback & notification listener",
                "Enable / Select AQEEL Voice Keyboard"
        }, new Runnable[]{
                this::chooseDefaultAssistant,
                () -> AutomationState.open(this),
                () -> startActivity(new Intent(this, AutomationTestActivity.class)),
                () -> startActivity(new Intent(this, AppAccessActivity.class)),
                () -> startActivity(new Intent(this, BackgroundCenter.class)),
                this::showInstalledAppsDialog,
                this::requestBasicPermissions,
                () -> requestPermissions(new String[]{
                        Manifest.permission.READ_CONTACTS, Manifest.permission.CALL_PHONE,
                        Manifest.permission.READ_PHONE_STATE, Manifest.permission.ANSWER_PHONE_CALLS,
                        Manifest.permission.SEND_SMS
                }, CONTACT_CALL),
                () -> startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)),
                () -> {
                    try { startActivity(new Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)); }
                    catch (Exception ignored) {}
                }
        });

        // 8. Call Screening & Busy Mode
        LinearLayout callCard = glassSection(settingsContent, "Call Assistant & Busy Mode", "Silence calls while busy; no speech injected into SIM calls.");
        busyStatus = ui.text(BusyMode.summary(this), 12.5f, t.accentBlue);
        callCard.addView(busyStatus);
        ui.gap(callCard, 8);
        callCard.addView(ui.pill("Choose AQEEL as call screening app", this::chooseCallRole));
        ui.gap(callCard, 8);
        busyReplyInput = glassField(callCard, "BUSY SMS DRAFT", prefs.get("busy_reply", BusyMode.DEFAULT_REPLY), "Your reply", false);
        busyAllowInput = glassField(callCard, "ALLOWLIST NUMBERS", prefs.get("busy_allow", ""), "Comma-separated numbers with country code", false);
        LinearLayout busyRow = ui.row();
        TextView b30 = ui.pill("Busy 30m", () -> { saveSettingsQuiet(); toast(BusyMode.enable(this, 30)); busyStatus.setText(BusyMode.summary(this)); });
        TextView b60 = ui.pill("Busy 60m", () -> { saveSettingsQuiet(); toast(BusyMode.enable(this, 60)); busyStatus.setText(BusyMode.summary(this)); });
        TextView bOff = ui.pill("Off", () -> { toast(BusyMode.disable(this)); busyStatus.setText(BusyMode.summary(this)); });
        LinearLayout.LayoutParams bp1 = new LinearLayout.LayoutParams(0, -2, 1f); bp1.rightMargin = dp(5);
        LinearLayout.LayoutParams bp2 = new LinearLayout.LayoutParams(0, -2, 1f); bp2.rightMargin = dp(5);
        LinearLayout.LayoutParams bp3 = new LinearLayout.LayoutParams(0, -2, 1f);
        busyRow.addView(b30, bp1); busyRow.addView(b60, bp2); busyRow.addView(bOff, bp3);
        callCard.addView(busyRow);

        // 9. Personalization, Privacy & Save
        LinearLayout privacyCard = glassSection(settingsContent, "Memory, Privacy & Save", "Minimal local storage. You control deletion and API keys.");
        memoryInput = glassField(privacyCard, "ABOUT YOU", prefs.get("memory", ""), "Work preferences (no private secrets)", false);
        memoryInput.setSingleLine(false);
        memoryInput.setMinLines(2);

        TextView saveBtn = ui.text("Save & Apply Settings", 15, 0xFFFFFFFF);
        saveBtn.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        saveBtn.setGravity(Gravity.CENTER);
        saveBtn.setBackground(ui.gradient(new int[]{0xFFFF5247, 0xFFD91E18}, 20, 0x66FFFFFF));
        saveBtn.setOnClickListener(v -> {
            if (saveSettings()) toast("AQEEL AI settings saved.");
        });
        privacyCard.addView(saveBtn, new LinearLayout.LayoutParams(-1, dp(48)));
        ui.gap(privacyCard, 8);

        LinearLayout privRow = ui.row();
        TextView clrChat = ui.pill("Delete Chat History", () -> {
            ChatStore.clear(this); lastChatCount = -1; renderChatMessages(); toast("Chat history deleted.");
        });
        TextView clrKey = ui.pill("Reset API Key", () -> {
            try { prefs.secret("gemini", ""); } catch (Exception ignored) {}
            if (keyInput != null) keyInput.setText("");
            toast("API key removed from Keystore.");
        });
        LinearLayout.LayoutParams pr1 = new LinearLayout.LayoutParams(0, -2, 1f); pr1.rightMargin = dp(6);
        LinearLayout.LayoutParams pr2 = new LinearLayout.LayoutParams(0, -2, 1f); pr2.leftMargin = dp(6);
        privRow.addView(clrChat, pr1);
        privRow.addView(clrKey, pr2);
        privacyCard.addView(privRow);
        ui.gap(privacyCard, 8);
        privacyCard.addView(ui.pill("Open-Source & Attribution Notices", this::showNoticesDialog));

        refreshTtsVoiceDiscovery();
        return sv;
    }

    private LinearLayout buildListeningView() {
        ThemeTokens t = ui.theme;
        LinearLayout page = ui.vertical();
        page.setGravity(Gravity.CENTER_HORIZONTAL);

        // Enlarged glowing AI orb (video frames 00:07, 00:11)
        int screenH = getResources().getDisplayMetrics().heightPixels;
        int bigSize = Math.max(dp(196), Math.min(dp(260), Math.round(screenH * 0.34f)));
        listenOrb = new OrbView(this);
        applyOrbPreferences(listenOrb);
        LinearLayout.LayoutParams orbLp = new LinearLayout.LayoutParams(bigSize, bigSize);
        orbLp.topMargin = dp(12);
        page.addView(listenOrb, orbLp);

        listenCameraPreview = new ImageView(this);
        listenCameraPreview.setScaleType(ImageView.ScaleType.CENTER_CROP);
        listenCameraPreview.setVisibility(View.GONE);
        LinearLayout.LayoutParams camLp = new LinearLayout.LayoutParams(dp(140), dp(86));
        camLp.topMargin = dp(6);
        page.addView(listenCameraPreview, camLp);

        View spacer = new View(this);
        page.addView(spacer, new LinearLayout.LayoutParams(1, 0, 1f));

        // Frosted glass Listening status card + white Stop pill (video frames 00:07, 00:08)
        LinearLayout card = ui.row();
        card.setPadding(dp(18), dp(18), dp(16), dp(18));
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
        listenMuteBtn.setPadding(dp(10), dp(5), dp(10), dp(5));
        listenMuteBtn.setBackground(ui.glassCard(14));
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

        listenStopBtn = ui.text("Stop", 15, 0xFF141B29);
        listenStopBtn.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        listenStopBtn.setGravity(Gravity.CENTER);
        listenStopBtn.setPadding(dp(22), dp(12), dp(22), dp(12));
        listenStopBtn.setBackground(ui.shape(0xFFF6F8FC, 24, 0));
        listenStopBtn.setClickable(true);
        listenStopBtn.setFocusable(true);
        listenStopBtn.setOnClickListener(v -> stopListeningFlow());
        LinearLayout.LayoutParams stopLp = new LinearLayout.LayoutParams(-2, -2);
        stopLp.leftMargin = dp(12);
        card.addView(listenStopBtn, stopLp);

        LinearLayout.LayoutParams cardLp = new LinearLayout.LayoutParams(-1, -2);
        cardLp.bottomMargin = dp(8);
        page.addView(card, cardLp);

        return page;
    }

    private LinearLayout buildComposer() {
        ThemeTokens t = ui.theme;
        LinearLayout bar = ui.row();
        bar.setBackground(ui.glassComposer(28));
        bar.setPadding(dp(8), dp(6), dp(6), dp(6));

        plusIcon = ui.glyph("plus", t.textPrimary, this::showQuickCommandsSheet);
        bar.addView(plusIcon, new LinearLayout.LayoutParams(dp(40), dp(40)));

        composerInput = new EditText(this);
        composerInput.setBackgroundColor(Color.TRANSPARENT);
        composerInput.setHint("Type a message...");
        composerInput.setHintTextColor(t.textMuted);
        composerInput.setTextColor(t.textPrimary);
        composerInput.setTextSize(15);
        composerInput.setSingleLine(true);
        composerInput.setPadding(dp(6), 0, dp(6), 0);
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
        sendBtn.setBackground(ui.shape(t.sendCircleBg, 21, 0));
        sendBtn.setClickable(true);
        sendBtn.setFocusable(true);
        sendBtn.setContentDescription("Send message");
        sendBtn.setOnClickListener(v -> sendComposerMessage());
        sendIcon = new Ui.Icon(this, "send", t.sendCircleIcon);
        sendBtn.addView(sendIcon, new FrameLayout.LayoutParams(dp(24), dp(24), Gravity.CENTER));
        bar.addView(sendBtn, new LinearLayout.LayoutParams(dp(42), dp(42)));

        return bar;
    }

    private LinearLayout buildBottomNav() {
        ThemeTokens t = ui.theme;
        LinearLayout dock = ui.row();
        dock.setBackground(ui.glassNav(32));
        dock.setPadding(dp(8), dp(6), dp(8), dp(6));
        dock.setClipChildren(false);
        dock.setClipToPadding(false);

        String[] names = {"Home", "Chat", "Triggers", "Settings"};
        String[] icons = {"home", "chat", "bolt", "sliders"};

        for (int i = 0; i < 4; i++) {
            if (i == 2) {
                // Center elevated glowing red microphone button
                FrameLayout fabWrap = new FrameLayout(this);
                fabWrap.setClipChildren(false);
                micHalo = new View(this);
                GradientDrawable haloBg = new GradientDrawable();
                haloBg.setShape(GradientDrawable.OVAL);
                haloBg.setColor(t.accentRedGlow);
                micHalo.setBackground(haloBg);
                micHalo.setAlpha(0.35f);
                fabWrap.addView(micHalo, new FrameLayout.LayoutParams(dp(58), dp(58), Gravity.CENTER));

                micFab = new FrameLayout(this);
                GradientDrawable redGrad = new GradientDrawable(
                        GradientDrawable.Orientation.TL_BR,
                        new int[]{0xFFFF594E, 0xFFFF2E23, 0xFFC9120E}
                );
                redGrad.setShape(GradientDrawable.OVAL);
                redGrad.setStroke(dp(1), 0x66FFFFFF);
                micFab.setBackground(redGrad);
                micFab.setElevation(dp(8));
                micFab.setClickable(true);
                micFab.setFocusable(true);
                micFab.setContentDescription("Voice Microphone");
                micFab.setOnClickListener(v -> {
                    if (listeningOverlay) stopListeningFlow();
                    else startListeningFlow();
                });

                micFabIcon = new Ui.Icon(this, "mic", 0xFFFFFFFF);
                micFab.addView(micFabIcon, new FrameLayout.LayoutParams(dp(26), dp(26), Gravity.CENTER));
                fabWrap.addView(micFab, new FrameLayout.LayoutParams(dp(52), dp(52), Gravity.CENTER));

                LinearLayout.LayoutParams flp = new LinearLayout.LayoutParams(dp(64), dp(56));
                dock.addView(fabWrap, flp);
            }

            final int idx = i;
            LinearLayout item = ui.vertical();
            item.setGravity(Gravity.CENTER);
            item.setPadding(dp(4), dp(6), dp(4), dp(6));
            item.setClickable(true);
            item.setFocusable(true);
            item.setOnClickListener(v -> showTab(idx, true));

            Ui.Icon ic = new Ui.Icon(this, icons[i], t.textPrimary);
            item.addView(ic, new LinearLayout.LayoutParams(dp(20), dp(20)));
            ui.gap(item, 2);
            TextView lbl = ui.text(names[i], 10.5f, t.textPrimary);
            lbl.setMaxLines(1);
            item.addView(lbl);

            navItems[i] = item;
            navIcons[i] = ic;
            navLabels[i] = lbl;
            dock.addView(item, new LinearLayout.LayoutParams(0, dp(52), 1f));
        }

        return dock;
    }

    private void showTab(int tab, boolean animate) {
        currentTab = tab;
        listeningOverlay = false;
        if (backdrop != null) backdrop.setListening(false);
        if (micFabIcon != null) micFabIcon.setType("mic");

        View[] panels = {homeView, chatView, triggersScroll, settingsScroll, listeningView};
        int activeIndex = tab;
        for (int i = 0; i < panels.length; i++) {
            View p = panels[i];
            p.animate().cancel();
            boolean show = (i == activeIndex);
            if (animate) {
                if (show) {
                    p.setVisibility(View.VISIBLE);
                    p.setAlpha(0f);
                    p.setScaleX(0.97f);
                    p.setScaleY(0.97f);
                    p.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(200).start();
                } else if (p.getVisibility() == View.VISIBLE) {
                    p.animate().alpha(0f).setDuration(140).withEndAction(() -> p.setVisibility(View.GONE)).start();
                }
            } else {
                p.setVisibility(show ? View.VISIBLE : View.GONE);
                p.setAlpha(show ? 1f : 0f);
            }
        }

        boolean showComposer = (tab == TAB_HOME || tab == TAB_CHAT);
        composerDock.setVisibility(showComposer ? View.VISIBLE : View.GONE);
        if (tab == TAB_CHAT) renderChatMessages();
        updateNavHighlights();
    }

    private void enterListeningView() {
        listeningOverlay = true;
        if (backdrop != null) backdrop.setListening(true);
        if (micFabIcon != null) micFabIcon.setType("stop");
        composerDock.setVisibility(View.GONE);

        View[] tabs = {homeView, chatView, triggersScroll, settingsScroll};
        for (View v : tabs) {
            v.animate().cancel();
            if (v.getVisibility() == View.VISIBLE) {
                v.animate().alpha(0f).setDuration(150).withEndAction(() -> v.setVisibility(View.GONE)).start();
            }
        }
        listeningView.animate().cancel();
        listeningView.setVisibility(View.VISIBLE);
        listeningView.setAlpha(0f);
        listeningView.setScaleX(0.96f);
        listeningView.setScaleY(0.96f);
        listeningView.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(220).start();
        updateNavHighlights();
    }

    private void updateNavHighlights() {
        ThemeTokens t = ui.theme;
        for (int i = 0; i < 4; i++) {
            boolean active = !listeningOverlay && i == currentTab;
            navItems[i].setBackground(active ? ui.glassActivePill(22) : null);
            int c = active ? t.textPrimary : t.textSecondary;
            navIcons[i].setTint(c);
            navLabels[i].setTextColor(c);
            navLabels[i].setTypeface(Typeface.create(active ? "sans-serif-medium" : "sans-serif", Typeface.NORMAL));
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
        triggers.sync(false); // Release clap mic before starting Live/Service mic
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

        // 1) Try local deterministic DirectCommand / app launch first (no API key required!)
        DirectCommand cmd = DirectCommand.parse(text);
        if (cmd == null) cmd = PhoneActions.bareApp(this, text);
        MyraService s = MyraService.instance;

        if (cmd != null) {
            if (s != null && !s.stopping) {
                s.submit(text);
            }
            chatThinking = true;
            renderChatMessages();
            final DirectCommand runCmd = cmd;
            ControlLane.submit(this, runCmd, result -> {
                TouchService.lastResult = result;
                chatThinking = false;
                ChatStore.add(this, false, result, "Action");
                renderChatMessages();
                if (prefs.flag("sound_enabled") && !TriggerEngine.isNightQuietNow(this)
                        && (s == null || s.live == null)) {
                    VoiceStudio.speak(this, result, null);
                }
            });
            return;
        }

        // 2) If Live voice session is running, send directly into Live
        if (s != null && !s.stopping && s.live != null && s.live.ready()) {
            s.submit(text);
            return;
        }

        // 3) Otherwise run async Gemini text generation (or explain honestly if no key)
        chatThinking = true;
        renderChatMessages();
        GeminiTextClient.ask(this, text, new GeminiTextClient.Callback() {
            @Override public void onReply(String reply) {
                chatThinking = false;
                ChatStore.add(MainActivity.this, false, reply, "AQEEL");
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

    private void speakLastAssistantReply() {
        List<ChatStore.Entry> list = ChatStore.list(this);
        for (int i = list.size() - 1; i >= 0; i--) {
            if (!list.get(i).fromUser) {
                VoiceStudio.speak(this, list.get(i).text, null);
                return;
            }
        }
    }

    private void refresh() {
        MyraService s = MyraService.instance;
        boolean live = s != null && s.live != null;
        boolean ready = live && s.live.ready();
        boolean wake = s != null && s.armed;
        boolean sharing = s != null && s.sharing;
        float micLvl = ready ? s.live.level : 0f;
        float ttsLvl = VoiceStudio.ttsEnergy();

        OrbView.State orbState = OrbView.State.IDLE;
        if (chatThinking || (live && !ready)) {
            orbState = OrbView.State.THINKING;
        } else if (ttsLvl > 0.05f || (s != null && s.state != null && s.state.toLowerCase(Locale.ROOT).contains("speak"))) {
            orbState = OrbView.State.SPEAKING;
        } else if (listeningOverlay || ready) {
            orbState = OrbView.State.LISTENING;
        }

        if (homeOrb != null) {
            homeOrb.setTtsEnergy(ttsLvl);
            homeOrb.update(orbState, micLvl, ready ? s.live : null);
        }
        if (listenOrb != null) {
            listenOrb.setTtsEnergy(ttsLvl);
            listenOrb.update(orbState, micLvl, ready ? s.live : null);
        }

        // Pulsing red microphone animation while listening
        if (micHalo != null) {
            if (listeningOverlay || ready) {
                micPulsePhase += 0.14f;
                float scale = 1.0f + 0.16f * (float) Math.abs(Math.sin(micPulsePhase)) + micLvl * 0.25f;
                micHalo.setScaleX(scale);
                micHalo.setScaleY(scale);
                micHalo.setAlpha(0.55f + 0.25f * (float) Math.sin(micPulsePhase));
            } else {
                micHalo.setScaleX(1.0f);
                micHalo.setScaleY(1.0f);
                micHalo.setAlpha(0.28f);
            }
        }

        // Update Listening card text honestly
        if (listeningOverlay && listenTitle != null && listenSub != null) {
            String title = orbState == OrbView.State.THINKING ? "Connecting..."
                    : orbState == OrbView.State.SPEAKING ? "Speaking..."
                    : "Listening...";
            listenTitle.setText(title);
            String detail;
            if (s != null && !s.caption.trim().isEmpty()) {
                detail = s.caption.trim();
            } else if (s != null && !s.userCaption.trim().isEmpty()) {
                detail = "“" + s.userCaption.trim() + "”";
            } else if (s != null && s.state != null && !s.state.isEmpty()) {
                detail = s.state;
            } else if (prefs.secret("gemini").isEmpty()) {
                detail = "Local command mode · add Gemini key in Settings for cloud voice";
            } else {
                detail = "Speak naturally or tap Stop";
            }
            listenSub.setText(detail);
            if (listenMuteBtn != null) {
                listenMuteBtn.setVisibility(ready ? View.VISIBLE : View.GONE);
                if (ready) listenMuteBtn.setText(s.live.muted() ? "Unmute Mic" : "Mute Mic");
            }
        }

        // Update Home status pill & cards
        if (SystemClock.elapsedRealtime() - lastControlRefresh > 950) {
            lastControlRefresh = SystemClock.elapsedRealtime();
            if (homeStatusPill != null) {
                String st = s != null && s.state != null ? s.state : AutomationState.status(this);
                homeStatusPill.setText(st);
                homeStatusPill.setTextColor(AutomationState.ready(this) ? ui.theme.accentGreen : ui.theme.accentBlue);
            }
            if (controlStatus != null) controlStatus.setText(AutomationState.status(this));
            if (busyStatus != null) busyStatus.setText(BusyMode.summary(this));
            if (bellDot != null) {
                boolean hasAlerts = !ProjectJobs.list(this).isEmpty() || NoticeHub.connected;
                bellDot.setVisibility(hasAlerts ? View.VISIBLE : View.GONE);
            }
            refreshWakeProgress();
            renderChatMessages();
        }

        if (cardVoiceSub != null) {
            cardVoiceSub.setText(ready ? "Live active" : wake ? "Wake armed" : "Talk hands free");
        }
        if (cardLensSub != null) {
            cardLensSub.setText(camera != null ? "Lens active · tap to stop" : "Object scan");
        }

        if ((!ready || sharing || (s != null && s.stopCameraRequested)) && camera != null && !listeningOverlay) {
            stopCamera();
        }
    }

    private void refreshWakeProgress() {
        if (wakeFile == null || wakeProgress == null || wakeButton == null) return;
        boolean ready = WakeModel.ready(this), running = WakeModel.installing();
        String status = WakeModel.status(this);
        wakeFile.setText(status);
        wakeFile.setTextColor(ready ? ui.theme.accentGreen : status.startsWith("Install failed") ? 0xFFFFB4A5 : ui.theme.accentBlue);
        wakeButton.setText(ready ? "Verify installed offline model" : running ? "Installing… tap for status" : "Install / retry offline wake model");
        wakeProgress.setIndeterminate(running && !status.matches(".*[0-9]+%.*"));
        int n = ready ? 100 : 0;
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("([0-9]{1,3})%").matcher(status);
        if (m.find()) n = Integer.parseInt(m.group(1));
        wakeProgress.setProgress(n);
    }

    // ---- Camera (Neural Lens) & Screen Share ----
    private void toggleCamera() {
        if (camera != null) {
            stopCamera();
            return;
        }
        MyraService s = MyraService.instance;
        if (s != null && s.sharing) {
            toast("Stop Screen Share first.");
            return;
        }
        new AlertDialog.Builder(this)
                .setTitle("Neural Lens (Camera Vision)")
                .setMessage("Enabling Neural Lens captures camera frames (~1/sec) and sends them to Gemini Live while active. Camera closes when you leave the app.")
                .setPositiveButton("Enable", (d, w) -> {
                    if (checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
                        requestPermissions(new String[]{Manifest.permission.CAMERA}, CAM);
                    } else {
                        startCamera();
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void startCamera() {
        if (!resumed || camera != null) return;
        MyraService s = MyraService.instance;
        if (s == null || s.live == null || !s.live.ready()) {
            if (!prefs.secret("gemini").isEmpty()) {
                startListeningFlow();
            } else {
                toast("Neural Lens live analysis requires a Gemini API key in Settings.");
            }
        }
        if (s != null) s.stopCameraRequested = false;
        if (homeCameraCard != null) homeCameraCard.setVisibility(View.VISIBLE);
        if (listenCameraPreview != null) listenCameraPreview.setVisibility(View.VISIBLE);
        camera = new CameraVision(this, new CameraVision.Listener() {
            @Override public void frame(byte[] bytes) {
                MyraService sv = MyraService.instance;
                if (camera != null && sv != null && resumed) {
                    sv.frame(bytes);
                    Bitmap b = BitmapFactory.decodeByteArray(bytes, 0, bytes.length);
                    main.post(() -> {
                        if (camera != null) {
                            if (homeCameraPreview != null) homeCameraPreview.setImageBitmap(b);
                            if (listenCameraPreview != null) listenCameraPreview.setImageBitmap(b);
                        }
                    });
                }
            }
            @Override public void error() {
                main.post(() -> {
                    stopCamera();
                    toast("Camera could not start.");
                });
            }
        });
    }

    private void stopCamera() {
        CameraVision c = camera;
        camera = null;
        if (c != null) c.close();
        if (homeCameraPreview != null) homeCameraPreview.setImageDrawable(null);
        if (homeCameraCard != null) homeCameraCard.setVisibility(View.GONE);
        if (listenCameraPreview != null) {
            listenCameraPreview.setImageDrawable(null);
            listenCameraPreview.setVisibility(View.GONE);
        }
    }

    private void toggleScreenShare() {
        MyraService s = MyraService.instance;
        if (s == null || s.live == null || !s.live.ready()) {
            toast("Start Voice Mode first to share screen with Gemini Live.");
            return;
        }
        if (s.sharing) {
            s.stopScreen();
            return;
        }
        stopCamera();
        new AlertDialog.Builder(this)
                .setTitle("Share Screen")
                .setMessage("Screen frames will be streamed to Gemini for up to 5 minutes. Avoid banking or password screens.")
                .setPositiveButton("Continue", (d, w) ->
                        startActivityForResult(getSystemService(MediaProjectionManager.class).createScreenCaptureIntent(), PROJECTION))
                .setNegativeButton("Cancel", null)
                .show();
    }

    // ---- Bell Control Center & Composer '+' Quick Commands ----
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

        new AlertDialog.Builder(this)
                .setTitle("AQEEL Control & Alerts")
                .setItems(items, (d, which) -> {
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
                })
                .setNegativeButton("Close", null)
                .show();
    }

    private void showQuickCommandsSheet() {
        String[] options = {
                "Neural Lens (Object Scan)",
                "Share Screen",
                "New Background Gemini Project",
                "Quick Command: Scroll Down",
                "Quick Command: Open YouTube",
                "Quick Command: Busy Mode 30m",
                "Control Check Test Screen"
        };
        new AlertDialog.Builder(this)
                .setTitle("Quick Actions & Tools")
                .setItems(options, (d, i) -> {
                    switch (i) {
                        case 0: toggleCamera(); break;
                        case 1: toggleScreenShare(); break;
                        case 2: startActivity(new Intent(this, BackgroundCenter.class)); break;
                        case 3: composerInput.setText("scroll down"); sendComposerMessage(); break;
                        case 4: composerInput.setText("open YouTube"); sendComposerMessage(); break;
                        case 5: composerInput.setText("busy mode on"); sendComposerMessage(); break;
                        case 6: startActivity(new Intent(this, AutomationTestActivity.class)); break;
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void showTextDialog(String title, String msg) {
        new AlertDialog.Builder(this).setTitle(title).setMessage(msg).setPositiveButton("Close", null).show();
    }

    private void controlSetup() {
        if (AutomationState.ready(this)) {
            startActivity(new Intent(this, AutomationTestActivity.class));
            return;
        }
        new AlertDialog.Builder(this)
                .setTitle("Connect Phone Control")
                .setMessage("Enable AQEEL Direct Commands in Android Accessibility settings for voice/typed scrolling, search, and safe taps in supported apps.")
                .setPositiveButton("Open Android Settings", (d, w) -> {
                    prefs.set("phone_actions", true);
                    prefs.set("direct_touch", true);
                    try { AutomationState.open(this); }
                    catch (Exception e) { toast("Open Accessibility in Android Settings."); }
                })
                .setNegativeButton("Later", null)
                .show();
    }

    // ---- Settings Helpers ----
    private void applyOrbPreferences(OrbView orb) {
        if (orb == null) return;
        orb.setStyle(prefs.get("orb_style", "Aura"));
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
        buildUi();
        showTab(savedTab, false);
    }

    private void rebuildSettingsChips() {
        int savedTab = currentTab;
        ScrollView newSettings = buildSettingsView();
        int idx = stageHost.indexOfChild(settingsScroll);
        stageHost.removeView(settingsScroll);
        settingsScroll = newSettings;
        stageHost.addView(settingsScroll, idx, new FrameLayout.LayoutParams(-1, -1));
        showTab(savedTab, false);
    }

    private LinearLayout glassSection(LinearLayout parent, String title, String subtitle) {
        ThemeTokens t = ui.theme;
        LinearLayout card = ui.vertical();
        card.setPadding(dp(16), dp(15), dp(16), dp(15));
        card.setBackground(ui.glassCard(22));
        parent.addView(card, new LinearLayout.LayoutParams(-1, -2));
        ui.gap(parent, 12);

        TextView h = ui.text(title, 17, t.textPrimary);
        h.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        card.addView(h);
        if (subtitle != null && !subtitle.isEmpty()) {
            ui.gap(card, 3);
            card.addView(ui.text(subtitle, 12, t.textSecondary));
        }
        ui.gap(card, 12);
        return card;
    }

    private EditText glassField(LinearLayout p, String label, String val, String hint, boolean secret) {
        ThemeTokens t = ui.theme;
        TextView title = ui.text(label, 10.5f, t.textMuted);
        title.setLetterSpacing(0.08f);
        p.addView(title);
        ui.gap(p, 5);
        EditText e = new EditText(this);
        e.setSingleLine(true);
        e.setTextSize(14);
        e.setTextColor(t.textPrimary);
        e.setHintTextColor(t.textMuted);
        e.setHint(hint);
        e.setPadding(dp(13), dp(10), dp(13), dp(10));
        e.setBackground(ui.shape(t.light ? 0x55FFFFFF : 0x33050810, 14, t.glassBorderBottom));
        e.setInputType(secret ? InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD : InputType.TYPE_CLASS_TEXT);
        e.setText(val);
        p.addView(e, new LinearLayout.LayoutParams(-1, -2));
        ui.gap(p, 10);
        return e;
    }

    private Ui.GlassSwitch inlineSwitch(LinearLayout p, String title, String desc, String key, boolean def) {
        ThemeTokens t = ui.theme;
        LinearLayout r = ui.row();
        LinearLayout text = ui.vertical();
        text.addView(ui.text(title, 14, t.textPrimary));
        ui.gap(text, 2);
        text.addView(ui.text(desc, 11.5f, t.textMuted));
        r.addView(text, new LinearLayout.LayoutParams(0, -2, 1f));
        Ui.GlassSwitch sw = new Ui.GlassSwitch(this, t, prefs.p.getBoolean(key, def));
        sw.setOnToggleListener(on -> prefs.set(key, on));
        r.addView(sw);
        p.addView(r);
        ui.gap(p, 12);
        return sw;
    }

    interface SliderChange { void onChange(int val); }

    private TextView addVoiceSlider(LinearLayout parent, String label, int min, int max, int current, SliderChange cb) {
        ThemeTokens t = ui.theme;
        LinearLayout row = ui.row();
        row.addView(ui.text(label, 13, t.textPrimary), new LinearLayout.LayoutParams(dp(58), -2));
        SeekBar bar = styledSlider(0, max - min, Math.max(0, Math.min(max - min, current - min)));
        TextView valTv = ui.text("", 12, t.textSecondary);
        valTv.setGravity(Gravity.END);
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar sb, int progress, boolean fromUser) {
                if (fromUser) cb.onChange(min + progress);
            }
            @Override public void onStartTrackingTouch(SeekBar sb) {}
            @Override public void onStopTrackingTouch(SeekBar sb) {}
        });
        row.addView(bar, new LinearLayout.LayoutParams(0, -2, 1f));
        row.addView(valTv, new LinearLayout.LayoutParams(dp(46), -2));
        parent.addView(row);
        ui.gap(parent, 6);
        return valTv;
    }

    private SeekBar styledSlider(int min, int max, int current) {
        SeekBar sb = new SeekBar(this);
        sb.setMax(max - min);
        sb.setProgress(current);
        sb.setProgressTintList(ColorStateList.valueOf(ui.theme.accentRed));
        sb.setThumbTintList(ColorStateList.valueOf(ui.theme.accentRed));
        sb.setProgressBackgroundTintList(ColorStateList.valueOf(ui.theme.switchOff));
        return sb;
    }

    private void addPillList(LinearLayout parent, String[] labels, Runnable[] actions) {
        for (int i = 0; i < labels.length; i++) {
            parent.addView(ui.pill(labels[i], actions[i]));
            ui.gap(parent, 7);
        }
    }

    private void refreshTtsVoiceDiscovery() {
        VoiceStudio.discoverTtsVoices(this, prefs.get("language", "en"), (voices, msg) -> {
            discoveredTts = voices;
            if (ttsVoiceLabel != null) {
                String saved = prefs.get("tts_voice", "");
                ttsVoiceLabel.setText(saved.isEmpty() ? msg : "Selected TTS voice: " + saved + " (" + voices.size() + " available)");
            }
        });
    }

    private void showTtsVoicePicker() {
        if (discoveredTts.isEmpty()) {
            toast("Scanning installed Android TTS voices…");
            refreshTtsVoiceDiscovery();
            return;
        }
        String[] labels = new String[discoveredTts.size()];
        for (int i = 0; i < discoveredTts.size(); i++) labels[i] = discoveredTts.get(i).label;
        new AlertDialog.Builder(this)
                .setTitle("Local Android TTS Voices")
                .setItems(labels, (d, i) -> {
                    VoiceStudio.TtsVoiceInfo info = discoveredTts.get(i);
                    prefs.set("tts_voice", info.id);
                    if (ttsVoiceLabel != null) ttsVoiceLabel.setText("Selected TTS voice: " + info.label);
                    VoiceStudio.preview(this, null);
                })
                .setNegativeButton("Close", null)
                .show();
    }

    private boolean saveSettings() {
        String m = modelInput.getText().toString().trim();
        String v = voiceInput.getText().toString().trim();
        String l = langInput.getText().toString().trim();
        String k = keyInput.getText().toString().trim();
        if (!m.matches("(?:models/)?[a-zA-Z0-9._-]{3,100}")
                || !v.matches("[A-Za-z0-9_-]{2,80}")
                || !l.matches("[A-Za-z]{2,3}(-[A-Za-z0-9]{2,8}){0,3}")) {
            toast("Check Live model, voice, and language format.");
            return false;
        }
        try {
            if (!k.isEmpty()) prefs.secret("gemini", k);
        } catch (Exception e) {
            toast("Could not securely save API key.");
            return false;
        }
        prefs.set("model", m.replaceFirst("^models/", ""));
        prefs.set("voice", v);
        prefs.set("language", l);
        prefs.set("memory", memoryInput.getText().toString());
        try {
            int mins = Math.max(5, Math.min(60, Integer.parseInt(checkinInput.getText().toString().trim())));
            prefs.set("checkin_minutes", String.valueOf(mins));
        } catch (Exception ignored) {
            prefs.set("checkin_minutes", "5");
        }
        saveSettingsQuiet();
        return true;
    }

    private void saveSettingsQuiet() {
        if (busyReplyInput != null && busyAllowInput != null) {
            String r = busyReplyInput.getText().toString().trim();
            prefs.set("busy_reply", r.isEmpty() ? BusyMode.DEFAULT_REPLY : r.substring(0, Math.min(500, r.length())));
            prefs.set("busy_allow", busyAllowInput.getText().toString().trim());
        }
    }

    private void testApi() {
        String k = keyInput.getText().toString().trim();
        String m = modelInput.getText().toString().trim();
        String v = voiceInput.getText().toString().trim();
        if (k.isEmpty() || !m.matches("(?:models/)?[a-zA-Z0-9._-]{3,100}") || !v.matches("[A-Za-z0-9_-]{2,80}")) {
            apiResult.setText("Enter a valid API key, Live model, and voice.");
            return;
        }
        if (apiProbe != null) apiProbe.close();
        apiResult.setText("Connecting to Google · waiting for native audio…");
        final LiveClient[] probe = new LiveClient[1];
        probe[0] = new LiveClient(new LiveClient.Listener() {
            boolean active() { return apiProbe == probe[0] && !isFinishing(); }
            @Override public void onReady() {
                if (active()) {
                    apiResult.setText("Connected · testing native audio…");
                    probe[0].text("Say briefly: Aqeel AI ready.");
                }
            }
            @Override public void onState(String state) {
                if (!active()) return;
                if ("Audio verified".equals(state)) {
                    String res = "✓ Gemini returned native audio · " + probe[0].effectiveModel();
                    apiResult.setText(res);
                    prefs.set("last_api_error", "");
                    prefs.set("last_api_test", res);
                    modelInput.setText(probe[0].effectiveModel().replaceFirst("^models/", ""));
                    probe[0].close();
                    apiProbe = null;
                } else {
                    apiResult.setText(state);
                }
            }
            @Override public void onError(String error) {
                if (active()) {
                    apiResult.setText(error);
                    prefs.set("last_api_error", error);
                    apiProbe = null;
                }
            }
            @Override public void onInput(String t, boolean f) {}
            @Override public void onOutput(String t) {}
            @Override public void onTurn() {}
            @Override public void onInterrupted() {}
            @Override public void onTool(org.json.JSONObject c) {}
            @Override public void onCancel(org.json.JSONArray a) {}
        });
        apiProbe = probe[0];
        apiProbe.testOnly();
        apiProbe.connect(k, m, v, prefs.get("language", "en"), "Speak naturally and concisely.", false, false, null);
        main.postDelayed(() -> {
            if (apiProbe == probe[0]) {
                apiProbe.close();
                apiProbe = null;
                apiResult.setText("No native audio received before timeout. Check Live quota and model access.");
            }
        }, 65000);
    }

    private void installWakeFromSettings() {
        if (WakeModel.ready(this)) {
            toast("Offline wake model is installed and verified.");
            refreshWakeProgress();
            return;
        }
        if (WakeModel.installing()) {
            toast(WakeModel.status(this));
            return;
        }
        WakeModel.begin(this);
        refreshWakeProgress();
    }

    private void installBundledWake() {
        if (!prefs.flag("auto_wake")) return;
        if (!WakeModel.ready(this)) WakeModel.begin(this);
    }

    private void chooseDefaultAssistant() {
        try { startActivity(new Intent(Settings.ACTION_VOICE_INPUT_SETTINGS)); }
        catch (Exception e) {
            try { startActivity(new Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS)); }
            catch (Exception e2) { startActivity(new Intent(Settings.ACTION_SETTINGS)); }
        }
    }

    private void chooseCallRole() {
        if (Build.VERSION.SDK_INT < 29) {
            toast("Call screening role needs Android 10 or newer.");
            return;
        }
        RoleManager r = getSystemService(RoleManager.class);
        if (r == null || !r.isRoleAvailable(RoleManager.ROLE_CALL_SCREENING)) {
            toast("Call screening is unavailable on this phone.");
            return;
        }
        if (r.isRoleHeld(RoleManager.ROLE_CALL_SCREENING)) {
            toast("AQEEL AI is already selected.");
            return;
        }
        try { startActivityForResult(r.createRequestRoleIntent(RoleManager.ROLE_CALL_SCREENING), 23); }
        catch (Exception e) { toast("Android could not open the role prompt."); }
    }

    private void showInstalledAppsDialog() {
        List<android.content.pm.ResolveInfo> apps = getPackageManager().queryIntentActivities(
                new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0);
        TreeMap<String, String> listed = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        for (android.content.pm.ResolveInfo r : apps) {
            String label = r.loadLabel(getPackageManager()).toString();
            listed.put(label + "  ·  " + r.activityInfo.packageName, r.activityInfo.packageName);
        }
        if (listed.isEmpty()) {
            toast("No launchable apps returned.");
            return;
        }
        String[] labels = listed.keySet().toArray(new String[0]);
        new AlertDialog.Builder(this)
                .setTitle("Installed apps · " + labels.length)
                .setItems(labels, (d, i) -> {
                    String pkg = listed.get(labels[i]);
                    EditText alias = new EditText(this);
                    alias.setSingleLine(true);
                    alias.setHint("Voice alias (English / বাংলা)");
                    alias.setText(prefs.get("app_alias:" + pkg, ""));
                    new AlertDialog.Builder(this)
                            .setTitle("Voice alias")
                            .setMessage(labels[i])
                            .setView(alias)
                            .setPositiveButton("Save", (dg, w) -> {
                                prefs.set("app_alias:" + pkg, alias.getText().toString().trim());
                                toast("Voice alias saved.");
                            })
                            .setNegativeButton("Cancel", null)
                            .show();
                })
                .setNegativeButton("Close", null)
                .show();
    }

    private void showNoticesDialog() {
        new AlertDialog.Builder(this)
                .setTitle("AQEEL AI · Licenses & Privacy")
                .setMessage("Built on the MYRA V11 Apache-2.0 / MIT reference baseline (Copyright © 2026 Cyber Titanium Army).\n\n"
                        + "• Vosk Android 0.3.75 & vosk-model-small-en-us-0.15 (Apache 2.0)\n"
                        + "• OkHttp 4.12.0 & Okio (Apache 2.0)\n"
                        + "• JNA 5.18.1 (Apache 2.0 / LGPL 2.1)\n\n"
                        + "Your Gemini API key is encrypted with Android Keystore and never embedded in the app.")
                .setPositiveButton("Close", null)
                .show();
    }

    private void requestBasicPermissions() {
        ArrayList<String> list = new ArrayList<>();
        list.add(Manifest.permission.RECORD_AUDIO);
        if (Build.VERSION.SDK_INT >= 33) list.add(Manifest.permission.POST_NOTIFICATIONS);
        requestPermissions(list.toArray(new String[0]), PERMISSIONS);
    }

    private void openLink(String url) {
        try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url))); }
        catch (Exception e) { toast("No browser available."); }
    }

    private void toast(String text) {
        Toast.makeText(this, text, Toast.LENGTH_LONG).show();
    }

    @Override
    protected void onActivityResult(int req, int result, Intent data) {
        super.onActivityResult(req, result, data);
        if (req == PROJECTION && result == RESULT_OK && data != null) {
            try {
                startForegroundService(new Intent(this, MyraService.class)
                        .setAction(MyraService.SHARE)
                        .putExtra("result", result)
                        .putExtra("data", data));
            } catch (Exception e) {
                toast("Screen sharing failed");
            }
        }
    }

    @Override
    public void onRequestPermissionsResult(int req, String[] names, int[] results) {
        super.onRequestPermissionsResult(req, names, results);
        if (req == MIC) requestingMic = false;
        if (results.length == 0 || results[0] != PackageManager.PERMISSION_GRANTED) {
            toast("Permission is needed for this feature.");
            return;
        }
        if (req == MIC) main.postDelayed(this::startListeningFlow, 250);
        if (req == CAM) main.postDelayed(this::startCamera, 250);
    }

    @Override
    protected void onResume() {
        super.onResume();
        resumed = true;
        visible = true;
        current = this;
        AppCatalog.warm(this);
        installBundledWake();
        triggers.sync(true);

        if (assistStatus != null) {
            boolean active = VoiceInteractionService.isActiveService(this, new ComponentName(this, AssistantService.class));
            assistStatus.setText(active ? "● AQEEL AI is your default assistant" : "○ Select AQEEL AI in Android default assistant settings");
        }

        main.removeCallbacks(tick);
        main.post(tick);

        if (assistantInvocation) {
            assistantInvocation = false;
            main.postDelayed(this::startListeningFlow, 350);
        }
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
        if (apiProbe != null) apiProbe.close();
        stopCamera();
        super.onDestroy();
    }
}
