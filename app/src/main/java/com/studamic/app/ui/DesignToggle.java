package com.studamic.app.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.widget.CompoundButton;

import androidx.annotation.Nullable;

import com.studamic.app.R;

/**
 * The switch, drawn in the app's own language: a pill track that fills with the accent when it is
 * on, with the thumb at the reading start when it is off and at the far end when it is on. No
 * Material shadow, no animation curve that belongs to another design.
 */
public class DesignToggle extends CompoundButton {

    private final Paint frame = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dot = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF box = new RectF();

    public DesignToggle(Context context) {
        super(context);
        init();
    }

    public DesignToggle(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    public DesignToggle(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init();
    }

    private void init() {
        setBackground(null);
        setButtonDrawable(null);
        frame.setStyle(Paint.Style.STROKE);
        dot.setStyle(Paint.Style.FILL);
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        float density = getResources().getDisplayMetrics().density;
        setMeasuredDimension(Math.round(36 * density), Math.round(20 * density));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float density = getResources().getDisplayMetrics().density;
        boolean on = isChecked();
        java.util.Locale app = getResources().getConfiguration().getLocales().get(0);
        boolean rtl = android.text.TextUtils.getLayoutDirectionFromLocale(app)
                == LAYOUT_DIRECTION_RTL;
        float stroke = Math.max(1f, density);

        // the track is a pill, so track and thumb belong to each other at any size
        box.set(stroke / 2f, stroke / 2f, getWidth() - stroke / 2f, getHeight() - stroke / 2f);
        float trackRadius = box.height() / 2f;
        if (on) {
            // on is a filled accent pill: readable as "on" from across the room
            frame.setStyle(Paint.Style.FILL);
            frame.setColor(Tok.color(R.attr.tok_signal));
            canvas.drawRoundRect(box, trackRadius, trackRadius, frame);
            frame.setStyle(Paint.Style.STROKE);
        } else {
            frame.setStyle(Paint.Style.STROKE);
            frame.setStrokeWidth(stroke);
            frame.setColor(Tok.color(R.attr.tok_ink_tertiary));
            canvas.drawRoundRect(box, trackRadius, trackRadius, frame);
        }

        float radius = box.height() * 0.34f;
        float cy = getHeight() / 2f;
        float inset = radius + 3 * density;
        // the thumb travels with the reading direction, so "on" is always the far end
        float cx = on ? (rtl ? inset : getWidth() - inset) : (rtl ? getWidth() - inset : inset);
        dot.setColor(Tok.color(on ? R.attr.tok_surface : R.attr.tok_ink_faint));
        canvas.drawCircle(cx, cy, radius, dot);
    }
}
