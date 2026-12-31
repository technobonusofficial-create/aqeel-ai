package com.cybertitanium.myra;

/** Color and surface palette for Dusk, Pearl, and Crimson glassmorphism themes. */
final class ThemeTokens {
    static final String DUSK = "Dusk", PEARL = "Pearl", CRIMSON = "Crimson";

    final String name;
    final boolean light;
    final int bgTop, bgMid, bgBottom;
    final int glowLeft, glowRight, glowRightSoft;
    final int glassTop, glassBottom, glassBorderTop, glassBorderBottom, glassActive;
    final int composerTop, composerBottom, navTop, navBottom;
    final int textPrimary, textSecondary, textMuted;
    final int accentRed, accentRedGlow, accentBlue, accentGreen;
    final int switchOff, chipFill, chipSelectedFill, chipSelectedText;
    final int statusBar, navBar, sendCircleBg, sendCircleIcon;

    private ThemeTokens(
            String name, boolean light,
            int bgTop, int bgMid, int bgBottom,
            int glowLeft, int glowRight, int glowRightSoft,
            int glassTop, int glassBottom, int glassBorderTop, int glassBorderBottom, int glassActive,
            int composerTop, int composerBottom, int navTop, int navBottom,
            int textPrimary, int textSecondary, int textMuted,
            int accentRed, int accentRedGlow, int accentBlue, int accentGreen,
            int switchOff, int chipFill, int chipSelectedFill, int chipSelectedText,
            int statusBar, int navBar, int sendCircleBg, int sendCircleIcon) {
        this.name = name;
        this.light = light;
        this.bgTop = bgTop;
        this.bgMid = bgMid;
        this.bgBottom = bgBottom;
        this.glowLeft = glowLeft;
        this.glowRight = glowRight;
        this.glowRightSoft = glowRightSoft;
        this.glassTop = glassTop;
        this.glassBottom = glassBottom;
        this.glassBorderTop = glassBorderTop;
        this.glassBorderBottom = glassBorderBottom;
        this.glassActive = glassActive;
        this.composerTop = composerTop;
        this.composerBottom = composerBottom;
        this.navTop = navTop;
        this.navBottom = navBottom;
        this.textPrimary = textPrimary;
        this.textSecondary = textSecondary;
        this.textMuted = textMuted;
        this.accentRed = accentRed;
        this.accentRedGlow = accentRedGlow;
        this.accentBlue = accentBlue;
        this.accentGreen = accentGreen;
        this.switchOff = switchOff;
        this.chipFill = chipFill;
        this.chipSelectedFill = chipSelectedFill;
        this.chipSelectedText = chipSelectedText;
        this.statusBar = statusBar;
        this.navBar = navBar;
        this.sendCircleBg = sendCircleBg;
        this.sendCircleIcon = sendCircleIcon;
    }

    static ThemeTokens of(Prefs prefs) {
        String t = prefs == null ? DUSK : prefs.get("ui_theme", DUSK);
        if (PEARL.equalsIgnoreCase(t)) return PEARL_THEME;
        if (CRIMSON.equalsIgnoreCase(t)) return CRIMSON_THEME;
        return DUSK_THEME;
    }

    static final ThemeTokens DUSK_THEME = new ThemeTokens(
            DUSK, false,
            0xFF10192D, 0xFF1C2942, 0xFF28354D,
            0xAA3A5173, 0xCCE5AE7E, 0x669E6E59,
            0x36FFFFFF, 0x16FFFFFF, 0x68FFFFFF, 0x26FFFFFF, 0x42FFFFFF,
            0x3CFFFFFF, 0x1EFFFFFF, 0x3DFFFFFF, 0x1CFFFFFF,
            0xFFFFFFFF, 0xFFD9E3F0, 0xFFAAB8CC,
            0xFFFF3B30, 0x99FF2D20, 0xFF7AD7FF, 0xFF8BE6C1,
            0x44FFFFFF, 0x2EFFFFFF, 0xFFF7FAFF, 0xFF151C2B,
            0xFF10192D, 0xFF192338, 0xFFF6F8FC, 0xFF192030
    );

    static final ThemeTokens PEARL_THEME = new ThemeTokens(
            PEARL, true,
            0xFFD9E3F0, 0xFFE6ECF5, 0xFFF1E6DC,
            0x99B6C7E0, 0xBBF4D7BF, 0x55E2C3B2,
            0xA8FFFFFF, 0x6EFFFFFF, 0xEEFFFFFF, 0x80FFFFFF, 0xD4FFFFFF,
            0xB4FFFFFF, 0x7AFFFFFF, 0xB8FFFFFF, 0x80FFFFFF,
            0xFF131B2A, 0xFF394862, 0xFF61718D,
            0xFFFF3B30, 0x88FF3B30, 0xFF227CE8, 0xFF139A67,
            0x331B2840, 0x241B2840, 0xFF1B273D, 0xFFFFFFFF,
            0xFFD9E3F0, 0xFFE5DFDA, 0xFF1A253A, 0xFFFFFFFF
    );

    static final ThemeTokens CRIMSON_THEME = new ThemeTokens(
            CRIMSON, false,
            0xFF13060B, 0xFF290A16, 0xFF3B101E,
            0xAA5A1429, 0xCCCF483C, 0x668A202F,
            0x36FFD4DC, 0x16FFFFFF, 0x62FFD0DA, 0x24FFFFFF, 0x44FFCBD4,
            0x3CFFCCD6, 0x1EFFFFFF, 0x3FFFD2DC, 0x1CFFFFFF,
            0xFFFFF6F8, 0xFFEDD2D8, 0xFFC297A1,
            0xFFFF3B30, 0xB0FF2A1F, 0xFFFF98A6, 0xFF8BE6C1,
            0x44FFFFFF, 0x2EFFFFFF, 0xFFFFF5F6, 0xFF2B0A16,
            0xFF13060B, 0xFF270B15, 0xFFFFF5F6, 0xFF280B15
    );
}
