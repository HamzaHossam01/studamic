package com.studamic.app.timer;

import android.content.Context;
import android.content.SharedPreferences;

import com.studamic.app.data.Db;
import com.studamic.app.data.Prefs;

/**
 * Single source of truth for the running study session.
 * Every field is mirrored into SharedPreferences so the state survives
 * the process being killed while the foreground service holds the timer.
 */
public class TimerEngine {

    public static final String MODE_FREE = "free";
    public static final String MODE_POMODORO = "pomodoro";
    public static final String PHASE_WORK = "work";
    public static final String PHASE_BREAK = "break";

    private static final String SP = "timer_state";

    private static TimerEngine sInstance;

    private final SharedPreferences sp;

    private boolean running;
    private String mode = MODE_FREE;
    private String phase = PHASE_WORK;
    private long subjectId = -1L;
    private String subjectName = "";
    private long sessionStart;
    private long accumulated;
    private long resumeAt;
    private long workMs;
    private long breakMs;
    private int cycles;
    private String intention = "";
    private long lastStoredSessionId = -1L;
    private long taskId = -1L;
    private boolean sessionStrict;
    private int distractionCount;
    private long distractedMs;

    /** What the last finished session recorded, for its summary. */
    public int lastDistractionCount;
    public long lastDistractedMs;
    public long lastStudiedMs;
    public long lastTaskId = -1L;

    public static synchronized TimerEngine get(Context ctx) {
        if (sInstance == null) {
            sInstance = new TimerEngine(ctx.getApplicationContext());
        }
        return sInstance;
    }

    private TimerEngine(Context ctx) {
        sp = ctx.getSharedPreferences(SP, Context.MODE_PRIVATE);
        // Everything this file holds is sealed before it reaches the disk.
        com.studamic.app.data.Safe.convert(sp);
        load();
    }

    // ------------------------------------------------------------- persistence

    private void load() {
        running = com.studamic.app.data.Safe.flag(sp, "running", false);
        mode = com.studamic.app.data.Safe.text(sp, "mode", MODE_FREE);
        phase = com.studamic.app.data.Safe.text(sp, "phase", PHASE_WORK);
        subjectId = com.studamic.app.data.Safe.longNumber(sp, "subject_id", -1L);
        subjectName = com.studamic.app.data.Safe.text(sp, "subject_name", "");
        sessionStart = com.studamic.app.data.Safe.longNumber(sp, "session_start", 0L);
        accumulated = com.studamic.app.data.Safe.longNumber(sp, "accumulated", 0L);
        resumeAt = com.studamic.app.data.Safe.longNumber(sp, "resume_at", 0L);
        workMs = com.studamic.app.data.Safe.longNumber(sp, "work_ms", 0L);
        breakMs = com.studamic.app.data.Safe.longNumber(sp, "break_ms", 0L);
        cycles = com.studamic.app.data.Safe.number(sp, "cycles", 0);
        intention = com.studamic.app.data.Safe.text(sp, "intention", "");
        taskId = com.studamic.app.data.Safe.longNumber(sp, "task_id", -1L);
        sessionStrict = com.studamic.app.data.Safe.flag(sp, "strict_session", false);
    }

    private void save() {
        com.studamic.app.data.Safe.put(sp, "running", String.valueOf(running));
        com.studamic.app.data.Safe.put(sp, "mode", mode);
        com.studamic.app.data.Safe.put(sp, "phase", phase);
        com.studamic.app.data.Safe.put(sp, "subject_id", String.valueOf(subjectId));
        com.studamic.app.data.Safe.put(sp, "subject_name", subjectName);
        com.studamic.app.data.Safe.put(sp, "session_start", String.valueOf(sessionStart));
        com.studamic.app.data.Safe.put(sp, "accumulated", String.valueOf(accumulated));
        com.studamic.app.data.Safe.put(sp, "resume_at", String.valueOf(resumeAt));
        com.studamic.app.data.Safe.put(sp, "work_ms", String.valueOf(workMs));
        com.studamic.app.data.Safe.put(sp, "break_ms", String.valueOf(breakMs));
        com.studamic.app.data.Safe.put(sp, "cycles", String.valueOf(cycles));
        com.studamic.app.data.Safe.put(sp, "intention", intention);
        com.studamic.app.data.Safe.put(sp, "task_id", String.valueOf(taskId));
        com.studamic.app.data.Safe.put(sp, "strict_session", String.valueOf(sessionStrict));
    }

    // ------------------------------------------------------------------ getters

    public boolean isRunning() {
        return running;
    }

    public String mode() {
        return mode;
    }

    public String phase() {
        return phase;
    }

    public long subjectId() {
        return subjectId;
    }

    /** The planner task this session is for, or -1. */
    public long taskId() {
        return taskId;
    }

    public void setTask(long id) {
        taskId = id;
        save();
    }

    /** Whether this particular session is running under the strict rule. */
    public boolean sessionStrict() {
        return sessionStrict;
    }

    public int distractionCount() {
        return distractionCount;
    }

    public long distractedMs() {
        return distractedMs;
    }

    public String subjectName() {
        return subjectName;
    }

    public int cycles() {
        return cycles;
    }

    public long elapsedMs() {
        long e = accumulated;
        if (running) {
            e += Math.max(0L, System.currentTimeMillis() - resumeAt);
        }
        return e;
    }

    public boolean isPomodoro() {
        return MODE_POMODORO.equals(mode);
    }

    /** elapsed within the current phase, capped at the phase length in pomodoro mode */
    public long phaseElapsedMs() {
        long e = elapsedMs();
        if (isPomodoro()) {
            long limit = PHASE_WORK.equals(phase) ? workMs : breakMs;
            if (limit > 0 && e > limit) {
                return limit;
            }
        }
        return e;
    }

    public long phaseRemainingMs() {
        if (!isPomodoro()) {
            return 0L;
        }
        long limit = PHASE_WORK.equals(phase) ? workMs : breakMs;
        return Math.max(0L, limit - elapsedMs());
    }

    /** true while blocked apps should be intercepted */
    public boolean isFocusActive() {
        if (!running) {
            return false;
        }
        if (isPomodoro() && PHASE_BREAK.equals(phase)) {
            return false;
        }
        return true;
    }

    public boolean hasSession() {
        return subjectId >= 0 && (running || accumulated > 0);
    }

    // ------------------------------------------------------------------ control

    public void start(Context ctx, long subjectId, String subjectName, String mode) {
        start(ctx, subjectId, subjectName, mode, "");
    }

    public String intention() {
        return intention;
    }

    /** id of the session row written by the last stop(), or -1. */
    public long lastStoredSessionId() {
        return lastStoredSessionId;
    }

    public void start(Context ctx, long subjectId, String subjectName, String mode, String intention) {
        start(ctx, subjectId, subjectName, mode, intention, new Prefs(ctx).strictFocus());
    }

    public void start(Context ctx, long subjectId, String subjectName, String mode, String intention,
                      boolean strict) {
        if (running) {
            return;
        }
        this.sessionStrict = strict;
        this.intention = intention == null ? "" : intention.trim();
        Prefs prefs = new Prefs(ctx);
        this.mode = mode;
        this.phase = PHASE_WORK;
        this.subjectId = subjectId;
        this.subjectName = subjectName;
        long now = System.currentTimeMillis();
        this.sessionStart = now;
        this.accumulated = 0L;
        // Starting to study is what answers an invitation that is still inside its half hour.
        com.studamic.app.cloud.NudgeSync.onSessionStart(ctx);
        this.resumeAt = now;
        this.workMs = prefs.workMinutes() * 60_000L;
        this.breakMs = prefs.breakMinutes() * 60_000L;
        this.cycles = 0;
        this.running = true;
        this.distractionCount = 0;
        this.distractedMs = 0L;
        prefs.setLastSubjectId(subjectId);
        save();
        startFocusTools(ctx, prefs);
        TimerService.startService(ctx);
        com.studamic.app.dnd.DndController.enableForSession(ctx);
        com.studamic.app.widget.StudamicWidgetProvider.refresh(ctx);
    }

    /** Changes the subject of a running or paused session, keeping the time already studied. */
    public void switchSubject(Context ctx, long subjectId, String subjectName) {
        if (subjectId < 0) {
            return;
        }
        this.subjectId = subjectId;
        this.subjectName = subjectName == null ? "" : subjectName;
        new Prefs(ctx).setLastSubjectId(subjectId);
        save();
        com.studamic.app.widget.StudamicWidgetProvider.refresh(ctx);
        TimerService.update(ctx);
    }

    public void pause(Context ctx) {
        if (!running) {
            return;
        }
        accumulated = elapsedMs();
        running = false;
        captureDistractions(ctx);
        save();
        stopFocusTools(ctx);
        TimerService.stopService(ctx, false);
        com.studamic.app.dnd.DndController.restore(ctx);
        com.studamic.app.widget.StudamicWidgetProvider.refresh(ctx);
    }

    public void resume(Context ctx) {
        if (running) {
            return;
        }
        if (subjectId < 0) {
            return;
        }
        resumeAt = System.currentTimeMillis();
        running = true;
        save();
        startFocusTools(ctx, new Prefs(ctx));
        TimerService.startService(ctx);
        com.studamic.app.dnd.DndController.enableForSession(ctx);
        com.studamic.app.widget.StudamicWidgetProvider.refresh(ctx);
    }

    /**
     * Ends the session, stores it when it lasted more than two seconds,
     * and clears the engine. Returns true when a session was stored.
     */
    public boolean stop(Context ctx) {
        lastStoredSessionId = -1L;
        long elapsed = elapsedMs();
        captureDistractions(ctx);
        // The session is as long as the clock says it was. Time the phone noticed you away is
        // written beside it, never taken off it: a real half hour with two minutes of distraction
        // is a half hour, and a session could never round down to "less than a minute" while the
        // timer in front of you said otherwise.
        long studied = Math.max(0L, elapsed - distractedMs);
        lastDistractionCount = distractionCount;
        lastDistractedMs = distractedMs;
        lastStudiedMs = elapsed;
        lastTaskId = taskId;
        boolean stored = false;
        if (subjectId >= 0 && elapsed >= 2000L) {
            long end = sessionStart + elapsed;
            if (end > System.currentTimeMillis()) {
                end = System.currentTimeMillis();
            }
            int points = com.studamic.app.util.Rewards.pointsFor(studied, distractionCount,
                    sessionStrict);
            lastStoredSessionId = Db.get(ctx).addSession(subjectId, sessionStart, end, elapsed, mode,
                    intention, taskId, distractionCount, distractedMs, points);
            stored = true;
        }
        reset();
        save();
        if (stored) {
            com.studamic.app.drive.DriveSync.afterSession(ctx, studied);
            com.studamic.app.cloud.Cloud.pushProfile(ctx);
        }
        stopFocusTools(ctx);
        TimerService.stopService(ctx, true);
        com.studamic.app.dnd.DndController.restore(ctx);
        com.studamic.app.widget.StudamicWidgetProvider.refresh(ctx);
        if (stored) {
            com.studamic.app.util.Goals.afterSession(ctx);
        }
        return stored;
    }

    public void reset() {
        running = false;
        accumulated = 0L;
        resumeAt = 0L;
        sessionStart = 0L;
        cycles = 0;
        phase = PHASE_WORK;
        subjectName = "";
        subjectId = -1L;
        intention = "";
        intention = "";
        taskId = -1L;
        sessionStrict = false;
        distractionCount = 0;
        distractedMs = 0L;
    }

    /** Pulls the live distraction numbers off the monitor before they are written. */
    private void captureDistractions(Context ctx) {
        com.studamic.app.focus.FocusMonitor monitor =
                com.studamic.app.focus.FocusMonitor.get(ctx);
        distractionCount += monitor.episodes();
        distractedMs += monitor.distractedMs();
        monitor.clearCounters();
    }

    /** Focus sound and the face-down check ride along with the session. */
    private void startFocusTools(Context ctx, Prefs prefs) {
        if (prefs.soundEnabled() && !com.studamic.app.sound.FocusSoundEngine.OFF.equals(prefs.soundType())) {
            com.studamic.app.sound.FocusSoundEngine.get(ctx).start(prefs.soundType(),
                    prefs.soundVolume() / 100f);
        }
        if (prefs.faceDownCheck()) {
            com.studamic.app.focus.FocusMonitor.get(ctx).start(sessionStrict);
        }
    }

    private void stopFocusTools(Context ctx) {
        com.studamic.app.sound.FocusSoundEngine.get(ctx).stop();
        com.studamic.app.focus.FocusMonitor.get(ctx).stop();
    }

    /**
     * Called once a second by the service. Handles pomodoro phase changes and
     * stores the finished work phase as a session.
     */
    public void tick(Context ctx) {
        if (!running || !isPomodoro()) {
            return;
        }
        long elapsed = elapsedMs();
        if (PHASE_WORK.equals(phase)) {
            if (workMs > 0 && elapsed >= workMs) {
                long end = sessionStart + workMs;
                captureDistractions(ctx);
                long studied = Math.max(0L, workMs - distractedMs);
                int points = com.studamic.app.util.Rewards.pointsFor(studied, distractionCount,
                        sessionStrict);
                lastStudiedMs = workMs;
                lastStoredSessionId = Db.get(ctx).addSession(subjectId, sessionStart, end, workMs,
                        MODE_POMODORO, intention, taskId, distractionCount, distractedMs, points);
                distractionCount = 0;
                distractedMs = 0L;
                cycles++;
                phase = PHASE_BREAK;
                long now = System.currentTimeMillis();
                sessionStart = now;
                accumulated = 0L;
                resumeAt = now;
                save();
                com.studamic.app.util.Goals.afterSession(ctx);
                com.studamic.app.widget.StudamicWidgetProvider.refresh(ctx);
            }
        } else {
            if (breakMs > 0 && elapsed >= breakMs) {
                phase = PHASE_WORK;
                long now = System.currentTimeMillis();
                sessionStart = now;
                accumulated = 0L;
                resumeAt = now;
                save();
            }
        }
    }
}
