package com.cybertitanium.myra;
import android.app.NotificationManager;
import android.app.role.RoleManager;
import android.content.Context;
import android.os.Build;
import java.util.Locale;

final class BusyMode {
    static final String DEFAULT_REPLY="আসসালামু আলাইকুম। বস এখন কাজে ব্যস্ত আছেন। ফ্রি হলে আপনাকে ফোন করবেন। — MYRA, তাঁর AI assistant";
    static boolean role(Context c){if(Build.VERSION.SDK_INT<29)return false;RoleManager r=c.getSystemService(RoleManager.class);return r!=null&&r.isRoleAvailable(RoleManager.ROLE_CALL_SCREENING)&&r.isRoleHeld(RoleManager.ROLE_CALL_SCREENING);}
    static boolean notifications(Context c){NotificationManager n=c.getSystemService(NotificationManager.class);return n!=null&&n.areNotificationsEnabled();}
    static long remaining(Context c){return Math.max(0,new Prefs(c).p.getLong("busy_until",0)-System.currentTimeMillis());}
    static String enable(Context c,int minutes){
        if(!role(c))return "বস, Settings থেকে Call Assistant role আগে অনুমোদন দিন।";
        if(!notifications(c))return "বস, notification permission আগে দিন।";
        minutes=Math.max(5,Math.min(120,minutes));new Prefs(c).p.edit().putLong("busy_until",System.currentTimeMillis()+minutes*60_000L).apply();
        return "বস, "+minutes+" মিনিটের জন্য কল Busy Mode চালু। কল সাইলেন্ট হবে; পরে কল বা SMS draft থেকে যোগাযোগ করতে পারবেন।";
    }
    static String disable(Context c){new Prefs(c).p.edit().remove("busy_until").apply();return "বস, কল Busy Mode বন্ধ।";}
    static String summary(Context c){if(!role(c))return "Call Assistant role not selected";long m=(remaining(c)+59999)/60000;return m>0?("Busy Mode · "+m+" min remaining"):"Busy Mode off";}
    static String normalized(String raw){return PhoneActions.asciiDigits(raw==null?"":raw).replaceAll("[^+0-9]","");}
    static boolean allowed(String raw,String exceptions){
        String n=normalized(raw);
        if(!n.matches("\\+?[0-9]{7,15}"))return true;
        for(String a:exceptions.split("[,;\\n]")){if(!normalized(a).isEmpty()&&n.equals(normalized(a)))return true;}
        return false;
    }
}
