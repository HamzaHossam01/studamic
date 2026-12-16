package com.studamic.app.backup;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;

import javax.crypto.Cipher;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.PBEKeySpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * The lock on a backup file. Two ways in, and the file itself says which one it uses:
 *
 *  - no password (the default): the key lives inside the app, so the same file opens on any phone
 *    the owner signs in to, with nothing to type. Anyone reading the file on Drive sees bytes.
 *    Anyone who takes the APK apart can pull the key out: this protects the copy from a glance and
 *    from someone browsing the folder, not from a determined reverse engineer.
 *  - a password the person chose: the file is locked with it instead, and every restore asks.
 *
 * An older plain JSON copy is recognised by {@link #isEncrypted} and still restores.
 */
public final class BackupCrypto {

    private static final byte[] MAGIC_APP = "STUDAMIC_AK\u0001".getBytes(StandardCharsets.US_ASCII);
    private static final byte[] MAGIC_PW = "STUDAMIC_PW\u0001".getBytes(StandardCharsets.US_ASCII);

    /** The key itself, the same bytes in every build of the app. */
    private static final String KEY_B64 = "CSIT+k8FuPlLWGsz4LbaZyhwQ8rLsYYLk7RNgbUmKA8=";

    /** Shortest password the app accepts. */
    public static final int MIN_PASSWORD = 8;

    private static final int SALT_LEN = 16;
    private static final int IV_LEN = 12;
    private static final int TAG_BITS = 128;
    private static final int MIN_BODY = 16;
    private static final int ITERATIONS = 200_000;

    private BackupCrypto() {
    }

    /** True when these bytes are a locked backup rather than plain JSON. */
    public static boolean isEncrypted(byte[] data) {
        return startsWith(data, MAGIC_APP) || startsWith(data, MAGIC_PW);
    }

    /** True when the file needs a password the person chose. */
    public static boolean isPasswordLocked(byte[] data) {
        return startsWith(data, MAGIC_PW);
    }

    /** The locked form with the key inside the app. */
    public static byte[] encrypt(byte[] plain) throws Exception {
        return seal(plain, MAGIC_APP, appKey(), null);
    }

    /** The locked form with a password the person chose. */
    public static byte[] encrypt(byte[] plain, String password) throws Exception {
        if (password == null || password.length() < MIN_PASSWORD) {
            throw new IllegalArgumentException("password too short");
        }
        byte[] salt = new byte[SALT_LEN];
        new SecureRandom().nextBytes(salt);
        return seal(plain, MAGIC_PW, passwordKey(password, salt), salt);
    }

    /** The backup inside a locked file. [password] may be null for an app-key file. */
    public static byte[] decrypt(byte[] payload, String password) throws Exception {
        if (startsWith(payload, MAGIC_APP)) {
            return open(payload, MAGIC_APP.length, appKey());
        }
        if (startsWith(payload, MAGIC_PW)) {
            if (password == null || password.isEmpty()) {
                throw new IllegalArgumentException("password required");
            }
            int offset = MAGIC_PW.length;
            if (payload.length < offset + SALT_LEN + IV_LEN + MIN_BODY) {
                throw new IllegalArgumentException("backup too short");
            }
            byte[] salt = Arrays.copyOfRange(payload, offset, offset + SALT_LEN);
            offset += SALT_LEN;
            return open(payload, offset, passwordKey(password, salt));
        }
        throw new IllegalArgumentException("not a locked backup");
    }

    private static byte[] seal(byte[] plain, byte[] magic, SecretKeySpec key, byte[] salt)
            throws Exception {
        if (plain == null) {
            throw new IllegalArgumentException("nothing to encrypt");
        }
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE, key);
        byte[] body = cipher.doFinal(plain);
        byte[] iv = cipher.getIV();

        ByteArrayOutputStream out = new ByteArrayOutputStream(
                magic.length + (salt == null ? 0 : salt.length) + IV_LEN + body.length);
        out.write(magic);
        if (salt != null) {
            out.write(salt);
        }
        out.write(iv);
        out.write(body);
        return out.toByteArray();
    }

    private static byte[] open(byte[] payload, int offset, SecretKeySpec key) throws Exception {
        if (payload.length < offset + IV_LEN + MIN_BODY) {
            throw new IllegalArgumentException("backup too short");
        }
        byte[] iv = Arrays.copyOfRange(payload, offset, offset + IV_LEN);
        byte[] body = Arrays.copyOfRange(payload, offset + IV_LEN, payload.length);
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(TAG_BITS, iv));
        return cipher.doFinal(body);
    }

    private static boolean startsWith(byte[] data, byte[] magic) {
        if (data == null || data.length < magic.length) {
            return false;
        }
        for (int i = 0; i < magic.length; i++) {
            if (data[i] != magic[i]) {
                return false;
            }
        }
        return true;
    }

    private static SecretKeySpec appKey() {
        return new SecretKeySpec(Base64.getDecoder().decode(KEY_B64), "AES");
    }

    private static SecretKeySpec passwordKey(String password, byte[] salt) throws Exception {
        SecretKeyFactory factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA1");
        byte[] derived = factory
                .generateSecret(new PBEKeySpec(password.toCharArray(), salt, ITERATIONS, 256))
                .getEncoded();
        return new SecretKeySpec(derived, "AES");
    }
}
