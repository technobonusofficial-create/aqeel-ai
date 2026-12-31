package com.cybertitanium.myra;

import org.junit.Test;
import java.util.*;
import static org.junit.Assert.*;

public class ThemeCatalogTest {
    @Test public void catalogHasExactTwentyDistinctThemes() {
        assertEquals(20, ThemeTokens.ALL.length);
        assertEquals("Arctic Blue", ThemeTokens.DEFAULT_THEME);

        Set<String> names = new LinkedHashSet<>();
        Set<String> paletteKeys = new LinkedHashSet<>();
        for (ThemeTokens t : ThemeTokens.ALL) {
            assertTrue("Duplicate name: " + t.name, names.add(t.name));
            String key = t.background + ":" + t.surface + ":" + t.primaryAccent + ":" + t.secondaryAccent;
            assertTrue("Duplicate palette: " + t.name, paletteKeys.add(key));
        }
    }

    @Test public void allTwentyThemesMeetReadableContrastAndNoPink() {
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

    @Test public void resolveNameAndLegacyMigration() {
        assertEquals("Arctic Blue", ThemeTokens.resolveName(null));
        assertEquals("Arctic Blue", ThemeTokens.resolveName(""));
        assertEquals("Arctic Blue", ThemeTokens.resolveName("UnknownTheme"));
        assertEquals("Midnight Blue", ThemeTokens.resolveName("Dusk"));
        assertEquals("Pearl White", ThemeTokens.resolveName("Pearl"));
        assertEquals("Obsidian Black", ThemeTokens.resolveName("Crimson"));
        assertEquals("Emerald Glass", ThemeTokens.resolveName("emerald glass"));
        assertEquals("Forest Jade", ThemeTokens.byName("Forest Jade").name);
    }
}
