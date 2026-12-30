package com.studamic.app.update;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class UpdateRules {

    @Test
    public void readsTheBuildNumberFromTheLabel() {
        assertEquals(32, Updater.versionCodeLabel("versionCode=32"));
        assertEquals(33, Updater.versionCodeLabel("versionCode = 33"));
        assertEquals(40, Updater.versionCodeLabel("VersionCode=40"));
        assertEquals(7, Updater.versionCodeLabel("build versionCode=7 stable"));
    }

    @Test
    public void missingOrOddLabelMeansNoNumber() {
        assertEquals(0, Updater.versionCodeLabel(""));
        assertEquals(0, Updater.versionCodeLabel(null));
        assertEquals(0, Updater.versionCodeLabel("latest"));
        assertEquals(0, Updater.versionCodeLabel("versionCode="));
        assertEquals(0, Updater.versionCodeLabel("versionCode=abc"));
    }

    @Test
    public void onlyAnApkAssetCounts() {
        assertTrue(Updater.isApkAsset("Studamic-1.0.1.apk"));
        assertTrue(Updater.isApkAsset("Studamic.apk"));
        assertTrue(Updater.isApkAsset("APP.APK"));
        assertFalse(Updater.isApkAsset("Source code (zip)"));
        assertFalse(Updater.isApkAsset("studamic-1.0.1.zip"));
        assertFalse(Updater.isApkAsset("Studamic-1.0.1.apk.zip"));
        assertFalse(Updater.isApkAsset(""));
        assertFalse(Updater.isApkAsset(null));
    }

    @Test
    public void downloadProgressAndRangeResumeUseActualByteCounts() {
        assertEquals(500, Updater.progressPermille(500L, 1000L));
        assertEquals(1000, Updater.progressPermille(1500L, 1000L));
        assertEquals(0, Updater.progressPermille(500L, -1L));
        assertEquals(Long.valueOf(10400000L), Updater.contentRangeTotal(
                "bytes 8300000-10399999/10400000", 8300000L));
        assertEquals(Long.valueOf(-1L), Updater.contentRangeTotal(
                "bytes 8300000-10399999/*", 8300000L));
        assertNull(Updater.contentRangeTotal("bytes 8300001-10399999/10400000", 8300000L));
        assertTrue(Updater.shouldRetryHttpStatus(408));
        assertTrue(Updater.shouldRetryHttpStatus(429));
        assertTrue(Updater.shouldRetryHttpStatus(503));
        assertFalse(Updater.shouldRetryHttpStatus(404));
    }

    @Test
    public void onlyAHigherBuildNumberCounts() {
        assertTrue(Updater.isNewer(33, 32));
        assertFalse(Updater.isNewer(32, 32));
        assertFalse(Updater.isNewer(31, 32));
        assertFalse(Updater.isNewer(0, 32));
    }

    /** One release, the way GitHub returns it: an APK, its checksum file, and the build number in the label. */
    private static String release(String tag, String label, String apkName) {
        String base = "https://github.com/HamzaHossam01/studamic/releases/download/" + tag + "/";
        return "{\"tag_name\":\"" + tag + "\",\"draft\":false,\"prerelease\":false,\"body\":\"notes\","
                + "\"assets\":["
                + "{\"name\":\"" + apkName + ".apk.sha256\",\"label\":\"\",\"state\":\"uploaded\",\"size\":96,"
                + "\"browser_download_url\":\"" + base + apkName + ".apk.sha256\"},"
                + "{\"name\":\"" + apkName + ".apk\",\"label\":\"" + label + "\",\"state\":\"uploaded\","
                + "\"size\":10279141,\"browser_download_url\":\"" + base + apkName + ".apk\"}]}";
    }

    @Test
    public void readsARealReleaseWithNoLabelAtAll() {
        Updater.Update update = Updater.parse(release("v1.0.3", "", "Studamic-1.0.3"));
        assertNotNull(update);
        assertEquals("v1.0.3", update.tag);
        assertEquals(0, update.versionCode);
        assertTrue(update.apkUrl.endsWith("/v1.0.3/Studamic-1.0.3.apk"));
        assertEquals(10279141L, update.size);
    }

    @Test
    public void theCurrentReleaseIsNotAnUpdate() {
        Updater.Update update = Updater.parse(release("v1.0.3", "", "Studamic-1.0.3"));
        assertFalse(Updater.shouldOffer(update, 72, "1.0.3", 0L, null, null));
        assertFalse(Updater.shouldOffer(update, 71, "1.0.3", 0L, null, null));
    }

    @Test
    public void aNewerBuildUnderTheSameNameIsAnUpdate() {
        Updater.Update update = Updater.parse(release("v1.0.3", "versionCode=72", "Studamic-1.0.3"));
        assertNotNull(update);
        assertEquals(72, update.versionCode);
        assertTrue(Updater.shouldOffer(update, 71, "1.0.3", 0L, null, null));
        assertFalse(Updater.shouldOffer(update, 72, "1.0.3", 0L, null, null));
    }

    @Test
    public void anOlderReleaseIsNeverOffered() {
        Updater.Update update = Updater.parse(release("v1.0.2", "", "Studamic-1.0.2"));
        assertFalse(Updater.shouldOffer(update, 72, "1.0.3", 0L, null, null));
    }

    @Test
    public void theAssetNameDoesNotHaveToMatch() {
        Updater.Update update = Updater.parse(release("v1.0.4", "", "app-release-signed"));
        assertNotNull(update);
        assertTrue(update.apkUrl.endsWith("/v1.0.4/app-release-signed.apk"));
        assertTrue(Updater.shouldOffer(update, 72, "1.0.3", 0L, null, null));
    }

    @Test
    public void aFileFromSomewhereElseIsRefused() {
        assertNull(Updater.parse(release("v1.0.4", "", "Studamic-1.0.4")
                .replace("https://github.com/", "https://example.com/")));
        assertNull(Updater.parse(release("v1.0.4", "", "Studamic-1.0.4")
                .replace("/v1.0.4/Studamic-1.0.4.apk\"", "/v1.0.9/Studamic-1.0.4.apk\"")));
    }

    @Test
    public void aReleaseWithoutAnApkIsIgnored() {
        assertNull(Updater.parse("{\"tag_name\":\"v1.0.4\",\"assets\":[{\"name\":\"notes.txt\","
                + "\"state\":\"uploaded\",\"size\":5,\"browser_download_url\":"
                + "\"https://github.com/HamzaHossam01/studamic/releases/download/v1.0.4/notes.txt\"}]}"));
        assertNull(Updater.parse("not json"));
    }

    @Test
    public void aSkippedReleaseStaysSkipped() {
        Updater.Update update = Updater.parse(release("v1.0.4", "", "Studamic-1.0.4"));
        assertFalse("the file he put off is not offered again",
                Updater.shouldOffer(update, 72, "1.0.3", 0L, null, update.key()));
        assertTrue("a skip left over from an older build hides nothing",
                Updater.shouldOffer(update, 72, "1.0.3", 0L, null, "v1.0.4"));
        assertTrue(Updater.shouldOffer(update, 72, "1.0.3", 0L, null, "v1.0.3"));
    }

    @Test
    public void readsVersionNames() {
        assertArrayEquals(new int[]{1, 0, 4}, Updater.version("v1.0.4"));
        assertArrayEquals(new int[]{1, 0, 4}, Updater.version("1.0.4"));
        assertArrayEquals(new int[]{2, 11, 0}, Updater.version("v2.11.0-beta"));
        assertNull(Updater.version("latest"));
        assertNull(Updater.version(null));
    }

    @Test
    public void aReUploadedReleaseUnderTheSameNameIsAnUpdate() {
        String json = release("v1.0.3", "", "Studamic-1.0.3")
                .replace("\"size\":10279141,", "\"size\":10279141,\"updated_at\":\"2026-12-16T20:29:00Z\",");
        Updater.Update update = Updater.parse(json);
        assertNotNull(update);
        long installedBefore = Updater.time("2026-12-10T09:00:00Z");
        assertTrue(Updater.shouldOffer(update, 72, "1.0.3", installedBefore, null, null));
        // اتثبتت بعد الرفعة: مفيش أي حاجة تتعرض تاني.
        long installedAfter = Updater.time("2026-12-16T20:31:00Z");
        assertFalse(Updater.shouldOffer(update, 72, "1.0.3", installedAfter, null, null));
    }

    @Test
    public void theSameInstalledFileIsNeverOfferedAgain() {
        String json = release("v1.0.3", "", "Studamic-1.0.3")
                .replace("\"size\":10279141,", "\"size\":10279141,"
                        + "\"updated_at\":\"2026-12-16T20:29:00Z\","
                        + "\"digest\":\"sha256:" + "a".repeat(64) + "\",");
        Updater.Update update = Updater.parse(json);
        assertNotNull(update);
        assertEquals("a".repeat(64), update.sha256);
        assertFalse(Updater.shouldOffer(update, 72, "1.0.3", 0L, "a".repeat(64), null));
        assertTrue(Updater.shouldOffer(update, 72, "1.0.3", 0L, "b".repeat(64), null));
    }

    @Test
    public void aDowngradeIsNeverInstalled() {
        assertTrue(Updater.acceptsDownload(73, 72, false));
        assertFalse("older than what is installed", Updater.acceptsDownload(71, 72, false));
        assertFalse("the very same file", Updater.acceptsDownload(72, 72, true));
        assertTrue("same build number, different bytes", Updater.acceptsDownload(72, 72, false));
    }
}
