package com.aqeel.ai;

import android.accessibilityservice.AccessibilityServiceInfo;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.provider.Settings;
import android.view.accessibility.AccessibilityManager;
import android.view.inputmethod.InputMethodManager;
import android.view.inputmethod.InputMethodInfo;

/** Distinguishes the user's preference, Android's grant, and the bound service. */
public final class AutomationState {
    public static void initialize(Context c){
        Prefs p=new Prefs(c);
        for(String k:new String[]{"phone_actions","direct_touch"})if(!p.p.contains(k))p.set(k,true);
    }
    public static boolean granted(Context c){
        try{
            AccessibilityManager m=c.getSystemService(AccessibilityManager.class);
            ComponentName target=new ComponentName(c, com.aqeel.ai.service.AqeelAccessibilityService.class);
            if(m!=null)for(AccessibilityServiceInfo info:m.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)){
                if(info.getResolveInfo()!=null&&info.getResolveInfo().serviceInfo!=null){
                    android.content.pm.ServiceInfo s=info.getResolveInfo().serviceInfo;
                    if(target.equals(new ComponentName(s.packageName,s.name)))return true;
                }
            }
            String list=Settings.Secure.getString(c.getContentResolver(),Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
            if(list!=null)for(String item:list.split(":"))if(target.equals(ComponentName.unflattenFromString(item)))return true;
        }catch(Exception ignored){}
        return false;
    }
    public static boolean connected(){
        com.aqeel.ai.service.AqeelAccessibilityService t=com.aqeel.ai.service.AqeelAccessibilityService.instance;
        return t!=null&&t.supportsTouch();
    }
    public static boolean ready(Context c){Prefs p=new Prefs(c);return p.flag("phone_actions")&&p.flag("direct_touch")&&connected();}
    public static String status(Context c){
        Prefs p=new Prefs(c);
        if(!p.flag("phone_actions")||!p.flag("direct_touch"))return "Phone control paused · tap to enable";
        if(connected())return "● Phone control connected";
        return granted(c)?"○ Android granted · waiting for service":"○ Android Accessibility not enabled";
    }
    public static String problem(Context c){
        if(!new Prefs(c).flag("phone_actions")||!new Prefs(c).flag("direct_touch"))return "বস, AQEEL-এর Phone control বন্ধ আছে। হোমের status ট্যাপ করে চালু করুন।";
        if(granted(c))return "বস, Android অনুমতি আছে, কিন্তু AQEEL service সংযুক্ত নয়। Accessibility-তে AQEEL AI Phone Control বন্ধ করে আবার চালু করুন।";
        return "বস, Android Settings → Accessibility → AQEEL AI Phone Control একবার চালু করুন। তারপর হোমে সবুজ Connected দেখাবে।";
    }
    public static void open(Context c){
        Intent i=new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS);
        if(!(c instanceof android.app.Activity))i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        c.startActivity(i);
    }
}
