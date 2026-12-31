package com.cybertitanium.myra;
import android.content.*;
import android.content.pm.*;
import android.os.*;
import java.util.*;
final class AppCatalog {
    static final class Entry {
        final String label,appLabel,pkg,kLabel,kApp,phLabel,phApp;final ComponentName component;
        Entry(String l,String a,ComponentName c){label=l;appLabel=a;component=c;pkg=c.getPackageName();kLabel=AppNames.key(l);kApp=AppNames.key(a);phLabel=AppNames.phonetic(l);phApp=AppNames.phonetic(a);}
    }
    private static volatile List<Entry> entries=Collections.emptyList();
    private static volatile long loadedAt=-100000;
    static volatile boolean loading;
    static void warm(Context context){
        if(loading||SystemClock.elapsedRealtime()-loadedAt<20000)return;
        loading=true;Context c=context.getApplicationContext();
        ControlLane.worker.post(()->{try{refresh(c);}finally{loading=false;}});
    }
    static synchronized List<Entry> refresh(Context c){
        if(SystemClock.elapsedRealtime()-loadedAt<20000)return entries;
        ArrayList<Entry> result=new ArrayList<>();HashSet<ComponentName> seen=new HashSet<>();
        PackageManager pm=c.getPackageManager();
        try{
            for(ResolveInfo ri:pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER),0)){
                if(ri.activityInfo==null||!ri.activityInfo.enabled||!ri.activityInfo.exported)continue;
                ComponentName n=new ComponentName(ri.activityInfo.packageName,ri.activityInfo.name);
                if(seen.add(n))result.add(new Entry(String.valueOf(ri.loadLabel(pm)),String.valueOf(ri.activityInfo.applicationInfo.loadLabel(pm)),n));
            }
        }catch(Exception ignored){}
        try{
            LauncherApps apps=c.getSystemService(LauncherApps.class);
            if(apps!=null)for(LauncherActivityInfo r:apps.getActivityList(null,android.os.Process.myUserHandle())){
                ComponentName n=r.getComponentName();if(seen.add(n))result.add(new Entry(String.valueOf(r.getLabel()),String.valueOf(r.getApplicationInfo().loadLabel(pm)),n));
            }
        }catch(Exception ignored){}
        entries=Collections.unmodifiableList(result);loadedAt=SystemClock.elapsedRealtime();return entries;
    }
    static Entry match(Context c,String value,boolean fuzzy,boolean refresh){
        if(refresh&&ControlLane.onWorker())refresh(c);else warm(c);
        Entry best=null;int rank=0;boolean ambiguous=false;Prefs prefs=new Prefs(c);String wanted=AppNames.key(value),phonetic=AppNames.phonetic(value),raw=AppNames.rawKey(value);
        for(Entry app:entries){
            int score=wanted.equals(app.kLabel)||wanted.equals(app.kApp)?100:0;
            if(score==0&&fuzzy&&phonetic.length()>=3&&(phonetic.equals(app.phLabel)||phonetic.equals(app.phApp)))score=83;
            if(score==0&&fuzzy&&ControlLane.onWorker())score=Math.max(AppNames.score(value,app.label,true),AppNames.score(value,app.appLabel,true));
            String alias=prefs.get("app_alias:"+app.pkg,"");
            if(!alias.isEmpty()&&AppNames.rawKey(alias).equals(raw))score=110;
            if(value.equalsIgnoreCase(app.pkg))score=110;
            if(score<=0)continue;
            if(score>rank){best=app;rank=score;ambiguous=false;}
            else if(score==rank&&best!=null&&!best.pkg.equals(app.pkg))ambiguous=true;
        }
        return ambiguous?null:best;
    }
    static Intent intent(Entry e){return new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setComponent(e.component).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);}
    static void invalidate(){loadedAt=-100000;}
}
