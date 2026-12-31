package com.cybertitanium.myra;
import android.app.*;
import android.content.*;
import android.os.Bundle;
import android.service.notification.StatusBarNotification;
import java.util.*;
/** Opt-in active notifications, bounded and RAM-only. No access to another app's files/inbox. */
final class NoticeHub {
    static final String GMAIL="com.google.android.gm", CHATGPT="com.openai.chatgpt";
    static volatile boolean connected;
    static final Map<String,Item> items=new LinkedHashMap<>();
    static final class Item {String pkg,title,text;long at;boolean important;Item(String p,String t,String x,long a,boolean i){pkg=p;title=t;text=x;at=a;important=i;}}
    static boolean sensitive(String s){return s!=null&&s.toLowerCase(Locale.ROOT).matches("(?s).*(?:\\botp\\b|one.time|verification code|security code|passcode|password|login code|sign.in code|authentication code|cvv|ওটিপি|পাসওয়ার্ড|পাসওয়ার্ড|ভেরিফিকেশন|যাচাইকরণ কোড|[0-9০-৯]{4,8}).*");}
    static boolean allowed(Context c,String pkg){return AppAccessPolicy.notice(c,pkg);}
    static synchronized void put(Context c,StatusBarNotification s){
        if(s==null)return;String pkg=s.getPackageName();items.remove(s.getKey());
        if(!allowed(c,pkg))return;
        Notification n=s.getNotification();if(n==null||(n.flags&Notification.FLAG_GROUP_SUMMARY)!=0)return;
        Bundle x=n.extras;if(x==null)return;
        String title=read(x,Notification.EXTRA_TITLE),body=read(x,Notification.EXTRA_BIG_TEXT);if(body.isEmpty())body=read(x,Notification.EXTRA_TEXT);
        if(sensitive(title+" "+body)){title="সংবেদনশীল নোটিফিকেশন";body="নিরাপত্তার জন্য বিষয়বস্তু বাদ দেওয়া হয়েছে।";}
        boolean important=n.priority>=Notification.PRIORITY_HIGH||(title+" "+body).toLowerCase(Locale.ROOT).matches("(?s).*(?:urgent|important|deadline|invoice|meeting|জরুরি|গুরুত্বপূর্ণ|মিটিং).*");
        // Email previews only for Gmail. Other apps provide notification category/title only.
        items.put(s.getKey(),new Item(pkg,limit(title,140),pkg.equals(GMAIL)?limit(body,240):"",s.getPostTime(),important));
        while(items.size()>100)items.remove(items.keySet().iterator().next());
    }
    static String read(Bundle b,String k){CharSequence s=b.getCharSequence(k);return s==null?"":s.toString();}
    static String limit(String s,int n){return s.substring(0,Math.min(n,s.length()));}
    static synchronized void remove(String k){items.remove(k);}
    static synchronized void clear(){items.clear();}
    static synchronized void purge(String pkg){items.values().removeIf(i->i.pkg.equals(pkg));}
    static synchronized String allSummary(Context c){
        if(!MediaAccess.granted(c)||!connected)return "Notification access সংযুক্ত নয়।";
        LinkedHashMap<String,Integer> counts=new LinkedHashMap<>();for(Item i:items.values())if(allowed(c,i.pkg))counts.put(i.pkg,counts.getOrDefault(i.pkg,0)+1);
        if(counts.isEmpty())return "অনুমোদিত অ্যাপগুলিতে কোনো বর্তমান নোটিফিকেশন পাওয়া যায়নি।";
        StringBuilder b=new StringBuilder("সক্রিয় নোটিফিকেশন: ");int n=0;
        for(Map.Entry<String,Integer> e:counts.entrySet()){if(n++>=12)break;String name=e.getKey();try{name=c.getPackageManager().getApplicationLabel(c.getPackageManager().getApplicationInfo(name,0)).toString();}catch(Exception ignored){}b.append(name).append(" ").append(e.getValue()).append("টি। ");}return b.toString();
    }
    static synchronized String summary(Context c,String pkg,boolean email){
        if(!allowed(c,pkg))return "বস, Settings → Background access-এ এই অ্যাপের নোটিফিকেশন অনুমতি নির্বাচন করুন।";
        if(!MediaAccess.granted(c)||!connected)return "বস, Android Notification access সংযুক্ত নয়।";
        ArrayList<Item> list=new ArrayList<>();for(Item i:items.values())if(i.pkg.equals(pkg))list.add(i);
        list.sort((a,b)->a.important==b.important?Long.compare(b.at,a.at):Boolean.compare(b.important,a.important));
        if(list.isEmpty())return "বস, এখন এই অ্যাপের কোনো সক্রিয় নোটিফিকেশন পাওয়া যায়নি। এর অর্থ পুরো ইনবক্স বা অ্যাপ খালি নয়।";
        StringBuilder b=new StringBuilder(email?"বস, Gmail-এর সক্রিয় নোটিফিকেশন থেকে: ":"বস, অ্যাপের সর্বশেষ সক্রিয় নোটিফিকেশন: ");
        for(int j=0;j<Math.min(3,list.size());j++){Item i=list.get(j);b.append(j+1).append(". ").append(i.title);if(email&&!i.text.isEmpty())b.append("। ").append(i.text);b.append("। ");}
        return b.toString();
    }
}
