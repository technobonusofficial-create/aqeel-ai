package com.cybertitanium.myra;
import android.app.*;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.telecom.Call;
import android.telecom.CallScreeningService;
import android.telephony.PhoneNumberUtils;
import java.util.HashMap;

/** User-selected screening role only. Never auto-answers, records, or injects SIM audio. */
public final class MyraCallScreening extends CallScreeningService {
    private static final HashMap<String,Long> recentlySeen=new HashMap<>();
    private static final String CHANNEL="myra_busy_calls";
    @Override public void onScreenCall(Call.Details details){
        if(Build.VERSION.SDK_INT<29){respondToCall(details,new CallResponse.Builder().build());return;}
        if(details.getCallDirection()!=Call.Details.DIRECTION_INCOMING)return;
        String number="";
        boolean silence=false;
        try{
            Uri handle=details.getHandle();String raw=handle!=null&&"tel".equals(handle.getScheme())?handle.getSchemeSpecificPart():"";
            number=BusyMode.normalized(raw);
            Prefs p=new Prefs(this);
            boolean repeat=false;long now=System.currentTimeMillis();
            if(!number.isEmpty())synchronized(recentlySeen){recentlySeen.entrySet().removeIf(e->now-e.getValue()>180000L);repeat=recentlySeen.containsKey(number);recentlySeen.put(number,now);if(recentlySeen.size()>128)recentlySeen.clear();}
            NotificationManager nm=getSystemService(NotificationManager.class);
            nm.createNotificationChannel(new NotificationChannel(CHANNEL,"AQEEL AI Busy call notices",NotificationManager.IMPORTANCE_LOW));
            NotificationChannel channel=nm.getNotificationChannel(CHANNEL);
            boolean available=BusyMode.notifications(this)&&channel!=null&&channel.getImportance()!=NotificationManager.IMPORTANCE_NONE;
            silence=BusyMode.remaining(this)>0&&available&&!repeat&&!BusyMode.allowed(number,p.get("busy_allow",""))&&!PhoneNumberUtils.isEmergencyNumber(number);
        }catch(Exception ignored){silence=false;}
        // The role API requires a timely response; all unknown/error cases ring normally.
        try{respondToCall(details,new CallResponse.Builder().setSilenceCall(silence).build());}catch(Exception ignored){return;}
        if(silence){
            notifyBusy(number);
            MyraService s=MyraService.instance;if(s!=null)s.main.post(()->{s.lastStatus="Busy Mode · Incoming call silenced";s.notifyStatus();});
        }
    }
    private void notifyBusy(String number){
        try{
            NotificationManager nm=getSystemService(NotificationManager.class);int id=(int)(System.currentTimeMillis()&0x7fffffff);
            String message=new Prefs(this).get("busy_reply",BusyMode.DEFAULT_REPLY);
            Intent dial=new Intent(Intent.ACTION_DIAL,Uri.fromParts("tel",number,null)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            Intent sms=new Intent(Intent.ACTION_SENDTO,Uri.fromParts("smsto",number,null)).putExtra("sms_body",message).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            PendingIntent call=PendingIntent.getActivity(this,id,dial,PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
            PendingIntent reply=PendingIntent.getActivity(this,id+1,sms,PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
            PendingIntent open=PendingIntent.getActivity(this,id+2,new Intent(this,MainActivity.class),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
            Notification n=new Notification.Builder(this,CHANNEL).setSmallIcon(R.drawable.ic_myra)
                .setContentTitle("AQEEL AI · Busy call").setContentText(number+" · Silenced, not answered")
                .setSubText("Call back or prepare a reply").setVisibility(Notification.VISIBILITY_PRIVATE).setContentIntent(open)
                .addAction(new Notification.Action.Builder(null,"Call back",call).build())
                .addAction(new Notification.Action.Builder(null,"SMS draft",reply).build())
                .setAutoCancel(true).build();
            nm.notify(id,n);
        }catch(Exception ignored){}
    }
}
