package com.studamic.app;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.studamic.app.ui.FramedAvatarView;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.io.File;
import java.io.FileOutputStream;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "ar-w390dp-h844dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class CrownShot {

    @Test
    public void crowns() throws Exception {
        MainActivity a = Robolectric.buildActivity(MainActivity.class).setup().get();
        LinearLayout row = new LinearLayout(a);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setBackgroundColor(a.getColor(R.color.bg));
        row.setPadding(40, 40, 40, 40);
        String[] ids = {"dev_crown", "streak_14", "hours_25", "points_100"};
        for (String id : ids) {
            LinearLayout cell = new LinearLayout(a);
            cell.setOrientation(LinearLayout.VERTICAL);
            cell.setGravity(android.view.Gravity.CENTER_HORIZONTAL);
            FramedAvatarView v = new FramedAvatarView(a);
            v.setSilhouette();
            v.setFrame(id);
            cell.addView(v, new LinearLayout.LayoutParams(260, 260));
            TextView t = new TextView(a);
            t.setText(id);
            t.setTextColor(a.getColor(R.color.text_secondary));
            t.setTextSize(11f);
            cell.addView(t);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(300, 340);
            lp.setMarginEnd(24);
            row.addView(cell, lp);
        }
        View decor = a.getWindow().getDecorView();
        FrameLayout holder = new FrameLayout(a);
        holder.setBackgroundColor(a.getColor(R.color.bg));
        holder.addView(row);
        holder.measure(View.MeasureSpec.makeMeasureSpec(1170, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(600, View.MeasureSpec.EXACTLY));
        holder.layout(0, 0, 1170, 600);
        Bitmap bmp = Bitmap.createBitmap(1170, 600, Bitmap.Config.ARGB_8888);
        holder.draw(new Canvas(bmp));
        try (FileOutputStream out = new FileOutputStream(new File("/tmp/crowns.png"))) {
            bmp.compress(Bitmap.CompressFormat.PNG, 100, out);
        }
    }
}
