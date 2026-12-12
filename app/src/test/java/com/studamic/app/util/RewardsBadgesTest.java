package com.studamic.app.util;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import java.util.Arrays;

public class RewardsBadgesTest {

    private static final long MIN = 60_000L;

    @Test
    public void underAMinuteEarnsNothing() {
        assertEquals(0, Rewards.pointsFor(0L, 0, false));
        assertEquals(0, Rewards.pointsFor(59_000L, 0, false));
    }

    @Test
    public void aCleanMinuteDoubles() {
        assertEquals(2, Rewards.pointsFor(1 * MIN, 0, false));
        assertEquals(20, Rewards.pointsFor(10 * MIN, 0, false));
    }

    @Test
    public void aDistractedMinuteStaysSingle() {
        assertEquals(1, Rewards.pointsFor(1 * MIN, 1, false));
        assertEquals(10, Rewards.pointsFor(10 * MIN, 3, false));
    }

    @Test
    public void strictAddsAQuarter() {
        assertEquals(13, Rewards.pointsFor(10 * MIN, 1, true));
        assertEquals(25, Rewards.pointsFor(10 * MIN, 0, true));
    }

    @Test
    public void levelStartsAtOneAndRisesEveryThreeHundredPoints() {
        assertEquals(1, Rewards.level(0));
        assertEquals(1, Rewards.level(299));
        assertEquals(2, Rewards.level(300));
        assertEquals(3, Rewards.level(600));
    }

    @Test
    public void progressPercentStaysInsideTheBar() {
        assertEquals(0, Rewards.levelProgressPercent(0));
        assertEquals(50, Rewards.levelProgressPercent(150));
        assertEquals(0, Rewards.levelProgressPercent(300));
        assertEquals(99, Rewards.levelProgressPercent(299));
    }

    @Test
    public void hoursTierBoundaries() {
        assertEquals(0, Badges.hoursTier(0L));
        assertEquals(0, Badges.hoursTier(Badges.TEN_HOURS - 1));
        assertEquals(1, Badges.hoursTier(Badges.TEN_HOURS));
        assertEquals(1, Badges.hoursTier(Badges.FIFTY_HOURS - 1));
        assertEquals(2, Badges.hoursTier(Badges.FIFTY_HOURS));
        assertEquals(3, Badges.hoursTier(Badges.HUNDRED_HOURS));
        assertEquals(3, Badges.hoursTier(Badges.HUNDRED_HOURS * 2));
    }

    @Test
    public void earnedListsEveryTierReached() {
        assertEquals(Arrays.asList(1, 2), Badges.earned(Badges.FIFTY_HOURS));
        assertEquals(Arrays.asList(1, 2, 3), Badges.earned(Badges.HUNDRED_HOURS + 1));
        assertEquals(Arrays.asList(), Badges.earned(0L));
    }
}
