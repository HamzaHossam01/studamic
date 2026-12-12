package com.studamic.app;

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

import com.google.android.material.materialswitch.MaterialSwitch;
import com.studamic.app.backup.BackupUtil;
import com.studamic.app.drive.DriveBackup;
import com.studamic.app.drive.DriveSyncJob;
import com.google.android.gms.auth.api.signin.GoogleSignInAccount;
import com.studamic.app.data.Avatar;
import com.studamic.app.data.Prefs;
import com.studamic.app.reminder.ReminderScheduler;
import com.studamic.app.ui.Fmt;
import com.studamic.app.ui.OnboardingActivity;
import com.studamic.app.util.Perms;

import java.io.InputStream;
import java.io.OutputStream;

public class SettingsActivity extends AppCompatActivity {
    private EditText profileNameField;

    @Override
    protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(com.studamic.app.util.AppLocale.wrap(base));
    }

    private Prefs prefs;
    private TextView driveState;
    private MaterialSwitch driveAuto;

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
                refreshDrive();
                if (!DriveBackup.signedInEmail(this).isEmpty()) {
                    // A new phone: bring the latest Drive copy back without being asked.
                    com.studamic.app.drive.DriveSync.checkRestore(this, true);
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
    private MaterialSwitch remindersSwitch;
    private MaterialSwitch whitelistSwitch;
    private MaterialSwitch dndSwitch;
    private MaterialSwitch strictSwitch;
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

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_settings);
        ((TextView) findViewById(R.id.app_version)).setText(
                getString(R.string.settings_version, BuildConfig.VERSION_NAME));
        com.studamic.app.ui.Ui.padForSystemBar(findViewById(android.R.id.content));
        if (getSupportActionBar() != null) {
            getSupportActionBar().setTitle(R.string.settings_title);
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }

        prefs = new Prefs(this);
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
        findViewById(R.id.tab_order_row).setOnClickListener(v ->
                startActivity(new android.content.Intent(this,
                        com.studamic.app.ui.TabOrderActivity.class)));
        findViewById(R.id.profile_edit_row).setOnClickListener(v ->
                com.studamic.app.ui.ProfileSheet.show(this));
        findViewById(R.id.frames_row).setOnClickListener(v ->
                startActivity(new android.content.Intent(this,
                        com.studamic.app.ui.FramesActivity.class)));
        com.google.android.material.materialswitch.MaterialSwitch frameShow =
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
                DriveBackup.signOut(this);
                DriveSyncJob.schedule(this, false);
                refreshDrive();
            }
        });
        findViewById(R.id.drive_upload).setOnClickListener(v -> uploadToDrive());
        driveAuto.setOnCheckedChangeListener((button, checked) -> {
            prefs.setDriveAuto(checked);
            DriveSyncJob.schedule(this, checked);
            if (checked) {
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
        thresholdLabel.setTextColor(getColor(R.color.text_primary));
        thresholdLabel.setTextSize(15f);
        thresholdLabel.setLayoutParams(new android.widget.LinearLayout.LayoutParams(
                0, android.widget.LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        final android.widget.TextView thresholdValue = new android.widget.TextView(this);
        thresholdValue.setTextColor(getColor(R.color.text_secondary));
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
        workValue.setText(getString(R.string.settings_minutes, Fmt.num(prefs.workMinutes())));
        breakValue.setText(getString(R.string.settings_minutes, Fmt.num(prefs.breakMinutes())));
        goalValue.setText(getString(R.string.settings_hours, Fmt.num(prefs.goalHours())));

        int blocked = prefs.blockedPackages().size();
        blockedCount.setText(blocked == 0
                ? getString(R.string.settings_blocked_none)
                : getString(R.string.settings_blocked_count, Fmt.num(blocked)));
        allowedCount.setText(getString(R.string.settings_allowed_count,
                Fmt.num(prefs.allowedPackages().size())));

        accessStatus.setText(Perms.accessibility(this)
                ? R.string.settings_access_on
                : R.string.settings_access_off);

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
        tv.setTextColor(getColor(granted ? R.color.accent_text : R.color.text_secondary));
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
            chip.setBackgroundResource(R.drawable.bg_card);
            chip.setTextColor(getColor(on ? R.color.accent_soft : R.color.text_secondary));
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
        if (email.isEmpty()) {
            driveState.setText(R.string.settings_drive_off);
            prefs.setDriveEmail("");
            if (driveAuto != null) {
                driveAuto.setChecked(false);
            }
        } else {
            prefs.setDriveEmail(email);
            driveState.setText(getString(R.string.settings_drive_on, email));
            if (driveAuto != null) {
                driveAuto.setChecked(prefs.driveAuto());
            }
        }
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
            try {
                DriveBackup.upload(this, account);
                prefs.setDriveLastMs(System.currentTimeMillis());
            } catch (Throwable t) {
                error = t.getClass().getSimpleName();
            }
            final String message = error;
            runOnUiThread(() -> Toast.makeText(this,
                    message == null ? R.string.settings_drive_ok : R.string.settings_drive_failed,
                    Toast.LENGTH_LONG).show());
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
            view.setImageResource(R.mipmap.ic_launcher);
        } else {
            view.setImageBitmap(photo);
        }
    }
}
