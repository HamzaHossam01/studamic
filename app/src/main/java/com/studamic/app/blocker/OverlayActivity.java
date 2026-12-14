package com.studamic.app.blocker;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.studamic.app.MainActivity;
import com.studamic.app.R;
import com.studamic.app.timer.TimerEngine;
import com.studamic.app.ui.Fmt;

public class OverlayActivity extends com.studamic.app.ui.StudamicActivity {

    @Override
    protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(com.studamic.app.util.AppLocale.wrap(base));
    }

    public static final String EXTRA_BLOCKED_PACKAGE = "blocked_package";

    private final Handler handler = new Handler(Looper.getMainLooper());
    private Runnable ticker;
    private TextView elapsedView;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_overlay);

        TimerEngine engine = TimerEngine.get(this);
        TextView subjectView = findViewById(R.id.overlay_subject);
        elapsedView = findViewById(R.id.overlay_elapsed);
        TextView packageView = findViewById(R.id.overlay_package);

        subjectView.setText(engine.subjectName().isEmpty()
                ? getString(R.string.overlay_session) : engine.subjectName());
        packageView.setText(getString(R.string.overlay_blocked_line));

        findViewById(R.id.overlay_back).setOnClickListener(v -> goToApp());
        findViewById(R.id.overlay_stop).setOnClickListener(v -> {
            engine.stop(this);
            goToApp();
        });
    }

    private void goToApp() {
        Intent intent = new Intent(this, MainActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        startActivity(intent);
        finish();
    }

    @Override
    protected void onResume() {
        super.onResume();
        AppBlockerService.setOverlayShowing(true);
        ticker = new Runnable() {
            @Override
            public void run() {
                TimerEngine engine = TimerEngine.get(OverlayActivity.this);
                long ms = engine.isPomodoro() ? engine.phaseElapsedMs() : engine.elapsedMs();
                elapsedView.setText(Fmt.clock(ms));
                if (!engine.isFocusActive()) {
                    finish();
                    return;
                }
                handler.postDelayed(this, 500L);
            }
        };
        handler.post(ticker);
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (ticker != null) {
            handler.removeCallbacks(ticker);
            ticker = null;
        }
    }

    @Override
    protected void onStop() {
        super.onStop();
        // the overlay left the screen (home button, app switch): allow a fresh one next time
        AppBlockerService.setOverlayShowing(false);
    }

    @Override
    protected void onDestroy() {
        AppBlockerService.setOverlayShowing(false);
        super.onDestroy();
    }

    // Deliberately no super call: the blocker overlay must not be dismissed by back,
    // it sends the user back to their own app instead.
    @android.annotation.SuppressLint("MissingSuperCall")
    @Override
    public void onBackPressed() {
        goToApp();
    }
}
