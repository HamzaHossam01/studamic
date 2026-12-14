package com.studamic.app.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.Gravity;
import android.widget.FrameLayout;
import android.widget.TextView;

import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.studamic.app.R;
import com.studamic.app.ui.Tok;

/**
 * The level stamp: a thin frame and the level word, rotated together as one element. The frame
 * is drawn around the word with room on all four sides, so the ink never touches it.
 */
public class StampView extends FrameLayout {

    private final Paint frame = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint inset = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final TextView word;

    public StampView(Context context) {
        super(context);
        word = new TextView(context);
        init(context);
    }

    public StampView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        word = new TextView(context);
        init(context);
    }

    private void init(Context context) {
        setWillNotDraw(false);
        boolean rtl = context.getResources().getConfiguration()
                .getLayoutDirection() == android.view.View.LAYOUT_DIRECTION_RTL;
        // padding: the Arabic stamp carries a calligraphic word, so it needs more room
        int padH = Ui.dp(context, rtl ? 16 : 15);
        int padTop = Ui.dp(context, rtl ? 12 : 10);
        int padBottom = Ui.dp(context, 9);
        setPadding(padH, padTop, padH, padBottom);
        // the design tilts the whole element, never the word alone
        setRotation(rtl ? -2.6f : 2.6f);

        word.setTextAppearance(context, R.style.S_Stamp);
        boolean arabic = "ar".equals(com.studamic.app.util.AppLocale.languageTag(
                com.studamic.app.util.AppLocale.ui()));
        Faces.apply(word, arabic);
        word.setGravity(Gravity.CENTER);
        word.setIncludeFontPadding(false);
        addView(word);

        frame.setStyle(Paint.Style.STROKE);
        frame.setColor(Tok.color(R.attr.tok_stamp_border));
        inset.setStyle(Paint.Style.STROKE);
        inset.setColor(Tok.color(R.attr.tok_stamp_inset));
    }

    public void setWord(CharSequence text) {
        word.setText(text);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float density = getResources().getDisplayMetrics().density;
        float radius = 2f * density;
        RectF outer = new RectF(0.7f * density, 0.7f * density,
                getWidth() - 0.7f * density, getHeight() - 0.7f * density);
        frame.setStrokeWidth(1.4f * density);
        canvas.drawRoundRect(outer, radius, radius, frame);
        RectF inner = new RectF(outer.left + 2.6f * density, outer.top + 2.6f * density,
                outer.right - 2.6f * density, outer.bottom - 2.6f * density);
        inset.setStrokeWidth(1f * density);
        canvas.drawRoundRect(inner, radius, radius, inset);
    }
}
