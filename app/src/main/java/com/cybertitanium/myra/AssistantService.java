package com.cybertitanium.myra;
import android.service.voice.VoiceInteractionService;
public final class AssistantService extends VoiceInteractionService {
    @Override public void onReady(){super.onReady();}
    // The platform retains this service when selected as default assistant.
    // Audio is started only from an explicit Assistant invocation or armed app service.
}
