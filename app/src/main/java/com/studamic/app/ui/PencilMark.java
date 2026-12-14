package com.studamic.app.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.util.AttributeSet;
import android.view.View;

import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.studamic.app.R;
import com.studamic.app.ui.Tok;

/**
 * The pencil stroke under the streak: a slightly rising and falling hand mark, never a rule and
 * never mirrored.
 */
public class PencilMark extends View {

    private final Paint ink = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();

    public PencilMark(Context context) {
        super(context);
        init();
    }

    public PencilMark(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    private void init() {
        ink.setStyle(Paint.Style.STROKE);
        ink.setColor(Tok.color(R.attr.tok_pencil_ink));
        ink.setStrokeCap(Paint.Cap.ROUND);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float density = getResources().getDisplayMetrics().density;
        ink.setStrokeWidth(1.5f * density);
        float w = getWidth();
        float h = getHeight();
        // the design's path in a 120 x 8 box, stretched to the view
        path.reset();
        path.moveTo(2f / 120f * w, 5.2f / 8f * h);
        path.cubicTo(28f / 120f * w, 2.4f / 8f * h, 62f / 120f * w, 6.4f / 8f * h,
                118f / 120f * w, 3.2f / 8f * h);
        canvas.drawPath(path, ink);
    }
}
