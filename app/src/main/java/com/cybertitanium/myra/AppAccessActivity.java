package com.cybertitanium.myra;
import android.app.*;
import android.content.*;
import android.content.pm.PackageInfo;
import android.os.*;
import android.provider.Settings;
import android.graphics.Typeface;
import android.view.*;
import android.widget.*;
import android.text.*;
import java.util.*;
public final class AppAccessActivity extends Activity{
    Ui ui;Prefs prefs;LinearLayout list;TextView status,committed;EditText search;
    List<AppCatalog.Entry> apps=new ArrayList<>();
    final LinkedHashMap<String,Boolean> control=new LinkedHashMap<>(),notices=new LinkedHashMap<>();
    @Override public void onCreate(Bundle b){super.onCreate(b);ui=new Ui(this);prefs=new Prefs(this);getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        LinearLayout root=ui.vertical();root.setPadding(ui.dp(16),ui.dp(12),ui.dp(16),ui.dp(12));root.setBackground(ui.gradient(new int[]{0xFF060B14,0xFF13243C},0,0));setContentView(root);
        if(Build.VERSION.SDK_INT>=35)root.setOnApplyWindowInsetsListener((v,i)->{android.graphics.Insets a=i.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());v.setPadding(ui.dp(16)+a.left,ui.dp(12)+a.top,ui.dp(16)+a.right,ui.dp(12)+a.bottom);return i;});
        LinearLayout header=ui.row();header.addView(ui.glyph("back",this::finish),new LinearLayout.LayoutParams(ui.dp(44),ui.dp(44)));TextView title=ui.text("App access center",23,Ui.WHITE);title.setTypeface(Typeface.create("sans-serif-medium",0));header.addView(title,new LinearLayout.LayoutParams(0,-2,1));root.addView(header);
        status=ui.text("",13,Ui.BLUE);root.addView(status);ui.gap(root,8);
        root.addView(ui.pill("Android Accessibility",()->AutomationState.open(this)));root.addView(ui.pill("Android Notification Access",()->startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))));
        ui.gap(root,8);root.addView(ui.text("Control = explicit voice actions on visible screens. Alerts = local active notification previews. Protected apps and hidden screens remain restricted.",12,Ui.MUTED));ui.gap(root,8);
        search=new EditText(this);search.setSingleLine();search.setTextColor(Ui.WHITE);search.setHintTextColor(Ui.MUTED);search.setHint("Find installed app");root.addView(search);search.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int st,int c,int a){}public void onTextChanged(CharSequence s,int st,int before,int c){render();}public void afterTextChanged(Editable e){}});
        LinearLayout row=ui.row();row.addView(ui.pill("Enable eligible control",()->{for(String p:control.keySet())control.put(p,true);render();}),new LinearLayout.LayoutParams(0,-2,1));row.addView(ui.pill("Select eligible alerts",()->new AlertDialog.Builder(this).setTitle("All eligible app notifications?").setMessage("AQEEL will read active notification previews locally for these apps. This is not background screen access. Sensitive previews remain filtered.").setPositiveButton("Select",(d,w)->{for(String p:notices.keySet())notices.put(p,true);render();}).setNegativeButton("Cancel",null).show()),new LinearLayout.LayoutParams(0,-2,1));root.addView(row);
        committed=ui.text("Loading installed apps…",12,Ui.MUTED);root.addView(committed);
        ScrollView scroll=new ScrollView(this);list=ui.vertical();scroll.addView(list);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));root.addView(ui.pill("Save and verify access",this::save));
        ControlLane.submit(()->{AppCatalog.invalidate();AppCatalog.refresh(this);return "";},r->{if(isFinishing())return;HashSet<String> seen=new HashSet<>();for(AppCatalog.Entry e:AppCatalog.refresh(this))if(seen.add(e.pkg))apps.add(e);apps.sort((a,c)->a.label.compareToIgnoreCase(c.label));for(AppCatalog.Entry e:apps)if(AppAccessPolicy.eligible(e.pkg,getPackageName())){control.put(e.pkg,prefs.p.getBoolean("control_app:"+e.pkg,true));notices.put(e.pkg,prefs.flag("notice:"+e.pkg));}render();});
    }
    @Override protected void onResume(){super.onResume();if(status!=null)status.setText("Touch: "+AutomationState.status(this)+" · Alerts: "+(MediaAccess.granted(this)&&NoticeHub.connected?"connected":"not connected"));}
    void render(){if(list==null)return;list.removeAllViews();String q=TargetNames.norm(search.getText().toString());int count=0;
        for(AppCatalog.Entry e:apps){if(!q.isEmpty()&&!TargetNames.norm(e.label+" "+e.pkg).contains(q))continue;count++;
            boolean eligible=control.containsKey(e.pkg);LinearLayout card=ui.vertical();card.setBackground(ui.shape(0xFF0D1B2C,14,0xFF263D57));card.setPadding(ui.dp(12),ui.dp(9),ui.dp(12),ui.dp(9));card.addView(ui.text(e.label,16,Ui.WHITE));card.addView(ui.text(e.pkg,10,Ui.MUTED));
            if(eligible){LinearLayout toggles=ui.row();Switch a=new Switch(this);a.setText("Control");a.setTextColor(Ui.WHITE);a.setChecked(Boolean.TRUE.equals(control.get(e.pkg)));a.setOnCheckedChangeListener((v,on)->control.put(e.pkg,on));Switch n=new Switch(this);n.setText("Alerts");n.setTextColor(Ui.WHITE);n.setChecked(Boolean.TRUE.equals(notices.get(e.pkg)));n.setOnCheckedChangeListener((v,on)->notices.put(e.pkg,on));toggles.addView(a,new LinearLayout.LayoutParams(0,-2,1));toggles.addView(n,new LinearLayout.LayoutParams(0,-2,1));card.addView(toggles);}
            else card.addView(ui.text("Protected / not available",12,Ui.MUTED));list.addView(card,new LinearLayout.LayoutParams(-1,-2));ui.gap(list,6);}
        committed.setText(count+" installed apps visible · Save to apply");
    }
    void save(){if(apps.isEmpty())return;SharedPreferences.Editor e=prefs.p.edit();for(String p:control.keySet())e.putBoolean("control_app:"+p,Boolean.TRUE.equals(control.get(p)));for(String p:notices.keySet())e.putBoolean("notice:"+p,Boolean.TRUE.equals(notices.get(p)));boolean ok=e.commit();int total=0;
        for(String p:control.keySet())if(prefs.p.getBoolean("control_app:"+p,true)==Boolean.TRUE.equals(control.get(p))&&prefs.flag("notice:"+p)==Boolean.TRUE.equals(notices.get(p)))total++;
        for(String p:notices.keySet())if(!Boolean.TRUE.equals(notices.get(p)))NoticeHub.purge(p);
        ControlLane.submit(()->{if(MediaAccess.current!=null)MediaAccess.current.refresh();return "";},r->{});
        committed.setText(ok&&total==control.size()?"✓ Saved & verified "+total+" app policies. Android grants shown above.":"Save verification failed; try again.");}
}
