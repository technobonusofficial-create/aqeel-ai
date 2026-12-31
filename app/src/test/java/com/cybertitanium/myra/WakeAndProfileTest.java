package com.cybertitanium.myra;

import org.junit.Test;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.*;
import static org.junit.Assert.*;

public class WakeAndProfileTest {
    @Test public void defaultWakeDoesNotEnableHeyBabyByDefault() {
        WakeWords.Config cfg = WakeWords.buildConfig("Hey Akil", false, "medium", null);
        assertTrue(WakeWords.matches("hey akil", cfg));
        assertTrue(WakeWords.matches("hey a keel", cfg));
        assertFalse(WakeWords.matches("hey baby", cfg));
        assertFalse(WakeWords.matches("baby", cfg));
    }

    @Test public void changingWakePhraseStopsOldDefaultPhrase() {
        WakeWords.Config custom = WakeWords.buildConfig("Hello Nova", false, "medium", null);
        assertTrue(WakeWords.matches("hello nova", custom));
        assertTrue(WakeWords.matches("hello nova open youtube", custom));
        // Old default phrases MUST NOT activate once user switched to "Hello Nova"
        assertFalse(WakeWords.matches("hey akil", custom));
        assertFalse(WakeWords.matches("akil", custom));
        assertFalse(WakeWords.matches("aqeel", custom));
        assertFalse(WakeWords.matches("hey baby", custom));
    }

    @Test public void optionalAlternateHeyBabyOnlyWhenEnabled() {
        WakeWords.Config withBaby = WakeWords.buildConfig("Hello Nova", true, "high", null);
        assertEquals(1, withBaby.requiredStable);
        assertTrue(WakeWords.matches("hello nova", withBaby));
        assertTrue(WakeWords.matches("hey baby", withBaby));
        assertFalse(WakeWords.matches("hey akil", withBaby));
    }

    @Test public void sensitivityThresholdsMatchSpec() {
        assertEquals(3, WakeWords.stableThreshold("low"));
        assertEquals(2, WakeWords.stableThreshold("medium"));
        assertEquals(1, WakeWords.stableThreshold("high"));
    }

    @Test public void openFstSymbolValidationFindsExactWordsAndRejectsMissing() throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        for (String sym : Arrays.asList("hey", "nova", "akil", "baby")) {
            byte[] b = sym.getBytes(StandardCharsets.US_ASCII);
            out.write(new byte[]{(byte) b.length, 0, 0, 0});
            out.write(b);
            out.write(new byte[]{1, 0, 0, 0, 0, 0, 0, 0});
        }
        byte[] header = out.toByteArray();

        assertTrue(WakeWords.findMissingTokensInFstHeader(header, Arrays.asList("hey akil", "hey baby")).isEmpty());
        List<String> missing = WakeWords.findMissingTokensInFstHeader(header, Collections.singletonList("hello nova xyzqwerty"));
        assertEquals(Arrays.asList("hello", "xyzqwerty"), missing);
    }

    @Test public void nonEnglishWakePhraseRejectedHonestly() {
        WakeWords.Validation bn = WakeWords.validateInput(null, "হ্যালো আকিল");
        assertFalse(bn.valid);
        assertTrue(bn.error.contains("English"));
    }

    @Test public void profileNameSanitizeAndAssistantSeparator() {
        assertEquals("Akil Akhtar", ProfileStore.sanitizeName("  Akil   Akhtar  ", 40));
        assertTrue(ProfileStore.sanitizeName("A", 30).length() < 2);
    }
}
