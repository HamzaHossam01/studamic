package com.studamic.app;

import static org.junit.Assert.assertNotNull;

import android.content.Context;
import android.content.Intent;

import com.studamic.app.ui.AccountActivity;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import androidx.test.core.app.ApplicationProvider;

/** The first-run screen has to exist in the manifest, or launching it kills the app. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class LaunchGate {

    @Test
    public void theFirstRunScreenIsDeclared() {
        Context context = ApplicationProvider.getApplicationContext();
        Intent intent = new Intent(context, AccountActivity.class);
        assertNotNull("AccountActivity is not declared in AndroidManifest.xml",
                context.getPackageManager().resolveActivity(intent, 0));
    }
}
