package com.studamic.app.drive;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.app.job.JobInfo;
import android.app.job.JobScheduler;
import android.content.Context;

import androidx.test.core.app.ApplicationProvider;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.List;

/** A job controller that refuses must be a message, never an exception out of the screen. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class DriveSyncJobGuardTest {

    private final Context ctx = ApplicationProvider.getApplicationContext();

    /** The refusal Hamza's phone gave: the user handle the job would belong to is gone. */
    private static class RefusingScheduler implements DriveSyncJob.Scheduler {
        @Override
        public int schedule(JobInfo job) {
            throw new IllegalArgumentException("Tried to schedule job for non-existent u0!");
        }

        @Override
        public void cancel(int id) {
            throw new IllegalArgumentException("Tried to cancel job for non-existent u0!");
        }
    }

    /** A controller that answers politely and still says no. */
    private static class QuietNoScheduler implements DriveSyncJob.Scheduler {
        @Override
        public int schedule(JobInfo job) {
            return JobScheduler.RESULT_FAILURE;
        }

        @Override
        public void cancel(int id) {
        }
    }

    @Test
    public void aRefusedJobIsAFalseAndNotACrash() {
        assertFalse("a thrown refusal must come back as false",
                DriveSyncJob.scheduleWith(new RefusingScheduler(), ctx, true));
        assertTrue("turning it off against a refusing controller must not crash either",
                DriveSyncJob.scheduleWith(new RefusingScheduler(), ctx, false));
    }

    @Test
    public void aPolitelyRefusedJobIsAlsoFalse() {
        assertFalse(DriveSyncJob.scheduleWith(new QuietNoScheduler(), ctx, true));
    }

    @Test
    public void aWorkingControllerIsTrue() {
        assertTrue(DriveSyncJob.schedule(ctx, true));
        assertTrue(DriveSyncJob.schedule(ctx, false));
    }

    @Test
    public void noControllerAtAllIsFalse() {
        assertFalse(DriveSyncJob.scheduleWith(null, ctx, true));
    }
}
