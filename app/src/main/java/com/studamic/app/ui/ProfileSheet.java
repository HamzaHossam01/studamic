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
 * The username and student-type sheet. The name is the one the account carries: it is bound to
 * the signed-in account and it is the name friends see and invitations use, so there is no second
 * name anywhere. Without an account there is no name and no type to set.
 *
 * <p>It is asked at the moment it is needed: straight after signing in, and again the first time
 * the person opens the groups tab. It is never a detour to the settings screen, and it never
 * stands in the way: leaving the field empty picks a free name and carries on.
 */
public final class ProfileSheet {

    /**
     * The sheet on screen for each activity, so a screen that rebuilds cannot stack a second copy
     * of it. Keyed by the activity, so a closed screen never answers for a new one.
     */
    private static final java.util.WeakHashMap<Activity, AlertDialog> OPEN =
            new java.util.WeakHashMap<>();

    private ProfileSheet() {
    }

    public static AlertDialog show(final Activity activity) {
        return show(activity, false, null);
    }

    /**
     * @param required when true there is no way past it and no «later»: the name is needed for
     *                 what the person is about to do.
     * @param after    run once the name is saved, so the action that needed it continues.
     */
    public static AlertDialog show(final Activity activity, final boolean required,
                                   final Runnable after) {
        AlertDialog onScreen = OPEN.get(activity);
        if (onScreen != null && onScreen.isShowing()) {
            return onScreen;
        }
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
                    .setCancelable(!required)
                    .create();
            holder[0] = dialog;
            OPEN.put(activity, dialog);
            signIn.setOnClickListener(v -> {
                dialog.dismiss();
                if (activity instanceof MainActivity) {
                    ((MainActivity) activity).openGroupsTab();
                }
            });
            later.setOnClickListener(v -> dialog.dismiss());
            dialog.setCanceledOnTouchOutside(!required);
            dialog.setOnDismissListener(d -> {
                OPEN.remove(activity);
                prefs.setProfileAsked(true);
            });
            dialog.show();
            if (dialog.getWindow() != null) {
                dialog.getWindow().setDimAmount(0.25f);
            }
            return dialog;
        }

        note.setText(R.string.profile_bound_note);

        // The rules are shown before anything is typed, not after a refusal.
        TextView rules = new TextView(activity);
        rules.setText(R.string.profile_name_rules);
        rules.setTextSize(12f);
        rules.setTextColor(Tok.color(R.attr.tok_ink_label));
        rules.setPadding(Ui.dp(activity, 2), Ui.dp(activity, 6), Ui.dp(activity, 2), 0);
        ((LinearLayout) box).addView(rules, 2);

        // One tap for a name that is free right now, so nobody has to invent one.
        TextView suggest = new TextView(activity);
        suggest.setText(R.string.profile_suggest);
        suggest.setTextAppearance(activity, R.style.S_ShareLink);
        suggest.setPadding(Ui.dp(activity, 2), Ui.dp(activity, 10), Ui.dp(activity, 2),
                Ui.dp(activity, 2));
        suggest.setOnClickListener(v -> {
            suggest.setEnabled(false);
            Names.suggestFree().addOnSuccessListener(candidate -> {
                suggest.setEnabled(true);
                name.setText(candidate);
                name.setSelection(name.getText().length());
                note.setText(R.string.profile_name_free);
            }).addOnFailureListener(e -> suggest.setEnabled(true));
        });
        ((LinearLayout) box).addView(suggest, 3);

        typeRow.setOnClickListener(v -> new AlertDialog.Builder(activity)
                .setTitle(R.string.profile_type)
                .setItems(labels, (list, which) -> {
                    picked[0] = which;
                    typeValue.setText(labels[which]);
                })
                .show());

        final AppButton ok = Ui.primary(activity, R.string.ok, R.drawable.ic_check);
        footer.addView(ok, new LinearLayout.LayoutParams(0, Ui.dp(activity, 52), 1f));
        if (!required) {
            final AppButton skip = Ui.secondary(activity, R.string.profile_skip, 0);
            skip.setQuiet();
            LinearLayout.LayoutParams skipParams =
                    new LinearLayout.LayoutParams(0, Ui.dp(activity, 52), 1f);
            skipParams.setMarginStart(gap);
            footer.addView(skip, skipParams);
            skip.setOnClickListener(v -> holder[0].dismiss());
        }
        ((LinearLayout) box).addView(footer);

        AlertDialog dialog = new AlertDialog.Builder(activity)
                .setTitle(R.string.settings_profile)
                .setView(box)
                .setCancelable(!required)
                .create();
        holder[0] = dialog;
        OPEN.put(activity, dialog);

        // Everything the answer needs, in one place: save the type, then claim the name.
        final Runnable saveType = () -> {
            // The focus type has to mean something: choosing it turns strict focus on and
            // opens the list of apps to keep away, instead of only renaming him.
            final boolean becameFocus = picked[0] == 2 && prefs.studentType() != 2;
            prefs.setStudentType(picked[0]);
            if (becameFocus) {
                prefs.setStrictFocus(true);
                Intent pick = new Intent(activity, com.studamic.app.InstalledAppsActivity.class);
                pick.putExtra(com.studamic.app.InstalledAppsActivity.EXTRA_MODE,
                        com.studamic.app.InstalledAppsActivity.MODE_BLOCK);
                activity.startActivity(pick);
            }
        };

        ok.setOnClickListener(v -> {
            final String typed = name.getText().toString().trim();
            final String saved = prefs.profileName() == null ? "" : prefs.profileName().trim();
            final boolean unchanged = !saved.isEmpty() && typed.equals(saved);

            if (typed.isEmpty()) {
                // Empty is not an error: a free name is picked and the person carries on.
                ok.setEnabled(false);
                Names.suggestFree().addOnSuccessListener(candidate -> {
                    ok.setEnabled(true);
                    name.setText(candidate);
                    claim(activity, prefs, candidate, dialog, after, saveType, note, ok);
                }).addOnFailureListener(e -> {
                    ok.setEnabled(true);
                    note.setText(R.string.profile_name_failed);
                });
                return;
            }
            if (!unchanged) {
                if (!Names.validUsername(typed)) {
                    note.setText(R.string.profile_name_rules);
                    return;
                }
                if (Names.hasBadWord(typed)) {
                    note.setText(R.string.profile_name_rude);
                    return;
                }
            }
            claim(activity, prefs, unchanged ? saved : Names.normalizeUsername(typed),
                    dialog, after, saveType, note, ok);
        });
        dialog.setCanceledOnTouchOutside(!required);
        // Marked only after the sheet is really on screen and closed, so a crash or a race
        // can never swallow the one-time question.
        dialog.setOnDismissListener(d -> {
            OPEN.remove(activity);
            prefs.setProfileAsked(true);
        });
        dialog.show();
        if (dialog.getWindow() != null) {
            // Light enough that the screen behind still reads as the app, not as a broken page.
            dialog.getWindow().setDimAmount(0.25f);
        }
        return dialog;
    }

    /** Binds the name to the account; a taken name says so plainly and stays on the sheet. */
    private static void claim(final Activity activity, final Prefs prefs, final String value,
                              final AlertDialog dialog, final Runnable after,
                              final Runnable saveType, final TextView note, final AppButton ok) {
        ok.setEnabled(false);
        Names.claim(value).addOnSuccessListener(bound -> {
            saveType.run();
            prefs.setProfileName(value);
            prefs.setBoundName(bound);
            prefs.setProfileAsked(true);
            Cloud.pushProfile(activity);
            dialog.dismiss();
            if (after != null) {
                after.run();
            }
        }).addOnFailureListener(e -> {
            ok.setEnabled(true);
            String reason = e.getMessage() == null ? "" : e.getMessage();
            note.setText("taken".equals(reason) ? R.string.profile_name_taken
                    : "rude".equals(reason) ? R.string.profile_name_rude
                    : "reserved".equals(reason) ? R.string.profile_name_reserved
                    : "invalid".equals(reason) ? R.string.profile_name_rules
                    : R.string.profile_name_failed);
        });
    }
}
