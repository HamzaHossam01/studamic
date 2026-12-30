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

import java.io.EOFException;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.SocketTimeoutException;
import java.net.URL;
import java.security.MessageDigest;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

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
    private static final int DOWNLOAD_ATTEMPTS = 4;
    private static final long MAX_DOWNLOAD_BYTES = 100L * 1024L * 1024L;
    private static final Pattern CONTENT_RANGE = Pattern.compile("^bytes (\\d+)-(\\d+)/(\\d+|\\*)$", Pattern.CASE_INSENSITIVE);

    enum DownloadFailureReason { NETWORK, SERVER, STORAGE, TIMEOUT, INCOMPLETE, INTEGRITY }

    static final class DownloadFailure extends IOException {
        final DownloadFailureReason reason;
        final int statusCode;

        DownloadFailure(DownloadFailureReason reason) {
            this(reason, 0, null);
        }

        DownloadFailure(DownloadFailureReason reason, int statusCode) {
            this(reason, statusCode, null);
        }

        DownloadFailure(DownloadFailureReason reason, Throwable cause) {
            this(reason, 0, cause);
        }

        DownloadFailure(DownloadFailureReason reason, int statusCode, Throwable cause) {
            super("Update download failed: " + reason + (statusCode > 0 ? " (" + statusCode + ")" : ""), cause);
            this.reason = reason;
            this.statusCode = statusCode;
        }
    }

    private Updater() {
    }

    static int progressPermille(long done, long total) {
        if (total <= 0L) {
            return 0;
        }
        return (int) Math.max(0L, Math.min(1000L, done * 1000L / total));
    }

    static Long contentRangeTotal(String header, long requestedOffset) {
        if (header == null) {
            return null;
        }
        Matcher match = CONTENT_RANGE.matcher(header.trim());
        if (!match.matches()) {
            return null;
        }
        try {
            long start = Long.parseLong(match.group(1));
            long end = Long.parseLong(match.group(2));
            if (start != requestedOffset || end < start) {
                return null;
            }
            if ("*".equals(match.group(3))) {
                return -1L;
            }
            long total = Long.parseLong(match.group(3));
            return total > end ? total : null;
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    static boolean shouldRetryHttpStatus(int status) {
        return status == 408 || status == 429 || (status >= 500 && status <= 599);
    }

    private static boolean retryable(DownloadFailure failure) {
        switch (failure.reason) {
            case NETWORK:
            case TIMEOUT:
            case INCOMPLETE:
                return true;
            case SERVER:
                return shouldRetryHttpStatus(failure.statusCode);
            default:
                return false;
        }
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

        /**
         * What this exact file is. A skip is remembered against it, so «لاحقًا» on one build never
         * hides the next one uploaded onto the same release tag.
         */
        public String key() {
            return tag + "|" + (sha256 != null ? sha256 : String.valueOf(updatedAt));
        }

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
        new Thread(() -> {
            Update update = fetch();
            if (update == null) {
                return;
            }
            // Only a release that was actually read spends the twelve hours, so a failed check is
            // tried again instead of hiding the next one for half a day.
            new Prefs(ctx).setUpdateCheckedAt(System.currentTimeMillis());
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
                            installedAt(activity), installedSha256(activity), null)) {
                        // He asked, so he is told exactly what he is on and what the release says.
                        android.widget.Toast.makeText(activity,
                                activity.getString(R.string.update_latest_now,
                                        BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE,
                                        available(activity, update)),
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
        if (update.versionCode > 0) {
            // The release states its build number: that decides, and a stale asset never wins
            // over the copy on the phone just because it was re-uploaded.
            return update.versionCode > localCode;
        }
        int[] remote = version(update.tag);
        int[] local = version(localName);
        if (remote != null && local != null && compare(remote, local) > 0) {
            return true;
        }
        if (remote != null && local != null && compare(remote, local) < 0) {
            return false;
        }
        // Same version name and no build number in the release: the file on the release is what
        // tells us it was replaced. A different digest means a different APK, and a file put up
        // after this copy was installed is newer than the copy.
        if (update.sha256 != null && localSha256 != null) {
            return true;
        }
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
        // A skip is remembered for one file, not for the tag: the same tag carries every fix.
        return skippedTag == null || !skippedTag.equals(update.key());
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

        TextView versions = new TextView(ctx);
        versions.setText(activity.getString(R.string.update_versions,
                BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE, available(activity, update)));
        versions.setTextSize(13f);
        versions.setTextColor(Tok.color(R.attr.tok_signal_ink));
        versions.setPadding(0, dp(ctx, 6), 0, 0);
        box.addView(versions);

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
            new Prefs(activity.getApplicationContext()).setUpdateSkipped(update.key());
            dialog.dismiss();
        });
        dialog.show();
    }

    /** What the release carries: its build number when it states one, else its tag. */
    static String available(android.content.Context context, Update update) {
        if (update == null) {
            return "";
        }
        if (update.versionCode > 0) {
            return context.getString(R.string.update_available_build, update.tag,
                    update.versionCode);
        }
        return update.tag;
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

        LinearLayout progressBox = new LinearLayout(AppLocale.wrap(activity));
        progressBox.setOrientation(LinearLayout.VERTICAL);
        int boxPad = dp(ctx, 20);
        progressBox.setPadding(boxPad, boxPad, boxPad, dp(ctx, 16));
        final TextView progressText = new TextView(AppLocale.wrap(activity));
        progressText.setText(activity.getString(R.string.update_progress_unknown, megabytes(0)));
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
            DownloadFailure failure = null;
            File staged = null;
            try {
                staged = downloadVerified(ctx, update, (done, total) -> activity.runOnUiThread(() -> {
                    if (activity.isFinishing() || activity.isDestroyed()) {
                        return;
                    }
                    bar.setProgress(progressPermille(done, total));
                    if (total > 0L) {
                        progressText.setText(activity.getString(R.string.update_progress,
                                megabytes(done), megabytes(total)));
                    } else {
                        progressText.setText(activity.getString(R.string.update_progress_unknown,
                                megabytes(done)));
                    }
                }));
                if (!archiveIsNewer(ctx, staged)) {
                    throw new DownloadFailure(DownloadFailureReason.INTEGRITY);
                }
                Saved result;
                String fileName = "Studamic-" + update.tag.replaceFirst("^v", "") + ".apk";
                try (InputStream in = new FileInputStream(staged)) {
                    result = saveApk(ctx, in, fileName, staged.length(), null);
                } catch (IOException e) {
                    // A failure the download already named keeps its reason; any other file
                    // error here is the storage refusing the write.
                    if (e instanceof DownloadFailure) {
                        throw (DownloadFailure) e;
                    }
                    throw new DownloadFailure(DownloadFailureReason.STORAGE, e);
                }
                if (!savedCopyMatches(ctx, result, staged)) {
                    if (result.uri != null) {
                        try { ctx.getContentResolver().delete(result.uri, null, null); } catch (Throwable ignored) { }
                    }
                    throw new DownloadFailure(DownloadFailureReason.STORAGE);
                }
                if (result.file != null && !archiveIsNewer(ctx, result.file)) {
                    throw new DownloadFailure(DownloadFailureReason.INTEGRITY);
                }
                deleteOlderDownloads(ctx, fileName);
                saved = result.uri;
                savedFile = result.file;
                //noinspection ResultOfMethodCallIgnored
                staged.delete();
            } catch (IOException e) {
                // The download's own failure keeps its reason; any other file error is the
                // storage refusing the write.
                failure = e instanceof DownloadFailure ? (DownloadFailure) e : ioFailure(e);
            } catch (Exception e) {
                failure = new DownloadFailure(DownloadFailureReason.NETWORK, e);
            }
            final Uri uri = saved;
            final File file = savedFile;
            final DownloadFailure failed = failure;
            activity.runOnUiThread(() -> {
                if (progressDialog.isShowing()) {
                    progressDialog.dismiss();
                }
                if (activity.isFinishing() || activity.isDestroyed()) {
                    return;
                }
                if (uri == null) {
                    android.widget.Toast.makeText(activity, downloadFailureText(activity, failed),
                            android.widget.Toast.LENGTH_LONG).show();
                    return;
                }
                if (file != null && !archiveIsNewer(activity, file)) {
                    android.widget.Toast.makeText(activity, R.string.update_not_newer,
                            android.widget.Toast.LENGTH_LONG).show();
                    return;
                }
                android.widget.Toast.makeText(activity, R.string.update_saved_where,
                        android.widget.Toast.LENGTH_LONG).show();
                install(activity, uri);
            });
        }).start();
    }


    private static File downloadVerified(Context ctx, Update update, Progress progress) throws DownloadFailure {
        if (update.size <= 0L || update.size > MAX_DOWNLOAD_BYTES) {
            throw new DownloadFailure(DownloadFailureReason.INTEGRITY);
        }
        File cache = new File(ctx.getCacheDir(), "update-downloads");
        if (!cache.exists() && !cache.mkdirs()) {
            throw new DownloadFailure(DownloadFailureReason.STORAGE);
        }
        String identity = update.sha256 != null
                ? update.sha256
                : update.tag.replaceAll("[^A-Za-z0-9._-]", "_") + "-" + update.updatedAt + "-" + update.versionCode;
        File partial = new File(cache, "studamic-" + identity + ".part");
        if (partial.length() > update.size || partial.length() > MAX_DOWNLOAD_BYTES) {
            //noinspection ResultOfMethodCallIgnored
            partial.delete();
        }
        if (partial.isFile() && partial.length() == update.size) {
            try {
                verifyCompleteDownload(ctx, update, partial);
                if (progress != null) {
                    progress.at(update.size, update.size);
                }
                return partial;
            } catch (DownloadFailure e) {
                if (e.reason != DownloadFailureReason.INTEGRITY) {
                    throw e;
                }
                // A complete cached file that failed verification is never reused.
                //noinspection ResultOfMethodCallIgnored
                partial.delete();
            }
        }

        DownloadFailure lastFailure = null;
        for (int attempt = 0; attempt < DOWNLOAD_ATTEMPTS; attempt++) {
            HttpURLConnection connection = null;
            try {
                long offset = partial.length();
                connection = (HttpURLConnection) new URL(update.apkUrl).openConnection();
                connection.setConnectTimeout(30000);
                connection.setReadTimeout(300000);
                connection.setInstanceFollowRedirects(true);
                connection.setUseCaches(false);
                connection.setRequestProperty("User-Agent", "Studamic");
                if (offset > 0L) {
                    connection.setRequestProperty("Range", "bytes=" + offset + "-");
                }
                int status = connection.getResponseCode();
                if (status == 416) {
                    // Range is stale or unsupported: discard the partial and retry from byte zero.
                    //noinspection ResultOfMethodCallIgnored
                    partial.delete();
                    if (attempt == DOWNLOAD_ATTEMPTS - 1) {
                        throw new DownloadFailure(DownloadFailureReason.SERVER, status);
                    }
                    pauseBeforeRetry(attempt);
                    continue;
                }
                if (status != HttpURLConnection.HTTP_OK && status != HttpURLConnection.HTTP_PARTIAL) {
                    throw new DownloadFailure(DownloadFailureReason.SERVER, status);
                }
                if (!isTrustedDownloadEndpoint(connection.getURL())) {
                    throw new DownloadFailure(DownloadFailureReason.INTEGRITY);
                }
                boolean resumed = status == HttpURLConnection.HTTP_PARTIAL;
                if (resumed && offset <= 0L) {
                    throw new DownloadFailure(DownloadFailureReason.INTEGRITY);
                }
                long total;
                if (resumed) {
                    Long contentRangeTotal = contentRangeTotal(connection.getHeaderField("Content-Range"), offset);
                    if (contentRangeTotal == null) {
                        throw new DownloadFailure(DownloadFailureReason.INTEGRITY);
                    }
                    total = contentRangeTotal;
                } else {
                    total = connection.getContentLengthLong();
                }
                if (total > MAX_DOWNLOAD_BYTES || (total > 0L && total != update.size)) {
                    throw new DownloadFailure(DownloadFailureReason.INTEGRITY);
                }
                if (!resumed) {
                    // The server ignored Range or this is a fresh request. Start cleanly using this response.
                    //noinspection ResultOfMethodCallIgnored
                    partial.delete();
                }
                long done = resumed ? offset : 0L;
                if (progress != null) {
                    progress.at(done, total);
                }

                InputStream in;
                try {
                    in = connection.getInputStream();
                } catch (IOException e) {
                    throw ioFailure(e);
                }
                FileOutputStream out;
                try {
                    out = new FileOutputStream(partial, resumed && offset > 0L);
                } catch (IOException e) {
                    try { in.close(); } catch (IOException ignored) { }
                    throw new DownloadFailure(DownloadFailureReason.STORAGE, e);
                }
                byte[] buffer = new byte[65536];
                long lastPublished = done;
                try {
                    while (true) {
                        int read;
                        try {
                            read = in.read(buffer);
                        } catch (IOException e) {
                            throw ioFailure(e);
                        }
                        if (read < 0) {
                            break;
                        }
                        if (read == 0) {
                            continue;
                        }
                        done += read;
                        if (done > update.size || done > MAX_DOWNLOAD_BYTES || (total > 0L && done > total)) {
                            throw new DownloadFailure(DownloadFailureReason.INTEGRITY);
                        }
                        try {
                            out.write(buffer, 0, read);
                        } catch (IOException e) {
                            throw new DownloadFailure(DownloadFailureReason.STORAGE, e);
                        }
                        if (progress != null && done - lastPublished >= 262144L) {
                            progress.at(done, total);
                            lastPublished = done;
                        }
                    }
                    try {
                        out.flush();
                    } catch (IOException e) {
                        throw new DownloadFailure(DownloadFailureReason.STORAGE, e);
                    }
                } finally {
                    try { in.close(); } catch (IOException ignored) { }
                    try { out.close(); } catch (IOException ignored) { }
                }

                long actualSize = partial.length();
                if (actualSize < update.size || (total > 0L && actualSize < total)) {
                    throw new DownloadFailure(DownloadFailureReason.INCOMPLETE);
                }
                if (actualSize != update.size || (total > 0L && actualSize != total)) {
                    throw new DownloadFailure(DownloadFailureReason.INTEGRITY);
                }
                verifyCompleteDownload(ctx, update, partial);
                if (progress != null) {
                    progress.at(actualSize, total);
                }
                return partial;
            } catch (DownloadFailure e) {
                if (e.reason == DownloadFailureReason.STORAGE) {
                    //noinspection ResultOfMethodCallIgnored
                    partial.delete();
                }
                if (!retryable(e) || attempt == DOWNLOAD_ATTEMPTS - 1) {
                    throw e;
                }
                lastFailure = e;
                pauseBeforeRetry(attempt);
            } catch (IOException e) {
                DownloadFailure failure = ioFailure(e);
                if (attempt == DOWNLOAD_ATTEMPTS - 1) {
                    throw failure;
                }
                lastFailure = failure;
                pauseBeforeRetry(attempt);
            } finally {
                if (connection != null) {
                    connection.disconnect();
                }
            }
        }
        throw lastFailure == null ? new DownloadFailure(DownloadFailureReason.NETWORK) : lastFailure;
    }

    static boolean isTrustedDownloadEndpoint(URL url) {
        if (url == null || !"https".equalsIgnoreCase(url.getProtocol())) {
            return false;
        }
        String host = url.getHost().toLowerCase(Locale.ROOT);
        return host.equals("github.com")
                || host.equals("release-assets.githubusercontent.com")
                || host.equals("objects.githubusercontent.com");
    }

    static void verifyCompleteDownload(Context ctx, Update update, File file) throws DownloadFailure {
        if (!file.isFile() || file.length() != update.size) {
            throw new DownloadFailure(DownloadFailureReason.INTEGRITY);
        }
        // A page that says "moved" saved under an .apk name is a file of the wrong shape: an APK
        // is a zip and starts with PK. Checked before anything else, so a corrupt download is
        // never handed to the installer and never offered as "open it from the file manager".
        if (!looksLikeApk(file)) {
            throw new DownloadFailure(DownloadFailureReason.INTEGRITY);
        }
        if (update.sha256 != null && !update.sha256.equalsIgnoreCase(sha256(file))) {
            throw new DownloadFailure(DownloadFailureReason.INTEGRITY);
        }
        if (!archiveIsNewer(ctx, file)
                || (update.versionCode > 0 && archiveVersionCode(ctx, file) != update.versionCode)) {
            throw new DownloadFailure(DownloadFailureReason.INTEGRITY);
        }
        String archivePackage = archivePackageName(ctx, file);
        if (archivePackage != null && !archivePackage.equals(ctx.getPackageName())) {
            // an APK of another app is never installed over this one
            throw new DownloadFailure(DownloadFailureReason.INTEGRITY);
        }
    }

    /** True when the file starts like a zip, which is what an APK is. */
    static boolean looksLikeApk(File file) {
        try (java.io.FileInputStream in = new java.io.FileInputStream(file)) {
            byte[] head = new byte[4];
            int read = in.read(head);
            return read == 4 && head[0] == 0x50 && head[1] == 0x4B
                    && head[2] == 0x03 && head[3] == 0x04;
        } catch (Exception ignored) {
            return false;
        }
    }

    /** The package name inside an APK on disk, or null when it cannot be read. */
    private static String archivePackageName(Context ctx, File apk) {
        try {
            PackageInfo info = ctx.getPackageManager()
                    .getPackageArchiveInfo(apk.getAbsolutePath(), 0);
            return info == null ? null : info.packageName;
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static long archiveVersionCode(Context ctx, File apk) {
        try {
            int flags = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P
                    ? PackageManager.GET_SIGNING_CERTIFICATES : PackageManager.GET_SIGNATURES;
            PackageInfo info = ctx.getPackageManager().getPackageArchiveInfo(apk.getAbsolutePath(), flags);
            if (info == null) {
                return -1L;
            }
            return Build.VERSION.SDK_INT >= Build.VERSION_CODES.P
                    ? info.getLongVersionCode() : info.versionCode;
        } catch (Throwable ignored) {
            return -1L;
        }
    }

    private static String sha256(File file) throws DownloadFailure {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            try (InputStream in = new FileInputStream(file)) {
                byte[] buffer = new byte[65536];
                int read;
                while ((read = in.read(buffer)) > 0) {
                    digest.update(buffer, 0, read);
                }
            }
            StringBuilder out = new StringBuilder(64);
            for (byte value : digest.digest()) {
                out.append(String.format(Locale.US, "%02x", value));
            }
            return out.toString();
        } catch (IOException e) {
            throw new DownloadFailure(DownloadFailureReason.STORAGE, e);
        } catch (Exception e) {
            throw new DownloadFailure(DownloadFailureReason.INTEGRITY, e);
        }
    }

    private static boolean savedCopyMatches(Context ctx, Saved saved, File source) {
        if (saved == null || saved.uri == null || source == null || !source.isFile()) {
            return false;
        }
        try (InputStream in = saved.file != null
                ? new FileInputStream(saved.file)
                : ctx.getContentResolver().openInputStream(saved.uri)) {
            if (in == null) {
                return false;
            }
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] buffer = new byte[65536];
            long bytes = 0L;
            int read;
            while ((read = in.read(buffer)) > 0) {
                digest.update(buffer, 0, read);
                bytes += read;
            }
            return bytes == source.length()
                    && digestHex(digest.digest()).equals(sha256(source));
        } catch (Exception ignored) {
            return false;
        }
    }

    private static String digestHex(byte[] digest) {
        StringBuilder out = new StringBuilder(digest.length * 2);
        for (byte value : digest) {
            out.append(String.format(Locale.US, "%02x", value));
        }
        return out.toString();
    }

    private static DownloadFailure ioFailure(IOException error) {
        for (Throwable cause = error; cause != null; cause = cause.getCause()) {
            if (cause instanceof SocketTimeoutException) {
                return new DownloadFailure(DownloadFailureReason.TIMEOUT, cause);
            }
        }
        return new DownloadFailure(DownloadFailureReason.NETWORK, error);
    }

    private static void pauseBeforeRetry(int attempt) throws DownloadFailure {
        try {
            Thread.sleep(1000L << attempt);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new DownloadFailure(DownloadFailureReason.NETWORK, e);
        }
    }

    private static String downloadFailureText(Activity activity, DownloadFailure failure) {
        if (failure == null) {
            return activity.getString(R.string.update_download_network_failed);
        }
        if (failure.reason == DownloadFailureReason.SERVER && failure.statusCode > 0) {
            return activity.getString(R.string.update_download_server_http, failure.statusCode);
        }
        int message;
        switch (failure.reason) {
            case SERVER: message = R.string.update_download_server_failed; break;
            case STORAGE: message = R.string.update_download_storage_failed; break;
            case TIMEOUT: message = R.string.update_download_timeout; break;
            case INCOMPLETE: message = R.string.update_download_incomplete; break;
            case INTEGRITY: message = R.string.update_download_integrity; break;
            default: message = R.string.update_download_network_failed; break;
        }
        return activity.getString(message);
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
                                 long total, Progress progress) throws DownloadFailure {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            android.content.ContentResolver resolver = ctx.getContentResolver();
            android.content.ContentValues values = new android.content.ContentValues();
            values.put(android.provider.MediaStore.MediaColumns.DISPLAY_NAME, fileName);
            values.put(android.provider.MediaStore.MediaColumns.MIME_TYPE, APK_MIME);
            values.put(android.provider.MediaStore.MediaColumns.RELATIVE_PATH,
                    android.os.Environment.DIRECTORY_DOWNLOADS + "/" + UPDATE_FOLDER);
            values.put(android.provider.MediaStore.MediaColumns.IS_PENDING, 1);
            Uri uri;
            try {
                uri = resolver.insert(android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI, values);
            } catch (RuntimeException e) {
                throw new DownloadFailure(DownloadFailureReason.STORAGE, e);
            }
            if (uri == null) {
                throw new DownloadFailure(DownloadFailureReason.STORAGE);
            }
            try {
                java.io.OutputStream out = resolver.openOutputStream(uri);
                if (out == null) {
                    throw new IOException("no-stream");
                }
                try (java.io.OutputStream closeable = out) {
                    copy(in, closeable, total, progress);
                }
                android.content.ContentValues done = new android.content.ContentValues();
                done.put(android.provider.MediaStore.MediaColumns.IS_PENDING, 0);
                if (resolver.update(uri, done, null, null) <= 0) {
                    throw new IOException("media-store-publish-failed");
                }
                return new Saved(uri, null);
            } catch (IOException | RuntimeException e) {
                try { resolver.delete(uri, null, null); } catch (RuntimeException ignored) { }
                throw new DownloadFailure(DownloadFailureReason.STORAGE, e);
            }
        }
        // Android 7 to 9: the app's own Downloads folder, which needs no permission at all.
        File downloads = ctx.getExternalFilesDir(android.os.Environment.DIRECTORY_DOWNLOADS);
        if (downloads == null) {
            throw new DownloadFailure(DownloadFailureReason.STORAGE);
        }
        File dir = new File(downloads, UPDATE_FOLDER);
        if (!dir.exists() && !dir.mkdirs()) {
            throw new DownloadFailure(DownloadFailureReason.STORAGE);
        }
        File file = new File(dir, fileName);
        try (java.io.OutputStream out = new java.io.FileOutputStream(file)) {
            copy(in, out, total, progress);
        } catch (IOException | RuntimeException e) {
            //noinspection ResultOfMethodCallIgnored
            file.delete();
            throw new DownloadFailure(DownloadFailureReason.STORAGE, e);
        }
        return new Saved(androidx.core.content.FileProvider.getUriForFile(ctx,
                ctx.getPackageName() + ".fileprovider", file), file);
    }

    private static void copy(InputStream in, java.io.OutputStream out, long total,
                             Progress progress) throws IOException {
        byte[] buffer = new byte[16384];
        int read;
        long done = 0L;
        long last = 0L;
        while ((read = in.read(buffer)) > 0) {
            out.write(buffer, 0, read);
            done += read;
            if (total > 0L && done > total) {
                throw new IOException("copy-exceeds-content-length");
            }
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
        if (total > 0L && done != total) {
            throw new IOException("copy-incomplete");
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
            return ctx.getPackageName().equals(info.packageName)
                    && ctx.getPackageName().equals(installed.packageName)
                    && sameSigners(info, installed);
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
        if (needsInstallPermission(activity)) {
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
        if (needsInstallPermission(activity)) {
            // still not allowed: keep the file ready and say nothing until he allows it
            return;
        }
        new Prefs(activity.getApplicationContext()).setPendingInstall("");
        openInstaller(activity, Uri.parse(pending));
    }

    /**
     * The intent that opens the system installer. Built in one place so the action, the type and
     * the read grant can be checked on their own.
     */
    static Intent installIntent(Context context, Uri apk) {
        Intent intent = new Intent(Intent.ACTION_VIEW);
        intent.setDataAndType(apk, APK_MIME);
        // the installer runs in another app: it needs the read grant, and on Samsung's build it
        // reads the file through the clip data rather than the data uri
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        intent.setClipData(android.content.ClipData.newRawUri("apk", apk));
        return intent;
    }

    /** True while this app still needs the person's permission to install packages. */
    static boolean needsInstallPermission(Context context) {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                && !context.getPackageManager().canRequestPackageInstalls();
    }

    /**
     * The one place that hands the file to the system installer. It never decides the installer is
     * missing from what the phone reports: on Android 11 and later a package that is not visible
     * answers "nothing can open this" even when the installer is right there, which is exactly how
     * the «مش قادر أفتح المثبت» dialog used to appear. It tries the open, then the older install
     * action, and only then says it could not.
     */
    private static void openInstaller(Activity activity, Uri apk) {
        if (start(activity, installIntent(activity, apk))) {
            return;
        }
        Intent legacy = new Intent(Intent.ACTION_INSTALL_PACKAGE);
        legacy.setData(apk);
        legacy.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        legacy.setClipData(android.content.ClipData.newRawUri("apk", apk));
        if (start(activity, legacy)) {
            return;
        }
        askRetry(activity, apk);
    }

    private static boolean start(Activity activity, Intent intent) {
        try {
            activity.startActivity(intent);
            return true;
        } catch (Throwable failure) {
            return false;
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
