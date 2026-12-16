package com.studamic.app;

import static org.robolectric.Shadows.shadowOf;

import android.app.Dialog;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.Looper;
import android.view.View;

import androidx.fragment.app.Fragment;

import com.studamic.app.ui.TabBar;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowDialog;

import java.io.File;
import java.io.FileOutputStream;

/** Opens the real "new subject" dialog from the subjects tab and draws it at its natural size. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class DialogShot {

    private static final int W = 1080;

    /**
     * These shots are about the app's own dialogs. The quiet update check, the update nudge and
     * the "already asked" profile flag would each change which dialog is on top, so they are all
     * set to "just done" before every shot.
     */
    @org.junit.Before
    public void quietTheUpdater() {
        com.studamic.app.data.Prefs prefs = new com.studamic.app.data.Prefs(
                androidx.test.core.app.ApplicationProvider.getApplicationContext());
        prefs.setUpdateCheckedAt(System.currentTimeMillis());
        prefs.setUpdateReminderShownAt(System.currentTimeMillis());
        prefs.setProfileAsked(false);
    }

    @Test
    public void drawSubjectDialog() throws Exception {
        MainActivity activity = Robolectric.buildActivity(MainActivity.class).setup().get();
        shadowOf(Looper.getMainLooper()).idle();

        TabBar nav = activity.findViewById(R.id.bottom_nav);
        nav.setSelectedItemId(R.id.nav_subjects);
        shadowOf(Looper.getMainLooper()).idle();

        Fragment fragment = activity.getSupportFragmentManager().findFragmentById(R.id.container);
        View fab = fragment.getView().findViewById(R.id.fab_add_subject);
        fab.performClick();
        shadowOf(Looper.getMainLooper()).idle();

        Dialog dialog = ShadowDialog.getLatestDialog();
        if (dialog == null) {
            throw new IllegalStateException("the subject dialog did not open");
        }
        View decor = dialog.getWindow().getDecorView();

        // Natural size: the dialog wraps its content, so measure against the screen width only.
        int dialogW = (int) (W * 0.86f);
        decor.measure(View.MeasureSpec.makeMeasureSpec(dialogW, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(2000, View.MeasureSpec.AT_MOST));
        int w = dialogW;
        int h = decor.getMeasuredHeight();
        decor.layout(0, 0, w, h);
        shadowOf(Looper.getMainLooper()).idle();

        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bmp);
        canvas.drawColor(0xFF000000);
        decor.draw(canvas);
        try (FileOutputStream fos = new FileOutputStream(new File("/tmp/shot-dialog-subject.png"))) {
            bmp.compress(Bitmap.CompressFormat.PNG, 100, fos);
        }
    }

    @Test
    public void drawProfileDialog() throws Exception {
        com.studamic.app.data.Prefs seeded =
                new com.studamic.app.data.Prefs(org.robolectric.RuntimeEnvironment.getApplication());
        seeded.setOnboardingDone(true);
        // The sheet now lives behind the account: a bound name is what a signed-in person has.
        seeded.setBoundName("حمزة");
        seeded.setProfileName("حمزة");
        MainActivity activity = Robolectric.buildActivity(MainActivity.class).setup().get();
        shadowOf(Looper.getMainLooper()).idle();

        java.lang.reflect.Method m = MainActivity.class
                .getDeclaredMethod("maybeAskProfile");
        m.setAccessible(true);
        m.invoke(activity);
        shadowOf(Looper.getMainLooper()).idle();

        Dialog dialog = ShadowDialog.getLatestDialog();
        if (dialog == null) {
            throw new IllegalStateException("the profile sheet did not open");
        }
        if (!dialog.isShowing()) {
            throw new IllegalStateException("the profile sheet must be showing");
        }
        if (findByText(dialog.getWindow().getDecorView(),
                activity.getString(R.string.profile_skip)) == null) {
            throw new IllegalStateException("the sheet needs a تخطي way out");
        }
        // Without an account the sheet offers the way to one, not a name field.
        if (findByText(dialog.getWindow().getDecorView(),
                activity.getString(R.string.profile_open_account)) == null) {
            throw new IllegalStateException("the sheet needs the account action");
        }
        if (dialog.getWindow().getAttributes().dimAmount > 0.4f) {
            throw new IllegalStateException("the dim behind the sheet is too heavy");
        }
        draw(dialog, "/tmp/shot-dialog-profile.png");
        dialog.dismiss();
        shadowOf(Looper.getMainLooper()).idle();
        if (dialog.isShowing()) {
            throw new IllegalStateException("the sheet must be dismissible");
        }
        int shown = ShadowDialog.getShownDialogs().size();
        m.invoke(activity);
        shadowOf(Looper.getMainLooper()).idle();
        if (ShadowDialog.getShownDialogs().size() != shown) {
            throw new IllegalStateException("the sheet must ask only once");
        }
    }

    @Test
    public void drawProfileTypeList() throws Exception {
        new com.studamic.app.data.Prefs(org.robolectric.RuntimeEnvironment.getApplication())
                .setOnboardingDone(true);
        MainActivity activity = Robolectric.buildActivity(MainActivity.class).setup().get();
        shadowOf(Looper.getMainLooper()).idle();
        java.lang.reflect.Method m = MainActivity.class
                .getDeclaredMethod("maybeAskProfile");
        m.setAccessible(true);
        m.invoke(activity);
        shadowOf(Looper.getMainLooper()).idle();

        Dialog sheet = ShadowDialog.getLatestDialog();
        if (sheet == null) {
            throw new IllegalStateException("the profile sheet did not open");
        }
        // No account means no student type either: the row must not open a list.
        android.view.View row = sheet.findViewById(R.id.profile_study_row);
        if (row == null) {
            throw new IllegalStateException("the sheet lost its student-type row");
        }
        int before = ShadowDialog.getShownDialogs().size();
        row.performClick();
        shadowOf(Looper.getMainLooper()).idle();
        if (ShadowDialog.getShownDialogs().size() != before) {
            throw new IllegalStateException("the type list opened without an account");
        }
        draw(sheet, "/tmp/shot-dialog-profile-types.png");
    }

    private View findByText(View root, String text) {
        if (root instanceof android.widget.TextView
                && text.contentEquals(((android.widget.TextView) root).getText())) {
            return root;
        }
        if (root instanceof android.view.ViewGroup) {
            android.view.ViewGroup group = (android.view.ViewGroup) root;
            for (int i = 0; i < group.getChildCount(); i++) {
                View found = findByText(group.getChildAt(i), text);
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }

    private void draw(Dialog dialog, String path) throws Exception {
        View decor = dialog.getWindow().getDecorView();
        int dialogW = (int) (W * 0.86f);
        decor.measure(View.MeasureSpec.makeMeasureSpec(dialogW, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(2000, View.MeasureSpec.AT_MOST));
        int h = decor.getMeasuredHeight();
        decor.layout(0, 0, dialogW, h);
        shadowOf(Looper.getMainLooper()).idle();

        Bitmap bmp = Bitmap.createBitmap(dialogW, h, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bmp);
        canvas.drawColor(0xFF000000);
        decor.draw(canvas);
        try (FileOutputStream fos = new FileOutputStream(new File(path))) {
            bmp.compress(Bitmap.CompressFormat.PNG, 100, fos);
        }
    }
}
