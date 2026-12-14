package com.studamic.app;

import android.content.Context;
import android.content.res.Configuration;

import com.studamic.app.data.Db;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.time.YearMonth;
import java.util.List;
import java.util.Locale;

/** The share card itself, drawn once in Arabic and once in English. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class ShareCardShot {

    private Context localised(String tag, boolean rtl) {
        Context base = RuntimeEnvironment.getApplication();
        Configuration config = new Configuration(base.getResources().getConfiguration());
        Locale locale = new Locale(tag);
        config.setLocale(locale);
        config.setLayoutDirection(locale);
        return base.createConfigurationContext(config);
    }

    private void draw(String tag, boolean rtl, List<Db.Session> sessions) throws Exception {
        new com.studamic.app.data.Prefs(RuntimeEnvironment.getApplication()).setLanguageTag(tag);
        Context ctx = localised(tag, rtl);
        long sum = 0L;
        for (Db.Session session : sessions) {
            sum += session.durationMs;
        }
        System.out.println("SHOT " + tag + " sessions=" + sessions.size() + " totalMs=" + sum);
        File card = com.studamic.app.ui.SkyCard.render(ctx, sessions, YearMonth.now(), 6);
        System.out.println("BASELINES " + tag + " total="
                + com.studamic.app.ui.SkyCard.lastTotalBaseline + " streak="
                + com.studamic.app.ui.SkyCard.lastStreakBaseline + " streakText="
                + com.studamic.app.ui.Fmt.streak(ctx, 6));
        try (FileInputStream in = new FileInputStream(card);
             FileOutputStream out = new FileOutputStream(new File("/tmp/share-card-" + tag + ".png"))) {
            byte[] buffer = new byte[8192];
            int read;
            while ((read = in.read(buffer)) > 0) {
                out.write(buffer, 0, read);
            }
        }
    }

    @Test
    public void bothLanguages() throws Exception {
        Db db = Db.get(RuntimeEnvironment.getApplication());
        long math = db.addSubject("رياضيات", 0xFF1E6BFF);
        long now = System.currentTimeMillis();
        for (int i = 0; i < 18; i++) {
            long start = now - (i + 1L) * 86_400_000L;
            long len = 900_000L + (i % 4) * 1_500_000L;
            db.addSession(math, start, start + len, len, i % 3 == 0 ? "strict" : "free");
        }
        List<Db.Session> sessions = db.sessionsBetween(
                YearMonth.now().atDay(1).atStartOfDay(java.time.ZoneId.systemDefault())
                        .toInstant().toEpochMilli(),
                YearMonth.now().plusMonths(1).atDay(1).atStartOfDay(java.time.ZoneId.systemDefault())
                        .toInstant().toEpochMilli());
        draw("ar", true, sessions);
        draw("en", false, sessions);
    }
}
