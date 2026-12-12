package com.studamic.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.content.Context;

import androidx.test.core.app.ApplicationProvider;

import com.studamic.app.data.Db;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.List;

/** A repeating task shows up on the days it should, once, and stays tickable per day. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class RecurringTaskTest {

    private Context ctx() {
        return ApplicationProvider.getApplicationContext();
    }

    private boolean hasTitle(List<Db.TaskItem> items, String title) {
        for (Db.TaskItem item : items) {
            if (title.equals(item.title)) {
                return true;
            }
        }
        return false;
    }

    private int countTitle(List<Db.TaskItem> items, String title) {
        int n = 0;
        for (Db.TaskItem item : items) {
            if (title.equals(item.title)) {
                n++;
            }
        }
        return n;
    }

    @Test
    public void dailyTaskAppearsEveryDayOnce() {
        Db db = Db.get(ctx());
        db.addTask("2026-12-11", "مراجعة رياضة", 30, 1);

        assertEquals(1, countTitle(db.tasks("2026-12-11"), "مراجعة رياضة"));
        assertEquals(1, countTitle(db.tasks("2026-12-12"), "مراجعة رياضة"));
        assertEquals(1, countTitle(db.tasks("2026-12-12"), "مراجعة رياضة"));
        assertEquals(1, countTitle(db.tasks("2027-01-05"), "مراجعة رياضة"));
    }

    @Test
    public void weeklyTaskOnlyOnItsWeekday() {
        Db db = Db.get(ctx());
        db.addTask("2026-12-11", "حصة كيمياء", 0, 2); // Friday

        assertTrue(hasTitle(db.tasks("2026-12-18"), "حصة كيمياء"));
        assertFalse(hasTitle(db.tasks("2026-12-17"), "حصة كيمياء"));
        assertFalse(hasTitle(db.tasks("2026-12-19"), "حصة كيمياء"));
    }

    @Test
    public void monthlyTaskOnlyOnItsDayOfMonth() {
        Db db = Db.get(ctx());
        db.addTask("2026-12-11", "تقرير الشهر", 0, 3);

        assertTrue(hasTitle(db.tasks("2027-01-11"), "تقرير الشهر"));
        assertFalse(hasTitle(db.tasks("2027-01-12"), "تقرير الشهر"));
        assertFalse(hasTitle(db.tasks("2027-01-10"), "تقرير الشهر"));
    }

    @Test
    public void monthlyTaskDoesNotLandInThePast() {
        Db db = Db.get(ctx());
        db.addTask("2026-12-11", "قراءة", 0, 1);

        assertFalse(hasTitle(db.tasks("2026-12-01"), "قراءة"));
    }

    @Test
    public void plainTaskStaysOnItsOwnDay() {
        Db db = Db.get(ctx());
        db.addTask("2026-12-11", "واجب واحد", 0, 0);

        assertTrue(hasTitle(db.tasks("2026-12-11"), "واجب واحد"));
        assertFalse(hasTitle(db.tasks("2026-12-12"), "واجب واحد"));
    }
}
