package com.cybertitanium.myra;
import android.content.Context;
import java.util.Locale;
final class AppAccessPolicy {
    static boolean eligible(String pkg,String own){
        if(pkg==null||pkg.isEmpty())return false;
        String p=pkg.toLowerCase(Locale.ROOT);
        return !p.equals(own)&&!p.equals("android")&&!p.startsWith("com.android.settings")&&!p.startsWith("com.android.systemui")&&!p.contains("permissioncontroller")&&!p.contains("packageinstaller")&&!p.matches(".*(?:bank|wallet|payment|authenticator|password|security|bkash|nagad|rocket|upay|paypal|crypto|binance).*");
    }
    static boolean control(Context c,String pkg){return eligible(pkg,c.getPackageName())&&new Prefs(c).p.getBoolean("control_app:"+pkg,true);}
    static boolean notice(Context c,String pkg){return eligible(pkg,c.getPackageName())&&new Prefs(c).flag("notice:"+pkg);}
}
