package com.studamic.app.ui;

import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.google.android.gms.auth.api.signin.GoogleSignIn;
import com.google.android.gms.auth.api.signin.GoogleSignInAccount;
import com.studamic.app.R;
import com.studamic.app.ui.Tok;
import com.studamic.app.cloud.Cloud;
import com.studamic.app.cloud.Names;
import com.studamic.app.data.Prefs;

/**
 * The first screen of a fresh install: the account comes first, because the name is the one the
 * account carries. Only after signing in does the name and student-type sheet open. «تخطي» is
 * kept for now; the groups section stays locked without an account either way.
 */
public class AccountActivity extends com.studamic.app.ui.StudamicActivity {

    /** One switch for the whole «تخطي» question: flipping it removes the way past the account. */
    static final boolean SKIP_ALLOWED = true;

    private Prefs prefs;

    private final ActivityResultLauncher<Intent> signIn = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(), result -> {
                GoogleSignInAccount account = GoogleSignIn.getLastSignedInAccount(this);
                if (account == null) {
                    return;
                }
                com.google.android.gms.tasks.Task<?> task = Cloud.signInWithAccount(account);
                if (task == null) {
                    Toast.makeText(this, R.string.groups_signin_failed, Toast.LENGTH_LONG).show();
                    return;
                }
                task.addOnSuccessListener(x -> {
                    bindNameThenProfile();
                }).addOnFailureListener(e ->
                        Toast.makeText(this, R.string.groups_signin_failed, Toast.LENGTH_LONG).show());
            });

    @Override
    protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(com.studamic.app.util.AppLocale.wrap(base));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = new Prefs(this);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Tok.color(R.attr.tok_surface));

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        int pad = Ui.dp(this, 24);
        column.setPadding(pad, Ui.dp(this, 40), pad, pad);
        // The block sits in the middle of the screen: no dead area under two buttons.
        column.setGravity(Gravity.CENTER_VERTICAL);
        scroll.addView(column, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        root.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        ImageView mark = new ImageView(this);
        mark.setImageResource(R.drawable.logo_mark);
        LinearLayout.LayoutParams markParams = new LinearLayout.LayoutParams(
                Ui.dp(this, 44), Ui.dp(this, 44));
        markParams.gravity = Gravity.CENTER_HORIZONTAL;
        column.addView(mark, markParams);

        TextView title = new TextView(this);
        title.setText(R.string.account_title);
        title.setTextSize(22f);
        title.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        title.setTextColor(Tok.color(R.attr.tok_ink_primary));
        title.setGravity(Gravity.CENTER);
        title.setPadding(0, Ui.dp(this, 18), 0, Ui.dp(this, 8));
        column.addView(title);

        TextView body = new TextView(this);
        body.setText(R.string.account_body);
        body.setTextSize(14f);
        body.setLineSpacing(Ui.dp(this, 4), 1f);
        body.setTextColor(Tok.color(R.attr.tok_ink_label));
        body.setGravity(Gravity.CENTER);
        column.addView(body);

        AppButton signInButton = Ui.primary(this, R.string.account_signin, R.drawable.ic_google);
        signInButton.setOnClickListener(v -> signIn.launch(Cloud.signInIntent(this)));
        LinearLayout.LayoutParams buttonParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, Ui.dp(this, 52));
        buttonParams.gravity = Gravity.CENTER_HORIZONTAL;
        buttonParams.topMargin = Ui.dp(this, 26);
        column.addView(signInButton, buttonParams);

        if (SKIP_ALLOWED) {
            AppButton skip = Ui.secondary(this, R.string.profile_skip, 0);
            skip.setOnClickListener(v -> finishSetup());
            LinearLayout.LayoutParams skipParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, Ui.dp(this, 52));
            skipParams.gravity = Gravity.CENTER_HORIZONTAL;
            skipParams.topMargin = Ui.dp(this, 10);
            column.addView(skip, skipParams);
        }

        setContentView(root);
    }

    /** The name is pinned to the account first, then the sheet that shows and edits it opens. */
    private void bindNameThenProfile() {
        String name = prefs.profileName();
        if (name != null && !name.trim().isEmpty()) {
            Names.claim(name).addOnSuccessListener(bound -> prefs.setBoundName(bound));
        }
        // The first screen after Google: the type and the username, then straight into the app.
        // Required, so it is answered here once instead of being asked again from the groups tab.
        androidx.appcompat.app.AlertDialog dialog = ProfileSheet.show(this, true, this::finishSetup);
        if (dialog == null) {
            finishSetup();
        }
    }

    private void finishSetup() {
        prefs.setAccountSetupDone(true);
        if (!prefs.onboardingDone()) {
            startActivity(new Intent(this, OnboardingActivity.class));
        }
        finish();
    }

    @Override
    public void onBackPressed() {
        // The first screen is the gate: leaving it means the setup is behind us.
        finishSetup();
    }
}
