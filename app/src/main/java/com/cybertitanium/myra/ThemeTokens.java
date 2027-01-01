package com.cybertitanium.myra;

/**
 * Official 5-theme OriginOS 7 Liquid Glass catalog for AQEEL AI:
 * Pearl (Default), Blossom (Light Pink), Mint (Light Green), Crimson (Dark Ruby), Obsidian (Dark Glass).
 */
final class ThemeTokens {
    static final String DEFAULT_THEME = "Pearl";
    static final String PEARL = "Pearl", BLOSSOM = "Blossom", MINT = "Mint", CRIMSON = "Crimson", OBSIDIAN = "Obsidian";

    final String id;
    final String name;
    final boolean light;

    // 5-theme Mesh & Glass specs
    final int meshC1, meshC2, meshC3;
    final int background, bgMid, bgBottom;
    final int glassFill, surface, elevatedSurface, tint;
    final int primaryAccent, secondaryAccent;

    // Semantic typography & status tokens
    final int textPrimary, textSecondary, textMuted;
    final int border, highlight, shadow, focus;
    final int success, warning, error;

    // Derived UI tokens (kept compatible across all panels & dialogs)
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

    private ThemeTokens(String id, String name, boolean light,
                        int meshC1, int meshC2, int meshC3,
                        int baseCanvas, int glassFill, int primaryAccent) {
        this.id = id;
        this.name = name;
        this.light = light;
        this.meshC1 = meshC1;
        this.meshC2 = meshC2;
        this.meshC3 = meshC3;
        this.background = baseCanvas;
        this.bgMid = meshC1;
        this.bgBottom = blend(baseCanvas, meshC3, 0.55f);
        this.glassFill = glassFill;
        this.surface = blendOver(glassFill, baseCanvas);
        this.elevatedSurface = glassFill;
        this.primaryAccent = primaryAccent;
        this.secondaryAccent = meshC2;
        this.tint = withAlpha(primaryAccent, 0x22);

        if (light) {
            boolean isBlossom = "blossom".equals(id);
            boolean isMint = "mint".equals(id);
            this.textPrimary = isBlossom ? 0xFF2A0B18 : (isMint ? 0xFF062E22 : 0xFF0F172A);
            this.textSecondary = isBlossom ? 0xFF52283B : (isMint ? 0xFF1A4738 : 0xFF344054);
            this.textMuted = isBlossom ? 0xFF6B3E52 : (isMint ? 0xFF2C5C4C : 0xFF475467);

            this.border = 0xCCFFFFFF;
            this.highlight = 0xE6FFFFFF;
            this.shadow = 0x00000000;
            this.focus = withAlpha(primaryAccent, 0xCC);

            this.success = 0xFF0E7A53;
            this.warning = 0xFF9A5B0C;
            this.error = 0xFFC62828;

            this.glowLeft = withAlpha(meshC1, 0xCC);
            this.glowRight = withAlpha(meshC2, 0xCC);
            this.glowRightSoft = withAlpha(meshC3, 0x99);

            this.glassTop = glassFill;
            this.glassBottom = glassFill;
            this.glassBorderTop = 0xA8FFFFFF;
            this.glassBorderBottom = 0x70FFFFFF;
            this.glassActive = 0xCCFFFFFF;

            this.composerTop = 0xB8FFFFFF;
            this.composerBottom = 0x9EFFFFFF;
            this.navTop = 0xB8FFFFFF;
            this.navBottom = 0x9EFFFFFF;

            this.accentRed = primaryAccent;
            this.accentRedGlow = withAlpha(primaryAccent, 0x55);
            this.accentBlue = ensureContrast(primaryAccent, this.surface, 4.6);
            this.accentGreen = this.success;

            this.switchOff = 0x2B101828;
            this.chipFill = 0x70FFFFFF;
            this.chipSelectedFill = this.accentBlue;
            this.chipSelectedText = 0xFFFFFFFF;
            this.sendCircleBg = this.accentBlue;
            this.sendCircleIcon = 0xFFFFFFFF;

            this.cardTintA1 = glassFill;
            this.cardTintA2 = glassFill;
            this.cardTintB1 = glassFill;
            this.cardTintB2 = glassFill;
            this.cardTintC1 = glassFill;
            this.cardTintC2 = glassFill;

            this.rowGlassTop = 0x70FFFFFF;
            this.rowGlassBottom = 0x5CFFFFFF;
            this.rowGlassBorder = 0x99FFFFFF;

            this.saveGradStart = this.accentBlue;
            this.saveGradEnd = blend(this.accentBlue, blend(primaryAccent, 0xFF000000, 0.34f), 0.55f);
            this.saveText = 0xFFFFFFFF;
            this.saveDisabledBg = 0x20101828;
            this.saveDisabledBorder = 0x33101828;
            this.saveDisabledText = 0x80101828;
        } else {
            this.textPrimary = 0xFFFFFFFF;
            this.textSecondary = 0xFFD9E2EC;
            this.textMuted = 0xFFAAB8C8;

            this.border = 0x4DFFFFFF;
            this.highlight = 0x4DFFFFFF;
            this.shadow = 0x00000000;
            this.focus = withAlpha(primaryAccent, 0xDD);

            this.success = 0xFF5EEAD4;
            this.warning = 0xFFFCD34D;
            this.error = 0xFFFF8A8A;

            this.glowLeft = withAlpha(meshC1, 0xDD);
            this.glowRight = withAlpha(meshC2, 0xCC);
            this.glowRightSoft = withAlpha(meshC3, 0xAA);

            this.glassTop = glassFill;
            this.glassBottom = glassFill;
            this.glassBorderTop = 0x4DFFFFFF;
            this.glassBorderBottom = 0x4DFFFFFF;
            this.glassActive = 0x33FFFFFF;

            this.composerTop = withAlpha(0xFFFFFFFF, Math.min(0x40, ((glassFill >>> 24) & 0xFF) + 0x18));
            this.composerBottom = glassFill;
            this.navTop = withAlpha(0xFFFFFFFF, Math.min(0x42, ((glassFill >>> 24) & 0xFF) + 0x16));
            this.navBottom = glassFill;

            this.accentRed = primaryAccent;
            this.accentRedGlow = withAlpha(primaryAccent, 0x70);
            this.accentBlue = ensureLightContrast(primaryAccent, this.surface, 4.6);
            this.accentGreen = this.success;

            this.switchOff = 0x38FFFFFF;
            this.chipFill = 0x1FFFFFFF;
            this.chipSelectedFill = this.accentBlue;
            this.chipSelectedText = 0xFF0B111A;
            this.sendCircleBg = 0xFFF8FAFC;
            this.sendCircleIcon = 0xFF0F172A;

            this.cardTintA1 = glassFill;
            this.cardTintA2 = glassFill;
            this.cardTintB1 = glassFill;
            this.cardTintB2 = glassFill;
            this.cardTintC1 = glassFill;
            this.cardTintC2 = glassFill;

            this.rowGlassTop = glassFill;
            this.rowGlassBottom = glassFill;
            this.rowGlassBorder = 0x4DFFFFFF;

            this.saveGradStart = ensureDarkButtonBg(primaryAccent);
            this.saveGradEnd = blend(this.saveGradStart, meshC2, 0.25f);
            this.saveText = contrastRatio(0xFFFFFFFF, this.saveGradStart) >= 4.5 ? 0xFFFFFFFF : 0xFF091017;
            this.saveDisabledBg = 0x18FFFFFF;
            this.saveDisabledBorder = 0x30FFFFFF;
            this.saveDisabledText = 0x77F8FAFC;
        }
    }

    static final ThemeTokens[] ALL = {
            new ThemeTokens("pearl",    "Pearl",    true,  0xFFDCEBFF, 0xFFFFE5D0, 0xFFE9E2FF, 0xFFF3F6FC, 0x8FFFFFFF, 0xFF007AFF),
            new ThemeTokens("blossom",  "Blossom",  true,  0xFFFFE0EC, 0xFFFFF0F5, 0xFFFDE2F3, 0xFFFFF5F8, 0x94FFFFFF, 0xFFFF3B7F),
            new ThemeTokens("mint",     "Mint",     true,  0xFFD1FAE5, 0xFFE0F2FE, 0xFFCCFBF1, 0xFFF2FBF7, 0x94FFFFFF, 0xFF00B87C),
            new ThemeTokens("crimson",  "Crimson",  false, 0xFF1A0B0E, 0xFF5C111E, 0xFF2A0810, 0xFF0D0608, 0x14FFFFFF, 0xFFFF2E4C),
            new ThemeTokens("obsidian", "Obsidian", false, 0xFF1F2937, 0xFF374151, 0xFF111827, 0xFF090B0E, 0x12FFFFFF, 0xFF38BDF8)
    };

    static String resolveName(String raw) {
        if (raw == null || raw.trim().isEmpty()) return DEFAULT_THEME;
        String s = raw.trim();
        for (ThemeTokens t : ALL) {
            if (t.name.equalsIgnoreCase(s) || t.id.equalsIgnoreCase(s)) return t.name;
        }
        String low = s.toLowerCase(java.util.Locale.ROOT);
        if (low.contains("blossom") || low.contains("pink") || low.contains("rose")) {
            return BLOSSOM;
        }
        if (low.contains("mint") || low.contains("green") || low.contains("emerald")
                || low.contains("teal") || low.contains("aqua") || low.contains("jade") || low.contains("aurora")) {
            return MINT;
        }
        if (low.contains("crimson") || low.contains("ruby") || low.contains("red")) {
            return CRIMSON;
        }
        if (low.contains("obsidian") || low.contains("black") || low.contains("smoke")) {
            return OBSIDIAN;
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
        String raw = prefs == null ? "pearl" : prefs.themeId();
        return byName(raw);
    }

    static int withAlpha(int argb, int alpha) {
        return (alpha << 24) | (argb & 0x00FFFFFF);
    }

    static int blendOver(int fgArgb, int bgRgb) {
        float a = ((fgArgb >>> 24) & 0xFF) / 255f;
        return blend(bgRgb, 0xFF000000 | (fgArgb & 0x00FFFFFF), a);
    }

    static int blend(int from, int to, float t) {
        int a = Math.round(((from >>> 24) & 0xFF) + (((to >>> 24) & 0xFF) - ((from >>> 24) & 0xFF)) * t);
        int r = Math.round(((from >>> 16) & 0xFF) + (((to >>> 16) & 0xFF) - ((from >>> 16) & 0xFF)) * t);
        int g = Math.round(((from >>> 8) & 0xFF) + (((to >>> 8) & 0xFF) - ((from >>> 8) & 0xFF)) * t);
        int b = Math.round((from & 0xFF) + ((to & 0xFF) - (from & 0xFF)) * t);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    private static int ensureContrast(int fg, int bg, double minRatio) {
        int c = fg;
        for (int i = 0; i < 12; i++) {
            if (contrastRatio(c, bg) >= minRatio) return c;
            c = blend(c, 0xFF09101D, 0.14f);
        }
        return c;
    }

    private static int ensureLightContrast(int fg, int bg, double minRatio) {
        int c = fg;
        for (int i = 0; i < 12; i++) {
            if (contrastRatio(c, bg) >= minRatio) return c;
            c = blend(c, 0xFFF8FAFC, 0.15f);
        }
        return c;
    }

    private static int ensureDarkButtonBg(int bg) {
        if (contrastRatio(0xFFFFFFFF, bg) >= 4.5 || contrastRatio(0xFF091017, bg) >= 4.5) return bg;
        int c = bg;
        for (int i = 0; i < 10; i++) {
            if (contrastRatio(0xFFFFFFFF, c) >= 4.5) return c;
            c = blend(c, 0xFF101828, 0.16f);
        }
        return c;
    }

    static double contrastRatio(int fg, int bg) {
        double l1 = relativeLuminance(fg);
        double l2 = relativeLuminance(bg);
        return (Math.max(l1, l2) + 0.05) / (Math.min(l1, l2) + 0.05);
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
