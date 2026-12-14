package com.studamic.app.ui;

import android.content.Context;

import com.studamic.app.R;
import com.studamic.app.data.Prefs;

/**
 * Which of the four themes the app draws in. The default follows the phone: a phone in light mode
 * gets the light notebook, a phone in dark mode gets the quiet dark. A chosen theme holds until it
 * is changed, and "follow the phone" is always one tap away.
 */
public final class ThemeManager {

    public static final String FOLLOW = "follow";
    public static final String NOTEBOOK = "notebook";
    public static final String QUIET = "quiet";
    public static final String AGED = "aged";
    public static final String GRAPHITE = "graphite";

    private ThemeManager() {
    }

    public static String chosen(Context context) {
        String value = new Prefs(context).themeName();
        return value == null || value.isEmpty() ? FOLLOW : value;
    }

    /** The theme actually drawn, with "follow" resolved against the phone's setting. */
    public static String resolved(Context context) {
        String choice = chosen(context);
        if (!FOLLOW.equals(choice)) {
            return choice;
        }
        return isNight(context) ? QUIET : NOTEBOOK;
    }

    public static int styleRes(Context context) {
        switch (resolved(context)) {
            case QUIET:
                return R.style.Theme_Studamic_Quiet;
            case AGED:
                return R.style.Theme_Studamic_Aged;
            case GRAPHITE:
                return R.style.Theme_Studamic_Graphite;
            case NOTEBOOK:
            default:
                return R.style.Theme_Studamic_Notebook;
        }
    }

    /** Applies the theme to a context before its views are inflated. */
    public static void apply(Context context) {
        context.setTheme(styleRes(context));
        Tok.use(context);
    }

    public static void choose(Context context, String name) {
        new Prefs(context).setThemeName(name);
    }

    private static boolean isNight(Context context) {
        int mode = context.getResources().getConfiguration().uiMode
                & android.content.res.Configuration.UI_MODE_NIGHT_MASK;
        return mode == android.content.res.Configuration.UI_MODE_NIGHT_YES;
    }
}
