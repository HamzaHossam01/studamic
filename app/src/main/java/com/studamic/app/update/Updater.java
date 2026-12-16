package com.studamic.app.update;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;

import androidx.appcompat.app.AlertDialog;
import androidx.core.content.FileProvider;

import com.studamic.app.BuildConfig;
import com.studamic.app.R;
import com.studamic.app.ui.Tok;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.view.ViewGroup;
import com.studamic.app.ui.AppButton;
import com.studamic.app.ui.Ui;
import com.studamic.app.data.Prefs;
import com.studamic.app.util.AppLocale;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/**
 * Looks at the latest release on GitHub and, only after the person agrees, downloads the APK
 * and hands it to the system installer. Nothing is downloaded or installed on its own.
 */
public final class Updater {

    private static final String REPO = "HamzaHossam01/studamic";
    private static final String APP_NAME = "studamic";
    private static final String LATEST =
            "https://api.github.com/repos/" + REPO + "/releases/latest";
    private static final long QUIET_INTERVAL_MS = 12L * 60L * 60L * 1000L;

    private Updater() {
    }

    public static final class Update {
        /** The build number from the asset label `versionCode=NN`, or 0 when the release states none. */
        public final int versionCode;
        /** The release tag, e.g. `v1.0.3`. This is what identifies the release, whatever its files are called. */
        public final String tag;
        public final String apkUrl;
        public final String notes;
        /** The asset's real size in bytes, as GitHub reports it. 0 when the release did not say. */
        public final long size;
        /** When the file was put on the release. A re-upload under the same name moves it. */
        public final long updatedAt;
        /** The file's sha256 as GitHub reports it, or null when the release did not say. */
        public final String sha256;

        Update(int versionCode, String tag, String apkUrl, String notes, long size,
               long updatedAt, String sha256) {
            this.versionCode = versionCode;
            this.tag = tag == null ? "" : tag;
            this.apkUrl = apkUrl;
            this.notes = notes == null ? "" : notes;
            this.size = size;
            this.updatedAt = updatedAt;
            this.sha256 = sha256;
        }
    }

    /** The background check: at most every twelve hours, and silent when there is nothing new. */
    public static void checkQuietly(Activity activity) {
        if (activity == null) {
            return;
        }
        final Context ctx = activity.getApplicationContext();
        Prefs prefs = new Prefs(ctx);
        long last = prefs.updateCheckedAt();
        if (System.currentTimeMillis() - last < QUIET_INTERVAL_MS) {
            return;
        }
        prefs.setUpdateCheckedAt(System.currentTimeMillis());
        new Thread(() -> {
            Update update = fetch();
            if (update == null) {
                return;
            }
            if (!shouldOffer(update, BuildConfig.VERSION_CODE, BuildConfig.VERSION_NAME,
                    installedAt(ctx), installedSha256(ctx), new Prefs(ctx).updateSkipped())) {
                return;
            }
            activity.runOnUiThread(() -> {
                if (!activity.isFinishing() && !activity.isDestroyed()) {
                    try {
                        prompt(activity, update);
                    } catch (Throwable ignored) {
                        // an update prompt must never be the reason a session ends
                    }
                }
            });
        }).start();
    }

    /** The «check for updates» row in Settings: answers either way, so the person is not left guessing. */
    public static void checkNow(Activity activity) {
        if (activity == null) {
            return;
        }
        final Context ctx = activity.getApplicationContext();
        new Prefs(ctx).setUpdateCheckedAt(System.currentTimeMillis());
        android.widget.Toast.makeText(activity, R.string.update_checking,
                android.widget.Toast.LENGTH_SHORT).show();
        new Thread(() -> {
            Update update = fetch();
            activity.runOnUiThread(() -> {
                if (activity.isFinishing() || activity.isDestroyed()) {
                    return;
                }
                try {
                    if (update == null) {
                        android.widget.Toast.makeText(activity, R.string.update_failed,
                                android.widget.Toast.LENGTH_LONG).show();
                    } else if (!shouldOffer(update, BuildConfig.VERSION_CODE, BuildConfig.VERSION_NAME,
                            installedAt(activity), installedSha256(activity),
                            new Prefs(activity).updateSkipped())) {
                        // the same build is not an update, whatever the release advertises
                        android.widget.Toast.makeText(activity, R.string.update_latest,
                                android.widget.Toast.LENGTH_LONG).show();
                    } else {
                        prompt(activity, update);
                    }
                } catch (Throwable ignored) {
                    // nothing an update check does may reach the person as a failure
                }
            });
        }).start();
    }

    private static Update fetch() {
        HttpURLConnection connection = null;
        try {
            URL url = new URL(LATEST);
            connection = (HttpURLConnection) url.openConnection();
            connection.setConnectTimeout(12000);
            connection.setReadTimeout(12000);
            connection.setRequestProperty("Accept", "application/vnd.github+json");
            connection.setRequestProperty("User-Agent", "Studamic");
            if (connection.getResponseCode() != 200) {
                return null;
            }
            StringBuilder body = new StringBuilder();
            try (InputStream in = connection.getInputStream()) {
                byte[] buffer = new byte[8192];
                int read;
                while ((read = in.read(buffer)) > 0) {
                    body.append(new String(buffer, 0, read, "UTF-8"));
                }
            }
            return parse(body.toString());
        } catch (Throwable ignored) {
            return null;
        } finally {
            if (connection != null) {
                connection.disconnect();
            }
        }
    }

    /**
     * Reads one release. Which version it is comes from the tag (v1.0.3) and, when the release
     * states one, the build number in the asset label. The APK's file name is never required to
     * be a fixed string: a release can carry the same file under several names.
     */
    static Update parse(String body) {
        try {
            JSONObject json = new JSONObject(body);
            if (json.optBoolean("draft") || json.optBoolean("prerelease")) {
                return null;
            }
            String tag = json.optString("tag_name", "");
            if (version(tag) == null) {
                return null;
            }
            JSONObject asset = pickApk(json.optJSONArray("assets"));
            if (asset == null) {
                return null;
            }
            String download = asset.optString("browser_download_url", "");
            if (!isReleaseUrl(download, tag)) {
                return null;
            }
            long size = asset.optLong("size", 0L);
            if (size <= 0L) {
                return null;
            }
            String digest = asset.optString("digest", "");
            String sha = digest.toLowerCase(java.util.Locale.US).startsWith("sha256:")
                    && digest.length() == "sha256:".length() + 64
                    ? digest.substring("sha256:".length()).toLowerCase(java.util.Locale.US) : null;
            return new Update(versionCodeLabel(asset.optString("label", "")), tag, download,
                    json.optString("body", ""), size, time(asset.optString("updated_at", "")), sha);
        } catch (Throwable ignored) {
            return null;
        }
    }

    /** The APK in a release, whatever it is called: any `.apk` asset, preferring one named after the app. */
    static JSONObject pickApk(JSONArray assets) {
        if (assets == null) {
            return null;
        }
        JSONObject best = null;
        boolean bestNamed = false;
        for (int i = 0; i < assets.length(); i++) {
            JSONObject asset = assets.optJSONObject(i);
            if (asset == null || !"uploaded".equals(asset.optString("state", ""))) {
                continue;
            }
            String name = asset.optString("name", "");
            if (!isApkAsset(name)) {
                continue;
            }
            boolean named = name.toLowerCase(java.util.Locale.US).startsWith(APP_NAME);
            if (best == null || (named && !bestNamed)) {
                best = asset;
                bestNamed = named;
            }
        }
        return best;
    }

    /** The download has to be this repo's own release file, whatever the asset is called. */
    static boolean isReleaseUrl(String url, String tag) {
        if (url == null || tag == null || tag.isEmpty()) {
            return false;
        }
        try {
            java.net.URI parsed = new java.net.URI(url);
            String path = parsed.getPath();
            return "https".equals(parsed.getScheme())
                    && "github.com".equals(parsed.getHost())
                    && path != null
                    && path.startsWith("/" + REPO + "/releases/download/" + tag + "/");
        } catch (Throwable ignored) {
            return false;
        }
    }

    /** The three numbers of a `vX.Y.Z` tag or a version name, or null when there are none. */
    static int[] version(String text) {
        if (text == null) {
            return null;
        }
        java.util.regex.Matcher match = java.util.regex.Pattern
                .compile("^v?(\\d+)\\.(\\d+)\\.(\\d+)", java.util.regex.Pattern.CASE_INSENSITIVE)
                .matcher(text.trim());
        if (!match.find()) {
            return null;
        }
        try {
            return new int[]{Integer.parseInt(match.group(1)),
                    Integer.parseInt(match.group(2)), Integer.parseInt(match.group(3))};
        } catch (NumberFormatException e) {
            return null;
        }
    }

    static int compare(int[] a, int[] b) {
        for (int i = 0; i < 3; i++) {
            if (a[i] != b[i]) {
                return a[i] < b[i] ? -1 : 1;
            }
        }
        return 0;
    }

    /**
     * A release is newer when the build number it states is above this build, or, when it states
     * no build number, when its tag is above this build's version name.
     */
    static boolean isNewer(Update update, int localCode, String localName, long localUpdatedAt,
                           String localSha256) {
        if (update == null) {
            return false;
        }
        // نفس الملف اللي على الموبايل: مفيش حاجة تتعرض، حتى لو الريليز نفسه اتعدل.
        if (update.sha256 != null && localSha256 != null && update.sha256.equals(localSha256)) {
            return false;
        }
        if (update.versionCode > 0 && update.versionCode > localCode) {
            return true;
        }
        int[] remote = version(update.tag);
        int[] local = version(localName);
        if (remote != null && local != null && compare(remote, local) > 0) {
            return true;
        }
        // رفعة جديدة على نفس الريليز: الملف أحدث من النسخة المتثبتة.
        return update.updatedAt > 0L && update.updatedAt > localUpdatedAt;
    }

    /** `2026-12-16T20:29:00Z` -> epoch millis, or 0 when the release did not say. */
    static long time(String text) {
        if (text == null || text.isEmpty()) {
            return 0L;
        }
        java.text.SimpleDateFormat format =
                new java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", java.util.Locale.US);
        format.setTimeZone(java.util.TimeZone.getTimeZone("UTC"));
        try {
            return format.parse(text).getTime();
        } catch (Exception ignored) {
            return 0L;
        }
    }

    /** When the copy on this phone was installed. */
    static long installedAt(Context ctx) {
        try {
            return ctx.getPackageManager().getPackageInfo(ctx.getPackageName(), 0).lastUpdateTime;
        } catch (Throwable ignored) {
            return 0L;
        }
    }

    /** The sha256 of the APK installed right now, so the same file is never offered twice. */
    static String installedSha256(Context ctx) {
        try {
            java.io.File apk = new java.io.File(ctx.getApplicationInfo().sourceDir);
            java.security.MessageDigest digest = java.security.MessageDigest.getInstance("SHA-256");
            try (InputStream in = new java.io.FileInputStream(apk)) {
                byte[] buffer = new byte[65536];
                int read;
                while ((read = in.read(buffer)) > 0) {
                    digest.update(buffer, 0, read);
                }
            }
            byte[] bytes = digest.digest();
            StringBuilder text = new StringBuilder(bytes.length * 2);
            for (byte value : bytes) {
                text.append(String.format(java.util.Locale.US, "%02x", value));
            }
            return text.toString();
        } catch (Throwable ignored) {
            return null;
        }
    }

    /**
     * Only a file that ends in .apk can be installed. A release can also carry a source archive,
     * and handing one of those to the installer fails on the phone, so it never counts.
     */
    static boolean isApkAsset(String name) {
        return name != null && name.toLowerCase(java.util.Locale.US).endsWith(".apk");
    }

    /** One place decides whether a prompt is owed: newer than this build, and not already skipped. */
    static boolean shouldOffer(Update update, int localCode, String localName, long localUpdatedAt,
                               String localSha256, String skippedTag) {
        if (!isNewer(update, localCode, localName, localUpdatedAt, localSha256)) {
            return false;
        }
        return skippedTag == null || !skippedTag.equals(update.tag);
    }

    static boolean isNewer(int candidate, int current) {
        // strictly newer: the same build number is not an update, and neither is an older one
        return candidate > 0 && candidate > current;
    }

    /** Reads `versionCode=NN` out of an asset label. Anything else means «no number», which is 0. */
    static int versionCodeLabel(String label) {
        if (label == null) {
            return 0;
        }
        String text = label.toLowerCase(java.util.Locale.ROOT).replace(" ", "");
        int at = text.indexOf("versioncode=");
        if (at < 0) {
            return 0;
        }
        int start = at + "versioncode=".length();
        int end = start;
        while (end < text.length() && Character.isDigit(text.charAt(end))) {
            end++;
        }
        if (end == start) {
            return 0;
        }
        try {
            return Integer.parseInt(text.substring(start, end));
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private static void prompt(Activity activity, Update update) {
        // the activity's own context already carries the app theme and the chosen language;
        // wrapping it again dropped the theme the button's colours come from
        android.content.Context ctx = activity;
        int pad = dp(ctx, 22);
        LinearLayout box = new LinearLayout(ctx);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(pad, pad, pad, dp(ctx, 16));

        TextView title = new TextView(ctx);
        title.setText(activity.getString(R.string.update_title));
        title.setTextSize(17f);
        title.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        title.setTextColor(Tok.color(R.attr.tok_ink_primary));
        box.addView(title);

        TextView body = new TextView(ctx);
        body.setText(R.string.update_body);
        body.setTextSize(14f);
        body.setTextColor(Tok.color(R.attr.tok_ink_label));
        body.setPadding(0, dp(ctx, 8), 0, 0);
        box.addView(body);

        if (update.size > 0) {
            TextView sizeLine = new TextView(ctx);
            sizeLine.setText(activity.getString(R.string.update_size, megabytes(update.size)));
            sizeLine.setTextSize(13f);
            sizeLine.setTextColor(Tok.color(R.attr.tok_signal_ink));
            sizeLine.setPadding(0, dp(ctx, 6), 0, 0);
            box.addView(sizeLine);
        }

        // Real buttons, at the start of the line, the same gap between them.
        LinearLayout actions = new LinearLayout(ctx);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        actions.setGravity(android.view.Gravity.START);
        actions.setPadding(0, dp(ctx, 18), 0, 0);
        AppButton download = Ui.primary(ctx, R.string.update_download, 0);
        AppButton later = Ui.secondary(ctx, R.string.update_later, 0);
        LinearLayout.LayoutParams downloadParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        LinearLayout.LayoutParams laterParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        laterParams.setMarginStart(dp(ctx, 10));
        actions.addView(download, downloadParams);
        actions.addView(later, laterParams);
        box.addView(actions);

        AlertDialog dialog = new AlertDialog.Builder(activity).setView(box).create();
        download.setOnClickListener(v -> {
            dialog.dismiss();
            download(activity, update);
        });
        later.setOnClickListener(v -> {
            new Prefs(activity.getApplicationContext()).setUpdateSkipped(update.tag);
            dialog.dismiss();
        });
        dialog.show();
    }

    private static int dp(android.content.Context context, int value) {
        return Math.round(value * context.getResources().getDisplayMetrics().density);
    }

    /** The folder under Downloads where the update file is kept, so he can find it himself. */
    static final String UPDATE_FOLDER = "Studamic Space Updates";

    /**
     * One decimal place, in the app's own digits. A megabyte here is a million bytes, the same
     * number the download shows, so a 9,615,735 byte file reads 9.6.
     */
    static String megabytes(long bytes) {
        java.text.NumberFormat format =
                java.text.NumberFormat.getNumberInstance(com.studamic.app.ui.Fmt.locale());
        format.setMinimumFractionDigits(1);
        format.setMaximumFractionDigits(1);
        return format.format(bytes / 1000000.0);
    }

    private static void download(Activity activity, Update update) {
        final Context ctx = activity.getApplicationContext();

        // A small dialog with the real numbers: how much is done and how much in total.
        LinearLayout progressBox = new LinearLayout(AppLocale.wrap(activity));
        progressBox.setOrientation(LinearLayout.VERTICAL);
        int boxPad = dp(ctx, 20);
        progressBox.setPadding(boxPad, boxPad, boxPad, dp(ctx, 16));
        final TextView progressText = new TextView(AppLocale.wrap(activity));
        progressText.setText(activity.getString(R.string.update_progress,
                megabytes(0), megabytes(update.size)));
        progressText.setTextSize(14f);
        progressText.setTextColor(Tok.color(R.attr.tok_ink_primary));
        progressBox.addView(progressText);
        final android.widget.ProgressBar bar = new android.widget.ProgressBar(
                AppLocale.wrap(activity), null, android.R.attr.progressBarStyleHorizontal);
        bar.setMax(1000);
        LinearLayout.LayoutParams barParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(ctx, 6));
        barParams.topMargin = dp(ctx, 12);
        progressBox.addView(bar, barParams);
        final AlertDialog progressDialog = new AlertDialog.Builder(activity)
                .setView(progressBox)
                .setCancelable(false)
                .create();
        progressDialog.show();
        new Thread(() -> {
            Uri saved = null;
            File savedFile = null;
            try {
                HttpURLConnection connection = (HttpURLConnection) new URL(update.apkUrl).openConnection();
                connection.setConnectTimeout(15000);
                connection.setReadTimeout(30000);
                connection.setInstanceFollowRedirects(true);
                connection.setRequestProperty("User-Agent", "Studamic");
                final long total = update.size > 0 ? update.size : connection.getContentLengthLong();
                try (InputStream in = connection.getInputStream()) {
                    Saved result = saveApk(ctx, in, "Studamic-" + update.tag.replaceFirst("^v", "") + ".apk",
                            total, (done, all) -> activity.runOnUiThread(() -> {
                                if (activity.isFinishing() || activity.isDestroyed()) {
                                    return;
                                }
                                bar.setProgress(all > 0
                                        ? (int) Math.min(1000, done * 1000 / all) : 0);
                                progressText.setText(activity.getString(R.string.update_progress,
                                        megabytes(done), megabytes(all)));
                            }));
                    saved = result.uri;
                    savedFile = result.file;
                } finally {
                    connection.disconnect();
                }
            } catch (Throwable ignored) {
                saved = null;
            }
            final Uri uri = saved;
            final File file = savedFile;
            activity.runOnUiThread(() -> {
                if (progressDialog.isShowing()) {
                    progressDialog.dismiss();
                }
                if (activity.isFinishing() || activity.isDestroyed()) {
                    return;
                }
                if (uri == null) {
                    android.widget.Toast.makeText(activity, R.string.update_download_failed,
                            android.widget.Toast.LENGTH_LONG).show();
                    return;
                }
                if (file != null && !archiveIsNewer(activity, file)) {
                    android.widget.Toast.makeText(activity, R.string.update_not_newer,
                            android.widget.Toast.LENGTH_LONG).show();
                    return;
                }
                // Say where it landed, then go straight on to installing.
                android.widget.Toast.makeText(activity, R.string.update_saved_where,
                        android.widget.Toast.LENGTH_LONG).show();
                install(activity, uri);
            });
        }).start();
    }

    /** What one saved download produced: the shareable address and, on older phones, the file. */
    private static final class Saved {
        final Uri uri;
        final File file;

        Saved(Uri uri, File file) {
            this.uri = uri;
            this.file = file;
        }
    }

    /**
     * Saves the downloaded APK in Downloads/Studamic Space Updates and removes the older APKs
     * from that folder, so only the newest update is ever there.
     */
    /** Told how many bytes are written so far, so the dialog can show real progress. */
    interface Progress {
        void at(long done, long total);
    }

    private static Saved saveApk(Context ctx, InputStream in, String fileName,
                                 long total, Progress progress) throws java.io.IOException {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            android.content.ContentResolver resolver = ctx.getContentResolver();
            android.content.ContentValues values = new android.content.ContentValues();
            values.put(android.provider.MediaStore.MediaColumns.DISPLAY_NAME, fileName);
            values.put(android.provider.MediaStore.MediaColumns.MIME_TYPE, APK_MIME);
            values.put(android.provider.MediaStore.MediaColumns.RELATIVE_PATH,
                    android.os.Environment.DIRECTORY_DOWNLOADS + "/" + UPDATE_FOLDER);
            values.put(android.provider.MediaStore.MediaColumns.IS_PENDING, 1);
            Uri uri = resolver.insert(android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI, values);
            if (uri == null) {
                throw new java.io.IOException("no-downloads-uri");
            }
            try (java.io.OutputStream out = resolver.openOutputStream(uri)) {
                if (out == null) {
                    throw new java.io.IOException("no-stream");
                }
                copy(in, out, total, progress);
            }
            android.content.ContentValues done = new android.content.ContentValues();
            done.put(android.provider.MediaStore.MediaColumns.IS_PENDING, 0);
            resolver.update(uri, done, null, null);
            deleteOlderDownloads(ctx, fileName);
            return new Saved(uri, null);
        }
        // Android 7 to 9: the app's own Downloads folder, which needs no permission at all.
        File dir = new File(ctx.getExternalFilesDir(android.os.Environment.DIRECTORY_DOWNLOADS),
                UPDATE_FOLDER);
        if (!dir.exists() && !dir.mkdirs()) {
            throw new java.io.IOException("no-dir");
        }
        File file = new File(dir, fileName);
        try (java.io.OutputStream out = new java.io.FileOutputStream(file)) {
            copy(in, out, total, progress);
        }
        deleteOlderDownloads(ctx, fileName);
        return new Saved(androidx.core.content.FileProvider.getUriForFile(ctx,
                ctx.getPackageName() + ".fileprovider", file), file);
    }

    private static void copy(InputStream in, java.io.OutputStream out, long total,
                             Progress progress) throws java.io.IOException {
        byte[] buffer = new byte[16384];
        int read;
        long done = 0L;
        long last = 0L;
        while ((read = in.read(buffer)) > 0) {
            out.write(buffer, 0, read);
            done += read;
            if (done - last > 262144L) {
                last = done;
                if (progress != null) {
                    progress.at(done, total);
                }
            }
        }
        if (progress != null) {
            progress.at(done, total);
        }
    }

    /** Only the newest update stays: every other APK in the folder goes. */
    private static void deleteOlderDownloads(Context ctx, String keep) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                android.content.ContentResolver resolver = ctx.getContentResolver();
                String where = android.provider.MediaStore.MediaColumns.RELATIVE_PATH + "=?";
                String[] args = {android.os.Environment.DIRECTORY_DOWNLOADS + "/" + UPDATE_FOLDER + "/"};
                try (android.database.Cursor cursor = resolver.query(
                        android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                        new String[]{android.provider.MediaStore.MediaColumns._ID,
                                android.provider.MediaStore.MediaColumns.DISPLAY_NAME},
                        where, args, null)) {
                    if (cursor == null) {
                        return;
                    }
                    while (cursor.moveToNext()) {
                        String name = cursor.getString(1);
                        if (name == null || name.equals(keep) || !isApkAsset(name)) {
                            continue;
                        }
                        Uri other = android.content.ContentUris.withAppendedId(
                                android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                                cursor.getLong(0));
                        resolver.delete(other, null, null);
                    }
                }
                return;
            }
            File dir = new File(ctx.getExternalFilesDir(android.os.Environment.DIRECTORY_DOWNLOADS),
                    UPDATE_FOLDER);
            File[] files = dir.listFiles();
            if (files == null) {
                return;
            }
            for (File file : files) {
                if (file.isFile() && isApkAsset(file.getName()) && !file.getName().equals(keep)) {
                    //noinspection ResultOfMethodCallIgnored
                    file.delete();
                }
            }
        } catch (Throwable ignored) {
            // tidying up is never worth failing the download for
        }
    }

    /**
     * A downloaded file is installed only when it is the same build or newer — never older.
     * The same build counts only when the bytes are not the ones already on the phone, which is
     * what a fix re-uploaded under the same version looks like.
     */
    static boolean acceptsDownload(int downloadedCode, int installedCode, boolean sameFile) {
        if (downloadedCode < installedCode) {
            return false;
        }
        if (downloadedCode == installedCode) {
            return !sameFile;
        }
        return true;
    }

    /** Reads the version code inside the downloaded file, so a stale asset can never replace a newer app. */
    private static boolean archiveIsNewer(Context ctx, File apk) {
        try {
            int flags = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P
                    ? PackageManager.GET_SIGNING_CERTIFICATES : PackageManager.GET_SIGNATURES;
            PackageInfo info = ctx.getPackageManager().getPackageArchiveInfo(apk.getAbsolutePath(), flags);
            if (info == null) {
                return false;
            }
            long code = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P
                    ? info.getLongVersionCode() : info.versionCode;
            if (!acceptsDownload((int) code, BuildConfig.VERSION_CODE, false)) {
                return false;
            }
            PackageInfo installed = ctx.getPackageManager()
                    .getPackageInfo(ctx.getPackageName(), flags);
            return sameSigners(info, installed);
        } catch (Throwable ignored) {
            return false;
        }
    }

    /** The downloaded file has to be signed by the same key as the copy already on the phone. */
    private static boolean sameSigners(PackageInfo candidate, PackageInfo installed) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            android.content.pm.SigningInfo a = candidate.signingInfo;
            android.content.pm.SigningInfo b = installed.signingInfo;
            if (a == null || b == null) {
                return false;
            }
            return java.util.Arrays.equals(a.getApkContentsSigners(), b.getApkContentsSigners());
        }
        return java.util.Arrays.equals(candidate.signatures, installed.signatures);
    }

    private static final String APK_MIME = "application/vnd.android.package-archive";

    /**
     * Opens the system installer for the downloaded file. When the phone still needs permission
     * for installing from this app, it asks once and remembers the file, so coming back from that
     * screen goes straight into the installer instead of asking him to tap again.
     */
    private static void install(Activity activity, Uri apk) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                && !activity.getPackageManager().canRequestPackageInstalls()) {
            new Prefs(activity.getApplicationContext()).setPendingInstall(apk.toString());
            new AlertDialog.Builder(activity)
                    .setTitle(R.string.update_install_title)
                    .setMessage(R.string.update_install_permission)
                    .setPositiveButton(R.string.update_install_open, (d, w) -> {
                        try {
                            activity.startActivity(new Intent(
                                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                                    Uri.parse("package:" + activity.getPackageName())));
                        } catch (Throwable ignored) {
                            openInstaller(activity, apk);
                        }
                    })
                    .setNegativeButton(R.string.update_later, (d, w) -> d.dismiss())
                    .show();
            return;
        }
        openInstaller(activity, apk);
    }

    /** Called when the app comes back to the front: continue an install the person already allowed. */
    public static void resumePending(Activity activity) {
        if (activity == null) {
            return;
        }
        String pending = new Prefs(activity.getApplicationContext()).pendingInstall();
        if (pending.isEmpty()) {
            return;
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                && !activity.getPackageManager().canRequestPackageInstalls()) {
            // still not allowed: keep the file ready and say nothing until he allows it
            return;
        }
        new Prefs(activity.getApplicationContext()).setPendingInstall("");
        openInstaller(activity, Uri.parse(pending));
    }

    /** The one place that hands the file to the system installer, with a real message if it cannot. */
    private static void openInstaller(Activity activity, Uri apk) {
        Intent intent = new Intent(Intent.ACTION_VIEW);
        intent.setDataAndType(apk, APK_MIME);
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        try {
            if (intent.resolveActivity(activity.getPackageManager()) == null) {
                askRetry(activity, apk);
                return;
            }
            activity.startActivity(intent);
        } catch (Throwable ignored) {
            askRetry(activity, apk);
        }
    }

    /** Nothing silent: say the file is there, and give him a way to try again. */
    private static void askRetry(Activity activity, Uri apk) {
        new AlertDialog.Builder(activity)
                .setTitle(R.string.update_install_failed_title)
                .setMessage(R.string.update_install_failed_body)
                .setPositiveButton(R.string.update_install_retry, (d, w) -> openInstaller(activity, apk))
                .setNegativeButton(R.string.update_later, (d, w) -> d.dismiss())
                .show();
    }

    /** The dialog text, resolved in the app language rather than the phone language. */
    static String text(Context context, int res) {
        return AppLocale.wrap(context).getString(res);
    }
}
