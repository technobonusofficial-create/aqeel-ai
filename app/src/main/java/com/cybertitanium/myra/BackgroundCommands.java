package com.cybertitanium.myra;
import java.util.regex.*;
/** Explicit local routes; private notification text never becomes a model tool output. */
final class BackgroundCommands {
    static DirectCommand parse(String s){
        if(s==null)return null;
        if(s.matches("(?i)(?:সব|সকল) অ্যাপ(?:স|সের|ের)? (?:আপডেট|নোটিফিকেশন|স্ট্যাটাস) (?:বলো|বল|দেখাও|শোনাও|দাও)|(?:all app updates|all app notifications)"))return new DirectCommand("all_updates","");
        if(s.matches("(?i)(?:আমার )?(?:(?:জিমেইল|ইমেইল|gmail)(?:ের| এর) )?(?:গুরুত্বপূর্ণ |নতুন |ইম্পর্ট্যান্ট )?(?:জিমেইল|জি মেইল|gmail|ইমেইল|মেইল)(?:গুলো|গুলি| গুলো)? (?:পড়ো|পড়ো|পড়ে শোনাও|পড়ে শোনাও|শোনাও|দেখাও|কি আছে|কী আছে|চেক করো|বল|বলো)|(?:read|check) (?:my )?(?:important |new )?(?:gmail|emails?)(?: notifications)?"))return new DirectCommand("mail_summary","");
        Matcher m=Pattern.compile("(?i)^(.{1,80}?)(?: অ্যাপে| অ্যাপের মধ্যে| অ্যাপটিতে| এর মধ্যে| এ| তে|তে|এ) (?:এখন |বর্তমানে )?(?:কি|কী) (?:চলছে|হচ্ছে|আছে)(?: বলো| বল| জানাও)?$").matcher(s);
        if(m.matches())return new DirectCommand("app_status",m.group(1).trim());
        m=Pattern.compile("(?i)^(?:status of|what is happening in) (.{1,80})$").matcher(s);
        if(m.matches())return new DirectCommand("app_status",m.group(1).trim());
        m=Pattern.compile("(?i)^(?:ব্যাকগ্রাউন্ডে )?(?:chatgpt|চ্যাটজিপিটি|চ্যাট জিপিটি|চ্যাটজিপিটিতে)(?:র মধ্যে| এর মধ্যে| দিয়ে| দিয়ে|তে| এ| খুলে|র মধ্যে গিয়ে|র মধ্যে গিয়ে)? (?:গিয়ে |গিয়ে |তুমি |একটা |একটি )*(.{3,380}?) (?:তৈরি করো|তৈরি করে দাও|বানাও|বানিয়ে দাও|বানিয়ে দাও|তৈরি করে দিবা|তৈরি করে দিবে|জেনারেট করো)$").matcher(s);
        if(m.matches())return new DirectCommand("chatgpt_job",m.group(1).trim());
        m=Pattern.compile("(?i)^(?:ব্যাকগ্রাউন্ডে )?(?:gemini|জেমিনি|জিমিনি)(?: অ্যাপ দিয়ে| অ্যাপ দিয়ে| দিয়ে| দিয়ে|তে| এ| খুলে) (?:গিয়ে |গিয়ে |একটা |একটি )*(.{3,380}?) (?:তৈরি করো|তৈরি করে দাও|বানাও|জেনারেট করো)$").matcher(s);
        if(m.matches()&&!m.group(1).toLowerCase(java.util.Locale.ROOT).startsWith("api "))return new DirectCommand("gemini_job",m.group(1).trim());
        m=Pattern.compile("(?i)^(?:gemini api|জেমিনি এপিআই|জিমিনি এপিআই)(?: দিয়ে| দিয়ে)? (?:ব্যাকগ্রাউন্ডে |background )?(?:একটা |একটি )?(.{3,380}?) (?:তৈরি করো|তৈরি করে দাও|বানাও|জেনারেট করো)$").matcher(s);
        if(m.matches())return new DirectCommand("api_job",m.group(1).trim());
        if(s.matches("(?i)(?:ব্যাকগ্রাউন্ড |প্রজেক্ট |project )?(?:জব|কাজ|টাস্ক)(?:গুলো| গুলো|ের)? (?:স্ট্যাটাস বলো|স্ট্যাটাস|অবস্থা বলো|দেখাও)|(?:project|background) (?:jobs|status)"))return new DirectCommand("job_status","");
        return null;
    }
    static boolean privateAction(DirectCommand c){return c!=null&&(c.action.equals("all_updates")||c.action.equals("mail_summary")||c.action.equals("app_status")||c.action.equals("job_status"));}
}
