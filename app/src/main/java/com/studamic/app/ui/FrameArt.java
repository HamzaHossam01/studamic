package com.studamic.app.ui;

import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.Paint;

/** Draws the ring of a profile frame. Every style is a variation of a circle, nothing else. */
public final class FrameArt {

    private FrameArt() {
    }

    public static void draw(Canvas canvas, float cx, float cy, float radius, int color, int style,
                            float density) {
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setStyle(Paint.Style.STROKE);
        paint.setColor(color);
        switch (style) {
            case 1:
                paint.setStrokeWidth(1.5f * density);
                canvas.drawCircle(cx, cy, radius, paint);
                break;
            case 2:
                paint.setStrokeWidth(3f * density);
                canvas.drawCircle(cx, cy, radius, paint);
                break;
            case 3:
                paint.setStrokeWidth(2f * density);
                canvas.drawCircle(cx, cy, radius, paint);
                paint.setStrokeWidth(1f * density);
                canvas.drawCircle(cx, cy, radius - 4f * density, paint);
                break;
            case 4:
                paint.setStrokeWidth(2f * density);
                paint.setPathEffect(new DashPathEffect(
                        new float[]{5f * density, 3f * density}, 0f));
                canvas.drawCircle(cx, cy, radius, paint);
                break;
            case 5:
                paint.setStrokeWidth(5f * density);
                paint.setAlpha(45);
                canvas.drawCircle(cx, cy, radius + 1f * density, paint);
                paint.setAlpha(110);
                paint.setStrokeWidth(2f * density);
                canvas.drawCircle(cx, cy, radius, paint);
                paint.setAlpha(255);
                paint.setStrokeWidth(1f * density);
                canvas.drawCircle(cx, cy, radius - 3f * density, paint);
                break;
            case 6:
            default:
                // The developer's frame: a double gold ring with a soft halo.
                paint.setStrokeWidth(7f * density);
                paint.setAlpha(50);
                canvas.drawCircle(cx, cy, radius + 1f * density, paint);
                paint.setAlpha(255);
                paint.setStrokeWidth(2.5f * density);
                canvas.drawCircle(cx, cy, radius, paint);
                paint.setStrokeWidth(1f * density);
                canvas.drawCircle(cx, cy, radius - 4f * density, paint);
                break;
        }
    }
}
