package com.cybertitanium.myra;
import android.Manifest;
import android.content.*;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.service.voice.*;

/** Default-assistant invocation must not cover the app the owner wants to control. */
public final class AssistantSessionService extends VoiceInteractionSessionService {
    @Override public VoiceInteractionSession onNewSession(Bundle args){
        return new VoiceInteractionSession(this){
            @Override public void onPrepareShow(Bundle args,int flags){super.onPrepareShow(args,flags);setUiEnabled(false);}
            @Override public void onShow(Bundle args,int flags){
                super.onShow(args,flags);
                Context c=AssistantSessionService.this;
                try{
                    if(c.checkSelfPermission(Manifest.permission.RECORD_AUDIO)==PackageManager.PERMISSION_GRANTED){
                        c.startForegroundService(new Intent(c,MyraService.class).setAction(MyraService.INVOKE));hide();return;
                    }
                }catch(Exception ignored){}
                // During first-time setup the microphone or API key needs user interaction.
                try{startAssistantActivity(new Intent(c,MainActivity.class).putExtra("assistant_invocation",true).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_SINGLE_TOP));}
                catch(Exception ignored){}
                hide();
            }
        };
    }
}
