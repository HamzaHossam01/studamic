package com.studamic.app;

import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.View;
import android.widget.FrameLayout;

import com.studamic.app.data.Db;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.io.File;
import java.io.FileOutputStream;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * The member profile as he would see it after tapping someone in his group. Everything here is
 * made up on purpose: a fake name, a fake handle and made-up numbers, because these pictures can
 * end up on GitHub. No real account, address or person is involved.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "w390dp-h844dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class MemberSheetShot {

    private static final int W = 1170;
    private static final int H = 2532;

    private com.studamic.app.ui.MemberSheet.Member member(String tag) {
        com.studamic.app.ui.MemberSheet.Member m = new com.studamic.app.ui.MemberSheet.Member();
        m.name = "en".equals(tag) ? "Youssef" : "يوسف";
        m.handle = "User4821";
        m.studentType = 2;
        m.todayMs = (3L * 60L + 20L) * 60_000L;
        m.monthMs = 46L * 3_600_000L;
        m.muted = false;
        m.self = false;

        com.studamic.app.ui.AchievementBlocks.Person p = new com.studamic.app.ui.AchievementBlocks.Person();
        p.lifetimeMs = 640L * 3_600_000L;
        p.answered = 4;
        p.points = 1240;
        Map<LocalDate, Long> days = new HashMap<>();
        LocalDate today = LocalDate.now();
        days.put(today, m.todayMs);
        days.put(today.minusDays(1), 6L * 3_600_000L);
        days.put(today.minusDays(2), 9L * 3_600_000L);
        days.put(today.minusDays(5), 4L * 3_600_000L);
        days.put(today.minusDays(9), 11L * 3_600_000L);
        p.days = days;
        Map<Long, Long> totals = new HashMap<>();
        totals.put(1L, 410L * 3_600_000L);
        totals.put(2L, 230L * 3_600_000L);
        p.subjectTotals = totals;
        List<Db.Subject> subjects = new ArrayList<>();
        subjects.add(new Db.Subject(1L, "رياضيات", 0xFF1E6BFF));
        subjects.add(new Db.Subject(2L, "فيزياء", 0xFF7FC4FF));
        p.subjects = subjects;
        p.cleanSessions = 14;
        p.fullPlanWeek = true;
        m.person = p;
        return m;
    }

    /** When set, the sheet is drawn with the owner's two actions at the end of it. */
    private com.studamic.app.ui.MemberSheet.OwnerActions ownerActions;

    @org.junit.Test
    public void theOwnerSeesHisActionsOnAProfile() {
        ownerActions = new com.studamic.app.ui.MemberSheet.OwnerActions() {
            public void remove() {
            }

            public void transfer() {
            }
        };
        draw("owner-ar", false);
    }

    /** The whole sheet at once, so the owner's two actions at the end are visible in one picture. */
    @org.junit.Test
    public void theOwnerActionsOnAProfileInFull() {
        android.content.Context base = RuntimeEnvironment.getApplication();
        new com.studamic.app.data.Prefs(base).setLanguageTag("ar");
        android.content.res.Configuration config =
                new android.content.res.Configuration(base.getResources().getConfiguration());
        java.util.Locale locale = new java.util.Locale("ar");
        config.setLocale(locale);
        config.setLayoutDirection(locale);
        base.getResources().updateConfiguration(config, base.getResources().getDisplayMetrics());
        MainActivity activity = org.robolectric.Robolectric
                .buildActivity(MainActivity.class).setup().get();
        View sheet = com.studamic.app.ui.MemberSheet.build(activity, member("ar"), null,
                new com.studamic.app.ui.MemberSheet.OwnerActions() {
                    public void remove() {
                    }

                    public void transfer() {
                    }
                });
        // Shown inside the activity's own window, then scrolled to the end, so the buttons are
        // attached and drawn the way a person sees them.
        android.view.ViewGroup content = activity.findViewById(android.R.id.content);
        content.addView(sheet, new android.view.ViewGroup.LayoutParams(
                android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                android.view.ViewGroup.LayoutParams.MATCH_PARENT));
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
        if (sheet instanceof android.widget.ScrollView) {
            ((android.widget.ScrollView) sheet).fullScroll(View.FOCUS_DOWN);
        }
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
        View decor = activity.getWindow().getDecorView();
        decor.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
        decor.layout(0, 0, W, H);
        Bitmap bitmap = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        bitmap.eraseColor(0xFFFFFFFF);
        decor.draw(new Canvas(bitmap));
        try (FileOutputStream stream =
                     new FileOutputStream(new File("/tmp/member-owner-actions-ar.png"))) {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
        System.out.println("MEMBER full " + bitmap.getWidth() + "x" + bitmap.getHeight());
    }

    private void draw(String tag, boolean rtl) {
        Context base = RuntimeEnvironment.getApplication();
        new com.studamic.app.data.Prefs(base).setLanguageTag(tag);
        Configuration config = new Configuration(base.getResources().getConfiguration());
        Locale locale = new Locale(tag);
        config.setLocale(locale);
        config.setLayoutDirection(locale);
        base.getResources().updateConfiguration(config, base.getResources().getDisplayMetrics());

        // Shown the way the app shows it: inside a real window, so the layout direction, theme
        // and dialog width are the ones a person actually sees.
        MainActivity activity = org.robolectric.Robolectric
                .buildActivity(MainActivity.class).setup().get();
        androidx.appcompat.app.AlertDialog dialog =
                com.studamic.app.ui.MemberSheet.show(activity, member(tag), null, ownerActions);
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();

        View decor = dialog.getWindow() == null ? null : dialog.getWindow().getDecorView();
        if (decor == null) {
            throw new IllegalStateException("no dialog window");
        }
        int width = Math.min(W, (int) (activity.getResources().getDisplayMetrics().widthPixels));
        decor.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.AT_MOST),
                View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.AT_MOST));
        decor.layout(0, 0, decor.getMeasuredWidth(), decor.getMeasuredHeight());
        dump(decor, 0);
        Bitmap bitmap = Bitmap.createBitmap(Math.max(1, decor.getMeasuredWidth()),
                Math.max(1, decor.getMeasuredHeight()), Bitmap.Config.ARGB_8888);
        decor.draw(new Canvas(bitmap));
        try (FileOutputStream stream =
                     new FileOutputStream(new File("/tmp/member-" + tag + ".png"))) {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
        System.out.println("MEMBER " + tag + " drawn " + bitmap.getWidth() + "x" + bitmap.getHeight());
        dialog.dismiss();
    }

    private void dump(View v, int depth) {
        if (depth > 6) {
            return;
        }
        StringBuilder pad = new StringBuilder();
        for (int i = 0; i < depth; i++) {
            pad.append("  ");
        }
        String text = "";
        if (v instanceof android.widget.TextView) {
            android.widget.TextView tv = (android.widget.TextView) v;
            text = tv.getText() + " color=#" + Integer.toHexString(tv.getCurrentTextColor())
                    + " size=" + tv.getTextSize() + " alpha=" + tv.getAlpha()
                    + " vis=" + tv.getVisibility() + " x=" + tv.getLeft();
        }
        System.out.println("DEBUGTREE " + pad + v.getClass().getSimpleName()
                + " w=" + v.getWidth() + " h=" + v.getHeight() + " text=[" + text + "]");
        if (v instanceof android.view.ViewGroup) {
            android.view.ViewGroup g = (android.view.ViewGroup) v;
            for (int i = 0; i < g.getChildCount() && i < 8; i++) {
                dump(g.getChildAt(i), depth + 1);
            }
        }
    }

    @Test
    public void bothLanguages() {
        draw("ar", true);
        draw("en", false);
    }
}
