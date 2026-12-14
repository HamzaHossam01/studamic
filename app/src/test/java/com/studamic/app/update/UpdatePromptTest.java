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
        assertFalse(Updater.shouldOffer(65, 65, null));
        assertFalse(Updater.shouldOffer(64, 65, null));
        assertFalse(Updater.shouldOffer(0, 65, null));
        assertTrue(Updater.shouldOffer(66, 65, null));
        assertFalse("a skipped build stays skipped", Updater.shouldOffer(66, 65, "66"));
    }

    @Test
    public void theNotesCarryTheNumberTheReleaseAdvertises() {
        assertTrue(Updater.versionCodeInNotes("versionCode: 65\n\nrest of the notes") == 65);
        assertTrue(Updater.versionCodeInNotes("versionCode=66") == 66);
        assertTrue(Updater.versionCodeInNotes("no number here") == 0);
    }

    @Test
    public void thePromptOpensAndDrawsWhenAnUpdateIsOffered() throws Exception {
        MainActivity activity = Robolectric.buildActivity(MainActivity.class).setup().get();
        shadowOf(Looper.getMainLooper()).idle();
        java.lang.reflect.Method prompt = Updater.class.getDeclaredMethod("prompt",
                android.app.Activity.class, Updater.Update.class);
        prompt.setAccessible(true);
        java.lang.reflect.Constructor<Updater.Update> ctor = Updater.Update.class
                .getDeclaredConstructor(int.class, String.class, String.class, long.class);
        ctor.setAccessible(true);
        Updater.Update update = ctor.newInstance(66, "https://example.invalid/a.apk",
                "versionCode: 66\n\nnotes", 10_243_277L);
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
