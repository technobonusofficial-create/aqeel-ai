package com.aqeel.ai;

import com.aqeel.ai.data.AqeelPreferences;
import com.aqeel.ai.tools.BlockedApps;
import com.aqeel.ai.tools.ContactHelper;
import org.junit.Test;
import static org.junit.Assert.*;

public class AqeelPhoneControlTest {
    @Test
    public void strictPhoneControlRulePresentInTextAndLivePrompts() {
        String textSys = PersonalityMode.buildTextSystemInstruction(
                PersonalityMode.MODE_PRO, "AQEEL", "Akil", "SANJIDA", "bn", "");
        String liveSys = PersonalityMode.buildLiveSystemInstruction(
                PersonalityMode.MODE_GF, "AQEEL", "Akil", "SANJIDA", "bn", "", "");
        assertTrue(textSys.contains("[STRICT PHONE CONTROL & AUTOMATION RULE]"));
        assertTrue(liveSys.contains("[STRICT PHONE CONTROL & AUTOMATION RULE]"));
        assertTrue(textSys.contains("status == \"success\""));
        assertTrue(liveSys.contains("AQEEL AI Phone Control"));
        assertTrue(textSys.contains("Mohammad Akil Akhtar"));
    }

    @Test
    public void blockedAppsRejectsFinancialPasswordsAndLuhnCards() {
        assertTrue(BlockedApps.isBlockedApp("com.bKash.customerapp", "bKash"));
        assertTrue(BlockedApps.isBlockedApp("com.google.android.apps.walletnfcrel", "Wallet"));
        assertTrue(BlockedApps.isBlockedApp("com.example.app", "My Bank Mobile"));
        assertFalse(BlockedApps.isBlockedApp("com.google.android.youtube", "YouTube"));
        assertFalse(BlockedApps.isBlockedApp("com.whatsapp", "WhatsApp"));

        assertTrue(BlockedApps.isSensitiveTextInput(true, "Normal", "hello"));
        assertTrue(BlockedApps.isSensitiveTextInput(false, "Enter OTP", "123456"));
        assertTrue(BlockedApps.isSensitiveTextInput(false, "Password field", "abc"));
        assertTrue(BlockedApps.isSensitiveTextInput(false, "Message", "4111 1111 1111 1111"));
        assertFalse(BlockedApps.isSensitiveTextInput(false, "Search YouTube", "lo-fi beats"));

        assertTrue(BlockedApps.isRiskyTapLabel("Confirm Payment"));
        assertTrue(BlockedApps.isRiskyTapLabel("Delete Account"));
        assertFalse(BlockedApps.isRiskyTapLabel("Search"));
    }

    @Test
    public void eightCloudVoicesAndDefaultsConfigured() {
        assertEquals(8, AqeelPreferences.ALL_VOICES.length);
        assertEquals("Aoede", AqeelPreferences.ALL_VOICES[0]);
        assertEquals("Akil", ProfileStore.DEFAULT_ASSISTANT_NAME);
    }

    @Test
    public void phoneControlBanglaCommandsParseWithoutLegacyBrand() {
        DirectCommand openYt = DirectCommand.parse("ইউটিউব খোলো");
        assertNotNull(openYt);
        assertEquals("open_app", openYt.action);

        DirectCommand scrollDown = DirectCommand.parse("নিচে স্ক্রল করো");
        assertNotNull(scrollDown);
        assertEquals("down", scrollDown.action);
    }

    @Test
    public void phoneticContactMatchingResolvesBanglaToEnglishNames() {
        assertTrue(ContactHelper.scoreNameMatch("বাবা", "Dad") >= 80);
        assertTrue(ContactHelper.scoreNameMatch("বাবাকে", "Father") >= 80);
        assertTrue(ContactHelper.scoreNameMatch("আব্বু", "Abbu") >= 90);
        assertTrue(ContactHelper.scoreNameMatch("আম্মু", "Mom") >= 80);
        assertTrue(ContactHelper.scoreNameMatch("ভাই", "Bro") >= 80);
        assertTrue(ContactHelper.scoreNameMatch("রাহুল", "Rahul Das") >= 80);
        assertTrue(ContactHelper.scoreNameMatch("সানি", "Sunny") >= 70);
        assertTrue(ContactHelper.scoreNameMatch("আবির", "Abir") >= 90);
    }

    @Test
    public void gfModeBansRoboticPhrasingAndVoiceCleansEmojis() {
        String gfPrompt = PersonalityMode.buildPromptBlock(PersonalityMode.MODE_GF, "Akil", "MEHRIN");
        assertTrue(gfPrompt.contains("MEHRIN"));
        assertTrue(gfPrompt.contains("আমি আপনাকে কীভাবে সাহায্য করতে পারি?"));
        assertEquals("হ্যাঁ বলো না!", VoiceStudio.cleanForSpeech("হ্যাঁ বলো না! 💖✨"));
    }

    @Test
    public void hinglishCommandParserAndPrivacySafePrimeContactsWork() {
        DirectCommand openYt = DirectCommand.parse("YouTube kholo");
        assertNotNull(openYt);
        assertEquals("open_app", openYt.action);

        DirectCommand callAbbu = DirectCommand.parse("Abbu ko call karo");
        assertNotNull(callAbbu);
        assertEquals("call", callAbbu.action);
        assertEquals("Abbu", callAbbu.label);

        DirectCommand waMom = DirectCommand.parse("WhatsApp karo Mom ko hello");
        assertNotNull(waMom);
        assertEquals("whatsapp_send", waMom.action);
        assertEquals("Mom", waMom.label);
        assertEquals("hello", waMom.message);

        DirectCommand ytSearch = DirectCommand.parse("YouTube par Bangla gaan search karo");
        assertNotNull(ytSearch);
        assertEquals("youtube_search", ytSearch.action);
        assertEquals("Bangla gaan", ytSearch.label);

        assertEquals("up", DirectCommand.parse("volume badhao").label);
        assertEquals("on", DirectCommand.parse("torch on karo").label);
        assertEquals("wifi", DirectCommand.parse("WiFi on karo").label);
        assertTrue(AqeelPreferences.DEFAULT_PRIME_CONTACTS_JSON.contains("+919000000000"));
        assertTrue(AqeelPreferences.DEFAULT_PRIME_CONTACTS_JSON.contains("+919000000001"));
    }
}
