package com.aqeel.ai;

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

    private static final int MAX_TOOL_STEPS = 8;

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
            JSONArray contents = new JSONArray().put(new JSONObject()
                    .put("role", "user")
                    .put("parts", new JSONArray().put(new JSONObject().put("text", userText))));
            callWithTools(context.getApplicationContext(), key, model, sys, contents, 0, cb);
        } catch (Exception e) {
            ControlLane.ui.post(() -> cb.onError("Request failed: " + e.getClass().getSimpleName()));
        }
    }

    private static void callWithTools(Context appContext, String key, String model, String sys,
                                      JSONArray contents, int step, Callback cb) {
        try {
            JSONArray tools = new JSONArray().put(new JSONObject()
                    .put("functionDeclarations", com.aqeel.ai.live.ToolDeclarations.buildFunctionDeclarations()));
            JSONObject body = new JSONObject()
                    .put("systemInstruction", new JSONObject().put("parts", new JSONArray().put(new JSONObject().put("text", sys))))
                    .put("tools", tools)
                    .put("contents", contents);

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
                        if (candidates == null || candidates.length() == 0) {
                            ControlLane.ui.post(() -> cb.onReply("Received empty response from Gemini."));
                            return;
                        }
                        JSONObject content = candidates.optJSONObject(0).optJSONObject("content");
                        JSONArray parts = content == null ? null : content.optJSONArray("parts");
                        if (parts == null) {
                            ControlLane.ui.post(() -> cb.onReply("Received empty response from Gemini."));
                            return;
                        }

                        JSONArray functionResponses = new JSONArray();
                        StringBuilder reply = new StringBuilder();
                        boolean hasToolCalls = false;
                        for (int i = 0; i < parts.length(); i++) {
                            JSONObject part = parts.optJSONObject(i);
                            if (part == null) continue;
                            JSONObject fc = part.optJSONObject("functionCall");
                            if (fc != null) {
                                hasToolCalls = true;
                                String fnName = fc.optString("name");
                                JSONObject fnArgs = fc.optJSONObject("args");
                                if (fnArgs == null) fnArgs = new JSONObject();
                                JSONObject result = dispatchChatTool(appContext, fnName, fnArgs);
                                functionResponses.put(new JSONObject().put("functionResponse", new JSONObject()
                                        .put("name", fnName)
                                        .put("response", result)));
                            } else {
                                String t = part.optString("text");
                                if (!t.isEmpty()) reply.append(t);
                            }
                        }

                        if (hasToolCalls && step < MAX_TOOL_STEPS) {
                            contents.put(content);
                            contents.put(new JSONObject()
                                    .put("role", "user")
                                    .put("parts", functionResponses));
                            callWithTools(appContext, key, model, sys, contents, step + 1, cb);
                            return;
                        }

                        String finalReply = reply.toString().trim();
                        if (finalReply.isEmpty()) {
                            finalReply = hasToolCalls
                                    ? "Action step limit reached."
                                    : "Received empty response from Gemini.";
                        }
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

    private static JSONObject dispatchChatTool(Context appContext, String name, JSONObject args) {
        if ("get_current_time".equals(name)) {
            try {
                return new JSONObject()
                        .put("status", "success")
                        .put("result", PersonalityMode.liveTimeToolResult());
            } catch (JSONException ignored) {}
        }
        if ("phone_action".equals(name)) {
            String msg = PhoneActions.run(appContext, args);
            try {
                boolean err = msg.matches("(?is).*(?:পাইনি|পারিনি|পাওয়া যায়নি|পাওয়া যায় না|হয়নি|যায়নি|বন্ধ আছে|চালু করুন|অনুমতি|error|unsupported).*");
                return new JSONObject()
                        .put("status", err ? "error" : "success")
                        .put("message", msg);
            } catch (JSONException ignored) {}
        }
        return com.aqeel.ai.service.AqeelController.getInstance(appContext).dispatch(name, args);
    }
}
