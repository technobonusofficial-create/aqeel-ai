package com.aqeel.ai;
import android.app.*;
import android.content.*;
import android.os.*;
import android.telephony.SmsManager;
import java.util.*;
public final class SmsSender {
    public static String send(Context context,String number,String message){
        if(message==null||message.trim().isEmpty()||message.length()>500)return "মেসেজের লেখা সঠিক নয়।";
        Context c=context.getApplicationContext();
        try{
            SmsManager sms=SmsManager.getDefault();
            ArrayList<String> parts=sms.divideMessage(message);
            if(parts.isEmpty()||parts.size()>12)return "মেসেজটি বেশি বড়।";
            String action=c.getPackageName()+".SMS_RESULT."+UUID.randomUUID();
            Handler h=new Handler(Looper.getMainLooper());
            final int[] remaining={parts.size()};final boolean[] failed={false},done={false};
            BroadcastReceiver result=new BroadcastReceiver(){@Override public void onReceive(Context z,Intent i){
                if(done[0]||!action.equals(i.getAction()))return;
                failed[0]|=getResultCode()!=Activity.RESULT_OK;
                if(--remaining[0]<=0){done[0]=true;try{c.unregisterReceiver(this);}catch(Exception ignored){}
                    report(failed[0]?"SMS পাঠাতে সমস্যা হয়েছে; SIM/ব্যালেন্স দেখুন।":"Android নিশ্চিত করেছে SMS পাঠানো হয়েছে (delivery receipt নয়)।");
                }
            }};
            IntentFilter filter=new IntentFilter(action);
            if(Build.VERSION.SDK_INT>=33)c.registerReceiver(result,filter,Context.RECEIVER_NOT_EXPORTED);else c.registerReceiver(result,filter);
            h.postDelayed(()->{if(!done[0]){done[0]=true;try{c.unregisterReceiver(result);}catch(Exception ignored){}report("SMS পাঠানোর ফলাফল নিশ্চিত হয়নি।");}},45000);
            ArrayList<PendingIntent> intents=new ArrayList<>();
            for(int n=0;n<parts.size();n++)intents.add(PendingIntent.getBroadcast(c,n,new Intent(action).setPackage(c.getPackageName()),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_ONE_SHOT));
            try{if(parts.size()==1)sms.sendTextMessage(number,null,message,intents.get(0),null);else sms.sendMultipartTextMessage(number,null,parts,intents,null);}
            catch(Exception e){done[0]=true;c.unregisterReceiver(result);return "SMS পাঠানো যায়নি; SIM বা SMS permission পরীক্ষা করুন।";}
            return "SMS পাঠাচ্ছি; Android-এর ফলাফলের অপেক্ষায়।";
        }catch(Exception e){return "SMS পাঠানো যায়নি; SIM বা SMS permission পরীক্ষা করুন।";}
    }
    static void report(String s){TouchService.lastResult=s;AqeelService service=AqeelService.instance;if(service!=null){service.lastStatus=s;service.notifyStatus();}}
}
