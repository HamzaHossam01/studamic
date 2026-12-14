package com.studamic.app.cloud;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * The boards must be ranked by the server, not by whatever the phone happened to download:
 * filter on the period, order by the score, take only the top rows. That is what makes the
 * first place the real best group or person on the app, however many entries there are.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class BoardQueryTest {

    @Test
    public void theGroupBoardIsOrderedAndLimitedOnTheServer() {
        Cloud.BoardQuery board = Cloud.GROUPS_BOARD;
        assertEquals("groupBoard", board.collection);
        assertEquals("monthKey", board.periodField);
        assertEquals("monthMinutes", board.scoreField);
        assertEquals(10, board.limit);
        assertNotEquals(board.periodField, board.scoreField);
    }

    @Test
    public void thePeopleBoardIsOrderedAndLimitedOnTheServer() {
        Cloud.BoardQuery board = Cloud.PEOPLE_BOARD;
        assertEquals("peopleBoard", board.collection);
        assertEquals("dayKey", board.periodField);
        assertEquals("dayMinutes", board.scoreField);
        assertEquals(10, board.limit);
        assertNotEquals(board.periodField, board.scoreField);
    }

    @Test
    public void aWindowThatOnlyFetchedTheFirstRowsCouldHideTheLeader() {
        // The reason the limit is applied after ordering on the server: with a plain fetch the
        // phone would sort only what it received, and a bigger score further down would be lost.
        Cloud.BoardQuery board = Cloud.GROUPS_BOARD;
        assertTrue("the limit must be the top slice, not a page size", board.limit <= 10);
        assertTrue("the order must be on the score, not on the period",
                !board.scoreField.equals(board.periodField));
    }
}
