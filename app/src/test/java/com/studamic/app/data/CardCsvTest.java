package com.studamic.app.data;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.ArrayList;
import java.util.List;

/** The card file survives whatever a card happens to contain. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class CardCsvTest {

    private static Db.Card card(String front, String back) {
        Db.Card card = new Db.Card();
        card.front = front;
        card.back = back;
        return card;
    }

    @Test
    public void aDeckComesBackExactlyAsItWentOut() {
        List<Db.Card> cards = new ArrayList<>();
        cards.add(card("عاصمة مصر", "القاهرة"));
        cards.add(card("a, b and c", "three"));
        cards.add(card("quote \" inside", "back \" too"));
        cards.add(card("two\nlines", "one line"));
        String file = CardCsv.write(cards);

        List<CardCsv.Row> rows = CardCsv.parse(file);
        assertEquals(cards.size(), rows.size());
        for (int i = 0; i < cards.size(); i++) {
            assertEquals(cards.get(i).front, rows.get(i).front);
            assertEquals(cards.get(i).back, rows.get(i).back);
        }
    }

    @Test
    public void aHeaderLineIsNotACard() {
        List<CardCsv.Row> rows = CardCsv.parse("front,back\none,two\n");
        assertEquals(1, rows.size());
        assertEquals("one", rows.get(0).front);
        assertEquals("two", rows.get(0).back);
    }

    @Test
    public void aSemicolonFileIsReadToo() {
        List<CardCsv.Row> rows = CardCsv.parse("سؤال;جواب\nكم عدد أيام الأسبوع؟;سبعة\n");
        assertEquals(1, rows.size());
        assertEquals("كم عدد أيام الأسبوع؟", rows.get(0).front);
        assertEquals("سبعة", rows.get(0).back);
    }

    @Test
    public void aTabFileIsReadToo() {
        List<CardCsv.Row> rows = CardCsv.parse("a\tb\nc\td\n");
        assertEquals(2, rows.size());
        assertEquals("c", rows.get(1).front);
        assertEquals("d", rows.get(1).back);
    }

    @Test
    public void halfARowIsSkippedRatherThanStoredEmpty() {
        List<CardCsv.Row> rows = CardCsv.parse("only front\nfront,back\n,back only\n");
        assertEquals(1, rows.size());
        assertEquals("front", rows.get(0).front);
    }

    @Test
    public void anEmptyFileHasNoCards() {
        assertTrue(CardCsv.parse("").isEmpty());
        assertTrue(CardCsv.parse(null).isEmpty());
        assertTrue(CardCsv.parse("front,back\n").isEmpty());
    }
}
