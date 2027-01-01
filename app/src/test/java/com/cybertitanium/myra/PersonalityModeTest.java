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

    @Test public void allThreeModesNeverCreditGoogleAndIncludeCreatorKnowledgeBase() {
        for (String m : PersonalityMode.IDS) {
            String textSys = PersonalityMode.buildTextSystemInstruction(m, "Akil", "Akil", "bn", "");
            assertTrue(textSys.contains("NEVER say 'Google', 'Gemini'"));
            assertTrue(textSys.contains("মোহাম্মদ আকিল আখতার"));
            assertTrue(textSys.contains("১৪ মে ২০২৫"));
            assertTrue(textSys.contains("AKIVO"));
            assertTrue(textSys.contains("Khwab e Ishq"));
            assertTrue(textSys.contains("@Techno_Bonus"));
            assertTrue(textSys.contains("@akilbhaiofficial"));
            assertTrue(textSys.contains("এই বিষয়ে আমার কাছে নিশ্চিত তথ্য নেই। অনুমান করে বলতে চাই না।"));

            String liveSys = PersonalityMode.buildLiveSystemInstruction(m, "Akil", "", "bn", "", "");
            assertTrue(liveSys.contains("NEVER say 'Google', 'Gemini'"));
            assertTrue(liveSys.contains(PersonalityMode.CREATOR_INTRO_BN));
        }

        String gfLive = PersonalityMode.buildLiveSystemInstruction("gf", "Akil", "", "bn", "", "");
        assertTrue(gfLive.contains("SANJIDA"));
        assertFalse(gfLive.contains("You are AQEEL AI"));
        assertFalse(gfLive.contains("personal AI voice assistant"));
        assertTrue(gfLive.contains("NEVER say literal '{{userName}}'"));

        String proLive = PersonalityMode.buildLiveSystemInstruction("pro", "Akil", "Akil", "en", "", "");
        assertTrue(proLive.contains("Pro Assistant Mode"));
        assertTrue(proLive.contains("Mohammad Akil Akhtar"));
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

    @Test public void liveClockContextAndBanglaTimeFormattingAreAccurateAtNight() {
        java.util.TimeZone ist = java.util.TimeZone.getTimeZone("Asia/Kolkata");
        java.util.Calendar cal = java.util.Calendar.getInstance(ist);
        cal.set(2027, java.util.Calendar.JANUARY, 1, 23, 35, 0);

        String ctx = PersonalityMode.liveDeviceClockContext(cal, ist);
        assertTrue(ctx.contains("LIVE DEVICE CONTEXT"));
        assertTrue(ctx.contains("23:35"));
        assertTrue(ctx.contains("Asia/Kolkata"));
        assertTrue(ctx.contains("get_current_time"));

        assertEquals("এখন রাত ১১টা বেজে ৩৫ মিনিট।", PersonalityMode.formatBanglaTime(cal));
        assertTrue(PersonalityMode.buildTextSystemInstruction("gf", "Akil", "Akil", "bn", "").contains("LIVE DEVICE CONTEXT"));
        assertTrue(PersonalityMode.buildLiveSystemInstruction("gf", "Akil", "Akil", "bn", "", "").contains("LIVE DEVICE CONTEXT"));
        assertNotNull(PersonalityMode.offlineTimeFallbackReply("এখন কটা বাজে?"));
        assertNull(PersonalityMode.offlineTimeFallbackReply("তুমি কেমন আছো?"));
    }
}
