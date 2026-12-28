package com.studamic.app;

import com.studamic.app.ui.Tok;
import android.app.TimePickerDialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.text.InputType;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.os.LocaleListCompat;

import android.widget.CompoundButton;
import com.studamic.app.backup.BackupUtil;
import com.studamic.app.drive.DriveBackup;
import com.studamic.app.drive.DriveSyncJob;
import com.google.android.gms.auth.api.signin.GoogleSignInAccount;
import com.studamic.app.data.Avatar;
import com.studamic.app.data.Prefs;
import com.studamic.app.ui.ThemeManager;
import com.studamic.app.reminder.ReminderScheduler;
import com.studamic.app.ui.Fmt;
import com.studamic.app.ui.OnboardingActivity;
import com.studamic.app.util.Perms;

import java.io.InputStream;
import java.io.OutputStream;

public class SettingsActivity extends com.studamic.app.ui.StudamicActivity {
    private EditText profileNameField;

    @Override
    protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(com.studamic.app.util.AppLocale.wrap(base));
    }

    private Prefs prefs;
    private TextView driveState;
    private TextView drivePasswordState;
    private CompoundButton driveAuto;

    private final ActivityResultLauncher<String> pickPhoto = registerForActivityResult(
            new ActivityResultContracts.GetContent(), uri -> {
                if (uri == null) {
                    return;
                }
                if (Avatar.save(this, uri)) {
                    refreshAvatar();
                } else {
                    Toast.makeText(this, R.string.photo_failed, Toast.LENGTH_SHORT).show();
                }
            });

    private final ActivityResultLauncher<Intent> driveSignIn = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(), result -> {
                try {
                refreshDrive();
                if (!DriveBackup.signedInEmail(this).isEmpty()) {
                    // Signing in is the person saying yes to a copy in Drive, so the automatic
                    // upload starts from here instead of waiting to be switched on separately.
                    if (!prefs.driveAuto()) {
                        prefs.setDriveAuto(true);
                    }
                    if (!DriveSyncJob.schedule(this, true)) {
                        // the system would not take the job: the switch must not claim it did
                        prefs.setDriveAuto(false);
                        noteDriveNotScheduled();
                    }
                    uploadToDrive();
                    // A new phone: look for a Drive copy and ask before anything is restored.
                    com.studamic.app.drive.DriveSync.checkRestore(this, true);
                }
                } catch (Throwable t) {
                    // a result callback must never take the screen down with it
                    com.studamic.app.drive.DriveSync.reason(t);
                    noteDriveNotScheduled();
                }
            });
    private TextView workValue;
    private TextView breakValue;
    private TextView goalValue;
    private TextView accessStatus;
    private TextView blockedCount;
    private TextView allowedCount;
    private TextView remindersState;
    private TextView reminderTimeValue;
    private TextView dndState;
    private TextView languageValue;
    private TextView backupReminderValue;
    private com.studamic.app.ui.DesignToggle weeklyReportSwitch;
    private CompoundButton remindersSwitch;
    private CompoundButton whitelistSwitch;
    private CompoundButton dndSwitch;
    private CompoundButton strictSwitch;
    private CompoundButton updateReminderSwitch;
    private android.widget.TextView strictState;

    private final ActivityResultLauncher<String> createCsv = registerForActivityResult(
            new ActivityResultContracts.CreateDocument("text/csv"), uri -> {
                if (uri != null) {
                    writeCsv(uri);
                }
            });

    private final ActivityResultLauncher<String> createJson = registerForActivityResult(
            new ActivityResultContracts.CreateDocument("application/json"), uri -> {
                if (uri != null) {
                    writeJson(uri);
                }
            });

    private final ActivityResultLauncher<String[]> openJson = registerForActivityResult(
            new ActivityResultContracts.OpenDocument(), uri -> {
                if (uri != null) {
                    restore(uri);
                }
            });

    /** The crash log lives with the version, because that is where a person looks for it. */
    private void wireCrashLog() {
        CompoundButton on = findViewById(R.id.crash_log_switch);
        CompoundButton keep = findViewById(R.id.crash_keep_switch);
        TextView onHint = findViewById(R.id.crash_log_hint);
        TextView keepHint = findViewById(R.id.crash_keep_hint);
        on.setChecked(prefs.crashLogOn());
        keep.setChecked(prefs.crashLogKeep());
        onHint.setText(prefs.crashLogOn()
                ? R.string.settings_crash_log_on : R.string.settings_crash_log_off);
        keepHint.setText(prefs.crashLogKeep()
                ? R.string.settings_crash_keep_on : R.string.settings_crash_keep_off);
        on.setOnCheckedChangeListener((buttonView, checked) -> {
            prefs.setCrashLogOn(checked);
            onHint.setText(checked
                    ? R.string.settings_crash_log_on : R.string.settings_crash_log_off);
        });
        keep.setOnCheckedChangeListener((buttonView, checked) -> {
            prefs.setCrashLogKeep(checked);
            keepHint.setText(checked
                    ? R.string.settings_crash_keep_on : R.string.settings_crash_keep_off);
        });
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_settings);
        ((TextView) findViewById(R.id.app_version)).setText(
                getString(R.string.settings_version, BuildConfig.VERSION_NAME));
        ((TextView) findViewById(R.id.update_row_value)).setText(BuildConfig.VERSION_NAME);
        findViewById(R.id.update_row).setOnClickListener(v ->
                com.studamic.app.update.Updater.checkNow(this));
        com.studamic.app.ui.Ui.padForSystemBar(findViewById(android.R.id.content));
        if (getSupportActionBar() != null) {
            getSupportActionBar().setTitle(R.string.settings_title);
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }

        prefs = new Prefs(this);
        wireCrashLog();
        findViewById(R.id.settings_back).setOnClickListener(v -> finish());
        findViewById(R.id.about_row).setOnClickListener(v ->
                startActivity(new android.content.Intent(this, AboutActivity.class)));
        workValue = findViewById(R.id.work_minutes_value);
        breakValue = findViewById(R.id.break_minutes_value);
        goalValue = findViewById(R.id.goal_value);
        accessStatus = findViewById(R.id.access_status);
        blockedCount = findViewById(R.id.blocked_count);
        allowedCount = findViewById(R.id.allowed_count);
        remindersState = findViewById(R.id.reminders_state);
        reminderTimeValue = findViewById(R.id.reminder_time_value);
        dndState = findViewById(R.id.dnd_state);
        languageValue = findViewById(R.id.language_value);
        remindersSwitch = findViewById(R.id.reminders_switch);
        updateReminderSwitch = findViewById(R.id.update_reminder_switch);
        updateReminderSwitch.setChecked(prefs.updateReminderOn());
        updateReminderSwitch.setOnCheckedChangeListener((buttonView, isChecked) -> {
            prefs.setUpdateReminderOn(isChecked);
            if (!isChecked) {
                prefs.setUpdateReminderShownAt(System.currentTimeMillis());
            }
        });
        whitelistSwitch = findViewById(R.id.whitelist_switch);
        dndSwitch = findViewById(R.id.dnd_switch);
        strictSwitch = findViewById(R.id.strict_focus_switch);
        strictState = findViewById(R.id.strict_state);

        findViewById(R.id.profile_photo_row).setOnClickListener(v -> {
            if (Avatar.exists(this)) {
                new AlertDialog.Builder(this)
                        .setItems(new String[]{getString(R.string.photo_change),
                                getString(R.string.photo_remove)}, (dialog, which) -> {
                            if (which == 0) {
                                pickPhoto.launch("image/*");
                            } else {
                                Avatar.clear(this);
                                refreshAvatar();
                            }
                        })
                        .show();
            } else {
                pickPhoto.launch("image/*");
            }
        });
        refreshAvatar();
        profileNameField = findViewById(R.id.profile_name);
        profileNameField.setText(prefs.profileName());
        profileNameField.setOnFocusChangeListener((v, hasFocus) -> {
            if (!hasFocus) {
                prefs.setProfileName(profileNameField.getText().toString());
            }
        });
        com.google.android.material.textfield.MaterialAutoCompleteTextView studyInput =
                findViewById(R.id.student_type_input);
        final String[] studyLabels = getResources().getStringArray(R.array.student_types);
        studyInput.setSimpleItems(studyLabels);
        studyInput.setOnItemClickListener((parent, view, position, id) -> {
            prefs.setStudentType(position);
            refreshStudentType();
        });
        refreshStudentType();

        findViewById(R.id.work_minutes_row).setOnClickListener(v -> askMinutes(true));
        findViewById(R.id.break_minutes_row).setOnClickListener(v -> askMinutes(false));
        findViewById(R.id.goal_row).setOnClickListener(v -> askGoal());
        findViewById(R.id.open_access_settings).setOnClickListener(v -> open("accessibility"));
        findViewById(R.id.open_dnd).setOnClickListener(v -> open("dnd"));
        findViewById(R.id.choose_apps).setOnClickListener(v -> chooseApps(InstalledAppsActivity.MODE_BLOCK));
        findViewById(R.id.choose_allowed).setOnClickListener(v -> chooseApps(InstalledAppsActivity.MODE_ALLOW));
        findViewById(R.id.reminder_time_row).setOnClickListener(v -> pickReminderTime());
        findViewById(R.id.language_row).setOnClickListener(v -> pickLanguage());
        backupReminderValue = findViewById(R.id.backup_reminder_value);
        findViewById(R.id.backup_reminder_row).setOnClickListener(v -> pickBackupReminder());
        weeklyReportSwitch = findViewById(R.id.weekly_report_switch);
        weeklyReportSwitch.setChecked(prefs.weeklyReport());
        weeklyReportSwitch.setOnCheckedChangeListener((button, checked) ->
                prefs.setWeeklyReport(checked));
        findViewById(R.id.weekly_report_row).setOnClickListener(v ->
                weeklyReportSwitch.toggle());
        findViewById(R.id.theme_row).setOnClickListener(v -> pickTheme());
        findViewById(R.id.font_row).setOnClickListener(v -> pickFont());
        findViewById(R.id.tab_order_row).setOnClickListener(v ->
                startActivity(new android.content.Intent(this,
                        com.studamic.app.ui.TabOrderActivity.class)));
        findViewById(R.id.profile_edit_row).setOnClickListener(v ->
                com.studamic.app.ui.ProfileSheet.show(this));
        findViewById(R.id.frames_row).setOnClickListener(v ->
                startActivity(new android.content.Intent(this,
                        com.studamic.app.ui.FramesActivity.class)));
        CompoundButton frameShow =
                findViewById(R.id.frame_show_switch);
        frameShow.setChecked(prefs.showFrame());
        frameShow.setOnCheckedChangeListener((button, checked) -> {
            prefs.setShowFrame(checked);
            com.studamic.app.cloud.Cloud.setFrame(this, prefs.cloudGroup(),
                    prefs.frameId(), checked);
        });
        findViewById(R.id.frame_show_row).setOnClickListener(v -> frameShow.toggle());
        driveState = findViewById(R.id.drive_state);
        driveAuto = findViewById(R.id.drive_auto);
        findViewById(R.id.drive_signin).setOnClickListener(v -> {
            if (DriveBackup.signedInEmail(this).isEmpty()) {
                driveSignIn.launch(DriveBackup.signInIntent(this));
            } else {
                askDriveSignOut();
            }
        });
        findViewById(R.id.drive_upload).setOnClickListener(v -> uploadToDrive());
        drivePasswordState = findViewById(R.id.drive_password_state);
        findViewById(R.id.drive_password).setOnClickListener(v -> askDrivePassword());
        driveAuto.setOnCheckedChangeListener((button, checked) -> {
            if (checked && !DriveSyncJob.schedule(this, true)) {
                // never leave the switch on when the system refused the job behind it
                prefs.setDriveAuto(false);
                refreshDrive();
                noteDriveNotScheduled();
                return;
            }
            prefs.setDriveAuto(checked);
            if (!checked) {
                DriveSyncJob.schedule(this, false);
            } else {
                uploadToDrive();
            }
        });
        refreshDrive();
        findViewById(R.id.export_csv).setOnClickListener(v -> createCsv.launch(fileName("csv")));
        findViewById(R.id.backup_now).setOnClickListener(v -> createJson.launch(fileName("json")));
        findViewById(R.id.restore_now).setOnClickListener(v ->
                openJson.launch(new String[]{"application/json", "*/*"}));
        android.widget.LinearLayout settingsColumn =
                (android.widget.LinearLayout) findViewById(R.id.onboarding_row).getParent();
        android.widget.LinearLayout thresholdRow = new android.widget.LinearLayout(this);
        thresholdRow.setOrientation(android.widget.LinearLayout.HORIZONTAL);
        thresholdRow.setBackgroundResource(R.drawable.bg_card);
        int rowPad = Math.round(16 * getResources().getDisplayMetrics().density);
        thresholdRow.setPadding(rowPad, rowPad, rowPad, rowPad);
        android.widget.LinearLayout.LayoutParams rowParams = new android.widget.LinearLayout.LayoutParams(
                android.widget.LinearLayout.LayoutParams.MATCH_PARENT,
                android.widget.LinearLayout.LayoutParams.WRAP_CONTENT);
        rowParams.topMargin = rowPad / 2;
        thresholdRow.setLayoutParams(rowParams);
        android.widget.TextView thresholdLabel = new android.widget.TextView(this);
        thresholdLabel.setText(R.string.settings_att_threshold);
        thresholdLabel.setTextColor(Tok.color(R.attr.tok_ink_primary));
        thresholdLabel.setTextSize(15f);
        thresholdLabel.setLayoutParams(new android.widget.LinearLayout.LayoutParams(
                0, android.widget.LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        final android.widget.TextView thresholdValue = new android.widget.TextView(this);
        thresholdValue.setTextColor(Tok.color(R.attr.tok_ink_label));
        thresholdValue.setTextSize(14f);
        thresholdRow.addView(thresholdLabel);
        thresholdRow.addView(thresholdValue);
        settingsColumn.addView(thresholdRow);
        thresholdValue.setText(Fmt.num(prefs.attendanceThreshold()) + "%");
        thresholdRow.setOnClickListener(v -> {
            final android.widget.EditText input = new android.widget.EditText(this);
            input.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
            input.setText(String.valueOf(prefs.attendanceThreshold()));
            new AlertDialog.Builder(this)
                    .setTitle(R.string.settings_att_dialog)
                    .setView(input)
                    .setPositiveButton(R.string.save, (dialog, which) -> {
                        int value;
                        try {
                            value = Integer.parseInt(input.getText().toString().trim());
                        } catch (NumberFormatException e) {
                            Toast.makeText(this, R.string.settings_bad_number, Toast.LENGTH_SHORT).show();
                            return;
                        }
                        if (value < 1 || value > 100) {
                            Toast.makeText(this, R.string.settings_bad_number, Toast.LENGTH_SHORT).show();
                            return;
                        }
                        prefs.setAttendanceThreshold(value);
                        thresholdValue.setText(Fmt.num(value) + "%");
                    })
                    .setNegativeButton(R.string.cancel, null)
                    .show();
        });

        findViewById(R.id.onboarding_row).setOnClickListener(v ->
                startActivity(new Intent(this, OnboardingActivity.class)));

        whitelistSwitch.setOnCheckedChangeListener((buttonView, isChecked) -> {
            prefs.setWhitelistMode(isChecked);
            refresh();
        });
        remindersSwitch.setOnCheckedChangeListener((buttonView, isChecked) -> {
            prefs.setRemindersEnabled(isChecked);
            ReminderScheduler.reschedule(this);
            if (isChecked && !Perms.exactAlarms(this)) {
                Toast.makeText(this, R.string.settings_exact_alarm_missing, Toast.LENGTH_LONG).show();
            }
            refresh();
        });
        strictSwitch.setChecked(prefs.strictFocus());
        strictSwitch.setOnCheckedChangeListener((buttonView, isChecked) -> {
            prefs.setStrictFocus(isChecked);
            refresh();
        });
        CompoundButton muteSwitch =
                findViewById(R.id.mute_invites_switch);
        muteSwitch.setChecked(prefs.muteInvites());
        muteSwitch.setOnCheckedChangeListener((buttonView, isChecked) -> {
            prefs.setMuteInvites(isChecked);
            // The account carries the flag so anyone about to invite him sees it.
            com.studamic.app.cloud.Cloud.pushProfile(this);
            refresh();
        });
        dndSwitch.setOnCheckedChangeListener((buttonView, isChecked) -> {
            prefs.setDndDuringSession(isChecked);
            if (isChecked && !Perms.dnd(this)) {
                open("dnd");
            }
            refresh();
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        refresh();
    }

    private String fileName(String extension) {
        return "studamic-" + java.time.LocalDate.now() + "." + extension;
    }

    private void refresh() {
        if (profileNameField != null && !profileNameField.hasFocus()) {
            profileNameField.setText(prefs.profileName());
        }
        refreshStudentType();
        strictState.setText(prefs.strictFocus() ? R.string.strict_on : R.string.strict_off);
        workValue.setText(Fmt.duration(prefs.workMinutes() * 60_000L));
        breakValue.setText(Fmt.duration(prefs.breakMinutes() * 60_000L));
        goalValue.setText(Fmt.duration(prefs.goalHours() * 3_600_000L));

        int blocked = prefs.blockedPackages().size();
        blockedCount.setText(blocked == 0
                ? getString(R.string.settings_blocked_none)
                : getString(R.string.settings_blocked_count, Fmt.num(blocked)));
        allowedCount.setText(getString(R.string.settings_allowed_count,
                Fmt.num(prefs.allowedPackages().size())));

        boolean accessOn = Perms.accessibility(this);
        accessStatus.setText(accessOn
                ? R.string.settings_access_on
                : R.string.settings_access_off);
        // off is a state that needs attention; on is quiet
        accessStatus.setTextColor(Tok.color(accessOn ? R.attr.tok_ink_label : R.attr.tok_ink_primary));

        whitelistSwitch.setChecked(prefs.whitelistMode());

        remindersState.setText(prefs.remindersEnabled()
                ? R.string.settings_reminders_on
                : R.string.settings_reminders_off);
        remindersSwitch.setChecked(prefs.remindersEnabled());
        reminderTimeValue.setText(Fmt.timeAt(prefs.reminderHour(), prefs.reminderMinute()));
        buildDayChips();

        dndState.setText(prefs.dndDuringSession()
                ? R.string.settings_reminders_on
                : R.string.settings_reminders_off);
        dndSwitch.setChecked(prefs.dndDuringSession());

        languageValue.setText(languageLabel());
        backupReminderValue.setText(backupReminderLabel());
        if (weeklyReportSwitch != null) {
            weeklyReportSwitch.setChecked(prefs.weeklyReport());
        }
        ((TextView) findViewById(R.id.theme_value)).setText(themeLabel());
        ((TextView) findViewById(R.id.font_value)).setText(
                prefs.ruqaaFace() ? R.string.font_ruqaa : R.string.font_normal);

        setPerm(R.id.perm_notif_state, R.string.onboarding_notif_title, Perms.notifications(this));
        setPerm(R.id.perm_access_state, R.string.onboarding_access_title, Perms.accessibility(this));
        setPerm(R.id.perm_dnd_state, R.string.onboarding_dnd_title, Perms.dnd(this));
        setPerm(R.id.perm_alarm_state, R.string.onboarding_alarm_title, Perms.exactAlarms(this));
        setPerm(R.id.perm_battery_state, R.string.onboarding_battery_title, Perms.batteryUnrestricted(this));
    }

    private void setPerm(int viewId, int titleRes, boolean granted) {
        TextView tv = findViewById(viewId);
        tv.setText(getString(R.string.perm_line, getString(titleRes),
                getString(granted ? R.string.perm_granted : R.string.perm_denied)));
        tv.setTextColor(Tok.color(granted ? R.attr.tok_signal_ink : R.attr.tok_ink_label));
    }

    /** What the backup reminder is set to, including the state where it has nothing to do. */
    private String backupReminderLabel() {
        if (prefs.driveAuto()) {
            return getString(R.string.backup_reminder_auto);
        }
        String mode = prefs.backupReminder();
        if ("daily".equals(mode)) {
            return getString(R.string.backup_reminder_daily);
        }
        if ("weekly".equals(mode)) {
            return getString(R.string.backup_reminder_weekly);
        }
        return getString(R.string.backup_reminder_off);
    }

    private void pickBackupReminder() {
        final String[] modes = {"daily", "weekly", "off"};
        String[] labels = {
                getString(R.string.backup_reminder_daily),
                getString(R.string.backup_reminder_weekly),
                getString(R.string.backup_reminder_off)
        };
        new AlertDialog.Builder(this)
                .setTitle(R.string.backup_reminder_dialog)
                .setItems(labels, (dialog, which) -> {
                    prefs.setBackupReminder(modes[which]);
                    refresh();
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private String languageLabel() {
        String tag = prefs.languageTag();
        if (tag.startsWith("ar")) {
            return getString(R.string.settings_lang_ar);
        }
        if (tag.startsWith("en")) {
            return getString(R.string.settings_lang_en);
        }
        if (tag.startsWith("fr")) {
            return getString(R.string.settings_lang_fr);
        }
        return getString(R.string.settings_lang_system);
    }

    private void buildDayChips() {
        LinearLayout row = findViewById(R.id.reminder_days_row);
        row.removeAllViews();
        String[] names = Fmt.weekdayHeaders();
        int mask = prefs.reminderDays();
        for (int i = 0; i < 7; i++) {
            final int bit = i;
            TextView chip = new TextView(this);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            lp.setMarginEnd(dp(4));
            chip.setLayoutParams(lp);
            chip.setText(names[i]);
            chip.setGravity(android.view.Gravity.CENTER);
            chip.setPadding(0, dp(8), 0, dp(8));
            boolean on = (mask & (1 << bit)) != 0;
            chip.setBackgroundResource(on ? R.drawable.bg_chip_on : R.drawable.bg_chip);
            chip.setTextColor(Tok.color(on ? R.attr.tok_ink_primary : R.attr.tok_ink_label));
            chip.setOnClickListener(v -> {
                int updated = prefs.reminderDays() ^ (1 << bit);
                if (updated == 0) {
                    return;
                }
                prefs.setReminderDays(updated);
                ReminderScheduler.reschedule(this);
                refresh();
            });
            row.addView(chip);
        }
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private void open(String which) {
        if ("battery".equals(which)) {
            if (!Perms.openBatterySettings(this)) {
                showBatteryBlocked();
            }
            return;
        }
        try {
            startActivity(Perms.settingsIntent(which, this));
        } catch (ActivityNotFoundException e) {
            Toast.makeText(this, R.string.settings_access_error, Toast.LENGTH_SHORT).show();
        }
    }

    private void chooseApps(String mode) {
        Intent i = new Intent(this, InstalledAppsActivity.class);
        i.putExtra(InstalledAppsActivity.EXTRA_MODE, mode);
        startActivity(i);
    }

    private void askMinutes(final boolean work) {
        final EditText input = new EditText(this);
        input.setInputType(InputType.TYPE_CLASS_NUMBER);
        input.setText(String.valueOf(work ? prefs.workMinutes() : prefs.breakMinutes()));
        new AlertDialog.Builder(this)
                .setTitle(work ? R.string.settings_work_dialog : R.string.settings_break_dialog)
                .setView(input)
                .setPositiveButton(R.string.save, (d, w) -> {
                    int value;
                    try {
                        value = Integer.parseInt(input.getText().toString().trim());
                    } catch (NumberFormatException e) {
                        Toast.makeText(this, R.string.settings_bad_number, Toast.LENGTH_SHORT).show();
                        return;
                    }
                    if (value < 1 || value > 180) {
                        Toast.makeText(this, R.string.settings_range_minutes, Toast.LENGTH_SHORT).show();
                        return;
                    }
                    if (work) {
                        prefs.setWorkMinutes(value);
                    } else {
                        prefs.setBreakMinutes(value);
                    }
                    refresh();
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private void askGoal() {
        final EditText input = new EditText(this);
        input.setInputType(InputType.TYPE_CLASS_NUMBER);
        input.setText(String.valueOf(prefs.goalHours()));
        new AlertDialog.Builder(this)
                .setTitle(R.string.settings_goal_dialog)
                .setView(input)
                .setPositiveButton(R.string.save, (d, w) -> {
                    int value;
                    try {
                        value = Integer.parseInt(input.getText().toString().trim());
                    } catch (NumberFormatException e) {
                        Toast.makeText(this, R.string.settings_bad_number, Toast.LENGTH_SHORT).show();
                        return;
                    }
                    if (value < 1 || value > 16) {
                        Toast.makeText(this, R.string.settings_range_hours, Toast.LENGTH_SHORT).show();
                        return;
                    }
                    prefs.setGoalHours(value);
                    refresh();
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private void pickReminderTime() {
        new TimePickerDialog(this, (view, hour, minute) -> {
            prefs.setReminderTime(hour, minute);
            ReminderScheduler.reschedule(this);
            refresh();
        }, prefs.reminderHour(), prefs.reminderMinute(), true).show();
    }

    private void pickLanguage() {
        final String[] tags = {"", "ar", "en", "fr"};
        String[] labels = {
                getString(R.string.settings_lang_system),
                getString(R.string.settings_lang_ar),
                getString(R.string.settings_lang_en),
                getString(R.string.settings_lang_fr)
        };
        new AlertDialog.Builder(this)
                .setTitle(R.string.settings_language)
                .setItems(labels, (dialog, which) -> {
                    prefs.setLanguageTag(tags[which]);
                    AppCompatDelegate.setApplicationLocales(tags[which].isEmpty()
                            ? LocaleListCompat.getEmptyLocaleList()
                            : LocaleListCompat.forLanguageTags(tags[which]));
                    recreate();
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    /** Four themes, and the default that follows the phone. */
    private void pickTheme() {
        final String[] names = {
                ThemeManager.FOLLOW, ThemeManager.NOTEBOOK, ThemeManager.QUIET,
                ThemeManager.AGED, ThemeManager.GRAPHITE
        };
        String[] labels = {
                getString(R.string.theme_follow), getString(R.string.theme_notebook),
                getString(R.string.theme_quiet), getString(R.string.theme_aged),
                getString(R.string.theme_graphite)
        };
        new AlertDialog.Builder(this)
                .setTitle(R.string.settings_theme)
                .setItems(labels, (dialog, which) -> {
                    ThemeManager.choose(this, names[which]);
                    recreate();
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    /** Ruqaa or a plain Arabic face for the three calligraphic moments. */
    private void pickFont() {
        String[] labels = {getString(R.string.font_ruqaa), getString(R.string.font_normal)};
        new AlertDialog.Builder(this)
                .setTitle(R.string.settings_font)
                .setItems(labels, (dialog, which) -> {
                    prefs.setRuqaaFace(which == 0);
                    recreate();
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private String themeLabel() {
        switch (ThemeManager.chosen(this)) {
            case ThemeManager.NOTEBOOK:
                return getString(R.string.theme_notebook);
            case ThemeManager.QUIET:
                return getString(R.string.theme_quiet);
            case ThemeManager.AGED:
                return getString(R.string.theme_aged);
            case ThemeManager.GRAPHITE:
                return getString(R.string.theme_graphite);
            case ThemeManager.FOLLOW:
            default:
                return getString(R.string.theme_follow);
        }
    }

    private void writeCsv(Uri uri) {
        try (OutputStream out = getContentResolver().openOutputStream(uri)) {
            if (out == null) {
                throw new IllegalStateException("no stream");
            }
            BackupUtil.writeCsv(this, out);
            Toast.makeText(this, R.string.ok, Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            Toast.makeText(this, R.string.settings_export_failed, Toast.LENGTH_SHORT).show();
        }
    }

    private void writeJson(Uri uri) {
        try (OutputStream out = getContentResolver().openOutputStream(uri)) {
            if (out == null) {
                throw new IllegalStateException("no stream");
            }
            BackupUtil.writeJson(this, out);
            Toast.makeText(this, R.string.ok, Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            Toast.makeText(this, R.string.settings_export_failed, Toast.LENGTH_SHORT).show();
        }
    }

    private void restore(Uri uri) {
        try (InputStream in = getContentResolver().openInputStream(uri)) {
            if (in == null) {
                throw new IllegalStateException("no stream");
            }
            int added = BackupUtil.restore(this, in);
            Toast.makeText(this, getString(R.string.settings_restore_ok, Fmt.num(added)),
                    Toast.LENGTH_LONG).show();
        } catch (Exception e) {
            Toast.makeText(this, R.string.settings_restore_failed, Toast.LENGTH_LONG).show();
        }
    }

    @Override
    public boolean onSupportNavigateUp() {
        finish();
        return true;
    }

    /** This phone refuses the battery screen: say what to set by hand. */
    private void showBatteryBlocked() {
        new android.app.AlertDialog.Builder(this)
                .setTitle(R.string.battery_row_title)
                .setMessage(R.string.battery_blocked)
                .setPositiveButton(R.string.ok, null)
                .show();
    }

    private void refreshDrive() {
        if (driveState == null) {
            return;
        }
        GoogleSignInAccount account = com.google.android.gms.auth.api.signin.GoogleSignIn
                .getLastSignedInAccount(this);
        String email = account == null || account.getEmail() == null ? "" : account.getEmail();
        android.widget.TextView driveButton = findViewById(R.id.drive_signin);
        applyDriveState(driveState, driveButton, email, this);
        android.widget.TextView last = findViewById(R.id.drive_last);
        if (last != null) {
            String error = prefs.driveLastError();
            long at = prefs.driveLastMs();
            if (email.isEmpty()) {
                last.setVisibility(android.view.View.GONE);
            } else if (!error.isEmpty()) {
                last.setText(getString(R.string.settings_drive_last_failed, error));
                last.setVisibility(android.view.View.VISIBLE);
            } else if (at > 0) {
                last.setText(getString(R.string.settings_drive_last_ok, dayAndTime(at)));
                last.setVisibility(android.view.View.VISIBLE);
            } else {
                last.setText(R.string.settings_drive_last_none);
                last.setVisibility(android.view.View.VISIBLE);
            }
        }
        if (email.isEmpty()) {
            prefs.setDriveEmail("");
            if (driveAuto != null) {
                driveAuto.setChecked(false);
            }
        } else {
            prefs.setDriveEmail(email);
            if (driveAuto != null) {
                driveAuto.setChecked(prefs.driveAuto());
            }
        }
        if (drivePasswordState != null) {
            drivePasswordState.setText(!prefs.hasDrivePassword()
                    ? R.string.settings_drive_password_none
                    : R.string.settings_drive_password_set);
        }
    }

    /**
     * The optional password. Empty means no password: the file is locked with the key inside the
     * app and a new phone restores it by itself. A password moves the lock to the person, and
     * every restore asks for it. Changing it uploads a fresh copy straight away, so the copy on
     * Drive is locked the new way.
     */
    private void askDrivePassword() {
        float density = getResources().getDisplayMetrics().density;
        int pad = Math.round(16 * density);
        android.widget.LinearLayout column = new android.widget.LinearLayout(this);
        column.setOrientation(android.widget.LinearLayout.VERTICAL);
        column.setPadding(pad, pad / 2, pad, 0);
        final android.widget.EditText first = new android.widget.EditText(this);
        first.setHint(R.string.settings_drive_password_hint);
        first.setInputType(android.text.InputType.TYPE_CLASS_TEXT
                | android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);
        final android.widget.EditText again = new android.widget.EditText(this);
        again.setHint(R.string.settings_drive_password_again);
        again.setInputType(android.text.InputType.TYPE_CLASS_TEXT
                | android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);
        column.addView(first);
        column.addView(again);

        androidx.appcompat.app.AlertDialog dialog = new androidx.appcompat.app.AlertDialog.Builder(this)
                .setTitle(R.string.settings_drive_password_title)
                .setMessage(R.string.settings_drive_password_body)
                .setView(column)
                .setPositiveButton(R.string.settings_drive_password_save, null)
                .setNegativeButton(R.string.cancel, null)
                .setNeutralButton(R.string.settings_drive_password_remove, null)
                .create();
        dialog.setOnShowListener(d -> {
            dialog.getButton(androidx.appcompat.app.AlertDialog.BUTTON_POSITIVE)
                    .setOnClickListener(v -> {
                        String one = first.getText().toString();
                        String two = again.getText().toString();
                        if (one.length() < com.studamic.app.backup.BackupCrypto.MIN_PASSWORD) {
                            first.setError(getString(R.string.settings_drive_password_short));
                            return;
                        }
                        if (!one.equals(two)) {
                            again.setError(getString(R.string.settings_drive_password_mismatch));
                            return;
                        }
                        prefs.setDrivePassword(one);
                        dialog.dismiss();
                        refreshDrive();
                        uploadToDrive();
                    });
            dialog.getButton(androidx.appcompat.app.AlertDialog.BUTTON_NEUTRAL)
                    .setOnClickListener(v -> {
                        prefs.setDrivePassword("");
                        dialog.dismiss();
                        refreshDrive();
                        uploadToDrive();
                    });
        });
        dialog.show();
    }

    /** Says plainly that this phone will not schedule the automatic upload, instead of crashing. */
    private void noteDriveNotScheduled() {
        refreshDrive();
        android.widget.Toast.makeText(this, R.string.settings_drive_no_schedule,
                android.widget.Toast.LENGTH_LONG).show();
    }

    /** «14 ديسمبر، 12:40» — the same shape the rest of the app uses for a moment. */
    private String dayAndTime(long millis) {
        java.time.ZonedDateTime at = java.time.Instant.ofEpochMilli(millis)
                .atZone(java.time.ZoneId.systemDefault());
        return com.studamic.app.ui.Fmt.dateShort(at.toLocalDate()) + "، " + com.studamic.app.ui.Fmt.time(millis);
    }

    /**
     * The Drive block follows the sign-in state: the button offers the opposite action, and the
     * account line only exists while there is an account. Shared with the screenshots.
     */
    public static void applyDriveState(android.widget.TextView state, android.widget.TextView button,
                                       String email, android.content.Context context) {
        boolean signedIn = email != null && !email.isEmpty();
        if (button != null) {
            button.setText(signedIn ? R.string.settings_drive_signout
                    : R.string.settings_drive_signin);
        }
        if (state == null) {
            return;
        }
        if (!signedIn) {
            // No account line while there is no account: nothing to read, nothing to remove.
            state.setText(R.string.settings_drive_off);
            state.setVisibility(android.view.View.GONE);
            return;
        }
        // The address reads left to right inside the Arabic sentence instead of jumping around.
        String readable = android.text.BidiFormatter.getInstance().unicodeWrap(email,
                android.text.TextDirectionHeuristics.LTR, false);
        state.setText(context.getString(R.string.settings_drive_on, readable));
        state.setVisibility(android.view.View.VISIBLE);
    }

    /** Signing out of Google is one tap away from losing the automatic backup, so it is confirmed. */
    private void askDriveSignOut() {
        new androidx.appcompat.app.AlertDialog.Builder(this)
                .setTitle(R.string.settings_drive_signout_title)
                .setMessage(R.string.settings_drive_signout_body)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.settings_drive_signout_ok, (dialog, which) -> {
                    DriveBackup.signOut(this);
                    DriveSyncJob.schedule(this, false);
                    refreshDrive();
                })
                .show();
    }

    private void uploadToDrive() {
        final GoogleSignInAccount account = com.google.android.gms.auth.api.signin.GoogleSignIn
                .getLastSignedInAccount(this);
        if (account == null) {
            driveSignIn.launch(DriveBackup.signInIntent(this));
            return;
        }
        Toast.makeText(this, R.string.settings_drive_uploading, Toast.LENGTH_SHORT).show();
        new Thread(() -> {
            String error = null;
            Intent consent = null;
            try {
                DriveBackup.upload(this, account);
                prefs.setDriveLastMs(System.currentTimeMillis());
                prefs.setDriveLastError("");
            } catch (com.google.android.gms.auth.UserRecoverableAuthException ask) {
                // Google wants the person to allow Drive once more: ask instead of failing quiet.
                consent = ask.getIntent();
                error = com.studamic.app.drive.DriveSync.reason(ask);
                prefs.setDriveLastError(error);
            } catch (Throwable t) {
                error = com.studamic.app.drive.DriveSync.reason(t);
                prefs.setDriveLastError(error);
            }
            final boolean failed = error != null;
            final Intent ask = consent;
            runOnUiThread(() -> {
                if (ask != null) {
                    driveSignIn.launch(ask);
                }
                Toast.makeText(this, failed ? R.string.settings_drive_failed
                        : R.string.settings_drive_ok, Toast.LENGTH_LONG).show();
                refreshDrive();
            });
        }).start();
    }

    private void refreshStudentType() {
        com.google.android.material.textfield.MaterialAutoCompleteTextView value =
                findViewById(R.id.student_type_input);
        if (value == null) {
            return;
        }
        String[] labels = getResources().getStringArray(R.array.student_types);
        int index = prefs.studentType();
        value.setText(labels[index >= 0 && index < labels.length ? index : 0], false);
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (profileNameField != null) {
            prefs.setProfileName(profileNameField.getText().toString());
        }
    }

    private void refreshAvatar() {
        android.widget.ImageView view = findViewById(R.id.profile_photo);
        if (view == null) {
            return;
        }
        android.graphics.Bitmap photo = Avatar.load(this);
        if (photo == null) {
            // no picture yet: the hairline frame stays empty, no app icon
            view.setImageDrawable(null);
        } else {
            view.setImageBitmap(photo);
        }
    }
}
