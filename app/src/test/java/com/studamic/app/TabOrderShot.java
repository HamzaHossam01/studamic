package com.studamic.app;

import static org.robolectric.Shadows.shadowOf;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.Looper;
import android.view.View;

import com.studamic.app.data.Prefs;
import com.studamic.app.ui.TabOrderActivity;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.io.File;
import java.io.FileOutputStream;

/** The tab-order screen as it opens on a 390dp phone. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "w390dp-h844dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class TabOrderShot {

    private static final int W = 1170;
    private static final int H = 2532;

    @Test
    public void tabOrderScreen() {
        TabOrderActivity activity = Robolectric.buildActivity(TabOrderActivity.class).setup().get();
        shadowOf(Looper.getMainLooper()).idle();

        View decor = activity.getWindow().getDecorView();
        decor.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
        decor.layout(0, 0, W, H);
        shadowOf(Looper.getMainLooper()).idle();

        Bitmap bitmap = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        decor.draw(new Canvas(bitmap));
        try (FileOutputStream stream = new FileOutputStream(new File("/tmp/shot-tab-order.png"))) {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    @Test
    public void savedOrderIsNormalisedAndKept() {
        Prefs prefs = new Prefs(org.robolectric.RuntimeEnvironment.getApplication());
        prefs.setTabOrder("stats,groups");
        String order = prefs.tabOrder();
        if (!order.startsWith("stats,groups")) {
            throw new AssertionError("saved order was not kept: " + order);
        }
        if (order.split(",").length != 6) {
            throw new AssertionError("order must hold all six tabs: " + order);
        }
        prefs.setTabOrder("groups,bogus,home,stats,timer,subjects,planner");
        String cleaned = prefs.tabOrder();
        if (cleaned.contains("bogus") || cleaned.split(",").length != 6) {
            throw new AssertionError("unknown or duplicated keys leaked: " + cleaned);
        }
    }
}
