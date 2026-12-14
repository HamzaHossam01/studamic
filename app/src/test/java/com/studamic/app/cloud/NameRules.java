package com.studamic.app.cloud;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class NameRules {

    @Test
    public void oneSpellingForEveryComparison() {
        assertEquals("hamza", Names.normalize("Hamza"));
        assertEquals("hamza", Names.normalize("  Hamza  "));
        assertEquals("حمزة", Names.normalize("حمزة"));
        assertEquals("hamza hossam", Names.normalize("Hamza   Hossam"));
        assertEquals("", Names.normalize(null));
    }

    @Test
    public void namesPeopleActuallyUse() {
        assertTrue(Names.valid("حمزة"));
        assertTrue(Names.valid("Hamza"));
        assertTrue(Names.valid("hamza hossam"));
        assertTrue(Names.valid("مريم ٧"));
        assertTrue(Names.valid("زياد_٢٠٠٨"));
    }

    @Test
    public void insultsAreRefused() {
        assertTrue(Names.hasBadWord("كلب"));
        assertTrue(Names.hasBadWord("يا كلب"));
        assertTrue(Names.hasBadWord("غبي"));
        assertTrue(Names.hasBadWord("fuck you"));
        assertTrue(Names.hasBadWord("F U C K"));
        assertTrue(Names.hasBadWord("sh1t"));
        assertTrue(Names.hasBadWord("كـلـب"));
        assertTrue(Names.hasBadWord("ككككككككككلب"));
        assertTrue(Names.hasBadWord("أحمق"));
    }

    @Test
    public void ordinaryNamesPass() {
        assertFalse(Names.hasBadWord("حمزة"));
        assertFalse(Names.hasBadWord("Hamza 2008"));
        assertFalse(Names.hasBadWord("مريم ٧"));
        assertFalse(Names.hasBadWord("chat id"));
        assertFalse(Names.hasBadWord("1234567890"));
        assertFalse(Names.hasBadWord(""));
    }

    @Test
    public void refusedNames() {
        assertFalse(Names.valid(""));
        assertFalse(Names.valid(" "));
        assertFalse(Names.valid("a"));
        assertFalse(Names.valid("a".repeat(31)));
        assertFalse(Names.valid("a/b"));
        assertFalse(Names.valid("."));
        assertFalse(Names.valid(".."));
        assertFalse(Names.valid("bad\u0000name"));
    }
}
