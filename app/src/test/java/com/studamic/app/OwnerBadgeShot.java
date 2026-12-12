package com.studamic.app;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.View;
import android.widget.LinearLayout;

import com.studamic.app.cloud.Cloud;
import com.studamic.app.ui.GroupsFragment;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.io.File;
import java.io.FileOutputStream;

/** One ranking line for the group owner, so the label beside the name can be checked. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "ar-w390dp-h844dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class OwnerBadgeShot {

    @Test
    public void ownerLine() throws Exception {
        Activity a = Robolectric.buildActivity(androidx.appcompat.app.AppCompatActivity.class).setup().get();
        a.setTheme(R.style.Theme_Modaakara);
        LinearLayout box = new LinearLayout(a);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackgroundColor(0xFF0E1013);
        int pad = Math.round(16 * a.getResources().getDisplayMetrics().density);
        box.setPadding(pad, pad, pad, pad);

        Cloud.RankRow owner = new Cloud.RankRow();
        owner.uid = "u1";
        owner.name = "حمزة";
        owner.minutes = 480;
        owner.isOwner = true;
        owner.goalPercent = 80;

        Cloud.RankRow member = new Cloud.RankRow();
        member.uid = "u2";
        member.name = "أحمد";
        member.minutes = 300;
        member.goalPercent = 50;

        box.addView(GroupsFragment.rankRow(a, owner, 1, false));
        box.addView(GroupsFragment.rankRow(a, member, 2, false));

        a.setContentView(box);
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
        box.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(400, View.MeasureSpec.EXACTLY));
        box.layout(0, 0, 1080, 400);
        Bitmap bmp = Bitmap.createBitmap(1080, 400, Bitmap.Config.ARGB_8888);
        bmp.eraseColor(0xFF0E1013);
        box.draw(new Canvas(bmp));
        try (FileOutputStream s = new FileOutputStream(new File("/tmp/shot-owner-badge.png"))) {
            bmp.compress(Bitmap.CompressFormat.PNG, 100, s);
        }
    }
}
