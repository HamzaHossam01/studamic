package com.studamic.app;

import static org.junit.Assert.assertEquals;

import android.text.Spanned;
import android.text.style.RelativeSizeSpan;

import com.studamic.app.ui.Fmt;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** The design keeps one size for a whole token: a unit is never set smaller than its figure. */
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
    public void aUnitIsNeverSetSmallerThanItsFigure() {
        assertEquals(0, spans(Fmt.withUnit("3h 45m")));
        assertEquals(0, spans(Fmt.withUnit("0m")));
    }

    @Test
    public void aPhraseKeepsOneTextSize() {
        assertEquals(0, spans(Fmt.withUnit("أقل من دقيقة")));
    }
}
