package com.studamic.app.ui;

import android.content.Context;

import androidx.appcompat.app.AlertDialog;

import com.studamic.app.R;

/**
 * The questions asked before anything that cannot be taken back: removing someone, handing the
 * group over, changing the join code and ending the group. Each one runs its action only when the
 * person says yes, and the settings screen and a member's profile ask in the same words.
 */
public final class GroupOwnerActions {

    private GroupOwnerActions() {
    }

    /** «تشيل فلان من المجموعة؟» — nothing happens unless he says yes. */
    public static AlertDialog confirmRemove(Context ctx, String memberName, final Runnable onYes) {
        return new AlertDialog.Builder(ctx)
                .setTitle(ctx.getString(R.string.groups_settings_remove_title, memberName))
                .setMessage(R.string.groups_settings_remove_body)
                .setPositiveButton(R.string.groups_settings_remove, (d, w) -> onYes.run())
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    /** «تبقى فلان مالك المجموعة؟» — nothing happens unless he says yes. */
    public static AlertDialog confirmTransfer(Context ctx, String memberName, final Runnable onYes) {
        return new AlertDialog.Builder(ctx)
                .setTitle(ctx.getString(R.string.groups_settings_transfer_title, memberName))
                .setMessage(R.string.groups_settings_transfer_body)
                .setPositiveButton(R.string.groups_settings_transfer, (d, w) -> onYes.run())
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    /** A new join code closes the door on the old one, so it is asked about first. */
    public static AlertDialog confirmNewCode(Context ctx, final Runnable onYes) {
        return new AlertDialog.Builder(ctx)
                .setTitle(R.string.groups_settings_code_confirm_title)
                .setMessage(R.string.groups_settings_code_confirm_body)
                .setPositiveButton(R.string.groups_settings_new_code, (d, w) -> onYes.run())
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    /** Ending the group takes everyone's ranking with it. */
    public static AlertDialog confirmDelete(Context ctx, String groupName, final Runnable onYes) {
        return new AlertDialog.Builder(ctx)
                .setTitle(ctx.getString(R.string.groups_settings_delete_title, groupName))
                .setMessage(R.string.groups_settings_delete_body)
                .setPositiveButton(R.string.groups_settings_delete_ok, (d, w) -> onYes.run())
                .setNegativeButton(R.string.cancel, null)
                .show();
    }
}
