package com.studamic.app.drive;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;

import androidx.appcompat.app.AlertDialog;

import com.google.android.gms.auth.api.signin.GoogleSignIn;
import com.google.android.gms.auth.api.signin.GoogleSignInAccount;
import com.studamic.app.R;
import com.studamic.app.backup.BackupUtil;
import com.studamic.app.data.Db;
import com.studamic.app.data.Prefs;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * Keeps one backup in Drive and brings it back on a new phone. Nothing here runs before the
 * person signs in to Drive on purpose.
 */
public final class DriveSync {

    private static final long DAY_MS = 24L * 60L * 60L * 1000L;
    /** A session this long is worth a fresh copy straight away. */
    private static final long LONG_SESSION_MS = 25L * 60L * 1000L;

    private static boolean restoreChecked;

    private DriveSync() {
    }

    /** Once a day at most: keeps the Drive copy close to the phone without anyone asking. */
    public static void maybeBackup(Context context) {
        final Context app = context.getApplicationContext();
        final Prefs prefs = new Prefs(app);
        if (!prefs.driveAuto()) {
            return;
        }
        if (System.currentTimeMillis() - prefs.lastBackupAt() < DAY_MS) {
            return;
        }
        backupNow(app);
    }

    /** A long session just ended, so the copy is refreshed even if one was made this morning. */
    public static void afterSession(Context context, long studiedMs) {
        if (studiedMs < LONG_SESSION_MS) {
            return;
        }
        backupNow(context.getApplicationContext());
    }

    private static void backupNow(final Context app) {
        new Thread(() -> {
            try {
                GoogleSignInAccount account = GoogleSignIn.getLastSignedInAccount(app);
                if (account == null || !new Prefs(app).driveAuto()) {
                    return;
                }
                DriveBackup.upload(app, account);
                new Prefs(app).setDriveLastError("");
            } catch (Throwable t) {
                // Offline, or the account needs signing in again. The reason is kept so the
                // settings screen can say what happened instead of failing without a word.
                new Prefs(app).setDriveLastError(reason(t));
            }
        }, "studamic-backup").start();
    }

    /** A short, plain reason: the class name plus the message when there is one. */
    public static String reason(Throwable t) {
        String message = t.getMessage();
        return message == null || message.isEmpty()
                ? t.getClass().getSimpleName()
                : t.getClass().getSimpleName() + ": " + message;
    }

    /** Looks for a backup in Drive once, after a sign-in or on opening the app. */
    public static void checkRestore(final Activity activity) {
        checkRestore(activity, false);
    }

    /** A sign-in just happened: look again even if this launch already looked. */
    public static void checkRestore(final Activity activity, boolean afterSignIn) {
        if (restoreChecked && !afterSignIn) {
            return;
        }
        restoreChecked = true;
        new Thread(() -> {
            GoogleSignInAccount account = GoogleSignIn.getLastSignedInAccount(activity);
            if (account == null) {
                return;
            }
            DriveBackup.Found found = null;
            try {
                found = DriveBackup.latest(activity, account);
            } catch (Throwable ignored) {
                // no Drive access right now: say nothing and try again next launch
                return;
            }
            final DriveBackup.Found backup = found;
            activity.runOnUiThread(() -> offer(activity, backup));
        }, "studamic-restore").start();
    }

    private static boolean localIsEmpty(Context context) {
        Db db = Db.get(context);
        return db.subjects().isEmpty() && db.allSessions().isEmpty() && db.allTasks().isEmpty();
    }

    private static void offer(final Activity activity, final DriveBackup.Found backup) {
        if (activity.isFinishing()) {
            return;
        }
        String when = backup == null ? "" : day(backup.writtenMs);
        if (backup == null) {
            if (!localIsEmpty(activity)) {
                return;
            }
            new AlertDialog.Builder(activity)
                    .setTitle(R.string.backup_none_title)
                    .setMessage(R.string.backup_none_body)
                    .setPositiveButton(R.string.backup_start_fresh, null)
                    .setNegativeButton(R.string.backup_open_settings, (d, w) ->
                            activity.startActivity(new Intent(activity,
                                    com.studamic.app.SettingsActivity.class)))
                    .show();
            return;
        }
        if (localIsEmpty(activity)) {
            restore(activity, backup, true);
            return;
        }
        new AlertDialog.Builder(activity)
                .setTitle(R.string.backup_found_title)
                .setMessage(activity.getString(R.string.backup_found_body, when))
                .setPositiveButton(R.string.backup_restore_now, (d, w) ->
                        restore(activity, backup, false))
                .setNegativeButton(R.string.backup_later, null)
                .show();
    }

    /** Restores the backup, but never at the cost of what is already on the phone. */
    private static void restore(final Activity activity, final DriveBackup.Found backup,
                                final boolean quiet) {
        final File safety = new File(activity.getFilesDir(), "before-restore.json");
        try (FileOutputStream out = new FileOutputStream(safety)) {
            BackupUtil.writeJson(activity, out);
        } catch (Exception ignored) {
            // the safety copy is a courtesy; a failure here must not block the restore
        }
        try {
            int added = BackupUtil.restore(activity, new ByteArrayInputStream(backup.bytes));
            new Prefs(activity).setLastBackupAt(System.currentTimeMillis());
            new AlertDialog.Builder(activity)
                    .setTitle(R.string.backup_restored_title)
                    .setMessage(activity.getString(R.string.backup_restored_body,
                            day(backup.writtenMs)))
                    .setPositiveButton(R.string.ok, null)
                    .show();
            if (added <= 0 && quiet) {
                // nothing new came back: the message above already says what happened
            }
        } catch (Exception e) {
            new AlertDialog.Builder(activity)
                    .setTitle(R.string.backup_failed_title)
                    .setMessage(R.string.backup_failed_body)
                    .setPositiveButton(R.string.ok, null)
                    .show();
        }
    }

    private static String day(long millis) {
        return new SimpleDateFormat("d MMMM yyyy", new Locale("ar")).format(new Date(millis));
    }

    /** Shown once, the first time a backup is possible, in the same voice as the rest. */
    public static void explainOnce(final Activity activity) {
        final Prefs prefs = new Prefs(activity);
        if (prefs.backupExplained() || !prefs.driveAuto()
                || GoogleSignIn.getLastSignedInAccount(activity) == null) {
            return;
        }
        new AlertDialog.Builder(activity)
                .setTitle(R.string.backup_explain_title)
                .setMessage(R.string.backup_explain_body)
                .setPositiveButton(R.string.ok, (d, w) -> prefs.setBackupExplained(true))
                .setOnDismissListener(d -> prefs.setBackupExplained(true))
                .show();
    }
}
