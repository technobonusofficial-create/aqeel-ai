package com.cybertitanium.myra;

import org.junit.Test;
import java.util.*;
import static org.junit.Assert.*;

public class PersonalityModeTest {
    @Test public void defaultsToGfModeSanjidaWithThreeOfficialModes() {
        assertEquals("gf", PersonalityMode.DEFAULT_MODE);
        assertEquals("gf", PersonalityMode.resolveId(null));
        assertEquals("gf", PersonalityMode.resolveId(""));
        assertEquals("friendly", PersonalityMode.resolveId("friendly"));
        assertEquals("pro", PersonalityMode.resolveId("pro"));
        assertEquals(3, PersonalityMode.IDS.length);
        assertEquals("GF Mode (SANJIDA) \uD83D\uDC96", PersonalityMode.labelFor("gf"));
        assertEquals("Friendly Mode \uD83E\uDD1D", PersonalityMode.labelFor("friendly"));
        assertEquals("Pro Assistant Mode \u26A1", PersonalityMode.labelFor("pro"));
    }

    @Test public void gfModePromptIncludesSanjidaLanguageAdaptationAndDynamicName() {
        String withName = PersonalityMode.buildPromptBlock("gf", "Akil");
        assertTrue(withName.contains("SANJIDA"));
        assertTrue(withName.contains("Akil"));
        assertTrue(withName.contains("তুমি"));
        assertTrue(withName.contains("tumhara"));
        assertTrue(withName.contains("2-3 short conversational sentences"));

        String withoutName = PersonalityMode.buildPromptBlock("gf", "");
        assertFalse(withoutName.contains("Saved user name:"));
        assertTrue(withoutName.contains("Never output literal '[Name]'"));
        assertTrue(withoutName.contains("তুমি"));
        assertTrue(withoutName.contains("tum"));
    }

    @Test public void speechCleanerStripsEmojisWithoutAlteringBanglaOrHinglishWords() {
        assertEquals("আমি আছি তো", VoiceStudio.cleanForSpeech("আমি আছি তো ❤️"));
        assertEquals("হ্যাঁ Akil! এখনই করে দিচ্ছি", VoiceStudio.cleanForSpeech("হ্যাঁ Akil! এখনই করে দিচ্ছি 😊"));
        assertEquals("Bilkul! Tumhara kaam ho gaya", VoiceStudio.cleanForSpeech("Bilkul! Tumhara kaam ho gaya ❤️"));
        assertEquals("GF Mode (SANJIDA)", VoiceStudio.cleanForSpeech("GF Mode (SANJIDA) 💖"));
        assertEquals("Pro Assistant Mode", VoiceStudio.cleanForSpeech("Pro Assistant Mode ⚡"));
    }
}
