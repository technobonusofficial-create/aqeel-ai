package com.cybertitanium.myra;

import java.util.regex.*;

/** Only remove command wrappers at the boundaries, never rewrite quoted query content. */
final class QueryText {
    static String clean(String value){
        if(value==null)return "";
        String s=value.trim();
        Matcher quote=Pattern.compile("^[\"“‘](.+?)[\"”’](?:[ ,।.!?]*(?:তো|প্লিজ|please|ঠিক আছে))?$",Pattern.CASE_INSENSITIVE).matcher(s);
        if(quote.matches())return quote.group(1).trim();
        // Delete known conversational scaffolding, not arbitrary words within the query.
        String lead="(?i)^(?:(?:আচ্ছা|আকিল|আকীল|মাইরা|মায়রা|তুমি|এখন|এবার|একটু|দয়া করে|দয়া করে|প্লিজ|please|ঠিক আছে|আমার জন্য|আমি চাই তুমি|আমি চাই|আমি বলছি|শোনো|শুনো|দেখো|এখানে|ওখানে|এই অ্যাপে|এই অ্যাপের মধ্যে|সার্চ বারে|সার্চ বক্সে|সার্চ অপশনে|সার্চ আইকনে|সার্চ বাটনে|ক্লিক করে|ট্যাপ করে|গিয়ে|গিয়ে|ঢুকে|ওপেন করে|খুলে|সার্চ করো|সার্চ দাও|লিখো|search for|search)[, :।]+)+";
        String trail="(?i)(?:[, ।]+(?:ঠিক আছে|তো|প্লিজ|please|একটু|লিখে|লিখে দাও|টাইপ করে|সার্চ করে দাও|সার্চ করো|সার্চ দাও|করে দাও|করে দেও|দয়া করে|দয়া করে))+$";
        s=s.replaceFirst(lead,"").replaceFirst(trail,"").trim();
        if(s.length()>400||s.isEmpty()||s.matches("(?i)(?:করো|কর|করে দাও|দাও|দেও|এটা|ওটা|এইটা|ওইটা|কিছু|something|now|search|সার্চ)"))return "";
        // A clause separator followed by a new task is not part of the query. Ask for the query again.
        if(s.matches("(?is).*(?:[।;]|, তারপর|, এরপরে| তারপর তুমি | এরপরে তুমি ).*(?:করো|দাও|ক্লিক|ওপেন|search|open|click).*"))return "";
        return s;
    }
    static boolean containsWakePrefix(String raw){
        return raw!=null&&raw.trim().matches("(?is)^(?:(?:hello|hey|হ্যালো|হেলো)\\s+)?(?:aqeel|akil|আকিল|আকীল|myra|mira|mayra|মাইরা|মায়রা|মায়রা|মায়েরা|মায়েরা|মিরা)(?:[, :।].*|$)");
    }
    static String commandPrefix(String raw){
        return raw.trim().replaceFirst("(?i)^(?:(?:আচ্ছা|এখন|এবার|এইবার|তুমি|একটু|আকিল|আকীল|হ্যালো আকিল|মাইরা|মায়রা|মায়রা|মায়েরা|মায়েরা|মাইয়া|হ্যালো মাইরা|হেলো মাইরা|hey aqeel|hello aqeel|aqeel|akil|hey myra|hello myra|hello mira|myra|mira|মিরা|প্লিজ|please|ঠিক আছে|আমি চাই তুমি|আমার জন্য|শোনো|শুনো|দেখো|দয়া করে|দয়া করে)[, :।]+)+","")
            .replaceFirst("(?i)(?:[, ।]+(?:ঠিক আছে|তো|প্লিজ|please|একটু))+$","").trim();
    }
}
