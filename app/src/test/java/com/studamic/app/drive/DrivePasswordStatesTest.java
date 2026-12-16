package com.studamic.app.drive;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import android.content.Context;

import androidx.test.core.app.ApplicationProvider;

import com.studamic.app.R;
import com.studamic.app.backup.BackupCrypto;
import com.studamic.app.data.Prefs;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.nio.charset.StandardCharsets;

/**
 * The four password states of the Drive copy, on the code that actually uploads:
 *
 * 1. no password: the file is locked with the key inside the app and opens with nothing typed;
 * 2. a password: the file is locked with it, and a restore has to ask;
 * 3. the password removed: the next upload goes back to the app key;
 * 4. an older copy keeps the lock it was written with, and says so when it cannot be opened.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class DrivePasswordStatesTest {

    private static final String PASSWORD = "كلمة-سر-قوية";
    private static final String WRONG = "كلمة-غلط-تماما";
    private static final byte[] PLAIN =
            "{\"sessions\":[1,2,3],\"name\":\"حمزة\"}".getBytes(StandardCharsets.UTF_8);

    private Context ctx;
    /** The Arabic resources, so the check does not depend on the machine's locale. */
    private Context arabic;
    private Prefs prefs;

    @Before
    public void setUp() {
        ctx = ApplicationProvider.getApplicationContext();
        android.content.res.Configuration config =
                new android.content.res.Configuration(ctx.getResources().getConfiguration());
        config.setLocale(new java.util.Locale("ar"));
        arabic = ctx.createConfigurationContext(config);
        prefs = new Prefs(ctx);
        prefs.setDrivePassword("");
    }

    /** The bytes exactly as they go to Drive. */
    private byte[] uploaded(String password) throws Exception {
        prefs.setDrivePassword(password == null ? "" : password);
        return DriveBackup.lockedCopy(ctx, PLAIN);
    }

    // ---------- 1 ----------
    @Test
    public void withNoPasswordTheFileIsAppKeyLockedAndOpensWithNothingTyped() throws Exception {
        byte[] file = uploaded(null);

        assertTrue("مشفّر", BackupCrypto.isEncrypted(file));
        assertFalse("مش بكلمة سر", BackupCrypto.isPasswordLocked(file));
        assertFalse("مش نص ظاهر", new String(file, StandardCharsets.ISO_8859_1).contains("حمزة"));
        assertArrayEquals("وبيتفتح من غير أي حاجة", PLAIN, BackupCrypto.decrypt(file, null));
    }

    @Test
    public void withNoPasswordTheSettingsLineDoesNotClaimAPasswordOrSayItIsUnencrypted() {
        String line = arabic.getString(R.string.settings_drive_password_none);
        assertTrue("بيقول إنها متشفّرة: " + line, line.contains("مشفّرة"));
        assertFalse("ومش بيقول إنها مكشوفة: " + line, line.contains("من غير تشفير"));
        assertFalse("ومش بيدّعي كلمة سر موجودة: " + line, line.contains("مقفولة بكلمة سر"));
    }

    // ---------- 2 ----------
    @Test
    public void withAPasswordTheFileIsLockedByItAndARestoreHasToAsk() throws Exception {
        byte[] file = uploaded(PASSWORD);

        assertTrue("مقفولة بكلمة سر", BackupCrypto.isPasswordLocked(file));
        try {
            BackupCrypto.decrypt(file, null);
            fail("من غير الكلمة ما كانش المفروض تفتح");
        } catch (Exception expected) {
            // الاسترجاع بيسأل، ومفيش فتح من غير سؤال
        }
        assertArrayEquals("وبالكلمة بتتفتح", PLAIN, BackupCrypto.decrypt(file, PASSWORD));
        try {
            BackupCrypto.decrypt(file, WRONG);
            fail("الكلمة الغلط ما كانش المفروض تفتح");
        } catch (Exception expected) {
            // الغلط بيفشل، ومفيش حاجة نص-مفتوحة
        }
        assertArrayEquals("والكلمة الصح لسه شغالة بعد الغلط", PLAIN, BackupCrypto.decrypt(file, PASSWORD));
    }

    @Test
    public void withAPasswordTheSettingsLineSaysSo() {
        prefs.setDrivePassword(PASSWORD);
        String line = arabic.getString(R.string.settings_drive_password_set);
        assertTrue("بيقول إنها مقفولة بكلمة سر: " + line, line.contains("كلمة سر"));
    }

    // ---------- 3 ----------
    @Test
    public void removingThePasswordPutsTheNextUploadBackOnTheAppKey() throws Exception {
        assertTrue(BackupCrypto.isPasswordLocked(uploaded(PASSWORD)));

        byte[] afterRemoval = uploaded(null);
        assertFalse("مش بكلمة سر", BackupCrypto.isPasswordLocked(afterRemoval));
        assertTrue("بمفتاح التطبيق", BackupCrypto.isEncrypted(afterRemoval));
        assertArrayEquals("وبيتفتح من غير كلمة", PLAIN, BackupCrypto.decrypt(afterRemoval, null));
        assertFalse("والكلام بيطابق الواقع",
                arabic.getString(R.string.settings_drive_password_none).contains("مقفولة بكلمة سر"));
    }

    // ---------- 4 ----------
    @Test
    public void anOlderCopyKeepsItsOwnLock() throws Exception {
        byte[] appKeyCopy = uploaded(null);
        byte[] passwordCopy = uploaded(PASSWORD);
        byte[] afterRemoval = uploaded(null);

        assertArrayEquals("نسخة قبل الكلمة لسه بتتفتح", PLAIN, BackupCrypto.decrypt(appKeyCopy, null));
        assertArrayEquals("ونسخة بعد الشيل لسه بتتفتح", PLAIN, BackupCrypto.decrypt(afterRemoval, null));
        try {
            BackupCrypto.decrypt(passwordCopy, null);
            fail("نسخة الكلمة ما بتتفتحش من غيرها");
        } catch (Exception expected) {
            // والتطبيق بيقول كده بوضوح في شاشة الاسترجاع
        }
        assertArrayEquals("وبكلمتها القديمة بتتفتح", PLAIN, BackupCrypto.decrypt(passwordCopy, PASSWORD));
    }

    @Test
    public void theShortestAcceptedPasswordIsEightCharacters() {
        assertEquals(8, BackupCrypto.MIN_PASSWORD);
    }
}
