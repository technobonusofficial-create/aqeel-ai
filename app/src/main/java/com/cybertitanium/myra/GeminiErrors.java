package com.cybertitanium.myra;
import java.util.Locale;
final class GeminiErrors {
    static String safe(String reason,String key){
        String s=reason==null?"":reason;
        if(key!=null&&!key.isEmpty())s=s.replace(key,"[redacted]");
        s=s.replaceAll("(?i)AIza[A-Za-z0-9_-]{20,}","[redacted]").replaceAll("(?i)(?:key|token)=([^&\\s]+)","credential=[redacted]").replaceAll("[\\p{Cntrl}]"," ").trim();
        return s.substring(0,Math.min(260,s.length()));
    }
    static boolean terminal(int code,String reason){
        String r=reason.toLowerCase(Locale.ROOT);
        return code==401||code==403||code==429||r.matches(".*(?:quota|resource.exhausted|rate.limit|billing|api.key.not.valid|invalid.api.key|permission.denied|unauthenticated|not authorized|location is not supported).*");
    }
    static String explain(int code,String reason,String key){
        String r=safe(reason,key);String lower=r.toLowerCase(Locale.ROOT);
        String hint=code==401||code==403||lower.contains("api key")?"API key, project permission বা region পরীক্ষা করুন।":code==429||lower.contains("quota")||lower.contains("resource_exhausted")?"Gemini quota শেষ বা rate limit; AI Studio usage পরীক্ষা করুন।":code==404||lower.contains("model")?"এই API key-এর জন্য Live model উপলব্ধ কি না পরীক্ষা করুন।":code==1008?"Gemini Live setup প্রত্যাখ্যান করেছে। Model/voice access পরীক্ষা করুন।":"Internet, model এবং API access পরীক্ষা করুন।";
        return "Gemini Live"+(code>0?" ("+code+")":"")+": "+hint+(r.isEmpty()?"":" — "+r);
    }
}
