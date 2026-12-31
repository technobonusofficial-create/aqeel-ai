package com.cybertitanium.myra;
import android.content.Context;
import org.json.*;
final class Tasks {
    static JSONArray load(Context c){try{return new JSONArray(new Prefs(c).get("tasks","[]"));}catch(Exception e){return new JSONArray();}}
    static void save(Context c,JSONArray a){new Prefs(c).set("tasks",a.toString());}
    static String add(Context c,String value){JSONArray a=load(c);if(a.length()>=40)return "বস, ৪০টি কাজের সীমা পূর্ণ।";a.put(value);save(c,a);return "কাজটি মনে রেখেছি: "+value;}
    static String list(Context c){JSONArray a=load(c);if(a.length()==0)return "বস, কোনও বাকি কাজ লেখা নেই।";StringBuilder b=new StringBuilder();for(int n=0;n<a.length();n++)b.append(n+1).append(". ").append(a.optString(n)).append("\n");return b.toString();}
    static String done(Context c,String value){JSONArray a=load(c);for(int n=0;n<a.length();n++)if(PhoneActions.canonical(a.optString(n)).equals(PhoneActions.canonical(value))){a.remove(n);save(c,a);return "কাজ সম্পন্ন হিসেবে সরিয়েছি: "+value;}return "ঠিক এই নামে কাজ পাইনি।";}
}
