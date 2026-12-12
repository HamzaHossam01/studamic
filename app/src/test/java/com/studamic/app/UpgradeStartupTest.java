package com.studamic.app;

import static org.junit.Assert.assertNotNull;

import android.app.Application;

import androidx.test.core.app.ApplicationProvider;

import com.studamic.app.data.Prefs;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** The upgrade path: 1.7.7 left an English locale stored, then 1.7.8 opens. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class UpgradeStartupTest {

    @Test
    public void opensAfterAnUpgradeThatLeftEnglishBehind() {
        Application app = ApplicationProvider.getApplicationContext();
        Prefs prefs = new Prefs(app);
        prefs.setLanguageTag("en");
        MainActivity activity = Robolectric.buildActivity(MainActivity.class).setup().get();
        assertNotNull(activity.findViewById(R.id.bottom_nav));
        org.junit.Assert.assertEquals("en", prefs.languageTag());
    }
}
