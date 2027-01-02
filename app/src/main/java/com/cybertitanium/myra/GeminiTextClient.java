package com.cybertitanium.myra;

import android.content.Context;
import okhttp3.*;
import org.json.*;
import java.io.IOException;
import java.util.concurrent.TimeUnit;

/** Asynchronous Gemini REST text helper for typed Chat queries when Live voice is idle. */
final class GeminiTextClient {
    interface Callback {
        void onReply(String text);
        void onError(String friendly);
    }

    private static final OkHttpClient HTTP = new OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(45, TimeUnit.SECONDS)
            .build();

    static void ask(Context context, String userText, Callback cb) {
        String timeFallback = PersonalityMode.offlineTimeFallbackReply(userText);
        Prefs prefs = new Prefs(context);
        String key = prefs.secret("gemini");
        if (key.isEmpty()) {
            if (timeFallback != null) {
                ControlLane.ui.post(() -> cb.onReply(timeFallback));
                return;
            }
            ControlLane.ui.post(() -> cb.onError("No Gemini API key configured. Local device commands still work; add your API key in Settings for AI chat."));
            return;
        }
        String model = prefs.get("project_model", "gemini-2.5-flash").replaceFirst("^models/", "");
        String lang = prefs.get("language", "en");
        String memory = prefs.get("memory", "");

        try {
            String assistantName = ProfileStore.assistantName(context);
            String userName = ProfileStore.rawDisplayName(context);
            String sys = PersonalityMode.buildTextSystemInstruction(
                    PersonalityMode.activeId(prefs), assistantName, userName, PersonalityMode.gfName(prefs), lang, memory);
            JSONObject body = new JSONObject()
                    .put("systemInstruction", new JSONObject().put("parts", new JSONArray().put(new JSONObject().put("text", sys))))
                    .put("contents", new JSONArray().put(new JSONObject()
                            .put("role", "user")
                            .put("parts", new JSONArray().put(new JSONObject().put("text", userText)))));

            Request req = new Request.Builder()
                    .url("https://generativelanguage.googleapis.com/v1beta/models/" + model + ":generateContent")
                    .header("x-goog-api-key", key)
                    .post(RequestBody.create(body.toString(), MediaType.get("application/json; charset=utf-8")))
                    .build();

            HTTP.newCall(req).enqueue(new okhttp3.Callback() {
                @Override public void onFailure(Call call, IOException e) {
                    String msg = GeminiErrors.explain(0, GeminiErrors.safe(e.getMessage(), key), key);
                    ControlLane.ui.post(() -> cb.onError(msg));
                }

                @Override public void onResponse(Call call, Response response) {
                    try (Response r = response) {
                        String raw = r.body() != null ? r.body().string() : "";
                        if (!r.isSuccessful()) {
                            String err = GeminiErrors.explain(r.code(), GeminiErrors.safe(raw, key), key);
                            ControlLane.ui.post(() -> cb.onError(err));
                            return;
                        }
                        JSONObject json = new JSONObject(raw);
                        JSONArray candidates = json.optJSONArray("candidates");
                        StringBuilder reply = new StringBuilder();
                        if (candidates != null && candidates.length() > 0) {
                            JSONObject content = candidates.optJSONObject(0).optJSONObject("content");
                            JSONArray parts = content == null ? null : content.optJSONArray("parts");
                            if (parts != null) {
                                for (int i = 0; i < parts.length(); i++) {
                                    String t = parts.optJSONObject(i).optString("text");
                                    if (!t.isEmpty()) reply.append(t);
                                }
                            }
                        }
                        String finalReply = reply.toString().trim();
                        if (finalReply.isEmpty()) finalReply = "Received empty response from Gemini.";
                        String out = finalReply;
                        ControlLane.ui.post(() -> cb.onReply(out));
                    } catch (Exception ex) {
                        ControlLane.ui.post(() -> cb.onError("Could not parse Gemini response."));
                    }
                }
            });
        } catch (Exception e) {
            ControlLane.ui.post(() -> cb.onError("Request failed: " + e.getClass().getSimpleName()));
        }
    }
}
