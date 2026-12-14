package com.studamic.app.overlay;

import android.content.Context;
import android.graphics.PixelFormat;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.WindowManager;
import android.widget.TextView;

import com.studamic.app.R;
import com.studamic.app.timer.TimerEngine;
import com.studamic.app.ui.Fmt;

/**
 * The small timer that floats over other apps. One window at most, added only with the
 * overlay permission, and removed the moment the permission is gone or the session ends.
 */
public final class FloatingTimer {

    private static FloatingTimer instance;

    private final Context app;
    private final WindowManager windowManager;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private View view;
    private TextView time;
    private TextView subject;
    private TextView action;
    private Runnable ticker;

    private FloatingTimer(Context context) {
        this.app = context.getApplicationContext();
        this.windowManager = (WindowManager) app.getSystemService(Context.WINDOW_SERVICE);
    }

    public static boolean isShowing() {
        return instance != null && instance.view != null;
    }

    /** Adds the floating timer if the permission is there. False means it could not show. */
    public static boolean start(Context context) {
        if (context == null || !canDraw(context)) {
            return false;
        }
        if (isShowing()) {
            refresh();
            return true;
        }
        FloatingTimer timer = new FloatingTimer(context);
        if (!timer.add()) {
            return false;
        }
        instance = timer;
        return true;
    }

    public static void stop() {
        if (instance == null) {
            return;
        }
        instance.remove();
        instance = null;
    }

    /** Called on every tick: keeps the time fresh and closes the window if the permission is gone. */
    public static void refresh() {
        if (instance == null) {
            return;
        }
        if (!canDraw(instance.app)) {
            stop();
            return;
        }
        instance.update();
    }

    public static boolean canDraw(Context context) {
        return context != null && Settings.canDrawOverlays(context);
    }

    private boolean add() {
        if (windowManager == null) {
            return false;
        }
        try {
            view = LayoutInflater.from(com.studamic.app.util.AppLocale.wrap(app))
                    .inflate(R.layout.view_floating_timer, null, false);
        } catch (RuntimeException e) {
            return false;
        }
        time = view.findViewById(R.id.floating_time);
        subject = view.findViewById(R.id.floating_subject);
        action = view.findViewById(R.id.floating_action);
        action.setOnClickListener(v -> {
            TimerEngine engine = TimerEngine.get(app);
            if (engine.isRunning()) {
                engine.pause(app);
            } else if (engine.hasSession()) {
                engine.resume(app);
            }
            update();
        });
        view.findViewById(R.id.floating_close).setOnClickListener(v -> stop());

        WindowManager.LayoutParams params = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
                PixelFormat.TRANSLUCENT);
        params.gravity = Gravity.TOP | Gravity.END;
        params.x = (int) (12 * app.getResources().getDisplayMetrics().density);
        params.y = (int) (72 * app.getResources().getDisplayMetrics().density);
        try {
            windowManager.addView(view, params);
        } catch (RuntimeException e) {
            // BadTokenException, SecurityException, or a display that refuses overlays
            view = null;
            return false;
        }
        startTicking();
        update();
        return true;
    }

    private void startTicking() {
        stopTicking();
        ticker = new Runnable() {
            @Override
            public void run() {
                if (instance == null || view == null) {
                    return;
                }
                TimerEngine engine = TimerEngine.get(app);
                if (!engine.hasSession()) {
                    stop();
                    return;
                }
                update();
                handler.postDelayed(this, 1000L);
            }
        };
        handler.post(ticker);
    }

    private void stopTicking() {
        if (ticker != null) {
            handler.removeCallbacks(ticker);
            ticker = null;
        }
    }

    private void update() {
        if (view == null) {
            return;
        }
        TimerEngine engine = TimerEngine.get(app);
        String name = engine.subjectName();
        subject.setText(name == null || name.isEmpty()
                ? app.getString(R.string.floating_free_label) : name);
        time.setText(Fmt.clock(engine.elapsedMs()));
        action.setText(engine.isRunning() ? R.string.notif_action_pause : R.string.notif_action_resume);
    }

    private void remove() {
        stopTicking();
        if (view != null && windowManager != null) {
            try {
                windowManager.removeView(view);
            } catch (RuntimeException ignored) {
                // already detached by the system
            }
        }
        view = null;
        time = null;
        subject = null;
        action = null;
    }
}
