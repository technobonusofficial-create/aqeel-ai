package com.aqeel.ai;

import android.media.*;
import android.media.audiofx.AcousticEchoCanceler;
import android.media.audiofx.NoiseSuppressor;
import android.os.Handler;
import android.os.Looper;
import android.util.Base64;
import okhttp3.*;
import okio.ByteString;
import org.json.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.Arrays;
import static com.aqeel.ai.Json.*;

final class LiveClient implements AutoCloseable {
    enum VoiceTurnState { IDLE, LISTENING, THINKING, SPEAKING }
    static final long ECHO_COOLDOWN_MS = 550L;

    interface Listener {
        void onReady(); void onState(String state); void onInput(String text,boolean finished); void onOutput(String text);
        void onTurn(); void onInterrupted(); void onTool(JSONObject call); void onCancel(JSONArray ids); void onError(String friendly);
    }
    private final Listener listener;
    private final Handler main=new Handler(Looper.getMainLooper());
    private final OkHttpClient http=new OkHttpClient.Builder().readTimeout(0,TimeUnit.SECONDS).pingInterval(20,TimeUnit.SECONDS).build();
    private final BlockingDeque<byte[]> playQueue=new LinkedBlockingDeque<>(1024);
    private final AtomicBoolean closed=new AtomicBoolean();
    private final Object micLock=new Object();
    private final StringBuilder turnTranscript=new StringBuilder();
    private volatile byte[] initialWakeAudio;
    private volatile boolean ready=false, muted=false, micRunning=false, micCaptureWanted=false;
    private volatile VoiceTurnState turnState=VoiceTurnState.IDLE;
    private volatile int cooldownEpoch=0;
    private volatile long quietUntil;
    private volatile int attemptId;
    private String apiKey,modelName,voiceName,systemText;
    private boolean useSearch, testMode, speakOnly;
    private int retries;
    private volatile String effectiveModel="";
    private volatile AudioRecord record;
    private volatile AudioTrack track;
    private volatile WebSocket ws;
    private Thread micThread,playThread;
    private volatile int playGeneration=0;
    volatile float level=0f;
    private volatile long lastMicSpeech=android.os.SystemClock.elapsedRealtime();
    boolean recentSilence(long minimum){return android.os.SystemClock.elapsedRealtime()-lastMicSpeech>=minimum;}
    private final PlaybackMeter mouthMeter=new PlaybackMeter();
    PlaybackMeter.Pose mouthPose(){AudioTrack a=track;if(a==null||closed.get())return PlaybackMeter.SILENT;try{return mouthMeter.at(Integer.toUnsignedLong(a.getPlaybackHeadPosition()));}catch(Exception e){return PlaybackMeter.SILENT;}}
    LiveClient(Listener l){listener=l;}
    VoiceTurnState turnState(){return turnState;}
    void quietAction(){quietUntil=android.os.SystemClock.elapsedRealtime()+3500;playQueue.clear();playGeneration++;}
    void allowNextReply(){quietUntil=0;}
    String effectiveModel(){return effectiveModel;}
    void testOnly(){testMode=true;}
    void speakOnly(){speakOnly=true;}
    boolean isAudioActive(){return !closed.get()&&(!playQueue.isEmpty()||mouthPose().open>0.04f);}
    boolean ready(){return ready&&!closed.get();}
    boolean muted(){return muted;}
    void setMuted(boolean value){
        muted=value;
        synchronized(micLock){
            micCaptureWanted=!value&&!speakOnly&&!testMode&&turnState==VoiceTurnState.LISTENING;
            micLock.notifyAll();
        }
        if(value&&ready())send(obj("realtimeInput",obj("audioStreamEnd",true)));
    }
    void connect(String key,String model,String voice,String language,String instruction,boolean proactive,boolean googleSearch,byte[] wakeAudio){
        initialWakeAudio=wakeAudio;apiKey=key.trim();modelName=model.trim();voiceName=voice;systemText=instruction;useSearch=googleSearch;
        open(modelName,useSearch,voiceName);
    }
    private void open(String model,boolean search,String voice){
        if(closed.get())return;
        final int id=++attemptId;
        effectiveModel=model;
        HttpUrl url=HttpUrl.get("https://generativelanguage.googleapis.com/ws/google.ai.generativelanguage.v1beta.GenerativeService.BidiGenerateContent").newBuilder().addQueryParameter("key",apiKey).build();
        // Minimal native-audio setup: automatic spoken-language detection, no unsupported proactive fields.
        JSONObject setup=obj("model",model.startsWith("models/")?model:"models/"+model,
                "generationConfig",obj("responseModalities",arr("AUDIO"),"speechConfig",obj("voiceConfig",obj("prebuiltVoiceConfig",obj("voiceName",voice)))),
                "systemInstruction",obj("parts",arr(obj("text",systemText))),
                "inputAudioTranscription",obj(),"outputAudioTranscription",obj());
        if(!testMode&&!speakOnly)try{
            JSONArray tools=arr(obj("functionDeclarations", com.aqeel.ai.live.ToolDeclarations.buildFunctionDeclarations()));
            if(search)tools.put(obj("googleSearch",obj()));setup.put("tools",tools);
        }catch(JSONException ignored){}
        ws=http.newWebSocket(new Request.Builder().url(url).build(),new WebSocketListener(){
            boolean active(){return !closed.get()&&id==attemptId;}
            @Override public void onOpen(WebSocket s,Response r){if(!active()){s.cancel();return;} s.send(obj("setup",setup).toString());}
            @Override public void onMessage(WebSocket s,String message){if(active())receive(message);}
            @Override public void onMessage(WebSocket s,ByteString bytes){if(active())receive(bytes.utf8());}
            @Override public void onFailure(WebSocket s,Throwable t,Response r){if(active())problem(id,r!=null?r.code():0,t==null?"Connection failed":t.getClass().getSimpleName()+": "+t.getMessage());}
            @Override public void onClosing(WebSocket s,int c,String reason){s.close(1000,null);if(active())problem(id,c,reason);}
            @Override public void onClosed(WebSocket s,int c,String reason){if(active())problem(id,c,reason);}
        });
        main.postDelayed(()->{if(!ready()&&!closed.get()&&id==attemptId)problem(id,0,"Setup timed out");},18000);
    }
    private void problem(int id,int code,String reason){
        main.post(()->{
            if(closed.get()||id!=attemptId)return;
            String safe=GeminiErrors.safe(reason,apiKey);
            if(!ready&&retries<2&&!GeminiErrors.terminal(code,safe)){
                retries++;attemptId++;WebSocket old=ws;if(old!=null)old.cancel();
                if(retries==1&&useSearch){post(()->listener.onState("Retrying Live without optional search"));open(effectiveModel,false,voiceName);return;}
                // Enumerate the account's available Live models instead of repeatedly guessing model names.
                final int discovery=attemptId;
                post(()->listener.onState("Checking available Gemini Live models"));
                Request req=new Request.Builder().url("https://generativelanguage.googleapis.com/v1beta/models?pageSize=100").header("x-goog-api-key",apiKey).build();
                http.newBuilder().readTimeout(12,TimeUnit.SECONDS).callTimeout(18,TimeUnit.SECONDS).build().newCall(req).enqueue(new Callback(){
                    public void onFailure(Call c,java.io.IOException e){main.post(()->{if(discovery==attemptId&&!closed.get())fail(GeminiErrors.explain(code,safe,apiKey));});}
                    public void onResponse(Call c,Response r){String chosen=null;int status=r.code();try(Response response=r){
                        if(response.isSuccessful()&&response.body()!=null){
                            JSONArray models=new JSONObject(response.body().string()).optJSONArray("models");
                            int best=0;
                            if(models!=null)for(int i=0;i<models.length();i++){
                                JSONObject m=models.optJSONObject(i);if(m==null)continue;
                                String n=m.optString("name").replaceFirst("^models/","");JSONArray methods=m.optJSONArray("supportedGenerationMethods");
                                if(methods==null||!methods.toString().toLowerCase(java.util.Locale.ROOT).contains("bidigeneratecontent")||n.contains("duplex"))continue;
                                if(n.equals(effectiveModel.replaceFirst("^models/","")))continue;
                                int score=n.equals("gemini-live-1")?100:n.contains("native-audio")?75:n.contains("live")?80:0;
                                if(score>best){chosen=n;best=score;}
                            }
                        }
                    }catch(Exception ignored){}
                    final String next=chosen;
                    main.post(()->{if(discovery!=attemptId||closed.get())return;
                        if(next!=null){open(next,false,voiceName);return;}
                        if(status==401||status==403||status==429){fail(GeminiErrors.explain(status,"ListModels refused the request",apiKey));return;}
                        fail(GeminiErrors.explain(code,safe.isEmpty()?"No alternative compatible Live model was found":safe,apiKey));
                    });}
                });return;
            }
            fail(GeminiErrors.explain(code,safe,apiKey));
        });
    }
    private void receive(String raw){
        if(closed.get())return;
        try{
            JSONObject root=new JSONObject(raw);
            if(root.has("error")){JSONObject e=root.optJSONObject("error");problem(attemptId,e==null?0:e.optInt("code"),e==null?"API error":e.optString("status")+" "+e.optString("message"));return;}
            if(root.has("setupComplete")&&!ready){
                ready=true;if(testMode){post(()->listener.onReady());return;}startPlayback();
                if(speakOnly){turnState=VoiceTurnState.THINKING;post(()->listener.onReady());return;}
                byte[] clip=initialWakeAudio;initialWakeAudio=null;
                if(clip!=null&&clip.length>0){
                    turnState=VoiceTurnState.THINKING;
                    micCaptureWanted=false;
                    post(()->listener.onReady());
                    // Buffered wake utterance is sent in order while live mic stays strictly OFF during Thinking/Speaking.
                    for(int i=0;i<clip.length&&!closed.get();i+=4096){
                        byte[] part=Arrays.copyOfRange(clip,i,Math.min(clip.length,i+4096));
                        send(obj("realtimeInput",obj("audio",obj("mimeType","audio/pcm;rate=16000","data",Base64.encodeToString(part,Base64.NO_WRAP)))));
                    }
                    send(obj("realtimeInput",obj("audioStreamEnd",true)));
                    Arrays.fill(clip,(byte)0);
                    post(()->listener.onState("Thinking"));
                } else {
                    turnState=VoiceTurnState.LISTENING;
                    synchronized(micLock){micCaptureWanted=!muted;micLock.notifyAll();}
                    post(()->listener.onReady());
                }
                startMic();return;
            }
            if(root.has("goAway"))post(()->listener.onState("Session ending soon. Reconnect if needed."));
            JSONObject cancel=root.optJSONObject("toolCallCancellation");if(cancel!=null){JSONArray ids=cancel.optJSONArray("ids");post(()->listener.onCancel(ids));}
            JSONObject content=root.optJSONObject("serverContent");
            if(content!=null){
                // Anti-interruption (zero automatic barge-in): never interrupt AI while Thinking or Speaking.
                if(content.optBoolean("interrupted")&&turnState==VoiceTurnState.LISTENING){
                    playQueue.clear();playGeneration++;post(()->{listener.onInterrupted();listener.onState("Listening");});
                }
                JSONObject in=content.optJSONObject("inputTranscription"),out=content.optJSONObject("outputTranscription");
                if(in!=null){
                    String t=in.optString("text");
                    boolean finished=in.optBoolean("finished",false);
                    if(!t.isEmpty())turnTranscript.append(t);
                    if(finished){
                        String trimmed=turnTranscript.toString().trim();
                        if(trimmed.length()>=2&&turnState==VoiceTurnState.LISTENING){
                            enterThinkingState(false);
                        } else if(trimmed.length()<2&&turnState==VoiceTurnState.LISTENING){
                            turnTranscript.setLength(0);
                        }
                    }
                    if(!t.isEmpty()||finished)post(()->listener.onInput(t,finished));
                }
                if(out!=null){String t=out.optString("text");if(!t.isEmpty())post(()->listener.onOutput(t));}
                JSONObject turn=content.optJSONObject("modelTurn");
                JSONArray parts=turn==null?null:turn.optJSONArray("parts");
                if(parts!=null) for(int i=0;i<parts.length();i++){
                    JSONObject part=parts.optJSONObject(i);if(part==null||part.optBoolean("thought")) continue;
                    JSONObject blob=part.optJSONObject("inlineData");
                    if(blob!=null&&blob.optString("mimeType").startsWith("audio/pcm")){
                       byte[] samples=Base64.decode(blob.optString("data"),Base64.DEFAULT);
                       if(testMode&&samples.length>0){post(()->listener.onState("Audio verified"));return;}
                       if(android.os.SystemClock.elapsedRealtime()>=quietUntil&&samples.length>0&&samples.length%2==0){
                           turnState=VoiceTurnState.SPEAKING;
                           cooldownEpoch++;
                           synchronized(micLock){micCaptureWanted=false;micLock.notifyAll();}
                           playQueue.offer(samples);
                           post(()->listener.onState("Speaking"));
                       }
                    }
                }
                if(content.optBoolean("turnComplete")){
                    final int ep=++cooldownEpoch;
                    post(()->listener.onTurn());
                    if(!speakOnly&&!testMode)schedulePostSpeechResume(ep);
                }
            }
            JSONObject tool=root.optJSONObject("toolCall");
            JSONArray calls=tool==null?null:tool.optJSONArray("functionCalls");
            if(calls!=null) for(int i=0;i<calls.length();i++){JSONObject c=calls.optJSONObject(i);if(c!=null)post(()->listener.onTool(c));}
        }catch(Exception e){fail("Unexpected Live response. Try reconnecting.");}
    }
    private void enterThinkingState(boolean sendStreamEnd) {
        if (closed.get() || speakOnly || testMode) return;
        cooldownEpoch++;
        turnState = VoiceTurnState.THINKING;
        synchronized (micLock) {
            micCaptureWanted = false;
            micLock.notifyAll();
        }
        level = 0f;
        if (sendStreamEnd && ready()) send(obj("realtimeInput", obj("audioStreamEnd", true)));
        post(() -> listener.onState("Thinking"));
    }

    private void schedulePostSpeechResume(int epoch) {
        main.post(() -> waitPlaybackDrainForResume(epoch, 0));
    }

    private void waitPlaybackDrainForResume(int epoch, int polls) {
        if (closed.get() || epoch != cooldownEpoch || speakOnly || testMode) return;
        if (isAudioActive() && polls < 450) {
            main.postDelayed(() -> waitPlaybackDrainForResume(epoch, polls + 1), 40);
            return;
        }
        // Strict 550ms echo cooldown after full response playback ends before opening mic.
        main.postDelayed(() -> {
            if (closed.get() || epoch != cooldownEpoch || speakOnly || testMode) return;
            turnTranscript.setLength(0);
            turnState = VoiceTurnState.LISTENING;
            synchronized (micLock) {
                micCaptureWanted = !muted;
                micLock.notifyAll();
            }
            listener.onState("Listening");
        }, ECHO_COOLDOWN_MS);
    }

    private void startMic(){
        micThread=new Thread(()->{
            AcousticEchoCanceler aec=null;NoiseSuppressor ns=null;
            AudioRecord r=null;
            try {
                int min=AudioRecord.getMinBufferSize(16000,AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT);
                r=new AudioRecord(MediaRecorder.AudioSource.VOICE_COMMUNICATION,16000,AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT,Math.max(6400,min*2));
                if(r.getState()!=AudioRecord.STATE_INITIALIZED)throw new IllegalStateException();
                record=r;
                if(AcousticEchoCanceler.isAvailable()){aec=AcousticEchoCanceler.create(r.getAudioSessionId());if(aec!=null)aec.setEnabled(true);}
                if(NoiseSuppressor.isAvailable()){ns=NoiseSuppressor.create(r.getAudioSessionId());if(ns!=null)ns.setEnabled(true);}
                byte[] buf=new byte[1280];
                boolean recordingActive=false;
                while(!closed.get()){
                    boolean wantCapture;
                    synchronized(micLock){
                        wantCapture=micCaptureWanted&&!muted&&!closed.get();
                        if(!wantCapture){
                            if(recordingActive){
                                try{r.stop();}catch(Exception ignored){}
                                recordingActive=false;
                                micRunning=false;
                                level=0f;
                            }
                            try{micLock.wait(80);}catch(InterruptedException ignored){}
                            continue;
                        }
                    }
                    if(!recordingActive){
                        r.startRecording();
                        recordingActive=true;
                        micRunning=true;
                    }
                    int n=r.read(buf,0,buf.length);
                    if(n<0)throw new IllegalStateException();
                    if(n==0||muted||!micCaptureWanted){level=0f;continue;}
                    double sum=0; for(int i=0;i+1<n;i+=2){int v=(short)((buf[i]&255)|(buf[i+1]<<8));sum+=(double)v*v;}
                    level=(float)Math.min(1,Math.sqrt(sum/Math.max(1,n/2))/5500);if(level>.075f)lastMicSpeech=android.os.SystemClock.elapsedRealtime();
                    if(ws!=null&&ws.queueSize()<256000)send(obj("realtimeInput",obj("audio",obj("mimeType","audio/pcm;rate=16000","data",Base64.encodeToString(Arrays.copyOf(buf,n),Base64.NO_WRAP)))));
                }
            } catch(Exception e){if(!closed.get())fail("Microphone unavailable. Check permission or close other recording apps.");}
            finally{micRunning=false;level=0;if(aec!=null)aec.release();if(ns!=null)ns.release();if(r!=null){try{r.stop();}catch(Exception ignored){}r.release();}record=null;}
        },"aqeel-microphone");micThread.start();
    }
    private void startPlayback(){
        playThread=new Thread(()->{
            AudioTrack a=null;
            try{
                int min=AudioTrack.getMinBufferSize(24000,AudioFormat.CHANNEL_OUT_MONO,AudioFormat.ENCODING_PCM_16BIT);
                int smoothBuf=Math.max(min*4,24000);
                a=new AudioTrack.Builder().setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANT).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
                    .setAudioFormat(new AudioFormat.Builder().setSampleRate(24000).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).setEncoding(AudioFormat.ENCODING_PCM_16BIT).build())
                    .setBufferSizeInBytes(smoothBuf).setTransferMode(AudioTrack.MODE_STREAM).build();
                if(a.getState()!=AudioTrack.STATE_INITIALIZED)throw new IllegalStateException("AudioTrack not initialized");mouthMeter.reset();track=a;a.play();int gen=playGeneration;
                boolean needPrebuffer=true;
                java.io.ByteArrayOutputStream burst=new java.io.ByteArrayOutputStream(8192);
                while(!closed.get()){
                    if(gen!=playGeneration){a.pause();a.flush();mouthMeter.reset();a.play();gen=playGeneration;needPrebuffer=true;}
                    byte[] bytes=playQueue.poll(40,TimeUnit.MILLISECONDS);
                    if(bytes==null){needPrebuffer=true;continue;}
                    burst.reset();
                    burst.write(bytes);
                    // Short jitter prebuffer on utterance start so network arrival gaps never stutter playback.
                    if(needPrebuffer){
                        long preDeadline=android.os.SystemClock.elapsedRealtime()+75L;
                        while(!closed.get()&&gen==playGeneration&&burst.size()<3840){
                            long left=preDeadline-android.os.SystemClock.elapsedRealtime();
                            if(left<=0)break;
                            byte[] extra=playQueue.poll(left,TimeUnit.MILLISECONDS);
                            if(extra!=null)burst.write(extra);
                        }
                        needPrebuffer=false;
                    } else {
                        byte[] next;
                        while(burst.size()<4800&&(next=playQueue.poll())!=null)burst.write(next);
                    }
                    byte[] batch=burst.toByteArray();
                    int pos=0;while(pos<batch.length&&!closed.get()&&gen==playGeneration){
                        int n=a.write(batch,pos,Math.min(2400,batch.length-pos),AudioTrack.WRITE_BLOCKING);if(n<=0)break;mouthMeter.append(batch,pos,n);pos+=n;
                    }
                }
            }catch(Exception e){if(!closed.get())fail("Audio playback failed. Try reconnecting.");}
            finally{if(a!=null){try{a.stop();}catch(Exception ignored){}a.release();}track=null;mouthMeter.reset();}
        },"aqeel-playback");playThread.start();
    }
    void text(String s){
        if(ready()&&!s.trim().isEmpty()){
            if(!speakOnly&&!testMode)enterThinkingState(true);
            send(obj("realtimeInput",obj("text",s)));
        }
    }
    void video(byte[] jpg){if(ready()&&ws!=null&&ws.queueSize()<160000)send(obj("realtimeInput",obj("video",obj("mimeType","image/jpeg","data",Base64.encodeToString(jpg,Base64.NO_WRAP)))));}
    void respond(String id,String name,String result){if(ready())send(obj("toolResponse",obj("functionResponses",arr(obj("id",id,"name",name,"response",obj("result",result))))));}
    private void send(JSONObject o){WebSocket s=ws;if(s!=null&&!closed.get())s.send(o.toString());}
    private void post(Runnable r){main.post(()->{if(!closed.get())r.run();});}
    private void fail(String s){if(closed.get())return;close();main.post(()->listener.onError(s));}
    @Override public void close(){if(!closed.compareAndSet(false,true))return;ready=false;turnState=VoiceTurnState.IDLE;cooldownEpoch++;synchronized(micLock){micCaptureWanted=false;micLock.notifyAll();}initialWakeAudio=null;playQueue.clear();playGeneration++;mouthMeter.reset();
        AudioRecord r=record;if(r!=null)try{r.stop();}catch(Exception ignored){}
        if(playThread!=null)playThread.interrupt();
        WebSocket s=ws;if(s!=null){s.close(1000,"Session ended");}
        http.dispatcher().executorService().shutdown();http.connectionPool().evictAll();
    }
}
