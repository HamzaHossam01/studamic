package com.studamic.app.ui;

import android.content.Intent;
import android.os.Bundle;
import android.widget.TextView;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;

import com.studamic.app.MainActivity;
import com.studamic.app.R;

/** Shown instead of the launcher when something unexpected fails. */
public class CrashActivity extends com.studamic.app.ui.StudamicActivity {

    @Override
    protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(com.studamic.app.util.AppLocale.wrap(base));
    }

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_crash);
        TextView body = findViewById(R.id.crash_detail);
        String detail = com.studamic.app.util.CrashLog.last(this);
        body.setText(detail.isEmpty() ? getString(R.string.crash_body)
                : getString(R.string.crash_body) + "\n\n" + detail);
        findViewById(R.id.crash_restart).setOnClickListener(v -> {
            Intent intent = new Intent(this, MainActivity.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(intent);
            finish();
        });
    }
}
