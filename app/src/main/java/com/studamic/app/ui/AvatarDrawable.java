package com.studamic.app.ui;

import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.util.Base64;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

/** A round member picture. With no picture it shows the first letter of the name. */
public class AvatarDrawable extends Drawable {

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint letterPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Bitmap bitmap;
    private final String letter;
    private final int backgroundColor;

    public AvatarDrawable(android.graphics.Bitmap photo, String name, int backgroundColor) {
        this.bitmap = photo;
        this.letter = firstLetter(name);
        this.backgroundColor = backgroundColor;
        letterPaint.setTypeface(Typeface.DEFAULT_BOLD);
        letterPaint.setTextAlign(Paint.Align.CENTER);
        letterPaint.setColor(Color.WHITE);
    }

    public AvatarDrawable(String photoBase64, String name, int backgroundColor) {
        this.bitmap = decode(photoBase64);
        this.letter = firstLetter(name);
        this.backgroundColor = backgroundColor;
        letterPaint.setTypeface(Typeface.DEFAULT_BOLD);
        letterPaint.setTextAlign(Paint.Align.CENTER);
        letterPaint.setColor(Color.WHITE);
    }

    private static Bitmap decode(String base64) {
        if (base64 == null || base64.isEmpty()) {
            return null;
        }
        try {
            byte[] bytes = Base64.decode(base64, Base64.DEFAULT);
            return android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.length);
        } catch (Exception e) {
            return null;
        }
    }

    private static String firstLetter(String name) {
        if (name == null || name.trim().isEmpty()) {
            return "";
        }
        return name.trim().substring(0, 1).toUpperCase();
    }

    /** No picture and no name yet: a plain person shape, never a placeholder letter. */
    public static AvatarDrawable silhouette(int backgroundColor) {
        return new AvatarDrawable((Bitmap) null, null, backgroundColor);
    }

    /** A head and shoulders inside the circle. */
    private void drawPerson(Canvas canvas, float cx, float cy, float radius) {
        Paint person = new Paint(Paint.ANTI_ALIAS_FLAG);
        person.setColor(0xFF9AA4B2);
        android.graphics.Path clip = new android.graphics.Path();
        clip.addCircle(cx, cy, radius, android.graphics.Path.Direction.CW);
        canvas.save();
        canvas.clipPath(clip);
        canvas.drawCircle(cx, cy - radius * 0.20f, radius * 0.28f, person);
        android.graphics.RectF body = new android.graphics.RectF(
                cx - radius * 0.58f, cy + radius * 0.16f,
                cx + radius * 0.58f, cy + radius * 1.15f);
        canvas.drawArc(body, 180f, 180f, true, person);
        canvas.restore();
    }

    @Override
    public void draw(@NonNull Canvas canvas) {
        Rect bounds = getBounds();
        float radius = Math.min(bounds.width(), bounds.height()) / 2f;
        float cx = bounds.exactCenterX();
        float cy = bounds.exactCenterY();
        if (bitmap != null) {
            BitmapShader shader = new BitmapShader(bitmap, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
            Matrix matrix = new Matrix();
            float scale = (radius * 2f) / Math.min(bitmap.getWidth(), bitmap.getHeight());
            matrix.setScale(scale, scale);
            matrix.postTranslate(cx - radius, cy - radius);
            shader.setLocalMatrix(matrix);
            paint.setShader(shader);
            canvas.drawCircle(cx, cy, radius, paint);
            paint.setShader(null);
        } else {
            paint.setColor(backgroundColor);
            canvas.drawCircle(cx, cy, radius, paint);
            if (letter.isEmpty()) {
                drawPerson(canvas, cx, cy, radius);
            } else {
                letterPaint.setTextSize(radius * 1.1f);
                canvas.drawText(letter, cx, cy + radius * 0.38f, letterPaint);
            }
        }
    }

    @Override
    public void setAlpha(int alpha) {
        paint.setAlpha(alpha);
        letterPaint.setAlpha(alpha);
    }

    @Override
    public void setColorFilter(@Nullable ColorFilter colorFilter) {
        paint.setColorFilter(colorFilter);
        letterPaint.setColorFilter(colorFilter);
    }

    @Override
    public int getOpacity() {
        return PixelFormat.TRANSLUCENT;
    }
}
