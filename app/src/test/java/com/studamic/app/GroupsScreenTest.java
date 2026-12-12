package com.studamic.app;

import static org.junit.Assert.assertNotNull;
import static org.robolectric.Shadows.shadowOf;

import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.fragment.app.Fragment;

import com.studamic.app.ui.TabBar;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** The groups tab opens signed out, shows the sign-in offer and does not crash. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class GroupsScreenTest {

    @Test
    public void opensSignedOut() {
        MainActivity activity = Robolectric.buildActivity(MainActivity.class).setup().get();
        TabBar nav = activity.findViewById(R.id.bottom_nav);
        nav.setSelectedItemId(R.id.nav_groups);
        shadowOf(Looper.getMainLooper()).idle();
        Fragment fragment = activity.getSupportFragmentManager().findFragmentById(R.id.container);
        assertNotNull(fragment);
        View root = fragment.requireView();
        StringBuilder text = new StringBuilder();
        collect(root, text);
        String screen = text.toString();
        assert screen.contains("المجموعات") : screen;
        assert screen.contains("سجّل بجوجل") : screen;
    }

    private void collect(View view, StringBuilder out) {
        if (view instanceof TextView) {
            CharSequence value = ((TextView) view).getText();
            if (value != null && value.length() > 0) {
                out.append(value).append('\n');
            }
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                collect(group.getChildAt(i), out);
            }
        }
    }
}
