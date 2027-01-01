package com.cybertitanium.myra;

import org.junit.Test;
import static org.junit.Assert.*;

public class PersonalityModeTest {
    @Test public void defaultsToGfModeSanjidaWithThreeOfficialModes() {
        assertEquals("gf", PersonalityMode.DEFAULT_MODE);
        assertEquals("gf", PersonalityMode.resolveId(null));
        assertEquals("gf", PersonalityMode.resolveId(""));
        assertEquals("friendly", PersonalityMode.resolveId("friendly"));
        assertEquals("friendly", PersonalityMode.resolveId("Bestie Mode"));
        assertEquals("pro", PersonalityMode.resolveId("pro"));
        assertEquals(3, PersonalityMode.IDS.length);
        assertEquals("GF Mode — SANJIDA \uD83D\uDC96", PersonalityMode.labelFor("gf"));
        assertEquals("Bestie / Friendly Mode \uD83E\uDD1D", PersonalityMode.labelFor("friendly"));
        assertEquals("Pro Assistant Mode \u26A1", PersonalityMode.labelFor("pro"));
    }

    @Test public void gfModeNeverClaimsToBeRoboticAssistant() {
        String textSys = PersonalityMode.buildTextSystemInstruction("gf", "Akil", "Akil", "bn", "");
        assertTrue(textSys.contains("SANJIDA"));
        assertFalse(textSys.contains("AQEEL AI, a helpful personal Android assistant"));

        String liveSys = PersonalityMode.buildLiveSystemInstruction("gf", "Akil", "", "bn", "", "");
        assertTrue(liveSys.contains("You are SANJIDA"));
        assertFalse(liveSys.contains("You are AQEEL AI"));
        assertFalse(liveSys.contains("personal AI voice assistant"));
        assertTrue(liveSys.contains("NEVER say literal '{{userName}}'"));

        String wakeBn = PersonalityMode.wakeGreetingInstruction("gf", "bn", "Akil");
        assertTrue(wakeBn.contains("SANJIDA"));
        assertTrue(wakeBn.contains("আমি আছি তো"));
    }

    @Test public void identityResponderRespectsGfModeForSelfQuestionsButPreservesDeveloperBio() {
        String bnSelf = IdentityResponder.matchWithProfilesAndMode("Tumi ke?", "Akil", "Akil", "gf");
        assertNotNull(bnSelf);
        assertTrue(bnSelf.contains("SANJIDA"));
        assertFalse(bnSelf.contains("ভয়েস অ্যাসিস্ট্যান্ট"));

        String enSelf = IdentityResponder.matchWithProfilesAndMode("Who are you?", "Akil", "Akil", "gf");
        assertNotNull(enSelf);
        assertTrue(enSelf.contains("SANJIDA"));
        assertFalse(enSelf.contains("voice assistant"));

        String devBio = IdentityResponder.matchWithProfilesAndMode("Who created you?", "Akil", "Akil", "gf");
        assertNotNull(devBio);
        assertTrue(devBio.contains("Mohammad Akil Akhtar"));
    }

    @Test public void speechCleanerStripsEmojisWithoutAlteringBanglaOrHinglishWords() {
        assertEquals("আমি আছি তো", VoiceStudio.cleanForSpeech("আমি আছি তো ❤️"));
        assertEquals("হ্যাঁ Akil! এখনই করে দিচ্ছি", VoiceStudio.cleanForSpeech("হ্যাঁ Akil! এখনই করে দিচ্ছি 😊"));
        assertEquals("Bilkul! Tumhara kaam ho gaya", VoiceStudio.cleanForSpeech("Bilkul! Tumhara kaam ho gaya ❤️"));
        assertEquals("GF Mode — SANJIDA", VoiceStudio.cleanForSpeech("GF Mode — SANJIDA 💖"));
        assertEquals("Pro Assistant Mode", VoiceStudio.cleanForSpeech("Pro Assistant Mode ⚡"));
    }
}
