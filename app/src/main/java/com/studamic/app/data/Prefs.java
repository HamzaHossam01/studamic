package com.studamic.app.data;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.LinkedHashSet;
import java.util.Set;

public class Prefs {

    private final SharedPreferences sp;

    public Prefs(Context ctx) {
        sp = ctx.getApplicationContext().getSharedPreferences("app", Context.MODE_PRIVATE);
    }

    private SharedPreferences.Editor edit() {
        return sp.edit();
    }

    public boolean driveAuto() {
        return sp.getBoolean("drive_auto", false);
    }

    public void setDriveAuto(boolean on) {
        edit().putBoolean("drive_auto", on).apply();
    }

    public String driveEmail() {
        return sp.getString("drive_email", "");
    }

    public void setDriveEmail(String email) {
        edit().putString("drive_email", email).apply();
    }

    public long driveLastMs() {
        return sp.getLong("drive_last", 0L);
    }

    public void setDriveLastMs(long ms) {
        edit().putLong("drive_last", ms).apply();
    }

    public int workMinutes() {
        return sp.getInt("work_min", 25);
    }

    public void setWorkMinutes(int m) {
        edit().putInt("work_min", m).apply();
    }

    public int breakMinutes() {
        return sp.getInt("break_min", 5);
    }

    public void setBreakMinutes(int m) {
        edit().putInt("break_min", m).apply();
    }

    public int goalHours() {
        return sp.getInt("goal_hours", 3);
    }

    public void setGoalHours(int h) {
        edit().putInt("goal_hours", h).apply();
    }

    public String goalNotifiedDay() {
        return sp.getString("goal_notified_day", "");
    }

    public void setGoalNotifiedDay(String day) {
        edit().putString("goal_notified_day", day).apply();
    }

    public String soundType() {
        return sp.getString("sound_type", "rain");
    }

    public void setSoundType(String type) {
        edit().putString("sound_type", type).apply();
    }

    public int soundVolume() {
        return sp.getInt("sound_volume", 60);
    }

    public void setSoundVolume(int percent) {
        edit().putInt("sound_volume", percent).apply();
    }

    public boolean soundEnabled() {
        return sp.getBoolean("sound_enabled", true);
    }

    public void setSoundEnabled(boolean on) {
        edit().putBoolean("sound_enabled", on).apply();
    }

    /** Off by default: our own timer screen is not a distraction unless this is on. */
    public boolean floatingTimer() {
        return sp.getBoolean("floating_timer", false);
    }

    public void setFloatingTimer(boolean on) {
        edit().putBoolean("floating_timer", on).apply();
    }

    public boolean strictFocus() {
        return sp.getBoolean("strict_focus", false);
    }

    public void setStrictFocus(boolean on) {
        edit().putBoolean("strict_focus", on).apply();
    }

    public boolean faceDownCheck() {
        return sp.getBoolean("face_down_check", true);
    }

    public void setFaceDownCheck(boolean on) {
        edit().putBoolean("face_down_check", on).apply();
    }

    public long lastSubjectId() {
        return sp.getLong("last_subject", -1L);
    }

    public void setLastSubjectId(long id) {
        edit().putLong("last_subject", id).apply();
    }

    public Set<String> blockedPackages() {
        return new LinkedHashSet<>(sp.getStringSet("blocked_packages", new LinkedHashSet<String>()));
    }

    public void setBlockedPackages(Set<String> packages) {
        edit().putStringSet("blocked_packages", new LinkedHashSet<>(packages)).apply();
    }

    public Set<String> allowedPackages() {
        return new LinkedHashSet<>(sp.getStringSet("allowed_packages", new LinkedHashSet<String>()));
    }

    public void setAllowedPackages(Set<String> packages) {
        edit().putStringSet("allowed_packages", new LinkedHashSet<>(packages)).apply();
    }

    public boolean whitelistMode() {
        return sp.getBoolean("whitelist_mode", false);
    }

    public void setWhitelistMode(boolean on) {
        edit().putBoolean("whitelist_mode", on).apply();
    }

    public boolean remindersEnabled() {
        return sp.getBoolean("reminders_enabled", false);
    }

    public void setRemindersEnabled(boolean on) {
        edit().putBoolean("reminders_enabled", on).apply();
    }

    public int reminderHour() {
        return sp.getInt("reminder_hour", 19);
    }

    public int reminderMinute() {
        return sp.getInt("reminder_minute", 0);
    }

    public void setReminderTime(int hour, int minute) {
        edit().putInt("reminder_hour", hour).putInt("reminder_minute", minute).apply();
    }

    /** bit 0 = Saturday ... bit 6 = Friday */
    public int reminderDays() {
        return sp.getInt("reminder_days", 0x7F);
    }

    public void setReminderDays(int mask) {
        edit().putInt("reminder_days", mask).apply();
    }

    public boolean dndDuringSession() {
        return sp.getBoolean("dnd_during_session", false);
    }

    public void setDndDuringSession(boolean on) {
        edit().putBoolean("dnd_during_session", on).apply();
    }

    public int dndPreviousFilter() {
        return sp.getInt("dnd_previous_filter", -1);
    }

    public void setDndPreviousFilter(int filter) {
        edit().putInt("dnd_previous_filter", filter).apply();
    }

    public boolean onboardingDone() {
        return sp.getBoolean("onboarding_done", false);
    }

    public void setOnboardingDone(boolean done) {
        edit().putBoolean("onboarding_done", done).apply();
    }

    public boolean hasSeenBlockIntro() {
        return sp.getBoolean("seen_block_intro", false);
    }

    public void setSeenBlockIntro() {
        edit().putBoolean("seen_block_intro", true).apply();
    }

    public int attendanceThreshold() {
        return sp.getInt("attendance_threshold", 75);
    }

    public void setAttendanceThreshold(int percent) {
        edit().putInt("attendance_threshold", percent).apply();
    }

    public long calendarOfferedEvent() {
        return sp.getLong("calendar_offered_event", -1L);
    }

    public void setCalendarOfferedEvent(long id) {
        edit().putLong("calendar_offered_event", id).apply();
    }

    /** "" means follow the system language. */
    public String languageTag() {
        return sp.getString("language_tag", "");
    }

    public void setLanguageTag(String tag) {
        edit().putString("language_tag", tag).apply();
    }

    /**
     * One-way flag for the Arabic-first upgrade. Builds before 1.7.7 could leave an
     * English app locale stored by the platform, so the first launch after this build
     * forces Arabic once and then never touches the choice again.
     */
    public boolean arabicMigrated() {
        return sp.getBoolean("arabic_migrated_v1", false);
    }

    public void setArabicMigrated() {
        edit().putBoolean("arabic_migrated_v1", true).apply();
    }

    public int studentType() {
        return sp.getInt("student_type", 0);
    }

    public void setStudentType(int type) {
        // Stored as the index of R.array.student_types, so adding a type later needs no change here.
        edit().putInt("student_type", Math.max(0, type)).apply();
    }

    public String profileName() {
        return sp.getString("profile_name", "");
    }

    public void setProfileName(String name) {
        edit().putString("profile_name", name == null ? "" : name.trim()).apply();
    }

    public boolean profileAsked() {
        return sp.getBoolean("profile_asked", false);
    }

    public void setProfileAsked(boolean asked) {
        edit().putBoolean("profile_asked", asked).apply();
    }

    public String cloudGroup() {
        return sp.getString("cloud_group", "");
    }

    public void setCloudGroup(String id) {
        edit().putString("cloud_group", id == null ? "" : id).apply();
    }

    public String tabOrder() {
        String saved = sp.getString("tab_order", "");
        return com.studamic.app.ui.TabOrder.keys(saved).isEmpty()
                ? com.studamic.app.ui.TabOrder.defaultOrder()
                : com.studamic.app.ui.TabOrder.join(com.studamic.app.ui.TabOrder.keys(saved));
    }

    public void setTabOrder(String order) {
        edit().putString("tab_order", order == null ? "" : order).apply();
    }

    public long lastBackupAt() {
        return sp.getLong("last_backup_at", 0L);
    }

    public void setLastBackupAt(long millis) {
        sp.edit().putLong("last_backup_at", millis).apply();
    }

    public long lastProfilePush() {
        return sp.getLong("last_profile_push", 0L);
    }

    public void setLastProfilePush(long millis) {
        sp.edit().putLong("last_profile_push", millis).apply();
    }

    /** True once the one-time explanation of the Drive backup has been shown. */
    public boolean backupExplained() {
        return sp.getBoolean("backup_explained", false);
    }

    public void setBackupExplained(boolean shown) {
        sp.edit().putBoolean("backup_explained", shown).apply();
    }

    public String frameId() {
        return sp.getString("frame_id", com.studamic.app.util.Frames.NONE);
    }

    public void setFrameId(String id) {
        edit().putString("frame_id", id == null ? com.studamic.app.util.Frames.NONE : id).apply();
    }

    /** Whether other group members see the chosen frame next to his name. On unless turned off. */
    public boolean showFrame() {
        return sp.getBoolean("show_frame", true);
    }

    public void setShowFrame(boolean show) {
        edit().putBoolean("show_frame", show).apply();
    }
}
