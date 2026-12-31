package com.cybertitanium.myra;
import java.util.*;
import java.util.regex.*;
/** Explicit external-message and bounded foreground workflow syntax. Preserve literal message punctuation. */
final class ExplicitActions {
    static String strip(String raw){return raw==null?"":raw.trim().replaceFirst("(?i)^(?:(?:hey|hello|হ্যালো)\\s+)?(?:aqeel|akil|আকিল|আকীল|myra|mira|মাইরা|মায়রা|মায়রা)[,،: ]+","").trim();}
    static DirectCommand parse(String raw){
        String s=strip(raw);Matcher m;
        m=Pattern.compile("(?i)^(?:messenger(?: এ|তে)?|মেসেঞ্জার(?:ে| এ)?|ম্যাসেঞ্জার(?:ে| এ)?) (.{1,80}?)(?:কে| এর কাছে| কে) (?:মেসেজ|ম্যাসেজ|message) (?:পাঠাও|পাঠিয়ে দাও|পাঠিয়ে দাও|সেন্ড করো|send)(?:\\s*[:：,]\\s*| লিখে | যে | )(.{1,500})$",Pattern.DOTALL).matcher(s);
        if(m.matches())return m.group(2).matches("(?i)না|না .*|not|do not.*")?new DirectCommand("unsupported_explicit",""):new DirectCommand("messenger_send",m.group(1).trim(),m.group(2));
        m=Pattern.compile("(?i)^(?:telegram(?: এ|তে| এর)?|টেলিগ্রাম(?:ে| এর|ের)?) (.{1,100}?) (?:চ্যানেলে|চ্যানেল এ|channel(?: এ)?) (?:পোস্ট করো|পোস্ট করে দাও|publish|post)(?:\\s*[:：,]\\s*| লিখে | যে | )(.{1,500})$",Pattern.DOTALL).matcher(s);
        if(m.matches())return m.group(2).matches("(?i)না|না .*|not|do not.*")?new DirectCommand("unsupported_explicit",""):new DirectCommand("telegram_post",m.group(1).trim(),m.group(2));
        m=Pattern.compile("(?i)^(?:এই চ্যানেলে|বর্তমান চ্যানেলে|current channel) (?:পোস্ট করো|পোস্ট করে দাও|publish|post)(?:\\s*[:：,]\\s*| লিখে | )(.{1,500})$",Pattern.DOTALL).matcher(s);
        if(m.matches())return new DirectCommand("current_channel_post","",m.group(1));
        // Explicit app and consecutive named actions. No sends, calls, settings, payments or inferred steps.
        m=Pattern.compile("(?i)^(?:ব্যাকগ্রাউন্ডে )?(.{1,80}?)(?: অ্যাপ(?:টা|টি)?)? (?:খুলে|ওপেন করে|চালু করে|এ গিয়ে|এ গিয়ে) (.{3,1000})$").matcher(s);
        if(m.matches()&&m.group(2).matches("(?is).*(?: তারপর | এরপর | then |;).*")){
            String[] parts=parts(m.group(2));if(parts.length<2||parts.length>6)return new DirectCommand("unsupported_explicit","");
            for(String part:parts){DirectCommand c=DirectCommand.parse(part);if(c==null||!Arrays.asList("tap","type","up","down").contains(c.action))return new DirectCommand("unsupported_explicit","");}
            return new DirectCommand("app_flow",m.group(1).trim(),m.group(2));
        }
        if(s.matches("(?is)^(?:messenger|মেসেঞ্জার|ম্যাসেঞ্জার).*?(?:মেসেজ|message).*?(?:পাঠাও|পাঠিয়ে|পাঠিয়ে|সেন্ড|send).*"))return new DirectCommand("unsupported_explicit","");
        return null;
    }
    static String[] parts(String s){return s.split("(?i)\\s*[,।;]?\\s+(?:তারপর|এরপর|then)\\s+|\\s*;\\s*");}
}
