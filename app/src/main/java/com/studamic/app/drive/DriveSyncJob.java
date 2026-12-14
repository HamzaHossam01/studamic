package com.studamic.app.drive;

import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.content.ComponentName;
import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.widget.Toast;

import com.google.android.gms.auth.api.signin.GoogleSignIn;
import com.google.android.gms.auth.api.signin.GoogleSignInAccount;
import com.studamic.app.R;
import com.studamic.app.data.Prefs;

/** Periodic, opt-in upload of the same backup file to the person's Drive. */
public class DriveSyncJob extends JobService {

    private static final int JOB_ID = 4711;
    private Handler handler;

    /**
     * Turns the periodic job on or off. Returns true when the system really accepted it.
     *
     * The job controller can refuse a schedule for reasons that have nothing to do with the app:
     * a cloned-app or second-profile context, a user that is being torn down, or a quota the
     * controller will not grant. It answers by throwing out of a binder call, so nothing here may
     * be allowed to reach the screen that asked; a refusal is a false, not a crash.
     */
    public static boolean schedule(Context ctx, boolean on) {
        final JobScheduler real = (JobScheduler) ctx.getSystemService(Context.JOB_SCHEDULER_SERVICE);
        if (real == null) {
            return false;
        }
        return scheduleWith(new Scheduler() {
            @Override
            public int schedule(JobInfo job) {
                return real.schedule(job);
            }

            @Override
            public void cancel(int id) {
                real.cancel(id);
            }
        }, ctx, on);
    }

    /** The two calls this job needs, so a refusing system can be proven instead of assumed. */
    interface Scheduler {
        int schedule(JobInfo job);

        void cancel(int id);
    }

    static boolean scheduleWith(Scheduler scheduler, Context ctx, boolean on) {
        if (scheduler == null) {
            return false;
        }
        try {
            scheduler.cancel(JOB_ID);
        } catch (Throwable ignored) {
            // cancelling what is not there is not a failure worth reporting
        }
        if (!on) {
            return true;
        }
        try {
            JobInfo job = new JobInfo.Builder(JOB_ID, new ComponentName(ctx, DriveSyncJob.class))
                    .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                    .setPeriodic(6L * 60L * 60L * 1000L)
                    .setPersisted(true)
                    .build();
            return scheduler.schedule(job) == JobScheduler.RESULT_SUCCESS;
        } catch (Throwable t) {
            new Prefs(ctx).setDriveLastError(DriveSync.reason(t));
            return false;
        }
    }

    @Override
    public boolean onStartJob(JobParameters params) {
        handler = new Handler(Looper.getMainLooper());
        new Thread(() -> {
            boolean ok = false;
            try {
                GoogleSignInAccount account = GoogleSignIn.getLastSignedInAccount(this);
                if (account != null && new Prefs(this).driveAuto()) {
                    DriveBackup.upload(this, account);
                    new Prefs(this).setDriveLastMs(System.currentTimeMillis());
                    new Prefs(this).setDriveLastError("");
                    ok = true;
                }
            } catch (Throwable t) {
                new Prefs(this).setDriveLastError(DriveSync.reason(t));
                ok = false;
            }
            final boolean done = ok;
            handler.post(() -> jobFinished(params, !done));
        }).start();
        return true;
    }

    @Override
    public boolean onStopJob(JobParameters params) {
        return true;
    }
}
