# Firestore rules — where they live

The live rules for this project are edited in the **Firebase console** (Firestore → Rules).
There is no rules file in this repo's history, so this folder is not the deployed copy: it holds
the exact block the app's newer owner actions need, to be **merged** into the live rules.

## What the owner's group screen needs

The app now lets a group's owner change every setting the create form asks for, regenerate the
join code, remove a member, hand the group to another member, and delete the group. That is one
block: `owner-actions.rules`.

## How to apply it (manual, one time)

1. Firebase console → Firestore Database → Rules.
2. Paste the contents of `owner-actions.rules` **into** the existing `match /databases/{db}/documents`
   block (do not replace the file, or names, invites, profiles and the boards stop working).
3. Publish.

If the live rules already open `groups` to every signed-in user, the owner's edits work today but
any signed-in user could edit any group. The block closes that: writes to a group are the owner's,
plus the one `memberCount` field that joining and leaving must still change.
