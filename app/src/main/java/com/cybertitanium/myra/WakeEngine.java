package com.cybertitanium.myra;

import android.content.Context;
import android.media.*;
import org.vosk.Model;
import org.vosk.Recognizer;
import org.json.JSONObject;

final class WakeEngine implements AutoCloseable {
    interface Listener {
        void ready();
        void capturing();
        void triggered(byte[] audio);
        void failed();
    }

    interface TestListener {
        void onHeard(String partialOrFinal, boolean matched);
        void onError(String message);
    }

    private volatile boolean stopped;
    private volatile AudioRecord recorder;
    private final Thread worker;

    WakeEngine(Context c, Listener listener) {
        worker = new Thread(() -> listen(c.getApplicationContext(), listener), "aqeel-local-wake");
        worker.start();
    }

    private WakeEngine(Context c, TestListener testListener) {
        worker = new Thread(() -> runTest(c.getApplicationContext(), testListener), "aqeel-wake-test");
        worker.start();
    }

    static WakeEngine startTest(Context c, TestListener listener) {
        return new WakeEngine(c, listener);
    }

    private void listen(Context c, Listener l) {
        boolean hit = false, failed = false;
        WakeClip clip = new WakeClip();
        WakeWords.Config cfg = WakeWords.buildConfig(c);
        try (Model model = new Model(WakeModel.path(c).getAbsolutePath());
             Recognizer recognizer = new Recognizer(model, 16000f, cfg.grammarJson)) {
            if (stopped) return;
            int size = Math.max(6400, AudioRecord.getMinBufferSize(16000, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT) * 2);
            recorder = new AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION, 16000, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, size);
            if (recorder.getState() != AudioRecord.STATE_INITIALIZED) throw new IllegalStateException();
            recorder.startRecording();
            if (recorder.getRecordingState() != AudioRecord.RECORDSTATE_RECORDING) throw new IllegalStateException();
            l.ready();
            byte[] buf = new byte[3200];
            int errors = 0, stable = 0;
            while (!stopped) {
                int n = recorder.read(buf, 0, buf.length);
                if (n <= 0) {
                    if (++errors >= 10) throw new IllegalStateException();
                    continue;
                }
                errors = 0;
                clip.add(buf, n);
                if (VoiceStudio.isSpeaking() || PrivateSpeech.isSpeaking()) {
                    stable = 0;
                    continue;
                }
                if (hit) {
                    if (clip.finished()) break;
                    continue;
                }
                boolean end = recognizer.acceptWaveForm(buf, n);
                JSONObject j = new JSONObject(end ? recognizer.getResult() : recognizer.getPartialResult());
                String phrase = j.optString(end ? "text" : "partial").trim();
                boolean matched = WakeWords.matches(phrase, cfg);
                if (matched) {
                    if (end || ++stable >= cfg.requiredStable) {
                        hit = true;
                        clip.trigger();
                        l.capturing();
                    }
                } else {
                    stable = 0;
                }
            }
        } catch (Throwable e) {
            failed = !stopped;
        } finally {
            AudioRecord r = recorder;
            recorder = null;
            if (r != null) {
                try { r.stop(); } catch (Exception ignored) {}
                r.release();
            }
        }
        if (!stopped) {
            if (hit && !failed) l.triggered(clip.clip());
            else if (failed) l.failed();
        }
    }

    private void runTest(Context c, TestListener tl) {
        WakeWords.Config cfg = WakeWords.buildConfig(c);
        try (Model model = new Model(WakeModel.path(c).getAbsolutePath());
             Recognizer recognizer = new Recognizer(model, 16000f, cfg.grammarJson)) {
            int size = Math.max(6400, AudioRecord.getMinBufferSize(16000, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT) * 2);
            recorder = new AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION, 16000, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, size);
            if (recorder.getState() != AudioRecord.STATE_INITIALIZED) throw new IllegalStateException("Microphone unavailable");
            recorder.startRecording();
            byte[] buf = new byte[3200];
            while (!stopped) {
                int n = recorder.read(buf, 0, buf.length);
                if (n <= 0) continue;
                boolean end = recognizer.acceptWaveForm(buf, n);
                JSONObject j = new JSONObject(end ? recognizer.getResult() : recognizer.getPartialResult());
                String phrase = j.optString(end ? "text" : "partial").trim();
                if (!phrase.isEmpty() && !"[unk]".equals(phrase)) {
                    boolean matched = WakeWords.matches(phrase, cfg);
                    ControlLane.ui.post(() -> tl.onHeard(phrase, matched));
                }
            }
        } catch (Throwable e) {
            if (!stopped) {
                String msg = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
                ControlLane.ui.post(() -> tl.onError("Wake test failed: " + msg));
            }
        } finally {
            AudioRecord r = recorder;
            recorder = null;
            if (r != null) {
                try { r.stop(); } catch (Exception ignored) {}
                r.release();
            }
        }
    }

    public void close() {
        stopped = true;
        AudioRecord r = recorder;
        if (r != null) try { r.stop(); } catch (Exception ignored) {}
    }
}
