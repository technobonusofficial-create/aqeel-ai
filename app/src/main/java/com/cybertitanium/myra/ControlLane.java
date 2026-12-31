package com.cybertitanium.myra;

import android.os.*;
import android.content.Context;
import java.util.concurrent.atomic.AtomicLong;

/** Serial, non-UI device action executor. Queued work is bounded and canceled on lock/stop. */
final class ControlLane {
    private static final HandlerThread thread=new HandlerThread("myra-device-control",android.os.Process.THREAD_PRIORITY_DEFAULT);
    static final Handler worker;
    static final Handler ui=new Handler(Looper.getMainLooper());
    private static final AtomicLong generation=new AtomicLong();
    private static final ThreadLocal<Long> executing=new ThreadLocal<>();
    static boolean valid(){Long now=executing.get();return now==null||now.longValue()==generation.get();}
    static{thread.start();worker=new Handler(thread.getLooper());}
    interface Result {void done(String result);}
    interface Work {String run();}
    static boolean onWorker(){return Looper.myLooper()==worker.getLooper();}
    static void cancel(){generation.incrementAndGet();}
    static void submit(Work work,Result callback){
        final long epoch=generation.get(),created=SystemClock.elapsedRealtime();
        worker.post(()->{
            if(epoch!=generation.get()||SystemClock.elapsedRealtime()-created>15000){ui.post(()->callback.done("কমান্ড বাতিল বা পুরোনো হয়েছে। আবার বলুন।"));return;}
            String value;
            executing.set(epoch);try{value=work.run();}catch(Exception e){value="Android control error: "+e.getClass().getSimpleName();}finally{executing.remove();}
            final String result=value;
            ui.post(()->callback.done(result));
        });
    }
    static void submit(Context c,DirectCommand command,Result callback){
        submit(()->CommandRunner.run(c.getApplicationContext(),command),callback);
    }
}
