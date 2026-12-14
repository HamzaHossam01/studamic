package com.studamic.app.ui;

import android.content.Context;
import android.graphics.Typeface;
import android.widget.TextView;

import androidx.core.content.res.ResourcesCompat;

import com.studamic.app.R;
import com.studamic.app.data.Prefs;

/**
 * The three calligraphic moments (the wordmark, the streak figure and the stamp word) are drawn in
 * Aref Ruqaa unless the person picks the plain Arabic face in Settings. Everything else keeps its
 * own face either way.
 */
public final class Faces {

    private Faces() {
    }

    public static boolean ruqaa(Context context) {
        return new Prefs(context).ruqaaFace();
    }

    public static Typeface calligraphic(Context context) {
        return ResourcesCompat.getFont(context,
                ruqaa(context) ? R.font.ruqaa_bold : R.font.plex_ar_semibold);
    }

    private static boolean arabic(Context context) {
        return "ar".equals(context.getResources().getConfiguration()
                .getLocales().get(0).getLanguage());
    }

    /** The semibold of the language's own text face, for a chosen label. */
    public static Typeface semibold(Context context) {
        return ResourcesCompat.getFont(context,
                arabic(context) ? R.font.plex_ar_semibold : R.font.plex_semibold);
    }

    /** The regular of the language's own text face. */
    public static Typeface regular(Context context) {
        return ResourcesCompat.getFont(context,
                arabic(context) ? R.font.plex_ar_regular : R.font.plex_regular);
    }

    /** Applies the chosen face, but only to Arabic text: the English wordmark is its own serif. */
    public static void apply(TextView view, boolean arabic) {
        if (view == null || !arabic) {
            return;
        }
        Typeface face = calligraphic(view.getContext());
        if (face != null) {
            view.setTypeface(face);
        }
    }
}
