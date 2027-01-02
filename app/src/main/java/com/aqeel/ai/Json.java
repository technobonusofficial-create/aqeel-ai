package com.aqeel.ai;
import org.json.*;
public final class Json {
    public static JSONObject obj(Object... items) { JSONObject o=new JSONObject(); try { for(int i=0;i<items.length;i+=2) o.put((String)items[i],items[i+1]); } catch(JSONException e){throw new IllegalArgumentException(e);} return o; }
    public static JSONArray arr(Object... items){ JSONArray a=new JSONArray(); for(Object item:items)a.put(item);return a; }
}
