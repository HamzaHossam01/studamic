package com.studamic.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.content.Context;

import com.studamic.app.backup.BackupCrypto;
import com.studamic.app.backup.BackupUtil;
import com.studamic.app.data.Db;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;

/**
 * The whole path a new phone takes: the file comes down from Drive locked, the phone has only
 * the app, and the study data comes back out of it with no password and no old device.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class DriveBackupEncryptionTest {

    private void wipe(Db db) {
        for (String table : new String[]{"sessions", "tasks", "cards", "exams", "attendance",
                "subject_plans", "protected_days", "subjects"}) {
            db.getWritableDatabase().delete(table, null, null);
        }
    }

    @Test
    public void aLockedCopyRestoresWithNothingButTheApp() throws Exception {
        Context ctx = RuntimeEnvironment.getApplication();
        Db db = Db.get(ctx);
        wipe(db);
        long math = db.addSubject("رياضيات", 0xFF1E6BFF);
        long now = 1797088000000L;
        db.addSession(math, now - 3_600_000L, now, 3_600_000L, "free", "نية", -1L, 2, 60_000L, 42);

        ByteArrayOutputStream plain = new ByteArrayOutputStream();
        BackupUtil.writeJson(ctx, plain);
        byte[] locked = BackupCrypto.encrypt(plain.toByteArray());
        assertTrue("the copy is locked", BackupCrypto.isEncrypted(locked));

        // The old phone is gone: this one has the file and the app, nothing else.
        wipe(db);
        assertEquals(0, Db.get(ctx).allSessions().size());

        byte[] opened = BackupCrypto.decrypt(locked, null);
        int added = BackupUtil.restore(ctx, new ByteArrayInputStream(opened));

        assertTrue("something came back", added > 0);
        Db back = Db.get(ctx);
        assertEquals(1, back.allSessions().size());
        assertEquals(42, back.pointsTotal());
        assertEquals("رياضيات", back.subjects().get(0).name);
    }
}
