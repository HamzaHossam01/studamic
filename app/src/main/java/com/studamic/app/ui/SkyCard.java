package com.studamic.app.ui;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.net.Uri;
import android.widget.Toast;

import androidx.core.content.FileProvider;
import androidx.core.content.res.ResourcesCompat;

import com.studamic.app.R;
import com.studamic.app.data.Db;

import java.io.File;
import java.io.FileOutputStream;
import java.time.YearMonth;
import java.util.List;

/** Draws a month as the share card and hands it to the system share sheet. */
public final class SkyCard {

    private static final int SIZE = 1440;

    private SkyCard() {
    }

    public static File render(Context ctx, List<Db.Session> sessions, YearMonth month, int streak)
            throws Exception {
        Bitmap bitmap = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        canvas.drawColor(ctx.getColor(R.color.bg));

        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        Typeface mono = ResourcesCompat.getFont(ctx, R.font.jetbrains_mono_bold);

        paint.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));
        paint.setColor(ctx.getColor(R.color.text_primary));
        paint.setTextSize(SIZE / 30f);
        canvas.drawText(ctx.getString(R.string.app_name).toUpperCase(),
                SIZE / 14 + SIZE / 10f, SIZE / 16f + SIZE / 26f, paint);

        RectF area = new RectF(SIZE / 14f, SIZE / 6f, SIZE - SIZE / 14f, SIZE * 0.72f);
        SkyView.drawSky(canvas, area, sessions, ctx.getColor(R.color.brand),
                ctx.getColor(R.color.accent_soft), ctx.getColor(R.color.divider));

        paint.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL));
        paint.setColor(ctx.getColor(R.color.text_secondary));
        paint.setTextSize(SIZE / 34f);
        canvas.drawText(Fmt.monthLabel(month), SIZE / 14f, SIZE * 0.80f, paint);

        long total = 0L;
        for (Db.Session session : sessions) {
            total += session.durationMs;
        }
        paint.setTypeface(mono);
        paint.setColor(ctx.getColor(R.color.text_primary));
        paint.setTextSize(SIZE / 9f);
        canvas.drawText(Fmt.duration(total), SIZE / 14f, SIZE * 0.90f, paint);

        String streakText = ctx.getString(R.string.home_streak, Fmt.num(streak));
        paint.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL));
        paint.setColor(ctx.getColor(R.color.accent_soft));
        paint.setTextSize(SIZE / 34f);
        canvas.drawText(streakText, SIZE - SIZE / 14f - paint.measureText(streakText),
                SIZE * 0.90f, paint);

        android.graphics.drawable.Drawable icon = ResourcesCompat.getDrawable(
                ctx.getResources(), R.drawable.logo_mark, ctx.getTheme());
        if (icon != null) {
            int size = SIZE / 12;
            int checkpoint = canvas.save();
            icon.setBounds(SIZE / 14, SIZE / 16, SIZE / 14 + size, SIZE / 16 + size);
            icon.draw(canvas);
            canvas.restoreToCount(checkpoint);
        }

        File dir = new File(ctx.getCacheDir(), "share");
        if (!dir.exists()) {
            dir.mkdirs();
        }
        File file = new File(dir, "studamic-sky.png");
        FileOutputStream out = new FileOutputStream(file);
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, out);
        out.close();
        bitmap.recycle();
        return file;
    }

    public static void share(Activity activity, List<Db.Session> sessions, YearMonth month,
                             int streak) {
        try {
            File file = render(activity, sessions, month, streak);
            Uri uri = FileProvider.getUriForFile(activity,
                    activity.getPackageName() + ".fileprovider", file);
            Intent intent = new Intent(Intent.ACTION_SEND);
            intent.setType("image/png");
            intent.putExtra(Intent.EXTRA_STREAM, uri);
            intent.putExtra(Intent.EXTRA_TEXT, activity.getString(R.string.sky_share_text));
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            activity.startActivity(Intent.createChooser(intent,
                    activity.getString(R.string.sky_share)));
        } catch (Exception e) {
            Toast.makeText(activity, R.string.sky_share_failed, Toast.LENGTH_SHORT).show();
        }
    }
}
