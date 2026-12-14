package com.studamic.app;

import static org.robolectric.Shadows.shadowOf;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.Looper;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.view.ContextThemeWrapper;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.io.File;
import java.io.FileOutputStream;

/** The ranking line as it is built for a normal member and for the developer. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "w390dp-h844dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class DevBadgeShot {

    @Test
    public void rankingLines() {
        ContextThemeWrapper context = new ContextThemeWrapper(
                RuntimeEnvironment.getApplication(), R.style.Theme_Modaakara);
        LinearLayout column = new LinearLayout(context);
        column.setOrientation(LinearLayout.VERTICAL);
        column.setBackgroundColor(0xFF101114);
        int pad = Math.round(16 * context.getResources().getDisplayMetrics().density);
        column.setPadding(pad, pad, pad, pad);

        com.studamic.app.cloud.Cloud.RankRow me = new com.studamic.app.cloud.Cloud.RankRow();
        me.uid = "dev";
        me.name = "حمزة";
        me.minutes = 180;
        me.goalPercent = 45;
        me.studying = true;
        // The badge comes from the developer flag on the line below; the build names nobody, so
        // the row carries the same hash the app compares against instead of an address.
        me.email = com.studamic.app.BuildConfig.DEV_EMAIL_SHA256;
        column.addView(com.studamic.app.ui.GroupsFragment.rankRow(context, me, 1, true));

        com.studamic.app.cloud.Cloud.RankRow friend = new com.studamic.app.cloud.Cloud.RankRow();
        friend.uid = "friend";
        friend.name = "يوسف";
        friend.minutes = 120;
        friend.goalPercent = 30;
        column.addView(com.studamic.app.ui.GroupsFragment.rankRow(context, friend, 2, false));

        TextView note = new TextView(context);
        note.setText("Badge comes from the developer address, compared by hash");
        note.setTextSize(11f);
        note.setTextColor(0xFF8A8F98);
        column.addView(note);

        int w = 1170;
        int h = 600;
        column.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.AT_MOST));
        column.layout(0, 0, w, h);
        shadowOf(Looper.getMainLooper()).idle();

        Bitmap bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        canvas.drawColor(0xFF101114);
        column.draw(canvas);
        try (FileOutputStream stream = new FileOutputStream(new File("/tmp/shot-dev-badge.png"))) {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }
}
