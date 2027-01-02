package com.aqeel.ai;
import android.accessibilityservice.*;
import android.app.KeyguardManager;
import android.graphics.Path;
import android.graphics.Rect;
import android.os.Bundle;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.content.Intent;
import android.view.accessibility.*;
import android.view.WindowManager;
import java.util.*;

public class TouchService extends AccessibilityService {
    public static volatile TouchService instance;
    final Handler handler=ControlLane.worker;
    volatile int searchGeneration;
    volatile int launchGeneration;
    volatile String latestWindowPackage="";
    volatile long latestWindowAt;
    volatile long latestScrollAt;
    volatile String latestScrollPackage="";
    volatile String pendingLaunchPackage="";
    volatile long pendingLaunchAt;
    final AutoFeed feed=new AutoFeed(this);
    public static volatile String lastResult="";
    public boolean supportsTouch(){
        AccessibilityServiceInfo info=getServiceInfo();
        return info!=null&&(info.getCapabilities()&AccessibilityServiceInfo.CAPABILITY_CAN_PERFORM_GESTURES)!=0
            &&(info.getCapabilities()&AccessibilityServiceInfo.CAPABILITY_CAN_RETRIEVE_WINDOW_CONTENT)!=0;
    }
    boolean localTest(String pkg){return pkg.equals(getPackageName())&&AutomationTestActivity.visible;}
    public AccessibilityNodeInfo actionRoot(){
        AccessibilityNodeInfo root=getRootInActiveWindow();
        String pkg=root==null?"":String.valueOf(root.getPackageName());
        String ime=android.provider.Settings.Secure.getString(getContentResolver(),android.provider.Settings.Secure.DEFAULT_INPUT_METHOD);
        String imePkg=ime==null?"":ime.split("/",2)[0];
        // The ordinary active application is the safest and fastest source. Only use window
        // enumeration for a missing root, IME, or a stale root referring to AQEEL AI.
        if(root!=null&&!pkg.isEmpty()&&!pkg.equals("null")&&!pkg.equals(imePkg)&&(!pkg.equals(getPackageName())||MainActivity.visible||AutomationTestActivity.visible))return root;
        List<AccessibilityWindowInfo> windows=getWindows();
        if(windows==null||windows.isEmpty())return root;
        try{
            AccessibilityWindowInfo chosen=null;int score=-1;
            for(AccessibilityWindowInfo w:windows){
                if(w==null||w.getType()!=AccessibilityWindowInfo.TYPE_APPLICATION||(!w.isActive()&&!w.isFocused()))continue;
                int v=(w.isActive()?10000:0)+(w.isFocused()?5000:0)+w.getLayer();
                if(v>score){chosen=w;score=v;}
            }
            if(chosen!=null){
                AccessibilityNodeInfo app=chosen.getRoot();
                if(app!=null){if(root!=null)root.recycle();return app;}
            }
            return root;
        }finally{for(AccessibilityWindowInfo w:windows)if(w!=null)w.recycle();}
    }
    boolean safeActive(AccessibilityNodeInfo root,String pkg){
        return root!=null&&pkg!=null&&!pkg.isEmpty()&&!pkg.equals("null")&&pkg.equals(String.valueOf(root.getPackageName()))&&(AppAccessPolicy.control(this,pkg)||localTest(pkg))&&!containsPassword(root);
    }
    public void cancelPending(){searchGeneration++;feed.stop(false);}
    public void invalidatePending(){searchGeneration++;launchGeneration++;pendingLaunchPackage="";handler.post(()->feed.stop(false));}
    private boolean protectedPackage(String pkg){
        return pkg.equals(getPackageName())||pkg.equals("android")||pkg.startsWith("com.android.settings")||pkg.startsWith("com.android.systemui")||pkg.contains("permissioncontroller")||pkg.contains("packageinstaller")||pkg.matches(".*(?:bank|wallet|payment|authenticator|password|security|bkash|nagad|rocket|upay|paypal|crypto|binance).*");
    }
    private static final Set<String> NAV=new HashSet<>(Arrays.asList("search","play","pause","next","previous","close","back","home","shorts","reels","সার্চ","অনুসন্ধান","প্লে","বন্ধ","search button","navigate up","videos","explore"));
    @Override protected void onServiceConnected(){
        super.onServiceConnected();AccessibilityServiceInfo info=getServiceInfo();
        if(info!=null){info.flags|=AccessibilityServiceInfo.FLAG_REPORT_VIEW_IDS|AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS|AccessibilityServiceInfo.FLAG_INCLUDE_NOT_IMPORTANT_VIEWS;setServiceInfo(info);}
        AutomationState.initialize(this);instance=this;AppCatalog.warm(this);lastResult="Accessibility service connected";
        AqeelService s=AqeelService.instance;if(s!=null)s.notifyStatus();
    }
    @Override public boolean onUnbind(Intent i){if(instance==this)instance=null;invalidatePending();return super.onUnbind(i);}
    @Override public void onAccessibilityEvent(AccessibilityEvent e){
        if(e!=null&&e.getEventType()==AccessibilityEvent.TYPE_VIEW_SCROLLED&&e.getPackageName()!=null){latestScrollPackage=e.getPackageName().toString();latestScrollAt=android.os.SystemClock.elapsedRealtime();}
        if(e!=null&&e.getEventType()==AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED&&e.getPackageName()!=null){
            latestWindowPackage=e.getPackageName().toString();latestWindowAt=android.os.SystemClock.elapsedRealtime();
        }
    }
    @Override public void onInterrupt(){}
    @Override public void onDestroy(){cancelPending();if(instance==this)instance=null;super.onDestroy();}
    // Launch once using the visible Activity where available. If Android ignores it,
    // try the platform LauncherApps API once, without looping or opening other apps.
    public void launch(Intent original){
        if(!ControlLane.valid())return;
        Intent i=new Intent(original).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        boolean launcher=Intent.ACTION_MAIN.equals(i.getAction())&&i.hasCategory(Intent.CATEGORY_LAUNCHER)&&i.getComponent()!=null;
        if(launcher)i.addFlags(Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
        int token=++launchGeneration;
        String before=foregroundPackage();
        if(launcher){pendingLaunchPackage=i.getComponent().getPackageName();pendingLaunchAt=android.os.SystemClock.elapsedRealtime();}
        else pendingLaunchPackage="";
        startFromVisibleOrService(i,token);
        if(launcher)handler.postDelayed(()->checkLaunch(i,token,before,0,false),550);
    }
    void startFromVisibleOrService(Intent i,int token){
        ControlLane.ui.post(()->{
            if(token!=launchGeneration||instance!=this)return;
            KeyguardManager k=getSystemService(KeyguardManager.class);if(k!=null&&k.isDeviceLocked())return;
            android.app.Activity activity=MainActivity.current!=null&&MainActivity.visible?MainActivity.current:AutomationTestActivity.current;
            try{
                if(activity!=null&&!activity.isFinishing())activity.startActivity(i);else startActivity(i);
            }catch(Exception e){
                try{startActivity(i);}catch(Exception e2){report("Android launch error: "+e2.getClass().getSimpleName());}
            }
        });
    }
    boolean onLauncher(){
        try{
            android.content.pm.ResolveInfo home=getPackageManager().resolveActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME),0);
            return home!=null&&home.activityInfo!=null&&home.activityInfo.packageName.equals(foregroundPackage());
        }catch(Exception e){return false;}
    }
    public String openLauncherIcon(String exactLabel){
        if(!AutomationState.ready(this)||TouchTargets.blocked(exactLabel))return "ইনস্টল করা অ্যাপের নাম নিশ্চিত নয়।";
        KeyguardManager key=getSystemService(KeyguardManager.class);if(key!=null&&key.isDeviceLocked())return "ফোন আনলক করুন।";
        if(!onLauncher()&&!performGlobalAction(GLOBAL_ACTION_HOME))return "অ্যাপ খুঁজে পাইনি; Home খোলা যায়নি।";
        int token=++searchGeneration;
        handler.postDelayed(()->tapLauncherIcon(exactLabel,token,0),450);
        return "হোমস্ক্রিনে ওই নামের আইকন খুঁজছি…";
    }
    void tapLauncherIcon(String label,int token,int attempt){
        if(token!=searchGeneration||instance!=this||!AutomationState.ready(this))return;
        if(!onLauncher()){if(attempt<3)handler.postDelayed(()->tapLauncherIcon(label,token,attempt+1),350);else report("হোমস্ক্রিন সক্রিয় নয়।");return;}
        AccessibilityNodeInfo root=actionRoot();if(root!=null)try{
            String pkg=String.valueOf(root.getPackageName());
            if(!safeActive(root,pkg))return;
            int result=TouchTargets.tap(this,root,label,false,false);
            if(result==1){report("নির্দিষ্ট হোমস্ক্রিন আইকনে ট্যাপ করেছি।");return;}
            if(result<0){report("একই নামের একাধিক আইকন আছে।");return;}
        }finally{root.recycle();}
        report("ইনস্টল করা অ্যাপ বা দৃশ্যমান হোমস্ক্রিন আইকন পাওয়া যায়নি।");
    }
    String foregroundPackage(){
        AccessibilityNodeInfo r=actionRoot();if(r==null)return "";
        try{return String.valueOf(r.getPackageName());}finally{r.recycle();}
    }
    void checkLaunch(Intent i,int token,String before,int attempt,boolean retried){
        if(token!=launchGeneration||instance!=this)return;
        KeyguardManager k=getSystemService(KeyguardManager.class);if(k!=null&&k.isDeviceLocked()){pendingLaunchPackage="";return;}
        String target=i.getComponent().getPackageName(),actual=foregroundPackage();
        String decision=LaunchPolicy.decide(target,actual,before,getPackageName(),attempt,retried);
        if(decision.equals(LaunchPolicy.OPEN)){pendingLaunchPackage="";report("অ্যাপ খোলা হয়েছে · "+target);return;}
        // Never relaunch over a different foreground app chosen by the user. Wait for
        // transition dialogs to resolve; if the target doesn't appear, report timeout.
        if(decision.equals(LaunchPolicy.RETRY)){
            try{
                android.content.pm.LauncherApps apps=getSystemService(android.content.pm.LauncherApps.class);
                if(apps!=null)apps.startMainActivity(i.getComponent(),android.os.Process.myUserHandle(),null,null);
                else startFromVisibleOrService(i,token);
            }catch(Exception e){startFromVisibleOrService(i,token);}
            handler.postDelayed(()->checkLaunch(i,token,before,attempt+1,true),750);return;
        }
        if(decision.equals(LaunchPolicy.WAIT)){handler.postDelayed(()->checkLaunch(i,token,before,attempt+1,retried),380);return;}
        pendingLaunchPackage="";report("অ্যাপটি সামনে আসেনি · "+target+"। Android launch restriction অথবা অ্যাপের অবস্থা দেখুন।");
    }
    void verifyLaunch(String pkg){ /* MAIN launch already has a bounded, verified retry. */ }
    boolean isSafeField(AccessibilityNodeInfo n){
        if(!n.isEditable()||!n.isVisibleToUser()||!n.isEnabled()||n.isPassword())return false;
        int input=n.getInputType();int variation=input&android.text.InputType.TYPE_MASK_VARIATION;
        if(variation==android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD||variation==android.text.InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD||variation==android.text.InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD||((input&android.text.InputType.TYPE_MASK_CLASS)==android.text.InputType.TYPE_CLASS_NUMBER&&variation==android.text.InputType.TYPE_NUMBER_VARIATION_PASSWORD))return false;
        String d=(String.valueOf(n.getContentDescription())+" "+String.valueOf(n.getViewIdResourceName())+" "+String.valueOf(n.getHintText())).toLowerCase(Locale.ROOT);
        return !d.matches(".*(password|passcode|pin_code|otp|credit_card|card_number|cvv|cvc|security_code|verification_code|পাসওয়ার্ড|পাসওয়ার্ড).*");
    }
    String execute(DirectCommand cmd){return execute(cmd,0);}
    String execute(DirectCommand cmd,int retry){
        if(!ControlLane.valid())return "কমান্ড বাতিল হয়েছে।";
        if(!AutomationState.ready(this))return AutomationState.problem(this);
        KeyguardManager k=getSystemService(KeyguardManager.class);if(k!=null&&k.isDeviceLocked())return "বস, ফোন আনলক করুন।";
        
        if(retry==0&&!cmd.action.equals("search"))searchGeneration++;
        if(cmd.action.equals("feed_stop")){feed.stop(false);return "বস, Auto next বন্ধ।";}
        if(cmd.action.equals("home"))return performGlobalAction(GLOBAL_ACTION_HOME)?"হোম স্ক্রিনে গেলাম।":"হোম স্ক্রিন খোলা যায়নি।";
        if(cmd.action.equals("back"))return performGlobalAction(GLOBAL_ACTION_BACK)?"পিছনে গেলাম।":"পিছনে যাওয়া যায়নি।";
        AccessibilityNodeInfo root=actionRoot();
        String expected=pendingLaunchPackage;
        if(root==null||(!expected.isEmpty()&&!expected.equals(String.valueOf(root.getPackageName()))&&android.os.SystemClock.elapsedRealtime()-pendingLaunchAt<6500)){
            if(root!=null)root.recycle();
            if(retry<12){final int token=searchGeneration;handler.postDelayed(()->{if(token==searchGeneration&&instance==this)report(execute(cmd,retry+1));},350);return "অ্যাপের সক্রিয় স্ক্রিনের অপেক্ষায়…";}
            return "বর্তমান অ্যাপের স্ক্রিন পড়া যায়নি।";
        }
        try{
            String pkg=String.valueOf(root.getPackageName());
            if(!safeActive(root,pkg))return pkg.equals(getPackageName())?"বস, যে অ্যাপে স্ক্রল বা সার্চ করতে চান সেটা খুলে AQEEL-কে ডাকুন। Control check-এ টেস্টও করতে পারেন।":"এই সুরক্ষিত স্ক্রিনে AQEEL AI কাজ করবে না।";
            if(cmd.action.equals("search")){
                if(pkg.equals("com.google.android.youtube"))return PhoneActions.run(this,Json.obj("action","youtube_search","value",cmd.label));
                int token=++searchGeneration;
                if(fillSearch(root,cmd.label,false)){
                    if(!searchSubmitted)handler.postDelayed(()->finishSubmit(pkg,cmd.label,token,0),350);
                    return searchResult;
                }
                if(clickSearch(root)){handler.postDelayed(()->finishSearch(pkg,cmd.label,token,0),300);return "সার্চ বক্স খুলছি…";}
                // Some apps use a focused editable search editor with no visible accessibility hint.
                AqeelKeyboard kb=AqeelKeyboard.instance;
                if(kb!=null&&kb.searchFocused(pkg)){handler.postDelayed(()->finishSearch(pkg,cmd.label,token,0),150);return "খোলা Search editor-এ লিখছি…";}
                if(pkg.equals("com.google.android.youtube"))return PhoneActions.run(this,Json.obj("action","youtube_search","value",cmd.label));
                return "বর্তমান অ্যাপে দৃশ্যমান সার্চ বক্স বা সার্চ বাটন পাইনি।";
            }
            if(cmd.action.equals("type")){
                AccessibilityNodeInfo field=root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT);
                try{
                    // Search for a unique visible editable field when no cursor is present.
                    if(field==null||!isSafeField(field)){
                        if(field!=null){field.recycle();field=null;}
                        ArrayDeque<AccessibilityNodeInfo> q=new ArrayDeque<>();q.add(AccessibilityNodeInfo.obtain(root));
                        boolean multiple=false;int count=0;
                        try{while(!q.isEmpty()&&count++<450){
                            AccessibilityNodeInfo n=q.removeFirst();
                            try{if(isSafeField(n)){if(field!=null){multiple=true;break;}field=AccessibilityNodeInfo.obtain(n);}
                                for(int i=0;i<n.getChildCount();i++){AccessibilityNodeInfo c=n.getChild(i);if(c!=null)q.add(c);}
                            }finally{n.recycle();}
                        }}finally{while(!q.isEmpty())q.removeFirst().recycle();}
                        if(multiple)return "একাধিক লেখার ঘর আছে, কোনটা বলুন বা ট্যাপ করুন।";
                    }
                    if(field==null){AqeelKeyboard kb=AqeelKeyboard.instance;return kb!=null&&kb.type(pkg,cmd.label,false)?"AQEEL keyboard দিয়ে লিখেছি।":"লেখার জন্য খোলা উপযুক্ত ফিল্ড পাইনি। আগে সার্চ বা মেসেজ বক্স খুলুন।";}
                    Bundle args=new Bundle();args.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,cmd.label);
                    field.performAction(AccessibilityNodeInfo.ACTION_FOCUS);
                    boolean ok=field.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT,args);
                    if(!ok&&field.isFocused()&&AqeelKeyboard.instance!=null)ok=AqeelKeyboard.instance.type(pkg,cmd.label,false);
                    if(!ok){field.performAction(AccessibilityNodeInfo.ACTION_CLICK);int token=++searchGeneration;handler.postDelayed(()->retryType(pkg,cmd.label,token,0),350);return "লেখার ঘর খোলার পর আবার টাইপ করার চেষ্টা করছি।";}
                    return ok?"লেখাটি বসিয়েছি।":"অ্যাপটির লেখার ঘর টেক্সট গ্রহণ করেনি।";
                }finally{if(field!=null)field.recycle();}
            }
            if(cmd.action.equals("feed_end")||cmd.action.equals("feed_timer")){
                return feed.start(pkg,root.getWindowId(),cmd.action.equals("feed_timer")?Integer.parseInt(cmd.label):0);
            }
            if(cmd.action.equals("play_video")||cmd.action.equals("pause_video")){
                boolean play=cmd.action.equals("play_video");
                int r=TouchTargets.tap(this,root,play?"play":"pause",false,false);
                if(r==1)return play?"Play বাটনে ট্যাপ করেছি।":"Pause বাটনে ট্যাপ করেছি।";
                if(r==0&&revealPlayer(root)){
                    int token=++searchGeneration;handler.postDelayed(()->retryPlayer(pkg,play,token),450);
                    return "ভিডিওর কন্ট্রোল খুলছি…";
                }
                if(play&&r==0)r=TouchTargets.video(this,root,0);
                if(r==0&&MediaAccess.playback(this,pkg,play))return play?"Play control পাঠিয়েছি।":"Pause control পাঠিয়েছি।";
                return r==1?"একটি দৃশ্যমান ভিডিওতে ট্যাপ করেছি।":r<0?"একাধিক ভিডিও বা Play বাটন আছে; প্রথম ভিডিও অথবা নির্দিষ্ট শিরোনাম বলুন।":"Play/Pause বাটন শনাক্ত হয়নি।";
            }
            if(cmd.action.equals("video_index")||cmd.action.equals("video_title")){
                int result=cmd.action.equals("video_index")?TouchTargets.video(this,root,Integer.parseInt(cmd.label)):TouchTargets.tap(this,root,cmd.label,true,false);
                return result==1?"বস, ভিডিওতে ট্যাপ করেছি।":result<0?"একাধিক ভিডিও মিলেছে; নির্দিষ্ট শিরোনাম বলুন।":"দৃশ্যমান ভিডিও শনাক্ত করিনি; শিরোনাম অথবা প্রথম/দ্বিতীয় ভিডিও বলুন।";
            }
            if(cmd.action.equals("tap_relative")){
                float[] xy=DirectCommand.relativePoint(cmd.label);
                if(xy==null)return "স্ক্রিনের অবস্থান স্পষ্ট করে বলুন।";
                return tapRelative(root,pkg,xy[0],xy[1])?"নির্দিষ্ট স্ক্রিন অবস্থানে ট্যাপ করছি।":"স্ক্রিনের ওই অবস্থানে ট্যাপ করা যায়নি।";
            }
            if(cmd.action.equals("tap")){
                String label=TouchTargets.label(cmd.label);
                if(TouchTargets.blocked(label))return "বস, এই সংবেদনশীল বাটনটি সরাসরি নিজে ব্যবহার করুন।";
                if(label.equals("search"))return clickSearch(root)?"Search বাটনে ট্যাপ করেছি।":"Search বাটন পাইনি।";
                int result=TouchTargets.tap(this,root,label,false,false);
                if(result==0&&retry<3){int epoch=searchGeneration;handler.postDelayed(()->retryNamedTap(pkg,label,epoch,0),450);return "দৃশ্যমান বাটনের নাম মিলিয়ে দেখছি…";}
                return result==1?"বস, "+label+" বাটনের click action গ্রহণ করেছে।":result<0?"একাধিক একই নামের বাটন আছে, নির্দিষ্ট করে বলুন।":"দৃশ্যমান '"+label+"' বাটনটি খুঁজে পাইনি।";
            }
            if(cmd.action.equals("send")||cmd.action.equals("send_text")){
                if(!supportedChat(pkg))return "সমর্থিত WhatsApp, Telegram বা SMS চ্যাটটি আগে খুলুন।";
                if(!new Prefs(this).flag("voice_send"))return "বস, Settings থেকে Explicit chat voice send একবার চালু করুন।";
                AccessibilityNodeInfo message=messageField(root);
                if(message==null)return "চ্যাটের নির্দিষ্ট মেসেজ বক্সটি শনাক্ত হয়নি।";
                try{
                    if(cmd.action.equals("send_text")){
                        Bundle b=new Bundle();b.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,cmd.label);
                        message.performAction(AccessibilityNodeInfo.ACTION_FOCUS);
                        if(!message.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT,b)&&!(AqeelKeyboard.instance!=null&&AqeelKeyboard.instance.type(pkg,cmd.label,false)))return "মেসেজের লেখাটি বসাতে পারিনি; কিছু পাঠাইনি।";
                        int token=++searchGeneration;int window=root.getWindowId();
                        handler.postDelayed(()->sendVerified(pkg,window,cmd.label,token,0),300);
                        return "মেসেজ লিখেছি; একই চ্যাটে লেখাটি মিলিয়ে পাঠানোর চেষ্টা করছি।";
                    }
                    if(message.getText()==null||message.getText().toString().trim().isEmpty()||message.isShowingHintText())return "পাঠানোর মতো লেখা পাওয়া যায়নি।";
                    return clickSend(root)?"মেসেজের Send বাটন চাপা হয়েছে।":"নির্দিষ্ট Send বাটন পাওয়া যায়নি; কিছু পাঠাইনি।";
                }finally{message.recycle();}
            }
            if(Arrays.asList("down_long","up_long","left","right").contains(cmd.action)){
                int token=++searchGeneration;int window=root.getWindowId();
                boolean longScroll=cmd.action.endsWith("_long");String direction=cmd.action.replace("_long","");
                boolean accepted=gestureSequence(pkg,window,direction,token,longScroll?4:1);
                return accepted?(longScroll?"বস, সর্বোচ্চ চারটি স্ক্রল জেসচার শুরু করেছি।":"সোয়াইপ অনুরোধ পাঠিয়েছি।"):"জেসচার শুরু করা যায়নি।";
            }
            if(cmd.action.equals("up")||cmd.action.equals("down")){
                int token=++searchGeneration;
                int action=cmd.action.equals("down")?AccessibilityNodeInfo.ACTION_SCROLL_FORWARD:AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD;
                if(scrollNode(root,action)){
                    long started=android.os.SystemClock.elapsedRealtime();
                    handler.postDelayed(()->{if(token==searchGeneration)report(latestScrollAt>=started-500&&pkg.equals(latestScrollPackage)?"Scroll event verified":"Scroll action accepted · check the screen");},380);
                    return "স্ক্রল করছি।";
                }
                if(gestureSequence(pkg,root.getWindowId(),cmd.action,token,1))return "স্ক্রল জেসচার চলছে।";
                return "স্ক্রল করা যায়নি; সংযোগ বা স্ক্রিন পরীক্ষা করুন।";
            }
            return "এই কমান্ডটি সমর্থিত নয়।";
        }finally{root.recycle();}
    }
    void retryNamedTap(String pkg,String label,int token,int attempt){
        if(token!=searchGeneration||instance!=this||!AutomationState.ready(this))return;
        KeyguardManager k=getSystemService(KeyguardManager.class);if(k!=null&&k.isDeviceLocked())return;
        AccessibilityNodeInfo root=actionRoot();if(root!=null)try{if(!safeActive(root,pkg)){report("অ্যাপ বদলেছে, ট্যাপ বন্ধ।");return;}
            int r=TouchTargets.tap(this,root,label,false,false);if(r==1){report("নির্দিষ্ট "+label+" click action গ্রহণ করেছে।");return;}if(r<0){report("একাধিক মিল; নির্দিষ্ট নাম বলুন।");return;}
        }finally{root.recycle();}
        if(attempt<3)handler.postDelayed(()->retryNamedTap(pkg,label,token,attempt+1),500);
        else report("দৃশ্যমান "+label+" টার্গেট পাওয়া যায়নি। স্ক্রিনের অবস্থান বা সম্পূর্ণ নাম বলুন।");
    }
    boolean gestureSequence(String pkg,int window,String direction,int token,int remaining){
        if(token!=searchGeneration||remaining<1||instance!=this||!AutomationState.ready(this))return false;
        KeyguardManager k=getSystemService(KeyguardManager.class);if(k!=null&&k.isDeviceLocked())return false;
        AccessibilityNodeInfo root=actionRoot();if(root==null)return false;
        try{
            if(root.getWindowId()!=window||!safeActive(root,pkg))return false;
            Rect r=new Rect();root.getBoundsInScreen(r);
            android.util.DisplayMetrics dm=new android.util.DisplayMetrics();getSystemService(WindowManager.class).getDefaultDisplay().getRealMetrics(dm);
            {
                List<AccessibilityWindowInfo> windows=getWindows();
                if(windows!=null)try{for(AccessibilityWindowInfo w:windows)if(w!=null&&w.getId()==window&&w.getType()==AccessibilityWindowInfo.TYPE_APPLICATION){w.getBoundsInScreen(r);break;}}
                finally{for(AccessibilityWindowInfo w:windows)if(w!=null)w.recycle();}
            }
            if(r.isEmpty()||!r.intersect(0,0,dm.widthPixels,dm.heightPixels)||r.width()<50||r.height()<100)return false;
            float x1=r.left+r.width()*.50f,x2=x1,y1=r.top+r.height()*.76f,y2=r.top+r.height()*.29f;
            if(direction.equals("up")){float tmp=y1;y1=y2;y2=tmp;}
            if(direction.equals("left")||direction.equals("right")){y1=y2=r.top+r.height()*.50f;x1=r.left+r.width()*.80f;x2=r.left+r.width()*.20f;if(direction.equals("right")){float tmp=x1;x1=x2;x2=tmp;}}
            Path p=new Path();p.moveTo(x1,y1);p.lineTo(x2,y2);
            final long gestureStarted=android.os.SystemClock.elapsedRealtime();
            return dispatchOnMain(new GestureDescription.Builder().addStroke(new GestureDescription.StrokeDescription(p,0,520)).build(),new GestureResultCallback(){
                @Override public void onCompleted(GestureDescription g){if(token!=searchGeneration)return;if(remaining>1)handler.postDelayed(()->{if(!gestureSequence(pkg,window,direction,token,remaining-1))report("স্ক্রিন বদলেছে বা জেসচার বন্ধ হয়েছে।");},350);else if(!feed.active)handler.postDelayed(()->{if(token==searchGeneration)report(latestScrollAt>=gestureStarted&&pkg.equals(latestScrollPackage)?"স্ক্রল সম্পন্ন · Android scroll event যাচাই হয়েছে।":"Swipe জেসচার সম্পন্ন · অ্যাপের ফলাফল সরাসরি দেখুন।");},220);}
                @Override public void onCancelled(GestureDescription g){report("জেসচার বাতিল হয়েছে।");}
            },handler);
        }finally{root.recycle();}
    }
    boolean dispatchOnMain(GestureDescription gesture,GestureResultCallback callback,Handler callbackHandler){
        int token=searchGeneration;
        if(Looper.myLooper()==Looper.getMainLooper())return instance==this&&dispatchGesture(gesture,callback,callbackHandler);
        java.util.concurrent.FutureTask<Boolean> work=new java.util.concurrent.FutureTask<>(()->instance==this&&token==searchGeneration&&dispatchGesture(gesture,callback,callbackHandler));ControlLane.ui.post(work);
        try{return work.get(1000,java.util.concurrent.TimeUnit.MILLISECONDS);}catch(Exception e){work.cancel(false);return false;}
    }
    String searchResult=""; boolean searchSubmitted;
    void report(String status){lastResult=status;ControlLane.ui.post(()->{AutomationTestActivity test=AutomationTestActivity.current;if(test!=null)test.report(status);AqeelService s=AqeelService.instance;if(s!=null&&!s.stopping){s.lastStatus=status;s.notifyStatus();}});}
    boolean containsPassword(AccessibilityNodeInfo root){
        if(root.isPassword())return true;
        AccessibilityNodeInfo focused=root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT);
        if(focused!=null)try{if(focused.isPassword())return true;}finally{focused.recycle();}
        // Check visible top-level fields without walking hundreds of unrelated video nodes.
        ArrayDeque<AccessibilityNodeInfo> q=new ArrayDeque<>();q.add(AccessibilityNodeInfo.obtain(root));int count=0;
        long limit=android.os.SystemClock.elapsedRealtime()+230;
        try{while(!q.isEmpty()&&count++<90&&android.os.SystemClock.elapsedRealtime()<limit){AccessibilityNodeInfo n=q.removeFirst();try{
            if(n.isVisibleToUser()&&n.isPassword())return true;
            int children=Math.min(n.getChildCount(),20);
            for(int i=0;i<children&&q.size()<100;i++){AccessibilityNodeInfo child=n.getChild(i);if(child!=null)q.add(child);}
        }finally{n.recycle();}}}finally{while(!q.isEmpty())q.removeFirst().recycle();}return false;
    }
    String nodeLabel(AccessibilityNodeInfo n){
        return (String.valueOf(n.getText())+" "+String.valueOf(n.getContentDescription())+" "+String.valueOf(n.getViewIdResourceName())+" "+String.valueOf(n.getHintText())).toLowerCase(Locale.ROOT);
    }
    boolean searchLabel(AccessibilityNodeInfo n){
        String meta=(String.valueOf(n.getContentDescription())+" "+String.valueOf(n.getViewIdResourceName())+" "+String.valueOf(n.getHintText())).toLowerCase(Locale.ROOT);
        String text=String.valueOf(n.getText()).trim().toLowerCase(Locale.ROOT);
        if(meta.matches(".*(?:clear_search|close_search|search_result|search_suggestion|search_history|voice_search|search_cancel|search_clear|search_remove|dismiss_search|search_results|search_list|recent_search).*"))return false;
        return meta.matches(".*(?:search|query|url_bar|omnibox|সার্চ|অনুসন্ধান|খুঁজুন|খোঁজ|খোজ).*")||text.matches("search|search here|সার্চ|অনুসন্ধান|খুঁজুন|খোঁজ");
    }
    String visibleControls(String pkg){
        AccessibilityNodeInfo root=actionRoot();if(root==null)return "";
        LinkedHashSet<String> labels=new LinkedHashSet<>();ArrayDeque<AccessibilityNodeInfo> q=new ArrayDeque<>();
        try{if(!safeActive(root,pkg))return "";q.add(AccessibilityNodeInfo.obtain(root));int count=0;
            while(!q.isEmpty()&&count++<400&&labels.size()<8){AccessibilityNodeInfo n=q.removeFirst();try{
                if(n.isVisibleToUser()&&n.isEnabled()&&!n.isEditable()&&!n.isPassword()&&n.isClickable()){
                    String label=TouchTargets.desc(n);if(label.isEmpty())label=TouchTargets.text(n);
                    if(!label.isEmpty()&&label.length()<=48&&!NoticeHub.sensitive(label)&&!TouchTargets.blocked(label))labels.add(label);
                }
                for(int i=0;i<n.getChildCount();i++){AccessibilityNodeInfo c=n.getChild(i);if(c!=null)q.add(c);}
            }finally{n.recycle();}}
        }finally{root.recycle();while(!q.isEmpty())q.removeFirst().recycle();}
        return labels.isEmpty()?"":" দৃশ্যমান controls: "+android.text.TextUtils.join(", ",labels)+"।";
    }
    boolean tapRelative(AccessibilityNodeInfo root,String pkg,float fx,float fy){
        if(!safeActive(root,pkg)||root.isPassword()||fx<.05f||fx>.95f||fy<.05f||fy>.95f)return false;
        Rect r=new Rect();root.getBoundsInScreen(r);
        android.util.DisplayMetrics dm=new android.util.DisplayMetrics();getSystemService(WindowManager.class).getDefaultDisplay().getRealMetrics(dm);
        if(r.isEmpty()||!r.intersect(0,0,dm.widthPixels,dm.heightPixels))return false;
        int x=(int)(r.left+r.width()*fx),y=(int)(r.top+r.height()*fy);
        // A position specified by the owner is allowed on normal app content. Do not tap
        // known protected or sensitive UI controls, including a revealed password field.
        ArrayDeque<AccessibilityNodeInfo> q=new ArrayDeque<>();q.add(AccessibilityNodeInfo.obtain(root));int count=0;long limit=android.os.SystemClock.elapsedRealtime()+400;
        try{while(!q.isEmpty()&&count++<180&&android.os.SystemClock.elapsedRealtime()<limit){AccessibilityNodeInfo n=q.removeFirst();try{
            Rect bounds=new Rect();n.getBoundsInScreen(bounds);
            if(!n.isVisibleToUser()||!bounds.contains(x,y))continue;
            if(n.isPassword()||((n.isClickable()||n.isEditable()||n.getChildCount()==0)&&TouchTargets.blocked(nodeLabel(n))))return false;
            int children=Math.min(n.getChildCount(),70);
            for(int j=0;j<children;j++){AccessibilityNodeInfo c=n.getChild(j);if(c!=null)q.add(c);}
        }finally{n.recycle();}}}finally{while(!q.isEmpty())q.removeFirst().recycle();}
        Path path=new Path();path.moveTo(x,y);final int token=searchGeneration;
        return dispatchOnMain(new GestureDescription.Builder().addStroke(new GestureDescription.StrokeDescription(path,0,80)).build(),new GestureResultCallback(){
            @Override public void onCompleted(GestureDescription g){if(token==searchGeneration)report("নির্দিষ্ট অবস্থানে ট্যাপ সম্পন্ন।");}
            @Override public void onCancelled(GestureDescription g){if(token==searchGeneration)report("ট্যাপ বাতিল হয়েছে।");}
        },handler);
    }
    boolean tapBounded(AccessibilityNodeInfo n){
        if(!n.isVisibleToUser()||!n.isEnabled()||n.isPassword()||n.isEditable())return false;
        if((n.isClickable()||n.getActionList().contains(AccessibilityNodeInfo.AccessibilityAction.ACTION_CLICK)||n.isEditable())&&n.performAction(AccessibilityNodeInfo.ACTION_CLICK))return true;
        Rect r=new Rect();n.getBoundsInScreen(r);
        android.util.DisplayMetrics dm=new android.util.DisplayMetrics();getSystemService(WindowManager.class).getDefaultDisplay().getRealMetrics(dm);
        if(r.isEmpty()||!r.intersect(0,0,dm.widthPixels,dm.heightPixels)||r.width()>dm.widthPixels*.96&&r.height()>dm.heightPixels*.72)return touchVisible(n);
        Path path=new Path();path.moveTo(r.exactCenterX(),r.exactCenterY());
        final int token=searchGeneration;
        return dispatchOnMain(new GestureDescription.Builder().addStroke(new GestureDescription.StrokeDescription(path,0,90)).build(),new GestureResultCallback(){
            @Override public void onCompleted(GestureDescription g){if(token==searchGeneration)report("নির্দিষ্ট দৃশ্যমান টার্গেটে ট্যাপ জেসচার সম্পন্ন।");}
            @Override public void onCancelled(GestureDescription g){if(token==searchGeneration)report("ট্যাপ বাতিল হয়েছে।");}
        },handler)||touchVisible(n);
    }
    boolean touchVisible(AccessibilityNodeInfo n){
        if(!n.isVisibleToUser()||!n.isEnabled()||n.isPassword())return false;
        if((n.isClickable()||n.getActionList().contains(AccessibilityNodeInfo.AccessibilityAction.ACTION_CLICK)||n.isEditable())&&n.performAction(AccessibilityNodeInfo.ACTION_CLICK))return true;
        AccessibilityNodeInfo parent=n.getParent();
        for(int i=0;parent!=null&&i<3;i++){
            AccessibilityNodeInfo next=null;
            try{
                Rect pr=new Rect();parent.getBoundsInScreen(pr);
                android.util.DisplayMetrics dim=getResources().getDisplayMetrics();
                if((parent.isClickable()||parent.getActionList().contains(AccessibilityNodeInfo.AccessibilityAction.ACTION_CLICK))&&parent.isVisibleToUser()&&parent.isEnabled()&&!parent.isPassword()&&!TouchTargets.blocked(nodeLabel(parent))&&pr.height()<dim.heightPixels*.68f&&parent.performAction(AccessibilityNodeInfo.ACTION_CLICK))return true;
                next=parent.getParent();
            }finally{parent.recycle();}
            parent=next;
        }
        if(parent!=null)parent.recycle();
        Rect r=new Rect();n.getBoundsInScreen(r);
        android.util.DisplayMetrics dm=new android.util.DisplayMetrics();getSystemService(WindowManager.class).getDefaultDisplay().getRealMetrics(dm);
        if(r.isEmpty()||!r.intersect(0,0,dm.widthPixels,dm.heightPixels)||r.width()>dm.widthPixels*.95&&r.height()>dm.heightPixels*.50)return false;
        Path p=new Path();p.moveTo(r.exactCenterX(),r.exactCenterY());
        return dispatchOnMain(new GestureDescription.Builder().addStroke(new GestureDescription.StrokeDescription(p,0,65)).build(),null,handler);
    }
    boolean clickSearch(AccessibilityNodeInfo root){
        ArrayDeque<AccessibilityNodeInfo> q=new ArrayDeque<>();q.add(AccessibilityNodeInfo.obtain(root));int count=0,bestScore=-1;AccessibilityNodeInfo best=null;
        try{while(!q.isEmpty()&&count++<900){AccessibilityNodeInfo n=q.removeFirst();try{
            if(n.isVisibleToUser()&&n.isEnabled()&&!n.isPassword()&&searchLabel(n)){
                String id=String.valueOf(n.getViewIdResourceName()).toLowerCase(Locale.ROOT),desc=String.valueOf(n.getContentDescription()).toLowerCase(Locale.ROOT),txt=String.valueOf(n.getText()).toLowerCase(Locale.ROOT);
                Rect r=new Rect();n.getBoundsInScreen(r);
                int score=n.isEditable()?100:0;
                if(desc.matches("search|search button|search messages|search youtube|search videos|search in app|সার্চ|অনুসন্ধান|খুঁজুন")||txt.matches("search|সার্চ|অনুসন্ধান|খুঁজুন"))score+=90;
                if(id.matches(".*(?:search_button|search_icon|action_search|search_btn|btn_search|search_box|search_view|search_bar|menu_search|search_toolbar|search_edit_text).*"))score+=60;
                if(n.isClickable())score+=20;
                if(n.getChildCount()==0)score+=10;
                if(!r.isEmpty()&&score>bestScore){if(best!=null)best.recycle();best=AccessibilityNodeInfo.obtain(n);bestScore=score;}
            }
            for(int i=0;i<n.getChildCount();i++){AccessibilityNodeInfo c=n.getChild(i);if(c!=null)q.add(c);}
        }finally{n.recycle();}}return best!=null&&bestScore>=20&&touchVisible(best);
        }finally{if(best!=null)best.recycle();while(!q.isEmpty())q.removeFirst().recycle();}
    }
    void retryType(String pkg,String text,int token,int attempt){
        if(token!=searchGeneration||instance!=this||!AutomationState.ready(this))return;
        KeyguardManager k=getSystemService(KeyguardManager.class);if(k!=null&&k.isDeviceLocked())return;
        AccessibilityNodeInfo root=actionRoot();boolean ok=false;
        if(root!=null)try{if(!safeActive(root,pkg))return;
            AccessibilityNodeInfo f=root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT);
            if(f!=null)try{if(isSafeField(f)){Bundle b=new Bundle();b.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,text);ok=f.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT,b)||AqeelKeyboard.instance!=null&&AqeelKeyboard.instance.type(pkg,text,false);}}finally{f.recycle();}
        }finally{root.recycle();}
        if(ok){report("লেখাটি বসিয়েছি।");return;}
        if(attempt<4)handler.postDelayed(()->retryType(pkg,text,token,attempt+1),350);else report("লেখার ঘর টেক্সট গ্রহণ করেনি।");
    }
    AccessibilityNodeInfo findSearchField(AccessibilityNodeInfo root){
        ArrayDeque<AccessibilityNodeInfo> q=new ArrayDeque<>();q.add(AccessibilityNodeInfo.obtain(root));int count=0;
        try{while(!q.isEmpty()&&count++<450){AccessibilityNodeInfo n=q.removeFirst();try{
            if(isSafeField(n)&&searchLabel(n))return AccessibilityNodeInfo.obtain(n);
            for(int i=0;i<n.getChildCount();i++){AccessibilityNodeInfo c=n.getChild(i);if(c!=null)q.add(c);}
        }finally{n.recycle();}}}finally{while(!q.isEmpty())q.removeFirst().recycle();}return null;
    }
    boolean fillSearch(AccessibilityNodeInfo root,String query,boolean clickedSearch){
        searchSubmitted=false;String pkg=String.valueOf(root.getPackageName());
        AqeelKeyboard kb=AqeelKeyboard.instance;
        AccessibilityNodeInfo field=findSearchField(root);
        if(field==null&&clickedSearch){
            AccessibilityNodeInfo focus=root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT);
            if(focus!=null){if(isSafeField(focus))field=focus;else focus.recycle();}
        }
        if(field==null&&clickedSearch){
            AccessibilityNodeInfo only=null;ArrayDeque<AccessibilityNodeInfo> q=new ArrayDeque<>();q.add(AccessibilityNodeInfo.obtain(root));int count=0;boolean multiple=false;
            try{while(!q.isEmpty()&&count++<450){AccessibilityNodeInfo n=q.removeFirst();try{
                if(isSafeField(n)){if(only!=null){multiple=true;break;}only=AccessibilityNodeInfo.obtain(n);}
                for(int i=0;i<n.getChildCount();i++){AccessibilityNodeInfo child=n.getChild(i);if(child!=null)q.add(child);}
            }finally{n.recycle();}}}finally{while(!q.isEmpty())q.removeFirst().recycle();}
            if(!multiple)field=only;else if(only!=null)only.recycle();
        }
        if(field==null&&kb!=null&&kb.searchFocused(pkg)){
            if(!kb.type(pkg,query,true))return false;
            searchSubmitted=kb.submitSearch(pkg);searchResult=searchSubmitted?"AQEEL keyboard দিয়ে সার্চের লেখা ও Search action পাঠিয়েছি।":"সার্চ লেখা বসিয়েছি।";return true;
        }
        if(field==null)return false;
        try{
            // Click/focus requests an editor; do not write blindly to unrelated controls.
            field.performAction(AccessibilityNodeInfo.ACTION_CLICK);field.performAction(AccessibilityNodeInfo.ACTION_FOCUS);
            Bundle b=new Bundle();b.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,query);
            boolean set=field.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT,b);
            if(!set&&kb!=null&&field.isFocused())set=kb.type(pkg,query,true);
            if(!set){field.performAction(AccessibilityNodeInfo.ACTION_CLICK);return false;}
            if(Build.VERSION.SDK_INT>=30&&field.refresh()&&field.getText()!=null&&query.contentEquals(field.getText())&&field.performAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_IME_ENTER.getId())){
                searchSubmitted=true;searchResult="সার্চের লেখা বসিয়ে Enter দিয়েছি।";return true;
            }
            searchResult="সার্চের লেখা বসিয়েছি। অ্যাপ ফলাফল দেখালে সেটি চলবে; প্রয়োজন হলে Search action চেষ্টা করছি।";
            return true;
        }finally{field.recycle();}
    }
    boolean submitSearch(String pkg,AccessibilityNodeInfo root){
        if(Build.VERSION.SDK_INT>=30){
            AccessibilityNodeInfo f=findSearchField(root);
            if(f!=null)try{if(f.performAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_IME_ENTER.getId()))return true;}finally{f.recycle();}
        }
        AqeelKeyboard kb=AqeelKeyboard.instance;
        if(kb!=null&&kb.submitSearch(pkg))return true;
        if(imeSearch())return true;
        return clickSubmit(root);
    }
    void finishSubmit(String pkg,String query,int token,int attempt){
        if(token!=searchGeneration||instance!=this||!AutomationState.ready(this))return;
        KeyguardManager k=getSystemService(KeyguardManager.class);if(k!=null&&k.isDeviceLocked())return;
        AccessibilityNodeInfo root=actionRoot();boolean match=false;
        if(root!=null)try{
            if(!safeActive(root,pkg))return;
            AccessibilityNodeInfo f=findSearchField(root);if(f==null)f=root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT);
            if(f!=null)try{match=isSafeField(f)&&f.getText()!=null&&query.contentEquals(f.getText());}finally{f.recycle();}
            if(match&&submitSearch(pkg,root)){report("সার্চের লেখা মিলিয়ে Search action পাঠিয়েছি।");return;}
        }finally{root.recycle();}
        if(attempt<4)handler.postDelayed(()->finishSubmit(pkg,query,token,attempt+1),400);
        else if(pkg.equals("com.google.android.youtube"))report(PhoneActions.run(this,Json.obj("action","youtube_search","value",query)));
        else report("সার্চ লেখা বসিয়েছি; অ্যাপের Search বাটন নিশ্চিত করতে পারিনি। প্রয়োজনে Settings → AQEEL Voice Keyboard নির্বাচন করুন।");
    }
    // Android 8–10: where the installed keyboard exposes its visible Search action, invoke it.
    // Never inject arbitrary keys or inspect unrelated keyboard fields.
    boolean clickSubmit(AccessibilityNodeInfo root){
        ArrayDeque<AccessibilityNodeInfo> q=new ArrayDeque<>();q.add(AccessibilityNodeInfo.obtain(root));AccessibilityNodeInfo pick=null;int count=0;boolean multiple=false;
        try{while(!q.isEmpty()&&count++<450){AccessibilityNodeInfo n=q.removeFirst();try{
            String id=String.valueOf(n.getViewIdResourceName()).toLowerCase(Locale.ROOT);
            String desc=String.valueOf(n.getContentDescription()).toLowerCase(Locale.ROOT);
            String label=String.valueOf(n.getText()).toLowerCase(Locale.ROOT);
            if(!n.isEditable()&&n.isVisibleToUser()&&n.isEnabled()&&(n.isClickable()||n.getChildCount()==0)
                &&(id.matches(".*(?:search_go_btn|search_submit|submit_search|search_action|search_go|btn_search).*")||desc.matches("search|submit search|go|সার্চ|অনুসন্ধান")||label.matches("search|সার্চ|অনুসন্ধান"))){
                if(pick!=null){Rect a=new Rect(),b=new Rect();pick.getBoundsInScreen(a);n.getBoundsInScreen(b);if(!TouchTargets.sameCard(a,b)){multiple=true;break;}}else pick=AccessibilityNodeInfo.obtain(n);
            }
            for(int i=0;i<n.getChildCount();i++){AccessibilityNodeInfo c=n.getChild(i);if(c!=null)q.add(c);}
        }finally{n.recycle();}}return !multiple&&pick!=null&&touchVisible(pick);
        }finally{if(pick!=null)pick.recycle();while(!q.isEmpty())q.removeFirst().recycle();}
    }
    boolean imeSearch(){
        List<AccessibilityWindowInfo> windows=getWindows();if(windows==null)return false;
        try{for(AccessibilityWindowInfo w:windows){if(w==null||w.getType()!=AccessibilityWindowInfo.TYPE_INPUT_METHOD)continue;
            AccessibilityNodeInfo r=w.getRoot();if(r==null)continue;
            try{if(clickLabel(r,"search")||clickLabel(r,"সার্চ")||clickLabel(r,"অনুসন্ধান"))return true;}finally{r.recycle();}
        }}finally{for(AccessibilityWindowInfo w:windows)if(w!=null)w.recycle();}
        return false;
    }
    void searchAfterLaunch(String pkg,String query){
        int token=++searchGeneration;handler.postDelayed(()->awaitAppSearch(pkg,query,token,0),600);
    }
    void actionAfterLaunch(String pkg,DirectCommand command){
        int token=++searchGeneration;handler.postDelayed(()->awaitAppAction(pkg,command,token,0),600);
    }
    void awaitAppAction(String pkg,DirectCommand command,int token,int attempt){
        int tracking=command.action.equals("job_prompt")?Integer.parseInt(command.message):0;
        if(tracking>0){ProjectJobs.Job j=ProjectJobs.get(this,tracking);if(j==null||ProjectJobs.terminal(j.status))return;}
        if(token!=searchGeneration||instance!=this||!AutomationState.ready(this)){if(tracking>0)ProjectJobs.update(this,tracking,ProjectJobs.INTERRUPTED,"Command replaced or control disconnected",true);return;}
        KeyguardManager k=getSystemService(KeyguardManager.class);if(k!=null&&k.isDeviceLocked()){if(tracking>0)ProjectJobs.update(this,tracking,ProjectJobs.INTERRUPTED,"Phone locked",true);return;}
        AccessibilityNodeInfo root=actionRoot();boolean same=false,ready=false;
        if(root!=null)try{
            same=safeActive(root,pkg);
            if(same){
                if(command.action.equals("tap"))ready=TouchTargets.exists(root,command.label);
                else if(command.action.equals("prompt")||command.action.equals("job_prompt")){AccessibilityNodeInfo f=promptField(root);if(f!=null){ready=true;f.recycle();}}
                else ready=true;
                if(ready){
                    if(command.action.equals("tap")){int result=TouchTargets.tap(this,root,command.label,false,false);report(result==1?"বস, নির্দিষ্ট অ্যাপে বাটন ট্যাপ করেছি।":result<0?"একাধিক একই নামের বাটন।":"বাটনটি ট্যাপ করতে পারিনি।");}
                    else if(command.action.equals("prompt")||command.action.equals("job_prompt")){
                        int job=command.action.equals("job_prompt")?Integer.parseInt(command.message):0;
                        String result=fillPrompt(root,pkg,command.label,token,job);if(job>0){ProjectJobs.Job j=ProjectJobs.get(this,job);if(j!=null&&ProjectJobs.OPEN.equals(j.status))ProjectJobs.update(this,job,ProjectJobs.FAILED,result,true);}report(result);
                    }
                    else report(execute(command));
                    return;
                }
            }
        }finally{root.recycle();}
        if(attempt<14)handler.postDelayed(()->awaitAppAction(pkg,command,token,attempt+1),400);
        else {if(command.action.equals("job_prompt"))ProjectJobs.update(this,Integer.parseInt(command.message),ProjectJobs.FAILED,"App or prompt input not available",true);report(same?"অ্যাপে নির্দিষ্ট ইনপুট বা বাটন খুঁজে পাইনি।":"অ্যাপটি সামনে খোলা হয়নি।");}
    }
    boolean promptPackage(String pkg){return pkg.equals("com.openai.chatgpt")||pkg.equals("com.google.android.apps.bard");}
    AccessibilityNodeInfo promptField(AccessibilityNodeInfo root){
        ArrayDeque<AccessibilityNodeInfo> q=new ArrayDeque<>();q.add(AccessibilityNodeInfo.obtain(root));AccessibilityNodeInfo field=null;int count=0;boolean many=false;
        try{while(!q.isEmpty()&&count++<450){AccessibilityNodeInfo n=q.removeFirst();try{
            String d=(String.valueOf(n.getHintText())+" "+String.valueOf(n.getContentDescription())+" "+String.valueOf(n.getViewIdResourceName())).toLowerCase(Locale.ROOT);
            if(isSafeField(n)&&!d.matches(".*(?:search|email|login|password|account).*")&&d.matches(".*(?:composer|message|prompt|chat_input|ask anything|ask gemini|ask chatgpt|type a|input_text|input field|আপনার প্রশ্ন|মেসেজ).*")){
                if(field!=null){many=true;break;}field=AccessibilityNodeInfo.obtain(n);
            }
            for(int i=0;i<n.getChildCount();i++){AccessibilityNodeInfo c=n.getChild(i);if(c!=null)q.add(c);}
        }finally{n.recycle();}}}finally{while(!q.isEmpty())q.removeFirst().recycle();}
        if(many&&field!=null){field.recycle();return null;}return field;
    }
    String fillPrompt(AccessibilityNodeInfo root,String pkg,String prompt,int token,int job){
        if(!promptPackage(pkg)||prompt.isEmpty()||prompt.length()>1000)return "এই prompt target সমর্থিত নয়।";
        AccessibilityNodeInfo f=promptField(root);if(f==null)return "Prompt field নিশ্চিত করা যায়নি।";
        try{
            // Refuse overwriting an existing draft unless it is the same exact text.
            if(!f.isShowingHintText()&&f.getText()!=null&&!f.getText().toString().trim().isEmpty()&&!prompt.contentEquals(f.getText()))return "বস, আগে থেকে লেখা prompt আছে। সেটি সরিয়ে আবার বলুন।";
            f.performAction(AccessibilityNodeInfo.ACTION_CLICK);f.performAction(AccessibilityNodeInfo.ACTION_FOCUS);
            Bundle b=new Bundle();b.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,prompt);
            if(!f.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT,b))return "অ্যাপ prompt লেখা গ্রহণ করেনি।";
            int window=root.getWindowId();if(job>0)ProjectJobs.update(this,job,ProjectJobs.ENTERED,"Waiting for exact Send",false);
            handler.postDelayed(()->submitPrompt(pkg,window,prompt,token,0,job),500);
            return "বস, নির্দিষ্ট prompt বসিয়েছি; Send বাটন যাচাই করছি।";
        }finally{f.recycle();}
    }
    void submitPrompt(String pkg,int window,String expected,int token,int attempt,int job){
        if(job>0){ProjectJobs.Job j=ProjectJobs.get(this,job);if(j==null||ProjectJobs.terminal(j.status))return;}
        if(token!=searchGeneration||instance!=this||!AutomationState.ready(this)){if(job>0)ProjectJobs.update(this,job,ProjectJobs.INTERRUPTED,"Command canceled",true);return;}
        KeyguardManager k=getSystemService(KeyguardManager.class);if(k!=null&&k.isDeviceLocked())return;
        AccessibilityNodeInfo root=actionRoot();
        if(root!=null)try{
            if(!safeActive(root,pkg)||root.getWindowId()!=window||!promptPackage(pkg)){if(job>0)ProjectJobs.update(this,job,ProjectJobs.INTERRUPTED,"ChatGPT screen changed before Send",true);return;}
            AccessibilityNodeInfo f=promptField(root);boolean same=false;
            if(f!=null)try{same=f.getText()!=null&&expected.contentEquals(f.getText());}finally{f.recycle();}
            if(same&&TouchTargets.tap(this,root,"send",false,true)==1){
                if(job>0){if(pkg.equals("com.openai.chatgpt")){ProjectJobs.update(this,job,ProjectJobs.SENT,"Prompt Send tapped; waiting for visible response evidence",true);handler.postDelayed(()->observeProject(job,expected,window,0,false),1800);}else ProjectJobs.update(this,job,ProjectJobs.UI_SEND_TAPPED,"Gemini app accepted Send action; response completion unverified",true);}
                report("বস, যাচাই করা prompt-এর Send বাটন চাপা হয়েছে। তৈরি হওয়ার ফলাফল ওই অ্যাপেই দেখুন।");return;}
        }finally{root.recycle();}
        if(attempt<4)handler.postDelayed(()->submitPrompt(pkg,window,expected,token,attempt+1,job),400);
        else {if(job>0)ProjectJobs.update(this,job,ProjectJobs.FAILED,"Exact Send control not found",true);report("Prompt লিখেছি, কিন্তু Send বাটন নিশ্চিত করতে পারিনি; নিজে Send চাপুন।");}
    }
    void observeProject(int id,String expected,int window,int tick,boolean sawRunning){
        ProjectJobs.Job j=ProjectJobs.get(this,id);if(j==null||ProjectJobs.terminal(j.status))return;
        if(tick>=170||instance!=this){ProjectJobs.update(this,id,ProjectJobs.INTERRUPTED,"ChatGPT completion not verified; review app",true);return;}
        boolean running=false,prompt=false,feedback=false;KeyguardManager k=getSystemService(KeyguardManager.class);
        if(AutomationState.ready(this)&&(k==null||!k.isDeviceLocked())){
            AccessibilityNodeInfo root=actionRoot();
            if(root!=null)try{
                if(root.getWindowId()==window&&safeActive(root,"com.openai.chatgpt")){
                    ArrayDeque<AccessibilityNodeInfo> q=new ArrayDeque<>();q.add(AccessibilityNodeInfo.obtain(root));int count=0;
                    try{while(!q.isEmpty()&&count++<500){AccessibilityNodeInfo node=q.removeFirst();try{
                        if(node.isVisibleToUser()&&!node.isEditable()&&!node.isPassword()){
                            String text=TouchTargets.text(node),d=TouchTargets.desc(node),label=(text+" "+d).trim().toLowerCase(Locale.ROOT);
                            if(text.contains(expected)||d.contains(expected))prompt=true;
                            if(label.matches("stop generating|stop response|stop streaming|stop generating stop generating"))running=true;
                            if(label.matches("copy response|good response|bad response|thumbs up|thumbs down"))feedback=true;
                        }
                        for(int i=0;i<node.getChildCount();i++){AccessibilityNodeInfo child=node.getChild(i);if(child!=null)q.add(child);}
                    }finally{node.recycle();}}}finally{while(!q.isEmpty())q.removeFirst().recycle();}
                }
            }finally{root.recycle();}
        }
        if(prompt&&running&&!sawRunning){sawRunning=true;ProjectJobs.update(this,id,ProjectJobs.RUN,"Observed matching prompt and response generation",false);}
        else if(prompt&&sawRunning&&!running&&feedback){ProjectJobs.update(this,id,ProjectJobs.END,"Observed response end; output itself not tested",true);return;}
        final boolean prior=sawRunning;handler.postDelayed(()->observeProject(id,expected,window,tick+1,prior),3000);
    }
    void awaitAppSearch(String pkg,String query,int token,int attempt){
        if(token!=searchGeneration||instance!=this||!AutomationState.ready(this))return;
        KeyguardManager k=getSystemService(KeyguardManager.class);if(k!=null&&k.isDeviceLocked())return;
        AccessibilityNodeInfo root=actionRoot();boolean same=false,available=false;
        if(root!=null)try{
            same=pkg.equals(String.valueOf(root.getPackageName()));
            if(same&&safeActive(root,pkg)){
                ArrayDeque<AccessibilityNodeInfo> q=new ArrayDeque<>();q.add(AccessibilityNodeInfo.obtain(root));int count=0;
                try{while(!q.isEmpty()&&count++<450){AccessibilityNodeInfo n=q.removeFirst();try{
                    if(n.isVisibleToUser()&&n.isEnabled()&&searchLabel(n)){available=true;break;}
                    for(int i=0;i<n.getChildCount();i++){AccessibilityNodeInfo c=n.getChild(i);if(c!=null)q.add(c);}
                }finally{n.recycle();}}}finally{while(!q.isEmpty())q.removeFirst().recycle();}
            }
        }finally{root.recycle();}
        if(same&&(available||attempt>=12)){report(execute(new DirectCommand("search",query)));return;}
        if(attempt<12)handler.postDelayed(()->awaitAppSearch(pkg,query,token,attempt+1),400);
        else report("অ্যাপটি সক্রিয় অবস্থায় পাওয়া যায়নি; সার্চ বন্ধ।");
    }
    void finishSearch(String pkg,String query,int token,int attempt){
        if(token!=searchGeneration||instance!=this||!AutomationState.ready(this))return;
        KeyguardManager k=getSystemService(KeyguardManager.class);if(k!=null&&k.isDeviceLocked())return;
        AccessibilityNodeInfo root=actionRoot();
        if(root!=null)try{
            if(!safeActive(root,pkg)){if(attempt<3){handler.postDelayed(()->finishSearch(pkg,query,token,attempt+1),350);return;}report("স্ক্রিন বদলে যাওয়ায় সার্চ বন্ধ।");return;}
            if(fillSearch(root,query,true)){
                // Android 10: try a unique labelled visible search submission button, not arbitrary coordinates.
                if(!searchSubmitted)handler.postDelayed(()->finishSubmit(pkg,query,token,0),350);
                report(searchResult);return;
            }
        }finally{root.recycle();}
        if(attempt<10)handler.postDelayed(()->finishSearch(pkg,query,token,attempt+1),400);
        else if(pkg.equals("com.google.android.youtube"))report(PhoneActions.run(this,Json.obj("action","youtube_search","value",query)));
        else report("সার্চ বক্স খুললেও লেখার ঘর শনাক্ত করা যায়নি।");
    }
    boolean revealPlayer(AccessibilityNodeInfo root){
        ArrayDeque<AccessibilityNodeInfo> q=new ArrayDeque<>();q.add(AccessibilityNodeInfo.obtain(root));int count=0;
        AccessibilityNodeInfo found=null;Rect screen=new Rect();root.getBoundsInScreen(screen);
        try{
            while(!q.isEmpty()&&count++<450){
                AccessibilityNodeInfo n=q.removeFirst();
                try{
                    String id=String.valueOf(n.getViewIdResourceName()).toLowerCase(Locale.ROOT);
                    Rect r=new Rect();n.getBoundsInScreen(r);
                    if(n.isVisibleToUser()&&n.isEnabled()&&!n.isPassword()&&!n.isEditable()&&id.matches(".*:id/(?:player_view|video_player|video_surface|player_surface|exo_player_view|player_container|surface_view)")&&r.intersect(screen)&&r.width()>screen.width()*.5f&&r.height()>screen.height()*.17f){
                        if(found!=null)return false;found=AccessibilityNodeInfo.obtain(n);
                    }
                    for(int i=0;i<n.getChildCount();i++){AccessibilityNodeInfo ch=n.getChild(i);if(ch!=null)q.add(ch);}
                }finally{n.recycle();}
            }
            if(found==null)return false;
            return touchVisible(found);
        }finally{if(found!=null)found.recycle();while(!q.isEmpty())q.removeFirst().recycle();}
    }
    void retryPlayer(String pkg,boolean play,int token){
        if(token!=searchGeneration||instance!=this||!AutomationState.ready(this))return;
        KeyguardManager k=getSystemService(KeyguardManager.class);if(k!=null&&k.isDeviceLocked())return;
        AccessibilityNodeInfo r=actionRoot();if(r==null)return;
        try{if(!safeActive(r,pkg))return;int result=TouchTargets.tap(this,r,play?"play":"pause",false,false);
            report(result==1?(play?"Play বাটনে ট্যাপ করেছি।":"Pause বাটনে ট্যাপ করেছি।"):"ভিডিও কন্ট্রোল স্পষ্টভাবে শনাক্ত হয়নি।");
        }finally{r.recycle();}
    }
    public void sendAfterLaunch(String pkg,String recipient,String number,String text){
        if(pkg==null)return;
        int token=++searchGeneration;handler.postDelayed(()->finishRecipientSend(pkg,recipient,number,text,token,0),650);
    }
    boolean recipientVisible(AccessibilityNodeInfo root,String recipient,String number){return recipientVisible(root,recipient,number,false);}
    boolean recipientVisible(AccessibilityNodeInfo root,String recipient,String number,boolean titleAllowed){
        Rect screen=new Rect();root.getBoundsInScreen(screen);
        String want=PhoneActions.canonical(recipient),digits=PhoneActions.asciiDigits(number==null?"":number).replaceAll("[^0-9]","");
        if(digits.startsWith("880")&&digits.length()==13)digits="0"+digits.substring(3);
        ArrayDeque<AccessibilityNodeInfo> q=new ArrayDeque<>();q.add(AccessibilityNodeInfo.obtain(root));int count=0;
        try{while(!q.isEmpty()&&count++<450){
            AccessibilityNodeInfo n=q.removeFirst();
            try{
                Rect r=new Rect();n.getBoundsInScreen(r);
                String id=TouchTargets.id(n).toLowerCase(Locale.ROOT);
                if(n.isVisibleToUser()&&!n.isEditable()&&!n.isPassword()&&!r.isEmpty()&&r.top<screen.top+screen.height()*.22&&
                  (id.matches(".*(?:title|contact_name|conversation_contact|toolbar|chat_name|chat_title|username|header|action_bar).*")||r.top<screen.top+screen.height()*.12)){
                    for(String raw:new String[]{TouchTargets.text(n),TouchTargets.desc(n)}){
                        String actual=PhoneActions.canonical(raw),d=PhoneActions.asciiDigits(raw).replaceAll("[^0-9]","");
                        if(d.startsWith("880")&&d.length()==13)d="0"+d.substring(3);
                        if(!digits.isEmpty()&&digits.length()>=7&&digits.equals(d)&&raw.matches("[+0-9০-৯ ()-]+"))return true;
                        // Telegram usernames must be exposed explicitly; a display name is not a username.
                        if(String.valueOf(root.getPackageName()).contains("telegram")){if(raw.trim().equalsIgnoreCase(recipient.startsWith("@")?recipient:"@"+recipient))return true;if(titleAllowed&&!recipient.startsWith("@")&&!want.isEmpty()&&actual.equals(want))return true;}
                        else if(!want.isEmpty()&&want.equals(actual))return true;
                    }
                }
                for(int j=0;j<n.getChildCount();j++){AccessibilityNodeInfo child=n.getChild(j);if(child!=null)q.add(child);}
            }finally{n.recycle();}
        }}finally{while(!q.isEmpty())q.removeFirst().recycle();}
        return false;
    }
    void finishRecipientSend(String pkg,String recipient,String number,String text,int token,int attempt){
        if(token!=searchGeneration||instance!=this||!AutomationState.ready(this)||!new Prefs(this).flag("voice_send"))return;
        KeyguardManager k=getSystemService(KeyguardManager.class);if(k!=null&&k.isDeviceLocked())return;
        AccessibilityNodeInfo root=actionRoot();
        if(root!=null)try{
            if(safeActive(root,pkg)&&recipientVisible(root,recipient,number)){
                AccessibilityNodeInfo field=messageField(root);
                if(field!=null)try{
                    CharSequence existing=field.getText();
                    if(existing!=null&&!field.isShowingHintText()&&text.contentEquals(existing)){
                        if(clickSend(root)){report("যাচাই করা প্রাপকের Send বাটন চাপা হয়েছে।");return;}
                    }else if(existing==null||existing.length()==0||field.isShowingHintText()){
                        Bundle b=new Bundle();b.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,text);
                        field.performAction(AccessibilityNodeInfo.ACTION_FOCUS);
                        if(!field.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT,b)&&AqeelKeyboard.instance!=null)AqeelKeyboard.instance.type(pkg,text,false);
                    }else{report("চ্যাটে অন্য লেখা আছে; সেটি পরিবর্তন বা পাঠানো হয়নি।");return;}
                }finally{field.recycle();}
            }
        }finally{root.recycle();}
        if(attempt<13)handler.postDelayed(()->finishRecipientSend(pkg,recipient,number,text,token,attempt+1),400);
        else report("প্রাপক, লেখা বা Send বাটন নিশ্চিত নয়। কিছু পাঠানো হয়নি; চ্যাট খুলে আবার বলুন।");
    }
    boolean supportedChat(String pkg){return Arrays.asList("com.facebook.orca","com.facebook.mlite","com.whatsapp","com.whatsapp.w4b","org.telegram.messenger","org.telegram.messenger.web","com.google.android.apps.messaging","com.android.mms").contains(pkg)||pkg.equals(android.provider.Telephony.Sms.getDefaultSmsPackage(this));}
    AccessibilityNodeInfo messageField(AccessibilityNodeInfo root){
        ArrayDeque<AccessibilityNodeInfo> q=new ArrayDeque<>();q.add(AccessibilityNodeInfo.obtain(root));int count=0;AccessibilityNodeInfo found=null;boolean many=false;
        try{while(!q.isEmpty()&&count++<450){AccessibilityNodeInfo n=q.removeFirst();try{
            String id=String.valueOf(n.getViewIdResourceName());
            String desc=(id+" "+n.getHintText()+" "+n.getContentDescription()).toLowerCase(Locale.ROOT);
            if(isSafeField(n)&&(id.endsWith(":id/entry")||desc.matches(".*(?:message|compose|chat_input|input_field|edit_text|broadcast|write a message|মেসেজ|বার্তা|প্রচার).*"))&&!desc.contains("search")&&!desc.contains("recipient")){
                if(found!=null){many=true;break;}found=AccessibilityNodeInfo.obtain(n);
            }
            for(int i=0;i<n.getChildCount();i++){AccessibilityNodeInfo c=n.getChild(i);if(c!=null)q.add(c);}
        }finally{n.recycle();}}}finally{while(!q.isEmpty())q.removeFirst().recycle();}
        if(many&&found!=null){found.recycle();return null;}
        return found;
    }
    boolean channelComposer(AccessibilityNodeInfo root){
        String pkg=String.valueOf(root.getPackageName());if(!pkg.contains("telegram"))return false;
        AccessibilityNodeInfo f=messageField(root);if(f==null)return false;
        try{String d=(TouchTargets.id(f)+" "+f.getHintText()+" "+f.getContentDescription()).toLowerCase(Locale.ROOT);return d.matches(".*(?:broadcast|channel_post|post_message|broadcast_message|প্রচার|চ্যানেল পোস্ট).*");}finally{f.recycle();}
    }
    boolean clickPost(AccessibilityNodeInfo root){
        if(!channelComposer(root))return false;
        if(clickSend(root))return true;
        ArrayDeque<AccessibilityNodeInfo> q=new ArrayDeque<>();q.add(AccessibilityNodeInfo.obtain(root));AccessibilityNodeInfo candidate=null;int count=0;
        try{while(!q.isEmpty()&&count++<500){AccessibilityNodeInfo n=q.removeFirst();try{
            if(n.isVisibleToUser()&&n.isEnabled()&&!n.isEditable()&&!n.isPassword()&&(TouchTargets.text(n).matches("(?i)post|publish|পোস্ট|প্রকাশ করুন")||TouchTargets.desc(n).matches("(?i)post|publish|post message|publish post|পোস্ট|প্রকাশ করুন"))){if(candidate!=null)return false;candidate=AccessibilityNodeInfo.obtain(n);}
            for(int i=0;i<n.getChildCount();i++){AccessibilityNodeInfo c=n.getChild(i);if(c!=null)q.add(c);}
        }finally{n.recycle();}}return candidate!=null&&touchVisible(candidate);
        }finally{if(candidate!=null)candidate.recycle();while(!q.isEmpty())q.removeFirst().recycle();}
    }
    boolean clickSend(AccessibilityNodeInfo root){
        ArrayDeque<AccessibilityNodeInfo> q=new ArrayDeque<>();q.add(AccessibilityNodeInfo.obtain(root));int count=0;AccessibilityNodeInfo found=null;boolean many=false;
        try{while(!q.isEmpty()&&count++<450){AccessibilityNodeInfo n=q.removeFirst();try{
            String label=String.valueOf(n.getText()).toLowerCase(Locale.ROOT),desc=String.valueOf(n.getContentDescription()).toLowerCase(Locale.ROOT),id=String.valueOf(n.getViewIdResourceName());
            if(!n.isEditable()&&!n.isPassword()&&n.isVisibleToUser()&&n.isEnabled()&&(n.isClickable()||n.getChildCount()==0)
                &&(id.equals("com.whatsapp:id/send")||id.equals("com.whatsapp.w4b:id/send")||label.matches("send|send message|পাঠান|পাঠাও")||desc.matches("send|send message|পাঠান|পাঠাও|মেসেজ পাঠান")||id.matches(".*:id/(?:send|send_button|send_message_button|compose_send_button|send_btn|send_message|send_icon|sendButton)"))){
                if(found!=null){Rect a=new Rect(),b=new Rect();found.getBoundsInScreen(a);n.getBoundsInScreen(b);if(!TouchTargets.sameCard(a,b)){many=true;break;}}else found=AccessibilityNodeInfo.obtain(n);
            }
            for(int i=0;i<n.getChildCount();i++){AccessibilityNodeInfo c=n.getChild(i);if(c!=null)q.add(c);}
        }finally{n.recycle();}}
            if(!many&&found!=null){
                if(touchVisible(found))return true;
                Rect r=new Rect();found.getBoundsInScreen(r);
                if(r.width()>0&&r.height()>0){
                    android.graphics.Path p=new android.graphics.Path();p.moveTo(r.centerX(),r.centerY());
                    return dispatchGesture(new android.accessibilityservice.GestureDescription.Builder().addStroke(new android.accessibilityservice.GestureDescription.StrokeDescription(p,0,60)).build(),null,null);
                }
            }
            return false;
        }finally{if(found!=null)found.recycle();while(!q.isEmpty())q.removeFirst().recycle();}
    }
    void sendVerified(String pkg,int window,String expected,int token,int attempt){
        if(token!=searchGeneration||instance!=this||!AutomationState.ready(this)||!new Prefs(this).flag("voice_send"))return;
        KeyguardManager k=getSystemService(KeyguardManager.class);if(k!=null&&k.isDeviceLocked())return;
        AccessibilityNodeInfo root=actionRoot();boolean matched=false;
        if(root!=null)try{
            if(!safeActive(root,pkg)||root.getWindowId()!=window){report("চ্যাট বদলেছে। কিছু পাঠানো হয়নি।");return;}
            AccessibilityNodeInfo f=messageField(root);
            if(f!=null)try{matched=f.getText()!=null&&expected.contentEquals(f.getText())&&!f.isShowingHintText();}finally{f.recycle();}
            if(matched&&clickSend(root)){report("নির্দিষ্ট লেখার Send বাটন চাপা হয়েছে।");return;}
        }finally{root.recycle();}
        if(attempt<3)handler.postDelayed(()->sendVerified(pkg,window,expected,token,attempt+1),300);else report("লেখা বা Send বাটন নিশ্চিত নয়। কিছু পাঠানো হয়নি।");
    }
    boolean clickLabel(AccessibilityNodeInfo root,String label){
        ArrayDeque<AccessibilityNodeInfo> q=new ArrayDeque<>();q.add(AccessibilityNodeInfo.obtain(root));int count=0;
        try{while(!q.isEmpty()&&count++<450){AccessibilityNodeInfo n=q.removeFirst();try{
            if(!n.isPassword()&&n.isVisibleToUser()&&n.isEnabled()&&(n.isClickable()||n.getChildCount()==0)&&(label.equalsIgnoreCase(String.valueOf(n.getText()))||label.equalsIgnoreCase(String.valueOf(n.getContentDescription()))||String.valueOf(n.getViewIdResourceName()).endsWith(":id/"+label)))
                return touchVisible(n);
            for(int i=0;i<n.getChildCount();i++){AccessibilityNodeInfo c=n.getChild(i);if(c!=null)q.add(c);}
        }finally{n.recycle();}}}finally{while(!q.isEmpty())q.removeFirst().recycle();}return false;
    }
    boolean scrollNode(AccessibilityNodeInfo root,int action){
        ArrayDeque<AccessibilityNodeInfo> q=new ArrayDeque<>();q.add(AccessibilityNodeInfo.obtain(root));int count=0;
        try{while(!q.isEmpty()&&count++<450){AccessibilityNodeInfo n=q.removeFirst();try{
            if(n.isVisibleToUser()&&n.isScrollable()){
                int vertical=action==AccessibilityNodeInfo.ACTION_SCROLL_FORWARD?AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_DOWN.getId():AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_UP.getId();
                for(AccessibilityNodeInfo.AccessibilityAction offered:n.getActionList())if(offered.getId()==vertical&&n.performAction(vertical))return true;
                Rect p=new Rect();n.getBoundsInScreen(p);
                if(p.height()>getResources().getDisplayMetrics().heightPixels*.30f&&p.height()>p.width()*.55f&&n.performAction(action))return true;
            }
            for(int i=0;i<n.getChildCount();i++){AccessibilityNodeInfo c=n.getChild(i);if(c!=null)q.add(c);}
        }finally{n.recycle();}}}finally{while(!q.isEmpty())q.removeFirst().recycle();}return false;
    }
}
