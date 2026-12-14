package com.studamic.app.ui;

import android.os.Bundle;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;

import com.studamic.app.R;

/** Every screen starts here, so the chosen theme is in place before anything is inflated. */
public class StudamicActivity extends AppCompatActivity {

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        ThemeManager.apply(this);
        super.onCreate(savedInstanceState);
        paintSystemBars();
    }

    /**
     * The bars take the theme's own surface, and their icons flip with it, so the top and bottom
     * edges never show a strip of another theme.
     */
    protected void paintSystemBars() {
        try {
            android.view.Window window = getWindow();
            int surface = Tok.color(this, R.attr.tok_surface);
            window.setStatusBarColor(surface);
            window.setNavigationBarColor(surface);
            int ink = Tok.color(this, R.attr.tok_ink_primary);
            boolean darkInk = androidx.core.graphics.ColorUtils.calculateLuminance(ink) < 0.5;
            androidx.core.view.WindowInsetsControllerCompat controller =
                    androidx.core.view.WindowCompat.getInsetsController(window, window.getDecorView());
            controller.setAppearanceLightStatusBars(darkInk);
            controller.setAppearanceLightNavigationBars(darkInk);
        } catch (Throwable ignored) {
            // a bar colour is never worth a crash
        }
    }
}
