package com.cybertitanium.myra;
import java.text.Normalizer;
import java.util.*;
/** Speech labels and Android names, normalized locally; no external screen upload. */
final class TargetNames {
    static String norm(String raw){return java.text.Normalizer.normalize(raw==null?"":raw,java.text.Normalizer.Form.NFC).toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{M}\\p{N}]+"," ").trim();}
    private static final String[][] GROUPS={
        {"search","সার্চ","সাচ","ষাট","অনুসন্ধান","খুঁজুন","খোঁজ","সার্চে","search box","search bar"},
        {"settings","setting","সেটিং","সেটিংস","সেটিংসে","সেটিং এ","সেটিংস এ","সেটিংসের"},
        {"messenger","মেসেঞ্জার","ম্যাসেঞ্জার","মেসেঞ্জারে"},{"messages","message","মেসেজ","ম্যাসেজ","বার্তা","মেসেজে"},
        {"chats","chat","চ্যাট","চ্যাটস","চ্যাটে","চ্যাটস এ"},{"calls","call","কল","কলস","কলে"},
        {"contacts","contact","কন্টাক্ট","কন্টাক্টস","পরিচিতি"},{"people","পিপল","পিপলস","মানুষ"},
        {"profile","প্রোফাইল","প্রোফাইলে"},{"menu","মেনু","মেনুতে"},{"more","আরও","আরো","মোর","more options","থ্রি ডট","তিন ডট"},
        {"home","হোম","হোমে"},{"videos","ভিডিও","ভিডিওস"},{"shorts","শর্টস","শটস","শর্টসে"},{"reels","রিলস","রিলস এ","রিলসে"},
        {"play","প্লে","চালাও"},{"pause","পজ","থামাও"},{"next","নেক্সট","পরের"},{"previous","আগের"},
        {"new project","নিউ প্রজেক্ট","নিউ প্রজেক্টে","নতুন প্রজেক্ট","নতুন প্রজেক্টে","নতুন প্রকল্প"},
        {"new chat","নিউ চ্যাট","নতুন চ্যাট","নতুন চ্যাটে","compose chat"},
        {"new post","create post","নতুন পোস্ট","পোস্ট তৈরি","ক্রিয়েট পোস্ট","ক্রিয়েট পোস্ট"},
        {"edit","এডিট","সম্পাদনা"},{"import","ইমপোর্ট"},{"add","অ্যাড","যোগ"},{"text","টেক্সট"},{"audio","অডিও"},
        {"effects","ইফেক্টস"},{"export","এক্সপোর্ট"},{"templates","টেমপ্লেট"},{"generate","জেনারেট"},
        {"create","ক্রিয়েট","ক্রিয়েট","তৈরি"},{"save","সেভ"},{"notifications","নোটিফিকেশন","নোটিফিকেশনস"},
        {"inbox","ইনবক্স"},{"channel","চ্যানেল","চ্যানেলে"},{"groups","গ্রুপ","গ্রুপস"},{"back","ব্যাক","navigate up"},
        {"close","বন্ধ","ক্লোজ"},{"open","ওপেন","খুলুন"},{"explore","এক্সপ্লোর"},{"library","লাইব্রেরি"},
        {"downloads","ডাউনলোড","ডাউনলোডস"},{"gallery","গ্যালারি"},{"camera","ক্যামেরা"},{"photos","ফটো","ছবি"},
        {"telegram","টেলিগ্রাম","টেলিগ্রামে"},{"chatgpt","চ্যাটজিপিটি","চ্যাট জিপিটি"},{"gemini","জেমিনি","জিমিনি"}
    };
    static String label(String raw){
        String s=norm(raw);
        for(int i=0;i<3;i++)s=s.replaceFirst("^(?:এই |ওই |ঐ |এখানে |ওখানে |the |on |উপরের |নিচের )","")
            .replaceFirst(" (?:বাটনে|বাটনটা|বাটনটি|বাটন|বাটনের উপর|বাটনের মধ্যে|অপশনে|অপশনটা|অপশনটি|অপশন|আইকনে|আইকনটা|আইকনটি|আইকন|এর উপর|এর উপরে|এর মধ্যে|নামের|নামক|ট্যাবে|ট্যাব|লেখায়|লেখায়|লেখাতে|icon|button|option|tab|এ|তে)$","").trim();
        for(String[] group:GROUPS)for(String v:group)if(norm(v).equals(s))return group[0];
        return s;
    }
    static String resource(String id){
        String s=id==null?"":id.replaceFirst("^.*[:/]","").replaceAll("([a-z0-9])([A-Z])","$1 $2");
        s=norm(s).replaceFirst("^(?:btn|action|menu|nav|tab|toolbar|bottom nav|item|icon|button) ","").replaceFirst(" (?:btn|button|icon|tab|item|label|text|view|container)$","");
        return label(s);
    }
    static int score(String wanted,String actual,String id,String desc,String hint,boolean video){
        String w=label(wanted),t=label(actual),d=label(desc),h=label(hint),r=resource(id);
        if(w.isEmpty())return 0;
        if(w.equals(t)||w.equals(d))return 120;
        if(w.equals(h))return 112;
        if(w.equals(r))return 104;
        if(w.length()<3)return 0;
        // Accessibility descriptions commonly contain counts, selected state, role and accessibility hints.
        for(String raw:new String[]{actual,desc,hint}){
            String n=norm(raw);
            if(n.matches(java.util.regex.Pattern.quote(w)+"(?: [0-9০-৯]+)? (?:tab|button|icon|selected|unselected|unread(?: messages?)?|notifications?|new messages?|menu|option|বাটন|আইকন|অপশন)(?: [0-9০-৯]+(?: of [0-9০-৯]+)?)?"))return 100;
            if(n.startsWith(w+" ")||n.endsWith(" "+w)||n.contains(" "+w+" ")){
                if(video||w.indexOf(' ')>=0||n.length()<=w.length()+28)return 84;
            }
        }
        // ID tokens may be expanded (e.g. bottom_navigation_reels_tab).
        if(r.startsWith(w+" ")||r.endsWith(" "+w)||r.contains(" "+w+" "))return 80;
        return 0;
    }
    static boolean navigationException(String s){return label(s).equals("new post")||norm(s).matches("(?:posts|post tab|পোস্টস|পোস্ট ট্যাব|drafts|saved posts|post history)");}
}
