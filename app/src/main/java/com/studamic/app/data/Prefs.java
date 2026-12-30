package com.studamic.app.data;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.LinkedHashSet;
import java.util.Set;

public class Prefs {

    private final SharedPreferences sp;

    public Prefs(Context ctx) {
        sp = ctx.getApplicationContext().getSharedPreferences("app", Context.MODE_PRIVATE);
        migrate();
    }

    /**
     * Sealed storage. Every value is encrypted with the phone's own key before it is written and
     * opened again when it is read, so the file on the disk carries nothing readable. Values left
     * by an older install are converted on first open, one at a time, and each conversion is
     * checked by opening it again before the old value is replaced.
     */
    private void migrate() {
        Sealed key = Sealed.get();
        if (key == null) {
            return;
        }
        try {
            java.util.Map<String, ?> all = sp.getAll();
            SharedPreferences.Editor batch = null;
            for (java.util.Map.Entry<String, ?> entry : all.entrySet()) {
                Object value = entry.getValue();
                if (value instanceof String && Sealed.isSealed((String) value)) {
                    continue;
                }
                String plain = value instanceof Set
                        ? joinSet((Set<?>) value) : String.valueOf(value);
                String sealed = key.seal(plain);
                if (sealed == null) {
                    continue;
                }
                String again = key.open(sealed);
                if (again == null || !again.equals(plain)) {
                    continue;
                }
                if (batch == null) {
                    batch = sp.edit();
                }
                batch.putString(entry.getKey(), sealed);
            }
            if (batch != null) {
                batch.apply();
            }
        } catch (Throwable ignored) {
            // an unreadable store is never deleted; it is simply left as it is
        }
    }

    private static String joinSet(Set<?> values) {
        StringBuilder text = new StringBuilder();
        for (Object value : values) {
            if (text.length() > 0) {
                text.append('\n');
            }
            text.append(value);
        }
        return text.toString();
    }

    /** The value behind a key, opened if it was sealed and passed through if it was not. */
    private String text(String key, String fallback) {
        String raw;
        try {
            raw = sp.getString(key, null);
        } catch (ClassCastException older) {
            return fallback;
        }
        if (raw == null) {
            return fallback;
        }
        if (Sealed.isSealed(raw)) {
            Sealed mine = Sealed.get();
            String opened = mine == null ? null : mine.open(raw);
            return opened == null ? fallback : opened;
        }
        return raw;
    }

    /** Writes only the sealed form. Nothing is ever stored in the clear. */
    private void put(String key, String value) {
        Sealed mine = Sealed.get();
        String sealed = mine == null ? null : mine.seal(value == null ? "" : value);
        if (sealed == null) {
            return;
        }
        sp.edit().putString(key, sealed).apply();
    }

    private void putSet(String key, Set<String> values) {
        put(key, joinSet(values == null ? new LinkedHashSet<String>() : values));
    }

    private Set<String> setOf(String key, Set<String> fallback) {
        String raw = text(key, null);
        if (raw == null) {
            return fallback;
        }
        Set<String> out = new LinkedHashSet<>();
        for (String part : raw.split("\n")) {
            if (!part.isEmpty()) {
                out.add(part);
            }
        }
        return out;
    }

    private boolean flag(String key, boolean fallback) {
        String raw = text(key, null);
        return raw == null ? fallback : Boolean.parseBoolean(raw);
    }

    private int number(String key, int fallback) {
        String raw = text(key, null);
        try {
            return raw == null ? fallback : Integer.parseInt(raw.trim());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private long longNumber(String key, long fallback) {
        String raw = text(key, null);
        try {
            return raw == null ? fallback : Long.parseLong(raw.trim());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private SharedPreferences.Editor edit() {
        return sp.edit();
    }

    public boolean driveAuto() {
        return flag("drive_auto", false);
    }

    public void setDriveAuto(boolean on) {
        put("drive_auto", String.valueOf(on));
    }

    public String driveEmail() {
        return text("drive_email", "");
    }

    public void setDriveEmail(String email) {
        put("drive_email", String.valueOf(email));
    }

    /**
     * The optional password for the Drive copy, kept sealed with the phone's key. Empty means no
     * password: the file is locked with the key inside the app and restores by itself.
     */
    public String drivePassword() {
        String raw = text("drive_pass", "");
        return raw == null ? "" : raw;
    }

    public void setDrivePassword(String password) {
        put("drive_pass", password == null ? "" : password);
    }

    public boolean hasDrivePassword() {
        return !drivePassword().isEmpty();
    }

    public long driveLastMs() {
        return longNumber("drive_last", 0L);
    }

    public void setDriveLastMs(long ms) {
        put("drive_last", String.valueOf(ms));
    }

    /** Empty when the last upload worked; otherwise why it did not. */
    public String driveLastError() {
        return text("drive_error", "");
    }

    public void setDriveLastError(String reason) {
        put("drive_error", reason == null ? "" : reason);
    }

    public int workMinutes() {
        return number("work_min", 25);
    }

    public void setWorkMinutes(int m) {
        put("work_min", String.valueOf(m));
    }

    public int breakMinutes() {
        return number("break_min", 5);
    }

    public void setBreakMinutes(int m) {
        put("break_min", String.valueOf(m));
    }

    public int goalHours() {
        return number("goal_hours", 3);
    }

    public void setGoalHours(int h) {
        put("goal_hours", String.valueOf(h));
    }

    public String goalNotifiedDay() {
        return text("goal_notified_day", "");
    }

    public void setGoalNotifiedDay(String day) {
        put("goal_notified_day", String.valueOf(day));
    }

    public String soundType() {
        return text("sound_type", "rain");
    }

    public void setSoundType(String type) {
        put("sound_type", String.valueOf(type));
    }

    public int soundVolume() {
        return number("sound_volume", 60);
    }

    public void setSoundVolume(int percent) {
        put("sound_volume", String.valueOf(percent));
    }

    public boolean soundEnabled() {
        return flag("sound_enabled", true);
    }

    public void setSoundEnabled(boolean on) {
        put("sound_enabled", String.valueOf(on));
    }

    /** Off by default: our own timer screen is not a distraction unless this is on. */
    public boolean floatingTimer() {
        return flag("floating_timer", false);
    }

    public void setFloatingTimer(boolean on) {
        put("floating_timer", String.valueOf(on));
    }

    /**
     * The lifetime hours the account already had, so a fresh install still shows them instead
     * of starting from zero. Only ever raised.
     */
    public long lifetimeFloorMs() {
        // a long, not an int: 500 hours is 1.8 billion milliseconds and anything past 597 hours
        // would not fit in an int, so the ladder used to fall back to zero for a heavy user
        return longNumber("lifetime_floor_ms", 0);
    }

    public void setLifetimeFloorMs(long ms) {
        if (ms > lifetimeFloorMs()) {
            put("lifetime_floor_ms", String.valueOf(ms));
        }
    }

    /** Whether this invitation was already shown as a notification. */
    public boolean seenNudge(String id) {
        String all = text("seen_nudges", "");
        return all.contains("|" + id + "|");
    }

    public void markNudgeSeen(String id) {
        String all = text("seen_nudges", "");
        // Only the newest handful are kept: older ids can never match again anyway.
        String next = all + id + "|";
        if (next.length() > 600) {
            next = "|" + next.substring(next.length() - 500);
        }
        put("seen_nudges", next);
    }

    /** Today's studied minutes, kept so a member's row can show them without another read. */
    public long lastDayMinutes() {
        return number("day_minutes", 0);
    }

    public void setLastDayMinutes(long minutes) {
        put("day_minutes", String.valueOf(Math.max(0, minutes)));
    }

    /** On when this person does not want anyone inviting him to study. Off by default. */
    public boolean muteInvites() {
        return flag("mute_invites", false);
    }

    public void setMuteInvites(boolean on) {
        put("mute_invites", String.valueOf(on));
    }

    public boolean strictFocus() {
        return flag("strict_focus", false);
    }

    public void setStrictFocus(boolean on) {
        put("strict_focus", String.valueOf(on));
    }

    public boolean faceDownCheck() {
        return flag("face_down_check", true);
    }

    public void setFaceDownCheck(boolean on) {
        put("face_down_check", String.valueOf(on));
    }

    public long lastSubjectId() {
        return longNumber("last_subject", -1L);
    }

    public void setLastSubjectId(long id) {
        put("last_subject", String.valueOf(id));
    }

    public Set<String> blockedPackages() {
        return new LinkedHashSet<>(setOf("blocked_packages", new LinkedHashSet<String>()));
    }

    public void setBlockedPackages(Set<String> packages) {
        putSet("blocked_packages", new LinkedHashSet<>(packages));
    }

    public Set<String> allowedPackages() {
        return new LinkedHashSet<>(setOf("allowed_packages", new LinkedHashSet<String>()));
    }

    public void setAllowedPackages(Set<String> packages) {
        putSet("allowed_packages", new LinkedHashSet<>(packages));
    }

    public boolean whitelistMode() {
        return flag("whitelist_mode", false);
    }

    public void setWhitelistMode(boolean on) {
        put("whitelist_mode", String.valueOf(on));
    }

    /** "off", "daily" or "weekly": how often the app asks for a backup, if at all. */
    public String backupReminder() {
        return text("backup_reminder", "weekly");
    }

    public void setBackupReminder(String mode) {
        put("backup_reminder", mode == null ? "weekly" : mode);
    }

    /** Saturday evening, the week's hours and where they went. On unless turned off. */
    public boolean weeklyReport() {
        return flag("weekly_report", true);
    }

    public void setWeeklyReport(boolean on) {
        put("weekly_report", String.valueOf(on));
    }

    public boolean remindersEnabled() {
        return flag("reminders_enabled", false);
    }

    public void setRemindersEnabled(boolean on) {
        put("reminders_enabled", String.valueOf(on));
    }

    public String studyMinutes() {
        return text("study_minutes", "{}");
    }

    public void setStudyMinutes(String json) {
        put("study_minutes", json == null ? "{}" : json);
    }

    public int studyLeftover() {
        return number("study_leftover", 0);
    }

    public void setStudyLeftover(int value) {
        put("study_leftover", String.valueOf(value));
    }

    public int reminderHour() {
        return number("reminder_hour", 19);
    }

    public int reminderMinute() {
        return number("reminder_minute", 0);
    }

    public void setReminderTime(int hour, int minute) {
        put("reminder_hour", String.valueOf(hour));
        put("reminder_minute", String.valueOf(minute));
    }

    /** bit 0 = Saturday ... bit 6 = Friday */
    public int reminderDays() {
        return number("reminder_days", 0x7F);
    }

    public void setReminderDays(int mask) {
        put("reminder_days", String.valueOf(mask));
    }

    public boolean dndDuringSession() {
        return flag("dnd_during_session", false);
    }

    public void setDndDuringSession(boolean on) {
        put("dnd_during_session", String.valueOf(on));
    }

    public int dndPreviousFilter() {
        return number("dnd_previous_filter", -1);
    }

    public void setDndPreviousFilter(int filter) {
        put("dnd_previous_filter", String.valueOf(filter));
    }

    /** True once the account step of the first run is behind us, signed in or skipped. */
    public boolean accountSetupDone() {
        return flag("account_setup_done", false);
    }

    public void setAccountSetupDone(boolean done) {
        put("account_setup_done", String.valueOf(done));
    }

    public boolean onboardingDone() {
        return flag("onboarding_done", false);
    }

    public void setOnboardingDone(boolean done) {
        put("onboarding_done", String.valueOf(done));
    }

    public boolean hasSeenBlockIntro() {
        return flag("seen_block_intro", false);
    }

    public void setSeenBlockIntro() {
        put("seen_block_intro", String.valueOf(true));
    }

    public int attendanceThreshold() {
        return number("attendance_threshold", 75);
    }

    public void setAttendanceThreshold(int percent) {
        put("attendance_threshold", String.valueOf(percent));
    }

    public long calendarOfferedEvent() {
        return longNumber("calendar_offered_event", -1L);
    }

    public void setCalendarOfferedEvent(long id) {
        put("calendar_offered_event", String.valueOf(id));
    }

    /** "" means follow the system language. */
    public String languageTag() {
        return text("language_tag", "");
    }

    public void setLanguageTag(String tag) {
        put("language_tag", String.valueOf(tag));
    }

    /** "" or "follow" means follow the phone's light/dark setting. */
    public String themeName() {
        return text("theme_name", "follow");
    }

    public void setThemeName(String name) {
        put("theme_name", String.valueOf(name));
    }

    /** True while the calligraphic face is used for the three moments the design gives it. */
    public boolean ruqaaFace() {
        return flag("ruqaa_face", true);
    }

    public void setRuqaaFace(boolean on) {
        put("ruqaa_face", on ? "true" : "false");
    }

    /**
     * One-way flag for the Arabic-first upgrade. Builds before 1.7.7 could leave an
     * English app locale stored by the platform, so the first launch after this build
     * forces Arabic once and then never touches the choice again.
     */
    public boolean arabicMigrated() {
        return flag("arabic_migrated_v1", false);
    }

    public void setArabicMigrated() {
        put("arabic_migrated_v1", String.valueOf(true));
    }

    public int studentType() {
        return number("student_type", 0);
    }

    public void setStudentType(int type) {
        // Stored as the index of R.array.student_types, so adding a type later needs no change here.
        put("student_type", String.valueOf(Math.max(0, type)));
    }

    public String profileName() {
        return text("profile_name", "");
    }

    public void setProfileName(String name) {
        put("profile_name", String.valueOf(name == null ? "" : name.trim()));
    }

    /** The automatic handle for this account, made once and then kept. */
    public String handle() {
        return text("handle", "");
    }

    public void setHandle(String handle) {
        put("handle", String.valueOf(handle == null ? "" : handle));
    }

    /** The downloaded update waiting to be handed to the installer, "" when there is none. */
    public String pendingInstall() {
        return text("pending_install", "");
    }

    public void setPendingInstall(String uri) {
        put("pending_install", String.valueOf(uri == null ? "" : uri));
    }

    public boolean profileAsked() {
        return flag("profile_asked", false);
    }

    public void setProfileAsked(boolean asked) {
        put("profile_asked", String.valueOf(asked));
    }

    public String cloudGroup() {
        return text("cloud_group", "");
    }

    /** The group on screen; joining or creating one also adds it to the list of my groups. */
    public void setCloudGroup(String id) {
        String clean = id == null ? "" : id;
        put("cloud_group", String.valueOf(clean));
        if (!clean.isEmpty()) {
            rememberGroup(clean, nameOf(clean));
        }
    }

    /** Every group this person is in, as {id, name} pairs, the last opened first. */
    public java.util.List<String[]> groups() {
        java.util.List<String[]> out = new java.util.ArrayList<>();
        for (String line : text("cloud_groups", "").split("\n")) {
            if (line.trim().isEmpty()) {
                continue;
            }
            int tab = line.indexOf('\t');
            if (tab < 0) {
                out.add(new String[]{line, ""});
            } else {
                out.add(new String[]{line.substring(0, tab), line.substring(tab + 1)});
            }
        }
        return out;
    }

    public String nameOf(String id) {
        for (String[] group : groups()) {
            if (group[0].equals(id)) {
                return group[1];
            }
        }
        return "";
    }

    /**
     * Whether he owns a group, kept so the gear is on its card before the group is read and stays
     * there when the read fails or he is offline.
     */
    public boolean ownsGroup(String id) {
        return id != null && !id.isEmpty() && flag("group_owner_" + id, false);
    }

    /** The member count seen last, kept so a card shows a real number before the count arrives. */
    public int memberCount(String id) {
        if (id == null || id.isEmpty()) {
            return -1;
        }
        try {
            return Integer.parseInt(text("group_members_" + id, "-1"));
        } catch (Exception e) {
            return -1;
        }
    }

    public void setMemberCount(String id, int count) {
        if (id != null && !id.isEmpty() && count >= 0) {
            put("group_members_" + id, String.valueOf(count));
        }
    }

    public void setOwnsGroup(String id, boolean owns) {
        if (id != null && !id.isEmpty()) {
            put("group_owner_" + id, String.valueOf(owns));
        }
    }

    /** Adds a group, or updates its name, keeping the group on screen at the top of the list. */
    public void rememberGroup(String id, String name) {
        if (id == null || id.isEmpty()) {
            return;
        }
        java.util.List<String[]> groups = groups();
        groups.removeIf(group -> group[0].equals(id));
        groups.add(0, new String[]{id, name == null ? "" : name});
        saveGroups(groups);
    }

    public void forgetGroup(String id) {
        java.util.List<String[]> groups = groups();
        groups.removeIf(group -> group[0].equals(id));
        saveGroups(groups);
        if (id != null && id.equals(cloudGroup())) {
            put("cloud_group", String.valueOf(groups.isEmpty() ? "" : groups.get(0)[0]));
        }
    }

    private void saveGroups(java.util.List<String[]> groups) {
        StringBuilder text = new StringBuilder();
        for (String[] group : groups) {
            if (text.length() > 0) {
                text.append('\n');
            }
            text.append(group[0]).append('\t')
                    .append(group[1] == null ? "" : group[1].replace('\n', ' ').replace('\t', ' '));
        }
        put("cloud_groups", String.valueOf(text.toString()));
    }

    public boolean updateReminderOn() {
        return flag("update_reminder", true);
    }

    public void setUpdateReminderOn(boolean on) {
        put("update_reminder", String.valueOf(on));
    }

    public long updateReminderShownAt() {
        return longNumber("update_reminder_at", 0L);
    }

    public void setUpdateReminderShownAt(long when) {
        put("update_reminder_at", String.valueOf(when));
    }

    public long updateCheckedAt() {
        return longNumber("update_checked_at", 0L);
    }

    public void setUpdateCheckedAt(long when) {
        put("update_checked_at", String.valueOf(when));
    }

    /** The version the person said «later» to, so the same prompt does not come back every launch. */
    /** The name bound to this account: the one on the server, and the one invitations use. */
    public String boundName() {
        return text("bound_name", "");
    }

    public void setBoundName(String name) {
        put("bound_name", String.valueOf(name == null ? "" : name));
    }

    public String updateSkipped() {
        return text("update_skipped", "");
    }

    public void setUpdateSkipped(String version) {
        put("update_skipped", String.valueOf(version == null ? "" : version));
    }

    public String tabOrder() {
        String saved = text("tab_order", "");
        return com.studamic.app.ui.TabOrder.keys(saved).isEmpty()
                ? com.studamic.app.ui.TabOrder.defaultOrder()
                : com.studamic.app.ui.TabOrder.join(com.studamic.app.ui.TabOrder.keys(saved));
    }

    public void setTabOrder(String order) {
        put("tab_order", String.valueOf(order == null ? "" : order));
    }

    public long lastBackupAt() {
        return longNumber("last_backup_at", 0L);
    }

    public void setLastBackupAt(long millis) {
        put("last_backup_at", String.valueOf(millis));
    }

    public long lastProfilePush() {
        return longNumber("last_profile_push", 0L);
    }

    public void setLastProfilePush(long millis) {
        put("last_profile_push", String.valueOf(millis));
    }

    /** True once the one-time explanation of the Drive backup has been shown. */
    public boolean backupExplained() {
        return flag("backup_explained", false);
    }

    public void setBackupExplained(boolean shown) {
        put("backup_explained", String.valueOf(shown));
    }

    public String frameId() {
        return text("frame_id", com.studamic.app.util.Frames.NONE);
    }

    public void setFrameId(String id) {
        put("frame_id", String.valueOf(id == null ? com.studamic.app.util.Frames.NONE : id));
    }

    /** Whether other group members see the chosen frame next to his name. On unless turned off. */
    /** Whether a problem opens the log by itself. Off until the person turns it on. */
    public boolean crashLogOn() {
        return flag("crash_log_on", false);
    }

    public void setCrashLogOn(boolean on) {
        put("crash_log_on", String.valueOf(on));
    }

    /** Whether a new log is kept next to the old ones instead of replacing them. */
    public boolean crashLogKeep() {
        return flag("crash_log_keep", false);
    }

    public void setCrashLogKeep(boolean keep) {
        put("crash_log_keep", String.valueOf(keep));
    }

    public boolean showFrame() {
        return flag("show_frame", true);
    }

    public void setShowFrame(boolean show) {
        put("show_frame", String.valueOf(show));
    }
}
