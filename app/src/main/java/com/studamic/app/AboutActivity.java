package com.studamic.app;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;

import com.studamic.app.ui.AppButton;
import com.studamic.app.ui.Ui;

/**
 * What the app is, what it does with data, and where to find the person who makes it.
 * Everything on this screen is true of Studamic as it behaves today; nothing is copied
 * from another app's page.
 */
public class AboutActivity extends com.studamic.app.ui.StudamicActivity {

    private static final String REPO = "https://github.com/HamzaHossam01/studamic";
    private static final String FACEBOOK =
            "https://www.facebook.com/people/Hamza-Apps/pfbid02r5aD7h49fB4f7Z2nBTEQUPUnzdx65FfxVYyYCVw2oVtcFmQPwcudJXwXMwALtT1jl/";
    private static final String INSTAGRAM = "https://www.instagram.com/hamzahossam01/";
    /** The address this app is published under; the same one the developer badge is built from. */
    private static final String MAIL = "hamzahossam.apps.dev@gmail.com";

    @Override
    protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(com.studamic.app.util.AppLocale.wrap(base));
    }

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_about);
        com.studamic.app.ui.Ui.padForSystemBar(findViewById(android.R.id.content));
        if (getSupportActionBar() != null) {
            getSupportActionBar().setTitle(R.string.about_title);
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }
        findViewById(R.id.about_back).setOnClickListener(v -> finish());
        ((TextView) findViewById(R.id.about_version)).setText(
                getString(R.string.settings_version, BuildConfig.VERSION_NAME));

        LinearLayout actions = findViewById(R.id.about_actions);
        add(actions, Ui.secondary(this, R.string.about_privacy, 0), v -> showPrivacy());
        // the permissions live on the settings screen already, so this goes there instead of
        // repeating them here
        add(actions, Ui.secondary(this, R.string.about_permissions, 0),
                v -> startActivity(new Intent(this, SettingsActivity.class)));
        add(actions, Ui.secondary(this, R.string.about_contact, 0), v -> open(Uri.parse(
                "mailto:" + MAIL + "?subject=" + Uri.encode(getString(R.string.about_mail_subject)))));
        add(actions, Ui.secondary(this, R.string.about_repo, 0), v -> open(Uri.parse(REPO)));

        LinearLayout social = findViewById(R.id.about_social);
        add(social, Ui.secondary(this, R.string.about_facebook, 0), v -> open(Uri.parse(FACEBOOK)));
        add(social, Ui.secondary(this, R.string.about_instagram, 0), v -> open(Uri.parse(INSTAGRAM)));
    }

    private void add(LinearLayout parent, AppButton button, android.view.View.OnClickListener click) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.topMargin = Ui.dp(this, 8);
        button.setLayoutParams(params);
        button.setOnClickListener(click);
        parent.addView(button);
    }

    private void showPrivacy() {
        new AlertDialog.Builder(this)
                .setTitle(R.string.about_privacy)
                .setMessage(R.string.about_privacy_body)
                .setPositiveButton(R.string.ok, null)
                .show();
    }

    private void open(Uri uri) {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, uri));
        } catch (Throwable ignored) {
            // no browser and no mail app: the address is on screen anyway
        }
    }

    @Override
    public boolean onSupportNavigateUp() {
        finish();
        return true;
    }
}
