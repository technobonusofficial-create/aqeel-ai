package com.cybertitanium.myra;

import android.content.Context;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.os.SystemClock;
import android.view.*;
import android.widget.*;

final class Ui {
    final Context c;
    ThemeTokens theme;
    static final int WHITE = 0xFFF3F6FE, MUTED = 0xFF8797B2, BLUE = 0xFF62C6FF;

    Ui(Context c) {
        this.c = c;
        this.theme = ThemeTokens.of(new Prefs(c));
    }

    void refreshTheme() {
        this.theme = ThemeTokens.of(new Prefs(c));
    }

    /** Configure edge-to-edge transparent system bars with zero dark rectangular scrim behind nav. */
    static void applyEdgeToEdge(android.app.Activity activity, ThemeTokens t) {
        android.view.Window w = activity.getWindow();
        if (android.os.Build.VERSION.SDK_INT >= 30) {
            w.setDecorFitsSystemWindows(false);
        } else {
            int layoutFlags = View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                    | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                    | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN;
            w.getDecorView().setSystemUiVisibility(w.getDecorView().getSystemUiVisibility() | layoutFlags);
        }
        w.setStatusBarColor(Color.TRANSPARENT);
        w.setNavigationBarColor(Color.TRANSPARENT);
        if (android.os.Build.VERSION.SDK_INT >= 29) {
            w.setStatusBarContrastEnforced(false);
            w.setNavigationBarContrastEnforced(false);
        }
        if (android.os.Build.VERSION.SDK_INT >= 26) {
            int vis = w.getDecorView().getSystemUiVisibility();
            if (t.light) {
                vis |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
            } else {
                vis &= ~(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
            }
            w.getDecorView().setSystemUiVisibility(vis);
        }
    }

    int dp(float n) {
        return Math.round(n * c.getResources().getDisplayMetrics().density);
    }

    GradientDrawable shape(int color, int radius, int stroke) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(radius));
        if (stroke != 0) d.setStroke(Math.max(1, dp(1)), stroke);
        return d;
    }

    GradientDrawable gradient(int[] colors, int radius, int stroke) {
        GradientDrawable d = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, colors);
        d.setCornerRadius(dp(radius));
        if (stroke != 0) d.setStroke(Math.max(1, dp(1)), stroke);
        return d;
    }

    /** Layered translucent liquid-glass drawable with top specular refraction highlight and hairline border. */
    private android.graphics.drawable.Drawable liquidSurface(int topColor, int bottomColor, int radiusDp, int strokeColor) {
        float r = dp(radiusDp);
        GradientDrawable base = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{topColor, bottomColor});
        base.setCornerRadius(r);
        base.setStroke(Math.max(1, dp(1)), strokeColor);

        GradientDrawable sheen = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{theme.highlight, theme.light ? 0x22FFFFFF : 0x0CFFFFFF, 0x00000000});
        sheen.setCornerRadii(new float[]{r, r, r, r, 0, 0, 0, 0});

        android.graphics.drawable.LayerDrawable layers = new android.graphics.drawable.LayerDrawable(
                new android.graphics.drawable.Drawable[]{base, sheen});
        int pad = Math.max(1, dp(1));
        layers.setLayerInset(1, pad, pad, pad, dp(Math.max(8, radiusDp)));
        return layers;
    }

    android.graphics.drawable.Drawable glassCard(int radius) {
        return liquidSurface(theme.glassTop, theme.glassBottom, radius, theme.glassBorderTop);
    }

    android.graphics.drawable.Drawable colorfulGlassCard(int radius, int variant) {
        int c1, c2;
        switch (Math.abs(variant) % 3) {
            case 1:
                c1 = theme.cardTintB1;
                c2 = theme.cardTintB2;
                break;
            case 2:
                c1 = theme.cardTintC1;
                c2 = theme.cardTintC2;
                break;
            default:
                c1 = theme.cardTintA1;
                c2 = theme.cardTintA2;
                break;
        }
        return liquidSurface(c1, c2, radius, theme.border);
    }

    android.graphics.drawable.Drawable glassDetailRow(int radius) {
        return liquidSurface(theme.rowGlassTop, theme.rowGlassBottom, radius, theme.rowGlassBorder);
    }

    /** Primary high-contrast Save / Apply button distinct from glass cards and secondary pills. */
    static final class SaveButton extends LinearLayout {
        enum VisualState { DISABLED, READY, SAVING, SAVED, ERROR }

        private final ThemeTokens theme;
        private final String baseLabel;
        private final Icon icon;
        private final TextView labelTv;
        private final Ui ui;
        private VisualState state = VisualState.DISABLED;

        SaveButton(Ui ui, String label, Runnable onClick) {
            super(ui.c);
            this.ui = ui;
            this.theme = ui.theme;
            this.baseLabel = label;
            setOrientation(HORIZONTAL);
            setGravity(Gravity.CENTER);
            setMinimumHeight(ui.dp(48));
            setPadding(ui.dp(16), ui.dp(12), ui.dp(16), ui.dp(12));
            setClickable(true);
            setFocusable(true);

            icon = new Icon(ui.c, "save", theme.saveText);
            addView(icon, new LayoutParams(ui.dp(18), ui.dp(18)));

            View gap = new View(ui.c);
            addView(gap, new LayoutParams(ui.dp(8), 1));

            labelTv = ui.text(label, 14, theme.saveText);
            labelTv.setTypeface(android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.BOLD));
            labelTv.setMaxLines(1);
            labelTv.setEllipsize(android.text.TextUtils.TruncateAt.END);
            addView(labelTv);

            setOnClickListener(v -> {
                if (state == VisualState.READY || state == VisualState.ERROR) {
                    onClick.run();
                }
            });
            setVisualState(VisualState.DISABLED, null);
        }

        void setVisualState(VisualState next, String overrideText) {
            this.state = next;
            boolean active = next == VisualState.READY || next == VisualState.ERROR;
            setEnabled(active);
            setClickable(active);

            if (next == VisualState.READY) {
                GradientDrawable bg = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                        new int[]{theme.saveGradStart, theme.saveGradEnd});
                bg.setCornerRadius(ui.dp(16));
                bg.setStroke(Math.max(1, ui.dp(1)), 0x66FFFFFF);
                setBackground(bg);
                icon.setType("save");
                icon.setTint(theme.saveText);
                labelTv.setTextColor(theme.saveText);
                labelTv.setText(overrideText != null ? overrideText : baseLabel);
                setAlpha(1f);
            } else if (next == VisualState.SAVING) {
                GradientDrawable bg = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                        new int[]{theme.saveGradStart, theme.saveGradEnd});
                bg.setCornerRadius(ui.dp(16));
                setBackground(bg);
                icon.setType("save");
                icon.setTint(theme.saveText);
                labelTv.setTextColor(theme.saveText);
                labelTv.setText(overrideText != null ? overrideText : "Saving…");
                setAlpha(0.75f);
            } else if (next == VisualState.SAVED) {
                GradientDrawable bg = ui.shape(theme.light ? 0x22139A67 : 0x3026B87A, 16, theme.accentGreen);
                setBackground(bg);
                icon.setType("check");
                icon.setTint(theme.accentGreen);
                labelTv.setTextColor(theme.accentGreen);
                labelTv.setText(overrideText != null ? overrideText : "Saved");
                setAlpha(1f);
            } else if (next == VisualState.ERROR) {
                GradientDrawable bg = ui.shape(ui.theme.light ? 0x24B82520 : 0x38B82520, 16, ui.theme.error);
                setBackground(bg);
                icon.setType("save");
                icon.setTint(theme.textPrimary);
                labelTv.setTextColor(theme.textPrimary);
                labelTv.setText(overrideText != null ? overrideText : "Retry " + baseLabel);
                setAlpha(1f);
            } else {
                GradientDrawable bg = ui.shape(theme.saveDisabledBg, 16, theme.saveDisabledBorder);
                setBackground(bg);
                icon.setType("save");
                icon.setTint(theme.saveDisabledText);
                labelTv.setTextColor(theme.saveDisabledText);
                labelTv.setText(overrideText != null ? overrideText : baseLabel);
                setAlpha(0.85f);
            }
            setContentDescription(labelTv.getText());
        }
    }

    android.graphics.drawable.Drawable glassActivePill(int radius) {
        return liquidSurface(theme.glassActive, theme.glassBottom, radius, theme.primaryAccent);
    }

    android.graphics.drawable.Drawable glassComposer(int radius) {
        return liquidSurface(theme.composerTop, theme.composerBottom, radius, theme.border);
    }

    android.graphics.drawable.Drawable glassNav(int radius) {
        return liquidSurface(theme.navTop, theme.navBottom, radius, theme.border);
    }

    static void attachPressEffect(View view, boolean motionEnabled) {
        if (!motionEnabled || view == null) return;
        view.setOnTouchListener((v, event) -> {
            int a = event.getActionMasked();
            if (a == MotionEvent.ACTION_DOWN) {
                v.animate().scaleX(0.975f).scaleY(0.975f).setDuration(150).start();
            } else if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) {
                v.animate().scaleX(1f).scaleY(1f).setDuration(190).start();
            }
            return false;
        });
    }

    LinearLayout vertical() {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    LinearLayout row() {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    TextView text(String s, float size, int color) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(size);
        t.setTextColor(color);
        t.setIncludeFontPadding(false);
        return t;
    }

    TextView pill(String s, Runnable action) {
        TextView t = text(s, 13.5f, theme.textPrimary);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(14), dp(12), dp(14), dp(12));
        t.setMinimumHeight(dp(48));
        t.setBackground(glassDetailRow(14));
        t.setClickable(true);
        t.setFocusable(true);
        t.setOnClickListener(v -> action.run());
        return t;
    }

    void gap(LinearLayout p, int size) {
        View v = new View(c);
        p.addView(v, new LinearLayout.LayoutParams(1, dp(size)));
    }

    void add(LinearLayout l, View v, int h) {
        l.addView(v, new LinearLayout.LayoutParams(-1, h < 0 ? h : dp(h)));
    }

    BackdropView backdrop() {
        return new BackdropView(c, theme);
    }

    /** Ambient glassmorphism gradient backdrop matching Dusk/Pearl/Crimson and Listening edge glow. */
    static final class BackdropView extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint edgePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private ThemeTokens tokens;
        private boolean listening;
        private boolean motion = true;
        private float glowWeight = 0f;
        private long lastTick = SystemClock.elapsedRealtime();

        BackdropView(Context c, ThemeTokens tokens) {
            super(c);
            this.tokens = tokens;
        }

        void setTheme(ThemeTokens tokens) {
            this.tokens = tokens;
            invalidate();
        }

        void setListening(boolean listening) {
            if (this.listening != listening) {
                this.listening = listening;
                invalidate();
            }
        }

        void setMotion(boolean motion) {
            this.motion = motion;
            invalidate();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            float w = getWidth(), h = getHeight();
            if (w <= 0 || h <= 0) return;

            long now = SystemClock.elapsedRealtime();
            float dt = Math.min(0.05f, Math.max(0.001f, (now - lastTick) / 1000f));
            lastTick = now;
            float target = listening ? 1f : 0f;
            glowWeight += (target - glowWeight) * Math.min(1f, dt * 5f);

            // Base atmospheric diagonal gradient
            p.setShader(new LinearGradient(0, 0, w, h,
                    new int[]{tokens.background, tokens.bgMid, tokens.bgBottom},
                    new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP));
            canvas.drawRect(0, 0, w, h, p);

            // Soft left/bottom-left slate cloud
            p.setShader(new RadialGradient(w * 0.14f, h * 0.68f, Math.max(w, h) * 0.58f,
                    new int[]{tokens.glowLeft, tokens.glowLeft & 0x44FFFFFF, 0x00000000},
                    new float[]{0f, 0.52f, 1f}, Shader.TileMode.CLAMP));
            canvas.drawRect(0, 0, w, h, p);

            // Soft right/bottom-right warm golden-amber ambient glow matching the video
            p.setShader(new RadialGradient(w * 0.92f, h * 0.72f, Math.max(w, h) * 0.66f,
                    new int[]{tokens.glowRight, tokens.glowRightSoft, 0x00000000},
                    new float[]{0f, 0.45f, 1f}, Shader.TileMode.CLAMP));
            canvas.drawRect(0, 0, w, h, p);
            p.setShader(null);

            // Restrained liquid-glass perimeter focus ring while Listening (palette-matched, zero neon/pink)
            if (glowWeight > 0.02f) {
                float pulse = motion ? (0.86f + 0.14f * (float) Math.sin(now / 450.0)) : 0.9f;
                int alpha = Math.round(glowWeight * pulse * (tokens.light ? 95 : 135));
                edgePaint.setStyle(Paint.Style.STROKE);
                float stroke = Math.max(8f, Math.min(w, h) * 0.022f);
                edgePaint.setStrokeWidth(stroke);
                edgePaint.setMaskFilter(new BlurMaskFilter(stroke * 0.75f, BlurMaskFilter.Blur.NORMAL));
                int c1 = ThemeTokens.withAlpha(tokens.primaryAccent, alpha);
                int c2 = ThemeTokens.withAlpha(tokens.secondaryAccent, alpha);
                edgePaint.setShader(new SweepGradient(w * 0.5f, h * 0.5f, new int[]{c1, c2, c1}, null));
                canvas.drawRoundRect(new RectF(2, 2, w - 2, h - 2), 44f, 44f, edgePaint);
                edgePaint.setShader(null);
                edgePaint.setMaskFilter(null);
            }

            if (isShown() && (Math.abs(target - glowWeight) > 0.01f || (listening && motion))) {
                postInvalidateOnAnimation();
            }
        }
    }

    /** Compact liquid-glass AQEEL header title + coordinated crest + stylish optional user badge. */
    static final class AqeelBrandView extends View {
        private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint crestPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint accentPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private ThemeTokens theme;
        private String userBadge = "";

        AqeelBrandView(Context c, ThemeTokens theme) {
            super(c);
            this.theme = theme;
            setContentDescription("AQEEL AI");
        }

        void setTheme(ThemeTokens theme) {
            this.theme = theme;
            invalidate();
        }

        void setUserName(String name) {
            String clean = name == null ? "" : name.trim();
            if (!clean.equals(this.userBadge)) {
                this.userBadge = clean;
                invalidate();
            }
        }

        @Override
        protected void onDraw(Canvas canvas) {
            float h = getHeight();
            if (h <= 0) return;
            float cy = h * 0.5f;
            float d = getResources().getDisplayMetrics().density;

            // Frosted liquid-glass crest badge synced to active theme palette (no pink/neon)
            float r = 13f * d;
            float cx = r + 2 * d;
            crestPaint.setStyle(Paint.Style.FILL);
            crestPaint.setShader(new LinearGradient(cx - r, cy - r, cx + r, cy + r,
                    new int[]{theme.primaryAccent, theme.secondaryAccent}, null, Shader.TileMode.CLAMP));
            canvas.drawCircle(cx, cy, r, crestPaint);
            crestPaint.setShader(null);

            crestPaint.setStyle(Paint.Style.STROKE);
            crestPaint.setStrokeWidth(1.2f * d);
            crestPaint.setColor(theme.highlight);
            canvas.drawCircle(cx, cy, r - 0.6f * d, crestPaint);

            // Stylized white 'A' monogram inside crest
            accentPaint.setStyle(Paint.Style.STROKE);
            accentPaint.setStrokeWidth(2.0f * d);
            accentPaint.setStrokeCap(Paint.Cap.ROUND);
            accentPaint.setStrokeJoin(Paint.Join.ROUND);
            accentPaint.setColor(0xFFFFFFFF);
            Path aMark = new Path();
            aMark.moveTo(cx - 5.0f * d, cy + 4.8f * d);
            aMark.lineTo(cx, cy - 5.6f * d);
            aMark.lineTo(cx + 5.0f * d, cy + 4.8f * d);
            canvas.drawPath(aMark, accentPaint);
            canvas.drawLine(cx - 3.0f * d, cy + 1.8f * d, cx + 3.0f * d, cy + 1.8f * d, accentPaint);

            // Clean AQEEL wordmark (no redundant promotional labels)
            float textStart = cx + r + 9 * d;
            textPaint.setColor(theme.textPrimary);
            textPaint.setTextSize(17.5f * d);
            textPaint.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
            textPaint.setLetterSpacing(0.11f);
            Paint.FontMetrics fm = textPaint.getFontMetrics();
            float textY = cy - (fm.ascent + fm.descent) * 0.5f;
            canvas.drawText("AQEEL", textStart, textY, textPaint);

            if (!userBadge.isEmpty() && getWidth() > textStart + 130 * d) {
                float aqeelWidth = textPaint.measureText("AQEEL");
                float pillX = textStart + aqeelWidth + 9 * d;
                textPaint.setTextSize(11.5f * d);
                textPaint.setLetterSpacing(0.02f);
                textPaint.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
                String trimmed = userBadge.length() > 14 ? userBadge.substring(0, 13) + "…" : userBadge;
                float uW = textPaint.measureText(trimmed);
                float maxAvail = getWidth() - pillX - 18 * d;
                if (uW <= maxAvail && maxAvail > 24 * d) {
                    float pillW = uW + 14 * d;
                    float pillH = 20 * d;
                    accentPaint.setStyle(Paint.Style.FILL);
                    accentPaint.setColor(theme.tint);
                    RectF rf = new RectF(pillX, cy - pillH * 0.5f, pillX + pillW, cy + pillH * 0.5f);
                    canvas.drawRoundRect(rf, 10 * d, 10 * d, accentPaint);
                    accentPaint.setStyle(Paint.Style.STROKE);
                    accentPaint.setStrokeWidth(1f * d);
                    accentPaint.setColor(theme.border);
                    canvas.drawRoundRect(rf, 10 * d, 10 * d, accentPaint);
                    textPaint.setColor(theme.textSecondary);
                    Paint.FontMetrics fm2 = textPaint.getFontMetrics();
                    canvas.drawText(trimmed, pillX + 7 * d, cy - (fm2.ascent + fm2.descent) * 0.5f, textPaint);
                }
            }
        }
    }

    /** Custom glass pill toggle switch matching the reference video's red-ON / translucent-OFF switch. */
    static final class GlassSwitch extends View {
        interface OnToggleListener { void onToggle(boolean checked); }

        private boolean checked;
        private float thumbPos;
        private ThemeTokens theme;
        private OnToggleListener listener;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        GlassSwitch(Context c, ThemeTokens theme, boolean initial) {
            super(c);
            this.theme = theme;
            this.checked = initial;
            this.thumbPos = initial ? 1f : 0f;
            setClickable(true);
            setFocusable(true);
            setOnClickListener(v -> setChecked(!checked, true));
        }

        void setTheme(ThemeTokens theme) {
            this.theme = theme;
            invalidate();
        }

        boolean isChecked() { return checked; }

        void setChecked(boolean value, boolean notify) {
            if (this.checked != value) {
                this.checked = value;
                invalidate();
                if (notify && listener != null) listener.onToggle(value);
            }
        }

        void setOnToggleListener(OnToggleListener l) { this.listener = l; }

        @Override
        protected void onMeasure(int wSpec, int hSpec) {
            float d = getResources().getDisplayMetrics().density;
            setMeasuredDimension(Math.round(52 * d), Math.round(30 * d));
        }

        @Override
        protected void onDraw(Canvas canvas) {
            float w = getWidth(), h = getHeight();
            if (w <= 0 || h <= 0) return;

            float target = checked ? 1f : 0f;
            if (Math.abs(target - thumbPos) > 0.01f) {
                thumbPos += (target - thumbPos) * 0.28f;
                postInvalidateOnAnimation();
            } else {
                thumbPos = target;
            }

            float pad = h * 0.10f;
            float radius = h * 0.5f;
            int trackColor = blendColor(theme.switchOff, theme.primaryAccent, thumbPos);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(trackColor);
            canvas.drawRoundRect(new RectF(0, 0, w, h), radius, radius, paint);

            // Subtle outline
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(1.5f);
            paint.setColor(checked ? theme.highlight : theme.border);
            canvas.drawRoundRect(new RectF(1, 1, w - 1, h - 1), radius, radius, paint);

            // White circular thumb
            float thumbR = (h - pad * 2) * 0.5f;
            float minX = pad + thumbR;
            float maxX = w - pad - thumbR;
            float cx = minX + (maxX - minX) * thumbPos;
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(0xFFFFFFFF);
            canvas.drawCircle(cx, h * 0.5f, thumbR, paint);
        }

        private static int blendColor(int from, int to, float t) {
            int a = Math.round(Color.alpha(from) + (Color.alpha(to) - Color.alpha(from)) * t);
            int r = Math.round(Color.red(from) + (Color.red(to) - Color.red(from)) * t);
            int g = Math.round(Color.green(from) + (Color.green(to) - Color.green(from)) * t);
            int b = Math.round(Color.blue(from) + (Color.blue(to) - Color.blue(from)) * t);
            return Color.argb(a, r, g, b);
        }
    }

    Icon glyph(String type, Runnable run) {
        Icon i = new Icon(c, type, theme.textPrimary);
        i.setContentDescription(type);
        i.setClickable(true);
        i.setFocusable(true);
        i.setOnClickListener(v -> run.run());
        return i;
    }

    Icon glyph(String type, int color, Runnable run) {
        Icon i = new Icon(c, type, color);
        i.setContentDescription(type);
        i.setClickable(true);
        i.setFocusable(true);
        i.setOnClickListener(v -> run.run());
        return i;
    }

    static final class Icon extends View {
        String type;
        int color;
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

        Icon(Context c, String t) {
            this(c, t, 0xFFF0F8FF);
        }

        Icon(Context c, String t, int color) {
            super(c);
            this.type = t;
            this.color = color;
        }

        void setType(String t) {
            type = t;
            invalidate();
        }

        void setTint(int color) {
            this.color = color;
            invalidate();
        }

        @Override
        protected void onDraw(Canvas c) {
            super.onDraw(c);
            float s = Math.min(getWidth(), getHeight()) * 0.46f;
            float x = getWidth() / 2f, y = getHeight() / 2f;
            p.setColor(color);
            p.setStrokeWidth(Math.max(2f, s * 0.11f));
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setStrokeJoin(Paint.Join.ROUND);
            p.setStyle(Paint.Style.STROKE);

            switch (type) {
                case "wave": {
                    float[] a = {0.25f, 0.60f, 0.93f, 0.48f, 0.68f, 0.28f};
                    for (int k = 0; k < a.length; k++) {
                        float xx = x + (k - 2.5f) * s * 0.21f;
                        c.drawLine(xx, y - s * a[k] / 2, xx, y + s * a[k] / 2, p);
                    }
                    break;
                }
                case "send":
                    c.drawLine(x, y + s * 0.36f, x, y - s * 0.36f, p);
                    c.drawLine(x, y - s * 0.36f, x - s * 0.28f, y - s * 0.06f, p);
                    c.drawLine(x, y - s * 0.36f, x + s * 0.28f, y - s * 0.06f, p);
                    break;
                case "plus":
                    c.drawLine(x - s * 0.34f, y, x + s * 0.34f, y, p);
                    c.drawLine(x, y - s * 0.34f, x, y + s * 0.34f, p);
                    break;
                case "bell": {
                    Path b = new Path();
                    b.moveTo(x - s * 0.34f, y + s * 0.22f);
                    b.lineTo(x - s * 0.26f, y - s * 0.08f);
                    b.quadTo(x - s * 0.24f, y - s * 0.40f, x, y - s * 0.42f);
                    b.quadTo(x + s * 0.24f, y - s * 0.40f, x + s * 0.26f, y - s * 0.08f);
                    b.lineTo(x + s * 0.34f, y + s * 0.22f);
                    b.close();
                    c.drawPath(b, p);
                    c.drawArc(new RectF(x - s * 0.12f, y + s * 0.22f, x + s * 0.12f, y + s * 0.40f), 0, 180, false, p);
                    break;
                }
                case "home": {
                    Path h = new Path();
                    h.moveTo(x - s * 0.40f, y - s * 0.02f);
                    h.lineTo(x, y - s * 0.40f);
                    h.lineTo(x + s * 0.40f, y - s * 0.02f);
                    h.lineTo(x + s * 0.32f, y - s * 0.02f);
                    h.lineTo(x + s * 0.32f, y + s * 0.38f);
                    h.lineTo(x + s * 0.10f, y + s * 0.38f);
                    h.lineTo(x + s * 0.10f, y + s * 0.12f);
                    h.lineTo(x - s * 0.10f, y + s * 0.12f);
                    h.lineTo(x - s * 0.10f, y + s * 0.38f);
                    h.lineTo(x - s * 0.32f, y + s * 0.38f);
                    h.lineTo(x - s * 0.32f, y - s * 0.02f);
                    h.close();
                    c.drawPath(h, p);
                    break;
                }
                case "chat": {
                    Path ch = new Path();
                    ch.addRoundRect(new RectF(x - s * 0.40f, y - s * 0.32f, x + s * 0.40f, y + s * 0.24f), s * 0.14f, s * 0.14f, Path.Direction.CW);
                    c.drawPath(ch, p);
                    c.drawLine(x - s * 0.18f, y + s * 0.24f, x - s * 0.28f, y + s * 0.42f, p);
                    c.drawLine(x - s * 0.28f, y + s * 0.42f, x - s * 0.02f, y + s * 0.24f, p);
                    break;
                }
                case "bolt": {
                    Path bl = new Path();
                    bl.moveTo(x + s * 0.08f, y - s * 0.44f);
                    bl.lineTo(x - s * 0.28f, y + s * 0.04f);
                    bl.lineTo(x + s * 0.02f, y + s * 0.04f);
                    bl.lineTo(x - s * 0.08f, y + s * 0.44f);
                    bl.lineTo(x + s * 0.28f, y - s * 0.04f);
                    bl.lineTo(x - s * 0.02f, y - s * 0.04f);
                    bl.close();
                    c.drawPath(bl, p);
                    break;
                }
                case "sliders": {
                    float[] ys = {y - s * 0.28f, y, y + s * 0.28f};
                    float[] kx = {x - s * 0.16f, x + s * 0.18f, x - s * 0.06f};
                    for (int k = 0; k < 3; k++) {
                        c.drawLine(x - s * 0.38f, ys[k], x + s * 0.38f, ys[k], p);
                        p.setStyle(Paint.Style.FILL);
                        c.drawCircle(kx[k], ys[k], s * 0.09f, p);
                        p.setStyle(Paint.Style.STROKE);
                    }
                    break;
                }
                case "lens": {
                    float r = s * 0.38f, len = s * 0.16f;
                    // 4 corner brackets
                    c.drawLine(x - r, y - r + len, x - r, y - r, p);
                    c.drawLine(x - r, y - r, x - r + len, y - r, p);
                    c.drawLine(x + r - len, y - r, x + r, y - r, p);
                    c.drawLine(x + r, y - r, x + r, y - r + len, p);
                    c.drawLine(x - r, y + r - len, x - r, y + r, p);
                    c.drawLine(x - r, y + r, x - r + len, y + r, p);
                    c.drawLine(x + r - len, y + r, x + r, y + r, p);
                    c.drawLine(x + r, y + r, x + r, y + r - len, p);
                    c.drawCircle(x, y, s * 0.17f, p);
                    break;
                }
                case "speaker": {
                    Path sp = new Path();
                    sp.moveTo(x - s * 0.34f, y - s * 0.14f);
                    sp.lineTo(x - s * 0.16f, y - s * 0.14f);
                    sp.lineTo(x + s * 0.06f, y - s * 0.32f);
                    sp.lineTo(x + s * 0.06f, y + s * 0.32f);
                    sp.lineTo(x - s * 0.16f, y + s * 0.14f);
                    sp.lineTo(x - s * 0.34f, y + s * 0.14f);
                    sp.close();
                    c.drawPath(sp, p);
                    c.drawArc(new RectF(x + s * 0.04f, y - s * 0.22f, x + s * 0.32f, y + s * 0.22f), -55, 110, false, p);
                    break;
                }
                case "camera":
                    c.drawRoundRect(x - s * 0.5f, y - s * 0.32f, x + s * 0.2f, y + s * 0.32f, s * 0.1f, s * 0.1f, p);
                    c.drawLine(x + s * 0.2f, y - s * 0.14f, x + s * 0.5f, y - s * 0.3f, p);
                    c.drawLine(x + s * 0.5f, y - s * 0.3f, x + s * 0.5f, y + s * 0.3f, p);
                    c.drawLine(x + s * 0.5f, y + s * 0.3f, x + s * 0.2f, y + s * 0.14f, p);
                    break;
                case "screen":
                    c.drawRoundRect(x - s * 0.5f, y - s * 0.36f, x + s * 0.5f, y + s * 0.24f, s * 0.08f, s * 0.08f, p);
                    c.drawLine(x, y + s * 0.24f, x, y + s * 0.44f, p);
                    c.drawLine(x - s * 0.24f, y + s * 0.44f, x + s * 0.24f, y + s * 0.44f, p);
                    break;
                case "mic":
                    c.drawRoundRect(x - s * 0.17f, y - s * 0.45f, x + s * 0.17f, y + s * 0.13f, s * 0.17f, s * 0.17f, p);
                    c.drawArc(x - s * 0.33f, y - s * 0.15f, x + s * 0.33f, y + s * 0.36f, 0, 180, false, p);
                    c.drawLine(x, y + s * 0.36f, x, y + s * 0.5f, p);
                    break;
                case "stop":
                    p.setStyle(Paint.Style.FILL);
                    c.drawRoundRect(x - s * 0.28f, y - s * 0.28f, x + s * 0.28f, y + s * 0.28f, s * 0.09f, s * 0.09f, p);
                    break;
                case "shield": {
                    Path q = new Path();
                    q.moveTo(x, y - s * 0.46f);
                    q.lineTo(x + s * 0.4f, y - s * 0.28f);
                    q.lineTo(x + s * 0.3f, y + s * 0.23f);
                    q.lineTo(x, y + s * 0.48f);
                    q.lineTo(x - s * 0.3f, y + s * 0.23f);
                    q.lineTo(x - s * 0.4f, y - s * 0.28f);
                    q.close();
                    c.drawPath(q, p);
                    break;
                }
                case "more":
                    p.setStyle(Paint.Style.FILL);
                    for (int k = -1; k <= 1; k++) c.drawCircle(x + k * s * 0.30f, y, s * 0.075f, p);
                    break;
                case "back":
                    c.drawLine(x + s * 0.25f, y - s * 0.40f, x - s * 0.32f, y, p);
                    c.drawLine(x - s * 0.32f, y, x + s * 0.25f, y + s * 0.40f, p);
                    break;
                case "chevron":
                    c.drawLine(x - s * 0.16f, y - s * 0.32f, x + s * 0.22f, y, p);
                    c.drawLine(x + s * 0.22f, y, x - s * 0.16f, y + s * 0.32f, p);
                    break;
                case "info":
                    c.drawCircle(x, y, s * 0.42f, p);
                    c.drawLine(x, y - s * 0.04f, x, y + s * 0.22f, p);
                    p.setStyle(Paint.Style.FILL);
                    c.drawCircle(x, y - s * 0.20f, Math.max(1.5f, s * 0.06f), p);
                    break;
                case "key":
                    c.drawCircle(x - s * 0.16f, y, s * 0.20f, p);
                    c.drawLine(x + s * 0.04f, y, x + s * 0.42f, y, p);
                    c.drawLine(x + s * 0.28f, y, x + s * 0.28f, y + s * 0.18f, p);
                    c.drawLine(x + s * 0.42f, y, x + s * 0.42f, y + s * 0.14f, p);
                    break;
                case "lock":
                    c.drawRoundRect(x - s * 0.32f, y - s * 0.06f, x + s * 0.32f, y + s * 0.40f, s * 0.08f, s * 0.08f, p);
                    c.drawArc(new RectF(x - s * 0.20f, y - s * 0.40f, x + s * 0.20f, y + s * 0.06f), 180, 180, false, p);
                    break;
                case "palette":
                    c.drawCircle(x, y, s * 0.40f, p);
                    p.setStyle(Paint.Style.FILL);
                    c.drawCircle(x - s * 0.16f, y - s * 0.12f, s * 0.07f, p);
                    c.drawCircle(x + s * 0.12f, y - s * 0.16f, s * 0.07f, p);
                    c.drawCircle(x + s * 0.18f, y + s * 0.10f, s * 0.07f, p);
                    break;
                case "cpu":
                    c.drawRoundRect(x - s * 0.26f, y - s * 0.26f, x + s * 0.26f, y + s * 0.26f, s * 0.06f, s * 0.06f, p);
                    for (int k = -1; k <= 1; k += 2) {
                        c.drawLine(x + k * s * 0.12f, y - s * 0.26f, x + k * s * 0.12f, y - s * 0.42f, p);
                        c.drawLine(x + k * s * 0.12f, y + s * 0.26f, x + k * s * 0.12f, y + s * 0.42f, p);
                        c.drawLine(x - s * 0.26f, y + k * s * 0.12f, x - s * 0.42f, y + k * s * 0.12f, p);
                        c.drawLine(x + s * 0.26f, y + k * s * 0.12f, x + s * 0.42f, y + k * s * 0.12f, p);
                    }
                    break;
                case "save": {
                    c.drawRoundRect(new RectF(x - s * 0.38f, y - s * 0.38f, x + s * 0.38f, y + s * 0.38f), s * 0.10f, s * 0.10f, p);
                    c.drawRect(x - s * 0.22f, y - s * 0.38f, x + s * 0.16f, y - s * 0.12f, p);
                    c.drawRoundRect(new RectF(x - s * 0.22f, y + s * 0.06f, x + s * 0.22f, y + s * 0.38f), s * 0.05f, s * 0.05f, p);
                    break;
                }
                case "check": {
                    c.drawLine(x - s * 0.34f, y + s * 0.04f, x - s * 0.08f, y + s * 0.30f, p);
                    c.drawLine(x - s * 0.08f, y + s * 0.30f, x + s * 0.36f, y - s * 0.24f, p);
                    break;
                }
                case "search":
                    c.drawCircle(x - s * 0.10f, y - s * 0.10f, s * 0.28f, p);
                    c.drawLine(x + s * 0.10f, y + s * 0.10f, x + s * 0.38f, y + s * 0.38f, p);
                    break;
                case "settings":
                    c.drawCircle(x, y, s * 0.28f, p);
                    for (int k = 0; k < 8; k++) {
                        double a = k * Math.PI / 4;
                        c.drawLine(x + (float) Math.cos(a) * s * 0.35f, y + (float) Math.sin(a) * s * 0.35f,
                                x + (float) Math.cos(a) * s * 0.52f, y + (float) Math.sin(a) * s * 0.52f, p);
                    }
                    break;
            }
        }
    }
}
