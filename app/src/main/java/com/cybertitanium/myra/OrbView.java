package com.cybertitanium.myra;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.*;
import android.os.Build;
import android.os.SystemClock;
import android.view.View;
import android.view.animation.LinearInterpolator;

/**
 * Transparent living Liquid AI Orb with rotating SweepGradient + RadialGradient plasma core
 * and BlurMaskFilter glow (zero solid black background circle, zero hard outer border,
 * generous >= 28dp margin so top glow never clips).
 */
final class OrbView extends View {
    enum State { IDLE, LISTENING, THINKING, SPEAKING }

    static final String[] STYLES = {"Aura", "Glass", "Boond", "Aqeel", "Rings", "Chrome"};

    private final Paint glowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint addPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint sheenPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path wavePath = new Path();
    private final Matrix rotMatrix = new Matrix();

    private ThemeTokens theme;
    private State state = State.IDLE;
    private String style = "Aura";
    private float sizeScale = 1.0f;
    private boolean motionEnabled = true;

    private float targetLevel = 0f;
    private float smoothLevel = 0f;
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
        this.theme = ThemeTokens.of(new Prefs(context));
        setContentDescription("AQEEL AI animated orb");
        setBackgroundColor(Color.TRANSPARENT);
        setWillNotDraw(false);
        addPaint.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.ADD));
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

        breathAnimator = ValueAnimator.ofFloat(0.95f, 1.06f);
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
        if (orbStyle != null && !orbStyle.equals(this.style)) {
            this.style = orbStyle;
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

    private int[] orbColors() {
        if (theme != null && ThemeTokens.CRIMSON.equals(theme.name)) {
            return new int[]{0xFFFF2E4C, 0xFFFF7A00, 0xFF8B1E58, 0xFF00F0FF, 0xFFFF2E4C};
        }
        if (theme != null && ThemeTokens.AURORA.equals(theme.name)) {
            return new int[]{0xFF00F5D4, 0xFF00C2FF, 0xFF7000FF, 0xFF38BDF8, 0xFF00F5D4};
        }
        if (theme != null && ThemeTokens.PEARL.equals(theme.name)) {
            return new int[]{0xFF007AFF, 0xFF00D4FF, 0xFF7000FF, 0xFFFF7A00, 0xFF007AFF};
        }
        if (theme != null && ThemeTokens.OBSIDIAN.equals(theme.name)) {
            return new int[]{0xFF38BDF8, 0xFF818CF8, 0xFF00F0FF, 0xFF60A5FA, 0xFF38BDF8};
        }
        // Dusk default multi-color liquid neon palette
        return new int[]{0xFF00F0FF, 0xFFFF00E5, 0xFF7000FF, 0xFFFF7A00, 0xFF00F0FF};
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

        boolean animate = canAnimate();
        float active = Math.max(listenWeight, Math.max(thinkWeight * 0.9f, speakWeight));
        float speedBoost = animate ? (1.0f + listenWeight * 1.15f + thinkWeight * 1.45f + speakWeight * 1.25f + smoothLevel * 0.9f) : 0f;
        phase += dt * speedBoost;

        // Generous >= 28dp safe padding so blurred outer aura & listening scale (1.22x) never clip
        float d = getResources().getDisplayMetrics().density;
        float safePad = 28f * d;
        float cx = w * 0.5f;
        float cy = h * 0.5f;
        float maxHalf = Math.max(24f * d, (Math.min(w, h) * 0.5f) - safePad * 0.55f);
        float listenExpansion = 1.0f + (listenWeight * 0.22f) + (speakWeight * (0.14f + smoothLevel * 0.12f));
        float bScale = animate ? breathScale : 1.0f;
        float radius = Math.min(maxHalf * 0.86f, (maxHalf * 0.68f) * sizeScale * bScale * listenExpansion);

        int[] cols = orbColors();
        float rotDeg = animate ? (animAngle + phase * (18f + listenWeight * 65f + thinkWeight * 80f)) % 360f : 0f;

        // 1) Soft transparent multi-color BlurMaskFilter atmospheric glow (ZERO black circle)
        float glowRadius = Math.min(Math.min(w, h) * 0.495f, radius * (1.38f + active * 0.16f));
        glowPaint.setStyle(Paint.Style.FILL);
        float blurRad = Math.max(8f * d, radius * 0.22f);
        glowPaint.setMaskFilter(new BlurMaskFilter(blurRad, BlurMaskFilter.Blur.NORMAL));
        rotMatrix.setRotate(rotDeg, cx, cy);
        SweepGradient sweepGlow = new SweepGradient(cx, cy, cols, null);
        sweepGlow.setLocalMatrix(rotMatrix);
        glowPaint.setShader(sweepGlow);
        glowPaint.setAlpha(Math.round(92 + active * 68 + smoothLevel * 30));
        canvas.drawCircle(cx, cy, radius * 1.04f, glowPaint);
        glowPaint.setMaskFilter(null);
        glowPaint.setShader(null);
        glowPaint.setAlpha(255);

        // Soft ambient fade to zero at edge
        glowPaint.setShader(new RadialGradient(cx, cy, glowRadius,
                new int[]{ThemeTokens.withAlpha(cols[0], 0x55), ThemeTokens.withAlpha(cols[2], 0x33), 0x00000000},
                new float[]{0.35f, 0.72f, 1.0f}, Shader.TileMode.CLAMP));
        canvas.drawCircle(cx, cy, glowRadius, glowPaint);
        glowPaint.setShader(null);

        // 2) Soft translucent liquid sphere body (NO solid black circle, NO hard outer stroke!)
        glowPaint.setShader(new RadialGradient(cx - radius * 0.18f, cy - radius * 0.18f, radius * 1.15f,
                new int[]{
                        ThemeTokens.withAlpha(cols[0], "Chrome".equals(style) ? 0xCC : 0x88),
                        ThemeTokens.withAlpha(cols[2], 0x7A),
                        ThemeTokens.withAlpha(cols[1], 0x55),
                        0x00000000
                },
                new float[]{0.0f, 0.48f, 0.82f, 1.0f}, Shader.TileMode.CLAMP));
        canvas.drawCircle(cx, cy, radius, glowPaint);
        glowPaint.setShader(null);

        // 3) Layered flowing liquid-plasma waves rotated smoothly inside soft sphere
        drawLiquidRibbons(canvas, cx, cy, radius, cols, rotDeg, d);

        // 4) Top glass specular lens highlight (soft fade, zero hard outline)
        sheenPaint.setStyle(Paint.Style.FILL);
        sheenPaint.setShader(new RadialGradient(cx - radius * 0.15f, cy - radius * 0.42f, radius * 0.75f,
                new int[]{0x75FFFFFF, 0x22FFFFFF, 0x00FFFFFF},
                new float[]{0f, 0.45f, 1f}, Shader.TileMode.CLAMP));
        canvas.drawCircle(cx, cy, radius * 0.94f, sheenPaint);
        sheenPaint.setShader(null);

        // 5) Listening / active soft expanding aura ring (soft BlurMaskFilter, zero hard stroke)
        if (active > 0.02f) {
            sheenPaint.setStyle(Paint.Style.STROKE);
            sheenPaint.setStrokeWidth(Math.max(2.5f * d, radius * 0.05f));
            sheenPaint.setMaskFilter(new BlurMaskFilter(Math.max(4f * d, 5f * d), BlurMaskFilter.Blur.NORMAL));
            SweepGradient auraSweep = new SweepGradient(cx, cy, new int[]{
                    ThemeTokens.withAlpha(cols[0], Math.round(145 * active)),
                    ThemeTokens.withAlpha(cols[1], Math.round(145 * active)),
                    ThemeTokens.withAlpha(cols[2], Math.round(145 * active)),
                    ThemeTokens.withAlpha(cols[3], Math.round(145 * active)),
                    ThemeTokens.withAlpha(cols[0], Math.round(145 * active))
            }, null);
            auraSweep.setLocalMatrix(rotMatrix);
            sheenPaint.setShader(auraSweep);
            float maxAuraR = Math.min(Math.min(w, h) * 0.485f, radius * 1.24f);
            float pulseP = (phase * 0.55f) % 1f;
            float auraR = radius * 1.02f + pulseP * Math.max(4f * d, maxAuraR - radius * 1.02f);
            canvas.drawCircle(cx, cy, auraR, sheenPaint);
            sheenPaint.setMaskFilter(null);
            sheenPaint.setShader(null);
            sheenPaint.setStyle(Paint.Style.FILL);
        }

        if (animate && active > 0.02f && isAttachedToWindow()) {
            postInvalidateOnAnimation();
        }
    }

    private void drawLiquidRibbons(Canvas canvas, float cx, float cy, float radius, int[] cols, float rotDeg, float d) {
        int bandCount = "Rings".equals(style) ? 3 : "Glass".equals(style) ? 3 : 4;
        float amp = 0.22f + listenWeight * 0.10f + speakWeight * (0.08f + smoothLevel * 0.18f);

        for (int i = 0; i < bandCount; i++) {
            canvas.save();
            float angle = rotDeg * (0.7f + i * 0.22f) + i * 42f;
            canvas.rotate(angle, cx, cy);

            float waveShift = phase * (1.2f + i * 0.25f);
            float yOff = (float) Math.sin(phase * 0.85f + i * 1.4f) * radius * 0.16f;
            float bandAmp = radius * amp * (0.78f + 0.22f * (float) Math.sin(phase * 1.6f + i));
            float thickness = radius * (0.32f + 0.06f * (float) Math.cos(phase + i));

            wavePath.reset();
            int steps = 16;
            float left = cx - radius * 0.92f;
            float span = radius * 1.84f;
            for (int s = 0; s <= steps; s++) {
                float u = s / (float) steps;
                float x = left + u * span;
                float env = (float) Math.sin(u * Math.PI);
                float y = cy + yOff + (float) Math.sin(u * 4.2f + waveShift) * bandAmp * env;
                if (s == 0) wavePath.moveTo(x, y);
                else wavePath.lineTo(x, y);
            }
            for (int s = steps; s >= 0; s--) {
                float u = s / (float) steps;
                float x = left + u * span;
                float env = (float) Math.sin(u * Math.PI);
                float y = cy + yOff + (float) Math.cos(u * 3.6f - waveShift * 0.8f) * bandAmp * 0.65f * env + thickness * env;
                wavePath.lineTo(x, y);
            }
            wavePath.close();

            int cStart = ThemeTokens.withAlpha(cols[i % cols.length], 0);
            int cMid1 = cols[i % cols.length];
            int cMid2 = cols[(i + 1) % cols.length];
            int cEnd = ThemeTokens.withAlpha(cols[(i + 2) % cols.length], 0);

            addPaint.setStyle(Paint.Style.FILL);
            addPaint.setMaskFilter(new BlurMaskFilter(Math.max(3f * d, radius * 0.06f), BlurMaskFilter.Blur.NORMAL));
            addPaint.setShader(new LinearGradient(left, cy - bandAmp, left + span, cy + bandAmp,
                    new int[]{cStart, cMid1, cMid2, cEnd}, new float[]{0f, 0.35f, 0.70f, 1f}, Shader.TileMode.CLAMP));
            addPaint.setAlpha("Boond".equals(style) ? 185 : 210);
            canvas.drawPath(wavePath, addPaint);
            addPaint.setMaskFilter(null);
            addPaint.setShader(null);
            canvas.restore();
        }
    }
}
