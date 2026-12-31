package com.cybertitanium.myra;

import org.junit.Test;
import static org.junit.Assert.*;

public class IdentityResponderTest {
    @Test public void bengaliDeveloperIntent() {
        String r = IdentityResponder.match("তোমাকে কে তৈরি করেছে?");
        assertNotNull(r);
        assertTrue(r.contains("মোহাম্মদ আকিল আখতার"));
        assertTrue(r.contains("বাজার গাঁওয়ের"));
        assertTrue(r.contains("মোহাম্মদ আজিজ"));
        assertTrue(r.contains("Akil AI"));
        assertTrue(r.contains("Made with passion by Mohammad Akil Akhtar."));
    }

    @Test public void bengaliVariants() {
        assertEquals(IdentityResponder.BENGALI_RESPONSE, IdentityResponder.match("তোমার ডেভেলপার কে?"));
        assertEquals(IdentityResponder.BENGALI_RESPONSE, IdentityResponder.match("কে তোমাকে বানিয়েছে"));
        assertEquals(IdentityResponder.BENGALI_RESPONSE, IdentityResponder.match("তোমার মালিক কে"));
    }

    @Test public void englishHindiHinglishIntents() {
        assertEquals(IdentityResponder.ENGLISH_RESPONSE, IdentityResponder.match("Who developed you?"));
        assertEquals(IdentityResponder.HINDI_RESPONSE, IdentityResponder.match("तुम्हें किसने बनाया है?"));
        assertEquals(IdentityResponder.HINGLISH_RESPONSE, IdentityResponder.match("Tumhe kisne banaya?"));
    }

    @Test public void userProfileNameDynamicAcrossLanguages() {
        // Unset -> asks cleanly
        String bnUnset = IdentityResponder.matchWithProfiles("আমার নাম কী?", "", "Akil");
        assertNotNull(bnUnset);
        assertFalse(bnUnset.contains("User"));
        assertTrue(bnUnset.contains("সেট করা হয়নি"));

        String enUnset = IdentityResponder.matchWithProfiles("What is my name?", "", "Akil");
        assertNotNull(enUnset);
        assertTrue(enUnset.contains("isn't set"));

        // Updated profile name -> reflects immediately without restart
        String bnSet = IdentityResponder.matchWithProfiles("আমার নাম কী?", "আরিফ", "Akil");
        assertEquals("আপনার নাম আরিফ।", bnSet);

        String bnUpdated = IdentityResponder.matchWithProfiles("আমার নাম কি", "Rahim", "Akil");
        assertEquals("আপনার নাম Rahim।", bnUpdated);

        String enSet = IdentityResponder.matchWithProfiles("What's my name?", "Rahim", "Akil");
        assertEquals("Your name is Rahim.", enSet);
    }

    @Test public void assistantNameSeparateFromWakePhraseAndProfileName() {
        String bnAsst = IdentityResponder.matchWithProfiles("তোমার নাম কী?", "Rahim", "Aqeel");
        assertNotNull(bnAsst);
        assertTrue(bnAsst.contains("Aqeel"));
        assertFalse(bnAsst.contains("Rahim"));

        String enAsst = IdentityResponder.matchWithProfiles("What is your name?", "Rahim", "Nova");
        assertNotNull(enAsst);
        assertTrue(enAsst.contains("Nova"));
        assertFalse(enAsst.contains("Rahim"));

        // Developer bio adopts custom assistantName cleanly
        String devCustom = IdentityResponder.matchWithProfiles("Who developed you?", "Rahim", "Aqeel");
        assertTrue(devCustom.contains("Aqeel AI"));
        assertTrue(devCustom.contains("Mohammad Akil Akhtar"));
    }

    @Test public void unrelatedQueriesDoNotTrigger() {
        assertNull(IdentityResponder.match("আজ আবহাওয়া কেমন?"));
        assertNull(IdentityResponder.match("open YouTube"));
        assertNull(IdentityResponder.match("scroll down"));
        assertNull(IdentityResponder.match("Who is the president of India?"));
    }

    @Test public void emojiStrippedForSpeech() {
        String cleaned = VoiceStudio.cleanForSpeech(IdentityResponder.BENGALI_RESPONSE);
        assertFalse(cleaned.contains("\uD83D\uDE04"));
        assertFalse(cleaned.contains("\uD83E\uDD0D"));
        assertTrue(cleaned.contains("মোহাম্মদ আকিল আখতার"));
        assertTrue(IdentityResponder.BENGALI_SHORT.contains("Akil AI"));
    }
}
