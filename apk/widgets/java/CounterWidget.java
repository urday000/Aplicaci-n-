package com.luma.app.widget;

import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.Context;
import android.widget.RemoteViews;

import com.luma.app.R;

import org.json.JSONObject;

public class CounterWidget extends AppWidgetProvider {

    @Override
    public void onUpdate(Context ctx, AppWidgetManager mgr, int[] ids) {
        JSONObject json = WidgetData.read(ctx);
        String days = json == null ? "Abre la app" : WidgetData.daysNow(json);
        for (int id : ids) {
            RemoteViews v = new RemoteViews(ctx.getPackageName(), R.layout.widget_counter);
            v.setTextViewText(R.id.wDays, days);
            mgr.updateAppWidget(id, v);
        }
    }
}
