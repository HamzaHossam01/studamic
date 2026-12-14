package com.studamic.app.update;

import static org.junit.Assert.assertEquals;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class NotesVersion {

    @Test
    public void readsTheBuildNumberFromTheNotes() {
        assertEquals(37, Updater.versionCodeInNotes("نسخة 1.0.0\nversionCode: 37\n- إصلاحات"));
        assertEquals(37, Updater.versionCodeInNotes("versionCode=37"));
        assertEquals(37, Updater.versionCodeInNotes("VersionCode : 37"));
        assertEquals(12, Updater.versionCodeInNotes("build versioncode:12 done"));
    }

    @Test
    public void noNumberMeansZero() {
        assertEquals(0, Updater.versionCodeInNotes(""));
        assertEquals(0, Updater.versionCodeInNotes(null));
        assertEquals(0, Updater.versionCodeInNotes("نسخة 1.0.0 (versionCode 33)"));
        assertEquals(0, Updater.versionCodeInNotes("versionCode: abc"));
    }
}
