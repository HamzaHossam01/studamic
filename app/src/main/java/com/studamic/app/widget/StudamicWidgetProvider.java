package com.studamic.app.widget;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.widget.RemoteViews;

import com.studamic.app.MainActivity;
import com.studamic.app.R;
import com.studamic.app.data.Db;
import com.studamic.app.timer.TimerEngine;
import com.studamic.app.ui.Fmt;
import com.studamic.app.util.Goals;
import com.studamic.app.util.Notifications;

/** Home screen widget: the subject it was configured with, today's total, start and stop. */
public class StudamicWidgetProvider extends AppWidgetProvider {

    static SharedPreferences prefs(Context ctx) {
        SharedPreferences sp = ctx.getSharedPreferences("widget", Context.MODE_PRIVATE);
        // the widget's own settings are sealed like everything else the app keeps
        com.studamic.app.data.Safe.convert(sp);
        return sp;
    }

    static long subjectId(Context ctx, int widgetId) {
        if (widgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            return -1L;
        }
        return com.studamic.app.data.Safe.longNumber(prefs(ctx), "subject_" + widgetId, -1L);
    }

    static boolean strictFor(Context ctx, int widgetId) {
        if (widgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            return new com.studamic.app.data.Prefs(ctx).strictFocus();
        }
        return com.studamic.app.data.Safe.flag(prefs(ctx), "strict_" + widgetId,
                new com.studamic.app.data.Prefs(ctx).strictFocus());
    }

    public static void refresh(Context ctx) {
        AppWidgetManager manager = AppWidgetManager.getInstance(ctx);
        if (manager == null) {
            return;
        }
        int[] ids = manager.getAppWidgetIds(new ComponentName(ctx, StudamicWidgetProvider.class));
        if (ids == null) {
            return;
        }
        for (int id : ids) {
            manager.updateAppWidget(id, build(ctx, id));
        }
    }

    /**
     * A widget is only a few cells wide. Arabic writes the figure in words, which is longer than
     * "3h 40m", so the long form gets a size that fits instead of being cut off.
     */
    public static float totalTextSize(CharSequence total) {
        return total == null || total.length() > 12 ? 15f : 22f;
    }

    private static RemoteViews build(Context ctx, int widgetId) {
        RemoteViews views = new RemoteViews(ctx.getPackageName(), R.layout.widget_studamic);
        TimerEngine engine = TimerEngine.get(ctx);
        long subjectId = subjectId(ctx, widgetId);
        Db.Subject subject = subjectId > 0L ? Db.get(ctx).subject(subjectId) : null;
        views.setTextViewText(R.id.widget_title, ctx.getString(R.string.widget_title));
        views.setTextViewText(R.id.widget_subject, subject == null ? "" : subject.name);
        CharSequence total = Fmt.duration(Goals.todayMs(ctx));
        views.setTextViewText(R.id.widget_total, total);
        views.setTextViewTextSize(R.id.widget_total,
                android.util.TypedValue.COMPLEX_UNIT_SP, totalTextSize(total));
        views.setOnClickPendingIntent(R.id.widget_total, Notifications.openApp(ctx));

        if (engine.isRunning()) {
            views.setTextViewText(R.id.widget_subject,
                    ctx.getString(R.string.widget_running, Fmt.clock(engine.elapsedMs())));
            views.setTextViewText(R.id.widget_button, ctx.getString(R.string.widget_stop));
            Intent stop = new Intent(ctx, WidgetActionReceiver.class);
            stop.setAction(WidgetActionReceiver.ACTION_STOP);
            views.setOnClickPendingIntent(R.id.widget_button, PendingIntent.getBroadcast(ctx, 10, stop,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
        } else {
            views.setTextViewText(R.id.widget_subject, subject == null ? "" : subject.name);
            views.setTextViewText(R.id.widget_button, ctx.getString(R.string.widget_start));
            if (subject != null) {
                Intent start = new Intent(ctx, WidgetActionReceiver.class);
                start.setAction(WidgetActionReceiver.ACTION_START);
                start.putExtra(WidgetActionReceiver.EXTRA_WIDGET_ID, widgetId);
                views.setOnClickPendingIntent(R.id.widget_button, PendingIntent.getBroadcast(ctx, 12, start,
                        PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
            } else {
                Intent open = new Intent(ctx, MainActivity.class);
                open.putExtra(MainActivity.EXTRA_START_TIMER, true);
                open.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
                views.setOnClickPendingIntent(R.id.widget_button, PendingIntent.getActivity(ctx, 11, open,
                        PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
            }
        }
        return views;
    }

    @Override
    public void onUpdate(Context ctx, AppWidgetManager manager, int[] appWidgetIds) {
        try {
        for (int id : appWidgetIds) {
            manager.updateAppWidget(id, build(ctx, id));
        }
        } catch (Throwable failure) {
            com.studamic.app.util.CrashLog.record(ctx, failure);
        }
    }

    @Override
    public void onDeleted(Context ctx, int[] appWidgetIds) {
        SharedPreferences.Editor editor = prefs(ctx).edit();
        for (int id : appWidgetIds) {
            editor.remove("subject_" + id);
        }
        editor.apply();
    }
}
