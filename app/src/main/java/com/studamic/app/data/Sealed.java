package com.studamic.app.data;

import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;

import java.nio.charset.StandardCharsets;
import java.security.KeyStore;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

/**
 * The one key the app keeps on the phone, held by the system keystore and never written down
 * anywhere. Everything the app stores is sealed with it before it touches the disk, so the
 * preferences file holds no readable value at all.
 *
 * If the keystore cannot hand out the key, nothing is written in the clear: the store simply
 * cannot be saved, and {@link #problem} says so once so a screen can tell the person.
 */
public final class Sealed {

    private static final String KEYSTORE = "AndroidKeyStore";
    private static final String ALIAS = "studamic-local-v1";
    private static final String MARK = "s1:";
    private static final int TAG_BITS = 128;

    /** Empty when all is well; otherwise what to tell the person, once. */
    public static String problem = "";

    private static Sealed only;

    /** Robolectric has no keystore; a run-local key keeps tests honest without touching a device. */
    private static SecretKey testKey;

    private final SecretKey key;

    private Sealed(SecretKey key) {
        this.key = key;
    }

    /** The key for this install, made on first use and reused after that. */
    public static synchronized Sealed get() {
        if (only != null) {
            return only;
        }
        try {
            KeyStore store = KeyStore.getInstance(KEYSTORE);
            store.load(null);
            if (!store.containsAlias(ALIAS)) {
                KeyGenerator maker = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE);
                maker.init(new KeyGenParameterSpec.Builder(ALIAS,
                        KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                        .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                        .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                        .setKeySize(256)
                        .setUserAuthenticationRequired(false)
                        .build());
                maker.generateKey();
            }
            java.security.Key found = store.getKey(ALIAS, null);
            if (found instanceof SecretKey) {
                only = new Sealed((SecretKey) found);
                return only;
            }
            problem = "no-key";
        } catch (Throwable e) {
            if (android.os.Build.FINGERPRINT != null
                    && android.os.Build.FINGERPRINT.contains("robolectric")) {
                try {
                    if (testKey == null) {
                        KeyGenerator maker = KeyGenerator.getInstance("AES");
                        maker.init(256);
                        testKey = maker.generateKey();
                    }
                    only = new Sealed(testKey);
                    return only;
                } catch (Throwable ignored) {
                    // fall through to the real problem below
                }
            }
            problem = "no-key";
        }
        return null;
    }

    /** True when this value was written by us, so an older plain value is still readable. */
    public static boolean isSealed(String value) {
        return value != null && value.startsWith(MARK);
    }

    /** The sealed form of a value, or null when it cannot be sealed right now. */
    public String seal(String plain) {
        try {
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, key);
            byte[] body = cipher.doFinal(plain.getBytes(StandardCharsets.UTF_8));
            byte[] iv = cipher.getIV();
            byte[] both = new byte[iv.length + body.length];
            System.arraycopy(iv, 0, both, 0, iv.length);
            System.arraycopy(body, 0, both, iv.length, body.length);
            return MARK + Base64.encodeToString(both, Base64.NO_WRAP);
        } catch (Throwable e) {
            problem = "cannot-seal";
            return null;
        }
    }

    /** The value inside a sealed string, or null when this key cannot open it. */
    public String open(String sealed) {
        if (!isSealed(sealed)) {
            return null;
        }
        try {
            byte[] both = Base64.decode(sealed.substring(MARK.length()), Base64.NO_WRAP);
            if (both.length <= 12) {
                return null;
            }
            byte[] iv = new byte[12];
            byte[] body = new byte[both.length - 12];
            System.arraycopy(both, 0, iv, 0, 12);
            System.arraycopy(both, 12, body, 0, body.length);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(TAG_BITS, iv));
            return new String(cipher.doFinal(body), StandardCharsets.UTF_8);
        } catch (Throwable e) {
            problem = "cannot-open";
            return null;
        }
    }
}
