package com.studamic.app;

import static org.junit.Assert.assertEquals;

import android.text.Spanned;
import android.text.style.RelativeSizeSpan;

import com.studamic.app.ui.Fmt;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** A unit shrinks; a word that is part of a sentence does not. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class UnitSuffixTest {

    private int spans(CharSequence text) {
        if (!(text instanceof Spanned)) {
            return 0;
        }
        return ((Spanned) text).getSpans(0, text.length(), RelativeSizeSpan.class).length;
    }

    @Test
    public void aShortUnitIsShrunk() {
        assertEquals(1, spans(Fmt.withUnit("3 س 45 د")));
        assertEquals(1, spans(Fmt.withUnit("0 د")));
    }

    @Test
    public void aPhraseKeepsOneTextSize() {
        assertEquals(0, spans(Fmt.withUnit("أقل من دقيقة")));
    }
}
