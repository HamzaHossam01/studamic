package com.studamic.app;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import com.studamic.app.backup.BackupCrypto;

import org.junit.Test;

import java.nio.charset.StandardCharsets;

/** The file is locked with the key inside the app, so any phone running the app can open it. */
public class BackupCryptoTest {

    private byte[] plain() {
        return ("{\"app\":\"studamic\",\"sessions\":[{\"subject\":\"رياضيات\","
                + "\"note\":\"قعدت أراجع الفصل التالت\"}]}").getBytes(StandardCharsets.UTF_8);
    }

    @Test
    public void theAppOpensItsOwnFile() throws Exception {
        byte[] locked = BackupCrypto.encrypt(plain());

        assertTrue(BackupCrypto.isEncrypted(locked));
        assertFalse("no password needed", BackupCrypto.isPasswordLocked(locked));
        assertArrayEquals(plain(), BackupCrypto.decrypt(locked, null));
    }

    @Test
    public void aPasswordTakesOverWhenThePersonSetsOne() throws Exception {
        byte[] locked = BackupCrypto.encrypt(plain(), "مذاكرة-2026");

        assertTrue(BackupCrypto.isEncrypted(locked));
        assertTrue("the file says it needs a password", BackupCrypto.isPasswordLocked(locked));
        assertArrayEquals(plain(), BackupCrypto.decrypt(locked, "مذاكرة-2026"));

        try {
            BackupCrypto.decrypt(locked, "كلمة-تانية-خالص");
            fail("a wrong password must not return data");
        } catch (Exception expected) {
            // the authentication tag rejects it
        }
        try {
            BackupCrypto.decrypt(locked, null);
            fail("a locked file needs its password");
        } catch (Exception expected) {
            // refused before any decryption
        }
    }

    @Test
    public void theFileCarriesNoneOfTheDataInTheClear() throws Exception {
        byte[] locked = BackupCrypto.encrypt(plain());
        String asText = new String(locked, StandardCharsets.ISO_8859_1);

        assertFalse(asText.contains("رياضيات"));
        assertFalse(asText.contains("sessions"));
        assertFalse(asText.contains("studamic"));

        String withPassword = new String(BackupCrypto.encrypt(plain(), "مذاكرة-2026"),
                StandardCharsets.ISO_8859_1);
        assertFalse(withPassword.contains("رياضيات"));
        assertFalse(withPassword.contains("sessions"));
    }

    @Test
    public void aDamagedFileOpensNothing() throws Exception {
        byte[] locked = BackupCrypto.encrypt(plain());
        byte[] damaged = locked.clone();
        damaged[damaged.length - 1] ^= 0x5A;
        try {
            byte[] opened = BackupCrypto.decrypt(damaged, null);
            fail("a damaged file must not return data, got " + opened.length + " bytes");
        } catch (Exception expected) {
            // the authentication tag rejects it
        }
    }

    @Test
    public void twoFilesOfTheSameDataAreNotIdentical() throws Exception {
        byte[] first = BackupCrypto.encrypt(plain());
        byte[] second = BackupCrypto.encrypt(plain());

        assertFalse(java.util.Arrays.equals(first, second));
        assertArrayEquals(plain(), BackupCrypto.decrypt(second, null));
    }

    @Test
    public void anOlderPlainBackupIsStillRecognised() {
        assertFalse(BackupCrypto.isEncrypted(plain()));
        assertFalse(BackupCrypto.isEncrypted(new byte[0]));
        assertFalse(BackupCrypto.isEncrypted(null));
    }
}
