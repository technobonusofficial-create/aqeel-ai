package com.cybertitanium.myra;
import android.app.*;
import android.content.*;
import android.graphics.Typeface;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import java.util.*;
/** Premium settings card and private project results; no blanket access switch. */
public final class BackgroundCenter extends Activity {
    Ui ui;Prefs prefs;LinearLayout page,content; TextView access; final Handler h=new Handler(Looper.getMainLooper());
    @Override public void onCreate(Bundle state){super.onCreate(state);ui=new Ui(this);prefs=new Prefs(this);getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);Ui.applyEdgeToEdge(this,ui.theme);build();}
    @Override protected void onResume(){super.onResume();ui.refreshTheme();Ui.applyEdgeToEdge(this,ui.theme);build();}
    LinearLayout card(String title,String subtitle){ThemeTokens t=ui.theme;LinearLayout c=ui.vertical();c.setPadding(ui.dp(14),ui.dp(14),ui.dp(14),ui.dp(14));c.setBackground(ui.colorfulGlassCard(20,1));content.addView(c,new LinearLayout.LayoutParams(-1,-2));ui.gap(content,12);TextView h=ui.text(title,17,t.textPrimary);h.setTypeface(Typeface.create("sans-serif-medium",0));c.addView(h);ui.gap(c,4);c.addView(ui.text(subtitle,12,t.textSecondary));ui.gap(c,12);return c;}
    void build(){
        ThemeTokens t=ui.theme;
        FrameLayout root=new FrameLayout(this);root.setBackground(ui.gradient(new int[]{t.background,t.bgMid,t.bgBottom},0,0));
        page=ui.vertical();page.setPadding(ui.dp(16),ui.dp(14),ui.dp(16),ui.dp(14));root.addView(page,new FrameLayout.LayoutParams(-1,-1));setContentView(root);
        if(Build.VERSION.SDK_INT>=30)page.setOnApplyWindowInsetsListener((v,insets)->{android.graphics.Insets i=insets.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());v.setPadding(ui.dp(16)+i.left,ui.dp(14)+i.top,ui.dp(16)+i.right,ui.dp(14)+i.bottom);return insets;});
        LinearLayout top=ui.row();Ui.Icon back=ui.glyph("back",t.textPrimary,this::finish);back.setBackground(ui.colorfulGlassCard(16,0));top.addView(back,new LinearLayout.LayoutParams(ui.dp(48),ui.dp(48)));TextView title=ui.text("Background access",22,t.textPrimary);title.setTypeface(Typeface.create("sans-serif-medium",0));title.setPadding(ui.dp(12),0,0,0);top.addView(title,new LinearLayout.LayoutParams(0,-2,1));page.addView(top);ui.gap(page,12);
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.setVerticalScrollBarEnabled(false);page.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));content=ui.vertical();scroll.addView(content);
        LinearLayout permission=card("App notification access","Android grants notification access once. AQEEL reads only opted-in apps; current notifications are not the whole inbox or hidden screens.");
        access=ui.text(MediaAccess.granted(this)&&NoticeHub.connected?"● Connected":"○ Not connected",13.5f,MediaAccess.granted(this)&&NoticeHub.connected?t.success:t.accentBlue);permission.addView(access);ui.gap(permission,8);
        permission.addView(ui.pill("Open Android notification settings",()->startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))));
        ui.gap(permission,8);
        toggle(permission,"Gmail · read active mail alerts",NoticeHub.GMAIL);
        toggle(permission,"ChatGPT · notification status",NoticeHub.CHATGPT);
        permission.addView(ui.pill("All installed apps · Access center",()->startActivity(new Intent(this,AppAccessActivity.class))));
        ui.gap(permission,8);permission.addView(ui.pill("Read Gmail previews",()->show("Gmail",NoticeHub.summary(this,NoticeHub.GMAIL,true),false)));
        LinearLayout tasks=card("Project workspace","ChatGPT app handoff opens it on screen. Gemini API jobs can run via Android JobScheduler. Completion is reported only with evidence.");
        tasks.addView(ui.pill("Project API model",this::editModel));ui.gap(tasks,8);tasks.addView(ui.pill("New Gemini API project",this::newProject));ui.gap(tasks,8);tasks.addView(ui.pill("Refresh project status",this::build));ui.gap(tasks,8);
        List<ProjectJobs.Job> jobs=ProjectJobs.list(this);
        if(jobs.isEmpty())tasks.addView(ui.text("No project jobs yet.",13,t.textMuted));
        for(ProjectJobs.Job j:jobs){LinearLayout item=ui.vertical();item.setPadding(ui.dp(12),ui.dp(10),ui.dp(12),ui.dp(10));item.setBackground(ui.glassDetailRow(14));item.addView(ui.text("#"+j.id+" · "+j.type,12,t.accentBlue));ui.gap(item,4);item.addView(ui.text(j.task,15,t.textPrimary));ui.gap(item,4);item.addView(ui.text(j.status+"\n"+j.note,12,t.textSecondary));if(j.status.equals(ProjectJobs.DONE))item.addView(ui.pill("Open generated result",()->show("Project #"+j.id,ProjectJobs.read(this,j.id),true)));if(!ProjectJobs.terminal(j.status))item.addView(ui.pill("Cancel project tracking",()->{ProjectJobs.cancel(this,j.id);build();}));tasks.addView(item);ui.gap(tasks,8);}
        LinearLayout config=card("Local voice & permissions","Private notification text is never returned to Gemini. Bengali offline Android TTS is used if installed; otherwise read the reply on screen.");
        config.addView(ui.pill("Notification & microphone permission",()->{if(Build.VERSION.SDK_INT>=33)requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS,android.Manifest.permission.RECORD_AUDIO},41);else requestPermissions(new String[]{android.Manifest.permission.RECORD_AUDIO},41);}));
        ui.gap(config,8);
        config.addView(ui.pill("Clear remembered notification previews",()->{NoticeHub.clear();Toast.makeText(this,"Cleared",Toast.LENGTH_SHORT).show();}));
    }
    void toggle(LinearLayout p,String label,String pkg){ThemeTokens t=ui.theme;LinearLayout r=ui.row();r.setBackground(ui.glassDetailRow(14));r.setPadding(ui.dp(12),ui.dp(8),ui.dp(12),ui.dp(8));r.addView(ui.text(label,13.5f,t.textPrimary),new LinearLayout.LayoutParams(0,-2,1));Ui.GlassSwitch s=new Ui.GlassSwitch(this,t,prefs.flag("notice:"+pkg));s.setOnToggleListener(on->{prefs.set("notice:"+pkg,on);if(!on)NoticeHub.purge(pkg);else if(MediaAccess.current!=null)MediaAccess.current.refresh();});r.addView(s);p.addView(r);ui.gap(p,8);}
    void chooseApps(){ControlLane.submit(()->{AppCatalog.refresh(this);return "";},r->{if(isFinishing())return;List<AppCatalog.Entry> a=AppCatalog.refresh(this);ArrayList<String> labels=new ArrayList<>(),pkgs=new ArrayList<>();HashSet<String> seen=new HashSet<>();for(AppCatalog.Entry e:a)if(!e.pkg.equals(getPackageName())&&seen.add(e.pkg)&&!e.pkg.matches(".*(?:bank|wallet|payment|authenticator|password|security|bkash|nagad|rocket|upay|paypal|crypto|binance).*")){labels.add(e.label);pkgs.add(e.pkg);}boolean[] states=new boolean[pkgs.size()];for(int i=0;i<states.length;i++)states[i]=prefs.flag("notice:"+pkgs.get(i));new AlertDialog.Builder(this).setTitle("Choose notification access").setMultiChoiceItems(labels.toArray(new String[0]),states,(d,i,on)->{states[i]=on;}).setPositiveButton("Save",(d,w)->{for(int i=0;i<states.length;i++){prefs.set("notice:"+pkgs.get(i),states[i]);if(!states[i])NoticeHub.purge(pkgs.get(i));}if(MediaAccess.current!=null)MediaAccess.current.refresh();build();}).setNegativeButton("Cancel",null).show();});}
    void editModel(){EditText input=new EditText(this);input.setSingleLine(true);input.setText(prefs.get("project_model","gemini-2.5-flash"));new AlertDialog.Builder(this).setTitle("Gemini text model").setMessage("Use a generateContent text model available to your key, not a Live audio model.").setView(input).setPositiveButton("Save",(d,w)->{String m=input.getText().toString().trim().replaceFirst("^models/","");if(m.matches("[a-zA-Z0-9._-]{3,100}"))prefs.set("project_model",m);else Toast.makeText(this,"Invalid model",Toast.LENGTH_LONG).show();}).setNegativeButton("Cancel",null).show();}
    void newProject(){EditText input=new EditText(this);input.setHint("Describe your project");input.setMinLines(3);new AlertDialog.Builder(this).setTitle("Generate with Gemini API").setMessage("Only the prompt you enter is sent to your configured Gemini API. Output is code/text, not a compiled APK. API quota applies.").setView(input).setPositiveButton("Queue",(d,w)->{String task=input.getText().toString().trim();if(task.length()<3||task.length()>380){Toast.makeText(this,"Enter 3–380 characters",Toast.LENGTH_LONG).show();return;}Toast.makeText(this,ProjectJobs.schedule(this,task),Toast.LENGTH_LONG).show();build();}).setNegativeButton("Cancel",null).show();}
    void show(String title,String value,boolean copy){TextView text=ui.text(value,14,ui.theme.textPrimary);text.setTextIsSelectable(true);text.setPadding(ui.dp(14),ui.dp(10),ui.dp(14),ui.dp(10));ScrollView scroll=new ScrollView(this);scroll.setBackground(ui.colorfulGlassCard(16,0));scroll.addView(text);AlertDialog.Builder d=new AlertDialog.Builder(this).setTitle(title).setView(scroll).setPositiveButton("Close",null);if(copy)d.setNeutralButton("Copy",(a,b)->getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("AQEEL project",value)));d.show();}
}
