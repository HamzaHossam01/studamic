package com.studamic.app.update;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import android.content.Context;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;

/**
 * A downloaded update is only offered for install when it really is an APK: GitHub answers a
 * release asset with a redirect, and a client that does not follow it saves a page, not a file.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class ApkFileTest {

    private File write(String name, byte[] bytes) throws Exception {
        File file = new File(RuntimeEnvironment.getApplication().getCacheDir(), name);
        try (FileOutputStream out = new FileOutputStream(file)) {
            out.write(bytes);
        }
        return file;
    }

    @Test
    public void aRealApkStartsWithPk() throws Exception {
        byte[] apk = new byte[64];
        apk[0] = 0x50;
        apk[1] = 0x4B;
        apk[2] = 0x03;
        apk[3] = 0x04;
        assertTrue(Updater.looksLikeApk(write("real.apk", apk)));
    }

    @Test
    public void aSavedWebPageIsNotAnApk() throws Exception {
        byte[] html = "<!DOCTYPE html><html><body>Found</body></html>"
                .getBytes(StandardCharsets.UTF_8);
        assertFalse(Updater.looksLikeApk(write("page.apk", html)));
    }

    @Test
    public void anEmptyFileIsNotAnApk() throws Exception {
        assertFalse(Updater.looksLikeApk(write("empty.apk", new byte[0])));
    }

    @Test
    public void aFileOfTheRightSizeButTheWrongContentIsRefused() throws Exception {
        Context context = RuntimeEnvironment.getApplication();
        byte[] html = "<html>moved</html>".getBytes(StandardCharsets.UTF_8);
        File file = write("wrong.apk", html);
        // the release says this exact size, so the size check alone would have let it through
        Updater.Update update = new Updater.Update(99, "v9.9.9", "https://github.com/x/y",
                "", file.length(), 0L, null);
        try {
            Updater.verifyCompleteDownload(context, update, file);
            fail("a page saved as an APK must be refused");
        } catch (Updater.DownloadFailure expected) {
            assertTrue(expected.reason == Updater.DownloadFailureReason.INTEGRITY);
        }
    }

    @Test
    public void theRedirectTargetIsATrustedEndpoint() throws Exception {
        assertTrue(Updater.isTrustedDownloadEndpoint(
                new java.net.URL("https://release-assets.githubusercontent.com/x/y.apk")));
        assertTrue(Updater.isTrustedDownloadEndpoint(
                new java.net.URL("https://github.com/x/y/releases/download/v1/a.apk")));
        assertFalse("a plain http download is refused",
                Updater.isTrustedDownloadEndpoint(new java.net.URL("http://github.com/a.apk")));
        assertFalse(Updater.isTrustedDownloadEndpoint(new java.net.URL("https://example.com/a.apk")));
    }
}
