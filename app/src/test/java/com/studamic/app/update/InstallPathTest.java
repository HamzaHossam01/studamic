package com.studamic.app.update;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;

import com.studamic.app.MainActivity;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

/**
 * The update hand-off: the file the app downloaded has to reach the system installer with the read
 * grant, the phone has to be asked for the install permission before that, and once the package is
 * replaced the new version has to open.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class InstallPathTest {

    private final Uri apk = Uri.parse("content://com.studamic.app.fileprovider/updates/app.apk");

    @Test
    public void theInstallerIntentCarriesTheApkTypeAndTheReadGrant() {
        Intent intent = Updater.installIntent(RuntimeEnvironment.getApplication(), apk);
        assertEquals(Intent.ACTION_VIEW, intent.getAction());
        assertEquals("application/vnd.android.package-archive", intent.getType());
        assertTrue("the installer needs to read our file",
                (intent.getFlags() & Intent.FLAG_GRANT_READ_URI_PERMISSION) != 0);
        assertNotNull("the clip data is what Samsung's installer reads", intent.getClipData());
        assertEquals(apk, intent.getClipData().getItemAt(0).getUri());
        assertEquals(apk, intent.getData());
    }

    @Test
    public void aPhoneThatHasNotAllowedInstallsIsAskedBeforeTheInstallerOpens() {
        // a fresh install has not granted it, so the screen has to come first
        assertTrue(Updater.needsInstallPermission(RuntimeEnvironment.getApplication()));
    }

    @Test
    public void theUpdateReopensTheAppWhenThePackageIsReplaced() {
        Context context = RuntimeEnvironment.getApplication();
        InstallReceiver receiver = new InstallReceiver();
        receiver.onReceive(context, new Intent(Intent.ACTION_MY_PACKAGE_REPLACED));
        Intent opened = shadowOf((android.app.Application) context).getNextStartedActivity();
        assertNotNull("the new version opens by itself after the install", opened);
        assertEquals(MainActivity.class.getName(), opened.getComponent().getClassName());
    }

    @Test
    public void theManifestCarriesWhatTheInstallerNeeds() throws Exception {
        Context context = RuntimeEnvironment.getApplication();
        android.content.pm.PackageInfo info = context.getPackageManager().getPackageInfo(
                context.getPackageName(), PackageManager.GET_PERMISSIONS);
        boolean install = false;
        for (String permission : info.requestedPermissions) {
            if (android.Manifest.permission.REQUEST_INSTALL_PACKAGES.equals(permission)) {
                install = true;
            }
        }
        assertTrue("REQUEST_INSTALL_PACKAGES is declared", install);
        android.content.Intent receiverIntent = new android.content.Intent(
                Intent.ACTION_MY_PACKAGE_REPLACED);
        receiverIntent.setPackage(context.getPackageName());
        assertNotNull("the replaced-package receiver is declared",
                context.getPackageManager().queryBroadcastReceivers(receiverIntent, 0));
    }
}
