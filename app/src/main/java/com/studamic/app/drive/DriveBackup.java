package com.studamic.app.drive;

import android.accounts.Account;
import android.app.Activity;
import android.content.Context;
import android.content.Intent;

import com.google.android.gms.auth.GoogleAuthUtil;
import com.google.android.gms.auth.UserRecoverableAuthException;
import com.google.android.gms.auth.api.signin.GoogleSignIn;
import com.google.android.gms.auth.api.signin.GoogleSignInAccount;
import com.google.android.gms.auth.api.signin.GoogleSignInClient;
import com.google.android.gms.auth.api.signin.GoogleSignInOptions;
import com.google.android.gms.common.api.Scope;
import com.studamic.app.backup.BackupUtil;
import com.studamic.app.data.Prefs;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/**
 * Optional Google Drive backup. Nothing here runs unless the person signs in on purpose:
 * the app stays fully usable offline, and no request is made before a sign-in.
 */
public final class DriveBackup {

    public static final String FOLDER = "Studamic";
    public static final String FILE_PREFIX = "Studamic-backup-";
    private static final String SCOPE = "oauth2:https://www.googleapis.com/auth/drive.file";

    private DriveBackup() {
    }

    public static GoogleSignInClient client(Context ctx) {
        GoogleSignInOptions options = new GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
                .requestEmail()
                .requestScopes(new Scope("https://www.googleapis.com/auth/drive.file"))
                .build();
        return GoogleSignIn.getClient(ctx, options);
    }

    public static Intent signInIntent(Context ctx) {
        return client(ctx).getSignInIntent();
    }

    public static String signedInEmail(Context ctx) {
        GoogleSignInAccount account = GoogleSignIn.getLastSignedInAccount(ctx);
        return account == null || account.getEmail() == null ? "" : account.getEmail();
    }

    public static void signOut(Context ctx) {
        client(ctx).signOut();
        new Prefs(ctx).setDriveAuto(false);
    }

    /** The one file the app looks for on a new phone, so the name never changes. */
    public static final String FILE_NAME = "studamic-backup.json";
    /** نسخة مقفولة على الموبايل نفسه. */
    public static final String LOCAL_COPY = "studamic-backup.enc";
    /** How many copies stay in the folder: the current one and the two before it. */
    private static final int KEEP = 3;

    /** A backup found in Drive: when it was written, and its contents. */
    public static final class Found {
        public final String fileId;
        public final long modifiedMs;
        public final long writtenMs;
        public final byte[] bytes;

        Found(String fileId, long modifiedMs, long writtenMs, byte[] bytes) {
            this.fileId = fileId;
            this.modifiedMs = modifiedMs;
            this.writtenMs = writtenMs;
            this.bytes = bytes;
        }
    }

    private static String token(Context ctx, GoogleSignInAccount account) throws Exception {
        if (account == null) {
            throw new IllegalStateException("not signed in");
        }
        return GoogleAuthUtil.getToken(ctx, account.getAccount(), SCOPE);
    }

    /** Runs the upload on a worker thread; result is the file id or an error message. */
    public static String upload(Context ctx, GoogleSignInAccount account) throws Exception {
        String token = token(ctx, account);
        ByteArrayOutputStream body = new ByteArrayOutputStream();
        BackupUtil.writeJson(ctx, body);
        // Locked the way the person chose: with their password when they set one, otherwise with
        // the key inside the app (which opens on any phone they sign in to).
        byte[] data = lockedCopy(ctx, body.toByteArray());
        // A second copy on the phone itself, locked the same way, so the data lives in two places.
        try (java.io.FileOutputStream local = new java.io.FileOutputStream(
                new java.io.File(ctx.getFilesDir(), LOCAL_COPY))) {
            local.write(data);
        } catch (Exception ignored) {
            // the phone copy is a second line of defence; Drive is still the main one
        }
        String folderId = ensureFolder(token);

        // The previous backup keeps its day in its name before the new one takes the plain
        // name, so the folder always shows one «studamic-backup.json» plus up to two older.
        JSONArray existing = list(token, "'" + folderId + "' in parents and trashed=false");
        String currentId = null;
        long currentModified = 0L;
        java.util.List<JSONObject> others = new java.util.ArrayList<>();
        for (int k = 0; k < existing.length(); k++) {
            JSONObject file = existing.getJSONObject(k);
            if (FILE_NAME.equals(file.optString("name"))) {
                currentId = file.getString("id");
                currentModified = parseTime(file.optString("modifiedTime"));
            } else {
                others.add(file);
            }
        }
        if (currentId != null) {
            rename(token, currentId, FILE_PREFIX + stamp(currentModified) + ".json");
        }
        String created = createFile(token, folderId, FILE_NAME, data);

        // Keep only the newest few. The file just written and the one it replaced are two of
        // them, so the older copies beyond that are the ones to clear.
        java.util.Collections.sort(others, (a, b) -> Long.compare(
                parseTime(b.optString("modifiedTime", "0")), parseTime(a.optString("modifiedTime", "0"))));
        for (int k = Math.max(0, KEEP - 2); k < others.size(); k++) {
            delete(token, others.get(k).getString("id"));
        }
        new Prefs(ctx).setLastBackupAt(System.currentTimeMillis());
        return created;
    }

    /**
     * The copy as it goes to Drive and to the phone. With a password the file is locked by it and
     * every restore asks; with none it is locked by the key inside the app and opens by itself.
     */
    static byte[] lockedCopy(Context ctx, byte[] plain) throws Exception {
        String password = new Prefs(ctx).drivePassword();
        if (password == null || password.isEmpty()) {
            return com.studamic.app.backup.BackupCrypto.encrypt(plain);
        }
        return com.studamic.app.backup.BackupCrypto.encrypt(plain, password);
    }

    /** The newest backup in the folder, or null when there is none. */
    public static Found latest(Context ctx, GoogleSignInAccount account) throws Exception {
        String token = token(ctx, account);
        String folderId = ensureFolder(token);
        JSONArray files = list(token,
                "'" + folderId + "' in parents and trashed=false and name contains '.json'");
        JSONObject best = null;
        long bestTime = -1L;
        for (int k = 0; k < files.length(); k++) {
            JSONObject file = files.getJSONObject(k);
            long time = parseTime(file.optString("modifiedTime"));
            if (time > bestTime) {
                bestTime = time;
                best = file;
            }
        }
        if (best == null) {
            return null;
        }
        byte[] data = download(token, best.getString("id"));
        long written = bestTime;
        if (!com.studamic.app.backup.BackupCrypto.isEncrypted(data)) {
            try {
                written = new JSONObject(new String(data, "UTF-8")).optLong("exported_at", bestTime);
            } catch (Exception ignored) {
                // an old or damaged file: fall back to the Drive timestamp
            }
        }
        return new Found(best.getString("id"), bestTime, written, data);
    }

    private static String stamp(long millis) {
        long at = millis > 0 ? millis : System.currentTimeMillis();
        return new java.text.SimpleDateFormat("yyyy-MM-dd-HHmm", java.util.Locale.US)
                .format(new java.util.Date(at));
    }

    private static long parseTime(String value) {
        if (value == null || value.isEmpty() || "0".equals(value)) {
            return 0L;
        }
        try {
            return java.time.Instant.parse(value).toEpochMilli();
        } catch (Exception ignored) {
            return 0L;
        }
    }

    private static void rename(String token, String fileId, String name) throws Exception {
        JSONObject meta = new JSONObject();
        meta.put("name", name);
        HttpURLConnection c = open("https://www.googleapis.com/drive/v3/files/" + fileId, "PATCH", token);
        c.setRequestProperty("Content-Type", "application/json");
        c.setDoOutput(true);
        try (OutputStream os = c.getOutputStream()) {
            os.write(meta.toString().getBytes("UTF-8"));
        }
        read(c);
        c.disconnect();
    }

    private static byte[] download(String token, String fileId) throws Exception {
        HttpURLConnection c = open("https://www.googleapis.com/drive/v3/files/" + fileId
                + "?alt=media", "GET", token);
        java.io.InputStream in = c.getResponseCode() >= 400 ? c.getErrorStream() : c.getInputStream();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        if (in != null) {
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) {
                out.write(buf, 0, n);
            }
            in.close();
        }
        c.disconnect();
        return out.toByteArray();
    }

    private static String ensureFolder(String token) throws Exception {
        String q = "name='" + FOLDER + "' and mimeType='application/vnd.google-apps.folder' and trashed=false";
        JSONArray files = list(token, q);
        if (files.length() > 0) {
            return files.getJSONObject(0).getString("id");
        }
        JSONObject meta = new JSONObject();
        meta.put("name", FOLDER);
        meta.put("mimeType", "application/vnd.google-apps.folder");
        JSONObject created = new JSONObject(post(token,
                "https://www.googleapis.com/drive/v3/files?fields=id", meta.toString(), "application/json"));
        return created.getString("id");
    }

    private static void delete(String token, String fileId) throws Exception {
        HttpURLConnection c = open("https://www.googleapis.com/drive/v3/files/" + fileId, "DELETE", token);
        read(c);
        c.disconnect();
    }

    private static JSONArray list(String token, String query) throws Exception {
        String url = "https://www.googleapis.com/drive/v3/files?fields=files(id,name,modifiedTime)&q="
                + java.net.URLEncoder.encode(query, "UTF-8");
        HttpURLConnection c = open(url, "GET", token);
        String text = read(c);
        c.disconnect();
        JSONObject json = new JSONObject(text);
        return json.optJSONArray("files") == null ? new JSONArray() : json.getJSONArray("files");
    }

    private static String createFile(String token, String folderId, String name, byte[] data) throws Exception {
        String boundary = "studamic" + System.currentTimeMillis();
        JSONObject meta = new JSONObject();
        meta.put("name", name);
        meta.put("mimeType", "application/json");
        meta.put("parents", new JSONArray().put(folderId));

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        out.write(("--" + boundary + "\r\nContent-Type: application/json; charset=UTF-8\r\n\r\n"
                + meta.toString() + "\r\n").getBytes("UTF-8"));
        out.write(("--" + boundary + "\r\nContent-Type: application/json\r\n\r\n").getBytes("UTF-8"));
        out.write(data);
        out.write(("\r\n--" + boundary + "--\r\n").getBytes("UTF-8"));

        HttpURLConnection c = open("https://www.googleapis.com/upload/drive/v3/files?uploadType=multipart&fields=id",
                "POST", token);
        c.setRequestProperty("Content-Type", "multipart/related; boundary=" + boundary);
        c.setDoOutput(true);
        try (OutputStream os = c.getOutputStream()) {
            os.write(out.toByteArray());
        }
        String text = read(c);
        c.disconnect();
        return new JSONObject(text).getString("id");
    }

    private static void updateFile(String token, String fileId, byte[] data) throws Exception {
        HttpURLConnection c = open("https://www.googleapis.com/upload/drive/v3/files/" + fileId
                + "?uploadType=media", "PATCH", token);
        c.setRequestProperty("Content-Type", "application/json");
        c.setDoOutput(true);
        try (OutputStream os = c.getOutputStream()) {
            os.write(data);
        }
        read(c);
        c.disconnect();
    }

    private static String post(String token, String url, String body, String type) throws Exception {
        HttpURLConnection c = open(url, "POST", token);
        c.setRequestProperty("Content-Type", type);
        c.setDoOutput(true);
        try (OutputStream os = c.getOutputStream()) {
            os.write(body.getBytes("UTF-8"));
        }
        String text = read(c);
        c.disconnect();
        return text;
    }

    private static HttpURLConnection open(String url, String method, String token) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setRequestMethod(method);
        c.setRequestProperty("Authorization", "Bearer " + token);
        c.setConnectTimeout(15000);
        c.setReadTimeout(20000);
        return c;
    }

    private static String read(HttpURLConnection c) throws Exception {
        InputStream in = c.getResponseCode() >= 400 ? c.getErrorStream() : c.getInputStream();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        if (in != null) {
            byte[] buf = new byte[4096];
            int n;
            while ((n = in.read(buf)) > 0) {
                out.write(buf, 0, n);
            }
            in.close();
        }
        return out.toString("UTF-8");
    }
}
