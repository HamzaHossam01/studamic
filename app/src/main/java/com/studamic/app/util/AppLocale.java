package com.studamic.app.util;

import android.content.Context;
import android.content.res.Configuration;

import com.studamic.app.data.Prefs;

import java.util.Locale;

/**
 * ستوداميك عربي أولًا. كل شاشة بتاخد لغتها من هنا، مش من لغة الجهاز: لو المستخدم
 * ما اختارش لغة، التطبيق بيفتح بالعربي حتى لو الجهاز إنجليزي.
 */
public final class AppLocale {

    private AppLocale() {
    }

    public static String languageTag(Context base) {
        String tag = new Prefs(base).languageTag();
        return tag == null || tag.isEmpty() ? "ar" : tag;
    }

    private static Context sUi;
    private static Context sApp;

    /** Called once from the Application, so background work has a context too. */
    public static void init(Context appContext) {
        try {
            sApp = wrap(appContext);
        } catch (Throwable ignored) {
            // a language problem must never stop the app from opening
            sApp = appContext;
        }
    }

    /**
     * The context text is resolved through: the screen in front when there is one,
     * otherwise the application context. A background job (widget, reminder, overlay)
     * runs with no screen attached, and that used to be a null context and a crash.
     */
    public static Context ui() {
        if (sUi != null) {
            return sUi;
        }
        if (sApp != null) {
            return sApp;
        }
        throw new IllegalStateException("AppLocale.init was never called");
    }

    /** Never throws: used where a label is nicer than a crash. */
    public static String safeText(int res) {
        try {
            return ui().getString(res);
        } catch (Throwable ignored) {
            return "";
        }
    }

    public static String safeText(int res, Object... args) {
        try {
            return ui().getString(res, args);
        } catch (Throwable ignored) {
            return "";
        }
    }

    /** A string in the language the user picked, safe from any thread. */
    public static String text(int res) {
        return ui().getString(res);
    }

    public static String text(int res, Object... args) {
        return ui().getString(res, args);
    }

    public static Context wrap(Context base) {
        try {
            return wrapOrThrow(base);
        } catch (Throwable ignored) {
            return base;
        }
    }

    private static Context wrapOrThrow(Context base) {
        // The approved design uses Latin digits in both languages, so the resource locale
        // asks for the Latin numbering system while staying an Arabic locale for text.
        Locale locale = Locale.forLanguageTag(languageTag(base) + "-u-nu-latn");
        Configuration config = new Configuration(base.getResources().getConfiguration());
        config.setLocale(locale);
        config.setLayoutDirection(locale);
        Context wrapped = base.createConfigurationContext(config);
        sUi = wrapped;
        return wrapped;
    }
}
