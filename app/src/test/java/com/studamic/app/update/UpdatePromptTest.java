package com.studamic.app.update;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.app.Dialog;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.Looper;
import android.view.View;

import com.studamic.app.MainActivity;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowDialog;

import java.io.File;
import java.io.FileOutputStream;

/** The update prompt must open when there is a newer build, and never when there is not. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "ar-rEG-w390dp-h844dp-notnight-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class UpdatePromptTest {

    @Test
    public void theSameBuildIsNeverAnUpdate() {
        assertFalse(Updater.isNewer(65, 65));
        assertFalse(Updater.isNewer(64, 65));
        assertFalse(Updater.isNewer(0, 65));
        assertTrue(Updater.isNewer(66, 65));
    }

    @Test
    public void aSkippedReleaseStaysSkipped() {
        Updater.Update update = Updater.parse("{\"tag_name\":\"v1.0.4\",\"assets\":[{"
                + "\"name\":\"Studamic-1.0.4.apk\",\"state\":\"uploaded\",\"size\":10,"
                + "\"browser_download_url\":\"https://github.com/HamzaHossam01/studamic/releases/download/v1.0.4/Studamic-1.0.4.apk\"}]}");
        assertNotNull(update);
        assertFalse("a skipped file stays skipped",
                Updater.shouldOffer(update, 72, "1.0.3", 0L, null, update.key()));
        assertTrue("a skip left over from an older build never hides the next one",
                Updater.shouldOffer(update, 72, "1.0.3", 0L, null, "v1.0.4"));
        assertTrue(Updater.shouldOffer(update, 72, "1.0.3", 0L, null, null));
    }

    /** The prompt as it reads now: what is on the phone, and what the release carries. */
    @Test
    public void thePromptSaysBothVersions() throws Exception {
        MainActivity activity = Robolectric.buildActivity(MainActivity.class).setup().get();
        shadowOf(Looper.getMainLooper()).idle();
        java.lang.reflect.Constructor<Updater.Update> ctor = Updater.Update.class
                .getDeclaredConstructor(int.class, String.class, String.class, String.class,
                        long.class, long.class, String.class);
        ctor.setAccessible(true);
        Updater.Update update = ctor.newInstance(89, "v1.0.6",
                "https://github.com/HamzaHossam01/studamic/releases/download/v1.0.6/Studamic-1.0.6.apk",
                "", 10375709L, 0L, "sha-new");
        java.lang.reflect.Method prompt = Updater.class.getDeclaredMethod("prompt",
                android.app.Activity.class, Updater.Update.class);
        prompt.setAccessible(true);
        prompt.invoke(null, activity, update);
        shadowOf(Looper.getMainLooper()).idle();
        android.app.Dialog dialog = ShadowDialog.getLatestDialog();
        org.junit.Assert.assertNotNull("the prompt opens", dialog);
        android.view.View decor = dialog.getWindow().getDecorView();
        decor.measure(android.view.View.MeasureSpec.makeMeasureSpec(728,
                        android.view.View.MeasureSpec.EXACTLY),
                android.view.View.MeasureSpec.makeMeasureSpec(1200,
                        android.view.View.MeasureSpec.AT_MOST));
        decor.layout(0, 0, decor.getMeasuredWidth(), decor.getMeasuredHeight());
        android.graphics.Bitmap bitmap = android.graphics.Bitmap.createBitmap(
                Math.max(1, decor.getMeasuredWidth()), Math.max(1, decor.getMeasuredHeight()),
                android.graphics.Bitmap.Config.ARGB_8888);
        bitmap.eraseColor(0xFFF6F1E7);
        decor.draw(new android.graphics.Canvas(bitmap));
        try (FileOutputStream stream =
                     new FileOutputStream(new File("/tmp/update-prompt-versions-ar.png"))) {
            bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, stream);
        }
        StringBuilder text = new StringBuilder();
        collect(decor, text);
        org.junit.Assert.assertTrue("the phone's version is named: " + text,
                text.toString().contains(com.studamic.app.BuildConfig.VERSION_NAME));
        org.junit.Assert.assertTrue("the phone's build number is named: " + text,
                text.toString().contains(String.valueOf(com.studamic.app.BuildConfig.VERSION_CODE)));
        org.junit.Assert.assertTrue("the release's build number is named: " + text,
                text.toString().contains("بنية 89"));
    }

    private static void collect(android.view.View view, StringBuilder out) {
        if (view instanceof android.widget.TextView) {
            CharSequence value = ((android.widget.TextView) view).getText();
            if (value != null) {
                out.append(value).append('\n');
            }
        }
        if (view instanceof android.view.ViewGroup) {
            android.view.ViewGroup group = (android.view.ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                collect(group.getChildAt(i), out);
            }
        }
    }

    @Test
    public void thePromptOpensAndDrawsWhenAnUpdateIsOffered() throws Exception {
        MainActivity activity = Robolectric.buildActivity(MainActivity.class).setup().get();
        shadowOf(Looper.getMainLooper()).idle();
        java.lang.reflect.Method prompt = Updater.class.getDeclaredMethod("prompt",
                android.app.Activity.class, Updater.Update.class);
        prompt.setAccessible(true);
        java.lang.reflect.Constructor<Updater.Update> ctor = Updater.Update.class
                .getDeclaredConstructor(int.class, String.class, String.class, String.class,
                        long.class, long.class, String.class);
        ctor.setAccessible(true);
        Updater.Update update = ctor.newInstance(66, "v1.0.4", "https://example.invalid/a.apk",
                "notes", 10_243_277L, 0L, null);
        prompt.invoke(null, activity, update);
        shadowOf(Looper.getMainLooper()).idle();

        Dialog dialog = ShadowDialog.getLatestDialog();
        assertNotNull("the prompt must open", dialog);
        assertTrue(dialog.isShowing());

        View decor = dialog.getWindow().getDecorView();
        decor.measure(View.MeasureSpec.makeMeasureSpec(760, View.MeasureSpec.AT_MOST),
                View.MeasureSpec.makeMeasureSpec(1200, View.MeasureSpec.AT_MOST));
        decor.layout(0, 0, decor.getMeasuredWidth(), decor.getMeasuredHeight());
        Bitmap bitmap = Bitmap.createBitmap(Math.max(1, decor.getMeasuredWidth()),
                Math.max(1, decor.getMeasuredHeight()), Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        canvas.drawColor(com.studamic.app.ui.Tok.color(com.studamic.app.R.attr.tok_surface));
        decor.draw(canvas);
        try (FileOutputStream out = new FileOutputStream(new File("/tmp/t-update-prompt.png"))) {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out);
        }
    }
}
