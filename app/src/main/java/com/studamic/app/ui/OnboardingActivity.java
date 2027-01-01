package com.studamic.app.ui;

import android.Manifest;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.os.Handler;
import android.os.Looper;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;

import java.io.OutputStream;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;

import com.studamic.app.R;
import com.studamic.app.data.Prefs;
import com.studamic.app.util.Perms;

/** Five permission cards, one at a time. Every card is optional and skippable. */
public class OnboardingActivity extends com.studamic.app.ui.StudamicActivity {

    @Override
    protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(com.studamic.app.util.AppLocale.wrap(base));
    }

    private static final int STEPS = 6;

    private int step = 0;
    private Prefs prefs;
    private TextView stepLabel;
    private AppButton next;
    private final View[] cards = new View[STEPS];
    private final TextView[] states = new TextView[STEPS];
    private ActivityResultLauncher<String> notificationPermission;
    /** True from the tap until the phone has had its say, so one tap is one request. */
    private boolean askingNotification;
    private ActivityResultLauncher<String> calendarPermission;

    private final ActivityResultLauncher<Intent> driveSignInOnboard = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(), result -> {
                String email = com.studamic.app.drive.DriveBackup.signedInEmail(this);
                Toast.makeText(this, email.isEmpty() ? getString(R.string.settings_drive_off)
                        : getString(R.string.settings_drive_on, email), Toast.LENGTH_LONG).show();
                refreshDriveButton();
                if (!email.isEmpty()) {
                    // A new phone, first run: bring his work back from Drive right away.
                    com.studamic.app.drive.DriveSync.checkRestore(this, true);
                }
            });

    /** Optional: save the same backup file to Drive (or anywhere) through the system file picker. */
    private final ActivityResultLauncher<String> driveBackup = registerForActivityResult(
            new ActivityResultContracts.CreateDocument("application/json"), uri -> {
                if (uri == null) {
                    return;
                }
                try (OutputStream out = getContentResolver().openOutputStream(uri)) {
                    com.studamic.app.backup.BackupUtil.writeJson(this, out);
                    Toast.makeText(this, R.string.drive_backup_ok, Toast.LENGTH_SHORT).show();
                } catch (Exception e) {
                    Toast.makeText(this, R.string.drive_backup_failed, Toast.LENGTH_SHORT).show();
                }
            });

    /** The screen re-reads every permission while it is in front, so a grant made in the
     *  system settings shows up the moment he comes back - no restart, no waiting. */
    private final Handler stateHandler = new Handler(Looper.getMainLooper());
    private final Runnable stateTick = new Runnable() {
        @Override
        public void run() {
            refreshStates();
            stateHandler.postDelayed(this, 700);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_onboarding);
        prefs = new Prefs(this);
        stepLabel = findViewById(R.id.onboarding_step);
        next = findViewById(R.id.onboarding_next);

        // Nothing of this screen sits under a system bar, in either orientation.
        android.view.View root = findViewById(android.R.id.content);
        androidx.core.view.ViewCompat.setOnApplyWindowInsetsListener(root, (view, insets) -> {
            androidx.core.graphics.Insets bars = insets.getInsets(
                    androidx.core.view.WindowInsetsCompat.Type.systemBars());
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });

        cards[0] = findViewById(R.id.step_notif);
        cards[1] = findViewById(R.id.step_access);
        cards[2] = findViewById(R.id.step_dnd);
        cards[3] = findViewById(R.id.step_alarm);
        cards[4] = findViewById(R.id.step_battery);
        cards[5] = findViewById(R.id.step_calendar);

        states[0] = findViewById(R.id.state_notif);
        states[1] = findViewById(R.id.state_access);
        states[2] = findViewById(R.id.state_dnd);
        states[3] = findViewById(R.id.state_alarm);
        states[4] = findViewById(R.id.state_battery);
        states[5] = findViewById(R.id.state_calendar);

        notificationPermission = registerForActivityResult(
                new ActivityResultContracts.RequestPermission(), granted -> {
                    askingNotification = false;
                    refreshStates();
                    // The phone only asks once or twice. When it will not ask again, the way to
                    // the switch is shown here instead of leaving a tap that does nothing.
                    if (!granted && Build.VERSION.SDK_INT >= 33
                            && !shouldShowRequestPermissionRationale(
                                    Manifest.permission.POST_NOTIFICATIONS)) {
                        showNotificationHelp();
                    }
                });
        calendarPermission = registerForActivityResult(
                new ActivityResultContracts.RequestPermission(), granted -> refreshStates());

        findViewById(R.id.btn_notif).setOnClickListener(v -> {
            // One request at a time: a second tap while the phone is still thinking is ignored,
            // so the system dialog is never asked for twice and never lands under the first.
            if (askingNotification) {
                return;
            }
            if (Build.VERSION.SDK_INT >= 33) {
                askingNotification = true;
                notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS);
                // Nothing else is shown while the phone's own dialog is up: a second window over
                // it cancels the request, which is how a tap used to end with «غير مسموح».
            } else {
                refreshStates();
                showNotificationHelp();
            }
        });
        findViewById(R.id.btn_access).setOnClickListener(v -> open("accessibility"));
        findViewById(R.id.btn_dnd).setOnClickListener(v -> open("dnd"));
        findViewById(R.id.btn_alarm).setOnClickListener(v -> open("alarm"));
        findViewById(R.id.btn_battery).setOnClickListener(v -> open("battery"));
        findViewById(R.id.btn_calendar).setOnClickListener(v ->
                calendarPermission.launch(Manifest.permission.READ_CALENDAR));

        findViewById(R.id.btn_drive_backup).setOnClickListener(v -> {
            if (com.studamic.app.drive.DriveBackup.signedInEmail(this).isEmpty()) {
                driveSignInOnboard.launch(com.studamic.app.drive.DriveBackup.signInIntent(this));
            } else {
                com.studamic.app.drive.DriveBackup.signOut(this);
                com.studamic.app.drive.DriveSyncJob.schedule(this, false);
                refreshDriveButton();
            }
        });
        refreshDriveButton();
        AppButton skip = findViewById(R.id.onboarding_skip);
        // the way forward carries the wash; leaving is a quiet hairline beside it
        skip.setQuiet();
        skip.setOnClickListener(v -> finishFlow());
        next.setOnClickListener(v -> {
            if (step < STEPS - 1) {
                step++;
                show();
            } else {
                finishFlow();
            }
        });
        show();
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshStates();
        stateHandler.removeCallbacks(stateTick);
        stateHandler.postDelayed(stateTick, 700);
    }

    @Override
    protected void onPause() {
        stateHandler.removeCallbacks(stateTick);
        super.onPause();
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) {
            refreshStates();
        }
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
            Toast.makeText(this, R.string.error_generic, Toast.LENGTH_SHORT).show();
        }
    }

    private void show() {
        for (int i = 0; i < STEPS; i++) {
            cards[i].setVisibility(i == step ? View.VISIBLE : View.GONE);
        }
        stepLabel.setText(getString(R.string.onboarding_step_of,
                Fmt.num(step + 1), Fmt.num(STEPS)));
        next.setText(step == STEPS - 1 ? R.string.onboarding_done : R.string.onboarding_next);
    }

    private void refreshStates() {
        boolean[] ok = {
                Perms.notifications(this),
                Perms.accessibility(this),
                Perms.dnd(this),
                Perms.exactAlarms(this),
                Perms.batteryUnrestricted(this),
                Perms.calendar(this)
        };
        for (int i = 0; i < STEPS; i++) {
            states[i].setText(ok[i] ? R.string.perm_granted : R.string.perm_denied);
            states[i].setTextColor(Tok.color(ok[i] ? R.attr.tok_signal_ink : R.attr.tok_ink_label));
        }
    }

    private void finishFlow() {
        prefs.setOnboardingDone(true);
        if (!isFinishing()) {
            startActivity(new Intent(this, com.studamic.app.MainActivity.class));
        }
        finish();
    }

    /** This phone refuses the battery screen: say what to set by hand. */
    private void showBatteryBlocked() {
        new android.app.AlertDialog.Builder(this)
                .setTitle(R.string.battery_row_title)
                .setMessage(R.string.battery_blocked)
                .setPositiveButton(R.string.ok, null)
                .show();
    }

    /** The welcome screen button says what it will do: sign in, or sign out once signed in. */
    /** Where the notification switch lives, for a phone that refused to show the dialog. */
    void showNotificationHelp() {
        new androidx.appcompat.app.AlertDialog.Builder(this)
                .setTitle(R.string.onboarding_notif_title)
                .setMessage(R.string.onboarding_notif_help)
                .setPositiveButton(R.string.onboarding_notif_settings, (d, w) -> {
                    try {
                        android.content.Intent intent = new android.content.Intent(
                                android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS);
                        intent.putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, getPackageName());
                        startActivity(intent);
                    } catch (Throwable ignored) {
                        // a phone without that screen keeps the message and nothing else
                    }
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private void refreshDriveButton() {
        android.widget.Button button = findViewById(R.id.btn_drive_backup);
        if (button == null) {
            return;
        }
        String email = com.studamic.app.drive.DriveBackup.signedInEmail(this);
        button.setText(email.isEmpty() ? R.string.onboarding_drive_signin : R.string.settings_drive_signout);
    }
}
