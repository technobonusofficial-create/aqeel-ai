package com.cybertitanium.myra;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.*;
import android.os.Build;
import android.os.SystemClock;
import android.view.View;

/**
 * Continuous procedural AI orb rendered directly on transparent Canvas with a strict 1:1 circular
 * clip and bounded circular outer glow so no rectangular/square background artifact can appear
 * against light (Pearl) or dark (Dusk/Crimson) themes.
 */
final class OrbView extends View {
    enum State { IDLE, LISTENING, THINKING, SPEAKING }

    static final String[] STYLES = {"Aura", "Glass", "Boond", "Aqeel", "Rings", "Chrome"};

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint addPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ringPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path clipPath = new Path();
    private final Path wavePath = new Path();
    private final PorterDuffXfermode addMode = new PorterDuffXfermode(PorterDuff.Mode.ADD);

    private State state = State.IDLE;
    private String style = "Aura";
    private float sizeScale = 1.0f;
    private boolean motionEnabled = true;

    private float targetLevel = 0f;
    private float smoothLevel = 0f;
    private float listenWeight = 0f;
    private float thinkWeight = 0f;
    private float speakWeight = 0f;
    private float phase = 0f;
    private long lastTick = SystemClock.elapsedRealtime();

    private volatile float ttsEnergy = 0f;
    private ThemeTokens theme;

    OrbView(Context context) {
        super(context);
        this.theme = ThemeTokens.of(new Prefs(context));
        setContentDescription("AQEEL AI animated orb");
        setBackgroundColor(Color.TRANSPARENT);
        setWillNotDraw(false);
        addPaint.setXfermode(addMode);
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
        this.motionEnabled = enabled;
        invalidate();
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
    }

    private boolean canAnimate() {
        if (!motionEnabled) return false;
        if (Build.VERSION.SDK_INT >= 26) {
            try { return ValueAnimator.areAnimatorsEnabled(); }
            catch (Exception ignored) {}
        }
        return true;
    }

    @Override
    protected void onWindowVisibilityChanged(int visibility) {
        super.onWindowVisibilityChanged(visibility);
        if (visibility == VISIBLE) {
            lastTick = SystemClock.elapsedRealtime();
            postInvalidateOnAnimation();
        }
    }

    @Override
    protected void onVisibilityChanged(View changedView, int visibility) {
        super.onVisibilityChanged(changedView, visibility);
        if (visibility == VISIBLE) {
            lastTick = SystemClock.elapsedRealtime();
            postInvalidateOnAnimation();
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

        boolean animate = canAnimate();
        float speed = animate
                ? (0.95f + listenWeight * 0.80f + thinkWeight * 1.45f + speakWeight * 1.15f + smoothLevel * 0.85f)
                : 0.0f;
        phase += dt * speed;

        // Centered 1:1 circular region with >= 24dp margin so blurred neon glow & aura never clip at edges
        float d = getResources().getDisplayMetrics().density;
        float safePad = 24f * d;
        float cx = w * 0.5f;
        float cy = h * 0.5f;
        float availRadius = Math.max(24f * d, (Math.min(w, h) * 0.5f) - safePad * 0.5f);
        float baseRadius = availRadius * 0.72f;
        float stateBoost = 1.0f + listenWeight * 0.06f + speakWeight * (0.04f + smoothLevel * 0.06f);
        float breath = animate ? (float) Math.sin(phase * 1.5f) * 0.015f : 0f;
        float radius = Math.min(availRadius * 0.82f, baseRadius * sizeScale * (stateBoost + breath));
        float glowLimit = Math.min(w, h) * 0.5f + safePad * 0.45f;

        // 1) Unclipped rotating SweepGradient neon aura + pulsing RadialGradient outer glow
        drawOuterGlowAndRings(canvas, cx, cy, radius, glowLimit, d);

        // 2) Strict circular clip for sphere core, layered ribbons, and specular highlights
        canvas.save();
        clipPath.reset();
        clipPath.addCircle(cx, cy, radius, Path.Direction.CW);
        canvas.clipPath(clipPath);

        paint.setStyle(Paint.Style.FILL);
        if ("Glass".equals(style)) {
            paint.setShader(new RadialGradient(cx - radius * 0.25f, cy - radius * 0.25f, radius * 1.32f,
                    new int[]{0xFF28436A, 0xFF0F1B33, 0xFF050A14}, new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP));
        } else if ("Chrome".equals(style)) {
            paint.setShader(new RadialGradient(cx - radius * 0.22f, cy - radius * 0.28f, radius * 1.28f,
                    new int[]{0xFFE2EEFF, 0xFF5D6C86, 0xFF151C2B, 0xFF060910}, new float[]{0f, 0.35f, 0.72f, 1f}, Shader.TileMode.CLAMP));
        } else {
            paint.setShader(new RadialGradient(cx, cy, radius,
                    new int[]{0xFF0D1120, 0xFF060811, 0xFF020307}, new float[]{0f, 0.65f, 1f}, Shader.TileMode.CLAMP));
        }
        canvas.drawCircle(cx, cy, radius, paint);
        paint.setShader(null);

        if ("Rings".equals(style)) {
            drawRingsStyle(canvas, cx, cy, radius);
        } else if ("Chrome".equals(style)) {
            drawChromeStyle(canvas, cx, cy, radius);
        } else if ("Glass".equals(style)) {
            drawGlassStyle(canvas, cx, cy, radius);
        } else if ("Boond".equals(style)) {
            drawBoondStyle(canvas, cx, cy, radius);
        } else if ("Aqeel".equals(style)) {
            drawRibbonCore(canvas, cx, cy, radius, true);
        } else {
            drawRibbonCore(canvas, cx, cy, radius, false);
        }

        // Top glass specular sheen inside the sphere
        paint.setStyle(Paint.Style.FILL);
        paint.setShader(new RadialGradient(cx, cy - radius * 0.56f, radius * 0.82f,
                new int[]{0x3CFFFFFF, 0x10FFFFFF, 0x00FFFFFF}, new float[]{0f, 0.45f, 1f}, Shader.TileMode.CLAMP));
        canvas.drawCircle(cx, cy, radius, paint);
        paint.setShader(null);

        canvas.restore();

        // 3) Crisp rotating neon SweepGradient outer rim (Dusk default & theme-matched)
        ringPaint.setStyle(Paint.Style.STROKE);
        ringPaint.setStrokeWidth(Math.max(1.8f, radius * 0.028f));
        Matrix rimRot = new Matrix();
        rimRot.setRotate(phase * 48f, cx, cy);
        SweepGradient rimSweep = new SweepGradient(cx, cy, orbRimColors(), null);
        rimSweep.setLocalMatrix(rimRot);
        ringPaint.setShader(rimSweep);
        canvas.drawCircle(cx, cy, radius, ringPaint);
        ringPaint.setShader(null);

        if (isShown() && getWindowVisibility() == VISIBLE
                && (animate || listenWeight > 0.02f || thinkWeight > 0.02f || speakWeight > 0.02f)) {
            postInvalidateOnAnimation();
        }
    }

    private int[] orbRimColors() {
        if (theme != null && ThemeTokens.CRIMSON.equals(theme.name)) {
            return new int[]{0xFFFF2E4C, 0xFFFF7A00, 0xFF7000FF, 0xFF00F0FF, 0xFFFF2E4C};
        }
        if (theme != null && ThemeTokens.AURORA.equals(theme.name)) {
            return new int[]{0xFF00F5D4, 0xFF00B4FF, 0xFF7000FF, 0xFF38BDF8, 0xFF00F5D4};
        }
        if (theme != null && ThemeTokens.PEARL.equals(theme.name)) {
            return new int[]{0xFF007AFF, 0xFF00D4FF, 0xFFA855F7, 0xFFFF7A00, 0xFF007AFF};
        }
        if (theme != null && ThemeTokens.OBSIDIAN.equals(theme.name)) {
            return new int[]{0xFF38BDF8, 0xFF818CF8, 0xFF00F0FF, 0xFF94A3B8, 0xFF38BDF8};
        }
        // Dusk default neon palette: #00F0FF, #FF00E5, #7000FF, #FF7A00
        return new int[]{0xFF00F0FF, 0xFFFF00E5, 0xFF7000FF, 0xFFFF7A00, 0xFF00F0FF};
    }

    private void drawOuterGlowAndRings(Canvas canvas, float cx, float cy, float radius, float glowLimit, float d) {
        float active = Math.max(listenWeight, Math.max(thinkWeight * 0.85f, speakWeight));
        float pulseScale = 1.32f + active * 0.16f + smoothLevel * 0.08f;
        float glowRadius = Math.min(glowLimit, radius * pulseScale);
        if (glowRadius > radius) {
            paint.setStyle(Paint.Style.FILL);
            int haloAlpha = Math.round(64 + active * 74 + smoothLevel * 42);
            int[] cols = orbRimColors();
            int c1 = ThemeTokens.withAlpha(cols[0], Math.min(185, haloAlpha));
            int c2 = ThemeTokens.withAlpha(cols[2], Math.min(130, haloAlpha / 2));
            paint.setShader(new RadialGradient(cx, cy, glowRadius,
                    new int[]{c1, c2, 0x00000000},
                    new float[]{Math.min(0.62f, radius / glowRadius), 0.82f, 1.0f},
                    Shader.TileMode.CLAMP));
            canvas.drawCircle(cx, cy, glowRadius, paint);
            paint.setShader(null);

            if (active > 0.02f) {
                ringPaint.setStyle(Paint.Style.STROKE);
                ringPaint.setStrokeWidth(Math.max(4f * d, radius * 0.08f));
                Matrix m = new Matrix();
                m.setRotate(phase * 64f, cx, cy);
                SweepGradient aura = new SweepGradient(cx, cy, new int[]{
                        ThemeTokens.withAlpha(cols[0], Math.round(135 * active)),
                        ThemeTokens.withAlpha(cols[1], Math.round(135 * active)),
                        ThemeTokens.withAlpha(cols[2], Math.round(135 * active)),
                        ThemeTokens.withAlpha(cols[3], Math.round(135 * active)),
                        ThemeTokens.withAlpha(cols[0], Math.round(135 * active))
                }, null);
                aura.setLocalMatrix(m);
                ringPaint.setShader(aura);
                ringPaint.setMaskFilter(new BlurMaskFilter(Math.max(6f, 8f * d), BlurMaskFilter.Blur.NORMAL));
                canvas.drawCircle(cx, cy, radius * 1.08f, ringPaint);
                ringPaint.setMaskFilter(null);
                ringPaint.setShader(null);
            }
        }

        if (active > 0.02f) {
            ringPaint.setStyle(Paint.Style.STROKE);
            ringPaint.setShader(null);
            float span = Math.max(8f * d, glowLimit - radius * 1.05f);
            for (int i = 0; i < 3; i++) {
                float p = (phase * 0.45f + i / 3f) % 1f;
                float ringR = radius * 1.04f + p * span * (0.78f + smoothLevel * 0.22f);
                if (ringR >= glowLimit) continue;
                int alpha = Math.round((1f - p) * active * (96 + smoothLevel * 64));
                ringPaint.setStrokeWidth(Math.max(1.2f, radius * 0.018f));
                ringPaint.setColor(Color.argb(Math.max(0, Math.min(255, alpha)), 220, 238, 255));
                canvas.drawCircle(cx, cy, ringR, ringPaint);
            }
        }
    }

    private void drawRibbonCore(Canvas canvas, float cx, float cy, float radius, boolean aqeelPalette) {
        int[][] palettes = aqeelPalette
                ? new int[][]{
                    {0x00FF3B30, 0xFFFF3B30, 0xFFFF9500, 0x00FF9500},
                    {0x0000E5FF, 0xFF00E5FF, 0xFF7B5CFF, 0x007B5CFF},
                    {0x00FF2E93, 0xFFFF2E93, 0xFFFFFFFF, 0x00FFFFFF},
                    {0x0032FFD2, 0xFF32FFD2, 0xFF0099FF, 0x000099FF},
                    {0x008A5CFF, 0xFF56C8FF, 0xFFFF2E93, 0x00FF2E93}
                }
                : new int[][]{
                    {0x0000F0FF, 0xFF00E5FF, 0xFF56B4FF, 0x0056B4FF},
                    {0x00FF1E8A, 0xFFFF2E9D, 0xFFFF8CE0, 0x00FF8CE0},
                    {0x005C4DFF, 0xFF7A5CFF, 0xFF00E5FF, 0x0000E5FF},
                    {0x0000B4FF, 0xFF9DF0FF, 0xFFFFFFFF, 0x00FFFFFF},
                    {0x00FF38B8, 0xFF8C52FF, 0xFF00E5FF, 0x0000E5FF}
                };

        float amp = 0.24f + listenWeight * 0.10f + speakWeight * (0.08f + smoothLevel * 0.22f) + thinkWeight * 0.08f;

        for (int i = 0; i < palettes.length; i++) {
            canvas.save();
            float baseAngle = i * 36f + (float) Math.sin(phase * (0.55f + i * 0.11f) + i) * 26f + thinkWeight * phase * 52f;
            canvas.rotate(baseAngle, cx, cy);

            float waveShift = phase * (1.25f + i * 0.23f);
            float yOff = (float) Math.sin(phase * 0.9f + i * 1.3f) * radius * 0.16f;
            float bandAmp = radius * amp * (0.82f + 0.25f * (float) Math.sin(phase * 1.7f + i));
            float thickness = radius * (0.34f + 0.08f * (float) Math.cos(phase + i));

            wavePath.reset();
            int steps = 18;
            float left = cx - radius * 1.15f;
            float span = radius * 2.3f;
            for (int s = 0; s <= steps; s++) {
                float u = s / (float) steps;
                float x = left + u * span;
                float env = (float) Math.sin(u * Math.PI);
                float y = cy + yOff + (float) Math.sin(u * 4.4f + waveShift) * bandAmp * env;
                if (s == 0) wavePath.moveTo(x, y);
                else wavePath.lineTo(x, y);
            }
            for (int s = steps; s >= 0; s--) {
                float u = s / (float) steps;
                float x = left + u * span;
                float env = (float) Math.sin(u * Math.PI);
                float y = cy + yOff + (float) Math.cos(u * 3.8f - waveShift * 0.85f) * bandAmp * 0.7f * env + thickness * env;
                wavePath.lineTo(x, y);
            }
            wavePath.close();

            addPaint.setStyle(Paint.Style.FILL);
            addPaint.setShader(new LinearGradient(left, cy - bandAmp, left + span, cy + bandAmp,
                    palettes[i], new float[]{0f, 0.35f, 0.68f, 1f}, Shader.TileMode.CLAMP));
            addPaint.setAlpha(215);
            canvas.drawPath(wavePath, addPaint);
            addPaint.setShader(null);
            canvas.restore();
        }

        addPaint.setStyle(Paint.Style.FILL);
        addPaint.setShader(new RadialGradient(cx, cy, radius * (0.46f + smoothLevel * 0.16f),
                new int[]{0x99FFFFFF, 0x4480E8FF, 0x00000000}, null, Shader.TileMode.CLAMP));
        canvas.drawCircle(cx, cy, radius * 0.62f, addPaint);
        addPaint.setShader(null);
    }

    private void drawBoondStyle(Canvas canvas, float cx, float cy, float radius) {
        int[] colors = {0xFFFF2A85, 0xFF00E5FF, 0xFF56B4FF, 0xFF7B2CBF, 0xFFFFFFFF};
        for (int i = 0; i < colors.length; i++) {
            double ang = phase * (0.7 + i * 0.15) + i * 1.256;
            float dist = radius * (0.28f + 0.16f * (float) Math.sin(phase * 1.4f + i) + smoothLevel * 0.12f);
            float bx = cx + (float) Math.cos(ang) * dist;
            float by = cy + (float) Math.sin(ang * 1.2) * dist;
            float br = radius * (0.46f + 0.12f * (float) Math.cos(phase + i));
            addPaint.setStyle(Paint.Style.FILL);
            addPaint.setShader(new RadialGradient(bx, by, br,
                    new int[]{colors[i], colors[i] & 0x66FFFFFF, 0x00000000}, new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP));
            canvas.drawCircle(bx, by, br, addPaint);
        }
        addPaint.setShader(null);
    }

    private void drawGlassStyle(Canvas canvas, float cx, float cy, float radius) {
        for (int i = 0; i < 4; i++) {
            canvas.save();
            canvas.rotate(i * 45f + phase * (16f + i * 6f), cx, cy);
            addPaint.setStyle(Paint.Style.STROKE);
            addPaint.setStrokeWidth(radius * (0.14f + smoothLevel * 0.06f));
            addPaint.setShader(new SweepGradient(cx, cy,
                    new int[]{0x44A8E6FF, 0xAAFFFFFF, 0x44FFB6E6, 0x8864DFDF, 0x44A8E6FF}, null));
            RectF oval = new RectF(cx - radius * 0.72f, cy - radius * (0.34f + i * 0.08f),
                    cx + radius * 0.72f, cy + radius * (0.34f + i * 0.08f));
            canvas.drawOval(oval, addPaint);
            canvas.restore();
        }
        addPaint.setShader(null);
    }

    private void drawRingsStyle(Canvas canvas, float cx, float cy, float radius) {
        int[] cols = {0xFF00E5FF, 0xFFFF2E93, 0xFFFFFFFF, 0xFF8338EC};
        for (int i = 0; i < cols.length; i++) {
            canvas.save();
            canvas.rotate(i * 42f + phase * (28f + i * 12f), cx, cy);
            float tilt = 0.35f + 0.35f * (float) Math.abs(Math.sin(phase * 0.7f + i));
            float r = radius * (0.78f - i * 0.11f + smoothLevel * 0.06f);
            addPaint.setStyle(Paint.Style.STROKE);
            addPaint.setStrokeWidth(Math.max(2f, radius * (0.045f + smoothLevel * 0.03f)));
            addPaint.setColor(cols[i]);
            canvas.drawOval(new RectF(cx - r, cy - r * tilt, cx + r, cy + r * tilt), addPaint);
            canvas.restore();
        }
    }

    private void drawChromeStyle(Canvas canvas, float cx, float cy, float radius) {
        float shift = (float) Math.sin(phase * 0.9f) * radius * 0.28f;
        paint.setStyle(Paint.Style.FILL);
        paint.setShader(new LinearGradient(cx - radius, cy - radius + shift, cx + radius, cy + radius - shift,
                new int[]{0xFFF4F8FF, 0xFF8496B0, 0xFF121826, 0xFF56D4FF, 0xFFFF88C8, 0xFFCBD9ED},
                new float[]{0f, 0.25f, 0.52f, 0.70f, 0.86f, 1f}, Shader.TileMode.CLAMP));
        canvas.drawCircle(cx, cy, radius * 0.96f, paint);
        paint.setShader(null);
        addPaint.setStyle(Paint.Style.STROKE);
        addPaint.setStrokeWidth(radius * 0.08f);
        addPaint.setColor(0x55FFFFFF);
        canvas.drawArc(new RectF(cx - radius * 0.76f, cy - radius * 0.76f, cx + radius * 0.76f, cy + radius * 0.76f),
                200 + phase * 20f, 90, false, addPaint);
    }
}
