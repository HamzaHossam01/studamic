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
import com.studamic.app.ui.Tok;
import com.studamic.app.data.Db;

import java.io.File;
import java.io.FileOutputStream;
import java.time.YearMonth;
import java.util.List;

/** Draws a month as the share card and hands it to the system share sheet. */
public final class SkyCard {

    private static final int SIZE = 1440;

    private static int cardTop(android.view.View v, android.view.View root) {
        int y = 0;
        while (v != null && v != root) { y += v.getTop(); v = (android.view.View) v.getParent(); }
        return y;
    }

    /** Where the last card put the two bottom lines, for the screenshot check. */
    public static int lastTotalBaseline;
    public static int lastStreakBaseline;

    private SkyCard() {
    }

    public static File render(Context ctx, List<Db.Session> sessions, YearMonth month, int streak)
            throws Exception {
        Bitmap bitmap = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        canvas.drawColor(Tok.color(R.attr.tok_surface));

        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        Typeface mono = ResourcesCompat.getFont(ctx, R.font.jetbrains_mono_bold);
        // The card follows the app language: text starts on the right in Arabic.
        boolean rtl = ctx.getResources().getConfiguration().getLayoutDirection()
                == android.view.View.LAYOUT_DIRECTION_RTL;
        float edge = SIZE / 14f;

        long total = 0L;
        for (Db.Session session : sessions) {
            total += session.durationMs;
        }
        RectF area = new RectF(SIZE / 14f, SIZE / 6f, SIZE - SIZE / 14f, SIZE * 0.72f);
        SkyView.drawSky(canvas, area, sessions, Tok.color(R.attr.tok_signal),
                Tok.color(R.attr.tok_signal_ink), Tok.color(R.attr.tok_rule_row), rtl,
                month.lengthOfMonth());
        String streakText = Fmt.streak(ctx, streak).toString();
        drawTextOverlay(ctx, canvas, rtl, edge, month, total, streakText);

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

    /**
     * Every word on the card is a real text view, measured at the card's own size and drawn onto
     * the same canvas. The platform then joins and orders Arabic exactly as it does on screen,
     * instead of the card guessing at a direction on its own.
     */
    private static void drawTextOverlay(Context ctx, Canvas canvas, boolean rtl, float edge,
                                        YearMonth month, long total, String streakText) {
        android.view.ContextThemeWrapper themed = new android.view.ContextThemeWrapper(
                ctx, R.style.Theme_Modaakara);
        android.view.View overlay = android.view.LayoutInflater.from(themed)
                .inflate(R.layout.share_card, null);
        android.widget.TextView name = overlay.findViewById(R.id.card_name);
        android.widget.TextView tagline = overlay.findViewById(R.id.card_tagline);
        android.widget.TextView monthView = overlay.findViewById(R.id.card_month);
        android.widget.TextView totalView = overlay.findViewById(R.id.card_total);
        android.widget.TextView streakView = overlay.findViewById(R.id.card_streak);

        name.setText(ctx.getString(R.string.app_name));
        name.setTextColor(Tok.color(R.attr.tok_ink_primary));
        name.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, SIZE / 30f);
        tagline.setText(ctx.getString(R.string.sky_tagline));
        tagline.setTextColor(Tok.color(R.attr.tok_ink_label));
        tagline.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, SIZE / 46f);
        monthView.setText(Fmt.monthLabel(month));
        monthView.setTextColor(Tok.color(R.attr.tok_ink_label));
        monthView.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, SIZE / 34f);
        totalView.setText(totalText(total));
        totalView.setTextColor(Tok.color(R.attr.tok_ink_primary));
        totalView.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, SIZE / 20f);
        // One face for both languages, so the gap between the hours and the minutes is the
        // same single space a reader expects in either one.
        totalView.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
        streakView.setText(streakText);
        streakView.setTextColor(Tok.color(R.attr.tok_signal_ink));
        streakView.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, SIZE / 34f);

        overlay.setLayoutDirection(rtl ? android.view.View.LAYOUT_DIRECTION_RTL
                : android.view.View.LAYOUT_DIRECTION_LTR);
        // The reading side is set outright rather than through start/end, so the card puts the
        // figure where a reader of that language looks for it on every phone.
        int readingSide = rtl ? android.view.Gravity.RIGHT : android.view.Gravity.LEFT;
        int farSide = rtl ? android.view.Gravity.LEFT : android.view.Gravity.RIGHT;
        monthView.setGravity(readingSide);
        totalView.setGravity(readingSide);
        streakView.setGravity(farSide);
        int pad = (int) edge;
        overlay.setPadding(pad, pad / 2, pad, pad);
        // The mark lives in the same row as the words, so the platform centres the two text
        // lines against it and the name sits level with it in both languages.
        android.widget.ImageView mark = overlay.findViewById(R.id.card_mark);
        android.view.ViewGroup.MarginLayoutParams markParams =
                (android.view.ViewGroup.MarginLayoutParams) mark.getLayoutParams();
        markParams.width = (int) (SIZE / 12f);
        markParams.height = (int) (SIZE / 12f);
        markParams.setMarginEnd((int) (SIZE / 60f));
        mark.setLayoutParams(markParams);

        overlay.measure(android.view.View.MeasureSpec.makeMeasureSpec(SIZE,
                        android.view.View.MeasureSpec.EXACTLY),
                android.view.View.MeasureSpec.makeMeasureSpec(SIZE,
                        android.view.View.MeasureSpec.EXACTLY));
        overlay.layout(0, 0, SIZE, SIZE);
        // Align the words by their baselines, not by their boxes: an Arabic descender then
        // hangs below the line instead of pushing the whole word up.
        if (totalView.getBaseline() >= 0 && streakView.getBaseline() >= 0) {
            int totalBaseline = totalView.getTop() + totalView.getBaseline();
            int streakBaseline = streakView.getTop() + streakView.getBaseline();
            // The Arabic letters the streak is written with draw a little lower than the
            // measured line, so the last step is a small optical correction found by
            // measuring the two lines in the rendered card.
            float optical = rtl ? SIZE * (3f / 1440f) : 0f;
            streakView.setTranslationY(totalBaseline - streakBaseline - optical);
        }
        lastTotalBaseline = cardTop(totalView, overlay) + totalView.getBaseline();
        lastStreakBaseline = cardTop(streakView, overlay) + streakView.getBaseline()
                + Math.round(streakView.getTranslationY());
        overlay.draw(canvas);
    }

    /** The total in the app's language, written the same way every other screen writes it. */
    private static String totalText(long totalMs) {
        return Fmt.duration(totalMs);
    }
}
