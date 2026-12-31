package com.cybertitanium.myra;

import android.content.Context;
import android.graphics.*;
import android.os.SystemClock;
import android.view.View;

/**
 * Continuous 60fps procedural AI orb rendered on Canvas with luminous additive ribbons,
 * 6 selectable styles (Aura, Glass, Boond, Aqeel, Rings, Chrome), size scaling, and
 * smooth transitions across Idle, Listening, Thinking, and Speaking states.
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

    private LiveClient liveClient;
    private volatile float ttsEnergy = 0f;

    OrbView(Context context) {
        super(context);
        setContentDescription("AQEEL AI animated orb");
        addPaint.setXfermode(addMode);
        setLayerType(LAYER_TYPE_HARDWARE, null);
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
        this.liveClient = client;
        float voiceOut = 0f;
        if (client != null && client.ready()) {
            PlaybackMeter.Pose pose = client.mouthPose();
            voiceOut = pose.open;
        }
        this.targetLevel = Math.max(Math.max(0f, Math.min(1f, micLevel)), Math.max(voiceOut, ttsEnergy));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;

        long now = SystemClock.elapsedRealtime();
        float dt = Math.min(0.05f, Math.max(0.001f, (now - lastTick) / 1000f));
        lastTick = now;

        // Smoothly interpolate state weights & audio energy
        float lTarget = state == State.LISTENING ? 1f : 0f;
        float tTarget = state == State.THINKING ? 1f : 0f;
        float sTarget = state == State.SPEAKING ? 1f : 0f;
        listenWeight += (lTarget - listenWeight) * Math.min(1f, dt * 6f);
        thinkWeight += (tTarget - thinkWeight) * Math.min(1f, dt * 6f);
        speakWeight += (sTarget - speakWeight) * Math.min(1f, dt * 6f);
        smoothLevel += (targetLevel - smoothLevel) * (targetLevel > smoothLevel ? 0.35f : 0.16f);

        float speed = motionEnabled
                ? (1.0f + listenWeight * 0.75f + thinkWeight * 1.45f + speakWeight * 1.15f + smoothLevel * 0.9f)
                : 0.0f;
        phase += dt * speed;

        float cx = w * 0.5f;
        float cy = h * 0.5f;
        float maxRadius = Math.min(w, h) * 0.38f;
        float stateBoost = 1.0f + listenWeight * 0.08f + speakWeight * (0.04f + smoothLevel * 0.07f);
        float breath = motionEnabled ? (float) Math.sin(phase * 1.6f) * 0.018f : 0f;
        float radius = Math.min(Math.min(w, h) * 0.47f, maxRadius * sizeScale * (stateBoost + breath));

        // Concentric outer glow rings when Listening / Speaking / Thinking
        drawOuterGlowAndRings(canvas, cx, cy, radius);

        // Clip to sphere
        canvas.save();
        clipPath.reset();
        clipPath.addCircle(cx, cy, radius, Path.Direction.CW);
        canvas.clipPath(clipPath);

        // Deep sphere core background
        paint.setStyle(Paint.Style.FILL);
        if ("Glass".equals(style)) {
            paint.setShader(new RadialGradient(cx - radius * 0.25f, cy - radius * 0.25f, radius * 1.35f,
                    new int[]{0xFF28436A, 0xFF0F1B33, 0xFF050A14}, new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP));
        } else if ("Chrome".equals(style)) {
            paint.setShader(new RadialGradient(cx - radius * 0.22f, cy - radius * 0.28f, radius * 1.3f,
                    new int[]{0xFFE2EEFF, 0xFF5D6C86, 0xFF151C2B, 0xFF060910}, new float[]{0f, 0.35f, 0.72f, 1f}, Shader.TileMode.CLAMP));
        } else {
            paint.setShader(new RadialGradient(cx, cy, radius * 1.05f,
                    new int[]{0xFF111322, 0xFF070912, 0xFF020307}, new float[]{0f, 0.65f, 1f}, Shader.TileMode.CLAMP));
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

        // Specular top glass arc + subtle vignette rim inside sphere
        paint.setStyle(Paint.Style.FILL);
        paint.setShader(new RadialGradient(cx, cy - radius * 0.58f, radius * 0.85f,
                new int[]{0x38FFFFFF, 0x0DFFFFFF, 0x00FFFFFF}, new float[]{0f, 0.45f, 1f}, Shader.TileMode.CLAMP));
        canvas.drawCircle(cx, cy, radius, paint);
        paint.setShader(null);

        canvas.restore();

        // Crisp translucent outer glass rim matching reference video
        ringPaint.setStyle(Paint.Style.STROKE);
        ringPaint.setStrokeWidth(Math.max(1.5f, radius * 0.025f));
        ringPaint.setShader(new LinearGradient(cx - radius, cy - radius, cx + radius, cy + radius,
                new int[]{0xB0FFFFFF, 0x33A8D8FF, 0x70FF88D0, 0x90FFFFFF}, null, Shader.TileMode.CLAMP));
        canvas.drawCircle(cx, cy, radius, ringPaint);
        ringPaint.setShader(null);

        if (isShown() && (motionEnabled || listenWeight > 0.02f || thinkWeight > 0.02f || speakWeight > 0.02f)) {
            postInvalidateOnAnimation();
        }
    }

    private void drawOuterGlowAndRings(Canvas canvas, float cx, float cy, float radius) {
        float active = Math.max(listenWeight, Math.max(thinkWeight * 0.85f, speakWeight));
        // Soft ambient halo behind sphere
        paint.setStyle(Paint.Style.FILL);
        int haloAlpha = Math.round(52 + active * 70 + smoothLevel * 45);
        int c1 = Color.argb(haloAlpha, 120, 95, 255);
        int c2 = Color.argb(haloAlpha / 2, 0, 215, 255);
        paint.setShader(new RadialGradient(cx, cy, radius * (1.42f + active * 0.25f),
                new int[]{c1, c2, 0x00000000}, new float[]{0.35f, 0.68f, 1f}, Shader.TileMode.CLAMP));
        canvas.drawCircle(cx, cy, radius * 1.7f, paint);
        paint.setShader(null);

        // Concentric pulse rings visible during Listening / Speaking / Thinking (video frames 00:07, 00:11)
        if (active > 0.02f) {
            ringPaint.setStyle(Paint.Style.STROKE);
            for (int i = 0; i < 3; i++) {
                float p = (phase * 0.45f + i / 3f) % 1f;
                float ringR = radius * (1.06f + p * (0.34f + smoothLevel * 0.14f));
                int alpha = Math.round((1f - p) * active * (95 + smoothLevel * 70));
                ringPaint.setStrokeWidth(Math.max(1.2f, radius * 0.018f));
                ringPaint.setColor(Color.argb(Math.max(0, Math.min(255, alpha)), 225, 240, 255));
                canvas.drawCircle(cx, cy, ringR, ringPaint);
            }
        }
    }

    private void drawRibbonCore(Canvas canvas, float cx, float cy, float radius, boolean aqeelPalette) {
        int[][] palettes = aqeelPalette
                ? new int[][]{
                    {0x00FF3B30, 0xFFFF3B30, 0xFFFF9500, 0x00FF9500},
                    {0x0000E5FF, 0xFF00E5FF, 0xFF7B5CFF, 0x007B5CFF},
                    {0x00FF2E93, 0xFFFF2E93, 0xFFFFD166, 0x00FFD166},
                    {0x0032FFD2, 0xFF32FFD2, 0xFF0099FF, 0x000099FF},
                    {0x00FF7A00, 0xFFFFC300, 0xFFFF2E93, 0x00FF2E93}
                }
                : new int[][]{
                    {0x0000F0FF, 0xFF00E5FF, 0xFF2EFFC7, 0x002EFFC7},
                    {0x00FF1E8A, 0xFFFF1E8A, 0xFFFF5E3A, 0x00FF5E3A},
                    {0x00FFB800, 0xFFFFC83D, 0xFF00E5FF, 0x0000E5FF},
                    {0x006A4DFF, 0xFF7A5CFF, 0xFFFF2EB2, 0x00FF2EB2},
                    {0x0000B4FF, 0xFF3BF0FF, 0xFFFF38B8, 0x00FF38B8}
                };

        float amp = 0.24f + listenWeight * 0.10f + speakWeight * (0.08f + smoothLevel * 0.22f) + thinkWeight * 0.06f;

        for (int i = 0; i < palettes.length; i++) {
            canvas.save();
            float baseAngle = i * 36f + (float) Math.sin(phase * (0.55f + i * 0.11f) + i) * 26f + thinkWeight * phase * 48f;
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

        // Bright luminous core intersection
        addPaint.setStyle(Paint.Style.FILL);
        addPaint.setShader(new RadialGradient(cx, cy, radius * (0.48f + smoothLevel * 0.16f),
                new int[]{0x99FFFFFF, 0x4480E8FF, 0x00000000}, null, Shader.TileMode.CLAMP));
        canvas.drawCircle(cx, cy, radius * 0.65f, addPaint);
        addPaint.setShader(null);
    }

    private void drawBoondStyle(Canvas canvas, float cx, float cy, float radius) {
        int[] colors = {0xFFFF2A85, 0xFF00E5FF, 0xFFFFB703, 0xFF7B2CBF, 0xFF06D6A0};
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
        int[] cols = {0xFF00E5FF, 0xFFFF2E93, 0xFFFFC300, 0xFF8338EC};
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
