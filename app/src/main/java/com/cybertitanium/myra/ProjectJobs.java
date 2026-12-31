package com.cybertitanium.myra;
import android.app.*;
import android.app.job.*;
import android.content.*;
import android.os.*;
import org.json.*;
import java.util.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;

/** Explicit user jobs; ChatGPT handoff is not treated as a completed project. */
final class ProjectJobs {
    static final String CHANNEL="myra_projects";
    static final String UI_COMPLETE="UI steps accepted", UI_SEND_TAPPED="Send/Post action accepted";
    static final String WAIT="Queued", OPEN="Opening ChatGPT", ENTERED="Prompt entered", SENT="Send tapped · completion unverified", RUN="Response generating", END="Response ended · review in ChatGPT", FAILED="Failed", INTERRUPTED="Interrupted", DONE="API response ready";
    static final class Job {
        int id;String task,type,status,note;long at;
        Job(JSONObject o){id=o.optInt("id");task=o.optString("task");type=o.optString("type");status=o.optString("status");note=o.optString("note");at=o.optLong("at");}
        JSONObject json(){return Json.obj("id",id,"task",task,"type",type,"status",status,"note",note,"at",at);}
    }
    static synchronized List<Job> list(Context c){
        ArrayList<Job> out=new ArrayList<>();
        try{JSONArray a=new JSONArray(new Prefs(c).get("project_jobs","[]"));for(int i=0;i<a.length();i++)out.add(new Job(a.getJSONObject(i)));}catch(Exception e){}
        return out;
    }
    static synchronized void save(Context c,List<Job> jobs){JSONArray a=new JSONArray();for(Job j:jobs)a.put(j.json());new Prefs(c).set("project_jobs",a.toString());}
    static synchronized Job get(Context c,int id){for(Job j:list(c))if(j.id==id)return j;return null;}
    static boolean terminal(String s){return Arrays.asList(DONE,END,FAILED,INTERRUPTED,UI_COMPLETE,UI_SEND_TAPPED).contains(s);}
    static synchronized Job create(Context c,String task,String type){
        List<Job> l=list(c);int id=new Prefs(c).p.getInt("job_counter",10000)+1;
        new Prefs(c).p.edit().putInt("job_counter",id).apply();
        if(l.size()>=20){for(int i=l.size()-1;i>=0;i--)if(terminal(l.get(i).status)){new File(c.getFilesDir(),"project_"+l.get(i).id+".txt").delete();l.remove(i);break;}}
        if(l.size()>=20)return null;
        Job j=new Job(Json.obj("id",id,"task",task,"type",type,"status",WAIT,"note","","at",System.currentTimeMillis()));l.add(0,j);save(c,l);return j;
    }
    static synchronized void update(Context c,int id,String status,String note,boolean notify){
        List<Job> l=list(c);for(Job j:l)if(j.id==id){if(terminal(j.status))return;j.status=status;j.note=note;j.at=System.currentTimeMillis();save(c,l);if(notify)notify(c,j);return;}
    }
    static void notify(Context c,Job j){
        try{
            NotificationManager n=c.getSystemService(NotificationManager.class);
            n.createNotificationChannel(new NotificationChannel(CHANNEL,"AQEEL AI project updates",NotificationManager.IMPORTANCE_DEFAULT));
            Intent i=new Intent(c,BackgroundCenter.class).putExtra("job",j.id);
            PendingIntent pi=PendingIntent.getActivity(c,j.id,i,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
            Notification.Builder b=new Notification.Builder(c,CHANNEL).setSmallIcon(android.R.drawable.stat_notify_more).setContentTitle("AQEEL AI · Project #"+j.id).setContentText(j.status).setContentIntent(pi).setAutoCancel(true).setVisibility(Notification.VISIBILITY_PRIVATE);
            n.notify(j.id,b.build());
        }catch(Exception ignored){}
    }
    static String summary(Context c){
        StringBuilder s=new StringBuilder("বস, প্রজেক্টের অবস্থা: ");List<Job> l=list(c);
        if(l.isEmpty())return "বস, কোনো প্রজেক্ট কাজ যোগ করা হয়নি।";
        for(int i=0;i<Math.min(l.size(),4);i++){Job j=l.get(i);s.append("#").append(j.id).append(" ").append(j.type).append(" — ").append(j.status).append("। ");}
        return s.toString();
    }
    static String prompt(String task){return "Create a complete project for this request: "+task+". Include source code, file structure, setup instructions, and tests where applicable. Clearly state any unfinished or unverified work.";}
    static String schedule(Context c,String task){
        if(new Prefs(c).secret("gemini").isEmpty())return "বস, Settings-এ Gemini API key বসান।";
        Job j=create(c,task,"Gemini API");if(j==null)return "Project queue পূর্ণ।";
        JobScheduler scheduler=c.getSystemService(JobScheduler.class);
        PersistableBundle x=new PersistableBundle();x.putInt("id",j.id);
        JobInfo job=new JobInfo.Builder(j.id,new ComponentName(c,ProjectWorker.class)).setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setExtras(x).setPersisted(true).build();
        if(scheduler==null||scheduler.schedule(job)!=JobScheduler.RESULT_SUCCESS){update(c,j.id,FAILED,"Android could not schedule",true);return "Android কাজটি schedule করতে পারেনি।";}
        return "বস, background project #"+j.id+" কিউতে রেখেছি। API response পাওয়া গেলে নোটিফিকেশন দেব।";
    }
    static String generate(Context c,Job j) throws Exception{
        String key=new Prefs(c).secret("gemini");
        if(key.isEmpty())throw new IOException("API key missing");
        String model=new Prefs(c).get("project_model","gemini-2.5-flash").trim().replaceFirst("^models/","");
        if(!model.matches("[a-zA-Z0-9._-]{3,100}"))throw new IOException("Invalid project model");
        URL url=new URL("https://generativelanguage.googleapis.com/v1beta/models/"+model+":generateContent");
        HttpURLConnection con=(HttpURLConnection)url.openConnection();con.setConnectTimeout(15000);con.setReadTimeout(120000);con.setRequestMethod("POST");con.setDoOutput(true);con.setRequestProperty("Content-Type","application/json");con.setRequestProperty("x-goog-api-key",key);
        try{
            JSONObject req=Json.obj("contents",new JSONArray().put(Json.obj("parts",new JSONArray().put(Json.obj("text",prompt(j.task))))),"generationConfig",Json.obj("maxOutputTokens",8192));
            byte[] bytes=req.toString().getBytes(StandardCharsets.UTF_8);
            try(OutputStream out=con.getOutputStream()){out.write(bytes);}
            int code=con.getResponseCode();if(code!=200)throw new IOException("Gemini HTTP "+code+" · check key/model/quota");
            ByteArrayOutputStream data=new ByteArrayOutputStream();
            try(InputStream in=con.getInputStream()){byte[] buf=new byte[4096];for(int n;(n=in.read(buf))!=-1;){if(Thread.currentThread().isInterrupted())throw new InterruptedIOException();if(data.size()+n>2000000)throw new IOException("Response too large");data.write(buf,0,n);}}
            JSONObject response=new JSONObject(data.toString("UTF-8"));JSONArray candidates=response.optJSONArray("candidates");if(candidates==null||candidates.length()==0)throw new IOException("No API response");
            JSONObject candidate=candidates.getJSONObject(0);JSONObject content=candidate.optJSONObject("content");JSONArray parts=content==null?null:content.optJSONArray("parts");
            StringBuilder result=new StringBuilder();if(parts!=null)for(int i=0;i<parts.length();i++){JSONObject part=parts.optJSONObject(i);if(part!=null&&!part.optBoolean("thought"))result.append(part.optString("text",""));}
            if(result.toString().trim().isEmpty())throw new IOException("No generated content");
            return "API finish reason: "+candidate.optString("finishReason","unknown")+"\nGenerated text/code only; not compiled or tested by AQEEL AI.\n\n"+result;
        }finally{con.disconnect();}
    }
    static void write(Context c,int id,String text)throws IOException{try(FileOutputStream out=c.openFileOutput("project_"+id+".txt",Context.MODE_PRIVATE)){out.write(text.getBytes(StandardCharsets.UTF_8));}}
    static String read(Context c,int id){try(FileInputStream in=c.openFileInput("project_"+id+".txt")){ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] b=new byte[4096];for(int n;(n=in.read(b))!=-1;)out.write(b,0,n);return out.toString("UTF-8");}catch(Exception e){return "";}}
    static synchronized void cancel(Context c,int id){Job j=get(c,id);if(j==null||terminal(j.status))return;update(c,id,INTERRUPTED,"Canceled by user",false);JobScheduler scheduler=c.getSystemService(JobScheduler.class);if(scheduler!=null)scheduler.cancel(id);}
}
