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

    private CrashLog() {
    }

    public static void record(Context context, Throwable throwable) {
        if (context == null || throwable == null) {
            return;
        }
        try {
            StringWriter writer = new StringWriter();
            throwable.printStackTrace(new PrintWriter(writer));
            File file = new File(context.getFilesDir(), FILE);
            FileOutputStream out = new FileOutputStream(file);
            out.write((new Date().toString() + "\n" + writer)
                    .getBytes(StandardCharsets.UTF_8));
            out.close();
        } catch (Throwable ignored) {
            // never make a failure worse
        }
    }

    public static String last(Context context) {
        try {
            File file = new File(context.getFilesDir(), FILE);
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
