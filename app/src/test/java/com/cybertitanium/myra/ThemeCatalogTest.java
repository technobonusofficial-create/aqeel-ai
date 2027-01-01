package com.cybertitanium.myra;

import org.junit.Test;
import java.util.*;
import static org.junit.Assert.*;

public class ThemeCatalogTest {
    @Test public void catalogHasStrictlyFiveOfficialLiquidGlassThemesWithPearlDefault() {
        assertEquals(5, ThemeTokens.ALL.length);
        assertEquals("Pearl", ThemeTokens.DEFAULT_THEME);

        List<String> expected = Arrays.asList("Pearl", "Blossom", "Mint", "Crimson", "Obsidian");
        Set<String> names = new LinkedHashSet<>();
        Set<String> paletteKeys = new LinkedHashSet<>();
        for (ThemeTokens t : ThemeTokens.ALL) {
            assertTrue("Duplicate name: " + t.name, names.add(t.name));
            String key = t.meshC1 + ":" + t.meshC2 + ":" + t.meshC3 + ":" + t.background + ":" + t.primaryAccent;
            assertTrue("Duplicate palette: " + t.name, paletteKeys.add(key));
        }
        assertEquals(expected, new ArrayList<>(names));
    }

    @Test public void allFiveThemesMeetReadableContrast() {
        for (ThemeTokens t : ThemeTokens.ALL) {
            double cPrimary = ThemeTokens.contrastRatio(t.textPrimary, t.surface);
            double cSecondary = ThemeTokens.contrastRatio(t.textSecondary, t.surface);
            double cAccent = ThemeTokens.contrastRatio(t.accentBlue, t.surface);
            double cSave = ThemeTokens.contrastRatio(t.saveText, t.saveGradStart);

            assertTrue(t.name + " primary text contrast low: " + cPrimary, cPrimary >= 4.5);
            assertTrue(t.name + " secondary text contrast low: " + cSecondary, cSecondary >= 4.5);
            assertTrue(t.name + " accent contrast low: " + cAccent, cAccent >= 4.5);
            assertTrue(t.name + " save button contrast low: " + cSave, cSave >= 4.5);
        }
    }

    @Test public void resolveNameDefaultsToPearl() {
        assertEquals("Pearl", ThemeTokens.resolveName(null));
        assertEquals("Pearl", ThemeTokens.resolveName(""));
        assertEquals("Pearl", ThemeTokens.resolveName("pearl"));
        assertEquals("Pearl", ThemeTokens.resolveName("dusk"));
        assertEquals("Blossom", ThemeTokens.resolveName("blossom"));
        assertEquals("Mint", ThemeTokens.resolveName("mint"));
        assertEquals("Crimson", ThemeTokens.resolveName("crimson"));
        assertEquals("Mint", ThemeTokens.resolveName("aurora"));
        assertEquals("Obsidian", ThemeTokens.resolveName("obsidian"));
        assertEquals("Pearl", ThemeTokens.resolveName("Pearl White"));
    }

    @Test public void orbStyleCatalogRestoresOriginalSixStylesWithAuraDefault() {
        assertEquals(6, OrbView.STYLES.length);
        assertEquals("Aura", OrbView.DEFAULT_STYLE);
        assertEquals(Arrays.asList("Aura", "Glass", "Boond", "Aqeel", "Rings", "Chrome"), Arrays.asList(OrbView.STYLES));
        assertEquals("Aura", OrbView.resolveStyle(null));
        assertEquals("Aura", OrbView.resolveStyle("aurora_core"));
        assertEquals("Glass", OrbView.resolveStyle("glass"));
        assertEquals("Boond", OrbView.resolveStyle("Boond"));
        assertEquals("Aqeel", OrbView.resolveStyle("aqeel"));
        assertEquals("Rings", OrbView.resolveStyle("Rings"));
        assertEquals("Chrome", OrbView.resolveStyle("chrome"));
    }

    @Test public void morphingNavSphereColorsCoverAllThemesDistinctly() {
        Set<String> seen = new LinkedHashSet<>();
        for (ThemeTokens t : ThemeTokens.ALL) {
            int[] c = Ui.navSphereColors(t);
            assertEquals(4, c.length);
            String sig = c[0] + ":" + c[1] + ":" + c[2] + ":" + c[3];
            assertTrue("Duplicate nav sphere colors for " + t.name, seen.add(sig));
        }
        assertArrayEquals(new int[]{0xFF93C5FD, 0xFF2563EB, 0xFF0044CC, 0xFF0066FF}, Ui.navSphereColors(ThemeTokens.byName("Pearl")));
        assertArrayEquals(new int[]{0xFFFDA4AF, 0xFFF43F5E, 0xFFBE123C, 0xFFE11D48}, Ui.navSphereColors(ThemeTokens.byName("Blossom")));
        assertArrayEquals(new int[]{0xFF6EE7B7, 0xFF10B981, 0xFF047857, 0xFF059669}, Ui.navSphereColors(ThemeTokens.byName("Mint")));
    }
}
