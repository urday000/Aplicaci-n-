package com.luma.app.widget;

import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.Context;
import android.os.SystemClock;
import android.view.View;
import android.widget.RemoteViews;

import com.luma.app.R;

import org.json.JSONObject;

import java.util.Calendar;

public class CounterWidget extends AppWidgetProvider {

    @Override
    public void onUpdate(Context ctx, AppWidgetManager mgr, int[] ids) {
        JSONObject json = WidgetData.read(ctx);
        String days = json == null ? "Abre la app" : WidgetData.daysNow(json);
        String startTime = WidgetData.text(json, "startTime", "");
        for (int id : ids) {
            RemoteViews v = new RemoteViews(ctx.getPackageName(), R.layout.widget_counter);
            v.setTextViewText(R.id.wDays, days);
            if (startTime.matches("\\d{1,2}:\\d{2}")) {
                String[] p = startTime.split(":");
                Calendar c = Calendar.getInstance();
                c.set(Calendar.HOUR_OF_DAY, Integer.parseInt(p[0]));
                c.set(Calendar.MINUTE, Integer.parseInt(p[1]));
                c.set(Calendar.SECOND, 0);
                c.set(Calendar.MILLISECOND, 0);
                if (c.getTimeInMillis() > System.currentTimeMillis()) {
                    c.add(Calendar.DAY_OF_YEAR, -1);
                }
                long elapsed = System.currentTimeMillis() - c.getTimeInMillis();
                v.setChronometer(R.id.wClock, SystemClock.elapsedRealtime() - elapsed, null, true);
                v.setViewVisibility(R.id.wClock, View.VISIBLE);
            } else {
                v.setViewVisibility(R.id.wClock, View.GONE);
            }
            mgr.updateAppWidget(id, v);
        }
    }
}
