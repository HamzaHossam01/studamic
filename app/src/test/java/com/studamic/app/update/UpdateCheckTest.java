package com.studamic.app.update;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * What the check answers, and why: the release's own build number decides when it states one, and
 * otherwise the file on the release does. A skip belongs to one file, never to the tag forever.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class UpdateCheckTest {

    private static final String URL =
            "https://github.com/HamzaHossam01/studamic/releases/download/v1.0.6/Studamic-1.0.6.apk";

    private static Updater.Update update(int code, String tag, long updatedAt, String sha) {
        return new Updater.Update(code, tag, URL, "", 10_000_000L, updatedAt, sha);
    }

    @Test
    public void aStatedBuildNumberDecides() {
        // the release says it is build 89 and the phone runs 88
        assertTrue(Updater.isNewer(update(89, "v1.0.6", 1L, "sha-new"),
                88, "1.0.6", 2L, "sha-old"));
        // the release says 87: re-uploaded or not, it is older than what is on the phone
        assertFalse(Updater.isNewer(update(87, "v1.0.6", 9_999L, "sha-new"),
                88, "1.0.6", 2L, "sha-old"));
        // the same build number is not an update
        assertFalse(Updater.isNewer(update(88, "v1.0.6", 9_999L, "sha-new"),
                88, "1.0.6", 2L, "sha-old"));
    }

    @Test
    public void withoutABuildNumberTheFileOnTheReleaseDecides() {
        // the release carries no versionCode label: a different APK on the same tag is an update,
        // even though it was uploaded before this copy was installed
        assertTrue(Updater.isNewer(update(0, "v1.0.6", 100L, "sha-new"),
                88, "1.0.6", 5_000L, "sha-old"));
        // the very same file: nothing to offer
        assertFalse(Updater.isNewer(update(0, "v1.0.6", 9_999L, "sha-same"),
                88, "1.0.6", 5_000L, "sha-same"));
        // no digest from GitHub: the upload time is the only clue left
        assertTrue(Updater.isNewer(update(0, "v1.0.6", 9_999L, null), 88, "1.0.6", 5_000L, null));
        assertFalse(Updater.isNewer(update(0, "v1.0.6", 100L, null), 88, "1.0.6", 5_000L, null));
    }

    @Test
    public void aHigherVersionNameIsAnUpdateAndALowerOneIsNot() {
        assertTrue(Updater.isNewer(update(0, "v1.0.7", 1L, "sha-new"), 88, "1.0.6", 5_000L,
                "sha-old"));
        assertFalse(Updater.isNewer(update(0, "v1.0.5", 9_999L, "sha-new"), 88, "1.0.6", 5_000L,
                "sha-old"));
    }

    @Test
    public void aSkipFollowsTheFileNotTheTag() {
        Updater.Update newest = update(0, "v1.0.6", 100L, "sha-89");
        assertEquals("v1.0.6|sha-89", newest.key());
        assertFalse("the file he put off is not offered again",
                Updater.shouldOffer(newest, 88, "1.0.6", 5_000L, "sha-88", newest.key()));
        assertTrue("a new file on the same tag is offered",
                Updater.shouldOffer(newest, 88, "1.0.6", 5_000L, "sha-88", "v1.0.6|sha-88"));
        assertTrue("a tag-only skip from an older version hides nothing",
                Updater.shouldOffer(newest, 88, "1.0.6", 5_000L, "sha-88", "v1.0.6"));
    }

    @Test
    public void whatTheReleaseCarriesIsSaidPlainly() {
        android.content.Context context =
                androidx.test.core.app.ApplicationProvider.getApplicationContext();
        assertEquals(context.getString(com.studamic.app.R.string.update_available_build,
                        "v1.0.6", 89),
                Updater.available(context, update(89, "v1.0.6", 1L, "s")));
        assertEquals("v1.0.6", Updater.available(context, update(0, "v1.0.6", 1L, "s")));
    }
}
