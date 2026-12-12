package com.studamic.app.widget;

import android.appwidget.AppWidgetManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

import com.studamic.app.data.Db;
import com.studamic.app.timer.TimerEngine;
import com.studamic.app.util.Goals;

public class WidgetActionReceiver extends BroadcastReceiver {

    public static final String ACTION_STOP = "com.studamic.app.action.WIDGET_STOP";
    public static final String ACTION_START = "com.studamic.app.action.WIDGET_START";
    public static final String EXTRA_WIDGET_ID = "widget_id";

    @Override
    public void onReceive(Context ctx, Intent intent) {
        try {
        if (intent == null) {
            return;
        }
        String action = intent.getAction();
        if (ACTION_STOP.equals(action)) {
            boolean stored = TimerEngine.get(ctx).stop(ctx);
            if (stored) {
                Goals.afterSession(ctx);
            }
        } else if (ACTION_START.equals(action)) {
            int widgetId = intent.getIntExtra(EXTRA_WIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID);
            long subjectId = StudamicWidgetProvider.subjectId(ctx, widgetId);
            Db.Subject subject = subjectId > 0L ? Db.get(ctx).subject(subjectId) : null;
            TimerEngine engine = TimerEngine.get(ctx);
            if (subject != null && !engine.isRunning()) {
                engine.start(ctx, subject.id, subject.name, TimerEngine.MODE_FREE, "",
                        StudamicWidgetProvider.strictFor(ctx, widgetId));
            }
        }
        StudamicWidgetProvider.refresh(ctx);
        } catch (Throwable failure) {
            com.studamic.app.util.CrashLog.record(ctx, failure);
        }
    }
}
