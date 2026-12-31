package com.cybertitanium.myra;
import android.content.Context;
import java.io.*;
import java.net.*;
import java.util.zip.*;

/** One process-wide worker for the bundled model. No duplicate extraction or hidden second download. */
final class WakeModel {
    static final String NAME="vosk-model-small-en-us-0.15";
    static final String URL="https://alphacephei.com/vosk/models/"+NAME+".zip";
    private static volatile boolean running;
    private static volatile String status="Offline wake model not installed";
    static File path(Context c){return new File(c.getFilesDir(),NAME);}
    static boolean ready(Context c){
        File f=path(c);
        return new File(f,"am/final.mdl").length()>15000000&&new File(f,"conf/model.conf").length()>0
            &&new File(f,"graph/HCLr.fst").length()>1000000&&new File(f,"graph/Gr.fst").length()>1000000
            &&new File(f,"ivector/final.ie").length()>1000000;
    }
    static boolean installing(){return running;}
    static String status(Context c){return ready(c)?"● Offline wake model installed (ready)":status;}
    static synchronized void begin(Context c){
        if(ready(c)||running)return;
        Context app=c.getApplicationContext();running=true;status="Preparing offline model…";
        new Thread(()->{
            try{install(app,p->status=p);status="● Offline wake model installed (ready)";}
            catch(Exception ex){String reason=ex.getMessage();status="Install failed: "+(reason==null?ex.getClass().getSimpleName():reason)+" · Retry";}
            finally{running=false;}
        },"myra-model-install").start();
    }
    interface Progress { void report(String status); }
    static void install(Context c,Progress callback)throws Exception{
        if(ready(c))return;
        if(c.getFilesDir().getUsableSpace()<100L*1024*1024)throw new IOException("Free at least 100 MB internal storage");
        File stage=new File(c.getFilesDir(),"wake-model-stage");remove(stage);if(!stage.mkdirs())throw new IOException("Storage unavailable");
        HttpURLConnection conn=null;
        try{
            InputStream raw;boolean bundled=true;
            try{raw=c.getAssets().open("wake-model.zip");}
            catch(IOException absent){
                bundled=false;callback.report("Downloading official wake model…");
                conn=(HttpURLConnection)new URL(URL).openConnection();conn.setConnectTimeout(20000);conn.setReadTimeout(30000);
                if(conn.getResponseCode()!=200)throw new IOException("HTTP "+conn.getResponseCode());
                raw=conn.getInputStream();
            }
            long total=0;int files=0,last=-1;
            try(ZipInputStream z=new ZipInputStream(new BufferedInputStream(raw))){
                byte[] b=new byte[65536];ZipEntry e;
                while((e=z.getNextEntry())!=null){
                    if(++files>3000)throw new IOException("Too many files");
                    File f=new File(stage,e.getName());if(!f.getCanonicalPath().startsWith(stage.getCanonicalPath()+File.separator))throw new IOException("Invalid archive");
                    if(e.isDirectory()){f.mkdirs();continue;}
                    f.getParentFile().mkdirs();
                    try(OutputStream out=new FileOutputStream(f)){int n;while((n=z.read(b))!=-1){
                        total+=n;if(total>220L*1024*1024)throw new IOException("Model too large");out.write(b,0,n);
                        int percent=(int)Math.min(99,total*100/70898967L);
                        if(percent!=last){last=percent;callback.report((bundled?"Installing included model":"Downloading & installing")+" · "+percent+"%");}
                    }}
                }
            }
            File model=new File(stage,NAME);
            if(new File(model,"am/final.mdl").length()<15000000||new File(model,"graph/HCLr.fst").length()<1000000||new File(model,"graph/Gr.fst").length()<1000000||new File(model,"ivector/final.ie").length()<1000000||!new File(model,"conf/model.conf").isFile())throw new IOException("Incomplete model archive");
            remove(path(c));if(!model.renameTo(path(c)))throw new IOException("Could not save model");
            if(!ready(c))throw new IOException("Unpacked model failed validation");
        }finally{if(conn!=null)conn.disconnect();remove(stage);}
    }
    static void remove(File f){if(f.isDirectory()){File[] a=f.listFiles();if(a!=null)for(File child:a)remove(child);}f.delete();}
}
