package com.cybertitanium.myra;
import android.Manifest;
import android.app.*;
import android.app.role.RoleManager;
import android.view.inputmethod.InputMethodManager;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.service.voice.VoiceInteractionService;
import android.text.InputType;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.*;
public final class SettingsActivity extends Activity {
    Ui ui;Prefs prefs;
    LiveClient apiProbe; TextView apiResult;
    EditText key,model,voice,language,memory,busyReply,busyAllow;TextView wakeFile,assistStatus,busyStatus,controlStatus;
    Switch autoStart,autoWake,greeting,checkin,phone,direct,call,send,online,proactive,greetArm; EditText checkinMinutes;
    TextView wakeButton;ProgressBar wakeProgress;
    final Handler refreshHandler=new Handler(Looper.getMainLooper());
    final Runnable refreshWake=new Runnable(){public void run(){if(isDestroyed())return;refreshModel();refreshHandler.postDelayed(this,400);}};
    final int PERMISSIONS=20,CONTACT_CALL=21;
    @Override public void onCreate(Bundle b){
        super.onCreate(b);ui=new Ui(this);prefs=new Prefs(this);AutomationState.initialize(this);getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        Ui.applyEdgeToEdge(this,ui.theme);getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        // Do not stream microphone or screen while editing credentials.
        MyraService service=MyraService.instance;if(service!=null)service.stopAll();
        build();
    }
    int dp(int n){return ui.dp(n);}
    void build(){
        ThemeTokens t=ui.theme;
        LinearLayout page=ui.vertical();page.setBackground(ui.gradient(new int[]{t.background,t.bgMid,t.bgBottom},0,0));page.setPadding(dp(16),dp(12),dp(16),dp(12));setContentView(page);
        if(Build.VERSION.SDK_INT>=30)page.setOnApplyWindowInsetsListener((v,insets)->{android.graphics.Insets b=insets.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout()),ime=insets.getInsets(WindowInsets.Type.ime());v.setPadding(dp(16)+b.left,dp(12)+b.top,dp(16)+b.right,dp(12)+Math.max(b.bottom,ime.bottom));return insets;});
        LinearLayout top=ui.row();Ui.Icon back=ui.glyph("back",t.textPrimary,()->finish());back.setBackground(ui.colorfulGlassCard(18,0));top.addView(back,new LinearLayout.LayoutParams(dp(48),dp(48)));
        LinearLayout name=ui.vertical();name.setPadding(dp(12),0,0,0);TextView tit=ui.text("AQEEL Settings",22,t.textPrimary);tit.setTypeface(Typeface.create("sans-serif-medium",0));name.addView(tit);ui.gap(name,3);name.addView(ui.text("Personalize your assistant",12,t.textSecondary));top.addView(name,new LinearLayout.LayoutParams(0,-2,1));page.addView(top);ui.gap(page,12);
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.setVerticalScrollBarEnabled(false);page.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));LinearLayout content=ui.vertical();scroll.addView(content,new ScrollView.LayoutParams(-1,-2));
        LinearLayout setup=section(content,"Phone control connection","Required once for scrolling, search and touch in other apps.");
        controlStatus=ui.text(AutomationState.status(this),13,t.accentBlue);setup.addView(controlStatus);ui.gap(setup,8);
        setup.addView(ui.pill("Connect Android Accessibility",()->{prefs.set("phone_actions",true);prefs.set("direct_touch",true);if(phone!=null)phone.setChecked(true);if(direct!=null)direct.setChecked(true);new AlertDialog.Builder(this).setTitle("Enable AQEEL Direct Commands").setMessage("Android Accessibility settings-এ AQEEL Direct Commands চালু করুন। শুধু আপনার স্পষ্ট নির্দেশে টাচ/স্ক্রল করা হবে।").setPositiveButton("Open settings",(d,w)->AutomationState.open(this)).setNegativeButton("Cancel",null).show();}));
        setup.addView(ui.pill("Run real control check",()->startActivity(new Intent(this,AutomationTestActivity.class))));
        LinearLayout bg=section(content,"Background access","Opt-in app notifications, Gmail alerts and real queued API projects.");
        bg.addView(ui.pill("Open background access & projects",()->startActivity(new Intent(this,BackgroundCenter.class))));
        LinearLayout api=section(content,"Voice intelligence","Gemini Live · Native audio");
        key=field(api,"GEMINI API KEY",prefs.secret("gemini"),"Paste your personal API key",true);
        api.addView(ui.pill("Get API key ↗",()->link("https://aistudio.google.com/apikey")));
        ui.gap(api,12);model=field(api,"LIVE MODEL",prefs.get("model","gemini-live-1"),"gemini-live-1",false);
        voice=field(api,"VOICE",prefs.get("voice","Kore"),"Kore / Aoede / Zephyr",false);
        language=field(api,"LANGUAGE",prefs.get("language","bn"),"bn",false);
        apiResult=ui.text(prefs.get("last_api_error","Test the connection and an actual native audio response."),13,Ui.BLUE);api.addView(apiResult);
        api.addView(ui.pill("Test API & native voice",this::testApi));
        api.addView(ui.pill("Test voice in Google AI Studio",()->link("https://aistudio.google.com/live")));
        ui.gap(api,8);online=switcher(api,"Live online search","Uses Gemini Google Search; quota applies.","online_search",true);

        LinearLayout wakeCard=section(content,"Always available","Wake word & personal check-ins");
        autoStart=switcher(wakeCard,"Speak when AQEEL opens","Starts a voice session after permission setup.","auto_start",true);
        autoWake=switcher(wakeCard,"Listen for “Aqeel” / “Hey Aqeel”","Returns to local wake detection; preserves a command spoken with the wake name.","auto_wake",true);
        switcher(wakeCard,"Re-arm after phone restart","Optional. Android 8–10: tries auto-arm; newer Android: tap activation notification.","boot_wake",false);
        wakeFile=ui.text(WakeModel.status(this),13,Ui.BLUE);wakeCard.addView(wakeFile);ui.gap(wakeCard,8);
        wakeProgress=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);wakeProgress.setMax(100);wakeProgress.setProgressTintList(android.content.res.ColorStateList.valueOf(Ui.BLUE));wakeCard.addView(wakeProgress,new LinearLayout.LayoutParams(-1,dp(8)));ui.gap(wakeCard,10);
        wakeButton=ui.pill("Install included offline wake model",this::downloadWake);wakeCard.addView(wakeButton);ui.gap(wakeCard,8);
        wakeCard.addView(ui.text("Wake model is already included in this APK (~40 MB). It only needs to be unpacked once; no company email, no Picovoice API key. Bengali conversation still uses Gemini Live online.",12,Ui.MUTED));
        ui.gap(wakeCard,15);
        ui.gap(wakeCard,6);wakeCard.addView(ui.pill("Android battery optimization settings",()->{try{startActivity(new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS));}catch(Exception e){startActivity(new Intent(Settings.ACTION_SETTINGS));}}));
        ui.gap(wakeCard,11);greeting=switcher(wakeCard,"Greet when you unlock","Assalamu Alaikum, Boss.","greet_unlock",true);
        checkin=switcher(wakeCard,"Proactive work check-ins","At the selected interval while armed and unlocked.","checkin",true);
        greetArm=switcher(wakeCard,"Speak first when activated","Greets and asks what work is needed.","greet_on_arm",true);
        checkinMinutes=field(wakeCard,"CHECK-IN INTERVAL · MINUTES",prefs.get("checkin_minutes","5"),"5–60",false);checkinMinutes.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);

        LinearLayout device=section(content,"Phone control","One-time setup, no per-action approval dialog for ordinary tasks");
        assistStatus=ui.text("Default assistant",13,Ui.BLUE);device.addView(assistStatus);ui.gap(device,6);
        device.addView(ui.pill("Choose AQEEL as default assistant",this::chooseDefault));ui.gap(device,10);
        phone=switcher(device,"Direct app commands","Open apps, search, adjust volume, set tasks.","phone_actions",true);
        direct=switcher(device,"Direct screen commands","Explicit voice/typed scroll, navigation, safe text fields.","direct_touch",true);
        device.addView(ui.pill("Installed apps & voice aliases",this::showInstalledApps));
        ui.gap(device,10);
        device.addView(ui.pill("Enable Android Accessibility",()->new AlertDialog.Builder(this).setTitle("Direct voice control").setMessage("AQEEL uses Accessibility only for the exact action you request in supported apps. It cannot unlock the phone, read passwords or grant permissions. You can turn this off in Android settings.").setPositiveButton("Open settings",(d,w)->startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))).setNegativeButton("Cancel",null).show()));
        ui.gap(device,10);call=switcher(device,"Direct phone calls","Explicit contact or phone number; no ambiguous matches.","direct_call",false);
        send=switcher(device,"Explicit chat voice send","Direct SMS to a unique number with permission; verified Send in supported visible chats.","voice_send",false);
        device.addView(ui.pill("Grant contacts, calls & SMS permission",()->requestPermissions(new String[]{Manifest.permission.READ_CONTACTS,Manifest.permission.CALL_PHONE,Manifest.permission.READ_PHONE_STATE,Manifest.permission.ANSWER_PHONE_CALLS,Manifest.permission.SEND_SMS},CONTACT_CALL)));
        ui.gap(device,8);device.addView(ui.pill("Grant microphone and notification",this::requestBasic));
        LinearLayout media=section(content,"Video control","Optional media-session access for Play/Pause and end-of-video Auto next.");
        media.addView(ui.pill("Media playback access",()->new AlertDialog.Builder(this).setTitle("Media playback access").setMessage("Android grants notification access for media sessions. Notification previews are processed locally only for apps you individually opt in to under Background access. Some apps do not publish playback timing. You can revoke access anytime.").setPositiveButton("Open Android settings",(d,w)->startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))).setNegativeButton("Cancel",null).show()));
        media.addView(ui.text("Say: প্রথম ভিডিও প্লে করো · ভিডিও শেষ হলে পরের ভিডিও চালাও · প্রতি ৩০ সেকেন্ডে পরের ভিডিও চালাও · Auto scroll বন্ধ করো.",12,Ui.MUTED));
        LinearLayout keyboard=section(content,"Search & typing","Optional keyboard engine for Android 10 and newer.");
        keyboard.addView(ui.pill("Enable AQEEL Voice Keyboard",()->startActivity(new Intent(Settings.ACTION_INPUT_METHOD_SETTINGS))));
        keyboard.addView(ui.pill("Select keyboard",()->getSystemService(InputMethodManager.class).showInputMethodPicker()));
        ui.gap(keyboard,8);keyboard.addView(ui.text("Use your usual keyboard if you prefer. AQEEL Voice Keyboard uses Android's InputConnection for explicit Search and Type commands; it does not read or store typed content.",12,Ui.MUTED));

        LinearLayout calls=section(content,"Call Assistant","Say কল রিসিভ করো to answer a ringing SIM call with permission. Android does not permit AQEEL to speak into SIM calls. Busy Mode can silence a call.");
        busyStatus=ui.text(BusyMode.summary(this),13,Ui.BLUE);calls.addView(busyStatus);ui.gap(calls,8);
        calls.addView(ui.pill("Choose AQEEL as call screening app",this::chooseCallRole));ui.gap(calls,8);
        busyReply=field(calls,"BUSY SMS DRAFT",prefs.get("busy_reply",BusyMode.DEFAULT_REPLY),"Your reply",false);
        busyAllow=field(calls,"NUMBERS THAT SHOULD ALWAYS RING",prefs.get("busy_allow",""),"Comma-separated full numbers, include country code",false);
        calls.addView(ui.pill("Enable Busy Mode · 30 min",()->{saveBusy();toast(BusyMode.enable(this,30));busyStatus.setText(BusyMode.summary(this));}));
        calls.addView(ui.pill("Enable Busy Mode · 60 min",()->{saveBusy();toast(BusyMode.enable(this,60));busyStatus.setText(BusyMode.summary(this));}));
        calls.addView(ui.pill("Turn off Busy Mode",()->{toast(BusyMode.disable(this));busyStatus.setText(BusyMode.summary(this));}));
        ui.gap(calls,8);calls.addView(ui.text("Hidden/invalid numbers, emergency numbers and repeat callers ring normally. No SIM audio is recorded; no message is sent automatically.",12,Ui.MUTED));
        LinearLayout personality=section(content,"Your AQEEL AI","Personal preferences and visual help");
        memory=field(personality,"ABOUT YOU",prefs.get("memory",""),"Work preferences (no private secrets)",false);memory.setSingleLine(false);memory.setMinLines(2);
        personality.addView(ui.text("Proactive voice: use the unlock greeting and check-in controls above.",12,Ui.MUTED));
        TextView p=ui.text("Camera and screen sharing require your explicit permission. Secure Android screens remain protected. API keys are stored using Android Keystore. Free usage limits and device background restrictions apply.",12,Ui.MUTED);p.setLineSpacing(dp(3),1);personality.addView(p);
        ui.gap(content,12);
        TextView save=ui.text("Save & activate AQEEL AI",15,ui.theme.saveText);save.setTypeface(Typeface.create("sans-serif-medium",Typeface.BOLD));save.setGravity(Gravity.CENTER);save.setBackground(ui.gradient(new int[]{ui.theme.saveGradStart,ui.theme.saveGradEnd},18,ui.theme.border));save.setOnClickListener(v->save());save.setClickable(true);ui.gap(page,10);page.addView(save,new LinearLayout.LayoutParams(-1,dp(52)));
        page.setFocusableInTouchMode(true);page.requestFocus();
    }
    LinearLayout section(LinearLayout parent,String title,String desc){
        ThemeTokens t=ui.theme;LinearLayout l=ui.vertical();l.setPadding(dp(14),dp(14),dp(14),dp(14));l.setBackground(ui.colorfulGlassCard(20,0));parent.addView(l,new LinearLayout.LayoutParams(-1,-2));ui.gap(parent,12);
        TextView h=ui.text(title,17,t.textPrimary);h.setTypeface(Typeface.create("sans-serif-medium",0));l.addView(h);ui.gap(l,4);TextView hint=ui.text(desc,12,t.textSecondary);hint.setLineSpacing(dp(2),1);l.addView(hint);ui.gap(l,12);return l;
    }
    EditText field(LinearLayout p,String label,String val,String hint,boolean secret){
        ThemeTokens t=ui.theme;TextView title=ui.text(label,10.5f,t.textMuted);title.setLetterSpacing(.08f);p.addView(title);ui.gap(p,5);EditText e=new EditText(this);e.setSingleLine(true);e.setTextSize(14);e.setTextColor(t.textPrimary);e.setHintTextColor(t.textMuted);e.setHint(hint);e.setPadding(dp(12),dp(10),dp(12),dp(10));e.setBackground(ui.glassDetailRow(14));e.setInputType(secret?InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD:InputType.TYPE_CLASS_TEXT);e.setText(val);p.addView(e,new LinearLayout.LayoutParams(-1,-2));ui.gap(p,10);return e;
    }
    Switch switcher(LinearLayout p,String title,String desc,String key,boolean def){
        ThemeTokens t=ui.theme;LinearLayout r=ui.row();r.setBackground(ui.glassDetailRow(14));r.setPadding(dp(12),ui.dp(8),ui.dp(10),ui.dp(8));LinearLayout text=ui.vertical();TextView tv=ui.text(title,14,t.textPrimary);text.addView(tv);ui.gap(text,3);TextView d=ui.text(desc,11.5f,t.textMuted);d.setLineSpacing(dp(2),1);text.addView(d);r.addView(text,new LinearLayout.LayoutParams(0,-2,1));Switch s=new Switch(this);s.setChecked(prefs.p.getBoolean(key,def));s.setOnCheckedChangeListener((b,on)->prefs.set(key,on));r.addView(s,new LinearLayout.LayoutParams(dp(55),-2));p.addView(r);ui.gap(p,8);return s;
    }
    void chooseDefault(){
        try{startActivity(new Intent(Settings.ACTION_VOICE_INPUT_SETTINGS));}catch(Exception e){try{startActivity(new Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS));}catch(Exception e2){startActivity(new Intent(Settings.ACTION_SETTINGS));}}
    }
    void chooseCallRole(){
        if(Build.VERSION.SDK_INT<29){toast("Call screening role needs Android 10 or newer.");return;}
        RoleManager r=getSystemService(RoleManager.class);
        if(r==null||!r.isRoleAvailable(RoleManager.ROLE_CALL_SCREENING)){toast("Call screening is unavailable on this phone.");return;}
        if(r.isRoleHeld(RoleManager.ROLE_CALL_SCREENING)){toast("AQEEL AI is already selected.");return;}
        try{startActivityForResult(r.createRequestRoleIntent(RoleManager.ROLE_CALL_SCREENING),23);}catch(Exception e){toast("Android could not open the role prompt.");}
    }
    void saveBusy(){if(busyReply!=null){String r=busyReply.getText().toString().trim();prefs.set("busy_reply",r.isEmpty()?BusyMode.DEFAULT_REPLY:r.substring(0,Math.min(500,r.length())));prefs.set("busy_allow",busyAllow.getText().toString().trim());}}
    void requestBasic(){ArrayList<String> a=new ArrayList<>();a.add(Manifest.permission.RECORD_AUDIO);if(Build.VERSION.SDK_INT>=33)a.add(Manifest.permission.POST_NOTIFICATIONS);requestPermissions(a.toArray(new String[0]),PERMISSIONS);}
    void link(String u){try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(u)));}catch(Exception e){toast("No browser available.");}}
    void toast(String s){Toast.makeText(this,s,Toast.LENGTH_LONG).show();}
    void testApi(){
        String k=key.getText().toString().trim(),m=model.getText().toString().trim(),v=voice.getText().toString().trim();
        if(k.isEmpty()||!m.matches("(?:models/)?[a-zA-Z0-9._-]{3,100}")||!v.matches("[A-Za-z0-9_-]{2,80}")){apiResult.setText("Enter a valid key, Live model and voice.");return;}
        if(apiProbe!=null)apiProbe.close();
        apiResult.setText("Connecting to Google · waiting for real audio…");
        final LiveClient[] probe=new LiveClient[1];
        probe[0]=new LiveClient(new LiveClient.Listener(){
            boolean active(){return apiProbe==probe[0]&&!isFinishing();}
            public void onReady(){if(active()){apiResult.setText("Connected · testing Bengali audio…");probe[0].text("আসসালামু আলাইকুম। শুধু বলুন: আকিল প্রস্তুত।");}}
            public void onState(String state){if(!active())return; if(state.equals("Audio verified")){
                String result="✓ Gemini returned native audio · "+probe[0].effectiveModel();
                apiResult.setText(result);prefs.set("last_api_error","");prefs.set("last_api_test",result);
                model.setText(probe[0].effectiveModel().replaceFirst("^models/",""));probe[0].close();apiProbe=null;
            }else apiResult.setText(state);}
            public void onError(String error){if(active()){apiResult.setText(error);prefs.set("last_api_error",error);apiProbe=null;}}
            public void onInput(String t,boolean f){}public void onOutput(String t){}public void onTurn(){}public void onInterrupted(){}
            public void onTool(org.json.JSONObject c){}public void onCancel(org.json.JSONArray a){}
        });
        apiProbe=probe[0];apiProbe.testOnly();apiProbe.connect(k,m,v,"bn","Speak naturally in Bangladeshi Bengali.",false,false,null);
        refreshHandler.postDelayed(()->{if(apiProbe==probe[0]){apiProbe.close();apiProbe=null;apiResult.setText("No native audio received before timeout. Check Live quota and model access.");}},65000);
    }
    void save(){
        String m=model.getText().toString().trim(),v=voice.getText().toString().trim(),l=language.getText().toString().trim(),k=key.getText().toString().trim();
        
        if(!m.matches("(?:models/)?[a-zA-Z0-9._-]{3,100}")||!v.matches("[A-Za-z0-9_-]{2,80}")||!l.matches("[A-Za-z]{2,3}(-[A-Za-z0-9]{2,8}){0,3}")){toast("Check Gemini API key, model, voice and language.");return;}
        try{if(!k.isEmpty())prefs.secret("gemini",k);prefs.secret("wake_secret","");}catch(Exception e){toast("Could not securely save credentials.");return;}
        prefs.set("model",m.replaceFirst("^models/",""));prefs.set("voice",v);prefs.set("language",l);prefs.set("memory",memory.getText().toString());
        prefs.set("online_search",online.isChecked());prefs.set("auto_start",autoStart.isChecked());prefs.set("auto_wake",autoWake.isChecked());prefs.set("greet_unlock",greeting.isChecked());prefs.set("checkin",checkin.isChecked());prefs.set("greet_on_arm",greetArm.isChecked());try{prefs.set("checkin_minutes",String.valueOf(Math.max(5,Math.min(60,Integer.parseInt(checkinMinutes.getText().toString())))));}catch(Exception ignored){prefs.set("checkin_minutes","5");}prefs.set("phone_actions",phone.isChecked());prefs.set("direct_touch",direct.isChecked());prefs.set("direct_call",call.isChecked());prefs.set("voice_send",send.isChecked());prefs.set("proactive",false);prefs.set("manual_pause",false);
        saveBusy();toast("AQEEL AI settings saved.");finish();
    }
    @Override protected void onResume(){super.onResume();refreshHandler.removeCallbacks(refreshWake);refreshHandler.post(refreshWake);if(controlStatus!=null){controlStatus.setText(AutomationState.status(this));controlStatus.setTextColor(AutomationState.ready(this)?0xFF8BE6C1:Ui.BLUE);}if(busyStatus!=null)busyStatus.setText(BusyMode.summary(this));if(assistStatus!=null){boolean active=VoiceInteractionService.isActiveService(this,new ComponentName(this,AssistantService.class));assistStatus.setText(active?"● AQEEL AI is your default assistant":"○ Select AQEEL AI in Android default assistant settings");}}
    @Override protected void onPause(){refreshHandler.removeCallbacks(refreshWake);super.onPause();}
    @Override protected void onDestroy(){refreshHandler.removeCallbacksAndMessages(null);if(apiProbe!=null)apiProbe.close();super.onDestroy();}
    void refreshModel(){
        if(wakeFile==null)return;
        boolean ready=WakeModel.ready(this),running=WakeModel.installing();String status=WakeModel.status(this);
        wakeFile.setText(status);wakeFile.setTextColor(ready?0xFF8BE6C1:status.startsWith("Install failed")?0xFFFFB4A5:Ui.BLUE);
        wakeButton.setText(ready?"Verify installed offline model":running?"Installing… tap for status":"Install / retry offline wake model");
        wakeProgress.setIndeterminate(running&&!status.matches(".*[0-9]+%.*"));int n=ready?100:0;
        java.util.regex.Matcher m=java.util.regex.Pattern.compile("([0-9]{1,3})%").matcher(status);if(m.find())n=Integer.parseInt(m.group(1));
        wakeProgress.setProgress(n);
    }
    void downloadWake(){
        if(WakeModel.ready(this)){toast("Offline wake model is installed and verified. Save & activate AQEEL AI.");refreshModel();return;}
        if(WakeModel.installing()){toast(WakeModel.status(this));return;}
        WakeModel.begin(this);refreshModel();
    }
    void showInstalledApps(){
        java.util.List<android.content.pm.ResolveInfo> apps=getPackageManager().queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER),0);
        java.util.TreeMap<String,String> listed=new java.util.TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        for(android.content.pm.ResolveInfo r:apps){String label=r.loadLabel(getPackageManager()).toString();String pkg=r.activityInfo.packageName;listed.put(label+"  ·  "+pkg,pkg);}
        if(listed.isEmpty()){toast("Android returned no launchable apps.");return;}
        String[] labels=listed.keySet().toArray(new String[0]);
        new AlertDialog.Builder(this).setTitle("Installed apps · "+labels.length).setItems(labels,(d,i)->{
            String pkg=listed.get(labels[i]);EditText alias=new EditText(this);alias.setSingleLine(true);alias.setHint("বাংলা বা English voice name");alias.setText(prefs.get("app_alias:"+pkg,""));
            new AlertDialog.Builder(this).setTitle("Voice alias").setMessage(labels[i]).setView(alias)
                .setPositiveButton("Save",(dialog,which)->{prefs.set("app_alias:"+pkg,alias.getText().toString().trim());toast("Voice alias saved.");})
                .setNegativeButton("Cancel",null).show();
        }).setNegativeButton("Close",null).show();
    }
}
