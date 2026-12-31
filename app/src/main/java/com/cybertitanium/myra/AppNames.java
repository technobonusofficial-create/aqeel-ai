package com.cybertitanium.myra;
import java.util.*;

/** Local installed-app labels + conservative, curated speech aliases. */
final class AppNames {
    static String rawKey(String s){return java.text.Normalizer.normalize(s==null?"":s,java.text.Normalizer.Form.NFC).toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{M}\\p{N}]","");}
    private static final Map<String,String> ALIASES=buildAliases();
    private static Map<String,String> buildAliases(){
        String[][] aliases={
            {"youtube","ইউটিউব","ইউটিউবে","ইউটুব","ইউটুবএ","you tube"},
            {"facebook","ফেসবুক","ফেসবুকে","ফেস বুক","facebookএ"},
            {"whatsapp","হোয়াটসঅ্যাপ","হোয়াটসঅ্যাপ","হাটসঅ্যাপ","হোয়াটসআপ","হোয়াটসঅ্যাপে","হোয়াটসঅ্যাপে","হোয়াটসআপে","whatsappএ"},
            {"instagram","ইনস্টাগ্রাম","ইনস্টাগ্রামে","ইন্সটাগ্রাম","instagramএ"},
            {"telegram","টেলিগ্রাম","টেলিগ্রামে","টেলি গ্রাম","telegramএ"},
            {"chrome","ক্রোম","ক্রোমে","গুগল ক্রোম","chromeএ"},
            {"camera","ক্যামেরা"}, {"capcut","ক্যাপকাট","ক্যাপ কাট","ক্যাপ কাটে","ক্যাপকাটে","ক্যাপকার্ট","cap cut"},
            {"chatgpt","চ্যাটজিপিটি","চ্যাট জিপিটি","চ্যাট জি পি টি","চ্যাটজিপিটিতে","চ্যাট জি পি টি তে","chat gpt"},
            {"gemini","জেমিনি","জিমিনি","জেমিনিতে","জিমিনিতে","জেমিনাই","জেমিনাইতে"},
            {"tiktok","টিকটক","টিক টক","টিকটকে"},
            {"spotify","স্পটিফাই","স্পটিফাইতে"},
            {"messenger","মেসেঞ্জার","ম্যাসেঞ্জার"},
            {"gmail","জিমেইল","জি মেইল"}, {"googlemaps","ম্যাপস","গুগল ম্যাপস","maps"},
            {"playstore","প্লে স্টোর","গুগল প্লে স্টোর","google play store"},
            {"settings","সেটিংস","সেটিং","ফোন সেটিংস"}, {"calculator","ক্যালকুলেটর"},
            {"clock","ঘড়ি","ঘড়ি"}, {"contacts","কন্টাক্টস","কন্টাক্ট"}, {"phone","ফোন","ডায়ালার","ডায়ালার"},
            {"messages","মেসেজেস","এসএমএস"}, {"gallery","গ্যালারি"}, {"files","ফাইলস","ফাইল ম্যানেজার"},
            {"drive","গুগল ড্রাইভ","ড্রাইভ"}, {"photos","গুগল ফটোস","ফটোস"},
            {"vn","ভিএন","ভি এন"}, {"inshot","ইনশট"}, {"canva","ক্যানভা"},
            {"snapchat","স্ন্যাপচ্যাট"}, {"netflix","নেটফ্লিক্স"}, {"discord","ডিসকর্ড"},
            {"bongoratv","বঙ্গোরা টিভি","বঙ্গরা টিভি","বঙ্গোরা","বংগোরা টিভি","বংগরা টিভি","বনগোরা টিভি","বংগোরা"},
            {"bongoratvadmin","বঙ্গোরা টিভি অ্যাডমিন","বংগোরা টিভি এডমিন","বঙ্গরা টিভি অ্যাডমিন"},
            {"ziptoapkbuild","জিপ টু এপিকে বিল্ড","জিপ টু এপিকে","জিপ টু এপিকে বিল্ডার","ZIP TO APK BUILD","জিপ টু এ পি কে বিল্ড"},
            {"telebotcreator","টেলিবট ক্রিয়েটর","টেলিবট ক্রিয়েটর","টেলি বট ক্রিয়েটর","টেলিবট"},
            {"muse","মিউজ","মিউস","মুজ"},{"mtmanager","এমটি ম্যানেজার","এম টি ম্যানেজার"},
            {"nordvpn","নর্ড ভিপিএন","নরড ভিপিএন","নর্ড ভি পি এন"},{"shareapps","শেয়ার অ্যাপস","শেয়ার অ্যাপস"},
            {"bot hosting","বট হোস্টিং","জিএসএম বট হোস্টিং"},{"instagramlite","ইনস্টাগ্রাম লাইট","ইন্সটাগ্রাম লাইট"},
            {"lite","ফেসবুক লাইট","ফেস বুক লাইট","লাইট","facebook lite"},{"flow","ফ্লো","ফ্লৌ"},
            {"aqeel","আকিল","আকীল","akil","myra","মাইরা","মায়রা","মায়রা","মিরা"}
        };
        Map<String,String> result=new HashMap<>();
        for(String[] row:aliases){String canonical=rawKey(row[0]);for(String x:row)result.put(rawKey(x),canonical);}
        return Collections.unmodifiableMap(result);
    }
    static String key(String text){
        String n=rawKey(text==null?"":text.replaceFirst("(?i) (?:অ্যাপ(?:স|টা|টি|সটা)?|app)$","").trim());
        String alias=ALIASES.get(n);return alias==null?n:alias;
    }
    static String phonetic(String text){
        String n=java.text.Normalizer.normalize(text==null?"":text,java.text.Normalizer.Form.NFC).toLowerCase(Locale.ROOT);
        StringBuilder b=new StringBuilder();
        String[] bn={"কখ","গঘ","ঙ","চছ","জঝযয়","টঠতথৎ","ডঢদধ","ণন","পফ","বভ","ম","রড়ঢ়","ল","শষস","হ"};
        String[] latin={"k","g","n","ch","j","t","d","n","p","b","m","r","l","s","h"};
        for(int i=0;i<n.length();i++){
            char ch=n.charAt(i);boolean matched=false;
            for(int k=0;k<bn.length;k++)if(bn[k].indexOf(ch)>=0){b.append(latin[k]);matched=true;break;}
            if(!matched&&ch>='a'&&ch<='z'&&"aeiouy".indexOf(ch)<0)b.append(ch=='c'?'k':ch=='f'?'p':ch=='v'?'b':ch=='z'?'j':ch);
            else if(Character.isDigit(ch))b.append(Character.digit(ch,10));
        }
        return b.toString().replaceAll("(.)\\1+","$1");
    }
    static int distance(String a,String b){
        int[] prev=new int[b.length()+1];for(int j=0;j<=b.length();j++)prev[j]=j;
        for(int i=1;i<=a.length();i++){int[] cur=new int[b.length()+1];cur[0]=i;for(int j=1;j<=b.length();j++)cur[j]=Math.min(Math.min(prev[j]+1,cur[j-1]+1),prev[j-1]+(a.charAt(i-1)==b.charAt(j-1)?0:1));prev=cur;}return prev[b.length()];
    }
    static int score(String wanted,String label,boolean fuzzy){
        String a=key(wanted),b=key(label);
        if(a.isEmpty()||b.isEmpty())return 0;
        if(a.equals(b))return 100;
        if(fuzzy&&wanted!=null&&label!=null&&wanted.matches(".*[\\p{IsBengali}].*")!=label.matches(".*[\\p{IsBengali}].*")){
            String x=phonetic(wanted),y=phonetic(label);
            if(x.length()>=3&&x.equals(y))return 83;
            if(x.length()>=4&&y.length()>=4&&x.charAt(0)==y.charAt(0)&&distance(x,y)==1)return 69;
        }
        if(!fuzzy||a.length()<5||b.length()<5||a.charAt(0)!=b.charAt(0))return 0;
        if(b.startsWith(a)&&label!=null&&label.contains(" ")&&b.length()>a.length()+2)return 75;
        int d=distance(a,b);
        return d==1?80:d==2&&Math.min(a.length(),b.length())>=9?70:0;
    }
    static boolean bareCandidate(String raw){
        if(raw==null||raw.contains("?"))return false;String s=QueryText.commandPrefix(raw.replaceAll("[।.!?]+$",""));
        return s.length()>0&&s.length()<=60&&s.split("\\s+").length<=5&&!s.matches("(?i).*[?।!,:;].*")&&!s.matches("(?i)(?:aqeel|akil|আকিল|আকীল|myra|মাইরা|মায়রা|মায়রা|মিরা|hello|hi|হ্যালো|সালাম|okay|ok|ঠিক আছে|হুম|হ্যাঁ|না|yes|no)");
    }
}
