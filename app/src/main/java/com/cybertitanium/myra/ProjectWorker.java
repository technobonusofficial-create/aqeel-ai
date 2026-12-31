package com.cybertitanium.myra;
import android.app.job.*;
import java.util.concurrent.*;
public final class ProjectWorker extends JobService {
    final ExecutorService executor=Executors.newFixedThreadPool(2);
    final java.util.Map<Integer,Future<?>> tasks=new java.util.HashMap<>();
    @Override public boolean onStartJob(JobParameters params){
        int id=params.getExtras().getInt("id");ProjectJobs.Job j=ProjectJobs.get(this,id);
        if(j==null||ProjectJobs.terminal(j.status))return false;
        Future<?> f=executor.submit(()->{
            try{ProjectJobs.update(this,id,"Generating via Gemini API","Network job",false);
                String text=ProjectJobs.generate(this,j);
                ProjectJobs.Job current=ProjectJobs.get(this,id);
                if(!Thread.currentThread().isInterrupted()&&current!=null&&!ProjectJobs.terminal(current.status)){ProjectJobs.write(this,id,text);ProjectJobs.update(this,id,ProjectJobs.DONE,"Generated code/text; not built",true);}
            }catch(Exception e){if(!Thread.currentThread().isInterrupted()){String error=e.getMessage();if(error==null||!error.matches("Gemini HTTP [0-9]+.*|API key missing|Invalid project model|No API response|No generated content|Response too large"))error=e.getClass().getSimpleName();ProjectJobs.update(this,id,ProjectJobs.FAILED,error,true);}}
            finally{ControlLane.ui.post(()->{if(tasks.remove(id)!=null)jobFinished(params,false);});}
        });tasks.put(id,f);return true;
    }
    @Override public boolean onStopJob(JobParameters params){int id=params.getExtras().getInt("id");Future<?> f=tasks.remove(id);if(f!=null)f.cancel(true);ProjectJobs.update(this,id,ProjectJobs.INTERRUPTED,"Android interrupted network job; submit again if needed",true);return false;}
    @Override public void onDestroy(){executor.shutdownNow();super.onDestroy();}
}
