package com.studamic.app.backup;

import android.content.Context;

import com.studamic.app.data.Db;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.ZoneId;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Plain-file export and restore. CSV for spreadsheets, JSON for a full backup. */
public final class BackupUtil {

    private static final int FORMAT_VERSION = 1;

    private BackupUtil() {
    }

    public static void writeCsv(Context ctx, OutputStream out) throws Exception {
        StringBuilder sb = new StringBuilder();
        sb.append("date,start,end,duration_minutes,subject,mode\n");
        for (Db.Session s : Db.get(ctx).allSessions()) {
            String date = Instant.ofEpochMilli(s.startMs).atZone(ZoneId.systemDefault())
                    .toLocalDate().toString();
            sb.append(date).append(',')
                    .append(s.startMs).append(',')
                    .append(s.endMs).append(',')
                    .append(Math.round(s.durationMs / 60000.0)).append(',')
                    .append(quote(s.subjectName)).append(',')
                    .append(quote(s.mode)).append('\n');
        }
        out.write(sb.toString().getBytes(StandardCharsets.UTF_8));
        out.flush();
    }

    private static String quote(String value) {
        String v = value == null ? "" : value;
        return '"' + v.replace("\"", "\"\"") + '"';
    }

    public static void writeJson(Context ctx, OutputStream out) throws Exception {
        Db db = Db.get(ctx);
        JSONObject root = new JSONObject();
        root.put("app", "studamic");
        root.put("format", FORMAT_VERSION);
        root.put("exported_at", System.currentTimeMillis());

        JSONArray subjects = new JSONArray();
        for (Db.Subject s : db.subjects()) {
            JSONObject o = new JSONObject();
            o.put("name", s.name);
            o.put("color", s.color);
            subjects.put(o);
        }
        root.put("subjects", subjects);

        JSONArray sessions = new JSONArray();
        for (Db.Session s : db.allSessions()) {
            JSONObject o = new JSONObject();
            o.put("subject", s.subjectName);
            o.put("start", s.startMs);
            o.put("end", s.endMs);
            o.put("duration", s.durationMs);
            o.put("mode", s.mode);
            o.put("points", s.points);
            o.put("distractions", s.distractionCount);
            o.put("distracted", s.distractedMs);
            if (s.intention != null && !s.intention.isEmpty()) {
                o.put("intention", s.intention);
            }
            if (s.note != null && !s.note.isEmpty()) {
                o.put("note", s.note);
            }
            sessions.put(o);
        }
        root.put("sessions", sessions);

        JSONArray tasks = new JSONArray();
        for (Db.TaskItem t : db.allTasks()) {
            JSONObject o = new JSONObject();
            o.put("day", t.day);
            o.put("title", t.title);
            o.put("done", t.done);
            tasks.put(o);
        }
        root.put("tasks", tasks);

        // The weekly plan per subject.
        JSONArray plans = new JSONArray();
        for (java.util.Map.Entry<Long, Integer> e : db.weeklyPlans().entrySet()) {
            Db.Subject subject = db.subject(e.getKey());
            if (subject == null) {
                continue;
            }
            JSONObject o = new JSONObject();
            o.put("subject", subject.name);
            o.put("minutes", e.getValue());
            plans.put(o);
        }
        root.put("weekly_plans", plans);

        // Flashcards, with their review state.
        JSONArray cards = new JSONArray();
        for (Db.Subject subject : db.subjects()) {
            for (Db.Card card : db.cards(subject.id)) {
                JSONObject o = new JSONObject();
                o.put("subject", subject.name);
                o.put("front", card.front);
                o.put("back", card.back);
                cards.put(o);
            }
        }
        root.put("cards", cards);

        // Exams and attendance.
        JSONArray exams = new JSONArray();
        for (Db.Exam exam : db.exams()) {
            Db.Subject subject = db.subject(exam.subjectId);
            JSONObject o = new JSONObject();
            o.put("subject", subject == null ? "" : subject.name);
            o.put("title", exam.title);
            o.put("date", exam.dateMs);
            o.put("units", exam.units);
            exams.put(o);
        }
        root.put("exams", exams);

        JSONArray attendance = new JSONArray();
        android.database.Cursor att = db.getReadableDatabase().rawQuery(
                "SELECT s.name, a.day, a.status FROM attendance a "
                        + "LEFT JOIN subjects s ON s.id = a.subject_id", null);
        while (att.moveToNext()) {
            JSONObject o = new JSONObject();
            o.put("subject", att.isNull(0) ? "" : att.getString(0));
            o.put("day", att.getString(1));
            o.put("status", att.getString(2));
            attendance.put(o);
        }
        att.close();
        root.put("attendance", attendance);

        // Days he protected, and the small settings that belong to his profile.
        JSONArray protectedDays = new JSONArray();
        for (String day : db.protectedDays()) {
            protectedDays.put(day);
        }
        root.put("protected_days", protectedDays);

        com.studamic.app.data.Prefs prefs = new com.studamic.app.data.Prefs(ctx);
        JSONObject settings = new JSONObject();
        settings.put("name", prefs.profileName());
        settings.put("student_type", prefs.studentType());
        settings.put("frame", prefs.frameId());
        settings.put("show_frame", prefs.showFrame());
        settings.put("group_id", prefs.cloudGroup());
        root.put("settings", settings);

        out.write(root.toString().getBytes(StandardCharsets.UTF_8));
        out.flush();
    }

    /** Adds everything in the backup to what is already here. Returns how many rows were added. */
    public static int restore(Context ctx, InputStream in) throws Exception {
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        byte[] chunk = new byte[8192];
        int read;
        while ((read = in.read(chunk)) > 0) {
            buffer.write(chunk, 0, read);
        }
        JSONObject root = new JSONObject(new String(buffer.toByteArray(), StandardCharsets.UTF_8));
        if (!root.has("sessions") && !root.has("subjects")) {
            throw new IllegalArgumentException("not a studamic backup");
        }
        Db db = Db.get(ctx);
        int added = 0;

        JSONArray subjects = root.optJSONArray("subjects");
        if (subjects != null) {
            for (int i = 0; i < subjects.length(); i++) {
                JSONObject o = subjects.getJSONObject(i);
                String name = o.optString("name", "").trim();
                if (name.isEmpty()) {
                    continue;
                }
                if (db.subjectIdByName(name) <= 0L) {
                    db.addSubject(name, o.optInt("color", 0xFF1E6BFF));
                    added++;
                }
            }
        }

        Set<String> seen = new HashSet<>();
        List<Db.Session> existing = db.allSessions();
        for (Db.Session s : existing) {
            seen.add(s.startMs + "|" + s.durationMs + "|" + s.subjectName);
        }

        JSONArray sessions = root.optJSONArray("sessions");
        if (sessions != null) {
            for (int i = 0; i < sessions.length(); i++) {
                JSONObject o = sessions.getJSONObject(i);
                long start = o.optLong("start", 0L);
                long end = o.optLong("end", 0L);
                long duration = o.optLong("duration", 0L);
                String subject = o.optString("subject", "");
                String mode = o.optString("mode", "free");
                if (start <= 0L || duration <= 0L) {
                    continue;
                }
                String key = start + "|" + duration + "|" + subject;
                if (seen.contains(key)) {
                    continue;
                }
                long subjectId = db.subjectIdByName(subject);
                if (subjectId <= 0L && !subject.isEmpty()) {
                    subjectId = db.addSubject(subject, 0xFF9E9E9E);
                }
                long newId = db.addSession(subjectId, start, end, duration, mode,
                        o.optString("intention", ""), -1L,
                        o.optInt("distractions", 0), o.optLong("distracted", 0L),
                        o.optInt("points", 0));
                String note = o.optString("note", "");
                if (newId > 0 && !note.isEmpty()) {
                    db.updateSessionNote(newId, note);
                }
                seen.add(key);
                added++;
            }
        }

        JSONArray tasks = root.optJSONArray("tasks");
        if (tasks != null) {
            for (int i = 0; i < tasks.length(); i++) {
                JSONObject o = tasks.getJSONObject(i);
                String day = o.optString("day", "");
                String title = o.optString("title", "").trim();
                if (day.isEmpty() || title.isEmpty()) {
                    continue;
                }
                if (db.addTaskIfMissing(day, title)) {
                    added++;
                }
            }
        }
        JSONArray plans = root.optJSONArray("weekly_plans");
        if (plans != null) {
            for (int i = 0; i < plans.length(); i++) {
                JSONObject o = plans.getJSONObject(i);
                long id = db.subjectIdByName(o.optString("subject", ""));
                int minutes = o.optInt("minutes", 0);
                if (id > 0L && minutes > 0 && db.weeklyMinutes(id) <= 0) {
                    db.setWeeklyMinutes(id, minutes);
                    added++;
                }
            }
        }

        JSONArray cards = root.optJSONArray("cards");
        if (cards != null) {
            for (int i = 0; i < cards.length(); i++) {
                JSONObject o = cards.getJSONObject(i);
                long id = db.subjectIdByName(o.optString("subject", ""));
                String front = o.optString("front", "").trim();
                String back = o.optString("back", "").trim();
                if (id > 0L && !front.isEmpty() && !hasCard(db, id, front, back)) {
                    db.addCard(id, front, back);
                    added++;
                }
            }
        }

        JSONArray exams = root.optJSONArray("exams");
        if (exams != null) {
            for (int i = 0; i < exams.length(); i++) {
                JSONObject o = exams.getJSONObject(i);
                long id = db.subjectIdByName(o.optString("subject", ""));
                String title = o.optString("title", "").trim();
                long date = o.optLong("date", 0L);
                if (id > 0L && !title.isEmpty() && date > 0L && !hasExam(db, id, title, date)) {
                    db.addExam(id, title, date, o.optInt("units", 1));
                    added++;
                }
            }
        }

        JSONArray attendance = root.optJSONArray("attendance");
        if (attendance != null) {
            for (int i = 0; i < attendance.length(); i++) {
                JSONObject o = attendance.getJSONObject(i);
                long id = db.subjectIdByName(o.optString("subject", ""));
                String day = o.optString("day", "");
                String status = o.optString("status", "");
                if (id > 0L && !day.isEmpty() && !status.isEmpty()) {
                    db.setAttendance(id, day, status);
                    added++;
                }
            }
        }

        JSONArray protectedDays = root.optJSONArray("protected_days");
        if (protectedDays != null) {
            for (int i = 0; i < protectedDays.length(); i++) {
                db.protectDay(protectedDays.getString(i));
            }
        }

        JSONObject settings = root.optJSONObject("settings");
        if (settings != null) {
            com.studamic.app.data.Prefs prefs = new com.studamic.app.data.Prefs(ctx);
            if (prefs.profileName() == null || prefs.profileName().trim().isEmpty()) {
                prefs.setProfileName(settings.optString("name", ""));
            }
            if (prefs.studentType() < 0) {
                prefs.setStudentType(settings.optInt("student_type", 0));
            }
            if (prefs.frameId() == null || prefs.frameId().isEmpty()) {
                prefs.setFrameId(settings.optString("frame", ""));
            }
            if (prefs.cloudGroup() == null || prefs.cloudGroup().isEmpty()) {
                prefs.setCloudGroup(settings.optString("group_id", ""));
            }
        }
        // A restore can bring back exams the evening check speaks about, so the alarms are set
        // again from the state the phone now holds.
        try {
            com.studamic.app.reminder.ReminderScheduler.reschedule(ctx);
            com.studamic.app.reminder.EveningCheckScheduler.reschedule(ctx);
        } catch (Throwable ignored) {
            // a refused alarm never blocks a restore
        }
        return added;
    }

    private static boolean hasCard(Db db, long subjectId, String front, String back) {
        for (Db.Card card : db.cards(subjectId)) {
            if (card.front.trim().equals(front) && card.back.trim().equals(back)) {
                return true;
            }
        }
        return false;
    }

    private static boolean hasExam(Db db, long subjectId, String title, long date) {
        for (Db.Exam exam : db.exams()) {
            if (exam.subjectId == subjectId && exam.title.trim().equals(title)
                    && exam.dateMs == date) {
                return true;
            }
        }
        return false;
    }
}
