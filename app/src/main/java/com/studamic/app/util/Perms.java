package com.studamic.app.util;

import android.app.AlarmManager;
import android.app.NotificationManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.PowerManager;
import android.provider.Settings;

import androidx.core.content.ContextCompat;

import com.studamic.app.blocker.AppBlockerService;

/** One place that answers "is this permission granted?" and "where do I send him to grant it?". */
public final class Perms {

    private Perms() {
    }

    public static boolean notifications(Context c) {
        if (Build.VERSION.SDK_INT < 33) {
            return true;
        }
        return ContextCompat.checkSelfPermission(c, "android.permission.POST_NOTIFICATIONS")
                == PackageManager.PERMISSION_GRANTED;
    }

    public static boolean calendar(Context c) {
        return ContextCompat.checkSelfPermission(c, "android.permission.READ_CALENDAR")
                == PackageManager.PERMISSION_GRANTED;
    }

    public static boolean accessibility(Context c) {
        return AppBlockerService.isEnabled(c);
    }

    public static boolean dnd(Context c) {
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        return nm != null && nm.isNotificationPolicyAccessGranted();
    }

    public static boolean exactAlarms(Context c) {
        if (Build.VERSION.SDK_INT < 31) {
            return true;
        }
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        return am != null && am.canScheduleExactAlarms();
    }

    public static boolean batteryUnrestricted(Context c) {
        PowerManager pm = (PowerManager) c.getSystemService(Context.POWER_SERVICE);
        return pm != null && pm.isIgnoringBatteryOptimizations(c.getPackageName());
    }

    /**
     * Opens a screen where battery optimisation can actually be changed.
     * Uses the Play-acceptable system list first (no restricted permission), then the app's
     * own details page, then general settings. Returns false when the phone blocks them all.
     */
    public static boolean openBatterySettings(android.app.Activity activity) {
        String pkg = activity.getPackageName();
        Intent[] chain = {
                new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS),
                new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.parse("package:" + pkg)),
                new Intent(Settings.ACTION_SETTINGS)
        };
        for (Intent intent : chain) {
            try {
                if (intent.resolveActivity(activity.getPackageManager()) == null) {
                    continue;
                }
                activity.startActivity(intent);
                return true;
            } catch (android.content.ActivityNotFoundException | SecurityException e) {
                com.studamic.app.util.CrashLog.record(activity, e);
            }
        }
        return false;
    }

    public static Intent settingsIntent(String which, Context c) {
        if ("accessibility".equals(which)) {
            return new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS);
        }
        if ("dnd".equals(which)) {
            return new Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS);
        }
        if ("alarm".equals(which)) {
            if (Build.VERSION.SDK_INT >= 31) {
                return new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                        Uri.parse("package:" + c.getPackageName()));
            }
            return new Intent(Settings.ACTION_SETTINGS);
        }
        if ("battery".equals(which)) {
            Intent intent = new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                    Uri.parse("package:" + c.getPackageName()));
            if (intent.resolveActivity(c.getPackageManager()) == null) {
                intent = new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS);
            }
            return intent;
        }
        return new Intent(Settings.ACTION_SETTINGS);
    }
}
