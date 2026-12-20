package com.studamic.app.ui;

import static org.robolectric.Shadows.shadowOf;

import android.app.Dialog;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.Looper;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;

import com.studamic.app.MainActivity;
import com.studamic.app.R;
import com.studamic.app.data.Db;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowDialog;

import java.io.File;
import java.io.FileOutputStream;
import java.util.List;

/** What a person sees after tapping a star on the home sky. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "w390dp-h844dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class StarDialogShot {

    @Test
    public void tappingAStarShowsTheSession() {
        MainActivity activity = Robolectric.buildActivity(MainActivity.class).setup().get();
        Db db = Db.get(activity);
        long math = db.addSubject("رياضيات", 0xFF1E6BFF);
        long now = System.currentTimeMillis();
        db.addSession(math, now - 7_200_000L, now - 5_400_000L, 1_800_000L, "strict");
        shadowOf(Looper.getMainLooper()).idle();
        shadowOf(Looper.getMainLooper()).idle();

        SkyView sky = activity.findViewById(R.id.home_sky);
        // the same sessions the screen draws, handed over directly so the test does not depend
        // on when the screen's own load finishes
        sky.setSessions(sessionsOf(db));
        sky.measure(View.MeasureSpec.makeMeasureSpec(900, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(420, View.MeasureSpec.EXACTLY));
        sky.layout(0, 0, 900, 420);
        sky.draw(new Canvas(Bitmap.createBitmap(900, 420, Bitmap.Config.ARGB_8888)));
        // the sky also scatters stars with no session behind them, and their order is not fixed,
        // so tap a star that actually has a session to show
        SkyView.Star target = null;
        for (SkyView.Star star : sky.placedStars()) {
            if (star.session != null) {
                target = star;
                break;
            }
        }
        if (target == null) {
            throw new IllegalStateException("no star to tap");
        }
        long at = SystemClock.uptimeMillis();
        sky.dispatchTouchEvent(MotionEvent.obtain(at, at, MotionEvent.ACTION_DOWN,
                target.x, target.y, 0));
        sky.dispatchTouchEvent(MotionEvent.obtain(at, at, MotionEvent.ACTION_UP,
                target.x, target.y, 0));
        shadowOf(Looper.getMainLooper()).idle();

        Dialog dialog = ShadowDialog.getLatestDialog();
        if (dialog == null || !dialog.isShowing()) {
            throw new IllegalStateException("no dialog after tapping the star");
        }
        View decor = dialog.getWindow().getDecorView();
        decor.measure(View.MeasureSpec.makeMeasureSpec(900, View.MeasureSpec.AT_MOST),
                View.MeasureSpec.makeMeasureSpec(1400, View.MeasureSpec.AT_MOST));
        decor.layout(0, 0, decor.getMeasuredWidth(), decor.getMeasuredHeight());
        Bitmap bitmap = Bitmap.createBitmap(Math.max(1, decor.getMeasuredWidth()),
                Math.max(1, decor.getMeasuredHeight()), Bitmap.Config.ARGB_8888);
        decor.draw(new Canvas(bitmap));
        try (FileOutputStream stream =
                     new FileOutputStream(new File("/tmp/star-dialog.png"))) {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
        System.out.println("STARDIALOG " + bitmap.getWidth() + "x" + bitmap.getHeight());
    }

    private List<Db.Session> sessionsOf(Db db) {
        long from = System.currentTimeMillis() - 30L * 86_400_000L;
        long to = System.currentTimeMillis() + 86_400_000L;
        return db.sessionsBetween(from, to);
    }
}
