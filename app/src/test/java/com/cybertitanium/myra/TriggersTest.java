package com.cybertitanium.myra;

import android.content.SharedPreferences;
import org.junit.Test;
import java.lang.reflect.Proxy;
import java.util.*;
import static org.junit.Assert.*;

public class TriggersTest {
    private static Prefs inMemoryPrefs(Map<String, Object> backing) {
        SharedPreferences.Editor ed = (SharedPreferences.Editor) Proxy.newProxyInstance(
                TriggersTest.class.getClassLoader(),
                new Class<?>[]{SharedPreferences.Editor.class},
                (proxy, method, args) -> {
                    String n = method.getName();
                    if ("putBoolean".equals(n)) backing.put((String) args[0], args[1]);
                    else if ("putString".equals(n)) backing.put((String) args[0], args[1]);
                    else if ("putInt".equals(n)) backing.put((String) args[0], args[1]);
                    else if ("remove".equals(n)) backing.remove((String) args[0]);
                    else if ("clear".equals(n)) backing.clear();
                    else if ("commit".equals(n)) return Boolean.TRUE;
                    else if ("apply".equals(n)) return null;
                    return proxy;
                });

        SharedPreferences sp = (SharedPreferences) Proxy.newProxyInstance(
                TriggersTest.class.getClassLoader(),
                new Class<?>[]{SharedPreferences.class},
                (proxy, method, args) -> {
                    String n = method.getName();
                    if ("contains".equals(n)) return backing.containsKey((String) args[0]);
                    if ("getBoolean".equals(n)) {
                        Object v = backing.get((String) args[0]);
                        return v instanceof Boolean ? v : args[1];
                    }
                    if ("getString".equals(n)) {
                        Object v = backing.get((String) args[0]);
                        return v instanceof String ? v : args[1];
                    }
                    if ("getInt".equals(n)) {
                        Object v = backing.get((String) args[0]);
                        return v instanceof Integer ? v : args[1];
                    }
                    if ("edit".equals(n)) return ed;
                    if ("getAll".equals(n)) return backing;
                    return null;
                });
        return new Prefs(sp);
    }

    @Test public void allThreeBuiltInTriggersDefaultStrictlyFalse() {
        assertFalse(TriggerEngine.DEFAULT_CLAP);
        assertFalse(TriggerEngine.DEFAULT_SHAKE);
        assertFalse(TriggerEngine.DEFAULT_NIGHT);

        Prefs prefs = inMemoryPrefs(new HashMap<>());
        TriggerEngine.initDefaults(prefs);

        assertFalse(prefs.flag(TriggerEngine.KEY_CLAP));
        assertFalse(prefs.flag(TriggerEngine.KEY_SHAKE));
        assertFalse(prefs.flag(TriggerEngine.KEY_NIGHT));
    }

    @Test public void legacyUntouchedTrueDefaultsResetToFalseOnceWhileUserChoicesPersist() {
        Map<String, Object> legacy = new HashMap<>();
        legacy.put(TriggerEngine.KEY_CLAP, true);
        legacy.put(TriggerEngine.KEY_SHAKE, false);
        legacy.put(TriggerEngine.KEY_NIGHT, true);

        Prefs prefs = inMemoryPrefs(legacy);
        TriggerEngine.initDefaults(prefs);

        assertFalse(prefs.flag(TriggerEngine.KEY_CLAP));
        assertFalse(prefs.flag(TriggerEngine.KEY_SHAKE));
        assertFalse(prefs.flag(TriggerEngine.KEY_NIGHT));

        // Now user explicitly enables Shake & Night
        prefs.set(TriggerEngine.KEY_USER_TOUCHED, true);
        prefs.set(TriggerEngine.KEY_SHAKE, true);
        prefs.set(TriggerEngine.KEY_NIGHT, true);

        // Subsequent app launches preserve exact user choices
        TriggerEngine.initDefaults(prefs);
        assertFalse(prefs.flag(TriggerEngine.KEY_CLAP));
        assertTrue(prefs.flag(TriggerEngine.KEY_SHAKE));
        assertTrue(prefs.flag(TriggerEngine.KEY_NIGHT));
    }

    @Test public void nightSilenceWindowCoversElevenPmToSevenAm() {
        assertTrue(TriggerEngine.isNightWindowHour(23));
        assertTrue(TriggerEngine.isNightWindowHour(0));
        assertTrue(TriggerEngine.isNightWindowHour(3));
        assertTrue(TriggerEngine.isNightWindowHour(6));
        assertFalse(TriggerEngine.isNightWindowHour(7));
        assertFalse(TriggerEngine.isNightWindowHour(12));
        assertFalse(TriggerEngine.isNightWindowHour(22));
    }
}
