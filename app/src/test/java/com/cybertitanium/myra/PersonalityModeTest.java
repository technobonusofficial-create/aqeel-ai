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
        java.util.Calendar calNight = java.util.Calendar.getInstance(ist);
        calNight.set(2027, java.util.Calendar.JANUARY, 1, 23, 35, 0);

        String ctxNight = PersonalityMode.liveDeviceClockContext(calNight, ist);
        assertTrue(ctxNight.contains("STRICT LIVE CLOCK & DAY-PERIOD"));
        assertTrue(ctxNight.contains("23:35"));
        assertTrue(ctxNight.contains("NIGHT (PM/AM)"));
        assertTrue(ctxNight.contains("Asia/Kolkata"));
        assertEquals("এখন রাত ১১টা বেজে ৩৫ মিনিট।", PersonalityMode.formatBanglaTime(calNight));

        java.util.Calendar calMorning = java.util.Calendar.getInstance(ist);
        calMorning.set(2027, java.util.Calendar.JANUARY, 2, 9, 5, 0);
        String ctxMorning = PersonalityMode.liveDeviceClockContext(calMorning, ist);
        assertTrue(ctxMorning.contains("09:05"));
        assertTrue(ctxMorning.contains("MORNING (AM)"));
        assertTrue(ctxMorning.contains("সকাল"));
        assertEquals("এখন সকাল ৯টা বেজে ৫ মিনিট।", PersonalityMode.formatBanglaTime(calMorning));

        assertEquals("দুপুর", PersonalityMode.dayPeriods(13)[1]);
        assertEquals("বিকেল", PersonalityMode.dayPeriods(16)[1]);
        assertEquals("সন্ধ্যা", PersonalityMode.dayPeriods(19)[1]);

        assertTrue(PersonalityMode.buildTextSystemInstruction("gf", "Akil", "Akil", "SANJIDA", "bn", "").contains("STRICT LIVE CLOCK & DAY-PERIOD"));
        assertTrue(PersonalityMode.buildLiveSystemInstruction("gf", "Akil", "Akil", "SANJIDA", "bn", "", "").contains("STRICT LIVE CLOCK & DAY-PERIOD"));
        assertNotNull(PersonalityMode.offlineTimeFallbackReply("এখন কটা বাজে?"));
        assertNull(PersonalityMode.offlineTimeFallbackReply("তুমি কেমন আছো?"));
    }

    @Test public void customGfNameOverridesSanjidaAcrossPromptAndIdentityResponder() {
        assertEquals("SANJIDA", PersonalityMode.DEFAULT_GF_NAME);
        assertEquals("SANJIDA", PersonalityMode.sanitizeGfName("   "));
        assertEquals("Ayesha", PersonalityMode.sanitizeGfName("  Ayesha  "));
        assertEquals(20, PersonalityMode.sanitizeGfName("ABCDEFGHIJKLMNOPQRSTUVWXYZ").length());

        String sys = PersonalityMode.buildTextSystemInstruction("gf", "Akil", "Akil", "Ayesha", "bn", "");
        assertTrue(sys.contains("Your name is \"Ayesha\""));
        assertTrue(sys.contains("NEVER call yourself \"SANJIDA\""));

        String bnName = IdentityResponder.matchWithProfilesAndMode("তোমার নাম কি?", "Akil", "Akil", "gf", "Ayesha");
        assertNotNull(bnName);
        assertTrue(bnName.contains("Ayesha"));
        assertFalse(bnName.contains("SANJIDA"));

        String enName = IdentityResponder.matchWithProfilesAndMode("What is your name?", "Akil", "Akil", "gf", "Ayesha");
        assertNotNull(enName);
        assertTrue(enName.contains("Ayesha"));
        assertFalse(enName.contains("SANJIDA"));

        String creator = IdentityResponder.matchWithProfilesAndMode("তোমাকে কে বানিয়েছে?", "Akil", "Akil", "gf", "Ayesha");
        assertNotNull(creator);
        assertTrue(creator.contains("Mohammad Akil Akhtar") || creator.contains("মোহাম্মদ আকিল আখতার"));
    }
}
