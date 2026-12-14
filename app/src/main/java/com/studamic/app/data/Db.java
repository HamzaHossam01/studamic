package com.studamic.app.data;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.studamic.app.R;

public class Db extends SQLiteOpenHelper {

    /**
     * What a session was called. A session with no subject is a free session and can never be
     * described as a deleted subject; only a real subject that is gone says so.
     */
    private static String sessionSubject(android.database.Cursor c, int nameIndex, int idIndex) {
        if (c.getLong(idIndex) == 0L) {
            return com.studamic.app.util.AppLocale.safeText(R.string.free_time);
        }
        return c.isNull(nameIndex)
                ? com.studamic.app.util.AppLocale.safeText(R.string.subjects_deleted)
                : c.getString(nameIndex);
    }


    private static Db sInstance;

    public static synchronized Db get(Context ctx) {
        if (sInstance == null) {
            sInstance = new Db(ctx.getApplicationContext());
        }
        return sInstance;
    }

    private final Context appCtx;

    /** The application context, so helpers that only get a Db can still read settings. */
    public Context context() {
        return appCtx;
    }

    private Db(Context ctx) {
        super(ctx, "studamic.db", null, 9);
        this.appCtx = ctx;
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE subjects (id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT NOT NULL, color INTEGER NOT NULL, created_at INTEGER NOT NULL)");
        db.execSQL("CREATE TABLE sessions (id INTEGER PRIMARY KEY AUTOINCREMENT, subject_id INTEGER NOT NULL, start_ms INTEGER NOT NULL, end_ms INTEGER NOT NULL, duration_ms INTEGER NOT NULL, mode TEXT NOT NULL, intention TEXT, note TEXT, task_id INTEGER NOT NULL DEFAULT -1, distraction_count INTEGER NOT NULL DEFAULT 0, distracted_ms INTEGER NOT NULL DEFAULT 0, points INTEGER NOT NULL DEFAULT 0)");
        db.execSQL("CREATE TABLE tasks (id INTEGER PRIMARY KEY AUTOINCREMENT, day TEXT NOT NULL, title TEXT NOT NULL, done INTEGER NOT NULL DEFAULT 0, created_at INTEGER NOT NULL, estimate_min INTEGER NOT NULL DEFAULT 0, position INTEGER NOT NULL DEFAULT 0, repeat INTEGER NOT NULL DEFAULT 0, repeat_day INTEGER NOT NULL DEFAULT 0, template_id INTEGER NOT NULL DEFAULT 0)");
        db.execSQL("CREATE INDEX idx_sessions_start ON sessions(start_ms)");
        db.execSQL("CREATE INDEX idx_tasks_day ON tasks(day)");
        db.execSQL("CREATE TABLE IF NOT EXISTS exams (id INTEGER PRIMARY KEY AUTOINCREMENT, subject_id INTEGER NOT NULL, title TEXT NOT NULL, date_ms INTEGER NOT NULL, units INTEGER NOT NULL DEFAULT 1, created_at INTEGER NOT NULL)");
        db.execSQL("CREATE TABLE IF NOT EXISTS attendance (id INTEGER PRIMARY KEY AUTOINCREMENT, subject_id INTEGER NOT NULL, day TEXT NOT NULL, status TEXT NOT NULL)");
        db.execSQL("CREATE TABLE IF NOT EXISTS distractions (id INTEGER PRIMARY KEY AUTOINCREMENT, package TEXT NOT NULL, ts INTEGER NOT NULL)");
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_distractions_ts ON distractions(ts)");
        db.execSQL("CREATE TABLE IF NOT EXISTS subject_plans (subject_id INTEGER PRIMARY KEY, weekly_minutes INTEGER NOT NULL DEFAULT 0)");
        db.execSQL("CREATE TABLE IF NOT EXISTS cards (id INTEGER PRIMARY KEY AUTOINCREMENT, subject_id INTEGER NOT NULL, front TEXT NOT NULL, back TEXT NOT NULL, ease REAL NOT NULL DEFAULT 2.5, interval_days INTEGER NOT NULL DEFAULT 0, due_ms INTEGER NOT NULL, reps INTEGER NOT NULL DEFAULT 0, created_at INTEGER NOT NULL)");
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_cards_due ON cards(due_ms)");
        db.execSQL("CREATE TABLE IF NOT EXISTS meta (key TEXT PRIMARY KEY, value INTEGER NOT NULL DEFAULT 0)");
        db.execSQL("CREATE TABLE IF NOT EXISTS protected_days (day TEXT PRIMARY KEY)");
        db.execSQL("CREATE TABLE IF NOT EXISTS bonus (pair_key TEXT PRIMARY KEY, ts INTEGER NOT NULL, points INTEGER NOT NULL)");
        db.execSQL("CREATE TABLE IF NOT EXISTS exams (id INTEGER PRIMARY KEY AUTOINCREMENT, subject_id INTEGER NOT NULL, title TEXT NOT NULL, date_ms INTEGER NOT NULL, units INTEGER NOT NULL DEFAULT 1, created_at INTEGER NOT NULL)");
        db.execSQL("CREATE TABLE IF NOT EXISTS attendance (id INTEGER PRIMARY KEY AUTOINCREMENT, subject_id INTEGER NOT NULL, day TEXT NOT NULL, status TEXT NOT NULL)");
        db.execSQL("CREATE TABLE IF NOT EXISTS distractions (id INTEGER PRIMARY KEY AUTOINCREMENT, package TEXT NOT NULL, ts INTEGER NOT NULL)");
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_distractions_ts ON distractions(ts)");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        if (oldVersion < 9) {
            db.execSQL("CREATE TABLE IF NOT EXISTS bonus (pair_key TEXT PRIMARY KEY, ts INTEGER NOT NULL, points INTEGER NOT NULL)");
        }
        if (oldVersion < 8) {
            db.execSQL("ALTER TABLE tasks ADD COLUMN repeat INTEGER NOT NULL DEFAULT 0");
            db.execSQL("ALTER TABLE tasks ADD COLUMN repeat_day INTEGER NOT NULL DEFAULT 0");
            db.execSQL("ALTER TABLE tasks ADD COLUMN template_id INTEGER NOT NULL DEFAULT 0");
            db.execSQL("CREATE INDEX IF NOT EXISTS idx_tasks_template ON tasks(template_id)");
        }
        if (oldVersion < 7) {
            db.execSQL("ALTER TABLE tasks ADD COLUMN position INTEGER NOT NULL DEFAULT 0");
        }
        if (oldVersion < 6) {
            db.execSQL("ALTER TABLE sessions ADD COLUMN points INTEGER NOT NULL DEFAULT 0");
            db.execSQL("CREATE TABLE IF NOT EXISTS meta (key TEXT PRIMARY KEY, value INTEGER NOT NULL DEFAULT 0)");
            db.execSQL("CREATE TABLE IF NOT EXISTS protected_days (day TEXT PRIMARY KEY)");
        }
        if (oldVersion < 5) {
            db.execSQL("CREATE TABLE IF NOT EXISTS subject_plans (subject_id INTEGER PRIMARY KEY, weekly_minutes INTEGER NOT NULL DEFAULT 0)");
            db.execSQL("CREATE TABLE IF NOT EXISTS cards (id INTEGER PRIMARY KEY AUTOINCREMENT, subject_id INTEGER NOT NULL, front TEXT NOT NULL, back TEXT NOT NULL, ease REAL NOT NULL DEFAULT 2.5, interval_days INTEGER NOT NULL DEFAULT 0, due_ms INTEGER NOT NULL, reps INTEGER NOT NULL DEFAULT 0, created_at INTEGER NOT NULL)");
            db.execSQL("CREATE INDEX IF NOT EXISTS idx_cards_due ON cards(due_ms)");
        }
        if (oldVersion < 4) {
            db.execSQL("ALTER TABLE sessions ADD COLUMN task_id INTEGER NOT NULL DEFAULT -1");
            db.execSQL("ALTER TABLE sessions ADD COLUMN distraction_count INTEGER NOT NULL DEFAULT 0");
            db.execSQL("ALTER TABLE sessions ADD COLUMN distracted_ms INTEGER NOT NULL DEFAULT 0");
            db.execSQL("ALTER TABLE tasks ADD COLUMN estimate_min INTEGER NOT NULL DEFAULT 0");
        }
        if (oldVersion < 3) {
            db.execSQL("CREATE TABLE IF NOT EXISTS exams (id INTEGER PRIMARY KEY AUTOINCREMENT, subject_id INTEGER NOT NULL, title TEXT NOT NULL, date_ms INTEGER NOT NULL, units INTEGER NOT NULL DEFAULT 1, created_at INTEGER NOT NULL)");
            db.execSQL("CREATE TABLE IF NOT EXISTS attendance (id INTEGER PRIMARY KEY AUTOINCREMENT, subject_id INTEGER NOT NULL, day TEXT NOT NULL, status TEXT NOT NULL)");
        }
        if (oldVersion < 2) {
            db.execSQL("ALTER TABLE sessions ADD COLUMN intention TEXT");
            db.execSQL("ALTER TABLE sessions ADD COLUMN note TEXT");
            db.execSQL("CREATE TABLE IF NOT EXISTS exams (id INTEGER PRIMARY KEY AUTOINCREMENT, subject_id INTEGER NOT NULL, title TEXT NOT NULL, date_ms INTEGER NOT NULL, units INTEGER NOT NULL DEFAULT 1, created_at INTEGER NOT NULL)");
        db.execSQL("CREATE TABLE IF NOT EXISTS attendance (id INTEGER PRIMARY KEY AUTOINCREMENT, subject_id INTEGER NOT NULL, day TEXT NOT NULL, status TEXT NOT NULL)");
        db.execSQL("CREATE TABLE IF NOT EXISTS distractions (id INTEGER PRIMARY KEY AUTOINCREMENT, package TEXT NOT NULL, ts INTEGER NOT NULL)");
            db.execSQL("CREATE INDEX IF NOT EXISTS idx_distractions_ts ON distractions(ts)");
        }
    }

    // ------------------------------------------------------- weekly plan + cards

    public static class Card {
        public long id;
        public long subjectId;
        public String front = "";
        public String back = "";
        public float ease = 2.5f;
        public int intervalDays;
        public long dueMs;
        public int reps;
    }

    public int weeklyMinutes(long subjectId) {
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT weekly_minutes FROM subject_plans WHERE subject_id = ?",
                new String[]{String.valueOf(subjectId)});
        int minutes = 0;
        if (c.moveToFirst()) {
            minutes = c.getInt(0);
        }
        c.close();
        return minutes;
    }

    public void setWeeklyMinutes(long subjectId, int minutes) {
        ContentValues v = new ContentValues();
        v.put("subject_id", subjectId);
        v.put("weekly_minutes", minutes);
        getWritableDatabase().insertWithOnConflict("subject_plans", null, v,
                SQLiteDatabase.CONFLICT_REPLACE);
    }

    /** Weekly minutes per subject id, for the subjects that have a plan. */
    public Map<Long, Integer> weeklyPlans() {
        Map<Long, Integer> out = new LinkedHashMap<>();
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT subject_id, weekly_minutes FROM subject_plans WHERE weekly_minutes > 0", null);
        while (c.moveToNext()) {
            out.put(c.getLong(0), c.getInt(1));
        }
        c.close();
        return out;
    }

    public long addCard(long subjectId, String front, String back) {
        ContentValues v = new ContentValues();
        v.put("subject_id", subjectId);
        v.put("front", front);
        v.put("back", back);
        v.put("due_ms", System.currentTimeMillis());
        v.put("created_at", System.currentTimeMillis());
        return getWritableDatabase().insert("cards", null, v);
    }

    public void updateCard(long id, String front, String back) {
        ContentValues v = new ContentValues();
        v.put("front", front);
        v.put("back", back);
        getWritableDatabase().update("cards", v, "id = ?", new String[]{String.valueOf(id)});
    }

    public void deleteCard(long id) {
        getWritableDatabase().delete("cards", "id = ?", new String[]{String.valueOf(id)});
    }

    public List<Card> cards(long subjectId) {
        List<Card> out = new ArrayList<>();
        String where = subjectId > 0 ? " WHERE subject_id = ?" : "";
        String[] args = subjectId > 0 ? new String[]{String.valueOf(subjectId)} : null;
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT id, subject_id, front, back, ease, interval_days, due_ms, reps FROM cards"
                        + where + " ORDER BY due_ms ASC, id ASC", args);
        while (c.moveToNext()) {
            Card card = new Card();
            card.id = c.getLong(0);
            card.subjectId = c.getLong(1);
            card.front = c.getString(2);
            card.back = c.getString(3);
            card.ease = c.getFloat(4);
            card.intervalDays = c.getInt(5);
            card.dueMs = c.getLong(6);
            card.reps = c.getInt(7);
            out.add(card);
        }
        c.close();
        return out;
    }

    public int dueCards(long subjectId) {
        String where = subjectId > 0 ? " AND subject_id = ?" : "";
        String[] args = subjectId > 0
                ? new String[]{String.valueOf(System.currentTimeMillis()), String.valueOf(subjectId)}
                : new String[]{String.valueOf(System.currentTimeMillis())};
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT COUNT(*) FROM cards WHERE due_ms <= ?" + where, args);
        int count = 0;
        if (c.moveToFirst()) {
            count = c.getInt(0);
        }
        c.close();
        return count;
    }

    /** The review queue: everything due, oldest first. */
    public List<Card> dueQueue(long subjectId, int limit) {
        List<Card> out = new ArrayList<>();
        String where = subjectId > 0 ? " AND subject_id = ?" : "";
        String[] args = subjectId > 0
                ? new String[]{String.valueOf(System.currentTimeMillis()), String.valueOf(subjectId)}
                : new String[]{String.valueOf(System.currentTimeMillis())};
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT id, subject_id, front, back, ease, interval_days, due_ms, reps FROM cards "
                        + "WHERE due_ms <= ?" + where + " ORDER BY due_ms ASC LIMIT " + Math.max(1, limit),
                args);
        while (c.moveToNext()) {
            Card card = new Card();
            card.id = c.getLong(0);
            card.subjectId = c.getLong(1);
            card.front = c.getString(2);
            card.back = c.getString(3);
            card.ease = c.getFloat(4);
            card.intervalDays = c.getInt(5);
            card.dueMs = c.getLong(6);
            card.reps = c.getInt(7);
            out.add(card);
        }
        c.close();
        return out;
    }

    /**
     * A small SM-2: 0 = again, 1 = good, 2 = easy.
     * Again puts the card back in ten minutes and drops the ease a little.
     */
    public void gradeCard(Card card, int grade) {
        float ease = card.ease <= 0f ? 2.5f : card.ease;
        int interval = card.intervalDays;
        long due;
        long now = System.currentTimeMillis();
        if (grade == 0) {
            ease = Math.max(1.3f, ease - 0.2f);
            interval = 0;
            due = now + 10 * 60_000L;
        } else if (grade == 1) {
            interval = interval <= 0 ? 1 : (interval == 1 ? 3 : Math.round(interval * ease));
            due = now + interval * 86_400_000L;
        } else {
            ease = Math.min(3.0f, ease + 0.15f);
            interval = Math.max(1, Math.round(Math.max(1, interval) * ease * 1.3f));
            due = now + interval * 86_400_000L;
        }
        ContentValues v = new ContentValues();
        v.put("ease", ease);
        v.put("interval_days", interval);
        v.put("due_ms", due);
        v.put("reps", card.reps + 1);
        getWritableDatabase().update("cards", v, "id = ?", new String[]{String.valueOf(card.id)});
    }

    // ------------------------------------------------------------------ models

    public static class Subject {
        public final long id;
        public final String name;
        public final int color;

        public Subject(long id, String name, int color) {
            this.id = id;
            this.name = name;
            this.color = color;
        }
    }

    public static class Session {
        public long id;
        public int points;
        public long taskId = -1L;
        public int distractionCount;
        public long distractedMs;
        public long subjectId;
        public long startMs;
        public long endMs;
        public long durationMs;
        public String mode;
        public String intention = "";
        public String note = "";
        public String subjectName = "";
        public int subjectColor = 0xFF9E9E9E;
    }

    public static class TaskItem {
        public long id;
        public String day;
        public String title;
        public boolean done;
        public int estimateMin;
        public long spentMs;
    }

    // ---------------------------------------------------------------- subjects

    public List<Subject> subjects() {
        List<Subject> out = new ArrayList<>();
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT id, name, color FROM subjects ORDER BY id ASC", null);
        while (c.moveToNext()) {
            out.add(new Subject(c.getLong(0), c.getString(1), c.getInt(2)));
        }
        c.close();
        return out;
    }

    public Subject subject(long id) {
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT id, name, color FROM subjects WHERE id = ?", new String[]{String.valueOf(id)});
        Subject s = null;
        if (c.moveToNext()) {
            s = new Subject(c.getLong(0), c.getString(1), c.getInt(2));
        }
        c.close();
        return s;
    }

    public long addSubject(String name, int color) {
        ContentValues v = new ContentValues();
        v.put("name", name);
        v.put("color", color);
        v.put("created_at", System.currentTimeMillis());
        return getWritableDatabase().insert("subjects", null, v);
    }

    public void updateSubject(long id, String name, int color) {
        ContentValues v = new ContentValues();
        v.put("name", name);
        v.put("color", color);
        getWritableDatabase().update("subjects", v, "id = ?", new String[]{String.valueOf(id)});
    }

    public void deleteSubject(long id) {
        getWritableDatabase().delete("subjects", "id = ?", new String[]{String.valueOf(id)});
    }

    // ---------------------------------------------------------------- sessions

    public long addSession(long subjectId, long startMs, long endMs, long durationMs, String mode) {
        return addSession(subjectId, startMs, endMs, durationMs, mode, "");
    }

    public long addSession(long subjectId, long startMs, long endMs, long durationMs, String mode,
                           String intention) {
        ContentValues v = new ContentValues();
        v.put("subject_id", subjectId);
        v.put("start_ms", startMs);
        v.put("end_ms", endMs);
        v.put("duration_ms", durationMs);
        v.put("mode", mode);
        if (intention != null && !intention.trim().isEmpty()) {
            v.put("intention", intention.trim());
        }
        return getWritableDatabase().insert("sessions", null, v);
    }

    /** A session with the task it served and the distraction record. */
    public long addSession(long subjectId, long startMs, long endMs, long durationMs, String mode,
                           String intention, long taskId, int distractionCount, long distractedMs) {
        ContentValues v = new ContentValues();
        v.put("subject_id", subjectId);
        v.put("start_ms", startMs);
        v.put("end_ms", endMs);
        v.put("duration_ms", durationMs);
        v.put("mode", mode);
        if (intention != null && !intention.trim().isEmpty()) {
            v.put("intention", intention.trim());
        }
        v.put("task_id", taskId);
        v.put("distraction_count", distractionCount);
        v.put("distracted_ms", distractedMs);
        return getWritableDatabase().insert("sessions", null, v);
    }

    /** The points a finished session earned, stored with it. */
    public long addSession(long subjectId, long startMs, long endMs, long durationMs, String mode,
                           String intention, long taskId, int distractionCount, long distractedMs,
                           int points) {
        long id = addSession(subjectId, startMs, endMs, durationMs, mode, intention, taskId,
                distractionCount, distractedMs);
        if (points > 0) {
            ContentValues v = new ContentValues();
            v.put("points", points);
            getWritableDatabase().update("sessions", v, "id = ?", new String[]{String.valueOf(id)});
        }
        return id;
    }

    /**
     * Everything the account has earned: the points stored with each finished session plus the
     * bonuses a friend's invite earned. The bonus rows are keyed so one pair can only ever hold
     * one bonus a day, which is what keeps an invite from being farmed.
     */
    /** Every minute ever studied on this phone, all subjects together. */
    public long totalStudyMs() {
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT COALESCE(SUM(duration_ms), 0) FROM sessions", null);
        long total = 0L;
        if (c.moveToFirst()) {
            total = c.getLong(0);
        }
        c.close();
        return total;
    }

    /** How many invitations to study this account answered, which is what the title counts. */
    public int answeredInvites() {
        Cursor c = getReadableDatabase().rawQuery("SELECT COUNT(*) FROM bonus", null);
        int total = 0;
        if (c.moveToFirst()) {
            total = c.getInt(0);
        }
        c.close();
        return total;
    }

    public int pointsTotal() {
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT COALESCE(SUM(points), 0) FROM sessions", null);
        int total = 0;
        if (c.moveToFirst()) {
            total = c.getInt(0);
        }
        c.close();
        Cursor b = getReadableDatabase().rawQuery("SELECT COALESCE(SUM(points), 0) FROM bonus", null);
        if (b.moveToFirst()) {
            total += b.getInt(0);
        }
        b.close();
        return total;
    }

    /**
     * Adds a bonus once. The key is the day plus the friend, so a second invite from the same
     * person the same day is ignored here and cannot pay twice. Returns whether it was added.
     */
    public boolean creditBonus(String pairKey, long ts, int points) {
        if (pairKey == null || pairKey.isEmpty() || points <= 0) {
            return false;
        }
        ContentValues v = new ContentValues();
        v.put("pair_key", pairKey);
        v.put("ts", ts);
        v.put("points", points);
        long id = getWritableDatabase().insertWithOnConflict("bonus", null, v,
                SQLiteDatabase.CONFLICT_IGNORE);
        return id != -1;
    }

    /** The bonus earned on one day, for the day line and the day's totals. */
    public int bonusBetween(long fromMs, long toMs) {
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT COALESCE(SUM(points), 0) FROM bonus WHERE ts >= ? AND ts < ?",
                new String[]{String.valueOf(fromMs), String.valueOf(toMs)});
        int total = 0;
        if (c.moveToFirst()) {
            total = c.getInt(0);
        }
        c.close();
        return total;
    }

    public int pointsBetween(long fromMs, long toMs) {
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT COALESCE(SUM(points), 0) FROM sessions WHERE start_ms >= ? AND start_ms < ?",
                new String[]{String.valueOf(fromMs), String.valueOf(toMs)});
        int total = 0;
        if (c.moveToFirst()) {
            total = c.getInt(0);
        }
        c.close();
        return total;
    }

    /** Sessions that finished without a single distraction. */
    public int cleanSessions() {
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT COUNT(*) FROM sessions WHERE distraction_count = 0", null);
        int count = 0;
        if (c.moveToFirst()) {
            count = c.getInt(0);
        }
        c.close();
        return count;
    }

    /** Total studied time per subject id. */
    public Map<Long, Long> subjectTotals() {
        Map<Long, Long> out = new LinkedHashMap<>();
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT subject_id, SUM(duration_ms) FROM sessions GROUP BY subject_id", null);
        while (c.moveToNext()) {
            out.put(c.getLong(0), c.getLong(1));
        }
        c.close();
        return out;
    }

    public int meta(String key, int fallback) {
        Cursor c = getReadableDatabase().rawQuery("SELECT value FROM meta WHERE key = ?",
                new String[]{key});
        int value = fallback;
        if (c.moveToFirst()) {
            value = c.getInt(0);
        }
        c.close();
        return value;
    }

    public void setMeta(String key, int value) {
        ContentValues v = new ContentValues();
        v.put("key", key);
        v.put("value", value);
        getWritableDatabase().insertWithOnConflict("meta", null, v, SQLiteDatabase.CONFLICT_REPLACE);
    }

    public java.util.Set<String> protectedDays() {
        java.util.Set<String> out = new java.util.HashSet<>();
        Cursor c = getReadableDatabase().rawQuery("SELECT day FROM protected_days", null);
        while (c.moveToNext()) {
            out.add(c.getString(0));
        }
        c.close();
        return out;
    }

    public void protectDay(String day) {
        ContentValues v = new ContentValues();
        v.put("day", day);
        getWritableDatabase().insertWithOnConflict("protected_days", null, v,
                SQLiteDatabase.CONFLICT_IGNORE);
    }

    public void updateSessionNote(long sessionId, String note) {
        ContentValues v = new ContentValues();
        v.put("note", note == null ? "" : note.trim());
        getWritableDatabase().update("sessions", v, "id = ?", new String[]{String.valueOf(sessionId)});
    }

    /** Study time that had an intention set, in ms. */
    /** How many sessions were written with a goal, out of how many were studied. */
    public int[] goalCountsBetween(long fromMs, long toMs) {
        int withGoal = 0;
        int all = 0;
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT CASE WHEN intention IS NOT NULL AND TRIM(intention) <> '' THEN 1 ELSE 0 END "
                        + "FROM sessions WHERE start_ms >= ? AND start_ms < ?",
                new String[]{String.valueOf(fromMs), String.valueOf(toMs)});
        while (c.moveToNext()) {
            all++;
            withGoal += c.getInt(0);
        }
        c.close();
        return new int[]{withGoal, all};
    }

    public long usefulTotalBetween(long fromMs, long toMs) {
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT COALESCE(SUM(duration_ms), 0) FROM sessions "
                        + "WHERE start_ms >= ? AND start_ms < ? AND intention IS NOT NULL AND TRIM(intention) <> ''",
                new String[]{String.valueOf(fromMs), String.valueOf(toMs)});
        long total = 0;
        if (c.moveToNext()) {
            total = c.getLong(0);
        }
        c.close();
        return total;
    }

    public void addDistraction(String pkg) {
        ContentValues v = new ContentValues();
        v.put("package", pkg);
        v.put("ts", System.currentTimeMillis());
        getWritableDatabase().insert("distractions", null, v);
    }

    /** package -> how many times, most frequent first. */
    public Map<String, Integer> distractionsBetween(long fromMs, long toMs) {
        Map<String, Integer> out = new LinkedHashMap<>();
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT package, COUNT(*) AS n FROM distractions WHERE ts >= ? AND ts < ? "
                        + "GROUP BY package ORDER BY n DESC",
                new String[]{String.valueOf(fromMs), String.valueOf(toMs)});
        while (c.moveToNext()) {
            out.put(c.getString(0), c.getInt(1));
        }
        c.close();
        return out;
    }

    /** True once some completed Monday-to-Sunday week met every planned subject's target. */
    public boolean hasFullPlanWeek() {
        java.util.Map<Long, Integer> plans = weeklyPlans();
        if (plans.isEmpty()) {
            return false;
        }
        java.time.ZoneId zone = java.time.ZoneId.systemDefault();
        java.util.Map<String, java.util.Map<Long, Long>> byWeek = new java.util.HashMap<>();
        for (Session session : allSessions()) {
            java.time.LocalDate day = java.time.Instant.ofEpochMilli(session.startMs)
                    .atZone(zone).toLocalDate();
            java.time.LocalDate monday = day.with(java.time.temporal.TemporalAdjusters
                    .previousOrSame(java.time.DayOfWeek.MONDAY));
            java.util.Map<Long, Long> week = byWeek.get(monday.toString());
            if (week == null) {
                week = new java.util.HashMap<>();
                byWeek.put(monday.toString(), week);
            }
            Long had = week.get(session.subjectId);
            week.put(session.subjectId, (had == null ? 0L : had) + session.durationMs);
        }
        java.time.LocalDate thisMonday = java.time.LocalDate.now().with(
                java.time.temporal.TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY));
        for (java.util.Map.Entry<String, java.util.Map<Long, Long>> entry : byWeek.entrySet()) {
            java.time.LocalDate monday = java.time.LocalDate.parse(entry.getKey());
            if (!monday.isBefore(thisMonday)) {
                continue;
            }
            boolean complete = true;
            for (java.util.Map.Entry<Long, Integer> plan : plans.entrySet()) {
                if (plan.getValue() == null || plan.getValue() <= 0) {
                    continue;
                }
                Long had = entry.getValue().get(plan.getKey());
                if ((had == null ? 0L : had) < plan.getValue() * 60_000L) {
                    complete = false;
                    break;
                }
            }
            if (complete) {
                return true;
            }
        }
        return false;
    }

    public List<Session> sessionsBetween(long fromMs, long toMs) {
        List<Session> out = new ArrayList<>();
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT s.id, s.subject_id, s.start_ms, s.end_ms, s.duration_ms, s.mode, sub.name, sub.color, "
                        + "s.intention, s.note, s.task_id, s.distraction_count, s.distracted_ms, s.points "
                        + "FROM sessions s LEFT JOIN subjects sub ON sub.id = s.subject_id "
                        + "WHERE s.start_ms >= ? AND s.start_ms < ? ORDER BY s.start_ms DESC",
                new String[]{String.valueOf(fromMs), String.valueOf(toMs)});
        while (c.moveToNext()) {
            Session s = new Session();
            s.id = c.getLong(0);
            s.subjectId = c.getLong(1);
            s.startMs = c.getLong(2);
            s.endMs = c.getLong(3);
            s.durationMs = c.getLong(4);
            s.mode = c.getString(5);
            s.subjectName = sessionSubject(c, 6, 1);
            s.subjectColor = c.isNull(7) ? 0xFF9E9E9E : c.getInt(7);
            s.intention = c.isNull(8) ? "" : c.getString(8);
            s.note = c.isNull(9) ? "" : c.getString(9);
            s.taskId = c.getLong(10);
            s.distractionCount = c.getInt(11);
            s.distractedMs = c.getLong(12);
            s.points = c.getInt(13);
            out.add(s);
        }
        c.close();
        return out;
    }

    public List<Session> sessionsOnDay(LocalDate day) {
        ZoneId z = ZoneId.systemDefault();
        long from = day.atStartOfDay(z).toInstant().toEpochMilli();
        long to = day.plusDays(1).atStartOfDay(z).toInstant().toEpochMilli();
        return sessionsBetween(from, to);
    }

    public List<Session> recentSessions(int limit) {
        List<Session> out = new ArrayList<>();
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT s.id, s.subject_id, s.start_ms, s.end_ms, s.duration_ms, s.mode, sub.name, sub.color, "
                        + "s.intention, s.note, s.task_id, s.distraction_count, s.distracted_ms "
                        + "FROM sessions s LEFT JOIN subjects sub ON sub.id = s.subject_id "
                        + "ORDER BY s.start_ms DESC LIMIT " + Math.max(1, limit), null);
        while (c.moveToNext()) {
            Session s = new Session();
            s.id = c.getLong(0);
            s.subjectId = c.getLong(1);
            s.startMs = c.getLong(2);
            s.endMs = c.getLong(3);
            s.durationMs = c.getLong(4);
            s.mode = c.getString(5);
            s.subjectName = sessionSubject(c, 6, 1);
            s.subjectColor = c.isNull(7) ? 0xFF9E9E9E : c.getInt(7);
            s.intention = c.isNull(8) ? "" : c.getString(8);
            s.note = c.isNull(9) ? "" : c.getString(9);
            s.taskId = c.getLong(10);
            s.distractionCount = c.getInt(11);
            s.distractedMs = c.getLong(12);
            out.add(s);
        }
        c.close();
        return out;
    }

    public long totalBetween(long fromMs, long toMs) {
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT COALESCE(SUM(duration_ms), 0) FROM sessions WHERE start_ms >= ? AND start_ms < ?",
                new String[]{String.valueOf(fromMs), String.valueOf(toMs)});
        long total = 0;
        if (c.moveToNext()) {
            total = c.getLong(0);
        }
        c.close();
        return total;
    }

    /** Time actually spent studying: the session length minus the distracted part. */
    public long studiedBetween(long fromMs, long toMs) {
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT COALESCE(SUM(duration_ms - distracted_ms), 0) FROM sessions "
                        + "WHERE start_ms >= ? AND start_ms < ?",
                new String[]{String.valueOf(fromMs), String.valueOf(toMs)});
        long total = 0;
        if (c.moveToNext()) {
            total = c.getLong(0);
        }
        c.close();
        return total;
    }

    public Map<String, Long> perSubjectBetween(long fromMs, long toMs) {
        Map<String, Long> out = new LinkedHashMap<>();
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT sub.name AS n, SUM(s.duration_ms) AS d, s.subject_id AS sid "
                        + "FROM sessions s LEFT JOIN subjects sub ON sub.id = s.subject_id "
                        + "WHERE s.start_ms >= ? AND s.start_ms < ? GROUP BY s.subject_id, sub.name ORDER BY d DESC",
                new String[]{String.valueOf(fromMs), String.valueOf(toMs)});
        while (c.moveToNext()) {
            String name;
            if (c.getLong(2) == 0L) {
                name = com.studamic.app.util.AppLocale.safeText(R.string.free_time);
            } else {
                name = c.isNull(0) ? com.studamic.app.util.AppLocale.safeText(R.string.subjects_deleted) : c.getString(0);
            }
            out.put(name, c.getLong(1));
        }
        c.close();
        return out;
    }

    public Map<String, Long> perSubjectOnDay(LocalDate day) {
        ZoneId z = ZoneId.systemDefault();
        long from = day.atStartOfDay(z).toInstant().toEpochMilli();
        long to = day.plusDays(1).atStartOfDay(z).toInstant().toEpochMilli();
        return perSubjectBetween(from, to);
    }

    /** day key (yyyy-MM-dd) -> total ms, for every day that has sessions. */
    public Map<LocalDate, Long> dailyTotals() {
        Map<LocalDate, Long> out = new LinkedHashMap<>();
        ZoneId z = ZoneId.systemDefault();
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT start_ms, duration_ms FROM sessions ORDER BY start_ms ASC", null);
        while (c.moveToNext()) {
            LocalDate d = java.time.Instant.ofEpochMilli(c.getLong(0)).atZone(z).toLocalDate();
            Long prev = out.get(d);
            out.put(d, (prev == null ? 0L : prev) + c.getLong(1));
        }
        c.close();
        return out;
    }

    public int sessionCount() {
        Cursor c = getReadableDatabase().rawQuery("SELECT COUNT(*) FROM sessions", null);
        int n = 0;
        if (c.moveToNext()) {
            n = c.getInt(0);
        }
        c.close();
        return n;
    }

    // ------------------------------------------------------------------- tasks

    /** Saves the order the user dragged the day's tasks into. */
    public void setTaskOrder(List<Long> ids) {
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            for (int i = 0; i < ids.size(); i++) {
                ContentValues v = new ContentValues();
                v.put("position", i);
                db.update("tasks", v, "id = ?", new String[]{String.valueOf(ids.get(i))});
            }
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    /** The next free slot at the end of a day's list. */
    private int nextPosition(String day) {
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT COALESCE(MAX(position), -1) + 1 FROM tasks WHERE day = ?",
                new String[]{day});
        int next = 0;
        if (c.moveToFirst()) {
            next = c.getInt(0);
        }
        c.close();
        return next;
    }

    public List<TaskItem> tasks(String day) {
        ensureRecurring(day);
        List<TaskItem> out = new ArrayList<>();
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT t.id, t.day, t.title, t.done, t.estimate_min, "
                        + "(SELECT COALESCE(SUM(s.duration_ms), 0) FROM sessions s WHERE s.task_id = t.id) "
                        + "FROM tasks t WHERE t.day = ? "
                        + "ORDER BY t.done ASC, t.position ASC, t.id ASC",
                new String[]{day});
        while (c.moveToNext()) {
            TaskItem t = new TaskItem();
            t.id = c.getLong(0);
            t.day = c.getString(1);
            t.title = c.getString(2);
            t.done = c.getInt(3) != 0;
            t.estimateMin = c.getInt(4);
            t.spentMs = c.getLong(5);
            out.add(t);
        }
        c.close();
        return out;
    }

    public long addTask(String day, String title) {
        return addTask(day, title, 0);
    }

    public long addTask(String day, String title, int estimateMin) {
        ContentValues v = new ContentValues();
        v.put("day", day);
        v.put("title", title);
        v.put("done", 0);
        v.put("created_at", System.currentTimeMillis());
        v.put("estimate_min", estimateMin);
        v.put("position", nextPosition(day));
        return getWritableDatabase().insert("tasks", null, v);
    }

    /** repeat: 0 once, 1 every day, 2 every week, 3 every month. */
    public long addTask(String day, String title, int estimateMin, int repeat) {
        ContentValues v = new ContentValues();
        v.put("day", day);
        v.put("title", title);
        v.put("done", 0);
        v.put("created_at", System.currentTimeMillis());
        v.put("estimate_min", estimateMin);
        v.put("position", nextPosition(day));
        v.put("repeat", Math.max(0, Math.min(3, repeat)));
        v.put("repeat_day", repeatDayFor(day, repeat));
        return getWritableDatabase().insert("tasks", null, v);
    }

    private static int repeatDayFor(String day, int repeat) {
        try {
            LocalDate date = LocalDate.parse(day);
            if (repeat == 2) {
                return date.getDayOfWeek().getValue();
            }
            if (repeat == 3) {
                return date.getDayOfMonth();
            }
        } catch (Exception ignored) {
            // fall through: a plain once-only task
        }
        return 0;
    }

    /** A repeating task is a template; each day it matches gets its own copy so it can be ticked. */
    private void ensureRecurring(String day) {
        LocalDate date;
        try {
            date = LocalDate.parse(day);
        } catch (Exception e) {
            return;
        }
        SQLiteDatabase db = getWritableDatabase();
        Cursor c = db.rawQuery(
                "SELECT id, day, title, estimate_min, repeat, repeat_day FROM tasks "
                        + "WHERE repeat > 0 AND day <= ?", new String[]{day});
        List<long[]> copies = new ArrayList<>();
        List<String> titles = new ArrayList<>();
        List<Integer> estimates = new ArrayList<>();
        while (c.moveToNext()) {
            long id = c.getLong(0);
            String start = c.getString(1);
            int repeat = c.getInt(4);
            int repeatDay = c.getInt(5);
            if (start != null && start.equals(day)) {
                continue; // the template itself is that day's task
            }
            if (!matches(date, repeat, repeatDay)) {
                continue;
            }
            Cursor has = db.rawQuery(
                    "SELECT 1 FROM tasks WHERE template_id = ? AND day = ? LIMIT 1",
                    new String[]{String.valueOf(id), day});
            boolean exists = has.moveToFirst();
            has.close();
            if (!exists) {
                copies.add(new long[]{id});
                titles.add(c.getString(2));
                estimates.add(c.getInt(3));
            }
        }
        c.close();
        int position = nextPosition(day);
        for (int i = 0; i < copies.size(); i++) {
            ContentValues v = new ContentValues();
            v.put("day", day);
            v.put("title", titles.get(i));
            v.put("done", 0);
            v.put("created_at", System.currentTimeMillis());
            v.put("estimate_min", estimates.get(i));
            v.put("position", position + i);
            v.put("repeat", 0);
            v.put("template_id", copies.get(i)[0]);
            db.insert("tasks", null, v);
        }
    }

    private static boolean matches(LocalDate date, int repeat, int repeatDay) {
        if (repeat == 1) {
            return true;
        }
        if (repeat == 2) {
            return repeatDay >= 1 && repeatDay <= 7
                    && date.getDayOfWeek().getValue() == repeatDay;
        }
        if (repeat == 3) {
            int wanted = repeatDay < 1 ? 1 : repeatDay;
            return date.getDayOfMonth() == Math.min(wanted, date.lengthOfMonth());
        }
        return false;
    }

    public void updateTaskEstimate(long id, int estimateMin) {
        ContentValues v = new ContentValues();
        v.put("estimate_min", estimateMin);
        getWritableDatabase().update("tasks", v, "id = ?", new String[]{String.valueOf(id)});
    }

    /** Time studied against a task, from its sessions. */
    public long taskSpent(long taskId) {
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT COALESCE(SUM(duration_ms), 0) FROM sessions WHERE task_id = ?",
                new String[]{String.valueOf(taskId)});
        long total = 0L;
        if (c.moveToFirst()) {
            total = c.getLong(0);
        }
        c.close();
        return total;
    }

    public int taskEstimate(long taskId) {
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT estimate_min FROM tasks WHERE id = ?",
                new String[]{String.valueOf(taskId)});
        int estimate = 0;
        if (c.moveToFirst()) {
            estimate = c.getInt(0);
        }
        c.close();
        return estimate;
    }

    public String taskTitle(long taskId) {
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT title FROM tasks WHERE id = ?", new String[]{String.valueOf(taskId)});
        String title = "";
        if (c.moveToFirst()) {
            title = c.getString(0);
        }
        c.close();
        return title;
    }

    public void updateTaskTitle(long id, String title) {
        ContentValues v = new ContentValues();
        v.put("title", title);
        getWritableDatabase().update("tasks", v, "id = ?", new String[]{String.valueOf(id)});
    }

    public void setTaskDone(long id, boolean done) {
        ContentValues v = new ContentValues();
        v.put("done", done ? 1 : 0);
        getWritableDatabase().update("tasks", v, "id = ?", new String[]{String.valueOf(id)});
    }

    public void deleteTask(long id) {
        getWritableDatabase().delete("tasks", "id = ?", new String[]{String.valueOf(id)});
    }

    public int moveUndone(String fromDay, String toDay) {
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT id FROM tasks WHERE day = ? AND done = 0", new String[]{fromDay});
        List<Long> ids = new ArrayList<>();
        while (c.moveToNext()) {
            ids.add(c.getLong(0));
        }
        c.close();
        ContentValues v = new ContentValues();
        v.put("day", toDay);
        for (Long id : ids) {
            getWritableDatabase().update("tasks", v, "id = ?", new String[]{String.valueOf(id)});
        }
        return ids.size();
    }

    // ------------------------------------------------------- backup / restore

    /** Every session ever recorded, newest first. */
    public List<Session> allSessions() {
        return sessionsBetween(0L, Long.MAX_VALUE);
    }

    public List<TaskItem> allTasks() {
        List<TaskItem> out = new ArrayList<>();
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT id, day, title, done FROM tasks ORDER BY day ASC, id ASC", null);
        while (c.moveToNext()) {
            TaskItem t = new TaskItem();
            t.id = c.getLong(0);
            t.day = c.getString(1);
            t.title = c.getString(2);
            t.done = c.getInt(3) != 0;
            out.add(t);
        }
        c.close();
        return out;
    }

    public long subjectIdByName(String name) {
        if (name == null || name.trim().isEmpty()) {
            return -1L;
        }
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT id FROM subjects WHERE name = ? LIMIT 1", new String[]{name});
        long id = -1L;
        if (c.moveToNext()) {
            id = c.getLong(0);
        }
        c.close();
        return id;
    }

    /** true when the task was not there before. */
    public boolean addTaskIfMissing(String day, String title) {
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT id FROM tasks WHERE day = ? AND title = ? LIMIT 1", new String[]{day, title});
        boolean exists = c.moveToNext();
        c.close();
        if (exists) {
            return false;
        }
        addTask(day, title);
        return true;
    }

    // ------------------------------------------------------------------- exams

    public static class Exam {
        public long id;
        public long subjectId;
        public String title = "";
        public long dateMs;
        public int units = 1;
        public String subjectName = "";
    }

    public long addExam(long subjectId, String title, long dateMs, int units) {
        ContentValues v = new ContentValues();
        v.put("subject_id", subjectId);
        v.put("title", title);
        v.put("date_ms", dateMs);
        v.put("units", Math.max(1, units));
        v.put("created_at", System.currentTimeMillis());
        return getWritableDatabase().insert("exams", null, v);
    }

    public void deleteExam(long id) {
        getWritableDatabase().delete("exams", "id = ?", new String[]{String.valueOf(id)});
    }

    public List<Exam> exams() {
        List<Exam> out = new ArrayList<>();
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT e.id, e.subject_id, e.title, e.date_ms, e.units, sub.name "
                        + "FROM exams e LEFT JOIN subjects sub ON sub.id = e.subject_id "
                        + "ORDER BY e.date_ms ASC", null);
        while (c.moveToNext()) {
            Exam e = new Exam();
            e.id = c.getLong(0);
            e.subjectId = c.getLong(1);
            e.title = c.getString(2);
            e.dateMs = c.getLong(3);
            e.units = c.getInt(4);
            e.subjectName = c.isNull(5) ? com.studamic.app.util.AppLocale.safeText(R.string.subjects_deleted) : c.getString(5);
            out.add(e);
        }
        c.close();
        return out;
    }

    // -------------------------------------------------------------- attendance

    public static final String ATT_PRESENT = "present";
    public static final String ATT_ABSENT = "absent";
    public static final String ATT_CANCELLED = "cancelled";

    public void setAttendance(long subjectId, String day, String status) {
        getWritableDatabase().delete("attendance", "subject_id = ? AND day = ?",
                new String[]{String.valueOf(subjectId), day});
        ContentValues v = new ContentValues();
        v.put("subject_id", subjectId);
        v.put("day", day);
        v.put("status", status);
        getWritableDatabase().insert("attendance", null, v);
    }

    /** present, absent, cancelled for one subject. */
    public int[] attendanceCounts(long subjectId) {
        int[] out = new int[3];
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT status, COUNT(*) FROM attendance WHERE subject_id = ? GROUP BY status",
                new String[]{String.valueOf(subjectId)});
        while (c.moveToNext()) {
            String status = c.getString(0);
            int n = c.getInt(1);
            if (ATT_PRESENT.equals(status)) {
                out[0] = n;
            } else if (ATT_ABSENT.equals(status)) {
                out[1] = n;
            } else {
                out[2] = n;
            }
        }
        c.close();
        return out;
    }
}
