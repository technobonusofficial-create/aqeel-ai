package com.cybertitanium.myra;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.*;
import android.os.Build;
import android.os.SystemClock;
import android.view.View;
import android.view.animation.LinearInterpolator;
import java.util.Locale;

/**
 * Six realistic, voice-synced animated AI Orb styles:
 * - aurora_core (Default): Transparent rotating SweepGradient (#00D2FF, #FF2EC7, #7B42FF, #FF9A56) + BlurMaskFilter wash
 * - plasma_ring: Deep translucent center with dual counter-rotating electric cyan/blue plasma rings
 * - solar_pulse: Warm golden, amber, and orange sun-sphere with corona flare
 * - emerald_mist: Northern lights emerald, teal, and mint fluid mist waves
 * - neon_prism: Crisp glass refraction layers with rotating prism highlights and specular sheen
 * - obsidian_halo: Smoked dark glass core with razor-thin silver-white & ice-blue luminous ring
 */
final class OrbView extends View {
    enum State { IDLE, LISTENING, THINKING, SPEAKING }

    static final String DEFAULT_STYLE = "aurora_core";
    static final String[] STYLES = {
            "aurora_core", "plasma_ring", "solar_pulse",
            "emerald_mist", "neon_prism", "obsidian_halo"
    };
    static final String[] STYLE_LABELS = {
            "Aurora Core", "Plasma Ring", "Solar Pulse",
            "Emerald Mist", "Neon Prism", "Obsidian Halo"
    };

    static String resolveStyle(String raw) {
        if (raw == null || raw.trim().isEmpty()) return DEFAULT_STYLE;
        String s = raw.trim().toLowerCase(Locale.ROOT);
        for (int i = 0; i < STYLES.length; i++) {
            if (STYLES[i].equals(s) || STYLE_LABELS[i].equalsIgnoreCase(s)) return STYLES[i];
        }
        if ("aura".equals(s)) return "aurora_core";
        if ("rings".equals(s)) return "plasma_ring";
        if ("aqeel".equals(s)) return "solar_pulse";
        if ("boond".equals(s)) return "emerald_mist";
        if ("glass".equals(s)) return "neon_prism";
        if ("chrome".equals(s)) return "obsidian_halo";
        return DEFAULT_STYLE;
    }

    static String labelForStyle(String raw) {
        String id = resolveStyle(raw);
        for (int i = 0; i < STYLES.length; i++) {
            if (STYLES[i].equals(id)) return STYLE_LABELS[i];
        }
        return STYLE_LABELS[0];
    }

    private final Paint orbPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint corePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ringPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Matrix rotMatrix = new Matrix();
    private final Matrix counterMatrix = new Matrix();

    private ThemeTokens theme;
    private State state = State.IDLE;
    private String style = DEFAULT_STYLE;
    private float sizeScale = 1.0f;
    private boolean motionEnabled = true;

    private float targetLevel = 0f;
    private float smoothLevel = 0f;
    private float currentScale = 1.0f;
    private float listenWeight = 0f;
    private float thinkWeight = 0f;
    private float speakWeight = 0f;

    private float animAngle = 0f;
    private float breathScale = 1.0f;
    private float phase = 0f;
    private long lastTick = SystemClock.elapsedRealtime();
    private volatile float ttsEnergy = 0f;

    private ValueAnimator rotateAnimator;
    private ValueAnimator breathAnimator;

    OrbView(Context context) {
        super(context);
        Prefs p = new Prefs(context);
        this.theme = ThemeTokens.of(p);
        this.style = resolveStyle(p.orbStyle());
        setContentDescription("AQEEL AI animated orb");
        setBackgroundColor(Color.TRANSPARENT);
        setWillNotDraw(false);
        initAnimators();
    }

    private void initAnimators() {
        rotateAnimator = ValueAnimator.ofFloat(0f, 360f);
        rotateAnimator.setDuration(7000L);
        rotateAnimator.setRepeatCount(ValueAnimator.INFINITE);
        rotateAnimator.setInterpolator(new LinearInterpolator());
        rotateAnimator.addUpdateListener(a -> {
            animAngle = (float) a.getAnimatedValue();
            invalidate();
        });

        breathAnimator = ValueAnimator.ofFloat(0.96f, 1.04f);
        breathAnimator.setDuration(3500L);
        breathAnimator.setRepeatCount(ValueAnimator.INFINITE);
        breathAnimator.setRepeatMode(ValueAnimator.REVERSE);
        breathAnimator.addUpdateListener(a -> breathScale = (float) a.getAnimatedValue());
    }

    void setTheme(ThemeTokens theme) {
        if (theme != null && this.theme != theme) {
            this.theme = theme;
            invalidate();
        }
    }

    void setStyle(String orbStyle) {
        String resolved = resolveStyle(orbStyle);
        if (!resolved.equals(this.style)) {
            this.style = resolved;
            invalidate();
        }
    }

    void setSizeScale(float scale) {
        float clamped = Math.max(0.65f, Math.min(1.35f, scale));
        if (Math.abs(clamped - this.sizeScale) > 0.005f) {
            this.sizeScale = clamped;
            invalidate();
        }
    }

    void setMotionEnabled(boolean enabled) {
        if (this.motionEnabled != enabled) {
            this.motionEnabled = enabled;
            syncAnimators();
            invalidate();
        }
    }

    void setTtsEnergy(float energy) {
        this.ttsEnergy = Math.max(0f, Math.min(1f, energy));
    }

    void update(State newState, float micLevel, LiveClient client) {
        this.state = newState == null ? State.IDLE : newState;
        float voiceOut = 0f;
        if (client != null && client.ready()) {
            PlaybackMeter.Pose pose = client.mouthPose();
            voiceOut = pose.open;
        }
        this.targetLevel = Math.max(Math.max(0f, Math.min(1f, micLevel)), Math.max(voiceOut, ttsEnergy));
        syncAnimators();
    }

    private boolean canAnimate() {
        if (!motionEnabled) return false;
        if (Build.VERSION.SDK_INT >= 26) {
            try { return ValueAnimator.areAnimatorsEnabled(); }
            catch (Exception ignored) {}
        }
        return true;
    }

    private void syncAnimators() {
        boolean visible = isAttachedToWindow() && getVisibility() == VISIBLE && getWindowVisibility() == VISIBLE;
        if (canAnimate() && visible) {
            if (rotateAnimator != null && !rotateAnimator.isStarted()) rotateAnimator.start();
            if (breathAnimator != null && !breathAnimator.isStarted()) breathAnimator.start();
        } else {
            if (rotateAnimator != null && rotateAnimator.isStarted()) rotateAnimator.cancel();
            if (breathAnimator != null && breathAnimator.isStarted()) breathAnimator.cancel();
        }
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        lastTick = SystemClock.elapsedRealtime();
        syncAnimators();
    }

    @Override
    protected void onDetachedFromWindow() {
        if (rotateAnimator != null) rotateAnimator.cancel();
        if (breathAnimator != null) breathAnimator.cancel();
        super.onDetachedFromWindow();
    }

    @Override
    protected void onWindowVisibilityChanged(int visibility) {
        super.onWindowVisibilityChanged(visibility);
        lastTick = SystemClock.elapsedRealtime();
        syncAnimators();
    }

    @Override
    protected void onVisibilityChanged(View changedView, int visibility) {
        super.onVisibilityChanged(changedView, visibility);
        lastTick = SystemClock.elapsedRealtime();
        syncAnimators();
    }

    private int[] paletteForStyle() {
        switch (style) {
            case "plasma_ring":
                return new int[]{0xFF00F0FF, 0xFF2563EB, 0xFF38BDF8, 0xFF6366F1, 0xFF00F0FF};
            case "solar_pulse":
                return new int[]{0xFFFFD166, 0xFFFF9F1C, 0xFFF97316, 0xFFEF4444, 0xFFFFD166};
            case "emerald_mist":
                return new int[]{0xFF10B981, 0xFF0D9488, 0xFF6EE7B7, 0xFF06B6D4, 0xFF10B981};
            case "neon_prism":
                return new int[]{0xFF38BDF8, 0xFFA855F7, 0xFF00F5D4, 0xFFFBBF24, 0xFF38BDF8};
            case "obsidian_halo":
                return new int[]{0xFFF8FAFC, 0xFF7DD3FC, 0xFF94A3B8, 0xFFE2E8F0, 0xFFF8FAFC};
            default: // aurora_core
                return new int[]{0xFF00D2FF, 0xFFFF2EC7, 0xFF7B42FF, 0xFFFF9A56, 0xFF00D2FF};
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;

        long now = SystemClock.elapsedRealtime();
        float dt = Math.min(0.05f, Math.max(0.001f, (now - lastTick) / 1000f));
        lastTick = now;

        float lTarget = state == State.LISTENING ? 1f : 0f;
        float tTarget = state == State.THINKING ? 1f : 0f;
        float sTarget = state == State.SPEAKING ? 1f : 0f;
        listenWeight += (lTarget - listenWeight) * Math.min(1f, dt * 6f);
        thinkWeight += (tTarget - thinkWeight) * Math.min(1f, dt * 6f);
        speakWeight += (sTarget - speakWeight) * Math.min(1f, dt * 6f);
        smoothLevel += (targetLevel - smoothLevel) * (targetLevel > smoothLevel ? 0.35f : 0.16f);

        float audioLevel = Math.max(smoothLevel, Math.max(listenWeight * 0.35f, speakWeight * 0.45f));
        float targetScale = 1.0f + (audioLevel * 0.28f);
        currentScale += (targetScale - currentScale) * 0.18f;

        boolean animate = canAnimate();
        float active = Math.max(listenWeight, Math.max(thinkWeight * 0.9f, speakWeight));
        float speedBoost = animate ? (1.0f + listenWeight * 1.15f + thinkWeight * 1.45f + speakWeight * 1.25f + smoothLevel * 0.85f) : 0f;
        phase += dt * speedBoost;

        float d = getResources().getDisplayMetrics().density;
        float safePad = 24f * d;
        float cx = w * 0.5f;
        float cy = h * 0.5f;
        float maxRadius = Math.max(24f * d, (Math.min(w, h) * 0.5f) - safePad * 0.55f);
        float baseRadius = Math.min(maxRadius * 0.82f, (maxRadius * 0.72f) * sizeScale * (animate ? breathScale : 1.0f));

        int[] cols = paletteForStyle();
        float rotDeg = animate ? (animAngle + phase * (16f + listenWeight * 60f + thinkWeight * 75f)) % 360f : 0f;
        float counterDeg = (360f - rotDeg * 1.25f) % 360f;
        rotMatrix.setRotate(rotDeg, cx, cy);
        counterMatrix.setRotate(counterDeg, cx, cy);

        canvas.save();
        if (animate) {
            canvas.scale(currentScale, currentScale, cx, cy);
        }

        // 1) Outer blurred wash glow
        float blurR = Math.max(10f * d, baseRadius * 0.22f);
        orbPaint.setStyle(Paint.Style.FILL);
        orbPaint.setMaskFilter(new BlurMaskFilter(blurR, BlurMaskFilter.Blur.NORMAL));
        SweepGradient sweep = new SweepGradient(cx, cy, cols, null);
        sweep.setLocalMatrix(rotMatrix);
        orbPaint.setShader(sweep);
        orbPaint.setAlpha(Math.round(("obsidian_halo".equals(style) ? 72 : 112) + active * 64));
        canvas.drawCircle(cx, cy, baseRadius * 1.04f, orbPaint);
        orbPaint.setMaskFilter(null);
        orbPaint.setAlpha(255);

        // 2) Distinct rendering per realistic Orb style
        if ("plasma_ring".equals(style)) {
            drawPlasmaRing(canvas, cx, cy, baseRadius, cols, d);
        } else if ("solar_pulse".equals(style)) {
            drawSolarPulse(canvas, cx, cy, baseRadius, cols, rotDeg, d);
        } else if ("emerald_mist".equals(style)) {
            drawEmeraldMist(canvas, cx, cy, baseRadius, cols, rotDeg, d);
        } else if ("neon_prism".equals(style)) {
            drawNeonPrism(canvas, cx, cy, baseRadius, cols, rotDeg, d);
        } else if ("obsidian_halo".equals(style)) {
            drawObsidianHalo(canvas, cx, cy, baseRadius, cols, d);
        } else {
            drawAuroraCore(canvas, cx, cy, baseRadius, cols, rotDeg, d);
        }

        // 3) Restrained top glass specular lens reflection
        corePaint.setStyle(Paint.Style.FILL);
        corePaint.setShader(new RadialGradient(cx - baseRadius * 0.22f, cy - baseRadius * 0.30f, baseRadius * 0.58f,
                new int[]{0x42FFFFFF, 0x10FFFFFF, 0x00FFFFFF},
                new float[]{0f, 0.5f, 1f}, Shader.TileMode.CLAMP));
        canvas.drawCircle(cx, cy, baseRadius * 0.88f, corePaint);
        corePaint.setShader(null);

        // 4) Expanding blurred voice aura during active Listening / Speaking
        if (active > 0.02f) {
            ringPaint.setStyle(Paint.Style.STROKE);
            ringPaint.setStrokeWidth(Math.max(3f * d, baseRadius * 0.05f));
            ringPaint.setMaskFilter(new BlurMaskFilter(Math.max(5f * d, 6f * d), BlurMaskFilter.Blur.NORMAL));
            SweepGradient aura = new SweepGradient(cx, cy, new int[]{
                    ThemeTokens.withAlpha(cols[0], Math.round(145 * active)),
                    ThemeTokens.withAlpha(cols[1], Math.round(145 * active)),
                    ThemeTokens.withAlpha(cols[2], Math.round(145 * active)),
                    ThemeTokens.withAlpha(cols[3], Math.round(145 * active)),
                    ThemeTokens.withAlpha(cols[0], Math.round(145 * active))
            }, null);
            aura.setLocalMatrix(rotMatrix);
            ringPaint.setShader(aura);
            float pulseP = (phase * 0.55f) % 1f;
            float auraR = baseRadius * (0.98f + pulseP * 0.22f);
            canvas.drawCircle(cx, cy, auraR, ringPaint);
            ringPaint.setMaskFilter(null);
            ringPaint.setShader(null);
        }

        canvas.restore();

        if (animate && active > 0.02f && isAttachedToWindow()) {
            postInvalidateOnAnimation();
        }
    }

    private void drawAuroraCore(Canvas c, float cx, float cy, float r, int[] cols, float rotDeg, float d) {
        corePaint.setStyle(Paint.Style.FILL);
        corePaint.setShader(new RadialGradient(cx, cy, r * 1.02f,
                new int[]{ThemeTokens.withAlpha(cols[0], 0xD4), ThemeTokens.withAlpha(cols[2], 0xB0),
                        ThemeTokens.withAlpha(cols[1], 0x55), 0x00000000},
                new float[]{0f, 0.45f, 0.78f, 1f}, Shader.TileMode.CLAMP));
        c.drawCircle(cx, cy, r * 1.02f, corePaint);

        corePaint.setMaskFilter(new BlurMaskFilter(Math.max(6f * d, r * 0.16f), BlurMaskFilter.Blur.NORMAL));
        for (int i = 0; i < 3; i++) {
            double rad = Math.toRadians(rotDeg * (1.0f + i * 0.24f) + i * 120f);
            float lx = cx + (float) Math.cos(rad) * (r * 0.24f);
            float ly = cy + (float) Math.sin(rad) * (r * 0.24f);
            int cA = cols[(i + 1) % cols.length];
            corePaint.setShader(new RadialGradient(lx, ly, r * 0.70f,
                    new int[]{ThemeTokens.withAlpha(cA, 0xA0), ThemeTokens.withAlpha(cA, 0x30), 0x00000000},
                    new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP));
            c.drawCircle(lx, ly, r * 0.70f, corePaint);
        }
        corePaint.setMaskFilter(null);
    }

    private void drawPlasmaRing(Canvas c, float cx, float cy, float r, int[] cols, float d) {
        corePaint.setStyle(Paint.Style.FILL);
        corePaint.setShader(new RadialGradient(cx, cy, r,
                new int[]{0xD80A1936, 0xAA172E58, 0x551D4ED8, 0x00000000},
                new float[]{0f, 0.50f, 0.80f, 1f}, Shader.TileMode.CLAMP));
        c.drawCircle(cx, cy, r, corePaint);

        // Dual counter-rotating electric cyan/blue plasma rings
        ringPaint.setStyle(Paint.Style.STROKE);
        ringPaint.setMaskFilter(new BlurMaskFilter(4f * d, BlurMaskFilter.Blur.NORMAL));

        ringPaint.setStrokeWidth(Math.max(4f * d, r * 0.085f));
        SweepGradient s1 = new SweepGradient(cx, cy, new int[]{0xFF00F0FF, 0x2200F0FF, 0xFF2563EB, 0xFF00F0FF}, null);
        s1.setLocalMatrix(rotMatrix);
        ringPaint.setShader(s1);
        c.drawCircle(cx, cy, r * 0.78f, ringPaint);

        ringPaint.setStrokeWidth(Math.max(3f * d, r * 0.06f));
        SweepGradient s2 = new SweepGradient(cx, cy, new int[]{0xFF38BDF8, 0xFF6366F1, 0x2238BDF8, 0xFF38BDF8}, null);
        s2.setLocalMatrix(counterMatrix);
        ringPaint.setShader(s2);
        c.drawCircle(cx, cy, r * 0.56f, ringPaint);

        ringPaint.setMaskFilter(null);
        ringPaint.setShader(null);
    }

    private void drawSolarPulse(Canvas c, float cx, float cy, float r, int[] cols, float rotDeg, float d) {
        // Warm golden corona flare
        corePaint.setStyle(Paint.Style.FILL);
        corePaint.setMaskFilter(new BlurMaskFilter(Math.max(8f * d, r * 0.18f), BlurMaskFilter.Blur.NORMAL));
        corePaint.setShader(new RadialGradient(cx, cy, r * 1.10f,
                new int[]{0xFFFFF3B0, 0xEEFFB703, 0xBBFB8500, 0x44EF4444, 0x00000000},
                new float[]{0f, 0.35f, 0.65f, 0.85f, 1f}, Shader.TileMode.CLAMP));
        c.drawCircle(cx, cy, r * 1.06f, corePaint);

        double coronaRad = Math.toRadians(rotDeg);
        float fx = cx + (float) Math.cos(coronaRad) * (r * 0.16f);
        float fy = cy + (float) Math.sin(coronaRad) * (r * 0.16f);
        corePaint.setShader(new RadialGradient(fx, fy, r * 0.62f,
                new int[]{0xDDFFFBEB, 0x66F59E0B, 0x00000000},
                new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP));
        c.drawCircle(fx, fy, r * 0.62f, corePaint);
        corePaint.setMaskFilter(null);
    }

    private void drawEmeraldMist(Canvas c, float cx, float cy, float r, int[] cols, float rotDeg, float d) {
        corePaint.setStyle(Paint.Style.FILL);
        corePaint.setShader(new RadialGradient(cx, cy, r * 1.02f,
                new int[]{0xCC6EE7B7, 0xBB10B981, 0x880D9488, 0x00000000},
                new float[]{0f, 0.42f, 0.78f, 1f}, Shader.TileMode.CLAMP));
        c.drawCircle(cx, cy, r * 1.02f, corePaint);

        corePaint.setMaskFilter(new BlurMaskFilter(Math.max(8f * d, r * 0.20f), BlurMaskFilter.Blur.NORMAL));
        for (int i = 0; i < 2; i++) {
            double rad = Math.toRadians(rotDeg + i * 180f);
            float mx = cx + (float) Math.cos(rad) * (r * 0.26f);
            float my = cy + (float) Math.sin(rad) * (r * 0.22f);
            int tint = i == 0 ? 0xAA06B6D4 : 0xAA34D399;
            corePaint.setShader(new RadialGradient(mx, my, r * 0.68f,
                    new int[]{tint, ThemeTokens.withAlpha(tint, 0x22), 0x00000000},
                    new float[]{0f, 0.60f, 1f}, Shader.TileMode.CLAMP));
            c.drawCircle(mx, my, r * 0.68f, corePaint);
        }
        corePaint.setMaskFilter(null);
    }

    private void drawNeonPrism(Canvas c, float cx, float cy, float r, int[] cols, float rotDeg, float d) {
        corePaint.setStyle(Paint.Style.FILL);
        corePaint.setShader(new RadialGradient(cx, cy, r,
                new int[]{0xAAFFFFFF, 0x7738BDF8, 0x66A855F7, 0x00000000},
                new float[]{0f, 0.45f, 0.80f, 1f}, Shader.TileMode.CLAMP));
        c.drawCircle(cx, cy, r, corePaint);

        // Refracted glass edge arcs
        ringPaint.setStyle(Paint.Style.STROKE);
        ringPaint.setStrokeWidth(Math.max(2.5f * d, r * 0.045f));
        SweepGradient prism = new SweepGradient(cx, cy, cols, null);
        prism.setLocalMatrix(rotMatrix);
        ringPaint.setShader(prism);
        c.drawCircle(cx, cy, r * 0.90f, ringPaint);
        ringPaint.setStrokeWidth(Math.max(1.8f * d, r * 0.03f));
        prism.setLocalMatrix(counterMatrix);
        c.drawCircle(cx, cy, r * 0.68f, ringPaint);
        ringPaint.setShader(null);
    }

    private void drawObsidianHalo(Canvas c, float cx, float cy, float r, int[] cols, float d) {
        // Smoked dark translucent core
        corePaint.setStyle(Paint.Style.FILL);
        corePaint.setShader(new RadialGradient(cx, cy, r * 0.94f,
                new int[]{0xEB1E293B, 0xDF0F172A, 0xC8070B12, 0x00000000},
                new float[]{0f, 0.55f, 0.88f, 1f}, Shader.TileMode.CLAMP));
        c.drawCircle(cx, cy, r * 0.94f, corePaint);

        // Razor-thin silver-white & ice-blue luminous outer halo ring
        ringPaint.setStyle(Paint.Style.STROKE);
        ringPaint.setStrokeWidth(Math.max(2.2f * d, r * 0.032f));
        SweepGradient halo = new SweepGradient(cx, cy, cols, null);
        halo.setLocalMatrix(rotMatrix);
        ringPaint.setShader(halo);
        c.drawCircle(cx, cy, r * 0.92f, ringPaint);
        ringPaint.setShader(null);
    }
}
