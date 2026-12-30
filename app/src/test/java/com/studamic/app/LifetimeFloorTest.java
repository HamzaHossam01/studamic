package com.studamic.app;

import static org.junit.Assert.assertEquals;

import com.studamic.app.data.Prefs;
import com.studamic.app.util.Ladder;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

/** The lifetime hours a phone already had have to survive as a long, not fall back to zero. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class LifetimeFloorTest {

    @Test
    public void moreThanSixHundredHoursIsRemembered() {
        Prefs prefs = new Prefs(RuntimeEnvironment.getApplication());
        long hours = 1_100L;
        prefs.setLifetimeFloorMs(hours * 3_600_000L);
        assertEquals("the floor is read back as a long", hours * 3_600_000L,
                prefs.lifetimeFloorMs());
        assertEquals("and it reaches the ladder steps it should", 2,
                Ladder.reached(prefs.lifetimeFloorMs()));
    }

    @Test
    public void aSmallFloorStillWorks() {
        Prefs prefs = new Prefs(RuntimeEnvironment.getApplication());
        prefs.setLifetimeFloorMs(12L * 3_600_000L);
        assertEquals(12L * 3_600_000L, prefs.lifetimeFloorMs());
    }
}
