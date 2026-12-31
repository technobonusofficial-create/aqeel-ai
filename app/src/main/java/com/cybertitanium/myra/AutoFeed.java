package com.cybertitanium.myra;
import android.app.KeyguardManager;
import android.os.SystemClock;
import android.view.accessibility.AccessibilityNodeInfo;

/** Explicit, bounded, current-app feed automation. Stop on lock, target change or another command. */
final class AutoFeed {
    final TouchService touch;final FeedEndTracker tracker=new FeedEndTracker();
    volatile boolean active;String pkg="";int window,interval,steps;long started,next,lastSample,grace;
    final Runnable tick=()->step();
    AutoFeed(TouchService t){touch=t;}
    boolean supported(String p){return p.equals("com.google.android.youtube")||p.equals("com.instagram.android")||p.equals("com.facebook.katana")||p.equals("com.zhiliaoapp.musically")||p.equals("com.ss.android.ugc.trill")||p.equals("com.facebook.lite");}
    String start(String p,int w,int seconds){
        stop(false);
        if(!supported(p))return "বস, Auto next এখন YouTube Shorts, Reels ও TikTok-এর সমর্থিত স্ক্রিনের জন্য। আগে ভিডিও ফিড খুলুন।";
        if(seconds==0&&!MediaAccess.granted(touch))return "বস, ভিডিও শেষ হওয়া শনাক্ত করতে Settings → Media playback access একবার Allow করুন।";
        if(seconds==0&&MediaAccess.sample(touch,p)==null)return "এই অ্যাপ বর্তমানে ভিডিওর duration/position প্রকাশ করছে না। চাইলে বলুন: প্রতি ৩০ সেকেন্ডে পরের ভিডিও চালাও।";
        pkg=p;window=w;interval=seconds;steps=0;active=true;tracker.reset();started=lastSample=SystemClock.elapsedRealtime();next=started+seconds*1000L;grace=0;
        touch.handler.postDelayed(tick,450);
        return seconds>0?"বস, প্রতি "+seconds+" সেকেন্ডে একটি swipe দেব। বন্ধ করতে বলুন Auto scroll বন্ধ করো।":"বস, প্রকাশিত playback তথ্য দেখে ভিডিও শেষ হলে একটি swipe দেব। বন্ধ করতে বলুন Auto scroll বন্ধ করো।";
    }
    void stop(boolean announce){
        boolean old=active;active=false;touch.handler.removeCallbacks(tick);tracker.reset();
        if(old&&announce)touch.report("Auto next বন্ধ করেছি।");
    }
    void step(){
        if(!active)return;
        long now=SystemClock.elapsedRealtime();
        KeyguardManager k=touch.getSystemService(KeyguardManager.class);
        if(!AutomationState.ready(touch)||(k!=null&&k.isDeviceLocked())||steps>=20||now-started>15*60_000L){stop(true);return;}
        AccessibilityNodeInfo root=touch.actionRoot();boolean same=false;
        if(root!=null)try{same=touch.safeActive(root,pkg)&&root.getWindowId()==window;}finally{root.recycle();}
        if(!same){stop(true);return;}
        boolean advance=false;
        if(now>=grace){
            if(interval>0)advance=now>=next;
            else{
                MediaAccess.Sample sample=MediaAccess.sample(touch,pkg);
                if(sample==null){if(now-lastSample>8_000){stop(false);touch.report("ভিডিওর শেষের তথ্য পাওয়া যাচ্ছে না; Auto next বন্ধ।");return;}}
                else{lastSample=now;advance=tracker.observe(sample.id,sample.position,sample.duration,sample.playing,sample.stopped);}
            }
        }
        if(advance){
            int token=++touch.searchGeneration;
            if(!touch.gestureSequence(pkg,window,"down",token,1)){stop(true);return;}
            steps++;next=now+interval*1000L;grace=now+1700;tracker.reset();
            touch.report("Auto next · "+steps+" swipe");
        }
        if(active)touch.handler.postDelayed(tick,450);
    }
}
