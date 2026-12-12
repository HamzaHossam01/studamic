package com.studamic.app.data;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.Rect;
import android.graphics.RectF;
import android.net.Uri;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;

/** His profile photo, kept on the phone as a small square JPEG. Nothing leaves the device. */
public final class Avatar {

    private static final String FILE = "avatar.jpg";
    private static final int SIZE = 256;

    private Avatar() {
    }

    private static File file(Context ctx) {
        return new File(ctx.getApplicationContext().getFilesDir(), FILE);
    }

    public static boolean exists(Context ctx) {
        return file(ctx).exists();
    }

    public static void clear(Context ctx) {
        File f = file(ctx);
        if (f.exists()) {
            f.delete();
        }
    }

    /** Reads the picked picture, shrinks it and stores it. Returns false if it could not be read. */
    public static boolean save(Context ctx, Uri uri) {
        try (InputStream in = ctx.getContentResolver().openInputStream(uri)) {
            if (in == null) {
                return false;
            }
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            BitmapFactory.decodeStream(in, null, bounds);
            int scale = 1;
            int longest = Math.max(bounds.outWidth, bounds.outHeight);
            while (longest / scale > SIZE * 2) {
                scale *= 2;
            }
            try (InputStream again = ctx.getContentResolver().openInputStream(uri)) {
                BitmapFactory.Options opts = new BitmapFactory.Options();
                opts.inSampleSize = scale;
                Bitmap decoded = BitmapFactory.decodeStream(again, null, opts);
                if (decoded == null) {
                    return false;
                }
                Bitmap square = square(decoded);
                Bitmap small = Bitmap.createScaledBitmap(square, SIZE, SIZE, true);
                try (FileOutputStream out = new FileOutputStream(file(ctx))) {
                    small.compress(Bitmap.CompressFormat.JPEG, 88, out);
                }
                return true;
            }
        } catch (Exception e) {
            return false;
        }
    }

    /** The stored photo, already round, or null when he has not picked one. */
    public static Bitmap load(Context ctx) {
        if (!exists(ctx)) {
            return null;
        }
        Bitmap raw = BitmapFactory.decodeFile(file(ctx).getAbsolutePath());
        if (raw == null) {
            return null;
        }
        return round(square(raw));
    }

    private static Bitmap square(Bitmap src) {
        int side = Math.min(src.getWidth(), src.getHeight());
        int x = (src.getWidth() - side) / 2;
        int y = (src.getHeight() - side) / 2;
        return Bitmap.createBitmap(src, x, y, side, side);
    }

    public static Bitmap round(Bitmap src) {
        int size = Math.min(src.getWidth(), src.getHeight());
        Bitmap out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(out);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        RectF rect = new RectF(0, 0, size, size);
        canvas.drawOval(rect, paint);
        paint.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.SRC_IN));
        canvas.drawBitmap(src, new Rect(0, 0, src.getWidth(), src.getHeight()), rect, paint);
        return out;
    }
}
