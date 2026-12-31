package com.cybertitanium.myra;
import android.content.Context;
import android.media.*;
import org.vosk.Model;
import org.vosk.Recognizer;
import org.json.JSONObject;
import java.util.Locale;

final class WakeEngine implements AutoCloseable {
    interface Listener {void ready();void capturing();void triggered(byte[] audio);void failed();}
    private volatile boolean stopped;
    private volatile AudioRecord recorder;
    private final Thread worker;
    WakeEngine(Context c,Listener listener){
        worker=new Thread(()->listen(c.getApplicationContext(),listener),"myra-local-wake");worker.start();
    }
    private void listen(Context c,Listener l){
        boolean hit=false,failed=false;WakeClip clip=new WakeClip();
        try(Model model=new Model(WakeModel.path(c).getAbsolutePath());
            Recognizer recognizer=new Recognizer(model,16000f,"[\"aqeel\",\"akil\",\"a keel\",\"ah keel\",\"hey aqeel\",\"hello aqeel\",\"hey a keel\",\"hello a keel\",\"hey akil\",\"hello akil\",\"myra\",\"mira\",\"mayra\",\"hey mira\",\"hello mira\",\"hey myra\",\"hello myra\",\"hello mayra\",\"hey mayra\",\"my ra\",\"my rah\",\"my raw\",\"[unk]\"]")){
            if(stopped)return;
            int size=Math.max(6400,AudioRecord.getMinBufferSize(16000,AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT)*2);
            recorder=new AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION,16000,AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT,size);
            if(recorder.getState()!=AudioRecord.STATE_INITIALIZED)throw new IllegalStateException();
            recorder.startRecording();if(recorder.getRecordingState()!=AudioRecord.RECORDSTATE_RECORDING)throw new IllegalStateException();
            l.ready();byte[] buf=new byte[3200];int errors=0,stable=0;
            while(!stopped){
                int n=recorder.read(buf,0,buf.length);if(n<=0){if(++errors>=10)throw new IllegalStateException();continue;}errors=0;
                clip.add(buf,n);
                if(hit){if(clip.finished())break;continue;}
                boolean end=recognizer.acceptWaveForm(buf,n);
                JSONObject j=new JSONObject(end?recognizer.getResult():recognizer.getPartialResult());
                String phrase=j.optString(end?"text":"partial").trim().toLowerCase(Locale.ROOT);
                // Match a wake name at the start, even if the command immediately follows as an unknown token.
                boolean matched=phrase.matches("(?:hey |hello )?(?:aqeel|akil|a keel|ah keel|myra|mira|mayra|my ra|my rah|my raw)(?: .*|$)");
                if(matched){if(end||++stable>=2){hit=true;clip.trigger();l.capturing();}}else stable=0;
            }
        }catch(Throwable e){failed=!stopped;}
        finally{AudioRecord r=recorder;recorder=null;if(r!=null){try{r.stop();}catch(Exception ignored){}r.release();}}
        if(!stopped){if(hit&&!failed)l.triggered(clip.clip());else if(failed)l.failed();}
    }
    public void close(){stopped=true;AudioRecord r=recorder;if(r!=null)try{r.stop();}catch(Exception ignored){}}
}
