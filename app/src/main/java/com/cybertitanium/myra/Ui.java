package com.cybertitanium.myra;

import android.app.Dialog;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.*;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.SystemClock;
import android.text.TextUtils;
import android.view.*;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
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

    static void clearShadow(View view) {
        if (view == null) return;
        view.setElevation(0f);
        view.setOutlineProvider(null);
    }

    /** Single-surface Liquid-Glass card Drawable (1 seamless fill + 1 crisp rim; shadow drawn unclipped on stage). */
    static final class LiquidGlassCardDrawable extends Drawable {
        private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint rimPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF cardRect = new RectF();
        private final RectF rimRect = new RectF();

        private final float radiusPx;
        private final float strokePx;
        private final int fillColor;
        private final int gradEndColor;
        private final int rimTL, rimBR;
        private int cachedW = -1, cachedH = -1;

        LiquidGlassCardDrawable(float radiusPx, float strokePx,
                                int fillColor, int gradEndColor,
                                int rimTL, int rimBR) {
            this.radiusPx = radiusPx;
            this.strokePx = strokePx;
            this.fillColor = fillColor;
            this.gradEndColor = gradEndColor;
            this.rimTL = rimTL;
            this.rimBR = rimBR;
            fillPaint.setStyle(Paint.Style.FILL);
            rimPaint.setStyle(Paint.Style.STROKE);
            rimPaint.setStrokeWidth(strokePx);
        }

        @Override
        public void draw(Canvas canvas) {
            Rect b = getBounds();
            if (b.isEmpty()) return;
            int w = b.width(), h = b.height();
            float r = Math.min(radiusPx, Math.min(w, h) * 0.5f);

            if (w != cachedW || h != cachedH) {
                cachedW = w;
                cachedH = h;
                if (fillColor != gradEndColor) {
                    fillPaint.setShader(new LinearGradient(
                            b.left, b.top, b.right, b.bottom,
                            fillColor, gradEndColor, Shader.TileMode.CLAMP));
                } else {
                    fillPaint.setShader(null);
                    fillPaint.setColor(fillColor);
                }
                rimPaint.setShader(new LinearGradient(
                        b.left, b.top, b.right, b.bottom,
                        rimTL, rimBR, Shader.TileMode.CLAMP));
            }

            cardRect.set(b.left, b.top, b.right, b.bottom);
            canvas.drawRoundRect(cardRect, r, r, fillPaint);

            float half = strokePx * 0.5f;
            rimRect.set(b.left + half, b.top + half, b.right - half, b.bottom - half);
            float rimR = Math.max(0f, r - half);
            canvas.drawRoundRect(rimRect, rimR, rimR, rimPaint);
        }

        @Override public void setAlpha(int alpha) { fillPaint.setAlpha(alpha); }
        @Override public void setColorFilter(ColorFilter colorFilter) { fillPaint.setColorFilter(colorFilter); }
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }

    /** Full-width stage LinearLayout that draws true rounded drop shadows behind tagged glass cards without corner clipping. */
    static final class GlassStageLayout extends LinearLayout {
        private final Paint shadowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path cardPath = new Path();
        private final RectF cardRect = new RectF();
        private final RectF shadowRect = new RectF();
        private final boolean lightTheme;
        private final float density;

        GlassStageLayout(Context c, boolean lightTheme) {
            super(c);
            this.lightTheme = lightTheme;
            this.density = c.getResources().getDisplayMetrics().density;
            setOrientation(VERTICAL);
            setClipChildren(false);
            setClipToPadding(false);
            setWillNotDraw(false);
            shadowPaint.setStyle(Paint.Style.FILL);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            drawGroupShadows(this, 0f, 0f, canvas);
        }

        private void drawGroupShadows(ViewGroup group, float ox, float oy, Canvas canvas) {
            int n = group.getChildCount();
            for (int i = 0; i < n; i++) {
                View child = group.getChildAt(i);
                if (child.getVisibility() != VISIBLE || child.getAlpha() < 0.05f) continue;
                float cx = ox + child.getLeft() + child.getTranslationX();
                float cy = oy + child.getTop() + child.getTranslationY();
                Object tag = child.getTag(R.id.tag_glass_shadow);
                if (tag instanceof Float && child.getWidth() > 0 && child.getHeight() > 0) {
                    float radPx = ((Float) tag) * density;
                    float w = child.getWidth();
                    float h = child.getHeight();
                    float r = Math.min(radPx, Math.min(w, h) * 0.5f);
                    cardRect.set(cx, cy, cx + w, cy + h);
                    cardPath.reset();
                    cardPath.addRoundRect(cardRect, r, r, Path.Direction.CW);

                    canvas.save();
                    canvas.clipOutPath(cardPath);
                    final float spread = 14f * density;
                    final float offsetY = 5.5f * density;
                    final int maxA = lightTheme ? 24 : 88;
                    final int steps = 12;
                    for (int s = steps; s >= 1; s--) {
                        float frac = (float) s / steps;
                        float expand = frac * spread;
                        float falloff = 1f - frac;
                        int alpha = Math.max(1, Math.round((maxA * child.getAlpha()) * (falloff * falloff) / 4.2f));
                        shadowPaint.setColor(alpha << 24);
                        shadowRect.set(
                                cardRect.left - expand * 0.72f,
                                cardRect.top + offsetY - expand * 0.45f,
                                cardRect.right + expand * 0.72f,
                                cardRect.bottom + offsetY + expand * 0.90f);
                        float sr = r + expand * 0.72f;
                        canvas.drawRoundRect(shadowRect, sr, sr, shadowPaint);
                    }
                    canvas.restore();
                } else if (child instanceof ViewGroup) {
                    drawGroupShadows((ViewGroup) child, cx - child.getScrollX(), cy - child.getScrollY(), canvas);
                }
            }
        }
    }

    /** Theme-matched circular liquid-glass avatar surface with top-crescent sheen and zero hardcoded blue. */
    static final class LiquidAvatarDrawable extends Drawable {
        private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint sheenPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint rimPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final int[] colors;
        private final int rimTL, rimBR;
        private final float strokePx;
        private int cachedW = -1, cachedH = -1;

        LiquidAvatarDrawable(Context c, ThemeTokens t) {
            float density = c.getResources().getDisplayMetrics().density;
            this.strokePx = Math.max(1f, 0.9f * density);
            this.colors = avatarColorsFor(t);
            this.rimTL = t.light ? 0xD9FFFFFF : 0x44FFFFFF;
            this.rimBR = t.light ? 0x59FFFFFF : 0x14FFFFFF;
            rimPaint.setStyle(Paint.Style.STROKE);
            rimPaint.setStrokeWidth(strokePx);
        }

        private static int[] avatarColorsFor(ThemeTokens t) {
            if ("blossom".equals(t.id)) {
                return new int[]{
                        ThemeTokens.blend(t.primaryAccent, 0xFFFFFFFF, 0.42f),
                        t.primaryAccent,
                        ThemeTokens.blend(t.primaryAccent, 0xFF9D174D, 0.28f)
                };
            }
            if ("mint".equals(t.id)) {
                return new int[]{
                        ThemeTokens.blend(t.meshC1, 0xFFFFFFFF, 0.16f),
                        t.primaryAccent,
                        ThemeTokens.blend(t.primaryAccent, 0xFF065F46, 0.30f)
                };
            }
            if ("crimson".equals(t.id)) {
                return new int[]{
                        ThemeTokens.blend(t.primaryAccent, 0xFFFF8A9B, 0.26f),
                        t.primaryAccent,
                        t.meshC2
                };
            }
            if ("obsidian".equals(t.id)) {
                return new int[]{0xFF4B5563, 0xFF272D36, 0xFF111418};
            }
            // Pearl (Default): Soft iridescent pearl-silver / icy white liquid gradient
            return new int[]{
                    0xFFF8FAFF,
                    ThemeTokens.blend(t.meshC1, 0xFFE2E8F0, 0.42f),
                    ThemeTokens.blend(t.meshC3, t.secondaryAccent, 0.45f)
            };
        }

        @Override
        public void draw(Canvas canvas) {
            Rect b = getBounds();
            if (b.isEmpty()) return;
            int w = b.width(), h = b.height();
            float cx = b.exactCenterX(), cy = b.exactCenterY();
            float r = Math.min(w, h) * 0.5f;
            if (w != cachedW || h != cachedH) {
                cachedW = w;
                cachedH = h;
                fillPaint.setShader(new LinearGradient(
                        b.left, b.top, b.right, b.bottom,
                        colors, new float[]{0f, 0.52f, 1f}, Shader.TileMode.CLAMP));
                sheenPaint.setShader(new LinearGradient(
                        cx, b.top, cx, b.top + h * 0.58f,
                        0x2EFFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP));
                rimPaint.setShader(new LinearGradient(
                        b.left, b.top, b.right, b.bottom,
                        rimTL, rimBR, Shader.TileMode.CLAMP));
            }
            canvas.drawCircle(cx, cy, r - strokePx * 0.5f, fillPaint);

            // Subtle top-crescent liquid glass sheen (opacity 0.18)
            canvas.save();
            Path clipPath = new Path();
            clipPath.addCircle(cx, cy, Math.max(1f, r - strokePx), Path.Direction.CW);
            canvas.clipPath(clipPath);
            RectF crescent = new RectF(cx - r * 0.82f, b.top - r * 0.08f, cx + r * 0.82f, b.top + r * 0.92f);
            canvas.drawOval(crescent, sheenPaint);
            canvas.restore();

            canvas.drawCircle(cx, cy, Math.max(1f, r - strokePx * 0.5f), rimPaint);
        }

        @Override public void setAlpha(int alpha) { fillPaint.setAlpha(alpha); }
        @Override public void setColorFilter(ColorFilter colorFilter) { fillPaint.setColorFilter(colorFilter); }
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }

    /** Single-surface Liquid-Glass card: clean 0.80/0.08 fill and delicate 0.75dp rim. */
    private Drawable liquidSurface(int fillColor, int bottomColor, int radiusDp, int strokeColor) {
        return createGlassDrawable(radiusDp);
    }

    private Drawable createGlassDrawable(int radiusDp) {
        float density = c.getResources().getDisplayMetrics().density;
        int fill = theme.light ? 0xCCFFFFFF : 0x14FFFFFF;
        int rimTL = theme.light ? 0xE6FFFFFF : 0x26FFFFFF;
        int rimBR = theme.light ? 0x99FFFFFF : 0x12FFFFFF;
        return new LiquidGlassCardDrawable(
                dp(radiusDp),
                Math.max(1f, 0.75f * density),
                fill, fill,
                rimTL, rimBR);
    }

    /** Elevated OriginOS 7 Liquid-Glass card for Home grid. */
    Drawable homeGlassCard(int radiusDp) {
        return createGlassDrawable(radiusDp);
    }

    void applyLiquidShadow(View view, int radiusDp) {
        clearShadow(view);
        if (view != null) view.setTag(R.id.tag_glass_shadow, (float) radiusDp);
    }

    void applyLiquidShadowWithElevation(View view, int radiusDp, int elevDp) {
        applyLiquidShadow(view, radiusDp);
    }

    void applyLiquidCard(View view, int radiusDp, boolean interactive) {
        if (view == null) return;
        applyLiquidShadow(view, radiusDp);
        view.setBackground(interactive ? waterDropCard(radiusDp) : glassCard(radiusDp));
    }

    void applyHomeGlassCard(View view, int radiusDp) {
        if (view == null) return;
        applyLiquidShadow(view, radiusDp);
        view.setBackground(waterDropDrawable(homeGlassCard(radiusDp), radiusDp));
    }

    void applyAccentGlassButton(View view, int radiusDp, int startColor, int endColor) {
        if (view == null) return;
        applyLiquidShadow(view, radiusDp);
        float density = c.getResources().getDisplayMetrics().density;
        int rimTL = theme.light ? 0x80FFFFFF : 0x44FFFFFF;
        int rimBR = 0x18FFFFFF;
        Drawable bg = new LiquidGlassCardDrawable(
                dp(radiusDp),
                Math.max(1f, 0.85f * density),
                startColor, endColor,
                rimTL, rimBR);
        view.setBackground(waterDropDrawable(bg, radiusDp));
    }

    /** Design #04 Translucent Squircle Dock backdrop: 0.72f frosted theme surface + 1dp specular rim. */
    Drawable headerSquircleDockDrawable() {
        float density = c.getResources().getDisplayMetrics().density;
        int base;
        if ("crimson".equals(theme.id)) {
            base = ThemeTokens.blend(theme.meshC2, theme.background, 0.35f);
        } else if (!theme.light) {
            base = ThemeTokens.blend(theme.meshC2, theme.background, 0.45f);
        } else {
            base = theme.surface;
        }
        int fill = ThemeTokens.withAlpha(base, 0xB8);
        int rimTL = theme.light ? 0xD9FFFFFF : 0x29FFFFFF;
        int rimBR = theme.light ? 0x80FFFFFF : 0x14FFFFFF;
        return new LiquidGlassCardDrawable(
                dp(22),
                Math.max(1f, 1.0f * density),
                fill, fill,
                rimTL, rimBR);
    }

    GlassStageLayout glassStageVertical() {
        return new GlassStageLayout(c, theme.light);
    }

    android.graphics.drawable.Drawable glassCard(int radius) {
        return liquidSurface(theme.glassFill, theme.glassFill, radius, theme.border);
    }

    Drawable waterDropDrawable(Drawable content, int radiusDp) {
        int rippleColor = theme.light
                ? Color.argb(38, 0, 122, 255)   // Soft blue water drop on Pearl
                : Color.argb(45, 255, 255, 255); // Soft white water drop on dark themes
        GradientDrawable mask = new GradientDrawable();
        mask.setColor(0xFFFFFFFF);
        mask.setCornerRadius(dp(radiusDp));
        return new RippleDrawable(ColorStateList.valueOf(rippleColor), content, mask);
    }

    Drawable waterDropCard(int radius) {
        return waterDropDrawable(glassCard(radius), radius);
    }

    android.graphics.drawable.Drawable colorfulGlassCard(int radius, int variant) {
        return liquidSurface(theme.glassFill, theme.glassFill, radius, theme.border);
    }

    /** Borderless subtle inset row for controls inside a big standalone frosted glass card (zero double border). */
    android.graphics.drawable.Drawable glassDetailRow(int radius) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(theme.light ? 0x36FFFFFF : 0x12FFFFFF);
        d.setCornerRadius(dp(radius));
        return d;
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
        GradientDrawable d = new GradientDrawable();
        d.setColor(theme.light ? 0x18111827 : 0x2EFFFFFF);
        d.setCornerRadius(dp(radius));
        return d;
    }

    android.graphics.drawable.Drawable glassComposer(int radius) {
        return createGlassDrawable(radius);
    }

    android.graphics.drawable.Drawable glassNav(int radius) {
        return createGlassDrawable(radius);
    }

    /** Active 3D spherical bubble gradient colors per theme: {lightHighlight, midGlow, deepBase, accentLabel}. */
    static int[] navSphereColors(ThemeTokens t) {
        String id = t != null && t.id != null ? t.id : "pearl";
        if ("blossom".equals(id)) return new int[]{0xFFFDA4AF, 0xFFF43F5E, 0xFFBE123C, 0xFFE11D48};
        if ("mint".equals(id)) return new int[]{0xFF6EE7B7, 0xFF10B981, 0xFF047857, 0xFF059669};
        if ("crimson".equals(id)) return new int[]{0xFFFCA5A5, 0xFFFF2E4C, 0xFF9F1239, 0xFFFF2E4C};
        if ("obsidian".equals(id)) return new int[]{0xFF7DD3FC, 0xFF0EA5E9, 0xFF0369A1, 0xFF38BDF8};
        return new int[]{0xFF93C5FD, 0xFF2563EB, 0xFF0044CC, 0xFF0066FF};
    }

    interface MorphTabListener {
        void onTabSelected(int dockIndex);
    }

    /**
     * OriginOS 7 Dynamic Morphing Liquid Glass Dock:
     * 5 tabs (Home, Chat, Voice, Triggers, Settings) with damped spring dome morphing,
     * sliding 56dp 3D glossy spherical bubble, and upward lifted white icon.
     */
    static final class DynamicMorphingNavDock extends FrameLayout {
        private static final String[] NAMES = {"Home", "Chat", "Voice", "Triggers", "Settings"};
        private static final String[] ICONS = {"home", "chat", "mic", "bolt", "sliders"};
        private static final float DAMPING_RATIO = 0.72f;
        private static final float STIFFNESS = 310f;

        private Ui ui;
        private boolean motionEnabled;
        private int activeTab;
        private boolean voiceActive;
        private final MorphTabListener listener;

        private final FrameLayout[] tabSlots = new FrameLayout[5];
        private final Icon[] tabIcons = new Icon[5];
        private final TextView[] tabLabels = new TextView[5];

        private final Path capsulePath = new Path();
        private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint rimPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint shadowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint glowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint spherePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint sphereRimPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint specularPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

        private float animatedX = -1f;
        private float targetX = -1f;
        private float velocityX = 0f;
        private long lastFrameNs = 0L;
        private boolean springRunning = false;
        private float cachedWidth = -1f;
        private boolean shaderDirty = true;

        private final float d;
        private final float topHeadroom;
        private final float capsuleH;
        private final float bottomPad;
        private final float sidePad;
        private final float innerPad;
        private final float domeHalfW;
        private final float domeLift;
        private final float sphereRadius;
        private final float liftDelta;

        private final Runnable springTick = new Runnable() {
            @Override
            public void run() {
                springRunning = false;
                if (cachedWidth <= 0f || targetX < 0f) return;
                long now = System.nanoTime();
                float dt = lastFrameNs == 0L ? (1f / 60f) : Math.min(0.032f, Math.max(0.004f, (now - lastFrameNs) / 1_000_000_000f));
                lastFrameNs = now;

                float damping = 2f * DAMPING_RATIO * (float) Math.sqrt(STIFFNESS);
                float disp = animatedX - targetX;
                float accel = -STIFFNESS * disp - damping * velocityX;
                velocityX += accel * dt;
                animatedX += velocityX * dt;

                if (Math.abs(animatedX - targetX) < 0.35f && Math.abs(velocityX) < 5f) {
                    animatedX = targetX;
                    velocityX = 0f;
                    lastFrameNs = 0L;
                    applyTabTransforms();
                    invalidate();
                    return;
                }
                applyTabTransforms();
                invalidate();
                scheduleSpringFrame();
            }
        };

        DynamicMorphingNavDock(Context ctx, Ui ui, boolean motionEnabled, int initialTab, MorphTabListener listener) {
            super(ctx);
            this.ui = ui;
            this.motionEnabled = motionEnabled;
            this.activeTab = Math.max(0, Math.min(4, initialTab));
            this.listener = listener;
            this.d = ctx.getResources().getDisplayMetrics().density;

            this.topHeadroom = 36f * d;
            this.capsuleH = 68f * d;
            this.bottomPad = 8f * d;
            this.sidePad = 3f * d;
            this.innerPad = 8f * d;
            this.domeHalfW = 54f * d;
            this.domeLift = 28f * d;
            this.sphereRadius = 28f * d; // 56dp glossy sphere
            this.liftDelta = 24f * d;

            setWillNotDraw(false);
            setClipChildren(false);
            setClipToPadding(false);

            rimPaint.setStyle(Paint.Style.STROKE);
            rimPaint.setStrokeWidth(1.8f * d);
            rimPaint.setStrokeCap(Paint.Cap.ROUND);
            rimPaint.setStrokeJoin(Paint.Join.ROUND);

            sphereRimPaint.setStyle(Paint.Style.STROKE);
            sphereRimPaint.setStrokeWidth(Math.max(1f, 1.1f * d));

            LinearLayout row = new LinearLayout(ctx);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setClipChildren(false);
            row.setClipToPadding(false);
            row.setPadding(Math.round(sidePad + innerPad), 0, Math.round(sidePad + innerPad), 0);

            int totalH = Math.round(topHeadroom + capsuleH + bottomPad);
            for (int i = 0; i < 5; i++) {
                final int idx = i;
                FrameLayout slot = new FrameLayout(ctx);
                slot.setClipChildren(false);
                slot.setClipToPadding(false);
                slot.setClickable(true);
                slot.setFocusable(true);
                slot.setContentDescription(NAMES[i] + (i == 2 ? " Microphone" : " Tab"));
                slot.setOnClickListener(v -> {
                    if (this.listener != null) this.listener.onTabSelected(idx);
                });

                Icon ic = new Icon(ctx, ICONS[i], 0xFF64748B)
                        .setStrokeDp(2.2f)
                        .setGlyphFill(0.84f);
                FrameLayout.LayoutParams icLp = new FrameLayout.LayoutParams(Math.round(30f * d), Math.round(30f * d));
                icLp.gravity = Gravity.CENTER_HORIZONTAL | Gravity.TOP;
                icLp.topMargin = Math.round(topHeadroom + 11f * d);
                slot.addView(ic, icLp);

                TextView lbl = new TextView(ctx);
                lbl.setText(NAMES[i]);
                lbl.setTextSize(11f);
                lbl.setIncludeFontPadding(false);
                lbl.setGravity(Gravity.CENTER);
                lbl.setMaxLines(1);
                lbl.setSingleLine(true);
                lbl.setEllipsize(TextUtils.TruncateAt.END);
                FrameLayout.LayoutParams lblLp = new FrameLayout.LayoutParams(-1, -2);
                lblLp.gravity = Gravity.CENTER_HORIZONTAL | Gravity.TOP;
                lblLp.topMargin = Math.round(topHeadroom + 44.5f * d);
                slot.addView(lbl, lblLp);

                tabSlots[i] = slot;
                tabIcons[i] = ic;
                tabLabels[i] = lbl;
                row.addView(slot, new LinearLayout.LayoutParams(0, totalH, 1f));
            }
            addView(row, new LayoutParams(-1, totalH));
        }

        void setThemeAndMotion(Ui ui, boolean motionEnabled) {
            this.ui = ui;
            this.motionEnabled = motionEnabled;
            this.shaderDirty = true;
            applyTabTransforms();
            invalidate();
        }

        void setActiveTab(int index, boolean animate) {
            int clamped = Math.max(0, Math.min(4, index));
            boolean changed = clamped != activeTab;
            activeTab = clamped;
            if (cachedWidth > 0f) {
                targetX = tabCx(activeTab);
                if (!animate || !motionEnabled) {
                    removeCallbacks(springTick);
                    springRunning = false;
                    animatedX = targetX;
                    velocityX = 0f;
                    lastFrameNs = 0L;
                    applyTabTransforms();
                    invalidate();
                } else if (changed || Math.abs(animatedX - targetX) > 0.5f) {
                    lastFrameNs = 0L;
                    scheduleSpringFrame();
                }
            }
            applyTabTransforms();
            invalidate();
        }

        void setVoiceActive(boolean active) {
            if (this.voiceActive == active) return;
            this.voiceActive = active;
            String nextType = active ? "eq" : "mic";
            if (!nextType.equals(tabIcons[2].type)) {
                tabIcons[2].setType(nextType);
            }
            invalidate();
        }

        @Override
        protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
            int w = MeasureSpec.getSize(widthMeasureSpec);
            int h = Math.round(topHeadroom + capsuleH + bottomPad);
            super.onMeasure(
                    MeasureSpec.makeMeasureSpec(w, MeasureSpec.EXACTLY),
                    MeasureSpec.makeMeasureSpec(h, MeasureSpec.EXACTLY));
        }

        @Override
        protected void onSizeChanged(int w, int h, int oldw, int oldh) {
            super.onSizeChanged(w, h, oldw, oldh);
            cachedWidth = w;
            shaderDirty = true;
            if (w > 0) {
                targetX = tabCx(activeTab);
                if (animatedX < 0f || !motionEnabled) {
                    animatedX = targetX;
                    velocityX = 0f;
                }
                applyTabTransforms();
            }
        }

        @Override
        protected void onDetachedFromWindow() {
            removeCallbacks(springTick);
            springRunning = false;
            super.onDetachedFromWindow();
        }

        private void scheduleSpringFrame() {
            if (springRunning) return;
            springRunning = true;
            postOnAnimation(springTick);
        }

        private float tabWidth() {
            float usable = Math.max(5f, (cachedWidth - sidePad * 2f) - innerPad * 2f);
            return usable / 5f;
        }

        private float tabCx(int index) {
            return sidePad + innerPad + (index + 0.5f) * tabWidth();
        }

        private void applyTabTransforms() {
            if (cachedWidth <= 0f || animatedX < 0f) return;
            ThemeTokens t = ui.theme;
            int[] sphereCols = navSphereColors(t);
            int accentColor = sphereCols[3];
            int inactiveColor = t.light ? 0xFF64748B : 0x8CE2E8F0;
            float tabW = Math.max(24f * d, tabWidth());

            for (int i = 0; i < 5; i++) {
                float dist = Math.abs(animatedX - tabCx(i));
                float raw = Math.max(0f, Math.min(1f, 1f - dist / (tabW * 0.92f)));
                float p = raw * raw * (3f - 2f * raw);

                tabIcons[i].setTranslationY(-liftDelta * p);
                float sc = 1f + 0.16f * p;
                tabIcons[i].setScaleX(sc);
                tabIcons[i].setScaleY(sc);
                tabIcons[i].setTint(ThemeTokens.blend(inactiveColor, 0xFFFFFFFF, p));
                tabIcons[i].setShadow(p > 0.25f ? p * 0.36f : 0f);

                tabLabels[i].setTextColor(ThemeTokens.blend(inactiveColor, accentColor, p));
                boolean isBold = p > 0.55f;
                tabLabels[i].setTypeface(Typeface.create("sans-serif-medium",
                        isBold ? Typeface.BOLD : Typeface.NORMAL));
            }
        }

        private void buildCapsulePath(float cx) {
            capsulePath.reset();
            float left = sidePad;
            float right = cachedWidth - sidePad;
            float cTop = topHeadroom;
            float cBot = cTop + capsuleH;
            float r = capsuleH * 0.5f;

            capsulePath.moveTo(left, cTop + r);
            int steps = 112;
            float span = Math.max(1f, right - left);
            float fadeW = r * 0.48f;
            for (int s = 1; s <= steps; s++) {
                float x = left + span * (s / (float) steps);
                float baseY;
                if (x < left + r) {
                    float dx = (left + r) - x;
                    baseY = cTop + r - (float) Math.sqrt(Math.max(0f, r * r - dx * dx));
                } else if (x > right - r) {
                    float dx = x - (right - r);
                    baseY = cTop + r - (float) Math.sqrt(Math.max(0f, r * r - dx * dx));
                } else {
                    baseY = cTop;
                }

                float dist = Math.abs(x - cx);
                float y = baseY;
                if (dist < domeHalfW) {
                    float u = dist / domeHalfW;
                    float bell = 0.5f * (1f + (float) Math.cos(Math.PI * u));
                    float edgeDist = Math.min(x - left, right - x);
                    float edgeFade = edgeDist >= fadeW ? 1f
                            : 0.5f * (1f - (float) Math.cos(Math.PI * (edgeDist / Math.max(1f, fadeW))));
                    y = baseY - domeLift * bell * edgeFade;
                }
                capsulePath.lineTo(x, y);
            }
            capsulePath.arcTo(new RectF(right - 2f * r, cTop, right, cBot), 0f, 90f, false);
            capsulePath.lineTo(left + r, cBot);
            capsulePath.arcTo(new RectF(left, cTop, left + 2f * r, cBot), 90f, 90f, false);
            capsulePath.close();
        }

        private void ensureCapsuleShaders() {
            if (!shaderDirty) return;
            shaderDirty = false;
            ThemeTokens t = ui.theme;
            float cTop = topHeadroom - domeLift;
            float cBot = topHeadroom + capsuleH;

            if (t.light) {
                int topGlass = ThemeTokens.blend(0xBCFFFFFF, t.meshC1, 0.14f);
                int midGlass = 0x9EFFFFFF;
                int botGlass = ThemeTokens.blend(0x74FFFFFF, t.meshC2, 0.12f);
                fillPaint.setShader(new LinearGradient(0f, cTop, 0f, cBot,
                        new int[]{topGlass, midGlass, botGlass},
                        new float[]{0f, 0.45f, 1f}, Shader.TileMode.CLAMP));
                rimPaint.setShader(new LinearGradient(0f, cTop, 0f, cBot,
                        new int[]{0xF2FFFFFF, 0xCCFFFFFF, 0x85FFFFFF},
                        new float[]{0f, 0.45f, 1f}, Shader.TileMode.CLAMP));
            } else {
                int topDark = ThemeTokens.withAlpha(ThemeTokens.blend(t.meshC2, 0xFFFFFFFF, 0.18f), 0xCC);
                int botDark = ThemeTokens.withAlpha(t.background, 0xC4);
                fillPaint.setShader(new LinearGradient(0f, cTop, 0f, cBot,
                        new int[]{topDark, botDark}, null, Shader.TileMode.CLAMP));
                rimPaint.setShader(new LinearGradient(0f, cTop, 0f, cBot,
                        new int[]{0x66FFFFFF, 0x26FFFFFF}, null, Shader.TileMode.CLAMP));
            }
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            if (cachedWidth <= 0f) return;
            if (animatedX < 0f) {
                animatedX = tabCx(activeTab);
                targetX = animatedX;
                applyTabTransforms();
            }

            ensureCapsuleShaders();
            float cx = animatedX;
            buildCapsulePath(cx);

            ThemeTokens t = ui.theme;
            int[] sc = navSphereColors(t);

            // 1. Soft diffused drop shadow outside capsule silhouette (zero black bar bleed)
            int shColor = t.light ? ThemeTokens.blend(0xFF0F172A, sc[2], 0.24f) : 0xFF000000;
            shadowPaint.setStyle(Paint.Style.FILL);
            for (int k = 3; k >= 1; k--) {
                shadowPaint.setColor(ThemeTokens.withAlpha(shColor, t.light ? (4 + (4 - k) * 3) : (10 + (4 - k) * 6)));
                canvas.save();
                canvas.translate(0f, k * 1.6f * d);
                canvas.drawPath(capsulePath, shadowPaint);
                canvas.restore();
            }

            // 2. Frosted Liquid-Glass Capsule + 1.8dp white specular rim
            canvas.drawPath(capsulePath, fillPaint);
            canvas.drawPath(capsulePath, rimPaint);

            // 3. Sliding 56dp 3D Glossy Spherical Bubble centered in the dome arch
            float sphereCy = topHeadroom + 2f * d;
            float pulse = (voiceActive && activeTab == 2 && motionEnabled)
                    ? (0.5f + 0.5f * (float) Math.sin(SystemClock.elapsedRealtime() / 240.0))
                    : 0f;
            float glowR = sphereRadius + (10f + 5f * pulse) * d;
            glowPaint.setShader(new RadialGradient(cx, sphereCy + 2f * d, glowR,
                    new int[]{
                            ThemeTokens.withAlpha(sc[1], Math.round(92 + 40 * pulse)),
                            ThemeTokens.withAlpha(sc[2], 0x24),
                            0x00000000
                    },
                    new float[]{0.35f, 0.72f, 1f}, Shader.TileMode.CLAMP));
            canvas.drawCircle(cx, sphereCy + 2f * d, glowR, glowPaint);

            spherePaint.setShader(new RadialGradient(
                    cx - 8f * d, sphereCy - 10f * d, sphereRadius * 1.68f,
                    new int[]{sc[0], sc[1], sc[2]},
                    new float[]{0f, 0.52f, 1f}, Shader.TileMode.CLAMP));
            canvas.drawCircle(cx, sphereCy, sphereRadius, spherePaint);

            sphereRimPaint.setColor(t.light ? 0x66FFFFFF : 0x52FFFFFF);
            canvas.drawCircle(cx, sphereCy, sphereRadius - 0.6f * d, sphereRimPaint);

            // Top specular highlight crescent (white @ 78% -> 5% -> 0%)
            float specCx = cx - 5f * d;
            float specCy = sphereCy - 11f * d;
            specularPaint.setShader(new RadialGradient(
                    specCx, specCy, sphereRadius * 0.72f,
                    new int[]{0xC7FFFFFF, 0x26FFFFFF, 0x0DFFFFFF, 0x00FFFFFF},
                    new float[]{0f, 0.55f, 0.80f, 1f}, Shader.TileMode.CLAMP));
            canvas.save();
            canvas.clipPath(capsulePath);
            canvas.drawOval(new RectF(
                    cx - sphereRadius * 0.68f, sphereCy - sphereRadius * 0.88f,
                    cx + sphereRadius * 0.54f, sphereCy - sphereRadius * 0.08f), specularPaint);
            canvas.restore();

            if (voiceActive && activeTab == 2 && motionEnabled && isShown()) {
                postInvalidateOnAnimation();
            }
        }
    }

    static void attachPressEffect(View view, boolean motionEnabled) {
        attachPressEffect(view, motionEnabled, 0.96f);
    }

    static void attachPressEffect(View view, boolean motionEnabled, float downScale) {
        if (!motionEnabled || view == null) return;
        view.setOnTouchListener((v, event) -> {
            int a = event.getActionMasked();
            if (a == MotionEvent.ACTION_DOWN) {
                v.animate().cancel();
                v.animate().scaleX(downScale).scaleY(downScale).setDuration(110)
                        .setInterpolator(new DecelerateInterpolator()).start();
            } else if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) {
                v.animate().cancel();
                v.animate().scaleX(1f).scaleY(1f).setDuration(260)
                        .setInterpolator(new OvershootInterpolator(1.1f)).start();
            }
            return false;
        });
    }

    static void springEnter(View view, boolean motionEnabled) {
        if (view == null) return;
        view.animate().cancel();
        if (!motionEnabled) {
            view.setAlpha(1f);
            view.setTranslationY(0f);
            view.setScaleX(1f);
            view.setScaleY(1f);
            return;
        }
        float offset = 12f * view.getResources().getDisplayMetrics().density;
        view.setAlpha(0f);
        view.setTranslationY(offset);
        view.setScaleX(0.97f);
        view.setScaleY(0.97f);
        view.animate().alpha(1f).translationY(0f).scaleX(1f).scaleY(1f)
                .setDuration(320)
                .setInterpolator(new OvershootInterpolator(1.1f))
                .start();
    }

    LinearLayout vertical() {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setClipChildren(false);
        l.setClipToPadding(false);
        return l;
    }

    LinearLayout row() {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        l.setClipChildren(false);
        l.setClipToPadding(false);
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
        t.setPadding(dp(16), dp(12), dp(16), dp(12));
        t.setMinimumHeight(dp(48));
        t.setBackground(waterDropCard(18));
        clearShadow(t);
        t.setClickable(true);
        t.setFocusable(true);
        attachPressEffect(t, true);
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

    /** Sticky theme-matched frosted top header surface (zero black strip or dark scrim). */
    android.graphics.drawable.Drawable headerFadeBackdrop() {
        int topColor;
        int botColor;
        if ("crimson".equals(theme.id)) {
            int deepRuby = ThemeTokens.blend(theme.meshC2, theme.background, 0.30f);
            topColor = ThemeTokens.withAlpha(deepRuby, 0xEE);
            botColor = ThemeTokens.withAlpha(ThemeTokens.blend(theme.meshC2, theme.background, 0.45f), 0xEA);
        } else if (!theme.light) {
            int slate = ThemeTokens.blend(theme.meshC2, theme.background, 0.48f);
            topColor = ThemeTokens.withAlpha(slate, 0xEE);
            botColor = ThemeTokens.withAlpha(ThemeTokens.blend(theme.meshC1, theme.background, 0.45f), 0xEA);
        } else {
            int soft = ThemeTokens.blend(theme.background, theme.meshC1, 0.32f);
            topColor = ThemeTokens.withAlpha(soft, 0xF2);
            botColor = ThemeTokens.withAlpha(soft, 0xF0);
        }
        GradientDrawable surface = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM, new int[]{topColor, botColor});
        int borderColor = theme.light ? 0x1A0F172A : 0x26FFFFFF;
        GradientDrawable bottomLine = new GradientDrawable();
        bottomLine.setColor(borderColor);
        LayerDrawable ld = new LayerDrawable(new Drawable[]{surface, bottomLine});
        int lineH = Math.max(1, dp(0.75f));
        ld.setLayerInset(1, 0, 0, 0, 0);
        ld.setLayerGravity(1, Gravity.BOTTOM | Gravity.FILL_HORIZONTAL);
        ld.setLayerHeight(1, lineH);
        return ld;
    }

    /** Soft frosted backdrop fading upward from bottom dock so scrolled content tucks smoothly beneath it. */
    android.graphics.drawable.Drawable bottomDockFadeBackdrop() {
        int base = theme.background;
        return new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{
                ThemeTokens.withAlpha(base, 0x00),
                ThemeTokens.withAlpha(base, theme.light ? 0xCC : 0xB4),
                ThemeTokens.withAlpha(base, theme.light ? 0xF0 : 0xE2)
        });
    }

    /** Custom frosted glass popup surface (28dp radius, light Pearl 0xEBFFFFFF / dark 0xE0181C24, 1dp subtle border). */
    GradientDrawable glassDialogSurface(int radiusDp) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(theme.light ? 0xEBFFFFFF : 0xE0181C24);
        d.setCornerRadius(dp(radiusDp));
        d.setStroke(Math.max(1, dp(1)), theme.light ? 0x220F172A : 0x33FFFFFF);
        return d;
    }

    /** Sleek 44dp-tall 22dp-radius rounded pill action button for Liquid Glass dialogs. */
    TextView dialogActionPill(String label, boolean primary, Runnable onClick) {
        TextView btn = text(label, 14, primary
                ? (theme.light ? 0xFFFFFFFF : theme.saveText)
                : theme.textPrimary);
        btn.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        btn.setGravity(Gravity.CENTER);
        btn.setSingleLine(true);
        btn.setEllipsize(TextUtils.TruncateAt.END);
        btn.setMinimumHeight(dp(44));
        btn.setPadding(dp(16), dp(10), dp(16), dp(10));
        int fill = primary
                ? (theme.light ? 0xFF007AFF : theme.saveGradStart)
                : (theme.light ? 0x18111827 : 0x1FFFFFFF);
        btn.setBackground(waterDropDrawable(shape(fill, 22, 0), 22));
        clearShadow(btn);
        btn.setClickable(true);
        btn.setFocusable(true);
        attachPressEffect(btn, true);
        if (onClick != null) btn.setOnClickListener(v -> onClick.run());
        return btn;
    }

    TextView dialogMenuItem(String label, Runnable onClick) {
        TextView item = text(label, 14, theme.textPrimary);
        item.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        item.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
        item.setMinimumHeight(dp(48));
        item.setPadding(dp(16), dp(12), dp(16), dp(12));
        item.setBackground(waterDropDrawable(shape(theme.light ? 0x10111827 : 0x16FFFFFF, 18, 0), 18));
        clearShadow(item);
        item.setClickable(true);
        item.setFocusable(true);
        attachPressEffect(item, true);
        if (onClick != null) item.setOnClickListener(v -> onClick.run());
        return item;
    }

    /** Sleek Liquid Glass Bottom Sheet surface with top 28dp rounded corners and smooth slide-up entrance. */
    Dialog showGlassBottomSheet(View content) {
        Dialog dlg = new Dialog(c);
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dlg.setCanceledOnTouchOutside(true);

        float r = dp(28);
        GradientDrawable sheetBg = new GradientDrawable();
        sheetBg.setColor(theme.light ? 0xEBFFFFFF : 0xE0181C24);
        sheetBg.setCornerRadii(new float[]{r, r, r, r, 0, 0, 0, 0});
        sheetBg.setStroke(Math.max(1, dp(1)), theme.light ? 0x220F172A : 0x33FFFFFF);

        LinearLayout sheet = vertical();
        sheet.setBackground(sheetBg);
        clearShadow(sheet);
        sheet.setPadding(dp(20), dp(12), dp(20), dp(26));
        sheet.addView(content, new LinearLayout.LayoutParams(-1, -2));

        int screenW = c.getResources().getDisplayMetrics().widthPixels;
        int sheetW = Math.min(screenW, dp(460));
        FrameLayout wrap = new FrameLayout(c);
        wrap.addView(sheet, new FrameLayout.LayoutParams(sheetW, -2, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL));
        dlg.setContentView(wrap);

        Window w = dlg.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            w.setDimAmount(theme.light ? 0.28f : 0.48f);
            w.setGravity(Gravity.BOTTOM);
            w.setLayout(sheetW, ViewGroup.LayoutParams.WRAP_CONTENT);
        }

        sheet.setTranslationY(dp(240));
        sheet.setAlpha(0.75f);
        dlg.show();
        sheet.animate().translationY(0f).alpha(1f).setDuration(320)
                .setInterpolator(new OvershootInterpolator(1.05f)).start();
        return dlg;
    }

    interface DialogSubmit { boolean onSubmit(Dialog dialog); }
    interface MenuPick { void onPick(int index); }

    Dialog showGlassCustomDialog(String title, String message, View customContent,
                                 String primaryLabel, DialogSubmit onPrimary,
                                 String secondaryLabel, Runnable onSecondary) {
        Dialog dlg = new Dialog(c);
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dlg.setCanceledOnTouchOutside(true);
        dlg.setOnCancelListener(d -> { if (onSecondary != null) onSecondary.run(); });

        LinearLayout card = vertical();
        card.setBackground(glassDialogSurface(28));
        clearShadow(card);
        card.setPadding(dp(22), dp(20), dp(22), dp(18));

        if (title != null && !title.isEmpty()) {
            TextView tvTitle = text(title, 18.5f, theme.textPrimary);
            tvTitle.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
            card.addView(tvTitle);
        }
        if (message != null && !message.isEmpty()) {
            gap(card, 10);
            TextView tvMsg = text(message, 14f, theme.textSecondary);
            tvMsg.setLineSpacing(dp(3), 1.12f);
            card.addView(tvMsg);
        }
        if (customContent != null) {
            gap(card, 12);
            card.addView(customContent, new LinearLayout.LayoutParams(-1, -2));
        }

        boolean hasPrimary = primaryLabel != null && !primaryLabel.isEmpty();
        boolean hasSecondary = secondaryLabel != null && !secondaryLabel.isEmpty();
        if (hasPrimary || hasSecondary) {
            gap(card, 18);
            LinearLayout btnRow = row();
            if (hasSecondary) {
                TextView cancelBtn = dialogActionPill(secondaryLabel, false, () -> {
                    dlg.dismiss();
                    if (onSecondary != null) onSecondary.run();
                });
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(44), 1f);
                if (hasPrimary) lp.rightMargin = dp(8);
                btnRow.addView(cancelBtn, lp);
            }
            if (hasPrimary) {
                TextView okBtn = dialogActionPill(primaryLabel, true, () -> {
                    if (onPrimary == null || onPrimary.onSubmit(dlg)) dlg.dismiss();
                });
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(44), 1f);
                if (hasSecondary) lp.leftMargin = dp(8);
                btnRow.addView(okBtn, lp);
            }
            card.addView(btnRow, new LinearLayout.LayoutParams(-1, -2));
        }

        int screenW = c.getResources().getDisplayMetrics().widthPixels;
        int dialogW = Math.min(Math.round(screenW * 0.90f), dp(410));
        FrameLayout wrap = new FrameLayout(c);
        wrap.addView(card, new FrameLayout.LayoutParams(dialogW, -2, Gravity.CENTER));
        dlg.setContentView(wrap);

        Window w = dlg.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            w.setDimAmount(theme.light ? 0.28f : 0.46f);
            w.setLayout(dialogW, ViewGroup.LayoutParams.WRAP_CONTENT);
        }
        card.setScaleX(0.94f);
        card.setScaleY(0.94f);
        card.setTranslationY(dp(14));
        card.setAlpha(0.7f);
        dlg.show();
        card.animate().scaleX(1f).scaleY(1f).translationY(0f).alpha(1f)
                .setDuration(300)
                .setInterpolator(new OvershootInterpolator(1.1f))
                .start();
        return dlg;
    }

    void showGlassConfirm(String title, String message, String confirmLabel, String cancelLabel,
                          Runnable onConfirm, Runnable onCancel) {
        showGlassCustomDialog(title, message, null,
                confirmLabel, d -> { if (onConfirm != null) onConfirm.run(); return true; },
                cancelLabel, onCancel);
    }

    void showGlassMessage(String title, String message, String closeLabel) {
        showGlassCustomDialog(title, message, null, null, null, closeLabel, null);
    }

    void showGlassMenu(String title, String[] items, MenuPick onPick, String closeLabel) {
        int maxH = Math.round(c.getResources().getDisplayMetrics().heightPixels * 0.56f);
        ScrollView sv = new ScrollView(c);
        sv.setVerticalScrollBarEnabled(false);
        sv.setOverScrollMode(View.OVER_SCROLL_NEVER);
        LinearLayout list = vertical();
        final Dialog[] holder = new Dialog[1];
        for (int i = 0; i < items.length; i++) {
            final int idx = i;
            TextView row = dialogMenuItem(items[i], () -> {
                if (holder[0] != null) holder[0].dismiss();
                if (onPick != null) onPick.onPick(idx);
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
            if (i < items.length - 1) lp.bottomMargin = dp(8);
            list.addView(row, lp);
        }
        sv.addView(list, new ScrollView.LayoutParams(-1, -2));
        FrameLayout bound = new FrameLayout(c) {
            @Override protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
                super.onMeasure(widthMeasureSpec, MeasureSpec.makeMeasureSpec(maxH, MeasureSpec.AT_MOST));
            }
        };
        bound.addView(sv, new FrameLayout.LayoutParams(-1, -2));
        holder[0] = showGlassCustomDialog(title, null, bound, null, null, closeLabel, null);
    }

    BackdropView backdrop() {
        return new BackdropView(c, theme);
    }

    /** Ambient molten Liquid Glass backdrop with 3 drifting gradient blobs (60fps when motion enabled). */
    static final class BackdropView extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint edgePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private ThemeTokens tokens;
        private boolean listening;
        private boolean motion = true;
        private float glowWeight = 0f;
        private long lastTick = SystemClock.elapsedRealtime();

        private float blurRadiusDp = 24f;

        BackdropView(Context c, ThemeTokens tokens) {
            super(c);
            this.tokens = tokens;
            setBlurRadius(24f);
        }

        void setBlurRadius(float radiusDp) {
            this.blurRadiusDp = Math.max(0f, Math.min(40f, radiusDp));
            if (android.os.Build.VERSION.SDK_INT >= 31) {
                try {
                    setRenderEffect(this.blurRadiusDp >= 1f
                            ? RenderEffect.createBlurEffect(this.blurRadiusDp, this.blurRadiusDp, Shader.TileMode.CLAMP)
                            : null);
                } catch (Throwable ignored) {}
            }
            invalidate();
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
            float w = getWidth(), h = getHeight();
            if (w <= 0 || h <= 0) return;

            long now = SystemClock.elapsedRealtime();
            float dt = Math.min(0.05f, Math.max(0.001f, (now - lastTick) / 1000f));
            lastTick = now;
            float target = listening ? 1f : 0f;
            glowWeight += (target - glowWeight) * Math.min(1f, dt * 5f);

            // OriginOS 7 Liquid Glass Mesh Canvas: base canvas + 3 slow-drifting blurred blobs
            canvas.drawColor(tokens.background);

            double t1 = motion ? (now / 5200.0) : 0.0;
            double t2 = motion ? (now / 6700.0) : 0.0;
            double t3 = motion ? (now / 7900.0) : 0.0;

            float x1 = w * (0.18f + 0.24f * (float) Math.sin(t1));
            float y1 = h * (0.18f + 0.16f * (float) Math.cos(t1 * 0.85));
            p.setShader(new RadialGradient(x1, y1, Math.max(w, h) * 0.68f,
                    new int[]{tokens.meshC1, ThemeTokens.withAlpha(tokens.meshC1, 0x66), 0x00000000},
                    new float[]{0f, 0.48f, 1f}, Shader.TileMode.CLAMP));
            canvas.drawRect(0, 0, w, h, p);

            float x2 = w * (0.82f - 0.24f * (float) Math.cos(t2));
            float y2 = h * (0.46f + 0.20f * (float) Math.sin(t2 * 0.92));
            p.setShader(new RadialGradient(x2, y2, Math.max(w, h) * 0.68f,
                    new int[]{tokens.meshC2, ThemeTokens.withAlpha(tokens.meshC2, 0x55), 0x00000000},
                    new float[]{0f, 0.48f, 1f}, Shader.TileMode.CLAMP));
            canvas.drawRect(0, 0, w, h, p);

            float x3 = w * (0.48f + 0.22f * (float) Math.sin(t3 * 1.1));
            float y3 = h * (0.86f - 0.22f * (float) Math.cos(t3));
            p.setShader(new RadialGradient(x3, y3, Math.max(w, h) * 0.65f,
                    new int[]{tokens.meshC3, ThemeTokens.withAlpha(tokens.meshC3, 0x55), 0x00000000},
                    new float[]{0f, 0.48f, 1f}, Shader.TileMode.CLAMP));
            canvas.drawRect(0, 0, w, h, p);
            p.setShader(null);

            // Restrained liquid-glass perimeter focus ring while Listening (palette-matched)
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

            if (isShown() && getWindowVisibility() == VISIBLE
                    && (motion || Math.abs(target - glowWeight) > 0.01f)) {
                postInvalidateOnAnimation();
            }
        }
    }

    /** Premium AQEEL [AI] horizontal header logo with NO red dot. */
    static final class AqeelBrandView extends View {
        private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint pillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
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

            // Bold uppercase AQEEL wordmark (22sp, letterSpacing 0.08f, NO red dot)
            float textStart = 4 * d;
            textPaint.setColor(theme.textPrimary);
            textPaint.setTextSize(22f * d);
            textPaint.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
            textPaint.setLetterSpacing(0.08f);
            Paint.FontMetrics fm = textPaint.getFontMetrics();
            float textY = cy - (fm.ascent + fm.descent) * 0.5f;
            canvas.drawText("AQEEL", textStart, textY, textPaint);

            float aqeelW = textPaint.measureText("AQEEL");
            float badgeX = textStart + aqeelW + 8 * d;

            // Frosted pill-shaped "AI" badge (11sp, bold, letterSpacing 0.14f, 8dp hPad / 3dp vPad, 999dp radius)
            Paint aiPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            aiPaint.setTextSize(11f * d);
            aiPaint.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
            aiPaint.setLetterSpacing(0.14f);
            float aiTextW = aiPaint.measureText("AI");
            Paint.FontMetrics afm = aiPaint.getFontMetrics();
            float pillW = aiTextW + 16 * d;
            float pillH = (afm.descent - afm.ascent) + 6 * d;
            RectF aiRect = new RectF(badgeX, cy - pillH * 0.5f, badgeX + pillW, cy + pillH * 0.5f);

            pillPaint.setStyle(Paint.Style.FILL);
            pillPaint.setColor(theme.light ? 0x20101828 : 0x29FFFFFF);
            canvas.drawRoundRect(aiRect, 999 * d, 999 * d, pillPaint);

            pillPaint.setStyle(Paint.Style.STROKE);
            pillPaint.setStrokeWidth(1f * d);
            pillPaint.setColor(theme.light ? 0x38101828 : 0x4DFFFFFF);
            canvas.drawRoundRect(aiRect, 999 * d, 999 * d, pillPaint);

            aiPaint.setColor(theme.textPrimary);
            float aiTextY = cy - (afm.ascent + afm.descent) * 0.5f;
            canvas.drawText("AI", badgeX + 8 * d, aiTextY, aiPaint);

            if (!userBadge.isEmpty()) {
                float userX = badgeX + pillW + 8 * d;
                textPaint.setTextSize(11f * d);
                textPaint.setLetterSpacing(0.02f);
                textPaint.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
                String trimmed = userBadge.length() > 12 ? userBadge.substring(0, 11) + "…" : userBadge;
                float uW = textPaint.measureText(trimmed);
                float maxAvail = getWidth() - userX - 18 * d;
                if (uW <= maxAvail && maxAvail > 24 * d) {
                    float uPillW = uW + 12 * d;
                    float uPillH = 19 * d;
                    RectF rf = new RectF(userX, cy - uPillH * 0.5f, userX + uPillW, cy + uPillH * 0.5f);
                    pillPaint.setStyle(Paint.Style.FILL);
                    pillPaint.setColor(theme.glassFill);
                    canvas.drawRoundRect(rf, 999 * d, 999 * d, pillPaint);
                    pillPaint.setStyle(Paint.Style.STROKE);
                    pillPaint.setColor(theme.border);
                    canvas.drawRoundRect(rf, 999 * d, 999 * d, pillPaint);
                    textPaint.setColor(theme.textSecondary);
                    Paint.FontMetrics fm2 = textPaint.getFontMetrics();
                    canvas.drawText(trimmed, userX + 6 * d, cy - (fm2.ascent + fm2.descent) * 0.5f, textPaint);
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
                animate().cancel();
                animate().scaleX(0.94f).scaleY(0.94f).setDuration(90)
                        .withEndAction(() -> animate().scaleX(1f).scaleY(1f).setDuration(240)
                                .setInterpolator(new OvershootInterpolator(1.2f)).start())
                        .start();
                invalidate();
                if (notify && listener != null) listener.onToggle(value);
            }
        }

        void setOnToggleListener(OnToggleListener l) { this.listener = l; }

        @Override
        protected void onMeasure(int wSpec, int hSpec) {
            float d = getResources().getDisplayMetrics().density;
            setMeasuredDimension(Math.round(50 * d), Math.round(28 * d));
        }

        @Override
        protected void onDraw(Canvas canvas) {
            float w = getWidth(), h = getHeight();
            if (w <= 0 || h <= 0) return;

            float target = checked ? 1f : 0f;
            if (Math.abs(target - thumbPos) > 0.01f) {
                thumbPos += (target - thumbPos) * 0.30f;
                postInvalidateOnAnimation();
            } else {
                thumbPos = target;
            }

            float d = getResources().getDisplayMetrics().density;
            float pad = h * 0.11f;
            float radius = h * 0.5f;
            int trackColor = blendColor(theme.switchOff, theme.primaryAccent, thumbPos);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(trackColor);
            canvas.drawRoundRect(new RectF(0, 0, w, h), radius, radius, paint);

            // Slim 0.9dp specular outline
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Math.max(1f, 0.9f * d));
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
        float strokeDp = 1.75f;
        float glyphFill = 0.46f;
        float shadowAlpha = 0f;
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

        Icon(Context c, String t) {
            this(c, t, 0xFFF0F8FF);
        }

        Icon(Context c, String t, int color) {
            super(c);
            this.type = t;
            this.color = color;
        }

        Icon setStrokeDp(float strokeDp) {
            this.strokeDp = strokeDp;
            invalidate();
            return this;
        }

        Icon setGlyphFill(float glyphFill) {
            this.glyphFill = glyphFill;
            invalidate();
            return this;
        }

        void setType(String t) {
            type = t;
            invalidate();
        }

        void setTint(int color) {
            this.color = color;
            invalidate();
        }

        void setShadow(float alpha) {
            if (Math.abs(this.shadowAlpha - alpha) < 0.02f) return;
            this.shadowAlpha = alpha;
            invalidate();
        }

        @Override
        protected void onDraw(Canvas c) {
            super.onDraw(c);
            float d = getResources().getDisplayMetrics().density;
            float s = Math.min(getWidth(), getHeight()) * glyphFill;
            float x = getWidth() / 2f, y = getHeight() / 2f;
            p.setColor(color);
            p.setStrokeWidth(Math.max(strokeDp * d, s * 0.085f));
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setStrokeJoin(Paint.Join.ROUND);
            p.setStyle(Paint.Style.STROKE);
            if (shadowAlpha > 0.01f) {
                p.setShadowLayer(2.2f * d, 0f, 1.4f * d,
                        ThemeTokens.withAlpha(0xFF0F172A, Math.round(shadowAlpha * 255f)));
            } else {
                p.clearShadowLayer();
            }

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
                case "eq": {
                    p.setStyle(Paint.Style.FILL);
                    float totalH = Math.min(getHeight(), 24f * d);
                    float barW = Math.max(2.6f * d, totalH * 0.14f);
                    float gap = barW * 1.45f;
                    long now = SystemClock.elapsedRealtime();
                    float[] frac = {0.42f, 0.88f, 0.54f};
                    for (int k = 0; k < 3; k++) {
                        float wave = 0.5f + 0.5f * (float) Math.sin(now / 150.0 + k * 1.35);
                        float h = totalH * (0.28f + 0.68f * (0.4f * frac[k] + 0.6f * wave));
                        float bx = x + (k - 1) * gap;
                        c.drawRoundRect(new RectF(bx - barW * 0.5f, y - h * 0.5f, bx + barW * 0.5f, y + h * 0.5f),
                                barW * 0.5f, barW * 0.5f, p);
                    }
                    if (isShown()) postInvalidateOnAnimation();
                    break;
                }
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
                case "heart": {
                    Path hq = new Path();
                    hq.moveTo(x, y + s * 0.38f);
                    hq.cubicTo(x - s * 0.56f, y + s * 0.04f, x - s * 0.48f, y - s * 0.42f, x, y - s * 0.16f);
                    hq.cubicTo(x + s * 0.48f, y - s * 0.42f, x + s * 0.56f, y + s * 0.04f, x, y + s * 0.38f);
                    hq.close();
                    c.drawPath(hq, p);
                    break;
                }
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
                case "cam_badge":
                    c.drawRoundRect(new RectF(x - s * 0.44f, y - s * 0.28f, x + s * 0.44f, y + s * 0.34f), s * 0.12f, s * 0.12f, p);
                    c.drawLine(x - s * 0.18f, y - s * 0.28f, x - s * 0.10f, y - s * 0.42f, p);
                    c.drawLine(x - s * 0.10f, y - s * 0.42f, x + s * 0.10f, y - s * 0.42f, p);
                    c.drawLine(x + s * 0.10f, y - s * 0.42f, x + s * 0.18f, y - s * 0.28f, p);
                    c.drawCircle(x, y + s * 0.04f, s * 0.17f, p);
                    break;
                case "gallery":
                    c.drawRoundRect(new RectF(x - s * 0.42f, y - s * 0.34f, x + s * 0.42f, y + s * 0.34f), s * 0.12f, s * 0.12f, p);
                    p.setStyle(Paint.Style.FILL);
                    c.drawCircle(x - s * 0.18f, y - s * 0.12f, s * 0.08f, p);
                    p.setStyle(Paint.Style.STROKE);
                    c.drawLine(x - s * 0.34f, y + s * 0.22f, x - s * 0.06f, y - s * 0.02f, p);
                    c.drawLine(x - s * 0.06f, y - s * 0.02f, x + s * 0.10f, y + s * 0.14f, p);
                    c.drawLine(x + s * 0.10f, y + s * 0.14f, x + s * 0.24f, y + s * 0.02f, p);
                    c.drawLine(x + s * 0.24f, y + s * 0.02f, x + s * 0.36f, y + s * 0.22f, p);
                    break;
                case "close":
                    c.drawLine(x - s * 0.28f, y - s * 0.28f, x + s * 0.28f, y + s * 0.28f, p);
                    c.drawLine(x + s * 0.28f, y - s * 0.28f, x - s * 0.28f, y + s * 0.28f, p);
                    break;
                case "settings":
                    c.drawCircle(x, y, s * 0.28f, p);
                    for (int k = 0; k < 8; k++) {
                        double a = k * Math.PI / 4;
                        c.drawLine(x + (float) Math.cos(a) * s * 0.35f, y + (float) Math.sin(a) * s * 0.35f,
                                x + (float) Math.cos(a) * s * 0.52f, y + (float) Math.sin(a) * s * 0.52f, p);
                    }
                    break;
                case "flip": {
                    c.drawArc(new RectF(x - s * 0.36f, y - s * 0.34f, x + s * 0.36f, y + s * 0.34f), -160, 130, false, p);
                    c.drawArc(new RectF(x - s * 0.36f, y - s * 0.34f, x + s * 0.36f, y + s * 0.34f), 20, 130, false, p);
                    c.drawLine(x + s * 0.28f, y - s * 0.30f, x + s * 0.38f, y - s * 0.10f, p);
                    c.drawLine(x + s * 0.38f, y - s * 0.10f, x + s * 0.16f, y - s * 0.14f, p);
                    c.drawLine(x - s * 0.28f, y + s * 0.30f, x - s * 0.38f, y + s * 0.10f, p);
                    c.drawLine(x - s * 0.38f, y + s * 0.10f, x - s * 0.16f, y + s * 0.14f, p);
                    break;
                }
            }
        }
    }

    /** Crisp rounded 2dp corner scanner reticle overlay for Neural Lens viewfinder. */
    static final class LensReticleOverlay extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final ThemeTokens theme;

        LensReticleOverlay(Context c, ThemeTokens theme) {
            super(c);
            this.theme = theme;
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeJoin(Paint.Join.ROUND);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float w = getWidth(), h = getHeight();
            if (w <= 0 || h <= 0) return;
            float d = getResources().getDisplayMetrics().density;
            float pad = 16f * d;
            float leg = 18f * d;
            float r = 10f * d;
            paint.setStrokeWidth(2.1f * d);
            paint.setColor(0xD8FFFFFF);
            paint.setShadowLayer(4f * d, 0f, 1f * d, ThemeTokens.withAlpha(theme.primaryAccent, 0x80));

            // Top-left
            Path tl = new Path();
            tl.moveTo(pad, pad + leg);
            tl.lineTo(pad, pad + r);
            tl.quadTo(pad, pad, pad + r, pad);
            tl.lineTo(pad + leg, pad);
            canvas.drawPath(tl, paint);

            // Top-right
            Path tr = new Path();
            tr.moveTo(w - pad - leg, pad);
            tr.lineTo(w - pad - r, pad);
            tr.quadTo(w - pad, pad, w - pad, pad + r);
            tr.lineTo(w - pad, pad + leg);
            canvas.drawPath(tr, paint);

            // Bottom-left
            Path bl = new Path();
            bl.moveTo(pad, h - pad - leg);
            bl.lineTo(pad, h - pad - r);
            bl.quadTo(pad, h - pad, pad + r, h - pad);
            bl.lineTo(pad + leg, h - pad);
            canvas.drawPath(bl, paint);

            // Bottom-right
            Path br = new Path();
            br.moveTo(w - pad - leg, h - pad);
            br.lineTo(w - pad - r, h - pad);
            br.quadTo(w - pad, h - pad, w - pad, h - pad - r);
            br.lineTo(w - pad, h - pad - leg);
            canvas.drawPath(br, paint);
        }
    }
}
