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

    public static void schedule(Context ctx, boolean on) {
        JobScheduler scheduler = (JobScheduler) ctx.getSystemService(Context.JOB_SCHEDULER_SERVICE);
        if (scheduler == null) {
            return;
        }
        scheduler.cancel(JOB_ID);
        if (!on) {
            return;
        }
        JobInfo job = new JobInfo.Builder(JOB_ID, new ComponentName(ctx, DriveSyncJob.class))
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                .setPeriodic(6L * 60L * 60L * 1000L)
                .setPersisted(true)
                .build();
        scheduler.schedule(job);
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
                    ok = true;
                }
            } catch (Throwable ignored) {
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
