package com.studamic.app.ui;

import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.Path;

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
                // The developer's frame: a double gold ring with a soft halo and a crown on top.
                paint.setStrokeWidth(7f * density);
                paint.setAlpha(50);
                canvas.drawCircle(cx, cy, radius + 1f * density, paint);
                paint.setAlpha(255);
                paint.setStrokeWidth(2.5f * density);
                canvas.drawCircle(cx, cy, radius, paint);
                paint.setStrokeWidth(1f * density);
                canvas.drawCircle(cx, cy, radius - 4f * density, paint);
                drawCrown(canvas, cx, cy, radius, color, density);
                break;
            default:
                paint.setStrokeWidth(1.5f * density);
                canvas.drawCircle(cx, cy, radius, paint);
                break;
        }
    }

    /** A small crown sitting on the top of the ring, so the gold frame is unmistakable. */
    private static void drawCrown(Canvas canvas, float cx, float cy, float radius, int color,
                                  float density) {
        float height = 10.5f * density;
        float width = height * 2f;
        float baseY = cy - radius - 1.5f * density;
        Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        fill.setStyle(Paint.Style.FILL);
        fill.setColor(color);
        // three points and a base band: reads as a crown at any size
        Path crown = new Path();
        crown.moveTo(cx - width / 2f, baseY);
        crown.lineTo(cx - width / 2f, baseY - height * 0.55f);
        crown.lineTo(cx - width * 0.24f, baseY - height * 0.22f);
        crown.lineTo(cx, baseY - height);
        crown.lineTo(cx + width * 0.24f, baseY - height * 0.22f);
        crown.lineTo(cx + width / 2f, baseY - height * 0.55f);
        crown.lineTo(cx + width / 2f, baseY);
        crown.close();
        canvas.drawPath(crown, fill);
    }
}
