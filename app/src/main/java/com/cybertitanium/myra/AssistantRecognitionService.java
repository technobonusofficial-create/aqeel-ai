package com.cybertitanium.myra;
import android.content.*;
import android.content.pm.ResolveInfo;
import android.os.Bundle;
import android.speech.*;
import java.util.List;

// Required on Android 10/11 by VoiceInteractionService metadata.
// Delegate platform recognition to a separate installed provider, never recurse into MYRA.
public final class AssistantRecognitionService extends RecognitionService {
    SpeechRecognizer recognizer;
    @Override protected void onStartListening(Intent intent,Callback callback){
        close();
        try{
            ComponentName target=null;
            List<ResolveInfo> providers=getPackageManager().queryIntentServices(new Intent(RecognitionService.SERVICE_INTERFACE),0);
            for(ResolveInfo r:providers)if(!getPackageName().equals(r.serviceInfo.packageName)){target=new ComponentName(r.serviceInfo.packageName,r.serviceInfo.name);break;}
            if(target==null){callback.error(SpeechRecognizer.ERROR_CLIENT);return;}
            recognizer=SpeechRecognizer.createSpeechRecognizer(this,target);
            recognizer.setRecognitionListener(new RecognitionListener(){
                @Override public void onReadyForSpeech(Bundle b){try{callback.readyForSpeech(b);}catch(Exception ignored){}}
                @Override public void onBeginningOfSpeech(){try{callback.beginningOfSpeech();}catch(Exception ignored){}}
                @Override public void onRmsChanged(float r){try{callback.rmsChanged(r);}catch(Exception ignored){}}
                @Override public void onBufferReceived(byte[] b){try{callback.bufferReceived(b);}catch(Exception ignored){}}
                @Override public void onEndOfSpeech(){try{callback.endOfSpeech();}catch(Exception ignored){}}
                @Override public void onError(int e){try{callback.error(e);}catch(Exception ignored){}close();}
                @Override public void onResults(Bundle b){try{callback.results(b);}catch(Exception ignored){}close();}
                @Override public void onPartialResults(Bundle b){try{callback.partialResults(b);}catch(Exception ignored){}}
                @Override public void onEvent(int e,Bundle b){}
            });
            recognizer.startListening(intent);
        }catch(Exception e){try{callback.error(SpeechRecognizer.ERROR_CLIENT);}catch(Exception ignored){}close();}
    }
    @Override protected void onStopListening(Callback c){if(recognizer!=null)recognizer.stopListening();}
    @Override protected void onCancel(Callback c){close();}
    void close(){if(recognizer!=null){recognizer.destroy();recognizer=null;}}
    @Override public void onDestroy(){close();super.onDestroy();}
}
