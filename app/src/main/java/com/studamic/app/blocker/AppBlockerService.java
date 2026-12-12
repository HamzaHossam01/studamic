package com.studamic.app.blocker;

import android.accessibilityservice.AccessibilityService;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.provider.Settings;
import android.text.TextUtils;
import android.view.accessibility.AccessibilityEvent;

import com.studamic.app.data.Db;
import com.studamic.app.data.Db;
import com.studamic.app.data.Prefs;
import com.studamic.app.timer.TimerEngine;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

public class AppBlockerService extends AccessibilityService {

    /** never intercept these, whatever the user picked */
    private static final Set<String> ALWAYS_ALLOWED = new HashSet<>(Arrays.asList(
            "com.android.dialer",
            "com.google.android.dialer",
            "com.samsung.android.dialer",
            "com.android.phone",
            "com.android.server.telecom",
            "com.android.incallui",
            "com.android.emergency",
            "com.android.settings",
            "com.android.systemui",
            "com.android.permissioncontroller",
            "com.google.android.permissioncontroller",
            "android"
    ));

    private static boolean sOverlayShowing;

    private final android.os.Handler watchHandler =
            new android.os.Handler(android.os.Looper.getMainLooper());
    private final Runnable watchTick = new Runnable() {
        @Override
        public void run() {
            com.studamic.app.focus.StudyWatch.tick(AppBlockerService.this);
            watchHandler.postDelayed(this, 60_000L);
        }
    };

    public static void setOverlayShowing(boolean showing) {
        sOverlayShowing = showing;
    }

    public static boolean isEnabled(Context ctx) {
        String enabled = Settings.Secure.getString(ctx.getContentResolver(),
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
        if (TextUtils.isEmpty(enabled)) {
            return false;
        }
        ComponentName component = new ComponentName(ctx, AppBlockerService.class);
        String flat = component.flattenToString();
        String[] parts = enabled.split(":");
        for (String part : parts) {
            if (part.equalsIgnoreCase(flat)) {
                return true;
            }
        }
        return false;
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
        if (event == null || event.getEventType() != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            return;
        }
        CharSequence pkgName = event.getPackageName();
        if (pkgName == null) {
            return;
        }
        String pkg = pkgName.toString();
        boolean wasStudying = com.studamic.app.focus.StudyWatch.studyingNow(this);
        com.studamic.app.focus.StudyWatch.onForeground(this, pkg);
        boolean isStudying = com.studamic.app.focus.StudyWatch.studyingNow(this);
        if (wasStudying != isStudying && com.studamic.app.cloud.Cloud.signedIn()) {
            com.studamic.app.cloud.Cloud.setStudying(new Prefs(this).cloudGroup(),
                    new Prefs(this).profileName(), isStudying);
        }
        if (pkg.equals(getPackageName()) || ALWAYS_ALLOWED.contains(pkg)) {
            return;
        }
        TimerEngine engine = TimerEngine.get(this);
        if (!engine.isFocusActive()) {
            return;
        }
        Prefs prefs = new Prefs(this);
        if (!prefs.blockedPackages().contains(pkg)) {
            return;
        }
        if (sOverlayShowing) {
            return;
        }
        sOverlayShowing = true;
        Intent overlay = new Intent(this, OverlayActivity.class);
        overlay.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                | Intent.FLAG_ACTIVITY_CLEAR_TOP
                | Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS);
        overlay.putExtra(OverlayActivity.EXTRA_BLOCKED_PACKAGE, pkg);
        try {
            Db.get(this).addDistraction(pkg);
            startActivity(overlay);
        } catch (Exception e) {
            sOverlayShowing = false;
        }
    }

    @Override
    protected void onServiceConnected() {
        super.onServiceConnected();
        watchHandler.removeCallbacks(watchTick);
        watchHandler.postDelayed(watchTick, 60_000L);
    }

    @Override
    public void onDestroy() {
        watchHandler.removeCallbacks(watchTick);
        super.onDestroy();
    }

    @Override
    public void onInterrupt() {
    }
}
