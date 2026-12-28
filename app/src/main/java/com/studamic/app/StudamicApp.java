package com.studamic.app;

import com.studamic.app.ui.Tok;
import android.app.Activity;
import android.app.Application;
import android.os.Bundle;
import android.content.Context;
import android.content.res.Configuration;

import androidx.annotation.NonNull;

import com.studamic.app.reminder.ReminderScheduler;
import com.studamic.app.ui.Fmt;
import com.studamic.app.widget.StudamicWidgetProvider;

public class StudamicApp extends Application {


    private static int sVisible;

    /** True while one of our own screens is in front, so the focus check can tell whose screen it is. */
    public static boolean isVisible() {
        return sVisible > 0;
    }

    @Override
    public void onCreate() {
        com.studamic.app.ui.ThemeManager.apply(this);
        com.studamic.app.ui.Tok.init(this);
        super.onCreate();
        try {
            com.google.firebase.FirebaseApp.initializeApp(this);
        } catch (Throwable ignored) {
            // the offline app works without it
        }
        installCrashLog();
        // ستوداميك عربي أولًا، من غير أي لمسة للغة على مستوى النظام وقت الفتح.
        // النداء لـ setApplicationLocales هنا كان بيخلي النظام يعيد تشغيل العملية
        // قبل ما أي شاشة تفتح، وده اللي كان بيخلي أيقونة التطبيق متفتحش.
        com.studamic.app.data.Prefs localePrefs = new com.studamic.app.data.Prefs(this);
        // لو مفتاح التشفير مش متاح، بنقولها مرة واحدة بدل ما نكتب أي حاجة من غير تشفير.
        if (!com.studamic.app.data.Sealed.problem.isEmpty()) {
            try {
                android.widget.Toast.makeText(this, R.string.secure_store_reset,
                        android.widget.Toast.LENGTH_LONG).show();
            } catch (Throwable ignored) {
            }
        }
        if (!localePrefs.arabicMigrated()) {
            if (localePrefs.languageTag().isEmpty()) {
                localePrefs.setLanguageTag("ar");
            }
            localePrefs.setArabicMigrated();
        }
        com.studamic.app.util.AppLocale.init(this);
        Fmt.init(this);
        registerActivityLifecycleCallbacks(new ActivityLifecycleCallbacks() {
            @Override
            public void onActivityCreated(Activity activity, Bundle savedInstanceState) {
            }

            @Override
            public void onActivityStarted(Activity activity) {
                sVisible++;
            }

            @Override
            public void onActivityResumed(Activity activity) {
            }

            @Override
            public void onActivityPaused(Activity activity) {
            }

            @Override
            public void onActivityStopped(Activity activity) {
                sVisible = Math.max(0, sVisible - 1);
            }

            @Override
            public void onActivitySaveInstanceState(Activity activity, Bundle outState) {
            }

            @Override
            public void onActivityDestroyed(Activity activity) {
            }
        });
        com.studamic.app.drive.DriveSyncJob.schedule(this,
                new com.studamic.app.data.Prefs(this).driveAuto()
                        && !com.studamic.app.drive.DriveBackup.signedInEmail(this).isEmpty());
        ReminderScheduler.reschedule(this);
        com.studamic.app.reminder.EveningCheckScheduler.reschedule(this);
        StudamicWidgetProvider.refresh(this);
    }

    @Override
    public void onConfigurationChanged(@NonNull Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        Fmt.init(this);
    }

    /**
     * Keeps the last stack trace in the app's own files so a crash can be sent to us.
     * Silent, local only, never sent anywhere.
     */
    private void installCrashLog() {
        final Thread.UncaughtExceptionHandler previous =
                Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler((thread, throwable) -> {
            com.studamic.app.data.Prefs prefs = new com.studamic.app.data.Prefs(StudamicApp.this);
            // Written down quietly either way; the screen only opens when the person asked for it.
            com.studamic.app.util.CrashLog.record(StudamicApp.this, throwable, prefs.crashLogKeep());
            if (!prefs.crashLogOn()) {
                if (previous != null) {
                    previous.uncaughtException(thread, throwable);
                }
                return;
            }
            // Show a readable screen rather than dropping straight to the launcher.
            try {
                android.content.Intent intent = new android.content.Intent(StudamicApp.this,
                        com.studamic.app.ui.CrashActivity.class);
                intent.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK
                        | android.content.Intent.FLAG_ACTIVITY_CLEAR_TASK);
                android.app.PendingIntent pending = android.app.PendingIntent.getActivity(
                        StudamicApp.this, 0, intent,
                        android.app.PendingIntent.FLAG_UPDATE_CURRENT
                                | android.app.PendingIntent.FLAG_IMMUTABLE);
                android.app.AlarmManager alarms =
                        (android.app.AlarmManager) getSystemService(ALARM_SERVICE);
                if (alarms != null) {
                    alarms.set(android.app.AlarmManager.ELAPSED_REALTIME,
                            android.os.SystemClock.elapsedRealtime() + 250, pending);
                } else {
                    startActivity(intent);
                }
            } catch (Throwable ignored) {
                // if even this fails, fall through to the platform handler
            }
            if (previous != null) {
                previous.uncaughtException(thread, throwable);
            }
        });
    }
}
