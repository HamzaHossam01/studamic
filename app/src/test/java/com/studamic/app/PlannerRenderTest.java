package com.studamic.app;

import static org.robolectric.Shadows.shadowOf;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.Looper;
import android.view.View;
import android.widget.ScrollView;

import androidx.core.os.LocaleListCompat;
import androidx.core.widget.NestedScrollView;

import com.studamic.app.ui.TabBar;
import com.studamic.app.data.Db;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.io.File;
import java.io.FileOutputStream;

/** Planner in both languages, on a day with more tasks than the screen can hold. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class PlannerRenderTest {

    private static final int W = 1080;
    private static final int H = 2280;
    private static final int H_SMALL = 900;

    private void shootPlanner(String lang, String fileName) throws Exception {
        new com.studamic.app.data.Prefs(
                androidx.test.core.app.ApplicationProvider.getApplicationContext())
                .setLanguageTag(lang);
        MainActivity activity = Robolectric.buildActivity(MainActivity.class).setup().get();
        Db db = Db.get(activity);
        long subject = db.addSubject(lang.equals("ar") ? "رياضة" : "Math", 0xFF1E6BFF);
        long now = System.currentTimeMillis();
        db.addSession(subject, now - 7_200_000L, now - 5_400_000L, 1_800_000L, "free");
        String[] titles = lang.equals("ar")
                ? new String[]{"مراجعة الفصل التالت", "حل مسائل التفاضل", "تلخيص المحاضرة", "تمارين على القوانين", "قراءة صفحة ٤٥", "مراجعة الكلمات"}
                : new String[]{"Revise chapter 3", "Work through the derivatives set", "Summarise the lecture", "Practise the formulas", "Read page 45", "Review the vocabulary"};
        for (String title : titles) {
            db.addTask(java.time.LocalDate.now().toString(), title);
        }
        TabBar nav = activity.findViewById(R.id.bottom_nav);
        nav.setSelectedItemId(R.id.nav_planner);
        shadowOf(Looper.getMainLooper()).idle();
        View view = activity.findViewById(R.id.container);
        view.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
        view.layout(0, 0, W, H);
        shadowOf(Looper.getMainLooper()).idle();

        NestedScrollView scroll = view.findViewById(R.id.planner_scroll);
        org.junit.Assert.assertNotNull("planner is not inside a scroll container", scroll);
        int childHeight = scroll.getChildAt(0).getHeight();
        System.out.println("PLANNER " + lang + " viewport=" + scroll.getHeight()
                + " content=" + childHeight + " scrollable=" + (childHeight > scroll.getHeight()));

        Bitmap bitmap = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        view.draw(canvas);
        FileOutputStream stream = new FileOutputStream(new File("/tmp/" + fileName));
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream);
        stream.close();

        if (scroll != null) {
            scroll.scrollTo(0, scroll.getChildAt(0).getHeight() - scroll.getHeight());
            shadowOf(Looper.getMainLooper()).idle();
            Bitmap bottom = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
            view.draw(new Canvas(bottom));
            FileOutputStream s2 = new FileOutputStream(new File("/tmp/" + fileName.replace(".png", "-bottom.png")));
            bottom.compress(Bitmap.CompressFormat.PNG, 100, s2);
            s2.close();
        }
    }

    @Test
    public void plannerArabic() throws Exception {
        shootPlanner("ar", "planner-ar.png");
    }

    @Test
    public void plannerEnglish() throws Exception {
        shootPlanner("en", "planner-en.png");
    }

    @Test
    public void plannerScrollsOnASmallScreen() {
        new com.studamic.app.data.Prefs(
                androidx.test.core.app.ApplicationProvider.getApplicationContext())
                .setLanguageTag("ar");
        MainActivity activity = Robolectric.buildActivity(MainActivity.class).setup().get();
        Db db = Db.get(activity);
        String[] titles = {"مراجعة الفصل التالت", "حل مسائل التفاضل", "تلخيص المحاضرة",
                "تمارين على القوانين", "قراءة صفحة ٤٥", "مراجعة الكلمات", "حل امتحان سنة فاتت",
                "مراجعة مع صاحبي"};
        for (String title : titles) {
            db.addTask(java.time.LocalDate.now().toString(), title);
        }
        TabBar nav = activity.findViewById(R.id.bottom_nav);
        nav.setSelectedItemId(R.id.nav_planner);
        shadowOf(Looper.getMainLooper()).idle();
        View view = activity.findViewById(R.id.container);
        view.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(H_SMALL, View.MeasureSpec.EXACTLY));
        view.layout(0, 0, 1080, H_SMALL);
        shadowOf(Looper.getMainLooper()).idle();
        NestedScrollView scroll = view.findViewById(R.id.planner_scroll);
        org.junit.Assert.assertNotNull(scroll);
        int content = scroll.getChildAt(0).getHeight();
        System.out.println("PLANNER small viewport=" + scroll.getHeight() + " content=" + content
                + " list=" + ((View) view.findViewById(R.id.task_list)).getHeight());
        org.junit.Assert.assertTrue("planner content must be taller than a small screen: content="
                + content + " viewport=" + scroll.getHeight(), content > scroll.getHeight());
        scroll.scrollTo(0, content);
        shadowOf(Looper.getMainLooper()).idle();
        org.junit.Assert.assertTrue("planner did not scroll", scroll.getScrollY() > 0);
        Bitmap bitmap = Bitmap.createBitmap(1080, H_SMALL, Bitmap.Config.ARGB_8888);
        view.draw(new Canvas(bitmap));
        try {
            FileOutputStream stream = new FileOutputStream(new File("/tmp/planner-ar-small-bottom.png"));
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream);
            stream.close();
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }
}
