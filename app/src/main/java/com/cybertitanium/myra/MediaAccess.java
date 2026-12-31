package com.cybertitanium.myra;
import android.app.NotificationManager;
import android.content.*;
import android.media.MediaMetadata;
import android.media.session.*;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;
import android.os.SystemClock;
import java.util.List;

/** Media state plus locally opted-in notification previews. */
public final class MediaAccess extends NotificationListenerService {
    static volatile MediaAccess current;
    @Override public void onListenerConnected(){super.onListenerConnected();current=this;NoticeHub.connected=true;refresh();}
    void refresh(){try{NoticeHub.clear();StatusBarNotification[] a=getActiveNotifications();if(a!=null)for(StatusBarNotification s:a)NoticeHub.put(this,s);}catch(Exception ignored){}}
    @Override public void onNotificationPosted(StatusBarNotification s){try{NoticeHub.put(this,s);}catch(Exception ignored){}}
    @Override public void onNotificationRemoved(StatusBarNotification s){if(s!=null)NoticeHub.remove(s.getKey());}
    @Override public void onListenerDisconnected(){current=null;NoticeHub.connected=false;NoticeHub.clear();super.onListenerDisconnected();}
    @Override public void onDestroy(){current=null;NoticeHub.connected=false;NoticeHub.clear();super.onDestroy();}
    static boolean granted(Context c){
        NotificationManager m=c.getSystemService(NotificationManager.class);
        if(android.os.Build.VERSION.SDK_INT>=27)return m!=null&&m.isNotificationListenerAccessGranted(new ComponentName(c,MediaAccess.class));
        String list=android.provider.Settings.Secure.getString(c.getContentResolver(),"enabled_notification_listeners");
        if(list!=null)for(String item:list.split(":"))if(new ComponentName(c,MediaAccess.class).equals(ComponentName.unflattenFromString(item)))return true;
        return false;
    }
    static MediaController controller(Context c,String pkg){
        if(!granted(c))return null;
        try{
            MediaSessionManager manager=c.getSystemService(MediaSessionManager.class);
            if(manager==null)return null;
            List<MediaController> sessions=manager.getActiveSessions(new ComponentName(c,MediaAccess.class));
            MediaController found=null;
            for(MediaController x:sessions)if(pkg.equals(x.getPackageName())){
                if(found!=null)return null;found=x;
            }
            return found;
        }catch(Exception e){return null;}
    }
    static final class Sample{
        String id;long position,duration;boolean playing,stopped;
        Sample(String id,long p,long d,boolean playing,boolean stopped){this.id=id;position=p;duration=d;this.playing=playing;this.stopped=stopped;}
    }
    static Sample sample(Context c,String pkg){
        MediaController mc=controller(c,pkg);if(mc==null)return null;
        MediaMetadata meta=mc.getMetadata();PlaybackState st=mc.getPlaybackState();
        if(meta==null||st==null)return null;
        long duration=meta.getLong(MediaMetadata.METADATA_KEY_DURATION),position=st.getPosition();
        if(duration<=0||position<0)return null;
        boolean playing=st.getState()==PlaybackState.STATE_PLAYING;
        boolean stopped=st.getState()==PlaybackState.STATE_STOPPED||st.getState()==PlaybackState.STATE_PAUSED;
        if(playing&&st.getLastPositionUpdateTime()>0)position=Math.min(duration,position+(long)(Math.max(0,SystemClock.elapsedRealtime()-st.getLastPositionUpdateTime())*Math.max(0,st.getPlaybackSpeed())));
        String id=meta.getString(MediaMetadata.METADATA_KEY_MEDIA_ID);
        if(id==null)id=meta.getString(MediaMetadata.METADATA_KEY_TITLE);
        return new Sample(id==null?"":id,position,duration,playing,stopped);
    }
    static boolean playback(Context c,String pkg,boolean play){
        MediaController mc=controller(c,pkg);if(mc==null)return false;
        PlaybackState state=mc.getPlaybackState();if(state==null)return false;
        long actions=state.getActions();
        if(play&&(actions&PlaybackState.ACTION_PLAY)!=0){mc.getTransportControls().play();return true;}
        if(!play&&(actions&PlaybackState.ACTION_PAUSE)!=0){mc.getTransportControls().pause();return true;}
        return false;
    }
}
