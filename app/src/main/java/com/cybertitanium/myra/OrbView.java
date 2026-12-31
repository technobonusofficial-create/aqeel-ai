package com.cybertitanium.myra;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.*;
import android.os.Build;
import android.os.SystemClock;
import android.view.View;
import android.view.animation.LinearInterpolator;

/**
 * Clean, voice-synced transparent Liquid AI Orb:
 * - Layered SweepGradient + RadialGradient with smooth BlurMaskFilter
 * - Zero sharp star/polygon paths, zero overblown white patches, zero solid black circle
 * - Direct audio/voice amplitude lerp scaling + 7s rotation + 0.96..1.04 idle breathing
 * - Generous >= 28dp internal safe margin so glow and listening aura never clip.
 */
final class OrbView extends View {
    enum State { IDLE, LISTENING, THINKING, SPEAKING }

    static final String[] STYLES = {"Aura", "Glass", "Boond", "Aqeel", "Rings", "Chrome"};

    private final Paint orbPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint corePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ringPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Matrix rotMatrix = new Matrix();

    private ThemeTokens theme;
    private State state = State.IDLE;
    private String style = "Aura";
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
        this.theme = ThemeTokens.of(new Prefs(context));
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
            return new int[]{0xFFFF2E4C, 0xFFFF7A00, 0xFF8B1E58, 0xFF00D4FF, 0xFFFF2E4C};
        }
        if (theme != null && ThemeTokens.AURORA.equals(theme.name)) {
            return new int[]{0xFF00F5D4, 0xFF00C2FF, 0xFF7000FF, 0xFF38BDF8, 0xFF00F5D4};
        }
        if (theme != null && ThemeTokens.PEARL.equals(theme.name)) {
            return new int[]{0xFF007AFF, 0xFF38BDF8, 0xFF7C3AED, 0xFFF97316, 0xFF007AFF};
        }
        if (theme != null && ThemeTokens.OBSIDIAN.equals(theme.name)) {
            return new int[]{0xFF38BDF8, 0xFF6366F1, 0xFF00F0FF, 0xFF94A3B8, 0xFF38BDF8};
        }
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

        float audioLevel = Math.max(smoothLevel, Math.max(listenWeight * 0.35f, speakWeight * 0.45f));
        float targetScale = 1.0f + (audioLevel * 0.28f);
        currentScale += (targetScale - currentScale) * 0.18f;

        boolean animate = canAnimate();
        float active = Math.max(listenWeight, Math.max(thinkWeight * 0.9f, speakWeight));
        float speedBoost = animate ? (1.0f + listenWeight * 1.15f + thinkWeight * 1.45f + speakWeight * 1.25f + smoothLevel * 0.85f) : 0f;
        phase += dt * speedBoost;

        float d = getResources().getDisplayMetrics().density;
        float safePad = 28f * d;
        float cx = w * 0.5f;
        float cy = h * 0.5f;
        float maxRadius = Math.max(24f * d, (Math.min(w, h) * 0.5f) - safePad * 0.65f);
        float baseRadius = Math.min(maxRadius * 0.78f, (maxRadius * 0.66f) * sizeScale * (animate ? breathScale : 1.0f));

        int[] cols = orbColors();
        float rotDeg = animate ? (animAngle + phase * (16f + listenWeight * 60f + thinkWeight * 75f)) % 360f : 0f;

        canvas.save();
        if (animate) {
            canvas.scale(currentScale, currentScale, cx, cy);
        }

        // 1) Soft blurred outer atmospheric glow (zero hard edge, zero solid black)
        float blurR = Math.max(10f * d, baseRadius * 0.26f);
        orbPaint.setStyle(Paint.Style.FILL);
        orbPaint.setMaskFilter(new BlurMaskFilter(blurR, BlurMaskFilter.Blur.NORMAL));
        rotMatrix.setRotate(rotDeg, cx, cy);
        SweepGradient sweep = new SweepGradient(cx, cy, cols, null);
        sweep.setLocalMatrix(rotMatrix);
        orbPaint.setShader(sweep);
        orbPaint.setAlpha(Math.round((theme != null && theme.light ? 120 : 108) + active * 64));
        canvas.drawCircle(cx, cy, baseRadius * 1.06f, orbPaint);
        orbPaint.setMaskFilter(null);
        orbPaint.setAlpha(255);

        // 2) Smooth rotating multi-color translucent orb body (layered SweepGradient + RadialGradient, zero sharp edges)
        corePaint.setStyle(Paint.Style.FILL);
        corePaint.setShader(new RadialGradient(cx, cy, baseRadius * 1.04f,
                new int[]{
                        ThemeTokens.withAlpha(cols[0], 0xD8),
                        ThemeTokens.withAlpha(cols[2], 0xB0),
                        ThemeTokens.withAlpha(cols[1], 0x55),
                        0x00000000
                },
                new float[]{0.0f, 0.45f, 0.78f, 1.0f}, Shader.TileMode.CLAMP));
        canvas.drawCircle(cx, cy, baseRadius * 1.04f, corePaint);

        // Orbiting smooth translucent plasma lobes (pure circles with soft blur, zero polygon/star geometry)
        float lobeSpread = baseRadius * ("Rings".equals(style) ? 0.34f : 0.24f);
        corePaint.setMaskFilter(new BlurMaskFilter(Math.max(6f * d, baseRadius * 0.16f), BlurMaskFilter.Blur.NORMAL));
        for (int i = 0; i < 3; i++) {
            double rad = Math.toRadians(rotDeg * (1.0f + i * 0.25f) + i * 120f);
            float lx = cx + (float) Math.cos(rad) * lobeSpread;
            float ly = cy + (float) Math.sin(rad) * lobeSpread;
            int cA = cols[(i + 1) % cols.length];
            corePaint.setShader(new RadialGradient(lx, ly, baseRadius * 0.72f,
                    new int[]{ThemeTokens.withAlpha(cA, 0x99), ThemeTokens.withAlpha(cA, 0x33), 0x00000000},
                    new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP));
            canvas.drawCircle(lx, ly, baseRadius * 0.72f, corePaint);
        }
        corePaint.setMaskFilter(null);

        // 3) Restrained subtle glass depth highlight (no overblown white patch)
        corePaint.setShader(new RadialGradient(cx - baseRadius * 0.22f, cy - baseRadius * 0.30f, baseRadius * 0.62f,
                new int[]{0x42FFFFFF, 0x12FFFFFF, 0x00FFFFFF},
                new float[]{0f, 0.5f, 1f}, Shader.TileMode.CLAMP));
        canvas.drawCircle(cx, cy, baseRadius * 0.88f, corePaint);
        corePaint.setShader(null);

        // 4) Soft blurred aura ring during Listening / Speaking / Thinking
        if (active > 0.02f) {
            ringPaint.setStyle(Paint.Style.STROKE);
            ringPaint.setStrokeWidth(Math.max(3f * d, baseRadius * 0.055f));
            ringPaint.setMaskFilter(new BlurMaskFilter(Math.max(5f * d, 6f * d), BlurMaskFilter.Blur.NORMAL));
            SweepGradient aura = new SweepGradient(cx, cy, new int[]{
                    ThemeTokens.withAlpha(cols[0], Math.round(140 * active)),
                    ThemeTokens.withAlpha(cols[1], Math.round(140 * active)),
                    ThemeTokens.withAlpha(cols[2], Math.round(140 * active)),
                    ThemeTokens.withAlpha(cols[3], Math.round(140 * active)),
                    ThemeTokens.withAlpha(cols[0], Math.round(140 * active))
            }, null);
            aura.setLocalMatrix(rotMatrix);
            ringPaint.setShader(aura);
            float pulseP = (phase * 0.55f) % 1f;
            float auraR = baseRadius * (0.98f + pulseP * 0.24f);
            canvas.drawCircle(cx, cy, auraR, ringPaint);
            ringPaint.setMaskFilter(null);
            ringPaint.setShader(null);
        }

        canvas.restore();

        if (animate && active > 0.02f && isAttachedToWindow()) {
            postInvalidateOnAnimation();
        }
    }
}
