package com.studamic.app.cloud;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** The username rules the app states before anyone types: 3-20, a-z, 0-9 and _. */
public class NamesUsernameTest {

    @Test
    public void theStatedRulesAreTheOnesEnforced() {
        assertTrue(Names.validUsername("hh01"));
        assertTrue(Names.validUsername("study_2026"));
        assertFalse("two letters is too short", Names.validUsername("ab"));
        assertTrue("three letters is enough", Names.validUsername("abc"));
        assertFalse("twenty one is too long", Names.validUsername("abcdefghijklmnopqrstu"));
        assertTrue("twenty is the limit", Names.validUsername("abcdefghijklmnopqrst"));
        // capitals are read as the lowercase name rather than refused
        assertTrue(Names.validUsername("Hamza"));
        assertFalse("no arabic", Names.validUsername("حمزة"));
        assertFalse("no spaces", Names.validUsername("ham za"));
        assertFalse("no dots", Names.validUsername("ham.za"));
        assertFalse("the automatic shape is reserved", Names.validUsername("user1234"));
    }

    @Test
    public void typingIsBroughtToTheAllowedShape() {
        assertEquals("hh01", Names.normalizeUsername("  HH01 "));
        assertEquals("ham_za", Names.normalizeUsername("Ham Za"));
        assertEquals("study2026", Names.normalizeUsername("Study.2026"));
        assertEquals("", Names.normalizeUsername(null));
    }

    @Test
    public void aSuggestionIsAlwaysAValidUsername() {
        for (int i = 0; i < 200; i++) {
            String suggestion = Names.suggest();
            assertTrue("suggestion " + suggestion + " must follow the rules",
                    Names.validUsername(suggestion));
        }
    }
}
