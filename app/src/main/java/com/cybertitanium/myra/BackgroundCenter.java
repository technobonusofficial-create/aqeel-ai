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
    @Override public void onCreate(Bundle state){super.onCreate(state);ui=new Ui(this);prefs=new Prefs(this);getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);getWindow().setStatusBarColor(0xFF060A12);getWindow().setNavigationBarColor(0xFF0B1423);build();}
    @Override protected void onResume(){super.onResume();build();}
    LinearLayout card(String title,String subtitle){LinearLayout c=ui.vertical();c.setPadding(ui.dp(16),ui.dp(16),ui.dp(16),ui.dp(16));c.setBackground(ui.gradient(new int[]{0xFF14243B,0xFF0D1728},22,0xFF28415B));content.addView(c,new LinearLayout.LayoutParams(-1,-2));ui.gap(content,12);TextView t=ui.text(title,18,Ui.WHITE);t.setTypeface(Typeface.create("sans-serif-medium",0));c.addView(t);ui.gap(c,5);c.addView(ui.text(subtitle,12,Ui.MUTED));ui.gap(c,14);return c;}
    void build(){
        page=ui.vertical();page.setPadding(ui.dp(18),ui.dp(14),ui.dp(18),ui.dp(14));page.setBackground(ui.gradient(new int[]{0xFF060A12,0xFF101D34},0,0));setContentView(page);
        if(Build.VERSION.SDK_INT>=35)page.setOnApplyWindowInsetsListener((v,insets)->{android.graphics.Insets i=insets.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());v.setPadding(ui.dp(18)+i.left,ui.dp(14)+i.top,ui.dp(18)+i.right,ui.dp(14)+i.bottom);return insets;});
        LinearLayout top=ui.row();top.addView(ui.glyph("back",this::finish),new LinearLayout.LayoutParams(ui.dp(44),ui.dp(44)));TextView title=ui.text("Background access",24,Ui.WHITE);title.setTypeface(Typeface.create("sans-serif-medium",0));top.addView(title,new LinearLayout.LayoutParams(0,-2,1));page.addView(top);ui.gap(page,12);
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.setVerticalScrollBarEnabled(false);page.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));content=ui.vertical();scroll.addView(content);
        LinearLayout permission=card("App notification access","Android grants notification access once. AQEEL reads only opted-in apps; current notifications are not the whole inbox or hidden screens.");
        access=ui.text(MediaAccess.granted(this)&&NoticeHub.connected?"● Connected":"○ Not connected",14,Ui.BLUE);permission.addView(access);ui.gap(permission,8);
        permission.addView(ui.pill("Open Android notification settings",()->startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))));
        ui.gap(permission,8);
        toggle(permission,"Gmail · read active mail alerts",NoticeHub.GMAIL);
        toggle(permission,"ChatGPT · notification status",NoticeHub.CHATGPT);
        permission.addView(ui.pill("All installed apps · Access center",()->startActivity(new Intent(this,AppAccessActivity.class))));
        ui.gap(permission,8);permission.addView(ui.pill("Read Gmail previews",()->show("Gmail",NoticeHub.summary(this,NoticeHub.GMAIL,true),false)));
        LinearLayout tasks=card("Project workspace","ChatGPT app handoff opens it on screen. Gemini API jobs can run via Android JobScheduler. Completion is reported only with evidence.");
        tasks.addView(ui.pill("Project API model",this::editModel));ui.gap(tasks,8);tasks.addView(ui.pill("New Gemini API project",this::newProject));ui.gap(tasks,8);tasks.addView(ui.pill("Refresh project status",this::build));ui.gap(tasks,8);
        List<ProjectJobs.Job> jobs=ProjectJobs.list(this);
        if(jobs.isEmpty())tasks.addView(ui.text("No project jobs yet.",13,Ui.MUTED));
        for(ProjectJobs.Job j:jobs){LinearLayout item=ui.vertical();item.setPadding(ui.dp(12),ui.dp(10),ui.dp(12),ui.dp(10));item.setBackground(ui.shape(0xFF0A1322,14,0xFF253B55));item.addView(ui.text("#"+j.id+" · "+j.type,12,Ui.BLUE));ui.gap(item,4);item.addView(ui.text(j.task,15,Ui.WHITE));ui.gap(item,4);item.addView(ui.text(j.status+"\n"+j.note,12,Ui.MUTED));if(j.status.equals(ProjectJobs.DONE))item.addView(ui.pill("Open generated result",()->show("Project #"+j.id,ProjectJobs.read(this,j.id),true)));if(!ProjectJobs.terminal(j.status))item.addView(ui.pill("Cancel project tracking",()->{ProjectJobs.cancel(this,j.id);build();}));tasks.addView(item);ui.gap(tasks,8);}
        LinearLayout config=card("Local voice & permissions","Private notification text is never returned to Gemini. Bengali offline Android TTS is used if installed; otherwise read the reply on screen.");
        config.addView(ui.pill("Notification & microphone permission",()->{if(Build.VERSION.SDK_INT>=33)requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS,android.Manifest.permission.RECORD_AUDIO},41);else requestPermissions(new String[]{android.Manifest.permission.RECORD_AUDIO},41);}));
        config.addView(ui.pill("Clear remembered notification previews",()->{NoticeHub.clear();Toast.makeText(this,"Cleared",Toast.LENGTH_SHORT).show();}));
    }
    void toggle(LinearLayout p,String label,String pkg){Switch s=new Switch(this);s.setText(label);s.setTextColor(Ui.WHITE);s.setTextSize(14);s.setChecked(prefs.flag("notice:"+pkg));s.setOnCheckedChangeListener((v,on)->{prefs.set("notice:"+pkg,on);if(!on)NoticeHub.purge(pkg);else if(MediaAccess.current!=null)MediaAccess.current.refresh();});p.addView(s);ui.gap(p,10);}
    void chooseApps(){ControlLane.submit(()->{AppCatalog.refresh(this);return "";},r->{if(isFinishing())return;List<AppCatalog.Entry> a=AppCatalog.refresh(this);ArrayList<String> labels=new ArrayList<>(),pkgs=new ArrayList<>();HashSet<String> seen=new HashSet<>();for(AppCatalog.Entry e:a)if(!e.pkg.equals(getPackageName())&&seen.add(e.pkg)&&!e.pkg.matches(".*(?:bank|wallet|payment|authenticator|password|security|bkash|nagad|rocket|upay|paypal|crypto|binance).*")){labels.add(e.label);pkgs.add(e.pkg);}boolean[] states=new boolean[pkgs.size()];for(int i=0;i<states.length;i++)states[i]=prefs.flag("notice:"+pkgs.get(i));new AlertDialog.Builder(this).setTitle("Choose notification access").setMultiChoiceItems(labels.toArray(new String[0]),states,(d,i,on)->{states[i]=on;}).setPositiveButton("Save",(d,w)->{for(int i=0;i<states.length;i++){prefs.set("notice:"+pkgs.get(i),states[i]);if(!states[i])NoticeHub.purge(pkgs.get(i));}if(MediaAccess.current!=null)MediaAccess.current.refresh();build();}).setNegativeButton("Cancel",null).show();});}
    void editModel(){EditText input=new EditText(this);input.setSingleLine(true);input.setText(prefs.get("project_model","gemini-2.5-flash"));new AlertDialog.Builder(this).setTitle("Gemini text model").setMessage("Use a generateContent text model available to your key, not a Live audio model.").setView(input).setPositiveButton("Save",(d,w)->{String m=input.getText().toString().trim().replaceFirst("^models/","");if(m.matches("[a-zA-Z0-9._-]{3,100}"))prefs.set("project_model",m);else Toast.makeText(this,"Invalid model",Toast.LENGTH_LONG).show();}).setNegativeButton("Cancel",null).show();}
    void newProject(){EditText input=new EditText(this);input.setHint("Describe your project");input.setMinLines(3);new AlertDialog.Builder(this).setTitle("Generate with Gemini API").setMessage("Only the prompt you enter is sent to your configured Gemini API. Output is code/text, not a compiled APK. API quota applies.").setView(input).setPositiveButton("Queue",(d,w)->{String task=input.getText().toString().trim();if(task.length()<3||task.length()>380){Toast.makeText(this,"Enter 3–380 characters",Toast.LENGTH_LONG).show();return;}Toast.makeText(this,ProjectJobs.schedule(this,task),Toast.LENGTH_LONG).show();build();}).setNegativeButton("Cancel",null).show();}
    void show(String title,String value,boolean copy){TextView text=ui.text(value,14,Ui.WHITE);text.setTextIsSelectable(true);text.setPadding(ui.dp(14),ui.dp(10),ui.dp(14),ui.dp(10));ScrollView scroll=new ScrollView(this);scroll.addView(text);AlertDialog.Builder d=new AlertDialog.Builder(this).setTitle(title).setView(scroll).setPositiveButton("Close",null);if(copy)d.setNeutralButton("Copy",(a,b)->getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("AQEEL project",value)));d.show();}
}
