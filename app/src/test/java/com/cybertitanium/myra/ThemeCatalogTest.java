package com.cybertitanium.myra;

import org.junit.Test;
import java.util.*;
import static org.junit.Assert.*;

public class ThemeCatalogTest {
    @Test public void catalogHasStrictlyFiveOfficialLiquidGlassThemes() {
        assertEquals(5, ThemeTokens.ALL.length);
        assertEquals("Dusk", ThemeTokens.DEFAULT_THEME);

        List<String> expected = Arrays.asList("Dusk", "Pearl", "Crimson", "Aurora", "Obsidian");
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

    @Test public void resolveNameAndDefaultsToDusk() {
        assertEquals("Dusk", ThemeTokens.resolveName(null));
        assertEquals("Dusk", ThemeTokens.resolveName(""));
        assertEquals("Dusk", ThemeTokens.resolveName("UnknownTheme"));
        assertEquals("Dusk", ThemeTokens.resolveName("dusk"));
        assertEquals("Pearl", ThemeTokens.resolveName("pearl"));
        assertEquals("Crimson", ThemeTokens.resolveName("crimson"));
        assertEquals("Aurora", ThemeTokens.resolveName("aurora"));
        assertEquals("Obsidian", ThemeTokens.resolveName("obsidian"));
        assertEquals("Pearl", ThemeTokens.resolveName("Pearl White"));
    }
}
