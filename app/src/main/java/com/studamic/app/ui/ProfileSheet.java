package com.studamic.app.ui;

import android.app.Activity;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;


import com.studamic.app.R;
import com.studamic.app.data.Prefs;

/**
 * The name and student-type sheet. Every field is optional, «تخطي», back or a tap outside all
 * close it, and it asks only once by itself.
 */
public final class ProfileSheet {

    private ProfileSheet() {
    }

    public static AlertDialog show(final Activity activity) {
        final Prefs prefs = new Prefs(activity);

        final View box = activity.getLayoutInflater().inflate(R.layout.dialog_profile, null);
        final EditText name = box.findViewById(R.id.profile_name_input);
        name.setText(prefs.profileName());

        final TextView typeValue = box.findViewById(R.id.profile_study_value);
        final String[] labels = activity.getResources().getStringArray(R.array.student_types);
        final int[] picked = {prefs.studentType() >= 0 && prefs.studentType() < labels.length
                ? prefs.studentType() : 0};
        typeValue.setText(labels[picked[0]]);
        box.findViewById(R.id.profile_study_row).setOnClickListener(v ->
                new AlertDialog.Builder(activity)
                        .setTitle(R.string.profile_type)
                        .setItems(labels, (list, which) -> {
                            picked[0] = which;
                            typeValue.setText(labels[which]);
                        })
                        .show());

        // The same buttons as every other screen: one filled, one outlined, side by side.
        LinearLayout footer = new LinearLayout(activity);
        footer.setOrientation(LinearLayout.HORIZONTAL);
        int gap = Ui.dp(activity, 10);
        footer.setPadding(0, Ui.dp(activity, 16), 0, 0);

        final AppButton ok = Ui.primary(activity, R.string.ok, R.drawable.ic_check);
        final AppButton skip = Ui.secondary(activity, R.string.profile_skip, 0);
        LinearLayout.LayoutParams okParams = new LinearLayout.LayoutParams(0, Ui.dp(activity, 52), 1f);
        okParams.setMarginEnd(gap);
        footer.addView(ok, okParams);
        footer.addView(skip, new LinearLayout.LayoutParams(0, Ui.dp(activity, 52), 1f));
        ((LinearLayout) box).addView(footer);

        AlertDialog dialog = new AlertDialog.Builder(activity)
                .setTitle(R.string.settings_profile)
                .setView(box)
                .setCancelable(true)
                .create();
        ok.setOnClickListener(v -> {
            prefs.setProfileName(name.getText().toString());
            prefs.setStudentType(picked[0]);
            dialog.dismiss();
        });
        skip.setOnClickListener(v -> dialog.dismiss());
        dialog.setCanceledOnTouchOutside(true);
        // Marked only after the sheet is really on screen and closed, so a crash or a race
        // can never swallow the one-time question.
        dialog.setOnDismissListener(d -> prefs.setProfileAsked(true));
        dialog.show();
        if (dialog.getWindow() != null) {
            // Light enough that the screen behind still reads as the app, not as a broken page.
            dialog.getWindow().setDimAmount(0.25f);
        }
        return dialog;
    }
}
