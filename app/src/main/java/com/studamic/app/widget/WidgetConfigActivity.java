package com.studamic.app.widget;

import android.widget.CompoundButton;
import android.appwidget.AppWidgetManager;
import android.content.Intent;
import android.os.Bundle;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.studamic.app.R;
import com.studamic.app.ui.Tok;
import com.studamic.app.data.Db;

import java.util.List;

/** Runs when the widget is added: pick a subject, or "no subject". */
public class WidgetConfigActivity extends com.studamic.app.ui.StudamicActivity {

    @Override
    protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(com.studamic.app.util.AppLocale.wrap(base));
    }

    private int widgetId = AppWidgetManager.INVALID_APPWIDGET_ID;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setResult(RESULT_CANCELED);

        Bundle extras = getIntent().getExtras();
        if (extras != null) {
            widgetId = extras.getInt(AppWidgetManager.EXTRA_APPWIDGET_ID,
                    AppWidgetManager.INVALID_APPWIDGET_ID);
        }
        if (widgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish();
            return;
        }

        int pad = Math.round(16 * getResources().getDisplayMetrics().density);
        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        column.setPadding(pad, pad, pad, pad);
        column.setBackgroundColor(getColor(R.color.bg));

        TextView title = new TextView(this);
        title.setText(R.string.widget_config_title);
        title.setTextSize(20f);
        title.setTypeface(title.getTypeface(), android.graphics.Typeface.BOLD);
        title.setTextColor(Tok.color(R.attr.tok_ink_primary));
        column.addView(title);

        TextView hint = new TextView(this);
        hint.setText(R.string.widget_config_hint);
        hint.setTextSize(13f);
        hint.setTextColor(Tok.color(R.attr.tok_ink_label));
        hint.setPadding(0, pad / 2, 0, pad);
        column.addView(hint);

        final android.widget.TextView strictLabel = new TextView(this);
        strictLabel.setText(R.string.widget_config_strict);
        strictLabel.setTextSize(13f);
        strictLabel.setTextColor(Tok.color(R.attr.tok_ink_label));
        strictLabel.setPadding(0, pad / 2, 0, pad / 4);
        column.addView(strictLabel);

        final com.studamic.app.ui.DesignToggle strictSwitch =
                new com.studamic.app.ui.DesignToggle(this);
        strictSwitch.setChecked(StudamicWidgetProvider.strictFor(this, widgetId));
        strictSwitch.setText(R.string.settings_strict);
        strictSwitch.setTextColor(Tok.color(R.attr.tok_ink_primary));
        strictSwitch.setTextSize(15f);
        strictSwitch.setOnCheckedChangeListener((buttonView, isChecked) ->
                com.studamic.app.data.Safe.put(
                        StudamicWidgetProvider.prefs(this), "strict_" + widgetId,
                        String.valueOf(isChecked)));
        column.addView(strictSwitch);

        column.addView(option(getString(R.string.widget_config_general), -1L));

        List<Db.Subject> subjects = Db.get(this).subjects();
        for (Db.Subject subject : subjects) {
            column.addView(option(subject.name, subject.id));
        }

        ScrollView scroll = new ScrollView(this);
        scroll.addView(column);
        setContentView(scroll);

        if (getSupportActionBar() != null) {
            getSupportActionBar().setTitle(R.string.widget_config_title);
        }
    }

    private android.view.View option(String label, final long subjectId) {
        TextView row = new TextView(this);
        row.setText(label);
        row.setTextSize(16f);
        row.setTextColor(Tok.color(R.attr.tok_ink_primary));
        row.setBackgroundResource(R.drawable.bg_card);
        int pad = Math.round(16 * getResources().getDisplayMetrics().density);
        row.setPadding(pad, pad, pad, pad);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Math.round(8 * getResources().getDisplayMetrics().density);
        row.setLayoutParams(lp);
        row.setOnClickListener(v -> choose(subjectId));
        return row;
    }

    private void choose(long subjectId) {
        com.studamic.app.data.Safe.put(StudamicWidgetProvider.prefs(this),
                "subject_" + widgetId, String.valueOf(subjectId));
        StudamicWidgetProvider.refresh(this);
        Intent result = new Intent();
        result.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId);
        setResult(RESULT_OK, result);
        finish();
    }
}
