package com.studamic.app.ui;

import android.content.Context;

import androidx.core.content.ContextCompat;

/**
 * Reads a colour token from the current theme. Every screen goes through here, so a theme change
 * reaches code-drawn views without any of them naming a colour.
 */
public final class Tok {

    private static Context app;
    private static Context current;

    private Tok() {
    }

    public static void init(Context context) {
        app = context.getApplicationContext();
    }

    public static int color(Context context, int attr) {
        Context base = context != null ? context : app;
        if (base == null) {
            return 0xFF000000;
        }
        android.util.TypedValue value = new android.util.TypedValue();
        if (base.getTheme().resolveAttribute(attr, value, true)) {
            if (value.type >= android.util.TypedValue.TYPE_FIRST_COLOR_INT
                    && value.type <= android.util.TypedValue.TYPE_LAST_COLOR_INT) {
                return value.data;
            }
            if (value.resourceId != 0) {
                return ContextCompat.getColor(base, value.resourceId);
            }
        }
        return 0xFF000000;
    }

    /** The screen in front carries the chosen theme, so it is the one colour reads come from. */
    public static void use(Context context) {
        if (context != null) {
            current = context;
        }
    }

    public static int color(int attr) {
        return color(current != null ? current : app, attr);
    }

    public static float dimen(Context context, int attr, float fallback) {
        Context base = context != null ? context : app;
        if (base == null) {
            return fallback;
        }
        android.util.TypedValue value = new android.util.TypedValue();
        if (base.getTheme().resolveAttribute(attr, value, true)
                && value.type == android.util.TypedValue.TYPE_DIMENSION) {
            return android.util.TypedValue.complexToDimension(value.data,
                    base.getResources().getDisplayMetrics());
        }
        return fallback;
    }

    public static boolean bool(Context context, int attr, boolean fallback) {
        Context base = context != null ? context : app;
        if (base == null) {
            return fallback;
        }
        android.util.TypedValue value = new android.util.TypedValue();
        if (base.getTheme().resolveAttribute(attr, value, true)) {
            return value.data != 0;
        }
        return fallback;
    }
}
