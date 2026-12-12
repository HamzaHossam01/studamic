package com.studamic.app.timer;

import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;

import androidx.core.app.NotificationCompat;

import com.studamic.app.R;
import com.studamic.app.ui.Fmt;
import com.studamic.app.util.Notifications;
import com.studamic.app.widget.StudamicWidgetProvider;

/** Keeps the running session alive in the foreground and shows it in the shade. */
public class TimerService extends Service {

    public static final String ACTION_START = "com.studamic.app.action.START_TIMER";
    public static final String ACTION_STOP_FROM_NOTIFICATION = "com.studamic.app.action.STOP_FROM_NOTIFICATION";
    public static final String ACTION_PAUSE_FROM_NOTIFICATION = "com.studamic.app.action.PAUSE_FROM_NOTIFICATION";
    public static final String ACTION_RESUME_FROM_NOTIFICATION = "com.studamic.app.action.RESUME_FROM_NOTIFICATION";
    public static final String ACTION_PICK_SUBJECT = "com.studamic.app.action.PICK_SUBJECT";

    private Handler handler;
    private Runnable ticker;
    private String lastPhase = "";
    private String lastText = "";
    private int tickCount = 0;

    public static void startService(Context ctx) {
        Intent i = new Intent(ctx, TimerService.class);
        i.setAction(ACTION_START);
        ctx.startForegroundService(i);
    }

    /** Redraws the notification after something changed outside the ticker. */
    public static void update(Context ctx) {
        Intent i = new Intent(ctx, TimerService.class);
        i.setAction(ACTION_START);
        try {
            ctx.startForegroundService(i);
        } catch (RuntimeException ignored) {
            // the service is not allowed to run right now; the next tick will catch up
        }
    }

    public static void stopService(Context ctx, boolean clearNotification) {
        ctx.stopService(new Intent(ctx, TimerService.class));
    }

    @Override
    public void onCreate() {
        super.onCreate();
        handler = new Handler(Looper.getMainLooper());
        Notifications.ensureChannels(this);
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && ACTION_PAUSE_FROM_NOTIFICATION.equals(intent.getAction())) {
            TimerEngine.get(this).pause(this);
            startForeground(Notifications.ID_TIMER, buildNotification());
            startTicking();
            return START_STICKY;
        }
        if (intent != null && ACTION_RESUME_FROM_NOTIFICATION.equals(intent.getAction())) {
            TimerEngine.get(this).resume(this);
            startForeground(Notifications.ID_TIMER, buildNotification());
            startTicking();
            return START_STICKY;
        }
        if (intent != null && ACTION_STOP_FROM_NOTIFICATION.equals(intent.getAction())) {
            boolean stored = TimerEngine.get(this).stop(this);
            if (stored) {
                com.studamic.app.util.Goals.afterSession(this);
            }
            stopSelf();
            return START_NOT_STICKY;
        }
        lastPhase = TimerEngine.get(this).phase();
        startForeground(Notifications.ID_TIMER, buildNotification());
        startTicking();
        if (new com.studamic.app.data.Prefs(this).floatingTimer()) {
            com.studamic.app.overlay.FloatingTimer.start(this);
        }
        StudamicWidgetProvider.refresh(this);
        return START_STICKY;
    }

    private void startTicking() {
        stopTicking();
        ticker = new Runnable() {
            @Override
            public void run() {
                TimerEngine engine = TimerEngine.get(TimerService.this);
                if (!engine.isRunning() && !engine.hasSession()) {
                    stopSelf();
                    return;
                }
                if (!engine.isRunning()) {
                    // paused: the notification stays so it can be resumed from the shade
                    handler.postDelayed(this, 1000L);
                    return;
                }
                engine.tick(TimerService.this);
                if (engine.isPomodoro() && !engine.phase().equals(lastPhase)) {
                    lastPhase = engine.phase();
                    notifyPhaseChange(lastPhase);
                }
                com.studamic.app.overlay.FloatingTimer.refresh();
                String text = notificationText();
                if (!text.equals(lastText)) {
                    lastText = text;
                    NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
                    if (nm != null) {
                        nm.notify(Notifications.ID_TIMER, buildNotification());
                    }
                }
                tickCount++;
                if (tickCount % 10 == 0) {
                    StudamicWidgetProvider.refresh(TimerService.this);
                }
                handler.postDelayed(this, 1000L);
            }
        };
        handler.post(ticker);
    }

    private void stopTicking() {
        if (handler != null && ticker != null) {
            handler.removeCallbacks(ticker);
            ticker = null;
        }
    }

    /** A short alert when a pomodoro phase ends, so the phone buzzes even if the app is closed. */
    private void notifyPhaseChange(String phase) {
        TimerEngine engine = TimerEngine.get(this);
        boolean workDone = TimerEngine.PHASE_BREAK.equals(phase);
        String title = getString(workDone
                ? R.string.notif_phase_work_done_title
                : R.string.notif_phase_break_done_title);
        String text = workDone
                ? getString(R.string.notif_phase_work_done_text,
                        Fmt.num(engine.phaseRemainingMs() / 60000L))
                : getString(R.string.notif_phase_break_done_text, engine.subjectName());
        Notifications.post(this, Notifications.ID_ALERT, Notifications.CHANNEL_ALERTS, title, text);
    }

    private String notificationText() {
        TimerEngine engine = TimerEngine.get(this);
        if (!engine.isRunning() && engine.hasSession()) {
            return getString(R.string.notif_paused, Fmt.clock(engine.elapsedMs()));
        }
        if (engine.isPomodoro()) {
            if (TimerEngine.PHASE_WORK.equals(engine.phase())) {
                return getString(R.string.notif_timer_text_focus, Fmt.clock(engine.phaseRemainingMs()));
            }
            return getString(R.string.notif_timer_text_break, Fmt.clock(engine.phaseRemainingMs()));
        }
        return getString(R.string.notif_timer_text_free, Fmt.clock(engine.elapsedMs()));
    }

    private Notification buildNotification() {
        TimerEngine engine = TimerEngine.get(this);
        String title = engine.subjectName().isEmpty()
                ? getString(R.string.notif_session_title)
                : engine.subjectName();

        PendingIntent contentIntent = Notifications.openApp(this);

        Intent stop = new Intent(this, TimerService.class);
        stop.setAction(ACTION_STOP_FROM_NOTIFICATION);
        PendingIntent stopIntent = PendingIntent.getService(this, 1, stop,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        boolean paused = !engine.isRunning() && engine.hasSession();
        Intent pauseOrResume = new Intent(this, TimerService.class);
        pauseOrResume.setAction(paused ? ACTION_RESUME_FROM_NOTIFICATION : ACTION_PAUSE_FROM_NOTIFICATION);
        PendingIntent pauseIntent = PendingIntent.getService(this, 2, pauseOrResume,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        Intent pick = new Intent(this, com.studamic.app.MainActivity.class);
        pick.putExtra(com.studamic.app.MainActivity.EXTRA_SHORTCUT, "timer");
        pick.putExtra(com.studamic.app.MainActivity.EXTRA_PICK_SUBJECT, true);
        PendingIntent pickIntent = PendingIntent.getActivity(this, 3, pick,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        lastText = notificationText();

        return new NotificationCompat.Builder(this, Notifications.CHANNEL_TIMER)
                .setContentTitle(title)
                .setContentText(lastText)
                .setSmallIcon(R.drawable.ic_notification)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setContentIntent(contentIntent)
                .addAction(0, getString(paused ? R.string.notif_action_resume : R.string.notif_action_pause),
                        pauseIntent)
                .addAction(0, getString(R.string.notif_action_switch), pickIntent)
                .addAction(0, getString(R.string.notif_action_stop), stopIntent)
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .build();
    }

    @Override
    public void onDestroy() {
        com.studamic.app.overlay.FloatingTimer.stop();
        stopTicking();
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
