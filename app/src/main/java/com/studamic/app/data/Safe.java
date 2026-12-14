package com.studamic.app.data;

import android.content.SharedPreferences;

import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/**
 * Reads and writes a preferences file with every value sealed by the phone's own key. A store
 * written before this existed is converted on first open, one value at a time, and each value is
 * opened again before the plain one is replaced, so nothing is lost on the way.
 */
public final class Safe {

    private Safe() {
    }

    public static void convert(SharedPreferences sp) {
        Sealed key = Sealed.get();
        if (key == null) {
            return;
        }
        try {
            Map<String, ?> all = sp.getAll();
            SharedPreferences.Editor batch = null;
            for (Map.Entry<String, ?> entry : all.entrySet()) {
                Object value = entry.getValue();
                if (value instanceof String && Sealed.isSealed((String) value)) {
                    continue;
                }
                String plain = value instanceof Set ? join((Set<?>) value) : String.valueOf(value);
                String sealed = key.seal(plain);
                if (sealed == null) {
                    continue;
                }
                String again = key.open(sealed);
                if (again == null || !again.equals(plain)) {
                    continue;
                }
                if (batch == null) {
                    batch = sp.edit();
                }
                batch.putString(entry.getKey(), sealed);
            }
            if (batch != null) {
                batch.apply();
            }
        } catch (Throwable ignored) {
            // never delete an unreadable store; leave it exactly as it is
        }
    }

    public static String text(SharedPreferences sp, String key, String fallback) {
        String raw;
        try {
            raw = sp.getString(key, null);
        } catch (ClassCastException older) {
            return fallback;
        }
        if (raw == null) {
            return fallback;
        }
        if (Sealed.isSealed(raw)) {
            Sealed key1 = Sealed.get();
            String opened = key1 == null ? null : key1.open(raw);
            return opened == null ? fallback : opened;
        }
        return raw;
    }

    public static void put(SharedPreferences sp, String key, String value) {
        Sealed mine = Sealed.get();
        String sealed = mine == null ? null : mine.seal(value == null ? "" : value);
        if (sealed == null) {
            return;
        }
        sp.edit().putString(key, sealed).apply();
    }

    public static void putSet(SharedPreferences sp, String key, Set<String> values) {
        put(sp, key, join(values == null ? new LinkedHashSet<String>() : values));
    }

    public static Set<String> setOf(SharedPreferences sp, String key, Set<String> fallback) {
        String raw = text(sp, key, null);
        if (raw == null) {
            return fallback;
        }
        Set<String> out = new LinkedHashSet<>();
        for (String part : raw.split("\n")) {
            if (!part.isEmpty()) {
                out.add(part);
            }
        }
        return out;
    }

    public static boolean flag(SharedPreferences sp, String key, boolean fallback) {
        String raw = text(sp, key, null);
        return raw == null ? fallback : Boolean.parseBoolean(raw);
    }

    public static int number(SharedPreferences sp, String key, int fallback) {
        try {
            String raw = text(sp, key, null);
            return raw == null ? fallback : Integer.parseInt(raw.trim());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    public static long longNumber(SharedPreferences sp, String key, long fallback) {
        try {
            String raw = text(sp, key, null);
            return raw == null ? fallback : Long.parseLong(raw.trim());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private static String join(Set<?> values) {
        StringBuilder text = new StringBuilder();
        for (Object value : values) {
            if (text.length() > 0) {
                text.append('\n');
            }
            text.append(value);
        }
        return text.toString();
    }
}
