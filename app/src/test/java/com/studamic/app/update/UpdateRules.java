package com.studamic.app.update;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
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
    public void onlyAHigherBuildNumberCounts() {
        assertTrue(Updater.isNewer(33, 32));
        assertFalse(Updater.isNewer(32, 32));
        assertFalse(Updater.isNewer(31, 32));
        assertFalse(Updater.isNewer(0, 32));
    }
}
