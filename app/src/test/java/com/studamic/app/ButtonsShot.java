package com.studamic.app;

import static org.robolectric.Shadows.shadowOf;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;

import com.studamic.app.data.Prefs;
import com.studamic.app.ui.GroupsFragment;
import com.studamic.app.ui.TabBar;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.io.File;
import java.io.FileOutputStream;

/** Every screen whose action buttons now come from the one shared component. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "w390dp-h844dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class ButtonsShot {

    private static final int W = 1170;
    private static final int H = 2532;

    private int dp(int value) {
        return Math.round(value * RuntimeEnvironment.getApplication()
                .getResources().getDisplayMetrics().density);
    }

    private void write(View view, String name, int height) {
        view.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.AT_MOST));
        view.layout(0, 0, W, view.getMeasuredHeight());
        // second pass: an EditText sizes its hint on the pass after the first layout
        view.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.AT_MOST));
        view.layout(0, 0, W, view.getMeasuredHeight());
        Bitmap bitmap = Bitmap.createBitmap(W, Math.max(view.getMeasuredHeight(), 1),
                Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        canvas.drawColor(0xFF0E1013);
        view.draw(canvas);
        try (FileOutputStream stream = new FileOutputStream(new File("/tmp/" + name + ".png"))) {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    @Test
    public void groupsForms() {
        MainActivity activity = Robolectric.buildActivity(MainActivity.class).setup().get();
        shadowOf(Looper.getMainLooper()).idle();
        LinearLayout box = new LinearLayout(activity);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackgroundColor(0xFF0E1013);
        int pad = dp(16);
        box.setPadding(pad, pad, pad, pad);
        Prefs prefs = new Prefs(activity);
        View form = GroupsFragment.createForm(activity, prefs, () -> { });
        StringBuilder log = new StringBuilder();
        java.util.ArrayDeque<View> q = new java.util.ArrayDeque<>();
        q.add(form);
        while (!q.isEmpty()) {
            View v = q.poll();
            if (v instanceof android.widget.EditText) {
                log.append("edit hint=[").append(((android.widget.EditText) v).getHint())
                   .append("]\n");
            }
            if (v instanceof ViewGroup) {
                ViewGroup g = (ViewGroup) v;
                for (int i = 0; i < g.getChildCount(); i++) {
                    q.add(g.getChildAt(i));
                }
            }
        }
        try (java.io.FileWriter fw = new java.io.FileWriter("/tmp/groups-hints.txt")) {
            fw.write(log.toString());
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
        box.addView(form);
        box.addView(GroupsFragment.joinForm(activity, prefs, () -> { }));
        android.widget.ScrollView scroll = new android.widget.ScrollView(activity);
        scroll.setBackgroundColor(0xFF0E1013);
        scroll.addView(box);
        // Attach to the screen so the layout direction resolves: a detached tree renders
        // left-to-right and would hide the right-to-left placement.
        activity.setContentView(scroll);
        shadowOf(Looper.getMainLooper()).idle();
        write(activity.getWindow().getDecorView(), "shot-buttons-groups", 2400);

        // The weekly goal typed as 1:30, to show the words under the field.
        java.util.ArrayDeque<View> q2 = new java.util.ArrayDeque<>();
        q2.add(box);
        while (!q2.isEmpty()) {
            View v = q2.poll();
            if (v instanceof android.widget.EditText) {
                CharSequence hint = ((android.widget.EditText) v).getHint();
                if (hint != null && hint.toString().contains("10:00")) {
                    ((android.widget.EditText) v).setText(com.studamic.app.ui.Fmt.hourMinute(90));
                }
            }
            if (v instanceof ViewGroup) {
                ViewGroup g = (ViewGroup) v;
                for (int i = 0; i < g.getChildCount(); i++) {
                    q2.add(g.getChildAt(i));
                }
            }
        }
        shadowOf(Looper.getMainLooper()).idle();
        write(activity.getWindow().getDecorView(), "shot-groups-duration", 2400);
    }

    @Test
    public void homeAndTimer() {
        MainActivity activity = Robolectric.buildActivity(MainActivity.class).setup().get();
        shadowOf(Looper.getMainLooper()).idle();
        TabBar nav = activity.findViewById(R.id.bottom_nav);
        for (int[] tab : new int[][]{{R.id.nav_home, 0}, {R.id.nav_timer, 1}}) {
            nav.setSelectedItemId(tab[0]);
            shadowOf(Looper.getMainLooper()).idle();
            shadowOf(Looper.getMainLooper()).idle();
            String name = tab[1] == 0 ? "shot-buttons-home" : "shot-buttons-timer";
            write(activity.getWindow().getDecorView(), name, H);
        }
    }

    @Test
    public void settingsActions() {
        SettingsActivity activity = Robolectric.buildActivity(SettingsActivity.class).setup().get();
        shadowOf(Looper.getMainLooper()).idle();
        View decor = activity.getWindow().getDecorView();
        decor.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
        decor.layout(0, 0, W, H);
        View root = activity.findViewById(android.R.id.content);
        ScrollView found = null;
        java.util.ArrayDeque<View> queue = new java.util.ArrayDeque<>();
        queue.add(root);
        while (!queue.isEmpty() && found == null) {
            View view = queue.poll();
            if (view instanceof ScrollView) {
                found = (ScrollView) view;
                break;
            }
            if (view instanceof ViewGroup) {
                ViewGroup group = (ViewGroup) view;
                for (int i = 0; i < group.getChildCount(); i++) {
                    queue.add(group.getChildAt(i));
                }
            }
        }
        if (found == null) {
            throw new AssertionError("no ScrollView in settings");
        }
        View row = activity.findViewById(R.id.export_csv);
        found.scrollTo(0, Math.max(0, row.getTop() - 200));
        shadowOf(Looper.getMainLooper()).idle();
        decor.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
        decor.layout(0, 0, W, H);
        Bitmap bitmap = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        decor.draw(new Canvas(bitmap));
        try (FileOutputStream stream =
                     new FileOutputStream(new File("/tmp/shot-buttons-settings.png"))) {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }
}
