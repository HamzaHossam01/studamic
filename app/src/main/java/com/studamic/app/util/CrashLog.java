package com.studamic.app.util;

import android.content.Context;

import java.io.File;
import java.io.FileOutputStream;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.util.Date;

/** Keeps the last failure in the app's own files. Local only, never sent anywhere. */
public final class CrashLog {

    private static final String FILE = "last-crash.txt";
    private static final String KEPT = "crash-";
    /** How many kept logs stay on the phone before the oldest goes. */
    private static final int KEEP_LIMIT = 10;

    private CrashLog() {
    }

    public static void record(Context context, Throwable throwable) {
        record(context, throwable, false);
    }

    /**
     * Writes the failure down. When {@code keep} is true the failure gets its own file and the
     * older ones stay; otherwise it replaces the single log. Nothing leaves the phone either way.
     */
    public static void record(Context context, Throwable throwable, boolean keep) {
        if (context == null || throwable == null) {
            return;
        }
        try {
            StringWriter writer = new StringWriter();
            throwable.printStackTrace(new PrintWriter(writer));
            String body = new Date().toString() + "\n" + writer;
            File file = keep
                    ? new File(context.getFilesDir(), KEPT + System.currentTimeMillis() + ".txt")
                    : new File(context.getFilesDir(), FILE);
            FileOutputStream out = new FileOutputStream(file);
            out.write(body.getBytes(StandardCharsets.UTF_8));
            out.close();
            if (keep) {
                trim(context);
            }
        } catch (Throwable ignored) {
            // never make a failure worse
        }
    }

    /** Keeps the newest few files and drops the rest, so a kept log cannot fill the phone. */
    private static void trim(Context context) {
        try {
            File[] files = context.getFilesDir().listFiles(
                    (dir, name) -> name.startsWith(KEPT) && name.endsWith(".txt"));
            if (files == null || files.length <= KEEP_LIMIT) {
                return;
            }
            java.util.Arrays.sort(files, (a, b) -> Long.compare(b.lastModified(), a.lastModified()));
            for (int i = KEEP_LIMIT; i < files.length; i++) {
                //noinspection ResultOfMethodCallIgnored
                files[i].delete();
            }
        } catch (Throwable ignored) {
            // the log is best effort
        }
    }

    /** How many logs are on the phone right now. */
    public static int count(Context context) {
        try {
            File[] files = context.getFilesDir().listFiles(
                    (dir, name) -> name.startsWith(KEPT) && name.endsWith(".txt"));
            int kept = files == null ? 0 : files.length;
            return new File(context.getFilesDir(), FILE).exists() ? kept + 1 : kept;
        } catch (Throwable ignored) {
            return 0;
        }
    }

    /** The most recent log, whether it was kept next to others or replaced the single file. */
    private static File newest(Context context) {
        File single = new File(context.getFilesDir(), FILE);
        File[] kept = context.getFilesDir().listFiles(
                (dir, name) -> name.startsWith(KEPT) && name.endsWith(".txt"));
        File best = single;
        if (kept != null) {
            for (File candidate : kept) {
                if (best == null || candidate.lastModified() > best.lastModified()) {
                    best = candidate;
                }
            }
        }
        return best == null ? single : best;
    }

    public static String last(Context context) {
        try {
            File file = newest(context);
            if (!file.exists()) {
                return "";
            }
            byte[] bytes = new byte[(int) file.length()];
            java.io.FileInputStream in = new java.io.FileInputStream(file);
            int read = in.read(bytes);
            in.close();
            return read > 0 ? new String(bytes, 0, read, StandardCharsets.UTF_8) : "";
        } catch (Throwable ignored) {
            return "";
        }
    }
}
