package com.cybertitanium.myra;

/**
 * Semantic liquid-glass design system tokens and 20-theme catalog for AQEEL AI.
 * Zero pink/rose/neon colors; all palettes maintain >= 4.5:1 text contrast.
 */
final class ThemeTokens {
    static final String DEFAULT_THEME = "Arctic Blue";

    // Legacy aliases migrated gracefully
    static final String DUSK = "Midnight Blue", PEARL = "Pearl White", CRIMSON = "Obsidian Black";

    final String name;
    final boolean light;

    // Core semantic tokens (SKILL § Design system)
    final int background, bgMid, bgBottom;
    final int surface, elevatedSurface, tint;
    final int primaryAccent, secondaryAccent;
    final int textPrimary, textSecondary, textMuted;
    final int border, highlight, shadow, focus;
    final int success, warning, error;

    // Derived liquid-glass surface layers & interactive tokens
    final int glowLeft, glowRight, glowRightSoft;
    final int glassTop, glassBottom, glassBorderTop, glassBorderBottom, glassActive;
    final int composerTop, composerBottom, navTop, navBottom;
    final int accentRed, accentRedGlow, accentBlue, accentGreen;
    final int switchOff, chipFill, chipSelectedFill, chipSelectedText;
    final int sendCircleBg, sendCircleIcon;
    final int cardTintA1, cardTintA2, cardTintB1, cardTintB2, cardTintC1, cardTintC2;
    final int rowGlassTop, rowGlassBottom, rowGlassBorder;
    final int saveGradStart, saveGradEnd, saveText;
    final int saveDisabledBg, saveDisabledBorder, saveDisabledText;

    private ThemeTokens(String name, boolean light, int bgHex, int surfaceHex, int primaryHex, int secondaryHex) {
        this.name = name;
        this.light = light;
        this.background = bgHex;
        this.surface = surfaceHex;
        this.primaryAccent = primaryHex;
        this.secondaryAccent = secondaryHex;

        if (light) {
            this.bgMid = blend(bgHex, surfaceHex, 0.45f);
            this.bgBottom = blend(surfaceHex, secondaryHex, 0.22f);
            this.elevatedSurface = withAlpha(blend(0xFFFFFFFF, surfaceHex, 0.22f), 0xE2);
            this.tint = withAlpha(primaryHex, 0x1A);

            this.textPrimary = 0xFF0F172A;
            this.textSecondary = 0xFF2B3B52;
            this.textMuted = 0xFF47576E;

            this.border = withAlpha(blend(primaryHex, 0xFFFFFFFF, 0.45f), 0x88);
            this.highlight = 0xD8FFFFFF;
            this.shadow = withAlpha(blend(primaryHex, 0xFF0B1526, 0.72f), 0x18);
            this.focus = withAlpha(primaryHex, 0xCC);

            this.success = 0xFF0E7A53;
            this.warning = 0xFF9A5B0C;
            this.error = 0xFFB82520;

            this.glowLeft = withAlpha(secondaryHex, 0x55);
            this.glowRight = withAlpha(primaryHex, 0x42);
            this.glowRightSoft = withAlpha(secondaryHex, 0x26);

            this.glassTop = withAlpha(0xFFFFFFFF, 0xC6);
            this.glassBottom = withAlpha(surfaceHex, 0xA8);
            this.glassBorderTop = 0xEEFFFFFF;
            this.glassBorderBottom = withAlpha(blend(primaryHex, surfaceHex, 0.45f), 0x7A);
            this.glassActive = withAlpha(blend(0xFFFFFFFF, surfaceHex, 0.15f), 0xEE);

            this.composerTop = withAlpha(0xFFFFFFFF, 0xEC);
            this.composerBottom = withAlpha(surfaceHex, 0xDC);
            this.navTop = withAlpha(0xFFFFFFFF, 0xF0);
            this.navBottom = withAlpha(surfaceHex, 0xE2);

            this.accentRed = 0xFFD93025;
            this.accentRedGlow = 0x48D93025;
            this.accentBlue = ensureContrast(primaryHex, surfaceHex, 4.6);
            this.accentGreen = this.success;

            this.switchOff = withAlpha(blend(primaryHex, 0xFF1F2D42, 0.55f), 0x36);
            this.chipFill = withAlpha(surfaceHex, 0xAE);
            this.chipSelectedFill = this.accentBlue;
            this.chipSelectedText = 0xFFFFFFFF;
            this.sendCircleBg = this.accentBlue;
            this.sendCircleIcon = 0xFFFFFFFF;

            this.cardTintA1 = withAlpha(0xFFFFFFFF, 0xCF);
            this.cardTintA2 = withAlpha(surfaceHex, 0xB8);
            this.cardTintB1 = withAlpha(blend(0xFFFFFFFF, secondaryHex, 0.14f), 0xD0);
            this.cardTintB2 = withAlpha(blend(surfaceHex, secondaryHex, 0.24f), 0xB6);
            this.cardTintC1 = withAlpha(blend(0xFFFFFFFF, primaryHex, 0.08f), 0xCF);
            this.cardTintC2 = withAlpha(blend(surfaceHex, primaryHex, 0.16f), 0xBA);

            this.rowGlassTop = withAlpha(0xFFFFFFFF, 0xCC);
            this.rowGlassBottom = withAlpha(surfaceHex, 0x86);
            this.rowGlassBorder = withAlpha(blend(primaryHex, 0xFFFFFFFF, 0.52f), 0x99);

            this.saveGradStart = this.accentBlue;
            this.saveGradEnd = blend(this.accentBlue, secondaryHex, 0.30f);
            this.saveText = 0xFFFFFFFF;
            this.saveDisabledBg = withAlpha(blend(primaryHex, 0xFF1E293B, 0.45f), 0x1E);
            this.saveDisabledBorder = withAlpha(blend(primaryHex, 0xFF1E293B, 0.45f), 0x30);
            this.saveDisabledText = 0x88243348;
        } else {
            this.bgMid = blend(bgHex, surfaceHex, 0.50f);
            this.bgBottom = blend(surfaceHex, secondaryHex, 0.20f);
            this.elevatedSurface = withAlpha(blend(surfaceHex, 0xFFFFFFFF, 0.08f), 0xD6);
            this.tint = withAlpha(primaryHex, 0x24);

            this.textPrimary = 0xFFF3F6FB;
            this.textSecondary = 0xFFD2DCEB;
            this.textMuted = 0xFFA2B2C9;

            this.border = withAlpha(blend(primaryHex, 0xFFFFFFFF, 0.45f), 0x5A);
            this.highlight = 0x4CFFFFFF;
            this.shadow = 0x44030710;
            this.focus = withAlpha(primaryHex, 0xDD);

            this.success = 0xFF6BE0B0;
            this.warning = 0xFFF4C068;
            this.error = 0xFFFF8F85;

            this.glowLeft = withAlpha(secondaryHex, 0x62);
            this.glowRight = withAlpha(primaryHex, 0x58);
            this.glowRightSoft = withAlpha(secondaryHex, 0x32);

            this.glassTop = withAlpha(blend(surfaceHex, 0xFFFFFFFF, 0.14f), 0xAA);
            this.glassBottom = withAlpha(surfaceHex, 0x90);
            this.glassBorderTop = 0x66FFFFFF;
            this.glassBorderBottom = 0x28FFFFFF;
            this.glassActive = withAlpha(blend(surfaceHex, primaryHex, 0.28f), 0xCC);

            this.composerTop = withAlpha(blend(surfaceHex, 0xFFFFFFFF, 0.12f), 0xDA);
            this.composerBottom = withAlpha(surfaceHex, 0xCC);
            this.navTop = withAlpha(blend(surfaceHex, 0xFFFFFFFF, 0.14f), 0xDF);
            this.navBottom = withAlpha(surfaceHex, 0xD4);

            this.accentRed = 0xFFD93025;
            this.accentRedGlow = 0x66D93025;
            this.accentBlue = ensureLightContrast(primaryHex, surfaceHex, 4.6);
            this.accentGreen = this.success;

            this.switchOff = 0x3FFFFFFF;
            this.chipFill = withAlpha(blend(surfaceHex, 0xFFFFFFFF, 0.10f), 0x9A);
            this.chipSelectedFill = this.accentBlue;
            this.chipSelectedText = 0xFF0E1726;
            this.sendCircleBg = this.accentBlue;
            this.sendCircleIcon = 0xFF0E1726;

            this.cardTintA1 = withAlpha(blend(surfaceHex, 0xFFFFFFFF, 0.14f), 0xB8);
            this.cardTintA2 = withAlpha(surfaceHex, 0x96);
            this.cardTintB1 = withAlpha(blend(surfaceHex, primaryHex, 0.20f), 0xB8);
            this.cardTintB2 = withAlpha(blend(surfaceHex, secondaryHex, 0.16f), 0x96);
            this.cardTintC1 = withAlpha(blend(surfaceHex, secondaryHex, 0.22f), 0xB8);
            this.cardTintC2 = withAlpha(surfaceHex, 0x9A);

            this.rowGlassTop = withAlpha(blend(surfaceHex, 0xFFFFFFFF, 0.14f), 0x8E);
            this.rowGlassBottom = withAlpha(bgHex, 0x6A);
            this.rowGlassBorder = 0x42FFFFFF;

            this.saveGradStart = blend(primaryHex, 0xFF1F3B68, 0.28f);
            this.saveGradEnd = secondaryHex;
            this.saveText = contrastRatio(0xFFFFFFFF, this.saveGradStart) >= 4.5 ? 0xFFFFFFFF : 0xFF0E1726;
            this.saveDisabledBg = 0x22FFFFFF;
            this.saveDisabledBorder = 0x2AFFFFFF;
            this.saveDisabledText = 0x88E4ECF7;
        }
    }

    static final ThemeTokens[] ALL = {
            new ThemeTokens("Arctic Blue",      true,  0xFFEAF5FF, 0xFFD4E9FA, 0xFF2878C8, 0xFF80C9F0),
            new ThemeTokens("Emerald Glass",    true,  0xFFE9F7F1, 0xFFCFECE0, 0xFF16805B, 0xFF63BFA0),
            new ThemeTokens("Sapphire Blue",    true,  0xFFEDF1FF, 0xFFD7E2FF, 0xFF2451C4, 0xFF648DF0),
            new ThemeTokens("Champagne Gold",   true,  0xFFFBF6E9, 0xFFF2E5C9, 0xFFA97932, 0xFFD5B575),
            new ThemeTokens("Liquid Silver",    true,  0xFFF3F5F8, 0xFFE0E5EC, 0xFF66788F, 0xFFA8B7C9),
            new ThemeTokens("Ocean Aqua",       true,  0xFFE5F8FA, 0xFFC8EEF0, 0xFF087E91, 0xFF5AC8D0),
            new ThemeTokens("Royal Violet",     true,  0xFFF2EDFF, 0xFFE2D8FA, 0xFF6741BD, 0xFFA387E5),
            new ThemeTokens("Obsidian Black",   false, 0xFF171A20, 0xFF292D36, 0xFFA9B6CB, 0xFF64748B),
            new ThemeTokens("Mint Luxury",      true,  0xFFEDFAF4, 0xFFD2F1E2, 0xFF23876B, 0xFF79CDB1),
            new ThemeTokens("Midnight Blue",    false, 0xFF111B31, 0xFF1D3050, 0xFF7CAAF5, 0xFF4D78BA),
            new ThemeTokens("Pearl White",      true,  0xFFF8F9FB, 0xFFE8EDF3, 0xFF64748B, 0xFFAABDD0),
            new ThemeTokens("Ocean Teal",       true,  0xFFE8F5F4, 0xFFCDE9E7, 0xFF147C80, 0xFF55B9B3),
            new ThemeTokens("Lavender Crystal", true,  0xFFF5F1FF, 0xFFE8DDF9, 0xFF7856B5, 0xFFB49AD9),
            new ThemeTokens("Royal Bronze",     true,  0xFFF8F0E9, 0xFFEAD8C7, 0xFF98633F, 0xFFC79770),
            new ThemeTokens("Electric Cyan",    true,  0xFFE7F9FF, 0xFFC7EFFB, 0xFF007DAA, 0xFF4DCBEA),
            new ThemeTokens("Sage Luxury",      true,  0xFFF0F4EA, 0xFFDEE8D5, 0xFF59794D, 0xFF9CB68C),
            new ThemeTokens("Cobalt Glass",     true,  0xFFECF1FF, 0xFFD5E0FC, 0xFF244BC1, 0xFF6485DF),
            new ThemeTokens("Amber Crystal",    true,  0xFFFFF6E7, 0xFFF9E5BE, 0xFFB5781B, 0xFFE5B653),
            new ThemeTokens("Titanium Smoke",   false, 0xFF252A31, 0xFF383F48, 0xFFB2BFCE, 0xFF77889A),
            new ThemeTokens("Forest Jade",      true,  0xFFEAF3ED, 0xFFD2E5D8, 0xFF276C4A, 0xFF70A98A)
    };

    static String resolveName(String raw) {
        if (raw == null || raw.trim().isEmpty()) return DEFAULT_THEME;
        String s = raw.trim();
        if ("Dusk".equalsIgnoreCase(s)) return "Midnight Blue";
        if ("Pearl".equalsIgnoreCase(s)) return "Pearl White";
        if ("Crimson".equalsIgnoreCase(s)) return "Obsidian Black";
        for (ThemeTokens t : ALL) {
            if (t.name.equalsIgnoreCase(s)) return t.name;
        }
        return DEFAULT_THEME;
    }

    static ThemeTokens byName(String name) {
        String resolved = resolveName(name);
        for (ThemeTokens t : ALL) {
            if (t.name.equals(resolved)) return t;
        }
        return ALL[0];
    }

    static ThemeTokens of(Prefs prefs) {
        String raw = prefs == null ? DEFAULT_THEME : prefs.get("ui_theme", DEFAULT_THEME);
        return byName(raw);
    }

    static int withAlpha(int argb, int alpha) {
        return (alpha << 24) | (argb & 0x00FFFFFF);
    }

    static int blend(int from, int to, float t) {
        int a = Math.round(((from >>> 24) & 0xFF) + (((to >>> 24) & 0xFF) - ((from >>> 24) & 0xFF)) * t);
        int r = Math.round(((from >>> 16) & 0xFF) + (((to >>> 16) & 0xFF) - ((from >>> 16) & 0xFF)) * t);
        int g = Math.round(((from >>> 8) & 0xFF) + (((to >>> 8) & 0xFF) - ((from >>> 8) & 0xFF)) * t);
        int b = Math.round((from & 0xFF) + ((to & 0xFF) - (from & 0xFF)) * t);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    /** Darken a light-theme primary accent until it achieves target WCAG contrast on surface. */
    private static int ensureContrast(int fg, int bg, double minRatio) {
        int c = fg;
        for (int i = 0; i < 12; i++) {
            if (contrastRatio(c, bg) >= minRatio) return c;
            c = blend(c, 0xFF0B1526, 0.14f);
        }
        return c;
    }

    /** Lighten a dark-theme primary accent until it achieves target WCAG contrast on dark surface. */
    private static int ensureLightContrast(int fg, int bg, double minRatio) {
        int c = fg;
        for (int i = 0; i < 12; i++) {
            if (contrastRatio(c, bg) >= minRatio) return c;
            c = blend(c, 0xFFF4F7FC, 0.15f);
        }
        return c;
    }

    static double contrastRatio(int fg, int bg) {
        double l1 = relativeLuminance(fg);
        double l2 = relativeLuminance(bg);
        double hi = Math.max(l1, l2);
        double lo = Math.min(l1, l2);
        return (hi + 0.05) / (lo + 0.05);
    }

    private static double relativeLuminance(int rgb) {
        double r = linearize(((rgb >>> 16) & 0xFF) / 255.0);
        double g = linearize(((rgb >>> 8) & 0xFF) / 255.0);
        double b = linearize((rgb & 0xFF) / 255.0);
        return 0.2126 * r + 0.7152 * g + 0.0722 * b;
    }

    private static double linearize(double c) {
        return c <= 0.03928 ? c / 12.92 : Math.pow((c + 0.055) / 1.055, 2.4);
    }
}
