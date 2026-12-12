package com.studamic.app.focus;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;

import androidx.core.content.ContextCompat;

/**
 * "Phone face down" focus check. Uses the accelerometer and the screen state only:
 * face down, or a locked screen, counts as focused. Screen up and interactive for more
 * than a few seconds counts as one distraction, and the time after that is measured.
 */
public final class FocusMonitor implements SensorEventListener {

    private static final long GRACE_MS = 8000L;

    private static FocusMonitor sInstance;

    private final Context ctx;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private SensorManager sensors;
    private boolean registered;
    private boolean screenOn = true;
    private boolean strict;
    private float z;

    private long activeSince;
    private boolean counted;
    private int episodes;
    private long distractedMs;

    private final BroadcastReceiver screenReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            String action = intent.getAction();
            if (Intent.ACTION_SCREEN_ON.equals(action)) {
                screenOn = true;
            } else if (Intent.ACTION_SCREEN_OFF.equals(action)) {
                screenOn = false;
                activeSince = 0L;
                counted = false;
            }
        }
    };

    private final Runnable ticker = new Runnable() {
        @Override
        public void run() {
            tick();
            if (registered) {
                handler.postDelayed(this, 1000L);
            }
        }
    };

    public static synchronized FocusMonitor get(Context context) {
        if (sInstance == null) {
            sInstance = new FocusMonitor(context.getApplicationContext());
        }
        return sInstance;
    }

    private FocusMonitor(Context context) {
        this.ctx = context;
    }

    public void start(boolean strictMode) {
        if (registered) {
            stop();
        }
        strict = strictMode;
        episodes = 0;
        distractedMs = 0L;
        activeSince = 0L;
        counted = false;
        sensors = (SensorManager) ctx.getSystemService(Context.SENSOR_SERVICE);
        if (sensors != null) {
            Sensor accel = sensors.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
            if (accel != null) {
                sensors.registerListener(this, accel, SensorManager.SENSOR_DELAY_NORMAL);
            }
        }
        IntentFilter filter = new IntentFilter();
        filter.addAction(Intent.ACTION_SCREEN_ON);
        filter.addAction(Intent.ACTION_SCREEN_OFF);
        ContextCompat.registerReceiver(ctx, screenReceiver, filter,
                ContextCompat.RECEIVER_NOT_EXPORTED);
        PowerManager pm = (PowerManager) ctx.getSystemService(Context.POWER_SERVICE);
        screenOn = pm == null || pm.isInteractive();

        registered = true;
        handler.postDelayed(ticker, 1000L);
    }

    public void stop() {
        if (!registered) {
            return;
        }
        registered = false;
        handler.removeCallbacks(ticker);
        if (sensors != null) {
            sensors.unregisterListener(this);
        }
        try {
            ctx.unregisterReceiver(screenReceiver);
        } catch (Exception ignored) {
            // already gone
        }
    }

    public int episodes() {
        return episodes;
    }

    public long distractedMs() {
        return distractedMs;
    }

    /**
     * Zeroes the live counters after the engine has folded them into the session,
     * so a pause followed by a stop cannot count the same distraction twice.
     */
    public void clearCounters() {
        episodes = 0;
        distractedMs = 0L;
        activeSince = 0L;
        counted = false;
    }

    @Override
    public void onSensorChanged(SensorEvent event) {
        if (event.values.length >= 3) {
            z = event.values[2];
        }
    }

    @Override
    public void onAccuracyChanged(Sensor sensor, int accuracy) {
    }

    private void tick() {
        // Strict: any lit screen during a session counts, our own timer screen included.
        // Normal: a lit screen only counts when another app is in front of ours.
        boolean facingUp = z > 3f;
        boolean distracting = strict
                ? screenOn
                : (screenOn && facingUp && !com.studamic.app.StudamicApp.isVisible());
        if (!distracting) {
            activeSince = 0L;
            counted = false;
            return;
        }
        long now = System.currentTimeMillis();
        if (activeSince == 0L) {
            activeSince = now;
            return;
        }
        if (now - activeSince > GRACE_MS) {
            distractedMs += 1000L;
            if (!counted) {
                episodes++;
                counted = true;
            }
        }
    }
}
