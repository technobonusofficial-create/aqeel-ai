package com.aqeel.ai;
import org.junit.Test;
import static org.junit.Assert.*;
public class DirectCommandTest {
    @Test public void englishScroll(){assertEquals("down",DirectCommand.parse("scroll down").action);}
    @Test public void aqeelScroll(){assertEquals("down",DirectCommand.parse("Hey Aqeel, scroll down").action);assertEquals("down",DirectCommand.parse("আকিল, স্ক্রল করো।").action);}
    @Test public void aqeelTap(){assertEquals("search",DirectCommand.parse("Aqeel tap search").label);}
    @Test public void timerAndControls(){
        assertEquals("300",DirectCommand.parse("set a timer for 5 minutes").label);
        assertEquals("up",DirectCommand.parse("brightness up").label);
        assertEquals("down",DirectCommand.parse("volume down").label);
        assertEquals("on",DirectCommand.parse("flashlight on").label);
    }
    @Test public void banglaScroll(){assertEquals("down",DirectCommand.parse("আকিল, স্ক্রল করো।").action);}
    @Test public void banglaUp(){assertEquals("up",DirectCommand.parse("উপরে স্ক্রল করো").action);}
    @Test public void home(){assertEquals("home",DirectCommand.parse("আকিল, হোমে যাও।").action);}
    @Test public void tap(){assertEquals("search",DirectCommand.parse("Hey Aqeel tap search").label);}
    @Test public void write(){assertEquals("বাংলা টেক টিউটোরিয়াল",DirectCommand.parse("লিখো বাংলা টেক টিউটোরিয়াল").label);}
    @Test public void suffixWrite(){assertEquals("Hello world",DirectCommand.parse("Hello world লিখে দাও").label);}
    @Test public void send(){assertEquals("send",DirectCommand.parse("মেসেজটা পাঠাও").action);}
    @Test public void scrollSuffix(){assertEquals("down",DirectCommand.parse("আকিল স্ক্রল ডাউন করে দাও").action);}
    @Test public void misheardScroll(){assertEquals("down",DirectCommand.parse("স্কুল ডাউন করে দাও").action);}
    @Test public void currentSearch(){assertEquals("বাংলা গান",DirectCommand.parse("সার্চ করো বাংলা গান").label);}
    @Test public void youtubeSearch(){assertEquals("youtube_search",DirectCommand.parse("ইউটিউবে বাংলা গান সার্চ করো").action);}
    @Test public void appSearch(){assertEquals("app_search",DirectCommand.parse("টেলিগ্রামে coding brother সার্চ করো").action);}
    @Test public void appOpen(){assertEquals("ইউটিউব",DirectCommand.parse("ইউটিউব ওপেন করো").label);}
    @Test public void call(){assertEquals("রবি",DirectCommand.parse("রবিকে কল দাও").label);}
    @Test public void telegramDraft(){assertEquals("telegram_draft",DirectCommand.parse("টেলিগ্রাম @codingbrother1: হ্যালো").action);}
    @Test public void fullScroll(){assertEquals("down_long",DirectCommand.parse("ফুল স্ক্রল ডাউন করো").action);}
    @Test public void searchBar(){assertEquals("বাংলা গান",DirectCommand.parse("সার্চ বারে বাংলা গান লিখে সার্চ করো").label);}
    @Test public void busyOn(){assertEquals("busy_on",DirectCommand.parse("বিজি মোড চালু করো").action);}
    @Test public void busyDuration(){assertEquals("60",DirectCommand.parse("৬০ মিনিটের জন্য বিজি মোড চালু করো").label);}
    @Test public void busyOff(){assertEquals("busy_off",DirectCommand.parse("বিজি মোড বন্ধ করো").action);}
    @Test public void directSms(){DirectCommand c=DirectCommand.parse("রবিকে মেসেজ পাঠাও: আমি আসছি");assertEquals("sms_send",c.action);assertEquals("রবি",c.label);assertEquals("আমি আসছি",c.message);}
    @Test public void directWhatsapp(){assertEquals("whatsapp_send",DirectCommand.parse("হোয়াটসঅ্যাপে রবিকে মেসেজ পাঠাও: আমি আসছি").action);}
    @Test public void directTelegram(){assertEquals("telegram_send",DirectCommand.parse("টেলিগ্রামে @codingbrother1 কে মেসেজ পাঠাও: হ্যালো").action);}
    @Test public void clickToOpen(){assertEquals("tap",DirectCommand.parse("এডিট অপশনে ক্লিক করে ওপেন করো").action);}
    @Test public void answerCall(){assertEquals("answer_call",DirectCommand.parse("কল রিসিভ করো").action);}
    @Test public void quotaNoRetry(){assertTrue(GeminiErrors.terminal(429,"RESOURCE_EXHAUSTED"));}
    @Test public void noQuestions(){assertNull(DirectCommand.parse("তুমি কি স্ক্রল করতে পারো?"));assertNull(DirectCommand.parse("I told Aqeel to scroll down"));}
    @Test public void noArbitraryDanger(){assertNull(DirectCommand.parse("Aqeel delete everything"));assertNull(DirectCommand.parse("send all messages"));}
    @Test public void appIconLaunch(){assertEquals("open_app",DirectCommand.parse("টেলিগ্রাম অ্যাপটিতে ক্লিক করো").action);}
    @Test public void appThenSearch(){DirectCommand c=DirectCommand.parse("ক্যাপকাট ওপেন করে টেমপ্লেট লিখে সার্চ করো");assertEquals("app_search",c.action);assertEquals("টেমপ্লেট",c.message);}
    @Test public void appThenScroll(){assertEquals("app_action",DirectCommand.parse("ক্যাপকাট ওপেন করে স্ক্রল ডাউন করো").action);}
    @Test public void explicitRelativeTap(){assertEquals("tap_relative",DirectCommand.parse("স্ক্রিনের মাঝখানে ট্যাপ করো").action);assertNull(DirectCommand.relativePoint("unknown"));}
    @Test public void explicitStableSearch(){assertTrue(DirectCommand.safeStable(DirectCommand.parse("বাংলা গান সার্চ করো"),"বাংলা গান সার্চ করো"));}
    @Test public void noPartialSms(){assertFalse(DirectCommand.safeStable(DirectCommand.parse("রবিকে মেসেজ পাঠাও: আসছি"),"রবিকে মেসেজ পাঠাও: আসছি"));}
    @Test public void launchRetryOnce(){assertEquals("retry",LaunchPolicy.decide("target","aqeel","aqeel","aqeel",2,false));assertEquals("wait",LaunchPolicy.decide("target","aqeel","aqeel","aqeel",3,true));assertEquals("timeout",LaunchPolicy.decide("target","aqeel","aqeel","aqeel",12,true));}
    @Test public void launchVerification(){assertEquals("open",LaunchPolicy.decide("target","target","aqeel","aqeel",0,false));assertEquals("wait",LaunchPolicy.decide("target","other","aqeel","aqeel",4,false));}
}
