package com.studamic.app.ui;

import android.app.Activity;
import android.content.Intent;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;
import androidx.core.content.ContextCompat;

import com.studamic.app.MainActivity;
import com.studamic.app.R;
import com.studamic.app.ui.Tok;
import com.studamic.app.cloud.Cloud;
import com.studamic.app.cloud.Names;
import com.studamic.app.data.Prefs;

/**
 * The name and student-type sheet. The name is the one the account carries: it is bound to the
 * signed-in account and it is the name friends see and invitations use, so there is no second
 * name anywhere. Without an account there is no name and no type to set.
 */
public final class ProfileSheet {

    private ProfileSheet() {
    }

    public static AlertDialog show(final Activity activity) {
        final Prefs prefs = new Prefs(activity);
        final boolean signedIn = Cloud.signedIn();

        final View box = activity.getLayoutInflater().inflate(R.layout.dialog_profile, null);
        final EditText name = box.findViewById(R.id.profile_name_input);
        name.setText(prefs.profileName());
        final TextView note = box.findViewById(R.id.profile_note);

        final TextView typeValue = box.findViewById(R.id.profile_study_value);
        final String[] labels = activity.getResources().getStringArray(R.array.student_types);
        final int[] picked = {prefs.studentType() >= 0 && prefs.studentType() < labels.length
                ? prefs.studentType() : 0};
        typeValue.setText(labels[picked[0]]);
        final View typeRow = box.findViewById(R.id.profile_study_row);

        // The same buttons as every other screen: one filled, one outlined, side by side.
        LinearLayout footer = new LinearLayout(activity);
        footer.setOrientation(LinearLayout.HORIZONTAL);
        int gap = Ui.dp(activity, 10);
        footer.setPadding(0, Ui.dp(activity, 16), 0, 0);

        final AlertDialog[] holder = new AlertDialog[1];

        if (!signedIn) {
            // No account, no name: the fields stay shut and the way to the account is one tap.
            name.setEnabled(false);
            name.setTextColor(Tok.color(R.attr.tok_ink_label));
            typeRow.setEnabled(false);
            note.setText(R.string.profile_need_account);
            AppButton signIn = Ui.primary(activity, R.string.profile_open_account, 0);
            AppButton later = Ui.secondary(activity, R.string.profile_skip, 0);
            later.setQuiet();
            // The sign-in words are long in English, so the primary button gets the wider share.
            LinearLayout.LayoutParams signInParams =
                    new LinearLayout.LayoutParams(0, Ui.dp(activity, 52), 1.5f);
            signInParams.setMarginEnd(gap);
            footer.addView(signIn, signInParams);
            footer.addView(later, new LinearLayout.LayoutParams(0, Ui.dp(activity, 52), 1f));
            ((LinearLayout) box).addView(footer);

            AlertDialog dialog = new AlertDialog.Builder(activity)
                    .setTitle(R.string.settings_profile)
                    .setView(box)
                    .setCancelable(true)
                    .create();
            holder[0] = dialog;
            signIn.setOnClickListener(v -> {
                dialog.dismiss();
                if (activity instanceof MainActivity) {
                    ((MainActivity) activity).openGroupsTab();
                }
            });
            later.setOnClickListener(v -> dialog.dismiss());
            dialog.setCanceledOnTouchOutside(true);
            dialog.setOnDismissListener(d -> prefs.setProfileAsked(true));
            dialog.show();
            if (dialog.getWindow() != null) {
                dialog.getWindow().setDimAmount(0.25f);
            }
            return dialog;
        }

        note.setText(R.string.profile_bound_note);
        typeRow.setOnClickListener(v -> new AlertDialog.Builder(activity)
                .setTitle(R.string.profile_type)
                .setItems(labels, (list, which) -> {
                    picked[0] = which;
                    typeValue.setText(labels[which]);
                })
                .show());

        final AppButton ok = Ui.primary(activity, R.string.ok, R.drawable.ic_check);
        final AppButton skip = Ui.secondary(activity, R.string.profile_skip, 0);
        skip.setQuiet();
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
        holder[0] = dialog;
        ok.setOnClickListener(v -> {
            final String typed = name.getText().toString().trim();
            // The focus type has to mean something: choosing it turns strict focus on and
            // opens the list of apps to keep away, instead of only renaming him.
            final boolean becameFocus = picked[0] == 2 && prefs.studentType() != 2;
            prefs.setStudentType(picked[0]);
            if (becameFocus) {
                prefs.setStrictFocus(true);
            }
            if (typed.isEmpty()) {
                note.setText(R.string.profile_name_needed);
                return;
            }
            if (!Names.valid(typed)) {
                note.setText(R.string.profile_name_invalid);
                return;
            }
            if (Names.hasBadWord(typed)) {
                note.setText(R.string.profile_name_rude);
                return;
            }
            ok.setEnabled(false);
            Names.claim(typed).addOnSuccessListener(bound -> {
                prefs.setProfileName(typed);
                prefs.setBoundName(bound);
                prefs.setProfileAsked(true);
                Cloud.pushProfile(activity);
                dialog.dismiss();
                if (becameFocus) {
                    Intent pick = new Intent(activity, com.studamic.app.InstalledAppsActivity.class);
                    pick.putExtra(com.studamic.app.InstalledAppsActivity.EXTRA_MODE,
                            com.studamic.app.InstalledAppsActivity.MODE_BLOCK);
                    activity.startActivity(pick);
                }
            }).addOnFailureListener(e -> {
                ok.setEnabled(true);
                String reason = e.getMessage() == null ? "" : e.getMessage();
                note.setText("taken".equals(reason) ? R.string.profile_name_taken
                        : "rude".equals(reason) ? R.string.profile_name_rude
                        : "reserved".equals(reason) ? R.string.profile_name_reserved
                        : "invalid".equals(reason) ? R.string.profile_name_invalid
                        : R.string.profile_name_failed);
            });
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
